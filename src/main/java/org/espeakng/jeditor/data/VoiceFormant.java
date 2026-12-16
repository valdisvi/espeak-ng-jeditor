package org.espeakng.jeditor.data;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.espeakng.jeditor.jni.Peak_t;

/**
 * Formant scaling from a voice definition file, used by F10 ("Apply the
 * formant adjustments from a voice file"). This follows espeakedit's
 * {@code VoiceReset()} defaults and {@code VoiceFormant()} /LoadVoice()
 * parsing, and {@code SpectFrame::ApplyVoiceMods()}.
 */
public class VoiceFormant {

	private static final int N_PEAKS = 9;

	// VoiceReset() defaults from espeakedit's voices.cpp.
	private static final int[] DEFAULT_HEIGHTS = { 130, 128, 120, 116, 100, 100, 128, 128, 128 };
	private static final int[] DEFAULT_WIDTHS = { 140, 128, 128, 160, 171, 171, 128, 128, 128 };

	public final int[] freq = new int[N_PEAKS];
	public final int[] height = new int[N_PEAKS];
	public final int[] width = new int[N_PEAKS];

	public VoiceFormant() {
		for (int pk = 0; pk < N_PEAKS; pk++) {
			freq[pk] = 256;
			height[pk] = DEFAULT_HEIGHTS[pk] * 2;
			width[pk] = DEFAULT_WIDTHS[pk] * 2;
		}
	}

	/**
	 * Parses a voice file for {@code formant} directives. Missing or
	 * unreadable files produce a VoiceFormant with the default values.
	 */
	public static VoiceFormant loadVoice(File file) throws IOException {
		VoiceFormant adjustment = new VoiceFormant();
		if (file == null || !file.isFile())
			throw new IOException("Can't read voice: " + (file == null ? "" : file.getPath()));

		List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
		for (String raw : lines) {
			String line = raw;
			int comment = line.indexOf("//");
			if (comment >= 0)
				line = line.substring(0, comment);
			line = line.trim();
			if (line.isEmpty())
				continue;

			String[] tokens = line.split("\\s+");
			if (!"formant".equalsIgnoreCase(tokens[0]))
				continue;
			if (tokens.length < 3)
				continue;

			int formant;
			int freqPct = 100;
			int heightPct = 100;
			int widthPct = 100;
			try {
				formant = Integer.parseInt(tokens[1]);
				if (tokens.length > 2)
					freqPct = Integer.parseInt(tokens[2]);
				if (tokens.length > 3)
					heightPct = Integer.parseInt(tokens[3]);
				if (tokens.length > 4)
					widthPct = Integer.parseInt(tokens[4]);
			} catch (NumberFormatException e) {
				continue;
			}

			if (formant < 0 || formant > 8)
				continue;

			if (freqPct >= 0)
				adjustment.freq[formant] = (int) (freqPct * 2.56001);
			if (heightPct >= 0)
				adjustment.height[formant] = (int) (heightPct * 2.56001);
			if (widthPct >= 0)
				adjustment.width[formant] = (int) (widthPct * 2.56001);
		}
		return adjustment;
	}

	/**
	 * Applies the formant adjustments to a frame, matching
	 * {@code SpectFrame::ApplyVoiceMods()}.
	 */
	public void applyVoiceMods(SpectFrameModel frame) {
		if (frame == null || frame.peaks == null)
			return;
		for (int pk = 0; pk < N_PEAKS && pk < frame.peaks.length; pk++) {
			Peak_t peak = frame.peaks[pk];
			if (peak == null)
				continue;
			peak.pkfreq = (short) ((peak.pkfreq * freq[pk]) / 256);
			peak.pkheight = (short) ((peak.pkheight * height[pk]) / 256);
			peak.pkwidth = (short) ((peak.pkwidth * width[pk]) / 256);
			peak.pkright = (short) ((peak.pkright * width[pk]) / 256);
		}
	}
}
