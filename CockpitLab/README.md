# Cockpit Lab

The lab app of Coding the Cockpit. Episodes add a screen or a row and take nothing out, so the code from
earlier episodes still runs.

| Screen | Since | What it shows |
|---|---|---|
| Speed | Episode 10, more rows in 11 | Gear and speed by subscription. Model and trim, read once |
| Climate | Episode 11 | The driver's fan and the climate power, with Read fan, Set fan to 5 and Read test property |
| Native | Episode 12 | Native libraries and Binder threads in the app's own process, two broadcasts (500 KB and 2 MB), and one gear event through two `Car` objects |
| `probe` (no screen) | Episode 11 | The wrong calls that throw `IllegalArgumentException`, written to the log |

Everything is in [MainActivity.kt](app/src/main/java/com/ch3tanz/cockpitlab/MainActivity.kt), on purpose:
you can read it from top to bottom.

## Run it

Open this folder in Android Studio and run it on an AAOS emulator. Or, on macOS and Linux, in a terminal with
Gradle installed (`brew install gradle` on macOS). The repository leaves out the wrapper's jar, so the
first line makes it once:

```
export ANDROID_HOME="$HOME/Library/Android/sdk"     # Linux: $HOME/Android/Sdk
gradle wrapper --gradle-version 9.5.0               # once: makes gradle/wrapper/gradle-wrapper.jar
./gradlew assembleDebug
adb install -g app/build/outputs/apk/debug/app-debug.apk
```

`-g` grants the speed permission at install. Leave it out to see the permission dialog. Gradle needs JDK 17
or newer; Android Studio brings one.

The Speed and Native screens work straight away. The Climate screen says `Fan: locked`, because this build is signed
with your debug key.

## Unlock the Climate screen (emulator only)

Download the emulator's public test key first ([testkey](../testkey/README.md)). Then sign the app with it:

```
adb uninstall com.ch3tanz.cockpitlab
$ANDROID_HOME/build-tools/36.0.0/apksigner sign --key ../testkey/platform.pk8 \
  --cert ../testkey/platform.x509.pem --out CockpitLab-platform.apk app/build/outputs/apk/debug/app-debug.apk
adb install -g CockpitLab-platform.apk
```

The uninstall matters: Android refuses to replace an app with one signed by another key
(`INSTALL_FAILED_UPDATE_INCOMPATIBLE`). Change `36.0.0` if you have another build-tools version.

## Drive it from a terminal

```
adb shell am start --user current -n com.ch3tanz.cockpitlab/.MainActivity --es screen climate
adb shell am start --user current -n com.ch3tanz.cockpitlab/.MainActivity --es do read
adb logcat -s CockpitLab
```

`screen` takes `speed`, `climate` or `native`. `do` takes `read`, `set`, `fault`, `probe`, `count`, `send500k`,
`send2mb` or `busy`. Speed and Climate log every event as `PROPERTY event: status=… value=…`. Native logs how
long each gear event took. Each screen subscribes only while it is shown.
