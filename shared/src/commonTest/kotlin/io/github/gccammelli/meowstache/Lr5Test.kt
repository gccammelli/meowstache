package io.github.gccammelli.meowstache

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import kotlin.test.*

/** A Litter-Robot 5 as pylitterbot's test data shows the API returning it (made-up serial, ids and name). */
internal const val LR5_SERIAL = "LR5-00-00-00-0000-000001"
internal val LR5_SAMPLE = """{
  "serial": "$LR5_SERIAL", "userId": "000001", "type": "LR5", "name": "Robbie", "isOnboarded": true,
  "timezone": "America/Denver", "language": "en", "updatedAt": "2025-11-26T23:36:36.848000Z",
  "state": {
    "serial": "$LR5_SERIAL", "userId": "000001", "powerStatus": "On", "isOnline": true, "state": "StRobotIdle", "type": "LR5",
    "isSleeping": false, "isNightLightOn": true, "espFirmwareVersion": "v2.5.6", "stmFirmwareVersion": "v5.7.4 2904_106",
    "wifiRssi": 58, "dfiLevelPercent": 16, "setupDateTime": "2025-11-28T20:01:58.649000Z", "firstSetupDateTime": null,
    "lastSeen": "2025-12-11T04:26:39Z", "weightSensor": 1104.0, "globeLitterLevel": 431, "optimalLitterLevel": 434,
    "hopperStatus": "Disabled", "hopperFault": null, "isHopperInstalled": false, "dfiFullCounter": 0, "odometerCleanCycles": 81,
    "cycleState": "StProcess", "cycleType": "StCycleIdle", "catDetect": "WeightClear", "isBonnetRemoved": false,
    "isDrawerFull": false, "globeMotorFaultStatus": "MtrFaultClear", "isKeypadLockout": false, "displayCode": "DcModeIdle",
    "status": "Ready", "statusIndicator": {"title": "Ready", "type": "READY"},
    "firmwareVersions": {
      "mcuVersion": {"title": "Robot Firmware", "value": "v5.7.4 2904_106"}, "cameraVersion": null,
      "wifiVersion": {"title": "IoT Firmware", "value": "v2.5.6"}, "edgeVersion": null, "aiVersion": null
    },
    "scoopsSaved": 80, "litterLevelPercent": 100.0, "globeLitterLevelIndicator": "Optimal", "privacyMode": "Normal"
  },
  "nextFilterReplacementDate": "2025-12-28T20:01:58.649000Z",
  "panelSettings": {"brightness": 70, "displayIntensity": "Low", "sleepTime": 0, "wakeTime": 0, "isKeypadLocked": true},
  "nightLightSettings": {"mode": "Auto", "brightness": 70, "color": "#665F5F"},
  "litterRobotSettings": {"isSmartWeightEnabled": false, "optimalLitterLevel": 434, "cycleDelay": 15},
  "sleepSchedules": [
    {"dayOfWeek": 0, "isEnabled": false, "sleepTime": 0, "wakeTime": 0},
    {"dayOfWeek": 1, "isEnabled": true, "sleepTime": 1380, "wakeTime": 420},
    {"dayOfWeek": 9, "isEnabled": true, "sleepTime": 1, "wakeTime": 2}
  ],
  "soundSettings": {"volume": 50, "cameraAudioEnabled": false}
}"""

internal fun lr5Sample(): JsonObject = json.parseToJsonElement(LR5_SAMPLE).jsonObject
private fun obj(text: String): JsonObject = json.parseToJsonElement(text).jsonObject
private fun state(text: String) = lr5RobotJson(obj("""{"serial":"S","state":$text}"""))

class Lr5Test {
    @Test fun aRobotFromTheApiReadsLikeALitterRobot4() {
        val r = Robot(lr5RobotJson(lr5Sample()))
        assertTrue(r.isLr5)
        assertEquals(LR5_SERIAL, r.serial); assertEquals(LR5_SERIAL, r.id); assertEquals("Robbie", r.name)
        assertEquals("Litter-Robot 5", r.model)
        assertTrue(r.isOnline); assertTrue(r.isOn)
        assertEquals("Ready", r.status.first)
        assertEquals(16, r.wastePercent); assertFalse(r.isDrawerFull)
        assertEquals("OPTIMAL", r.litterState); assertEquals("Optimal", r.litterLabel)
        assertTrue(r.panelLocked, "the panel setting wins over the state's older flag")
        assertEquals("AUTO", r.nightLightMode)
        assertEquals(70, r.raw.i("nightLightBrightness")); assertEquals(25, r.raw.i("panelBrightnessHigh"))
        assertEquals(15, r.waitMinutes); assertEquals(80, r.scoopsSaved)
        assertNull(r.hopperStatus, "no hopper fitted reads as not installed"); assertFalse(r.hopperRemoved)
        assertEquals(-58, r.wifiRssi)
        assertEquals(11.04, r.raw.d("catWeight"))
        assertEquals(parseTs("2025-11-28T20:01:58.649000Z"), r.setup); assertEquals(parseTs("2025-12-11T04:26:39Z"), r.lastSeen)
        assertTrue(r.sleepEnabled)
        val week = r.raw.o("weekdaySleepModeEnabled")!!
        assertEquals(setOf("Sunday", "Monday"), week.keys, "a day number outside the week is left out")
        assertEquals(1380, week.o("Monday")?.i("sleepTime")); assertEquals(420, week.o("Monday")?.i("wakeTime"))
        assertEquals("ESP v2.5.6 / MCU v5.7.4 2904_106", r.firmware)
        assertEquals("v2.5.6", r.raw.s("espFirmware")); assertEquals("WAKE", r.raw.s("sleepStatus"))
    }

    @Test fun theProModelAndUnknownModelsKeepTheirNames() {
        assertEquals("Litter-Robot 5 Pro", Robot(lr5RobotJson(obj("""{"serial":"S","type":"LR5_PRO"}"""))).model)
        assertEquals("Litter-Robot 5", Robot(lr5RobotJson(obj("""{"serial":"S"}"""))).model)
        assertEquals("LR6", Robot(lr5RobotJson(obj("""{"serial":"S","state":{"type":"LR6"}}"""))).model)
    }

    @Test fun aBareRobotStillMapsWithoutGuessingValues() {
        val r = Robot(lr5RobotJson(obj("""{"serial":"S"}""")))
        assertFalse(r.isOnline); assertTrue(r.isOn); assertEquals("Offline", r.status.first)
        assertNull(r.raw.s("robotStatus")); assertNull(r.wifiRssi); assertNull(r.litterState); assertNull(r.raw.s("firmwareLabel"))
        assertEquals("?.?.?", r.firmware)
        assertFalse(r.sleepEnabled); assertFalse(r.panelLocked)
    }

    @Test fun everyKnownStateBecomesItsLitterRobot4Status() {
        fun shown(st: String) = Robot(state(st)).status.first
        assertEquals("Cat Detected", shown("""{"isOnline":true,"state":"StRobotCatDetect"}"""))
        assertEquals("Cat Sensor Timing", shown("""{"isOnline":true,"state":"StRobotCatDetectDelay"}"""))
        assertEquals("Cycling", shown("""{"isOnline":true,"state":"StRobotClean"}"""))
        assertEquals("Cycling", shown("""{"isOnline":true,"state":"StRobotFindDump"}"""))
        assertEquals("Empty Cycle", shown("""{"isOnline":true,"state":"StRobotEmpty"}"""))
        assertEquals("Bonnet Removed", shown("""{"isOnline":true,"state":"StRobotBonnet"}"""))
        assertEquals("Powering Down", shown("""{"isOnline":true,"state":"StRobotPowerDown"}"""))
        assertEquals("Powering Up", shown("""{"isOnline":true,"state":"StRobotPowerUp"}"""))
        assertEquals("Power Off", shown("""{"isOnline":true,"state":"StRobotPowerOff"}"""))
        assertEquals("Power Off", shown("""{"isOnline":true,"state":"StRobotIdle","powerStatus":"Off"}"""))
        assertEquals("Offline", shown("""{"isOnline":false,"state":"StRobotIdle"}"""))
        assertEquals("Offline", shown("""{"isOnline":true,"statusIndicator":{"type":"OFFLINE"}}"""))
        assertEquals("Drawer Full", shown("""{"isOnline":true,"state":"StRobotIdle","isDrawerFull":true}"""))
        assertEquals("Drawer Full", shown("""{"isOnline":true,"displayCode":"DcDfiFull"}"""))
        assertEquals("Drawer Full", shown("""{"isOnline":true,"statusIndicator":{"type":"DRAWER_FULL"}}"""))
        assertEquals("Cat Detected", shown("""{"isOnline":true,"state":"StRobotIdle","displayCode":"DcCatDetect"}"""))
        assertEquals("Cat Sensor Interrupted", shown("""{"isOnline":true,"state":"StRobotClean","cycleState":"StCatDetect"}"""))
        assertEquals("Paused", shown("""{"isOnline":true,"state":"StRobotClean","cycleState":"StPause"}"""))
        assertEquals("Paused", shown("""{"isOnline":true,"robotCycleState":"CYCLE_STATE_PAUSE","robotStatus":"ROBOT_CLEAN"}"""))
        assertEquals("Cat Sensor Interrupted", shown("""{"isOnline":true,"robotCycleState":"CYCLE_STATE_CAT_DETECT","status":"ROBOT_CLEAN"}"""))
    }

    @Test fun theOlderFieldsAreUsedWhenTheStateIsMissingOrNew() {
        fun status(st: String) = lr5Status(obj(st))
        assertEquals("ROBOT_CAT_DETECT", status("""{"displayCode":"DcCatDetect"}"""))
        assertEquals("ROBOT_CAT_DETECT", status("""{"displayCode":"DC_CAT_DETECT"}"""))
        assertEquals("ROBOT_IDLE", status("""{"state":"StSomethingNew","displayCode":"DcModeIdle"}"""))
        assertEquals("ROBOT_CLEAN", status("""{"displayCode":"DcModeCycle"}"""))
        assertEquals("ROBOT_POWER_UP", status("""{"displayCode":"DcxLampTest"}"""))
        assertEquals("ROBOT_POWER_DOWN", status("""{"displayCode":"DcxSuspend"}"""))
        assertEquals("ROBOT_IDLE", status("""{"statusIndicator":{"type":"READY"}}"""))
        assertEquals("ROBOT_IDLE", status("""{"statusIndicator":{"type":"LITTER_LOW"}}"""))
        assertEquals("ROBOT_CLEAN", status("""{"statusIndicator":{"type":"CYCLING"}}"""))
        assertEquals("ROBOT_CAT_DETECT", status("""{"statusIndicator":{"type":"CAT_DETECTED"}}"""))
        assertEquals("ROBOT_BONNET", status("""{"statusIndicator":{"type":"BONNET_REMOVED"}}"""))
        assertEquals("ROBOT_POWER_OFF", status("""{"statusIndicator":{"type":"OFF"}}"""))
        assertEquals("ROBOT_EMPTY", status("""{"status":"ROBOT_EMPTY"}"""))
        assertEquals("ROBOT_IDLE", status("""{"status":" ready "}"""))
        assertEquals("ROBOT_IDLE", status("""{"robotStatus":"Idle"}"""))
        assertEquals("ROBOT_CLEAN", status("""{"status":"Cleaning"}"""))
        assertEquals("ROBOT_CLEAN", status("""{"status":"Find dump"}"""))
        assertEquals("ROBOT_CAT_DETECT", status("""{"status":"Cat inside"}"""))
        assertEquals("ROBOT_POWER_UP", status("""{"status":"Powering up"}"""))
        assertEquals("ROBOT_POWER_DOWN", status("""{"status":"Power saving"}"""))
        assertEquals("ROBOT_POWER_OFF", status("""{"status":"Off"}""")); assertEquals("ROBOT_POWER_OFF", status("""{"status":"Powered off"}"""))
        assertEquals("StSomethingNew", status("""{"state":"StSomethingNew","status":"Mystery"}"""), "an unknown state is shown as it came")
        assertEquals("Mystery", status("""{"status":"Mystery"}"""))
        assertNull(status("{}"))
        assertEquals("StSomethingNew", Robot(state("""{"isOnline":true,"state":"StSomethingNew"}""")).status.first)
        assertEquals("ROBOT_CAT_DETECT_DELAY", lr5Snake("RobotCatDetectDelay")); assertEquals("", lr5Snake(""))
    }

    @Test fun theHopperIsReadFromItsIndicatorAndADisabledOneCountsAsRemoved() {
        fun hopper(st: String) = Robot(state(st)).let { it.hopperStatus to it.hopperRemoved }
        assertEquals("LITTER_LOW" to false, hopper("""{"isHopperInstalled":true,"hopperStatusIndicator":{"title":"Litter Low","value":"LITTER_LOW"}}"""))
        assertEquals("DISABLED" to true, hopper("""{"isHopperInstalled":true,"hopperStatusIndicator":{"value":"DISABLED"}}"""))
        assertEquals("DISABLED" to true, hopper("""{"hopperStatus":"Disabled"}"""))
        assertEquals("READY" to false, hopper("""{"isHopperInstalled":true,"hopperStatus":"Ready"}"""))
        assertEquals(null to false, hopper("""{"isHopperInstalled":true}"""))
        assertEquals(null to false, hopper("""{"isHopperInstalled":false,"hopperStatusIndicator":{"value":"READY"}}"""))
    }

    @Test fun oddValuesAreReadConservatively() {
        assertEquals(-71, state("""{"wifiRssi":-71}""").i("wifiRssi"))
        assertEquals(50, lr5RobotJson(obj("""{"serial":"S","panelSettings":{"displayIntensity":"MEDIUM"}}""")).i("panelBrightnessHigh"))
        assertEquals(100, lr5RobotJson(obj("""{"serial":"S","panelSettings":{"displayIntensity":"High"}}""")).i("panelBrightnessHigh"))
        assertNull(lr5RobotJson(obj("""{"serial":"S","panelSettings":{"displayIntensity":"Blinding"}}""")).i("panelBrightnessHigh"))
        assertTrue(Robot(state("""{"isKeypadLockout":true}""")).panelLocked)
        assertEquals("SLEEPING", state("""{"isSleeping":true}""").s("sleepStatus"))
        assertEquals("OFF", state("""{"powerStatus":"OFF"}""").s("unitPowerStatus"))
        val old = state("""{"espFirmwareVersion":"v1","stmFirmwareVersion":"v2","lastSeen":"2026-01-01T00:00:00Z"}""")
        assertEquals("ESP v1 / MCU v2", old.s("firmwareLabel"))
        val pro = state("""{"firmwareVersions":{"wifiVersion":"v3","mcuVersion":{"value":"v4"},"cameraVersion":{"value":"c1"},"edgeVersion":{"value":"e1"},"aiVersion":{"value":"a1"}}}""")
        assertEquals("ESP v3 / MCU v4 / CAM c1 / EDGE e1 / AI a1", pro.s("firmwareLabel"))
        assertEquals("2026-02-02T00:00:00Z", lr5RobotJson(obj("""{"serial":"S","setupDateTime":"2026-02-02T00:00:00Z","lastSeen":"2026-02-03T00:00:00Z"}""")).s("setupDateTime"))
    }

    @Test fun activityRowsBecomeTheOnesChartsAndAlertsUnderstand() {
        val rows = json.parseToJsonElement("""[
            {"type":"PET_VISIT","timestamp":"2025-12-10T20:53:32Z","petWeight":937.0},
            {"type":"CYCLE_COMPLETED","timestamp":"2025-12-10T20:51:18Z","subtype":"robotCycleStateIdle"},
            {"type":"CAT_DETECT","timestamp":"2025-12-10T20:44:18Z"},
            {"type":"CYCLE_INTERRUPTED","timestamp":"2025-12-10T20:40:00Z"},
            {"type":"LITTER_LOW","timestamp":"2025-12-10T20:30:00Z","subtype":"hopper"},
            {"type":"PET_VISIT","timestamp":"2025-12-10T20:20:00Z"},
            {"type":"PET_VISIT","timestamp":"2025-12-10T20:10:00Z","petWeight":937000},
            {"type":"PET_VISIT","timestamp":"not a time","petWeight":900},
            {"type":"","timestamp":"2025-12-10T20:00:00Z"},
            {"timestamp":"2025-12-10T20:00:00Z"},
            {"type":"OFFLINE"}
        ]""").jsonArray.map { it.jsonObject }
        val acts = lr5Acts(rows)
        assertEquals(listOf("catWeight", "robotCycleStatusIdle", "robotStatusCatDetect", "robotCycleStateCatDetect", "lr5:LITTER_LOW", "lr5:PET_VISIT", "lr5:PET_VISIT"), acts.map { it.value })
        assertEquals(parseTs("2025-12-10T20:53:32Z"), acts[0].ts); assertEquals(9.37, acts[0].actionValue?.toDouble())
        assertEquals("hopper", acts[4].valueString)
        assertNull(acts[6].actionValue, "a weight no cat has isn't recorded as one")
        assertEquals(listOf("Weight recorded", "Cycle completed", "Cat detected", "Cycle interrupted", "Litter low", "Pet visit", "Pet visit"), acts.map(::actLabel))
        assertEquals("Activity", lr5ActLabel("lr5:")); assertNull(actLabel(Act(1, "robotCycleStatusDump")))
    }

    @Test fun commandsBecomeTheRequestsPylitterbotSends() {
        fun sent(command: String, value: String? = null) = lr5Call(command, value)?.let { "${it.method} ${it.path} ${it.body}" }
        assertEquals("""POST /commands {"type":"CLEAN_CYCLE"}""", sent("cleanCycle"))
        assertEquals("""POST /commands {"type":"POWER_ON"}""", sent("powerOn"))
        assertEquals("""POST /commands {"type":"POWER_OFF"}""", sent("powerOff"))
        assertEquals("""POST /commands {"type":"REMOTE_RESET"}""", sent("shortResetPress"))
        assertEquals("""POST /commands {"type":"CHANGE_FILTER"}""", sent("replaceFilter"))
        assertEquals("""PATCH  {"panelSettings":{"isKeypadLocked":true}}""", sent("keyPadLockOutOn"))
        assertEquals("""PATCH  {"panelSettings":{"isKeypadLocked":false}}""", sent("keyPadLockOutOff"))
        assertEquals("""PATCH  {"nightLightSettings":{"mode":"On"}}""", sent("nightLightModeOn"))
        assertEquals("""PATCH  {"nightLightSettings":{"mode":"Off"}}""", sent("nightLightModeOff"))
        assertEquals("""PATCH  {"nightLightSettings":{"mode":"Auto"}}""", sent("nightLightModeAuto"))
        assertEquals("""PATCH  {"nightLightSettings":{"brightness":50}}""", sent("setNightLightValue", """{"nightLightPower": 50}"""))
        assertEquals("""PATCH  {"nightLightSettings":{"brightness":100}}""", sent("setNightLightValue", """{"nightLightPower": 250}"""))
        assertEquals("""PATCH  {"panelSettings":{"displayIntensity":"Low"}}""", sent("panelBrightnessLow"))
        assertEquals("""PATCH  {"panelSettings":{"displayIntensity":"Medium"}}""", sent("panelBrightnessMed"))
        assertEquals("""PATCH  {"panelSettings":{"displayIntensity":"High"}}""", sent("panelBrightnessHigh"))
        assertEquals("""PATCH  {"litterRobotSettings":{"cycleDelay":7}}""", sent("setClumpTime", """{"clumpTime": 7}"""))
        assertNull(sent("setClumpTime")); assertNull(sent("setClumpTime", "not json")); assertNull(sent("setNightLightValue", "{}"))
        assertNull(sent("hopperOn")); assertNull(sent("startCycle"))
    }

    @Test fun activityPagesStopAtWhatThePhoneAlreadyHas() = runTest {
        fun row(n: Int) = buildJsonObject { put("type", "CAT_DETECT"); put("timestamp", (1_800_000_000_000L - n * 60_000L).toString()); put("n", n) }
        val asked = mutableListOf<Pair<Int, Int>>()
        fun pages(total: Int): suspend (Int, Int) -> List<JsonObject> = { limit, offset -> asked += limit to offset; (offset until minOf(offset + limit, total)).map(::row) }

        assertEquals(25, lr5Pages(null, page = 10, fetch = pages(25)).size)
        assertEquals(listOf(10 to 0, 10 to 10, 10 to 20, 10 to 25), asked, "only an empty page ends the list: the server may give fewer rows than asked")
        asked.clear()
        assertEquals(20, lr5Pages(null, page = 10, fetch = pages(20)).size)
        assertEquals(3, asked.size)
        asked.clear()
        assertEquals(30, lr5Pages(null, page = 10, maxPages = 3, fetch = pages(1000)).size)
        assertEquals(3, asked.size, "never more than the page limit, however long the history")
        asked.clear()
        // Rows 0–9 are newer than the stop time, row 12 is older: the second page is the last one needed.
        assertEquals(20, lr5Pages(1_800_000_000_000L - 12 * 60_000L + 1, page = 10, fetch = pages(1000)).size)
        assertEquals(2, asked.size)
        asked.clear()
        val same: suspend (Int, Int) -> List<JsonObject> = { limit, offset -> asked += limit to offset; (0 until limit).map(::row) }
        assertEquals(10, lr5Pages(null, page = 10, fetch = same).size, "a server that ignores the offset isn't asked ten times")
        assertEquals(2, asked.size)
        assertTrue(lr5Pages(null) { _, _ -> emptyList() }.isEmpty())
        asked.clear()
        val timeless: suspend (Int, Int) -> List<JsonObject> = { limit, offset -> asked += limit to offset; (offset until offset + limit).map { buildJsonObject { put("type", "X"); put("timestamp", "soon"); put("n", it) } } }
        assertEquals(10, lr5Pages(1L, page = 10, fetch = timeless).size, "rows whose times can't be read give no way to know when to stop, so one page is all")
        assertEquals(1, asked.size)
        // A new row arriving between two pages pushes one already seen onto the next page: it's kept once.
        val shifted: suspend (Int, Int) -> List<JsonObject> = { limit, offset -> maxOf(offset - 1, 0).let { from -> (from until minOf(from + limit, 14)).map(::row) } }
        assertEquals((0 until 14).toList(), lr5Pages(null, page = 10, fetch = shifted).map { it.i("n") })
    }

    @Test fun aListIsFoundAloneOrWrapped() {
        fun n(text: String) = lr5List(json.parseToJsonElement(text)).size
        assertEquals(2, n("""[{"a":1},{"b":2},3,"x"]"""))
        assertEquals(1, n("""{"robots":[{"a":1}]}""")); assertEquals(1, n("""{"activities":[{"a":1},null]}"""))
        assertEquals(1, n("""{"items":[{}]}""")); assertEquals(1, n("""{"data":[{}]}""")); assertEquals(1, n("""{"results":[{}]}"""))
        assertEquals(2, n("""{"data":{"robots":[{},{}]}}""")); assertEquals(0, n("""{"data":{"data":{"data":{"robots":[{}]}}}}"""))
        assertEquals(0, n("""{"user":{}}""")); assertEquals(0, n("\"text\"")); assertEquals(0, lr5List(null).size); assertEquals(0, lr5List(JsonNull).size)
    }

    @Test fun whatIdentifiesTheOwnerIsReplacedAndWhatDescribesTheRobotStays() {
        val red = Redactor(mapOf(LR5_SERIAL to "serial", "000001" to "id", "owner@example.test" to "email", "Robbie" to "name", "" to "name", "Mo" to "name"))
        val out = red.json(obj("""{
            "serial":"$LR5_SERIAL","unitSerial":"LR5-00-00-00-0000-000002","userId":"000001","petIds":["pet-1","pet-2","pet-1"],"eventId":42,
            "name":"Robbie","firstName":"Alex","nickname":"Robbie","email":"owner@example.test","contactEmail":"x@y.zz",
            "timezone":"America/Denver","unitTimezone":"Europe/Rome","s3ImageURL":"https://example.com/p.jpg","videoThumbnail":"https://example.com/t.jpg",
            "macAddress":"AA:BB:CC:DD:EE:FF","wifiSsid":"HomeNet","ipAddress":"10.20.1.7","lat":45.1,"phone":"+1 555",
            "accessToken":"abc","x-api-key":"k","pin":1234,"mid":"000001","sub":"sub-1",
            "isKeypadLocked":true,"isOnline":false,"state":"StRobotIdle","wifiRssi":58,"cycleDelay":7,"nothing":null,
            "statusIndicator":{"title":"Ready","type":"READY"},"firmware":"v5.7.4 2904_106",
            "message":"Robbie ($LR5_SERIAL) wrote to owner@example.test from AA:BB:CC:DD:EE:FF, see https://example.com/x?token=1 with eyJhbGciOiJIUzI1NiJ9.eyJtaWQiOiIxIn0.sig, also LR4C123456 and Mo",
            "cameraMetadata":{"deviceId":"cam-1","spaceId":"sp-1","label":"Litter box","port":8443,"online":true,"nested":{"x":"y"}},
            "cameraAudioEnabled":false,"cameraVersion":"c1"
        }""")).jsonObject
        assertEquals("<serial-1>", out.s("serial")); assertEquals("<serial-2>", out.s("unitSerial"))
        assertEquals("<id-1>", out.s("userId")); assertEquals("<id-1>", out.s("mid")); assertEquals("<id-5>", out.s("sub"))
        assertEquals(listOf("<id-2>", "<id-3>", "<id-2>"), out.strings("petIds"), "the same id keeps its placeholder, so rows still match up")
        assertEquals("<id-4>", out.s("eventId"))
        assertEquals("<name-1>", out.s("name")); assertEquals("<name-1>", out.s("nickname")); assertEquals("<name-3>", out.s("firstName"))
        assertEquals("<email>", out.s("email")); assertEquals("<email>", out.s("contactEmail"))
        assertEquals("<timezone>", out.s("timezone")); assertEquals("<timezone>", out.s("unitTimezone"))
        assertEquals("<url>", out.s("s3ImageURL")); assertEquals("<url>", out.s("videoThumbnail"))
        listOf("macAddress", "wifiSsid", "ipAddress", "lat", "phone", "accessToken", "x-api-key", "pin").forEach { assertEquals("<removed>", out.s(it), it) }
        assertEquals("true", out.s("isKeypadLocked")); assertEquals("false", out.s("isOnline")); assertEquals("StRobotIdle", out.s("state"))
        assertEquals(58, out.i("wifiRssi")); assertEquals(7, out.i("cycleDelay")); assertEquals(JsonNull, out["nothing"])
        assertEquals("Ready", out.o("statusIndicator")?.s("title")); assertEquals("v5.7.4 2904_106", out.s("firmware"))
        assertEquals("<name-1> (<serial-1>) wrote to <email-1> from <mac>, see <url> with <token>, also <serial-3> and Mo", out.s("message"))
        val cam = out.o("cameraMetadata")!!
        assertEquals(setOf("deviceId", "spaceId", "label", "port", "online", "nested"), cam.keys)
        listOf("deviceId", "spaceId", "label", "port").forEach { assertEquals("<removed>", cam.s(it), it) }
        assertEquals("true", cam.s("online")); assertEquals("<removed>", cam.o("nested")?.s("x"))
        assertEquals("false", out.s("cameraAudioEnabled")); assertEquals("c1", out.s("cameraVersion"))
        val keyed = red.json(obj("""{"byPet":{"123456":{"weight":9.3},"0b1e6f0a-1c2d-4e3f-8a9b-0c1d2e3f4a5b":{"weight":8.1},"$LR5_SERIAL":{"n":1},"Monday":{"n":2}},
            "device":"0b1e6f0a-1c2d-4e3f-8a9b-0c1d2e3f4a5b","blob":"00112233445566778899aabbccddeeff","count":123456}""")).jsonObject
        assertEquals(setOf("<id-6>", "<id-7>", "<serial-1>", "Monday"), keyed.o("byPet")?.keys, "an id used as a field name is replaced too")
        assertEquals(9.3, keyed.o("byPet")?.o("<id-6>")?.d("weight"))
        assertEquals("<id-7>", keyed.s("device")); assertEquals("<removed>", keyed.s("blob")); assertEquals(123456, keyed.i("count"))
        val whose = red.json(obj("""{"owner":7654321,"pet":"Tigger","label":"Mo","petWeight":937.0,"catDetect":"WeightClear","deviceType":"WC1","byPet":{"4321":1}}""")).jsonObject
        assertEquals("<id-8>", whose.s("owner")); assertEquals("<id-9>", whose.s("pet")); assertEquals("<name-2>", whose.s("label"), "a short name is still replaced where it's the whole value")
        assertEquals(937.0, whose.d("petWeight")); assertEquals("WeightClear", whose.s("catDetect")); assertEquals("WC1", whose.s("deviceType"))
        assertEquals(setOf("<id-10>"), whose.o("byPet")?.keys)
        val loose = red.json(obj("""{"petDetections":["pet-001","pet-002"],"lastEvent":"evt-0012","petWeightUnit":"lbs","accountNumber":4242,"timeZone":"Europe/Rome","networkType":"wifi",
            "signal":"wss://camera.example.test/live turn:relay.example.test:443 at 172.20.1.9","canvas":"sensor_0_1080p","cycleType":"StCycleIdle","language":"en"}""")).jsonObject
        assertEquals(listOf("<id-11>", "<id-12>"), loose.strings("petDetections")); assertEquals("<id-13>", loose.s("lastEvent"))
        assertEquals("<id-14>", loose.s("petWeightUnit"), "text under a pet's field is replaced even when it turns out harmless")
        assertEquals("<id-15>", loose.s("accountNumber")); assertEquals("<timezone>", loose.s("timeZone")); assertEquals("<removed>", loose.s("networkType"))
        assertEquals("<url> <url> at <ip>", loose.s("signal")); assertEquals("StCycleIdle", loose.s("cycleType")); assertEquals("en", loose.s("language"))
        assertEquals(listOf("s3", "image", "url"), Redactor.words("s3ImageURL")); assertEquals(listOf("x", "api", "key"), Redactor.words("x-api-key"))
        assertEquals(listOf("is", "keypad", "locked"), Redactor.words("isKeypadLocked")); assertEquals(listOf("url", "path2", "go"), Redactor.words("URLPath2Go"))
        assertTrue(Redactor.words("").isEmpty())
    }

    @Test fun theDiagnosticsFileHoldsNothingPersonal() {
        val listed = lr5Sample()
        val activities = json.parseToJsonElement("""[
            {"type":"PET_VISIT","timestamp":"2025-12-10T20:53:32Z","petWeight":937.0,"petIds":["pet-secret"],"eventId":"evt-secret","duration":63},
            {"type":"CYCLE_COMPLETED","timestamp":"2025-12-10T20:51:18Z","subtype":"robotCycleStateIdle"},
            {"type":"PET_VISIT","timestamp":"2025-12-10T19:53:32Z","petWeight":940.0,"wasteType":"urine"}
        ]""")
        val log = listOf(
            Lr5Entry(1_765_400_000_000, "GET", "/robots/$LR5_SERIAL/activities?limit=100", null, 200, activities, null),
            Lr5Entry(1_765_400_001_000, "PATCH", "/robots/$LR5_SERIAL", obj("""{"name":"Robbie"}"""), 403, obj("""{"message":"user 000001 may not rename"}"""), null),
            Lr5Entry(1_765_400_002_000, "POST", "/robots/$LR5_SERIAL/commands", obj("""{"type":"CLEAN_CYCLE"}"""), null, null, "IOException: no route to owner@example.test"),
        )
        val known = mapOf(LR5_SERIAL to "serial", "000001" to "id", "owner@example.test" to "email", "Robbie" to "name", "Mochi" to "name")
        val text = lr5Report("1.2.3-test", 1_765_400_003_000, known, Result.success(0), Result.success(JsonArray(listOf(listed))),
            listOf(Lr5Probe(listed, Result.success(listed), Result.success(activities)), Lr5Probe(obj("""{"name":"Mochi"}"""), null, null),
                Lr5Probe(obj("""{"serial":"LR5-00-00-00-0000-000009"}"""), Result.failure(ApiException("HTTP 500: Robbie broke")), Result.failure(ApiException("HTTP 404")))),
            2, log)
        listOf(LR5_SERIAL, "000009", "Robbie", "Mochi", "owner@example.test", "America/Denver", "pet-secret", "evt-secret", "\"000001\"", "user 000001").forEach {
            assertFalse(it in text, "$it must not be in the file")
        }
        val report = json.parseToJsonElement(text).jsonObject
        assertEquals("lr5-diagnostics", report.s("kind")); assertEquals("1.2.3-test", report.s("appVersion")); assertEquals(0, report.i("lr4Robots")); assertEquals(2, report.i("pets"))
        assertNull(report["robotsResponse"], "the list is only repeated when no robot could be read from it")
        val robots = report.a("robots")
        assertEquals(3, robots.size)
        val first = robots[0]
        assertEquals("StRobotIdle", first.o("listed")?.o("state")?.s("state")); assertEquals("Ready", first.s("shownStatus"))
        assertEquals("<serial-1>", first.o("mapped")?.s("serial")); assertEquals("true", first.o("mapped")?.s("lr5"))
        assertEquals(2, first.o("activityTypes")?.i("PET_VISIT/-")); assertEquals(1, first.o("activityTypes")?.i("CYCLE_COMPLETED/robotCycleStateIdle"))
        assertEquals("duration eventId petIds petWeight timestamp type wasteType", first.o("activityFields")?.s("PET_VISIT"))
        assertEquals(2, first.o("activityMappedAs")?.i("catWeight"))
        assertEquals(937.0, (first["activities"] as JsonArray)[0].jsonObject.d("petWeight"))
        assertEquals("not asked: the robot has no serial", robots[1].s("detail"))
        assertEquals("HTTP 500", robots[2].s("detailError"), "the server's own words stay out of the error line"); assertEquals("HTTP 404", robots[2].s("activitiesError"))
        val calls = report.a("calls")
        assertEquals("/robots/<serial-1>/activities?limit=100", calls[0].s("path")); assertEquals(200, calls[0].i("status"))
        assertEquals("<name-1>", calls[1].o("request")?.s("name")); assertEquals("user <id-1> may not rename", calls[1].o("response")?.s("message"))
        assertEquals("IOException: no route to <email-1>", calls[2].s("note")); assertEquals(JsonNull, calls[2]["status"])
    }

    @Test fun aFailedSignInToEitherApiIsReportedInsteadOfHidden() {
        val text = lr5Report("v", 0, emptyMap(), Result.failure(ApiException("HTTP 401 for LR4C123456")), Result.failure(ApiException("HTTP 403")), emptyList(), 0, emptyList())
        val report = json.parseToJsonElement(text).jsonObject
        assertEquals("HTTP 401", report.s("lr4Error")); assertEquals("HTTP 403", report.s("robotsError"))
        assertTrue(report.a("robots").isEmpty()); assertTrue(report.a("calls").isEmpty())
        val offline = lr5Report("v", 0, emptyMap(), Result.failure(ApiException("Unable to resolve host for LR4C123456")), Result.failure(ApiException("timeout")), emptyList(), 0,
            listOf(Lr5Entry(0, "GET", "/robots/UNIT77/activities?limit=5", null, null, null, null), Lr5Entry(0, "GET", "/robots", null, 200, null, null)))
        json.parseToJsonElement(offline).jsonObject.let {
            assertEquals("ApiException", it.s("lr4Error"), "a failure in someone else's words is reported by its kind only"); assertEquals("ApiException", it.s("robotsError"))
            assertEquals("/robots/<serial-1>/activities?limit=5", it.a("calls")[0].s("path"), "a serial in a path is replaced whatever it looks like")
            assertEquals("/robots", it.a("calls")[1].s("path"))
        }
        val odd = lr5Report("v", 0, emptyMap(), Result.failure(ApiException("")), Result.success(obj("""{"user":{"name":"Alex"}}""")), emptyList(), 0, emptyList())
        assertEquals("<name-1>", json.parseToJsonElement(odd).jsonObject.o("robotsResponse")?.o("user")?.s("name"), "an answer with no robots in it is kept, redacted, to see what came instead")
        val silent = lr5Report("v", 0, emptyMap(), Result.failure(RuntimeException()), Result.failure(RuntimeException()), listOf(Lr5Probe(obj("""{"serial":"S"}"""), Result.failure(RuntimeException()), null)), 0, emptyList())
        json.parseToJsonElement(silent).jsonObject.let { assertEquals("RuntimeException", it.s("lr4Error")); assertEquals("RuntimeException", it.s("robotsError")); assertEquals("RuntimeException", it.a("robots")[0].s("detailError")) }
        val own = lr5Report("v", 0, emptyMap(), Result.failure(ApiException("Paused for a few minutes to go easy on Whisker's servers")), Result.failure(AuthException("Session expired")), emptyList(), 0, emptyList())
        json.parseToJsonElement(own).jsonObject.let { assertEquals("Paused for a few minutes to go easy on Whisker's servers", it.s("lr4Error")); assertEquals("Session expired", it.s("robotsError")) }
    }

    @Test fun theCallLogKeepsTheNewestAndOnlyTheStartOfLongLists() {
        Lr5Log.clear()
        val long = JsonArray((1..25).map { JsonPrimitive(it) })
        repeat(70) { Lr5Log.add(Lr5Entry(it.toLong(), "GET", "/n$it", null, 200, if (it == 69) buildJsonObject { put("rows", long); put("n", 1) } else long, null)) }
        val kept = Lr5Log.snapshot()
        assertEquals(60, kept.size); assertEquals("/n10", kept.first().path); assertEquals("/n69", kept.last().path)
        assertEquals(21, (kept.first().response as JsonArray).size); assertEquals("… 5 more", (kept.first().response as JsonArray).last().str())
        assertEquals(21, (kept.last().response?.jsonObject?.get("rows") as JsonArray).size); assertEquals(1, kept.last().response?.jsonObject?.i("n"))
        assertEquals(JsonPrimitive(1), lr5Trim(JsonPrimitive(1))); assertEquals(3, (lr5Trim(JsonArray(listOf(JsonPrimitive(1), JsonPrimitive(2), JsonPrimitive(3)))) as JsonArray).size)
        Lr5Log.add(Lr5Entry(1, "GET", "/none", null, null, null, "note"))
        assertNull(Lr5Log.snapshot().last().response)
        Lr5Log.clear(); assertTrue(Lr5Log.snapshot().isEmpty())
    }
}
