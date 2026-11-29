package io.github.gccammelli.meowstache

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Regression tests for the upstream firmware release the app tracks (docs/upstream-lr4.md).
 * The workflow-generated [UPSTREAM_LR4_ENTITIES] inventory must keep sorting into Meowstache's
 * roles, and the entities the tracked release added must behave as the upstream source documents.
 */
class UpstreamCompatibilityTest {
    private val day = 86_400_000L

    /** A device whose entities are exactly the upstream inventory's, as the registry names them. */
    private fun upstreamDevice() = buildJsonObject {
        put("id", "upstream"); put("name", "Upstream LR4"); put("model", "Litter Robot 4"); put("sw", UPSTREAM_LR4_TAG)
        put("entities", JsonArray(UPSTREAM_LR4_ENTITIES.map { (_, id, name) -> buildJsonObject {
            put("entity_id", id); put("original_name", name)
        } }))
    }

    /** A Litter-Robot 3 on the tracked firmware: its entities, by the registry's original names. */
    private fun lr3Device(vararg entities: Pair<String, String>) = buildJsonObject {
        put("id", "lr3"); put("name", "Old Faithful"); put("model", "Litter Robot 3"); put("sw", UPSTREAM_LR4_TAG)
        put("entities", JsonArray(entities.map { (id, name) -> buildJsonObject {
            put("entity_id", id); put("original_name", name)
        } }))
    }

    private fun state(vararg pairs: Pair<String, String>) = buildJsonObject {
        pairs.forEach { (k, v) -> put(k, JsonPrimitive(v)) }
    }

    @Test fun upstreamInventoryStillMapsOntoMeowstacheRoles() {
        val robot = haRobot(upstreamDevice())
        // What the tracked release added: the WasteSense settings and the Litter-Robot 3 build's own controls.
        for (role in listOf(
            "switch.odor_control", "number.odor_control_delay", "number.odor_control_sensitivity", "number.wastesense_timeout",
            "select.cycle_delay", "switch.sleep", "sensor.waste_drawer_cycles", "button.reset_waste_drawer",
            "switch.night_light", "switch.panel_lockout",
        )) assertTrue(role in robot.roles, "firmware $UPSTREAM_LR4_TAG lost the $role entity")
        // The LR3 "Cat Sensor" diagnostic is deferred: its raw reading stays unmapped rather than guessed at.
        assertFalse("sensor.cat_sensor" in robot.roles, "the Cat Sensor diagnostic should stay explicit, not half-mapped")
        // The LR4's own controls keep their names, and the LR3 select does not shadow them.
        assertTrue("number.clean_cycle_delay" in robot.roles, "firmware $UPSTREAM_LR4_TAG renamed the LR4 cycle delay")
        for (day in listOf("sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday"))
            assertTrue("switch.${day}_sleep_schedule" in robot.roles && "time.${day}_sleep_time" in robot.roles,
                "firmware $UPSTREAM_LR4_TAG changed the sleep schedule entities")
        for (slot in 1..4) {
            val cat = robot.cats.getValue(slot)
            assertTrue(cat.weight != null && cat.visits != null && cat.entities.any { it.startsWith("number.") } &&
                cat.entities.any { it.startsWith("button.") }, "firmware $UPSTREAM_LR4_TAG changed cat tracker slot $slot")
        }
    }

    @Test fun lr3CycleDelaySelectMapsReadsAndWritesAndRefusesValuesItDoesNotOffer() {
        val robot = Robot(haRobotJson(haRobot(lr3Device(
            "select.lr3_cycle_delay" to "Cycle Delay",
            "switch.lr3_sleep" to "Sleep",
            "sensor.lr3_waste_drawer_cycles" to "Waste Drawer Cycles",
            "button.lr3_reset_waste_drawer" to "Reset Waste Drawer",
        )), mapOf(
            "select.lr3_cycle_delay" to state("state" to "7 minutes"),
            "switch.lr3_sleep" to state("state" to "on"),
            "sensor.lr3_waste_drawer_cycles" to state("state" to "12"),
        )))
        assertEquals(7, robot.waitMinutes) // the select's "7 minutes" becomes the robot's cycle delay
        assertEquals(12, robot.drawerCycles) // the LR3's cycles-since-full count
        assertEquals("on", robot.haState("switch.sleep"))
        assertEquals("select" to "select_option", haCommand(robot, "setClumpTime", """{"clumpTime":15}""").let { it.first to it.second })
        assertEquals("15 minutes", haCommand(robot, "setClumpTime", """{"clumpTime":15}""").third.s("option"))
        assertEquals("select.lr3_cycle_delay", haCommand(robot, "setClumpTime", """{"clumpTime":3}""").third.s("entity_id"))
        // A value the firmware's select doesn't offer is an error, never an invented option.
        assertTrue(assertFailsWith<ApiException> { haCommand(robot, "setClumpTime", """{"clumpTime":10}""") }
            .message!!.contains("3, 7 or 15"), "an unsupported cycle delay should be refused explicitly")
        assertEquals("button.lr3_reset_waste_drawer", haCommand(robot, "resetWasteDrawer", null).third.s("entity_id"))
        assertEquals("button" to "press", haCommand(robot, "resetWasteDrawer", null).let { it.first to it.second })
    }

    @Test fun olderLr3FirmwareKeepsItsCycleDelayNumber() {
        val robot = Robot(haRobotJson(haRobot(lr3Device(
            "sensor.lr3_robot_status" to "Robot Status",
            "number.lr3_cycle_delay" to "Cycle Delay",
        )), mapOf("number.lr3_cycle_delay" to state("state" to "15"))))
        assertEquals(15, robot.waitMinutes)
        val call = haCommand(robot, "setClumpTime", """{"clumpTime":7}""")
        assertEquals("number.lr3_cycle_delay" to "set_value", call.third.s("entity_id") to call.second)
        assertEquals("7", call.third.s("value"))
    }

    @Test fun wastesenseSettingsKeepTheFirmwareReportedRangeAndReachTheirOwnEntities() {
        val r = haRobot(buildJsonObject {
            put("id", "ws"); put("name", "WasteSense Robot"); put("model", "Litter Robot 4")
            put("entities", JsonArray(listOf(
                buildJsonObject { put("entity_id", "switch.ws_odor_control"); put("original_name", "Odor Control") },
                buildJsonObject { put("entity_id", "number.ws_odor_control_sensitivity"); put("original_name", "Odor Control Sensitivity") },
                buildJsonObject { put("entity_id", "number.ws_wastesense_timeout"); put("original_name", "WasteSense Timeout") },
                buildJsonObject { put("entity_id", "number.ws_odor_control_delay"); put("original_name", "Odor Control Delay") },
            )))
        })
        val robot = Robot(haRobotJson(r, mapOf(
            "switch.ws_odor_control" to state("state" to "on"),
            "number.ws_odor_control_sensitivity" to buildJsonObject {
                put("state", "5"); putJsonObject("attributes") { put("min", 1); put("max", 10); put("step", 1) }
            },
            // The 2026.11.0 firmware reduced this maximum from 30 to 10 minutes; the app follows what the robot reports.
            "number.ws_odor_control_delay" to buildJsonObject {
                put("state", "1"); putJsonObject("attributes") { put("min", 0); put("max", 10); put("step", 0.5) }
            },
        )))
        assertEquals(1.0 to 10.0, robot.haNumberRange("number.odor_control_sensitivity")!!.let { it.first to it.second })
        assertEquals(0.0 to 10.0, robot.haNumberRange("number.odor_control_delay")!!.let { it.first to it.second })
        assertEquals(0.5, robot.haNumberRange("number.odor_control_delay")!!.third)
        assertNull(robot.haNumberRange("number.wastesense_timeout")) // Home Assistant reported no range for it
        assertEquals("5", robot.haState("number.odor_control_sensitivity"))
        haCommand(robot, "setOdorSensitivity", """{"sensitivity": 8}""").let {
            assertEquals("number" to "set_value", it.first to it.second)
            assertEquals("number.ws_odor_control_sensitivity", it.third.s("entity_id"))
            assertEquals(8.0, it.third.d("value"))
        }
        haCommand(robot, "setOdorDelay", """{"minutes": 2.5}""").let {
            assertEquals("number.ws_odor_control_delay", it.third.s("entity_id"))
            assertEquals(2.5, it.third.d("value"))
        }
        haCommand(robot, "setWasteSenseTimeout", """{"minutes": 3}""").let {
            assertEquals("number" to "set_value", it.first to it.second)
            assertEquals("number.ws_wastesense_timeout", it.third.s("entity_id"))
            assertEquals(3.0, it.third.d("value"))
        }
        assertFailsWith<ApiException> { haCommand(robot, "setWasteSenseTimeout", null) } // a missing value stays an error
    }

    @Test fun demoWastesenseRoundTripsAndAFirmwareWithoutTheSensorSeesNothingOfIt() = runTest {
        val ha = LocalHa(FakeHomeAssistant())
        val robbie = ha.load(nowMs() - day).robots.first()
        assertTrue(robbie.has("switch.odor_control") && robbie.has("number.odor_control_sensitivity"))
        assertEquals(1.0 to 10.0, robbie.haNumberRange("number.odor_control_sensitivity")!!.let { it.first to it.second })
        assertEquals(0.0 to 10.0, robbie.haNumberRange("number.odor_control_delay")!!.let { it.first to it.second })
        assertEquals("5", robbie.haState("number.odor_control_sensitivity"))
        ha.command(robbie, "setOdorSensitivity", """{"sensitivity": 8}""")
        ha.command(robbie, "setOdorDelay", """{"minutes": 3.5}""")
        val after = ha.load(nowMs() - day).robots.first()
        assertEquals("8", after.haState("number.odor_control_sensitivity"))
        assertEquals("3.5", after.haState("number.odor_control_delay"))
        // Bobbie runs the firmware without the WasteSense sensor: no entities, no ranges, no settings.
        val bobbie = ha.load(nowMs() - day).robots.last()
        assertFalse(bobbie.has("switch.odor_control") || bobbie.has("number.odor_control_sensitivity"))
        assertNull(bobbie.haNumberRange("number.odor_control_delay"))
    }

    @Test fun upstreamStatusesStayExplicitRatherThanSilentlyBecomingReady() {
        // Firmware statuses the app doesn't model (the LR3's drawer-full state, calibration, unknown future ones).
        for (status in listOf("Waste drawer full", "Calibrating or provisioning", "Filter replacement in progress", "Unheard-of state")) {
            val robot = Robot(haRobotJson(haRobot(lr3Device("sensor.lr3_status" to "Status")), mapOf("sensor.lr3_status" to state("state" to status))))
            assertEquals(status, robot.raw.s("robotStatus"), "the $status status must stay explicit")
        }
    }
}
