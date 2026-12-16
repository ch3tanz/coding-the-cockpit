package com.ch3tanz.speedgear

import android.car.Car
import android.car.VehicleGear
import android.car.VehiclePropertyIds
import android.car.hardware.CarPropertyValue
import android.car.hardware.property.CarPropertyManager
import android.car.hardware.property.CarPropertyManager.CarPropertyEventCallback
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle

private const val TAG = "SpeedGear"

// Coding the Cockpit, Episode 10: read gear and speed with CarPropertyManager,
// and ask for the permissions they need. Built on Episodes 8 and 9:
// createCar with a lifecycle listener, subscribe in onStart, unsubscribe in onStop.
class MainActivity : ComponentActivity() {

    private var car: Car? = null
    private var props: CarPropertyManager? = null
    private lateinit var screen: TextView
    private var gear = "?"
    private var speed = "locked"
    private var askedForSpeed = false

    private val gearCallback = object : CarPropertyEventCallback {
        override fun onChangeEvent(value: CarPropertyValue<*>) {
            gear = VehicleGear.toString(value.value as Int)
            show("gear event: $gear")
        }
        override fun onErrorEvent(propertyId: Int, areaId: Int) = show("gear error")
    }

    private val speedCallback = object : CarPropertyEventCallback {
        override fun onChangeEvent(value: CarPropertyValue<*>) {
            speed = "%.1f m/s".format(value.value as Float)
            show("speed event: $speed")
        }
        override fun onErrorEvent(propertyId: Int, areaId: Int) = show("speed error")
    }

    private val askForSpeed =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            show("CAR_SPEED granted: $granted")
            if (granted) watchSpeed()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        screen = TextView(this).apply { textSize = 40f; setPadding(96, 96, 96, 96) }
        setContentView(screen)
        show("started")

        car = Car.createCar(this, null, Car.CAR_WAIT_TIMEOUT_DO_NOT_WAIT) { car, ready ->
            props = if (ready) car.getCarManager(Car.PROPERTY_SERVICE) as CarPropertyManager else null
            if (ready && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) startWatching()
        }
    }

    override fun onStart() {
        super.onStart()
        startWatching()
    }

    private fun startWatching() {
        val props = props ?: return
        // Gear: CAR_POWERTRAIN is a normal permission, granted at install.
        props.subscribePropertyEvents(VehiclePropertyIds.GEAR_SELECTION, gearCallback)

        // Speed: CAR_SPEED is dangerous, so the driver decides at runtime.
        if (checkSelfPermission(Car.PERMISSION_SPEED) == PackageManager.PERMISSION_GRANTED) {
            watchSpeed()
        } else if (!askedForSpeed) {
            askedForSpeed = true
            askForSpeed.launch(Car.PERMISSION_SPEED)
        }
    }

    private fun watchSpeed() {
        props?.subscribePropertyEvents(
            VehiclePropertyIds.PERF_VEHICLE_SPEED,
            CarPropertyManager.SENSOR_RATE_NORMAL,
            speedCallback,
        )
    }

    override fun onStop() {
        props?.unsubscribePropertyEvents(gearCallback)
        props?.unsubscribePropertyEvents(speedCallback)
        super.onStop()
    }

    override fun onDestroy() {
        car?.disconnect()
        super.onDestroy()
    }

    private fun show(line: String) {
        Log.i(TAG, line)
        runOnUiThread { screen.text = "Gear: $gear\nSpeed: $speed" }
    }
}
