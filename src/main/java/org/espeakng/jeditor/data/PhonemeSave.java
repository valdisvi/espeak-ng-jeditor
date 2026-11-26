package org.espeakng.jeditor.data;

import java.io.File;

import org.apache.log4j.Logger;
import org.espeakng.jeditor.jni.ESpeakService;
import org.espeakng.jeditor.jni.SpectSeq;

/**
 * Saves {@link Phoneme} objects back to espeak-ng spectral (phoneme) files.
 *
 * <p>The binary format is written natively (see
 * {@code ESpeakService.nativeSaveSpectSeq}), because the per-frame time, pitch,
 * length and dx values are stored as 10-byte big-endian 80-bit extended
 * precision floats, which cannot be produced reliably with
 * {@link java.io.DataOutputStream}.</p>
 */
public class PhonemeSave {

	private static Logger logger = Logger.getLogger(PhonemeSave.class.getName());

	/**
	 * Synchronises the GUI frame data into the phoneme's SpectSeq and writes it
	 * to the given file.
	 *
	 * @param phoneme phoneme to save
	 * @param file    target file
	 * @return 0 on success, non-zero on failure
	 */
	public static int save(Phoneme phoneme, File file) {
		if (phoneme == null || file == null) {
			logger.warn("Cannot save phoneme: phoneme or file is null");
			return -1;
		}

		phoneme.prepareForSave(file);

		int status = ESpeakService.nativeSaveSpectSeq(phoneme.spect,
				file.getAbsolutePath());
		if (status == 0) {
			phoneme.path = file.getAbsolutePath();
			if (phoneme.getGraph() != null)
				phoneme.getGraph().setFileName(file.getName());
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
	public static void saveToDirectory(Phoneme phoneme, File file) {
		save(phoneme, file);
	}

	/**
	 * Saves a phoneme to a path (used by File -&gt; Save As).
	 *
	 * @param phoneme phoneme to save
	 * @param path    target path
	 */
	public static void saveToCustomDirectory(Phoneme phoneme, String path) {
		saveToDirectory(phoneme, new File(path));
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
