package io.github.gccammelli.meowstache.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.VisibilityOff
import io.github.gccammelli.meowstache.*
import kotlinx.datetime.LocalDate

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.MenuBook
import io.github.gccammelli.meowstache.s
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import io.github.gccammelli.meowstache.APP_NAME
import io.github.gccammelli.meowstache.Brand
import io.github.gccammelli.meowstache.LBS_TO_KG
import io.github.gccammelli.meowstache.Repo
import io.github.gccammelli.meowstache.WeightRange

// ---------- Message Center ----------

@Composable
fun MessageCenterScreen(nav: NavHostController) {
    val msgs = Repo.messages.collectAsState().value
    LaunchedEffect(Unit) { Repo.markAllRead() }
    Screen({ BackTopBar(t("Message Center"), { nav.popBackStack() }) }) {
        Scroll {
            WCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Messages"), color = W.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Box(Modifier.padding(start = 10.dp).clip(RoundedCornerShape(50)).background(W.Accent).padding(horizontal = 10.dp, vertical = 2.dp)) {
                        Text("${msgs.size}", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(t("Clear all"), color = W.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.border(2.dp, W.Text, RoundedCornerShape(50)).clickable { Repo.clearMessages() }
                            .padding(horizontal = 18.dp, vertical = 6.dp))
                }
                HorizontalDivider(Modifier.padding(vertical = 16.dp), color = W.Line)
                if (msgs.isEmpty()) Text(t("No messages. Robot and pet alerts you turn on in Account › Notifications show up here."), color = W.Muted, fontSize = 13.sp)
                msgs.forEach { m ->
                    Row(Modifier.padding(bottom = 18.dp)) {
                        val (ic, bg) = messageIcon(m)
                        CircleIcon(ic, bg, Color.White, 34.dp)
                        Column(Modifier.padding(start = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!m.read) StatusDot(W.Accent, 12.dp)
                                Text(m.title, color = W.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                            }
                            Text(m.body, color = W.Text, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                            Text(fmt(m.ts, t("d MMM yyyy 'at' HH:mm")), color = W.Text2, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    HorizontalDivider(Modifier.padding(bottom = 18.dp), color = W.Line)
                }
            }
        }
    }
}

/** The official app's message icons: bell for status, bulb for tips, bin for the waste drawer. */
internal fun messageIcon(m: Message) = when {
    ":drawer:" in m.key || (m.key.isEmpty() && "drawer" in m.title.lowercase()) -> Icons.Filled.Delete to W.Accent
    ":deepclean:" in m.key || (m.key.isEmpty() && "deep clean" in m.title.lowercase()) -> Icons.Filled.Lightbulb to W.Accent
    ":fw:" in m.key || (m.key.isEmpty() && "update" in m.title.lowercase()) -> Icons.Filled.SystemUpdate to W.Blue
    else -> Icons.Filled.Notifications to W.Green
}

// ---------- Account ----------

private const val COFFEE = "https://buymeacoffee.com/cammelli"
/** This version's release page; previews (e.g. "1.1.0-beta") have no tag of their own, so they get the releases list. */
private fun releaseNotes(version: String) = "https://github.com/gccammelli/meowstache/releases" + if ('-' in version) "" else "/tag/v$version"

@Composable
fun AccountScreen(nav: NavHostController) {
    val s = state(); val ctx = LocalPlatform.current
    var login by remember { mutableStateOf(false) }
    var privacy by remember { mutableStateOf(false) }
    var diag by remember { mutableStateOf(false) }
    var videos by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun toast(t: String) = ctx.toast(t)
    Screen({ BackTopBar(t("Account"), { nav.popBackStack() }) }) {
        Scroll {
            WCard(Modifier.fillMaxWidth(), onClick = { login = true }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${s.firstName} ${s.lastName}".trim().ifBlank { t("Account") }, color = W.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(Repo.email(), color = W.Text, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    Chevron()
                }
            }
            if (!Repo.localMode) Group(t("Account"), W.Accent) {
                ListRow(t("Login Information"), null, { login = true }, icon = Icons.Filled.AccountBox)
                ListRow(t("Addresses"), null, { ctx.openUrl(Repo.storeUrl("customer/address/")) }, icon = Icons.Filled.Home, divider = true)
                ListRow(t("Payment Methods"), null, { ctx.openUrl(Repo.storeUrl("vault/cards/listaction/")) }, icon = Icons.Filled.CreditCard, divider = true)
                ListRow(t("Referral Dashboard"), null, { ctx.openUrl("https://www.whisker.com/share") }, icon = Icons.Filled.Groups, divider = true)
            }
            if (!Repo.localMode) Group(t("Orders & Subscriptions"), W.Green) {
                ListRow(t("Orders"), null, { ctx.openUrl(Repo.storeUrl("sales/order/history/")) }, icon = Icons.Filled.LocalShipping)
                ListRow(t("Subscriptions"), null, { ctx.openUrl(Repo.storeUrl("customer/subscriptions/")) }, icon = Icons.Filled.Autorenew, divider = true)
                ListRow(t("Returns"), null, { ctx.openUrl(Repo.storeUrl("returns")) }, icon = Icons.AutoMirrored.Filled.AssignmentReturn, divider = true)
            }
            Group(t("Settings"), W.Blue) {
                ListRow(t("Notifications"), null, { nav.navigate("notifications") }, icon = Icons.Filled.Notifications)
                ListRow(t("Region"), null, { nav.navigate("region") }, icon = Icons.Filled.Place, divider = true)
                ListRow(t("Language"), I18n.languages[I18n.active], { nav.navigate("language") }, icon = Icons.Filled.Language, divider = true)
                ListRow(t("App Version"), null, { nav.navigate("about") }, icon = Icons.Filled.Pets, divider = true)
                ListRow(t("Firmware Updates"), null, { nav.navigate("firmware") }, icon = Icons.Filled.SystemUpdate, divider = true)
                ListRow(t("Release Notes"), null, { ctx.openUrl(releaseNotes(ctx.appVersion)) }, icon = Icons.Filled.Edit, divider = true)
                ListRow(t("Measurement Units"), null, { nav.navigate("units") }, icon = Icons.Filled.Straighten, divider = true)
                ListRow(t("Back up history"), t("Save every weighing and setting to a file"), {
                    ctx.saveFile("meowstache-${LocalDate.now()}.json", Repo.exportBackup()) { e -> toast(if (e == null) t("History backed up") else t("Backup failed: {0}", e.message)) }
                }, icon = Icons.Filled.Backup, divider = true)
                if (!Repo.demo) ListRow(t("Visit Videos"), Repo.clipsFolder?.let { t("Home Assistant media › {0}", it) } ?: t("A camera clip for each visit, from Home Assistant"), { videos = true },
                    icon = Icons.Filled.Videocam, divider = true)
                if (Repo.localMode) ListRow(t("Home Assistant diagnostics"), t("Save what Meowstache sees, to send with a bug report"), { diag = true },
                    icon = Icons.Filled.BugReport, divider = true)
                ListRow(t("Restore history"), t("Merge a backup file into this phone"), {
                    ctx.openFile { r ->
                        r ?: return@openFile
                        scope.launch {
                            runCatching { Repo.importBackup(r.getOrThrow()) }
                                .fold({ toast(t("Restored · {0} weighings on record", "%,d".format(it))) }, { toast(t("Restore failed: {0}", it.message)) })
                        }
                    }
                },
                    icon = Icons.Filled.Restore, divider = true)
                HorizontalDivider(color = W.Line, thickness = 1.dp)
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Article, null, tint = W.Icon, modifier = Modifier.padding(end = 16.dp).size(24.dp))
                    Text(t("Show Blogs on Home"), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Switch(Repo.showBlogs.collectAsState().value, Repo::setShowBlogs, colors = SwitchDefaults.colors(checkedTrackColor = W.Blue, checkedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFFDDDDDD), uncheckedThumbColor = Color.White, uncheckedBorderColor = Color.Transparent))
                }
                HorizontalDivider(color = W.Line, thickness = 1.dp)
                var unavailableInfo by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.VisibilityOff, null, tint = W.Icon, modifier = Modifier.padding(end = 16.dp).size(24.dp))
                    Text(t("Show unavailable features"), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Outlined.Info, t("Info"), tint = W.Accent, modifier = Modifier.padding(start = 8.dp).size(20.dp).clickable { unavailableInfo = true })
                    Spacer(Modifier.weight(1f))
                    Switch(unavailableShown(), Repo::setShowUnavailable, colors = SwitchDefaults.colors(checkedTrackColor = W.Blue, checkedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFFDDDDDD), uncheckedThumbColor = Color.White, uncheckedBorderColor = Color.Transparent))
                }
                if (unavailableInfo) AlertDialog(
                    onDismissRequest = { unavailableInfo = false },
                    containerColor = W.Card,
                    title = { Text(t("Unavailable features"), color = W.Text) },
                    text = { Text(t("{0} can't fully replace Whisker's app: Whisker's cloud only lets other apps do some things, so features like ", APP_NAME) +
                        t("the sleep schedule, network setup or factory reset stay in the official app. They're shown greyed out as \"not available\", ") +
                        t("or hidden with this switch.\n\nFor full control without Whisker's cloud, the community ESPHome firmware runs the robot through ") +
                        t("your own Home Assistant, and {0}'s local mode can then do everything.", APP_NAME), color = W.Text2) },
                    confirmButton = { TextButton(onClick = { unavailableInfo = false }) { Text(t("OK"), color = W.Accent) } },
                    dismissButton = { TextButton(onClick = { ctx.openUrl("https://codeberg.org/Joseph-DiGiovanni/esphome-litter-robot") }) { Text(t("About the firmware"), color = W.Accent) } },
                )
            }
            Group(t("Support"), W.Red) {
                ListRow(t("Meowstache Privacy"), t("What this app stores and sends"), { privacy = true }, icon = Icons.Filled.PrivacyTip)
                ListRow(t("Email Meowstache"), "meowstache.app@gmail.com", { ctx.openUrl("mailto:meowstache.app@gmail.com") }, icon = Icons.Filled.Email, divider = true)
                ListRow(t("Report a Meowstache Issue"), null, { ctx.openUrl("https://github.com/gccammelli/meowstache/issues") }, icon = Icons.Filled.BugReport, divider = true)
                ListRow(t("Litter-Robot Support"), t("The manufacturer's help and contact page"), { ctx.openUrl("https://www.litter-robot.com/support/#contact-us") }, icon = Icons.Filled.SupportAgent, divider = true)
                ListRow(t("Litter-Robot FAQ"), t("The manufacturer's FAQ"), { ctx.openUrl("https://www.litter-robot.com/faq.html") }, icon = Icons.AutoMirrored.Filled.Help, divider = true)
                ListRow(t("Buy me a coffee"), t("Help keep Meowstache going"), { ctx.openUrl(COFFEE) }, icon = Icons.Filled.LocalCafe, divider = true)
                ListRow(t("Litter-Robot 4 Guide"), t("The manufacturer's setup guide"), { ctx.openUrl("https://www.litter-robot.com/support/litter-robot-4/") }, icon = Icons.AutoMirrored.Filled.MenuBook, divider = true)
            }
            Spacer(Modifier.height(20.dp))
            Pill(if (Repo.demo) t("Exit Demo") else t("Log Out"), {
                Repo.logout()
                nav.navigate("welcome") { popUpTo(0) }
            }, Modifier.fillMaxWidth())
            Text(t("Made with spite 💔\nV{0}", LocalPlatform.current.appVersion), color = W.Text, fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp))
        }
    }
    if (videos) VideosDialog { videos = false }
    if (diag) ConfirmDialog(t("Home Assistant diagnostics"),
        t("Saves a file with what Meowstache reads from Home Assistant about your robots: their entities, current values and the last day of history, ") +
            t("plus how the app understood them. It includes robot and cat names and weights, but not your token or Home Assistant's address. ") +
            t("Send it with a bug report (meowstache.app@gmail.com or GitHub) so we can see what your firmware reports."),
        t("Save file"), {
            val version = ctx.appVersion
            Repo.launch {
                runCatching { Repo.haDiagnostics(version) }.fold(
                    { text -> ctx.saveFile("meowstache-ha-diagnostics-${LocalDate.now()}.json", text) { e -> toast(if (e == null) t("Diagnostics saved") else t("Couldn't save: {0}", e.message)) } },
                    { toast(t("Couldn't read Home Assistant: {0}", it.message)) })
            }
        }, { diag = false })
    if (privacy && Repo.localMode) ConfirmDialog(t("Meowstache Privacy"),
        t("• Local mode only talks to your own Home Assistant, at the address you entered. Nothing is sent to the Litter-Robot servers.\n") +
        t("• The access token is kept on this phone, encrypted with a key in the phone's secure hardware, and never backed up.\n") +
        t("• Your robot and pet history is stored only on this phone (and in Android's own backup, if you use it).\n") +
        t("• No analytics, no ads, no other servers."),
        t("ESPHome firmware"), { ctx.openUrl(io.github.gccammelli.meowstache.ESPHOME_FIRMWARE_URL) }, { privacy = false }, dismiss = t("Close"))
    else if (privacy) ConfirmDialog(t("Meowstache Privacy"),
        t("• Your password goes straight to the Litter-Robot login server over HTTPS and is never stored.\n") +
        t("• A login token is kept on this phone, encrypted with a key in the phone's secure hardware, and never backed up.\n") +
        t("• Your robot and pet history is stored only on this phone (and in Android's own backup, if you use it).\n") +
        t("• The app only talks to the Litter-Robot servers. No analytics, no ads, no other servers.\n\n") +
        t("Your data on the Litter-Robot servers is covered by the manufacturer's own privacy policy."),
        t("Manufacturer's policy"), { ctx.openUrl("https://www.litter-robot.com/legal.html#privacypolicy") }, { privacy = false }, dismiss = t("Close"))
    if (login && Repo.localMode) InfoDialog(t("Home Assistant"), t("Connected to {0}.\n\n", Repo.email()) +
        t("To disconnect for good, log out here and delete the Meowstache token in Home Assistant (your profile › Security).")) { login = false }
    else if (login) ConfirmDialog(t("Login Information"), t("Signed in as {0}.\n\nYour email and password belong to your Litter-Robot account. You can change the password on the manufacturer's website.", Repo.email()),
        t("Change password"), { ctx.openUrl(Repo.storeUrl("customer/account/forgotpassword/")) }, { login = false })
}

@Composable
private fun Group(title: String, dot: Color, content: @Composable () -> Unit) {
    Spacer(Modifier.height(14.dp))
    SectionHeader(title, dot = dot)
    WCard(Modifier.fillMaxWidth(), pad = 0.dp) { Column(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) { content() } }
}

@Composable
private fun KeyValue(key: String, value: String, divider: Boolean = true) {
    Text(key, color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
    Text(value, color = W.Text, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
    if (divider) HorizontalDivider(color = W.Line, thickness = 1.dp)
}

@Composable
fun AboutScreen(nav: NavHostController) = Screen({ BackTopBar(t("App Version"), { nav.popBackStack() }) }) {
    val ctx = LocalPlatform.current
    Scroll {
        Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) { Brand(90) }
        WCard(Modifier.fillMaxWidth(), pad = 0.dp) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                KeyValue(t("Package"), LocalPlatform.current.appId)
                KeyValue(t("Version"), LocalPlatform.current.appVersion)
                KeyValue(t("Build"), "${LocalPlatform.current.buildNumber}")
                Text(t("Buy me a coffee"), color = W.Accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { ctx.openUrl(COFFEE) }.padding(top = 16.dp))
                Text(t("Release Notes"), color = W.Accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { ctx.openUrl(releaseNotes(ctx.appVersion)) }.padding(vertical = 16.dp))
            }
        }
        Text(t("An unofficial companion app for the Litter-Robot 4 that keeps your pets' full history and adds pet alerts. It doesn't replace the official app and isn't affiliated with its maker.\n\nLitter-Robot, SmartScale and LitterHopper are trademarks of Whisker (Automated Pet Care Products, LLC); other names are trademarks of their owners. Meowstache is not affiliated with or endorsed by Whisker."),
            color = W.Text2, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
    }
}

@Composable
fun LanguageScreen(nav: NavHostController) = Screen({ BackTopBar(t("Language"), { nav.popBackStack() }) }) {
    val scope = rememberCoroutineScope()
    var pick by remember { mutableStateOf(I18n.choice) }
    Scroll {
        Text(t("Pick the language of the app. Pet and robot names, and anything the server sends, stay as they are."), color = W.Text, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
        (listOf("" to t("System default")) + I18n.languages.toList()).forEach { (code, name) ->
            ListRow(name, null, { pick = code; scope.launch { Repo.setLanguage(code) } }, extra = if (pick == code) "✓" else null, divider = true)
        }
    }
}

@Composable
fun RegionScreen(nav: NavHostController) = Screen({ BackTopBar(t("Region"), { nav.popBackStack() }) }) {
    var pick by remember { mutableStateOf(Repo.region()) }
    var open by remember { mutableStateOf(false) }
    Scroll {
        Text(t("Please select your region below."), color = W.Text, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
        Box {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White).clickable { open = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(pick, color = Color(0xFF1E1E1E), fontSize = 15.sp, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ExpandMore, null, tint = Color(0xFF1E1E1E))
            }
            androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = Color.White) {
                Repo.regions.forEach { r ->
                    androidx.compose.material3.DropdownMenuItem({ Text(r, color = Color(0xFF1E1E1E)) }, { pick = r; open = false })
                }
            }
        }
        Text(t("Picks which regional website the Shop and account links open."), color = W.Text2, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp))
        Spacer(Modifier.height(28.dp))
        Pill(t("Save"), { Repo.updateLocal { it.copy(region = pick) }; nav.popBackStack() }, Modifier.fillMaxWidth().padding(horizontal = 40.dp), filled = true)
    }
}

@Composable
fun FirmwareScreen(nav: NavHostController) = Screen({ BackTopBar(t("Firmware Updates"), { nav.popBackStack() }) }) {
    val s = state()
    var details by remember { mutableStateOf<io.github.gccammelli.meowstache.Robot?>(null) }
    val latest = remember { mutableStateOf<Map<String, String?>>(emptyMap()) }
    LaunchedEffect(s.robots.map { it.serial }) { s.robots.forEach { r -> latest.value += r.serial to Repo.latestFirmware(r) } }
    Scroll {
        s.robots.forEach { r ->
            val l = latest.value[r.serial]
            WCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RobotArt(30.dp)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(r.name, color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(t("Version: {0}", r.raw.s("espFirmware") ?: "—"), color = W.Text, fontSize = 12.sp)
                    }
                    Text(when { l == null -> if (r.serial in latest.value) t("Couldn't check") else t("Checking…"); "Update available" in l -> t("Update available"); else -> t("Up to date") },
                        color = if (l != null && "Update available" in l) W.Accent else W.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Text(t("Firmware details"), color = W.Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable { details = s.robots.firstOrNull() }.padding(16.dp))
        val ctx = LocalPlatform.current; val scope = rememberCoroutineScope()
        var install by remember { mutableStateOf<io.github.gccammelli.meowstache.Robot?>(null) }
        s.robots.filter { latest.value[it.serial]?.contains("Update available") == true }.forEach { r ->
            Pill(t("Install update on {0}", r.name), { install = r }, Modifier.fillMaxWidth().padding(top = 8.dp), filled = true)
        }
        install?.let { r ->
            ConfirmDialog(t("Install firmware update?"), t("{0} will download and install the update. It can't cycle while updating, so make sure no cat needs it for a few minutes.", r.name), t("Install"), {
                scope.launch {
                    Repo.triggerFirmwareUpdate(r).fold({ ok -> ctx.toast(if (ok) t("Update started") else t("Update not started")) },
                        { ctx.toast(t("Failed: {0}", it.message)) })
                }
            }, { install = null })
        }
    }
    details?.let { r ->
        InfoDialog(t("Firmware Information"), t("Installed: ESP {0} / PIC {1} / TOF {2}\n\nLatest: {3}", r.raw.s("espFirmware"), r.raw.s("picFirmwareVersion"), r.raw.s("laserBoardFirmwareVersion"), latest.value[r.serial] ?: t("checking…"))) { details = null }
    }
}

@Composable
fun UnitsScreen(nav: NavHostController) = Screen({ BackTopBar(t("Measurement Units"), { nav.popBackStack() }) }) {
    val u = Repo.units.collectAsState().value
    val d = Repo.decimals.collectAsState().value
    Scroll {
        WCard(Modifier.fillMaxWidth(), pad = 22.dp) {
            Text(t("Measurement Type"), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(18.dp))
            Segmented(listOf(t("Metric"), t("Imperial")), if (u == "kg") 0 else 1, { Repo.setUnits(if (it == 0) "kg" else "lb") })
        }
        Spacer(Modifier.height(14.dp))
        WCard(Modifier.fillMaxWidth(), pad = 22.dp) {
            Text(t("Weight Precision"), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(18.dp))
            Segmented(listOf(Repo.weight(10.8, 1), Repo.weight(10.8, 2)), d - 1, { Repo.setDecimals(it + 1) })
        }
    }
}

// ---------- Notifications ----------

@Composable
private fun Toggle(label: String, checked: Boolean, enabled: Boolean = true, info: (() -> Unit)? = null, na: Boolean = false, onChange: (Boolean) -> Unit = {}) {
    if (na && !unavailableShown()) return
    Row(Modifier.fillMaxWidth().let { if (na) it.clickable { askUnavailable(label) } else it }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = if (enabled) W.Text else W.Muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                if (info != null) Icon(Icons.Outlined.Info, t("Info"), tint = W.Accent, modifier = Modifier.padding(start = 8.dp).size(20.dp).clickable(onClick = info))
            }
            if (na) NotAvailable()
        }
        Switch(checked, onChange, enabled = enabled, colors = SwitchDefaults.colors(
            checkedTrackColor = W.Blue, checkedThumbColor = Color.White, uncheckedTrackColor = Color(0xFFDDDDDD), uncheckedThumbColor = Color.White,
            uncheckedBorderColor = Color.Transparent, disabledCheckedTrackColor = W.Blue.copy(alpha = 0.4f), disabledUncheckedTrackColor = W.pick(0xFF666666, 0xFFEEEEEE),
        ))
    }
}

@Composable
private fun <T> Choice(options: List<T>, selected: T, suffix: (T) -> String, onSelect: (T) -> Unit) =
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            Text(suffix(o), color = if (o == selected) Color(0xFF2B2B2B) else W.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (o == selected) W.Accent else W.Inner)
                    .clickable { onSelect(o) }.padding(horizontal = 14.dp, vertical = 8.dp))
        }
    }

@Composable
fun NotificationsScreen(nav: NavHostController) {
    val s = state(); val ctx = LocalPlatform.current
    val a = Repo.alerts.collectAsState().value
    var usageOpen by remember { mutableStateOf(false) }
    fun update(n: io.github.gccammelli.meowstache.AlertSettings) { Repo.setAlerts(n); ctx.scheduleAlerts() }
    Screen({ BackTopBar(t("Notifications"), { nav.popBackStack() }) }) {
        Scroll {
            // The official app's push topics, rebuilt locally: checked on this phone with the pet alerts.
            val t = a.robot
            fun topics(f: (io.github.gccammelli.meowstache.RobotTopics) -> io.github.gccammelli.meowstache.RobotTopics) = update(a.copy(robot = f(t)))
            var info by remember { mutableStateOf<Pair<String, String>?>(null) }
            WCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Device:"), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(s.robots.firstOrNull()?.model ?: "—", color = W.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 10.dp).clip(RoundedCornerShape(50)).background(W.pick(0xFF262626, 0xFFF1F1F1)).padding(horizontal = 16.dp, vertical = 8.dp))
                }
                Text(t("Receive push notifications about your Litter-Robot 4. Select the topics you want to be informed about."),
                    color = W.Text, fontSize = 12.sp, modifier = Modifier.padding(vertical = 10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).background(W.pick(0xFF2A2A2A, 0xFFF1F1F1), CircleShape).clickable { usageOpen = !usageOpen }, contentAlignment = Alignment.Center) {
                        Icon(if (usageOpen) Icons.Filled.ExpandMore else Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = W.Text)
                    }
                    Box(Modifier.weight(1f).padding(start = 14.dp)) { Toggle(t("Robot Usage"), t.usage) { v -> topics { it.copy(usage = v) } } }
                }
                if (usageOpen) Column(Modifier.padding(start = 44.dp)) {
                    Toggle(t("Drawer full"), t.drawerFull, enabled = t.usage) { v -> topics { it.copy(drawerFull = v) } }
                    Toggle(t("Low Litter"), t.lowLitter, enabled = t.usage) { v -> topics { it.copy(lowLitter = v) } }
                    Toggle(t("Clean Cycle Complete"), t.cycleComplete, enabled = t.usage) { v -> topics { it.copy(cycleComplete = v) } }
                    Toggle(t("Clean Cycle Interrupted"), t.cycleInterrupted, enabled = t.usage) { v -> topics { it.copy(cycleInterrupted = v) } }
                    Toggle(t("Cat Visit Summary"), t.visits, enabled = t.usage,
                        info = { info = t("Cat Visit Summary") to t("As soon as the cat is weighed: which cat and its weight. How long it stayed is added to the same notification once the clean cycle starts: the robot doesn't log when a cat leaves, so {0} works it out from that cycle and its wait timer.", APP_NAME) }) { v -> topics { it.copy(visits = v) } }
                    Toggle(t("Maintenance Tips"), t.maintenance, enabled = t.usage) { v -> topics { it.copy(maintenance = v) } }
                    Toggle(t("Cat Detected"), t.catDetected, enabled = t.usage,
                        info = { info = t("Cat Detected") to t("As soon as the robot detects a cat, the start of a visit. Turn on Instant Notifications to get it within seconds; otherwise it arrives with the next 30-minute check.") }) { v -> topics { it.copy(catDetected = v) } }
                    Toggle(t("Hopper Enabled"), false, enabled = false, na = true)
                }
                Toggle(t("Errors"), t.errors, info = { info = t("Errors") to t("Robot faults from the activity log (bonnet removed, cat sensor or globe motor fault, battery backup) and the robot going offline for 1 or 24 hours.") }) { v -> topics { it.copy(errors = v) } }
                Toggle(t("Software Updates"), t.updates, info = { info = t("Software Updates") to t("Tells you when newer firmware is published for your robot. The robot installs updates by itself.") }) { v -> topics { it.copy(updates = v) } }
                var instant by remember { mutableStateOf(Repo.instantNotifications) }
                if (ctx.canInstantNotifications && !Repo.demo && !Repo.localMode) Toggle(t("Instant Notifications"), instant,
                    info = { info = t("Instant Notifications") to t("Keeps a live connection to your robot, the same live updates Home Assistant uses, so ") +
                        t("notifications arrive within seconds instead of every 30 minutes. Gentle on Whisker's servers: one connection, and at most one ") +
                        t("check every 2 minutes. Android requires a silent notification while it's on; swipe it away to hide it, and instant notifications keep working.") }) { v ->
                    instant = v; Repo.setInstantNotifications(v); ctx.syncInstantNotifications()
                }
                Text(if (instant && ctx.canInstantNotifications && !Repo.localMode) t("Checked by {0} on this phone as soon as your robot changes, not pushed by the manufacturer.", APP_NAME)
                    else t("Checked by {0} on this phone every 30 minutes, not pushed by the manufacturer.", APP_NAME), color = W.Text2, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
            info?.let { (title, text) -> InfoDialog(title, text) { info = null } }
            Spacer(Modifier.height(14.dp))
            if (unavailableShown()) WCard(Modifier.fillMaxWidth(), onClick = { askUnavailable(t("LitterHopper notifications")) }) {
                Text(t("LitterHopper"), color = W.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold); NotAvailable()
            }

            // ---- Meowstache's own alerts, checked on this phone every 30 minutes ----
            Spacer(Modifier.height(14.dp))
            WCard(Modifier.fillMaxWidth()) {
                Text(t("Pet Alerts"), color = W.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(t("Checked by {0} on this phone every 30 minutes.", APP_NAME), color = W.Text2, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))

                Toggle(t("No litter box visit"), a.noVisitEnabled) { update(a.copy(noVisitEnabled = it)) }
                if (a.noVisitEnabled) {
                    Text(t("Alert when a pet hasn't visited for"), color = W.Text2, fontSize = 12.sp)
                    Choice(listOf(1.0, 1.5, 2.0, 3.0), a.noVisitDays, { tp("{0} day", "{0} days", it) }) { update(a.copy(noVisitDays = it)) }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = W.Line)

                Toggle(t("Too many visits"), a.tooManyEnabled) { update(a.copy(tooManyEnabled = it)) }
                if (a.tooManyEnabled) {
                    Text(t("Alert when a pet visits more than this many times in 24 hours"), color = W.Text2, fontSize = 12.sp)
                    Choice(listOf(4, 6, 8, 10, 12), a.tooManyVisits, { "$it" }) { update(a.copy(tooManyVisits = it)) }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = W.Line)

                Toggle(t("Unusual patterns"), a.patternsEnabled) { update(a.copy(patternsEnabled = it)) }
                Text(t("Significant changes in visits, weight or duration vs the previous 4 weeks."), color = W.Text2, fontSize = 12.sp)
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = W.Line)

                Toggle(t("Daily recap"), a.recapEnabled) { update(a.copy(recapEnabled = it)) }
                if (a.recapEnabled) {
                    Text(t("Yesterday's summary for every pet, sent at"), color = W.Text2, fontSize = 12.sp)
                    Choice(listOf(7, 8, 9, 10), a.recapHour, { io.github.gccammelli.meowstache.hourLabel(it) }) { update(a.copy(recapHour = it)) }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = W.Line)

                Text(t("Out of healthy weight range"), color = W.Text, fontSize = 13.sp)
                Text(t("Per pet. Alerts when the daily average weight leaves the pet's healthy weight range, and when it comes back. Set the range on the pet's profile."),
                    color = W.Text2, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
                val ranges = Repo.local.collectAsState().value.weightRanges
                s.pets.forEach { p ->
                    val range = ranges[p.id]
                    Row(Modifier.fillMaxWidth().clickable { nav.navigate("pet/${p.id}") }.padding(vertical = 6.dp).testTag("range alert ${p.id}"),
                        verticalAlignment = Alignment.CenterVertically) {
                        Avatar(p.image, 40.dp)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(p.name, color = W.Text, fontSize = 13.sp)
                            Text(range?.let { t("Range {0}", rangeLabel(it)) } ?: t("No range set: tap to set one"), color = W.Text2, fontSize = 12.sp)
                        }
                        Switch(range != null && p.id in a.rangeAlerts, { on ->
                            update(a.copy(rangeAlerts = if (on) a.rangeAlerts + (p.id to nowMs()) else a.rangeAlerts - p.id))
                        }, enabled = range != null, modifier = Modifier.testTag("range alert switch ${p.id}"), colors = SwitchDefaults.colors(
                            checkedTrackColor = W.Blue, checkedThumbColor = Color.White, uncheckedTrackColor = Color(0xFFDDDDDD), uncheckedThumbColor = Color.White,
                            uncheckedBorderColor = Color.Transparent, disabledCheckedTrackColor = W.Blue.copy(alpha = 0.4f), disabledUncheckedTrackColor = W.pick(0xFF666666, 0xFFEEEEEE),
                        ))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Pill(t("Check now"), {
                    val st = Repo.state.value
                    val found = io.github.gccammelli.meowstache.allAlerts(st, Repo.alerts.value)
                    ctx.notifyNew(found)
                    ctx.toast(if (found.isEmpty()) t("Nothing to report") else tp("{0} alert active", "{0} alerts active", found.size))
                }, Modifier.fillMaxWidth())
            }
        }
    }
}

/** "4.3–4.8 kg": both bounds in the user's units and precision. */
fun rangeLabel(r: WeightRange): String = "${Repo.num(Repo.weightNum(r.minLbs))}–${Repo.weight(r.maxLbs)}"

/** A weight picked as two wheels (whole number, decimals) in the user's units; decimals follow the precision setting. */
private class WeightPick(lbs: Double) {
    val kg = Repo.units.value == "kg"
    val steps = if (Repo.decimals.value == 2) 100 else 10
    val wholes = if (kg) (1..20).toList() else (2..45).toList()
    private val start = kotlin.math.floor(Repo.weightNum(lbs) * steps + 0.5).toLong()
        .coerceIn(wholes.first().toLong() * steps, wholes.last().toLong() * steps + steps - 1) // clamp the value, not just the whole part
    var whole by mutableStateOf((start / steps).toInt())
    var frac by mutableStateOf((start % steps).toInt())
    val lbs: Double get() = (whole + frac.toDouble() / steps).let { if (kg) it / LBS_TO_KG else it }
    /** False until a wheel moves; the unit/precision rounding of an untouched pick isn't a change. */
    val changed: Boolean get() = whole.toLong() * steps + frac != start
    val wholeLabels = wholes.map { "$it" }
    val fracLabels = (0 until steps).map { if (steps == 100) "%02d".format(it) else "$it" }
    val onWhole: (Int) -> Unit = { whole = wholes[it] }
    val onFrac: (Int) -> Unit = { frac = it }
}

@Composable
private fun WeightWheels(label: String, pick: WeightPick) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = W.Text2, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Wheel(pick.wholeLabels, pick.wholes.indexOf(pick.whole), pick.onWhole, Modifier.width(72.dp).testTag(t("{0} wheel", label)), rowHeight = 36.dp, visible = 3)
            Text(".", color = W.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Wheel(pick.fracLabels, pick.frac, pick.onFrac, Modifier.width(72.dp), rowHeight = 36.dp, visible = 3)
            Text(Repo.unitLabel(), color = W.Text2, fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

/** Lowest and highest healthy weight; Save stays off until the lowest is below the highest. Shown from the pet's profile. */
@Composable
fun RangeDialog(name: String, petId: String, start: WeightRange, isSet: Boolean, onDismiss: () -> Unit) {
    val low = remember { WeightPick(start.minLbs) }
    val high = remember { WeightPick(start.maxLbs) }
    val valid = low.lbs < high.lbs
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss, containerColor = W.Card,
        title = { Text(t("{0}'s healthy weight range", name), color = W.Text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WeightWheels(t("Lowest"), low)
                WeightWheels(t("Highest"), high)
                if (!valid) Text(t("The lowest weight must be below the highest."), color = W.Red, fontSize = 12.sp)
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(enabled = valid, onClick = {
                // Untouched wheels keep a saved range's exact bounds (and so its start), whatever the units' rounding.
                Repo.setWeightRange(petId, if (isSet && !low.changed && !high.changed) start else WeightRange(low.lbs, high.lbs, start.setAt)); onDismiss()
            }) { Text(t("Save"), color = if (valid) W.Accent else W.Muted) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = { if (isSet) Repo.setWeightRange(petId, null); onDismiss() }) {
                Text(if (isSet) t("Remove") else t("Cancel"), color = W.Text2)
            }
        },
    )
}

/** Visit videos (GitHub #3): which Home Assistant media folder holds the clips; Whisker mode also needs the address and a token. */
@Composable
private fun VideosDialog(onDismiss: () -> Unit) {
    val ctx = LocalPlatform.current; val scope = rememberCoroutineScope()
    var folder by remember { mutableStateOf(Repo.clipsFolder ?: "meowstache") }
    var url by remember { mutableStateOf("http://homeassistant.local:8123") }
    var token by remember { mutableStateOf("") }
    var away by remember { mutableStateOf(Repo.clipsAwayUrl.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val cloud = !Repo.localMode
    val colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
        focusedBorderColor = W.Accent, unfocusedBorderColor = W.Muted, focusedLabelColor = W.Accent,
        cursorColor = W.Accent, focusedTextColor = W.Text, unfocusedTextColor = W.Text,
    )
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss, containerColor = W.Card,
        title = { Text(t("Visit Videos"), color = W.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(t("A Home Assistant automation saves a clip when a cat shows up; {0} adds a play button to that visit. ", APP_NAME) +
                    t("Works with any camera in Home Assistant, Ring included."), color = W.Text2, fontSize = 13.sp)
                Text(t("Setup guide"), color = W.Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp).clickable { ctx.openUrl("https://github.com/gccammelli/meowstache/blob/main/docs/visit-videos.md") })
                if (cloud) {
                    androidx.compose.material3.OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth().padding(top = 12.dp),
                        label = { Text(t("Home Assistant address")) }, singleLine = true, colors = colors)
                    androidx.compose.material3.OutlinedTextField(token, { token = it }, Modifier.fillMaxWidth().padding(top = 8.dp),
                        label = { Text(t("Long-lived access token")) }, singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), colors = colors)
                }
                androidx.compose.material3.OutlinedTextField(folder, { folder = it }, Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text(t("Media folder")) }, singleLine = true, colors = colors)
                androidx.compose.material3.OutlinedTextField(away, { away = it }, Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text(t("Away address (optional)")) }, placeholder = { Text("https://….ui.nabu.casa") }, singleLine = true, colors = colors)
                Text(t("For videos away from home: Home Assistant's remote address. The home address is tried first."),
                    color = W.Text2, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                error?.let { Text(it, color = W.Red, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(enabled = !busy && folder.isNotBlank() && (!cloud || token.isNotBlank()), onClick = {
                busy = true; error = null
                scope.launch {
                    runCatching { Repo.setVideos(folder, url, token, away) }
                        .onSuccess { ctx.toast(if (it == 0) t("Connected · no videos yet: they'll appear after the next visit") else tp("Connected · {0} video found", "Connected · {0} videos found", it)); onDismiss() }
                        .onFailure { error = it.message ?: t("Couldn't connect") }
                    busy = false
                }
            }) { Text(if (busy) t("Checking…") else t("Save"), color = W.Accent) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = { if (Repo.clipsFolder != null) Repo.videosOff(); onDismiss() }) {
                Text(if (Repo.clipsFolder != null) t("Turn off") else t("Cancel"), color = W.Text2)
            }
        },
    )
}
