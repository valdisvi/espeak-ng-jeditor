package org.espeakng.jeditor.data;

import java.io.ByteArrayOutputStream;
import java.util.List;

import org.apache.log4j.Logger;
import org.espeakng.jeditor.jni.ESpeakService;

/**
 * Renders and plays the edited prosody phoneme list. Each phoneme is
 * synthesised through the native engine with rate/pitch parameters derived
 * from the edited duration and contour, then the pieces are concatenated into
 * a single WAV stream.
 */
public final class ProsodyPlayback {

	private static final Logger logger = Logger.getLogger(ProsodyPlayback.class);
	private static final int SAMPLE_RATE = 22050;
	private static final int NORMAL_RATE = 175;

	// wavegen.c pitch_adjust_tab (index 50 = 128 = 1.0).
	private static final int[] PITCH_ADJUST = {
			64, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 77, 78, 79,
			80, 81, 82, 83, 84, 86, 87, 88, 89, 91, 92, 93, 94, 96, 97, 98,
			100, 101, 103, 104, 105, 107, 108, 110, 111, 113, 115, 116, 118, 119, 121, 123,
			124, 126, 128, 130, 132, 133, 135, 137, 139, 141, 143, 145, 147, 149, 151, 153,
			155, 158, 160, 162, 164, 167, 169, 171, 174, 176, 179, 181, 184, 186, 189, 191,
			194, 197, 199, 202, 205, 208, 211, 214, 217, 220, 223, 226, 229, 232, 236, 239,
			242, 246, 249, 252, 254, 255
	};

	private ProsodyPlayback() {
	}

	/** Synthesises the edited phoneme list into a single WAV byte array. */
	public static byte[] render(List<ProsodyPhoneme> phonemes, String voice, String dataPath) {
		if (phonemes == null || phonemes.isEmpty())
			return null;

		ByteArrayOutputStream pcm = new ByteArrayOutputStream();
		for (ProsodyPhoneme phoneme : phonemes) {
			if (phoneme == null)
				continue;
			int duration = phoneme.getDuration();
			String name = phoneme.getName();
			if (name == null || name.isEmpty())
				continue;

			if (name.startsWith("_") || phoneme.getType() == 0) {
				int silenceSamples = (int) ((long) Math.max(0, Math.min(duration, 500))
						* SAMPLE_RATE / 1000L);
				writeSilence(pcm, silenceSamples);
				continue;
			}

			int pitchParam = pitchParameterFor(phoneme);
			int rate = rateFor(phoneme);
			byte[] wav = ESpeakService.nativeSynthesizePhonemeOptions(name, voice,
					dataPath, rate, pitchParam, -1);
			if (wav == null || wav.length <= 44)
				continue;

			short[] samples = decodeWav(wav);
			if (samples.length == 0)
				continue;
			double gain = Math.max(0.0, Math.min(2.5, phoneme.getAmplitude() / 20.0));
			writeSamples(pcm, samples, gain);
		}

		byte[] pcmBytes = pcm.toByteArray();
		if (pcmBytes.length == 0)
			return null;
		return wrapWav(pcmBytes, SAMPLE_RATE);
	}

	public static boolean playEdited(List<ProsodyPhoneme> phonemes, String voice,
			String dataPath) {
		byte[] wav = render(phonemes, voice, dataPath);
		if (wav == null) {
			logger.warn("No audio data could be synthesized for the prosody list");
			return false;
		}
		ESpeakService.playWav(wav);
		return true;
	}

	private static int pitchParameterFor(ProsodyPhoneme phoneme) {
		double current = phoneme.getAveragePitch();
		double original = phoneme.getOriginalAveragePitch();
		if (current <= 0 || original <= 0)
			return -1;
		double ratio = current / original;
		ratio = Math.max(0.4, Math.min(2.0, ratio));
		int best = 50;
		double bestDiff = Double.MAX_VALUE;
		for (int i = 0; i < 100; i++) {
			double value = PITCH_ADJUST[i] / 128.0;
			double diff = Math.abs(value - ratio);
			if (diff < bestDiff) {
				bestDiff = diff;
				best = i;
			}
		}
		return best;
	}

	private static int rateFor(ProsodyPhoneme phoneme) {
		int original = phoneme.getOriginalDuration();
		int target = phoneme.getDuration();
		if (original <= 0 || target <= 0)
			return 0;
		if (original == target)
			return NORMAL_RATE;
		double ratio = (double) original / target;
		int rate = (int) Math.round(NORMAL_RATE * ratio);
		if (rate < 40)
			rate = 40;
		if (rate > 450)
			rate = 450;
		return rate;
	}

	private static short[] decodeWav(byte[] wav) {
		if (wav.length < 44 || wav[0] != 'R' || wav[1] != 'I' || wav[2] != 'F'
				|| wav[3] != 'F')
			return new short[0];
		// Locate the data chunk; the native writer emits a standard 44-byte
		// header, but handle extra chunks defensively.
		int dataOffset = -1;
		int dataLength = 0;
		for (int i = 12; i + 8 <= wav.length;) {
			String chunkId = new String(wav, i, 4, java.nio.charset.StandardCharsets.US_ASCII);
			int size = readU32(wav, i + 4);
			if ("data".equals(chunkId)) {
				dataOffset = i + 8;
				dataLength = Math.min(size, wav.length - dataOffset);
				break;
			}
			i += 8 + size + (size & 1);
		}
		if (dataOffset < 0 || dataLength < 2)
			return new short[0];
		short[] samples = new short[dataLength / 2];
		for (int i = 0; i < samples.length; i++) {
			int offset = dataOffset + i * 2;
			int value = (wav[offset] & 0xff) | ((wav[offset + 1] & 0xff) << 8);
			samples[i] = (short) value;
		}
		return samples;
	}

	private static void writeSilence(ByteArrayOutputStream out, int samples) {
		byte[] zeros = new byte[Math.max(0, samples) * 2];
		out.write(zeros, 0, zeros.length);
	}

	private static void writeSamples(ByteArrayOutputStream out, short[] samples,
			double gain) {
		for (short sample : samples) {
			int value = (int) Math.round(sample * gain);
			if (value > 32767)
				value = 32767;
			if (value < -32768)
				value = -32768;
			out.write(value & 0xff);
			out.write((value >> 8) & 0xff);
		}
	}

	private static byte[] wrapWav(byte[] pcm, int sampleRate) {
		byte[] wav = new byte[44 + pcm.length];
		writeAscii(wav, 0, "RIFF");
		writeU32(wav, 4, 36 + pcm.length);
		writeAscii(wav, 8, "WAVE");
		writeAscii(wav, 12, "fmt ");
		writeU32(wav, 16, 16);
		writeU16(wav, 20, 1);
		writeU16(wav, 22, 1);
		writeU32(wav, 24, sampleRate);
		writeU32(wav, 28, sampleRate * 2);
		writeU16(wav, 32, 2);
		writeU16(wav, 34, 16);
		writeAscii(wav, 36, "data");
		writeU32(wav, 40, pcm.length);
		System.arraycopy(pcm, 0, wav, 44, pcm.length);
		return wav;
	}

	private static int readU32(byte[] data, int offset) {
		return (data[offset] & 0xff) | ((data[offset + 1] & 0xff) << 8)
				| ((data[offset + 2] & 0xff) << 16) | ((data[offset + 3] & 0xff) << 24);
	}

	private static void writeAscii(byte[] target, int offset, String text) {
		for (int i = 0; i < text.length(); i++)
			target[offset + i] = (byte) text.charAt(i);
	}

	private static void writeU16(byte[] target, int offset, int value) {
		target[offset] = (byte) (value & 0xff);
		target[offset + 1] = (byte) ((value >> 8) & 0xff);
	}

	private static void writeU32(byte[] target, int offset, int value) {
		target[offset] = (byte) (value & 0xff);
		target[offset + 1] = (byte) ((value >> 8) & 0xff);
		target[offset + 2] = (byte) ((value >> 16) & 0xff);
		target[offset + 3] = (byte) ((value >> 24) & 0xff);
	}
}
