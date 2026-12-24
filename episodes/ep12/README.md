# Episode 12: The Native Layer: C++, JNI & Binder

[Watch the episode](https://www.youtube.com/watch?v=Cm3it33-A5o) · [All episodes](../../README.md)

Cockpit Lab is all Kotlin and its APK holds no native library. Its process still runs on C++. This episode
bets against that, one run at a time, on the app's new Native screen.

## Set up

Build and install [Cockpit Lab](../../CockpitLab/README.md). Your own debug key is enough: the gear needs no
special permission. Leave the car in PARK, because DRIVE brings up the emulator's blocked-while-driving screen
and stops the app. Then open the Native screen and keep the log open:

```
adb shell am start --user current -n com.ch3tanz.cockpitlab/.MainActivity --es screen native
adb logcat -s CockpitLab JavaBinder
```

## Lose the bets

| Do this | The log says |
|---|---|
| Open the Native screen, or tap Count | `native: libraries in the APK: 0` and `native: libraries loaded: 315` |
| Tap Send 500 KB | `send 500 KB: sent` |
| Tap Send 2 MB | `send 2 MB: TransactionTooLargeException` |
| Send a gear event (below) | `gear GEAR_PARK via no Handler: 1 ms, on cockpit-bg` and `gear GEAR_PARK via own Handler: 1 ms, on cockpit-bg` |
| Tap Busy main 3 s, wait one second, send the event again | `gear GEAR_PARK via own Handler: 0 ms, on cockpit-bg`, then `gear GEAR_PARK via no Handler: 1976 ms, on cockpit-bg` |

```
adb shell cmd car_service inject-vhal-event GEAR_SELECTION 4
```

The numbers come from one run. The library count changes too: a second count 25 seconds later read 320.

The 2 MB broadcast fails where Java calls C++:

```
E JavaBinder: !!! FAILED BINDER TRANSACTION !!!  (parcel size = 2097488)
Caused by: android.os.TransactionTooLargeException: data parcel size 2097488 bytes
	at android.os.BinderProxy.transactNative(Native Method)
	at android.os.BinderProxy.transact(BinderProxy.java:586)
```

## Look at the system

None of these needs root.

The app's Binder threads. Take the process ID from the first command and put it in place of `PID`:

```
adb shell pidof com.ch3tanz.cockpitlab
adb shell ps -T -p PID | grep binder
```

CarService (Java) and the vehicle service under it (C++), each in its own process:

```
adb shell ps -A -o USER,PID,NAME | grep -E "vehicle@|com.android.car$"
```

```
vehicle_network 203 android.hardware.automotive.vehicle@V3-emulator-service
system         890 com.android.car
u10_system    1353 com.android.car
```

The names both of them registered with the service manager:

```
adb shell service list | grep -E "car_service|vehicle"
```

```
26	android.hardware.automotive.vehicle.IVehicle/default: []
96	car_service: [android.car.ICar]
```

The Binder driver's device file, and the car programs in `/system/bin`:

```
adb shell ls -l /dev/binder
adb shell ls /system/bin | grep -E "^car|evs"
```

```
carbugreportd
cardisplayproxyd
carpowerpolicyd
carwatchdogd
evsmanagerd
```

## The Kotlin

All of it is in [MainActivity.kt](../../CockpitLab/app/src/main/java/com/ch3tanz/cockpitlab/MainActivity.kt).

**A null Handler means the main thread.** This is how the app creates its usual `Car`:

```kotlin
car = Car.createCar(this, null, Car.CAR_WAIT_TIMEOUT_DO_NOT_WAIT) { car, ready ->
```

Property events then go through the main thread first, even when you subscribe with a background executor:

```kotlin
props.subscribePropertyEvents(listOf(gearSubscription()), background, viaMain)
```

**Give the car its own Handler.** The second `Car` uses its own thread, so a busy main thread doesn't hold
up its property events:

```kotlin
private val carEvents = HandlerThread("car-events").apply { start() }

ownCar = Car.createCar(this, Handler(carEvents.looper), Car.CAR_WAIT_TIMEOUT_DO_NOT_WAIT) { car, ready ->
```

The lifecycle listener in the braces still runs on the main thread. Stop the thread when you're done:

```kotlin
ownCar?.disconnect()
carEvents.quitSafely()
```

**Count what's loaded.** An app can read its own memory map:

```kotlin
val loaded = File("/proc/self/maps").readLines()
    .mapNotNull { line -> line.split(' ').lastOrNull()?.takeIf { it.endsWith(".so") } }
    .toSortedSet()
```

**Keep Binder calls small.** Each process has a buffer of just under 1 MB for incoming calls, and every call
in flight shares it. Many medium calls can fail like one huge one.
