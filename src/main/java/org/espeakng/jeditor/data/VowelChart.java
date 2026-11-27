package org.espeakng.jeditor.data;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.StringTokenizer;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;

import org.apache.log4j.Logger;
import org.espeakng.jeditor.gui.MainWindow;
import org.espeakng.jeditor.jni.ESpeakService;

//this class uses espeak-ng/phsource/vowelcharts folder for creating vowel charts
public class VowelChart extends JPanel {
	
    private static Logger logger = Logger.getLogger(VowelChart.class.getName());

	
	private static final long serialVersionUID = 5668493458379304247L;
	
	private static int padding = 25; // padding from the borders
	private int labelPadding = 25; // padding of labels from the borders
	private static Color lineColor = new Color(44, 102, 230, 180); // color of
																	// the lines
	private Color gridColor = new Color(200, 200, 200, 200); // color of checks
	private static final Stroke GRAPH_STROKE = new BasicStroke(1f); // width of
																	// lines
	private static int pointWidth = 8;
	private int numberYDivisions; // amount of divisions for F1 [y-axis]
	private int numberXDivisions;

	private static JTabbedPane tabbedPaneGraphs;

	// list of Vowel objects
	protected  List<Vowel> vowelsList;
	protected  List<Vowel> vowelsInText;
	protected  List<Double> xValues;
	protected  List<Double> yValues;

	// screen positions of the points drawn by the last paint, used to replay
	// the vowel under the mouse pointer
	private final List<Point> drawnPoints = new ArrayList<>();
	private final List<String> drawnNames = new ArrayList<>();
	private String phonemeTable = "en";

	// pass the file's path to the constructor so that it assigns the file's
	// values into vowelsList
	public VowelChart(List<Vowel> list) {
		tabbedPaneGraphs = MainWindow.tabbedPaneGraphs;
		this.vowelsList = list;
		this.xValues = getXvalues(vowelsList);
		this.yValues = getYvalues(vowelsList);

		addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() != 2)
					return;

				int closest = -1;
				double closestDistance = 20 * 20;
				for (int i = 0; i < drawnPoints.size(); i++) {
					Point p = drawnPoints.get(i);
					double dx = p.x - e.getX();
					double dy = p.y - e.getY();
					double distance = dx * dx + dy * dy;
					if (distance <= closestDistance) {
						closestDistance = distance;
						closest = i;
					}
				}
				if (closest >= 0)
					playVowel(drawnNames.get(closest));
			}
		});
	}

	/**
	 * Plays the sound of the given vowel/phoneme.  Synthesis is performed by
	 * espeak-ng through JNI.
	 */
	private void playVowel(String phoneme) {
		final String table = phonemeTable;
		final String dataPath = new File("../espeak-ng").getAbsolutePath();
		Thread playback = new Thread(() -> ESpeakService.playPhoneme(phoneme, table, dataPath),
				"vowel-playback");
		playback.setDaemon(true);
		playback.start();
	}

	@Override
	protected void paintComponent(Graphics g) {
		super.paintComponent(g);
		drawnPoints.clear();
		drawnNames.clear();
		Graphics2D g2 = (Graphics2D) g;
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		if (vowelsList == null || vowelsList.isEmpty()) {
			g2.setColor(Color.BLACK);
			g2.drawString("No vowel data", padding, padding + 15);
			return;
		}

		double xScale = ((double) getWidth() - (2 * padding) - labelPadding) / (getMaxValueX() - getMinValueX());
		double yScale = ((double) getHeight() - 2 * padding - labelPadding) / (getMaxValueY() - getMinValueY());

		numberYDivisions = (int) ((getMaxValueY() - (getMaxValueY() % 100) - (getMinValueY() - (getMinValueY() % 100)))
				/ 100) * 2;
		numberXDivisions = (int) ((getMaxValueX() - (getMaxValueX() % 100) - (getMinValueX() - (getMinValueX() % 100)))
				/ 100);

		// draw WHITE background
		g2.setColor(Color.WHITE);
		g2.fillRect(0, 0, getWidth(), getHeight());
		g2.setColor(Color.BLACK);

		// create hatch marks and grid lines for y axis.
		for (int i = 0; i < numberYDivisions + 1; i++) {

			int y0 = ((i * (getHeight() - padding - labelPadding)) / numberYDivisions);

			g2.setColor(gridColor);
			g2.drawLine(0, y0, getWidth(), y0);
			g2.setColor(Color.BLACK);
			
			int value = (int) (getMinValueY() - (getMinValueY() % 100) + (i * 50));

			String yLabel = value + "";
			FontMetrics metrics = g2.getFontMetrics();
			int labelWidth = metrics.stringWidth(yLabel);
			if (i % 2 == 0) {
				g2.drawString(yLabel, labelPadding - labelWidth, y0 + (metrics.getHeight() / 2) + padding);
			}

		}

		// and for x axis
		for (int i = 0; i < vowelsList.size(); i++) {
			if (vowelsList.size() > 1) {
				int x0 = i * (getWidth() - padding * 2 - labelPadding) / numberXDivisions + padding + labelPadding;
				int x1 = x0;

				g2.setColor(gridColor);
				g2.setStroke(GRAPH_STROKE);
				g2.drawLine(x0, getHeight() - pointWidth, x1, 0);
				g2.setColor(Color.BLACK);
				String xLabel = ((getMaxValueX() + (100 - getMaxValueX() % 100)) - i * 100) + "";
				FontMetrics metrics = g2.getFontMetrics();
				int labelWidth = metrics.stringWidth(xLabel);
				if (i % 2 == 0) {
					g2.drawString(xLabel, x0 + labelPadding - labelWidth / 2, metrics.getHeight() + 3);
				}
			}
		}
		
		//get the text from MainWindow textAreaOut
		String text = MainWindow.getMainWindow().textAreaOut.getText();
		//if the text is not empty, show the vowelchart according to the phonemes the text field contains
		if (text.isEmpty()!=true){
			int i = 0;
			for (Vowel vowel : vowelsList) {
				String name = vowel.getName();
				System.out.println("Name:" + name + " i:" + i);
				if (text.contains(name)) {
					System.out.println("Text: " + text + " contains Name:" + name + " i:" + i);
					
					int x0 = (int) (((getMaxValueX() - (getMaxValueX() % 100)) - vowel.getXb() - labelPadding)
							* xScale + padding - labelPadding);
					int y0 = (int) ((vowel.getYb() - (getMinValueY() - (getMinValueY() % 100)) - labelPadding)
							* yScale + padding + labelPadding);

					int x1 = (int) (((getMaxValueX() - (getMaxValueX() % 100)) - vowel.getXe() - labelPadding)
							* xScale + padding - labelPadding);
					int y1 = (int) ((vowel.getYe() - (getMinValueY() - (getMinValueY() % 100)) - labelPadding)
							* yScale + padding + labelPadding);
					drawPoint(vowel.getName(), x0, y0, x1, y1, vowel.getMax1(), g2);
				}
				else
					System.err.println("Text: " + text + " doesnt contain Name:" + name + " i:" + i);
				i++;
			}
		} 
		//else show the whole chart
		else {for (int i = 0; i < vowelsList.size(); i++) {
			int x0 = (int) (((getMaxValueX() - (getMaxValueX() % 100)) - vowelsList.get(i).getXb() - labelPadding)
					* xScale + padding - labelPadding);
			int y0 = (int) ((vowelsList.get(i).getYb() - (getMinValueY() - (getMinValueY() % 100)) - labelPadding)
					* yScale + padding + labelPadding);
			int x1 = (int) (((getMaxValueX() - (getMaxValueX() % 100)) - vowelsList.get(i).getXe() - labelPadding)
					* xScale + padding - labelPadding);
			int y1 = (int) ((vowelsList.get(i).getYe() - (getMinValueY() - (getMinValueY() % 100)) - labelPadding)
					* yScale + padding + labelPadding);
			drawPoint(vowelsList.get(i).getName(), x0, y0, x1, y1, vowelsList.get(i).getMax1(), g2);
		}
		
		g.drawString(text, 100, 250);
			
		}

	}

	public  void drawPoint(String s, int x0, int y0, int x1, int y1, double max, Graphics g) {

		drawnPoints.add(new Point(x0, y0));
		drawnNames.add(s);

		g.setColor(lineColor);
		g.drawLine(x0, y0, x1, y1);
	
		g.setColor(Color.DARK_GRAY);
		g.drawString(s, x0, y0);
		g.setColor(forColor(freqCoeff(getMinFrequency(), getMaxFrequency(), max)));
		g.fillOval(x0 - pointWidth, y0 - pointWidth, pointWidth, pointWidth);
	}

	/*
	 * this method reads the file, each line is separated into words and the
	 * words are passed as arguments to construct new Vowel object, then the
	 * Vowel object is added to the list and it returns list of Vowel objects
	 */
	public static List<Vowel> createFromFile(String fileName) {
		List<Vowel> vowelList = new ArrayList<>(); // list of
		File vowelChart = new File(fileName);

		try (Scanner sc = new Scanner(vowelChart)) {
			String line;
			while (sc.hasNextLine()) {
				line = sc.nextLine();
				StringTokenizer st = new StringTokenizer(line, " ");
				while (st.hasMoreTokens()) {
					vowelList.add(new Vowel(st.nextToken(), Integer.parseInt(st.nextToken()),
							Integer.parseInt(st.nextToken()), Integer.parseInt(st.nextToken()),
							Integer.parseInt(st.nextToken()), Integer.parseInt(st.nextToken()),
							Integer.parseInt(st.nextToken()), Integer.parseInt(st.nextToken())));
				}
			}

		} catch (Exception e) {
			logger.warn(e);
		}
		
		return vowelList;
	}

	// return all the X values from the list of Vowel objects
	public static List<Double> getXvalues(List<Vowel> list) {
		List<Double> listX = new ArrayList<>();
		for (int i = 0; i < list.size(); i++) {
			listX.add((double) list.get(i).getXb());
			listX.add((double) list.get(i).getXe());
		}
		return listX;

	}

	// return all the Y values from the list of vowel objects
	public static List<Double> getYvalues(List<Vowel> list) {
		List<Double> listY = new ArrayList<>();
		for (int i = 0; i < list.size(); i++) {
			listY.add((double) list.get(i).getYb());
			listY.add((double) list.get(i).getYe());
		}
		return listY;

	}

	// calculate the min value of X
	public  double getMinValueX() {
		double minValue = Integer.MAX_VALUE;
		for (Double min : xValues) {
			minValue = Math.min(minValue, min);
		}
		return minValue;

	}

	// calculate the min value of Y
	public  double getMinValueY() {
		double minValue = Integer.MAX_VALUE;
		for (Double min : yValues) {
			minValue = Math.min(minValue, min);
		}
		return minValue;

	}

	// calculate the max value of X
	public  double getMaxValueX() {
		double minValue = Integer.MIN_VALUE;
		for (Double min : xValues) {
			minValue = Math.max(minValue, min);
		}
		return minValue;

	}

	// calculate the max value of Y
	public  double getMaxValueY() {
		double minValue = Integer.MIN_VALUE;
		for (Double min : yValues) {
			minValue = Math.max(minValue, min);
		}
		return minValue;

	}

	public void setOtherVowels(String fileName) {
		this.vowelsList = createFromFile(fileName);
		invalidate();
		this.repaint();
	}

	public static void createAndShowGui(String path, MainWindow mainW) {
		VowelChart vc = new VowelChart(createFromFile(path));
		// The chart file is named after the phoneme table/language, so it can
		// also be used when replaying a vowel with espeak-ng.
		vc.phonemeTable = new File(path).getName();
		tabbedPaneGraphs.addTab(new File(path).getName(), new JScrollPane(new JPanel().add(vc)));

	}

	public static void vowelOpen(File file, MainWindow mainW) {
		String path = file.getAbsolutePath();
		createAndShowGui(path, mainW);
	}


	// get the max value of frequency from the given list of Vowels objects
	public double getMaxFrequency() {
		double maxValue = Integer.MIN_VALUE;
		for (int i = 0; i < vowelsList.size(); i++) {
			maxValue = Math.max(maxValue, vowelsList.get(i).getMax1());
		}
		return maxValue;

	}

	// get the max value of frequency from the given list of Vowels objects
	public  double getMinFrequency() {
		double minValue = Integer.MAX_VALUE;
		for (int i = 0; i < vowelsList.size(); i++) {
			minValue = Math.min(minValue, vowelsList.get(i).getMax1());
		}
		return minValue;
	}

	// this method calculates the coefficient for the frequency, which will be
	// in range [0,1]
	public static double freqCoeff(double max, double min, double value) {
		return (value - min) / (max - min);
	}

	// this method will use the frequency value and convert it into the color.
	// Yellow-ish if the frequency is close to the min value of it, and blue-ish
	// if the frequency is closer to the max value

	public  Color forColor(double value) {
		int red = 0;
		int green = 230;
		int blue = 0;
		double middle = (getMinFrequency() + getMaxFrequency()) / 2;
		double range = Math.max(0, Math.min(1, value));
		if (value < middle) {
			red = (int) (range * 255);
			green -= 10;
			blue = 0;
		} else {
			blue = (int) (range * 255);
			green += 10;
			red = 0;
		}
		return new Color(red, green, blue);
	}

}
