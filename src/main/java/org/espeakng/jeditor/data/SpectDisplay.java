package org.espeakng.jeditor.data;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Polygon;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.border.Border;

import org.apache.log4j.Logger;
import org.espeakng.jeditor.gui.EspeakNg;
import org.espeakng.jeditor.gui.EventHandlers;
import org.espeakng.jeditor.gui.MainWindow;
import org.espeakng.jeditor.gui.SpectrumGraph;
import org.espeakng.jeditor.jni.ESpeakService;
import org.espeakng.jeditor.jni.Formant_t;
import org.espeakng.jeditor.jni.Peak_t;
import org.espeakng.jeditor.jni.SpectFrame;
import org.espeakng.jeditor.jni.SpectSeq;

/*
This is the class which responds for graphical displaying of opened phoneme.
 */

/*

               /   \
        (\/)   \ _ /   (\/)
          \    (o_o)    /
           \    | |    /
          \ \__J   L__/ /
           \___J   L___/
            ___J   L___
           / __J___L__ \
          / /         \ \
           /           \
          /             \
                 /\
/ / / / / / / /      / / / / / / /
               /+\              /
  \ /       [-O-|-O-]  \/  \     /
   \          |||||     \   |  / /
 ((((O)))}>-----|-----<{(((O)))) /
  /    \       |||         /     /
       /       |||         \     /
\       \      |||             /
  \            |||           /
    \ \        |||         /
      \     ---|||---     /
       \    |        |    /
        \                 /
          \          /  /  /
            \     /
              \ /
 *
 */          

public class SpectDisplay {

	private static final Logger logger = Logger.getLogger(SpectDisplay.class);

	static int harm_sqrt_n = 0;

	private JTabbedPane tabbedPaneGraphs;
	private SpectrumGraph panelSpectrumGraph;
	private String fileName;
	private SpectSeqModel phoneme;
	private JPanel filePanel;
	private JScrollPane scrollPane;
	private double zoomAdjust = 1.1;
	private Map<JPanel, SpectFrameModel> mapPanels; // each JPanel corresponds to a SpectFrameModel
	Color[] colors = { new Color(255, 0, 0), new Color(255, 128, 0),
			new Color(255, 225, 0), new Color(0, 225, 0),
			new Color(0, 255, 255), new Color(255, 0, 255),
			new Color(0, 0, 255), new Color(76, 0, 153) };
	int keyframeWidth = 600; // default frame width 1000
	int keyframeHeight = keyframeWidth / 4; // default frame width 150
	int pk_shape1[] = { 255, 254, 254, 254, 254, 254, 253, 253, 252, 251, 251,
			250, 249, 248, 247, 246, 245, 244, 242, 241, 239, 238, 236, 234,
			233, 231, 229, 227, 225, 223, 220, 218, 216, 213, 211, 209, 207,
			205, 203, 201, 199, 197, 195, 193, 191, 189, 187, 185, 183, 180,
			178, 176, 173, 171, 169, 166, 164, 161, 159, 156, 154, 151, 148,
			146, 143, 140, 138, 135, 132, 129, 126, 123, 120, 118, 115, 112,
			108, 105, 102, 99, 96, 95, 93, 91, 90, 88, 86, 85, 83, 82, 80, 79,
			77, 76, 74, 73, 72, 70, 69, 68, 67, 66, 64, 63, 62, 61, 60, 59, 58,
			57, 56, 55, 55, 54, 53, 52, 52, 51, 50, 50, 49, 48, 48, 47, 47, 46,
			46, 46, 45, 45, 45, 44, 44, 44, 44, 44, 44, 44, 43, 43, 43, 43, 44,
			43, 42, 42, 41, 40, 40, 39, 38, 38, 37, 36, 36, 35, 35, 34, 33, 33,
			32, 32, 31, 30, 30, 29, 29, 28, 28, 27, 26, 26, 25, 25, 24, 24, 23,
			23, 22, 22, 21, 21, 20, 20, 19, 19, 18, 18, 18, 17, 17, 16, 16, 15,
			15, 15, 14, 14, 13, 13, 13, 12, 12, 11, 11, 11, 10, 10, 10, 9, 9,
			9, 8, 8, 8, 7, 7, 7, 7, 6, 6, 6, 5, 5, 5, 5, 4, 4, 4, 4, 4, 3, 3,
			3, 3, 2, 2, 2, 2, 2, 2, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0,
			0, 0 };
	private int sel_peak = 0;
	private ArrayList<SpectFrameModel> selectedFrames = new ArrayList<SpectFrameModel>();
	private ArrayList<SpectFrameModel> copyFrames = new ArrayList<SpectFrameModel>();
	int max_x = 0;
	double max_y = 0;
	boolean gridEnable = true;


	/**
	 * 
	 * draws graphs in tabbedPaneGraphs in MainWindow
	 * 
	 * @param fileName
	 * @param frameList
	 */

	public SpectDisplay(String fileName, ArrayList<SpectFrameModel> frameList) {
		this(fileName, frameList, null);
	}

	/**
	 * @param phoneme the phoneme which owns this graph; used to play the
	 *                edited spectral sequence instead of the compiled one
	 */
	public SpectDisplay(String fileName, ArrayList<SpectFrameModel> frameList, SpectSeqModel phoneme) {

		this.phoneme = phoneme;
		this.fileName = fileName;
		repaintActive();
		tabbedPaneGraphs = MainWindow.tabbedPaneGraphs;

		filePanel = new JPanel();
		scrollPane = new JScrollPane(filePanel);
		MainWindow.getMainWindow().add(scrollPane);
		filePanel.setLayout(null);
		filePanel.setAutoscrolls(true);

		scrollPane.setAutoscrolls(true);
		scrollPane.setPreferredSize(filePanel.getPreferredSize());
		scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
		scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_ALWAYS);
		scrollPane.setVisible(true);



		// for correct order i use LinkedHashMap, because hashMap not guarantee
		// the insertion order.
		mapPanels = new LinkedHashMap<JPanel, SpectFrameModel>();

		tabbedPaneGraphs.addTab(fileName, null, scrollPane, null);
		tabbedPaneGraphs.setSelectedComponent(scrollPane);
		panelSpectrumGraph = new SpectrumGraph(frameList);
		panelSpectrumGraph.setBounds(3, 511, 364, 200);
		panelSpectrumGraph.setBackground(new Color(238, 238, 238));
		
		MainWindow.getMainWindow().spectrumGraphList.put(fileName, panelSpectrumGraph);
		MainWindow.lastThing = panelSpectrumGraph;
		MainWindow.getMainWindow().panel_Spect.add(panelSpectrumGraph).repaint();
		showFrames(frameList, filePanel, mapPanels);
		
	}

	class Draw extends JPanel {
		private static final long serialVersionUID = 8024106473514135068L;
		
		public SpectFrameModel currentFrame;
		int frame_width;
		double scalex;
		int pt;
		int peak;
		int ix;
		double x0, x1;
		int y0, y1;
		int x, x2, x3;
		double xinc;
		double yf;
		double scaley;
		double dx;
		int nx;
		int[] spect;
		double max_x;
		boolean bass_reduction;

		public Draw(SpectFrameModel currentFrame, int keyframeWidth) {
			this.currentFrame = currentFrame;
			// keyframeWidth =

			max_x = currentFrame.max_x;
			frame_width = (int) (keyframeWidth * max_x) / 9500;
			if (frame_width > keyframeWidth)
				frame_width = keyframeWidth;

			scalex = (double) (frame_width / max_x);
			scaley = keyframeHeight / currentFrame.max_y;
			dx = currentFrame.dx;
			nx = currentFrame.nx;
			spect = currentFrame.spect_data;
			bass_reduction = SpectFrameModel.bass_reduction;

		}

		protected void paintComponent(Graphics g) {
			Peak_t[] peaks = currentFrame.peaks;
			super.paintComponent(g);
			int[] x = new int[3];
			int[] y = { keyframeHeight, 0, keyframeHeight };
			int[][] points = new int[9][4];
			if (gridEnable) {
				g.setColor(new Color(235, 235, 235)); // light gray
				for (int j = 1; j < 18; j++) {
					g.drawLine(j * keyframeWidth / 18, 0, j * keyframeWidth
							/ 18, keyframeHeight);
				}
			}

			for (int i = 0; i < 9; i++) {
				if (i == sel_peak && currentFrame.selected) {
					points[i][0] = (int) (peaks[i].pkfreq * scalex); // peak x
					// value
					points[i][1] = -(peaks[i].pkheight >> 6) / 3
							+ keyframeHeight; // peak
					// y
					// value
					points[i][2] = (int) (peaks[i].pkwidth * scalex * 0.44); // left
					// x
					points[i][3] = (int) (peaks[i].pkright * scalex * 0.44); // right
					// x

					if (y[1] < 5)
						y[1] = 5;

					x[0] = points[i][0] - points[i][2];
					x[1] = points[i][0];
					x[2] = points[i][0] + points[i][3];
					y[1] = points[i][1];

					g.setColor(Color.orange);
					Polygon poly = new Polygon(x, y, 3);
					g.fillPolygon(poly);
					g.setColor(Color.RED);
					g.drawPolygon(poly);
				}
			}
			drawFormants(g);
			drawPeaks(peaks, g);

			// draws increments
			g.setColor(Color.black);
			g.setFont(new Font(g.getFont().getFontName(), g.getFont()
					.getStyle(), keyframeHeight / 10 - 2));
			g.drawString(((int) (currentFrame.time * 1000)) +"ms"+
				"-time"+"  "+"freq-"
					+ ((int) currentFrame.pitch) + "hz", keyframeWidth
					- keyframeWidth / 4, keyframeHeight / 4);


			int rectPosY = keyframeHeight / 10;
			int rectPosX = keyframeWidth - keyframeWidth / 5 - rectPosY - 3;
			for (int j = 0; j < 8; j++) {
				if (currentFrame.markers[j]) {
					g.setColor(colors[j]);
					g.fillRect(rectPosX, rectPosY, rectPosY, rectPosY);
					// if onZoom
					if ((double) keyframeWidth / 600 > 1.0) {
						g.setColor(Color.GREEN);
						g.drawString("" + j, rectPosX + 2, rectPosY
								+ g.getFont().getSize() - 2);
					}
					rectPosX -= rectPosY + 3;
				}
			}

		}

		public void drawFormants(Graphics g) {
			xinc = dx * scalex;
			x0 = xinc;
			x1 = nx * xinc;
			Formant_t[] formants = currentFrame.formants;
			// draw the measured formants
			g.setColor(Color.BLUE);
			
			
			for (peak = 1; peak <= 5; peak++) {

				if (formants[peak].freq != 0) {

					// set height from linear interpolation of the adjacent
					// points in the spectrum
					pt = (int) (formants[peak].freq / dx);
					y0 = spect[pt - 1];
					y1 = spect[pt];
					yf = (y1 - y0) * (formants[peak].freq - pt * dx) / dx;

					y1 = keyframeHeight - (int) ((y0 + yf) * scaley);
					x1 = formants[peak].freq * scalex;
					g.drawLine((int) x1, keyframeHeight, (int) x1, y1);

				}
			}

			g.setColor(Color.BLACK);
			if (spect != null) {
				y0 = keyframeHeight - (int) (spect[0] * scaley);
				for (pt = 1; pt < nx; pt++) {
					x1 = x0 + xinc;
					y1 = keyframeHeight
							- (int) (SpectTilt(spect[pt], (int) (pt * dx),
									SpectFrameModel.bass_reduction) * scaley);
					g.drawLine(((int) x0), y0, ((int) x1), y1);
					x0 = x1;
					y0 = y1;
				}
			}

		}

		public void drawPeaks(Peak_t[] peaks, Graphics g) {

			int x1, x2, x3, width, ix;
			int y1, y2;
			double yy;
			int max_ix;
			int height;
			int pkright;
			int pkwidth;
			int[] buf = new int[4000];
			//double rms;
			double max_x = currentFrame.max_x;

			int frame_width = (int) ((keyframeWidth * max_x) / 9500);
			double scalex = (double) frame_width / max_x;

			max_ix = (int) (9000 * scalex);
			Arrays.fill(buf, 0);

			g.setColor(Color.GREEN);

			for (peak = 0; peak < 9; peak++) {

				if ((peaks[peak].pkfreq == 0) || (peaks[peak].pkheight == 0))
					continue;

				height = peaks[peak].pkheight;
				pkright = peaks[peak].pkright;
				pkwidth = peaks[peak].pkwidth;

				x1 = (int) (peaks[peak].pkfreq * scalex);
				x2 = (int) ((peaks[peak].pkfreq + pkright) * scalex);
				x3 = (int) ((peaks[peak].pkfreq - pkwidth) * scalex);

				if (x3 >= keyframeWidth)
					continue; // whole peak is off the scale

				if ((width = x2 - x1) <= 0)
					continue;
				for (ix = 0; ix < width; ix++) {
					buf[x1 + ix] += height * pk_shape1[(ix * 256) / width];
				}

				if ((width = x1 - x3) <= 0)
					continue;
				for (ix = 1; ix < width; ix++) {
					if (x3 + ix >= 0) {
						buf[x3 + ix] += height
								* pk_shape1[((width - ix) * 256) / width];
					}
				}
			}

			x1 = 0;
			y1 = keyframeHeight - ((buf[0] * keyframeHeight) >> 21);
			for (ix = 1; ix < max_ix; ix++) {

				yy = buf[ix] >> 12;
			yy = yy * yy * 23;

			x2 = ix;
			y2 = keyframeHeight - ((buf[ix] * keyframeHeight) >> 21);

			g.drawLine(x1, y1, x2, y2);
			x1 = x2;
			y1 = y2;
			}

			// apply adjustment from spectseq amplitude

		} // end of SpectFrame::DrawPeaks


	}

	double SpectTilt(int value, int freq, boolean bass_reduction) {
		double x;
		double y;
		if (bass_reduction)
			return value;
		y = value * value * 2;

		if (freq < 600) {
			return (Math.sqrt(y / 2.5));
		} else if (freq < 1050) {
			x = 1.0 + ((1050.0 - freq) * 1.5) / 450.0;
			return (Math.sqrt(y / x));
		} else {
			return (Math.sqrt(y));
		}
	}

	public JScrollPane getScrollPane() {
		return scrollPane;
	}

	/**
	 * Updates the tab title and the spectrum graph lookup key after the phoneme
	 * has been saved under a different name.
	 *
	 * @param fileName new file name
	 */
	public void setFileName(String fileName) {
		if (fileName == null)
			return;
		String old = this.fileName;
		this.fileName = fileName;
		if (tabbedPaneGraphs != null) {
			int index = tabbedPaneGraphs.indexOfComponent(scrollPane);
			if (index >= 0)
				tabbedPaneGraphs.setTitleAt(index, fileName);
		}
		MainWindow mainWindow = MainWindow.getMainWindow();
		if (mainWindow != null && mainWindow.spectrumGraphList != null && old != null
				&& !old.equals(fileName)
				&& mainWindow.spectrumGraphList.get(old) == panelSpectrumGraph) {
			mainWindow.spectrumGraphList.remove(old);
			mainWindow.spectrumGraphList.put(fileName, panelSpectrumGraph);
		}
	}

	/**
	 * Shows the currently selected frame, or selects and loads the first frame
	 * when none is selected. Switching back to a phoneme tab therefore keeps
	 * the frame the user was editing, like SpectDisplay::OnActivate().
	 */
	public void selectFirstFrame() {
		if (mapPanels.isEmpty())
			return;
		for (Map.Entry<JPanel, SpectFrameModel> entry : mapPanels.entrySet()) {
			if (entry.getValue().selected) {
				entry.getKey().requestFocus();
				showFrameValues(entry.getKey());
				return;
			}
		}
		Map.Entry<JPanel, SpectFrameModel> entry = mapPanels.entrySet().iterator().next();
		entry.getKey().requestFocus();
		refreshFrame(entry.getKey());
	}

	/**
	 * Returns the time from the given frame to the next keyframe in
	 * milliseconds. The currently displayed frames are used, so the result is
	 * correct while zooming or after cut/paste operations.
	 *
	 * @param frame frame whose length is wanted
	 * @param plus  whether this frame's own length adjustment is included
	 * @return length in milliseconds
	 */
	public float getFrameLength(SpectFrameModel frame, boolean plus) {
		ArrayList<SpectFrameModel> frames = new ArrayList<SpectFrameModel>(mapPanels.values());
		return SpectSeqModel.getFrameLength(frames, frames.indexOf(frame), plus);
	}

	/**
	 * Sets the length from the given frame to the next keyframe. Only the
	 * difference from the unadjusted length is stored, matching
	 * {@code FormantDlg::GetValues()} in espeakedit.
	 *
	 * @param frame    frame being edited
	 * @param lengthMs requested length in milliseconds
	 */
	public void setFrameLength(SpectFrameModel frame, int lengthMs) {
		if (frame == null)
			return;
		frame.length_adjust = (float) (lengthMs - getFrameLength(frame, false));
	}

	public void refreshFrame(JPanel currentPanel) {

		SpectFrameModel frameToLoad = mapPanels.get(currentPanel);
		if (frameToLoad == null)
			return;
		frameToLoad.selected = true;
		selectedFrames.clear();
		selectedFrames.add(frameToLoad);

		for (Map.Entry<JPanel, SpectFrameModel> entry : mapPanels.entrySet()) {
			if (!entry.getValue().equals(frameToLoad)) {
				Border raisedbevel = BorderFactory.createRaisedBevelBorder();
				Border loweredbevel = BorderFactory.createLoweredBevelBorder();
				entry.getValue().selected = false;
				entry.getKey().setBorder(
						BorderFactory.createCompoundBorder(raisedbevel,
								loweredbevel));
			}
		}
		currentPanel.setBorder(BorderFactory.createTitledBorder(null, "Amplitude", 1, 2));
		showFrameValues(currentPanel);
	}

	/**
	 * Loads the dialog and spinner values for {@code currentPanel} without
	 * changing which frames are selected. Used when a frame is Ctrl-clicked or
	 * when the frame list is redrawn while preserving a multi-selection.
	 */
	private void showFrameValues(JPanel currentPanel) {
		SpectFrameModel frameToLoad = mapPanels.get(currentPanel);
		if (frameToLoad == null)
			return;
		currentPanel.requestFocus();
		MainWindow mainW = MainWindow.getMainWindow();
		mainW.focusedFrame = frameToLoad;
		mainW.focusedPanel = currentPanel;

		Peak_t[] peaks = frameToLoad.peaks;
		String value;

		for (int i = 0; i < MainWindow.tfFreq.size(); i++) {
			MainWindow.tfFreq.get(i).setText("" + peaks[i].pkfreq);
		}
		for (int i = 0; i < MainWindow.tfHeight.size(); i++) {
			MainWindow.tfHeight.get(i).setText("" + (peaks[i].pkheight >> 6));
		}
		for (int i = 0; i < MainWindow.tfWidth.size(); i++) {
			value = (peaks[i].pkright == peaks[i].pkwidth) ? ("" + (peaks[i].pkright / 2))
					: ("" + (peaks[i].pkright / 2) + "/" + (peaks[i].pkwidth / 2));
			MainWindow.tfWidth.get(i).setText(value);
		}
		for (int i = 0; i < MainWindow.tfBw.size(); i++) {
			MainWindow.tfBw.get(i).setText("" + (peaks[i + 1].klt_bw));
		}
		for (int i = 0; i < MainWindow.tfAp.size(); i++) {
			MainWindow.tfAp.get(i).setText("" + (peaks[i + 1].klt_ap));
		}
		for (int i = 0; i < MainWindow.tfBp.size(); i++) {
			MainWindow.tfBp.get(i).setText("" + (peaks[i + 1].klt_bp));
		}

		MainWindow.tfmS.setText(String.valueOf((int) (getFrameLength(frameToLoad, true) + 0.5f)));
		MainWindow.spampF.setValue(frameToLoad.amp_adjust);

		short[] klatt = frameToLoad.klatt_param;
		if (klatt != null) {
			if (klatt.length > 0) MainWindow.spAV.setValue((int) klatt[0]);
			if (klatt.length > 1) MainWindow.spFNZ.setValue((int) klatt[1]);
			if (klatt.length > 2) MainWindow.spTilt.setValue((int) klatt[2]);
			if (klatt.length > 3) MainWindow.spAspr.setValue((int) klatt[3]);
			if (klatt.length > 4) MainWindow.spSkew.setValue((int) klatt[4]);
			if (klatt.length > 5) MainWindow.spkopen.setValue((int) klatt[5]);
			if (klatt.length > 6) MainWindow.spAVp.setValue((int) klatt[6]);
			if (klatt.length > 7) MainWindow.spFric.setValue((int) klatt[7]);
			if (klatt.length > 8) MainWindow.spFricBP.setValue((int) klatt[8]);
			if (klatt.length > 9) MainWindow.spTurb.setValue((int) klatt[9]);
		}

		// Sequence-wide values are the same for every frame; refresh the
		// spinners so they always describe the graph which is in focus.
		if (phoneme != null) {
			MainWindow.spampS.setValue((int) phoneme.spect.amplitude);
			MainWindow.spms.setValue(phoneme.spect.duration);
		}
	}

	/** Directory containing espeak-ng-data, taken from the editor settings. */
	private static String configuredDataPath() {
		MainWindow window = MainWindow.getMainWindow();
		if (window != null && window.eventHandlers != null)
			return window.eventHandlers.getDataPath();
		return new File("../espeak-ng").getAbsolutePath();
	}
	
	/**
	 * Replays the phoneme which this keyframe sequence belongs to.  The
	 * current in-memory peaks are synthesised directly by espeak-ng's wave
	 * generator through JNI, so edits made in the graph are audible.  No
	 * external espeak-ng/aplay process is started.
	 */
	private void playCurrentPhoneme() {
		if ((fileName == null) || fileName.isEmpty())
			return;

		MainWindow window = MainWindow.getMainWindow();
		String language = "en";
		if (window != null)
			language = new EspeakNg(window).getVoiceFromSelection();

		final String voice = language;
		final String dataPath = configuredDataPath();
		final SpectSeqModel source = phoneme;

		Thread playback;
		if (source != null) {
			// Copy the current GUI edits into the native sequence before the
			// playback thread reads it.
			source.prepareForPlayback();
			final SpectSeq spect = source.spect;
			playback = new Thread(
					() -> ESpeakService.playSpectSeq(spect, voice, dataPath),
					"phoneme-playback");
		} else {
			final String phonemeName = fileName;
			playback = new Thread(
					() -> ESpeakService.playPhoneme(phonemeName, voice, dataPath),
					"phoneme-playback");
		}
		playback.setDaemon(true);
		playback.start();
	}

	/**
	 * Returns the frames in display order. This is the order the reference
	 * editor uses for keyframe navigation and interpolation.
	 */
	private ArrayList<SpectFrameModel> displayedFrames() {
		return new ArrayList<SpectFrameModel>(mapPanels.values());
	}

	private int panelIndex(JPanel panel) {
		int index = 0;
		for (JPanel current : mapPanels.keySet()) {
			if (current == panel)
				return index;
			index++;
		}
		return -1;
	}

	private void repaintAllFrames() {
		for (JPanel panel : mapPanels.keySet()) {
			panel.repaint();
			panel.revalidate();
		}
	}

	/**
	 * Inserts the clipboard frames before {@code index}, shifting their times
	 * and the times of the following frames to make room, matching
	 * {@code SpectSeq::ClipboardInsert()} (SHIFT+CTRL+V).
	 */
	private void insertClipboardFrames(ArrayList<SpectFrameModel> frames, int index) {
		if (copyFrames.isEmpty())
			return;

		int insertAt = index;
		if (insertAt < 0 || insertAt > frames.size())
			insertAt = frames.size();
		float timeOffset = (float) copyFrames.get(0).time;
		float baseTime = insertAt < frames.size()
				? (float) frames.get(insertAt).time
				: (frames.isEmpty() ? 0f
						: (float) frames.get(frames.size() - 1).time);
		float timeInc = 0f;
		ArrayList<SpectFrameModel> inserted = new ArrayList<SpectFrameModel>();
		for (SpectFrameModel source : copyFrames) {
			SpectFrameModel copy = cloneFrame(source);
			copy.time = source.time + (baseTime - timeOffset);
			timeInc = (float) (copy.time - baseTime)
					+ (float) (copy.length / 1000.0);
			inserted.add(copy);
		}
		for (int i = insertAt; i < frames.size(); i++)
			frames.get(i).time += timeInc;
		frames.addAll(insertAt, inserted);
		showFrames(frames, filePanel, mapPanels);
		loadFrameAt(insertAt);
	}

	/**
	 * Copies the peaks and Klatt parameters of the nearest keyframe in
	 * {@code direction} into {@code target}. This mirrors
	 * {@code SpectSeq::CopyDown()} and the CTRL+D / SHIFT+CTRL+D shortcuts.
	 *
	 * @param target    frame which receives the peaks
	 * @param direction -1 for the previous keyframe, +1 for the next one
	 */
	void copyDown(JPanel target, int direction) {
		SpectFrameModel destination = mapPanels.get(target);
		if (destination == null)
			return;

		ArrayList<JPanel> panels = new ArrayList<JPanel>(mapPanels.keySet());
		int index = panels.indexOf(target);
		if (index < 0)
			return;

		for (int i = index + direction; i >= 0 && i < panels.size(); i += direction) {
			SpectFrameModel source = mapPanels.get(panels.get(i));
			if (source != null && source.keyframe) {
				copyPeaks(source, destination);
				destination.keyframe = true;
				refreshFrame(target);
				repaintAllFrames();
				return;
			}
		}
	}

	/**
	 * Zeroes all peaks of a frame and clears its keyframe flag, matching
	 * {@code SpectFrame::ZeroPeaks()} (CTRL+Z).
	 */
	void zeroPeaks(SpectFrameModel frame) {
		if (frame == null)
			return;
		if (frame.peaks != null) {
			for (Peak_t peak : frame.peaks) {
				if (peak != null)
					peak.pkheight = 0;
			}
		}
		frame.keyframe = false;
	}

	/**
	 * Shows or removes the interpolated peaks between keyframes, matching
	 * {@code SpectSeq::InterpolatePeaks()} (CTRL+Q / SHIFT+CTRL+Q). The
	 * intermediate frames deliberately keep {@code keyframe == false} so they
	 * are still treated as non-keyframes while the interpolation is displayed.
	 */
	void interpolatePeaks(boolean show) {
		ArrayList<SpectFrameModel> frames = displayedFrames();
		if (!show) {
			for (SpectFrameModel frame : frames) {
				if (!frame.keyframe)
					zeroPeaks(frame);
			}
			repaintAllFrames();
			return;
		}

		int peakCount = 9;
		for (int peak = 0; peak < peakCount; peak++) {
			int previousIndex = -1;
			double previousTime = 0;

			for (int i = 0; i < frames.size(); i++) {
				SpectFrameModel current = frames.get(i);
				if (!current.keyframe
						|| current.peaks == null
						|| current.peaks[peak] == null)
					continue;

				if (previousIndex >= 0) {
					SpectFrameModel previous = frames.get(previousIndex);
					double interval = current.time - previousTime;
					for (int j = previousIndex + 1; j < i; j++) {
						SpectFrameModel middle = frames.get(j);
						if (middle.peaks == null
								|| middle.peaks[peak] == null)
							continue;
						double ratio = interval != 0
								? (middle.time - previousTime) / interval
								: 0;
						Peak_t a = previous.peaks[peak];
						Peak_t b = current.peaks[peak];
						Peak_t m = middle.peaks[peak];
						m.pkfreq = (short) (a.pkfreq
								+ (int) ((b.pkfreq - a.pkfreq) * ratio));
						m.pkheight = (short) (a.pkheight
								+ (int) ((b.pkheight - a.pkheight) * ratio));
						m.pkwidth = (short) (a.pkwidth
								+ (int) ((b.pkwidth - a.pkwidth) * ratio));
						m.pkright = (short) (a.pkright
								+ (int) ((b.pkright - a.pkright) * ratio));
					}
				}

				previousIndex = i;
				previousTime = current.time;
			}
		}
		repaintAllFrames();
	}

	/**
	 * Copies peaks, Klatt parameters and the keyframe flag from one frame to
	 * another, following {@code SpectFrame::CopyPeaks()}.
	 */
	static void copyPeaks(SpectFrameModel source, SpectFrameModel destination) {
		if (source == null || destination == null)
			return;

		destination.keyframe = source.keyframe;
		if (source.peaks != null && destination.peaks != null) {
			int count = Math.min(source.peaks.length,
					destination.peaks.length);
			for (int i = 0; i < count; i++) {
				Peak_t from = source.peaks[i];
				Peak_t to = destination.peaks[i];
				if (from == null || to == null)
					continue;
				to.pkfreq = from.pkfreq;
				to.pkheight = from.pkheight;
				to.pkwidth = from.pkwidth;
				to.pkright = from.pkright;
				to.klt_bw = from.klt_bw;
				to.klt_ap = from.klt_ap;
				to.klt_bp = from.klt_bp;
			}
		}
		if (source.klatt_param != null && destination.klatt_param != null) {
			System.arraycopy(source.klatt_param, 0,
					destination.klatt_param, 0, Math.min(
							source.klatt_param.length,
							destination.klatt_param.length));
		}
	}

	/**
	 * Creates a deep copy of a frame, so clipboard operations do not alias the
	 * frames still displayed in the graph.
	 */
	static SpectFrameModel cloneFrame(SpectFrameModel source) {
		SpectFrameModel copy = new SpectFrameModel();
		if (source == null)
			return copy;

		copy.time = source.time;
		copy.pitch = source.pitch;
		copy.length = source.length;
		copy.length_adjust = source.length_adjust;
		copy.dx = source.dx;
		copy.nx = source.nx;
		copy.rms = source.rms;
		copy.primarkers = source.primarkers;
		copy.amp_adjust = source.amp_adjust;
		copy.amplitude = source.amplitude;
		copy.keyframe = source.keyframe;
		copy.selected = source.selected;
		copy.max_x = source.max_x;
		copy.max_y = source.max_y;

		if (source.markers != null)
			copy.markers = source.markers.clone();
		if (source.klatt_param != null)
			copy.klatt_param = source.klatt_param.clone();
		if (source.spect_data != null)
			copy.spect_data = source.spect_data.clone();
		if (source.formants != null) {
			copy.formants = new Formant_t[source.formants.length];
			for (int i = 0; i < source.formants.length; i++) {
				Formant_t formant = source.formants[i];
				if (formant != null)
					copy.formants[i] = new Formant_t(formant.freq,
							formant.bandw);
			}
		}
		if (source.peaks != null) {
			copy.peaks = new Peak_t[source.peaks.length];
			for (int i = 0; i < source.peaks.length; i++) {
				Peak_t peak = source.peaks[i];
				if (peak != null)
					copy.peaks[i] = new Peak_t(peak.pkfreq, peak.pkheight,
							peak.pkwidth, peak.pkright, peak.klt_bw,
							peak.klt_ap, peak.klt_bp);
			}
		}
		return copy;
	}

	private void loadFrameAt(int index) {
		int i = 0;
		for (JPanel panel : mapPanels.keySet()) {
			if (i == index) {
				panel.requestFocus();
				refreshFrame(panel);
				return;
			}
			i++;
		}
	}

	/**
	 * Selects and loads the frame at {@code index}. Used by the pitch envelope
	 * editor when the user clicks a point in the sequence.
	 */
	public void selectFrame(int index) {
		if (mapPanels.isEmpty())
			return;
		if (index < 0)
			index = 0;
		if (index >= mapPanels.size())
			index = mapPanels.size() - 1;
		loadFrameAt(index);
		repaintAllFrames();
	}

	/**
	 * Synthesises and plays just the selected keyframe, following
	 * {@code SpectFrame::MakeWaveF(0, ...)} (F1). The frame is wrapped in a
	 * one-frame sequence so the existing native synthesiser can play it.
	 */
	private void playChild(JPanel panel) {
		SpectFrameModel frame = mapPanels.get(panel);
		if (phoneme == null || frame == null) {
			playCurrentPhoneme();
			return;
		}

		phoneme.prepareForPlayback();

		SpectFrame spectFrame = new SpectFrame();
		SpectSeqModel.syncFrame(frame, spectFrame);
		spectFrame.keyframe = 1;

		SpectSeq single = new SpectSeq();
		single.frames = new SpectFrame[] { spectFrame };
		single.numframes = 1;
		single.amplitude = phoneme.spect.amplitude;
		if (single.amplitude <= 0)
			single.amplitude = 100;
		single.duration = phoneme.spect.duration;
		single.pitchenv = phoneme.spect.pitchenv;
		single.pitch1 = phoneme.spect.pitch1;
		single.pitch2 = phoneme.spect.pitch2;
		single.grid = phoneme.spect.grid;
		single.bass_reduction = phoneme.spect.bass_reduction;
		single.max_x = phoneme.spect.max_x;
		single.max_y = phoneme.spect.max_y;
		single.file_format = phoneme.spect.file_format;

		MainWindow window = MainWindow.getMainWindow();
		String language = "en";
		if (window != null)
			language = new EspeakNg(window).getVoiceFromSelection();

		final String voice = language;
		final String dataPath = configuredDataPath();
		Thread playback = new Thread(
				() -> ESpeakService.playSpectSeq(single, voice, dataPath),
				"frame-playback");
		playback.setDaemon(true);
		playback.start();
	}

	/**
	 * Interpolates the frame against its neighbours, asking for the percentage
	 * like the reference editor's CTRL+I menu item.
	 */
	private void interpolateCurrent(JPanel panel) {
		SpectFrameModel target = mapPanels.get(panel);
		if (target == null)
			return;
		ArrayList<SpectFrameModel> frames = displayedFrames();
		int index = frames.indexOf(target);
		SpectFrameModel previous = null;
		SpectFrameModel next = null;
		for (int i = index - 1; i >= 0; i--) {
			if (frames.get(i).keyframe) {
				previous = frames.get(i);
				break;
			}
		}
		for (int i = index + 1; i < frames.size(); i++) {
			if (frames.get(i).keyframe) {
				next = frames.get(i);
				break;
			}
		}
		if (previous == null) {
			JOptionPane.showMessageDialog(panel, "No previous keyframe");
			return;
		}
		if (next == null) {
			JOptionPane.showMessageDialog(panel, "No subsequent keyframe");
			return;
		}
		String input = JOptionPane
				.showInputDialog("Input interpolation percentage!");
		if (input == null)
			return;
		try {
			int percentage = Integer.parseInt(input.trim());
			interpolateAdjacent(previous, target, next, percentage);
			refreshFrame(panel);
			repaintAllFrames();
		} catch (NumberFormatException e) {
			JOptionPane.showMessageDialog(null, "Please enter a number");
		}
	}

	/**
	 * Builds the right-click menu that mirrors espeakedit's "Spect" popup.
	 */
	private void showSpectPopup(final JPanel panel, int x, int y) {
		SpectFrameModel frame = mapPanels.get(panel);
		if (frame == null)
			return;

		JPopupMenu popup = new JPopupMenu();

		JMenuItem copyDown = new JMenuItem("Copy Peaks Down\tCTRL+D");
		copyDown.addActionListener(a -> copyDown(panel, -1));
		popup.add(copyDown);

		JMenuItem copyUp = new JMenuItem("Copy Peaks Up\tSHIFT+CTRL+D");
		copyUp.addActionListener(a -> copyDown(panel, 1));
		popup.add(copyUp);

		JMenuItem grid = new JMenuItem("Grid (toggle)\tCTRL+G");
		grid.addActionListener(a -> {
			gridEnable = !gridEnable;
			repaintAllFrames();
		});
		popup.add(grid);

		JMenuItem interpolate = new JMenuItem("Interpolate (percentage)\tCTRL+I");
		interpolate.addActionListener(a -> interpolateCurrent(panel));
		popup.add(interpolate);

		JMenuItem klatt = new JMenuItem("Convert sequence to Klatt format\tCTRL+K");
		klatt.addActionListener(a -> {
			// The reference editor's SetKlattDefaults() action is commented
			// out, so this shortcut is intentionally a no-op.
		});
		popup.add(klatt);

		JMenuItem constructVowel = new JMenuItem("Construct Vowel\tCTRL+O");
		constructVowel.addActionListener(a -> {
			// ConstructVowel() is incomplete in the reference editor.
		});
		popup.add(constructVowel);

		JMenuItem marker = new JMenuItem("Marker (toggle)\tCTRL+N");
		marker.addActionListener(a -> {
			String[] possibleValues = { "0", "1", "2", "3", "4", "5",
					"6", "7" };
			Object choice = JOptionPane.showInputDialog(panel, "Marker",
					"Toggle marker", JOptionPane.PLAIN_MESSAGE, null,
					possibleValues, possibleValues[1]);
			if (choice == null)
				return;
			int markerIndex = Integer.parseInt(choice.toString());
			frame.markers[markerIndex] = !frame.markers[markerIndex];
			repaintAllFrames();
		});
		popup.add(marker);

		JMenuItem showInterpolation = new JMenuItem("Show Interpolation\tCTRL+Q");
		showInterpolation.addActionListener(a -> interpolatePeaks(true));
		popup.add(showInterpolation);

		JMenuItem hideInterpolation = new JMenuItem("Hide Interpolation\tSHIFT+CTRL+Q");
		hideInterpolation.addActionListener(a -> interpolatePeaks(false));
		popup.add(hideInterpolation);

		JMenuItem zero = new JMenuItem("Zero Peaks\tCTRL+Z");
		zero.addActionListener(a -> {
			zeroPeaks(frame);
			refreshFrame(panel);
			repaintAllFrames();
		});
		popup.add(zero);

		JMenu markers = new JMenu("Toggle Marker");
		String[] markerLabels = { "1  Vowel break point",
				"2  Reduce length changes", "3  Break F0 to F2",
				"4  Break. All formants",
				"5  Allow greater rate of formant change", "6  Trill",
				"7  Defer wav mixing" };
		for (int i = 0; i < markerLabels.length; i++) {
			final int markerIndex = i + 1;
			JMenuItem item = new JMenuItem(markerLabels[i]);
			item.addActionListener(a -> {
				frame.markers[markerIndex] = !frame.markers[markerIndex];
				repaintAllFrames();
			});
			markers.add(item);
		}
		popup.add(markers);

		JMenuItem applyVoice = new JMenuItem(
				"Apply the formant adjustments from a voice file\tF10");
		applyVoice.addActionListener(a -> applyVoiceMods(panel));
		popup.add(applyVoice);

		popup.addSeparator();

		JMenuItem playSelected = new JMenuItem("Play Selected SpectFrameModel\tF1");
		playSelected.addActionListener(a -> playChild(panel));
		popup.add(playSelected);

		JMenuItem playAll = new JMenuItem("Play All\tF2");
		playAll.addActionListener(a -> playCurrentPhoneme());
		popup.add(playAll);

		JMenuItem playSpectrum = new JMenuItem("Play Selected Spectrum\tF3");
		playSpectrum.addActionListener(a -> playSelectedSpectrum(panel));
		popup.add(playSpectrum);

		popup.show(panel, x, y);
	}

	/**
	 * Plays the stored harmonic spectrum of the frame (F3), mirroring
	 * {@code SpectFrame::MakeWaveF(1, ...)}.
	 */
	private void playSelectedSpectrum(JPanel panel) {
		SpectFrameModel frame = mapPanels.get(panel);
		if (frame == null)
			return;
		int duration = 0;
		if (phoneme != null && phoneme.spect != null)
			duration = phoneme.spect.duration;
		final byte[] wav = MakeWave.makeWaveF(frame,
				duration);
		if (wav == null) {
			JOptionPane.showMessageDialog(panel,
					"No spectrum data in this frame");
			return;
		}
		Thread playback = new Thread(() -> ESpeakService.playWav(wav),
				"spectrum-playback");
		playback.setDaemon(true);
		playback.start();
	}

	/**
	 * Applies the formant adjustments of the voice file selected in
	 * Options -&gt; Set paths to the current frame (F10).
	 */
	private void applyVoiceMods(JPanel panel) {
		SpectFrameModel frame = mapPanels.get(panel);
		if (frame == null)
			return;
		File voiceFile = EventHandlers.getFolders().get(Command.VOICE_FILE);
		if (voiceFile == null || !voiceFile.isFile()) {
			logger.warn("Voice file to modify formant peaks is not set");
			return;
		}
		try {
			VoiceFormant adjustment = VoiceFormant.loadVoice(voiceFile);
			adjustment.applyVoiceMods(frame);
			refreshFrame(panel);
			repaintAllFrames();
		} catch (java.io.IOException e) {
			logger.warn("Can't read voice: " + voiceFile.getAbsolutePath(), e);
		}
	}

	KeyListener keyListener = new KeyListener() {

		@Override
		public void keyPressed(KeyEvent ke) {
			int x_incr = 0;
			int y_incr = 0;
			final int[] incr_1 = { 4, 4, 4, 8, 8, 8, 8, 8, 8 };
			final int[] incr_2 = { 8, 8, 20, 20, 20, 20, 25, 25, 25 };

			final int MAX_DISPLAY_FREQ = 9500;

			JPanel prev = null, curr, next = null;
			curr = (JPanel) ke.getSource();

			next = curr;
			prev = curr;

			for (Iterator<JPanel> i = mapPanels.keySet().iterator(); i
					.hasNext();) {
				JPanel element = i.next();

				if (element.equals(curr)) {
					if (i.hasNext()) {
						next = i.next();
					}
					break;
				}
				prev = element;

			}

			SpectFrameModel frameToLoad = mapPanels.get(curr);

			boolean shift = ke.isShiftDown();
			boolean control = ke.isControlDown();

			if (shift) {
				x_incr = incr_1[sel_peak];
				y_incr = 0x20;
			} else {
				x_incr = incr_2[sel_peak];
				y_incr = 0x80;
			}

			switch (ke.getKeyCode()) { // frequency ++
			case KeyEvent.VK_RIGHT: {
				short freq = frameToLoad.peaks[sel_peak].pkfreq;
				freq = (short) (freq - (freq % x_incr) + x_incr);
				if (freq >= MAX_DISPLAY_FREQ) {
					freq = MAX_DISPLAY_FREQ;
				}
				frameToLoad.peaks[sel_peak].pkfreq = freq;
				adjustPeaks(frameToLoad, sel_peak, 1);
				refreshFrame(curr);
				curr.repaint();
				curr.validate();
				break;
			}
			case KeyEvent.VK_LEFT: { // frequency --
				short freq = frameToLoad.peaks[sel_peak].pkfreq;
				freq = (short) (freq - (freq % x_incr) - x_incr);
				if (freq < 50) {
					freq = 50;
				}
				frameToLoad.peaks[sel_peak].pkfreq = freq;
				adjustPeaks(frameToLoad, sel_peak, -1);
				refreshFrame(curr);
				curr.validate();
				curr.repaint();
				break;
			}
			case KeyEvent.VK_UP: {// height ++
				short height = frameToLoad.peaks[sel_peak].pkheight;
				height = (short) (height - (height % y_incr) + y_incr);
				if (height >= 0x7fff || height < 0) {
					height = 0x7fff;
				}
				frameToLoad.peaks[sel_peak].pkheight = height;
				frameToLoad.keyframe = true;
				refreshFrame(curr);
				curr.validate();
				curr.repaint();
				break;
			}
			case KeyEvent.VK_DOWN: { // height --
				short height = frameToLoad.peaks[sel_peak].pkheight;
				height = (short) (height - (height % y_incr) - y_incr);
				if (height <= 0) {
					height = 0;
					frameToLoad.peaks[sel_peak].pkheight = height;
					frameToLoad.keyframe = SpectSeqModel
							.isKeyframe(frameToLoad.peaks);
				} else {
					frameToLoad.peaks[sel_peak].pkheight = height;
				}
				refreshFrame(curr);
				curr.validate();
				curr.repaint();
				break;
			}
			case KeyEvent.VK_PERIOD: { // width++, SHIFT gives '>' (width += 2)
				Peak_t peak = frameToLoad.peaks[sel_peak];
				if (shift) {
					peak.pkright += 2;
					peak.pkwidth += 2;
				} else if (control) {
					if (sel_peak < 3) {
						peak.pkright += 5;
						peak.pkwidth -= 5;
					}
				} else {
					peak.pkright += 10;
					peak.pkwidth += 10;
				}
				clampPeakWidth(peak);
				refreshFrame(curr);
				curr.validate();
				curr.repaint();
				break;
			}
			case KeyEvent.VK_COMMA: { // width--, SHIFT gives '<' (width -= 2)
				Peak_t peak = frameToLoad.peaks[sel_peak];
				if (shift) {
					peak.pkright -= 2;
					peak.pkwidth -= 2;
				} else if (control) {
					if (sel_peak < 3) {
						peak.pkright -= 5;
						peak.pkwidth += 5;
					}
				} else {
					peak.pkwidth -= 10;
					peak.pkright -= 10;
				}
				clampPeakWidth(peak);
				refreshFrame(curr);
				curr.validate();
				curr.repaint();
				break;
			}
			case KeyEvent.VK_LESS: { // width -= 2 on keyboards which send '<'
				Peak_t peak = frameToLoad.peaks[sel_peak];
				peak.pkright -= 2;
				peak.pkwidth -= 2;
				clampPeakWidth(peak);
				refreshFrame(curr);
				curr.validate();
				curr.repaint();
				break;
			}
			case KeyEvent.VK_GREATER: { // width += 2 on keyboards which send '>'
				Peak_t peak = frameToLoad.peaks[sel_peak];
				peak.pkright += 2;
				peak.pkwidth += 2;
				clampPeakWidth(peak);
				refreshFrame(curr);
				curr.validate();
				curr.repaint();
				break;
			}

			case KeyEvent.VK_OPEN_BRACKET: { // right slope width--
				Peak_t peak = frameToLoad.peaks[sel_peak];
				peak.pkright -= 10;
				clampPeakWidth(peak);
				refreshFrame(curr);
				curr.validate();
				curr.repaint();
				break;
			}
			case KeyEvent.VK_CLOSE_BRACKET: { // right slope width++
				Peak_t peak = frameToLoad.peaks[sel_peak];
				peak.pkright += 10;
				clampPeakWidth(peak);
				refreshFrame(curr);
				curr.validate();
				curr.repaint();
				break;
			}
			case KeyEvent.VK_SLASH: { // make peak symetrical
				int i = frameToLoad.peaks[sel_peak].pkright
						+ frameToLoad.peaks[sel_peak].pkwidth;
				Peak_t peak = frameToLoad.peaks[sel_peak];
				peak.pkright = (short) (i / 2);
				peak.pkwidth = (short) (i / 2);
				clampPeakWidth(peak);
				refreshFrame(curr);
				curr.validate();
				curr.repaint();
				break;
			}
			case KeyEvent.VK_F1: { // play just the selected keyframe
				playChild(curr);
				break;
			}
			case KeyEvent.VK_F2: { // replay the phoneme represented by this keyframe sequence
				playCurrentPhoneme();
				break;
			}
			case KeyEvent.VK_F3: { // play the stored spectrum of this frame
				playSelectedSpectrum(curr);
				break;
			}
			case KeyEvent.VK_F10: { // apply formant adjustments from voice file
				applyVoiceMods(curr);
				break;
			}
			case KeyEvent.VK_PAGE_UP: { // previous frame
				prev.requestFocus();
				refreshFrame(prev);
				for (Iterator<JPanel> i = mapPanels.keySet().iterator(); i
						.hasNext();) {
					JPanel element = i.next();

					element.repaint();
					element.revalidate();
				}

				break;
			}
			case KeyEvent.VK_PAGE_DOWN: { // next frame
				next.requestFocus();
				refreshFrame(next);

				for (Iterator<JPanel> i = mapPanels.keySet().iterator(); i
						.hasNext();) {
					JPanel element = i.next();

					element.repaint();
					element.revalidate();
				}
				break;
			}

			case KeyEvent.VK_Z: // previous peak
				if (sel_peak > 0) {
					sel_peak--;
					curr.repaint();
					curr.revalidate();
					repaintActive();

				}
				break;

			case KeyEvent.VK_X: // next peak
				if (sel_peak < 8) {
					sel_peak++;
					curr.repaint();
					curr.revalidate();
					repaintActive();
				}
				break;
			default: {
				if (!control && ke.getKeyCode() >= KeyEvent.VK_0
						&& ke.getKeyCode() <= KeyEvent.VK_9) {
					sel_peak = ke.getKeyCode() - KeyEvent.VK_0;
					if (sel_peak >= 9)
						sel_peak = 8;
					curr.repaint();
					curr.revalidate();
					repaintActive();
				}
				break;
			}
			}

			// control pressed down
			if (control) {
				switch (ke.getKeyCode()) {
				case KeyEvent.VK_A: { // CTRL-A
					for (Iterator<JPanel> i = mapPanels.keySet().iterator(); i
							.hasNext();) {
						JPanel element = i.next();
						element.setBorder(BorderFactory.createMatteBorder(1, 5,
								1, 1, Color.red));
						mapPanels.get(element).selected = true;
					}

					break;
				}
				case KeyEvent.VK_C: { // CTRL-C
					ArrayList<SpectFrameModel> copied = new ArrayList<SpectFrameModel>();
					for (SpectFrameModel frame : mapPanels.values()) {
						if (frame.selected)
							copied.add(cloneFrame(frame));
					}
					if (!copied.isEmpty()) {
						copyFrames.clear();
						copyFrames.addAll(copied);
					}
					break;
				}
				case KeyEvent.VK_X: { // CTRL-X
					ArrayList<SpectFrameModel> remaining = new ArrayList<SpectFrameModel>();
					ArrayList<SpectFrameModel> removed = new ArrayList<SpectFrameModel>();
					for (SpectFrameModel frame : mapPanels.values()) {
						if (frame.selected)
							removed.add(frame);
						else
							remaining.add(frame);
					}

					if (!removed.isEmpty()) {
						copyFrames.clear();
						for (SpectFrameModel frame : removed)
							copyFrames.add(cloneFrame(frame));
						showFrames(remaining, filePanel, mapPanels);
					}
					break;
				}
				case KeyEvent.VK_V: { // CTRL-V, SHIFT+CTRL-V inserts above
					if (copyFrames.isEmpty())
						break;

					ArrayList<SpectFrameModel> frames = displayedFrames();
					int index = panelIndex(curr);
					if (index < 0)
						index = frames.size();

					if (shift) {
						insertClipboardFrames(frames, index);
					} else {
						for (int i = 0; i < copyFrames.size()
								&& index + i < frames.size(); i++) {
							copyPeaks(copyFrames.get(i),
									frames.get(index + i));
						}
						showFrames(frames, filePanel, mapPanels);
						loadFrameAt(index);
					}
					break;
				}
				case KeyEvent.VK_D: { // CTRL-D / SHIFT+CTRL-D copy peaks
					copyDown(curr, shift ? 1 : -1);
					break;
				}
				case KeyEvent.VK_Q: { // CTRL-Q show, SHIFT+CTRL-Q hide interpolation
					interpolatePeaks(!shift);
					break;
				}
				case KeyEvent.VK_Z: { // CTRL-Z zero all peaks of the frame
					zeroPeaks(frameToLoad);
					refreshFrame(curr);
					curr.repaint();
					curr.revalidate();
					break;
				}
				case KeyEvent.VK_I: { // CTRL-I
					interpolateCurrent(curr);
					break;
				}
				case KeyEvent.VK_B: { // CTRL-B

					if (SpectFrameModel.bass_reduction) {
						SpectFrameModel.bass_reduction = false;
					} else {
						SpectFrameModel.bass_reduction = true;
						;
					}
					refreshFrame(curr);
					curr.repaint();
					curr.revalidate();
					break;
				}
				case KeyEvent.VK_G: { // CTRL-G toggle grid
					if (gridEnable) {
						gridEnable = false;
					} else {
						gridEnable = true;
					}
					refreshFrame(curr);
					curr.repaint();
					curr.revalidate();
					break;
				}
				case KeyEvent.VK_N: { // CTRL-N, toggle a numbered marker

					String[] possibleValues = { "0", "1", "2", "3", "4", "5",
							"6", "7" };
					Object choice = JOptionPane.showInputDialog(null, "Marker",
							"Toggle marker", JOptionPane.PLAIN_MESSAGE, null,
							possibleValues, possibleValues[1]);
					if (choice == null)
						break;
					int inputValue = Integer.parseInt(choice.toString());
					if (mapPanels.get(curr).markers[inputValue]) {
						mapPanels.get(curr).markers[inputValue] = false;
					} else {
						mapPanels.get(curr).markers[inputValue] = true;
					}
					refreshFrame(curr);
					curr.repaint();
					curr.revalidate();
					break;
				}
				case KeyEvent.VK_M: { // CTRL-M toggles the first (vowel centre) marker
					SpectFrameModel frame = mapPanels.get(curr);
					frame.markers[1] = !frame.markers[1];
					refreshFrame(curr);
					curr.repaint();
					curr.revalidate();
					break;
				}
				case KeyEvent.VK_S: { // CTRL-S
					Component selected = MainWindow.tabbedPaneGraphs.getSelectedComponent();
					if (selected instanceof JScrollPane) {
						SpectSeqModel temp = SpectSeqLoad.getSelectedSpectSeq((JScrollPane) selected);
						if (temp != null)
							SpectSeqSave.save(temp, new File(temp.path));
					}
					break;
				}
				case KeyEvent.VK_K: { // CTRL-K: SetKlattDefaults is a no-op in the reference
					break;
				}
				case KeyEvent.VK_O: { // CTRL-O: ConstructVowel is a no-op in the reference
					break;
				}
				}
			}
		}

		@Override
		public void keyReleased(KeyEvent ke) {
		}

		@Override
		public void keyTyped(KeyEvent ke) {
		}

	};
	/*
 	FIXME The scroll in this method cant be added, because all keyframes are added not inside scrollbar, 
 	but nearby it. Thats why it show all graphs, but not scrolling inside the tab pane. 
	 */

	public void showFrames(ArrayList<SpectFrameModel> frames,
			final JPanel filePanel2, final Map<JPanel, SpectFrameModel> mapPanels) {
		filePanel2.removeAll();
		mapPanels.clear();
		Dimension size = new Dimension();
		int y = 5;
		if (!frames.isEmpty()) {
			for (int i = 0; i < frames.size(); i++) {

				SpectFrameModel currentFrame = frames.get(i);
				if (max_x < currentFrame.max_x)
					max_x = currentFrame.max_x;
				max_y = currentFrame.max_y;
				final JPanel keyframe = new Draw(currentFrame, keyframeWidth);

				Border raisedbevel = BorderFactory.createRaisedBevelBorder();
				Border loweredbevel = BorderFactory.createLoweredBevelBorder();
				keyframe.setBounds(10, y, keyframeWidth, keyframeHeight);
				// Keyframes are creamy, non-keyframes white, like espeakedit.
				keyframe.setBackground(currentFrame.keyframe
						? new Color(255, 253, 250)
						: Color.WHITE);
				keyframe.setBorder(currentFrame.selected
						? BorderFactory.createMatteBorder(1, 5, 1, 1, Color.red)
						: BorderFactory.createCompoundBorder(raisedbevel,
								loweredbevel));
				keyframe.setVisible(true);
				y += keyframeHeight + 5;
				keyframe.addKeyListener(keyListener);

				keyframe.addMouseListener(new MouseListener() {
					public void mouseClicked(MouseEvent e) {

						if ((e.getModifiers() & ActionEvent.CTRL_MASK) == ActionEvent.CTRL_MASK) {
							SpectFrameModel f = mapPanels.get(keyframe);

							if (!f.selected) {
								keyframe.setBorder(BorderFactory
										.createMatteBorder(1, 5, 1, 1,
												Color.red));
								f.selected = true;
							} else {
								Border raisedbevel = BorderFactory
										.createRaisedBevelBorder();
								Border loweredbevel = BorderFactory
										.createLoweredBevelBorder();
								keyframe.setBorder(BorderFactory
										.createCompoundBorder(raisedbevel,
												loweredbevel));
								f.selected = false;
							}
							selectedFrames.clear();
							for (SpectFrameModel selected : mapPanels.values()) {
								if (selected.selected)
									selectedFrames.add(selected);
							}
							showFrameValues(keyframe);
						} else {
							Border raisedbevel = BorderFactory
									.createRaisedBevelBorder();
							Border loweredbevel = BorderFactory
									.createLoweredBevelBorder();
							keyframe.setBorder(BorderFactory
									.createCompoundBorder(raisedbevel,
											loweredbevel));
							refreshFrame((JPanel) e.getSource());
							keyframe.requestFocus();
						}

						if (e.getSource().equals(filePanel2)) {
							selectedFrames.clear();

							for (Map.Entry<JPanel, SpectFrameModel> entry : mapPanels
									.entrySet()) {

								Border raisedbevel = BorderFactory
										.createRaisedBevelBorder();
								Border loweredbevel = BorderFactory
										.createLoweredBevelBorder();
								entry.getValue().selected = false;
								entry.getKey().setBorder(
										BorderFactory.createCompoundBorder(
												raisedbevel, loweredbevel));
							}

						}
					}

					@Override
					public void mouseEntered(MouseEvent arg0) {
					}

					@Override
					public void mouseExited(MouseEvent arg0) {
					}

					@Override
					public void mousePressed(MouseEvent event) {
						maybeShowPopup(event);
					}

					@Override
					public void mouseReleased(MouseEvent event) {
						maybeShowPopup(event);
					}

					private void maybeShowPopup(MouseEvent event) {
						if (event.isPopupTrigger()) {
							event.consume();
							showSpectPopup(keyframe, event.getX(),
									event.getY());
						}
					}
				});

				filePanel2.add(keyframe);
				size = new Dimension(keyframe.getWidth()+15, y+5);
				mapPanels.put(keyframe, currentFrame);

			}
			JPanel selectedPanel = null;
			for (Map.Entry<JPanel, SpectFrameModel> entry : mapPanels.entrySet()) {
				if (entry.getValue().selected) {
					selectedPanel = entry.getKey();
					break;
				}
			}
			if (selectedPanel != null)
				showFrameValues(selectedPanel);
			else
				selectFirstFrame();

		}

		filePanel2.setPreferredSize(size);
		filePanel2.revalidate();
		filePanel2.repaint();
		filePanel2.addKeyListener(keyListener);

	}

	/**
	 * Keeps the left and right slopes of a peak at least 50 units wide, as the
	 * reference editor does after every peak edit.
	 */
	private static void clampPeakWidth(Peak_t peak) {
		if (peak == null)
			return;
		if (peak.pkwidth < 50)
			peak.pkwidth = 50;
		if (peak.pkright < 50)
			peak.pkright = 50;
	}

	//
	public void adjustPeaks(SpectFrameModel currentFrame, int curr_peak, int i) {
		if (i < 0) {
			for (int n = curr_peak - 1; n >= 0; n--) {
				if (currentFrame.peaks[n].pkfreq > currentFrame.peaks[n + 1].pkfreq - 100) {
					currentFrame.peaks[n].pkfreq = (short) (currentFrame.peaks[n + 1].pkfreq - 100);
				}
			}
		}
		if (i > 0) {
			for (int n = curr_peak + 1; n < 9; n++) {
				if (currentFrame.peaks[n].pkfreq < currentFrame.peaks[n - 1].pkfreq + 100) {
					currentFrame.peaks[n].pkfreq = (short) (currentFrame.peaks[n - 1].pkfreq + 100);
				}
			}
		}
	}

	public void interpolateAdjacent(SpectFrameModel prev, SpectFrameModel curr, SpectFrameModel next) {
		String input = JOptionPane
				.showInputDialog("Input interpolation percentage!");
		if (input == null)
			return;
		try {
			interpolateAdjacent(prev, curr, next,
					Integer.parseInt(input.trim()));
		} catch (NumberFormatException e) {
			JOptionPane.showMessageDialog(null, "Please enter a number");
		}
	}

	/**
	 * Interpolates {@code curr} between {@code prev} and {@code next} by the
	 * given percentage, matching {@code SpectSeq::InterpolateAdjacent()}.
	 */
	public static void interpolateAdjacent(SpectFrameModel prev, SpectFrameModel curr, SpectFrameModel next,
			int percentage) {
		float ratio = (float) (percentage / 100.0);
		for (int n = 0; n < 9; n++) {
			Peak_t p = curr.peaks[n];
			Peak_t p1 = prev.peaks[n];
			Peak_t p2 = next.peaks[n];
			p.pkfreq = (short) (p1.pkfreq
					+ (int) ((p2.pkfreq - p1.pkfreq) * ratio));
			p.pkheight = (short) (p1.pkheight
					+ (int) ((p2.pkheight - p1.pkheight) * ratio));
			p.pkwidth = (short) (p1.pkwidth
					+ (int) ((p2.pkwidth - p1.pkwidth) * ratio));
			p.pkright = (short) (p1.pkright
					+ (int) ((p2.pkright - p1.pkright) * ratio));
		}
		curr.keyframe = true;
	}

	public void onZoom(int flag) {
		final ArrayList<SpectFrameModel> tmp = new ArrayList<SpectFrameModel>(mapPanels.values());

		if (flag < 0) {
			if (!(keyframeWidth / zoomAdjust < 335)) {
				keyframeWidth /= zoomAdjust;
				keyframeHeight = keyframeWidth / 4;
				showFrames(tmp,filePanel, mapPanels);
			}
		}
		if (flag > 0) {
			keyframeWidth *= zoomAdjust;
			keyframeHeight = keyframeWidth / 4;
			showFrames(tmp, filePanel, mapPanels);
		}
	}

	//	This method repaint borders of active textFields in MainWindow to indicate which peak is active.

	public void repaintActive(){
		for(int i = 0; i < 8; i++){
			JTextField tfFreq0 = new JTextField();
			Border default1 = tfFreq0.getBorder();

			if(sel_peak==i){
				if(i<7)MainWindow.tfFreq.get(i).setBorder(BorderFactory.createLineBorder(Color.BLUE, 2));
				if(i<8)MainWindow.tfHeight.get(i).setBorder(BorderFactory.createLineBorder(Color.BLUE, 2));
				if(i<6)MainWindow.tfWidth.get(i).setBorder(BorderFactory.createLineBorder(Color.BLUE, 2));
				continue;
			}
			if(i<7)MainWindow.tfFreq.get(i).setBorder(default1);
			if(i<8)MainWindow.tfHeight.get(i).setBorder(default1);
			if(i<6)MainWindow.tfWidth.get(i).setBorder(default1);

		}
	}

}
