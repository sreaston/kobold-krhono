package dev.koboldkrhono

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ApplicationProvider
import dev.koboldkrhono.ble.Connection
import dev.koboldkrhono.core.ShotReport
import dev.koboldkrhono.data.Session
import dev.koboldkrhono.data.SessionStore
import dev.koboldkrhono.data.Settings
import dev.koboldkrhono.data.Shot
import dev.koboldkrhono.ui.Actions
import androidx.compose.foundation.layout.Column
import dev.koboldkrhono.data.Leash
import dev.koboldkrhono.ui.MAX_HEAP
import dev.koboldkrhono.ui.Warren
import dev.koboldkrhono.ui.chest
import dev.koboldkrhono.ui.gossip
import dev.koboldkrhono.ui.heap
import dev.koboldkrhono.ui.walkerArt
import kotlin.random.Random
import dev.koboldkrhono.ui.Kobold
import dev.koboldkrhono.ui.KoboldArt
import dev.koboldkrhono.ui.Note
import dev.koboldkrhono.ui.koboldFor
import dev.koboldkrhono.ui.KrhonoApp
import dev.koboldkrhono.ui.KrhonoTheme
import dev.koboldkrhono.ui.WeightForm
import androidx.compose.material3.Surface
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val PHONE = "w411dp-h891dp-xhdpi"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = PHONE)
class AppTest {
    @get:Rule val compose = createComposeRule()

    private val velocities = listOf(100.2, 99.4, 101.1, 100.6, 98.9, 100.3, 99.8, 101.4, 100.0, 72.4, 99.6, 100.7)
    private val session = Session(
        1_760_000_000_000, "Indoor range", 0.25,
        velocities.mapIndexed { i, v -> Shot(i + 1, 1_760_000_000_000 + i * 2000, v, excluded = v < 80) },
    )
    private val history = History(listOf(session), session.id)
    private val connected = Connection.Connected("AC6000BT-000000")

    private fun show(connection: Connection = connected, history: History = this.history, actions: Actions = Actions(), settings: Settings = Settings()) =
        compose.setContent { KrhonoTheme(settings.daylight) { KrhonoApp(connection, history, settings, actions) } }

    /** Pictures land in app/build/screens for looking over by eye. */
    private fun picture(name: String) {
        if (compose.mainClock.autoAdvance) compose.waitForIdle()
        val view = (compose.onRoot().fetchSemanticsNode().root as ViewRootForTest).view
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test @Config(qualifiers = "w411dp-h1900dp-xhdpi")
    fun `live screen shows deviation and time to target`() {
        show()
        // Sample SD of the 11 counted shots is 2.446 fps. The population figure would read 2.3.
        compose.onNodeWithText("2.4").assertIsDisplayed()
        compose.onNodeWithText("11 of 12").assertIsDisplayed()
        compose.onNodeWithContentDescription("time to target").assertIsDisplayed()
        picture("live")
    }

    @Test @Config(qualifiers = "w411dp-h1900dp-xhdpi")
    fun `daylight theme`() {
        show(settings = Settings(daylight = true))
        picture("live-daylight")
    }

    @Test fun `first run offers to connect`() {
        var asked = false
        show(Connection.Off(), History(), Actions(connect = { asked = true }))
        picture("first-run")
        compose.onNodeWithContentDescription("Connect").performClick()
        assertTrue(asked)
    }

    @Test fun `changing weight offers a new session or a correction`() {
        var result: Pair<Double, Boolean>? = null
        // Tested without its dialog: Robolectric never settles with a text field inside one.
        compose.setContent {
            KrhonoTheme { Surface { WeightForm(0.25, hasShots = true, onDismiss = {}) { g, c -> result = g to c } } }
        }
        compose.onNodeWithText("0.28").performClick()
        picture("weight")
        compose.onNodeWithContentDescription("Correct").performClick()
        assertEquals(0.28 to true, result)
    }

    @Test fun `sessions can be opened`() {
        show()
        compose.onNodeWithText("Sessions").performClick()
        picture("sessions")
        compose.onNodeWithText("Indoor range").performClick()
        compose.onNodeWithContentDescription("Export").assertIsDisplayed()
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Include shot 10 again"))
        picture("session")
    }

    @Test fun `settings reject bad distances and keep good ones`() {
        var settings by mutableStateOf(Settings())
        compose.setContent {
            KrhonoTheme { KrhonoApp(connected, history, settings, Actions(setSettings = { settings = it })) }
        }
        compose.onNodeWithText("Settings").performClick()
        picture("settings")
        val field = compose.onNode(hasSetTextAction() and hasText("Distances", substring = true))
        field.performTextReplacement("90, x")
        assertEquals(listOf(50, 100, 150, 200), settings.distancesFt)
        field.performTextReplacement("90, 60")
        assertEquals(listOf(60, 90), settings.distancesFt)
        compose.onNodeWithText("m/s, metres").performClick()
        compose.onNodeWithText("15, 30, 45, 60").assertIsDisplayed()
    }

    @Test fun `kobolds react to what is happening`() {
        fun shots(n: Int) = session.copy(shots = session.shots.take(n))
        assertEquals(Kobold.Asleep, koboldFor(Connection.Off(), null))
        assertEquals(Kobold.Worried, koboldFor(Connection.Off("Nothing found"), null))
        assertEquals(Kobold.Ready, koboldFor(connected, null))
        assertTrue(koboldFor(connected, shots(1)) != koboldFor(connected, shots(2)))
    }

    @Test @Config(qualifiers = "w411dp-h1900dp-xhdpi")
    fun `every kobold lines up`() {
        compose.setContent {
            KrhonoTheme { Surface { Column { Kobold.entries.forEach { Note(it.name); KoboldArt(it) } } } }
        }
        picture("kobolds")
        Kobold.entries.forEach { k ->
            assertEquals("$k is ragged", 1, k.art.lines().map { it.length }.distinct().size)
            assertTrue("$k is not ASCII", k.art.all { it == '\n' || it in ' '..'~' })
        }
    }

    @Test fun `thieves take letters only off the leash and give them back`() {
        val titles = listOf("time to target", "the hoard", "leash")
        fun warren(leash: Leash) = Warren(leash, Random(1)).apply { titles.forEach(::enter) }
        for (leash in listOf(Leash.Short, Leash.Long)) {
            val calm = warren(leash).apply { repeat(9) { steal() } }
            assertEquals(titles, titles.map(calm::shown))
        }
        val wild = warren(Leash.None).apply { repeat(9) { steal() } }
        val robbed = titles.filter { wild.loot(it) != null }
        assertEquals(Warren.MAX_THEFTS, robbed.size)
        robbed.forEach {
            assertEquals(it.length, wild.shown(it).length)
            wild.caught(it)
            assertEquals(it, wild.shown(it))
        }
    }

    @Test fun `gossip tells the truth`() {
        fun after(vararg v: Double) =
            gossip(session.copy(shots = v.mapIndexed { i, x -> Shot(i + 1, 0, x) }), Settings(imperial = false))
        assertTrue("First" in after(100.0))
        assertTrue("fastest" in after(100.0, 101.0))
        assertTrue("slowest" in after(100.0, 99.0))
        assertTrue("0.5 m/s over" in after(100.0, 102.0, 101.5))
        assertTrue("Right on average" in after(100.0, 102.0, 101.0))
        assertTrue("smells wrong" in after(100.0, 101.0, 100.5, 100.2, 72.0))
    }

    @Test fun `heaps and chests hold together`() {
        for (n in listOf(0, 1, 2, 9, 78, 5000)) {
            assertEquals(minOf(n, MAX_HEAP), heap(n).count { it == 'o' })
            assertEquals(1, heap(n).lines().map { it.length }.distinct().size)
            assertEquals(1, chest(n).lines().map { it.length }.distinct().size)
        }
        for (right in listOf(true, false)) for (loot in listOf(null, 'x')) {
            assertEquals(listOf(8), walkerArt(right, true, loot).lines().map { it.length }.distinct())
        }
    }

    @Test @Config(qualifiers = "w411dp-h1900dp-xhdpi")
    fun `a fresh shot flies down the alley`() {
        compose.mainClock.autoAdvance = false
        val now = System.currentTimeMillis()
        val flying = session.copy(shots = session.shots + Shot(13, now - 600, 100.0))
        show(history = History(listOf(flying), flying.id), settings = Settings(leash = Leash.None))
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        picture("live-flying")
    }

    @Test @Config(qualifiers = "w360dp-h2400dp-xhdpi", fontScale = 1.5f)
    fun `many distances and large text still fit`() {
        show(settings = Settings(distancesFt = listOf(25, 50, 75, 100, 125, 150, 200)))
        compose.onNodeWithText("200 ft").assertIsDisplayed()
        picture("live-large-text")
    }

    @Test fun `an empty hoard says so`() {
        show(history = History())
        compose.onNodeWithText("Sessions").performClick()
        compose.onNodeWithText("No sessions yet", substring = true).assertIsDisplayed()
        picture("empty")
    }

    @Test fun `store survives reopening and edits keep shots`() {
        val store = SessionStore(ApplicationProvider.getApplicationContext())
        store.saveSession(session)
        session.shots.forEach { store.saveShot(session.id, it) }
        store.saveSession(session.copy(name = "Renamed"))
        store.close()
        val reopened = SessionStore(ApplicationProvider.getApplicationContext())
        assertEquals(listOf(session.copy(name = "Renamed")), reopened.load())
        reopened.deleteSession(session.id)
        assertTrue(reopened.load().isEmpty())
        reopened.close()
    }

    @Test fun `model groups shots into sessions`() {
        val model = KrhonoViewModel(ApplicationProvider.getApplicationContext())
        assertNull(model.history.value.current)
        model.onShot(ShotReport(100.0, 0))
        model.onShot(ShotReport(102.0, 0))
        val first = model.history.value.current!!
        assertEquals(listOf(1, 2), first.shots.map { it.number })
        model.toggleExcluded(first, first.shots[1])
        assertEquals(1, model.history.value.current!!.stats!!.count)
        model.newSession()
        assertNull(model.history.value.current)
        assertEquals(1, model.history.value.sessions.size)
    }
}
