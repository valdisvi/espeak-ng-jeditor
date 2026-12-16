package org.espeakng.jeditor.data;

import static org.junit.Assert.assertTrue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class ProsodyDisplayTest {

	@Test
	public void paintsWithoutAnExceptionAndWrapsLongUtterances() {
		List<ProsodyPhoneme> phonemes = new ArrayList<>();
		for (int i = 0; i < 60; i++) {
			ProsodyPhoneme phoneme = new ProsodyPhoneme(i % 2 == 0 ? "a" : "t", 160,
					new java.util.TreeMap<Integer, Integer>(), i % 2 == 0 ? 2 : 4, 0, i % 5 == 0);
			phoneme.getFrequencies().put(0, 120);
			phoneme.getFrequencies().put(100, 90);
			phonemes.add(phoneme);
		}

		ProsodyDisplay graph = new ProsodyDisplay(phonemes);
		graph.setSize(240, 132);
		assertTrue(graph.getPreferredSize().height > 132);

		BufferedImage image = new BufferedImage(240, 400, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graph.paint(graphics);
		graphics.dispose();

		assertTrue(graph.getPhonemes().size() == 60);
	}

	@Test
	public void emptyGraphIsStillPaintable() {
		ProsodyDisplay graph = new ProsodyDisplay();
		graph.setSize(320, 132);
		BufferedImage image = new BufferedImage(320, 132, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graph.paint(graphics);
		graphics.dispose();
		assertTrue(graph.getPhonemes().isEmpty());
	}
}
