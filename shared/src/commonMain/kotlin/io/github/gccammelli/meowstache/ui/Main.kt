package io.github.gccammelli.meowstache.ui

import io.github.gccammelli.meowstache.ESPHOME_FIRMWARE_URL
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import io.github.gccammelli.meowstache.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ScatterPlot
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import io.github.gccammelli.meowstache.AppState
import io.github.gccammelli.meowstache.Pet
import io.github.gccammelli.meowstache.Range
import io.github.gccammelli.meowstache.Reading
import io.github.gccammelli.meowstache.Repo
import io.github.gccammelli.meowstache.buckets
import io.github.gccammelli.meowstache.countSeries
import io.github.gccammelli.meowstache.dayReadings
import io.github.gccammelli.meowstache.localDate
import io.github.gccammelli.meowstache.rangeTitle
import io.github.gccammelli.meowstache.weightSeries
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import io.github.gccammelli.meowstache.ZoneId
import io.github.gccammelli.meowstache.DateTimeFormatter

// ---------- shared helpers ----------

private val AT get() = DateTimeFormatter.ofPattern(t("dd/MM 'at' HH:mm"))
fun fmtAt(ts: Long): String = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(AT)
fun fmt(ts: Long, pattern: String): String = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(pattern))

val yesterday: LocalDate get() = LocalDate.now().minusDays(1)
fun AppState.readings(petId: String): List<Reading> = history[petId].orEmpty()
fun AppState.pet(id: String): Pet? = pets.firstOrNull { it.id == id }

/** The pet's healthy weight range in chart units, when one is set (pet profile › Healthy weight range). */
@Composable
private fun healthyBand(petId: String): Pair<Double, Double>? {
    val range = Repo.local.collectAsState().value.weightRanges[petId] ?: return null
    Repo.units.collectAsState().value // re-read when the units change
    return Repo.weightNum(range.minLbs) to Repo.weightNum(range.maxLbs)
}

/** The official app's t("Yesterday's weight"): mean of yesterday's readings, falling back to the latest reading. */
fun yesterdayLbs(r: List<Reading>): Double? =
    dayReadings(r, yesterday).takeIf { it.isNotEmpty() }?.let { l -> l.sumOf { it.lbs } / l.size } ?: r.lastOrNull()?.lbs

/** Total minutes in the litter box yesterday (the official app's t("Yesterday's Duration")). */
fun AppState.yesterdayMinutes(petId: String): Double? {
    val d = durations(petId)
    val y = dayReadings(readings(petId), yesterday).mapNotNull { d[it.ts] }
    return if (y.isEmpty()) null else y.sum()
}

@Composable
fun state() = Repo.state.collectAsState().value

@Composable
fun Screen(top: @Composable () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(W.Bg)) {
        top()
        val s = state()
        if (s.loading || s.historyLoading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = W.Accent, trackColor = W.Bg)
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
fun Scroll(content: @Composable () -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp)) {
        content(); Spacer(Modifier.height(24.dp))
    }

@Composable
fun BigStat(value: String, unit: String, label: String, modifier: Modifier = Modifier) = Column(modifier.padding(vertical = 6.dp)) {
    Text(buildAnnotatedString {
        withStyle(SpanStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold)) { append(value) }
        withStyle(SpanStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)) { append(unit) }
    }, color = W.Text)
    Text(label, color = W.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
}

/** Number, unit suffix and number of the given weight in the user's units, e.g. ("4.9", "kg"). */
fun splitWeight(lbs: Double?): Pair<String, String> =
    if (lbs == null) "—" to "" else Repo.num(Repo.weightNum(lbs)) to Repo.unitLabel()

@Composable
fun ErrorBanner() {
    val s = state()
    if (Repo.demo) Text(if (Repo.localMode) t("Demo mode: made-up robots on the ESPHome firmware, through a pretend Home Assistant. Log out to connect yours.")
        else t("Demo mode: a made-up robot and cats. Log out to use your own account."), color = W.Accent, fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
    s.error?.let { Text(t("Couldn't refresh: {0}", it), color = W.Red, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp)) }
}

// ---------- main tabs ----------

private data class Tab(val label: String, val icon: ImageVector)
private val TABS get() = listOf(
    Tab(t("Home"), Icons.Filled.Home), Tab(t("Insights"), Icons.Filled.BarChart), Tab(t("Devices"), Icons.Filled.Inventory2),
    Tab(t("Pets"), Icons.Filled.Pets), Tab(t("Shop"), Icons.Filled.ShoppingBag),
)

@Composable
fun MainScreen(nav: NavHostController) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val unread = Repo.messages.collectAsState().value.any { !it.read }
    Column(Modifier.fillMaxSize().background(W.Bg)) {
        Box(Modifier.weight(1f)) {
            Screen({ MainTopBar(unread, { nav.navigate("messages") }, { nav.navigate("account") }, { tab = 0 }) }) {
                when (tab) {
                    0 -> HomeTab(nav)
                    1 -> InsightsTab(nav)
                    2 -> DevicesTab(nav)
                    3 -> PetsTab(nav)
                    else -> ShopTab()
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)).background(W.Nav)
                .navigationBarsPadding().padding(vertical = 10.dp),
        ) {
            TABS.forEachIndexed { i, t ->
                Column(Modifier.weight(1f).clickable { tab = i }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val c = if (i == tab) W.Accent else W.Muted
                    Icon(t.icon, t.label, tint = c, modifier = Modifier.size(30.dp))
                    Text(t.label, color = if (i == tab) W.Text else W.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }
}

@Composable
private fun HomeTab(nav: NavHostController) {
    val s = state(); val ctx = LocalPlatform.current
    var devicesGrid by rememberSaveable { mutableStateOf(false) }
    var petsGrid by rememberSaveable { mutableStateOf(true) }
    Scroll {
        ErrorBanner()
        Spacer(Modifier.height(24.dp))
        Greeting(s)
        Spacer(Modifier.height(16.dp))
        SectionHeader(t("Devices")) { LayoutGlyph(!devicesGrid) { devicesGrid = !devicesGrid } }
        if (devicesGrid) s.robots.chunked(2).forEach { robots -> Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            robots.forEach { r ->
                WCard(Modifier.weight(1f), onClick = { nav.navigate("robot/${r.serial}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RobotArt(44.dp); Spacer(Modifier.width(6.dp))
                        StatusDot(Color(r.status.second), 16.dp)
                        Text(r.status.first, color = W.Text, fontSize = 13.sp, maxLines = 2, modifier = Modifier.weight(1f).padding(start = 6.dp))
                    }
                    Text(r.name, color = W.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        WasteIndicator(r, compact = true)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(t("Litter:"), color = W.Text, fontSize = 13.sp); Spacer(Modifier.height(8.dp))
                            LevelBar(litterFraction(r.litterState), litterColor(r.litterState), mid = true); Spacer(Modifier.height(8.dp))
                            Text(r.litterLabel, color = W.Text, fontSize = 13.sp)
                        }
                    }
                }
            }
            if (robots.size == 1) Spacer(Modifier.weight(1f))
        }; Spacer(Modifier.height(14.dp)) } else s.robots.forEach { RobotCard(it) { nav.navigate("robot/${it.serial}") }; Spacer(Modifier.height(14.dp)) }
        AddCard(t("Add a Device"), device = true)
        Spacer(Modifier.height(16.dp))
        SectionHeader(t("Pets")) { LayoutGlyph(!petsGrid) { petsGrid = !petsGrid } }
        if (petsGrid) s.pets.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { HomePetCard(s, it, Modifier.weight(1f)) { nav.navigate("petInsights/${it.id}") } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
        } else s.pets.forEach { HomePetCard(s, it, Modifier.fillMaxWidth()) { nav.navigate("petInsights/${it.id}") }; Spacer(Modifier.height(14.dp)) }
        AddCard(t("Add a pet"))
        Spacer(Modifier.height(20.dp))
        if (Repo.showBlogs.collectAsState().value) {
            SectionHeader(t("Blogs"))
            WCard(pad = 0.dp) {
                Box(Modifier.fillMaxWidth().height(160.dp).background(Color(0xFF2A6F6B)), contentAlignment = Alignment.Center) {
                    RobotArt(140.dp)
                }
                Text(t("Everyday Pet Care Tips"), color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp))
                Pill(t("Learn more"), { ctx.openUrl("https://www.whisker.com/blog") }, Modifier.fillMaxWidth().padding(20.dp), filled = true)
            }
            Spacer(Modifier.height(30.dp))
        }
        WCard(Modifier.fillMaxWidth(), pad = 16.dp, onClick = { ctx.openUrl("https://www.litter-robot.com/support/#contact-us") }) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                CircleIcon(Icons.Filled.SupportAgent, W.Accent, Color(0xFF3A2A12), 34.dp)
                Text(t("Litter-Robot Support"), color = W.Text, fontSize = 13.sp, modifier = Modifier.padding(start = 10.dp))
            }
        }
    }
}

/** The greeting for the hour (morning 5–11, afternoon 12–17, else evening), with the first name when there is one. */
internal fun greetingFor(hour: Int, name: String?): Pair<String, ImageVector> = when (hour) {
    in 5..11 -> (if (name == null) t("Good morning") else t("Good morning, {0}", name)) to Icons.Filled.WbTwilight
    in 12..17 -> (if (name == null) t("Good afternoon") else t("Good afternoon, {0}", name)) to Icons.Filled.WbSunny
    else -> (if (name == null) t("Good evening") else t("Good evening, {0}", name)) to Icons.Filled.NightsStay
}

@Composable
private fun Greeting(s: AppState) {
    val h = LocalTime.now().hour
    val (greeting, icon) = greetingFor(h, s.firstName.takeIf { it.isNotBlank() })
    val pet = s.pets.takeIf { it.isNotEmpty() }?.let { it[(LocalDate.now().toEpochDay() % it.size).toInt()] }
    WCard(Modifier.fillMaxWidth(), pad = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(pet?.image, 32.dp)
            Column(Modifier.padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(greeting, color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Icon(icon, null, tint = W.Accent, modifier = Modifier.padding(start = 6.dp).size(18.dp))
                }
                pet?.let { Text(t("Tell {0} we said hi!", it.name), color = W.Text, fontSize = 13.sp) }
            }
        }
    }
}

@Composable
fun StatusLine(status: Pair<String, Long>, size: Int = 13) = Row(verticalAlignment = Alignment.CenterVertically) {
    StatusDot(Color(status.second), (size + 3).dp)
    Text(status.first, color = W.Text, fontSize = size.sp, modifier = Modifier.padding(start = 8.dp))
}

@Composable
private fun WasteIndicator(r: Robot, compact: Boolean = false) {
    val level = if (r.isDrawerFull) 100 else r.wastePercent
    // The LR3 has no drawer level; the firmware estimates it as clean cycles since the drawer was last emptied. Show that count, not a made-up percentage.
    val cycles = if (r.has("sensor.waste_drawer_level")) null else r.haState("sensor.waste_drawer_cycles")?.toDoubleOrNull()?.toInt()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(t("Waste:"), color = W.Text, fontSize = 13.sp); Spacer(Modifier.height(8.dp))
        if (compact) LevelBar(level / 100f, wasteColor(level)) else WasteIcon(level)
        Spacer(Modifier.height(8.dp))
        Text(when { r.isDrawerFull -> t("Full"); cycles != null -> tp("{0} cycle", "{0} cycles", cycles); else -> "${r.wastePercent}%" }, color = W.Text, fontSize = 13.sp)
    }
}

@Composable
fun RobotCard(r: io.github.gccammelli.meowstache.Robot, onClick: (() -> Unit)?) {
    WCard(Modifier.fillMaxWidth(), onClick = onClick, pad = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RobotArt(108.dp)
            Column(Modifier.padding(start = 20.dp)) {
                Text(r.name, color = W.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                StatusLine(r.status)
                Spacer(Modifier.height(28.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    WasteIndicator(r)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(t("Litter:"), color = W.Text, fontSize = 13.sp); Spacer(Modifier.height(8.dp))
                        LitterIcon(r.litterState); Spacer(Modifier.height(8.dp))
                        Text(r.litterLabel, color = W.Text, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/** t("Add a Device") / t("Add a pet"): not possible through the cloud API; in local mode a cat goes on a free tracker slot. */
@Composable
private fun AddCard(label: String, device: Boolean = false) {
    val local = Repo.localMode
    var open by remember { mutableStateOf(false) }
    if (!local && !unavailableShown()) return
    WCard(Modifier.fillMaxWidth().height(56.dp), pad = 0.dp, onClick = if (local) ({ open = true }) else ({ askUnavailable(label) })) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AddCircle, null, tint = W.Accent.copy(alpha = if (local) 1f else 0.5f), modifier = Modifier.size(24.dp))
            Text(label, color = if (local) W.Text else W.Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp))
            if (!local) NotAvailable()
        }
    }
    if (!open) return
    val ctx = LocalPlatform.current
    if (device) ConfirmDialog(t("Add a robot"),
        t("A robot shows up here once it runs the ESPHome firmware and Home Assistant has adopted it (Settings › Devices, it's discovered automatically). ") +
            t("Flashing needs opening the robot; the firmware's guide has the steps."),
        t("Flashing guide"), { ctx.openUrl("$ESPHOME_FIRMWARE_URL/src/branch/main/docs/Litter%20Robot%204/Flashing%20Instructions.md") }, { open = false }, dismiss = t("Close"))
    else AddPetDialog { open = false }
}

/** Local mode: a new cat on a free cat tracker slot of the chosen robots, with a starting weight so visits match it. */
@Composable
private fun AddPetDialog(onDismiss: () -> Unit) {
    val ctx = LocalPlatform.current
    val scope = rememberCoroutineScope()
    val robots = state().robots
    var name by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var on by remember { mutableStateOf(robots.map { it.serial }.toSet()) }
    var busy by remember { mutableStateOf(false) }
    val lbs = weight.replace(',', '.').toDoubleOrNull()?.let { if (Repo.units.value == "kg") it / io.github.gccammelli.meowstache.LBS_TO_KG else it }
    AlertDialog(onDismissRequest = { if (!busy) onDismiss() }, containerColor = W.Card,
        title = { Text(t("Add a cat"), color = W.Text) },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text(t("Name")) }, singleLine = true)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(weight, { weight = it }, label = { Text(t("Weight ({0})", Repo.unitLabel())) }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
                Text(t("Uses robots"), color = W.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
                robots.forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(r.serial in on, { on = if (it) on + r.serial else on - r.serial })
                        Text(r.name, color = W.Text, fontSize = 14.sp)
                    }
                }
                Text(t("Takes a free \"Cat N\" slot of the robot's cat tracker and names it in Home Assistant. The robot then matches visits to this weight."),
                    color = W.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                if (busy) CircularProgressIndicator(color = W.Accent, modifier = Modifier.padding(top = 10.dp).align(Alignment.CenterHorizontally))
            }
        },
        confirmButton = { TextButton(enabled = !busy && name.isNotBlank() && lbs != null && lbs > 0 && on.isNotEmpty(), onClick = {
            busy = true
            scope.launch {
                Repo.addPet(name.trim(), lbs!!, on).fold(
                    { full -> ctx.toast(if (full.isEmpty()) t("{0} added", name.trim()) else t("Added, but no free slot on {0}", full.joinToString())) },
                    { ctx.toast(t("Couldn't add: {0}", it.message)) })
                busy = false; onDismiss()
            }
        }) { Text(t("Add"), color = W.Accent) } },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(t("Cancel"), color = W.Text2) } })
}

/** Local mode: rename the cat, set its weight in the robots' tracker, or reset the tracker. */
@Composable
private fun LocalPetDialog(p: io.github.gccammelli.meowstache.Pet, onRenamed: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalPlatform.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(p.name) }
    var weight by remember { mutableStateOf("") }
    var reset by remember { mutableStateOf(false) }
    val lbs = weight.replace(',', '.').toDoubleOrNull()?.let { if (Repo.units.value == "kg") it / io.github.gccammelli.meowstache.LBS_TO_KG else it }
    AlertDialog(onDismissRequest = onDismiss, containerColor = W.Card,
        title = { Text(t("Edit {0}", p.name), color = W.Text) },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text(t("Name")) }, singleLine = true)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(weight, { weight = it }, label = { Text(t("Set tracker weight ({0})", Repo.unitLabel())) }, singleLine = true,
                    placeholder = { Text(Repo.weight(p.referenceLbs)) },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
                Text(t("Only if the robot keeps matching visits to the wrong cat: the tracker then starts from this weight."),
                    color = W.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                Text(t("Reset tracker…"), color = W.Red, fontSize = 14.sp, modifier = Modifier.padding(top = 16.dp).clickable { reset = true })
            }
        },
        confirmButton = { TextButton(onClick = {
            val newName = name.trim()
            onDismiss()
            Repo.launch {
                if (lbs != null && lbs > 0) Repo.setTrackerWeight(p, lbs).onFailure { ctx.toast(t("Failed: {0}", it.message)) }
                if (newName.isNotEmpty() && newName != p.name) Repo.renamePet(p, newName)
                    .fold({ ctx.toast(t("Renamed to {0}", newName)); onRenamed() }, { ctx.toast(t("Rename failed: {0}", it.message)) })
            }
        }) { Text(t("Save"), color = W.Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel"), color = W.Text2) } })
    if (reset) ConfirmDialog(t("Reset {0}'s tracker?", p.name), t("The robots forget {0}'s learned weight and zero the visit counters. ", p.name) +
        t("The history on this phone stays. Set a weight afterwards so visits are matched again."), t("Reset"),
        { Repo.launch { Repo.resetTracker(p).onFailure { ctx.toast(t("Failed: {0}", it.message)) } } }, { reset = false })
}

@Composable
private fun HomePetCard(s: AppState, p: Pet, modifier: Modifier, onClick: () -> Unit) {
    val r = s.readings(p.id)
    val (v, u) = splitWeight(yesterdayLbs(r))
    WCard(modifier, onClick = onClick, pad = 14.dp) {
        Avatar(p.image, 40.dp)
        Text(p.name, color = W.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        Text("$v $u", color = W.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 4.dp))
        r.lastOrNull()?.let {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIcon(Icons.Filled.Scale, W.Blue, Color(0xFF1E1E1E), 16.dp)
                Text(fmtAt(it.ts), color = W.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

// ---------- Insights ----------

@Composable
private fun InsightsTab(nav: NavHostController) {
    val s = state()
    Scroll {
        ErrorBanner()
        WCard(Modifier.fillMaxWidth(), onClick = { nav.navigate("recap") }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CalendarMonth, null, tint = W.Accent, modifier = Modifier.size(30.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(t("Daily Recap"), color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(t("Each pet's day: weight, visits, duration, peak time"), color = W.Text2, fontSize = 12.sp)
                }
                Chevron()
            }
        }
        Spacer(Modifier.height(14.dp))
        s.pets.forEach { p ->
            val r = s.readings(p.id)
            val (v, u) = splitWeight(yesterdayLbs(r))
            WCard(Modifier.fillMaxWidth(), onClick = { nav.navigate("petInsights/${p.id}") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(p.image, 42.dp)
                    Text(p.name, color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    Chevron()
                }
                Spacer(Modifier.height(4.dp))
                Row {
                    BigStatSmall(v, u, t("Yesterday’s weight"), Modifier.weight(1f))
                    BigStatSmall("${dayReadings(r, yesterday).size}", "", t("Yesterday’s Visits"), Modifier.weight(1f))
                }
                BigStatSmall(s.yesterdayMinutes(p.id)?.let { "%.1f".format(it) } ?: "—", "min", t("Yesterday's Duration"))
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun BigStatSmall(value: String, unit: String, label: String, modifier: Modifier = Modifier) = Column(modifier.padding(vertical = 4.dp)) {
    Text(buildAnnotatedString {
        withStyle(SpanStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold)) { append(value) }
        withStyle(SpanStyle(fontSize = 12.sp)) { append(unit) }
    }, color = W.Text)
    Text(label, color = W.Text, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
}

/** Range tabs + title shared by every history chart. The official app paywalls Month/Year; here they're all open, plus t("All"). */
@Composable
fun RangeChartCard(
    earliest: LocalDate?,
    title: String? = null,
    header: (@Composable () -> Unit)? = null,
    body: @Composable (List<io.github.gccammelli.meowstache.Bucket>, Range) -> Unit,
) {
    var range by rememberSaveable { mutableStateOf(Range.WEEK) }
    var offset by rememberSaveable(range) { mutableIntStateOf(0) } // periods back in time (the premium tier's ‹ ›)
    val b = remember(range, earliest, offset) { buckets(range, io.github.gccammelli.meowstache.pagedToday(range, LocalDate.now(), offset), earliest) }
    WCard(Modifier.fillMaxWidth()) {
        title?.let { Text(it, color = W.Text, fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp)) }
        WTabs(Range.entries.map { it.label }, range.ordinal, { range = Range.entries[it] })
        PeriodNav(rangeTitle(b), canBack = earliest != null && b.first().start > earliest, canForward = offset > 0,
            { offset++ }, { offset-- }, arrows = range != Range.ALL)
        header?.invoke()
        body(b, range)
    }
}

fun AppState.earliest(petId: String): LocalDate? = readings(petId).firstOrNull()?.ts?.localDate()

@Composable
fun PetInsightsScreen(nav: NavHostController, id: String) {
    val s = state(); val ctx = LocalPlatform.current
    val p = s.pet(id) ?: return
    val r = s.readings(id)
    Screen({ BackTopBar(t("{0}’s Insights", p.name), { nav.popBackStack() }) }) {
        Scroll {
            Text(t("Weight Overview"), color = W.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp))
            WCard(Modifier.fillMaxWidth()) { val (v, u) = splitWeight(yesterdayLbs(r)); BigStat(v, u, t("Yesterday’s weight")) }
            Spacer(Modifier.height(14.dp))
            val patterns = rememberPatterns(s, id, remember { (0..30).map { LocalDate.now().minusDays(it.toLong()) } })
            val healthyBand = healthyBand(id)
            RangeChartCard(s.earliest(id)) { b, range ->
                val w = weightSeries(r, b).map { it?.let(Repo::weightNum) }
                val nn = w.filterNotNull()
                Chart(w, b.map { it.label }, ChartKind.LINE, average = nn.takeIf { it.isNotEmpty() }?.average(),
                    tooltip = { "${Repo.num(it)} ${Repo.unitLabel()}" }, marks = marksFor(b, range, patterns, io.github.gccammelli.meowstache.Metric.WEIGHT), band = healthyBand)
                if (healthyBand != null) Legend(t("Weight") to W.Teal, t("Healthy range") to W.Green, t("Average") to W.Purple)
                else Legend(t("Weight") to W.Teal, t("Average") to W.Purple)
                PatternFooter(b, range, patterns, io.github.gccammelli.meowstache.Metric.WEIGHT)
            }
            Spacer(Modifier.height(28.dp))
            Text(t("Pet Visits Overview"), color = W.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp))
            WCard(Modifier.fillMaxWidth()) {
                val week = r.count { it.ts.localDate() in yesterday.minusDays(6)..yesterday }
                Row {
                    BigStat("${dayReadings(r, yesterday).size}", "", t("Yesterday’s Visits"), Modifier.weight(1f))
                    BigStat("$week", "", t("Weekly Visits"), Modifier.weight(1f))
                }
                Row {
                    BigStat(s.yesterdayMinutes(id)?.let { "%.1f".format(it) } ?: "—", "min", t("Yesterday's Duration"), Modifier.weight(1f))
                    BigStat("${r.size}", "", t("All-time Visits"), Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(14.dp))
            RangeChartCard(s.earliest(id), title = t("Litter-Robot Visits")) { b, range ->
                val c = countSeries(r.map { it.ts }, b).map { it.toDouble() }
                Chart(c, b.map { it.label }, ChartKind.BARS, average = c.takeIf { it.isNotEmpty() }?.average(),
                    marks = marksFor(b, range, patterns, io.github.gccammelli.meowstache.Metric.VISITS))
                Legend(t("Visits") to W.Teal, t("Average") to W.Purple)
                PatternFooter(b, range, patterns, io.github.gccammelli.meowstache.Metric.VISITS)
            }
            Spacer(Modifier.height(14.dp))
            DurationCard(s, id)
            Spacer(Modifier.height(14.dp))
            TimeOfVisitCard(s, id)
            Spacer(Modifier.height(14.dp))
            PatternsCard(s, id)
            Spacer(Modifier.height(20.dp))
            Pill(t("Export full history (CSV)"), {
                val d = s.durations(id)
                ctx.shareFile("text/csv", "${p.name}-history.csv", "timestamp,weight_lbs,weight_kg,duration_min\n" + r.joinToString("\n") {
                    "${Instant.ofEpochMilli(it.ts)},${it.lbs},${"%.2f".format(it.lbs * io.github.gccammelli.meowstache.LBS_TO_KG)},${d[it.ts]?.let { m -> "%.1f".format(m) } ?: ""}"
                })
            }, Modifier.fillMaxWidth(), icon = { Icon(Icons.Filled.FileDownload, null, tint = Color(0xFF222222)) })
        }
    }
}

// ---------- Devices ----------

@Composable
private fun DevicesTab(nav: NavHostController) {
    val s = state()
    Scroll {
        ErrorBanner()
        s.robots.forEach { RobotCard(it) { nav.navigate("robot/${it.serial}") }; Spacer(Modifier.height(14.dp)) }
        AddCard(t("Add a Device"), device = true)
    }
}

// ---------- Pets ----------

internal fun petGenderIcon(gender: String?) = when (gender) {
    "FEMALE" -> Icons.Filled.Female
    "MALE" -> Icons.Filled.Male
    else -> Icons.Filled.Pets
}

fun petSummary(p: Pet) = listOfNotNull(p.breed, listOfNotNull(p.environment, p.genderLabel.ifBlank { null }).joinToString(" ").ifBlank { null },
    Repo.ageLabel(p).ifBlank { null }).joinToString(" • ")

@Composable
private fun PetsTab(nav: NavHostController) {
    val s = state()
    var menuNa by remember { mutableStateOf(false) }
    Scroll {
        ErrorBanner()
        s.pets.forEach { p ->
            WCard(Modifier.fillMaxWidth(), pad = 0.dp, onClick = { nav.navigate("pet/${p.id}") }) {
                NetImage(p.image, Modifier.fillMaxWidth().aspectRatio(2.7f))
                Column(Modifier.padding(22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name, color = W.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Filled.MoreHoriz, t("Show menu"), tint = W.Text, modifier = Modifier.clickable { menuNa = true })
                    }
                    Text(petSummary(p), color = W.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.padding(top = 22.dp))
                    Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(W.Green, 12.dp)
                        Text(t("Last Weight: {0}", Repo.weight(s.readings(p.id).lastOrNull()?.lbs ?: p.lastLbs)), color = W.Text, fontSize = 13.sp, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
        AddCard(t("Add a pet"))
    }
    if (menuNa) InfoDialog(t("Pet options"), t("Editing or removing pets isn't available through the public API.")) { menuNa = false }
}

@Composable
fun PetProfileScreen(nav: NavHostController, id: String) {
    val s = state()
    val p = s.pet(id) ?: return
    val r = s.readings(id)
    var localEdit by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<String?>(null) }
    val localData = Repo.local.collectAsState().value
    val notes = localData.petNotes[id] ?: io.github.gccammelli.meowstache.PetNotes()
    val range = localData.weightRanges[id]
    if (localEdit) LocalPetDialog(p, { nav.popBackStack() }) { localEdit = false }
    Box(Modifier.fillMaxSize().background(W.Bg)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            NetImage(p.image, Modifier.fillMaxWidth().aspectRatio(1.67f))
            Column(Modifier.fillMaxWidth().background(W.pick(0xFF3A3A3A, 0xFFFFFFFF)).padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, color = W.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                Text(petSummary(p), color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 10.dp))
                r.lastOrNull()?.let { Text(t("Last Visit: {0}", fmt(it.ts, "dd/MM/yyyy HH:mm")), color = W.Text, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp)) }
                if (Repo.localMode || unavailableShown()) {
                    Pill(t("Edit Profile"), { if (Repo.localMode) localEdit = true else askUnavailable(t("Editing a pet's profile")) }, Modifier.padding(top = 16.dp).width(260.dp),
                        icon = { Icon(Icons.Filled.Edit, null, tint = W.Accent) })
                    if (!Repo.localMode) NotAvailable(Modifier.padding(top = 4.dp))
                }
            }
            Column(Modifier.padding(18.dp)) {
                val (v, u) = splitWeight(yesterdayLbs(r))
                MetricCard(t("SmartScale®"), t("Yesterday’s weight"), "$v $u") { nav.navigate("scale/$id") }
                Spacer(Modifier.height(14.dp))
                MetricCard(t("Visits"), t("Yesterday’s Visits"), tp("{0} visit", "{0} visits", dayReadings(r, yesterday).size)) { nav.navigate("visits/$id") }
                Spacer(Modifier.height(14.dp))
                InfoRow(petGenderIcon(p.gender), t("Gender"), p.fixedLabel)
                InfoRow(Icons.Filled.Scale, t("Reference weight"), Repo.weight(p.referenceLbs))
                InfoRow(Icons.Filled.Scale, t("Healthy weight range"), range?.let(::rangeLabel) ?: t("Tap to set")) { edit = "range" }
                InfoRow(Icons.Filled.Cake, t("Birthday"), p.birthday?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) ?: "—")
                InfoRow(Icons.Filled.CalendarMonth, t("Age"), Repo.ageLabel(p, long = true).ifBlank { "—" })
                InfoRow(Icons.Filled.Pets, t("Breed"), p.breed)
                InfoRow(Icons.Filled.Favorite, t("Adoption Day (Optional)"), p.adoption?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) ?: "—")
                InfoRow(Icons.Filled.Description, t("Adoption Details"), petNoteLabel(notes.adoptionDetails).ifBlank { t("Tap to add") }) { edit = "adoption" }
                InfoRow(Icons.Filled.MonitorHeart, t("Health Issues"), p.health)
                InfoRow(Icons.Filled.Restaurant, t("Diet"), p.diet)
                InfoRow(Icons.Filled.Schedule, t("Feeding Time"), petNoteLabel(notes.feedingTime).ifBlank { t("Tap to add") }) { edit = "feeding" }
                InfoRow(Icons.Filled.Park, t("Environment"), p.environment)
                InfoRow(Icons.Filled.EmojiEmotions, t("Personality"), notes.personality.joinToString(", ") { personalityLabel(it) }.ifBlank { t("Tap to add") }) { edit = "personality" }
            }
        }
        Box(Modifier.padding(start = 6.dp, top = 40.dp).size(40.dp).background(Color(0xCC1E1E1E), CircleShape).clickable { nav.popBackStack() },
            contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.ArrowBackIos, t("Back"), tint = Color.White, modifier = Modifier.padding(start = 6.dp).size(20.dp))
        }
    }
    fun save(f: (io.github.gccammelli.meowstache.PetNotes) -> io.github.gccammelli.meowstache.PetNotes) =
        Repo.updateLocal { it.copy(petNotes = it.petNotes + (id to f(notes))) }
    val note = t("Saved on this phone; the official app keeps its own copy.")
    when (edit) {
        "adoption" -> ChoiceDialog(t("Where did you get them?"), listOf("Breeder/Pet store", "Shelter/Rescue", "Friend/Family", "Found/Stray", "Other"),
            setOf(notes.adoptionDetails), { edit = null }, note, label = ::petNoteLabel) { v -> save { it.copy(adoptionDetails = v.first()) } }
        "feeding" -> ChoiceDialog(t("When does {0} usually eat?", p.name), listOf("Free Feeding", "Specific Times", "Not Sure"),
            setOf(notes.feedingTime), { edit = null }, note, label = ::petNoteLabel) { v -> save { it.copy(feedingTime = v.first()) } }
        "personality" -> ChoiceDialog(t("Personality"), PERSONALITIES, notes.personality.toSet(), { edit = null }, note, multi = true, label = ::personalityLabel) { v ->
            save { it.copy(personality = PERSONALITIES.filter { t -> t in v }) }
        }
        "range" -> RangeDialog(p.name, id, range ?: io.github.gccammelli.meowstache.WeightRange.around(p.referenceLbs?.takeIf { it > 0 } ?: yesterdayLbs(r) ?: 10.0, 0),
            range != null) { edit = null }
    }
}

@Composable
private fun MetricCard(title: String, label: String, value: String, onClick: () -> Unit) =
    WCard(Modifier.fillMaxWidth(), onClick = onClick, pad = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(t("View more"), color = W.Text2, fontSize = 13.sp); Chevron(W.Text2)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(label, color = W.Text2, fontSize = 13.sp, modifier = Modifier.padding(top = 18.dp))
                Text(value, color = W.Accent, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            }
            Icon(Icons.Filled.BarChart, null, tint = W.Off, modifier = Modifier.size(56.dp))
        }
    }

/** Saved in English so a pet's traits (and backups) survive a language change; shown translated. */
private val PERSONALITIES = listOf("Affectionate", "Playful", "Independent", "Curious", "Bossy", "Hunter", "Shy", "Lazy", "Vocal", "Social")

/** Adoption and feeding choices are saved in English too; this shows them translated. */
internal fun petNoteLabel(choice: String) = when (choice) {
    "Breeder/Pet store" -> t("Breeder/Pet store"); "Shelter/Rescue" -> t("Shelter/Rescue"); "Friend/Family" -> t("Friend/Family")
    "Found/Stray" -> t("Found/Stray"); "Other" -> t("Other")
    "Free Feeding" -> t("Free Feeding"); "Specific Times" -> t("Specific Times"); "Not Sure" -> t("Not Sure")
    else -> choice
}

internal fun personalityLabel(trait: String) = when (trait) {
    "Affectionate" -> t("Affectionate"); "Playful" -> t("Playful"); "Independent" -> t("Independent"); "Curious" -> t("Curious")
    "Bossy" -> t("Bossy"); "Hunter" -> t("Hunter"); "Shy" -> t("Shy"); "Lazy" -> t("Lazy"); "Vocal" -> t("Vocal"); "Social" -> t("Social")
    else -> trait
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String?, onClick: (() -> Unit)? = null) {
    WCard(Modifier.fillMaxWidth().padding(bottom = 12.dp), pad = 0.dp, onClick = onClick) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 26.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = W.Accent, modifier = Modifier.size(30.dp))
            Column(Modifier.padding(start = 20.dp)) {
                Text(label, color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                if (value != null) Text(value, color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, modifier = Modifier.padding(top = 8.dp))
                else NotAvailable(Modifier.padding(top = 6.dp))
            }
        }
    }
}

/** SmartScale® Details: weight chart (all ranges) and the full, paged reading list. */
@Composable
fun ScaleDetailsScreen(nav: NavHostController, id: String) {
    val s = state()
    val p = s.pet(id) ?: return
    val r = s.readings(id)
    var shown by remember { mutableIntStateOf(10) }
    var info by remember { mutableStateOf(false) }
    var individual by rememberSaveable { mutableStateOf(false) }
    Screen({ BackTopBar(t("SmartScale® Details"), { nav.popBackStack() }) {
        Icon(Icons.Outlined.Info, t("Info"), tint = W.Text, modifier = Modifier.size(30.dp).clickable { info = true })
    } }) {
        Scroll {
            MetricHeader(t("Yesterday’s weight"), splitWeight(yesterdayLbs(r)).let { "${it.first} ${it.second}" }) {
                WeightModeToggle(individual) { individual = it }
            }
            Spacer(Modifier.height(14.dp))
            val healthyBand = healthyBand(id)
            RangeChartCard(s.earliest(id), header = {
                Text(t("Weight Overview"), color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }) { b, _ ->
                val tip: (Double) -> String = { "${Repo.num(it)} ${Repo.unitLabel()}" }
                if (individual) {
                    val t = timedWeights(r, b)
                    Chart(t.lbs.map(Repo::weightNum), b.map { it.label }, ChartKind.DOTS, tight = true, xs = t.xs, labelXs = t.labelXs, tooltip = tip, band = healthyBand)
                } else {
                    Chart(weightSeries(r, b).map { it?.let(Repo::weightNum) }, b.map { it.label }, ChartKind.DOTS, tight = true, tooltip = tip, band = healthyBand)
                }
                val shown = if (individual) t("Every weighing") to W.Accent else t("Daily average") to W.Accent
                if (healthyBand != null) Legend(shown, t("Healthy range") to W.Green, dashedLast = false) else Legend(shown)
            }
            Spacer(Modifier.height(14.dp))
            val durations = s.durations(id)
            HistoryList(t("Recent Weight History"), r.asReversed(), shown, { shown += 20 }) { it ->
                EventRow(leading = { Avatar(p.image, 40.dp) }, title = {
                    Text(buildAnnotatedString {
                        append(t("Weight recorded - ")); withStyle(SpanStyle(color = W.Accent)) { append(Repo.weight(it.lbs)) }
                    }, color = W.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }, lines = listOfNotNull(p.name, durations[it.ts]?.let { m -> t("Visit: ≈ {0}", minSec(m)) }, fmtAt(it.ts)), trailing = { ClipButton(it.ts, durations[it.ts]) })
            }
        }
    }
    if (info) InfoDialog(t("How SmartScale® works"), t("Each time {0} visits, the Litter-Robot weighs them and assigns the reading to the pet with the closest weight. This screen shows every reading on record, not just the last week.", p.name)) { info = false }
}

@Composable
fun VisitDetailsScreen(nav: NavHostController, id: String) {
    val s = state()
    s.pet(id) ?: return
    val r = s.readings(id)
    val d = s.durations(id)
    var shown by remember { mutableIntStateOf(10) }
    Screen({ BackTopBar(t("Visit Details"), { nav.popBackStack() }) }) {
        Scroll {
            MetricHeader(t("Yesterday’s Visits"), tp("{0} visit", "{0} visits", dayReadings(r, yesterday).size))
            Spacer(Modifier.height(14.dp))
            RangeChartCard(s.earliest(id), header = {
                Text(t("Visits Overview"), color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }) { b, _ ->
                Chart(countSeries(r.map { it.ts }, b).map { it.toDouble() }, b.map { it.label }, ChartKind.DOTS)
                Legend(t("Visits") to W.Accent)
            }
            Spacer(Modifier.height(14.dp))
            HistoryList(t("Recent Visit History"), r.asReversed(), shown, { shown += 20 }) {
                EventRow(onClick = { nav.navigate("visit/$id/${it.ts}") },leading = { CircleIcon(Icons.Filled.Scale, W.Green, Color(0xFF1E1E1E), 34.dp) },
                    title = { Text(t("Pet Visit Recorded"), color = W.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold) },
                    lines = listOfNotNull(fmtAt(it.ts), d[it.ts]?.let { m -> "≈ ${minSec(m)}" }), trailing = { ClipButton(it.ts, d[it.ts]) })
            }
        }
    }
}

@Composable
private fun MetricHeader(label: String, value: String, toggle: (@Composable () -> Unit)? = null) = WCard(Modifier.fillMaxWidth(), pad = 20.dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = W.Text2, fontSize = 13.sp)
            Text(value, color = W.Accent, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
        }
        if (toggle != null) toggle() else Icon(Icons.Filled.BarChart, null, tint = W.Off, modifier = Modifier.size(56.dp))
    }
}

/** Daily averages (bars) vs every single weighing placed at its time (dots). */
@Composable
private fun WeightModeToggle(individual: Boolean, onChange: (Boolean) -> Unit) {
    val (icon, desc) = if (individual) Icons.Filled.ScatterPlot to t("Showing every weighing. Tap for daily averages.")
        else Icons.Filled.BarChart to t("Showing daily averages. Tap for every weighing.")
    Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(if (individual) W.Accent.copy(alpha = 0.2f) else Color.Transparent)
        .clickable { onChange(!individual) }, contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = if (individual) W.Accent else W.Off, modifier = Modifier.size(40.dp))
    }
}

@Composable
fun <T> HistoryList(title: String, items: List<T>, shown: Int, more: () -> Unit, row: @Composable (T) -> Unit) =
    WCard(Modifier.fillMaxWidth()) {
        Text(title, color = W.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp))
        items.take(shown).forEach { row(it); Spacer(Modifier.height(10.dp)) }
        if (items.size > shown) Text(t("See More ({0} more)", items.size - shown), color = W.Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clickable(onClick = more).padding(12.dp))
        if (items.isEmpty()) Text(t("No history yet"), color = W.Muted, modifier = Modifier.padding(8.dp))
    }

/**
 * ▶ for the video of the visit weighed at [ts] (GitHub #3), when Home Assistant has a clip near it. Clips go by time,
 * not by cat, so a reassigned weighing keeps its video.
 */
@Composable
fun ClipButton(ts: Long, visitMinutes: Double? = null) {
    val clips by Repo.clips.collectAsState()
    val parts = clipsFor(ts, clips, visitMinutes).ifEmpty { return }
    val ctx = LocalPlatform.current
    Icon(Icons.Filled.PlayCircle, t("Play the visit's video"), tint = W.Accent,
        modifier = Modifier.clickable { ctx.playVideo { parts.map { Repo.clipUrl(it) } } }.padding(8.dp))
}

@Composable
fun EventRow(leading: @Composable () -> Unit, title: @Composable () -> Unit, lines: List<String>, trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) =
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(W.Row)
            .let { if (W.dark) it else it.border(1.dp, W.Line, RoundedCornerShape(16.dp)) }
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            title()
            lines.forEach { Text(it, color = W.Text, fontSize = 13.sp) }
        }
        trailing?.invoke()
    }

// ---------- Shop ----------

@Composable
private fun ShopTab() {
    val ctx = LocalPlatform.current
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Filled.ShoppingBag, null, tint = W.Accent, modifier = Modifier.size(80.dp))
        Text(t("Shop"), color = W.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp))
        Text(t("Litter, filters, waste drawer liners and accessories."), color = W.Text2, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Pill(t("Open shop"), { ctx.openUrl(Repo.shopUrl()) }, Modifier.fillMaxWidth(), filled = true)
    }
}
