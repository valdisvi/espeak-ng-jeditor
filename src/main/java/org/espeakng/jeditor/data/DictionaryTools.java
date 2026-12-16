package org.espeakng.jeditor.data;

import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Dictionary source file utilities ported from espeakedit's extras.cpp:
 * Layout rules ({@code DictionaryFormat}), Sort rules
 * ({@code DictionarySort}) and Convert file to UTF-8
 * ({@code ConvertToUtf8}).
 */
public final class DictionaryTools {

	private DictionaryTools() {
	}

	/** Returns the {@code *_rules.txt} or {@code *_rules} file for a dictionary. */
	public static File findRulesFile(File dictSource, String dictionaryName) {
		if (dictSource == null || dictionaryName == null || dictionaryName.isEmpty())
			return null;
		File withTxt = new File(dictSource, dictionaryName + "_rules.txt");
		if (withTxt.isFile())
			return withTxt;
		File plain = new File(dictSource, dictionaryName + "_rules");
		if (plain.isFile())
			return plain;
		return withTxt;
	}

	/**
	 * Sorts the rules between {@code //sort} and {@code //endsort} markers,
	 * writing {@code <dict>_rules_sorted} (the input file is not modified).
	 *
	 * @return number of sorted sections
	 */
	public static int sortRules(File dictSource, String dictionaryName, List<File> written)
			throws IOException {
		File input = findRulesFile(dictSource, dictionaryName);
		if (input == null || !input.isFile())
			throw new IOException("Can't open rules file: "
					+ (input == null ? dictionaryName : input.getPath()));

		File output = new File(dictSource, dictionaryName + "_rules_sorted");
		written.add(output);

		// ISO-8859-1 maps every byte to one char, preserving the byte-wise
		// comparison semantics of the C implementation.
		String content = new String(Files.readAllBytes(input.toPath()),
				StandardCharsets.ISO_8859_1);
		List<String> lines = splitLinesWithEndings(content);

		List<String> sortList = new ArrayList<>();
		List<String> outLines = new ArrayList<>();
		boolean sorting = false;
		int sortCount = 0;

		for (String line : lines) {
			if (line.startsWith("//endsort")) {
				sortCount++;
				sorting = false;
				sortList.sort(new Comparator<String>() {
					@Override
					public int compare(String a, String b) {
						int aSep = a.indexOf('\0');
						int bSep = b.indexOf('\0');
						String ka = aSep >= 0 ? a.substring(0, aSep) : a;
						String kb = bSep >= 0 ? b.substring(0, bSep) : b;
						int cmp = ka.compareTo(kb);
						if (cmp != 0)
							return cmp;
						String la = aSep >= 0 ? a.substring(aSep + 1) : "";
						String lb = bSep >= 0 ? b.substring(bSep + 1) : "";
						return la.compareTo(lb);
					}
				});
				for (String entry : sortList) {
					int sep = entry.indexOf('\0');
					outLines.add(sep >= 0 ? entry.substring(sep + 1) : entry);
				}
				sortList.clear();
			}

			if (!sorting) {
				if (line.startsWith("//sort")) {
					sorting = true;
					sortList.clear();
				}
				outLines.add(line);
				continue;
			}

			String key = makeSortKey(line);
			sortList.add(key + "\0" + line);
		}

		StringBuilder builder = new StringBuilder();
		for (String out : outLines)
			builder.append(out);
		Files.write(output.toPath(), builder.toString().getBytes(StandardCharsets.ISO_8859_1));

		if (sorting)
			throw new IOException("Missing //endsort");
		return sortCount;
	}

	private static String makeSortKey(String line) {
		int lineLen = line.length();
		int comment = line.indexOf("//");
		int pEnd = comment >= 0 ? comment : lineLen;
		int p = 0;
		while (p < lineLen && (line.charAt(p) == ' ' || line.charAt(p) == '\t'))
			p++;
		if (p < lineLen && line.charAt(p) == '?') {
			while (p < lineLen && !isSpace(line.charAt(p)))
				p++;
		}
		int pPre = p;
		while (p < pEnd) {
			if (line.charAt(p) == ')') {
				pPre = p + 1;
				break;
			}
			p++;
		}
		p = pPre;
		while (p < lineLen && (line.charAt(p) == ' ' || line.charAt(p) == '\t'))
			p++;
		StringBuilder key = new StringBuilder();
		while (p < lineLen && !isSpace(line.charAt(p)))
			key.append(line.charAt(p++));
		while (p < lineLen && (line.charAt(p) == ' ' || line.charAt(p) == '\t'))
			p++;
		if (p < lineLen && line.charAt(p) == '(') {
			p++;
			while (p < lineLen && p < pEnd && !isSpace(line.charAt(p)))
				key.append(line.charAt(p++));
		}
		return key.toString();
	}

	/**
	 * Formats {@code <dict>_rules} in place, matching
	 * {@code DictionaryFormat()}. Returns the formatted input file.
	 */
	public static File formatRules(File dictSource, String dictionaryName) throws IOException {
		File input = findRulesFile(dictSource, dictionaryName);
		if (input == null || !input.isFile())
			throw new IOException("Can't open rules file: "
					+ (input == null ? dictionaryName : input.getPath()));

		File output = new File(dictSource, dictionaryName + "_rules_formatted");
		String content = new String(Files.readAllBytes(input.toPath()), StandardCharsets.UTF_8);
		String[] rawLines = content.split("\n", -1);
		// A trailing newline produces an extra empty element; skip it.
		int lineCount = rawLines.length;
		if (lineCount > 0 && rawLines[lineCount - 1].isEmpty())
			lineCount--;

		final int tab1 = 8;
		final int tab2 = 18;
		final int tab3 = 28;

		StringBuilder result = new StringBuilder();
		int formattingState = 0;
		int nMatch = 0;

		for (int lineIndex = 0; lineIndex < lineCount; lineIndex++) {
			String buf = rawLines[lineIndex];
			int end = buf.length() - 1;
			while (end >= 0 && (buf.charAt(end) == '\n' || buf.charAt(end) == ' '
					|| buf.charAt(end) == '\t'))
				end--;
			buf = buf.substring(0, end + 1);

			int pStart = 0;
			while (pStart < buf.length()
					&& (buf.charAt(pStart) == ' ' || buf.charAt(pStart) == '\t'))
				pStart++;
			boolean comment = buf.startsWith("//", pStart);

			String conditional = "";
			if (pStart < buf.length() && buf.charAt(pStart) == '?') {
				int cs = pStart;
				while (cs < buf.length() && !isSpace(buf.charAt(cs)))
					cs++;
				conditional = buf.substring(pStart, cs);
				pStart = cs;
				while (pStart < buf.length()
						&& (buf.charAt(pStart) == ' ' || buf.charAt(pStart) == '\t'))
					pStart++;
			}

			if (buf.startsWith("."))
				formattingState = 0;
			if (buf.startsWith(".group", pStart)) {
				formattingState = 2;
				if (nMatch > 0)
					result.append('\n');
			}
			nMatch = 0;

			if (formattingState == 1 && !comment) {
				int[] pwc = buf.substring(pStart).codePoints().toArray();
				int len = pwc.length;
				int[] bufw = pwc;

				int pw = 0;
				while (pw < len && bufw[pw] != ')' && bufw[pw] != 0 && !isSpace(at(bufw, pw)))
					pw++;

				int nPre = 0;
				int nPost = 0;
				int nPhonemes = 0;
				int nSpaces = 0;
				if (pw < len && bufw[pw] != 0)
					nSpaces = tab1;
				if (pw < len && bufw[pw] == ')') {
					nPre = pw + 1;
					nSpaces = tab1 - nPre - 1;
					pw++;
					while (pw < len && isSpace(at(bufw, pw)))
						pw++;
				} else {
					pw = 0;
				}

				int pwMatch = pw;
				while (pw < len) {
					int c = at(bufw, pw);
					if (c == ' ' || c == '\t' || c == '(' || c == 0)
						break;
					pw++;
				}
				nMatch = pw - pwMatch;

				while (pw < len && isSpace(at(bufw, pw)))
					pw++;

				int pwPost = 0;
				int nPostLen = 0;
				if (pw < len && at(bufw, pw) == '(') {
					pwPost = pw;
					while (pw < len) {
						int c = at(bufw, pw);
						if (c == ' ' || c == '\t' || c == 0)
							break;
						pw++;
					}
					nPostLen = pw - pwPost;
					while (pw < len && isSpace(at(bufw, pw)))
						pw++;
				}

				int pwPhonemes = 0;
				int nPhonemesLen = 0;
				if (pw < len && !(at(bufw, pw) == '/' && pw + 1 < len && at(bufw, pw + 1) == '/')) {
					pwPhonemes = pw;
					while (pw < len) {
						int c = at(bufw, pw);
						if (c == ' ' || c == '\t' || c == 0)
							break;
						pw++;
					}
					nPhonemesLen = pw - pwPhonemes;
					while (pw < len && isSpace(at(bufw, pw)))
						pw++;
				}

				StringBuilder out = new StringBuilder();
				int nOut = 0;
				if (!conditional.isEmpty()) {
					for (int i = 0; i < conditional.length(); i++) {
						out.append(conditional.charAt(i));
						nSpaces--;
					}
					out.append(' ');
					nSpaces--;
				}
				while (nSpaces-- > 0)
					out.append(' ');
				if (nPre > 0) {
					for (int i = 0; i < nPre; i++)
						out.appendCodePoint(bufw[i]);
					out.append(' ');
				}
				if (nMatch > 0) {
					for (int i = 0; i < nMatch; i++)
						out.appendCodePoint(bufw[pwMatch + i]);
					out.append(' ');
				}
				nPost = nPostLen;
				if (nPost > 0) {
					for (int i = 0; i < nPost; i++)
						out.appendCodePoint(bufw[pwPost + i]);
					out.append(' ');
					nPost++;
				}

				nOut = tab1 + nMatch + nPost;
				if (nPre >= tab1)
					nOut += (nPre - tab1 + 1);

				nPhonemes = nPhonemesLen;
				if (nPhonemes > 0) {
					nSpaces = tab2 - nOut;
					while (nSpaces-- > 0) {
						out.append(' ');
						nOut++;
					}
					for (int i = 0; i < nPhonemes; i++)
						out.appendCodePoint(bufw[pwPhonemes + i]);
				}

				if (pw < len) {
					out.append(' ');
					nPhonemes++;
					nSpaces = tab3 - (nOut + nPhonemes);
					while (nSpaces-- > 0)
						out.append(' ');
					for (int i = pw; i < len; i++)
						out.appendCodePoint(bufw[i]);
				}
				buf = out.toString();
			}

			if (formattingState > 1)
				formattingState--;

			result.append(buf).append('\n');
		}

		try (Writer writer = new BufferedWriter(new OutputStreamWriter(
				new FileOutputStream(output), StandardCharsets.UTF_8))) {
			writer.write(result.toString());
		}

		if (!input.delete() || !output.renameTo(input))
			throw new IOException("Failed to rename: " + output.getPath());
		return input;
	}

	private static int at(int[] data, int index) {
		return data[index];
	}

	/**
	 * Converts a file from the 8-bit charset of the given language to UTF-8,
	 * writing {@code <input>_1}. Bytes below 0xA0 are copied unchanged;
	 * bytes 0xA0..0xFF are mapped according to the language's charset, like
	 * {@code ConvertToUtf8()} in espeakedit.
	 */
	public static File convertToUtf8(File input, String language) throws IOException {
		if (input == null || !input.isFile())
			throw new IOException("Can't read file: " + (input == null ? "" : input.getPath()));

		byte[] bytes = Files.readAllBytes(input.toPath());
		Charset charset = charsetForLanguage(language);
		int[] map = new int[256];
		for (int b = 0; b < 256; b++) {
			if (b < 0xa0) {
				map[b] = b;
			} else {
				String decoded = new String(new byte[] { (byte) b }, charset);
				int cp = decoded.isEmpty() ? '\uFFFD' : decoded.codePointAt(0);
				if (cp == '\uFFFD' && charset != StandardCharsets.ISO_8859_1) {
					decoded = new String(new byte[] { (byte) b }, StandardCharsets.ISO_8859_1);
					cp = decoded.codePointAt(0);
				}
				map[b] = cp;
			}
		}

		ByteArrayOutputStream out = new ByteArrayOutputStream(bytes.length * 2);
		for (byte raw : bytes) {
			int cp = map[raw & 0xff];
			writeUtf8(out, cp);
		}

		File output = new File(input.getPath() + "_1");
		Files.write(output.toPath(), out.toByteArray());
		return output;
	}

	private static Charset charsetForLanguage(String language) {
		String lang = language == null ? "" : language.toLowerCase();
		int slash = lang.lastIndexOf('/');
		if (slash >= 0)
			lang = lang.substring(slash + 1);
		int sep = lang.indexOf('-');
		if (sep < 0)
			sep = lang.indexOf('_');
		if (sep > 0)
			lang = lang.substring(0, sep);
		if (sep == 0)
			lang = lang.substring(1);

		String charsetName;
		switch (lang) {
		case "ru":
			charsetName = "KOI8-R";
			break;
		case "bg":
		case "mk":
			charsetName = "ISO-8859-5";
			break;
		case "el":
			charsetName = "ISO-8859-7";
			break;
		case "tr":
		case "az":
		case "ku":
			charsetName = "ISO-8859-9";
			break;
		case "cy":
			charsetName = "ISO-8859-14";
			break;
		case "eo":
		case "mt":
			charsetName = "ISO-8859-3";
			break;
		case "pl":
		case "cs":
		case "sk":
		case "hu":
		case "ro":
		case "hr":
		case "sr":
		case "bs":
		case "sl":
			charsetName = "ISO-8859-2";
			break;
		case "la":
		case "lv":
		case "lt":
		case "et":
			charsetName = "ISO-8859-4";
			break;
		default:
			charsetName = "ISO-8859-1";
		}
		try {
			return Charset.forName(charsetName);
		} catch (Exception e) {
			return StandardCharsets.ISO_8859_1;
		}
	}

	private static void writeUtf8(ByteArrayOutputStream out, int cp) {
		if (cp < 0x80) {
			out.write(cp);
		} else if (cp < 0x800) {
			out.write(0xc0 | (cp >> 6));
			out.write(0x80 | (cp & 0x3f));
		} else if (cp < 0x10000) {
			out.write(0xe0 | (cp >> 12));
			out.write(0x80 | ((cp >> 6) & 0x3f));
			out.write(0x80 | (cp & 0x3f));
		} else {
			out.write(0xf0 | (cp >> 18));
			out.write(0x80 | ((cp >> 12) & 0x3f));
			out.write(0x80 | ((cp >> 6) & 0x3f));
			out.write(0x80 | (cp & 0x3f));
		}
	}

	private static boolean isSpace(int c) {
		return c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == 0x0b || c == '\f';
	}

	private static List<String> splitLinesWithEndings(String content) {
		List<String> lines = new ArrayList<>();
		int start = 0;
		for (int i = 0; i < content.length(); i++) {
			if (content.charAt(i) == '\n') {
				lines.add(content.substring(start, i + 1));
				start = i + 1;
			}
		}
		if (start < content.length())
			lines.add(content.substring(start));
		return lines;
	}
}
