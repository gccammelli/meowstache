package io.github.gccammelli.meowstache

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Regression tests for the upstream ESPHome firmware releases Meowstache's local mode supports.
 * LR4/2026.11.0 added the WasteSense settings numbers (with the Odor Control Delay maximum reduced
 * from 30 to 10 minutes) and, on the LR3 build, a Sleep switch, a three-option Cycle Delay select,
 * a waste-drawer cycle estimate and a raw Cat Sensor. Older firmware (the 2026.10.0 entity set the
 * in-app demo uses, and the LR3 alpha names) must keep mapping exactly as before.
 */
class UpstreamCompatibilityTest {

    // ---------- The generated contract of the tracked release ----------

    @Test fun contractCoversTheTrackedReleaseAndEveryEntityItAdded() {
        assertEquals("LR4/2026.11.0", UPSTREAM_LR4_TAG, "docs/upstream-lr4.md describes this release")
        val device = buildJsonObject {
            put("id", "upstream"); put("name", "Upstream LR4"); put("model", "Litter Robot 4"); put("sw", UPSTREAM_LR4_TAG)
            put("entities", JsonArray(UPSTREAM_LR4_ENTITIES.map { (_, id, name) -> buildJsonObject {
                put("entity_id", id); put("original_name", name)
            } }))
        }
        val robot = haRobot(device)
        val byName = UPSTREAM_LR4_ENTITIES.associate { (domain, id, name) -> "$domain|$name" to id }
        // Everything the release added (LR4 WasteSense build + the LR3 build's own controls) resolves to its role.
        listOf(
            "number.odor_control_delay" to "Odor Control Delay",
            "number.odor_control_sensitivity" to "Odor Control Sensitivity",
            "number.wastesense_timeout" to "WasteSense Timeout",
            "switch.sleep" to "Sleep",
            "select.cycle_delay" to "Cycle Delay",
            "sensor.waste_drawer_cycles" to "Waste Drawer Cycles",
            "button.reset_waste_drawer" to "Reset Waste Drawer",
            "sensor.cat_sensor" to "Cat Sensor",
            "switch.night_light" to "Night Light",
            "switch.panel_lockout" to "Panel Lockout",
        ).forEach { (role, name) ->
            val id = byName.getValue("${role.substringBefore('.')}|$name")
            assertEquals(id, robot.roles[role], "$role did not resolve from $UPSTREAM_LR4_TAG")
        }
        // Nothing the previous release had was renamed away: the 2026.10.0 controls keep their roles.
        listOf("sensor.status", "number.clean_cycle_delay", "switch.power", "switch.control_panel_lockout",
            "switch.hopper", "switch.auto_cycle", "switch.odor_control", "switch.smart_cat_detection",
            "button.manual_cycle", "button.reset", "sensor.last_cat_weight", "sensor.waste_drawer_level",
        ).forEach { assertNotNull(robot.roles[it], "$it missing from $UPSTREAM_LR4_TAG") }
    }

    // ---------- LR4 WasteSense build (2026.11.0) ----------

    /** A robot whose entity ids equal their role keys, with the given states: for command-mapping tests. */
    private fun roleRobot(values: Map<String, String?>): JsonObject {
        val registry = HaRobot("id", "Robot", "Litter Robot 4", null, null, values.keys.associateWith { it }, emptyMap())
        return haRobotJson(registry, values.filterValues { it != null }.mapValues { buildJsonObject { put("state", it.value) } })
    }

    @Test fun wasteSenseNumbersReadTheirStatesAndSendTheirOwnCommands() {
        val r = Robot(roleRobot(mapOf(
            "sensor.status" to "Ready", "switch.odor_control" to "on",
            "number.odor_control_sensitivity" to "5", "number.wastesense_timeout" to "2", "number.odor_control_delay" to "1",
        )))
        assertTrue(r.has("number.odor_control_sensitivity") && r.has("number.wastesense_timeout") && r.has("number.odor_control_delay"))
        assertEquals("5", r.haState("number.odor_control_sensitivity"))
        assertEquals("2", r.haState("number.wastesense_timeout"))
        assertEquals("1", r.haState("number.odor_control_delay"))

        val sensitivity = haCommand(r, "setOdorControlSensitivity", """{"sensitivity": 8}""")
        assertEquals("number" to "set_value", sensitivity.first to sensitivity.second)
        assertEquals("number.odor_control_sensitivity", sensitivity.third.s("entity_id"))
        assertEquals(8.0, sensitivity.third.d("value"))
        val timeout = haCommand(r, "setWasteSenseTimeout", """{"timeout": 2.5}""")
        assertEquals("number" to "set_value", timeout.first to timeout.second)
        assertEquals("number.wastesense_timeout", timeout.third.s("entity_id"))
        assertEquals(2.5, timeout.third.d("value"))
        val delay = haCommand(r, "setOdorControlDelay", """{"delay": 10}""")
        assertEquals("number" to "set_value", delay.first to delay.second)
        assertEquals("number.odor_control_delay", delay.third.s("entity_id"))
        assertEquals(10.0, delay.third.d("value")) // the firmware's new maximum passes through unclamped by the app
        // Missing values are refused, not defaulted.
        assertFailsWith<ApiException> { haCommand(r, "setOdorControlSensitivity", null) }
    }

    @Test fun wasteSenseSlidersFollowTheFirmwareRangesIncludingTheReducedDelayMaximum() {
        // Odor Control Delay's firmware maximum was reduced from 30 to 10 minutes in this release.
        assertEquals(0f, ODOR_CONTROL_DELAY_RANGE.start); assertEquals(10f, ODOR_CONTROL_DELAY_RANGE.endInclusive)
        assertEquals(1f, ODOR_CONTROL_SENSITIVITY_RANGE.start); assertEquals(10f, ODOR_CONTROL_SENSITIVITY_RANGE.endInclusive)
        assertEquals(0.5f, WASTE_SENSE_TIMEOUT_RANGE.start); assertEquals(5f, WASTE_SENSE_TIMEOUT_RANGE.endInclusive)
        // The LR3's cycle-delay select offers exactly the firmware's three options.
        assertEquals(listOf(3, 7, 15), LR3_CYCLE_DELAY_OPTIONS)
    }

    @Test fun robotsWithoutTheWasteSenseBuildKeepRefusingItsCommandsExplicitly() = runTest {
        val robbie = LocalHa(FakeHomeAssistant()).load(nowMs() - 86_400_000L).robots.first() // the 2026.10.0-style demo build
        for (role in listOf("number.odor_control_sensitivity", "number.wastesense_timeout", "number.odor_control_delay"))
            assertFalse(robbie.has(role), role)
        for ((command, value) in listOf(
            "setOdorControlSensitivity" to """{"sensitivity": 5}""",
            "setWasteSenseTimeout" to """{"timeout": 2}""",
            "setOdorControlDelay" to """{"delay": 1}""",
            "resetWasteDrawer" to null,
        )) {
            val e = assertFailsWith<ApiException> { haCommand(robbie, command, value) }
            assertTrue(e.message!!.contains("firmware has no"), "$command: ${e.message}")
        }
        // Missing values are still refused, not defaulted.
        assertFailsWith<ApiException> { haCommand(robbie, "setWasteSenseTimeout", null) }
    }

    // ---------- Litter-Robot 3 build (2026.11.0) ----------

    /** A registry entity row, as Home Assistant lists it. */
    private fun e(id: String, name: String, disabled: Boolean = false) = buildJsonObject {
        put("entity_id", id); put("original_name", name); if (disabled) put("disabled_by", "integration")
    }

    @Test fun lr3SleepSwitchCycleDelaySelectAndDrawerCyclesMapAndCommand() {
        val dev = buildJsonObject {
            put("id", "lr3"); put("name", "Old Faithful"); put("model", "Litter Robot 3")
            put("entities", JsonArray(listOf(
                e("sensor.lr3_status", "Status"), e("select.lr3_cycle_delay", "Cycle Delay"), e("switch.lr3_sleep", "Sleep"),
                e("switch.lr3_night_light", "Night Light"), e("switch.lr3_panel_lockout", "Panel Lockout"),
                e("switch.lr3_power", "Power"), e("button.lr3_manual_cycle", "Manual Cycle"), e("button.lr3_reset", "Reset"),
                e("button.lr3_reset_waste_drawer", "Reset Waste Drawer"), e("sensor.lr3_waste_drawer_cycles", "Waste Drawer Cycles"),
                e("sensor.lr3_clean_cycles", "Clean Cycles"), e("binary_sensor.lr3_waste_drawer_full", "Waste Drawer Full"),
                e("sensor.lr3_cat_sensor", "Cat Sensor", disabled = true),
            )))
        }
        val registry = haRobot(dev)
        // The diagnostic Cat Sensor ships disabled: known, but never a live role.
        assertTrue("sensor.cat_sensor" in registry.hidden)
        assertNull(registry.roles["sensor.cat_sensor"])

        fun robot(states: Map<String, String>) = Robot(haRobotJson(registry, states.mapValues { buildJsonObject { put("state", it.value) } }))

        val asleep = robot(mapOf(
            "sensor.lr3_status" to "Ready", "switch.lr3_power" to "on", "switch.lr3_sleep" to "on",
            "select.lr3_cycle_delay" to "7 minutes", "sensor.lr3_waste_drawer_cycles" to "12",
        ))
        assertEquals("sensor.lr3_status", registry.roles["sensor.status"]) // the released LR3 names its status "Status"
        assertEquals("switch.lr3_sleep", asleep.raw.o("haEntities")!!.s("switch.sleep"))
        assertEquals("SLEEPING", asleep.raw.s("sleepStatus")) // the Sleep switch stands in for the missing "Sleeping" status
        assertEquals("Sleeping", asleep.status.first)
        assertEquals(7, asleep.waitMinutes) // "7 minutes" from the select, not the number default
        assertEquals(12, asleep.drawerCycles)
        assertEquals("button.lr3_reset_waste_drawer", haCommand(asleep, "resetWasteDrawer", null).let { c ->
            assertEquals("button" to "press", c.first to c.second); c.third.s("entity_id")
        })

        val awake = robot(mapOf("sensor.lr3_status" to "Ready", "switch.lr3_power" to "on", "switch.lr3_sleep" to "off"))
        assertNull(awake.raw.s("sleepStatus"))
        assertEquals("Ready", awake.status.first)

        for ((minutes, option) in listOf(3 to "3 minutes", 7 to "7 minutes", 15 to "15 minutes")) {
            val c = haCommand(asleep, "setClumpTime", """{"clumpTime": $minutes}""")
            assertEquals("select" to "select_option", c.first to c.second)
            assertEquals("select.lr3_cycle_delay", c.third.s("entity_id"))
            assertEquals(option, c.third.s("option"))
        }
        // A value the firmware's select doesn't offer is refused, never silently rounded.
        val refused = assertFailsWith<ApiException> { haCommand(asleep, "setClumpTime", """{"clumpTime": 10}""") }
        assertTrue(refused.message!!.contains("3, 7, 15"), refused.message)
        // A select state that isn't one of the options doesn't invent a wait time.
        assertEquals(7, robot(mapOf("select.lr3_cycle_delay" to "unknown")).waitMinutes)
    }

    @Test fun lr3AlphaCycleDelayNumberStillWorksUnchanged() {
        // Before the release, the LR3-dev alpha exposed "Cycle Delay" as a number; those robots keep working.
        val dev = buildJsonObject {
            put("id", "lr3a"); put("name", "Alpha"); put("model", "Litter Robot 3")
            put("entities", JsonArray(listOf(e("sensor.lr3a_robot_status", "Robot Status"), e("number.lr3a_cycle_delay", "Cycle Delay"))))
        }
        val registry = haRobot(dev)
        assertEquals("sensor.lr3a_robot_status", registry.roles["sensor.status"]) // the alpha's own status name
        assertEquals("number.lr3a_cycle_delay", registry.roles["number.clean_cycle_delay"])
        val r = Robot(haRobotJson(registry, mapOf(
            "number.lr3a_cycle_delay" to buildJsonObject { put("state", "15") },
            "sensor.lr3a_robot_status" to buildJsonObject { put("state", "Ready") },
        )))
        assertEquals(15, r.waitMinutes)
        val c = haCommand(r, "setClumpTime", """{"clumpTime": 7}""")
        assertEquals("number" to "set_value", c.first to c.second)
        assertEquals("number.lr3a_cycle_delay", c.third.s("entity_id"))
        assertEquals(7.0, c.third.d("value"))
    }

    @Test fun lr3OnlyStatusesRemainExplicitInsteadOfTurningIntoReady() {
        // The LR3 reports "Waste drawer full", "Pinch detected" and "Calibrating or provisioning" as its status.
        for (s in listOf("Waste drawer full", "Pinch detected", "Calibrating or provisioning")) {
            val r = Robot(roleRobot(mapOf("sensor.status" to s)))
            assertEquals(s, r.raw.s("robotStatus"), s)
            assertEquals(s, r.status.first, s)
        }
        // A sleeping LR4 keeps its existing mapping, and sleep never masks a drawer-full report.
        val sleeping = Robot(roleRobot(mapOf("sensor.status" to "Sleeping")))
        assertEquals("ROBOT_IDLE", sleeping.raw.s("robotStatus")); assertEquals("SLEEPING", sleeping.raw.s("sleepStatus"))
        assertEquals("Sleeping", sleeping.status.first)
        val fullAsleep = Robot(roleRobot(mapOf("sensor.status" to "Waste drawer full")))
        assertEquals("Waste drawer full", fullAsleep.status.first)
    }

    // ---------- Older firmware (the 2026.10.0 entity set) ----------

    @Test fun previousLr4ReleaseRobotsExposeNothingNewAndStayUnchanged() = runTest {
        val robbie = LocalHa(FakeHomeAssistant()).load(nowMs() - 86_400_000L).robots.first()
        for (role in listOf("switch.sleep", "select.cycle_delay", "number.odor_control_sensitivity",
            "number.wastesense_timeout", "number.odor_control_delay", "sensor.waste_drawer_cycles",
            "button.reset_waste_drawer", "sensor.cat_sensor"))
            assertFalse(robbie.has(role), role)
        assertNull(robbie.raw.s("sleepStatus"))
        assertNull(robbie.drawerCycles)
        assertEquals("Ready", robbie.status.first)
        assertEquals(7, robbie.waitMinutes)
        assertEquals(58.0, robbie.raw.d("DFILevelPercent")) // the drawer percentage stays a percentage
        // The number-based cycle delay still commands the same entity and value.
        val c = haCommand(robbie, "setClumpTime", """{"clumpTime": 15}""")
        assertEquals("number" to "set_value", c.first to c.second)
        assertEquals("number.litter_robot_4_clean_cycle_delay", c.third.s("entity_id"))
        assertEquals(15.0, c.third.d("value"))
    }
}
