package org.espeakng.jeditor.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

import org.espeakng.jeditor.data.SpectDisplay;
import org.espeakng.jeditor.data.SpectSeqModel;
import org.espeakng.jeditor.data.Pitchenv;
import org.espeakng.jeditor.jni.PitchEnvelope;

/**
 * Small pitch-envelope editor shown on the Spect tab. It mirrors the
 * reference editor's pitch envelope display: the envelope can be taken from
 * the standard fall table, computed from the frame pitch values, flattened
 * to monotone, or edited directly with the mouse. Clicking a point in the
 * sequence also selects the nearest frame in the graph.
 */
public class PitchEnvelopeGraph extends JPanel {

	private static final long serialVersionUID = 1L;

	public static final String MODE_STANDARD = "Standard";
	public static final String MODE_FROM_SPECTRUM = "From spectrum";
	public static final String MODE_MONOTONE = "Monotone";

	private final JComboBox<String> modeCombo;
	private final EnvelopeCanvas canvas;
	private SpectSeqModel phoneme;
	private boolean updatingMode;

	public PitchEnvelopeGraph() {
		setName("pitchEnvelopeGraph");
		setLayout(new BorderLayout());

		JPanel header = new JPanel(new BorderLayout(4, 0));
		JLabel label = new JLabel("Pitch Envelope");
		header.add(label, BorderLayout.WEST);
		modeCombo = new JComboBox<String>(new String[] { MODE_STANDARD,
				MODE_FROM_SPECTRUM, MODE_MONOTONE });
		modeCombo.setName("pitchEnvelopeMode");
		modeCombo.addActionListener(e -> {
			if (updatingMode)
				return;
			applyMode((String) modeCombo.getSelectedItem());
		});
		header.add(modeCombo, BorderLayout.CENTER);
		add(header, BorderLayout.NORTH);

		canvas = new EnvelopeCanvas();
		canvas.setName("pitchEnvelopeCanvas");
		canvas.setPreferredSize(new Dimension(240, 86));
		canvas.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				canvas.requestFocusInWindow();
				selectFrameAt(e.getX());
				editEnvelope(e.getX(), e.getY());
			}
		});
		canvas.addMouseMotionListener(new MouseAdapter() {
			@Override
			public void mouseDragged(MouseEvent e) {
				editEnvelope(e.getX(), e.getY());
			}
		});
		add(canvas, BorderLayout.CENTER);
	}

	public void setPhoneme(SpectSeqModel phoneme) {
		this.phoneme = phoneme;
		if (phoneme != null) {
			updatingMode = true;
			modeCombo.setSelectedItem(MODE_FROM_SPECTRUM);
			updatingMode = false;
			phoneme.getPitchEnvelope();
		}
		canvas.repaint();
	}

	public SpectSeqModel getPhoneme() {
		return phoneme;
	}

	public String getMode() {
		return (String) modeCombo.getSelectedItem();
	}

	public void setMode(String mode) {
		if (mode == null)
			return;
		if (MODE_STANDARD.equals(mode) || MODE_FROM_SPECTRUM.equals(mode)
				|| MODE_MONOTONE.equals(mode)) {
			updatingMode = true;
			modeCombo.setSelectedItem(mode);
			updatingMode = false;
			applyMode(mode);
		}
	}

	private void applyMode(String mode) {
		if (phoneme == null)
			return;
		PitchEnvelope envelope = phoneme.getPitchEnvelope();
		if (MODE_STANDARD.equals(mode))
			Pitchenv.setStandard(envelope);
		else if (MODE_MONOTONE.equals(mode))
			Pitchenv.setMonotone(envelope);
		else
			phoneme.makePitchenv();
		canvas.repaint();
	}

	private void editEnvelope(int x, int y) {
		if (phoneme == null)
			return;
		PitchEnvelope envelope = phoneme.getPitchEnvelope();
		int width = Math.max(canvas.getWidth(), 1);
		int height = Math.max(canvas.getHeight(), 1);
		int index = Math.max(0, Math.min(127, (int) Math.round(x * 127.0 / Math.max(width - 1, 1))));
		int value = Math.max(0, Math.min(255, (int) Math.round((height - 1 - y) * 255.0 / Math.max(height - 1, 1))));
		envelope.env[index] = (short) value;
		phoneme.setPitchEnvelope(envelope);
		canvas.repaint();
	}

	private void selectFrameAt(int x) {
		if (phoneme == null)
			return;
		SpectDisplay graph = phoneme.getSpectDisplay();
		java.util.ArrayList<org.espeakng.jeditor.data.SpectFrameModel> frames = phoneme.getFrameList();
		if (graph == null || frames == null || frames.isEmpty())
			return;
		int width = Math.max(canvas.getWidth(), 1);
		int index = (int) Math.round(x * (frames.size() - 1.0) / Math.max(width - 1, 1));
		graph.selectFrame(index);
	}

	/** The drawing surface which also allows direct mouse editing. */
	private class EnvelopeCanvas extends JPanel {
		private static final long serialVersionUID = 1L;

		EnvelopeCanvas() {
			setBackground(Color.WHITE);
			setOpaque(true);
		}

		@Override
		protected void paintComponent(Graphics graphics) {
			super.paintComponent(graphics);
			Graphics2D g = (Graphics2D) graphics.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
					RenderingHints.VALUE_ANTIALIAS_ON);

			int width = Math.max(getWidth(), 1);
			int height = Math.max(getHeight(), 1);
			g.setColor(new Color(230, 230, 230));
			for (int i = 1; i < 8; i++) {
				int x = i * width / 8;
				g.drawLine(x, 0, x, height);
				int y = i * height / 8;
				g.drawLine(0, y, width, y);
			}

			PitchEnvelope envelope = phoneme == null ? null : phoneme.getPitchEnvelope();
			if (envelope != null) {
				g.setColor(new Color(20, 90, 200));
				g.setStroke(new BasicStroke(2f));
				int previousX = -1;
				int previousY = -1;
				for (int i = 0; i < 128; i++) {
					int x = (int) Math.round(i * (width - 1) / 127.0);
					int y = (int) Math.round((height - 1) - (envelope.env[i] & 0xff)
							* (height - 1) / 255.0);
					if (previousX >= 0)
						g.drawLine(previousX, previousY, x, y);
					previousX = x;
					previousY = y;
				}
			}
			g.setColor(new Color(170, 170, 170));
			g.setStroke(new BasicStroke(1f));
			g.drawRect(0, 0, width - 1, height - 1);
			g.dispose();
		}
	}
}
