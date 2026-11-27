package org.espeakng.jeditor.gui;

import static org.junit.Assert.*;

import java.awt.Dimension;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.Callable;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.espeakng.jeditor.EspeakNgData;
import org.espeakng.jeditor.jni.ESpeakService;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.Timeout;
import org.junit.runners.MethodSorters;

@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class SpeakMenuItemTest {

	static MainWindow cs;

	private static FrameFixture fixture;
	private static MainWindow mainW;
	private static File speechFile;


	@Rule
	public Timeout globalTimeout = Timeout.seconds(30);

	/**
	 * Prepare application for testing
	 */
	@BeforeClass
	public static void onSetUp() throws Exception {
		EspeakNgData.assumeEspeakNg();
		EspeakNgData.assumeEspeakNgData();

		mainW = GuiActionRunner.execute(new Callable<MainWindow>() {
			@Override
			public MainWindow call() throws Exception {
				return MainWindow.getMainWindow();
			}
		});
		fixture = new FrameFixture(mainW);
		fixture.show();
		mainW.setSize(new Dimension(1000, 850));

		// Use a self-contained file so the test does not depend on the
		// contents of a particular espeak-ng data file.
		speechFile = File.createTempFile("jeditor-speak-", ".txt");
		speechFile.deleteOnExit();
		String text = "Hello world. This is a test of speaking a text file. "
				+ "The editor should read this file and play it through the "
				+ "espeak-ng library without starting an external aplay process.";
		Files.write(speechFile.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}
	
    @AfterClass
    public static void tearDownAfterClass() {
        ESpeakService.stopPlayback();
        // @BeforeClass may have skipped the class before creating the fixture.
        if (fixture != null)
            fixture.cleanUp();
    }
	
	
	public void test01ShowRulesButton()   {
		mainW.textAreaIn.setText("hello");
		fixture.menuItem(mainW.menuItemShowRules.getText()).click();
		assertEquals("Found: 'hello' [h@loU]  \n h@l'oU", mainW.textAreaOut.getText().trim());
		mainW.textAreaIn.setText("h!");
		fixture.menuItem(mainW.menuItemShowRules.getText()).click();
		assertEquals("Found: 'h' [eItS]  \n 'eItS", mainW.textAreaOut.getText().trim());
		mainW.textAreaIn.setText("!");
		fixture.menuItem(mainW.menuItemShowRules.getText()).click();
		assertEquals("Translate '!'\n 22	!        [_:Ekskl@meIS@n_:]\n\n _:'Ekskl@m,eIS@n_:\n", mainW.textAreaOut.getText());
		fixture.tabbedPane("Text").selectTab(1);
		mainW.textAreaIn.setText("hello");
		fixture.button("ShowRulesB").click();
		assertEquals("Found: 'hello' [h@loU]  \n h@l'oU", mainW.textAreaOut.getText().trim());
		mainW.textAreaIn.setText("h!");
		fixture.button("ShowRulesB").click();
		assertEquals("Found: 'h' [eItS]  \n 'eItS", mainW.textAreaOut.getText().trim());
		mainW.textAreaIn.setText("!");
		fixture.button("ShowRulesB").click();
		assertEquals("Translate '!'\n 22	!        [_:Ekskl@meIS@n_:]\n\n _:'Ekskl@m,eIS@n_:\n", mainW.textAreaOut.getText());
	}
	 @Test
	 public void test02ShowIPAButton()   {
		 mainW.textAreaIn.setText("hello");
		 fixture.menuItem(mainW.menuItemShowRules.getText()).click();
		assertEquals("Found: 'hello' [h@loU]  \nh@l'oU", mainW.textAreaOut.getText().trim());
		mainW.textAreaIn.setText("h!");
		 fixture.menuItem(mainW.menuItemShowRules.getText()).click();
		assertEquals("Found: 'h' [eItS]  \n'eItS", mainW.textAreaOut.getText().trim());
		mainW.textAreaIn.setText("!");
		 fixture.menuItem(mainW.menuItemShowRules.getText()).click();
		assertEquals("Translate '!'\n 22	!        [_:Ekskl@meIS@n_:]\n\n_:'Ekskl@m,eIS@n_:\n", mainW.textAreaOut.getText());
	}
	 @Test
	 public void test03SpeakFileButton()   {

			fixture.menuItem("SpeakFile").click();
			fixture.fileChooser().selectFile(speechFile);
			fixture.fileChooser().approve();

			// The file is spoken by espeak-ng through JNI, so there is no
			// aplay process to wait for. Wait for the buffered playback to
			// start and finish instead of killing an external command.
			EspeakNgData.waitFor("file playback to start", 10000,
					() -> speakingThreadIsAlive() || mainW.btnPause.isEnabled());
			EspeakNgData.waitFor("file playback to finish", 30000,
					() -> !speakingThreadIsAlive() && !mainW.btnPause.isEnabled());
	}

	private static boolean speakingThreadIsAlive() {
		for (Thread thread : Thread.getAllStackTraces().keySet()) {
			if ("espeak-speak".equals(thread.getName()) && thread.isAlive())
				return true;
		}
		return false;
	}
}
