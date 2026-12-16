package org.espeakng.jeditor.gui;

import javax.swing.*;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.prefs.Preferences;
import javax.imageio.ImageIO;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import org.apache.log4j.Logger;
import org.espeakng.jeditor.data.Command;
import org.espeakng.jeditor.data.MakeVowelLists;
import org.espeakng.jeditor.data.Extras;
import org.espeakng.jeditor.data.SpectDisplay;
import org.espeakng.jeditor.data.CompareLexicon;
import org.espeakng.jeditor.data.SpectSeqModel;
import org.espeakng.jeditor.data.SpectSeqLoad;
import org.espeakng.jeditor.data.SpectSeqSave;
import org.espeakng.jeditor.data.ProsodyDisplay;
import org.espeakng.jeditor.data.ProsodyPhoneme;
import org.espeakng.jeditor.data.ProsodyPlayback;
import org.espeakng.jeditor.data.Vowel;
import org.espeakng.jeditor.data.VowelChart;
import org.espeakng.jeditor.jni.ESpeakService;
import org.espeakng.jeditor.utils.Utilities;



/**
 * This class is for setting up event handlers
 */
public class EventHandlers {
	
	private static Logger logger = Logger.getLogger(EventHandlers.class.getName());
    // Files required for buttons. Do not delete.
    private static Map<Command, File> folders = new EnumMap<>(Command.class);
    // ******************************************
    private EspeakNg espeakNg;
	private MainWindow mainW;
	private JFileChooser fileChooser;
	private Preferences prefs;
    private String dataPath = new File("../espeak-ng").getAbsolutePath();
    
    // Need a getter for tests
    public static Map<Command, File> getFolders() {
    	return folders;
    }

    /** Root path containing espeak-ng-data, used by the native bridge. */
    public String getDataPath() {
        return dataPath;
    }
    
	/**
	 * Constructor initializes 2 fileChoosers so that they would both remember
	 * different directory
	 * 
	 * @param mainW
	 */
 
	public EventHandlers(MainWindow mainW) {
		this.mainW = mainW;
		espeakNg = new EspeakNg(mainW, dataPath);

		prefs = Preferences.userRoot().node(getClass().getName());
		setFolders();

		fileChooser = new JFileChooser(prefs.get("a", new File(".").getAbsolutePath()));
	}

	ChangeListener getPhoneme = new ChangeListener() {
		public void stateChanged(ChangeEvent e) {
			setVisibleMenuItemsFile(mainW);
			java.awt.Component selected = MainWindow.tabbedPaneGraphs.getSelectedComponent();
			SpectSeqModel selectedPhoneme = null;
			if (selected instanceof JScrollPane) {
				SpectSeqLoad.loadFirstFrame((JScrollPane) selected);
				selectedPhoneme = SpectSeqLoad.getSelectedSpectSeq((JScrollPane) selected);
			}
			mainW.setPitchEnvelopePhoneme(selectedPhoneme);
			JTabbedPane sourceTabbedPane = (JTabbedPane) e.getSource();
			int selectedIndex = sourceTabbedPane.getSelectedIndex();
			
			if (selectedIndex != -1) {
				String index = sourceTabbedPane.getTitleAt(selectedIndex);
				
				if (MainWindow.getMainWindow().spectrumGraphList.containsKey(index)) {
					SpectrumGraph currentPanel = MainWindow.getMainWindow().spectrumGraphList.get(index);
					
					MainWindow.getMainWindow().panel_Spect.remove(MainWindow.lastThing);
					
					MainWindow.getMainWindow().panel_Spect.add(currentPanel);
					MainWindow.getMainWindow().panel_Spect.repaint();
					MainWindow.lastThing = currentPanel;						
				}
			}
			
		}	

	};



	private void setFolders() {
		putFolder(Command.PH_FILE, new File("../espeak-ng/phsource/phonemes"));
		putFolder(Command.PHONEME_SOURCE, new File("../espeak-ng/phsource"));
		putFolder(Command.DICT_SOURCE, new File("../espeak-ng/dictsource"));
		putFolder(Command.WAV_FILE, new File("../espeak-ng/espeak-ng-data"));
		putFolder(Command.VOICE_FILE, new File("../espeak-ng"));
	}

	private String folderKey(Command key) {
		return "folder." + key.name();
	}

	private void putFolder(Command key, File defaultFile) {
		File chosen = defaultFile;
		String stored = prefs.get(folderKey(key), null);
		if (stored == null || stored.isEmpty())
			stored = prefs.get(key.name(), null);
		if (stored != null && !stored.isEmpty()) {
			File candidate = new File(stored);
			if (candidate.exists() && isSuitableFolder(key, candidate)) {
				chosen = candidate;
			}
		}
		folders.put(key, chosen);
	}

	/**
	 * Basic validation for persisted paths. It keeps ad-hoc selections from a
	 * stale preference from pointing e.g. a source directory at the espeak-ng
	 * root directory.
	 */
	private boolean isSuitableFolder(Command key, File candidate) {
		switch (key) {
		case PH_FILE:
		case WAV_FILE:
		case VOICE_FILE:
			return candidate.isFile();
		case PHONEME_SOURCE:
		case DICT_SOURCE:
			if (!candidate.isDirectory())
				return false;
			return !candidate.getAbsoluteFile().equals(new File(dataPath).getAbsoluteFile());
		default:
			return true;
		}
	}
	
	ActionListener event = new ActionListener() {
		public void actionPerformed(ActionEvent e) {
			fileChooser = new JFileChooser(prefs.get("a", new File(".").getAbsolutePath()));
			if (e.getSource() == mainW.menuItemOpen||e.getSource() == mainW.openMI) {
				if (fileChooser.showOpenDialog(mainW) == JFileChooser.APPROVE_OPTION) {
					SpectSeqLoad.openSpectSeq(fileChooser.getSelectedFile(), mainW);
					prefs.put("a", fileChooser.getSelectedFile().getParent());
				}
				
				
			} else if (e.getSource() == mainW.menuItemOpen2) {
				fileChooser = new JFileChooser(prefs.get("a", new File(".").getAbsolutePath()));
				if (fileChooser.showOpenDialog(mainW) == JFileChooser.APPROVE_OPTION) {
					SpectSeqLoad.openSpectSeq(fileChooser.getSelectedFile(), mainW);
					prefs.put("a", fileChooser.getSelectedFile().getParent());
				}
				
				
			} else if (e.getSource() == mainW.menuItemQuit||e.getSource() == mainW.quitMI) {
				ESpeakService.stopPlayback();
				mainW.setVisible(false);
				mainW.dispose();
				
			//Window Languages//	
				
			} else if (e.getSource() == mainW.menuItemEnglish) {
				File file = new File("./src/main/resources/english.txt");
				if (!file.exists()) {
					InputStream in = getClass().getResourceAsStream("/english.txt");
					BufferedReader input = new BufferedReader(new InputStreamReader(in));
					Language.initLanguage(input, mainW);
				} else {
					Language.initLanguage(file, mainW);
				}
				
				
			} else if (e.getSource() == mainW.menuItemLatvian) {
				File file = new File("./src/main/resources/latvian.txt");
				if (!file.exists()) {
					InputStream in = getClass().getResourceAsStream("/latvian.txt");
					BufferedReader input = new BufferedReader(new InputStreamReader(in));
					Language.initLanguage(input, mainW);
				} else {
					Language.initLanguage(file, mainW);
				}
				
				
			} else if (e.getSource() == mainW.menuItemRussian) {
				File file = new File("./src/main/resources/russian.txt");
				if (!file.exists()) {
					InputStream in = getClass().getResourceAsStream("/russian.txt");
					BufferedReader input = new BufferedReader(new InputStreamReader(in));
					Language.initLanguage(input, mainW);
				} else {
					Language.initLanguage(file, mainW);
				}
				
				
			} else if (e.getSource() == mainW.menuItemTamil) {
					File file = new File("./src/main/resources/tamil.txt");
					if (!file.exists()) {
						InputStream in = getClass().getResourceAsStream("/tamil.txt");
						BufferedReader input = new BufferedReader(new InputStreamReader(in));
						Language.initLanguage(input, mainW);
					} else {
						Language.initLanguage(file, mainW);
					}
					
					
			} else if (e.getSource() == mainW.menuItemKorean) {
				File file = new File("./src/main/resources/korean.txt");
				if (!file.exists()) {
					InputStream in = getClass().getResourceAsStream("/korean.txt");
					BufferedReader input = new BufferedReader(new InputStreamReader(in));
					Language.initLanguage(input, mainW);
				} else {
					Language.initLanguage(file, mainW);
				}
					
			} else if (e.getSource() == mainW.menuItemJapanese) {
				File file = new File("./src/main/resources/japanese.txt");
				if (!file.exists()) {
					InputStream in = getClass().getResourceAsStream("/japanese.txt");
					BufferedReader input = new BufferedReader(new InputStreamReader(in));
					Language.initLanguage(input, mainW);
				} else {
					Language.initLanguage(file, mainW);
				}
					
			} else if (e.getSource() == mainW.menuItemSpanish) {
				File file = new File("./src/main/resources/spanish.txt");
				if (!file.exists()) {
					InputStream in = getClass().getResourceAsStream("/spanish.txt");
					BufferedReader input = new BufferedReader(new InputStreamReader(in));
					Language.initLanguage(input, mainW);
				} else {
					Language.initLanguage(file, mainW);
				}
				
				
					
			} else if (e.getSource() == mainW.menuItemSpeed) {
				mainW.optionsSpeed.showOptionsSpeed();
			} else if (e.getSource() == mainW.menuItemAbout) {
				new AboutWindow();
			} else if (e.getSource() == mainW.btnZoom) {
				SpectSeqLoad.zoomOut((JScrollPane) MainWindow.tabbedPaneGraphs.getSelectedComponent());
			} else if (e.getSource() == mainW.btnZoom_1) {
				SpectSeqLoad.zoomIn((JScrollPane) MainWindow.tabbedPaneGraphs.getSelectedComponent());
			} else if (e.getSource() == mainW.menuItemExportGraph||e.getSource() == mainW.exportMI) {
				exportGraphImage();
			} else if (e.getSource() == mainW.panel_Spect){
				mainW.panel_Spect.repaint();
			}
		}
		
		private void exportGraphImage() {
			fileChooser.setCurrentDirectory(new File("./"));
			fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
			if (fileChooser.showOpenDialog(mainW) == JFileChooser.APPROVE_OPTION) {
				BufferedImage image = new BufferedImage(MainWindow.tabbedPaneGraphs.getWidth(),
						MainWindow.tabbedPaneGraphs.getHeight(), BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				MainWindow.tabbedPaneGraphs.printAll(g);
				g.dispose();
				try {
					
					File file = fileChooser.getSelectedFile();
			        if (!file.getName().endsWith(".png")) {
			            file = new File(file.getParentFile(), file.getName() + ".png");
			        }
			        
			        int confirm;
			        if (file.exists()) {
			            confirm = JOptionPane.showConfirmDialog(
			                            null, "File already exists, overwrite?", "Overwrite?", JOptionPane.YES_NO_OPTION);
			            if (confirm == JOptionPane.NO_OPTION) {
			                return;
			            }
			        }
					logger.debug("Exported graphs: " + file.getAbsolutePath());
					ImageIO.write(image, "png", file);
				} catch (IOException e) {
					logger.warn(e);
				}
			}
		}
	};

	/**
	 * This method clears JTextFields that represent values of peaks
	 */
	public void clearText() {
		for(List<JTextField> jTextArray : MainWindow.array ){
			for(JTextField jTextField : jTextArray){
				jTextField.setText("");
			}
		}
		
		if (MainWindow.lastThing != null) {
			MainWindow.getMainWindow().panel_Spect.remove(MainWindow.lastThing);
			MainWindow.getMainWindow().spectrumGraphList = new HashMap<>();
		}
	}


	// clear the text field and spinner values in this and in closeAllTab
	ActionListener closeTab = (ActionEvent arg0) -> {
		MainWindow.tabbedPaneGraphs.remove(MainWindow.tabbedPaneGraphs.getSelectedComponent());
		// if this is the last one, then clear text fields
		logger.debug("Component count " + MainWindow.tabbedPaneGraphs.getComponentCount());
		boolean lastPhoneme = true;
		// tabbedPaneGraphs contains more Components than phoneme files
		for (Component comp : MainWindow.tabbedPaneGraphs.getComponents()) {
			if (comp.getClass().equals(JScrollPane.class)) {
				lastPhoneme = false;
				break;
			}
		}

		if (lastPhoneme) {
			clearText();
		}
	};
	
	ActionListener saveTab = (ActionEvent arg0) -> {
		SpectSeqModel temp = getSelectedSpectSeq();
		if (temp == null) {
			logger.debug("Save skipped: the selected tab is not a phoneme");
			return;
		}
		SpectSeqSave.save(temp, new File(temp.path));
	};
	
	ActionListener saveAsTab = (ActionEvent arg0) -> {
		SpectSeqModel temp = getSelectedSpectSeq();
		if (temp == null) {
			logger.debug("Save As skipped: the selected tab is not a phoneme");
			return;
		}

		if (fileChooser.showSaveDialog(mainW) == JFileChooser.APPROVE_OPTION) {
			SpectSeqSave.saveAs(temp, fileChooser.getSelectedFile().getAbsolutePath());
		}
	};

	ActionListener saveSelectionTab = (ActionEvent arg0) -> {
		SpectSeqModel temp = getSelectedSpectSeq();
		if (temp == null) {
			logger.debug("Save Selection skipped: the selected tab is not a phoneme");
			return;
		}
		if (fileChooser.showSaveDialog(mainW) == JFileChooser.APPROVE_OPTION) {
			SpectSeqSave.saveSelection(temp, fileChooser.getSelectedFile());
		}
	};

	ActionListener savePitchEnvelopeTab = (ActionEvent arg0) -> {
		SpectSeqModel temp = getSelectedSpectSeq();
		if (temp == null) {
			logger.debug("Save Pitch Envelope skipped: the selected tab is not a phoneme");
			return;
		}
		if (fileChooser.showSaveDialog(mainW) == JFileChooser.APPROVE_OPTION) {
			SpectSeqSave.savePitchenv(temp, fileChooser.getSelectedFile());
		}
	};

	/**
	 * Returns the phoneme displayed by the selected tab, or {@code null} if the
	 * selected tab is not a phoneme (for example a vowel chart or the prosody
	 * panel).
	 */
	private SpectSeqModel getSelectedSpectSeq() {
		Component selected = MainWindow.tabbedPaneGraphs.getSelectedComponent();
		if (selected instanceof JScrollPane)
			return SpectSeqLoad.getSelectedSpectSeq((JScrollPane) selected);
		return null;
	}
	
	ActionListener closeAllTab = (ActionEvent arg0) -> {
		MainWindow.tabbedPaneGraphs.removeAll();
		clearText();
		
		mainW.menuItemSave.setVisible(false);
		mainW.menuItemSaveAs.setVisible(false);
		mainW.menuItemSaveSelection.setVisible(false);
		mainW.menuItemSavePitchEnvelope.setVisible(false);
		mainW.menuItemClose.setVisible(false);
		mainW.menuItemCloseAll.setVisible(false);
	};

	private class MakeActionListener implements ActionListener {

		private Command action;
		
		public MakeActionListener(Command action) {
			this.action = action;
		}
		
		@Override
		public void actionPerformed(ActionEvent e) {
			espeakNg.makeAction(action);
			if (action == Command.TRANSLATE)
				updateProsodyTab(mainW.textAreaIn.getText(), espeakNg.getVoiceFromSelection());
		}
		
	}

	
	private boolean isPaused = false;
	private Thread lastThread;
	
	// requires espeak-ng library
	ActionListener speak = (ActionEvent arg0) -> {
		String voice = espeakNg.getVoiceFromSelection();
		int speedVoice = mainW.optionsSpeed.getSpinnerValue();
		String text = espeakNg.getText(Command.SPEAK);

		startSpeaking(text, voice, speedVoice);
		updateProsodyInBackground(text, voice);
	};

	/**
	 * Builds the prosody graph for {@code text} and shows it in the Prosody
	 * tab. This is called from the Translate action, so the graph describes
	 * exactly the phoneme text which appeared in the lower text area.
	 */
	private void updateProsodyTab(String text, String voice) {
		if (text == null || text.trim().isEmpty())
			return;

		showProsodyTab(loadProsodyPhonemes(text, voice));
	}

	private List<ProsodyPhoneme> loadProsodyPhonemes(String text, String voice) {
		String translated = joinPhonemeLines(ESpeakService.nativeTextToPhonemes(text, voice));
		String trace = ESpeakService.getProsodyTrace(text, voice, dataPath);
		List<ProsodyPhoneme> prosodyPhonemes = Utilities.getProsodyPhonemes(translated, trace);

		if (prosodyPhonemes.isEmpty()) {
			// Fall back to the old MBROLA trace when no audio could be
			// captured. This also keeps the graph usable with older libraries.
			prosodyPhonemes = Utilities.getProsodyData(
					ESpeakService.getProsodyData(text, "mb-en1", dataPath));
		}

		return prosodyPhonemes;
	}

	/**
	 * Updates the prosody tab after the Speak thread has been started. The
	 * espeak-ng calls are synchronized, so this work runs off the EDT.
	 */
	private void updateProsodyInBackground(String text, String voice) {
		Thread thread = new Thread(() -> {
			try {
				List<ProsodyPhoneme> prosodyPhonemes = loadProsodyPhonemes(text, voice);
				if (!prosodyPhonemes.isEmpty())
					SwingUtilities.invokeLater(() -> showProsodyTab(prosodyPhonemes));
			} catch (RuntimeException e) {
				logger.warn("Could not build the prosody graph", e);
			}
		}, "espeak-prosody");
		thread.start();
	}

	private void showProsodyTab(List<ProsodyPhoneme> prosodyPhonemes) {
		final ProsodyDisplay graph = new ProsodyDisplay(prosodyPhonemes);
		graph.setPlaybackHandler(phonemes -> {
			final String voice = espeakNg.getVoiceFromSelection();
			Thread thread = new Thread(
					() -> ProsodyPlayback.playEdited(phonemes, voice, dataPath),
					"prosody-playback");
			thread.setDaemon(true);
			thread.start();
		});
		graph.setStatusListener(text -> graph.setToolTipText(text));
		JScrollPane pane = new JScrollPane(graph, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
				JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		pane.setBorder(null);
		pane.getVerticalScrollBar().setUnitIncrement(16);

		int existingTab = findTab("Prosody");
		if (existingTab >= 0) {
			MainWindow.tabbedPaneGraphs.remove(existingTab);
			MainWindow.tabbedPaneGraphs.insertTab("Prosody", null, pane, null, existingTab);
			MainWindow.tabbedPaneGraphs.setSelectedIndex(existingTab);
		} else {
			MainWindow.tabbedPaneGraphs.addTab("Prosody", pane);
			MainWindow.tabbedPaneGraphs.setSelectedComponent(pane);
		}

		// The preferred height depends on how the phonemes wrap, which in
		// turn depends on the viewport width. Re-query it after layout.
		SwingUtilities.invokeLater(() -> {
			graph.revalidate();
			graph.repaint();
		});
	}

	private static int findTab(String title) {
		for (int i = 0; i < MainWindow.tabbedPaneGraphs.getTabCount(); i++) {
			if (title.equals(MainWindow.tabbedPaneGraphs.getTitleAt(i)))
				return i;
		}
		return -1;
	}

	private static String joinPhonemeLines(String[] lines) {
		if (lines == null)
			return "";
		StringBuilder builder = new StringBuilder();
		for (String line : lines) {
			if (line == null)
				continue;
			if (builder.length() > 0)
				builder.append('\n');
			builder.append(line);
		}
		return builder.toString();
	}

	ActionListener speakFile = (ActionEvent arg0) -> {
		String voice = espeakNg.getVoiceFromSelection();
		int speedVoice = mainW.optionsSpeed.getSpinnerValue();
		
		if (fileChooser.showOpenDialog(mainW) == JFileChooser.APPROVE_OPTION) {
			File selectedFile = fileChooser.getSelectedFile();
			try {
				String text = new String(Files.readAllBytes(selectedFile.toPath()), StandardCharsets.UTF_8);
				startSpeaking(text, voice, speedVoice);
			} catch (IOException e) {
				logger.warn("Could not read file " + selectedFile.getAbsolutePath(), e);
			}
		}
	};
	
	private void startSpeaking(String text, String voice, int speed) {
		startSpeaking(text, voice, speed, null);
	}

	private void startSpeaking(String text, String voice, int speed, String punctuation) {
		lastThread = new Thread(() -> {
			if (punctuation == null)
				ESpeakService.speakText(text, voice, speed, dataPath);
			else
				ESpeakService.speakText(text, voice, speed, punctuation, dataPath);
		}, "espeak-speak");
		lastThread.start();

		Thread tMonitor = createMonitorThread();
		tMonitor.start();
	}

	private Thread createMonitorThread() {
		return new Thread() {
			@Override
			public void run() {
				mainW.menuItemSpeak.setEnabled(false); mainW.menuItemSpeakfile.setEnabled(false);
				mainW.btnSpeak.setEnabled(false); mainW.btnPause.setEnabled(true);
				mainW.btnStop.setEnabled(true); mainW.menuItemPause.setEnabled(true);
				mainW.menuItemStop.setEnabled(true); mainW.menuItemSpeakPunctuation.setEnabled(false);
				mainW.menuItemSpeakCharacters.setEnabled(false); mainW.menuItemSpeakCharacterName.setEnabled(false);
				try {
					while (lastThread.isAlive()) {
						Thread.sleep(50);
					}
				} catch (InterruptedException e) {
					logger.warn(e);
					Thread.currentThread().interrupt();
				}
				mainW.menuItemSpeak.setEnabled(true); mainW.menuItemSpeakfile.setEnabled(true);
				mainW.btnSpeak.setEnabled(true); mainW.btnPause.setEnabled(false);
				mainW.btnStop.setEnabled(false); mainW.menuItemPause.setEnabled(false);
				mainW.menuItemStop.setEnabled(false); mainW.menuItemSpeakPunctuation.setEnabled(true);
				mainW.menuItemSpeakCharacters.setEnabled(true); mainW.menuItemSpeakCharacterName.setEnabled(true);
			}
		};
	}
	
	ActionListener pauseFile = (ActionEvent e) -> {
		if (!isPaused) {
			ESpeakService.pausePlayback();
			mainW.menuItemPause.setText("Unpause");
			mainW.btnPause.setIcon(mainW.resumeIcon);
		}
		else {
			ESpeakService.resumePlayback();
			mainW.menuItemPause.setText("Pause");
			mainW.btnPause.setIcon(mainW.pauseIcon);
		}
		isPaused = !isPaused;
	};
	
	
	ActionListener stopFile = (ActionEvent arg0) -> {
		ESpeakService.stopPlayback();
		isPaused = false;
		
		mainW.menuItemPause.setText("Pause");
		mainW.btnPause.setIcon(mainW.pauseIcon);
	};
	
	ActionListener selectVoice = (ActionEvent a) -> {
		File voicesDir = new File(dataPath, "espeak-ng-data/voices");
		File start = new File(prefs.get("voiceDir", voicesDir.getAbsolutePath()));
		if (!start.isDirectory())
			start = voicesDir;
		fileChooser = new JFileChooser(start);
		fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
		if (fileChooser.showOpenDialog(mainW) == JFileChooser.APPROVE_OPTION) {
			File selected = fileChooser.getSelectedFile();
			prefs.put("", selected.getParent());
			prefs.put("voiceDir", selected.getParent());
			String voiceId = selected.getName();
			try {
				String root = voicesDir.getCanonicalPath();
				String path = selected.getCanonicalPath();
				if (path.startsWith(root + File.separator))
					voiceId = path.substring(root.length() + 1)
							.replace(File.separatorChar, '/');
			} catch (IOException e) {
				logger.warn(e);
			}
			EspeakNg.setSelectedVoice(voiceId);
			logger.info(selected.getName());
		}
	};


	ActionListener selectVoiceVariant = new ActionListener() {
		public void actionPerformed(ActionEvent a) {
			File variantsDir = new File(dataPath, "espeak-ng-data/voices/!v");
			File start = new File(prefs.get("variantDir", variantsDir.getAbsolutePath()));
			if (!start.isDirectory())
				start = variantsDir;
			fileChooser = new JFileChooser(start);
			fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
			if (fileChooser.showOpenDialog(mainW) == JFileChooser.APPROVE_OPTION) {
				File selected = fileChooser.getSelectedFile();
				prefs.put("", selected.getParent());
				prefs.put("variantDir", selected.getParent());
				String variant = selected.getName();
				if (variant.matches("[A-Za-z0-9_.-]+"))
					EspeakNg.setVoiceVariant(variant);
			}
		}
	};
	
	ActionListener viaFileChooser = (ActionEvent e) -> usingFileChooser();
	
	private File usingFileChooser(){
		fileChooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
		int returnVal = fileChooser.showDialog(mainW, "Select");
		
		if (returnVal == JFileChooser.APPROVE_OPTION) {
			File file = fileChooser.getSelectedFile();
			logger.debug(file.getAbsolutePath() + " " + file.isDirectory());
			return fileChooser.getSelectedFile();
		}
		
		return null;
	}
	
	private class FoldersListener implements ActionListener {

		private Command key;
		
		public FoldersListener(Command key) {
			this.key = key;
		}
		
		@Override
		public void actionPerformed(ActionEvent arg0) {
			File temp = usingFileChooser();
			if (temp != null) {
				folders.put(key, temp);
				prefs.put(folderKey(key), temp.getAbsolutePath());
				prefs.put(key.name(), temp.getAbsolutePath());
			}
		}
		
	}

	private class GetTextListener implements ActionListener {

		private Command command;
		
		public GetTextListener(Command command) {
			this.command = command;
		}
		
		@Override
		public void actionPerformed(ActionEvent e) {
			String voice = espeakNg.getVoiceFromSelection();
			int speedVoice = mainW.optionsSpeed.getSpinnerValue();

			startSpeaking(espeakNg.getText(command), voice, speedVoice,
					EspeakNg.getPunctuationList(command));
		}
	}



	ActionListener countWordOccurance = (ActionEvent e) -> {
		String[] keys = mainW.textAreaIn.getText().toLowerCase().replaceAll("\n", " ")
				.replaceAll("[^a-zA-Z0-9\\s\\.-]", "").split("\\s+");
		Map<String, Integer> map = new TreeMap<>();
		
		for (String key : keys) {
			map.compute(key, (k, v) -> v == null ? 1 : v+1);
		}
		
		String[] words = map.toString().split(", ");
		if (words.length > 0){
			words[0] = words[0].substring(1);
			words[words.length-1] = words[words.length-1].substring(0, words[words.length-1].length()-1);
		}

			
		new WordFrequencyWindow(words);
	};
  
	
	private class CompileListener implements ActionListener {

		private String compileCommand;
		
		public CompileListener(String compileCommand) {
			this.compileCommand = compileCommand;
		}
		
		@Override
		public void actionPerformed(ActionEvent e) {
			if (e.getSource() == mainW.menuItemCompileDictionary || e.getSource() == mainW.menuItemCompileDictionarydebug) {
				fileChooser.setCurrentDirectory(folders.get(Command.DICT_SOURCE));
				if (fileChooser.showOpenDialog(mainW) == JFileChooser.APPROVE_OPTION) {
					File selectedFile = fileChooser.getSelectedFile();
					String dictionaryName = selectedFile.getName().split("_")[0];
					int flags = "compile-debug".equals(compileCommand) ? 1 : 0;
					ESpeakService.compileDictionary(selectedFile.getParent() + File.separator,
							dictionaryName, flags, dictionaryName, dataPath);
				}
			}
		}
	}
	
	ActionListener compilePhonemeData = (ActionEvent e) -> {
		if (e.getSource() == mainW.menuItemCompilePhonemeData) {
			ESpeakService.compilePhonemeData(folders.get(Command.PHONEME_SOURCE).getAbsolutePath(), 22050, dataPath);
		}
	};

	ActionListener compileSampleRate = (ActionEvent e) -> {
		Object inputValue = JOptionPane.showInputDialog(mainW,
				"Sample rate\nResample (needs 'sox' program)\nRange: 5000 - 48000",
				"Compile phoneme data with a specified sample rate",
				JOptionPane.QUESTION_MESSAGE, null, null, "22050");
		if (inputValue == null)
			return;
		String input = inputValue.toString();
		try {
			long rate = Long.parseLong(input.trim());
			if (rate < 5000 || rate > 48000) {
				JOptionPane.showMessageDialog(mainW,
						"Sample rate must be between 5000 and 48000");
				return;
			}
			ESpeakService.compilePhonemeData(
					folders.get(Command.PHONEME_SOURCE).getAbsolutePath(),
					rate, dataPath);
		} catch (NumberFormatException ex) {
			JOptionPane.showMessageDialog(mainW,
					"Please enter a valid sample rate");
		}
	};

	private String currentDictionaryName() {
		String voice = espeakNg.getVoiceFromSelection();
		if (voice == null || voice.isEmpty())
			return "en";
		int plus = voice.indexOf('+');
		if (plus > 0)
			voice = voice.substring(0, plus);
		int slash = voice.lastIndexOf('/');
		if (slash >= 0)
			voice = voice.substring(slash + 1);
		int dash = voice.indexOf('-');
		if (dash > 0)
			voice = voice.substring(0, dash);
		return voice;
	}

	private String dictionaryNameFromFile(File file) {
		String name = file.getName();
		if (name.endsWith("_rules.txt"))
			return name.substring(0, name.length() - "_rules.txt".length());
		if (name.endsWith("_rules"))
			return name.substring(0, name.length() - "_rules".length());
		return name;
	}

	private File chooseRulesFile() {
		File dictSource = folders.get(Command.DICT_SOURCE);
		File existing = dictSource == null ? null
				: Extras.findRulesFile(dictSource, currentDictionaryName());
		if (existing != null && existing.isFile())
			return existing;
		if (dictSource != null)
			fileChooser.setCurrentDirectory(dictSource);
		if (fileChooser.showOpenDialog(mainW) == JFileChooser.APPROVE_OPTION)
			return fileChooser.getSelectedFile();
		return null;
	}

	ActionListener layoutRules = (ActionEvent e) -> {
		File rules = chooseRulesFile();
		if (rules == null)
			return;
		try {
			Extras.dictionaryFormat(rules.getParentFile(),
					dictionaryNameFromFile(rules));
		} catch (IOException ex) {
			logger.warn("Failed to format rules: " + rules.getAbsolutePath(), ex);
		}
	};

	ActionListener sortRules = (ActionEvent e) -> {
		File rules = chooseRulesFile();
		if (rules == null)
			return;
		try {
			Extras.dictionarySort(rules.getParentFile(),
					dictionaryNameFromFile(rules), new java.util.ArrayList<File>());
		} catch (IOException ex) {
			logger.warn("Failed to sort rules: " + rules.getAbsolutePath(), ex);
		}
	};

	ActionListener convertToUtf8 = (ActionEvent e) -> {
		File dictSource = folders.get(Command.DICT_SOURCE);
		if (dictSource != null)
			fileChooser.setCurrentDirectory(dictSource);
		if (fileChooser.showOpenDialog(mainW) != JFileChooser.APPROVE_OPTION)
			return;
		File selected = fileChooser.getSelectedFile();
		try {
			Extras.convertToUtf8(selected, espeakNg.getVoiceFromSelection());
		} catch (IOException ex) {
			logger.warn("Failed to convert file: " + selected.getAbsolutePath(), ex);
		}
	};

	private ActionListener lexiconListener(final String language) {
		return new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				File dictSource = folders.get(Command.DICT_SOURCE);
				if (dictSource != null)
					fileChooser.setCurrentDirectory(dictSource);
				if (fileChooser.showOpenDialog(mainW) != JFileChooser.APPROVE_OPTION)
					return;
				File selected = fileChooser.getSelectedFile();
				try {
					CompareLexicon.Summary summary = CompareLexicon.compareLexicon(
							language, selected, dictSource, dataPath);
					logger.info(summary.message);
					mainW.textAreaOut.setText(summary.message);
				} catch (IOException ex) {
					logger.warn("Failed to process lexicon: "
							+ selected.getAbsolutePath(), ex);
				}
			}
		};
	}
	
	ActionListener compileMbrolaPhonemes = (ActionEvent e) -> {
		if (e.getSource() == mainW.menuItemCompileMbrolaPhonemes) {
			fileChooser.setCurrentDirectory(new File(dataPath + "/phsource/mbrola/"));
			if (fileChooser.showOpenDialog(mainW) == JFileChooser.APPROVE_OPTION) {
				ESpeakService.compileMbrolaVoice(fileChooser.getSelectedFile().getAbsolutePath(), dataPath);
			}
		}
	};
	
	ActionListener compileIntonationData = (ActionEvent e) -> {
		if (e.getSource() == mainW.menuItemCompileIntonationData) {
			ESpeakService.compileIntonation(dataPath);
		}
	};
	
	ActionListener showDocumentation = (ActionEvent arg0) -> {
		File file = findDocumentationFile();
		if (file == null) {
			JOptionPane.showMessageDialog(mainW,
					"Documentation was not found in the docs directory.",
					"Documentation", JOptionPane.WARNING_MESSAGE);
			return;
		}

		Desktop desktop = Desktop.isDesktopSupported() ? Desktop.getDesktop() : null;
		if (desktop != null && desktop.isSupported(Desktop.Action.BROWSE)) {
			try {
				desktop.browse(file.toURI());
				return;
			} catch (IOException e) {
				logger.warn(e);
			}
		}

		JOptionPane.showMessageDialog(mainW,
				"Could not open " + file.getAbsolutePath(), "Documentation",
				JOptionPane.WARNING_MESSAGE);
	};

	/**
	 * Returns the documentation entry point to open. espeakedit ships a
	 * generated {@code docindex.html}; this project keeps its documentation as
	 * Markdown, so the index is only preferred when it exists.
	 */
	private File findDocumentationFile() {
		File[] candidates = { new File("./docs/docindex.html"),
				new File("./docs/editor.md"), new File("./docs/editor_if.md"),
				new File("./README.md") };
		for (File candidate : candidates) {
			if (candidate.isFile())
				return candidate;
		}
		return null;
	}
	
	/**
	 * Returns the vowel-chart data file for the given language. Generated
	 * charts live in {@code phsource/vowelcharts}; when they have not been
	 * generated yet, fall back to the charts shipped in the espeak-ng docs.
	 */
	private File findVowelChart(String language) {
		for (String directory : new String[] { "phsource/vowelcharts",
				"docs/phonemes/vowelcharts" }) {
			File chart = new File(new File(dataPath, directory), language);
			if (chart.isFile())
				return chart;
		}
		return null;
	}

	private File findVowelChartDirectory() {
		for (String directory : new String[] { "phsource/vowelcharts",
				"docs/phonemes/vowelcharts" }) {
			File charts = new File(dataPath, directory);
			if (charts.isDirectory())
				return charts;
		}
		return new File(dataPath, "phsource/vowelcharts");
	}

	ActionListener exportDirectoryVowelFiles = (ActionEvent e) -> {
		fileChooser = new JFileChooser(findVowelChartDirectory());
		fileChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		if (e.getSource() == mainW.menuItemFromDirectoryVowelFiles
				&& fileChooser.showOpenDialog(mainW) == JFileChooser.APPROVE_OPTION) {
			File directory = fileChooser.getSelectedFile();
			List<Vowel> vowels = VowelChart.vowelChartDir(directory);
			if (vowels.isEmpty()) {
				JOptionPane.showMessageDialog(mainW,
						"No vowel files were found in "
								+ directory.getAbsolutePath()
								+ ".\nA vowel file needs at least three keyframes "
								+ "and a vowel-centre marker.",
						"Vowel chart", JOptionPane.WARNING_MESSAGE);
				return;
			}
			VowelChart.vowelChart(vowels, directory.getName());
		}
	};
	
	ActionListener switchLang = (ActionEvent e) -> {
		String lang = espeakNg.getVoiceFromSelection();
		if (lang == null || lang.isEmpty())
			lang = "en";
		int plus = lang.indexOf('+');
		if (plus > 0)
			lang = lang.substring(0, plus);
		int slash = lang.lastIndexOf('/');
		if (slash >= 0)
			lang = lang.substring(slash + 1);
		int dash = lang.indexOf('-');
		if (dash > 0)
			lang = lang.substring(0, dash);

		File chart = null;
		File phonemeSource = folders.get(Command.PHONEME_SOURCE);
		if (phonemeSource != null) {
			try {
				MakeVowelLists.Result result = MakeVowelLists.makeVowelLists(
						new File(dataPath, "espeak-ng-data"), phonemeSource);
				chart = result.chartFor(lang);
				if (chart == null && !result.chartFiles.isEmpty())
					chart = result.chartFiles.get(0);
			} catch (IOException ex) {
				logger.warn("Could not generate vowel charts from compiled data", ex);
			}
		}
		if (chart == null || !chart.isFile())
			chart = findVowelChart(lang);
		if (chart == null) {
			logger.warn("No vowel chart data found for language '" + lang + "'");
			return;
		}
		VowelChart.vowelChart(chart.getPath(), mainW);
	};

	/**
	 * Populates the Voice -&gt; Select Voice submenu with the voices reported
	 * by eSpeak NG, keeping the pre-existing radio items used by the UI and
	 * tests.
	 */
	private void populateVoiceMenu() {
		String[] voices = ESpeakService.nativeListVoices(dataPath);
		if (voices == null)
			return;
		java.util.Set<String> known = new java.util.HashSet<>();
		known.add("en");
		known.add("lv");
		known.add("pl");
		known.add("ko");
		known.add("ja");
		known.add("es");
		known.add("ta");
		for (String id : voices) {
			if (id == null || id.isEmpty() || !known.add(id))
				continue;
			JRadioButtonMenuItem item = new JRadioButtonMenuItem(id);
			item.setName(id + "Voice");
			item.putClientProperty("voiceId", id);
			item.addActionListener(e -> EspeakNg.setSelectedVoice(null));
			mainW.menuSelectVoice.add(item);
			mainW.groupOfVoices.add(item);
		}
	}

	/**
	 * This method is called for to add created listeners to GUI elements
	 */
	public void initHandlers() {

		MainWindow.tabbedPaneGraphs.addChangeListener(getPhoneme);

		// File

		mainW.menuItemOpen.addActionListener(event);
		mainW.menuItemOpen2.addActionListener(event);
		mainW.menuItemExportGraph.addActionListener(event);
		mainW.menuItemSave.addActionListener(saveTab);
		mainW.menuItemSaveAs.addActionListener(saveAsTab);
		mainW.menuItemSaveSelection.addActionListener(saveSelectionTab);
		mainW.menuItemSavePitchEnvelope.addActionListener(savePitchEnvelopeTab);
		mainW.menuItemClose.addActionListener(closeTab);
		mainW.menuItemCloseAll.addActionListener(closeAllTab);
		mainW.menuItemQuit.addActionListener(event);

		// Speak

		mainW.menuItemTranslate.addActionListener(new MakeActionListener(Command.TRANSLATE));
		mainW.menuItemShowRules.addActionListener(new MakeActionListener(Command.SHOW_RULES));
		mainW.menuItemShowIPA.addActionListener(new MakeActionListener(Command.SHOW_IPA));
		mainW.menuItemSpeak.addActionListener(speak);
		mainW.menuItemSpeakfile.addActionListener(speakFile);
		mainW.menuItemPause.addActionListener(pauseFile);
		mainW.menuItemStop.addActionListener(stopFile);

		// Voice
		populateVoiceMenu();
		mainW.menuItemSelectVoice.addActionListener(selectVoice);
		mainW.menuItemSelectVoiceVariant.addActionListener(selectVoiceVariant);

		// Options

		mainW.menuItemMasterPhonemesFile.addActionListener(new FoldersListener(Command.PH_FILE));
		mainW.menuItemPhonemeDataSource.addActionListener(new FoldersListener(Command.PHONEME_SOURCE));
		mainW.menuItemDictionaryDataSource.addActionListener(new FoldersListener(Command.DICT_SOURCE));
		mainW.menuItemSynthesizedSoundWAVfile.addActionListener(new FoldersListener(Command.WAV_FILE));
		mainW.menuItemVoiceFileToModifyFormantPeaks.addActionListener(new FoldersListener(Command.VOICE_FILE));
		
		mainW.menuItemEnglish.addActionListener(event);
		mainW.menuItemLatvian.addActionListener(event);
		mainW.menuItemRussian.addActionListener(event);
		mainW.menuItemTamil.addActionListener(event);
		mainW.menuItemKorean.addActionListener(event);
		mainW.menuItemJapanese.addActionListener(event);
		mainW.menuItemSpanish.addActionListener(event);
		
		
		mainW.menuItemSpeed.addActionListener(event);
		mainW.menuItemSpeakPunctuation.addActionListener(new GetTextListener(Command.SPEAK_PUNC));
		mainW.menuItemSpeakCharacters.addActionListener(new GetTextListener(Command.SPEAK_BY_SYMBOL));
		mainW.menuItemSpeakCharacterName.addActionListener(new GetTextListener(Command.SPEAK_CHAR_NAME));
        mainW.openMI.addActionListener(event);
        mainW.exportMI.addActionListener(event);
        mainW.clMI.addActionListener(event);
        mainW.quitMI.addActionListener(event);

		// Tools

		mainW.menuItemFromDirectoryVowelFiles.addActionListener(exportDirectoryVowelFiles);
		mainW.menuItemFromCompiledPhoneme.addActionListener(switchLang);
		mainW.menuItemConvertToUtf8.addActionListener(convertToUtf8);
		mainW.menuItemCountWordOccurrences.addActionListener(countWordOccurance);
		mainW.menuItemPLBulgarian.addActionListener(lexiconListener("bg"));
		mainW.menuItemPLGerman.addActionListener(lexiconListener("de"));
		mainW.menuItemPLItalian.addActionListener(lexiconListener("it"));
		mainW.menuItemPLRussian.addActionListener(lexiconListener("ru"));

		// Compile

		mainW.menuItemCompileDictionary.addActionListener(new CompileListener("compile"));
		mainW.menuItemCompileDictionarydebug.addActionListener(new CompileListener("compile-debug"));
		mainW.menuItemCompilePhonemeData.addActionListener(compilePhonemeData);
		mainW.menuItemCompileSampleRate.addActionListener(compileSampleRate);
		mainW.menuItemCompileMbrolaPhonemes.addActionListener(compileMbrolaPhonemes);
		mainW.menuItemCompileIntonationData.addActionListener(compileIntonationData);
		mainW.menuItemLayoutRules.addActionListener(layoutRules);
		mainW.menuItemSortRules.addActionListener(sortRules);

		// Help

		mainW.menuItemEspeakDocumentation.addActionListener(showDocumentation);
		mainW.menuItemAbout.addActionListener(event);

		// Zoom buttons
		mainW.btnZoom.addActionListener(event);
		mainW.btnZoom_1.addActionListener(event);

		// Prosody ("Text") tab buttons
		mainW.btnTranslate.addActionListener(new MakeActionListener(Command.TRANSLATE));
		mainW.btnShowRules.addActionListener(new MakeActionListener(Command.SHOW_RULES));
		mainW.btnShowIPA.addActionListener(new MakeActionListener(Command.SHOW_IPA));
		mainW.btnSpeak.addActionListener(speak);
		mainW.btnPause.addActionListener(pauseFile);
		mainW.btnStop.addActionListener(stopFile);

		mainW.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent arg0) {
				ESpeakService.stopPlayback();
			}
		});
		
		addTFListeners();
	}

	/**
	 * Method that is called to set visible following menu items: "Save, Save
	 * As, Close. Close All"
	 * 
	 * @param mainW
	 *            mainW (main window) was used in early stages of code, when
	 *            singleton pattern was not implemented, so it is passed as
	 *            parameter in many places.
	 */

	private static void setVisibleMenuItemsFile(MainWindow mainW) {

		boolean toSetVisible = MainWindow.tabbedPaneGraphs.getTabCount() != 0;
		mainW.menuItemSave.setVisible(toSetVisible);
		mainW.menuItemSaveAs.setVisible(toSetVisible);
		mainW.menuItemSaveSelection.setVisible(toSetVisible);
		mainW.menuItemSavePitchEnvelope.setVisible(toSetVisible);
		mainW.menuItemClose.setVisible(toSetVisible);
		mainW.menuItemCloseAll.setVisible(toSetVisible);
	}

	/**
	 * This method should be (and is) called from initHandlers(), to add
	 * listeners to JTextFields that represent values of peaks
	 * 
	 * Could not do it in a for loop, that is why it is so long
	 */

	public void addTFListeners() {
		// These listeners works on ENTER button

		// Frequency text fields
		for(int i=0; i<MainWindow.tfFreq.size();i++){
			final int index =i;
			MainWindow.tfFreq.get(i).addActionListener((ActionEvent ae) -> {
				try {
					mainW.focusedFrame.peaks[index].pkfreq = Short.parseShort(MainWindow.tfFreq.get(index).getText());
					mainW.focusedPanel.repaint();
				} catch (NumberFormatException ex) {
					logger.warn(ex);
				}
			});
		}
		// Height text fields
		for(int i=0; i<MainWindow.tfHeight.size();i++){
			final int index =i;
			MainWindow.tfHeight.get(i).addActionListener((ActionEvent ae) -> {
				try {
					short value = Short.parseShort(MainWindow.tfHeight.get(index).getText());
					value = (short) (value << 6);
					mainW.focusedFrame.peaks[index].pkheight = value;
					mainW.focusedFrame.keyframe = SpectSeqModel
							.isKeyframe(mainW.focusedFrame.peaks);
					mainW.focusedPanel.repaint();
				} catch (NumberFormatException ex) {
					logger.warn(ex);
				}
			});
		}
		// width text fields (also changes peaks.pkright behind the scenes)
		
		for(int i=0; i<MainWindow.tfWidth.size();i++){
			final int index =i;
			MainWindow.tfWidth.get(i).addActionListener((ActionEvent ae) -> {
				try {
					String[] text = MainWindow.tfWidth.get(index).getText().split("/");
					if (text.length == 1) {
						short value = Short.parseShort(text[0]);
						mainW.focusedFrame.peaks[index].pkwidth = (short) (value * 2);
						mainW.focusedFrame.peaks[index].pkright = (short) (value * 2);
					} else if (text.length == 2) {
						short value = Short.parseShort(text[0]);
						mainW.focusedFrame.peaks[index].pkright = (short) (value * 2);
						value = Short.parseShort(text[1]);
						mainW.focusedFrame.peaks[index].pkwidth = (short) (value * 2);
					}
					mainW.focusedPanel.repaint();
				} catch (NumberFormatException ex) {
					logger.warn(ex);
				}
			});
		}

		// klt_bw text fields
		for(int i=0; i<MainWindow.tfBw.size();i++){
			final int index =i;
			MainWindow.tfBw.get(i).addActionListener((ActionEvent ae) -> {
				try {
					mainW.focusedFrame.peaks[index+1].klt_bw = Short.parseShort(MainWindow.tfBw.get(index).getText());
					mainW.focusedPanel.repaint();
				} catch (NumberFormatException ex) {
					logger.warn(ex);
				}
			});
		}
	
		// klt_ap text fields

		for(int i=0; i<MainWindow.tfAp.size();i++){
			final int index =i;
			MainWindow.tfAp.get(i).addActionListener((ActionEvent ae) -> {
				try {
					mainW.focusedFrame.peaks[index+1].klt_ap = Short.parseShort(MainWindow.tfAp.get(index).getText());
					mainW.focusedPanel.repaint();
				} catch (NumberFormatException ex) {
					logger.warn(ex);
				}
			});
		}
	
		// klt_bp text fields
		
		for(int i=0; i<MainWindow.tfBp.size();i++) {
			final int index =i;
			MainWindow.tfBp.get(i).addActionListener((ActionEvent ae) -> {
				try {
					mainW.focusedFrame.peaks[index+1].klt_bp = Short.parseShort(MainWindow.tfBp.get(index).getText());
					mainW.focusedPanel.repaint();
				} catch (NumberFormatException ex) {
					logger.warn(ex);
				}
			});
		}

		// Klatt parameters (same order as espeakedit's FormantDlg)
		MainWindow.spAV.addChangeListener((ChangeEvent ce) -> updateKlattParameter(0, MainWindow.spAV));
		MainWindow.spFNZ.addChangeListener((ChangeEvent ce) -> updateKlattParameter(1, MainWindow.spFNZ));
		MainWindow.spTilt.addChangeListener((ChangeEvent ce) -> updateKlattParameter(2, MainWindow.spTilt));
		MainWindow.spAspr.addChangeListener((ChangeEvent ce) -> updateKlattParameter(3, MainWindow.spAspr));
		MainWindow.spSkew.addChangeListener((ChangeEvent ce) -> updateKlattParameter(4, MainWindow.spSkew));
		MainWindow.spkopen.addChangeListener((ChangeEvent ce) -> updateKlattParameter(5, MainWindow.spkopen));
		MainWindow.spAVp.addChangeListener((ChangeEvent ce) -> updateKlattParameter(6, MainWindow.spAVp));
		MainWindow.spFric.addChangeListener((ChangeEvent ce) -> updateKlattParameter(7, MainWindow.spFric));
		MainWindow.spFricBP.addChangeListener((ChangeEvent ce) -> updateKlattParameter(8, MainWindow.spFricBP));
		MainWindow.spTurb.addChangeListener((ChangeEvent ce) -> updateKlattParameter(9, MainWindow.spTurb));

		// SpectFrameModel length (mS to the next keyframe)
		MainWindow.tfmS.addActionListener((ActionEvent ae) -> {
			if (mainW.focusedFrame == null)
				return;
			SpectSeqModel phoneme = getSelectedSpectSeq();
			if (phoneme == null || phoneme.getSpectDisplay() == null)
				return;
			try {
				int value = Integer.parseInt(MainWindow.tfmS.getText().trim());
				SpectDisplay graph = phoneme.getSpectDisplay();
				graph.setFrameLength(mainW.focusedFrame, value);
				MainWindow.tfmS.setText(String.valueOf(
						(int) (graph.getFrameLength(mainW.focusedFrame, true) + 0.5f)));
				if (mainW.focusedPanel != null)
					mainW.focusedPanel.repaint();
			} catch (NumberFormatException ex) {
				logger.warn(ex);
			}
		});

		// SpectFrameModel amplitude (% amp - SpectFrameModel)
		MainWindow.spampF.addChangeListener((ChangeEvent ce) -> {
			if (mainW.focusedFrame == null)
				return;
			mainW.focusedFrame.amp_adjust = ((Number) MainWindow.spampF.getValue()).intValue();
			if (mainW.focusedPanel != null)
				mainW.focusedPanel.repaint();
		});

		// Sequence amplitude (% amp - Sequence)
		MainWindow.spampS.addChangeListener((ChangeEvent ce) -> {
			SpectSeqModel phoneme = getSelectedSpectSeq();
			if (phoneme == null)
				return;
			phoneme.setSequenceAmplitude(((Number) MainWindow.spampS.getValue()).intValue());
			if (mainW.focusedPanel != null)
				mainW.focusedPanel.repaint();
		});

		// Sequence length (% mS - Sequence)
		MainWindow.spms.addChangeListener((ChangeEvent ce) -> {
			SpectSeqModel phoneme = getSelectedSpectSeq();
			if (phoneme == null)
				return;
			phoneme.setSequenceDuration(((Number) MainWindow.spms.getValue()).intValue());
		});
	}
	
	private void updateKlattParameter(int index, JSpinner spinner) {
		if (mainW.focusedFrame == null || mainW.focusedFrame.klatt_param == null
				|| index < 0 || index >= mainW.focusedFrame.klatt_param.length)
			return;
		int value = ((Number) spinner.getValue()).intValue();
		if (mainW.focusedFrame.klatt_param[index] != value) {
			mainW.focusedFrame.klatt_param[index] = (short) value;
			if (mainW.focusedPanel != null)
				mainW.focusedPanel.repaint();
		}
	}

	/**
	 * Get method for file chooser
	 * 
	 * @return file chooser
	 */
	public JFileChooser getFileChooser() {
		return fileChooser;
	}
	
	// Getters for tests.
	public String getVoice() {
		return espeakNg.getVoiceFromSelection();
	}
	
	public String getVoiceVariant() {
		return espeakNg.getVoiceVariant();
	}
	
}
