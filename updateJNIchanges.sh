#!/bin/bash
# set -x
pdir=$(pwd)
cdir=$(dirname "$0")
cd $cdir # change to script directory
cdir=$(pwd)
echo $cdir

if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/javac" ]; then
	pathToJavaLib=$JAVA_HOME
else
	pathToJavaLib=$(dirname $(dirname $(readlink -f $(which javac))))
fi
echo "Using Java at: ${pathToJavaLib}"

espeakDir=${cdir}/../espeak-ng
if [ ! -d ${espeakDir} ]; then
 echo "eSpeak NG directory was not found!"
 exit 1
fi

echo "Compiling Java classes..."
mvn -q clean compile || exit 1

echo "Collecting Java classpath..."
mvn -q dependency:build-classpath -Dmdep.outputFile=${cdir}/target/jni-classpath.txt || exit 1
classPath="${cdir}/target/classes:$(cat ${cdir}/target/jni-classpath.txt)"

echo "Generating ESpeakService.h..."
javac -h src/main/java/org/espeakng/jeditor/jni -cp "${classPath}" \
	src/main/java/org/espeakng/jeditor/jni/ESpeakService.java || exit 1

jniDir=${cdir}/src/main/java/org/espeakng/jeditor/jni

echo "Compiling eSpeakService.c..."
gcc -Wall -fPIC -O -std=c99 -g \
	-I${pathToJavaLib}/include -I${pathToJavaLib}/include/linux \
	-I${espeakDir} -I${espeakDir}/src/include -I${espeakDir}/src/libespeak-ng \
	${jniDir}/eSpeakService.c \
	-c -o ${cdir}/lib/eSpeakService.o || exit 1

# espeak-ng does not export its wave generator.  Compile an unmodified copy of
# wavegen.c with hidden visibility and drive it from spectseq_synth.c.  Hidden
# symbols cannot interpose on the libespeak-ng loaded at run time.
echo "Compiling wavegen.c (hidden visibility)..."
gcc -Wall -fPIC -O -std=c99 -g -fvisibility=hidden -D_GNU_SOURCE \
	-I${espeakDir} -I${espeakDir}/src/include -I${espeakDir}/src/libespeak-ng \
	${espeakDir}/src/libespeak-ng/wavegen.c \
	-c -o ${cdir}/lib/wavegen.o || exit 1

echo "Compiling spectseq_synth.c..."
gcc -Wall -fPIC -O -std=c99 -g -fvisibility=hidden \
	-I${espeakDir} -I${espeakDir}/src/include -I${espeakDir}/src/libespeak-ng \
	${jniDir}/spectseq_synth.c \
	-c -o ${cdir}/lib/spectseq_synth.o || exit 1

echo "Compiling libespeakservice.so shared library..."
# libespeak-ng.so is usually only installed with its versioned name, so prefer
# the explicitly named shared object over the static archive.  The version
# script makes sure only JNI entry points are exported from our library.
gcc -shared ${cdir}/lib/eSpeakService.o ${cdir}/lib/wavegen.o \
	${cdir}/lib/spectseq_synth.o \
	-Wl,--version-script=${jniDir}/libespeakservice.map \
	-l:libespeak-ng.so.1 -lm -o ${cdir}/lib/libespeakservice.so || exit 1

echo "Copying libraries from lib to .lib"
cp -a lib/. .lib/
echo "OK"
cd $pdir  # go back to previous directory
