package org.espeakng.jeditor;

import static org.junit.Assert.fail;

import java.io.File;
import java.util.function.BooleanSupplier;

import org.junit.Assume;

/**
 * Helpers for locating the optional espeak-ng checkout and data which the GUI
 * tests exercise.
 */
public final class EspeakNgData {

	private static final File ESPEAK_NG = locateEspeakNg();

	private EspeakNgData() {
	}

	private static File locateEspeakNg() {
		String property = System.getProperty("espeakng.dir");
		if (property != null && !property.isEmpty()) {
			File file = new File(property).getAbsoluteFile();
			if (file.isDirectory())
				return file;
		}

		String environment = System.getenv("ESPEAK_NG_DIR");
		if (environment != null && !environment.isEmpty()) {
			File file = new File(environment).getAbsoluteFile();
			if (file.isDirectory())
				return file;
		}

		return new File("../espeak-ng").getAbsoluteFile();
	}

	public static File espeakNg() {
		return ESPEAK_NG;
	}

	public static File file(String relativePath) {
		return new File(ESPEAK_NG, relativePath);
	}

	public static void assumeEspeakNg() {
		Assume.assumeTrue("Sibling espeak-ng checkout not found (looked in "
				+ ESPEAK_NG + ")", ESPEAK_NG.isDirectory());
	}

	public static void assumeEspeakNgData() {
		File data = file("espeak-ng-data");
		Assume.assumeTrue("Compiled espeak-ng data not found: "
				+ data.getAbsolutePath(), data.isDirectory());
	}

	public static void assumeFile(String relativePath) {
		File file = file(relativePath);
		Assume.assumeTrue("Required espeak-ng file not found: "
				+ file.getAbsolutePath(), file.isFile());
	}

	/**
	 * Returns a vowel-chart data file. espeak-ng keeps the source-controlled
	 * charts under {@code docs/phonemes/vowelcharts}; freshly generated charts
	 * are written to {@code phsource/vowelcharts}.
	 */
	public static File vowelChart(String language) {
		File generated = file("phsource/vowelcharts/" + language);
		if (generated.isFile())
			return generated;

		File documented = file("docs/phonemes/vowelcharts/" + language);
		if (documented.isFile())
			return documented;

		return null;
	}

	public static File vowelChartsDirectory() {
		File generated = file("phsource/vowelcharts");
		if (generated.isDirectory())
			return generated;

		File documented = file("docs/phonemes/vowelcharts");
		if (documented.isDirectory())
			return documented;

		return null;
	}

	/**
	 * Waits for a GUI test condition. Polling is used instead of a fixed sleep
	 * so that file-dialog and playback tests are not sensitive to machine
	 * speed.
	 */
	public static void waitFor(String description, long timeoutMillis,
			BooleanSupplier condition) {
		long deadline = System.currentTimeMillis() + timeoutMillis;
		while (System.currentTimeMillis() < deadline) {
			if (condition.getAsBoolean())
				return;
			try {
				Thread.sleep(50);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				fail("Interrupted while waiting for " + description);
			}
		}
		if (!condition.getAsBoolean())
			fail("Timed out waiting for " + description);
	}
}
