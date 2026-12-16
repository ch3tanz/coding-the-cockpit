# Episode 7: Read a Car Property Config

[Watch the episode](https://www.youtube.com/watch?v=nCyRzQvPFKE) · [All episodes](../../README.md)

No root needed.

## The fan's range

```
adb shell cmd car_service set-property-value HVAC_FAN_SPEED 1 9
adb shell cmd car_service set-property-value HVAC_FAN_SPEED 1 7
adb shell cmd car_service get-carpropertyconfig HVAC_FAN_SPEED
```

Nine is refused with an `IllegalArgumentException`. Seven is accepted. The config says why (driver's seat shown):

```
Property:HVAC_FAN_SPEED(0x15400500), group:SYSTEM(0x10000000), areaType:SEAT(0x5000000), valueType:INT32(0x400000),
    access:READ_WRITE(0x3), changeMode:ON_CHANGE(0x1), configArray:[], minSampleRateHz:0.000000, maxSampleRateHz:0.000000
        areaId:ROW_1_LEFT(0x1), access:READ_WRITE(0x3), f min:0.000000, f max:0.000000, i min:1, i max:7, i64 min:0, i64 max:0
```

## What an ID says

`0x15400500` holds four facts:

| Digits | Part | Here |
|---|---|---|
| `1` | group | system, defined by Android |
| `5` | area type | seat |
| `40` | value type | 32-bit whole number |
| `0500` | index | the fan's own number |

Errors print IDs in decimal: `356517120` is `0x15400500`.

## A property you can't write

```
adb shell cmd car_service set-property-value PERF_VEHICLE_SPEED 0 10
```

It fails with `code 4`, `ACCESS_DENIED`: apps can read the speed, not set it.

## The same number, two places

An area ID means something only with its area type. `0x10` is a back seat for the fan and the front-left
window for `WINDOW_POS`.

```
adb shell cmd car_service get-property-value MIRROR_AUTO_FOLD_ENABLED 1
adb shell cmd car_service get-carpropertyconfig WINDOW_POS
adb shell cmd car_service get-property-value WINDOW_POS 0x10
adb shell cmd car_service get-property-value WINDOW_POS 1
```

The first and the last fail. Both mirrors share one area (`0x3`), and this car's `WINDOW_POS` has no area `0x1`,
the windshield.
