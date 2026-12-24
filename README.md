# Coding the Cockpit

The code and commands from **Coding the Cockpit**, the Android Automotive OS (AAOS) developer series on
[@ch3tanz](https://www.youtube.com/@ch3tanz). It is for Android developers who are new to cars. Everything
here runs on the AAOS emulator in Android Studio, so you need no car.

## What is in here

| Folder | What it holds |
|---|---|
| [CockpitLab](CockpitLab/) | The series' lab app in Kotlin. It grows with the series, one screen or row at a time |
| [episodes](episodes/) | One page per episode: its commands, what they print, and its Kotlin |
| [testkey](testkey/) | How to download the emulator's public test key, which the climate screen needs |

| Episode | Page | Video |
|---|---|---|
| 4 | [Set Up the AAOS Emulator](episodes/ep04/README.md) | [Watch](https://www.youtube.com/watch?v=ir7WvmrfX_0) |
| 5 | [VHAL Explained](episodes/ep05/README.md) | [Watch](https://www.youtube.com/watch?v=1BL4Rshn2ww) |
| 6 | [Vehicle Properties](episodes/ep06/README.md) | [Watch](https://www.youtube.com/watch?v=czlH1Kp92Pg) |
| 7 | [Read a Car Property Config](episodes/ep07/README.md) | [Watch](https://www.youtube.com/watch?v=nCyRzQvPFKE) |
| 8 | [Car Property Manager & CarService](episodes/ep08/README.md) | [Watch](https://www.youtube.com/watch?v=eIlxIIHcrMY) |
| 9 | [Car Property Events](episodes/ep09/README.md) | [Watch](https://www.youtube.com/watch?v=1LJQbWZnc5g) |
| 10 | [Android Automotive Permissions in Kotlin](episodes/ep10/README.md) | [Watch](https://www.youtube.com/watch?v=J4v3lVMdbpY) |
| 11 | [Car Property Status & Error Handling](episodes/ep11/README.md) | [Watch](https://www.youtube.com/watch?v=MHytvZKG5AE) |
| 12 | [The Native Layer: C++, JNI & Binder](episodes/ep12/README.md) | [Watch](https://www.youtube.com/watch?v=Cm3it33-A5o) |

Episodes 1 to 3 explain the platform and have no code:
[What Is AAOS?](https://www.youtube.com/watch?v=iAUYNCsdwvs) ·
[Android Auto vs AAOS](https://www.youtube.com/watch?v=PdKJJS5juL8) ·
[The Layer Map](https://www.youtube.com/watch?v=JGTxepS6NcU)

## The lab

1. In Android Studio, open SDK Manager, then SDK Platforms, and turn on Show Package Details.
2. Under Android 15, install **Android Automotive with Google APIs**. Pick arm64 on an Apple silicon Mac
   and x86_64 on most Windows and Linux machines.
3. Install the Android 16 (API 36) SDK platform too. The apps here compile against it.
4. In Device Manager, create an Automotive virtual device with that image and start it.

Use the Google APIs image, not the Google Play one. It is a `userdebug` build, so `adb root` and
CarService's test commands work. Episode 4 walks through each step.

If more than one device is connected, add `-s` and its name from `adb devices` to every command, for
example `adb -s emulator-5554 shell …`.

## Get the code as it was in a video

The `main` branch has the newest version of the lab app. From Episode 11 on, each episode has a tag:

```
git clone https://github.com/ch3tanz/coding-the-cockpit.git
cd coding-the-cockpit
git checkout ep11
```

Episode 10's app came before Cockpit Lab. It is kept unchanged in
[episodes/ep10/SpeedGear](episodes/ep10/SpeedGear/).

## Good to know

- The outputs on the episode pages come from one emulator (Android 15, Google APIs, arm64). Another image
  or a real car can list other properties, areas and ranges, so read them from the car and never hard-code them.
- The car commands are for the emulator. Don't run them against a car on the road.
- Found a mistake? Please open an issue.

## Licence

The code is under the [Apache License 2.0](LICENSE). The Coding the Cockpit emblem, which is the app's icon,
is not: see [NOTICE](NOTICE). Android is a trademark of Google LLC. This project is independent and is not
affiliated with or endorsed by Google.
