# Episode 8: Car Property Manager & CarService

[Watch the episode](https://www.youtube.com/watch?v=eIlxIIHcrMY) · [All episodes](../../README.md)

## Who is listening?

No root needed.

```
adb shell dumpsys car_service --services CarPropertyService
adb shell service list
adb shell dumpsys car_service --list
adb shell cmd car_service get-property-value PERF_VEHICLE_SPEED
adb shell cmd car_service get-property-value GEAR_SELECTION
```

`service list` shows the one Binder behind every car manager: `car_service: [android.car.ICar]`.

## The Kotlin

[CarPropertyManagerSnippets.kt](CarPropertyManagerSnippets.kt) holds the calls from the episode: create the car,
then describe, read, listen and write. Two lines in your app's `build.gradle.kts` and manifest make them compile:

```kotlin
android {
    useLibrary("android.car")
}
```

```xml
<uses-feature android:name="android.hardware.type.automotive" android:required="true" />
```

The fan examples need a permission that only system apps get. For an app you can install today, see
[Episode 10](../ep10/README.md).
