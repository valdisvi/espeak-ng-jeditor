package org.espeakng.jeditor.data;

import java.io.File;

import org.apache.log4j.Logger;
import org.espeakng.jeditor.jni.ESpeakService;
import org.espeakng.jeditor.jni.SpectSeq;

/**
 * Saves {@link SpectSeqModel} objects back to espeak-ng spectral (phoneme) files.
 *
 * <p>The binary format is written natively (see
 * {@code ESpeakService.nativeSaveSpectSeq}), because the per-frame time, pitch,
 * length and dx values are stored as 10-byte big-endian 80-bit extended
 * precision floats, which cannot be produced reliably with
 * {@link java.io.DataOutputStream}.</p>
 */
public class SpectSeqSave {

	private static Logger logger = Logger.getLogger(SpectSeqSave.class.getName());

	/**
	 * Synchronises the GUI frame data into the phoneme's SpectSeq and writes it
	 * to the given file.
	 *
	 * @param phoneme phoneme to save
	 * @param file    target file
	 * @return 0 on success, non-zero on failure
	 */
	public static int saveSpectSeq(SpectSeqModel phoneme, File file) {
		if (phoneme == null || file == null) {
			logger.warn("Cannot save phoneme: phoneme or file is null");
			return -1;
		}

		phoneme.prepareForSave(file);

		int status = ESpeakService.nativeSaveSpectSeq(phoneme.spect,
				file.getAbsolutePath());
		if (status == 0) {
			phoneme.path = file.getAbsolutePath();
			if (phoneme.getSpectDisplay() != null)
				phoneme.getSpectDisplay().setFileName(file.getName());
		} else {
			logger.warn("Failed to save phoneme to " + file.getAbsolutePath()
					+ " (status " + status + ")");
		}
		return status;
	}

	/**
	 * Saves a phoneme to the given file (used by File -&gt; Save and
	 * File -&gt; Save As).
	 *
	 * @param phoneme phoneme whose data is saved
	 * @param file    file to write
	 */
	public static void save(SpectSeqModel phoneme, File file) {
		saveSpectSeq(phoneme, file);
	}

	/**
	 * Saves a phoneme to a path (used by File -&gt; Save As).
	 *
	 * @param phoneme phoneme to save
	 * @param path    target path
	 */
	public static void saveAs(SpectSeqModel phoneme, String path) {
		save(phoneme, new File(path));
	}

	/**
	 * Saves only the selected frames of a phoneme to {@code file}, matching
	 * espeakedit's File -&gt; Save Selection. The original phoneme path and
	 * name are not changed.
	 *
	 * @param phoneme phoneme whose selected frames are saved
	 * @param file    target file
	 * @return 0 on success, non-zero on failure
	 */
	public static int saveSelection(SpectSeqModel phoneme, File file) {
		if (phoneme == null || file == null) {
			logger.warn("Cannot save selection: phoneme or file is null");
			return -1;
		}

		SpectSeq selection = phoneme.buildSelectionSpectSeq();
		if (selection == null) {
			logger.warn("Cannot save selection: no frames available");
			return -1;
		}

		int status = ESpeakService.nativeSaveSpectSeqSelection(selection,
				file.getAbsolutePath());
		if (status != 0) {
			logger.warn("Failed to save selection to " + file.getAbsolutePath()
					+ " (status " + status + ")");
		}
		return status;
	}

	/**
	 * Writes the sequence pitch envelope as a C initializer block, matching
	 * File -&gt; Save Pitch Envelope in espeakedit.
	 *
	 * @param phoneme phoneme whose pitch envelope is saved
	 * @param file    target file
	 * @return true on success
	 */
	public static boolean savePitchenv(SpectSeqModel phoneme, File file) {
		if (phoneme == null || file == null)
			return false;
		try {
			Pitchenv.savePitchenv(phoneme.getPitchEnvelope(), file);
			return true;
		} catch (java.io.IOException e) {
			logger.warn("Failed to write pitch envelope to "
					+ file.getAbsolutePath(), e);
			return false;
		}
	}

	/**
	 * Main method for testing purposes.
	 */
	public static void main(String[] args) {
		SpectSeq s = new SpectSeq();
		ESpeakService.nativeGetSpectSeq(s, "../espeak-ng/phsource/vowel/0");

		System.out.println("namelength " + s.name.length());
		System.out.println("SpectSeq [numframes=" + s.numframes + ", amplitude="
				+ s.amplitude + ", spare=" + s.spare + ", name=" + s.name
				+ ", frames=" + s.frames.length + "\n, pitchenv=" + s.pitchenv
				+ ", pitch1=" + s.pitch1 + ", pitch2=" + s.pitch2
				+ "\n, duration=" + s.duration + ", grid=" + s.grid
				+ "\n, bass_reduction=" + s.bass_reduction + ", max_x=" + s.max_x
				+ ", max_y=" + s.max_y + "\n, file_format=" + s.file_format + "]");
	}
}
