# Episode 10: Android Automotive Permissions in Kotlin

[Watch the episode](https://www.youtube.com/watch?v=J4v3lVMdbpY) · [All episodes](../../README.md)

[SpeedGear](SpeedGear/) is the app from the video: it reads the gear and the speed with `CarPropertyManager`
and asks for the permissions they need. Start with
[MainActivity.kt](SpeedGear/app/src/main/java/com/ch3tanz/speedgear/MainActivity.kt).

Later episodes carry this code on in [Cockpit Lab](../../CockpitLab/).

| Property | Permission | Who grants it |
|---|---|---|
| `GEAR_SELECTION` | `CAR_POWERTRAIN` | Android, at install (normal) |
| `PERF_VEHICLE_SPEED` | `CAR_SPEED` | The driver, at runtime (dangerous, in the location group) |
| `HVAC_FAN_SPEED` | `CONTROL_CAR_CLIMATE` | System apps only (signature or privileged) |

## Build it

Open the `SpeedGear` folder in Android Studio, or run this inside it on macOS or Linux, with Gradle installed
(the repository leaves out the wrapper's jar, so `gradle wrapper` makes it once):

```
export ANDROID_HOME="$HOME/Library/Android/sdk"     # Linux: $HOME/Android/Sdk
gradle wrapper --gradle-version 9.5.0               # once: makes gradle/wrapper/gradle-wrapper.jar
./gradlew assembleDebug
```

## Grant the permission

The APK is in `app/build/outputs/apk/debug/`. From that folder:

```
adb install -g app-debug.apk
```

Or install without `-g` and grant it later. The driver is user 10 on this emulator. Without `--user current`
the grant goes to user 0, and the app still sees no.

```
adb shell am get-current-user
adb shell pm grant --user current com.ch3tanz.speedgear android.car.permission.CAR_SPEED
adb shell dumpsys package com.ch3tanz.speedgear
```

## Test it

```
adb logcat -s SpeedGear
```

```
adb shell cmd car_service inject-vhal-event PERF_VEHICLE_SPEED 13.9
adb shell cmd car_service inject-vhal-event GEAR_SELECTION 8
adb shell cmd car_service inject-vhal-event GEAR_SELECTION 4
```

`8` is drive and `4` is park. In drive, Android blocks the app's screen, even at speed 0. Keep the gear in
park while you test.
