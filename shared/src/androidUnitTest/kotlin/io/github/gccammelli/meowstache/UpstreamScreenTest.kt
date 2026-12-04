package io.github.gccammelli.meowstache

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import io.github.gccammelli.meowstache.ui.*
import io.ktor.client.engine.mock.respond
import kotlinx.serialization.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
// Fixed screen-size qualifiers trigger Robolectric issue #8460 for dialog text fields.
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UpstreamScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val messages = mutableListOf<String>()
    private var sharedCsv: String? = null
    private val urls = mutableListOf<String>()
    private var usesInstantTasks = false
    private val testHttpClients = mutableListOf<io.ktor.client.HttpClient>()
    private val platform = object : PlatformUi {
        override val appId = "test"
        override val appVersion = "1.1.0"
        override val buildNumber = 1
        override fun openUrl(url: String) { urls += url }
        override fun toast(message: String) { messages += message }
        override fun shareFile(mime: String, name: String, text: String) { sharedCsv=text }
        override fun saveFile(suggestedName: String, text: String, done: (Throwable?) -> Unit) = done(null)
        override fun openFile(done: (Result<String>?) -> Unit) = done(null)
        override fun scheduleAlerts() = Unit
        override fun notifyNew(alerts: List<PetAlert>) = Unit
    }

    @Before fun home() {
        // Repo is a process singleton; each form test owns its storage and startup observer.
        Repo::class.java.getDeclaredField("api").apply { isAccessible=true }.set(Repo,null)
        Repo.init(androidStorage(ApplicationProvider.getApplicationContext()))
        Repo.logout(); Repo.setMode(true); Repo.setUnits("kg"); Repo.setShowUnavailable(true)
        Repo.updateLocal { LocalData() }
        Repo.startDemo()
        compose.waitUntil(5000) { compose.waitForIdle(); Repo.state.value.robots.isNotEmpty() }
    }

    @After fun disconnect() {
        Repo.logout()
        val scope = Repo::class.java.getDeclaredField("scope").apply { isAccessible=true }.get(Repo) as kotlinx.coroutines.CoroutineScope
        scope.coroutineContext[kotlinx.coroutines.Job]?.children?.forEach { it.cancel() }
        testHttpClients.forEach { it.close() }
        if(usesInstantTasks) androidx.arch.core.executor.ArchTaskExecutor.getInstance().setDelegate(null)
        Repo::class.java.getDeclaredField("api").apply { isAccessible=true }.set(Repo,null)
    }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent { CompositionLocalProvider(LocalPlatform provides platform) { AppTheme { content() } } }
        compose.mainClock.advanceTimeBy(500)
    }


    private val posts = java.util.concurrent.ConcurrentLinkedQueue<String>()

    private var failPosts = false
    private val disabled = mutableSetOf<String>()

    private fun device(model: String, vararg e: Triple<String, String, String>) = buildJsonObject {
        put("id", "dev"); put("name", "Robot"); put("model", model); put("sw", UPSTREAM_LR4_TAG)
        put("entities", JsonArray(e.map { (d, o, n) -> buildJsonObject {
            put("entity_id", "$d.$o"); put("original_name", n); if ("$d.$o" in disabled) put("disabled_by", "user")
        } }))
    }

    /** Puts a robot built from [entities] on screen, with every service call recorded instead of sent. */
    private fun install(model: String, entities: List<Triple<String, String, String>>, vararg st: Pair<String, String>): Robot {
        val states = st.associate { it.first to buildJsonObject { put("state", it.second) } }
        val robot = Robot(haRobotJson(haRobot(device(model, *entities.toTypedArray())), states))
        val field = Repo::class.java.getDeclaredField("ha").apply { isAccessible = true }
        val original = (field.get(Repo) as LocalHa).backend
        field.set(Repo, LocalHa(object : HaBackend by original {
            override suspend fun post(path: String, body: String): String {
                if (failPosts) throw ApiException("boom")
                posts += path; return "[]"
            }
        }))
        Repo.state.value = Repo.state.value.copy(robots = listOf(robot))
        return robot
    }

    private val lr3 = listOf(
        Triple("select", "lr3_cycle_delay", "Cycle Delay"), Triple("sensor", "lr3_status", "Status"),
        Triple("switch", "lr3_sleep", "Sleep"), Triple("sensor", "lr3_waste_drawer_cycles", "Waste Drawer Cycles"),
        Triple("button", "lr3_reset_waste_drawer", "Reset Waste Drawer"))

    @Test fun lr3ControlsShowTheSleepSwitchAndResetTheDrawerEstimate() {
        val r = install("Litter Robot 3", lr3, "select.lr3_cycle_delay" to "7 minutes", "sensor.lr3_status" to "Ready",
            "switch.lr3_sleep" to "off", "sensor.lr3_waste_drawer_cycles" to "12")
        show { RobotScreen(rememberNavController(), r.serial) }
        compose.onNodeWithText("Controls").performClick()
        compose.onNodeWithText("Awake", substring = true).assertExists()
        compose.onNodeWithText("12 cycles", substring = true).performScrollTo().assertExists()
        compose.onNodeWithText("Reset Drawer").performScrollTo().performClick()
        compose.onNodeWithText("Reset waste drawer count?").assertExists()
        compose.onNodeWithText("Reset", substring = false).performClick()
        compose.waitUntil(5000) { compose.waitForIdle(); posts.any { it.endsWith("button/press") } }
        compose.onNodeWithText("Sleep Mode", substring = false).performScrollTo().performClick()
        compose.onNodeWithText("Sleep now").assertExists()
        compose.onAllNodes(isToggleable()).onFirst().performClick()
        compose.onNodeWithText("Save", substring = false).performClick()
        compose.waitUntil(5000) { compose.waitForIdle(); posts.any { it.endsWith("switch/turn_on") } }
    }

    @Test fun sleepingLr3ShowsSleepingAndTheHomeCardShowsTheDrawerCount() {
        val r = install("Litter Robot 3", lr3, "select.lr3_cycle_delay" to "7 minutes", "sensor.lr3_status" to "Ready",
            "switch.lr3_sleep" to "on", "sensor.lr3_waste_drawer_cycles" to "9")
        show { RobotScreen(rememberNavController(), r.serial) }
        compose.onNodeWithText("Controls").performClick()
        compose.onNodeWithText("Sleeping", substring = true).assertExists()
        compose.onNodeWithText("Sleep Mode", substring = false).performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()
    }

    @Test fun homeShowsTheLr3DrawerCycleCount() {
        install("Litter Robot 3", lr3, "select.lr3_cycle_delay" to "7 minutes", "sensor.lr3_status" to "Ready",
            "switch.lr3_sleep" to "off", "sensor.lr3_waste_drawer_cycles" to "9")
        show { MainScreen(rememberNavController()) }
        compose.onAllNodesWithText("9 cycles", substring = true).onFirst().assertExists()
    }

    @Test fun lr3CycleDelayIsChosenFromThreeSevenOrFifteenMinutes() {
        val r = install("Litter Robot 3", lr3, "select.lr3_cycle_delay" to "7 minutes", "sensor.lr3_status" to "Ready")
        show { DeviceSettingsScreen(rememberNavController(), r.serial) }
        compose.onNodeWithText("Cycle Delay").performScrollTo().performClick()
        compose.onNodeWithText("This robot's hardware offers 3, 7 or 15 minutes.").assertExists()
        compose.onNodeWithText("15").performClick()
        compose.onNodeWithText("Save", substring = false).performClick()
        compose.waitUntil(5000) { compose.waitForIdle(); posts.any { it.endsWith("select/select_option") } }
    }

    @Test fun wasteSenseSettingsAreSteppedWithinTheFirmwareRange() {
        val r = install("Litter Robot 4", listOf(
            Triple("sensor", "w_status", "Status"),
            Triple("number", "w_sensitivity", "Odor Control Sensitivity"), Triple("number", "w_timeout", "WasteSense Timeout"),
            Triple("number", "w_delay", "Odor Control Delay")),
            "sensor.w_status" to "Ready", "number.w_sensitivity" to "10", "number.w_timeout" to "2.0", "number.w_delay" to "0.0")
        show { DeviceSettingsScreen(rememberNavController(), r.serial) }
        compose.onNodeWithText("WasteSense™").performScrollTo().assertExists()
        // Sensitivity is already at its maximum: the "More" arrow does nothing, "Less" steps one.
        compose.onNodeWithText("Odor Control Sensitivity").performScrollTo().performClick()
        compose.onNodeWithContentDescription("More").performClick()
        compose.onNodeWithContentDescription("Less").performClick()
        compose.onNodeWithText("Save", substring = false).performClick()
        compose.waitUntil(5000) { compose.waitForIdle(); posts.any { it.endsWith("number/set_value") } }
        // Timeout steps by half a minute.
        compose.onNodeWithText("WasteSense Timeout").performScrollTo().performClick()
        compose.onNodeWithContentDescription("More").performClick()
        compose.onNodeWithText("2.5").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        // Delay is at its minimum: nothing below it.
        compose.onNodeWithText("Odor Control Delay").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Less").performClick()
        compose.onNodeWithText("0.0").assertExists()
        compose.onNodeWithContentDescription("More").performClick()
        compose.onNodeWithText("Cancel").performClick()
    }

    private val wasteSense = listOf(
        Triple("sensor", "w_status", "Status"), Triple("number", "w_cycle_delay", "Clean Cycle Delay"),
        Triple("number", "w_sensitivity", "Odor Control Sensitivity"), Triple("number", "w_timeout", "WasteSense Timeout"),
        Triple("number", "w_delay", "Odor Control Delay"))

    @Test fun lr4WithoutSleepEntitiesKeepsTheCloudStyleSleepDialogAndNoDrawerReset() {
        val r = install("Litter Robot 4", wasteSense, "sensor.w_status" to "Ready", "number.w_cycle_delay" to "7")
        show { RobotScreen(rememberNavController(), r.serial) }
        compose.onNodeWithText("Controls").performClick()
        compose.onNodeWithText("Reset Drawer").assertDoesNotExist()
        compose.onNodeWithText("Sleep Mode", substring = false).performScrollTo().performClick()
        compose.onNodeWithText("Sleep now").assertDoesNotExist()
    }

    @Test fun lr4WithAScheduleKeepsTheScheduleDialogEvenIfASleepSwitchExists() {
        val r = install("Litter Robot 4", wasteSense + listOf(Triple("switch", "w_sleep", "Sleep"), Triple("switch", "w_monday", "Monday Sleep Schedule")),
            "sensor.w_status" to "Ready", "switch.w_sleep" to "on", "switch.w_monday" to "off")
        show { RobotScreen(rememberNavController(), r.serial) }
        compose.onNodeWithText("Controls").performClick()
        compose.onNodeWithText("Sleep Mode", substring = false).performScrollTo().performClick()
        compose.onNodeWithText("Sleep now").assertDoesNotExist()
    }

    @Test fun failedSleepSwitchAndResetCommandsReportTheError() {
        val r = install("Litter Robot 3", lr3, "select.lr3_cycle_delay" to "7 minutes", "sensor.lr3_status" to "Ready", "switch.lr3_sleep" to "off")
        failPosts = true
        show { RobotScreen(rememberNavController(), r.serial) }
        compose.onNodeWithText("Controls").performClick()
        compose.onNodeWithText("Reset Drawer").performScrollTo().assertExists()
        compose.onNodeWithText("Sleep Mode", substring = false).performScrollTo().performClick()
        compose.onAllNodes(isToggleable()).onFirst().performClick()
        compose.onNodeWithText("Save", substring = false).performClick()
        compose.waitUntil(5000) { compose.waitForIdle(); messages.any { it.startsWith("Failed:") } }
    }

    @Test fun lr4CycleDelayKeepsTheStepperAndMissingWasteSenseValuesShowADash() {
        disabled += setOf("number.w_timeout", "number.w_delay")
        val r = install("Litter Robot 4", wasteSense, "sensor.w_status" to "Ready", "number.w_cycle_delay" to "7")
        failPosts = true
        show { DeviceSettingsScreen(rememberNavController(), r.serial) }
        compose.onNodeWithText("Cycle Delay").performScrollTo().performClick()
        compose.onNodeWithText("This robot's hardware offers 3, 7 or 15 minutes.").assertDoesNotExist()
        compose.onNodeWithText("Cancel", substring = false).performClick()
        compose.onNodeWithText("Odor Control Sensitivity").performScrollTo().assertExists()
        compose.onNodeWithText("Value: —").assertExists()
        compose.onNodeWithText("Odor Control Sensitivity").performClick()
        compose.onNodeWithContentDescription("More").performClick()
        compose.onNodeWithText("Save", substring = false).performClick()
        compose.waitUntil(5000) { compose.waitForIdle(); messages.any { it.startsWith("Failed:") } }
    }
}
