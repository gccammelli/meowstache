package io.github.gccammelli.meowstache

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * LR4/2026.11.0: what the release's new entities do in Meowstache. Upstream renamed and removed nothing; it added
 * the WasteSense™ odor-control settings and the official Litter-Robot 3 packages (whose delay is a 3/7/15-minute
 * select, with a manual Sleep switch and a waste-drawer cycle estimate), and reduced "Odor Control Delay" to at
 * most 10 minutes. These tests pin how the app maps, reads and writes each of them.
 */
class UpstreamCompatibilityTest {

    /** The whole upstream entity inventory as one Home Assistant device, as the contract fixture names it. */
    private fun contractDevice() = buildJsonObject {
        put("id", "up"); put("name", "Upstream LR4"); put("model", "Litter Robot 4"); put("sw", UPSTREAM_LR4_TAG)
        put("entities", JsonArray(UPSTREAM_LR4_ENTITIES.map { (_, id, name) -> buildJsonObject {
            put("entity_id", id); put("original_name", name)
        } }))
    }

    /** A device named as Home Assistant names the firmware's entities: (domain, object id, firmware entity name). */
    private fun device(model: String, vararg entities: Triple<String, String, String>) = buildJsonObject {
        put("id", "dev"); put("name", "Robot"); put("model", model); put("sw", UPSTREAM_LR4_TAG)
        put("entities", JsonArray(entities.map { (d, o, n) -> buildJsonObject { put("entity_id", "$d.$o"); put("original_name", n) } }))
    }

    private fun states(vararg pairs: Pair<String, String>) =
        pairs.associate { it.first to buildJsonObject { put("state", it.second) } }

    @Test fun newUpstreamEntitiesMapToTheirOwnRolesWithoutStealingExistingOnes() {
        val r = haRobot(contractDevice())
        // The entities this release adds, all recognized.
        for (role in listOf("select.cycle_delay", "switch.sleep", "button.reset_waste_drawer", "sensor.waste_drawer_cycles",
            "number.odor_control_sensitivity", "number.wastesense_timeout", "number.odor_control_delay"))
            assertTrue(role in r.roles, "firmware $UPSTREAM_LR4_TAG entity for $role was not recognized")
        // None of them shadows an existing role: the plain Reset, Status, drawer level, hopper and delays keep their entities.
        assertEquals("button.upstream_reset_16", r.roles["button.reset"])
        // The firmware's "Factory Reset" must never claim the plain "Reset" role (it ends in "_reset"), whatever order the registry lists it in.
        assertEquals("button.upstream_factory_reset_13", r.roles["button.factory_reset"])
        assertEquals("sensor.upstream_status_66", r.roles["sensor.status"])
        assertEquals("sensor.upstream_waste_drawer_level_68", r.roles["sensor.waste_drawer_level"])
        assertEquals("sensor.upstream_clean_cycles_56", r.roles["sensor.clean_cycles"])
        assertEquals("switch.upstream_hopper_73", r.roles["switch.hopper"])
        assertEquals("number.upstream_clean_cycle_delay_18", r.roles["number.clean_cycle_delay"])
        // Nor the look-alikes: Sleep is not Sleep Override, Night Light switch is not the LR4 mode select.
        assertEquals("switch.upstream_sleep_80", r.roles["switch.sleep"])
        assertEquals("switch.upstream_sleep_override_81", r.roles["switch.sleep_override"])
        assertEquals("switch.upstream_night_light_75", r.roles["switch.night_light"])
        assertEquals("select.upstream_night_light_mode_28", r.roles["select.night_light_mode"])
        // Deferred on purpose: the LR3's raw cat-sensor diagnostic is not mapped into any role.
        assertFalse("sensor.cat_sensor" in r.roles)
    }

    @Test fun lr3CycleDelaySelectIsReadWriteAndTheOlderNumberStillWins() {
        // The official LR3 build: its delay is a select whose options are "3 minutes", "7 minutes" and "15 minutes".
        val lr3 = haRobot(device("Litter Robot 3",
            Triple("select", "lr3_cycle_delay", "Cycle Delay"), Triple("sensor", "lr3_status", "Status"),
            Triple("switch", "lr3_power", "Power"), Triple("switch", "lr3_sleep", "Sleep"),
            Triple("binary_sensor", "lr3_waste_drawer_full", "Waste Drawer Full"),
            Triple("sensor", "lr3_waste_drawer_cycles", "Waste Drawer Cycles"),
            Triple("button", "lr3_reset_waste_drawer", "Reset Waste Drawer")))
        val robot = Robot(haRobotJson(lr3, states(
            "select.lr3_cycle_delay" to "7 minutes", "sensor.lr3_status" to "Waste drawer full",
            "switch.lr3_power" to "on", "binary_sensor.lr3_waste_drawer_full" to "on", "sensor.lr3_waste_drawer_cycles" to "12")))
        assertEquals(7, robot.waitMinutes)
        // A full drawer is the red "Drawer Full" like on the LR4, not raw text and never silently "Ready".
        assertEquals("Drawer Full", robot.status.first)
        assertTrue(robot.isDrawerFull)
        assertEquals(0xFFE5534B, robot.status.second)
        // Writing goes to the select, with the option nearest the asked minutes (a tie goes to the shorter).
        val set = haCommand(robot, "setClumpTime", """{"clumpTime": 7}""")
        assertEquals(Triple("select", "select_option", "select.lr3_cycle_delay"), Triple(set.first, set.second, set.third.s("entity_id")))
        assertEquals("7 minutes", set.third.s("option"))
        assertEquals("3 minutes", haCommand(robot, "setClumpTime", """{"clumpTime": 5}""").third.s("option"))
        assertEquals("15 minutes", haCommand(robot, "setClumpTime", """{"clumpTime": 12}""").third.s("option"))
        // The LR3's drawer estimate resets through its own button; the sleep switch is a plain switch command.
        assertEquals(Triple("button", "press", "button.lr3_reset_waste_drawer"),
            haCommand(robot, "resetWasteDrawer", null).let { Triple(it.first, it.second, it.third.s("entity_id")) })
        assertEquals(Triple("switch", "turn_on", "switch.lr3_sleep"),
            haService(robot, "switch.sleep", "turn_on").let { Triple(it.first, it.second, it.third.s("entity_id")) })
        // The older LR3-dev build keeps its numeric delay, and where both exist the number is still preferred.
        val dev = Robot(haRobotJson(haRobot(device("Litter Robot 3", Triple("number", "lr3_cycle_delay", "Cycle Delay"))),
            states("number.lr3_cycle_delay" to "15")))
        assertEquals(15, dev.waitMinutes)
        assertEquals(Triple("number", "set_value", "number.lr3_cycle_delay"),
            haCommand(dev, "setClumpTime", """{"clumpTime": 15}""").let { Triple(it.first, it.second, it.third.s("entity_id")) })
        val both = Robot(haRobotJson(haRobot(contractDevice()), states(
            "number.upstream_clean_cycle_delay_18" to "25", "select.upstream_cycle_delay_26" to "7 minutes")))
        assertEquals(25, both.waitMinutes)
        assertEquals("number.upstream_clean_cycle_delay_18", haCommand(both, "setClumpTime", """{"clumpTime": 15}""").third.s("entity_id"))
        // On the mixed contract device the LR4 mode select still beats the LR3 night-light switch.
        assertEquals("AUTO", Robot(haRobotJson(haRobot(contractDevice()), states(
            "select.upstream_night_light_mode_28" to "Auto", "switch.upstream_night_light_75" to "on"))).nightLightMode)
    }

    @Test fun wasteSenseSettingsStayInsideTheFirmwareSRangesIncludingTheNewTenMinuteDelayMax() {
        // The WasteSense™ build of LR4/2026.11.0: sensitivity 1-10 (stock 5), timeout 0.5-5 min, delay 0-10 min (was 30).
        val r = haRobot(device("Litter Robot 4",
            Triple("switch", "w_odor_control", "Odor Control"), Triple("number", "w_sensitivity", "Odor Control Sensitivity"),
            Triple("number", "w_timeout", "WasteSense Timeout"), Triple("number", "w_delay", "Odor Control Delay")))
        val robot = Robot(haRobotJson(r, states(
            "switch.w_odor_control" to "on", "number.w_sensitivity" to "5", "number.w_timeout" to "2.0", "number.w_delay" to "1.0")))
        assertEquals("on", robot.haState("switch.odor_control"))
        assertEquals(Triple("number", "set_value", "number.w_sensitivity"),
            haCommand(robot, "setOdorSensitivity", """{"sensitivity": 8}""").let { Triple(it.first, it.second, it.third.s("entity_id")) })
        assertEquals("8.0", haCommand(robot, "setOdorSensitivity", """{"sensitivity": 8}""").third.s("value"))
        // Whatever the app is asked for, it only ever sends values the firmware accepts.
        assertEquals("10.0", haCommand(robot, "setOdorSensitivity", """{"sensitivity": 99}""").third.s("value"))
        assertEquals("1.0", haCommand(robot, "setOdorSensitivity", """{"sensitivity": 0}""").third.s("value"))
        assertEquals("5.0", haCommand(robot, "setWasteSenseTimeout", """{"timeout": 30}""").third.s("value"))
        assertEquals("0.5", haCommand(robot, "setWasteSenseTimeout", """{"timeout": 0}""").third.s("value"))
        assertEquals("10.0", haCommand(robot, "setOdorDelay", """{"delay": 30}""").third.s("value"))
        assertEquals("0.0", haCommand(robot, "setOdorDelay", """{"delay": -1}""").third.s("value"))
        // Missing values and robots without the WasteSense build fail explicitly rather than inventing an entity.
        assertTrue(assertFailsWith<ApiException> { haCommand(robot, "setOdorSensitivity", null) }.message!!.contains("Missing sensitivity"))
        val plain = Robot(haRobotJson(haRobot(device("Litter Robot 4", Triple("switch", "p_power", "Power"))), states()))
        assertTrue(assertFailsWith<ApiException> { haCommand(plain, "setOdorDelay", """{"delay": 1}""") }.message!!.contains("odor control delay"))
        assertTrue(assertFailsWith<ApiException> { haCommand(plain, "resetWasteDrawer", null) }.message!!.contains("reset waste drawer"))
    }

    @Test fun cycleDelayCommandFailsExplicitlyWhenTheRobotHasNeitherDelayEntity() {
        val plain = Robot(haRobotJson(haRobot(device("Litter Robot 4", Triple("switch", "n_power", "Power"))), states()))
        assertTrue(assertFailsWith<ApiException> { haCommand(plain, "setClumpTime", """{"clumpTime": 7}""") }.message!!.contains("clean cycle delay"))
    }
}
