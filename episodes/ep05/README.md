# Episode 5: VHAL Explained

[Watch the episode](https://www.youtube.com/watch?v=1BL4Rshn2ww) · [All episodes](../../README.md)

The Vehicle HAL (VHAL) is one native process. These commands find it, and then stop it. They need the
Google APIs image.

## Stop the Vehicle HAL

```
adb root
adb shell pidof android.hardware.automotive.vehicle@V3-emulator-service
```

That prints a process ID. Put it in place of `PID`:

```
adb shell kill PID
```

The screen goes black, then the home screen comes back. `init` restarts the VHAL, and CarService restarts with it:

```
E/CAR.SERVICE(  904): ***Vehicle HAL died. Car service will restart***
```

## Look at the process and its contract

```
adb shell ps -A -o USER,PID,NAME | grep vehicle@
adb shell cat /vendor/etc/init/vhal-emulator-service.rc
adb shell service list | grep vehicle
adb shell cat /vendor/etc/vintf/manifest/vhal-emulator-service.xml
```

```
vehicle_network 4210 android.hardware.automotive.vehicle@V3-emulator-service
```

## Survive a restart (Kotlin)

When CarService dies, the car library kills an app that doesn't handle it. Pass a lifecycle listener and
don't wait:

```kotlin
Car.createCar(context, null, Car.CAR_WAIT_TIMEOUT_DO_NOT_WAIT) { car, ready ->
    if (ready) onCarReady(car) else onCarLost()
}
```

`onCarReady` and `onCarLost` are your own functions. After `onCarLost`, stop using the car until `ready` is
true again. [SpeedGear](../ep10/SpeedGear/app/src/main/java/com/ch3tanz/speedgear/MainActivity.kt) does this
in a whole app.
