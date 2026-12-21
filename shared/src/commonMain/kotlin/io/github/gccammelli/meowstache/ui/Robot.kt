package io.github.gccammelli.meowstache.ui

import io.github.gccammelli.meowstache.*
import kotlinx.datetime.daysUntil

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.foundation.layout.width
import io.github.gccammelli.meowstache.has
import io.github.gccammelli.meowstache.haState
import io.github.gccammelli.meowstache.haHidden
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import io.github.gccammelli.meowstache.Act
import io.github.gccammelli.meowstache.Repo
import io.github.gccammelli.meowstache.Robot
import io.github.gccammelli.meowstache.actLabel
import io.github.gccammelli.meowstache.buckets
import io.github.gccammelli.meowstache.s
import io.github.gccammelli.meowstache.i
import io.github.gccammelli.meowstache.o
import io.github.gccammelli.meowstache.b
import androidx.compose.foundation.border
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.text.style.TextAlign
import io.github.gccammelli.meowstache.countSeries
import io.github.gccammelli.meowstache.localDate
import kotlinx.coroutines.launch
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

@Composable
fun RobotScreen(nav: NavHostController, serial: String) {
    val s = state()
    val robot = s.robots.firstOrNull { it.serial == serial } ?: return
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(W.Bg)) {
        Box(Modifier.weight(1f)) {
            Screen({
                BackTopBar(robot.model, { nav.popBackStack() }) {
                    Icon(Icons.Outlined.Settings, t("Settings"), tint = W.Text, modifier = Modifier.size(26.dp).clickable { nav.navigate("robotSettings/$serial") })
                }
            }) {
                when (tab) {
                    0 -> StatusTab(nav, robot)
                    1 -> HistoryTab(robot)
                    else -> ControlsTab(robot)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)).background(W.Nav)
                .navigationBarsPadding().padding(vertical = 10.dp),
        ) {
            listOf(t("Status") to Icons.Outlined.MonitorHeart, t("History") to Icons.Outlined.History, t("Controls") to Icons.Outlined.Tune).forEachIndexed { i, (l, ic) ->
                Column(Modifier.weight(1f).clickable { tab = i }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(ic, l, tint = if (i == tab) W.Accent else W.Muted, modifier = Modifier.size(30.dp))
                    Text(l, color = if (i == tab) W.Text else W.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }
}

// ---------- Status ----------

@Composable
private fun StatusTab(nav: NavHostController, r: Robot) {
    val s = state()
    var scoopsInfo by remember { mutableStateOf(false) }
    var scaleInfo by remember { mutableStateOf(false) }
    var hopper by remember { mutableStateOf(false) }
    Scroll {
        RobotCard(r, null)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            WCard(Modifier.weight(1f).height(106.dp), onClick = { hopper = true }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("LitterHopper™"), color = W.Text, fontSize = 13.sp, maxLines = 1, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f)); Chevron()
                }
                Spacer(Modifier.height(18.dp))
                val (label, color) = hopperLabel(r)
                StatusLine(label to color, 17)
            }
            WCard(Modifier.weight(1f).height(106.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Scoops Saved"), color = W.Text, fontSize = 13.sp, maxLines = 1, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Icon(Icons.Outlined.Info, t("Info"), tint = W.Accent, modifier = Modifier.size(20.dp).clickable { scoopsInfo = true })
                }
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AutoAwesome, null, tint = W.Green, modifier = Modifier.size(16.dp))
                    Text("%,d".format(Repo.scoopsSaved(r)), color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        WCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("SmartScale®"), color = W.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Icon(Icons.Outlined.Info, t("How SmartScale works"), tint = W.Accent, modifier = Modifier.padding(start = 8.dp).size(20.dp).clickable { scaleInfo = true })
            }
            Spacer(Modifier.height(20.dp))
            s.pets.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { p ->
                        WCard(Modifier.weight(1f), color = W.Inner, onClick = { nav.navigate("scale/${p.id}") }) {
                            Row(verticalAlignment = Alignment.CenterVertically) { Avatar(p.image, 30.dp); Spacer(Modifier.weight(1f)); Chevron() }
                            Text(p.name, color = W.Text, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                            Text(Repo.weight(yesterdayLbs(s.readings(p.id))), color = W.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
            }
            Text("*Yesterday’s weight", color = W.Text2, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
    if (scoopsInfo) InfoDialog(t("Scoops Saved"), t("Every completed clean cycle is a scoop you didn't have to do by hand.")) { scoopsInfo = false }
    if (scaleInfo) InfoDialog(t("How SmartScale® works"), t("The Litter-Robot weighs your cat on every visit and assigns the reading to the pet with the closest reference weight.")) { scaleInfo = false }
    if (hopper) {
        val ctx = LocalPlatform.current; val scope = rememberCoroutineScope()
        val enable = r.hopperRemoved || r.hopperStatus == "DISABLED"
        ConfirmDialog(t("LitterHopper™"), t("Status: {0}\n\n{1}", hopperLabel(r).first, if (enable) t("Enable the LitterHopper so it refills litter automatically?") else t("Disable the LitterHopper?")),
            if (enable) t("Enable") else t("Disable"), {
                scope.launch { Repo.toggleHopper(r, removed = !enable).onFailure { ctx.toast(t("Failed: {0}", it.message)) } }
            }, { hopper = false })
    }
}

private fun hopperLabel(r: Robot): Pair<String, Long> = when {
    r.hopperRemoved || r.hopperStatus == "DISABLED" -> t("Disabled") to 0xFF9E9E9E
    r.hopperStatus == "ENABLED" || r.hopperStatus == "READY" -> t("Ready") to 0xFF2E9BF0
    r.hopperStatus == "EMPTY" || r.hopperStatus == "LITTER_LOW" -> t("Empty") to 0xFFFBC02D
    r.hopperStatus == null -> t("Not installed") to 0xFF9E9E9E
    else -> t("Fault") to 0xFFE5534B
}

// ---------- History ----------

@Composable
private fun HistoryTab(r: Robot) {
    val s = state(); val ctx = LocalPlatform.current; val scope = rememberCoroutineScope()
    val acts = s.acts[r.serial].orEmpty()
    val visible = remember(acts) { acts.filter { actLabel(it) != null } }
    val clips by Repo.clips.collectAsState()
    // Opens the visit's video (GitHub #3) through a link Home Assistant signs; the player shows it's loading meanwhile.
    fun play(parts: List<io.github.gccammelli.meowstache.Clip>) = ctx.playVideo { parts.map { Repo.clipUrl(it) } }
    // Each weighing's visit length (same estimate as the daily recap), keyed by its time (GitHub #2).
    val visitMin = remember(acts, r.waitMinutes) {
        visitDurations(acts.filter { it.value == "catWeight" }.map { Reading(it.ts, it.actionValue?.toDoubleOrNull() ?: 0.0) }, acts, r.waitMinutes)
    }
    val cycles = remember(acts) { acts.filter { it.value == "robotCycleStatusIdle" }.map { it.ts } }
    var shown by remember { mutableIntStateOf(5) }
    var menuFor by remember { mutableStateOf<Act?>(null) }
    Scroll {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RobotArt(64.dp)
            Column(Modifier.padding(start = 14.dp)) {
                Text(r.name, color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(t("Last updated: {0}", if (s.updatedAt > 0) fmtAt(s.updatedAt) else "—"), color = W.Text2, fontSize = 13.sp)
            }
        }
        Text(t("Cycle Overview"), color = W.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 18.dp))
        val earliest = cycles.minOrNull()?.localDate() ?: r.setup?.localDate()
        RangeChartCard(earliest) { b, range ->
            // The official app's cycle chart week ends today, unlike the pet charts.
            val bb = if (range == io.github.gccammelli.meowstache.Range.WEEK) buckets(range, LocalDate.now().plusDays(1), null) else b
            Chart(countSeries(cycles, bb).map { it.toDouble() }, bb.map { it.label }, ChartKind.AREA)
            Legend(t("Cycles") to W.Green)
            val today = LocalDate.now()
            Row(Modifier.padding(top = 16.dp)) {
                CycleStat("${cycles.count { it.localDate() == today.minusDays(1) }}", t("Cycles Yesterday"), Modifier.weight(1f))
                CycleStat("${cycles.count { it.localDate() > today.minusDays(7) }}", t("Cycles This Week"), Modifier.weight(1f))
            }
            CycleStat("%,d".format(cycles.size), t("Cycles on record"), Modifier.padding(top = 8.dp))
        }
        Text(t("Device Activity"), color = W.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 18.dp))
        WCard(Modifier.fillMaxWidth()) {
            visible.take(shown).forEach { a -> ActivityRow(a, if (a.value == "catWeight") Repo.petForWeightAct(a) else null, visitMin[a.ts],
                clipsFor(a.ts, clips, visitMin[a.ts]).takeIf { a.value == "catWeight" && it.isNotEmpty() }?.let { c -> { play(c) } }) { menuFor = a }; Spacer(Modifier.height(10.dp)) }
            if (visible.isEmpty()) Text(if (s.historyLoading) t("Loading full history…") else t("No activity yet"), color = W.Muted)
            if (visible.size > shown) Text(t("See More"), color = W.Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable { shown += 25 }.padding(12.dp))
            if (shown > 5) Text(t("See Less"), color = W.Text2, fontSize = 13.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable { shown = 5 }.padding(8.dp))
        }
        Spacer(Modifier.height(16.dp))
        // CSV for spreadsheets: only ever add columns at the end, so existing sheets and formulas keep working.
        Pill(t("Download Activity"), {
            ctx.shareFile("text/csv", "${r.name}-activity.csv", "timestamp,event,label,value,pet,visit_min\n" + acts.joinToString("\n") { a ->
                "${Instant.ofEpochMilli(a.ts)},${a.value},${csvField(I18n.english { actLabel(a) } ?: "")},${a.actionValue ?: ""},${csvField(if (a.value == "catWeight") Repo.petForWeightAct(a)?.name ?: "" else "")},${visitMin[a.ts]?.let { "%.1f".format(it) } ?: ""}"
            })
        }, Modifier.fillMaxWidth(), icon = { Icon(Icons.Filled.FileDownload, null, tint = Color(0xFF222222)) })
    }
    var reassign by remember { mutableStateOf<Long?>(null) }
    var unassign by remember { mutableStateOf<Long?>(null) }
    menuFor?.let { a ->
        val key = Repo.readingKey(a)
        AlertDialog(onDismissRequest = { menuFor = null }, containerColor = W.Card,
            title = { Text(t("Weight recorded - {0}", Repo.weight(a.actionValue?.toDoubleOrNull())), color = W.Text, fontSize = 18.sp) },
            text = {
                Column {
                    Text(t("Reassign weight"), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().clickable { menuFor = null; reassign = key }.padding(vertical = 12.dp))
                    Text(t("Unassign weight"), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().clickable { menuFor = null; unassign = key }.padding(vertical = 12.dp))
                    if (key in Repo.local.value.overrides) Text(t("Undo my change"), color = W.Accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().clickable { menuFor = null; Repo.updateLocal { it.copy(overrides = it.overrides - key) } }.padding(vertical = 12.dp))
                    Text(t("Changes are kept on this phone and update every chart and alert here; the official app keeps its own assignment."),
                        color = W.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = { TextButton(onClick = { menuFor = null }) { Text(t("Close"), color = W.Text2) } })
    }
    reassign?.let { key ->
        ChoiceDialog(t("Assign to"), s.pets.map { it.name }, emptySet(), { reassign = null }) { pick ->
            s.pets.firstOrNull { it.name in pick }?.let { Repo.reassign(key, it.id) }
        }
    }
    unassign?.let { key ->
        ConfirmDialog(t("Unassign weight?"), t("This reading won't count for any pet."), t("Unassign"), { Repo.reassign(key, "") }, { unassign = null })
    }
}

@Composable
private fun CycleStat(value: String, label: String, modifier: Modifier = Modifier) = Column(modifier) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircleIcon(Icons.Filled.Autorenew, W.Green, Color(0xFF2B2B2B), 34.dp)
        Text(value, color = W.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
    }
    Text(label, color = W.Text, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun ActivityRow(a: Act, pet: io.github.gccammelli.meowstache.Pet?, visitMinutes: Double?, onPlay: (() -> Unit)?, onMenu: () -> Unit) {
    val label = actLabel(a) ?: return
    if (a.value == "catWeight") {
        val lbs = a.actionValue?.toDoubleOrNull()
        EventRow(
            leading = { if (pet != null) Avatar(pet.image, 40.dp) else CircleIcon(Icons.Filled.Pets, W.Green, Color(0xFF2B2B2B), 40.dp) },
            title = {
                Text(buildAnnotatedString {
                    append(t("Weight recorded - ")); withStyle(SpanStyle(color = W.Accent)) { append(Repo.weight(lbs).replace(" ", "")) }
                }, color = W.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            },
            lines = listOfNotNull(pet?.name ?: t("Unassigned"), visitMinutes?.let { t("Visit: ≈ {0}", minSec(it)) }, fmtAt(a.ts)),
            trailing = {
                if (onPlay != null) Icon(Icons.Filled.PlayCircle, t("Play the visit's video"), tint = W.Accent, modifier = Modifier.clickable(onClick = onPlay).padding(8.dp))
                Icon(Icons.Filled.MoreHoriz, t("Show menu"), tint = W.Text, modifier = Modifier.clickable(onClick = onMenu).padding(8.dp))
            },
        )
    } else {
        val icon = when (a.value) {
            "robotCycleStatusIdle" -> Icons.Filled.Autorenew
            "litterHopperDispensed" -> Icons.Filled.Grain
            "robotStatusCatDetect" -> Icons.Filled.Pets
            else -> Icons.Filled.Warning
        }
        EventRow(
            leading = { CircleIcon(icon, W.Green, Color(0xFF2B2B2B), 40.dp) },
            title = { Text(label, color = W.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold) },
            lines = listOf(fmtAt(a.ts)),
        )
    }
}

// ---------- Controls ----------

private data class Pending(val title: String, val text: String, val confirm: String, val command: String, val value: String? = null)

@Composable
private fun ControlsTab(r: Robot) {
    val ctx = LocalPlatform.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Pending?>(null) }
    var lights by remember { mutableStateOf(false) }
    var sleep by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(false) }
    val filterAt = Repo.local.collectAsState().value.filterAt[r.serial]
    fun run(cmd: String, value: String? = null) = scope.launch {
        Repo.command(r, cmd, value).onFailure { ctx.toast(t("Command failed: {0}", it.message)) }
            .onSuccess { ctx.toast(t("Sent")) }
    }
    Scroll {
        WCard(Modifier.fillMaxWidth(), pad = 22.dp) {
            Row {
                ControlButton(Icons.Filled.PowerSettingsNew, t("Power"), if (r.isOn) t("On") else t("Off"), if (r.isOn) W.Green else W.Muted, Modifier.weight(1f)) {
                    pending = if (r.isOn) Pending(t("Turn off?"), t("Turn {0} off? It won't cycle until you turn it back on.", r.name), t("Turn Off"), "powerOff")
                    else Pending(t("Turn on?"), t("Turn {0} on?", r.name), t("Turn On"), "powerOn")
                }
                ControlButton(if (r.panelLocked) Icons.Filled.Lock else Icons.Filled.LockOpen, t("Panel Lock"), if (r.panelLocked) t("On") else t("Off"),
                    if (r.panelLocked) W.Green else W.Icon, Modifier.weight(1f)) {
                    pending = if (r.panelLocked) Pending(t("Unlock panel?"), t("Re-enable the buttons on {0}?", r.name), t("Unlock"), "keyPadLockOutOff")
                    else Pending(t("Lock panel?"), t("Disable the buttons on {0}?", r.name), t("Lock"), "keyPadLockOutOn")
                }
            }
            Spacer(Modifier.height(24.dp))
            Row {
                val mode = r.nightLightMode
                ControlButton(Icons.Filled.Lightbulb, t("Lights"), when (mode) { "OFF" -> t("Off"); "AUTO" -> t("Auto"); else -> t("On") },
                    if (mode == "OFF") W.Icon else W.Green, Modifier.weight(1f)) { lights = true }
                // The LR3 firmware has no per-day schedule: its manual Sleep switch (on = asleep until turned off) is the sleep state instead.
                val manualSleep = r.has("switch.sleep") && !r.has("switch.monday_sleep_schedule")
                val sleeping = r.haState("switch.sleep") == "on"
                ControlButton(Icons.Filled.Bedtime, t("Sleep Mode"),
                    if (manualSleep) (if (sleeping) t("Sleeping") else t("Awake")) else if (r.sleepEnabled) t("Enabled") else t("Disabled"),
                    if (if (manualSleep) sleeping else r.sleepEnabled) W.Green else W.Icon, Modifier.weight(1f)) { sleep = true }
            }
            Spacer(Modifier.height(24.dp))
            Row {
                ControlButton(Icons.Filled.Air, t("Replace Filter"), filterAt?.let { tp("Replaced {0} day ago", "Replaced {0} days ago", it.localDate().daysUntil(LocalDate.now())) },
                    W.Icon, Modifier.weight(1f)) { filter = true }
                ControlButton(Icons.Filled.Autorenew, t("Manual Cycle"), null, W.Icon, Modifier.weight(1f)) {
                    pending = Pending(t("Start a clean cycle?"), t("Make sure no cat is inside {0}.", r.name), t("Start"), "cleanCycle")
                }
            }
            Spacer(Modifier.height(24.dp))
            Row {
                ControlButton(Icons.Filled.RestartAlt, t("Reset Robot"), null, W.Icon, Modifier.weight(1f)) {
                    pending = Pending(t("Reset robot?"), t("This clears errors and may start a cycle. Make sure the globe is clear."), t("Reset"), "shortResetPress")
                }
                if (r.has("button.empty_litter")) ControlButton(Icons.Filled.DeleteSweep, t("Empty Litter"), null, W.Icon, Modifier.weight(1f)) {
                    pending = Pending(t("Empty all litter?"), t("{0} turns to pour all of its litter into the waste drawer, e.g. to change litter. ", r.name) +
                        t("Make sure no cat is inside and the drawer has room."), t("Empty"), "emptyLitter")
                }
                // LR3: the firmware's estimate of cycles collected since the drawer was last emptied; the button zeroes it.
                if (r.has("button.reset_waste_drawer")) ControlButton(Icons.Filled.DeleteSweep, t("Reset Drawer"),
                    r.haState("sensor.waste_drawer_cycles")?.toDoubleOrNull()?.let { tp("{0} cycle", "{0} cycles", it.toInt()) }, W.Icon, Modifier.weight(1f)) {
                    pending = Pending(t("Reset waste drawer count?"),
                        t("Sets {0}'s waste-drawer cycle estimate back to zero. Use it after emptying the drawer; the count is the firmware's own estimate.", r.name),
                        t("Reset"), "resetWasteDrawer")
                }
            }
        }
    }
    pending?.let { p -> ConfirmDialog(p.title, p.text, p.confirm, { run(p.command, p.value) }, { pending = null }) }
    if (lights) LightsDialog(r, { lights = false }) { c, v -> run(c, v) }
    if (sleep) {
        when {
            Repo.localMode && r.has("switch.monday_sleep_schedule") -> LocalSleepDialog(r) { sleep = false }
            Repo.localMode && r.has("switch.sleep") -> LocalSleepNowDialog(r) { sleep = false }
            else -> SleepDialog(r) { sleep = false }
        }
    }
    val robotFilter = r.has("button.replace_filter")
    if (filter) ConfirmDialog(t("Replace Filter"), t("Mark the carbon filter as replaced today? A new filter every 3 months is recommended. ") +
        if (robotFilter) t("This also starts the robot's own filter replacement mode (the firmware's Replace Filter).") else t("This is tracked on this phone; the robot's own filter reminder isn't reachable through the public API."), t("Replaced"),
        { Repo.updateLocal { it.copy(filterAt = it.filterAt + (r.serial to nowMs())) }; if (robotFilter) run("replaceFilter") }, { filter = false })
}

@Composable
private fun ControlButton(icon: ImageVector, label: String, state: String?, tint: Color, modifier: Modifier, notAvailable: Boolean = false, onClick: () -> Unit) =
    Column(modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(74.dp).cardShadow(CircleShape).background(W.Well, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (notAvailable) W.Muted else tint, modifier = Modifier.size(38.dp))
        }
        Text(label, color = if (notAvailable) W.Muted else W.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        state?.let { Text(it, color = W.Text2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        if (notAvailable) NotAvailable()
    }

// ---------- Device settings ----------

@Composable
fun DeviceSettingsScreen(nav: NavHostController, serial: String) {
    val s = state()
    val r = s.robots.firstOrNull { it.serial == serial } ?: return
    val ctx = LocalPlatform.current
    val scope = rememberCoroutineScope()
    var rename by remember { mutableStateOf(false) }
    var delay by remember { mutableStateOf(false) }
    var litter by remember { mutableStateOf(false) }
    var scoops by remember { mutableStateOf(false) }
    var odor by remember { mutableStateOf<HaNumber?>(null) }
    val lit = Repo.local.collectAsState().value.litter[r.serial]
    Screen({ BackTopBar(t("Device Settings"), { nav.popBackStack() }) }) {
        Scroll {
            WCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        StatusLine(r.status, 12)
                        Text(t("SN: {0}", r.serial), color = W.Text, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    RobotArt(104.dp)
                }
                if (unavailableShown()) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(1.dp).background(W.Line))
                    ListRow(t("Warranty"), onClick = null)
                }
            }
            Spacer(Modifier.height(14.dp))
            WCard(Modifier.fillMaxWidth()) {
                ListRow(t("Device Nickname"), t("Name: {0}", r.name), { rename = true })
                ListRow(t("Update Network"), t("Signal Strength: {0}", Repo.signal(r.wifiRssi)), null)
                ListRow(t("Firmware Information"), t("Version: {0}", r.firmware), { nav.navigate("firmware") })
            }
            Spacer(Modifier.height(14.dp))
            WCard(Modifier.fillMaxWidth()) {
                ListRow(t("Litter"), lit?.let { t("Brand: {0}", it.brand.ifBlank { "—" }) } ?: t("Not set"), { litter = true },
                    extra = lit?.formulation?.ifBlank { null }?.let { t("Formulation: {0}", it) })
                ListRow(t("Cycle Delay"), tp("Time: {0} minute", "Time: {0} minutes", r.waitMinutes), { delay = true })
                ListRow(t("Device Floor Surface"), t("Floor Surface: {0}", when (r.surface) { "TILE" -> t("Wood/Tile"); "CARPET" -> t("Carpet"); else -> t("Unknown") }), null)
            }
            val firmware = listOf(
                Triple("switch.smart_cat_detection", t("Smart Cat Detection"), t("Only counts a visit when both the weight and curtain sensors see a cat: fewer false cycles.")),
                Triple("switch.auto_cycle", t("Auto Cycle"), t("Off: the robot doesn't clean after a visit; start cycles yourself (for jumpy cats or kittens).")),
                Triple("switch.odor_control", t("Odor Control"), t("Cycles sooner after a poop (WasteSense sensor).")),
                Triple("switch.sleep_override", t("Sleep Override"), t("Keeps the robot asleep until turned off. It sets every day's schedule to sleep; turning it off switches all days off, so set your schedule again.")),
            ).filter { r.has(it.first) }
            // The firmware ships these disabled in Home Assistant; say what to enable instead of hiding the feature.
            val hidden = r.haHidden()
            val missing = listOfNotNull(
                "sleep schedule (the 7 \"… Sleep Schedule\" switches and 14 sleep/wake times)".takeIf { hidden.any { "sleep_schedule" in it || "sleep_time" in it || "wake_time" in it } },
                "LitterHopper on/off (\"Hopper\")".takeIf { "switch.hopper" in hidden },
                t("Auto Cycle").takeIf { "switch.auto_cycle" in hidden },
                "the WasteSense tuning (\"Odor Control Delay\" and \"WasteSense Timeout\")".takeIf { "number.odor_control_delay" in hidden || "number.wastesense_timeout" in hidden },
            )
            if (Repo.localMode && missing.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                WCard(Modifier.fillMaxWidth()) {
                    Text(t("More controls in Home Assistant"), color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(t("These are disabled in Home Assistant, so Meowstache can't use them yet: {0}. ", missing.joinToString("; ")) +
                        t("Enable them on the robot's device page (Settings › Devices › {0} › entities not shown), then reopen Meowstache.", r.name),
                        color = W.Text2, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
            if (firmware.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                WCard(Modifier.fillMaxWidth()) {
                    Text(t("ESPHome firmware"), color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    firmware.forEach { (role, label, hint) ->
                        val on = r.haState(role) == "on"
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(label, color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(hint, color = W.Text2, fontSize = 12.sp)
                            }
                            androidx.compose.material3.Switch(on, { v ->
                                scope.launch { Repo.haCall(r, role, if (v) "turn_on" else "turn_off").onFailure { ctx.toast(t("Failed: {0}", it.message)) } }
                            })
                        }
                    }
                }
            }
            // LR4/2026.11.0: the WasteSense build's odor-control settings, with the firmware's own ranges.
            val wasteSense = listOf(
                HaNumber("number.odor_control_sensitivity", t("Odor Control Sensitivity"), 1.0, 10.0, 1.0, t("Scale: 1–10"), "setOdorSensitivity", "sensitivity",
                    t("How large an odor rise must be for a visit to count as poop. 5 is the stock threshold; higher values detect smaller rises.")),
                HaNumber("number.wastesense_timeout", t("WasteSense Timeout"), 0.5, 5.0, 0.5, t("Minutes"), "setWasteSenseTimeout", "timeout",
                    t("How long the robot keeps watching for poop after the cat leaves before recording the visit as urine.")),
                HaNumber("number.odor_control_delay", t("Odor Control Delay"), 0.0, 10.0, 0.5, t("Minutes"), "setOdorDelay", "delay",
                    t("How long the cat must be gone before a poop cycle starts. The firmware's maximum is 10 minutes since this release.")),
            ).filter { r.has(it.role) }
            if (wasteSense.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                WCard(Modifier.fillMaxWidth()) {
                    Text(t("WasteSense™"), color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(t("Odor-control tuning, saved on the robot."), color = W.Text2, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    wasteSense.forEach { n ->
                        ListRow(n.label, t("Value: {0}", r.haState(n.role)?.toDoubleOrNull()?.let { haNumberText(it, n.step) } ?: "—"), { odor = n })
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            WCard(Modifier.fillMaxWidth()) {
                ListRow(t("Reset Scoops Saved"), null, { scoops = true })
                ListRow(t("Reset to Factory Settings"), null, null)
                ListRow(t("Delete Robot"), null, null, titleColor = W.Red)
            }
        }
    }
    if (rename) {
        var name by remember { mutableStateOf(r.name) }
        AlertDialog(onDismissRequest = { rename = false }, containerColor = W.Card,
            title = { Text(t("Device Nickname"), color = W.Text) },
            text = { OutlinedTextField(name, { name = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    rename = false
                    scope.launch { Repo.rename(r, name.trim()).onFailure { ctx.toast(t("Rename failed: {0}", it.message)) } }
                }) { Text(t("Save"), color = W.Accent) }
            },
            dismissButton = { TextButton(onClick = { rename = false }) { Text(t("Cancel"), color = W.Text2) } })
    }
    fun saveDelay(m: Int) {
        scope.launch {
            Repo.command(r, "setClumpTime", "{\"clumpTime\": $m}")
                .onFailure { ctx.toast(t("Failed: {0}", it.message)) }
        }
    }
    if (delay) {
        // The LR3's delay is a select with exactly 3, 7 or 15 minutes; the LR4's stepper stays as is.
        if (r.has("select.cycle_delay") && !r.has("number.clean_cycle_delay")) Lr3CycleDelayDialog(r.waitMinutes, { delay = false }) { m -> saveDelay(m) }
        else CycleDelaySheet(r.waitMinutes, { delay = false }) { m -> saveDelay(m) }
    }
    odor?.let { n ->
        HaNumberDialog(n, r.haState(n.role)?.toDoubleOrNull(), { odor = null }) { v ->
            scope.launch {
                Repo.command(r, n.command, "{\"${n.key}\": $v}")
                    .onFailure { ctx.toast(t("Failed: {0}", it.message)) }
            }
        }
    }
    if (litter) LitterDialog(lit ?: io.github.gccammelli.meowstache.Litter(), { litter = false }) { l ->
        Repo.updateLocal { it.copy(litter = it.litter + (r.serial to l)) }
    }
    if (scoops) ConfirmDialog(t("Reset Scoops Saved?"), t("Start counting scoops saved from zero again. The count is reset on this phone only."), t("Reset"),
        { Repo.updateLocal { it.copy(scoopsBase = it.scoopsBase + (r.serial to r.scoopsSaved)) } }, { scoops = false })
}

/** The official app's bottom sheet: ‹ 6 7 [8] 9 10 › stepper over 3–30 minutes, saved only on Save. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun CycleDelaySheet(current: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var m by remember { mutableIntStateOf(current.coerceIn(3, 30)) }
    androidx.compose.material3.ModalBottomSheet(onDismiss, containerColor = W.pick(0xFF434343, 0xFFFCFCFC)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(t("Cycle Delay"), color = W.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.fillMaxWidth().padding(vertical = 16.dp).height(1.dp).background(W.Line))
            Text(t("Minutes to wait after a cat leaves before the robot cleans."), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(t("Shorter") to t("Cleans sooner, less smell"), t("Longer") to t("Firmer clumps, better for several cats")).forEach { (t, d) ->
                    Column(Modifier.weight(1f).border(1.dp, W.pick(0xFF5A5A5A, 0xFFD3D3D3), RoundedCornerShape(12.dp)).padding(12.dp)) {
                        Text(t, color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(d, color = W.Text, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, t("Shorter"), tint = if (m > 3) W.Accent else W.Muted,
                    modifier = Modifier.size(36.dp).clickable(enabled = m > 3) { m-- })
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    (m - 2..m + 2).forEach { v ->
                        val d = kotlin.math.abs(v - m)
                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)).background(if (d == 0) Color(0xFF2B2B2B) else Color.Transparent),
                            contentAlignment = Alignment.Center) {
                            if (v in 3..30) Text("$v", color = if (d == 0) Color.White else W.Text2.copy(alpha = if (d == 1) 1f else 0.6f),
                                fontSize = if (d == 0) 16.sp else 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, t("Longer"), tint = if (m < 30) W.Accent else W.Muted,
                    modifier = Modifier.size(36.dp).clickable(enabled = m < 30) { m++ })
            }
            Text(t("Minutes"), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(24.dp))
            Pill(t("Save"), { onSave(m); onDismiss() }, Modifier.fillMaxWidth().padding(horizontal = 40.dp), filled = true, enabled = m != current)
            Spacer(Modifier.height(12.dp))
            Pill(t("Cancel"), onDismiss, Modifier.fillMaxWidth().padding(horizontal = 40.dp))
        }
    }
}

/** A firmware number entity the app can edit: its Home Assistant role, the app's command for it and the firmware's own range. */
private data class HaNumber(val role: String, val label: String, val min: Double, val max: Double, val step: Double,
                            val unitLabel: String, val command: String, val key: String, val hint: String)

/** [v] as the stepper shows it: whole numbers without decimals, half-steps with one. */
private fun haNumberText(v: Double, step: Double) = if (step >= 1.0) "%.0f".format(v) else "%.1f".format(v)

/** The stepper for one firmware number, bounded by the firmware's own range so an out-of-range value is never sent. */
@Composable
private fun HaNumberDialog(n: HaNumber, current: Double?, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var v by remember { mutableStateOf((current ?: n.min).coerceIn(n.min, n.max)) }
    AlertDialog(onDismissRequest = onDismiss, containerColor = W.Card,
        title = { Text(n.label, color = W.Text) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(n.hint, color = W.Text2, fontSize = 12.sp)
                Row(Modifier.padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, t("Less"), tint = if (v > n.min) W.Accent else W.Muted,
                        modifier = Modifier.size(36.dp).clickable(enabled = v > n.min) { v = (v - n.step).coerceIn(n.min, n.max) })
                    Text(haNumberText(v, n.step), color = W.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, t("More"), tint = if (v < n.max) W.Accent else W.Muted,
                        modifier = Modifier.size(36.dp).clickable(enabled = v < n.max) { v = (v + n.step).coerceIn(n.min, n.max) })
                }
                Text(n.unitLabel, color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(v); onDismiss() }, enabled = v != current) { Text(t("Save"), color = W.Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel"), color = W.Text2) } })
}

/** The LR3's cycle delay: a select whose only options are 3, 7 and 15 minutes (its hardware rejects every other value). */
@Composable
private fun Lr3CycleDelayDialog(current: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    val options = listOf(3, 7, 15)
    var sel by remember { mutableIntStateOf(options.indices.minBy { kotlin.math.abs(options[it] - current) }) }
    AlertDialog(onDismissRequest = onDismiss, containerColor = W.Card,
        title = { Text(t("Cycle Delay"), color = W.Text) },
        text = {
            Column {
                Text(t("Minutes to wait after a cat leaves before the robot cleans."), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(t("This robot's hardware offers 3, 7 or 15 minutes."), color = W.Text2, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Segmented(options.map { "$it" }, sel, { sel = it }, dark = true, modifier = Modifier.padding(top = 16.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(options[sel]); onDismiss() }) { Text(t("Save"), color = W.Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel"), color = W.Text2) } })
}

/** Litter brand and formulation; the official service stores these on its servers, here they're kept on the phone. */
@Composable
private fun LitterDialog(l: io.github.gccammelli.meowstache.Litter, onDismiss: () -> Unit, onSave: (io.github.gccammelli.meowstache.Litter) -> Unit) {
    var brand by remember { mutableStateOf(l.brand) }
    var form by remember { mutableStateOf(l.formulation) }
    AlertDialog(onDismissRequest = onDismiss, containerColor = W.Card,
        title = { Text(t("Litter"), color = W.Text) },
        text = {
            Column {
                OutlinedTextField(brand, { brand = it }, label = { Text(t("Litter Brand")) }, singleLine = true)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(form, { form = it }, label = { Text(t("Litter Formulation")) }, singleLine = true)
                Text(t("Saved on this phone."), color = W.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(io.github.gccammelli.meowstache.Litter(brand.trim(), form.trim())); onDismiss() }) { Text(t("Save"), color = W.Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel"), color = W.Text2) } })
}

/** The official app's Lights dialog; Set sends only what changed (commands from pylitterbot). */
@Composable
private fun LightsDialog(r: Robot, onDismiss: () -> Unit, run: (String, String?) -> Unit) {
    val modes = listOf("ON" to "nightLightModeOn", "OFF" to "nightLightModeOff", "AUTO" to "nightLightModeAuto")
    var mode by remember { mutableIntStateOf(modes.indexOfFirst { it.first == r.nightLightMode }.coerceAtLeast(0)) }
    // Both brightness fields hold 25 / 50 / 100.
    fun level(v: Int?) = when { v == null -> -1; v <= 33 -> 0; v <= 66 -> 1; else -> 2 }
    val globe0 = level(r.raw.i("nightLightBrightness")); val panel0 = level(r.raw.i("panelBrightnessHigh"))
    var globe by remember { mutableIntStateOf(globe0) }
    var panel by remember { mutableIntStateOf(panel0) }
    AlertDialog(onDismissRequest = onDismiss, containerColor = W.Card,
        title = { Text(t("Lights"), color = W.Text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(t("Globe Light"), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 10.dp))
                Segmented(listOf(t("On"), t("Off"), t("Auto")), mode, { mode = it }, dark = true)
                Text(t("Globe Brightness"), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 18.dp, bottom = 10.dp))
                Segmented(listOf(t("Low"), t("Medium"), t("High")), globe, { globe = it }, dark = true)
                Text(t("Panel Brightness"), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 18.dp, bottom = 10.dp))
                Segmented(listOf(t("Low"), t("Medium"), t("High")), panel, { panel = it }, dark = true)
            }
        },
        confirmButton = { TextButton(onClick = {
            if (modes[mode].first != r.nightLightMode) run(modes[mode].second, null)
            if (globe != globe0 && globe >= 0) run("setNightLightValue", "{\"nightLightPower\": ${listOf(25, 50, 100)[globe]}}")
            if (panel != panel0 && panel >= 0) run(listOf("panelBrightnessLow", "panelBrightnessMed", "panelBrightnessHigh")[panel], null)
            onDismiss()
        }) { Text(t("Set"), color = W.Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel"), color = W.Text2) } })
}

/** Local mode: the ESPHome firmware's per-day sleep schedule, editable (each day on/off, sleep and wake time). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun LocalSleepDialog(r: Robot, onDismiss: () -> Unit) {
    val ctx = LocalPlatform.current
    val scope = rememberCoroutineScope()
    val names = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday") // the schedule's own keys: never translated
    val o = r.raw.o("weekdaySleepModeEnabled")
    val start = names.associateWith { d -> Triple(o?.o(d)?.b("isEnabled") == true, o?.o(d)?.i("sleepTime") ?: 22 * 60, o?.o(d)?.i("wakeTime") ?: 6 * 60) }
    var days by remember { mutableStateOf(start) }
    var editing by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // day, true = sleep time
    fun hhmm(m: Int) = "%02d:%02d".format(m / 60 % 24, m % 60)
    AlertDialog(onDismissRequest = onDismiss, containerColor = W.Card,
        title = { Text(t("Sleep Mode"), color = W.Text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
        text = {
            Column {
                names.forEach { d ->
                    val (on, sl, wk) = days.getValue(d)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(sleepDayShort(d), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(44.dp))
                        Text(hhmm(sl), color = if (on) W.Accent else W.Muted, fontSize = 15.sp, modifier = Modifier.clickable { editing = d to true }.padding(8.dp))
                        Text("–", color = W.Text2)
                        Text(hhmm(wk), color = if (on) W.Accent else W.Muted, fontSize = 15.sp, modifier = Modifier.clickable { editing = d to false }.padding(8.dp))
                        Spacer(Modifier.weight(1f))
                        androidx.compose.material3.Switch(on, { days = days + (d to Triple(it, sl, wk)) })
                    }
                }
                Text(t("The robot doesn't cycle while asleep. Tap a time to change it."), color = W.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton(onClick = {
            val changed = days.filter { (d, v) -> v != start[d] }
            onDismiss()
            Repo.launch {
                for ((d, v) in changed) Repo.setSleep(r, d, v.first, v.second, v.third).onFailure { ctx.toast(t("Failed: {0}", it.message)); return@launch }
                if (changed.isNotEmpty()) ctx.toast(t("Sleep schedule saved"))
            }
        }) { Text(t("Save"), color = W.Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel"), color = W.Text2) } })
    editing?.let { (d, isSleep) ->
        val (on, sl, wk) = days.getValue(d)
        val m = if (isSleep) sl else wk
        val st = androidx.compose.material3.rememberTimePickerState(m / 60, m % 60, is24Hour = true)
        AlertDialog(onDismissRequest = { editing = null }, containerColor = W.Card,
            title = { Text(if (isSleep) t("{0} sleep time", sleepDayLong(d)) else t("{0} wake time", sleepDayLong(d)), color = W.Text) },
            text = { androidx.compose.material3.TimeInput(st) },
            confirmButton = { TextButton(onClick = {
                val t = st.hour * 60 + st.minute
                days = days + (d to if (isSleep) Triple(true, t, wk) else Triple(true, sl, t))
                editing = null
            }) { Text(t("OK"), color = W.Accent) } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text(t("Cancel"), color = W.Text2) } })
    }
}

/** Local mode, LR3: the firmware's manual Sleep switch — on starts an 8-hour sleep window the firmware keeps refreshing until it's turned off. */
@Composable
private fun LocalSleepNowDialog(r: Robot, onDismiss: () -> Unit) {
    val ctx = LocalPlatform.current
    var on by remember { mutableStateOf(r.haState("switch.sleep") == "on") }
    AlertDialog(onDismissRequest = onDismiss, containerColor = W.Card,
        title = { Text(t("Sleep Mode"), color = W.Text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t("Sleep now"), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(t("While Sleep is on, {0} won't cycle: the firmware holds an 8-hour sleep window and keeps refreshing it until the switch is turned off.", r.name),
                            color = W.Text2, fontSize = 12.sp)
                    }
                    androidx.compose.material3.Switch(on, { on = it })
                }
                Text(t("This is a manual control, not a schedule — this robot's firmware has no per-day sleep schedule."),
                    color = W.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                Repo.launch { Repo.haCall(r, "switch.sleep", if (on) "turn_on" else "turn_off").onFailure { ctx.toast(t("Failed: {0}", it.message)) } }
            }) { Text(t("Save"), color = W.Accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel"), color = W.Text2) } })
}

/** A CSV field, quoted when it holds a comma, quote or line break. */
internal fun csvField(s: String) = if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

/** A schedule day key ("Monday") as its translated name. */
internal fun sleepDayLong(day: String) = when (day) {
    "Monday" -> t("Monday"); "Tuesday" -> t("Tuesday"); "Wednesday" -> t("Wednesday"); "Thursday" -> t("Thursday")
    "Friday" -> t("Friday"); "Saturday" -> t("Saturday"); "Sunday" -> t("Sunday"); else -> day
}

/** A schedule day key ("Monday") as its short translated name. */
internal fun sleepDayShort(day: String) = when (day) {
    "Monday" -> t("Mon"); "Tuesday" -> t("Tue"); "Wednesday" -> t("Wed"); "Thursday" -> t("Thu")
    "Friday" -> t("Fri"); "Saturday" -> t("Sat"); "Sunday" -> t("Sun"); else -> day.take(3)
}

/** The robot's sleep schedule as the official app shows it (weekdays / weekends). Read-only: the edit mutation isn't known. */
@Composable
private fun SleepDialog(r: Robot, onDismiss: () -> Unit) {
    val days = r.raw.o("weekdaySleepModeEnabled")
    fun day(n: String) = days?.o(n)
    fun hhmm(m: Int?) = m?.let { "%02d:%02d".format(it / 60 % 24, it % 60) } ?: "00:00"
    AlertDialog(onDismissRequest = onDismiss, containerColor = W.Card,
        title = { Text(t("Sleep Mode"), color = W.Text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
        text = {
            Column {
                listOf(t("Weekdays") to "Monday", t("Weekends") to "Saturday").forEach { (label, d) ->
                    val o = day(d)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        androidx.compose.material3.Switch(o?.b("isEnabled") == true, null, enabled = false)
                    }
                    Row(Modifier.padding(vertical = 10.dp)) {
                        listOf(t("Start Time") to o?.i("sleepTime"), t("End Time") to o?.i("wakeTime")).forEach { (t, v) ->
                            Column(Modifier.weight(1f)) {
                                Text(t, color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(hhmm(v), color = W.Text, fontSize = 12.sp)
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().padding(bottom = 10.dp).height(1.dp).background(W.Line))
                }
                Text(if (Repo.localMode) t("To change the schedule here, enable the robot's sleep schedule entities in Home Assistant (they're disabled by default).")
                    else t("Editing the schedule isn't available through the public API yet."), color = W.Muted, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(t("Close"), color = W.Accent) } })
}
