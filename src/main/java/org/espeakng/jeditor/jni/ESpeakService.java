package org.espeakng.jeditor.jni;

import java.io.ByteArrayInputStream;
import java.util.Arrays;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;

import org.apache.log4j.Logger;

/*-
 * EspeakService class is used to call native EspeakNG functions
 * EspeakService loads libespeakservice.so library witch calls EspeakNG public library functions and 
 * use JNI to return values back to this Java class. At this stage libespeakservice.so library
 * is written "by hand". 
 * 
 * If this class is changed there should be according changes made to /jni/src/eSpeakService.c and
 * libespeakservice.so should be recompiled. To ease this task there is bash script updateJNIchanges.sh
 * Before executing this script for the first time there should be path variables updated in it. It is normal 
 * if it shows some warnings for EspeakNG code part (.. espeak-ng/src/libespeak-ng/event.h... warning: ..).  
 * 
 * If some of necessary functions are not exposed in espeak-ng, check *.h file and add in *.c file lines: 
 *     ...
 *     #pragma GCC visibility push(default) // expose following function to public API
 *     exposedFuction() 
 *     ...
 *     #pragma GCC visibility pop 			// stop exposing to public API
 *     ...
 * and rerun updateJNIchanges.sh script.
 * 		
 */
public class ESpeakService {
	private static Logger logger = Logger.getLogger(ESpeakService.class);

	private ESpeakService() {
		throw new IllegalStateException("ESpeakService Utility class");
	}
	

	public static native void nativeSpeak(String language, String text);

	/**
	 * Synthesizes the given eSpeak phoneme mnemonics (for example "a", "i:", "@")
	 * through the espeak-ng API and returns the result as an in-memory WAV file.
	 *
	 * @param phonemes phoneme mnemonics, either plain ("a") or already wrapped in
	 *                 "[[ ]]"
	 * @param language voice/language used for the phoneme table lookup
	 * @param dataPath directory which contains {@code espeak-ng-data}, or null
	 *                 to use espeak-ng's default data location
	 * @return WAV file bytes, or null if synthesis failed
	 */
	public static synchronized native byte[] nativeSynthesizePhonemes(String phonemes, String language, String dataPath);

	private static Clip currentClip;

	/**
	 * Synthesizes the given phoneme mnemonics via JNI and plays the resulting
	 * sound. Any sound started by a previous call is stopped first.
	 */
	public static void playPhoneme(String phonemes, String language) {
		playPhoneme(phonemes, language, null);
	}

	public static void playPhoneme(String phonemes, String language, String dataPath) {
		byte[] wav = nativeSynthesizePhonemes(phonemes, language, dataPath);
		playWav(wav);
	}

	/**
	 * Plays in-memory WAV data returned by the native synthesis methods.
	 */
	public static void playWav(byte[] wav) {
		if (wav == null || wav.length <= 44) {
			logger.warn("No audio data was synthesized");
			return;
		}
		stopPlayback();
		try (AudioInputStream stream = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wav))) {
			final Clip clip = AudioSystem.getClip();
			clip.open(stream);
			currentClip = clip;
			clip.start();
			Thread watcher = new Thread(() -> {
				try {
					Thread.sleep(Math.max(100, clip.getMicrosecondLength() / 1000 + 100));
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				} finally {
					clip.close();
					if (currentClip == clip)
						currentClip = null;
				}
			});
			watcher.setDaemon(true);
			watcher.start();
		} catch (Exception e) {
			logger.warn("Could not play synthesized audio", e);
		}
	}

	/**
	 * Stops the sound currently started by {@link #playPhoneme(String, String)}.
	 */
	public static void stopPlayback() {
		Clip clip = currentClip;
		if (clip != null) {
			clip.stop();
			clip.close();
			currentClip = null;
		}
	}

	static {
		try {
			System.load(System.getProperty("user.dir") + "/.lib/libespeakservice.so");
		} catch (UnsatisfiedLinkError e) {
			logger.warn(e);
			System.exit(1);
		}
	}
	/**  
	 * 
	 * @author Andrejs Freiss 28.08.19                                                                                                                
                                                                                                                                               
 		This function has not yet implemented in project.                                                                                             
                                                                                                                                               
 		This function acquires PHONEME_LIST data form "C" espeak-ng project                                                                           
 		PHONEME_LIST is not publicly available, so if you want this use this function you need to                                                     
 		add this line:                                                                                                                                
                                                                                                                                               
				extern PHONEME_LIST *getPhonemeList();                                                                                                   
                                                                                                                                               
 		to synthesize.h in espeak-ng project                                                                                                          
 		and add these lines:                                                                                                                            
                                                                                                                                               	
				#pragma GCC visibility push(default)                                                                                                     
			PHONEME_LIST * getPhonemeList() {                                                                                                    
				return &phoneme_list;                                                                                                            
			}                                                                                                                                    
			#pragma GCC visibility pop                                                                                                               
                                                                                                                                               
 		to synthesize.c in espeak-ng project                                                                                                          
 		and recompile libespeakservice.so library                                                                                                     
 		you can do this with command "./updateJNIchanges.sh" in this project.                                                                         
		Note that both "espeak-ng" and "espeak-ng-jeditor" projects should be located in the same folder to compile library.                          
 		e.g ../workspace/espeak-ng	../workspace/eskeap-ng-jeditor                                                                                   
                                                                                                                                               
 		This function not just gives back PHONEME_DATA for each Phoneme in your text, but also voices it out.                                         
 		This conflicts with already existing function, so when you press "Speak" its speaks out twice.                                                
 		Possible solution is to somehow disable speech for this function, or replace existing one (found in EvenHandlers.java:298) with this one.     
 		Unfortunately due to Thread problems and time limits i was not able to do this.                                                               
 		Also i created 3 classes - PhonemeList.java, PhonemeList2.java and PhonemeTab.java,                                                           
 		which right now does nothing, but could be used to store this data                                                                            
	 */
	public static native int nativeGetPhonemeList(String textToTranslate, String language);

	
	/** Function returns string with Espeak-NG version */
	public static native String nativeGetEspeakNgVersion();

	/**
	 * Function loads SpectSeq from a given file to a passed SpectSeq object.
	 * Function returns 0 (ENS_OK) if was successful, otherwise it returns non 0
	 * integer value (espeak_ng_STATUS)
	 */
	public static native int nativeGetSpectSeq(SpectSeq spect, String fileName);

	/**
	 * Saves a SpectSeq object to an espeak-ng spectral (phoneme) file using the
	 * same binary format as espeakedit's {@code SpectSeq::Save()}. Files are
	 * written as format 2 (SPECTSQ2, including Klatt data).
	 *
	 * @param spect    spectral sequence to save
	 * @param fileName target file name
	 * @return 0 on success, non-zero (errno) on failure
	 */
	public static native int nativeSaveSpectSeq(SpectSeq spect, String fileName);

	/**
	 * Function returns array of phoneme strings which was got by calling
	 * EspeakNG espeak_TextToPhonemes with passed string as parameter. As
	 * EspeakNG espeak_TextToPhonemes function returns phonemes for the text up
	 * to end of a sentence, or comma, semicolon, colon, or similar punctuation,
	 * espeak_TextToPhonemes function is called on remained untranslated string
	 * in loop (if needed), till all given text has been translated. Every
	 * string in returned array represents one such call.
	 * 
	 * EspeakNG espeak_TextToPhonemes works only after initialization and
	 * language has been selected, so Language is not optional.
	 */

	public static native String[] nativeTextToPhonemes(String textToTranslate, String language);

	public static String textToPhonemes(String textToTranslate, String language) {
		StringBuilder result = new StringBuilder("");
		for (String line : nativeTextToPhonemes(textToTranslate, language))
			result.append(line + "\n");
		return result.toString();
	}

	/**
	 * Language defaults to "en"
	 */
	public static String[] nativeTextToPhonemes(String textToTranslate) {
		return nativeTextToPhonemes(textToTranslate, "en");
	}

}
