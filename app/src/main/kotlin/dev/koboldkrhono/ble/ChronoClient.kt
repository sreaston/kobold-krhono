package dev.koboldkrhono.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import dev.koboldkrhono.core.ChronoLink
import dev.koboldkrhono.core.LinkEvent
import dev.koboldkrhono.core.PairingKey
import dev.koboldkrhono.core.ShotReport
import dev.koboldkrhono.data.SettingsStore
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class FoundDevice(val name: String, val address: String)

sealed interface Connection {
    data class Off(val message: String? = null) : Connection
    data class Scanning(val found: List<FoundDevice> = emptyList()) : Connection
    data class Connecting(val name: String, val needsButtonPress: Boolean = false) : Connection
    data class Connected(val name: String) : Connection
}

/**
 * Finds and talks to the chronograph. Everything here runs on the main thread.
 *
 * It writes only the hello frame, and only to [WRITE]. The unit also exposes a firmware-update
 * characteristic (f7bf3564-...) that can brick it; nothing may ever write there.
 */
@SuppressLint("MissingPermission") // The UI asks for permissions before calling connect().
class ChronoClient(
    private val context: Context,
    private val settings: SettingsStore,
    private val onShot: (ShotReport) -> Unit,
) {
    private val _connection = MutableStateFlow<Connection>(Connection.Off())
    val connection: StateFlow<Connection> = _connection

    private val main = Handler(Looper.getMainLooper())
    private val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter

    private class Candidate(val device: BluetoothDevice, val name: String, val key: PairingKey?)

    private val candidates = LinkedHashMap<String, Candidate>()
    private var scanning = false
    private var gatt: BluetoothGatt? = null
    private var target: Candidate? = null
    private var link: ChronoLink? = null
    private var retriesLeft = 0

    /** Scans, joining the last used unit by itself. Any other must be picked with [select]. */
    fun connect() {
        close()
        candidates.clear()
        val scanner = adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner
            ?: return off("Turn on Bluetooth, then try again.")
        _connection.value = Connection.Scanning()
        val fast = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanning = true
        try {
            // The unit does not advertise its service, so there is nothing to filter on but the name.
            scanner.startScan(null, fast, scanCallback)
        } catch (_: SecurityException) {
            scanning = false
            return off("Bluetooth permission is needed to find the chronograph.")
        }
        main.postDelayed(scanTimeout, SCAN_MS)
    }

    fun select(address: String) {
        val candidate = candidates[address] ?: return
        stopScan()
        retriesLeft = 2
        open(candidate)
    }

    fun disconnect() {
        close()
        _connection.value = Connection.Off()
    }

    private val scanTimeout = Runnable {
        // Leave the picker up if there is something to pick.
        if (candidates.isEmpty()) {
            stopScan()
            val location = if (Build.VERSION.SDK_INT <= 30) " Android also needs Location switched on." else ""
            off("No chronograph found. Check that it is on and that no other app is connected to it.$location")
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (!scanning) return
            val record = result.scanRecord ?: return
            val name = record.deviceName?.trim { it <= ' ' } ?: return
            if (!name.startsWith(NAME_PREFIX, ignoreCase = true)) return
            val address = result.device.address
            if (address in candidates) return

            val data = record.manufacturerSpecificData
            val key = if (data != null && data.size() > 0) {
                data.valueAt(0)?.let(PairingKey::fromManufacturerData)
            } else null
            candidates[address] = Candidate(result.device, name, key)
            _connection.value = Connection.Scanning(candidates.map { FoundDevice(it.value.name, it.key) })
            if (address == settings.lastDevice) select(address)
        }

        override fun onScanFailed(errorCode: Int) {
            scanning = false
            main.removeCallbacks(scanTimeout)
            off("Bluetooth scan failed (error $errorCode). Wait a moment and try again.")
        }
    }

    private fun open(candidate: Candidate) {
        target = candidate
        link = ChronoLink(listOfNotNull(candidate.key, settings.key(candidate.device.address)))
        _connection.value = Connection.Connecting(candidate.name)
        gatt = candidate.device.connectGatt(
            context, false, gattCallback, BluetoothDevice.TRANSPORT_LE, BluetoothDevice.PHY_LE_1M_MASK, main,
        )
        main.postDelayed(setupTimeout, SETUP_MS)
    }

    private val setupTimeout = Runnable { fail("The chronograph did not answer. Try again.") }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (g !== gatt) return
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                if (!g.discoverServices()) fail("Could not read the chronograph's services.")
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                onDropped()
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (g !== gatt) return
            val notify = g.getService(NOTIFY_SERVICE)?.getCharacteristic(NOTIFY)
            val descriptor = notify?.getDescriptor(CLIENT_CONFIG)
            if (descriptor == null || g.getService(WRITE_SERVICE)?.getCharacteristic(WRITE) == null) {
                return fail("This device does not speak the AC6000 protocol.")
            }
            if (!g.setCharacteristicNotification(notify, true) || !g.enable(descriptor)) {
                fail("Could not subscribe to shots.")
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (g !== gatt) return
            if (status != BluetoothGatt.GATT_SUCCESS) return fail("Could not subscribe to shots.")
            main.removeCallbacks(setupTimeout)
            // The vendor app also pauses about this long before its first command.
            main.postDelayed({ if (g === gatt) link?.let { sendHello(it.hello()) } }, 500)
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray,
        ) = onBytes(g, value)

        @Deprecated("Android 12 and older deliver notifications here")
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33) onBytes(g, characteristic.value ?: return)
        }
    }

    private fun onBytes(g: BluetoothGatt, bytes: ByteArray) {
        val candidate = target
        if (g !== gatt || candidate == null) return
        for (event in link?.onBytes(bytes).orEmpty()) when (event) {
            is LinkEvent.Ready -> {
                main.removeCallbacks(helloTimeout)
                settings.saveKey(candidate.device.address, event.key)
                settings.lastDevice = candidate.device.address
                _connection.value = Connection.Connected(candidate.name)
            }
            is LinkEvent.Shot -> onShot(event.report)
            LinkEvent.PoweredOff -> {
                close()
                return off("The chronograph switched off.")
            }
        }
    }

    private fun sendHello(frame: ByteArray) {
        val g = gatt ?: return
        val characteristic = g.getService(WRITE_SERVICE)?.getCharacteristic(WRITE) ?: return
        if (link?.needsButtonPress == true) {
            _connection.value = Connection.Connecting(target?.name.orEmpty(), needsButtonPress = true)
        }
        g.write(characteristic, frame)
        main.postDelayed(helloTimeout, HELLO_MS)
    }

    private val helloTimeout = Runnable { link?.onHelloTimeout()?.let(::sendHello) }

    private fun onDropped() {
        val candidate = target
        val wasConnected = _connection.value is Connection.Connected
        close()
        when {
            wasConnected -> connect() // Probably out of range: look for it again.
            candidate != null && retriesLeft-- > 0 -> main.postDelayed({ open(candidate) }, 600)
            else -> off("Could not connect to the chronograph. Try again.")
        }
    }

    private fun fail(message: String) {
        close()
        off(message)
    }

    private fun off(message: String) {
        _connection.value = Connection.Off(message)
    }

    private fun stopScan() {
        main.removeCallbacks(scanTimeout)
        if (!scanning) return
        scanning = false
        try {
            adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: SecurityException) {
            // Permission was revoked mid-scan, which ends the scan anyway.
        }
    }

    private fun close() {
        stopScan()
        main.removeCallbacksAndMessages(null)
        gatt?.let {
            it.disconnect()
            it.close()
        }
        gatt = null
        link = null
    }

    private fun BluetoothGatt.enable(descriptor: BluetoothGattDescriptor): Boolean {
        val on = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        if (Build.VERSION.SDK_INT >= 33) return writeDescriptor(descriptor, on) == BluetoothStatusCodes.SUCCESS
        @Suppress("DEPRECATION")
        return descriptor.setValue(on) && writeDescriptor(descriptor)
    }

    private fun BluetoothGatt.write(characteristic: BluetoothGattCharacteristic, bytes: ByteArray) {
        check(characteristic.uuid == WRITE)
        val withResponse = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        if (Build.VERSION.SDK_INT >= 33) {
            writeCharacteristic(characteristic, bytes, withResponse)
        } else {
            @Suppress("DEPRECATION")
            run {
                characteristic.writeType = withResponse
                characteristic.value = bytes
                writeCharacteristic(characteristic)
            }
        }
    }

    private companion object {
        const val NAME_PREFIX = "AC6000"
        const val SCAN_MS = 30_000L
        const val SETUP_MS = 35_000L
        const val HELLO_MS = 3_000L

        val NOTIFY_SERVICE: UUID = UUID.fromString("5cde0c3d-7b1d-4352-94bb-02269c9f42b5")
        val NOTIFY: UUID = UUID.fromString("3337e46e-f79e-4ff5-9a49-77c36d170c62")
        val WRITE_SERVICE: UUID = UUID.fromString("53c47fe1-6c22-4ea6-99c7-7b6325ec75b9")
        val WRITE: UUID = UUID.fromString("9c6aa1ee-b4b9-44a1-ba45-1558c9109b4c")
        val CLIENT_CONFIG: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
