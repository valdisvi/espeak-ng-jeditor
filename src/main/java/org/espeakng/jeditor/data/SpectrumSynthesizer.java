package org.espeakng.jeditor.data;

/**
 * Generates audio directly from the stored harmonic spectrum of a frame
 * ({@code SpectFrame::MakeWaveF(1, ...)}, bound to F3 in espeakedit). Unlike
 * the peak-based synthesis used by F1/F2 this path uses the {@code spect[]}
 * harmonic amplitudes of the frame.
 */
public final class SpectrumSynthesizer {

	private static final int SAMPLE_RATE = 22050;

	private SpectrumSynthesizer() {
	}

	/**
	 * Synthesises the frame's stored spectrum into an in-memory 16-bit mono
	 * WAV file.
	 *
	 * @param frame      frame whose {@code spect_data} is played
	 * @param durationMs sustain length in milliseconds, 0 means 200 ms
	 * @return WAV file bytes, or null when the frame has no spectrum
	 */
	public static byte[] synthesizeSpectrumFrame(Frame frame, int durationMs) {
		if (frame == null || frame.spect_data == null || frame.spect_data.length == 0)
			return null;

		int harmonics = Math.min(frame.nx, frame.spect_data.length);
		if (harmonics <= 0)
			return null;

		double spacing = frame.dx > 0 ? frame.dx : frame.pitch;
		if (spacing <= 0)
			spacing = 100.0;

		int lengthMs = durationMs > 0 ? durationMs : 200;
		if (lengthMs > 5000)
			lengthMs = 5000;
		int samples = (int) ((long) lengthMs * SAMPLE_RATE / 1000L);
		if (samples < 1)
			samples = 1;

		double maxValue = 1.0;
		for (int i = 0; i < harmonics; i++) {
			double value = Math.abs(frame.spect_data[i]);
			if (value > maxValue)
				maxValue = value;
		}

		double[] amplitudes = new double[harmonics];
		double sum = 0.0;
		for (int i = 0; i < harmonics; i++) {
			double freq = spacing * (i + 1);
			if (freq >= SAMPLE_RATE / 2.0)
				break;
			double value = Math.abs(frame.spect_data[i]) / maxValue;
			// spectrum values encode compressed harmonic amplitudes
			amplitudes[i] = value * value;
			sum += amplitudes[i];
		}
		if (sum <= 0.0)
			return null;

		int fadeIn = Math.min(samples / 4, SAMPLE_RATE * 20 / 1000);
		int fadeOut = Math.min(samples / 4, SAMPLE_RATE * 30 / 1000);

		byte[] wav = new byte[44 + samples * 2];
		writeHeader(wav, samples * 2);
		double norm = 0.8 * 32767.0 / sum;
		double twoPi = Math.PI * 2.0;

		for (int s = 0; s < samples; s++) {
			double gain = 1.0;
			if (s < fadeIn && fadeIn > 0)
				gain = (double) s / fadeIn;
			if (s >= samples - fadeOut && fadeOut > 0)
				gain = Math.min(gain, (double) (samples - 1 - s) / fadeOut);

			double t = (double) s / SAMPLE_RATE;
			double value = 0.0;
			for (int h = 0; h < harmonics; h++) {
				if (amplitudes[h] <= 0.0)
					continue;
				double freq = spacing * (h + 1);
				if (freq >= SAMPLE_RATE / 2.0)
					break;
				value += amplitudes[h] * Math.sin(twoPi * freq * t);
			}
			int sample = (int) Math.round(value * norm * gain);
			if (sample > 32767)
				sample = 32767;
			if (sample < -32768)
				sample = -32768;
			int offset = 44 + s * 2;
			wav[offset] = (byte) (sample & 0xff);
			wav[offset + 1] = (byte) ((sample >> 8) & 0xff);
		}
		return wav;
	}

	private static void writeHeader(byte[] wav, int dataLength) {
		writeAscii(wav, 0, "RIFF");
		writeU32(wav, 4, 36 + dataLength);
		writeAscii(wav, 8, "WAVE");
		writeAscii(wav, 12, "fmt ");
		writeU32(wav, 16, 16);
		writeU16(wav, 20, 1);
		writeU16(wav, 22, 1);
		writeU32(wav, 24, SAMPLE_RATE);
		writeU32(wav, 28, SAMPLE_RATE * 2);
		writeU16(wav, 32, 2);
		writeU16(wav, 34, 16);
		writeAscii(wav, 36, "data");
		writeU32(wav, 40, dataLength);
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
