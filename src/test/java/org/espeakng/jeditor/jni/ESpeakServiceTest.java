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
