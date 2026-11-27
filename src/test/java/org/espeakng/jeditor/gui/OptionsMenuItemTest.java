package org.espeakng.jeditor.gui;

import static org.junit.Assert.*;
import static org.assertj.swing.finder.WindowFinder.findFrame;


import java.awt.Dimension;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.concurrent.Callable;

import org.apache.log4j.Logger;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.espeakng.jeditor.EspeakNgData;
import org.espeakng.jeditor.data.Command;
import org.espeakng.jeditor.jni.ESpeakService;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.Timeout;

public class OptionsMenuItemTest {

	static MainWindow cs;
	private static FrameFixture fixture;
	private static MainWindow mainW;
	private static Logger logger = Logger.getLogger(CompileMenuItemTest.class);
	
	@Rule
	public Timeout globalTimeout = Timeout.seconds(60);
	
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
        ESpeakService.stopPlayback();
        // @BeforeClass may have skipped the class before creating the fixture.
        if (fixture != null)
            fixture.cleanUp();
    }

	@Test
	public void setPathsTest() {
		File setPath = EspeakNgData.espeakNg();
		String absPath = setPath.getName();
		
		fixture.menuItem(mainW.menuItemMasterPhonemesFile.getName()).click();
		selectAndApprove(setPath);
		assertTrue("Master phonemes file location not changed", 
				EventHandlers.getFolders().get(Command.PH_FILE).getName().equals(absPath));
		
		fixture.menuItem(mainW.menuItemPhonemeDataSource.getName()).click();
		selectAndApprove(setPath);
		assertTrue("Phonemes source file location not changed", 
				EventHandlers.getFolders().get(Command.PHONEME_SOURCE).getName().equals(absPath));
		
		fixture.menuItem(mainW.menuItemDictionaryDataSource.getName()).click();
		selectAndApprove(setPath);
		assertTrue("Dictionary source file location not changed", 
				EventHandlers.getFolders().get(Command.DICT_SOURCE).getName().equals(absPath));
		
		fixture.menuItem(mainW.menuItemSynthesizedSoundWAVfile.getName()).click();
		selectAndApprove(setPath);
		assertTrue("Synthesized WAV file location not changed", 
				EventHandlers.getFolders().get(Command.WAV_FILE).getName().equals(absPath));
		
		fixture.menuItem(mainW.menuItemVoiceFileToModifyFormantPeaks.getText()).click();
		selectAndApprove(setPath);
		assertTrue("Voice file location not changed", 
				EventHandlers.getFolders().get(Command.VOICE_FILE).getName().equals(absPath));
		
	}
	
	private void selectAndApprove(File toSelect) {
		fixture.fileChooser().selectFile(toSelect);
		fixture.fileChooser().approve();
	}
	
	@Test
	public void setLanguageTest() {
		// Roughly checks if at least 1 word has been changed to file word
		try {
			BufferedReader br = new BufferedReader(new FileReader("./src/main/resources/latvian.txt"));
			fixture.menuItem(mainW.menuItemLatvian.getName()).click();
			checkChanges(br.readLine());
			br.close();
			br = new BufferedReader(new FileReader("./src/main/resources/russian.txt"));
			fixture.menuItem(mainW.menuItemRussian.getName()).click();
			checkChanges(br.readLine());
			br.close();
			br = new BufferedReader(new FileReader("./src/main/resources/tamil.txt"));
			fixture.menuItem(mainW.menuItemTamil.getName()).click();
			checkChanges(br.readLine());
			br.close();
			br = new BufferedReader(new FileReader("./src/main/resources/korean.txt"));
			fixture.menuItem(mainW.menuItemKorean.getName()).click();
			checkChanges(br.readLine());
			br.close();
			br = new BufferedReader(new FileReader("./src/main/resources/japanese.txt"));
			fixture.menuItem(mainW.menuItemJapanese.getName()).click();
			checkChanges(br.readLine());
			br.close();
			br = new BufferedReader(new FileReader("./src/main/resources/spanish.txt"));
			fixture.menuItem(mainW.menuItemSpanish.getName()).click();
			checkChanges(br.readLine());
			br.close();
			br = new BufferedReader(new FileReader("./src/main/resources/english.txt"));
			fixture.menuItem(mainW.menuItemEnglish.getName()).click();
			checkChanges(br.readLine());
			br.close();
		} catch (IOException e) {
			e.printStackTrace();
			fail("Failed to read file");
		}
	}
	
	private void checkChanges(String word) {
		assertEquals("Error in changing language", mainW.mnFile.getText(), word);
	}
	
	@Test
	public void setSpeedTest() {
		int oldValue = mainW.optionsSpeed.getSpinnerValue();
		fixture.menuItem(mainW.menuItemSpeed.getText()).click();
		FrameFixture speedFixture = findFrame("Speed").using(fixture.robot());
		speedFixture.spinner("spinner").increment(30);
		speedFixture.button("OK").click();
		int newValue = mainW.optionsSpeed.getSpinnerValue();
		assertTrue("Spinner value not changed!", oldValue != newValue);
		
		fixture.menuItem(mainW.menuItemSpeed.getText()).click();
		speedFixture.spinner("spinner").decrement(20);
		speedFixture.button("Cancel").click();
		assertEquals("Spinner saves value on cancel", newValue, mainW.optionsSpeed.getSpinnerValue());
	}
	
	@Test
	public void speakPunctuationTest() {
		EspeakNgData.assumeEspeakNgData();
		mainW.textAreaIn.setText("*******************Hello******************");
		fixture.menuItem(mainW.menuItemSpeakPunctuation.getName()).click();
		waitForSpeechToStop();
	}
	
	@Test
	public void speakCharactersTest() {
		EspeakNgData.assumeEspeakNgData();
		mainW.textAreaIn.setText("Lorem Ipsum is simply dummy text of the printing and typesetting industry."
				+ " Lorem Ipsum has been the industry's standard dummy text ever since the 1500s,"
				+ " when an unknown printer took a galley of type and scrambled it to make a type specimen book.");
		fixture.menuItem(mainW.menuItemSpeakCharacters.getName()).click();
		waitForSpeechToStop();
	}
	
	@Test
	public void speakCharacterNameTest() {
		EspeakNgData.assumeEspeakNgData();
		mainW.textAreaIn.setText("Lorem Ipsum is simply dummy text of the printing and typesetting industry."
				+ " Lorem Ipsum has been the industry's standard dummy text ever since the 1500s,"
				+ " when an unknown printer took a galley of type and scrambled it to make a type specimen book.");
		fixture.menuItem(mainW.menuItemSpeakCharacterName.getName()).click();
		waitForSpeechToStop();
	}

	/**
	 * Speech is synthesised and played by espeak-ng through JNI. There is no
	 * aplay process to look for, so verify that the playback thread starts and
	 * then stop it before the next test runs.
	 */
	private void waitForSpeechToStop() {
		EspeakNgData.waitFor("speech playback to start", 10000,
				() -> speakingThreadIsAlive() || mainW.btnPause.isEnabled());

		// The synthesis and playback thread may not have reached the blocking
		// playback call yet, in which case a single stop request would be
		// ignored. Retry until the thread has really finished.
		long deadline = System.currentTimeMillis() + 30000;
		while (speakingThreadIsAlive() && System.currentTimeMillis() < deadline) {
			ESpeakService.stopPlayback();
			try {
				Thread.sleep(50);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				fail("Interrupted while stopping speech playback");
			}
		}
		assertFalse("Speech playback did not stop", speakingThreadIsAlive());
		EspeakNgData.waitFor("speech controls to be re-enabled", 10000,
				() -> !mainW.btnPause.isEnabled());
	}

	private static boolean speakingThreadIsAlive() {
		for (Thread thread : Thread.getAllStackTraces().keySet()) {
			if ("espeak-speak".equals(thread.getName()) && thread.isAlive())
				return true;
		}
		return false;
	}
	
}
