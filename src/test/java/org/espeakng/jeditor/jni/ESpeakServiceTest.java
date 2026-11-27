 package org.espeakng.jeditor.jni;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.apache.log4j.Logger;
import org.junit.Test;

public class ESpeakServiceTest {
	static Logger log = Logger.getLogger(ESpeakServiceTest.class.getName());
	
	@Test
	public void testNativeSynthesizePhonemes() {
		byte[] wav = ESpeakService.nativeSynthesizePhonemes("a", "en", new java.io.File("../espeak-ng").getAbsolutePath());
		if (wav == null)
			wav = ESpeakService.nativeSynthesizePhonemes("a", "en", null);
		if (wav == null) {
			// The sibling espeak-ng data may not be installed on every machine.
			log.warn("No espeak-ng data available, skipping phoneme synthesis test");
			return;
		}
		assertNotNull(wav);
		assertTrue("Expected a complete WAV file", wav.length > 44);
		assertEquals('R', wav[0]);
		assertEquals('I', wav[1]);
		assertEquals('F', wav[2]);
		assertEquals('F', wav[3]);
		assertEquals('W', wav[8]);
		assertEquals('A', wav[9]);
		assertEquals('V', wav[10]);
		assertEquals('E', wav[11]);
	}

	@Test
	public void testNativeSynthesizeSpectSeqReflectsPeakEdits() {
		String path = new java.io.File("../espeak-ng/phsource/vowel/aa")
				.getAbsolutePath();
		if (!new java.io.File(path).isFile()) {
			log.warn("No espeak-ng source data available, skipping SpectSeq synthesis test");
			return;
		}

		SpectSeq spect = new SpectSeq();
		assertEquals("nativeGetSpectSeq failed", 0,
				ESpeakService.nativeGetSpectSeq(spect, path));
		assertNotNull(spect.frames);

		String dataPath = new java.io.File("../espeak-ng").getAbsolutePath();
		byte[] original = ESpeakService.nativeSynthesizeSpectSeq(spect, "en",
				dataPath);
		assertNotNull("Expected a synthesized waveform", original);
		assertTrue("Expected a complete WAV file", original.length > 44);
		assertEquals('R', original[0]);
		assertEquals('I', original[1]);
		assertEquals('F', original[2]);
		assertEquals('F', original[3]);
		assertEquals('W', original[8]);
		assertEquals('A', original[9]);
		assertEquals('V', original[10]);
		assertEquals('E', original[11]);
		assertTrue("Expected audible output", hasAudibleSample(original));

		// Simulate a spectral edit: make the first formant of a keyframe
		// much louder and move it slightly.
		SpectFrame frame = spect.frames[0];
		for (SpectFrame candidate : spect.frames) {
			if (candidate.keyframe != 0 && candidate.peaks[0].pkheight > 0) {
				frame = candidate;
				break;
			}
		}
		frame.keyframe = 1;
		frame.peaks[0].pkheight =
				(short) Math.min(32000, frame.peaks[0].pkheight + 4000);
		frame.peaks[0].pkfreq =
				(short) (frame.peaks[0].pkfreq - 40);

		byte[] edited = ESpeakService.nativeSynthesizeSpectSeq(spect, "en",
				dataPath);
		assertNotNull("Expected a synthesized waveform after editing", edited);
		assertTrue("Edited peaks must affect the waveform",
				!java.util.Arrays.equals(original, edited));
	}

	private static boolean hasAudibleSample(byte[] wav) {
		for (int i = 44; i + 1 < wav.length; i += 2) {
			short sample = (short) ((wav[i] & 0xff) | (wav[i + 1] << 8));
			if (Math.abs(sample) > 100)
				return true;
		}
		return false;
	}

	@Test
	public void testNativeGetEspeakNgVersion() {
		log.info(ESpeakService.nativeGetEspeakNgVersion());
	}

	@Test
	public void testNativeTextToPhonemes() {
		// Need to check, that several sentences are spelled
		String input = "Hello world. Hello again.";
		String output = ESpeakService.textToPhonemes(input, "en");
//		Assert.assertEquals("Wrong output"," h@l'oU d'Vb@Lj,u: 'oU 'A@r- 'El d'i:"
//				+ "h@l'oU a#g'En", output);
		System.out.println("NativeTextToPhonemes:" + input + " > " + output);
	}

	@Test
	public void testNativeGetProsodyTrace() {
		String text = "Hello world";
		String trace = ESpeakService.getProsodyTrace(text, "en", new java.io.File("../espeak-ng").getAbsolutePath());
		if (trace.isEmpty()) {
			log.warn("No espeak-ng data available, skipping prosody trace test");
			return;
		}
		assertTrue("Expected tab separated trace lines", trace.contains("\t"));
		assertTrue("Expected the first word to be present", trace.startsWith("h\t"));
		assertTrue("Expected a measured pitch value", trace.contains(":"));
	}

	@Test
	public void testGetSpectSeq() {
		SpectSeq s = new SpectSeq();
		ESpeakService.nativeGetSpectSeq(s, "../espeak-ng/phsource/b/b");
		System.out.println(s.name + ":" + s.amplitude + s.numframes);
	}

	@Test
	public void Voice_tTest() {
		
	}
	
	@Test
	public void TestSpeak() {
		String Eng = "en";
		String tekstEn = "Hello from C world!";
//		ESpeakService.nativeSpeak(Eng, tekstEn);
//		assertEquals(Eng, tekstEn);
		
	}
}
