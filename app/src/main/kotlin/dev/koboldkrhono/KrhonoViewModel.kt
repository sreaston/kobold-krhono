package dev.koboldkrhono

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.koboldkrhono.ble.ChronoClient
import dev.koboldkrhono.core.CsvShot
import dev.koboldkrhono.core.ShotReport
import dev.koboldkrhono.core.shotsToCsv
import dev.koboldkrhono.data.Session
import dev.koboldkrhono.data.SessionStore
import dev.koboldkrhono.data.Settings
import dev.koboldkrhono.data.SettingsStore
import dev.koboldkrhono.data.Shot
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** @property sessions newest first. @property currentId the session new shots join, if any. */
data class History(val sessions: List<Session> = emptyList(), val currentId: Long? = null) {
    val current get() = sessions.firstOrNull { it.id == currentId }
}

class KrhonoViewModel(app: Application) : AndroidViewModel(app) {
    private val settingsStore = SettingsStore(app)
    private val store = SessionStore(app)

    // One at a time and in order, and not tied to the screen, so closing the app cannot drop a write.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val writes = CoroutineScope(Dispatchers.IO.limitedParallelism(1))

    private val _settings = MutableStateFlow(settingsStore.load())
    val settings: StateFlow<Settings> = _settings
    private val _history = MutableStateFlow(History())
    val history: StateFlow<History> = _history

    private val client = ChronoClient(app, settingsStore, ::onShot)
    val connection = client.connection

    init {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { store.load() }
            _history.update { h ->
                val lastShot = saved.firstOrNull()?.shots?.lastOrNull()?.timeMillis ?: 0
                val resume = saved.firstOrNull()?.id
                    .takeIf { System.currentTimeMillis() - lastShot in 0..RESUME_WITHIN_MS }
                History(h.sessions + saved, h.currentId ?: resume)
            }
        }
    }

    fun connect() = client.connect()
    fun select(address: String) = client.select(address)
    fun disconnect() = client.disconnect()

    fun onShot(report: ShotReport) {
        val now = System.currentTimeMillis()
        val session = _history.value.current ?: startSession(now)
        val shot = Shot((session.shots.lastOrNull()?.number ?: 0) + 1, now, report.velocityMps, report.rawRateOfFire)
        replace(session.copy(shots = session.shots + shot))
        writes.launch { store.saveShot(session.id, shot) }
    }

    private fun startSession(now: Long): Session {
        val name = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(now))
        val session = Session(now, name, _settings.value.bbMassGrams)
        _history.update { History(listOf(session) + it.sessions, session.id) }
        writes.launch { store.saveSession(session) }
        return session
    }

    /** The next shot opens a fresh session, so empty ones never pile up. */
    fun newSession() = _history.update { it.copy(currentId = null) }

    fun toggleExcluded(session: Session, shot: Shot) {
        val changed = shot.copy(excluded = !shot.excluded)
        replace(session.copy(shots = session.shots.map { if (it.number == shot.number) changed else it }))
        writes.launch { store.saveShot(session.id, changed) }
    }

    /** Sets the weight for new sessions, and corrects the current one if [correctCurrent]. */
    fun setBbMass(grams: Double, correctCurrent: Boolean) {
        setSettings(_settings.value.copy(bbMassGrams = grams))
        if (correctCurrent) _history.value.current?.let { edit(it.copy(bbMassGrams = grams)) } else newSession()
    }

    fun rename(session: Session, name: String) = edit(session.copy(name = name))

    private fun edit(session: Session) {
        replace(session)
        writes.launch { store.saveSession(session) }
    }

    fun delete(session: Session) {
        _history.update { h ->
            History(h.sessions.filterNot { it.id == session.id }, h.currentId.takeIf { it != session.id })
        }
        writes.launch { store.deleteSession(session.id) }
    }

    fun setSettings(settings: Settings) {
        _settings.value = settings
        settingsStore.save(settings)
    }

    fun csv(session: Session): String = shotsToCsv(
        session.name, session.bbMassGrams,
        session.shots.map { CsvShot(it.timeMillis, it.velocityMps, it.rawRateOfFire, it.excluded) },
    )

    private fun replace(session: Session) =
        _history.update { h -> h.copy(sessions = h.sessions.map { if (it.id == session.id) session else it }) }

    override fun onCleared() = client.disconnect()

    private companion object {
        const val RESUME_WITHIN_MS = 30 * 60 * 1000L
    }
}
