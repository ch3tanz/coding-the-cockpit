# Episode 9: Car Property Events

[Watch the episode](https://www.youtube.com/watch?v=1LJQbWZnc5g) · [All episodes](../../README.md)

Follow one fan value through three processes. No root needed.

## Watch the journey

In one terminal:

```
adb logcat -v time,usec -s CarShellCommand:I EmulatedVehicleHardware:D HvacController:D
```

In another:

```
adb shell cmd car_service set-property-value HVAC_FAN_SPEED 1 7
```

The request goes in, the HAL sets the value, and the climate screen hears about it, in under a millisecond
on the emulator (lines shortened):

```
20:59:39.969089 I/CarShellCommand(  898): Setting vehicle property ID= HVAC_FAN_SPEED(0x15400500), areaId= ROW_1_LEFT(0x1), value= 7
20:59:39.969386 D/EmulatedVehicleHardware(  204): Set value for property ID: 356517120
20:59:39.969852 D/HvacController( 1107): handleHvacPropertyChange - propertyId: HVAC_FAN_SPEED … mValue=7
```

## Same value, no event

Run this twice. The second time there is no `HvacController` line.

```
adb shell cmd car_service set-property-value HVAC_FAN_SPEED 1 4
```

## Fake an event

This tests a callback. The HAL's own value doesn't change, so the read still returns the old one.

```
adb shell cmd car_service inject-vhal-event HVAC_FAN_SPEED 1 2
adb shell cmd car_service get-property-value HVAC_FAN_SPEED 1
```

## Who is subscribed?

```
adb shell dumpsys car_service --services CarPropertyService
adb shell dumpsys car_service --hal
```

The first lists every client. The second shows that the HAL sees only one: CarService.

## The Kotlin

Subscribe in `onStart`, unsubscribe in `onStop`.
[SpeedGear](../ep10/SpeedGear/app/src/main/java/com/ch3tanz/speedgear/MainActivity.kt) is the whole app that
does it.
