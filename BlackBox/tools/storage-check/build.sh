#!/bin/bash
set -eu
bt="$ANDROID_HOME/build-tools/30.0.3"
android="$ANDROID_HOME/platforms/android-30/android.jar"
w=$(mktemp -d)
mkdir "$w/classes"
"$JAVA_HOME/bin/javac" -encoding UTF-8 --release 8 -classpath "$android" -d "$w/classes" Main.java
"$bt/d8" --min-api 21 --lib "$android" --output "$w" "$w"/classes/top/rebuild/storagecheck/*.class
"$bt/aapt" package -M AndroidManifest.xml -I "$android" -F "$w/app.apk"
zip -qj "$w/app.apk" "$w/classes.dex"
"$bt/zipalign" -f 4 "$w/app.apk" StorageCheck-unsigned.apk
