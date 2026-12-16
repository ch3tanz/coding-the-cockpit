// Coding the Cockpit, Episode 8: the CarPropertyManager calls from the video, one function per idea.
// They compile against the Android 16 (API 36) SDK with useLibrary("android.car").
// Area 1 is the driver's seat on the emulator. In a real app, take the area from config.areaIds.

import android.car.Car
import android.car.VehicleAreaType
import android.car.VehiclePropertyIds
import android.car.hardware.CarPropertyConfig
import android.car.hardware.property.CarPropertyManager
import android.content.Context

private var props: CarPropertyManager? = null

// Connect: one extra step compared with getSystemService().
fun connect(context: Context): Car =
    Car.createCar(context, null, Car.CAR_WAIT_TIMEOUT_DO_NOT_WAIT) { car, ready ->
        props = if (ready) car.getCarManager(Car.PROPERTY_SERVICE) as CarPropertyManager else null
    }

// Describe: what the property is, and the limits for one area. The config is null if the car lacks the
// property or your app lacks its permission.
fun describeFan(props: CarPropertyManager) {
    val config: CarPropertyConfig<*> = props.getCarPropertyConfig(VehiclePropertyIds.HVAC_FAN_SPEED) ?: return
    println("access ${config.access}, change mode ${config.changeMode}, areas ${config.areaIds.toList()}")

    val driver = config.getAreaIdConfig(1)
    println("from ${driver.minValue} to ${driver.maxValue}")  // deprecated in the Android 16 SDK
}

// The range on an Android 16 car, where it can change while the car runs.
fun fanRangeOnAndroid16(props: CarPropertyManager) =
    props.getMinMaxSupportedValue<Int>(VehiclePropertyIds.HVAC_FAN_SPEED, 1)

// Area types: compare with the named constant. The shell prints SEAT(0x5000000), the app's constant is 3.
fun isPerSeat(config: CarPropertyConfig<*>): Boolean =
    config.areaType == VehicleAreaType.VEHICLE_AREA_TYPE_SEAT

// Read. This can take a couple of seconds, so call it off the main thread.
fun readFan(props: CarPropertyManager): Int =
    props.getIntProperty(VehiclePropertyIds.HVAC_FAN_SPEED, 1)

// Read the whole answer. Check the status before you use the value (Episode 11).
fun readSpeed(props: CarPropertyManager) {
    val v = props.getProperty<Float>(VehiclePropertyIds.PERF_VEHICLE_SPEED, 0)
    println("id ${v.propertyId}, area ${v.areaId}, time ${v.timestamp}, status ${v.propertyStatus}, value ${v.value}")
}

// Listen: like registerListener() on a sensor, with a rate. SENSOR_RATE_UI is 5 Hz.
fun watchSpeed(props: CarPropertyManager, callback: CarPropertyManager.CarPropertyEventCallback) {
    props.subscribePropertyEvents(
        VehiclePropertyIds.PERF_VEHICLE_SPEED, CarPropertyManager.SENSOR_RATE_UI, callback)
}

// Write: a set is a request and returns nothing. The change event tells you that it landed (Episode 9).
fun setFan(props: CarPropertyManager) {
    props.setIntProperty(VehiclePropertyIds.HVAC_FAN_SPEED, 1, 5)
}
