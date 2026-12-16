# Episode 4: Set Up the AAOS Emulator

[Watch the episode](https://www.youtube.com/watch?v=ir7WvmrfX_0) · [All episodes](../../README.md)

The lab itself is described in the [main README](../../README.md#the-lab). These commands need the
Google APIs image.

## Door one: ask CarService

No root needed.

```
adb shell cmd car_service set-property-value HVAC_FAN_SPEED 1 7
adb shell cmd car_service set-property-value HVAC_TEMPERATURE_SET 1 22
adb shell cmd car_service get-property-value PERF_VEHICLE_SPEED
adb shell cmd car_service get-carpropertyconfig HVAC_FAN_SPEED
```

In the first line, `1` is the area (the driver's seat on this emulator) and `7` is the value. The temperature
is in Celsius, whatever the screen shows.

With the car in drive at 13.9 m/s (about 50 km/h), the speed reads:

```
HalPropValue{Property ID: PERF_VEHICLE_SPEED(0x11600207), Area ID: GLOBAL(0x0), ElapsedRealtimeNanos: 144400848610, Status: AVAILABLE(0x0), Value: 13.9 METER_PER_SEC}
```

## Door two: straight to the HAL

```
adb root
adb shell dumpsys android.hardware.automotive.vehicle.IVehicle/default --list
adb shell dumpsys android.hardware.automotive.vehicle.IVehicle/default --get PERF_VEHICLE_SPEED
adb shell dumpsys android.hardware.automotive.vehicle.IVehicle/default --set HVAC_FAN_SPEED -a 1 -i 7
```

## The trap

This prints `injected`, but the gear stays in Park (4). Without a timestamp the event counts as older than
the value the HAL already has, so the HAL drops it.

```
adb shell dumpsys android.hardware.automotive.vehicle.IVehicle/default --inject-event GEAR_SELECTION -i 8
adb shell dumpsys android.hardware.automotive.vehicle.IVehicle/default --get GEAR_SELECTION
```

## Build type and driving state

```
adb shell getprop ro.build.type
adb shell dumpsys car_service --services CarDrivingStateService
```

`userdebug` is the Google APIs image. `user` is the Google Play image, where `adb root` is refused.
