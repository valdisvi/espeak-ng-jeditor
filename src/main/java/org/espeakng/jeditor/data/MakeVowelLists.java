package org.espeakng.jeditor.data;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates vowel chart data from the compiled phoneme data, mirroring
 * espeakedit's {@code MakeVowelLists()}. It reads {@code compile_prog_log}
 * written by the phoneme compiler together with the compiled {@code phontab},
 * {@code phonindex} and {@code phondata} files, locates the FMT instructions of
 * every vowel program and extracts the first/last formant frequencies of the
 * referenced spectral sequence.
 */
public final class MakeVowelLists {

	private static final int PH_VOWEL = 2;

	private MakeVowelLists() {
	}

	public static final class Result {
		public final List<File> chartFiles = new ArrayList<>();
		public final Map<String, List<Vowel>> charts = new LinkedHashMap<>();

		public File chartFor(String language) {
			if (language != null) {
				File direct = null;
				for (Map.Entry<String, List<Vowel>> entry : charts.entrySet()) {
					if (entry.getKey().equals(language)) {
						direct = new File(lastDirectory, entry.getKey());
						break;
					}
				}
				if (direct != null && direct.isFile())
					return direct;
			}
			return chartFiles.isEmpty() ? null : chartFiles.get(0);
		}

		private File lastDirectory;
	}

	private static final class PhonemeTab {
		String mnemonic;
		int program;
		int code;
		int type;
	}

	private static final class Table {
		String name;
		int includes;
		final Map<Integer, PhonemeTab> local = new LinkedHashMap<>();
	}

	/**
	 * Compiles vowel chart data files into {@code <sourceDir>/vowelcharts}.
	 *
	 * @param dataDir   directory containing compiled phontab/phonindex/phondata
	 * @param sourceDir directory containing compile_prog_log (phsource)
	 * @return generated charts by phoneme table name
	 */
	public static Result makeVowelLists(File dataDir, File sourceDir) throws IOException {
		Result result = new Result();
		File progLog = new File(sourceDir, "compile_prog_log");
		if (!progLog.isFile())
			throw new IOException("Can't read 'compile_prog_log'");
		File phontabFile = new File(dataDir, "phontab");
		File phonindexFile = new File(dataDir, "phonindex");
		File phondataFile = new File(dataDir, "phondata");
		if (!phontabFile.isFile() || !phonindexFile.isFile() || !phondataFile.isFile())
			throw new IOException("Can't read compiled phoneme data in " + dataDir);

		List<Table> tables = parsePhontab(Files.readAllBytes(phontabFile.toPath()));
		Map<Integer, Integer> progLengths = parseProgLog(Files.readAllBytes(progLog.toPath()));
		short[] phonindex = toShortsLittleEndian(Files.readAllBytes(phonindexFile.toPath()));
		byte[] phondata = Files.readAllBytes(phondataFile.toPath());

		File outputDir = new File(sourceDir, "vowelcharts");
		if (!outputDir.exists() && !outputDir.mkdirs())
			throw new IOException("Can't create directory: " + outputDir.getPath());
		result.lastDirectory = outputDir;

		for (int tableIndex = 0; tableIndex < tables.size(); tableIndex++) {
			Table table = tables.get(tableIndex);
			Map<Integer, PhonemeTab> full = new LinkedHashMap<>();
			collectTable(tables, tableIndex, full);

			List<Vowel> vowels = new ArrayList<>();
			StringBuilder content = new StringBuilder();

			for (PhonemeTab phoneme : full.values()) {
				if (phoneme == null || phoneme.type != PH_VOWEL || phoneme.program == 0
						|| phoneme.mnemonic == null || phoneme.mnemonic.isEmpty())
					continue;
				Integer length = progLengths.get(phoneme.program);
				if (length == null)
					continue;

				List<Integer> fmtAddresses = findVowelFmt(phoneme.program, length, phonindex);
				for (int fmtIndex = 0; fmtIndex < fmtAddresses.size(); fmtIndex++) {
					int address = fmtAddresses.get(fmtIndex);
					int[] first = readFrameFormants(phondata, address, 1);
					if (first == null)
						continue;
					int frames = phondata.length > address + 2 ? phondata[address + 2] & 0xff : 0;
					if (frames < 2)
						continue;
					int[] last = readFrameFormants(phondata, address, frames - 1);
					if (last == null)
						last = first;

					int colour = (fmtAddresses.size() - fmtIndex == 1) ? 0 : 1;
					String line = String.format("%s\t %d %3d %4d %4d   %3d %4d %4d\n",
							phoneme.mnemonic, colour, first[0], first[1], first[2],
							last[0], last[1], last[2]);
					content.append(line);
					vowels.add(new Vowel(phoneme.mnemonic, colour, first[0], first[1],
							first[2], last[0], last[1], last[2]));
				}
			}

			if (content.length() == 0)
				continue;

			File chartFile = new File(outputDir, table.name);
			try (Writer writer = new BufferedWriter(new OutputStreamWriter(
					new FileOutputStream(chartFile), StandardCharsets.UTF_8))) {
				writer.write(content.toString());
			}
			result.chartFiles.add(chartFile);
			result.charts.put(table.name, vowels);
		}
		return result;
	}

	private static List<Table> parsePhontab(byte[] data) {
		List<Table> tables = new ArrayList<>();
		if (data.length < 4)
			return tables;
		int tableCount = data[0] & 0xff;
		int offset = 4;
		for (int t = 0; t < tableCount && offset + 4 <= data.length; t++) {
			int count = data[offset] & 0xff;
			int includes = data[offset + 1] & 0xff;
			offset += 4;
			if (offset + 32 > data.length)
				break;
			int end = offset;
			while (end < offset + 32 && data[end] != 0)
				end++;
			Table table = new Table();
			table.name = new String(data, offset, end - offset, StandardCharsets.UTF_8);
			table.includes = includes;
			offset += 32;

			for (int i = 0; i < count && offset + 16 <= data.length; i++) {
				ByteBuffer buffer = ByteBuffer.wrap(data, offset, 16)
						.order(ByteOrder.LITTLE_ENDIAN);
				int mnemonic = buffer.getInt();
				buffer.getInt(); // phflags
				int program = buffer.getShort() & 0xffff;
				int code = buffer.get() & 0xff;
				int type = buffer.get() & 0xff;
				offset += 16;

				if (code == 0)
					continue;
				PhonemeTab phoneme = new PhonemeTab();
				byte[] mn = {
						(byte) (mnemonic & 0xff),
						(byte) ((mnemonic >> 8) & 0xff),
						(byte) ((mnemonic >> 16) & 0xff),
						(byte) ((mnemonic >> 24) & 0xff)
				};
				int len = 0;
				while (len < 4 && mn[len] != 0)
					len++;
				phoneme.mnemonic = new String(mn, 0, len, StandardCharsets.UTF_8);
				phoneme.program = program;
				phoneme.code = code;
				phoneme.type = type;
				table.local.put(code, phoneme);
			}
			tables.add(table);
		}
		return tables;
	}

	private static void collectTable(List<Table> tables, int tableIndex,
			Map<Integer, PhonemeTab> destination) {
		if (tableIndex < 0 || tableIndex >= tables.size())
			return;
		Table table = tables.get(tableIndex);
		if (table.includes > 0)
			collectTable(tables, table.includes - 1, destination);
		destination.putAll(table.local);
	}

	private static Map<Integer, Integer> parseProgLog(byte[] data) {
		Map<Integer, Integer> result = new HashMap<>();
		for (int offset = 0; offset + 8 <= data.length; offset += 8) {
			ByteBuffer buffer = ByteBuffer.wrap(data, offset, 8)
					.order(ByteOrder.LITTLE_ENDIAN);
			int address = buffer.getInt();
			int length = buffer.getInt();
			result.put(address, length);
		}
		return result;
	}

	private static short[] toShortsLittleEndian(byte[] data) {
		short[] result = new short[data.length / 2];
		ByteBuffer buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
		for (int i = 0; i < result.length; i++)
			result[i] = buffer.getShort();
		return result;
	}

	private static int numInstnWords(short[] prog, int index) {
		int instn = prog[index] & 0xffff;
		int instnType = instn >> 12;
		int n;
		int[] nWords = { 0, 1, 0, 0, 1, 1, 0, 1, 1, 2, 4, 0, 0, 0, 0, 0 };
		if ((n = nWords[instnType]) > 0)
			return n;
		switch (instnType) {
		case 0:
			if (((instn & 0xf00) >> 8) == 0x0d) { // i_IPA_NAME
				return ((instn & 0xff) + 1) / 2 + 1;
			}
			return 1;
		case 6: {
			int type2 = (instn & 0xf00) >> 9;
			if (type2 == 5 || type2 == 6)
				return 12;
			return 1;
		}
		case 2:
		case 3:
			n = instn & 0x0f00;
			if (n == 0x600 || n == 0x0d00)
				return 2;
			return 1;
		default:
			if (index + 2 >= prog.length)
				return 2;
			int instn2 = prog[index + 2] & 0xffff;
			if ((instn2 >> 12) == 0xf)
				return 4;
			if (instn2 == 0x0002) // INSTN_CONTINUE
				return 3;
			return 2;
		}
	}

	private static List<Integer> findVowelFmt(int progStart, int length, short[] phonindex) {
		List<Integer> addresses = new ArrayList<>();
		int progEnd = progStart + length;
		for (int prog = progStart; prog < progEnd && prog < phonindex.length;) {
			int instn = phonindex[prog] & 0xffff;
			if ((instn >> 12) == 11 && prog + 1 < phonindex.length) {
				int addr = ((instn & 0xf) << 18) + ((phonindex[prog + 1] & 0xffff) << 2);
				addresses.add(addr);
			}
			int step = numInstnWords(phonindex, prog);
			if (step <= 0)
				step = 1;
			prog += step;
		}
		return addresses;
	}

	/**
	 * Reads ffreq[1..3] of frame {@code frameIndex} from the SPECT_SEQ at
	 * {@code address} in phondata.
	 */
	private static int[] readFrameFormants(byte[] phondata, int address, int frameIndex) {
		if (address < 0 || address + 4 > phondata.length)
			return null;
		int frames = phondata[address + 2] & 0xff;
		if (frameIndex < 0 || frameIndex >= frames)
			return null;

		int firstFrameFlags = readU16(phondata, address + 4);
		boolean klatt = (firstFrameFlags & 0x01) != 0; // FRFLAG_KLATT
		int frameSize = klatt ? 64 : 44;
		int frameOffset = address + 4 + frameIndex * frameSize;
		if (frameOffset + 16 > phondata.length)
			return null;

		int f1 = readU16(phondata, frameOffset + 4) & 0xffff;
		int f2 = readU16(phondata, frameOffset + 6) & 0xffff;
		int f3 = readU16(phondata, frameOffset + 8) & 0xffff;
		return new int[] { f1, f2, f3 };
	}

	private static int readU16(byte[] data, int offset) {
		if (offset < 0 || offset + 2 > data.length)
			return 0;
		return (data[offset] & 0xff) | ((data[offset + 1] & 0xff) << 8);
	}
}
