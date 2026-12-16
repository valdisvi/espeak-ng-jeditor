package org.espeakng.jeditor.data;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.espeakng.jeditor.jni.ESpeakService;

/**
 * Tools -&gt; Process Lexicon implementations for Russian, Bulgarian, German
 * and Italian. The reference editor compares its own translation of a word
 * list against lexicon pronunciations/stress marks and writes correction
 * files ({@code ru_listx}, {@code bg_listx}, {@code it_listx},
 * {@code compare_de}).
 *
 * <p>This Java version uses the public eSpeak NG API through JNI to translate
 * each word and derives the stress position from the phoneme trace.</p>
 */
public final class CompareLexicon {

	private CompareLexicon() {
	}

	public static final class Summary {
		public final String message;
		public final File output;

		Summary(String message, File output) {
			this.message = message;
			this.output = output;
		}
	}

	/** Result of analysing one word with eSpeak NG. */
	private static final class Analysis {
		String phonemes = "";
		int stressPos = -1;
		String stressedVowel = "";
		int vowelCount;
		boolean hasStress;
		final List<String> tokenNames = new ArrayList<>();
		final List<Integer> tokenStresses = new ArrayList<>();
	}

	/** Parses eSpeak phonemes and trace to find stress position and vowels. */
	private static Analysis analyze(String word, String language, String dataPath) {
		Analysis analysis = new Analysis();
		if (word == null || word.isEmpty())
			return analysis;

		String phonemes = "";
		String[] lines = ESpeakService.nativeTextToPhonemes(word, language);
		if (lines != null) {
			StringBuilder builder = new StringBuilder();
			for (String line : lines) {
				if (line != null)
					builder.append(line);
			}
			phonemes = builder.toString().replace('\n', ' ').trim();
		}
		analysis.phonemes = phonemes;

		String trace = ESpeakService.getProsodyTrace(word, language, dataPath);
		int pos = 0;
		int stress = 0;
		int vowelIndex = 0;
		for (String line : trace.split("\\n")) {
			if (line.isEmpty())
				continue;
			String[] columns = line.split("\\t", -1);
			if (columns.length < 2)
				continue;
			String name = columns[0];
			int type = parseInt(columns[1], -1);
			boolean germanControl = "_|".equals(name) || "_!".equals(name);
			if (name.isEmpty()
					|| (name.startsWith("_") && !germanControl)
					|| (type == 0 && !germanControl))
				continue;

			int scan = pos;
			while (scan < phonemes.length()) {
				char c = phonemes.charAt(scan);
				if (Character.isWhitespace(c)) {
					scan++;
					continue;
				}
				if (c == '\'' || c == ',') {
					stress = (c == '\'') ? 4 : 3;
					scan++;
					continue;
				}
				break;
			}
			if (phonemes.startsWith(name, scan)) {
				pos = scan + name.length();
			} else {
				int found = phonemes.indexOf(name, scan);
				if (found >= 0)
					pos = found + name.length();
				else {
					pos = scan;
				}
			}

			int tokenStress = stress;
			stress = 0;
			analysis.tokenNames.add(name);
			analysis.tokenStresses.add(tokenStress);

			if (type == 2) { // phVOWEL
				boolean schwaShort = "@-".equals(name);
				boolean skipSchwa = schwaShort
						&& ("ru".equals(language) || "it".equals(language));
				if (!skipSchwa)
					vowelIndex++;
				if (tokenStress > 0 && !skipSchwa) {
					if (!analysis.hasStress || tokenStress >= 4) {
						analysis.hasStress = true;
						analysis.stressPos = vowelIndex;
						analysis.stressedVowel = name;
					}
				}
			}
		}
		analysis.vowelCount = vowelIndex;
		return analysis;
	}

	private static int parseInt(String value, int fallback) {
		try {
			return Integer.parseInt(value.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	public static Summary compareLexicon(String language, File lexiconFile, File dictSource,
			String dataPath) throws IOException {
		if (lexiconFile == null || !lexiconFile.isFile())
			throw new IOException("Can't read lexicon file: "
					+ (lexiconFile == null ? "" : lexiconFile.getPath()));
		if (dictSource == null)
			throw new IOException("Dictionary source directory is not set");
		String lang = language.toLowerCase(Locale.ROOT);
		if ("ru".equals(lang))
			return processRussian(lexiconFile, dictSource, dataPath);
		if ("bg".equals(lang))
			return processBulgarian(lexiconFile, dictSource, dataPath);
		if ("de".equals(lang))
			return processGerman(lexiconFile, dictSource, dataPath);
		if ("it".equals(lang))
			return processItalian(lexiconFile, dictSource, dataPath);
		throw new IOException("Unknown lexicon language: " + language);
	}

	private static final String RU_VOWELS = "аеийоуэюяёѐ";

	private static Summary processRussian(File lexiconFile, File dictSource, String dataPath)
			throws IOException {
		List<String> lines = Files.readAllLines(lexiconFile.toPath(), StandardCharsets.UTF_8);
		File outFile = new File(dictSource, "ru_listx");
		File logFile = new File(dictSource, "ru_log");
		int nWords = 0;
		int nWrong = 0;
		int nErrors = 0;

		StringBuilder out = new StringBuilder();
		StringBuilder log = new StringBuilder();

		for (String raw : lines) {
			String line = raw;
			int comment = line.indexOf("//");
			if (comment >= 0)
				line = line.substring(0, comment);
			int p = 0;
			while (p < line.length() && (line.charAt(p) == ' ' || line.charAt(p) == '\t'))
				p++;
			if (p >= line.length())
				continue;

			StringBuilder word = new StringBuilder();
			int vcount = 0;
			int ruStress = -1;
			while (p < line.length()) {
				char c = line.charAt(p++);
				if (Character.isWhitespace(c))
					break;
				if (RU_VOWELS.indexOf(Character.toLowerCase(c)) >= 0)
					vcount++;
				if (c == '+') {
					ruStress = vcount;
				} else {
					word.append(c);
				}
			}
			if (word.length() == 0)
				continue;

			if (ruStress == -1) {
				while (p < line.length() && (line.charAt(p) == ' ' || line.charAt(p) == '\t'))
					p++;
				if (p < line.length() && line.charAt(p) == '$') {
					int q = p + 1;
					int value = 0;
					boolean digits = false;
					while (q < line.length() && Character.isDigit(line.charAt(q))) {
						value = value * 10 + (line.charAt(q) - '0');
						q++;
						digits = true;
					}
					if (digits)
						ruStress = value;
				}
				if (ruStress == -1) {
					nErrors++;
					log.append(raw).append('\n');
					continue;
				}
			}

			String plain = word.toString();
			Analysis analysis = analyze(plain, "ru", dataPath);
			int vc = analysis.vowelCount;
			nWords++;
			if (ruStress > vc) {
				log.append(plain).append("\t $").append(ruStress)
						.append("\t // ").append(analysis.phonemes).append('\n');
				nErrors++;
			} else if (vc > 1 && ruStress != analysis.stressPos) {
				nWrong++;
				if (ruStress == 0 || ruStress > 7) {
					out.append("// ");
					log.append(plain).append("\t $").append(ruStress)
							.append("\t // ").append(analysis.phonemes).append('\n');
					nErrors++;
				}
				out.append(plain).append("\t\t $").append(ruStress).append('\n');
			}
		}

		write(outFile, out.toString());
		write(logFile, log.toString());
		String message = "Lexicon: Total " + nWords + "  OK " + (nWords - nWrong)
				+ "  fixed " + nWrong + "  errors " + nErrors + " (see ru_log)";
		return new Summary(message, outFile);
	}

	private static final String BG_VOWELS = "аеиоуъэюяѐёѝ";

	private static Summary processBulgarian(File lexiconFile, File dictSource, String dataPath)
			throws IOException {
		List<String> lines = Files.readAllLines(lexiconFile.toPath(), StandardCharsets.UTF_8);
		File outFile = new File(dictSource, "bg_listx");
		int nWords = 0;
		int nOut = 0;
		int nWrong = 0;
		StringBuilder out = new StringBuilder();

		for (String raw : lines) {
			if (raw.isEmpty() || Character.isWhitespace(raw.charAt(0)))
				continue;
			int bound = raw.length();
			int comment = raw.indexOf("//");
			if (comment >= 0)
				bound = comment;

			StringBuilder word = new StringBuilder();
			StringBuilder wordIn = new StringBuilder();
			int vcount = 0;
			int lexStress = 0;
			int nStress = 0;
			int p = 0;
			while (p < bound) {
				int cp = raw.codePointAt(p);
				p += Character.charCount(cp);
				if (Character.isWhitespace(cp))
					break;
				if (cp == 0xfeff)
					continue;
				if (cp == '`')
					cp = '\'';
				int lower = Character.toLowerCase(cp);
				wordIn.appendCodePoint(lower);
				int lowerChar = lower;
				if ((lowerChar >= 0 && BG_VOWELS.indexOf((char) lowerChar) >= 0))
					vcount++;
				if (cp == '\'' || cp == 0x300 || cp == 0x450 || cp == 0x45d) {
					if (cp == '\'')
						lexStress = vcount + 1;
					else
						lexStress = vcount;
					nStress++;
					if (cp == '\'' || cp == 0x300)
						continue;
					if (cp == 0x450)
						cp = 0x435;
					if (cp == 0x45d)
						cp = 0x438;
				}
				word.appendCodePoint(cp);
			}
			if (word.length() == 0)
				continue;
			nWords++;
			String plain = word.toString();
			Analysis analysis = analyze(plain, "bg", dataPath);
			if (nStress > 1)
				nStress = 1;

			if (analysis.vowelCount >= 2
					&& ((lexStress != analysis.stressPos) || (nStress != 1))) {
				boolean done = false;
				if (analysis.vowelCount > 0 && lexStress > 0 && lexStress <= 7
						&& nStress == 1) {
					done = true;
					out.append(plain).append("\t$").append(lexStress).append('\n');
				}
				if (!done) {
					nWrong++;
					out.append("// ").append(plain).append("\t$text ")
							.append(wordIn).append('\n');
				} else {
					nOut++;
				}
			}
		}

		write(outFile, out.toString());
		return new Summary("Lexicon: Input " + nWords + ",  Output " + nOut + ",  $text "
				+ nWrong, outFile);
	}

	private static Summary processGerman(File lexiconFile, File dictSource, String dataPath)
			throws IOException {
		List<String> lines = Files.readAllLines(lexiconFile.toPath(), StandardCharsets.UTF_8);
		File outFile = new File("compare_de");
		int count = 0;
		int matched = 0;
		StringBuilder out = new StringBuilder();
		String vowels = "aeiouyAEIOUY29@";

		for (String raw : lines) {
			String line = raw.trim();
			if (line.isEmpty())
				continue;
			String[] tokens = line.split("\\s+");
			if (tokens.length < 3)
				continue;
			count++;
			String word = tokens[0].toLowerCase(Locale.ROOT);
			String pronounce = tokens[2];

			StringBuilder pronounce2 = new StringBuilder();
			int stress = 0;
			boolean start = true;
			boolean deferStress = false;
			for (int i = 0; i < pronounce.length(); i++) {
				char c = pronounce.charAt(i);
				if (c == '\'') {
					stress = 4;
					continue;
				}
				if (c == ',') {
					stress = 3;
					continue;
				}
				if (c == '|')
					continue;
				if (c == '?' && start)
					continue;
				if (c == '<') {
					if (i + 1 < pronounce.length() && pronounce.charAt(i + 1) == 'i') {
						deferStress = true;
						c = 'I';
						i++;
					}
				}
				start = false;
				if (deferStress) {
					deferStress = false;
				} else if (stress != 0 && vowels.indexOf(c) >= 0) {
					if (stress == 4)
						pronounce2.append('\'');
					if (stress == 3)
						pronounce2.append(',');
					stress = 0;
				}
				pronounce2.append(c);
				if ("eiouy".indexOf(c) >= 0
						&& (i + 1 >= pronounce.length() || pronounce.charAt(i + 1) != ':'))
					pronounce2.append(':');
			}

			Analysis analysis = analyze(word, "de", dataPath);
			String phonemes = decodeGerman(analysis);
			if (phonemes.equals(pronounce2.toString())) {
				matched++;
				continue;
			}
			String phonemes2 = phonemes.replace(",", "");
			if (phonemes2.equals(pronounce2.toString())) {
				matched++;
				continue;
			}
			int wordBytes = word.getBytes(StandardCharsets.UTF_8).length;
			String paddedWord = wordBytes < 8 ? word + "\t" : word;
			out.append(paddedWord).append('\t').append(phonemes).append('\t')
					.append(pronounce2).append('\n');
		}

		write(outFile, out.toString());
		return new Summary("Completed, equal=" + matched + "  different=" + (count - matched),
				outFile);
	}

	/**
	 * Applies the phoneme-name replacements used by espeakedit's
	 * DecodePhonemes2 for German. The native trace gives the exact phoneme
	 * mnemonics, so replacements apply to whole phoneme names (for example
	 * "3" becomes "@r" but "3:" stays "3:").
	 */
	private static String decodeGerman(Analysis analysis) {
		if (analysis.tokenNames.isEmpty())
			return decodeGermanString(analysis.phonemes);
		StringBuilder result = new StringBuilder();
		boolean started = false;
		for (int i = 0; i < analysis.tokenNames.size(); i++) {
			String name = analysis.tokenNames.get(i);
			if ("_|".equals(name) || "_!".equals(name)) {
				if (!started)
					continue; // omit initial glottal stop
				if (i + 1 < analysis.tokenNames.size()
						&& "@-".equals(analysis.tokenNames.get(i + 1)))
					continue; // omit before short schwa
				result.append('?');
				continue;
			}
			started = true;
			int stress = i < analysis.tokenStresses.size()
					? analysis.tokenStresses.get(i) : 0;
			if (stress >= 4)
				result.append('\'');
			else if (stress >= 2)
				result.append(',');
			result.append(replaceGermanPhoneme(name));
		}
		return result.toString();
	}

	private static String replaceGermanPhoneme(String name) {
		if (name == null)
			return "";
		switch (name) {
		case ",":
		case "@-":
			return "";
		case "W":
			return "9";
		case "3":
			return "@r";
		case "y":
			return "Y";
		case "A":
		case "A:":
			return "a:";
		case "*":
			return "r";
		case "_!":
		case "_|":
			return "?";
		case "OI":
			return "OY";
		case "Y:":
			return "2:";
		case "pF":
			return "pf";
		case "E2":
			return "E";
		default:
			return name;
		}
	}

	private static String decodeGermanString(String phonemes) {
		if (phonemes == null)
			return "";
		String value = phonemes.replace("@-", "");
		value = value.replace("_!", "?").replace("_|", "?");
		value = value.replace("Y:", "2:");
		value = value.replace("A:", "a:");
		value = value.replace("OI", "OY");
		value = value.replace("pF", "pf");
		value = value.replace("E2", "E");
		value = value.replace("*", "r");
		value = value.replace("W", "9");
		value = value.replace("3", "@r");
		value = value.replace("y", "Y");
		return value;
	}

	private static String italianStem(String word) {
		String stem = word;
		int len = stem.length();
		String vowels1 = "aeiou";
		String vowels2 = "aeou";
		if (len >= 2) {
			char last = stem.charAt(len - 1);
			char prev = stem.charAt(len - 2);
			if ((last == 'a' && vowels1.indexOf(prev) < 0)
					|| (last == 'o' && vowels2.indexOf(prev) < 0))
				stem = stem.substring(0, len - 1);
		}
		return stem;
	}

	private static final String[] ITALIAN_EXCEPTIONS = { "aì", "eì", "ùa",
			"ùe", "ùi", "ùo", "cìa", "cìo", "cìu", "glì" };

	private static String reduceOpenVowels(String phonemes, boolean all) {
		StringBuilder builder = new StringBuilder(phonemes.length());
		for (int i = 0; i < phonemes.length(); i++) {
			char c = phonemes.charAt(i);
			if ((c == 'E' || c == 'O')
					&& (all || i == 0 || phonemes.charAt(i - 1) != '\''))
				c = Character.toLowerCase(c);
			builder.append(c);
		}
		return builder.toString();
	}

	private static String withoutSecondaryStress(String phonemes) {
		return phonemes.replace(",", "");
	}

	private static String italianSecondPassPhonemes(String phonemes) {
		StringBuilder builder = new StringBuilder(phonemes.length());
		for (int i = 0; i < phonemes.length(); i++) {
			char c = phonemes.charAt(i);
			builder.append(c);
			if (i + 1 < phonemes.length() && phonemes.charAt(i + 1) == ':'
					&& "aeiouEO".indexOf(c) >= 0)
				i++;
			if (builder.length() > 0 && c == '\'')
				builder.setCharAt(builder.length() - 1, ',');
		}
		return builder.toString();
	}

	private static Summary processItalian(File lexiconFile, File dictSource, String dataPath)
			throws IOException {
		List<String> lines = Files.readAllLines(lexiconFile.toPath(), StandardCharsets.UTF_8);
		File listx = new File(dictSource, "it_listx");
		File errorFile = new File(lexiconFile.getParentFile(), "IT_errors");
		int count = 0;
		int matched = 0;
		int listxCount = 0;

		// Pass 1 corrections, exactly as Lexicon_It(1) builds them.
		List<String> pass1 = new ArrayList<>();
		// Pass 2 translations/comparisons and alternate stress entries.
		List<String> altEntries = new ArrayList<>();
		StringBuilder errors = new StringBuilder();

		for (String raw : lines) {
			String line = raw;
			int comment = line.indexOf("//");
			if (comment >= 0)
				line = line.substring(0, comment);
			String[] tokens = line.trim().split("\\s+");
			if (tokens.length < 2)
				continue;
			count++;
			String word = tokens[0];
			String accented = tokens[1];
			String lowerAccented = accented.toLowerCase(Locale.ROOT);
			String wordStem = italianStem(word);

			boolean usePhonemes = false;
			for (String exception : ITALIAN_EXCEPTIONS) {
				if (lowerAccented.contains(exception)) {
					usePhonemes = true;
					wordStem = word;
					break;
				}
			}

			Analysis phon1 = analyze(word, "it", dataPath);
			Analysis phon2 = analyze(lowerAccented, "it", dataPath);
			int stress1 = phon1.hasStress ? phon1.stressPos : 0;
			int stress2 = phon2.hasStress ? phon2.stressPos : 0;
			if (phon2.hasStress && phon2.vowelCount > 0
					&& stress2 == phon2.vowelCount)
				wordStem = word;

			if (usePhonemes) {
				pass1.add(wordStem + "  " + withoutSecondaryStress(phon2.phonemes));
			} else if (stress1 != stress2 && stress1 > 0 && stress2 > 0) {
				pass1.add(wordStem + " $" + stress2);
			}

			// Pass 2 reduces all [E]/[O] to [e]/[o] before comparing.
			String compare1 = reduceOpenVowels(phon1.phonemes, true);
			String compare2 = reduceOpenVowels(phon2.phonemes, true);
			if (compare1.equals(compare2)) {
				matched++;
				String alt = null;
				if (stress1 > 0 && stress2 > 0) {
					if ((phon1.stressedVowel.equals("E") && phon2.stressedVowel.equals("e"))
							|| (phon1.stressedVowel.equals("O") && phon2.stressedVowel.equals("o")))
						alt = " $alt2";
					else if ((phon1.stressedVowel.equals("e") && phon2.stressedVowel.equals("E"))
							|| (phon1.stressedVowel.equals("o") && phon2.stressedVowel.equals("O")))
						alt = " $alt";
				}
				if (alt != null)
					altEntries.add(wordStem + alt);
			} else if (compare1.equals(italianSecondPassPhonemes(compare2))) {
				matched++;
			} else {
				int bytes = word.getBytes(StandardCharsets.UTF_8).length;
				String errorWord = bytes < 8
						? word + "\t\t" + accented + "\t"
						: word + "\t" + accented;
				errors.append(errorWord).append('\t').append(compare1)
						.append('\t').append(compare2).append('\n');
			}
		}

		// Pass 2 merges $alt / $alt2 entries into the pass 1 corrections.
		List<String> merged = new ArrayList<>();
		for (String alt : altEntries) {
			int suffix = alt.lastIndexOf(' ');
			String altWord = suffix > 0 ? alt.substring(0, suffix) : alt;
			String altSuffix = suffix > 0 ? alt.substring(suffix) : "";
			int found = -1;
			int insertAt = merged.size();
			for (int i = 0; i < merged.size(); i++) {
				String entry = merged.get(i);
				String entryWord = firstToken(entry);
				if (entryWord.equals(altWord)) {
					found = i;
					break;
				}
				if (insertAt == merged.size() && entryWord.compareTo(altWord) > 0)
					insertAt = i;
			}
			if (found >= 0) {
				String updated = merged.get(found) + altSuffix;
				if (!updated.equals(merged.get(found)))
					merged.set(found, updated);
			} else {
				merged.add(insertAt, alt);
			}
		}

		List<String> distinct = new ArrayList<>();
		String previous = null;
		for (String entry : merged) {
			if (!entry.equals(previous)) {
				distinct.add(entry);
				listxCount++;
				previous = entry;
			}
		}
		StringBuilder listContent = new StringBuilder();
		for (String entry : distinct)
			listContent.append(entry).append('\n');
		write(listx, listContent.toString());
		write(errorFile, errors.toString());
		return new Summary("Created file 'it_listx', entries=" + listxCount
				+ "  errors=" + (count - matched) + "  total words=" + count, listx);
	}

	private static String firstToken(String entry) {
		int i = 0;
		while (i < entry.length() && !Character.isWhitespace(entry.charAt(i)))
			i++;
		return entry.substring(0, i);
	}

	private static void write(File file, String content) throws IOException {
		if (file.getParentFile() != null && !file.getParentFile().exists())
			file.getParentFile().mkdirs();
		try (Writer writer = new BufferedWriter(new OutputStreamWriter(
				new FileOutputStream(file), StandardCharsets.UTF_8))) {
			writer.write(content);
		}
	}
}
