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
	

	public static synchronized native void nativeSpeak(String language, String text);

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

	/**
	 * Synthesizes phoneme mnemonics with explicit eSpeak parameter overrides,
	 * used by the prosody editor to play back edited pitch and length.
	 *
	 * @param phonemes phoneme mnemonics
	 * @param language voice/language used for the phoneme table lookup
	 * @param dataPath directory which contains {@code espeak-ng-data}, or null
	 * @param rate     speaking rate (wpm), or 0 to keep the current rate
	 * @param pitch    pitch parameter 0..99, or -1 to keep the current pitch
	 * @param range    pitch range parameter 0..99, or -1 to keep the current range
	 * @return WAV file bytes, or null if synthesis failed
	 */
	public static synchronized native byte[] nativeSynthesizePhonemeOptions(String phonemes,
			String language, String dataPath, int rate, int pitch, int range);

	/**
	 * Synthesizes ordinary text through the espeak-ng API and returns the
	 * result as an in-memory WAV file. No external espeak-ng process is
	 * started.
	 *
	 * @param text     text to speak
	 * @param language voice/language name, for example "en" or "ru"
	 * @param speed    speaking rate in words per minute, or 0 for the default
	 * @param dataPath directory which contains {@code espeak-ng-data}, or null
	 *                 to use espeak-ng's default data location
	 * @return WAV file bytes, or null if synthesis failed
	 */
	public static synchronized native byte[] nativeSynthesizeText(String text, String language, int speed, String dataPath);

	/**
	 * Synthesizes text through the espeak-ng API with an explicit punctuation
	 * list, so that the listed punctuation characters are announced instead of
	 * being treated as silence. This is the in-process equivalent of the
	 * {@code espeak-ng --punct=...} command line option.
	 *
	 * @param text        text to speak
	 * @param language    voice/language name, for example "en" or "ru"
	 * @param speed       speaking rate in words per minute, or 0 for the default
	 * @param punctuation punctuation characters which should be spoken, or null
	 *                    to disable punctuation announcement
	 * @param dataPath    directory which contains {@code espeak-ng-data}, or null
	 *                    to use espeak-ng's default data location
	 * @return WAV file bytes, or null if synthesis failed
	 */
	public static synchronized native byte[] nativeSynthesizeTextWithPunctuation(String text, String language,
			int speed, String punctuation, String dataPath);

	/** Output the translated phoneme symbols for the text. */
	public static final int PHONEMES_SHOW = 0x01;
	/** Output IPA phoneme names instead of eSpeak's ASCII names. */
	public static final int PHONEMES_IPA = 0x02;
	/** Output a trace showing the translation rules which were applied. */
	public static final int PHONEMES_TRACE = 0x08;

	/**
	 * Translates the text through the espeak-ng API and returns the requested
	 * phoneme representation. With {@link #PHONEMES_TRACE} the result also
	 * contains the translation rule trace; with {@link #PHONEMES_IPA} the
	 * phoneme names are returned in IPA.
	 *
	 * <p>This is the in-process equivalent of {@code espeak-ng -X} and
	 * {@code espeak-ng --ipa}.</p>
	 *
	 * @param text        text to translate
	 * @param language    voice/language name
	 * @param phonemeMode combination of {@link #PHONEMES_SHOW},
	 *                    {@link #PHONEMES_IPA} and {@link #PHONEMES_TRACE}
	 * @param dataPath    directory which contains {@code espeak-ng-data}, or null
	 *                    to use espeak-ng's default data location
	 * @return phoneme text, never null
	 */
	public static synchronized native String nativeGetPhonemeString(String text, String language, int phonemeMode,
			String dataPath);

	/**
	 * Synthesises the supplied spectral sequence directly from its frames and
	 * peaks and returns the result as an in-memory WAV file.
	 *
	 * <p>Unlike {@link #nativeSynthesizePhonemes} this does not look the
	 * phoneme up in the compiled espeak-ng data, so edits made in the spectral
	 * editor are audible. The synthesis follows espeakedit's
	 * {@code SpectSeq::MakeWave} / {@code SpectFrame::MakeWaveF}: keyframes are
	 * connected with straight peak interpolation and the sequence is faded out
	 * at the end.</p>
	 *
	 * @param spect    spectral sequence to synthesize
	 * @param language voice/language name (reserved for future voice matching)
	 * @param dataPath directory which contains {@code espeak-ng-data}, or null
	 * @return WAV file bytes, or null if synthesis failed
	 */
	public static synchronized native byte[] nativeSynthesizeSpectSeq(SpectSeq spect, String language, String dataPath);

	/**
	 * Returns the phoneme/prosody trace produced by espeak-ng for the given
	 * text. Each line contains the phoneme name, its duration and optionally
	 * pitch information separated by tabs, matching the output of
	 * {@code espeak-ng --pho}.
	 *
	 * @param text     text to translate
	 * @param language voice/language name
	 * @param dataPath directory which contains {@code espeak-ng-data}, or null
	 * @return trace text, never null
	 */
	public static synchronized native String nativeGetProsodyData(String text, String language, String dataPath);

	/**
	 * Returns a prosody trace built from the audio which espeak-ng generates
	 * for the given text. Unlike {@link #nativeGetProsodyData} this does not
	 * require an MBROLA voice: the phoneme alignment and the synthesized
	 * waveform are captured through the public espeak-ng output hooks.
	 *
	 * <p>Each line contains the phoneme name, its eSpeak type, its duration in
	 * milliseconds and a measured pitch contour encoded as
	 * {@code percent:pitchHz} pairs, all separated by tabs. The lines are in
	 * speaking order.</p>
	 *
	 * @param text     text to translate
	 * @param language voice/language name
	 * @param dataPath directory which contains {@code espeak-ng-data}, or null
	 * @return prosody trace, never null
	 */
	public static synchronized native String nativeGetProsodyTrace(String text, String language, String dataPath);

	/**
	 * Compiles a pronunciation dictionary directly through the espeak-ng API.
	 *
	 * @param sourceDir directory containing {@code <dictionaryName>_rules.txt}
	 * @param dictionaryName dictionary name, for example "en"
	 * @param flags bit 0 enables source line information for debugging
	 * @param language voice used while compiling
	 * @param dataPath directory which contains {@code espeak-ng-data}
	 * @return 0 on success, non-zero espeak-ng status code on failure
	 */
	public static synchronized native int nativeCompileDictionary(String sourceDir, String dictionaryName,
			int flags, String language, String dataPath);

	/**
	 * Compiles the phoneme data directly through the espeak-ng API.
	 *
	 * @param sourceDir directory containing the phsource files
	 * @param rate sample rate, usually 22050
	 * @param dataPath directory which contains {@code espeak-ng-data}
	 * @return 0 on success, non-zero espeak-ng status code on failure
	 */
	public static synchronized native int nativeCompilePhonemeData(String sourceDir, long rate, String dataPath);

	/**
	 * Compiles a MBROLA voice definition directly through the espeak-ng API.
	 *
	 * @param filePath path to the MBROLA voice definition file
	 * @param dataPath directory which contains {@code espeak-ng-data}
	 * @return 0 on success, non-zero espeak-ng status code on failure
	 */
	public static synchronized native int nativeCompileMbrolaVoice(String filePath, String dataPath);

	/**
	 * Compiles the intonation data directly through the espeak-ng API.
	 *
	 * @param dataPath directory which contains {@code espeak-ng-data}
	 * @return 0 on success, non-zero espeak-ng status code on failure
	 */
	public static synchronized native int nativeCompileIntonation(String dataPath);

	private static Clip currentClip;
	private static volatile Thread blockingPlaybackThread;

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
	 * Synthesizes and plays an edited spectral sequence. Any sound started by
	 * a previous call is stopped first.
	 */
	public static void playSpectSeq(SpectSeq spect, String language, String dataPath) {
		playWav(nativeSynthesizeSpectSeq(spect, language, dataPath));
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
		Thread playbackThread = blockingPlaybackThread;
		if (playbackThread != null && playbackThread != Thread.currentThread())
			playbackThread.interrupt();
	}

	/**
	 * Pauses the sound currently being played, keeping its position so that
	 * {@link #resumePlayback()} can continue it.
	 */
	public static void pausePlayback() {
		Clip clip = currentClip;
		if (clip != null)
			clip.stop();
	}

	/**
	 * Resumes a sound paused by {@link #pausePlayback()}.
	 */
	public static void resumePlayback() {
		Clip clip = currentClip;
		if (clip != null)
			clip.start();
	}

	/**
	 * Plays in-memory WAV data and waits until playback has finished. Pause,
	 * resume and stop still work while this method is waiting.
	 */
	public static void playWavBlocking(byte[] wav) {
		if (wav == null || wav.length <= 44) {
			logger.warn("No audio data was synthesized");
			return;
		}
		stopPlayback();
		blockingPlaybackThread = Thread.currentThread();
		try (AudioInputStream stream = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wav))) {
			final Clip clip = AudioSystem.getClip();
			clip.open(stream);
			currentClip = clip;
			clip.start();
			try {
				Thread.sleep(Math.max(100, clip.getMicrosecondLength() / 1000 + 100));
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			} finally {
				clip.close();
				if (currentClip == clip)
					currentClip = null;
			}
		} catch (Exception e) {
			logger.warn("Could not play synthesized audio", e);
		} finally {
			if (blockingPlaybackThread == Thread.currentThread())
				blockingPlaybackThread = null;
		}
	}

	/**
	 * Synthesizes and plays the given text using the espeak-ng API. The call
	 * blocks until playback has finished.
	 */
	public static void speakText(String text, String language, int speed, String dataPath) {
		playWavBlocking(nativeSynthesizeText(text, language, speed, dataPath));
	}

	/**
	 * Synthesizes and plays the given text with the supplied punctuation list.
	 * Punctuation characters in the list are spoken by name, matching the
	 * {@code espeak-ng --punct=...} behaviour. The call blocks until playback
	 * has finished.
	 */
	public static void speakText(String text, String language, int speed, String punctuation,
			String dataPath) {
		playWavBlocking(nativeSynthesizeTextWithPunctuation(text, language, speed, punctuation,
				dataPath));
	}

	/**
	 * Returns the prosody data of the given text, or an empty string when no
	 * data could be produced.
	 */
	public static String getProsodyData(String text, String language, String dataPath) {
		String data = nativeGetProsodyData(text, language, dataPath);
		return data == null ? "" : data;
	}

	/**
	 * Returns a phoneme-aligned, pitch-annotated prosody trace for the given
	 * text, or an empty string when no data could be produced.
	 */
	public static String getProsodyTrace(String text, String language, String dataPath) {
		try {
			String data = nativeGetProsodyTrace(text, language, dataPath);
			return data == null ? "" : data;
		} catch (UnsatisfiedLinkError e) {
			// Older espeak-ng libraries may not export the output hooks yet.
			logger.warn("Prosody trace is not available in this espeak-ng library", e);
			return "";
		}
	}

	/**
	 * Returns the translated phoneme text together with the rule trace, as
	 * produced by {@code espeak-ng -X}.
	 */
	public static String getShowRules(String text, String language, String dataPath) {
		return getPhonemeString(text, language, PHONEMES_TRACE, dataPath);
	}

	/**
	 * Returns the translated phoneme text in IPA, as produced by
	 * {@code espeak-ng --ipa}.
	 */
	public static String getShowIpa(String text, String language, String dataPath) {
		return getPhonemeString(text, language, PHONEMES_IPA, dataPath);
	}

	/**
	 * Returns the requested phoneme representation of the given text, or an
	 * empty string when no data could be produced.
	 */
	public static String getPhonemeString(String text, String language, int phonemeMode,
			String dataPath) {
		String data = nativeGetPhonemeString(text, language, phonemeMode, dataPath);
		return data == null ? "" : data;
	}

	public static boolean compileDictionary(String sourceDir, String dictionaryName, int flags,
			String language, String dataPath) {
		int status = nativeCompileDictionary(sourceDir, dictionaryName, flags, language, dataPath);
		if (status != 0)
			logger.warn("Could not compile dictionary '" + dictionaryName + "', status " + status);
		return status == 0;
	}

	public static boolean compilePhonemeData(String sourceDir, long rate, String dataPath) {
		int status = nativeCompilePhonemeData(sourceDir, rate, dataPath);
		if (status != 0)
			logger.warn("Could not compile phoneme data, status " + status);
		return status == 0;
	}

	public static boolean compileMbrolaVoice(String filePath, String dataPath) {
		int status = nativeCompileMbrolaVoice(filePath, dataPath);
		if (status != 0)
			logger.warn("Could not compile MBROLA voice '" + filePath + "', status " + status);
		return status == 0;
	}

	public static boolean compileIntonation(String dataPath) {
		int status = nativeCompileIntonation(dataPath);
		if (status != 0)
			logger.warn("Could not compile intonation data, status " + status);
		return status == 0;
	}

	private static final boolean NATIVE_LIBRARY_LOADED;

	/** Whether libespeakservice.so was loaded successfully. */
	public static boolean isNativeLibraryLoaded() {
		return NATIVE_LIBRARY_LOADED;
	}

	static {
		boolean loaded = false;
		String libraryPath = System.getProperty("user.dir")
				+ "/.lib/libespeakservice.so";
		try {
			System.load(libraryPath);
			loaded = true;
		} catch (UnsatisfiedLinkError | SecurityException e) {
			logger.error("Could not load native library " + libraryPath
					+ ". Native synthesis and file conversion will be unavailable; "
					+ "check that the library was built and is readable.", e);
		}
		NATIVE_LIBRARY_LOADED = loaded;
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
	public static synchronized native int nativeGetPhonemeList(String textToTranslate, String language);

	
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
	 * Saves a selection of frames, like the reference editor's
	 * {@code SpectSeq::Save(stream, selection)}. The caller supplies a
	 * SpectSeq that already holds only the selected frames; unlike
	 * {@link #nativeSaveSpectSeq}, the sequence {@code max_y} value is stored
	 * in the header so that the written selection keeps its vertical scale.
	 *
	 * @param spect    spectral sequence holding the selected frames
	 * @param fileName target file name
	 * @return 0 on success, non-zero (errno) on failure
	 */
	public static native int nativeSaveSpectSeqSelection(SpectSeq spect, String fileName);

	/**
	 * Returns the identifiers of the voices known to eSpeak NG for the given
	 * data location. This populates the Voice menu dynamically.
	 *
	 * @param dataPath directory containing {@code espeak-ng-data}
	 * @return voice identifiers in the order reported by eSpeak NG
	 */
	public static synchronized native String[] nativeListVoices(String dataPath);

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

	public static synchronized native String[] nativeTextToPhonemes(String textToTranslate, String language);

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
