package io.github.gccammelli.meowstache

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LocalModeTest {
    private val day = 86_400_000L

    @Test fun demoEndpointsRejectUnknownEntitiesAndUnsupportedRegistryCommands() = runTest {
        val demo=FakeHomeAssistant()
        assertFailsWith<ApiException> { demo.get("/api/not-supported") }
        assertFailsWith<ApiException> { demo.get("/api/states/sensor.missing") }
        assertFailsWith<ApiException> { demo.post("/api/services/switch/turn_on","""{"entity_id":"switch.missing"}""") }
        assertFailsWith<ApiException> { demo.ws(listOf(buildJsonObject { put("type","not-supported") })) }
        assertFailsWith<ApiException> { demo.ws(listOf(buildJsonObject { put("type","config/entity_registry/update"); put("entity_id","missing") })) }
        val template=json.parseToJsonElement(demo.post("/api/template","{}")).jsonArray
        assertEquals(2,template.size)
        assertTrue(template.all { it.jsonObject.getValue("entities").jsonArray.isNotEmpty() })
        assertEquals(setOf("Robbie","Bobbie"),template.map { it.jsonObject.s("name") }.toSet())
    }

    @Test fun demoHistoryUsesTheDefaultDayWindowAndSkipsUnknownRequestedEntities() = runTest {
        val now=nowMs(); val demo=FakeHomeAssistant(now)
        val start=now-2*day
        val path="/api/history/period/${kotlin.time.Instant.fromEpochMilliseconds(start)}?filter_entity_id=sensor.litter_robot_4_status,unknown"
        val history=json.parseToJsonElement(demo.get(path)).jsonArray
        assertEquals(1,history.size)
        val rows=history.single().jsonArray.map { it.jsonObject }
        assertTrue(rows.isNotEmpty()); assertEquals("sensor.litter_robot_4_status",rows.first().s("entity_id"))
        assertTrue(rows.all { parseTs(it.s("last_changed")!!)!! in start..start+day })
        assertTrue(rows.zipWithNext().all { (a,b) -> a.s("state")!=b.s("state") })
        assertTrue(json.parseToJsonElement(demo.get("/api/history/period/invalid?filter_entity_id=unknown")).jsonArray.isEmpty())
    }

    @Test
    fun currentUpstreamFirmwareStillMapsToMeowstache() {
        val device = buildJsonObject {
            put("id", "upstream"); put("name", "Upstream LR4"); put("model", "Litter Robot 4"); put("sw", UPSTREAM_LR4_TAG)
            put("entities", JsonArray(UPSTREAM_LR4_ENTITIES.map { (_, id, name) -> buildJsonObject {
                put("entity_id", id); put("original_name", name)
            } }))
        }
        val robot = haRobot(device)
        val required = setOf(
            "sensor.status", "sensor.last_cat_weight", "sensor.waste_drawer_level", "sensor.litter_level",
            "switch.power", "number.clean_cycle_delay", "button.manual_cycle", "button.reset",
            "sensor.clean_cycles", "sensor.hopper_status", "sensor.fault", "sensor.power_type",
            "binary_sensor.waste_drawer_full", "binary_sensor.sleeping", "binary_sensor.hopper_empty",
            "switch.control_panel_lockout", "switch.hopper", "select.night_light_mode",
            "select.night_light_brightness", "select.panel_brightness", "button.replace_filter", "button.empty_litter",
            "switch.smart_cat_detection", "switch.auto_cycle", "switch.odor_control", "switch.sleep_override",
        )
        assertEquals(emptySet(), required - robot.roles.keys, "firmware $UPSTREAM_LR4_TAG renamed required entities")
        for (day in listOf("sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday")) {
            assertTrue("switch.${day}_sleep_schedule" in robot.roles && "time.${day}_sleep_time" in robot.roles &&
                "time.${day}_wake_time" in robot.roles, "firmware $UPSTREAM_LR4_TAG changed sleep schedule entities")
        }
        for (slot in 1..4) {
            val cat = robot.cats.getValue(slot)
            assertTrue(cat.weight != null && cat.visits != null && cat.entities.any { it.startsWith("number.") } &&
                cat.entities.any { it.startsWith("button.") }, "firmware $UPSTREAM_LR4_TAG changed cat tracker slot $slot")
        }
    }

    /** Entity ids as a real Home Assistant named the mock firmware's (second robot: "_2"). */
    private val robot2 = buildJsonObject {
        put("id", "dev2"); put("name", "Bobbie"); put("model", "Litter Robot 4"); put("sw", "2026.10.0 (ESPHome 2026.9.1)")
        put("entities", JsonArray(listOf(
            "sensor.litter_robot_4_status_2", "sensor.litter_robot_4_hopper_status_2", "sensor.litter_robot_4_last_cat_weight_2",
            "switch.litter_robot_4_hopper_2", "switch.litter_robot_4_power_2", "sensor.litter_robot_4_power_type_2",
            "button.litter_robot_4_reset_2", "button.litter_robot_4_cat_1_tracker_reset_2", "number.litter_robot_4_set_cat_1_weight_2",
            "sensor.litter_robot_4_cat_1_weight_2", "sensor.litter_robot_4_cat_1_visits_2", "switch.litter_robot_4_monday_sleep_schedule_2",
        ).map(::JsonPrimitive)))
    }

    @Test
    fun entitiesGetTheirRoles() {
        val r = haRobot(robot2)
        assertEquals("sensor.litter_robot_4_status_2", r.roles["sensor.status"])
        assertEquals("sensor.litter_robot_4_hopper_status_2", r.roles["sensor.hopper_status"])
        assertEquals("switch.litter_robot_4_hopper_2", r.roles["switch.hopper"])
        assertEquals("button.litter_robot_4_reset_2", r.roles["button.reset"]) // not the cat tracker's reset
        assertEquals("switch.litter_robot_4_monday_sleep_schedule_2", r.roles["switch.monday_sleep_schedule"])
        val cat = r.cats.getValue(1)
        assertEquals("sensor.litter_robot_4_cat_1_weight_2" to "sensor.litter_robot_4_cat_1_visits_2", cat.weight to cat.visits)
        assertEquals(4, cat.entities.size) // + set weight, tracker reset
    }

    @Test
    fun catNamesComeFromTheRenamedEntities() {
        assertEquals("Mochi", haCatName("Mochi Weight", "Robbie", 1))
        assertEquals("Cat 3", haCatName("Robbie Cat 3 Weight", "Robbie", 3))
        assertEquals("Cat 2", haCatName(null, "Robbie", 2))
        assertEquals("ha-mr-whiskers", haPetId("Mr. Whiskers"))
    }

    @Test
    fun historyBecomesActivityAndReadings() {
        val t = 1_700_000_000_000L
        val status = listOf(HaPoint(t, "Ready"), HaPoint(t + 1000, "Cat detected"), HaPoint(t + 60_000, "Waiting to cycle"),
            HaPoint(t + 480_000, "Clean cycle in progress"), HaPoint(t + 630_000, "Ready"), HaPoint(t + 700_000, "Ready"))
        val weight = listOf(HaPoint(t - day, "11.2"), HaPoint(t + 40_000, "5.2"), HaPoint(t + 50_000, "unavailable"), HaPoint(t + 90_000, "5.2"))
        val acts = haActs(status, weight, listOf(HaPoint(t, "off"), HaPoint(t + 640_000, "on")), "kg")
        assertEquals(listOf("DFIFullFlagOn", "robotCycleStatusIdle", "robotCycleStatusDump", "catWeight", "robotStatusCatDetect"), acts.map { it.value })
        assertEquals("11.46", acts.single { it.value == "catWeight" }.actionValue) // kg → lb, the gap isn't a new weighing

        // Visits counter: +1 is a visit (weighed just before), a reset to 0 or an outage isn't.
        val visits = listOf(HaPoint(t - day, "4"), HaPoint(t + 40_100, "5"), HaPoint(t + 50_000, "unavailable"), HaPoint(t + 90_000, "5"), HaPoint(t + 2 * day, "0"))
        assertEquals(listOf(Reading(t + 40_000, 11.46)), haCatReadings(visits, weight, "kg"))
    }

    @Test
    fun commandsBecomeServiceCalls() {
        val r = Robot(haRobotJson(haRobot(robot2), emptyMap()))
        val (domain, service, data) = haCommand(r, "powerOff", null)
        assertEquals(Triple("switch", "turn_off", "switch.litter_robot_4_power_2"), Triple(domain, service, data.s("entity_id")))
        assertEquals("switch.litter_robot_4_hopper_2", haCommand(r, "hopperOn", null).third.s("entity_id"))
        assertFailsWith<ApiException> { haCommand(r, "keyPadLockOutOn", null) } // this robot has no lockout switch
        assertFailsWith<ApiException> { haCommand(r, "factoryReset", null) }
    }

    @Test
    fun demoHomeAssistantRoundTrip() = runTest {
        val now = 1_790_000_000_000L
        val zone = ZoneId.of("UTC")
        val demo = demoState(now, zone)
        val ha = LocalHa(FakeHomeAssistant(now, zone))
        val snap = ha.load(now - 500 * day)

        assertEquals(listOf("Robbie", "Bobbie"), snap.robots.map { it.name })
        assertEquals(listOf("Mochi", "Luna"), snap.pets.map { it.name }) // Luna is on both robots: one pet
        // Every demo weighing comes back, attributed by the firmware's cat tracker to the right cat.
        assertEquals(demo.weights.getValue("demo-mochi").size, snap.weights.getValue("ha-mochi").size)
        assertEquals(demo.weights.getValue("demo-luna").size, snap.weights.getValue("ha-luna").size)
        assertEquals(demo.weights.values.sumOf { it.size }, snap.acts.values.sumOf { a -> a.count { it.value == "catWeight" } })
        assertTrue(snap.acts.values.all { a -> a.any { it.value == "catWeight" } }) // both robots have visits

        val robbie = snap.robots.first()
        assertEquals("Ready" to 0xFF2E9BF0, robbie.status)
        assertEquals(7, robbie.waitMinutes)
        assertTrue(robbie.sleepEnabled)
        assertEquals("2026.10.0", robbie.firmware)

        // Visit durations come out of the rebuilt activity like the cloud's.
        val st = AppState(robots = snap.robots, pets = snap.pets, weights = snap.weights, acts = snap.acts)
        val d = st.durations("ha-mochi")
        assertTrue(d.size > snap.weights.getValue("ha-mochi").size * 9 / 10, "durations ${d.size} of ${snap.weights.getValue("ha-mochi").size}")
        val odd = { m: Map<Long, Double> -> m.values.count { it !in 3.0..7.5 } } // the demo data has a few overlapping visits
        // Overlapping demo visits are split between cats now; allow a little slack between the two rebuilds.
        assertTrue(odd(d) <= odd(demo.durations("demo-mochi")) + d.size / 50, "odd local ${odd(d)} vs cloud ${odd(demo.durations("demo-mochi"))} of ${d.size}")
    }

    @Test
    fun demoCommandsChangeTheRobot() = runTest {
        val ha = LocalHa(FakeHomeAssistant())
        val robbie = ha.load(nowMs() - day).robots.first()
        assertEquals("AUTO", robbie.nightLightMode)
        ha.command(robbie, "nightLightModeOff", null)
        ha.command(robbie, "setClumpTime", "{\"clumpTime\": 15}")
        ha.command(robbie, "cleanCycle", null)
        val after = ha.load(nowMs() - day).robots.first()
        assertEquals("OFF", after.nightLightMode)
        assertEquals(15, after.waitMinutes)
        assertEquals("Cycling", after.status.first)
    }

    @Test
    fun slotEntitiesGetCatNames() {
        assertEquals("Pixel Weight", haSlotName("sensor.litter_robot_4_cat_3_weight_2", 3, "Pixel"))
        assertEquals("Set Pixel Weight", haSlotName("number.litter_robot_4_set_cat_3_weight", 3, "Pixel"))
        assertEquals("Pixel Tracker Reset", haSlotName("button.litter_robot_4_cat_3_tracker_reset", 3, "Pixel"))
        assertEquals("Pixel Feces Count", haSlotName("sensor.litter_robot_4_cat_3_feces_count", 3, "Pixel"))
    }

    @Test
    fun firmwareExtrasInTheDemo() = runTest {
        val ha = LocalHa(FakeHomeAssistant())
        val since = nowMs() - day
        var robbie = ha.load(since).robots.first()
        assertTrue(robbie.has("button.empty_litter") && robbie.haState("switch.auto_cycle") == "on")
        // Bobbie's sleep entities are disabled (as the firmware ships them): known, but not usable.
        val bobbie = ha.load(since).robots.last()
        assertTrue("switch.monday_sleep_schedule" in bobbie.haHidden() && !bobbie.has("switch.monday_sleep_schedule"))
        assertTrue(assertFailsWith<ApiException> { haService(bobbie, "switch.monday_sleep_schedule", "turn_on") }.message!!.contains("disabled"))
        assertEquals("DISABLED", bobbie.hopperStatus)

        // The diagnostics file has the registry, states, history and the mapping, and no secrets.
        val diag = json.parseToJsonElement(ha.diagnostics("test")).let { it as kotlinx.serialization.json.JsonObject }
        assertEquals(2, diag.a("devices").size)
        assertTrue(diag.a("entities").any { it.s("original_name") == "Cat 1 Weight" && it.s("name") == "Mochi Weight" })
        assertTrue(diag.a("mapped").first().o("roles")!!.containsKey("sensor.status"))

        ha.setSleep(robbie, "Saturday", true, 22 * 60 + 30, 7 * 60 + 15)
        ha.call(robbie, "switch.auto_cycle", "turn_off")
        ha.renameRobot(robbie, "Rob")
        robbie = ha.load(since).robots.first()
        val sat = robbie.raw.o("weekdaySleepModeEnabled")!!.o("Saturday")!!
        assertEquals(Triple(true, 1350, 435), Triple(sat.b("isEnabled"), sat.i("sleepTime"), sat.i("wakeTime")))
        assertEquals("off", robbie.haState("switch.auto_cycle"))
        assertEquals("Rob", robbie.name)
        haCommand(robbie, "emptyLitter", null).let { assertEquals("button.litter_robot_4_empty_litter", it.third.s("entity_id")) }

        // A new cat on both robots: free slots get enabled, named and weighed.
        assertEquals(emptyList(), ha.addPet("Pixel", 10.1, ha.load(since).robots.map { it.serial }.toSet()))
        var snap = ha.load(since)
        val pixel = snap.pets.single { it.name == "Pixel" }
        assertEquals(10.1, pixel.referenceLbs)
        assertEquals(listOf(3, 2), pixel.haSlots().map { it.second }) // Robbie's slot 3, Bobbie's slot 2

        ha.setTrackerWeight(pixel, 9.9)
        assertEquals(9.9, ha.load(since).pets.single { it.name == "Pixel" }.referenceLbs)
        ha.resetTracker(pixel)
        assertTrue(ha.load(since).pets.none { it.name == "Pixel" }) // a reset slot is free again

        // Renaming follows the cat on both robots.
        val luna = snap.pets.single { it.name == "Luna" }
        ha.renamePet(luna, "Moon")
        snap = ha.load(nowMs() - 30 * day)
        val moon = snap.pets.single { it.name == "Moon" }
        assertEquals("ha-moon", moon.id)
        assertEquals(2, moon.haSlots().size)
        assertTrue(snap.weights.getValue("ha-moon").isNotEmpty())
    }

    @Test
    fun litterRobot3Names() {
        // As the LR3 build (LR3-dev branch) names its entities, from the registry's original names.
        fun e(id: String, name: String) = buildJsonObject { put("entity_id", id); put("original_name", name) }
        val dev = buildJsonObject {
            put("id", "lr3"); put("name", "Old Faithful"); put("model", "Litter Robot 3")
            put("entities", JsonArray(listOf(e("sensor.lr3_robot_status", "Robot Status"), e("number.lr3_cycle_delay", "Cycle Delay"),
                e("switch.lr3_panel_lockout", "Panel Lockout"), e("switch.lr3_night_light", "Night Light"), e("button.lr3_manual_cycle", "Manual Cycle"))))
        }
        val r = haRobot(dev)
        val robot = Robot(haRobotJson(r, mapOf(
            "sensor.lr3_robot_status" to buildJsonObject { put("state", "Cycle paused") },
            "switch.lr3_night_light" to buildJsonObject { put("state", "on") },
            "number.lr3_cycle_delay" to buildJsonObject { put("state", "15") },
        )))
        assertEquals("Litter-Robot 3", robot.model)
        assertEquals("Paused", robot.status.first)
        assertEquals("ON", robot.nightLightMode)
        assertEquals(15, robot.waitMinutes)
        assertEquals("switch.lr3_night_light" to "turn_off", haCommand(robot, "nightLightModeOff", null).let { it.third.s("entity_id") to it.second })
        assertEquals("switch.lr3_panel_lockout", haCommand(robot, "keyPadLockOutOn", null).third.s("entity_id"))
    }

    @Test fun aRenamedCatsIdIsConfirmedAgainstTheReload() {
        fun cat(id: String, robot: String, slot: Int) = Pet(kotlinx.serialization.json.buildJsonObject {
            put("petId", kotlinx.serialization.json.JsonPrimitive(id))
            put("haSlots", kotlinx.serialization.json.buildJsonArray { add(kotlinx.serialization.json.buildJsonObject {
                put("robot", kotlinx.serialization.json.JsonPrimitive(robot)); put("slot", kotlinx.serialization.json.JsonPrimitive(slot)) }) })
        })
        val slots = setOf("robbie" to 1)
        // The reload has the cat under a new id: that one wins over the prediction (e.g. a robot renamed in HA meanwhile).
        assertEquals("ha-robbie-pixel", renamedPetId(AppState(pets = listOf(cat("ha-robbie-pixel", "robbie", 1), cat("ha-luna", "robbie", 2))), "ha-mochi", slots, "ha-pixel"))
        // Still the old name, no pet on those slots, or a failed refresh: the prediction.
        assertEquals("ha-pixel", renamedPetId(AppState(pets = listOf(cat("ha-mochi", "robbie", 1))), "ha-mochi", slots, "ha-pixel"))
        assertEquals("ha-pixel", renamedPetId(AppState(pets = listOf(cat("ha-luna", "robbie", 2))), "ha-mochi", slots, "ha-pixel"))
        assertEquals("ha-pixel", renamedPetId(AppState(pets = listOf(cat("ha-other", "robbie", 1)), error = "offline"), "ha-mochi", slots, "ha-pixel"))
    }
}
