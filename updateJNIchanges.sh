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

echo "Compiling eSpeakService.c..."
gcc -Wall -fPIC -O -std=c99 -g \
	-I${pathToJavaLib}/include -I${pathToJavaLib}/include/linux \
	-I${espeakDir} \
	${cdir}/src/main/java/org/espeakng/jeditor/jni/eSpeakService.c \
	-c -o ${cdir}/lib/eSpeakService.o || exit 1

echo "Compiling libespeakservice.so shared library..."
# libespeak-ng.so is usually only installed with its versioned name, so prefer
# the explicitly named shared object over the static archive.
gcc -shared ${cdir}/lib/eSpeakService.o -l:libespeak-ng.so.1 -lm -o ${cdir}/lib/libespeakservice.so || exit 1

echo "Copying libraries from lib to .lib"
cp -a lib/. .lib/
echo "OK"
cd $pdir  # go back to previous directory
