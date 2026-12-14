package org.espeakng.jeditor.gui;

import static org.junit.Assert.*;
import static org.assertj.swing.finder.WindowFinder.findFrame;

import java.awt.Dimension;
import java.io.File;
import java.util.concurrent.Callable;

import org.apache.log4j.Logger;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.espeakng.jeditor.EspeakNgData;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.Timeout;

public class ToolsMenuItemTest {

	static MainWindow cs;
	private static FrameFixture fixture;
	private static MainWindow mainW;
	private static Logger logger = Logger.getLogger(ToolsMenuItemTest.class);
	
	@Rule
	public Timeout globalTimeout = Timeout.seconds(20);
	
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		EspeakNgData.assumeEspeakNg();

		mainW = GuiActionRunner.execute(new Callable<MainWindow>() {
			@Override
			public MainWindow call() throws Exception {
				return MainWindow.getMainWindow();
			}
		});
		
		fixture = new FrameFixture(mainW);
		fixture.show();
		mainW.setSize(new Dimension(1000, 850));
	}
	
    @AfterClass
    public static void tearDownAfterClass() {
        // @BeforeClass may have skipped the class before creating the fixture.
        if (fixture != null)
            fixture.cleanUp();
    }
	
	@Test
	public void vowelsFromPhDataTest() {
		File chart = EspeakNgData.vowelChart("en");
		Assume.assumeTrue("English vowel chart data not found",
				chart != null && chart.isFile());
		final int tabCount = MainWindow.tabbedPaneGraphs.getTabCount();
		fixture.menuItem(mainW.menuItemFromCompiledPhoneme.getName()).click();
		EspeakNgData.waitFor("a vowel chart tab to open", 5000,
				() -> mainW.tabbedPaneGraphs.getTabCount() == tabCount + 1);
	}
	
	@Test
	public void vowelsFromVowelFilesTest() {
		File selectedFile = EspeakNgData.file("phsource/vowel");
		Assume.assumeTrue("Directory of vowel files not found",
				selectedFile != null && selectedFile.isDirectory());
		final int tabCount = MainWindow.tabbedPaneGraphs.getTabCount();
		fixture.menuItem(mainW.menuItemFromDirectoryVowelFiles.getText()).click();
		fixture.fileChooser().selectFile(selectedFile);
		fixture.fileChooser().approve();
		EspeakNgData.waitFor("a vowel chart tab to open", 5000,
				() -> mainW.tabbedPaneGraphs.getTabCount() == tabCount + 1);
	}
	
	@Test
	public void wordFrequencyTest() {
		fixture.tabbedPane("Text").click();
		mainW.textAreaIn.setText("hello Hello HELLO world! world java swing");
		fixture.menuItem(mainW.menuItemCountWordOccurrences.getName()).click();
		FrameFixture frequencyWindow = findFrame("Word Occurences").using(fixture.robot());
		assertTrue("Incorrect output of word frequency window, expected first line: hello=3",
				frequencyWindow.list("list").contents()[0].equals("hello=3"));
		assertTrue("Incorrect output of word frequency window, expected last line: world=2",
				frequencyWindow.list("list").contents()[3].equals("world=2"));
		frequencyWindow.close();
	}
	
}
