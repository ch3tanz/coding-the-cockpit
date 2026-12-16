# Episode 6: Vehicle Properties

[Watch the episode](https://www.youtube.com/watch?v=czlH1Kp92Pg) · [All episodes](../../README.md)

Ask the car for everything it has. No root needed.

```
adb shell cmd car_service get-property-value
adb shell cmd car_service get-carpropertyconfig
adb shell cmd car_service list-vhal-props
```

With no property name, the first two go through the whole list: every value, then every config. On the lab's
Android 15 image that is 273 properties: 257 defined by Android and 16 vendor ones.

The same question in Kotlin, for the properties your app may read:

```kotlin
carPropertyManager.getPropertyList()
```

Defined in Android doesn't mean supported by this car. Always check before you use a property.
