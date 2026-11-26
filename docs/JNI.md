# Call C function from Java using JNI framework 

### Background for JNI

If you want to call C from Java, you'll need to use JNI - Java Native Interface. 

JNI allows Java code that runs inside a Java Virtual Machine (VM)
to interoperate with applications and libraries written in other programming languages: C, 
C++, assembly.`


### How to call C from Java

JNI general workflow

![Image of Jni](https://github.com/AneteKlavina/espeak-ng-jeditor/blob/master/docs/images/Jni.png)


1. Declare the native method in the Java code.

 `private native void aNativeMethod();`

SRC/main/java -> org.espeaking.jeditor.jni -> ESpeakService.java

2. Regenerate the header file for the JNI methods.

espeak-ng-jeditor -> SRC -> main -> C -> speakC

3. Immplement method.

espeak-ng-jeditor -> SRC -> java -> org -> espeakng -> jeditor -> jni -> eSpekService

4. Create Unit test.

espeak-ng-jeditor -> SRC/test/java -> org.espeaking.jeditor.jni -> ESpeakserviceTest.java


### Saving a SpectSeq (phoneme) file

`ESpeakService.nativeSaveSpectSeq(SpectSeq, String)` writes a phoneme file in
the same binary format that espeakedit uses (`SpectSeq::Save()` and
`SpectFrame::Save()`). Files are always written as format 2
(`FILEID2_SPECTSQ2`), which includes the Klatt parameters exposed by the
editor.

The per-frame `time`, `pitch`, `length` and `dx` values are **not** stored as
8-byte doubles. They are 10-byte big-endian 80-bit x87 extended precision
numbers, the same representation that espeak-ng reads with
`ieee_extended_to_double()`. The native writer converts Java `float`/`double`
values to that representation, so the previous Java `DataOutputStream`
implementation (which wrote 8-byte little-endian doubles) produced files that
espeak-ng could not read.

`PhonemeSave.save()` first calls `Phoneme.prepareForSave()`, which copies the
editable GUI state (`markers`, `amp_adjust`, peak data, ...) back into the
`SpectSeq`, recomputes the keyframe flag and frame lengths, and sets the
embedded name to the target file name before calling the native method.

**Future work** 

Interesting C function: static espeak_ng_STATUS Synthesize(unsigned int unique_identifier, const void *text, int flags) (speech.c)
