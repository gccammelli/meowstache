package io.github.gccammelli.meowstache

import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Instant

/*
 * Litter-Robot 5 (beta, untested on a real robot when written). The LR5 isn't on the Litter-Robot 4's GraphQL API:
 * pylitterbot (the library behind Home Assistant's integration) reads it from a REST API with the same sign-in
 * (Api.lr5). Everything here turns that API's shapes into the LR4 ones the rest of the app already understands, the
 * way local mode does for Home Assistant, so the screens are unchanged. What the API really returns is only partly
 * known, so every call is kept in [Lr5Log] and Account › Litter-Robot 5 diagnostics saves a redacted report of it.
 */

private val LR4_STATUSES = setOf(
    "ROBOT_IDLE", "ROBOT_CAT_DETECT", "ROBOT_CAT_DETECT_DELAY", "ROBOT_CLEAN", "ROBOT_FIND_DUMP", "ROBOT_EMPTY",
    "ROBOT_BONNET", "ROBOT_POWER_DOWN", "ROBOT_POWER_OFF", "ROBOT_POWER_UP",
)
private val WEEK = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
private val NO_OBJECT = JsonObject(emptyMap())

/** "RobotCatDetectDelay" → "ROBOT_CAT_DETECT_DELAY": the LR5 names its states like the LR4's, in another case. */
internal fun lr5Snake(v: String): String = buildString {
    v.forEachIndexed { i, c -> if (c.isUpperCase() && i > 0 && !v[i - 1].isUpperCase()) append('_'); append(c.uppercaseChar()) }
}

/**
 * The LR4 `robotStatus` for an LR5 `state` object, in pylitterbot's order: the state, then the display code, the
 * status indicator and the older status text. A value none of them explains is returned as it came, so the app
 * shows it (and a tester can report it) instead of hiding it behind "Unknown".
 */
internal fun lr5Status(st: JsonObject): String? {
    st.s("state")?.let { v -> lr5Snake(v.removePrefix("St")).takeIf { it in LR4_STATUSES }?.let { return it } }
    when (st.s("displayCode")) {
        "DcCatDetect", "DC_CAT_DETECT" -> return "ROBOT_CAT_DETECT"
        "DcDfiFull", "DcModeIdle" -> return "ROBOT_IDLE"
        "DcModeCycle" -> return "ROBOT_CLEAN"
        "DcxLampTest" -> return "ROBOT_POWER_UP"
        "DcxSuspend" -> return "ROBOT_POWER_DOWN"
    }
    when (st.o("statusIndicator")?.s("type")) {
        "READY", "DRAWER_FULL", "LITTER_LOW" -> return "ROBOT_IDLE"
        "CYCLING" -> return "ROBOT_CLEAN"
        "CAT_DETECTED" -> return "ROBOT_CAT_DETECT"
        "BONNET_REMOVED" -> return "ROBOT_BONNET"
        "OFF" -> return "ROBOT_POWER_OFF"
    }
    val old = st.s("status") ?: st.s("robotStatus")
    val n = old?.trim()?.uppercase().orEmpty()
    return when {
        n in LR4_STATUSES -> n
        n == "READY" || n == "IDLE" -> "ROBOT_IDLE"
        "CLEAN" in n || "DUMP" in n -> "ROBOT_CLEAN"
        "CAT" in n -> "ROBOT_CAT_DETECT"
        "POWER" in n && "UP" in n -> "ROBOT_POWER_UP"
        "OFF" in n -> "ROBOT_POWER_OFF"
        "POWER" in n -> "ROBOT_POWER_DOWN"
        else -> st.s("state") ?: old
    }
}

/** An LR5 robot from the API's robot list in the LR4 API's shape (see [Robot]); `lr5` marks it for commands and activity. */
fun lr5RobotJson(raw: JsonObject): JsonObject {
    val st = raw.o("state") ?: NO_OBJECT
    val panel = raw.o("panelSettings"); val light = raw.o("nightLightSettings")
    val indicator = st.o("statusIndicator")?.s("type")
    val fw = st.o("firmwareVersions")
    fun version(key: String, old: String? = null) = fw?.o(key)?.s("value") ?: fw?.s(key) ?: old?.let { st.s(it) }
    return buildJsonObject {
        put("lr5", true)
        put("unitId", raw.s("serial")); put("serial", raw.s("serial")); put("name", raw.s("name"))
        put("model", when (val t = raw.s("type") ?: st.s("type")) { "LR5" -> "Litter-Robot 5"; "LR5_PRO" -> "Litter-Robot 5 Pro"; null -> "Litter-Robot 5"; else -> t })
        put("isOnline", st.b("isOnline") && indicator != "OFFLINE")
        // Only a clear "Off" reads as off: a missing value shouldn't show a working robot as powered down.
        put("unitPowerStatus", if (st.s("powerStatus")?.equals("off", ignoreCase = true) == true) "OFF" else "ON")
        lr5Status(st)?.let { put("robotStatus", it) }
        when (st.s("cycleState") ?: st.s("robotCycleState")) {
            "StCatDetect", "CYCLE_STATE_CAT_DETECT" -> put("robotCycleState", "CYCLE_STATE_CAT_DETECT")
            "StPause", "CYCLE_STATE_PAUSE" -> put("robotCycleState", "CYCLE_STATE_PAUSE")
        }
        if (st.s("displayCode") in setOf("DcCatDetect", "DC_CAT_DETECT")) put("displayCode", "DC_CAT_DETECT")
        put("sleepStatus", if (st.b("isSleeping")) "SLEEPING" else "WAKE")
        st.d("dfiLevelPercent")?.let { put("DFILevelPercent", it) }
        put("isDFIFull", st.b("isDrawerFull") || st.s("displayCode") == "DcDfiFull" || indicator == "DRAWER_FULL")
        st.d("litterLevelPercent")?.let { put("litterLevelPercentage", it) }
        st.s("globeLitterLevelIndicator")?.let { put("litterLevelState", it.uppercase()) }
        put("isKeypadLockout", (panel?.s("isKeypadLocked") ?: st.s("isKeypadLockout")) == "true")
        light?.s("mode")?.let { put("nightLightMode", it.uppercase()) }
        light?.i("brightness")?.let { put("nightLightBrightness", it) }
        when (panel?.s("displayIntensity")?.lowercase()) { "low" -> 25; "medium" -> 50; "high" -> 100; else -> null }?.let { put("panelBrightnessHigh", it) }
        raw.o("litterRobotSettings")?.i("cycleDelay")?.let { put("cleanCycleWaitTime", it) }
        st.i("scoopsSaved")?.let { put("scoopsSavedCount", it) }
        st.i("odometerCleanCycles")?.let { put("odometerCleanCycles", it) }
        // No hopper fitted: nothing, so it reads "Not installed". A fitted one switched off still says it's installed.
        if (st.s("isHopperInstalled") != "false") when (val h = (st.o("hopperStatusIndicator")?.s("value") ?: st.s("hopperStatus"))?.uppercase()) {
            null -> {}
            "DISABLED" -> { put("hopperStatus", h); put("isHopperRemoved", true) }
            else -> put("hopperStatus", h)
        }
        // The LR5 reports signal strength without the minus sign (58 for -58 dBm).
        st.i("wifiRssi")?.let { put("wifiRssi", if (it > 0) -it else it) }
        st.d("weightSensor")?.let { put("catWeight", it / 100) }
        (st.s("setupDateTime") ?: raw.s("setupDateTime"))?.let { put("setupDateTime", it) }
        (st.s("lastSeen") ?: raw.s("lastSeen"))?.let { put("lastSeen", it) }
        putJsonObject("weekdaySleepModeEnabled") {
            raw.a("sleepSchedules").forEach { d ->
                putJsonObject(WEEK.getOrNull(d.i("dayOfWeek") ?: -1) ?: return@forEach) {
                    put("sleepTime", d.i("sleepTime") ?: 0); put("wakeTime", d.i("wakeTime") ?: 0); put("isEnabled", d.b("isEnabled"))
                }
            }
        }
        val wifi = version("wifiVersion", "espFirmwareVersion")
        wifi?.let { put("espFirmware", it) }
        listOf("ESP" to wifi, "MCU" to version("mcuVersion", "stmFirmwareVersion"), "CAM" to version("cameraVersion"),
            "EDGE" to version("edgeVersion"), "AI" to version("aiVersion"))
            .filter { it.second != null }.takeIf { it.isNotEmpty() }?.let { v -> put("firmwareLabel", v.joinToString(" / ") { "${it.first} ${it.second}" }) }
    }
}

/**
 * LR5 activity rows as LR4 ones, so charts, visits and alerts work unchanged. Known from pylitterbot: `type`
 * PET_VISIT (`petWeight` = lbs × 100), CYCLE_COMPLETED, CAT_DETECT, CYCLE_INTERRUPTED, LITTER_LOW, OFFLINE. Any
 * other type is kept as "lr5:TYPE" and listed under a plain label, so nothing a tester's robot reports is lost.
 */
fun lr5Acts(rows: List<JsonObject>): List<Act> = rows.mapNotNull { a ->
    val ts = a.s("timestamp")?.let(::parseTs) ?: return@mapNotNull null
    val type = a.s("type")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
    // A weight outside what a cat can weigh means the unit isn't what we think: keep the visit, not the number.
    val lbs = a.d("petWeight")?.div(100)?.takeIf { it in 0.5..60.0 }
    when {
        type == "PET_VISIT" && lbs != null -> Act(ts, "catWeight", lbs.toString())
        type == "CYCLE_COMPLETED" -> Act(ts, "robotCycleStatusIdle")
        type == "CAT_DETECT" -> Act(ts, "robotStatusCatDetect")
        type == "CYCLE_INTERRUPTED" -> Act(ts, "robotCycleStateCatDetect")
        else -> Act(ts, "lr5:$type", valueString = a.s("subtype"))
    }
}

/** "lr5:LITTER_LOW" → "Litter low": the activity list's label for an LR5 row with no LR4 counterpart. */
fun lr5ActLabel(value: String): String =
    value.removePrefix("lr5:").replace('_', ' ').trim().lowercase().replaceFirstChar(Char::uppercase).ifEmpty { "Activity" }

/**
 * Walks a robot's activity newest first, a page at a time, until rows are older than [stopAt] (what the phone
 * already has), a page comes back empty, or [maxPages] is reached. A short page doesn't end it: the server may
 * give fewer rows than asked. Whether it honours `offset` isn't confirmed either, so a page that starts like the
 * last one stops it, as do rows whose times can't be read (there'd be no telling when to stop).
 */
suspend fun lr5Pages(stopAt: Long?, page: Int = 100, maxPages: Int = 10, fetch: suspend (limit: Int, offset: Int) -> List<JsonObject>): List<JsonObject> {
    val out = mutableListOf<JsonObject>()
    var first: JsonObject? = null
    for (n in 0 until maxPages) {
        val rows = fetch(page, out.size)
        if (rows.isEmpty() || rows.first() == first) break
        first = rows.first()
        out += rows
        val oldest = rows.mapNotNull { it.s("timestamp")?.let(::parseTs) }.minOrNull()
        if (oldest == null || (stopAt != null && oldest < stopAt)) break
    }
    return out.distinct() // pages can overlap when a new row arrives between two of them
}

/** The list in a response: the array itself, or one wrapped in an object under a usual name. */
fun lr5List(e: JsonElement?, depth: Int = 0): List<JsonObject> = when (e) {
    is JsonArray -> e.mapNotNull { it as? JsonObject }
    is JsonObject -> LIST_NAMES.firstNotNullOfOrNull { e[it] as? JsonArray }?.mapNotNull { it as? JsonObject }
        ?: LIST_NAMES.firstNotNullOfOrNull { e[it] as? JsonObject }?.takeIf { depth < 2 }?.let { lr5List(it, depth + 1) }.orEmpty()
    else -> emptyList()
}
private val LIST_NAMES = listOf("robots", "activities", "items", "data", "results")

/** One request to the LR5 API: [path] comes after the robot's own address. */
data class Lr5Call(val method: String, val path: String, val body: JsonObject)

/**
 * The LR5 request for one of the app's (LR4-named) commands, or null when the LR5 has no known equivalent.
 * From pylitterbot: actions are a POST of `{"type": …}` to the robot's commands, settings are a PATCH of the robot.
 */
fun lr5Call(command: String, value: String? = null): Lr5Call? {
    fun action(type: String) = Lr5Call("POST", "/commands", buildJsonObject { put("type", type) })
    fun setting(group: String, f: JsonObjectBuilder.() -> Unit) = Lr5Call("PATCH", "", buildJsonObject { putJsonObject(group, f) })
    val arg = value?.let { runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull() }
    return when (command) {
        "cleanCycle" -> action("CLEAN_CYCLE")
        "powerOn" -> action("POWER_ON")
        "powerOff" -> action("POWER_OFF")
        "shortResetPress" -> action("REMOTE_RESET")
        "replaceFilter" -> action("CHANGE_FILTER")
        "keyPadLockOutOn" -> setting("panelSettings") { put("isKeypadLocked", true) }
        "keyPadLockOutOff" -> setting("panelSettings") { put("isKeypadLocked", false) }
        "nightLightModeOn" -> setting("nightLightSettings") { put("mode", "On") }
        "nightLightModeOff" -> setting("nightLightSettings") { put("mode", "Off") }
        "nightLightModeAuto" -> setting("nightLightSettings") { put("mode", "Auto") }
        "setNightLightValue" -> arg?.i("nightLightPower")?.let { v -> setting("nightLightSettings") { put("brightness", v.coerceIn(0, 100)) } }
        "panelBrightnessLow" -> setting("panelSettings") { put("displayIntensity", "Low") }
        "panelBrightnessMed" -> setting("panelSettings") { put("displayIntensity", "Medium") }
        "panelBrightnessHigh" -> setting("panelSettings") { put("displayIntensity", "High") }
        "setClumpTime" -> arg?.i("clumpTime")?.let { v -> setting("litterRobotSettings") { put("cycleDelay", v) } }
        else -> null
    }
}

// ---------- troubleshooting: what the API really said ----------

/** One call to the LR5 API as it happened. Held in memory only, and only ever leaves the phone through [Redactor]. */
data class Lr5Entry(val at: Long, val method: String, val path: String, val request: JsonElement?, val status: Int?, val response: JsonElement?, val note: String?)

/** The last calls to the LR5 API, newest last. Never written to disk; cleared on sign-out. */
@OptIn(ExperimentalAtomicApi::class)
object Lr5Log {
    private const val KEEP = 60
    // Calls come from the screen and the background check at once: the list is swapped whole, and a swap that lost a race is redone.
    private val entries = AtomicReference(listOf<Lr5Entry>())

    fun add(e: Lr5Entry) {
        val trimmed = e.copy(response = e.response?.let(::lr5Trim))
        while (true) { val now = entries.load(); if (entries.compareAndSet(now, (now + trimmed).takeLast(KEEP))) return }
    }
    fun snapshot(): List<Lr5Entry> = entries.load()
    fun clear() = entries.store(emptyList())
}

/** Keeps the first [max] items of a long list (alone or inside an object), with a count of the rest: enough to see its shape. */
internal fun lr5Trim(e: JsonElement, max: Int = 20): JsonElement = when {
    e is JsonArray && e.size > max -> JsonArray(e.take(max) + JsonPrimitive("… ${e.size - max} more"))
    e is JsonObject -> JsonObject(e.mapValues { (_, v) -> if (v is JsonArray) lr5Trim(v, max) else v })
    else -> e
}

/**
 * Makes API data safe to post in a public bug report: what identifies the owner, the robot or the home is replaced,
 * what describes the robot's behaviour (states, numbers, times, settings) stays. Decided by the field's name, so a
 * field we have never seen is still covered when it's named like an id, a name, a secret, an address or a link.
 * The same value always gets the same placeholder ("<serial-1>"), so rows can still be matched to each other.
 */
class Redactor(known: Map<String, String> = emptyMap()) {
    private val seen = LinkedHashMap<String, String>()
    private val counts = HashMap<String, Int>()

    init { known.forEach { (value, kind) -> if (value.isNotBlank()) label(value, kind) } }

    private fun label(value: String, kind: String): String = seen.getOrPut(value) {
        val n = (counts[kind] ?: 0) + 1
        counts[kind] = n
        "<$kind-$n>"
    }

    /** Free text (an error message, a path): known values and anything shaped like an address, a link, a token or a serial. */
    fun text(s: String): String {
        seen[s]?.let { return it } // a whole value we know, however short
        var out = s
        seen.entries.filter { it.key.length >= 3 }.sortedByDescending { it.key.length }.forEach { (v, p) -> out = out.replace(v, p) }
        out = TOKEN.replace(out, "<token>")
        out = URL.replace(out, "<url>")
        out = EMAIL.replace(out, "<email>")
        out = MAC.replace(out, "<mac>")
        out = IP.replace(out, "<ip>")
        out = UUID.replace(out) { label(it.value, "id") }
        out = HEX.replace(out, "<removed>")
        return SERIAL.replace(out) { label(it.value, "serial") }
    }

    /** A field's name: kept, unless the API used an id, a serial or the like as the name (a list keyed by pet, say). */
    fun key(k: String): String = text(k).let { if (NUMBER.matches(it)) label(it, "id") else it }

    fun json(e: JsonElement, key: String = "", opaque: Boolean = false): JsonElement = when (e) {
        is JsonObject -> JsonObject(e.entries.associate { (k, v) -> key(k) to json(v, k, opaque || isOpaque(k)) })
        is JsonArray -> JsonArray(e.map { json(it, key, opaque) })
        is JsonNull -> e
        is JsonPrimitive -> primitive(e, key, opaque)
    }

    private fun primitive(p: JsonPrimitive, key: String, opaque: Boolean): JsonElement {
        if (!p.isString && p.booleanOrNull != null) return p
        val w = words(key); val last = w.lastOrNull(); val v = p.content
        return when {
            opaque || w.any { it in SECRET } -> JsonPrimitive("<removed>")
            "serial" in w -> JsonPrimitive(label(v, "serial"))
            "email" in w -> JsonPrimitive("<email>")
            last in ID || last in WHOSE || key == "mid" || key == "sub" -> JsonPrimitive(label(v, "id"))
            // Text under a pet's field is its name or an id (its weight, a number, is what we're after); so is text shaped like "evt-0012".
            p.isString && ("pet" in w || "pets" in w || ID_LIKE.matches(v)) -> JsonPrimitive(label(v, "id"))
            last in NAME -> JsonPrimitive(label(v, "name"))
            w.any { it in ZONE } -> JsonPrimitive("<timezone>")
            w.any { it in LINK } -> JsonPrimitive("<url>")
            w.any { it in PLACE } -> JsonPrimitive("<removed>")
            p.isString -> JsonPrimitive(text(v))
            else -> p
        }
    }

    /** Camera details (LR5 Pro) are passed through to a camera service we know nothing about: nothing in them is kept. */
    private fun isOpaque(key: String) = words(key).let { "camera" in it && ("metadata" in it || "credentials" in it || "session" in it) }

    companion object {
        private val SECRET = setOf("token", "tokens", "secret", "password", "passwd", "key", "keys", "auth", "authorization", "credential", "credentials", "signature", "cookie", "session", "pin")
        private val ID = setOf("id", "ids", "uuid", "guid", "uid", "number")
        /** A field named after who or what it points to ("owner": 123456) holds an id, whatever it looks like. */
        private val WHOSE = setOf("user", "owner", "account", "customer", "household", "member", "pet", "pets", "cat", "device")
        private val NAME = setOf("name", "names", "nickname", "username")
        private val ZONE = setOf("timezone", "tz", "zone")
        private val LINK = setOf("url", "urls", "uri", "link", "href", "thumbnail", "image", "photo", "picture", "avatar")
        private val PLACE = setOf("mac", "ssid", "bssid", "ip", "ipv4", "ipv6", "address", "lat", "latitude", "lon", "lng", "longitude",
            "location", "city", "zip", "postal", "postcode", "country", "street", "host", "hostname", "port", "phone",
            "network", "gateway", "subnet", "dns", "geo", "coordinates")
        private val TOKEN = Regex("""eyJ[A-Za-z0-9_-]{8,}(\.[A-Za-z0-9_-]+){0,2}""")
        private val URL = Regex("""\b([A-Za-z][A-Za-z0-9+.-]*://|(stun|turn|turns|mailto):)[^\s"'<>]+""")
        private val IP = Regex("""\b(\d{1,3}\.){3}\d{1,3}\b""")
        private val ID_LIKE = Regex("""[A-Za-z]{2,10}[-_][A-Za-z0-9_-]*\d[A-Za-z0-9_-]*""")
        private val EMAIL = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
        private val MAC = Regex("""\b[0-9A-Fa-f]{2}([:-][0-9A-Fa-f]{2}){5}\b""")
        private val UUID = Regex("""\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\b""")
        private val HEX = Regex("""\b[0-9a-fA-F]{24,}\b""")
        private val NUMBER = Regex("""[0-9]{3,}""")
        private val SERIAL = Regex("""\bLR[0-9][A-Z0-9]*(-[A-Z0-9]+)*[0-9][A-Z0-9-]*\b""")

        /** "s3ImageURL" → [s3, image, url]; "x-api-key" → [x, api, key]. */
        internal fun words(key: String): List<String> {
            val out = mutableListOf<String>(); val cur = StringBuilder()
            fun flush() { if (cur.isNotEmpty()) { out += cur.toString().lowercase(); cur.clear() } }
            key.forEachIndexed { i, c ->
                val prev = key.getOrNull(i - 1); val next = key.getOrNull(i + 1)
                when {
                    !c.isLetterOrDigit() -> { flush(); return@forEachIndexed }
                    c.isUpperCase() && prev != null && (prev.isLowerCase() || prev.isDigit()) -> flush()
                    c.isUpperCase() && prev != null && prev.isUpperCase() && next != null && next.isLowerCase() -> flush()
                }
                cur.append(c)
            }
            flush()
            return out
        }
    }
}

/** What the diagnostics asked about one robot: its row in the list, then its own record and newest activity (or why not). */
class Lr5Probe(val listed: JsonObject, val detail: Result<JsonElement>?, val activities: Result<JsonElement>?)

private val pretty = Json { prettyPrint = true }
private val HTTP_STATUS = Regex("""^HTTP \d{3}""")
/** Failure messages this app words itself; anything else (the servers' own text, a network error) is reported by its kind only. */
private val OWN_MESSAGES = listOf("Not logged in", "Session expired", "Paused for a few minutes")
private val ROBOT_PATH = Regex("""/robots/([^/?]+)""")

/**
 * The Litter-Robot 5 diagnostics file: the API's answers after [Redactor], how the app read them, and the recent
 * calls. [known] maps the values we already know are personal (serials, account id, email, names) to their kind.
 */
fun lr5Report(appVersion: String, now: Long, known: Map<String, String>, lr4: Result<Int>, listing: Result<JsonElement>,
              probes: List<Lr5Probe>, pets: Int, log: List<Lr5Entry>): String {
    val red = Redactor(known)
    // A refused call's message carries the start of the server's answer as plain text, where a field's name can't tell
    // what's personal: only the status is kept here. The answer itself is under "calls", redacted field by field.
    fun why(e: Throwable?): String {
        val m = e?.message.orEmpty()
        return HTTP_STATUS.find(m)?.value ?: m.takeIf { OWN_MESSAGES.any(m::startsWith) } ?: e?.let { it::class.simpleName } ?: "failed"
    }
    fun path(p: String) = red.text(ROBOT_PATH.replace(p) { "/robots/" + red.json(JsonPrimitive(it.groupValues[1]), "serial").str() })
    fun JsonObjectBuilder.result(name: String, r: Result<JsonElement>?) = when {
        r == null -> put(name, "not asked: the robot has no serial")
        r.isSuccess -> put(name, red.json(lr5Trim(r.getOrThrow(), 30)))
        else -> put("${name}Error", why(r.exceptionOrNull()))
    }
    return pretty.encodeToString(JsonElement.serializer(), buildJsonObject {
        put("app", "meowstache"); put("appVersion", appVersion); put("kind", "lr5-diagnostics")
        put("generatedAt", Instant.fromEpochMilliseconds(now).toString())
        put("note", "Redacted for sharing: serials, ids, names, emails, links, time zone and camera details are replaced. Check it before posting.")
        lr4.fold({ put("lr4Robots", it) }, { put("lr4Error", why(it)) })
        put("pets", pets)
        listing.exceptionOrNull()?.let { put("robotsError", why(it)) }
        listing.getOrNull()?.takeIf { probes.isEmpty() }?.let { put("robotsResponse", red.json(lr5Trim(it, 30))) }
        put("robots", JsonArray(probes.map { p ->
            val mapped = lr5RobotJson(p.listed)
            val rows = lr5List(p.activities?.getOrNull())
            buildJsonObject {
                put("listed", red.json(p.listed))
                result("detail", p.detail)
                put("mapped", red.json(mapped))
                put("shownStatus", red.text(Robot(mapped).status.first))
                result("activities", p.activities)
                putJsonObject("activityTypes") { rows.groupingBy { red.text("${it.s("type")}/${it.s("subtype") ?: "-"}") }.eachCount().forEach { (k, n) -> put(k, n) } }
                putJsonObject("activityFields") {
                    rows.groupBy { red.text(it.s("type").orEmpty()) }.forEach { (type, r) -> put(type, r.flatMap { it.keys }.map(red::key).distinct().sorted().joinToString(" ")) }
                }
                putJsonObject("activityMappedAs") { lr5Acts(rows).groupingBy { red.text(it.value) }.eachCount().forEach { (k, n) -> put(k, n) } }
            }
        }))
        put("calls", JsonArray(log.map { c ->
            buildJsonObject {
                put("at", Instant.fromEpochMilliseconds(c.at).toString()); put("method", c.method); put("path", path(c.path))
                c.request?.let { put("request", red.json(it)) }
                put("status", c.status)
                c.response?.let { put("response", red.json(it)) }
                c.note?.let { put("note", red.text(it)) }
            }
        }))
    })
}
