package com.ch3tanz.cockpitlab

import android.car.Car
import android.car.VehicleAreaSeat
import android.car.VehicleGear
import android.car.VehiclePropertyIds
import android.car.hardware.CarPropertyValue
import android.car.hardware.property.CarInternalErrorException
import android.car.hardware.property.CarPropertyManager
import android.car.hardware.property.CarPropertyManager.CarPropertyEventCallback
import android.car.hardware.property.PropertyNotAvailableAndRetryException
import android.car.hardware.property.PropertyNotAvailableErrorCode
import android.car.hardware.property.PropertyNotAvailableException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import java.io.File
import java.util.concurrent.Executors
import java.util.zip.ZipFile
import kotlin.concurrent.thread

private const val TAG = "CockpitLab"

// Speed screen
private const val GEAR = VehiclePropertyIds.GEAR_SELECTION
private const val SPEED = VehiclePropertyIds.PERF_VEHICLE_SPEED
private const val MODEL = VehiclePropertyIds.INFO_MODEL
private const val TRIM = VehiclePropertyIds.INFO_MODEL_TRIM

// Climate screen
private const val FAN = VehiclePropertyIds.HVAC_FAN_SPEED
private const val POWER = VehiclePropertyIds.HVAC_POWER_ON
private const val DRIVER = VehicleAreaSeat.SEAT_ROW_1_LEFT

// Not a car value: the reference HAL's test property (VENDOR_PROPERTY_FOR_ERROR_CODE_TESTING).
// Every get and set of it fails with an internal error and the vendor code 0xab.
private const val FAULT_TEST = 0x21402a13
private const val VENDOR_PERMISSION = "android.car.permission.CAR_VENDOR_EXTENSION"

// Coding the Cockpit's lab app: the one app every episode tests in. An episode adds a screen or a row
// and takes nothing out, so every earlier episode's code still runs.
//   Speed    (Episodes 10 and 11): gear and speed by subscription, model and trim read once.
//   Climate  (Episode 11): the driver's fan and the climate power, with three buttons. The climate
//            permission is signature or privileged, so in the lab the app is signed with AOSP's public
//            platform test key (testkey/README.md). Signed any other way, the screen says "locked".
// Episode 11 added:
//   - a config check before every subscription and read   -> "not on this car"
//   - a status check before every value                   -> "unavailable"
//   - one catch per exception a get can throw              -> read()
//   - the three-argument onErrorEvent: a set that fails later comes back to the last setter only
//   - probe(): the calls that throw IllegalArgumentException, written to the log only
// Episode 12 added the Native screen: what runs under this all-Kotlin app.
//   - count the C++ libraries in its own memory map and the Binder threads in its own process
//   - send 500 KB and 2 MB in one broadcast: the second is too big for Binder
//   - watch the gear twice, through two Car objects that both hand events to one background
//     executor: one built with no Handler (events pass the main thread first), one with its own
//     Handler. "Busy main 3 s" blocks the main thread so the difference shows in the delay.
// Each screen subscribes only while it is shown, so the log holds that screen's events alone.
// A script can drive it (the extras can be combined):
//   adb shell am start -n com.ch3tanz.cockpitlab/.MainActivity --es screen climate   (or speed)
//   adb shell am start -n com.ch3tanz.cockpitlab/.MainActivity --es do read          (or set, fault, probe)
//   adb shell am start -n com.ch3tanz.cockpitlab/.MainActivity --es screen native --es do count
//                                                     (or send500k, send2mb, busy)
class MainActivity : ComponentActivity() {

    private enum class Screen(val label: String) { SPEED("Speed"), CLIMATE("Climate"), NATIVE("Native") }

    private var car: Car? = null
    private var props: CarPropertyManager? = null
    private var shown = Screen.SPEED
    private val tabs = mutableMapOf<Screen, TextView>()
    private lateinit var screen: TextView
    private lateinit var buttons: LinearLayout
    private lateinit var nativeButtons: LinearLayout

    // Speed screen
    private var gear = "?"
    private var speed = "locked"
    private var model = "?"
    private var trim = "?"
    private var askedForSpeed = false
    private var readInfo = false

    // Climate screen
    private var power = "?"
    private var fan = "?"
    private var last = ""

    // Native screen
    private var nativeReport = ""
    private var ownCar: Car? = null
    private var ownProps: CarPropertyManager? = null
    private val carEvents = HandlerThread("car-events").apply { start() }
    private val background = Executors.newSingleThreadExecutor { Thread(it, "cockpit-bg") }

    private val gearCallback = object : CarPropertyEventCallback {
        override fun onChangeEvent(value: CarPropertyValue<*>) {
            gear = if (value.propertyStatus != CarPropertyValue.STATUS_AVAILABLE) "unavailable"
                   else VehicleGear.toString(value.value as Int)
            show(event(value))
        }
        override fun onErrorEvent(propertyId: Int, areaId: Int) {}
        override fun onErrorEvent(propertyId: Int, areaId: Int, errorCode: Int) = show("gear set error: $errorCode")
    }

    private val speedCallback = object : CarPropertyEventCallback {
        override fun onChangeEvent(value: CarPropertyValue<*>) {
            speed = if (value.propertyStatus != CarPropertyValue.STATUS_AVAILABLE) "unavailable"
                    else "%.1f m/s".format(value.value as Float)
            show(event(value))
        }
        override fun onErrorEvent(propertyId: Int, areaId: Int) {}
        override fun onErrorEvent(propertyId: Int, areaId: Int, errorCode: Int) = show("speed set error: $errorCode")
    }

    private val climateCallback = object : CarPropertyEventCallback {
        override fun onChangeEvent(value: CarPropertyValue<*>) {
            if (value.areaId != DRIVER) return
            val ok = value.propertyStatus == CarPropertyValue.STATUS_AVAILABLE
            when (value.propertyId) {
                POWER -> power = if (!ok) "unavailable" else if (value.value as Boolean) "on" else "off"
                FAN -> fan = if (!ok) "unavailable" else value.value.toString()
            }
            show(event(value))
        }
        override fun onErrorEvent(propertyId: Int, areaId: Int) {}
        override fun onErrorEvent(propertyId: Int, areaId: Int, errorCode: Int) =
            show("set error: area=$areaId errorCode=$errorCode")
    }

    // Native screen: the same gear event through two Car objects, timed from the car's own timestamp.
    private fun gearTimer(route: String) = object : CarPropertyEventCallback {
        override fun onChangeEvent(value: CarPropertyValue<*>) {
            val ms = (SystemClock.elapsedRealtimeNanos() - value.timestamp) / 1_000_000
            show("gear ${VehicleGear.toString(value.value as Int)} via $route: $ms ms, on ${Thread.currentThread().name}")
        }
        override fun onErrorEvent(propertyId: Int, areaId: Int) {}
    }
    private val viaMain = gearTimer("no Handler")
    private val viaOwn = gearTimer("own Handler")

    // Every event is logged the same way: the status, then the value it came with.
    private fun event(value: CarPropertyValue<*>) =
        "${VehiclePropertyIds.toString(value.propertyId)} event: status=${value.propertyStatus} value=${value.value}"

    private val askForSpeed =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            show("CAR_SPEED granted: $granted")
            if (granted) watchSpeed()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shown = screenFrom(intent) ?: Screen.SPEED

        val tabRow = LinearLayout(this).apply { setPadding(96, 24, 96, 0) }
        for (s in Screen.entries) {
            tabs[s] = TextView(this).apply {
                text = s.label; textSize = 28f; setPadding(0, 12, 72, 12)
                setOnClickListener { open(s) }
            }.also { tabRow.addView(it) }
        }
        screen = TextView(this).apply { textSize = 40f; setPadding(96, 56, 96, 48) }
        fun button(label: String, onTap: () -> Unit) = Button(this).apply {
            text = label; textSize = 24f; setOnClickListener { onTap() }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        buttons = LinearLayout(this).apply {
            addView(button("Read fan") { readFan() })
            addView(button("Set fan to 5") { setFan(5) })
            addView(button("Read test property") { readFaultTest() })
        }
        nativeButtons = LinearLayout(this).apply {
            addView(button("Count") { countNative() })
            addView(button("Send 500 KB") { send(500 * 1024) })
            addView(button("Send 2 MB") { send(2 * 1024 * 1024) })
            addView(button("Busy main 3 s") { busyMain() })
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(tabRow); addView(screen); addView(buttons); addView(nativeButtons)
        })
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

    private fun open(s: Screen) {
        if (s == shown) return
        stopWatching()
        shown = s
        render()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) startWatching()
    }

    private fun startWatching() = when (shown) {
        Screen.SPEED -> watchSpeedScreen()
        Screen.CLIMATE -> watchClimate()
        Screen.NATIVE -> watchNative()
    }

    private fun stopWatching() {
        props?.unsubscribePropertyEvents(gearCallback)
        props?.unsubscribePropertyEvents(speedCallback)
        props?.unsubscribePropertyEvents(climateCallback)
        props?.unsubscribePropertyEvents(viaMain)
        ownProps?.unsubscribePropertyEvents(viaOwn)
    }

    // ---------------------------------------------------------------- Speed screen

    private fun watchSpeedScreen() {
        val props = props ?: return

        // Gear: CAR_POWERTRAIN is granted at install, so a null config means the car lacks it.
        if (props.getCarPropertyConfig(GEAR) == null) {
            gear = "not on this car"
            show("gear: not on this car")
        } else {
            props.subscribePropertyEvents(GEAR, gearCallback)
        }

        // Speed: CAR_SPEED is dangerous, so the driver decides at runtime (Episode 10).
        if (checkSelfPermission(Car.PERMISSION_SPEED) == PackageManager.PERMISSION_GRANTED) {
            watchSpeed()
        } else if (!askedForSpeed) {
            askedForSpeed = true
            askForSpeed.launch(Car.PERMISSION_SPEED)
        }

        // Model and trim never change: read them once, off the main thread (Episodes 8 and 9).
        if (!readInfo) {
            readInfo = true
            thread {
                model = read(MODEL, 0)
                show("model: $model")
                trim = read(TRIM, 0)
                show("trim: $trim")
            }
        }
    }

    private fun watchSpeed() {
        val props = props ?: return
        if (shown != Screen.SPEED) return
        // With the permission granted, a null config has one meaning left.
        if (props.getCarPropertyConfig(SPEED) == null) {
            speed = "not on this car"
            show("speed: not on this car")
            return
        }
        props.subscribePropertyEvents(SPEED, CarPropertyManager.SENSOR_RATE_NORMAL, speedCallback)
    }

    // ---------------------------------------------------------------- Climate screen

    private fun watchClimate() {
        val props = props ?: return
        // A signature permission is never asked for: the signing key decides at install.
        if (checkSelfPermission(Car.PERMISSION_CONTROL_CAR_CLIMATE) != PackageManager.PERMISSION_GRANTED) {
            fan = "locked"
            show("fan: locked (not signed with the platform key)")
            return
        }
        if (props.getCarPropertyConfig(FAN) == null) {
            fan = "not on this car"
            show("fan: not on this car")
            return
        }
        // Episode 9: watch the power property too, because a car may skip the status event.
        props.subscribePropertyEvents(POWER, climateCallback)
        props.subscribePropertyEvents(FAN, climateCallback)
    }

    // A get throws instead of returning a bad value: one catch per answer from the car.
    private fun readFan() = thread {
        show("get: " + read(FAN, DRIVER))
    }

    // The same read, pointed at the test property: the lab's only way to an internal error.
    private fun readFaultTest() = thread {
        // Car.PERMISSION_VENDOR_EXTENSION is a system API, so the permission's name is spelled out.
        val allowed = checkSelfPermission(VENDOR_PERMISSION) == PackageManager.PERMISSION_GRANTED
        show("test get: " + if (allowed) read(FAULT_TEST, 0) else "locked")
    }

    // A set is only a request (Episodes 8 and 9). It can be refused now, or fail later.
    private fun setFan(level: Int) = thread {
        try {
            props?.setIntProperty(FAN, DRIVER, level)
            show("set $level: sent")
        } catch (e: PropertyNotAvailableAndRetryException) {
            show("set $level: try again")
        } catch (e: PropertyNotAvailableException) {
            Log.i(TAG, "set threw $e")
            show("set $level: unavailable (" + PropertyNotAvailableErrorCode.toString(e.detailedErrorCode) + ")")
        } catch (e: CarInternalErrorException) {
            show("set $level: car fault")
        }
    }

    // ---------------------------------------------------------------- Native screen

    private fun watchNative() {
        countNative()
        val props = props ?: return
        // The app's usual Car was created with no Handler, so its events reach the main thread first,
        // then this executor. A second Car gets its own Handler thread.
        if (ownCar == null) {
            ownCar = Car.createCar(this, Handler(carEvents.looper), Car.CAR_WAIT_TIMEOUT_DO_NOT_WAIT) { car, ready ->
                ownProps = if (ready) car.getCarManager(Car.PROPERTY_SERVICE) as CarPropertyManager else null
                if (ready && shown == Screen.NATIVE) subscribeOwn()
            }
        } else {
            subscribeOwn()
        }
        props.subscribePropertyEvents(listOf(gearSubscription()), background, viaMain)
    }

    private fun subscribeOwn() {
        ownProps?.subscribePropertyEvents(listOf(gearSubscription()), background, viaOwn)
    }

    private fun gearSubscription() = android.car.hardware.property.Subscription.Builder(GEAR).build()

    // What this all-Kotlin app carries: native libraries in the APK, in its memory, and its threads.
    private fun countNative() = thread {
        val inApk = ZipFile(applicationInfo.sourceDir).use { zip ->
            zip.entries().asSequence().count { it.name.startsWith("lib/") && it.name.endsWith(".so") }
        }
        val loaded = File("/proc/self/maps").readLines()
            .mapNotNull { line -> line.split(' ').lastOrNull()?.takeIf { it.endsWith(".so") } }
            .toSortedSet()
        val names = File("/proc/self/task").listFiles().orEmpty()
            .map { File(it, "comm").readText().trim() }.sorted()
        val binder = names.filter { it.startsWith("binder:") }
        Log.i(TAG, "native: libraries in the APK: $inApk")
        Log.i(TAG, "native: libraries loaded: ${loaded.size}")
        for (lib in loaded) if (lib.contains(Regex("/lib(binder|binder_ndk|android_runtime|art)\\.so$"))) Log.i(TAG, "native: loaded $lib")
        Log.i(TAG, "native: threads: ${names.size}, Binder threads: ${binder.size}")
        for (t in binder) Log.i(TAG, "native: thread $t")
        Log.i(TAG, "native: uid ${Process.myUid()}, pid ${Process.myPid()}")
        nativeReport = "Native libraries in the APK: $inApk\nNative libraries loaded: ${loaded.size}\n" +
            "Threads named binder: ${binder.size}\nuid: ${Process.myUid()}"
        show("counted")
    }

    // One broadcast that nobody receives, carrying a byte array: it still crosses Binder to Android.
    private fun send(bytes: Int) = thread {
        val label = if (bytes >= 1024 * 1024) "${bytes / 1024 / 1024} MB" else "${bytes / 1024} KB"
        try {
            sendBroadcast(Intent("com.ch3tanz.cockpitlab.NOBODY").setPackage(packageName)
                .putExtra("blob", ByteArray(bytes)))
            show("send $label: sent")
        } catch (e: RuntimeException) {
            Log.i(TAG, "send $label threw", e)
            // The full message ("data parcel size … bytes") is in the log line above; the screen keeps one line.
            show("send $label: ${(e.cause ?: e).javaClass.simpleName}")
        }
    }

    // Blocks the main thread on purpose, as a slow onCreate or a heavy draw would.
    private fun busyMain() {
        Log.i(TAG, "main thread busy for 3 s")
        Thread.sleep(3000)
        show("main thread free")
    }

    // ---------------------------------------------------------------- every screen

    private fun read(id: Int, area: Int): String {
        val props = props ?: return "?"
        if (props.getCarPropertyConfig(id) == null) return "not on this car"
        repeat(3) { // the car said "retry", so ask a few times, then stop
            try {
                return props.getProperty<Any>(id, area).value.toString()
            } catch (e: PropertyNotAvailableAndRetryException) {
                Thread.sleep(500)
            } catch (e: PropertyNotAvailableException) {
                Log.i(TAG, "get threw $e")
                return "unavailable (" + PropertyNotAvailableErrorCode.toString(e.detailedErrorCode) + ")"
            } catch (e: CarInternalErrorException) {
                Log.i(TAG, "get threw $e")
                return "car fault"
            }
        }
        return "not ready"
    }

    // Episode 11: what the wrong calls throw. A property this car lacks, a wrong area, a wrong type:
    // all IllegalArgumentException. Bugs to fix, not states to catch, so this writes to the log only.
    private fun probe() = thread {
        val props = props ?: return@thread
        fun p(name: String, call: () -> Any?) =
            try { Log.i(TAG, "probe $name -> ${call()}") }
            catch (e: Exception) { Log.i(TAG, "probe $name -> ${e.javaClass.simpleName}: ${e.message}") }
        Log.i(TAG, "probe sdk=${android.os.Build.VERSION.SDK_INT} targetSdk=${applicationInfo.targetSdkVersion}")
        p("config INFO_MODEL_TRIM") { props.getCarPropertyConfig(TRIM) }
        p("get INFO_MODEL_TRIM") { props.getProperty<String>(TRIM, 0).value }
        p("isPropertyAvailable INFO_MODEL_TRIM") { props.isPropertyAvailable(TRIM, 0) }
        p("config INFO_MODEL") { props.getCarPropertyConfig(MODEL)?.let { "id=${it.propertyId}" } }
        p("get INFO_MODEL") { props.getProperty<String>(MODEL, 0).let { "status=${it.propertyStatus} value=${it.value}" } }
        p("getIntProperty GEAR_SELECTION area 1") { props.getIntProperty(GEAR, 1) }
        p("getFloatProperty GEAR_SELECTION area 0") { props.getFloatProperty(GEAR, 0) }
        p("getIntProperty GEAR_SELECTION area 0") { VehicleGear.toString(props.getIntProperty(GEAR, 0)) }
        Log.i(TAG, "probe done")
    }

    private fun screenFrom(intent: Intent?) = when (intent?.getStringExtra("screen")) {
        "speed" -> Screen.SPEED
        "climate" -> Screen.CLIMATE
        "native" -> Screen.NATIVE
        else -> null
    }

    // Lets a script press the tabs and the buttons (see the top of this file).
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        screenFrom(intent)?.let { open(it) }
        when (intent.getStringExtra("do")) {
            "read" -> { open(Screen.CLIMATE); readFan() }
            "set" -> { open(Screen.CLIMATE); setFan(5) }
            "fault" -> { open(Screen.CLIMATE); readFaultTest() }
            "probe" -> probe()
            "count" -> { open(Screen.NATIVE); countNative() }
            "send500k" -> send(500 * 1024)
            "send2mb" -> send(2 * 1024 * 1024)
            "busy" -> busyMain()
        }
    }

    override fun onStop() {
        stopWatching()
        super.onStop()
    }

    override fun onDestroy() {
        car?.disconnect()
        ownCar?.disconnect()
        carEvents.quitSafely()
        background.shutdown()
        super.onDestroy()
    }

    private fun show(line: String) {
        Log.i(TAG, line)
        last = line
        runOnUiThread { render() }
    }

    private fun render() {
        screen.text = when (shown) {
            Screen.SPEED -> "Gear: $gear\nSpeed: $speed\nModel: $model\nTrim: $trim"
            Screen.CLIMATE -> "Climate: $power\nFan: $fan\n\n$last"
            Screen.NATIVE -> "$nativeReport\n\n$last"
        }
        screen.textSize = if (shown == Screen.NATIVE) 30f else 40f
        buttons.visibility = if (shown == Screen.CLIMATE) View.VISIBLE else View.GONE
        nativeButtons.visibility = if (shown == Screen.NATIVE) View.VISIBLE else View.GONE
        for ((s, tab) in tabs) {
            val on = s == shown
            tab.typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            tab.paintFlags = if (on) tab.paintFlags or Paint.UNDERLINE_TEXT_FLAG
                             else tab.paintFlags and Paint.UNDERLINE_TEXT_FLAG.inv()
            tab.alpha = if (on) 1f else 0.5f
        }
    }
}
