package org.espeakng.jeditor.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import java.awt.Graphics;
import java.util.ArrayList;

import org.espeakng.jeditor.jni.Peak_t;
import org.espeakng.jeditor.jni.SpectFrame;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.Timeout;

public class SpectDisplayTest {
	static ArrayList<SpectFrameModel> frameList;
	static SpectDisplay g ;
	static Graphics graphics;
	
	@Rule
	public Timeout globalTimeout = Timeout.seconds(5);
	
	
	
	 @BeforeClass
	 public static void beforeClass() {
		 SpectFrame frames = new SpectFrame();
		 frameList = new ArrayList<SpectFrameModel>();
		 frameList.add(new SpectFrameModel());
		 frameList.add(new SpectFrameModel());
		 
		 frameList.get(0).load(frames, 1, 10.2,3);
      
	 }
	 @Test
	 public void test(){

	 }

	/**
	 * The clipboard stores deep copies so later edits to the displayed frames
	 * do not change what is pasted.
	 */
	@Test
	public void cloneFrameIsDeepCopy() {
		SpectFrameModel source = frameWithPeaks();
		SpectFrameModel copy = SpectDisplay.cloneFrame(source);

		assertNotSame(source, copy);
		assertNotSame(source.peaks, copy.peaks);
		assertNotSame(source.peaks[1], copy.peaks[1]);
		assertEquals(source.peaks[1].pkfreq, copy.peaks[1].pkfreq);
		assertEquals(source.keyframe, copy.keyframe);
		source.selected = true;
		assertTrue(SpectDisplay.cloneFrame(source).selected);

		copy.peaks[1].pkfreq = 999;
		assertTrue("clone must not alias the source peak",
				source.peaks[1].pkfreq != 999);
	}

	/**
	 * Copying peaks follows SpectFrame::CopyPeaks(): peaks, Klatt parameters
	 * and the keyframe flag all move together.
	 */
	@Test
	public void copyFramePeaksCopiesPeaksAndKeyframe() {
		SpectFrameModel source = frameWithPeaks();
		SpectFrameModel destination = frameWithPeaks();
		destination.peaks[0].pkfreq = 1;
		destination.keyframe = false;

		SpectDisplay.copyPeaks(source, destination);

		assertEquals(source.peaks[0].pkfreq, destination.peaks[0].pkfreq);
		assertEquals(source.peaks[0].pkheight, destination.peaks[0].pkheight);
		assertEquals(source.klatt_param[0], destination.klatt_param[0]);
		assertTrue(destination.keyframe);

		source.keyframe = false;
		destination.keyframe = true;
		SpectDisplay.copyPeaks(source, destination);
		assertFalse(destination.keyframe);
	}

	/** Interpolation replaces the selected frame's peaks from its neighbours. */
	@Test
	public void interpolateAdjacentOverwritesSelectedFrame() {
		SpectFrameModel prev = frameWithPeaks();
		SpectFrameModel curr = frameWithPeaks();
		SpectFrameModel next = frameWithPeaks();
		for (int i = 0; i < 9; i++) {
			prev.peaks[i].pkfreq = 100;
			prev.peaks[i].pkheight = 100;
			prev.peaks[i].pkwidth = 100;
			prev.peaks[i].pkright = 100;
			curr.peaks[i].pkfreq = 999;
			curr.peaks[i].pkheight = 999;
			curr.peaks[i].pkwidth = 999;
			curr.peaks[i].pkright = 999;
			next.peaks[i].pkfreq = 300;
			next.peaks[i].pkheight = 300;
			next.peaks[i].pkwidth = 300;
			next.peaks[i].pkright = 300;
		}
		curr.keyframe = false;
		SpectDisplay.interpolateAdjacent(prev, curr, next, 25);
		assertEquals(150, curr.peaks[0].pkfreq);
		assertEquals(150, curr.peaks[0].pkheight);
		assertEquals(150, curr.peaks[0].pkwidth);
		assertEquals(150, curr.peaks[0].pkright);
		assertTrue(curr.keyframe);
	}

	private static SpectFrameModel frameWithPeaks() {
		SpectFrameModel frame = new SpectFrameModel();
		frame.time = 0.5;
		frame.keyframe = true;
		frame.peaks = new Peak_t[9];
		frame.formants = new org.espeakng.jeditor.jni.Formant_t[9];
		frame.klatt_param = new short[14];
		for (int i = 0; i < 9; i++) {
			frame.peaks[i] = new Peak_t((short) (100 * (i + 1)),
					(short) (i + 1), (short) 20, (short) 20, (short) 30,
					(short) 40, (short) 50);
			frame.formants[i] = new org.espeakng.jeditor.jni.Formant_t(
					(short) i, (short) i);
		}
		frame.klatt_param[0] = 7;
		return frame;
	}
}
