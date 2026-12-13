package io.github.gccammelli.meowstache

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import io.github.gccammelli.meowstache.ui.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Litter-Robot 5 beta on screen: an account signed in to the cloud (not the demo) whose robot is the sample from
 * [Lr5Test]. Nothing here reaches the network: the account has no sign-in token, so every call stops before a request.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Lr5ScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val messages = mutableListOf<String>()
    private var saved: Pair<String, String>? = null
    private val platform = object : PlatformUi {
        override val appId = "test"
        override val appVersion = "1.2.1-lr5-test"
        override val buildNumber = 1
        override fun openUrl(url: String) = Unit
        override fun toast(message: String) { messages += message }
        override fun shareFile(mime: String, name: String, text: String) = Unit
        override fun saveFile(suggestedName: String, text: String, done: (Throwable?) -> Unit) { saved = suggestedName to text; done(null) }
        override fun openFile(done: (Result<String>?) -> Unit) = done(null)
        override fun scheduleAlerts() = Unit
        override fun notifyNew(alerts: List<PetAlert>) = Unit
    }
    private class Settings : KeyValue {
        private val data = mutableMapOf<String, Any>()
        override fun getString(key: String) = data[key] as? String
        override fun putString(key: String, value: String?) { if (value == null) data.remove(key) else data[key] = value }
        override fun getBoolean(key: String, default: Boolean) = data[key] as? Boolean ?: default
        override fun putBoolean(key: String, value: Boolean) { data[key] = value }
        override fun getInt(key: String, default: Int) = data[key] as? Int ?: default
        override fun putInt(key: String, value: Int) { data[key] = value }
        override fun getStringSet(key: String) = (data[key] as? Set<*>)?.filterIsInstance<String>()?.toSet().orEmpty()
        override fun putStringSet(key: String, value: Set<String>) { data[key] = value }
        override fun clear() = data.clear()
    }
    private val noSecrets = object : SecretStore {
        override fun get(key: String): String? = null
        override fun set(key: String, value: String?) = Unit
        override fun clear() = Unit
    }
    private fun field(name: String) = Repo::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val prefs get() = field("prefs").get(Repo) as KeyValue
    private var apiBefore: Api? = null
    private val robot get() = Repo.state.value.robots.first()

    @Before fun signedInWithALitterRobot5() {
        // Repo is one object for every test class in this sandbox, and it keeps the storage of whoever started it first.
        apiBefore = field("api").get(Repo) as Api?
        Repo.init(PlatformStorage(Settings(), Settings(), noSecrets, object : AppFiles {
            override fun read(name: String): String? = null
            override fun write(name: String, text: String) = Unit
            override fun delete(name: String) = Unit
        }))
        field("api").set(Repo, Api(Settings(), noSecrets))
        Repo.setMode(false)
        prefs.putBoolean("demo", false)
        Repo.updateLocal { LocalData() }
        Repo.setShowUnavailable(true)
        Lr5Log.clear()
        Repo.state.value = AppState(robots = listOf(Robot(lr5RobotJson(lr5Sample()))))
    }

    @After fun backToTheDemo() {
        Lr5Log.clear()
        Repo.startDemo()
        // Started by this class: left as not started, so the next class starts it with its own storage.
        field("api").set(Repo, apiBefore)
    }

    private fun show(title: String, content: @Composable (NavHostController) -> Unit) {
        compose.setContent { CompositionLocalProvider(LocalPlatform provides platform) { AppTheme { content(rememberNavController()) } } }
        compose.onAllNodesWithText(title).onFirst().assertIsDisplayed()
    }

    /** With LR5_EVIDENCE set, saves what's on screen (each window: the screen, then any dialog) under build/lr5-evidence. */
    private fun snap(name: String) = compose.runOnIdle {
        val dir = System.getenv("LR5_EVIDENCE")?.let { java.io.File(it).apply { mkdirs() } }
        android.view.inspector.WindowInspector.getGlobalWindowViews().filter { it.width > 0 && it.height > 0 }.forEachIndexed { i, view ->
            val shot = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(shot))
            dir?.let { java.io.File(it, "$name-$i.png").outputStream().use { out -> shot.compress(Bitmap.CompressFormat.PNG, 100, out) } }
        }
    }

    @Test fun theAccountScreenOffersTheDiagnosticsAndSaysWhatTheFileHolds() {
        show("Account") { AccountScreen(it) }
        compose.onNodeWithText("Litter-Robot 5 diagnostics").performScrollTo().assertIsDisplayed()
        snap("account")
        compose.onNodeWithText("Litter-Robot 5 diagnostics").performClick()
        compose.onNodeWithText("hasn't been tried on a real robot", substring = true).assertExists()
        compose.onNodeWithText("are replaced before the file is written", substring = true).assertExists()
        compose.onNodeWithText("It still contains visit times and weights", substring = true).assertExists()
        snap("diagnostics")
        compose.onNodeWithText("Save file").performClick()
        // No sign-in token in this test: the app says why there's no file instead of saving an empty one.
        compose.waitUntil(5000) { compose.waitForIdle(); messages.any { it.startsWith("Couldn't make the diagnostics:") } }
        assertNull(saved)
    }

    @Test fun theDemoAndLocalModeDoNotOfferIt() {
        prefs.putBoolean("demo", true)
        show("Account") { AccountScreen(it) }
        compose.onAllNodesWithText("Litter-Robot 5 diagnostics").assertCountEquals(0)
    }

    @Test fun theRobotReadsAsALitterRobot5AndItsFilterButtonSaysWhatItResets() {
        show("Litter-Robot 5") { RobotScreen(it, robot.serial) }
        compose.onAllNodesWithText("Ready").onFirst().assertExists()
        snap("robot")
        compose.onNodeWithText("Controls").performClick()
        snap("controls")
        compose.onNodeWithText("Replace Filter").performScrollTo().performClick()
        compose.onNodeWithText("This also resets the Litter-Robot 5's own filter counter.", substring = true).assertExists()
        compose.onNodeWithText("Cancel").performClick()
    }

    @Test fun firmwareIsShownAsInstalledNeverAsUpToDate() {
        show("Firmware Updates") { FirmwareScreen(it) }
        compose.waitUntil(5000) { compose.waitForIdle(); compose.onAllNodesWithText("Updates itself").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("Up to date").assertCountEquals(0)
        compose.onNodeWithText("Version: v2.5.6").assertExists()
        snap("firmware")
        compose.onNodeWithText("Firmware details").performClick()
        compose.onNodeWithText("Installed: ESP v2.5.6 / MCU v5.7.4 2904_106", substring = true).assertExists()
        compose.onNodeWithText("can't check for a newer version", substring = true).assertExists()
    }

    @Test fun whatTheLitterRobot5CannotDoIsRefusedWithAReasonAndNoRequest() = runBlocking<Unit> {
        assertEquals("Not available for the Litter-Robot 5 yet", Repo.command(robot, "hopperOn").exceptionOrNull()?.message)
        Lr5Log.snapshot().single().let { assertEquals("command hopperOn", it.path); assertNull(it.status); assertNotNull(it.note) }
        assertEquals("The LitterHopper can't be switched from Meowstache on a Litter-Robot 5 yet", Repo.toggleHopper(robot, removed = true).exceptionOrNull()?.message)
        assertEquals("The Litter-Robot 5 installs its updates by itself", Repo.triggerFirmwareUpdate(robot).exceptionOrNull()?.message)
        assertEquals("ESP v2.5.6 / MCU v5.7.4 2904_106\nThe Litter-Robot 5 installs updates by itself", Repo.latestFirmware(robot))
        // Things it can do go to the LR5 API, which this signed-out test stops at the door.
        assertTrue(Repo.command(robot, "cleanCycle").exceptionOrNull() is AuthException)
        assertTrue(Repo.rename(robot, "Robbie 2").exceptionOrNull() is AuthException)
        assertTrue(runCatching { Repo.lr5Diagnostics("v") }.exceptionOrNull() is AuthException)
        assertEquals(1, Lr5Log.snapshot().size)
        prefs.putBoolean("demo", true)
        assertEquals("Sign in with your Litter-Robot account first", runCatching { Repo.lr5Diagnostics("v") }.exceptionOrNull()?.message)
        assertEquals("Demo mode: there's no real robot to control", Repo.command(robot, "cleanCycle").exceptionOrNull()?.message)
    }
}
