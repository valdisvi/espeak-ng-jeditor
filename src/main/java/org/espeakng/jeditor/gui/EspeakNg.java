package org.espeakng.jeditor.gui;

import java.util.Enumeration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.AbstractButton;

import org.apache.log4j.Logger;
import org.espeakng.jeditor.data.Command;
import org.espeakng.jeditor.jni.ESpeakService;

/**
 * The class utilizes functionality of espeak-ng through the JNI bridge in
 * {@link ESpeakService} to either sound the text typed in the upper text area
 * on the "Text" tab, or output required information to the lower text area on
 * the same tab, - according to command (see makeAction() method description
 * down below).
 * 
 * Please see command buttons in MainWindow class (btnTranslate, btnSpeak,
 * btnShowRules, btnShowIPA, as well as mntmSpeakPunctuation and
 * mntmSpeakCharacters). These are assigned corresponding commands. As example,
 * choosing "Speak characters" menu item under the "Options" menu yields
 * "speakBySymbol" command.
 * 
 */

public class EspeakNg {
	private static Logger logger = Logger.getLogger(EspeakNg.class.getName());
	private MainWindow mainW;

	/** Directory containing espeak-ng-data, or null for the default location. */
	private String dataPath;

	/**
	 * Saves chosen voice variant
	 */
	private static String voiceVariant = "";

	/** Voice chosen from a file with Voice -> Select Voice..., or null. */
	private static String selectedVoice = null;

	public static void setSelectedVoice(String voice) {
		selectedVoice = (voice == null || voice.isEmpty()) ? null : voice;
	}

	public static String getSelectedVoice() {
		return selectedVoice;
	}

	public EspeakNg(MainWindow mainW) {
		this(mainW, null);
	}

	public EspeakNg(MainWindow mainW, String dataPath) {
		this.mainW = mainW;
		this.dataPath = dataPath;
	}

	/**
	 * This method performs required action accordingly to passed command (see
	 * list below) and the text typed in the upper text area on the "Text" tab in
	 * the main interface window of the program. The work is done in-process
	 * through espeak-ng's API.
	 * 
	 * List of accepted commands: "translate", "showRules", "showIpa".
	 * 
	 * @param Command
	 *            command
	 */

	public void makeAction(Command command) {
		String text = mainW.textAreaIn.getText();
		String voice = getVoiceFromSelection();

		switch (command) {
		case TRANSLATE:
			String[] phonemes = ESpeakService.nativeTextToPhonemes(text, voice);
			mainW.textAreaOut.setText("");
			if (phonemes != null)
				for (String line : phonemes)
					mainW.textAreaOut.append(line);
			break;
		case SHOW_RULES:
			mainW.textAreaOut.setText(ESpeakService.getShowRules(text, voice, dataPath));
			break;
		case SHOW_IPA:
			mainW.textAreaOut.setText(ESpeakService.getShowIpa(text, voice, dataPath));
			break;
		default:
			logger.warn("Unsupported command: " + command);
		}
	}

	/**
	 * Returns the punctuation characters which should be announced for the
	 * given speak command, or null when no special punctuation mode is needed.
	 * Passing this list to the native synthesis is the in-process equivalent of
	 * the old {@code espeak-ng --punct=...} command line option.
	 */
	public static String getPunctuationList(Command command) {
		switch (command) {
		case SPEAK_PUNC:
			return ",.;?<>@#$%^&*()";
		case SPEAK_CHAR_NAME:
		case SPEAK_BY_SYMBOL:
			return ",;?<>@#.$%^&*()";
		default:
			return null;
		}
	}

	/**
	 * This method receives text typed in upper text area on "Text" tab in
	 * program's main interface, and returns it as string.
	 * 
	 * @param command
	 * @return String text
	 */
	public String getText(Command command) {

		String text = mainW.textAreaIn.getText();

		switch (command) {
			case SPEAK_BY_SYMBOL:
				Pattern noSpaces = Pattern.compile("\\s+");
				Matcher m = noSpaces.matcher(mainW.textAreaIn.getText());
				
				return m.replaceAll("").replaceAll(".(?!$)", "$0 ");
			case SPEAK_CHAR_NAME:
				StringBuilder c = new StringBuilder();
			    for (int i = 0; i < text.length(); i++) {
			        String character = String.valueOf(text.charAt(i));
			    	
			        if (character.matches("[AEIOUYaeiouy]+") && (i + 1 < text.length()) && (text.charAt(i+1) != ' ')) {
			            c.append(text.charAt(i)+" ");
			        } else {
			            c.append(String.valueOf(text.charAt(i)));
			        }
			    }

			    return c.toString();
			case SPEAK_PUNC:
				StringBuilder sb = new StringBuilder();
			    String character;
			    
			    for (int i = 0; i < text.length(); i++) {
			    	character = String.valueOf(text.charAt(i));
			    	
			        if (character.matches("[a-zA-Z]+")) {
			            sb.append(' ');
			        } else {
			            sb.append(character);
			        }
			    }
			    
			    return sb.toString();
			default:
				return text;
		}
	}
	/**
	 * This method sets pronunciation rules depending on chosen voice (Voice ->
	 * Select Voice). It returns string "en", "ru", "lv" "pl" "ko" "ja" "es".
	 * 
	 */
	public String getVoiceFromSelection() {
		String text = "";
		String dynamicVoice = null;

		// Get voice from selection
		// Voice -> Select Voice
		for (Enumeration<AbstractButton> buttons = mainW.groupOfVoices.getElements(); buttons.hasMoreElements();) {
			AbstractButton button = buttons.nextElement();
			if (button.isSelected()) {
				Object voiceId = button.getClientProperty("voiceId");
				if (voiceId != null)
					dynamicVoice = String.valueOf(voiceId);
				else
					text = button.getText();
				break;
			}
		}

		String voice;
		if (selectedVoice != null) {
			voice = selectedVoice;
		} else if (dynamicVoice != null) {
			voice = dynamicVoice;
		} else {
			voice = "en";
			if (text.equals("Latvian"))
				voice = "lv";
			if (text.equals("Polish"))
				voice = "pl";
			if (text.equals("Korean"))
				voice = "ko";
			if (text.equals("Japanese"))
				voice = "ja";
			if (text.equals("Spanish"))
				voice = "es";
			if (text.equals("Tamil"))
				voice = "ta";
		}

		if (!voiceVariant.equals("") && !voice.contains("+"))
			voice += "+" + voiceVariant;
		return voice;
	}

	public String getVoiceVariant() {
		return voiceVariant;
	}

	public static void setVoiceVariant(String voiceVariant) {
		EspeakNg.voiceVariant = voiceVariant;
	}
	

}
