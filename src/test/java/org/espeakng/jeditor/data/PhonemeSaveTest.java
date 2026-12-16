package org.espeakng.jeditor.data;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;

import org.espeakng.jeditor.jni.ESpeakService;
import org.espeakng.jeditor.jni.Formant_t;
import org.espeakng.jeditor.jni.Peak_t;
import org.espeakng.jeditor.jni.SpectFrame;
import org.espeakng.jeditor.jni.SpectSeq;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Tests the native SpectSeq writer and the Java-side synchronisation used before
 * saving.
 */
public class PhonemeSaveTest {

	private static File source;

	@BeforeClass
	public static void findSource() {
		source = new File("../espeak-ng/phsource/vowel/aa");
		Assume.assumeTrue("Sibling espeak-ng source data is required",
				source.isFile());
	}

	private static SpectSeq load(String path) {
		SpectSeq spect = new SpectSeq();
		assertEquals("nativeGetSpectSeq failed for " + path, 0,
				ESpeakService.nativeGetSpectSeq(spect, path));
		assertNotNull(spect.frames);
		return spect;
	}

	private static File save(SpectSeq spect) throws Exception {
		File target = File.createTempFile("spectseq-", ".tmp");
		target.deleteOnExit();
		assertEquals("nativeSaveSpectSeq failed", 0,
				ESpeakService.nativeSaveSpectSeq(spect, target.getAbsolutePath()));
		return target;
	}

	@Test
	public void testSavedFileHasCorrectHeaderAnd80BitPitch() throws Exception {
		SpectSeq spect = load(source.getAbsolutePath());
		File saved = save(spect);
		byte[] data = Files.readAllBytes(saved.toPath());

		// FILEID1_SPECTSEQ and FILEID2_SPECTSQ2, little endian.
		assertArrayEquals(new byte[] { 0x53, 0x50, 0x45, 0x43, 0x54, 0x53,
				0x51, 0x32 }, Arrays.copyOfRange(data, 0, 8));

		int nameLength = (data[8] & 0xff) | ((data[9] & 0xff) << 8)
				| ((data[10] & 0xff) << 16) | ((data[11] & 0xff) << 24);
		assertEquals("aa".length() + 1, nameLength);

		// First frame starts after header, name, count, amplitude, max_y, spare.
		int frameOffset = 12 + nameLength + 8;
		// phsource/vowel/aa has pitch 116.0 in the first frame, stored as a
		// big-endian 80-bit extended float: 0x4005E8 in the first 3 bytes.
		assertArrayEquals(new byte[] { 0x40, 0x05, (byte) 0xe8, 0, 0, 0, 0, 0,
				0, 0 }, Arrays.copyOfRange(data, frameOffset + 10,
				frameOffset + 20));
	}

	@Test
	public void testRoundTripPreservesFrames() throws Exception {
		SpectSeq original = load(source.getAbsolutePath());
		File saved = save(original);
		SpectSeq reloaded = load(saved.getAbsolutePath());

		assertEquals(2, reloaded.file_format);
		assertEquals(SpectSeqModel.fileStem(saved), reloaded.name);
		assertEquals(original.numframes, reloaded.numframes);
		assertEquals(original.amplitude, reloaded.amplitude);

		for (int i = 0; i < original.numframes; i++) {
			SpectFrame expected = original.frames[i];
			SpectFrame actual = reloaded.frames[i];
			assertEquals("time of frame " + i, expected.time, actual.time, 0.0f);
			assertEquals("pitch of frame " + i, expected.pitch, actual.pitch, 0.0f);
			assertEquals("length of frame " + i, expected.length, actual.length,
					0.0f);
			assertEquals("dx of frame " + i, expected.dx, actual.dx, 0.0f);
			assertEquals("nx of frame " + i, expected.nx, actual.nx);
			assertEquals("markers of frame " + i, expected.markers,
					actual.markers);
			assertEquals("amp_adjust of frame " + i, expected.amp_adjust,
					actual.amp_adjust);

			for (int p = 0; p < 9; p++) {
				assertEquals(expected.formants[p].freq,
						actual.formants[p].freq);
				assertEquals(expected.formants[p].bandw,
						actual.formants[p].bandw);
				assertEquals(expected.peaks[p].pkfreq, actual.peaks[p].pkfreq);
				assertEquals(expected.peaks[p].pkheight,
						actual.peaks[p].pkheight);
				assertEquals(expected.peaks[p].pkwidth, actual.peaks[p].pkwidth);
				assertEquals(expected.peaks[p].pkright, actual.peaks[p].pkright);
				assertEquals(expected.peaks[p].klt_bw, actual.peaks[p].klt_bw);
				assertEquals(expected.peaks[p].klt_ap, actual.peaks[p].klt_ap);
				assertEquals(expected.peaks[p].klt_bp, actual.peaks[p].klt_bp);
			}

			assertArrayEquals("klatt params of frame " + i,
					expected.klaat_param, actual.klaat_param);
			int nx = Math.min(expected.nx, expected.spect.length);
			assertArrayEquals("spectrum of frame " + i,
					Arrays.copyOf(expected.spect, nx),
					Arrays.copyOf(actual.spect, nx));
		}
	}

	@Test
	public void testEditedFrameSurvivesSave() throws Exception {
		SpectSeq spect = load(source.getAbsolutePath());

		int frameIndex = 1; // a keyframe in phsource/vowel/aa
		SpectFrame frame = spect.frames[frameIndex];
		frame.keyframe = 1;
		frame.peaks[0].pkfreq = (short) (frame.peaks[0].pkfreq + 7);
		frame.peaks[0].pkheight = (short) (frame.peaks[0].pkheight + 13);
		frame.peaks[8].klt_bw = 1234;
		frame.markers = (short) 0x0105;
		frame.amp_adjust = 42;
		spect.name = "edited-sequence";

		File saved = save(spect);
		SpectSeq reloaded = load(saved.getAbsolutePath());
		SpectFrame actual = reloaded.frames[frameIndex];

		assertEquals(frame.peaks[0].pkfreq, actual.peaks[0].pkfreq);
		assertEquals(frame.peaks[0].pkheight, actual.peaks[0].pkheight);
		assertEquals(1234, actual.peaks[8].klt_bw);
		assertEquals(0x0105, actual.markers);
		assertEquals(42, actual.amp_adjust);
	}

	@Test
	public void testSyncFrameCopiesGuiState() {
		SpectFrameModel frame = new SpectFrameModel();
		frame.time = 0.25;
		frame.pitch = 120;
		frame.dx = 10;
		frame.nx = 3;
		frame.amp_adjust = 17;
		frame.length_adjust = 12.5f;
		frame.primarkers = 0x0100;
		frame.markers[1] = true;
		frame.markers[3] = true;
		frame.formants = new Formant_t[9];
		frame.peaks = new Peak_t[9];
		for (int i = 0; i < 9; i++) {
			frame.formants[i] = new Formant_t((short) i, (short) (i + 1));
			frame.peaks[i] = new Peak_t((short) (i * 100), (short) 0,
					(short) 10, (short) 20, (short) 30, (short) 40,
					(short) 50);
		}
		frame.peaks[2].pkheight = 900;
		frame.klatt_param = new short[14];
		frame.spect_data = new int[] { 1, 2, 3 };
		frame.keyframe = true;

		SpectFrame spectFrame = new SpectFrame();
		SpectSeqModel.syncFrame(frame, spectFrame);

		assertEquals(0.25f, spectFrame.time, 0.0f);
		assertEquals(120f, spectFrame.pitch, 0.0f);
		assertEquals(10f, spectFrame.dx, 0.0f);
		assertEquals(3, spectFrame.nx);
		assertEquals(17, spectFrame.amp_adjust);
		assertEquals(12.5f, spectFrame.length_adjust, 0.0f);
		assertEquals(0x010a, spectFrame.markers);
		assertEquals(1, spectFrame.keyframe);
		assertArrayEquals(frame.spect_data, spectFrame.spect);
		assertEquals(frame.peaks[2], spectFrame.peaks[2]);
	}

	@Test
	public void testFrameLoaderCopiesLengthAdjust() {
		SpectFrame nativeFrame = new SpectFrame();
		nativeFrame.length_adjust = 7.5f;

		SpectFrameModel frame = new SpectFrameModel();
		frame.load(nativeFrame, 2, 100.0, 0);

		assertEquals(7.5f, frame.length_adjust, 0.0f);
	}

	@Test
	public void testFrameLengthToNextKeyframe() {
		ArrayList<SpectFrameModel> frames = new ArrayList<SpectFrameModel>();
		for (int i = 0; i < 3; i++) {
			SpectFrameModel frame = new SpectFrameModel();
			frame.peaks = new Peak_t[9];
			for (int p = 0; p < 9; p++)
				frame.peaks[p] = new Peak_t((short) (p * 100), (short) 0,
						(short) 10, (short) 20, (short) 30, (short) 40,
						(short) 50);
			frames.add(frame);
		}

		frames.get(0).time = 0.0;
		frames.get(1).time = 0.05;
		frames.get(2).time = 0.1;
		frames.get(0).peaks[0].pkheight = 100;
		frames.get(2).peaks[0].pkheight = 100;
		frames.get(0).length_adjust = 2.5f;
		frames.get(1).length_adjust = 1.5f;

		assertEquals(101.5f, SpectSeqModel.getFrameLength(frames, 0, false),
				0.001f);
		assertEquals(104.0f, SpectSeqModel.getFrameLength(frames, 0, true),
				0.001f);

		// Editing the field stores only the delta against the unadjusted
		// length, as FormantDlg::GetValues() does.
		int requested = 120;
		frames.get(0).length_adjust = requested
				- SpectSeqModel.getFrameLength(frames, 0, false);
		assertEquals(120.0f, SpectSeqModel.getFrameLength(frames, 0, true),
				0.001f);
		assertEquals(0.0f, SpectSeqModel.getFrameLength(frames, 2, true), 0.0f);
	}

	@Test
	public void testSetFrameLengthsMatchesEspeakedit() {
		SpectFrame[] frames = new SpectFrame[3];
		for (int i = 0; i < frames.length; i++)
			frames[i] = new SpectFrame();

		frames[0].keyframe = 1;
		frames[0].time = 0.0f;
		frames[0].length_adjust = 0.0f;
		frames[1].keyframe = 0;
		frames[1].time = 0.05f;
		frames[1].length_adjust = 1.5f;
		frames[2].keyframe = 1;
		frames[2].time = 0.1f;

		SpectSeqModel.setFrameLengths(frames, frames.length);

		assertEquals(101.5f, frames[0].length, 0.001f);
		assertEquals(0.0f, frames[1].length, 0.0f);
		assertEquals(0.0f, frames[2].length, 0.0f);
		assertTrue(frames[0].length > 0);
	}
}
