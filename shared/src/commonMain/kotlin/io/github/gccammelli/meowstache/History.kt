package io.github.gccammelli.meowstache

import kotlinx.serialization.Serializable
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import io.github.gccammelli.meowstache.YearMonth
import io.github.gccammelli.meowstache.ZoneId
import io.github.gccammelli.meowstache.DateTimeFormatter
import io.github.gccammelli.meowstache.Locale

enum class Range {
    WEEK, MONTH, YEAR, ALL;
    val label get() = when (this) { WEEK -> t("Week"); MONTH -> t("Month"); YEAR -> t("Year"); ALL -> t("All") }
}

/** A chart column: readings with start <= day <= end fall into it. */
data class Bucket(val start: LocalDate, val end: LocalDate, val label: String)

fun Long.localDate(zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

/**
 * Week/Month end yesterday, like the official app ("6 October – 12 October" on the 13th).
 * Year is the last 12 calendar months; All is every month since [earliest].
 */
fun buckets(range: Range, today: LocalDate, earliest: LocalDate?): List<Bucket> {
    val yesterday = today.minusDays(1)
    return when (range) {
        Range.WEEK -> (6 downTo 0).map { yesterday.minusDays(it.toLong()) }
            .map { Bucket(it, it, it.dayOfWeek.shortName()) }
        Range.MONTH -> (29 downTo 0).map { yesterday.minusDays(it.toLong()) }
            .map { Bucket(it, it, "${it.dayOfMonth}/${it.monthValue}") }
        Range.YEAR -> (11 downTo 0).map { YearMonth.from(today).minusMonths(it.toLong()) }
            .map { Bucket(it.atDay(1), it.atEndOfMonth(), it.month.shortName()) }
        Range.ALL -> {
            val first = YearMonth.from(earliest ?: today)
            val months = generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= YearMonth.from(today) }.toList()
            months.map { Bucket(it.atDay(1), it.atEndOfMonth(), it.format(DateTimeFormatter.ofPattern("MMM yy", Locale.UK))) }
        }
    }
}

fun rangeTitle(b: List<Bucket>): String {
    if (b.isEmpty()) return ""
    val f = DateTimeFormatter.ofPattern("d MMMM", Locale.UK)
    val fy = DateTimeFormatter.ofPattern("MMM yyyy", Locale.UK)
    val s = b.first().start; val e = b.last().end
    return if (s.year == e.year && e.toEpochDay() - s.toEpochDay() < 40) "${s.format(f)} – ${e.format(f)}" else "${s.format(fy)} – ${e.format(fy)}"
}

/** Mean weight per bucket, null where there were no readings. */
fun weightSeries(readings: List<Reading>, b: List<Bucket>, zone: ZoneId = ZoneId.systemDefault()): List<Double?> {
    val byDay = readings.groupBy { it.ts.localDate(zone) }
    return b.map { bk ->
        val v = byDay.filterKeys { it in bk.start..bk.end }.values.flatten()
        if (v.isEmpty()) null else v.sumOf { it.lbs } / v.size
    }
}

/** Every reading in the buckets' span, placed by time: [xs] and [labelXs] are 0..1 fractions across the whole span. */
class TimedWeights(val lbs: List<Double>, val xs: List<Double>, val labelXs: List<Double>)

fun timedWeights(readings: List<Reading>, b: List<Bucket>, zone: ZoneId = ZoneId.systemDefault()): TimedWeights {
    if (b.isEmpty()) return TimedWeights(emptyList(), emptyList(), emptyList())
    fun ms(d: LocalDate) = d.atStartOfDayIn(zone).toEpochMilliseconds()
    val from = ms(b.first().start); val to = ms(b.last().end.plusDays(1)); val span = (to - from).toDouble()
    val inside = readings.filter { it.ts in from until to }.sortedBy { it.ts }
    return TimedWeights(inside.map { it.lbs }, inside.map { (it.ts - from) / span },
        b.map { (((ms(it.start) + ms(it.end.plusDays(1))) / 2) - from) / span })
}

fun countSeries(timestamps: List<Long>, b: List<Bucket>, zone: ZoneId = ZoneId.systemDefault()): List<Int> {
    val days = timestamps.map { it.localDate(zone) }
    return b.map { bk -> days.count { it in bk.start..bk.end } }
}

fun dayReadings(readings: List<Reading>, day: LocalDate, zone: ZoneId = ZoneId.systemDefault()) =
    readings.filter { it.ts.localDate(zone) == day }

/**
 * Minutes each visit lasted, keyed by the weight reading's timestamp.
 * The API has no duration field, so it is estimated from the robot activity log:
 * from the "cat detected" event before the weighing to the cat leaving, which is
 * the next clean cycle start minus the cycle-delay wait. "Cat detected" is logged a few seconds
 * after the cat steps in; adding 9 s per visit matched the official app's figures for both pets
 * (5.3 and 3.5 min on 12 Oct 2026, 2 visits each).
 * shortcut: estimate only; replace with the server value if a duration field turns up.
 */
private const val DETECT_LAG_MS = 9_000L

fun visitDurations(weights: List<Reading>, acts: List<Act>, waitMin: Int): Map<Long, Double> {
    // Readings with no activity row of their own count as weighings at their own time.
    val rows = acts.filter { it.value == "catWeight" }.map { it.ts }
    val extra = weights.filter { w -> rows.none { kotlin.math.abs(it - w.ts) < 120_000 } }.map { Act(it.ts, "catWeight") }
    val perWeighing = weighingMinutes(acts + extra, waitMin)
    val times = perWeighing.keys
    val out = HashMap<Long, Double>()
    for (w in weights) {
        // A pet's reading may come from the weight API, seconds off its activity row: use the nearest row.
        val t = times.filter { kotlin.math.abs(it - w.ts) < 120_000 }.minByOrNull { kotlin.math.abs(it - w.ts) } ?: continue
        out[w.ts] = perWeighing.getValue(t)
    }
    return out
}

/**
 * Minutes per "catWeight" activity row. One span runs from a "cat detected" to the next clean cycle; usually it holds
 * one weighing. When cats go back to back the robot logs one detection and one cycle for all of them, so the span is
 * split: each cat arrives about [lag] before its weighing (but not before the previous cat left), and every cat but the
 * last leaves about [tail] after its weighing (but before the next one arrived). [lag] and [tail] are this robot's
 * own medians from single-cat spans, so they follow its sensor timing.
 */
fun weighingMinutes(acts: List<Act>, waitMin: Int): Map<Long, Double> {
    val detects = acts.filter { it.value == "robotStatusCatDetect" }.map { it.ts }.sorted()
    val dumps = acts.filter { it.value == "robotCycleStatusDump" }.map { it.ts }.sorted()
    val wait = waitMin * 60_000L
    val spans = acts.filter { it.value == "catWeight" }.map { it.ts }.sorted().mapNotNull { w ->
        val start = detects.lastOrNull { it <= w && w - it < 15 * 60_000 } ?: return@mapNotNull null
        val dump = dumps.firstOrNull { it > w && it - w < 90 * 60_000 } ?: return@mapNotNull null
        Triple(start, dump, w)
    }.groupBy({ it.first to it.second }, { it.third })
    fun median(xs: List<Long>, fallback: Long) = xs.sorted().let { if (it.isEmpty()) fallback else it[it.size / 2] }
    val singles = spans.filter { it.value.size == 1 }
    val lag = median(singles.map { (k, ws) -> ws[0] - k.first }, 70_000L).coerceIn(20_000L, 180_000L)
    val tail = median(singles.map { (k, ws) -> maxOf(k.second - wait, ws[0]) - ws[0] }, 60_000L).coerceIn(0L, 300_000L)
    val out = HashMap<Long, Double>()
    for ((k, ws) in spans) {
        val (detect, dump) = k
        var prevEnd = detect
        ws.forEachIndexed { i, w ->
            val start = if (i == 0) detect else maxOf(prevEnd, w - lag)
            val end = if (i == ws.lastIndex) maxOf(dump - wait, w) else minOf(w + tail, ws[i + 1] - lag).coerceAtLeast(w)
            out[w] = (end - start + DETECT_LAG_MS) / 60_000.0
            prevEnd = end
        }
    }
    return out
}

/**
 * Official-app-style label for an activity row, or null for rows the official app hides. [t] translates it
 * (in the chosen language by default); the CSV export passes `{ it }` to keep the English.
 */
fun actLabel(a: Act, t: (String) -> String = I18n::tr): String? = when (a.value) {
    "robotCycleStatusIdle" -> t("Cycle completed")
    "litterHopperDispensed" -> t("Litter dispensed")
    "catWeight" -> t("Weight recorded")
    "robotStatusCatDetect" -> t("Cat detected")
    "robotCycleStateCatDetect" -> t("Cycle interrupted")
    "DFIFullFlagOn" -> t("Waste drawer full")
    "bonnetRemovedYes" -> t("Bonnet removed")
    "catDetectStuckLaser" -> t("Cat sensor fault")
    "powerTypeDC" -> t("Battery backup")
    "globeMotorFaultStatusFaultOvertorqueSlope" -> t("Globe motor fault")
    else -> null // internal rows (dump, odometer, drawer %, …) the official app doesn't list
}

/**
 * The pet weight API only returns about the last week, but the robot activity log keeps every
 * weighing ("catWeight", lbs) since setup without saying whose it was. Readings the API knows
 * keep their pet; the rest are walked newest→oldest and given to the pet whose running weight
 * is closest, so slow growth or loss is followed back in time.
 * shortcut: nearest-weight guess; pets within ~0.5 lb of each other can get mixed up.
 */
fun attributeWeights(known: Map<String, List<Reading>>, acts: List<Act>): Map<String, List<Reading>> {
    val est = known.filterValues { it.isNotEmpty() }.mapValues { (_, r) -> r.minBy { it.ts }.lbs }.toMutableMap()
    if (est.isEmpty()) return known
    val knownTs = known.values.flatten().map { it.ts }.sorted()
    val out = known.mapValues { it.value.toMutableList() }.toMutableMap()
    val events = acts.filter { it.value == "catWeight" }.sortedByDescending { it.ts }
    for (a in events) {
        val lbs = a.actionValue?.toDoubleOrNull()?.takeIf { it > 0 } ?: continue
        val i = knownTs.binarySearch(a.ts).let { if (it < 0) -it - 1 else it }
        val near = listOfNotNull(knownTs.getOrNull(i), knownTs.getOrNull(i - 1)).any { kotlin.math.abs(it - a.ts) < 120_000 }
        if (near) continue
        val pet = est.minBy { kotlin.math.abs(it.value - lbs) }.key
        out.getOrPut(pet) { mutableListOf() } += Reading(a.ts, lbs)
        est[pet] = est.getValue(pet) * 0.8 + lbs * 0.2
    }
    return out.mapValues { (_, l) -> l.sortedBy { it.ts } }
}

// ---------- Pet alerts ----------

/** The old single target weight. Only read from saved settings, then turned into a [WeightRange] by [migrateRanges]. */
@Serializable
data class Target(val lbs: Double, val setAt: Long)

/**
 * A pet's healthy weight range, in lbs like every weight in the app, set on the pet's profile ([LocalData.weightRanges]).
 * With the pet's "out of range" alert on, alerts fire when the daily average leaves it (below or above) and when it
 * comes back. [setAt] hides changes from before it was set.
 */
@Serializable
data class WeightRange(val minLbs: Double, val maxLbs: Double, val setAt: Long) {
    /** -1 below the range, 0 inside it (bounds included), 1 above it. */
    fun side(lbs: Double): Int = when { lbs < minLbs -> -1; lbs > maxLbs -> 1; else -> 0 }

    companion object {
        /** How far either side of a single weight a range starts: ±5%, about ±0.2 kg for a 4.5 kg cat. */
        const val SPREAD = 0.05
        fun around(lbs: Double, setAt: Long) = WeightRange(lbs * (1 - SPREAD), lbs * (1 + SPREAD), setAt)
    }
}

@Serializable
data class AlertSettings(
    val noVisitEnabled: Boolean = false,
    val noVisitDays: Double = 1.0,
    val tooManyEnabled: Boolean = false,
    val tooManyVisits: Int = 8,
    /** Pet id → when its "notify when out of range" alert was turned on; the range itself is on the pet's profile. */
    val rangeAlerts: Map<String, Long> = emptyMap(),
    /** 1.2.1 kept the ranges here; [migrateRanges] moves them to [LocalData.weightRanges] and empties it. */
    val ranges: Map<String, WeightRange> = emptyMap(),
    /** Settings saved before ranges existed; [migrateRanges] empties it. */
    val targets: Map<String, Target> = emptyMap(),
    val patternsEnabled: Boolean = false,
    val recapEnabled: Boolean = false,
    val recapHour: Int = 8,
    val robot: RobotTopics = RobotTopics(),
) {
    /** True when some rule that the background check evaluates is on; otherwise the check skips the refresh. */
    val anyCheckedRule: Boolean get() = listOf(
        noVisitEnabled, tooManyEnabled, rangeAlerts.isNotEmpty(), patternsEnabled, recapEnabled,
        robot.usage, robot.errors, robot.updates,
    ).any { it }
}

/**
 * Moves ranges out of the alert settings onto the pets' profiles, keeping their alerts on (they were set to alert):
 * - 1.2.1's `ranges` move as they are.
 * - Older single targets become a ±[WeightRange.SPREAD] range around them.
 * Their alerts count from [now], so weights from before the move never fire a burst of old alerts. A range already on
 * the profile wins, and its alert switch is left as it is.
 */
fun migrateRanges(a: AlertSettings, l: LocalData, now: Long): Pair<AlertSettings, LocalData> {
    if (a.ranges.isEmpty() && a.targets.isEmpty()) return a to l
    val moved = (a.targets.mapValues { WeightRange.around(it.value.lbs, now) } + a.ranges) - l.weightRanges.keys
    return a.copy(rangeAlerts = moved.mapValues { now } + a.rangeAlerts, ranges = emptyMap(), targets = emptyMap()) to
        l.copy(weightRanges = l.weightRanges + moved)
}

/**
 * The official app's push topics, rebuilt on the phone from the robot state and activity log.
 * Topic defaults match the official app's; the whole group starts off so nothing new fires until the user opts in.
 */
@Serializable
data class RobotTopics(
    val usage: Boolean = false,
    val drawerFull: Boolean = true,
    val lowLitter: Boolean = true,
    val cycleComplete: Boolean = false,
    val cycleInterrupted: Boolean = false,
    val catDetected: Boolean = false, // not an official-app topic: fires as soon as a cat is detected, the start of a visit
    val visits: Boolean = false, // not an official-app topic: a summary after each cat visit (GitHub #1)
    val maintenance: Boolean = true,
    val errors: Boolean = false,
    val updates: Boolean = false,
)

/** What [robotAlerts] needs from a robot, so the rules stay pure and testable. */
data class RobotSnapshot(
    val serial: String,
    val name: String,
    val online: Boolean,
    val lastSeen: Long?,
    val litterState: String?,
    val setup: Long?,
    val acts: List<Act>,
    val firmwareUpdate: String? = null, // latest version when an update is available
    val visits: List<VisitNote> = emptyList(),
)

/** A recent weighing, ready to announce: who (if attributed), the weight as shown, and the visit's estimated minutes. */
data class VisitNote(val ts: Long, val pet: String?, val weight: String?, val minutes: Double?)

private const val DAY_MS = 86_400_000L

/**
 * Robot notifications. Activity events only count when newer than 6 h, so turning a topic on
 * doesn't replay the whole history; keys include the event time so each one fires once.
 */
fun robotAlerts(now: Long, r: RobotSnapshot, t: RobotTopics, zone: ZoneId = ZoneId.systemDefault()): List<PetAlert> {
    val out = mutableListOf<PetAlert>()
    val n = r.name
    val recent = r.acts.filter { now - it.ts in 0 until 6 * 3_600_000L }
    fun ev(value: String, key: String, title: String, body: String) =
        recent.filter { it.value == value }.forEach { out += PetAlert("robot:$key:${r.serial}:${it.ts}", "", title, body) }
    if (t.usage) {
        if (t.drawerFull) ev("DFIFullFlagOn", "drawer", t("Waste drawer full"), t("{0}'s waste drawer is full. Empty it so cleaning cycles keep running.", n))
        if (t.cycleComplete) ev("robotCycleStatusIdle", "cycle", t("Clean cycle complete"), t("{0} finished a clean cycle.", n))
        if (t.cycleInterrupted) ev("robotCycleStateCatDetect", "interrupted", t("Clean cycle interrupted"), t("{0} paused a clean cycle because a cat was detected.", n))
        if (t.catDetected) ev("robotStatusCatDetect", "detect", t("Cat detected"), t("A cat just went into {0}.", n))
        // One summary per visit, as soon as the cat is weighed. Its length is only known at the next clean cycle
        // (after the robot's cycle delay), so it's added then by quietly updating the same notification.
        if (t.visits) r.visits.filter { now - it.ts in 0 until 6 * 3_600_000L }.forEach { v ->
            val at = Instant.ofEpochMilli(v.ts).atZone(zone).toLocalTime()
            val key = "robot:visit:${r.serial}:${v.ts}"
            fun body(minutes: Double?) = listOfNotNull(v.weight, minutes?.let(::minSec), "at %02d:%02d".format(at.hour, at.minute)).joinToString(" · ")
            out += PetAlert(key, "", t("{0} visited {1}", v.pet ?: t("A cat"), n), body(null))
            if (v.minutes != null) out += PetAlert("$key:length", "", t("{0} visited {1}", v.pet ?: t("A cat"), n), body(v.minutes), slot = key, update = true)
        }
        if (t.lowLitter && r.litterState in setOf("LOW", "EMPTY", "REFILL"))
            out += PetAlert("robot:litter:${r.serial}:${now.localDate(zone)}", "", t("Low litter"), t("{0} is low on litter. Top it up to the fill line.", n))
        if (t.maintenance && r.setup != null && now > r.setup) {
            val k = (now - r.setup) / (90 * DAY_MS)
            if (k >= 1) out += PetAlert("robot:deepclean:${r.serial}:$k", "", t("Time for a deep clean"),
                t("It's been about 3 months: a full clean of the globe and base keeps the robot working well for longer."))
        }
    }
    if (t.errors) {
        mapOf("bonnetRemovedYes" to t("Bonnet removed"), "catDetectStuckLaser" to t("Cat sensor fault"),
            "globeMotorFaultStatusFaultOvertorqueSlope" to t("Globe motor fault"), "powerTypeDC" to t("Running on battery backup"),
        ).forEach { (v, label) -> ev(v, "err:$v", "$n: $label", t("{0} reported by {1}. Check the robot.", label, n)) }
        if (!r.online) {
            val since = r.lastSeen ?: now
            val h = (now - since) / 3_600_000L
            if (h >= 1) out += PetAlert("robot:offline:${r.serial}:$since:${if (h >= 24) 24 else 1}", "", t("{0} offline", n),
                if (h >= 24) t("⚠️ {0} has been offline for 24 hours. Check its connectivity.", n) else t("⚠️ {0} has been offline for 1 hour. Check its connectivity.", n))
        }
    }
    if (t.updates && r.firmwareUpdate != null)
        out += PetAlert("robot:fw:${r.serial}:${r.firmwareUpdate}", "", t("Software update available"), t("A firmware update is available for {0}: {1}.", n, r.firmwareUpdate))
    return out
}

/**
 * The user's own fixes to weight attribution (the official app's "Reassign / Unassign weight"):
 * reading time → pet id, or "" to drop the reading from every pet.
 */
fun applyWeightOverrides(history: Map<String, List<Reading>>, overrides: Map<Long, String>): Map<String, List<Reading>> {
    if (overrides.isEmpty()) return history
    val all = history.values.flatten().associateBy { it.ts }
    val out = history.mapValues { (_, l) -> l.filter { it.ts !in overrides }.toMutableList() }.toMutableMap()
    for ((ts, pet) in overrides) {
        val r = all[ts] ?: continue
        if (pet.isNotEmpty()) out.getOrPut(pet) { mutableListOf() } += r
    }
    return out.mapValues { (_, l) -> l.sortedBy { it.ts } }
}

/**
 * One notification. [slot] is the notification it shows as (normally its own key); an [update] quietly rewrites the
 * notification already posted in that slot, if it's still showing, rather than buzzing again.
 */
/** New alerts to post: an update whose original is new too (the phone was offline meanwhile) goes out instead of it, as a normal notification. */
fun mergeUpdates(fresh: List<PetAlert>): List<PetAlert> {
    val updated = fresh.filter { it.update }.map { it.slot }.toSet()
    val newSlots = fresh.filter { !it.update }.map { it.slot }.toSet()
    return fresh.filter { it.update || it.slot !in updated }.map { if (it.update && it.slot in newSlots) it.copy(update = false) else it }
}

data class PetAlert(val key: String, val petId: String, val title: String, val body: String, val slot: String = key, val update: Boolean = false)

/**
 * Pure alert rules; the worker dedupes on [PetAlert.key] so each condition fires once.
 * - No visit for N days (once per gap).
 * - More than the threshold visits in the last 24 h (once per pet per day).
 * - With the pet's range alert on, a finished day's mean weight leaving its healthy range ([ranges], from the pet's
 *   profile) below or above, or coming back (once per change and day).
 *   Daily means are used because single readings jitter by ±0.1 kg.
 */
fun evaluateAlerts(
    now: Long,
    pets: List<Pair<String, String>>,
    weights: Map<String, List<Reading>>,
    s: AlertSettings,
    ranges: Map<String, WeightRange>,
    fmt: (Double) -> String,
    zone: ZoneId = ZoneId.systemDefault(),
): List<PetAlert> {
    val out = mutableListOf<PetAlert>()
    val today = now.localDate(zone)
    for ((id, name) in pets) {
        val r = weights[id].orEmpty().sortedBy { it.ts }
        val last = r.lastOrNull()?.ts
        if (s.noVisitEnabled && last != null && now - last >= s.noVisitDays * 86_400_000L) {
            out += PetAlert("novisit:$id:$last", id, t("{0} hasn't used the Litter-Robot", name),
                tp("No visits from {1} in the last {0} day.", "No visits from {1} in the last {0} days.", s.noVisitDays, name))
        }
        if (s.tooManyEnabled) {
            val n = r.count { now - it.ts in 0 until 86_400_000L }
            if (n > s.tooManyVisits) {
                out += PetAlert("toomany:$id:$today", id, t("{0} is visiting a lot", name),
                    tp("{1} used the Litter-Robot {0} time in the last 24 hours (limit {2}).", "{1} used the Litter-Robot {0} times in the last 24 hours (limit {2}).", n, name, s.tooManyVisits))
            }
        }
        val alertsOn = s.rangeAlerts[id] ?: continue
        val range = ranges[id] ?: continue
        val from = maxOf(range.setAt, alertsOn)
        // Only weighings from after the range was set and its alert turned on count, so neither a day's mean nor the
        // day it is compared with mixes in old readings. Whole days only: today's mean of a reading or two would
        // jitter, and a sent alert can't be taken back.
        val byDay = r.filter { it.ts >= from && it.ts.localDate(zone) < today }.groupBy { it.ts.localDate(zone) }.entries.sortedBy { it.key }.associate { it.key to it.value }
        val daily = byDay.mapValues { (_, v) -> v.sumOf { it.lbs } / v.size }
        val days = daily.keys.toList()
        val span = "${fmt(range.minLbs)}–${fmt(range.maxLbs)}"
        for (i in 1 until days.size) {
            val day = days[i]
            val cur = daily.getValue(day)
            val side = range.side(cur)
            if (side == range.side(daily.getValue(days[i - 1]))) continue
            val key = "range:$id:$day:$side"
            val d = day.dayOfMonth; val m = day.monthValue; val w = fmt(cur)
            out += when (side) {
                -1 -> PetAlert(key, id, t("{0} is below the healthy weight range", name), t("{0}'s average weight on {1}/{2} was {3}, under the {4} range.", name, d, m, w, span))
                1 -> PetAlert(key, id, t("{0} is above the healthy weight range", name), t("{0}'s average weight on {1}/{2} was {3}, over the {4} range.", name, d, m, w, span))
                else -> PetAlert(key, id, t("{0} is back in the healthy weight range", name), t("{0}'s average weight on {1}/{2} was {3}, within {4}.", name, d, m, w, span))
            }
        }
    }
    return out
}

// ---------- Premium-style insights ----------

/** "today" for a chart paged [offset] periods back; All doesn't page. */
fun pagedToday(range: Range, today: LocalDate, offset: Int): LocalDate = when (range) {
    Range.WEEK -> today.minusDays(7L * offset)
    Range.MONTH -> today.minusDays(30L * offset)
    Range.YEAR -> today.minusYears(offset.toLong())
    Range.ALL -> today
}

data class Visit(val ts: Long, val lbs: Double, val minutes: Double?)

data class DayStats(val day: LocalDate, val visits: List<Visit>) {
    val meanLbs: Double? get() = visits.takeIf { it.isNotEmpty() }?.let { v -> v.sumOf { it.lbs } / v.size }
    val totalMinutes: Double? get() = visits.mapNotNull { it.minutes }.takeIf { it.isNotEmpty() }?.sum()
    /** Hour with the most visits; ties go to the one with more litter-box time. */
    fun peakHour(zone: ZoneId = ZoneId.systemDefault()): Int? =
        visits.groupBy { Instant.ofEpochMilli(it.ts).atZone(zone).hour }
            .maxWithOrNull(compareBy({ it.value.size }, { e -> e.value.sumOf { it.minutes ?: 0.0 } }))?.key
}

fun dayStats(readings: List<Reading>, durations: Map<Long, Double>, day: LocalDate, zone: ZoneId = ZoneId.systemDefault()) =
    DayStats(day, readings.filter { it.ts.localDate(zone) == day }.map { Visit(it.ts, it.lbs, durations[it.ts]) })

enum class Metric {
    VISITS, WEIGHT, DURATION;
    val label get() = when (this) { VISITS -> t("Visits"); WEIGHT -> t("Weight"); DURATION -> t("Duration") }
}

/** A day that stands out from the pet's own previous 4 weeks. */
data class Pattern(val metric: Metric, val day: LocalDate, val baseline: Double, val value: Double, val significant: Boolean) {
    val up get() = value > baseline
    /** Stable id for dismissing it: one pattern per pet, metric and day. */
    fun key(petId: String) = "$petId|$metric|$day"
    fun text(weight: (Double) -> String): String {
        val dir = if (up) t("Increased") else t("Decreased")
        val from = when (metric) { Metric.WEIGHT -> weight(baseline); Metric.DURATION -> "%.0f min".format(baseline); else -> "%.0f".format(baseline) }
        val to = when (metric) { Metric.WEIGHT -> weight(value); Metric.DURATION -> "%.0f min".format(value); else -> "%.0f".format(value) }
        val ratio = if (baseline > 0) value / baseline else 0.0
        val size = if (metric != Metric.WEIGHT && ratio >= 2) "%.0fX".format(ratio) else "%.0f%%".format(kotlin.math.abs(ratio - 1) * 100)
        return t("{0}: {1} {2} from {3} to {4}", metric.label, dir, size, from, to)
    }
}

/**
 * Premium "Patterns": compares one day with the 28 days before it (needs 7+ days of baseline).
 * Visits and duration must move by at least half/double and clear 2–2.5 standard deviations;
 * weight must move 3% (notable) or 5% (significant) and clear the same spread.
 */
fun detectPatterns(readings: List<Reading>, durations: Map<Long, Double>, day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<Pattern> {
    if (readings.isEmpty()) return emptyList()
    val first = readings.minOf { it.ts }.localDate(zone)
    val base = (28 downTo 1).map { day.minusDays(it.toLong()) }.filter { it >= first }
    if (base.size < 7 || day < first) return emptyList()
    val stats = (base + day).associateWith { dayStats(readings, durations, it, zone) }
    fun check(metric: Metric, value: (DayStats) -> Double?): Pattern? {
        val v = value(stats.getValue(day)) ?: return null
        val b = base.mapNotNull { value(stats.getValue(it)) }
        if (b.size < 7) return null
        val m = b.average(); val sd = kotlin.math.sqrt(b.sumOf { (it - m) * (it - m) } / b.size)
        val d = kotlin.math.abs(v - m)
        val (notable, significant) = when (metric) {
            Metric.WEIGHT -> (d / m >= 0.03 && d > 2 * sd) to (d / m >= 0.05 && d > 2.5 * sd)
            else -> {
                val minAbs = if (metric == Metric.VISITS) 2.0 else 3.0
                val big = (v >= 2 * m || v <= m / 2) && d >= minAbs
                (big && d > 2 * sd) to (big && d > 2.5 * sd)
            }
        }
        return if (notable) Pattern(metric, day, m, v, significant) else null
    }
    return listOfNotNull(
        check(Metric.VISITS) { it.visits.size.toDouble() },
        check(Metric.WEIGHT) { it.meanLbs },
        check(Metric.DURATION) { it.totalMinutes },
    )
}

/** One line per pet for the daily recap notification. */
fun recapLine(name: String, s: DayStats, weight: (Double) -> String, zone: ZoneId = ZoneId.systemDefault()): String {
    if (s.visits.isEmpty()) return t("{0}: no visits", name)
    val parts = listOfNotNull(
        tp("{0} visit", "{0} visits", s.visits.size),
        s.meanLbs?.let(weight),
        s.totalMinutes?.let(::minSec),
        s.peakHour(zone)?.let { t("peak {0}", hourLabel(it)) },
    )
    return "$name: ${parts.joinToString(" · ")}"
}

/** A visit length as minutes and seconds: "2m 13s", or "48s" under a minute. */
fun minSec(minutes: Double): String {
    val total = kotlin.math.round(minutes * 60).toLong()
    return if (total < 60) "${total}s" else "${total / 60}m ${total % 60}s"
}

fun hourLabel(h: Int) = when { h == 0 -> "12am"; h < 12 -> "${h}am"; h == 12 -> "12pm"; else -> "${h - 12}pm" }
