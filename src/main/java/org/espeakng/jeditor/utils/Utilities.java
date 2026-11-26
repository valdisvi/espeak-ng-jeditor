package org.espeakng.jeditor.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.espeakng.jeditor.data.ProsodyPhoneme;

public class Utilities {

	private Utilities() {
		throw new IllegalStateException("Utility class");
	}

	/**
	 * Parses the MBROLA style trace returned by
	 * {@code ESpeakService.getProsodyData()}. Kept for compatibility with the
	 * old {@code espeak-ng --pho} output.
	 */
	public static List<ProsodyPhoneme> getProsodyData(String data) {
		String[] dataRow = data.split("\\n");
		ArrayList<ProsodyPhoneme> prosodyPhonemes = new ArrayList<>();

		for (int i = 0; i < dataRow.length; i++) {
			String[] tempData = dataRow[i].split("\\t");

			if (tempData.length == 0 || tempData[0].equals("_")) continue;

			if (tempData.length == 2)
				prosodyPhonemes.add(new ProsodyPhoneme(tempData[0], Integer.parseInt(tempData[1])));

			if (tempData.length == 3) {
				String[] pitchData = tempData[2].split("\\s+");

				Map<Integer, Integer> frequencies = new TreeMap<>();
				for (int j = pitchData[0].isEmpty() ? 1 : 0; j + 1 < pitchData.length; j += 2) {
					frequencies.put(Integer.parseInt(pitchData[j]), Integer.parseInt(pitchData[j + 1]));
				}

				prosodyPhonemes.add(new ProsodyPhoneme(tempData[0], Integer.parseInt(tempData[1]), frequencies));
			}
		}

		return prosodyPhonemes;
	}

	/**
	 * Parses the trace returned by
	 * {@link org.espeakng.jeditor.jni.ESpeakService#getProsodyTrace(String, String, String)}
	 * and enriches it with the stress and word-boundary information which is
	 * only present in the translated phoneme string.
	 *
	 * <p>Each trace line has the form
	 * {@code name<TAB>type<TAB>duration<TAB>percent:pitch ...}. The translated
	 * phoneme string is walked in lock-step with the trace so that stress marks
	 * ({@code '} and {@code ,}) and spaces can be attached to the right
	 * phoneme.</p>
	 *
	 * @param translatedPhonemes output of {@code nativeTextToPhonemes}, may be null
	 * @param trace              native prosody trace, may be null
	 * @return parsed phonemes in speaking order, never null
	 */
	public static List<ProsodyPhoneme> getProsodyPhonemes(String translatedPhonemes, String trace) {
		List<ProsodyPhoneme> result = new ArrayList<>();
		if (trace == null || trace.isEmpty())
			return result;

		PhonemeCursor cursor = new PhonemeCursor(translatedPhonemes == null ? "" : translatedPhonemes);

		for (String line : trace.split("\\n")) {
			if (line.isEmpty())
				continue;

			String[] columns = line.split("\\t", -1);
			if (columns.length < 3)
				continue;

			String name = columns[0];
			int type = parseInt(columns[1], ProsodyPhoneme.TYPE_UNKNOWN);
			int duration = parseInt(columns[2], 0);
			Map<Integer, Integer> frequencies = parsePitch(columns.length > 3 ? columns[3] : "");

			PhonemeCursor.Match match = cursor.advance(name);
			result.add(new ProsodyPhoneme(name, duration, frequencies, type, match.stress, match.wordStart));
		}

		return result;
	}

	private static Map<Integer, Integer> parsePitch(String pitchText) {
		Map<Integer, Integer> frequencies = new TreeMap<>();
		String trimmed = pitchText.trim();
		if (trimmed.isEmpty())
			return frequencies;

		for (String pair : trimmed.split("\\s+")) {
			int separator = pair.indexOf(':');
			if (separator <= 0 || separator == pair.length() - 1)
				continue;
			try {
				frequencies.put(Integer.parseInt(pair.substring(0, separator)),
						Integer.parseInt(pair.substring(separator + 1)));
			} catch (NumberFormatException e) {
				// Ignore malformed trace pairs instead of losing the whole graph.
			}
		}
		return frequencies;
	}

	private static int parseInt(String value, int fallback) {
		try {
			return Integer.parseInt(value.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	/**
	 * Walks the translated phoneme string and returns stress/word flags for
	 * each phoneme reported by the native trace. Pause phonemes are present in
	 * the trace but not in the translated string, so they are handled without
	 * advancing the cursor.
	 */
	private static final class PhonemeCursor {
		private final String text;
		private int position;
		private int pendingStress;
		private boolean pendingWord;
		private boolean first = true;

		private PhonemeCursor(String text) {
			this.text = text;
		}

		private Match advance(String name) {
			if (name.startsWith("_")) {
				// Pause entries are not part of the phoneme string. They still
				// separate words in the graph.
				pendingWord = true;
				return new Match(ProsodyPhoneme.STRESS_NONE, true);
			}

			int scan = position;
			int stress = pendingStress;
			boolean word = pendingWord;

			while (scan < text.length()) {
				char c = text.charAt(scan);
				if (Character.isWhitespace(c)) {
					word = true;
					scan++;
					continue;
				}
				if (c == '\'' || c == ',') {
					stress = (c == '\'') ? 4 : 2;
					scan++;
					continue;
				}
				break;
			}

			if (text.startsWith(name, scan)) {
				position = scan + name.length();
				boolean wordStart = word || first;
				pendingStress = ProsodyPhoneme.STRESS_NONE;
				pendingWord = false;
				first = false;
				return new Match(stress, wordStart);
			}

			// Unknown token (for example a different phoneme set). Do not
			// consume anything, but still let the next entry try to match.
			pendingStress = ProsodyPhoneme.STRESS_NONE;
			pendingWord = false;
			return new Match(stress, word || first);
		}

		private static final class Match {
			private final int stress;
			private final boolean wordStart;

			private Match(int stress, boolean wordStart) {
				this.stress = stress;
				this.wordStart = wordStart;
			}
		}
	}

}
