package org.espeakng.jeditor.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.espeakng.jeditor.data.ProsodyPhoneme;
import org.junit.Test;

public class UtilitiesTest {

	@Test
	public void parsesTraceAndAttachesStressAndWordBoundaries() {
		String phonemes = "h@l'oU w'3:ld";
		String trace = ""
				+ "h\t6\t62\t\n"
				+ "@\t2\t60\t0:98 50:98\n"
				+ "l\t3\t34\t\n"
				+ "oU\t2\t148\t0:119 50:114\n"
				+ "_: \t0\t100\t\n"
				+ "w\t3\t61\t0:109 50:108\n"
				+ "3:\t2\t200\t0:108 50:99\n"
				+ "l\t3\t20\t\n"
				+ "d\t5\t50\t50:106\n";

		List<ProsodyPhoneme> result = Utilities.getProsodyPhonemes(phonemes, trace);

		assertEquals(9, result.size());

		ProsodyPhoneme h = result.get(0);
		assertEquals("h", h.getName());
		assertEquals(62, h.getDuration());
		assertEquals(6, h.getType());
		assertTrue(h.isWordStart());
		assertTrue(h.getFrequencies().isEmpty());

		ProsodyPhoneme oU = result.get(3);
		assertEquals("oU", oU.getName());
		assertEquals(4, oU.getStress());
		assertFalse(oU.isWordStart());
		Map<Integer, Integer> pitch = oU.getFrequencies();
		assertEquals(Integer.valueOf(119), pitch.get(0));
		assertEquals(Integer.valueOf(114), pitch.get(50));

		ProsodyPhoneme pause = result.get(4);
		assertEquals("_: ", pause.getName());
		assertEquals(0, pause.getType());
		assertTrue(pause.isWordStart());

		ProsodyPhoneme w = result.get(5);
		assertTrue(w.isWordStart());

		ProsodyPhoneme stressed3 = result.get(6);
		assertEquals("3:", stressed3.getName());
		assertEquals(4, stressed3.getStress());
		assertFalse(stressed3.isWordStart());
	}

	@Test
	public void skipsMissingTraceAndMalformedPitchPairs() {
		assertTrue(Utilities.getProsodyPhonemes("@", "").isEmpty());
		assertTrue(Utilities.getProsodyPhonemes("@", null).isEmpty());

		List<ProsodyPhoneme> result = Utilities.getProsodyPhonemes("a",
				"a\t2\t100\tbad 10:notanumber 20:120\n");
		assertEquals(1, result.size());
		assertEquals(Integer.valueOf(120), result.get(0).getFrequencies().get(20));
	}

	@Test
	public void legacyProsodyDataStillWorks() {
		List<ProsodyPhoneme> result = Utilities.getProsodyData("a\t120\t0 100 50 110\n_:\t80\n");
		assertEquals(2, result.size());
		assertEquals("a", result.get(0).getName());
		assertEquals(Integer.valueOf(110), result.get(0).getFrequencies().get(50));
		assertEquals("_:", result.get(1).getName());
	}
}
