package org.espeakng.jeditor.data;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;

/**
 * A read-only prosody graph modelled after the Prosody window of espeakedit.
 *
 * <p>The graph lays phonemes out from left to right, wraps them onto multiple
 * lines at word boundaries, draws a vertical separator at the start of every
 * word, marks stressed vowels and plots the measured pitch contour of each
 * voiced phoneme.</p>
 *
 * <p>It is used for the text which the Translate button produces.  Unlike the
 * old one-panel-per-phoneme view this draws the complete utterance on one
 * canvas so that the pitch movement between neighbouring phonemes is visible.</p>
 */
public class ProsodyGraph extends JPanel implements Scrollable {

	private static final long serialVersionUID = 4536240781373700319L;

	private static final int ROW_HEIGHT = 132;
	private static final int BASELINE_FROM_BOTTOM = 26;
	private static final int GRID_STEP = 14;
	private static final int GRID_LINES = 5;
	private static final int MIN_PHONEME_WIDTH = 9;
	private static final int MAX_PHONEME_WIDTH = 150;
	private static final double MILLISECONDS_TO_PIXELS = 0.5;

	private static final Color BACKGROUND = new Color(245, 245, 245);
	private static final Color GRID = new Color(210, 210, 210);
	private static final Color PHONEME_BOUNDARY = new Color(205, 205, 205);
	private static final Color WORD_BOUNDARY = new Color(70, 70, 70);
	private static final Color PITCH = new Color(20, 60, 210);
	private static final Color UNVOICED = new Color(0, 150, 150);
	private static final Color PRIMARY_STRESS = new Color(80, 80, 196);
	private static final Color SECONDARY_STRESS = new Color(150, 150, 225);
	private static final Color LABEL = new Color(55, 55, 55);
	private static final Color MESSAGE = new Color(120, 120, 120);
	private static final Color SELECTED = new Color(220, 20, 20);

	private List<ProsodyPhoneme> phonemes = new ArrayList<>();
	private int selectedIndex = -1;

	/** Callback used to play the edited phoneme list (F2 / context menu). */
	public interface PlaybackHandler {
		void play(List<ProsodyPhoneme> phonemes);
	}

	/** Callback used to display information about the selected phoneme. */
	public interface StatusListener {
		void show(String text);
	}

	private PlaybackHandler playbackHandler;
	private StatusListener statusListener;

	public ProsodyGraph() {
		setName("prosodyGraph");
		setBackground(BACKGROUND);
		setOpaque(true);
		setFocusable(true);
		addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				revalidate();
			}
		});
		addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				requestFocusInWindow();
				int hit = phonemeAt(e.getX(), e.getY());
				if (hit >= 0) {
					selectPhoneme(hit);
					if (SwingUtilities.isRightMouseButton(e)) {
						showPopup(e.getX(), e.getY());
					}
				} else if (SwingUtilities.isRightMouseButton(e)) {
					showPopup(e.getX(), e.getY());
				}
			}
		});
		addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				handleKey(e);
			}
		});
	}

	public void setPlaybackHandler(PlaybackHandler playbackHandler) {
		this.playbackHandler = playbackHandler;
	}

	public void setStatusListener(StatusListener statusListener) {
		this.statusListener = statusListener;
	}

	public int getSelectedIndex() {
		return selectedIndex;
	}

	public void selectPhoneme(int index) {
		if (phonemes.isEmpty()) {
			selectedIndex = -1;
			return;
		}
		if (index < 0)
			index = 0;
		if (index >= phonemes.size())
			index = phonemes.size() - 1;
		selectedIndex = index;
		describeSelected();
		repaint();
	}

	private void describeSelected() {
		if (statusListener == null || selectedIndex < 0 || selectedIndex >= phonemes.size())
			return;
		ProsodyPhoneme phoneme = phonemes.get(selectedIndex);
		StringBuilder builder = new StringBuilder();
		builder.append("Stress ").append(phoneme.getStress())
				.append("   Amp ").append(phoneme.getAmplitude())
				.append("   LengthMod ").append(phoneme.getLengthMod())
				.append("   Pitch ").append((int) Math.round(phoneme.getAveragePitch()))
				.append("   ").append(phoneme.getEnvName())
				.append("   (").append(phoneme.getName()).append(")");
		statusListener.show(builder.toString());
	}

	private void handleKey(KeyEvent event) {
		int key = event.getKeyCode();
		if (phonemes.isEmpty() || key == KeyEvent.VK_TAB)
			return;
		if (selectedIndex < 0)
			selectPhoneme(0);
		switch (key) {
		case KeyEvent.VK_F2:
			playEdited();
			return;
		case KeyEvent.VK_LEFT:
			selectPhoneme(selectedIndex - 1);
			return;
		case KeyEvent.VK_RIGHT:
			selectPhoneme(selectedIndex + 1);
			return;
		case KeyEvent.VK_UP:
			if (selectedIndex >= 0) {
				if (event.isControlDown())
					phonemes.get(selectedIndex).changePitchRange(5.0);
				else
					phonemes.get(selectedIndex).shiftPitch(2.0);
				describeSelected();
				repaint();
			}
			return;
		case KeyEvent.VK_DOWN:
			if (selectedIndex >= 0) {
				if (event.isControlDown())
					phonemes.get(selectedIndex).changePitchRange(-5.0);
				else
					phonemes.get(selectedIndex).shiftPitch(-2.0);
				describeSelected();
				repaint();
			}
			return;
		case KeyEvent.VK_COMMA:
		case KeyEvent.VK_LESS:
		case KeyEvent.VK_PERIOD:
		case KeyEvent.VK_GREATER:
			if (selectedIndex >= 0) {
				ProsodyPhoneme phoneme = phonemes.get(selectedIndex);
				int delta = (key == KeyEvent.VK_COMMA || key == KeyEvent.VK_LESS) ? -5 : 5;
				phoneme.setLengthMod(phoneme.getLengthMod() + delta);
				describeSelected();
				revalidate();
				repaint();
			}
			return;
		default:
		}
	}

	private void playEdited() {
		if (playbackHandler != null)
			playbackHandler.play(Collections.unmodifiableList(phonemes));
	}

	private void showPopup(int x, int y) {
		if (selectedIndex < 0 || selectedIndex >= phonemes.size())
			return;
		final ProsodyPhoneme phoneme = phonemes.get(selectedIndex);
		JPopupMenu popup = new JPopupMenu();

		javax.swing.JMenu envelopeMenu = new javax.swing.JMenu("Pitch envelope");
		for (int i = 0; i < ProsodyPhoneme.ENVELOPE_NAMES.length; i++) {
			final int env = i;
			JMenuItem item = new JMenuItem(ProsodyPhoneme.ENVELOPE_NAMES[i]);
			item.addActionListener(a -> {
				phoneme.setEnv(env);
				describeSelected();
				repaint();
			});
			envelopeMenu.add(item);
		}
		popup.add(envelopeMenu);

		JMenuItem amplitude = new JMenuItem("Amplitude");
		amplitude.addActionListener(a -> {
			String input = JOptionPane.showInputDialog(this, "Amplitude",
					String.valueOf(phoneme.getAmplitude()));
			if (input == null)
				return;
			try {
				phoneme.setAmplitude(Integer.parseInt(input.trim()));
				describeSelected();
				repaint();
			} catch (NumberFormatException ex) {
				// ignore invalid input
			}
		});
		popup.add(amplitude);

		JMenuItem length = new JMenuItem("Length");
		length.addActionListener(a -> {
			String input = JOptionPane.showInputDialog(this, "Length",
					String.valueOf(phoneme.getLengthMod()));
			if (input == null)
				return;
			try {
				phoneme.setLengthMod(Integer.parseInt(input.trim()));
				describeSelected();
				revalidate();
				repaint();
			} catch (NumberFormatException ex) {
				// ignore invalid input
			}
		});
		popup.add(length);

		JMenuItem play = new JMenuItem("Play\tF2");
		play.addActionListener(a -> playEdited());
		popup.add(play);

		popup.show(this, x, y);
	}

	private int phonemeAt(int x, int y) {
		int width = Math.max(getWidth(), 1);
		List<List<ProsodyPhoneme>> rows = layout(width);
		int rowIndex = y / ROW_HEIGHT;
		if (rowIndex < 0 || rowIndex >= rows.size())
			return -1;
		int position = 0;
		for (ProsodyPhoneme phoneme : rows.get(rowIndex)) {
			position += phonemeWidth(phoneme);
			if (x < position) {
				int global = phonemes.indexOf(phoneme);
				if (global >= 0)
					return global;
			}
		}
		return -1;
	}

	public ProsodyGraph(List<ProsodyPhoneme> phonemes) {
		this();
		setPhonemes(phonemes);
	}

	public void setPhonemes(List<ProsodyPhoneme> phonemes) {
		this.phonemes = (phonemes == null) ? new ArrayList<ProsodyPhoneme>()
				: new ArrayList<ProsodyPhoneme>(phonemes);
		selectedIndex = -1;
		revalidate();
		repaint();
	}

	public List<ProsodyPhoneme> getPhonemes() {
		return Collections.unmodifiableList(phonemes);
	}

	@Override
	public Dimension getPreferredSize() {
		int width = getGraphWidth();
		int rows = layout(width).size();
		return new Dimension(width, Math.max(ROW_HEIGHT, rows * ROW_HEIGHT));
	}

	@Override
	public Dimension getPreferredScrollableViewportSize() {
		return getPreferredSize();
	}

	@Override
	public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
		return 16;
	}

	@Override
	public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
		return ROW_HEIGHT;
	}

	@Override
	public boolean getScrollableTracksViewportWidth() {
		// Wrap phonemes to the width of the scroll pane instead of showing a
		// horizontal scroll bar.
		return true;
	}

	@Override
	public boolean getScrollableTracksViewportHeight() {
		return false;
	}

	@Override
	protected void paintComponent(Graphics graphics) {
		super.paintComponent(graphics);

		Graphics2D g2 = (Graphics2D) graphics.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

		if (phonemes.isEmpty()) {
			g2.setColor(MESSAGE);
			String message = "No prosody data for this text";
			FontMetrics metrics = g2.getFontMetrics();
			g2.drawString(message, 16, 16 + metrics.getAscent());
			g2.dispose();
			return;
		}

		int width = Math.max(getWidth(), 1);
		List<List<ProsodyPhoneme>> rows = layout(width);
		PitchRange range = PitchRange.of(phonemes);

		for (int row = 0; row < rows.size(); row++)
			drawRow(g2, rows.get(row), row, width, range);

		g2.dispose();
	}

	private void drawRow(Graphics2D g2, List<ProsodyPhoneme> row, int rowIndex, int width, PitchRange range) {
		int top = rowIndex * ROW_HEIGHT;
		int baseline = top + ROW_HEIGHT - BASELINE_FROM_BOTTOM;
		int chartTop = baseline - GRID_LINES * GRID_STEP;

		g2.setStroke(new BasicStroke(1f));
		g2.setColor(GRID);
		for (int i = 0; i <= GRID_LINES; i++) {
			int y = baseline - i * GRID_STEP;
			g2.drawLine(0, y, width, y);
		}

		FontMetrics metrics = g2.getFontMetrics();
		int x = 0;

		for (ProsodyPhoneme phoneme : row) {
			int phonemeWidth = phonemeWidth(phoneme);
			int globalIndex = phonemes.indexOf(phoneme);
			if (globalIndex >= 0 && globalIndex == selectedIndex) {
				g2.setColor(SELECTED);
				g2.setStroke(new BasicStroke(1.5f));
				g2.drawRect(x + 1, top + 2, Math.max(1, phonemeWidth - 2),
						Math.max(1, ROW_HEIGHT - 4));
			}

			if (phoneme.isWordStart()) {
				g2.setColor(WORD_BOUNDARY);
				g2.setStroke(new BasicStroke(1f));
				g2.drawLine(x, baseline, x, chartTop);
			} else {
				g2.setColor(PHONEME_BOUNDARY);
				g2.setStroke(new BasicStroke(1f));
				g2.drawLine(x, baseline, x, chartTop);
			}

			drawStress(g2, phoneme, x, phonemeWidth, baseline);
			drawPitch(g2, phoneme, x, phonemeWidth, baseline, chartTop, range);

			g2.setColor(LABEL);
			String name = phoneme.getName();
			if (name != null && !name.isEmpty()) {
				int textWidth = metrics.stringWidth(name);
				int textX = x + Math.max(1, (phonemeWidth - textWidth) / 2);
				g2.drawString(name, textX, baseline + metrics.getAscent());
			}

			x += phonemeWidth;
		}

		g2.setColor(WORD_BOUNDARY);
		g2.setStroke(new BasicStroke(1f));
		g2.drawLine(x, baseline, x, chartTop);
	}

	private void drawStress(Graphics2D g2, ProsodyPhoneme phoneme, int x, int width, int baseline) {
		if (phoneme.getStress() >= 4) {
			g2.setColor(PRIMARY_STRESS);
			g2.setStroke(new BasicStroke(3f));
			g2.drawLine(x + 1, baseline - 3, x + width - 1, baseline - 3);
		} else if (phoneme.getStress() >= 2) {
			g2.setColor(SECONDARY_STRESS);
			g2.setStroke(new BasicStroke(2f));
			g2.drawLine(x + 1, baseline - 3, x + width - 1, baseline - 3);
		}
	}

	private void drawPitch(Graphics2D g2, ProsodyPhoneme phoneme, int x, int width, int baseline, int chartTop,
			PitchRange range) {
		Map<Integer, Integer> frequencies = phoneme.getFrequencies();

		if (frequencies.isEmpty()) {
			if (phoneme.getType() != 0) {
				// Unvoiced phonemes do not have a pitch, but a short flat line
				// still shows that they occupy time in the utterance.
				g2.setColor(UNVOICED);
				g2.setStroke(new BasicStroke(1.5f));
				int y = baseline - GRID_STEP;
				g2.drawLine(x + 1, y, x + Math.max(1, width - 1), y);
			}
			return;
		}

		g2.setColor(PITCH);
		g2.setStroke(new BasicStroke(1.8f));

		int previousX = -1;
		int previousY = 0;
		int lastX = x;
		int lastY = baseline;

		for (Map.Entry<Integer, Integer> entry : frequencies.entrySet()) {
			int pointX = x + (int) Math.round(width * entry.getKey() / 100.0);
			int pointY = range.toY(entry.getValue(), baseline, chartTop);

			if (previousX >= 0)
				g2.drawLine(previousX, previousY, pointX, pointY);
			else {
				// A single measured point on a short phoneme.
				g2.fillOval(pointX - 1, pointY - 1, 3, 3);
			}

			previousX = pointX;
			previousY = pointY;
			lastX = pointX;
			lastY = pointY;
		}

		// Extend the last pitch value to the end of the phoneme so that
		// adjacent phonemes connect when they both have a contour.
		if ((lastX < x + width - 1) && (previousX >= 0)) {
			int endX = x + Math.max(1, width - 1);
			g2.drawLine(lastX, lastY, endX, lastY);
		}
	}

	private List<List<ProsodyPhoneme>> layout(int width) {
		List<List<ProsodyPhoneme>> rows = new ArrayList<>();
		List<ProsodyPhoneme> current = new ArrayList<>();
		int x = 0;
		int available = Math.max(width, MAX_PHONEME_WIDTH);

		for (ProsodyPhoneme phoneme : phonemes) {
			int phonemeWidth = phonemeWidth(phoneme);
			if (phonemeWidth == 0)
				continue;

			if (x + phonemeWidth > available && !current.isEmpty()) {
				int split = current.size() - 1;
				while (split > 0 && !current.get(split).isWordStart())
					split--;

				if (split > 0) {
					rows.add(new ArrayList<>(current.subList(0, split)));
					List<ProsodyPhoneme> remainder = new ArrayList<>(current.subList(split, current.size()));
					current = remainder;
				} else {
					rows.add(current);
					current = new ArrayList<>();
				}

				x = 0;
				for (ProsodyPhoneme remaining : current)
					x += phonemeWidth(remaining);
			}

			current.add(phoneme);
			x += phonemeWidth;
		}

		if (!current.isEmpty())
			rows.add(current);

		return rows;
	}

	private int phonemeWidth(ProsodyPhoneme phoneme) {
		if ((phoneme.getType() == 0) && (phoneme.getDuration() <= 0))
			return 0;

		int width = (int) (phoneme.getDuration() * MILLISECONDS_TO_PIXELS) + 2;
		if (width < MIN_PHONEME_WIDTH)
			width = MIN_PHONEME_WIDTH;
		if (width > MAX_PHONEME_WIDTH)
			width = MAX_PHONEME_WIDTH;
		return width;
	}

	private int getGraphWidth() {
		Container parent = getParent();
		if (parent != null && parent.getWidth() > 0)
			return parent.getWidth();

		int width = getWidth();
		return width > 0 ? width : 800;
	}

	/**
	 * Global pitch range of the utterance.  A minimum span is enforced so that
	 * an almost flat contour does not turn into a noisy zig-zag.
	 */
	private static final class PitchRange {
		private static final double MIN_SPAN = 30.0;

		private final double minimum;
		private final double maximum;

		private PitchRange(double minimum, double maximum) {
			this.minimum = minimum;
			this.maximum = maximum;
		}

		private static PitchRange of(List<ProsodyPhoneme> phonemes) {
			double minimum = Double.MAX_VALUE;
			double maximum = -Double.MAX_VALUE;

			for (ProsodyPhoneme phoneme : phonemes) {
				for (Integer pitch : phoneme.getFrequencies().values()) {
					if (pitch == null || pitch <= 0)
						continue;
					minimum = Math.min(minimum, pitch);
					maximum = Math.max(maximum, pitch);
				}
			}

			if (minimum == Double.MAX_VALUE) {
				minimum = 70;
				maximum = 150;
			}

			if (maximum - minimum < MIN_SPAN) {
				double centre = (minimum + maximum) / 2.0;
				minimum = centre - MIN_SPAN / 2.0;
				maximum = centre + MIN_SPAN / 2.0;
			} else {
				double padding = (maximum - minimum) * 0.1;
				minimum -= padding;
				maximum += padding;
			}

			return new PitchRange(minimum, maximum);
		}

		private int toY(double pitch, int baseline, int chartTop) {
			double ratio = (pitch - minimum) / (maximum - minimum);
			ratio = Math.max(0.0, Math.min(1.0, ratio));
			int y = baseline - (int) Math.round(ratio * (baseline - chartTop));
			return Math.max(chartTop, Math.min(baseline, y));
		}
	}
}
