package dev.koboldkrhono

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.koboldkrhono.ble.Connection
import dev.koboldkrhono.data.Session
import dev.koboldkrhono.ui.Actions
import dev.koboldkrhono.ui.KrhonoApp
import dev.koboldkrhono.ui.KrhonoTheme

class MainActivity : ComponentActivity() {
    private val model: KrhonoViewModel by viewModels()
    private var exportId: Long? = null

    private val permissions =
        if (Build.VERSION.SDK_INT >= 31) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        }

    private val askPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasPermissions()) {
            model.connect()
        } else {
            toast("Allow Bluetooth access in Android's settings for this app, then try again.")
        }
    }

    private val createCsv = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val session = model.history.value.sessions.firstOrNull { it.id == exportId }
        if (uri == null || session == null) return@registerForActivityResult
        val saved = runCatching {
            contentResolver.openOutputStream(uri, "wt")!!.use { it.write(model.csv(session).toByteArray()) }
        }
        toast(if (saved.isSuccess) "Session exported" else "Could not write the file")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        exportId = savedInstanceState?.getLong(EXPORT_ID)
        val actions = Actions(
            connect = { if (hasPermissions()) model.connect() else askPermissions.launch(permissions) },
            select = model::select,
            disconnect = model::disconnect,
            newSession = model::newSession,
            setBbMass = model::setBbMass,
            toggleExcluded = model::toggleExcluded,
            rename = model::rename,
            delete = model::delete,
            export = ::export,
            setSettings = model::setSettings,
        )
        setContent {
            val connection by model.connection.collectAsStateWithLifecycle()
            val history by model.history.collectAsStateWithLifecycle()
            val settings by model.settings.collectAsStateWithLifecycle()

            // A sleeping phone would miss shots, so stay awake while connected.
            val connected = connection is Connection.Connected
            LaunchedEffect(connected) {
                val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                if (connected) window.addFlags(flag) else window.clearFlags(flag)
            }
            // Match the status bar's icons to the app's own colours, not the system's.
            LaunchedEffect(settings.daylight) {
                val clear = Color.TRANSPARENT
                val bars = if (settings.daylight) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear)
                enableEdgeToEdge(bars, bars)
            }
            KrhonoTheme(settings.daylight) { KrhonoApp(connection, history, settings, actions) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        exportId?.let { outState.putLong(EXPORT_ID, it) }
    }

    private fun export(session: Session) {
        exportId = session.id
        createCsv.launch(session.name.replace(Regex("[^\\w-]+"), "-").trim('-') + ".csv")
    }

    // Android 11 and older only need fine location; coarse merely has to be asked for alongside it.
    private fun hasPermissions() = permissions
        .filter { it != Manifest.permission.ACCESS_COARSE_LOCATION }
        .all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private companion object {
        const val EXPORT_ID = "export_id"
    }
}
