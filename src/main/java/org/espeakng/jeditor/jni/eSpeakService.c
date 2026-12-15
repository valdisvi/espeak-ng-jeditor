#define _GNU_SOURCE

/*
 * eSpeakService.c
 *
 *  Created on: Feb 21, 2017
 *      Author: Marcis Majors
 */

#include <stdlib.h>
#include <stdio.h>
#include <string.h>
#include <stdint.h>
#include <math.h>
#include <errno.h>
#include <unistd.h>

#include <jni.h>

// using include path to espeak-ng

#include <config.h>

#include <src/include/espeak-ng/speak_lib.h>
#include <src/include/espeak-ng/espeak_ng.h>

#include <src/libespeak-ng/error.h>
#include <src/libespeak-ng/phoneme.h>
#include <src/libespeak-ng/event.h>
#include <src/libespeak-ng/speech.h>
#include <src/libespeak-ng/espeak_command.h>
#include <src/libespeak-ng/fifo.h>
#include <src/libespeak-ng/sintab.h>
#include <src/libespeak-ng/mbrowrap.h>
#include <src/libespeak-ng/klatt.h>

#include <src/libespeak-ng/synthesize.h>
#include <src/libespeak-ng/spect.h>

#include "org_espeakng_jeditor_jni_ESpeakService.h"
#include "spectseq_synth.h"

/* Provided by espeak-ng only after the visibility patch described above. */
extern PHONEME_LIST *getPhonemeList(void);

/* Initializes and returns the one shared espeak-ng engine. */
static int ensure_engine(const char *data_path);

// variables for nativeSpeak function
espeak_POSITION_TYPE position_type;
espeak_AUDIO_OUTPUT output;
char *path = NULL;
int buflength = 500, options = 0;
void* user_data;
unsigned int size, position = 0, end_position = 0, flags = espeakCHARS_AUTO,
		*unique_identifier;
/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeSpeak
 * Signature: (ILjava/lang/String;Ljava/lang/String;)V
 */

JNIEXPORT void JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeSpeak(
		JNIEnv * env, jclass class, jstring language, jstring text) {
	const char *nativeLanguage = (*env)->GetStringUTFChars(env, language, 0);
	const char *nativeText = (*env)->GetStringUTFChars(env, text, 0);
	printf ("nativeLanguage:%s nativeText:%s\n", nativeLanguage, nativeText);
	ensure_engine(path);
	espeak_VOICE voice;
	memset(&voice, 0, sizeof(espeak_VOICE)); // Zero out the voice first
	voice.languages = nativeLanguage;
	voice.name = nativeLanguage;
	voice.variant = 1;
	voice.gender = 1;
	espeak_SetVoiceByProperties(&voice);
	size = strlen(nativeText) + 1;
	printf("Saying  '%s'", nativeText);
	espeak_Synth(nativeText, size, position, position_type, end_position, flags,
			unique_identifier, user_data);
	espeak_Synchronize();
	printf("\n:Done\n");
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeGetPhonemeList
 * Signature: ()I
 *
 *@author Andrejs Freiss 28.08.19
 *
 * This function has not yet implemented in project.
 *
 * This function acquires PHONEME_LIST data form "C" espeak-ng project
 * PHONEME_LIST is not publicly available, so if you want this use this function you need to
 * add this line:

  		extern PHONEME_LIST *getPhonemeList();

 * to synthesize.h in espeak-ng project
 * and add this line:

  		#pragma GCC visibility push(default)
			PHONEME_LIST * getPhonemeList() {
				return &phoneme_list;
			}
		#pragma GCC visibility pop

 * to synthesize.c in espeak-ng project
 * and recompile libespeakservice.so library
 * you can do this with command "./updateJNIchanges.sh" in this project.
 * Note that both "espeak-ng" and "espeak-ng-jeditor" projects should be located in the same folder to compile library.
 * e.g ../workspace/espeak-ng	../workspace/eskeap-ng-jeditor
 *
 * This function not just gives back PHONEME_DATA for each Phoneme in your text, but also voices it out.
 * This conflicts with already existing function, so when you press "Speak" its speaks out twice.
 * Possible solution is to somehow disable speech for this function, or replace existing one (found in EvenHandlers.java:298) with this one.
 * Unfortunately due to Thread problems and time limits i was not able to do this.
 * Also i created 3 classes - PhonemeList.java, PhonemeList2.java and PhonemeTab.java,
 * which right now does nothing, but could be used to store this data
 */
JNIEXPORT jint JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeGetPhonemeList
  (JNIEnv *env, jclass obj, jstring jTextToTranslate, jstring language) {

	const char* cLanguage = (*env)->GetStringUTFChars(env, language, NULL);

	const char* cTextToTranslate =
			jTextToTranslate ?
					(*env)->GetStringUTFChars(env, jTextToTranslate, NULL) :
					NULL;


	ensure_engine(path);
	espeak_SetVoiceByName(cLanguage);
	size = strlen(cTextToTranslate) + 1;;
	espeak_Synth(cTextToTranslate, size, position, position_type, end_position,
					flags, unique_identifier, user_data);
	PHONEME_LIST *myphlist = getPhonemeList();
	espeak_Synchronize();

	// Loops through each Phoneme and gives back its data
	for (int j = 1; j < strlen(cTextToTranslate)+1; j++) {
		if (myphlist[j].amp == 0) { break; }
		//PHONEME_LIST2
			printf(" synthflags:%04x", myphlist[j].synthflags);
			printf(" phcode:%02x", myphlist[j].phcode);
			printf(" stresslevel:%02x", myphlist[j].stresslevel);
			printf(" sourceix:%04x", myphlist[j].sourceix);
			printf(" wordstress:%02x", myphlist[j].wordstress);
			printf(" tone_ph:%02x\n", myphlist[j].tone_ph);

		//PHONEME_TAB
			printf(" ph->mnemonic:%04x", myphlist[j].ph->mnemonic);
			printf(" ph->phflags:%04x", myphlist[j].ph->phflags);
			printf(" ph->program:%04x", myphlist[j].ph->program);
			printf(" ph->code:%02x", myphlist[j].ph->code);
			printf(" ph->type:%02x", myphlist[j].ph->type);
			printf(" ph->start_type:%02x", myphlist[j].ph->start_type);
			printf(" ph->end_type:%02x", myphlist[j].ph->end_type);
			printf(" ph->std_length:%02x", myphlist[j].ph->std_length);
			printf(" ph->length_mod:%02x\n", myphlist[j].ph->length_mod);

		//PHONEME_LIST
			printf(" length:%04x", myphlist[j].length);
			printf(" env:%02x", myphlist[j].env);
			printf(" type:%02x", myphlist[j].type);
			printf(" prepause:%02x", myphlist[j].prepause);
			printf(" amp:%02x", myphlist[j].amp);
			printf(" newword:%02x", myphlist[j].newword);
			printf(" pitch1:%02x", myphlist[j].pitch1);
			printf(" pitch2:%02x", myphlist[j].pitch2);
			printf(" std_length:%02x", myphlist[j].std_length);
			printf(" phontab_addr:%04x", myphlist[j].phontab_addr);
			printf(" sound_param:%04x\n", myphlist[j].sound_param);
	}
	return 0;
};

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeGetEspeakNgVersion
 * Signature: ()Ljava/lang/String;
 */
JNIEXPORT jstring JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeGetEspeakNgVersion(
		JNIEnv * env, jclass clazz) {
	/* if function is static then jobject points to class rather than object */

	const char* versionInfo = espeak_Info(NULL);
	jstring newString = (*env)->NewStringUTF(env, versionInfo);

	return newString;
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeGetSpectSeq
 * Signature: (Lorg/espeakng/jeditor/jni/SpectSeq;Ljava/lang/String;)I
 */
JNIEXPORT jint JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeGetSpectSeq(
		JNIEnv * env, jclass clazz, jobject jSpect, jstring jFileName) {

	SpectSeq *spect = SpectSeqCreate();

	if (spect == NULL)
		return ENOMEM;

	espeak_ng_STATUS status;

// create native C string ( char * ) from jstring
	const char *nativeString = (*env)->GetStringUTFChars(env, jFileName, 0);

	if (nativeString == NULL) {
		SpectSeqDestroy(spect);
		return ENOMEM;
	}

	status = LoadSpectSeq(spect, nativeString); // LoadSpecSeq is eSpeak function, that IS NOT in original eSpeak API

	if (status != ENS_OK) {
//release string after using it
		(*env)->ReleaseStringUTFChars(env, jFileName, nativeString);
		SpectSeqDestroy(spect);
		return status;
	}

	/* LoadSpectSeq() in espeak-ng does not NUL-terminate spect->name, so use
	 * the file name instead (this is also what espeakedit displays). Strip the
	 * extension, matching wxFileName::GetName(). */
	const char *baseName = strrchr(nativeString, '/');
	baseName = (baseName != NULL) ? baseName + 1 : nativeString;
	size_t nameLen = strlen(baseName);
	const char *dot = strrchr(baseName, '.');
	if ((dot != NULL) && (dot != baseName))
		nameLen = (size_t) (dot - baseName);
	char *leafName = malloc(nameLen + 1);
	if (leafName == NULL) {
		(*env)->ReleaseStringUTFChars(env, jFileName, nativeString);
		SpectSeqDestroy(spect);
		return ENOMEM;
	}
	memcpy(leafName, baseName, nameLen);
	leafName[nameLen] = '\0';
	jstring jName = (*env)->NewStringUTF(env, leafName);
	free(leafName);

//release string after using it
	(*env)->ReleaseStringUTFChars(env, jFileName, nativeString);

	jclass jSpectClass = (*env)->GetObjectClass(env, jSpect); // get pointer to object class

//set int numframes; These two JNI lines is like "jSpect.numframes = spect.numframes" in Java
	jfieldID fieldID = (*env)->GetFieldID(env, jSpectClass, "numframes", "I"); // find field's "numframes" ID; "I" stands for int
	(*env)->SetIntField(env, jSpect, fieldID, spect->numframes); // calling appropriate JNI Set<type>Field style function

//set short amplitude;
	fieldID = (*env)->GetFieldID(env, jSpectClass, "amplitude", "S"); // S for short
	(*env)->SetShortField(env, jSpect, fieldID, spect->amplitude); //

//set int spare;
	fieldID = (*env)->GetFieldID(env, jSpectClass, "spare", "I"); // I for int
	(*env)->SetIntField(env, jSpect, fieldID, spect->spare);

// set String name;
	fieldID = (*env)->GetFieldID(env, jSpectClass, "name",
			"Ljava/lang/String;"); // Ljava/lang/String; for String
	(*env)->SetObjectField(env, jSpect, fieldID, jName);

// set SpectFrame[] frames;
// as this is array of quite complex objects, creating them is not so straightforward

// get pointer to SpectFrame class
	jclass jSpectFrameClass = (*env)->FindClass(env,
			"org/espeakng/jeditor/jni/SpectFrame");

// create array to store frames (afterwards it will be attached to jSpect object field "frames")
	jobjectArray jFrames = (*env)->NewObjectArray(env, spect->numframes,
			jSpectFrameClass, NULL);

	for (int i = 0; i < spect->numframes; i++) {

		// "<init>" is used to tell it is constructor
		// ()V is signature for empty constructor
		// find constructor
		jmethodID constrSpectFrame = (*env)->GetMethodID(env, jSpectFrameClass,
				"<init>", "()V");
		// use constructor
		jobject jSpectFrame = (*env)->NewObjectA(env, jSpectFrameClass,
				constrSpectFrame, NULL);

		SpectFrame *sframe = spect->frames[i];

		//set int keyframe;
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "keyframe", "I"); // I for int
		(*env)->SetIntField(env, jSpectFrame, fieldID, sframe->keyframe);

		//set short amp_adjust;
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "amp_adjust", "S"); // S for short
		(*env)->SetShortField(env, jSpectFrame, fieldID, sframe->amp_adjust);

		//set float length_adjust;
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "length_adjust",
				"F"); // F for float
		(*env)->SetFloatField(env, jSpectFrame, fieldID, sframe->length_adjust);

		//set double rms;
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "rms", "D"); // D for double
		(*env)->SetDoubleField(env, jSpectFrame, fieldID, sframe->rms);

		//set float time;
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "time", "F"); // F for float
		(*env)->SetFloatField(env, jSpectFrame, fieldID, sframe->time);

		//set float pitch;
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "pitch", "F"); // F for float
		(*env)->SetFloatField(env, jSpectFrame, fieldID, sframe->pitch);

		//set float length;
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "length", "F"); // F for float
		(*env)->SetFloatField(env, jSpectFrame, fieldID, sframe->length);

		//set float dx;
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "dx", "F"); // F for float
		(*env)->SetFloatField(env, jSpectFrame, fieldID, sframe->dx);

		//set int nx;
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "nx", "I"); // I for int
		(*env)->SetIntField(env, jSpectFrame, fieldID, sframe->nx);

		//set short markers;
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "markers", "S"); // S for short
		(*env)->SetShortField(env, jSpectFrame, fieldID, sframe->markers);

		//public int max_y;
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "max_y", "I"); // I for int
		(*env)->SetIntField(env, jSpectFrame, fieldID, sframe->max_y);

		//set int[] spect;
		jintArray frameSpect = (*env)->NewIntArray(env, sframe->nx); // create new java array
		jint *arrayElems = (*env)->GetIntArrayElements(env, frameSpect, 0); // obtain a pointer to the elements of the array

		for (int j = 0; j < sframe->nx; j++) {
			arrayElems[j] = sframe->spect[j];
		}

		(*env)->ReleaseIntArrayElements(env, frameSpect, arrayElems, 0); // finished using the array, free memory

		// add created spect array  to frame
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "spect", "[I");
		(*env)->SetObjectField(env, jSpectFrame, fieldID, frameSpect);

		//public short[] klaat_param;

		jshortArray klaatArray = (*env)->NewShortArray(env, N_KLATTP2);
		jshort *klaatArrayElems = (*env)->GetShortArrayElements(env, klaatArray,
				0);
		for (int j = 0; j < N_KLATTP2; j++) {
			klaatArrayElems[j] = sframe->klatt_param[j];
		}

		(*env)->ReleaseShortArrayElements(env, klaatArray, klaatArrayElems, 0); // finished using the array, free memory

		// add created klaat_param array  to frame
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "klaat_param",
				"[S");
		(*env)->SetObjectField(env, jSpectFrame, fieldID, klaatArray);

		//set Formant_t[] formants;

		jclass jFormant_tClass = (*env)->FindClass(env,
				"org/espeakng/jeditor/jni/Formant_t");
		jmethodID constrFormant = (*env)->GetMethodID(env, jFormant_tClass,
				"<init>", "(SS)V");
		jobject jFormant;

		jobjectArray jFormantArray = (*env)->NewObjectArray(env, N_PEAKS,
				jFormant_tClass, NULL);

		for (int j = 0; j < N_PEAKS; j++) {

			// use constructor
			jFormant = (*env)->NewObject(env, jFormant_tClass, constrFormant,
					sframe->formants[j].freq, sframe->formants[j].bandw);

			(*env)->SetObjectArrayElement(env, jFormantArray, j, jFormant);
		}
		// set formants
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "formants",
				"[Lorg/espeakng/jeditor/jni/Formant_t;"); // Ljava/lang/String; for String
		(*env)->SetObjectField(env, jSpectFrame, fieldID, jFormantArray);

		//public Peak_t[] peaks;

		jclass jPeak_tClass = (*env)->FindClass(env,
				"org/espeakng/jeditor/jni/Peak_t");
		jmethodID constrPeak = (*env)->GetMethodID(env, jPeak_tClass, "<init>",
				"(SSSSSSS)V");
		jobject jPeak;

		jobjectArray jPeakArray = (*env)->NewObjectArray(env, N_PEAKS,
				jPeak_tClass, NULL);

		for (int j = 0; j < N_PEAKS; j++) {

			// use constructor (order of parameters is critical here)
			jPeak = (*env)->NewObject(env, jPeak_tClass, constrPeak,
					sframe->peaks[j].pkfreq, sframe->peaks[j].pkheight,
					sframe->peaks[j].pkwidth, sframe->peaks[j].pkright,
					sframe->peaks[j].klt_bw, sframe->peaks[j].klt_ap,
					sframe->peaks[j].klt_bp);

			(*env)->SetObjectArrayElement(env, jPeakArray, j, jPeak);
		}
		// set formants
		fieldID = (*env)->GetFieldID(env, jSpectFrameClass, "peaks",
				"[Lorg/espeakng/jeditor/jni/Peak_t;"); // Ljava/lang/String; for String
		(*env)->SetObjectField(env, jSpectFrame, fieldID, jPeakArray);

		(*env)->SetObjectArrayElement(env, jFrames, i, jSpectFrame);

	}
// set frames
	fieldID = (*env)->GetFieldID(env, jSpectClass, "frames",
			"[Lorg/espeakng/jeditor/jni/SpectFrame;"); // Ljava/lang/String; for String
	(*env)->SetObjectField(env, jSpect, fieldID, jFrames);

// set PitchEnvelope pitchenv;
	jclass jPitchEnvelopeClass = (*env)->FindClass(env,
			"org/espeakng/jeditor/jni/PitchEnvelope");
	jmethodID constrPitchEnvelope = (*env)->GetMethodID(env,
			jPitchEnvelopeClass, "<init>", "()V");
	jobject jPitch;
	jPitch = (*env)->NewObject(env, jPitchEnvelopeClass, constrPitchEnvelope);

//set int pitch1 for PitchEnvelope
	fieldID = (*env)->GetFieldID(env, jPitchEnvelopeClass, "pitch1", "I"); // I for int
	(*env)->SetIntField(env, jPitch, fieldID, spect->pitchenv.pitch1);
//set int pitch2 for PitchEnvelope
	fieldID = (*env)->GetFieldID(env, jPitchEnvelopeClass, "pitch2", "I"); // I for int
	(*env)->SetIntField(env, jPitch, fieldID, spect->pitchenv.pitch2);

	jshortArray envArray = (*env)->NewShortArray(env, 128); // create new java array
	jshort *envElems = (*env)->GetShortArrayElements(env, envArray, 0);
	for (int i = 0; i < 128; i++) {
		envElems[i] = spect->pitchenv.env[i];
	}

//set created array as PitchEnvelope field
	fieldID = (*env)->GetFieldID(env, jPitchEnvelopeClass, "env", "[S");
	(*env)->SetObjectField(env, jPitch, fieldID, envArray);

	(*env)->ReleaseShortArrayElements(env, envArray, envElems, 0); //finished using array, free memory

//set jPitch as SpectSeq field
	fieldID = (*env)->GetFieldID(env, jSpectClass, "pitchenv",
			"Lorg/espeakng/jeditor/jni/PitchEnvelope;");
	(*env)->SetObjectField(env, jSpect, fieldID, jPitch);

//set int pitch1;
	fieldID = (*env)->GetFieldID(env, jSpectClass, "pitch1", "I"); // I for int
	(*env)->SetIntField(env, jSpect, fieldID, spect->pitch1);
//set int pitch2;
	fieldID = (*env)->GetFieldID(env, jSpectClass, "pitch2", "I"); // I for int
	(*env)->SetIntField(env, jSpect, fieldID, spect->pitch2);
//set int duration;
	fieldID = (*env)->GetFieldID(env, jSpectClass, "duration", "I"); // I for int
	(*env)->SetIntField(env, jSpect, fieldID, spect->duration);
//set int grid;
	fieldID = (*env)->GetFieldID(env, jSpectClass, "grid", "I"); // I for int
	(*env)->SetIntField(env, jSpect, fieldID, spect->grid);
//set int bass_reduction;
	fieldID = (*env)->GetFieldID(env, jSpectClass, "bass_reduction", "I"); // I for int
	(*env)->SetIntField(env, jSpect, fieldID, spect->bass_reduction);
//set int max_x;
	fieldID = (*env)->GetFieldID(env, jSpectClass, "max_x", "I"); // I for int
	(*env)->SetIntField(env, jSpect, fieldID, spect->max_x);
//set short max_y;
	fieldID = (*env)->GetFieldID(env, jSpectClass, "max_y", "S"); // S for short
	(*env)->SetShortField(env, jSpect, fieldID, spect->max_y);
//set int file_format;
	fieldID = (*env)->GetFieldID(env, jSpectClass, "file_format", "I"); // I for int
	(*env)->SetIntField(env, jSpect, fieldID, spect->file_format);
// if everything was ok return 0
	SpectSeqDestroy(spect);
	return ENS_OK;

}
;

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeTextToPhonemes
 * Signature: (Ljava/lang/String;Ljava/lang/String;)[Ljava/lang/String;
 */
JNIEXPORT jobjectArray JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeTextToPhonemes(
		JNIEnv * env, jclass clazz, jstring jTextToTranslate, jstring language) {

	if (ensure_engine(NULL) <= 0)
		return NULL;

	const char* cLanguage = (*env)->GetStringUTFChars(env, language, NULL);

	espeak_SetVoiceByName(cLanguage);

	(*env)->ReleaseStringUTFChars(env, language, cLanguage);

// get c string from jstring ( this c string is created by JVM )
	const char* cTextToTranslate =
			jTextToTranslate ?
					(*env)->GetStringUTFChars(env, jTextToTranslate, NULL) :
					NULL;

// copy this c string because otherwise espeak_TextToPhonemes will change where it points and JVM won't like that
	char * copyOfTextToTranslate = malloc(strlen(cTextToTranslate) + 1); // +1 because of '\0' at the end

	strcpy(copyOfTextToTranslate, cTextToTranslate); // JVM don't have to worry about copyOfTextToTranslate

// FIXME translate text to get array size and then translate it again to get phonemes is bad
// but i am quite tired now and it should work. So, do something smarter - e.g. use arrayList or
// cache translated phonemes

	const void **textptr = (void*) &copyOfTextToTranslate;

	int i = 0;

	while (*textptr != NULL) {

		espeak_TextToPhonemes(textptr, espeakCHARS_AUTO, 0);

		i++;
	}

// FIXME i hope espeak_TextToPhonemes takes care of memory for "reduced" part, find out reality

// copy second time, because it was already spent to get array size (i)
	copyOfTextToTranslate = malloc(strlen(cTextToTranslate) + 1); // +1 because of '\0' at the end

	strcpy(copyOfTextToTranslate, cTextToTranslate);

	textptr = (void*) &copyOfTextToTranslate;

// no can release cTextToTranslate so JVM garbage collector can collect it
	if (cTextToTranslate)
		(*env)->ReleaseStringUTFChars(env, jTextToTranslate, cTextToTranslate);

	const char* phonemes;

	jstring phonemesString;

// create java string array to store translated phonemes
	jobjectArray phonemesArray = (*env)->NewObjectArray(env, i,
			(*env)->FindClass(env, "java/lang/String"), 0);

	for (int j = 0; j < i; j++) {

		phonemes = espeak_TextToPhonemes(textptr, espeakCHARS_AUTO, 0);

		phonemesString = (*env)->NewStringUTF(env, phonemes);

		(*env)->SetObjectArrayElement(env, phonemesArray, j, phonemesString);

	}

	return phonemesArray;

}


/*
 * In-memory WAV buffer used by the phoneme synthesis callback.
 */
typedef struct {
	unsigned char *data;
	size_t length;
	size_t capacity;
} wav_buffer;

/* espeak's synthesizer callback has no user-data parameter, so the currently
 * active buffer is kept here. Calls into nativeSynthesizePhonemes are
 * serialized from Java (synchronized native method). */
static wav_buffer *active_wav_buffer = NULL;

/*
 * eSpeak NG keeps a global engine together with worker threads.  Repeatedly
 * initializing and terminating that engine from inside a JVM is fragile (in
 * particular after compiling a dictionary), so the native layer initializes
 * it once and reuses it for all later calls.  The Java entry points are
 * synchronized, which serializes access to this global state.
 */
static int engine_sample_rate = 0;

static int ensure_engine(const char *data_path)
{
	const char *path = NULL;

	if (engine_sample_rate > 0)
		return engine_sample_rate;

	if ((data_path != NULL) && (data_path[0] != '\0'))
		path = data_path;

	espeak_ng_InitializePath(path);
	engine_sample_rate = espeak_Initialize(AUDIO_OUTPUT_RETRIEVAL, 0, path,
			espeakINITIALIZE_DONT_EXIT);
	return engine_sample_rate;
}

static int wav_buffer_append(wav_buffer *buffer, const void *data, size_t length)
{
	if (buffer->length + length > buffer->capacity) {
		size_t capacity = buffer->capacity ? buffer->capacity : 8192;
		unsigned char *new_data;
		while (capacity < buffer->length + length)
			capacity *= 2;
		new_data = realloc(buffer->data, capacity);
		if (new_data == NULL)
			return -1;
		buffer->data = new_data;
		buffer->capacity = capacity;
	}
	memcpy(buffer->data + buffer->length, data, length);
	buffer->length += length;
	return 0;
}

static int synthesize_callback(short *wav, int numsamples, espeak_EVENT *events)
{
	int i;
	(void) events;

	if ((wav == NULL) || (numsamples <= 0) || (active_wav_buffer == NULL))
		return 0;

	/* Store samples explicitly as little-endian 16-bit PCM. */
	for (i = 0; i < numsamples; i++) {
		unsigned short sample = (unsigned short) wav[i];
		unsigned char bytes[2];
		bytes[0] = (unsigned char) (sample & 0xff);
		bytes[1] = (unsigned char) (sample >> 8);
		wav_buffer_append(active_wav_buffer, bytes, sizeof(bytes));
	}
	return 0; // continue synthesis
}

static void put_u32le(unsigned char *p, uint32_t value)
{
	p[0] = (unsigned char) (value & 0xff);
	p[1] = (unsigned char) ((value >> 8) & 0xff);
	p[2] = (unsigned char) ((value >> 16) & 0xff);
	p[3] = (unsigned char) ((value >> 24) & 0xff);
}

static void put_u16le(unsigned char *p, uint16_t value)
{
	p[0] = (unsigned char) (value & 0xff);
	p[1] = (unsigned char) ((value >> 8) & 0xff);
}

/*
 * Wraps raw 16-bit mono PCM samples into a standard 44-byte RIFF/WAVE header.
 * Returns a malloc'ed buffer, or NULL on allocation failure.
 */
static unsigned char *make_wav_file(const wav_buffer *samples, int sample_rate,
		size_t *wav_length)
{
	size_t data_length = samples->length;
	size_t total = 44 + data_length;
	unsigned char *wav = malloc(total);
	if (wav == NULL)
		return NULL;

	memcpy(wav, "RIFF", 4);
	put_u32le(wav + 4, (uint32_t) (36 + data_length));
	memcpy(wav + 8, "WAVE", 4);
	memcpy(wav + 12, "fmt ", 4);
	put_u32le(wav + 16, 16);                    // fmt chunk size
	put_u16le(wav + 20, 1);                     // PCM
	put_u16le(wav + 22, 1);                     // mono
	put_u32le(wav + 24, (uint32_t) sample_rate);
	put_u32le(wav + 28, (uint32_t) (sample_rate * 2)); // byte rate
	put_u16le(wav + 32, 2);                     // block align
	put_u16le(wav + 34, 16);                    // bits per sample
	memcpy(wav + 36, "data", 4);
	put_u32le(wav + 40, (uint32_t) data_length);
	if (data_length > 0)
		memcpy(wav + 44, samples->data, data_length);

	*wav_length = total;
	return wav;
}

/*
 * Wraps raw 16-bit mono PCM samples (native short values) into a standard
 * 44-byte RIFF/WAVE header.
 */
static unsigned char *make_wav_file_pcm(const short *samples, size_t count,
		int sample_rate, size_t *wav_length)
{
	size_t data_length = count * 2;
	size_t total = 44 + data_length;
	size_t i;
	unsigned char *wav = malloc(total);

	if (wav == NULL)
		return NULL;

	memcpy(wav, "RIFF", 4);
	put_u32le(wav + 4, (uint32_t) (36 + data_length));
	memcpy(wav + 8, "WAVE", 4);
	memcpy(wav + 12, "fmt ", 4);
	put_u32le(wav + 16, 16);
	put_u16le(wav + 20, 1);
	put_u16le(wav + 22, 1);
	put_u32le(wav + 24, (uint32_t) sample_rate);
	put_u32le(wav + 28, (uint32_t) (sample_rate * 2));
	put_u16le(wav + 32, 2);
	put_u16le(wav + 34, 16);
	memcpy(wav + 36, "data", 4);
	put_u32le(wav + 40, (uint32_t) data_length);

	for (i = 0; i < count; i++) {
		unsigned short sample = (unsigned short) samples[i];
		wav[44 + 2 * i] = (unsigned char) (sample & 0xff);
		wav[45 + 2 * i] = (unsigned char) (sample >> 8);
	}

	*wav_length = total;
	return wav;
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeSynthesizePhonemes
 * Signature: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)[B
 *
 * Synthesizes the supplied eSpeak phoneme mnemonics using the public
 * espeak-ng API (espeakPHONEMES) and returns a complete in-memory WAV file.
 * No external processes are started.
 */
static jbyteArray synthesize_phonemes_impl(JNIEnv *env, jstring jPhonemes,
		jstring jLanguage, jstring jDataPath, int rate, int pitch, int range)
{
	const char *phonemes = NULL;
	const char *language = NULL;
	const char *data_path = NULL;
	char *text = NULL;
	wav_buffer samples;
	unsigned char *wav = NULL;
	size_t wav_length = 0;
	int sample_rate;
	jbyteArray result = NULL;
	int saved_rate = -1;
	int saved_pitch = -1;
	int saved_range = -1;

	if (jPhonemes == NULL)
		return NULL;

	memset(&samples, 0, sizeof(samples));

	phonemes = (*env)->GetStringUTFChars(env, jPhonemes, NULL);
	if (phonemes == NULL)
		return NULL;

	if (jLanguage != NULL)
		language = (*env)->GetStringUTFChars(env, jLanguage, NULL);

	if (jDataPath != NULL)
		data_path = (*env)->GetStringUTFChars(env, jDataPath, NULL);

	/* Accept both "a" and "[[a]]" as input. */
	if ((phonemes[0] == '[') && (phonemes[1] == '[') && (phonemes[2] != '\0')) {
		text = strdup(phonemes);
	} else {
		size_t text_length = strlen(phonemes) + 5; // "[[" + phonemes + "]]" + '\0'
		text = malloc(text_length);
		if (text != NULL)
			snprintf(text, text_length, "[[%s]]", phonemes);
	}

	if (text == NULL)
		goto cleanup;

	sample_rate = ensure_engine(data_path);
	if (sample_rate <= 0)
		goto cleanup;

	espeak_SetSynthCallback(synthesize_callback);
	if ((language != NULL) && (language[0] != '\0'))
		espeak_SetVoiceByName(language);

	if (rate > 0) {
		saved_rate = espeak_GetParameter(espeakRATE, 1);
		espeak_SetParameter(espeakRATE, rate, 0);
	}
	if (pitch >= 0) {
		saved_pitch = espeak_GetParameter(espeakPITCH, 1);
		espeak_SetParameter(espeakPITCH, pitch, 0);
	}
	if (range >= 0) {
		saved_range = espeak_GetParameter(espeakRANGE, 1);
		espeak_SetParameter(espeakRANGE, range, 0);
	}

	active_wav_buffer = &samples;
	if (espeak_Synth(text, strlen(text) + 1, 0, POS_CHARACTER, 0,
			espeakPHONEMES | espeakCHARS_UTF8, NULL, NULL) == EE_OK)
		espeak_Synchronize();
	active_wav_buffer = NULL;

	if (saved_rate >= 0)
		espeak_SetParameter(espeakRATE, saved_rate, 0);
	if (saved_pitch >= 0)
		espeak_SetParameter(espeakPITCH, saved_pitch, 0);
	if (saved_range >= 0)
		espeak_SetParameter(espeakRANGE, saved_range, 0);

	if (samples.length > 0) {
		wav = make_wav_file(&samples, sample_rate, &wav_length);
		if (wav != NULL) {
			result = (*env)->NewByteArray(env, (jsize) wav_length);
			if (result != NULL)
				(*env)->SetByteArrayRegion(env, result, 0, (jsize) wav_length,
						(const jbyte *) wav);
		}
	}

cleanup:
	active_wav_buffer = NULL;
	free(wav);
	free(samples.data);
	free(text);
	if (data_path != NULL)
		(*env)->ReleaseStringUTFChars(env, jDataPath, data_path);
	if (language != NULL)
		(*env)->ReleaseStringUTFChars(env, jLanguage, language);
	(*env)->ReleaseStringUTFChars(env, jPhonemes, phonemes);
	return result;
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeSynthesizePhonemes
 * Signature: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)[B
 */
JNIEXPORT jbyteArray JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeSynthesizePhonemes(
		JNIEnv *env, jclass clazz, jstring jPhonemes, jstring jLanguage,
		jstring jDataPath)
{
	(void) clazz;
	return synthesize_phonemes_impl(env, jPhonemes, jLanguage, jDataPath, 0, -1, -1);
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeSynthesizePhonemeOptions
 * Signature: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;III)[B
 */
JNIEXPORT jbyteArray JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeSynthesizePhonemeOptions(
		JNIEnv *env, jclass clazz, jstring jPhonemes, jstring jLanguage,
		jstring jDataPath, jint rate, jint pitch, jint range)
{
	(void) clazz;
	return synthesize_phonemes_impl(env, jPhonemes, jLanguage, jDataPath,
			(int) rate, (int) pitch, (int) range);
}

/*
 * ---------------------------------------------------------------------------
 * Saving spectral (phoneme) files.
 *
 * The on-disk format is the one written by espeakedit's SpectSeq::Save() and
 * SpectFrame::Save(). Note that the four per-frame floating point values are
 * stored as 10-byte big-endian 80-bit x87 extended precision numbers, which is
 * why writing plain 8-byte doubles cannot produce a valid file.
 * ---------------------------------------------------------------------------
 */

typedef struct {
	jfieldID numframes;
	jfieldID amplitude;
	jfieldID name;
	jfieldID frames;
	jfieldID duration;
	jfieldID pitchenv;
	jfieldID max_y;
} spect_fields_t;

typedef struct {
	jfieldID keyframe;
	jfieldID amp_adjust;
	jfieldID length_adjust;
	jfieldID time;
	jfieldID pitch;
	jfieldID length;
	jfieldID dx;
	jfieldID nx;
	jfieldID markers;
	jfieldID spect;
	jfieldID klaat_param;
	jfieldID formants;
	jfieldID peaks;
} frame_fields_t;

typedef struct {
	jfieldID freq;
	jfieldID bandw;
} formant_fields_t;

typedef struct {
	jfieldID pkfreq;
	jfieldID pkheight;
	jfieldID pkwidth;
	jfieldID pkright;
	jfieldID klt_bw;
	jfieldID klt_ap;
	jfieldID klt_bp;
} peak_fields_t;

static void save_write_u16le(FILE *stream, unsigned int value)
{
	unsigned char bytes[2];
	bytes[0] = (unsigned char) (value & 0xff);
	bytes[1] = (unsigned char) ((value >> 8) & 0xff);
	fwrite(bytes, 1, sizeof(bytes), stream);
}

static void save_write_u32le(FILE *stream, uint32_t value)
{
	unsigned char bytes[4];
	bytes[0] = (unsigned char) (value & 0xff);
	bytes[1] = (unsigned char) ((value >> 8) & 0xff);
	bytes[2] = (unsigned char) ((value >> 16) & 0xff);
	bytes[3] = (unsigned char) ((value >> 24) & 0xff);
	fwrite(bytes, 1, sizeof(bytes), stream);
}

/*
 * Writes an IEEE 754 double as a 10-byte big-endian 80-bit extended precision
 * number. This is the inverse of espeak-ng's ieee_extended_to_double().
 */
static void save_write_ieee80_be(FILE *stream, double value)
{
	unsigned char bytes[10];
	uint64_t bits;
	int sign;
	int exponent;
	uint64_t fraction;
	int extended_exponent;
	uint64_t mantissa;
	int i;

	memcpy(&bits, &value, sizeof(bits));
	sign = (int) ((bits >> 63) & 1);
	exponent = (int) ((bits >> 52) & 0x7ff);
	fraction = bits & 0xfffffffffffffULL;

	if (exponent == 0) {
		if (fraction == 0) {
			memset(bytes, 0, sizeof(bytes));
			if (sign)
				bytes[0] = 0x80;
			fwrite(bytes, 1, sizeof(bytes), stream);
			return;
		}
		/* Double subnormal: normalize the significand. */
		extended_exponent = 1 - 1023;
		while ((fraction & (1ULL << 52)) == 0) {
			fraction <<= 1;
			extended_exponent--;
		}
		mantissa = fraction << 11;
		extended_exponent += 16383;
	} else if (exponent == 0x7ff) {
		mantissa = (fraction == 0) ? 0x8000000000000000ULL
				: 0xc000000000000000ULL;
		extended_exponent = 0x7fff;
	} else {
		mantissa = (fraction | (1ULL << 52)) << 11;
		extended_exponent = exponent - 1023 + 16383;
	}

	bytes[0] = (unsigned char) ((sign << 7) | ((extended_exponent >> 8) & 0x7f));
	bytes[1] = (unsigned char) (extended_exponent & 0xff);
	for (i = 0; i < 8; i++)
		bytes[2 + i] = (unsigned char) ((mantissa >> (56 - 8 * i)) & 0xff);

	fwrite(bytes, 1, sizeof(bytes), stream);
}

static int load_spect_fields(JNIEnv *env, jclass clazz, spect_fields_t *fields)
{
	fields->numframes = (*env)->GetFieldID(env, clazz, "numframes", "I");
	fields->amplitude = (*env)->GetFieldID(env, clazz, "amplitude", "S");
	fields->name = (*env)->GetFieldID(env, clazz, "name", "Ljava/lang/String;");
	fields->frames = (*env)->GetFieldID(env, clazz, "frames",
			"[Lorg/espeakng/jeditor/jni/SpectFrame;");
	fields->duration = (*env)->GetFieldID(env, clazz, "duration", "I");
	fields->pitchenv = (*env)->GetFieldID(env, clazz, "pitchenv",
			"Lorg/espeakng/jeditor/jni/PitchEnvelope;");
	fields->max_y = (*env)->GetFieldID(env, clazz, "max_y", "S");
	return (fields->numframes && fields->amplitude && fields->name
			&& fields->frames) ? 0 : -1;
}

static int load_frame_fields(JNIEnv *env, jclass clazz, frame_fields_t *fields)
{
	fields->keyframe = (*env)->GetFieldID(env, clazz, "keyframe", "I");
	fields->amp_adjust = (*env)->GetFieldID(env, clazz, "amp_adjust", "S");
	fields->length_adjust = (*env)->GetFieldID(env, clazz, "length_adjust",
			"F");
	fields->time = (*env)->GetFieldID(env, clazz, "time", "F");
	fields->pitch = (*env)->GetFieldID(env, clazz, "pitch", "F");
	fields->length = (*env)->GetFieldID(env, clazz, "length", "F");
	fields->dx = (*env)->GetFieldID(env, clazz, "dx", "F");
	fields->nx = (*env)->GetFieldID(env, clazz, "nx", "I");
	fields->markers = (*env)->GetFieldID(env, clazz, "markers", "S");
	fields->spect = (*env)->GetFieldID(env, clazz, "spect", "[I");
	fields->klaat_param = (*env)->GetFieldID(env, clazz, "klaat_param", "[S");
	fields->formants = (*env)->GetFieldID(env, clazz, "formants",
			"[Lorg/espeakng/jeditor/jni/Formant_t;");
	fields->peaks = (*env)->GetFieldID(env, clazz, "peaks",
			"[Lorg/espeakng/jeditor/jni/Peak_t;");
	return (fields->keyframe && fields->amp_adjust && fields->length_adjust
			&& fields->time && fields->pitch && fields->length && fields->dx
			&& fields->nx
			&& fields->markers && fields->spect && fields->klaat_param
			&& fields->formants && fields->peaks) ? 0 : -1;
}

static int load_formant_fields(JNIEnv *env, jclass clazz,
		formant_fields_t *fields)
{
	fields->freq = (*env)->GetFieldID(env, clazz, "freq", "S");
	fields->bandw = (*env)->GetFieldID(env, clazz, "bandw", "S");
	return (fields->freq && fields->bandw) ? 0 : -1;
}

static int load_peak_fields(JNIEnv *env, jclass clazz, peak_fields_t *fields)
{
	fields->pkfreq = (*env)->GetFieldID(env, clazz, "pkfreq", "S");
	fields->pkheight = (*env)->GetFieldID(env, clazz, "pkheight", "S");
	fields->pkwidth = (*env)->GetFieldID(env, clazz, "pkwidth", "S");
	fields->pkright = (*env)->GetFieldID(env, clazz, "pkright", "S");
	fields->klt_bw = (*env)->GetFieldID(env, clazz, "klt_bw", "S");
	fields->klt_ap = (*env)->GetFieldID(env, clazz, "klt_ap", "S");
	fields->klt_bp = (*env)->GetFieldID(env, clazz, "klt_bp", "S");
	return (fields->pkfreq && fields->pkheight && fields->pkwidth
			&& fields->pkright && fields->klt_bw && fields->klt_ap
			&& fields->klt_bp) ? 0 : -1;
}

static void save_write_formant(JNIEnv *env, FILE *stream, jobject formant,
		const formant_fields_t *fields)
{
	if (formant == NULL) {
		save_write_u16le(stream, 0);
		save_write_u16le(stream, 0);
		return;
	}
	save_write_u16le(stream, (unsigned short) (*env)->GetShortField(env,
			formant, fields->freq));
	save_write_u16le(stream, (unsigned short) (*env)->GetShortField(env,
			formant, fields->bandw));
}

static void save_write_peak(JNIEnv *env, FILE *stream, jobject peak,
		const peak_fields_t *fields, int keyframe)
{
	if (peak == NULL) {
		int i;
		for (i = 0; i < 7; i++)
			save_write_u16le(stream, 0);
		return;
	}
	save_write_u16le(stream, (unsigned short) (*env)->GetShortField(env, peak,
			fields->pkfreq));
	save_write_u16le(stream, keyframe
			? (unsigned short) (*env)->GetShortField(env, peak, fields->pkheight)
			: 0);
	save_write_u16le(stream, (unsigned short) (*env)->GetShortField(env, peak,
			fields->pkwidth));
	save_write_u16le(stream, (unsigned short) (*env)->GetShortField(env, peak,
			fields->pkright));
	save_write_u16le(stream, (unsigned short) (*env)->GetShortField(env, peak,
			fields->klt_bw));
	save_write_u16le(stream, (unsigned short) (*env)->GetShortField(env, peak,
			fields->klt_ap));
	save_write_u16le(stream, (unsigned short) (*env)->GetShortField(env, peak,
			fields->klt_bp));
}

/*
 * Shared implementation of nativeSaveSpectSeq() and
 * nativeSaveSpectSeqSelection(). Saves the given SpectSeq in the espeak-ng
 * spectral file format as "format 2" (SPECTSQ2, including Klatt data) like
 * espeakedit does. When write_max_y is non-zero the sequence max_y value is
 * written to the header (used by Save Selection).
 */
static jint save_spectseq_impl(JNIEnv *env, jobject jSpect, jstring jFileName,
		int write_max_y)
{
	int status = -1;
	FILE *stream = NULL;
	const char *path = NULL;
	char *tempPath = NULL;
	const char *name = NULL;
	jstring jNameObject = NULL;
	jobjectArray jFrames = NULL;
	jclass spectClass = NULL;
	jclass frameClass = NULL;
	jclass formantClass = NULL;
	jclass peakClass = NULL;
	spect_fields_t spectFields;
	frame_fields_t frameFields;
	formant_fields_t formantFields;
	peak_fields_t peakFields;
	int frameCount = 0;
	int i;

	if ((jSpect == NULL) || (jFileName == NULL))
		return -1;

	path = (*env)->GetStringUTFChars(env, jFileName, NULL);
	if (path == NULL)
		return -1;

	/* Write to a temporary file first so that a failed save never truncates or
	 * corrupts an existing phoneme file. */
	size_t tempLen = strlen(path) + 32;
	tempPath = malloc(tempLen);
	if (tempPath == NULL) {
		status = ENOMEM;
		goto done;
	}
	snprintf(tempPath, tempLen, "%s.tmp%d", path, (int) getpid());

	stream = fopen(tempPath, "wb");
	if (stream == NULL) {
		status = (errno != 0) ? errno : -1;
		goto done;
	}

	spectClass = (*env)->GetObjectClass(env, jSpect);
	frameClass = (*env)->FindClass(env, "org/espeakng/jeditor/jni/SpectFrame");
	formantClass = (*env)->FindClass(env, "org/espeakng/jeditor/jni/Formant_t");
	peakClass = (*env)->FindClass(env, "org/espeakng/jeditor/jni/Peak_t");
	if ((spectClass == NULL) || (frameClass == NULL) || (formantClass == NULL)
			|| (peakClass == NULL))
		goto done;

	if ((load_spect_fields(env, spectClass, &spectFields) != 0)
			|| (load_frame_fields(env, frameClass, &frameFields) != 0)
			|| (load_formant_fields(env, formantClass, &formantFields) != 0)
			|| (load_peak_fields(env, peakClass, &peakFields) != 0))
		goto done;

	jFrames = (jobjectArray) (*env)->GetObjectField(env, jSpect,
			spectFields.frames);
	frameCount = (*env)->GetIntField(env, jSpect, spectFields.numframes);
	if (jFrames != NULL) {
		jsize arrayLength = (*env)->GetArrayLength(env, jFrames);
		if (frameCount > arrayLength)
			frameCount = arrayLength;
	} else {
		frameCount = 0;
	}
	if (frameCount < 0)
		frameCount = 0;

	jNameObject = (jstring) (*env)->GetObjectField(env, jSpect,
			spectFields.name);
	if (jNameObject != NULL) {
		name = (*env)->GetStringUTFChars(env, jNameObject, NULL);
		if (name == NULL)
			goto done;
	} else {
		name = "";
	}

	/* Header: FILEID1, FILEID2 (format 2), name, frame count, amplitude,
	 * max_y (0 = automatic), spare. */
	save_write_u32le(stream, FILEID1_SPECTSEQ);
	save_write_u32le(stream, FILEID2_SPECTSQ2);
	save_write_u32le(stream, (uint32_t) (strlen(name) + 1));
	if (name[0] != '\0')
		fwrite(name, 1, strlen(name), stream);
	fputc('\0', stream);
	save_write_u16le(stream, (unsigned int) frameCount);
	save_write_u16le(stream, (unsigned short) (*env)->GetShortField(env, jSpect,
			spectFields.amplitude));
	save_write_u16le(stream,
			write_max_y && (spectFields.max_y != NULL)
					? (unsigned short) (*env)->GetShortField(env, jSpect,
							spectFields.max_y)
					: 0); /* max_y */
	save_write_u16le(stream, 0); /* spare */

	for (i = 0; i < frameCount; i++) {
		jobject jFrame = (*env)->GetObjectArrayElement(env, jFrames, i);
		jobjectArray jFormants;
		jobjectArray jPeaks;
		jshortArray jKlatt;
		jintArray jSpectValues;
		jint keyframe;
		jint nx;
		int formantCount = 0;
		int peakCount = 0;
		int spectCount = 0;
		int writtenNx;
		int p;

		if (jFrame == NULL) {
			status = -1;
			goto done;
		}

		keyframe = (*env)->GetIntField(env, jFrame, frameFields.keyframe);
		nx = (*env)->GetIntField(env, jFrame, frameFields.nx);

		jSpectValues = (jintArray) (*env)->GetObjectField(env, jFrame,
				frameFields.spect);
		if (jSpectValues != NULL)
			spectCount = (*env)->GetArrayLength(env, jSpectValues);
		writtenNx = (nx < spectCount) ? nx : spectCount;
		if (writtenNx < 0)
			writtenNx = 0;

		save_write_ieee80_be(stream,
				(*env)->GetFloatField(env, jFrame, frameFields.time));
		save_write_ieee80_be(stream,
				(*env)->GetFloatField(env, jFrame, frameFields.pitch));
		save_write_ieee80_be(stream,
				(*env)->GetFloatField(env, jFrame, frameFields.length));
		save_write_ieee80_be(stream,
				(*env)->GetFloatField(env, jFrame, frameFields.dx));

		save_write_u16le(stream, (unsigned int) writtenNx);
		save_write_u16le(stream, (unsigned short) (*env)->GetShortField(env,
				jFrame, frameFields.markers));
		save_write_u16le(stream, (unsigned short) (*env)->GetShortField(env,
				jFrame, frameFields.amp_adjust));
		save_write_u16le(stream, 0); /* format 2 spare */
		save_write_u16le(stream, 0); /* format 2 spare */

		jFormants = (jobjectArray) (*env)->GetObjectField(env, jFrame,
				frameFields.formants);
		if (jFormants != NULL)
			formantCount = (*env)->GetArrayLength(env, jFormants);
		jPeaks = (jobjectArray) (*env)->GetObjectField(env, jFrame,
				frameFields.peaks);
		if (jPeaks != NULL)
			peakCount = (*env)->GetArrayLength(env, jPeaks);

		for (p = 0; p < N_PEAKS; p++) {
			jobject formant = NULL;
			jobject peak = NULL;

			if ((jFormants != NULL) && (p < formantCount))
				formant = (*env)->GetObjectArrayElement(env, jFormants, p);
			save_write_formant(env, stream, formant, &formantFields);
			if (formant != NULL)
				(*env)->DeleteLocalRef(env, formant);

			if ((jPeaks != NULL) && (p < peakCount))
				peak = (*env)->GetObjectArrayElement(env, jPeaks, p);
			save_write_peak(env, stream, peak, &peakFields, keyframe != 0);
			if (peak != NULL)
				(*env)->DeleteLocalRef(env, peak);
		}

		jKlatt = (jshortArray) (*env)->GetObjectField(env, jFrame,
				frameFields.klaat_param);
		if (jKlatt != NULL) {
			jsize klattCount = (*env)->GetArrayLength(env, jKlatt);
			jshort *klattValues = (*env)->GetShortArrayElements(env, jKlatt,
					NULL);
			for (p = 0; p < N_KLATTP2; p++) {
				unsigned short value = 0;
				if ((klattValues != NULL) && (p < klattCount))
					value = (unsigned short) klattValues[p];
				save_write_u16le(stream, value);
			}
			if (klattValues != NULL)
				(*env)->ReleaseShortArrayElements(env, jKlatt, klattValues,
						JNI_ABORT);
		} else {
			for (p = 0; p < N_KLATTP2; p++)
				save_write_u16le(stream, 0);
		}

		if ((jSpectValues != NULL) && (writtenNx > 0)) {
			jint *spectValues = (*env)->GetIntArrayElements(env, jSpectValues,
					NULL);
			if (spectValues == NULL) {
				status = -1;
				goto done;
			}
			for (p = 0; p < writtenNx; p++)
				save_write_u16le(stream, (unsigned short) spectValues[p]);
			(*env)->ReleaseIntArrayElements(env, jSpectValues, spectValues,
					JNI_ABORT);
		}

		if (jFormants != NULL)
			(*env)->DeleteLocalRef(env, jFormants);
		if (jPeaks != NULL)
			(*env)->DeleteLocalRef(env, jPeaks);
		if (jKlatt != NULL)
			(*env)->DeleteLocalRef(env, jKlatt);
		if (jSpectValues != NULL)
			(*env)->DeleteLocalRef(env, jSpectValues);
		(*env)->DeleteLocalRef(env, jFrame);

		if (ferror(stream)) {
			status = (errno != 0) ? errno : -1;
			goto done;
		}
	}

	if (ferror(stream)) {
		status = (errno != 0) ? errno : -1;
		goto done;
	}
	status = 0;

done:
	if ((name != NULL) && (jNameObject != NULL))
		(*env)->ReleaseStringUTFChars(env, jNameObject, name);
	if (stream != NULL) {
		if ((fclose(stream) != 0) && (status == 0))
			status = (errno != 0) ? errno : -1;
	}
	if (tempPath != NULL) {
		if (status == 0) {
			if (rename(tempPath, path) != 0)
				status = (errno != 0) ? errno : -1;
		}
		if (status != 0)
			remove(tempPath);
		free(tempPath);
	}
	if (path != NULL)
		(*env)->ReleaseStringUTFChars(env, jFileName, path);
	return status;
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeSaveSpectSeq
 * Signature: (Lorg/espeakng/jeditor/jni/SpectSeq;Ljava/lang/String;)I
 */
JNIEXPORT jint JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeSaveSpectSeq(
		JNIEnv *env, jclass clazz, jobject jSpect, jstring jFileName)
{
	(void) clazz;
	return save_spectseq_impl(env, jSpect, jFileName, 0);
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeSaveSpectSeqSelection
 * Signature: (Lorg/espeakng/jeditor/jni/SpectSeq;Ljava/lang/String;)I
 */
JNIEXPORT jint JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeSaveSpectSeqSelection(
		JNIEnv *env, jclass clazz, jobject jSpect, jstring jFileName)
{
	(void) clazz;
	return save_spectseq_impl(env, jSpect, jFileName, 1);
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeListVoices
 * Signature: (Ljava/lang/String;)[Ljava/lang/String;
 *
 * Returns the identifiers of the voices reported by espeak_ListVoices().
 */
JNIEXPORT jobjectArray JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeListVoices(
		JNIEnv *env, jclass clazz, jstring jDataPath)
{
	const char *data_path = NULL;
	const espeak_VOICE **voices;
	const espeak_VOICE *voice;
	jclass stringClass;
	jobjectArray result = NULL;
	int count = 0;
	int index = 0;
	int i;

	(void) clazz;

	if (jDataPath != NULL)
		data_path = (*env)->GetStringUTFChars(env, jDataPath, NULL);

	if (ensure_engine(data_path) <= 0)
		goto cleanup;

	voices = espeak_ListVoices(NULL);
	if (voices != NULL) {
		for (i = 0; voices[i] != NULL; i++) {
			if (voices[i]->identifier != NULL && voices[i]->identifier[0] != '\0')
				count++;
		}
	}

	stringClass = (*env)->FindClass(env, "java/lang/String");
	if (stringClass == NULL)
		goto cleanup;

	result = (*env)->NewObjectArray(env, count, stringClass, NULL);
	if (result == NULL)
		goto cleanup;

	if (voices != NULL) {
		for (i = 0; voices[i] != NULL && index < count; i++) {
			jstring identifier;
			voice = voices[i];
			if (voice->identifier == NULL || voice->identifier[0] == '\0')
				continue;
			identifier = (*env)->NewStringUTF(env, voice->identifier);
			if (identifier == NULL)
				continue;
			(*env)->SetObjectArrayElement(env, result, index++, identifier);
			(*env)->DeleteLocalRef(env, identifier);
		}
	}

cleanup:
	if (data_path != NULL)
		(*env)->ReleaseStringUTFChars(env, jDataPath, data_path);
	if (result == NULL)
		result = (*env)->NewObjectArray(env, 0,
				(*env)->FindClass(env, "java/lang/String"), NULL);
	return result;
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeSynthesizeSpectSeq
 * Signature: (Lorg/espeakng/jeditor/jni/SpectSeq;Ljava/lang/String;Ljava/lang/String;)[B
 *
 * Synthesises the edited spectral sequence directly from its frames and peaks,
 * matching espeakedit's SpectSeq::MakeWave()/SpectFrame::MakeWaveF().
 */
JNIEXPORT jbyteArray JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeSynthesizeSpectSeq(
		JNIEnv *env, jclass clazz, jobject jSpect, jstring jLanguage,
		jstring jDataPath)
{
	jobjectArray jFrames = NULL;
	jclass spectClass = NULL;
	jclass frameClass = NULL;
	jclass peakClass = NULL;
	jclass pitchClass = NULL;
	spect_fields_t spectFields;
	frame_fields_t frameFields;
	peak_fields_t peakFields;
	jeditor_synth_frame *frames = NULL;
	jeditor_pcm pcm;
	unsigned char pitch_env[128];
	int have_pitch_env = 0;
	int frameCount = 0;
	int amplitude = 0;
	int duration = 0;
	int sample_rate = 22050;
	unsigned char *wav = NULL;
	size_t wav_length = 0;
	jbyteArray result = NULL;
	int i;
	int p;

	(void) clazz;
	(void) jLanguage;
	(void) jDataPath;

	if (jSpect == NULL)
		return NULL;

	memset(&pcm, 0, sizeof(pcm));
	memset(pitch_env, 0, sizeof(pitch_env));

	spectClass = (*env)->GetObjectClass(env, jSpect);
	frameClass = (*env)->FindClass(env,
			"org/espeakng/jeditor/jni/SpectFrame");
	peakClass = (*env)->FindClass(env, "org/espeakng/jeditor/jni/Peak_t");
	pitchClass = (*env)->FindClass(env,
			"org/espeakng/jeditor/jni/PitchEnvelope");
	if ((spectClass == NULL) || (frameClass == NULL) || (peakClass == NULL)
			|| (pitchClass == NULL))
		goto done;

	if ((load_spect_fields(env, spectClass, &spectFields) != 0)
			|| (load_frame_fields(env, frameClass, &frameFields) != 0)
			|| (load_peak_fields(env, peakClass, &peakFields) != 0))
		goto done;

	jFrames = (jobjectArray) (*env)->GetObjectField(env, jSpect,
			spectFields.frames);
	frameCount = (*env)->GetIntField(env, jSpect, spectFields.numframes);
	if (jFrames != NULL) {
		jsize arrayLength = (*env)->GetArrayLength(env, jFrames);
		if (frameCount > arrayLength)
			frameCount = arrayLength;
	} else {
		frameCount = 0;
	}
	if (frameCount <= 0)
		goto done;

	frames = calloc((size_t) frameCount, sizeof(*frames));
	if (frames == NULL)
		goto done;

	for (i = 0; i < frameCount; i++) {
		jobject jFrame = (*env)->GetObjectArrayElement(env, jFrames, i);
		jobjectArray jPeaks;
		jshortArray jKlatt;

		if (jFrame == NULL)
			continue;

		frames[i].keyframe = (*env)->GetIntField(env, jFrame,
				frameFields.keyframe);
		frames[i].amp_adjust = (*env)->GetShortField(env, jFrame,
				frameFields.amp_adjust);
		frames[i].length_adjust = (*env)->GetFloatField(env, jFrame,
				frameFields.length_adjust);
		frames[i].time = (*env)->GetFloatField(env, jFrame,
				frameFields.time);

		jPeaks = (jobjectArray) (*env)->GetObjectField(env, jFrame,
				frameFields.peaks);
		if (jPeaks != NULL) {
			jsize peakCount = (*env)->GetArrayLength(env, jPeaks);
			for (p = 0; (p < N_PEAKS) && (p < peakCount); p++) {
				jobject jPeak = (*env)->GetObjectArrayElement(env, jPeaks, p);
				if (jPeak == NULL)
					continue;
				frames[i].peaks[p][0] = (*env)->GetShortField(env, jPeak,
						peakFields.pkfreq);
				frames[i].peaks[p][1] = (*env)->GetShortField(env, jPeak,
						peakFields.pkheight);
				frames[i].peaks[p][2] = (*env)->GetShortField(env, jPeak,
						peakFields.pkwidth);
				frames[i].peaks[p][3] = (*env)->GetShortField(env, jPeak,
						peakFields.pkright);
				frames[i].peaks[p][4] = (*env)->GetShortField(env, jPeak,
						peakFields.klt_bw);
				frames[i].peaks[p][5] = (*env)->GetShortField(env, jPeak,
						peakFields.klt_ap);
				frames[i].peaks[p][6] = (*env)->GetShortField(env, jPeak,
						peakFields.klt_bp);
				(*env)->DeleteLocalRef(env, jPeak);
			}
			(*env)->DeleteLocalRef(env, jPeaks);
		}

		jKlatt = (jshortArray) (*env)->GetObjectField(env, jFrame,
				frameFields.klaat_param);
		if (jKlatt != NULL) {
			jsize klattCount = (*env)->GetArrayLength(env, jKlatt);
			jshort *klattValues = (*env)->GetShortArrayElements(env, jKlatt,
					NULL);
			if (klattValues != NULL) {
				for (p = 0; (p < N_KLATTP2) && (p < klattCount); p++)
					frames[i].klatt_param[p] = klattValues[p];
				(*env)->ReleaseShortArrayElements(env, jKlatt, klattValues,
						JNI_ABORT);
			}
			(*env)->DeleteLocalRef(env, jKlatt);
		}

		(*env)->DeleteLocalRef(env, jFrame);
	}

	amplitude = (*env)->GetShortField(env, jSpect, spectFields.amplitude);
	if (spectFields.duration != NULL)
		duration = (*env)->GetIntField(env, jSpect, spectFields.duration);

	if (spectFields.pitchenv != NULL) {
		jobject jPitch = (*env)->GetObjectField(env, jSpect,
				spectFields.pitchenv);
		if (jPitch != NULL) {
			jfieldID envField = (*env)->GetFieldID(env, pitchClass, "env",
					"[S");
			if (envField != NULL) {
				jshortArray jEnv = (jshortArray) (*env)->GetObjectField(env,
						jPitch, envField);
				if (jEnv != NULL) {
					jsize envCount = (*env)->GetArrayLength(env, jEnv);
					jshort *envValues = (*env)->GetShortArrayElements(env,
							jEnv, NULL);
					if (envValues != NULL) {
						for (i = 0; (i < 128) && (i < envCount); i++)
							pitch_env[i] = (unsigned char) envValues[i];
						have_pitch_env = 1;
						(*env)->ReleaseShortArrayElements(env, jEnv,
								envValues, JNI_ABORT);
					}
					(*env)->DeleteLocalRef(env, jEnv);
				}
			}
			(*env)->DeleteLocalRef(env, jPitch);
		}
	}

	if (jeditor_synthesize_spectseq(frames, frameCount, amplitude, duration,
			have_pitch_env ? pitch_env : NULL, sample_rate, &pcm) == 0) {
		wav = make_wav_file_pcm(pcm.samples, pcm.length, sample_rate,
				&wav_length);
		if (wav != NULL) {
			result = (*env)->NewByteArray(env, (jsize) wav_length);
			if (result != NULL)
				(*env)->SetByteArrayRegion(env, result, 0, (jsize) wav_length,
						(const jbyte *) wav);
		}
	}

done:
	free(wav);
	jeditor_pcm_free(&pcm);
	free(frames);
	return result;
}

/*
 * Applies the punctuation list supplied by Java. The engine keeps its
 * parameters between calls, so a missing list explicitly resets the
 * punctuation mode to "none".
 */
static void set_punctuation_list(JNIEnv *env, jstring jPunctuation)
{
	const char *punctuation;
	wchar_t *wide;
	size_t length;
	size_t i;

	if (jPunctuation == NULL) {
		espeak_SetParameter(espeakPUNCTUATION, espeakPUNCT_NONE, 0);
		return;
	}

	punctuation = (*env)->GetStringUTFChars(env, jPunctuation, NULL);
	if (punctuation == NULL) {
		espeak_SetParameter(espeakPUNCTUATION, espeakPUNCT_NONE, 0);
		return;
	}

	length = strlen(punctuation);
	if (length == 0) {
		(*env)->ReleaseStringUTFChars(env, jPunctuation, punctuation);
		espeak_SetParameter(espeakPUNCTUATION, espeakPUNCT_NONE, 0);
		return;
	}

	wide = malloc((length + 1) * sizeof(*wide));
	if (wide == NULL) {
		(*env)->ReleaseStringUTFChars(env, jPunctuation, punctuation);
		espeak_SetParameter(espeakPUNCTUATION, espeakPUNCT_NONE, 0);
		return;
	}

	/* The punctuation lists consist of ASCII characters, which map directly
	 * to wchar_t. This matches how espeak-ng's command line copies --punct. */
	for (i = 0; i < length; i++)
		wide[i] = (wchar_t) (unsigned char) punctuation[i];
	wide[length] = L'\0';

	(*env)->ReleaseStringUTFChars(env, jPunctuation, punctuation);

	espeak_SetParameter(espeakPUNCTUATION, espeakPUNCT_SOME, 0);
	espeak_SetPunctuationList(wide);
	free(wide);
}

/*
 * Shared implementation of nativeSynthesizeText() and
 * nativeSynthesizeTextWithPunctuation(). Synthesizes ordinary text through
 * the public espeak-ng API and returns a complete in-memory WAV file. No
 * external process is started.
 */
static jbyteArray synthesize_text(JNIEnv *env, jstring jText, jstring jLanguage,
		jint jSpeed, jstring jPunctuation, jstring jDataPath)
{
	const char *text = NULL;
	const char *language = NULL;
	const char *data_path = NULL;
	wav_buffer samples;
	unsigned char *wav = NULL;
	size_t wav_length = 0;
	int sample_rate;
	jbyteArray result = NULL;

	if (jText == NULL)
		return NULL;

	memset(&samples, 0, sizeof(samples));

	text = (*env)->GetStringUTFChars(env, jText, NULL);
	if (text == NULL)
		return NULL;

	if (jLanguage != NULL)
		language = (*env)->GetStringUTFChars(env, jLanguage, NULL);
	if (jDataPath != NULL)
		data_path = (*env)->GetStringUTFChars(env, jDataPath, NULL);

	sample_rate = ensure_engine(data_path);
	if (sample_rate <= 0)
		goto cleanup;

	espeak_SetSynthCallback(synthesize_callback);
	if ((language != NULL) && (language[0] != '\0'))
		espeak_SetVoiceByName(language);
	if (jSpeed > 0)
		espeak_SetParameter(espeakRATE, (int) jSpeed, 0);
	set_punctuation_list(env, jPunctuation);

	active_wav_buffer = &samples;
	if (espeak_Synth(text, strlen(text) + 1, 0, POS_CHARACTER, 0,
			espeakCHARS_UTF8, NULL, NULL) == EE_OK)
		espeak_Synchronize();
	active_wav_buffer = NULL;

	if (samples.length > 0) {
		wav = make_wav_file(&samples, sample_rate, &wav_length);
		if (wav != NULL) {
			result = (*env)->NewByteArray(env, (jsize) wav_length);
			if (result != NULL)
				(*env)->SetByteArrayRegion(env, result, 0, (jsize) wav_length,
						(const jbyte *) wav);
		}
	}

cleanup:
	active_wav_buffer = NULL;
	free(wav);
	free(samples.data);
	if (data_path != NULL)
		(*env)->ReleaseStringUTFChars(env, jDataPath, data_path);
	if (language != NULL)
		(*env)->ReleaseStringUTFChars(env, jLanguage, language);
	(*env)->ReleaseStringUTFChars(env, jText, text);
	return result;
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeSynthesizeText
 * Signature: (Ljava/lang/String;Ljava/lang/String;ILjava/lang/String;)[B
 */
JNIEXPORT jbyteArray JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeSynthesizeText(
		JNIEnv *env, jclass clazz, jstring jText, jstring jLanguage,
		jint jSpeed, jstring jDataPath)
{
	(void) clazz;
	return synthesize_text(env, jText, jLanguage, jSpeed, NULL, jDataPath);
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeSynthesizeTextWithPunctuation
 * Signature: (Ljava/lang/String;Ljava/lang/String;ILjava/lang/String;Ljava/lang/String;)[B
 */
JNIEXPORT jbyteArray JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeSynthesizeTextWithPunctuation(
		JNIEnv *env, jclass clazz, jstring jText, jstring jLanguage,
		jint jSpeed, jstring jPunctuation, jstring jDataPath)
{
	(void) clazz;
	return synthesize_text(env, jText, jLanguage, jSpeed, jPunctuation, jDataPath);
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeGetPhonemeString
 * Signature: (Ljava/lang/String;Ljava/lang/String;ILjava/lang/String;)Ljava/lang/String;
 *
 * Runs espeak-ng with the requested phoneme trace mode and returns the result
 * as a string. This is the in-process equivalent of "espeak-ng -X" (rules
 * trace) and "espeak-ng --ipa" (IPA output).
 */
JNIEXPORT jstring JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeGetPhonemeString(
		JNIEnv *env, jclass clazz, jstring jText, jstring jLanguage,
		jint jPhonemeMode, jstring jDataPath)
{
	const char *text = NULL;
	const char *language = NULL;
	const char *data_path = NULL;
	char *buffer = NULL;
	size_t buffer_length = 0;
	FILE *stream = NULL;
	jstring result = NULL;

	(void) clazz;

	if (jText == NULL)
		return NULL;

	text = (*env)->GetStringUTFChars(env, jText, NULL);
	if (text == NULL)
		return NULL;

	if (jLanguage != NULL)
		language = (*env)->GetStringUTFChars(env, jLanguage, NULL);
	if (jDataPath != NULL)
		data_path = (*env)->GetStringUTFChars(env, jDataPath, NULL);

	if (ensure_engine(data_path) <= 0)
		goto cleanup;

	if ((language != NULL) && (language[0] != '\0'))
		espeak_SetVoiceByName(language);

	/* The engine keeps parameters between calls; punctuation announcement
	 * must not leak into the phoneme trace. */
	espeak_SetParameter(espeakPUNCTUATION, espeakPUNCT_NONE, 0);

	stream = open_memstream(&buffer, &buffer_length);
	if (stream == NULL)
		goto cleanup;

	espeak_SetPhonemeTrace((int) jPhonemeMode, stream);
	if (espeak_Synth(text, strlen(text) + 1, 0, POS_CHARACTER, 0,
			espeakCHARS_UTF8, NULL, NULL) == EE_OK)
		espeak_Synchronize();
	espeak_SetPhonemeTrace(0, stdout);

	fclose(stream);
	stream = NULL;

	result = (*env)->NewStringUTF(env, (buffer != NULL) ? buffer : "");

cleanup:
	if (stream != NULL) {
		espeak_SetPhonemeTrace(0, stdout);
		fclose(stream);
	}
	free(buffer);
	if (data_path != NULL)
		(*env)->ReleaseStringUTFChars(env, jDataPath, data_path);
	if (language != NULL)
		(*env)->ReleaseStringUTFChars(env, jLanguage, language);
	(*env)->ReleaseStringUTFChars(env, jText, text);
	return result;
}


/*
 * Prosody capture used by nativeGetProsodyTrace().
 *
 * eSpeak NG exposes output hooks from the public API.  The phoneme hook is
 * called for every phoneme in speaking order and the three sample hooks are
 * called for every generated sample.  Counting the samples between phoneme
 * callbacks gives real phoneme durations, while the voiced samples can be
 * used to measure the actual pitch contour.
 */
typedef struct {
	char name[24];
	int type;
	long start;
	long end;
	int *pitch;
	int n_pitch;
} prosody_phoneme;

typedef struct {
	prosody_phoneme *phonemes;
	int count;
	int capacity;
	short *samples;
	long sample_count;
	long sample_capacity;
} prosody_capture;

static prosody_capture *active_prosody_capture = NULL;

static int prosody_reserve_phonemes(prosody_capture *capture)
{
	prosody_phoneme *new_phonemes;
	int new_capacity;

	if (capture->count < capture->capacity)
		return 0;

	new_capacity = capture->capacity ? capture->capacity * 2 : 64;
	new_phonemes = realloc(capture->phonemes, (size_t) new_capacity * sizeof(*new_phonemes));
	if (new_phonemes == NULL)
		return -1;

	capture->phonemes = new_phonemes;
	capture->capacity = new_capacity;
	return 0;
}

static int prosody_store_sample(short sample)
{
	prosody_capture *capture = active_prosody_capture;
	short *new_samples;
	long new_capacity;

	if (capture == NULL)
		return 0;

	if (capture->sample_count >= capture->sample_capacity) {
		new_capacity = capture->sample_capacity ? capture->sample_capacity * 2 : 65536;
		new_samples = realloc(capture->samples, (size_t) new_capacity * sizeof(*new_samples));
		if (new_samples == NULL)
			return -1;
		capture->samples = new_samples;
		capture->sample_capacity = new_capacity;
	}

	capture->samples[capture->sample_count++] = sample;
	return 0;
}

static void prosody_hook_silence(short sample)
{
	prosody_store_sample(sample);
}

static void prosody_hook_voiced(short sample)
{
	prosody_store_sample(sample);
}

static void prosody_hook_unvoiced(short sample)
{
	prosody_store_sample(sample);
}

static void prosody_hook_phoneme(char *name, int type)
{
	prosody_capture *capture = active_prosody_capture;
	prosody_phoneme *phoneme;

	if (capture == NULL)
		return;

	if (capture->count > 0)
		capture->phonemes[capture->count - 1].end = capture->sample_count;

	if (prosody_reserve_phonemes(capture) != 0)
		return;

	phoneme = &capture->phonemes[capture->count++];
	memset(phoneme, 0, sizeof(*phoneme));
	snprintf(phoneme->name, sizeof(phoneme->name), "%s", (name != NULL) ? name : "");
	phoneme->type = type;
	phoneme->start = capture->sample_count;
	phoneme->end = capture->sample_count;
}

/*
 * Estimates the fundamental frequency of each phoneme using normalized
 * autocorrelation over 1024-sample windows.  Unvoiced windows and windows
 * with too little energy are left without a pitch value.
 */
static void prosody_analyze_pitch(prosody_capture *capture, prosody_phoneme *phoneme, int sample_rate)
{
	const int window = 1024;
	const int hop = 256;
	long length = phoneme->end - phoneme->start;
	int frames;
	int frame;
	int min_lag;
	int max_lag;
	int *pitch;

	if ((capture->samples == NULL) || (phoneme->start < 0) || (phoneme->start > capture->sample_count))
		return;

	if (length > capture->sample_count - phoneme->start)
		length = capture->sample_count - phoneme->start;

	if (length < window)
		return;

	frames = (int) ((length - window) / hop) + 1;
	pitch = calloc((size_t) frames, sizeof(*pitch));
	if (pitch == NULL)
		return;

	min_lag = sample_rate / 400; // 400 Hz
	max_lag = sample_rate / 60;  // 60 Hz
	if (min_lag < 2)
		min_lag = 2;
	if (max_lag > window / 2)
		max_lag = window / 2;

	for (frame = 0; frame < frames; frame++) {
		long offset = phoneme->start + (long) frame * hop;
		double mean = 0.0;
		double energy = 0.0;
		double best_correlation = 0.0;
		int best_lag = 0;
		int lag;
		int i;

		for (i = 0; i < window; i++)
			mean += capture->samples[offset + i];
		mean /= window;

		for (i = 0; i < window; i++) {
			double value = capture->samples[offset + i] - mean;
			energy += value * value;
		}

		if (sqrt(energy / window) < 80.0)
			continue;

		for (lag = min_lag; lag <= max_lag; lag++) {
			double correlation = 0.0;
			double energy1 = 0.0;
			double energy2 = 0.0;
			int limit = window - lag;

			for (i = 0; i < limit; i++) {
				double first = capture->samples[offset + i] - mean;
				double second = capture->samples[offset + i + lag] - mean;
				correlation += first * second;
				energy1 += first * first;
				energy2 += second * second;
			}

			if ((energy1 > 0.0) && (energy2 > 0.0)) {
				double normalized = correlation / sqrt(energy1 * energy2);
				if (normalized > best_correlation) {
					best_correlation = normalized;
					best_lag = lag;
				}
			}
		}

		if ((best_lag > 0) && (best_correlation > 0.35))
			pitch[frame] = (sample_rate + best_lag / 2) / best_lag;
	}

	phoneme->pitch = pitch;
	phoneme->n_pitch = frames;
}

static void prosody_free_capture(prosody_capture *capture)
{
	int i;

	for (i = 0; i < capture->count; i++)
		free(capture->phonemes[i].pitch);
	free(capture->phonemes);
	free(capture->samples);
	memset(capture, 0, sizeof(*capture));
}

static char *prosody_build_trace(prosody_capture *capture, int sample_rate, size_t *trace_length)
{
	char *buffer = NULL;
	size_t length = 0;
	FILE *stream;
	int i;

	stream = open_memstream(&buffer, &length);
	if (stream == NULL)
		return NULL;

	for (i = 0; i < capture->count; i++) {
		prosody_phoneme *phoneme = &capture->phonemes[i];
		int first_pitch = 1;
		int frame;

		fprintf(stream, "%s\t%d\t%ld\t", phoneme->name, phoneme->type,
				(phoneme->end - phoneme->start) * 1000L / sample_rate);

		for (frame = 0; frame < phoneme->n_pitch; frame++) {
			int percent;
			if (phoneme->pitch[frame] <= 0)
				continue;
			percent = (phoneme->n_pitch > 1) ? (int) ((long) frame * 100L / phoneme->n_pitch) : 50;
			if (percent > 99)
				percent = 99;
			fprintf(stream, "%s%d:%d", first_pitch ? "" : " ", percent, phoneme->pitch[frame]);
			first_pitch = 0;
		}

		fprintf(stream, "\n");
	}

	fclose(stream);
	*trace_length = length;
	return buffer;
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeGetProsodyData
 * Signature: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
 *
 * Runs espeak-ng with the MBROLA phoneme trace enabled and returns the trace
 * as a string. This is the in-process equivalent of the old
 * "espeak-ng -vmb-en1 --pho <text>" command.
 */
JNIEXPORT jstring JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeGetProsodyData(
		JNIEnv *env, jclass clazz, jstring jText, jstring jLanguage,
		jstring jDataPath)
{
	const char *text = NULL;
	const char *language = NULL;
	const char *data_path = NULL;
	char *buffer = NULL;
	size_t buffer_length = 0;
	FILE *stream = NULL;
	jstring result = NULL;

	(void) clazz;

	if (jText == NULL)
		return NULL;

	text = (*env)->GetStringUTFChars(env, jText, NULL);
	if (text == NULL)
		return NULL;

	if (jLanguage != NULL)
		language = (*env)->GetStringUTFChars(env, jLanguage, NULL);
	if (jDataPath != NULL)
		data_path = (*env)->GetStringUTFChars(env, jDataPath, NULL);

	if (ensure_engine(data_path) <= 0)
		goto cleanup;

	if ((language != NULL) && (language[0] != '\0'))
		espeak_SetVoiceByName(language);

	stream = open_memstream(&buffer, &buffer_length);
	if (stream == NULL)
		goto cleanup;

	espeak_SetPhonemeTrace(espeakPHONEMES_MBROLA, stream);
	if (espeak_Synth(text, strlen(text) + 1, 0, POS_CHARACTER, 0,
			espeakCHARS_UTF8, NULL, NULL) == EE_OK)
		espeak_Synchronize();
	espeak_SetPhonemeTrace(0, stdout);

	fclose(stream);
	stream = NULL;

	result = (*env)->NewStringUTF(env, (buffer != NULL) ? buffer : "");

cleanup:
	if (stream != NULL)
		fclose(stream);
	free(buffer);
	if (data_path != NULL)
		(*env)->ReleaseStringUTFChars(env, jDataPath, data_path);
	if (language != NULL)
		(*env)->ReleaseStringUTFChars(env, jLanguage, language);
	(*env)->ReleaseStringUTFChars(env, jText, text);
	return result;
}


/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeGetProsodyTrace
 * Signature: (Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
 *
 * Synthesizes the text through the public espeak-ng API while collecting the
 * phoneme alignment and the generated samples.  The result is a tab-separated
 * trace with real phoneme durations and a measured pitch contour and does not
 * depend on MBROLA being installed.
 */
JNIEXPORT jstring JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeGetProsodyTrace(
		JNIEnv *env, jclass clazz, jstring jText, jstring jLanguage,
		jstring jDataPath)
{
	const char *text = NULL;
	const char *language = NULL;
	const char *data_path = NULL;
	prosody_capture capture;
	espeak_ng_OUTPUT_HOOKS hooks = {
		prosody_hook_phoneme,
		prosody_hook_silence,
		prosody_hook_voiced,
		prosody_hook_unvoiced
	};
	char *trace = NULL;
	size_t trace_length = 0;
	int sample_rate;
	int i;
	jstring result = NULL;

	(void) clazz;

	memset(&capture, 0, sizeof(capture));

	if (jText == NULL)
		return NULL;

	text = (*env)->GetStringUTFChars(env, jText, NULL);
	if (text == NULL)
		goto cleanup;

	if (jLanguage != NULL)
		language = (*env)->GetStringUTFChars(env, jLanguage, NULL);
	if (jDataPath != NULL)
		data_path = (*env)->GetStringUTFChars(env, jDataPath, NULL);

	sample_rate = ensure_engine(data_path);
	if (sample_rate <= 0)
		goto cleanup;

	if ((language != NULL) && (language[0] != '\0'))
		espeak_SetVoiceByName(language);

	active_prosody_capture = &capture;
	espeak_ng_SetOutputHooks(&hooks);
	if (espeak_Synth(text, strlen(text) + 1, 0, POS_CHARACTER, 0,
			espeakCHARS_UTF8, NULL, NULL) == EE_OK)
		espeak_Synchronize();
	espeak_ng_SetOutputHooks(NULL);
	active_prosody_capture = NULL;

	if (capture.count > 0)
		capture.phonemes[capture.count - 1].end = capture.sample_count;

	for (i = 0; i < capture.count; i++)
		prosody_analyze_pitch(&capture, &capture.phonemes[i], sample_rate);

	trace = prosody_build_trace(&capture, sample_rate, &trace_length);
	if (trace == NULL)
		trace = strdup("");
	(void) trace_length;

	result = (*env)->NewStringUTF(env, trace);

cleanup:
	active_prosody_capture = NULL;
	espeak_ng_SetOutputHooks(NULL);
	free(trace);
	prosody_free_capture(&capture);
	if (data_path != NULL)
		(*env)->ReleaseStringUTFChars(env, jDataPath, data_path);
	if (language != NULL)
		(*env)->ReleaseStringUTFChars(env, jLanguage, language);
	if (text != NULL)
		(*env)->ReleaseStringUTFChars(env, jText, text);
	return result;
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeCompileDictionary
 * Signature: (Ljava/lang/String;Ljava/lang/String;ILjava/lang/String;Ljava/lang/String;)I
 */
JNIEXPORT jint JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeCompileDictionary(
		JNIEnv *env, jclass clazz, jstring jSourceDir, jstring jDictionaryName,
		jint jFlags, jstring jLanguage, jstring jDataPath)
{
	const char *source_dir = NULL;
	const char *dictionary_name = NULL;
	const char *language = NULL;
	const char *data_path = NULL;
	espeak_ng_ERROR_CONTEXT context = NULL;
	espeak_ng_STATUS status = ENS_NOT_INITIALIZED;

	(void) clazz;

	if ((jSourceDir == NULL) || (jDictionaryName == NULL))
		return (jint) status;

	source_dir = (*env)->GetStringUTFChars(env, jSourceDir, NULL);
	dictionary_name = (*env)->GetStringUTFChars(env, jDictionaryName, NULL);
	if ((source_dir == NULL) || (dictionary_name == NULL))
		goto cleanup;
	if (jLanguage != NULL)
		language = (*env)->GetStringUTFChars(env, jLanguage, NULL);
	if (jDataPath != NULL)
		data_path = (*env)->GetStringUTFChars(env, jDataPath, NULL);

	/*
	 * Compiling a dictionary needs a fully initialized engine and a selected
	 * voice, just like "espeak-ng --compile=<voice>".  The engine is kept
	 * alive after compilation; terminating it here would also discard the
	 * state needed by later synthesis calls.
	 */
	if (ensure_engine(data_path) <= 0)
		goto cleanup;

	if ((language != NULL) && (language[0] != '\0')) {
		if (espeak_SetVoiceByName(language) != EE_OK) {
			status = ENS_VOICE_NOT_FOUND;
			goto cleanup;
		}
	}

	status = espeak_ng_CompileDictionary(source_dir, dictionary_name, stderr,
			(int) jFlags, &context);
	if (status != ENS_OK) {
		espeak_ng_PrintStatusCodeMessage(status, stderr, context);
		espeak_ng_ClearErrorContext(&context);
	}

cleanup:
	if (data_path != NULL)
		(*env)->ReleaseStringUTFChars(env, jDataPath, data_path);
	if (language != NULL)
		(*env)->ReleaseStringUTFChars(env, jLanguage, language);
	if (dictionary_name != NULL)
		(*env)->ReleaseStringUTFChars(env, jDictionaryName, dictionary_name);
	if (source_dir != NULL)
		(*env)->ReleaseStringUTFChars(env, jSourceDir, source_dir);
	return (jint) status;
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeCompilePhonemeData
 * Signature: (Ljava/lang/String;JLjava/lang/String;)I
 */
JNIEXPORT jint JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeCompilePhonemeData(
		JNIEnv *env, jclass clazz, jstring jSourceDir, jlong jRate,
		jstring jDataPath)
{
	const char *source_dir = NULL;
	const char *data_path = NULL;
	espeak_ng_ERROR_CONTEXT context = NULL;
	espeak_ng_STATUS status = ENS_NOT_INITIALIZED;

	(void) clazz;

	if (jSourceDir == NULL)
		return (jint) status;

	source_dir = (*env)->GetStringUTFChars(env, jSourceDir, NULL);
	if (source_dir == NULL)
		return (jint) status;
	if (jDataPath != NULL)
		data_path = (*env)->GetStringUTFChars(env, jDataPath, NULL);

	espeak_ng_InitializePath(data_path);
	status = espeak_ng_CompilePhonemeDataPath((long) jRate, source_dir, NULL,
			stderr, &context);
	if (status != ENS_OK) {
		espeak_ng_PrintStatusCodeMessage(status, stderr, context);
		espeak_ng_ClearErrorContext(&context);
	}

	if (data_path != NULL)
		(*env)->ReleaseStringUTFChars(env, jDataPath, data_path);
	(*env)->ReleaseStringUTFChars(env, jSourceDir, source_dir);
	return (jint) status;
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeCompileMbrolaVoice
 * Signature: (Ljava/lang/String;Ljava/lang/String;)I
 */
JNIEXPORT jint JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeCompileMbrolaVoice(
		JNIEnv *env, jclass clazz, jstring jFilePath, jstring jDataPath)
{
	const char *file_path = NULL;
	const char *data_path = NULL;
	espeak_ng_ERROR_CONTEXT context = NULL;
	espeak_ng_STATUS status = ENS_NOT_INITIALIZED;

	(void) clazz;

	if (jFilePath == NULL)
		return (jint) status;

	file_path = (*env)->GetStringUTFChars(env, jFilePath, NULL);
	if (file_path == NULL)
		return (jint) status;
	if (jDataPath != NULL)
		data_path = (*env)->GetStringUTFChars(env, jDataPath, NULL);

	espeak_ng_InitializePath(data_path);
	status = espeak_ng_CompileMbrolaVoice(file_path, stderr, &context);
	if (status != ENS_OK) {
		espeak_ng_PrintStatusCodeMessage(status, stderr, context);
		espeak_ng_ClearErrorContext(&context);
	}

	if (data_path != NULL)
		(*env)->ReleaseStringUTFChars(env, jDataPath, data_path);
	(*env)->ReleaseStringUTFChars(env, jFilePath, file_path);
	return (jint) status;
}

/*
 * Class:     org_espeakng_jeditor_jni_ESpeakService
 * Method:    nativeCompileIntonation
 * Signature: (Ljava/lang/String;)I
 */
JNIEXPORT jint JNICALL Java_org_espeakng_jeditor_jni_ESpeakService_nativeCompileIntonation(
		JNIEnv *env, jclass clazz, jstring jDataPath)
{
	const char *data_path = NULL;
	espeak_ng_ERROR_CONTEXT context = NULL;
	espeak_ng_STATUS status = ENS_NOT_INITIALIZED;

	(void) clazz;

	if (jDataPath != NULL)
		data_path = (*env)->GetStringUTFChars(env, jDataPath, NULL);

	espeak_ng_InitializePath(data_path);
	status = espeak_ng_CompileIntonation(stderr, &context);
	if (status != ENS_OK) {
		espeak_ng_PrintStatusCodeMessage(status, stderr, context);
		espeak_ng_ClearErrorContext(&context);
	}

	if (data_path != NULL)
		(*env)->ReleaseStringUTFChars(env, jDataPath, data_path);
	return (jint) status;
}

// main is only used for testing
int main() {
	return 0;
}
