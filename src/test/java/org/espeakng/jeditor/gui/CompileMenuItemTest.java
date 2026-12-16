package org.espeakng.jeditor.gui;

import static org.junit.Assert.*;

import java.awt.Dimension;
import java.io.File;
import java.util.concurrent.Callable;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.espeakng.jeditor.EspeakNgData;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.Timeout;

public class CompileMenuItemTest {

	static MainWindow cs;
	private static FrameFixture fixture;
	private static MainWindow mainW;
	
	@Rule
	public Timeout globalTimeout = Timeout.seconds(30);
	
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

	private static File requiredSource(String relativePath) {
		File file = EspeakNgData.file(relativePath);
		Assume.assumeTrue("Required compilation source not found: "
				+ file.getAbsolutePath(), file.isFile());
		return file;
	}

	private static File compiledFile(String relativePath) {
		File file = EspeakNgData.file(relativePath);
		Assume.assumeTrue("Compiled data directory not found: "
				+ file.getParentFile().getAbsolutePath(),
				file.getParentFile().isDirectory());
		return file;
	}

	@Test
	public void compileENTest() {
		File compiledFile = compiledFile("espeak-ng-data/en_dict");
		long prevMod = compiledFile.lastModified();
		File selectedFile = requiredSource("dictsource/en_list");
		fixture.menuItem(mainW.menuItemCompileDictionary.getText()).click();
		fixture.fileChooser().selectFile(selectedFile);
		fixture.fileChooser().approve();
		assertTrue("Failed to compile dictionary", prevMod != compiledFile.lastModified());
	}
	
	@Test
	public void compileRUDebugTest() {
		File compiledFile = compiledFile("espeak-ng-data/ru_dict");
		long prevMod = compiledFile.lastModified();
		File selectedFile = requiredSource("dictsource/ru_list");
		fixture.menuItem(mainW.menuItemCompileDictionarydebug.getText()).click();
		fixture.fileChooser().selectFile(selectedFile);
		fixture.fileChooser().approve();
		assertTrue("Failed to compile dictionary", prevMod != compiledFile.lastModified());
	}
	
	@Test
	public void compileLVDebugTest() {
		File compiledFile = compiledFile("espeak-ng-data/lv_dict");
		long prevMod = compiledFile.lastModified();
		File selectedFile = requiredSource("dictsource/lv_list");
		fixture.menuItem(mainW.menuItemCompileDictionarydebug.getText()).click();
		fixture.fileChooser().selectFile(selectedFile);
		fixture.fileChooser().approve();
		assertTrue("Failed to compile dictionary", prevMod != compiledFile.lastModified());
	}
	
	@Test
	public void compileKRDebugTest() {
		File compiledFile = compiledFile("espeak-ng-data/ko_dict");
		long prevMod = compiledFile.lastModified();
		File selectedFile = requiredSource("dictsource/ko_list");
		fixture.menuItem(mainW.menuItemCompileDictionarydebug.getText()).click();
		fixture.fileChooser().selectFile(selectedFile);
		fixture.fileChooser().approve();
		assertTrue("Failed to compile dictionary", prevMod != compiledFile.lastModified());
	}
	
	@Test
	public void compileJPDebugTest() {
		File compiledFile = compiledFile("espeak-ng-data/ja_dict");
		long prevMod = compiledFile.lastModified();
		File selectedFile = requiredSource("dictsource/ja_list");
		fixture.menuItem(mainW.menuItemCompileDictionarydebug.getText()).click();
		fixture.fileChooser().selectFile(selectedFile);
		fixture.fileChooser().approve();
		assertTrue("Failed to compile dictionary", prevMod != compiledFile.lastModified());
	}
	
	@Test
	public void compileSPDebugTest() {
		File compiledFile = compiledFile("espeak-ng-data/es_dict");
		long prevMod = compiledFile.lastModified();
		File selectedFile = requiredSource("dictsource/es_list");
		fixture.menuItem(mainW.menuItemCompileDictionarydebug.getText()).click();
		fixture.fileChooser().selectFile(selectedFile);
		fixture.fileChooser().approve();
		assertTrue("Failed to compile dictionary", prevMod != compiledFile.lastModified());
	}
	
	@Test
	public void compilePhonemeTest() {
		File compiledFile = compiledFile("espeak-ng-data/phondata");
		Assume.assumeTrue("SpectSeqModel source data not found",
				EspeakNgData.file("phsource").isDirectory());
		long prevMod = compiledFile.lastModified();
		fixture.menuItem(mainW.menuItemCompilePhonemeData.getText()).click();
		assertTrue("Failed to compile phoneme data", prevMod != compiledFile.lastModified());
	}
	
	@Test
	public void compileMbrolaTest() {
		File compiledFile = compiledFile("espeak-ng-data/mbrola_ph/en1_phtrans");
		File selectedFile = requiredSource("phsource/mbrola/en1");
		long prevMod = compiledFile.lastModified();
		fixture.menuItem(mainW.menuItemCompileMbrolaPhonemes.getText()).click();
		fixture.fileChooser().selectFile(selectedFile);
		fixture.fileChooser().approve();
		assertTrue("Failed to compile mbrola data", prevMod != compiledFile.lastModified());
	}
	
	@Test
	public void compileIntonationTest() {
		File compiledFile = compiledFile("espeak-ng-data/intonations");
		long prevMod = compiledFile.lastModified();
		fixture.menuItem(mainW.menuItemCompileIntonationData.getText()).click();
		assertTrue("Failed to compile intonation data", prevMod != compiledFile.lastModified());
	}
}
