# Episode 11: Car Property Status & Error Handling

[Watch the episode](https://www.youtube.com/watch?v=MHytvZKG5AE) · [All episodes](../../README.md)

Turn the climate off, and the fan's value still says 3. Only the status says that you can't use it. This
episode breaks the app in every way the emulator allows.

## Set up

Build [Cockpit Lab](../../CockpitLab/README.md), sign it with the emulator's test key, install it and open
the Climate screen. Keep the log open:

```
adb logcat -s CockpitLab
```

## Break it

| Do this | The log says |
|---|---|
| Climate off (command 1) | `HVAC_FAN_SPEED event: status=1 value=3` |
| Tap Read fan | `get: unavailable (NOT_AVAILABLE_DISABLED)` |
| Tap Set fan to 5 | `set 5: unavailable (NOT_AVAILABLE_DISABLED)` |
| Climate on (command 2) | `HVAC_FAN_SPEED event: status=0 value=3` |
| Tap Set fan to 5 again | `set 5: sent` and `HVAC_FAN_SPEED event: status=0 value=5` |
| Fake a failed set (command 3) | `set error: area=1 errorCode=3` |
| Tap Read test property | `test get: car fault` |

```
adb shell cmd car_service set-property-value HVAC_POWER_ON 1 false
adb shell cmd car_service set-property-value HVAC_POWER_ON 1 true
adb shell cmd car_service inject-error-event HVAC_FAN_SPEED 1 3
```

Command 3 reaches only the app that last set the fan, so tap Set fan to 5 first. The other seats keep their
own climate: this one still says `AVAILABLE` while the driver's is off.

```
adb shell cmd car_service get-property-value HVAC_FAN_SPEED 4
```

Don't want to sign anything? The emulator's own climate screen logs the same change:

```
adb logcat -s HvacController
```

## The Kotlin

All of it is in [MainActivity.kt](../../CockpitLab/app/src/main/java/com/ch3tanz/cockpitlab/MainActivity.kt).

**No config.** The car lacks the property, or your app lacks its permission:

```kotlin
if (props.getCarPropertyConfig(id) == null) return "not on this car"
```

**The status before the value.** When the status is not available, the value means nothing:

```kotlin
val ok = value.propertyStatus == CarPropertyValue.STATUS_AVAILABLE
```

**A read throws.** One catch for each answer from the car:

```kotlin
try {
    return props.getProperty<Any>(id, area).value.toString()
} catch (e: PropertyNotAvailableAndRetryException) {
    Thread.sleep(500)          // ask again, a few times
} catch (e: PropertyNotAvailableException) {
    return "unavailable (" + PropertyNotAvailableErrorCode.toString(e.detailedErrorCode) + ")"
} catch (e: CarInternalErrorException) {
    return "car fault"
}
```

**A set can fail later.** It comes back to your callback, with a code:

```kotlin
override fun onErrorEvent(propertyId: Int, areaId: Int) {}
override fun onErrorEvent(propertyId: Int, areaId: Int, errorCode: Int) =
    show("set error: area=$areaId errorCode=$errorCode")
```

The docs recommend that you override the version with the code and leave the older one empty. There are five codes:

| Code | `CarPropertyManager.CAR_SET_PROPERTY_ERROR_CODE_…` |
|---|---|
| 1 | `TRY_AGAIN` |
| 2 | `INVALID_ARG` |
| 3 | `PROPERTY_NOT_AVAILABLE` |
| 4 | `ACCESS_DENIED` |
| 5 | `UNKNOWN` |

`setPropertiesAsync` never calls `onErrorEvent`. Its failures come back through its own callback, as `onFailure`.

**A wrong area or a wrong type is a bug.** Both throw an `IllegalArgumentException`. Fix the call, don't catch it:

```kotlin
props.getIntProperty(VehiclePropertyIds.GEAR_SELECTION, 1)     // gear has no area 1
props.getFloatProperty(VehiclePropertyIds.GEAR_SELECTION, 0)   // gear is an Int
```

**Watch the power too.** A status change may come without an event, so the app also subscribes to
`HVAC_POWER_ON`.
