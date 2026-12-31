package app.macrolog.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import app.macrolog.data.DEFAULT_REMINDERS
import app.macrolog.data.Profile
import app.macrolog.data.reminderLabel
import app.macrolog.data.Reminder
import java.time.LocalDate
import java.time.LocalTime
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.health.connect.client.PermissionController
import app.macrolog.data.HealthState
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.macrolog.MacroViewModel
import app.macrolog.data.AppSettings
import app.macrolog.data.DEFAULT_MODEL

internal val WEEKDAYS = listOf("M", "T", "W", "T", "F", "S", "S")
internal val WEEKDAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MacroViewModel, onBack: () -> Unit) {
    val p = LocalPalette.current
    val s by vm.settings.collectAsStateWithLifecycle()
    var loaded by rememberSaveable { mutableStateOf(false) }
    var key by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf("") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }
    var carbs by rememberSaveable { mutableStateOf("") }
    var fat by rememberSaveable { mutableStateOf("") }
    var tKcal by rememberSaveable { mutableStateOf("") }
    var tProtein by rememberSaveable { mutableStateOf("") }
    var tCarbs by rememberSaveable { mutableStateOf("") }
    var tFat by rememberSaveable { mutableStateOf("") }
    var editingTraining by rememberSaveable { mutableStateOf(false) }
    var schedule by rememberSaveable { mutableStateOf("0000000") }
    var detect by rememberSaveable { mutableStateOf(true) }
    var eatBack by rememberSaveable { mutableIntStateOf(0) }
    var rebalanceEnabled by rememberSaveable { mutableStateOf(false) }
    var rebalanceDays by rememberSaveable { mutableIntStateOf(3) }
    var unit by rememberSaveable { mutableStateOf("lb") }
    var showKey by rememberSaveable { mutableStateOf(false) }
    var reminders by remember { mutableStateOf(DEFAULT_REMINDERS) }
    var contextTagsText by rememberSaveable { mutableStateOf("") }
    var profile by remember { mutableStateOf<Profile?>(null) }
    var calculator by rememberSaveable { mutableStateOf(false) }
    var latestKg by remember { mutableStateOf<Double?>(null) }
    LaunchedEffect(Unit) {
        latestKg = runCatching { vm.health.weights(LocalDate.now().minusDays(60), LocalDate.now()).lastOrNull()?.second }.getOrNull()
    }
    var pendingReminder by remember { mutableStateOf<String?>(null) }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val t = pendingReminder
        if (ok && t != null) reminders = reminders.map { if (it.type == t) it.copy(on = true) else it }
        if (!ok) vm.message = "Allow notifications for Chalkbites to get reminders."
        pendingReminder = null
    }
    val ctx = LocalContext.current
    fun toggleReminder(r: Reminder, on: Boolean) {
        if (on && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingReminder = r.type
            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            reminders = reminders.map { if (it.type == r.type) it.copy(on = on) else it }
        }
    }
    val backupFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(vm::exportBackup) }
    val csvFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let(vm::exportCsv) }
    val restoreFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importBackup) }
    var illustrate by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var health by remember { mutableStateOf<HealthState?>(null) }
    var readsAllowed by remember { mutableStateOf(false) }
    suspend fun checkHealth() { health = vm.health.state(); readsAllowed = vm.health.canReadAll() }
    LaunchedEffect(Unit) { checkHealth() }
    val connect = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        scope.launch {
            checkHealth()
            if (granted.containsAll(vm.health.permissions)) vm.syncAllToHealth() else vm.refreshDayHealth()
        }
    }

    var lastLoadedVersion by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(s, vm.settingsVersion) {
        if (!loaded || lastLoadedVersion != vm.settingsVersion) {
            key = s.apiKey; model = s.model; illustrate = s.illustrate
            kcal = s.kcal.toString(); protein = s.protein.toString(); carbs = s.carbs.toString(); fat = s.fat.toString()
            tKcal = s.trainKcal.toString(); tProtein = s.trainProtein.toString(); tCarbs = s.trainCarbs.toString(); tFat = s.trainFat.toString()
            schedule = s.schedule; detect = s.detectTraining; eatBack = s.eatBack; unit = s.weightUnit
            rebalanceEnabled = s.rebalanceEnabled; rebalanceDays = s.rebalanceDays
            reminders = s.reminders; profile = s.profile
            contextTagsText = s.contextTags.joinToString(", ")
            loaded = true
            lastLoadedVersion = vm.settingsVersion
        }
    }

    Scaffold(containerColor = Color.Transparent) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState())
                .wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 1100.dp).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChalkUnderlineTitle("Me", fontSize = 30.sp)
            }

            val goalsCard: @Composable () -> Unit = {
            SoftCard {
                CardTitle("Daily goals")
                Text("Set different targets for gym days and rest days.", fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(bottom = 10.dp))
                Segmented(listOf(false, true), editingTraining, { if (it) "Training day" else "Rest day" }) { editingTraining = it }
                Spacer(Modifier.height(8.dp))
                if (editingTraining) {
                    GoalField("Calories (kcal)", tKcal) { tKcal = it }
                    GoalField("Protein (g)", tProtein, ProteinColor) { tProtein = it }
                    GoalField("Carbs (g)", tCarbs, CarbsColor) { tCarbs = it }
                    GoalField("Fat (g)", tFat, FatColor) { tFat = it }
                } else {
                    GoalField("Calories (kcal)", kcal) { kcal = it }
                    GoalField("Protein (g)", protein, ProteinColor) { protein = it }
                    GoalField("Carbs (g)", carbs, CarbsColor) { carbs = it }
                    GoalField("Fat (g)", fat, FatColor) { fat = it }
                }
                Spacer(Modifier.height(4.dp))
                GhostButton("Calculate my goals") { calculator = true }
            }
            }
            val remindersCard: @Composable () -> Unit = {
            SoftCard {
                CardTitle("Meal reminders")
                Text(
                    "A notification if you haven't logged that meal by this time (nothing is sent once it's logged), and a Sunday nudge to read your weekly check-in.",
                    fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(bottom = 6.dp),
                )
                reminders.forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(reminderLabel(r.type), color = p.ink, fontSize = 18.sp, modifier = Modifier.weight(1f))
                        Pill(onClick = {
                            val t = runCatching { LocalTime.parse(r.time) }.getOrDefault(LocalTime.NOON)
                            TimePickerDialog(ctx, { _, h, m ->
                                reminders = reminders.map { if (it.type == r.type) it.copy(time = "%02d:%02d".format(h, m)) else it }
                            }, t.hour, t.minute, false).show()
                        }) { Text(formatTime12h(r.time), color = p.ink, fontSize = 17.sp) }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = r.on, onCheckedChange = { toggleReminder(r, it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = p.ink, checkedThumbColor = p.card),
                        )
                    }
                }
            }
            }
            val trainingCard: @Composable () -> Unit = {
            SoftCard {
                CardTitle("Training days")
                Text("Your usual gym days. You can still switch any single day on the home screen.", fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(bottom = 10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WEEKDAYS.forEachIndexed { i, letter ->
                        val on = schedule.getOrNull(i) == '1'
                        Box(
                            Modifier.size(40.dp).clip(CircleShape)
                                .background(if (on) p.ink else Color.Transparent)
                                .border(1.5.dp, if (on) p.ink else p.line, CircleShape)
                                .clickable {
                                    schedule = schedule.padEnd(7, '0').toCharArray().also { it[i] = if (on) '0' else '1' }.concatToString()
                                }
                                .semantics { contentDescription = "${WEEKDAY_NAMES[i]}, ${if (on) "training" else "rest"}" },
                            contentAlignment = Alignment.Center,
                        ) { Text(letter, color = if (on) p.btnInk else p.ink, fontSize = 17.sp) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                SwitchRow(
                    "Count workouts as training days",
                    "A workout in Health Connect (from your gym tracker, watch or Fit) makes that day a training day.",
                    detect,
                ) { detect = it }
            }
            }
            val burnedCard: @Composable () -> Unit = {
            SoftCard {
                CardTitle("Calories burned")
                Text(
                    "Add active calories from Health Connect to the day's calorie goal. The extra goes to carbs.",
                    fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(bottom = 10.dp),
                )
                Segmented(listOf(0, 50, 100), eatBack, { when (it) { 0 -> "Off"; 50 -> "Half"; else -> "All" } }) { eatBack = it }
            }
            }
            val rebalanceCard: @Composable () -> Unit = {
            SoftCard {
                SwitchRow(
                    "Smart calorie rebalance",
                    "Smooth yesterday's overage over 2–3 days. Capped at -250 kcal/day, never below 1,200 kcal, and keeps protein protected.",
                    rebalanceEnabled,
                ) { rebalanceEnabled = it }
                if (rebalanceEnabled) {
                    Spacer(Modifier.height(10.dp))
                    Text("Smoothing window", fontSize = 13.sp, color = p.mute, modifier = Modifier.padding(bottom = 6.dp))
                    Segmented(listOf(2, 3), rebalanceDays, { "$it days" }) { rebalanceDays = it }
                }
            }
            }
            val healthCard: @Composable () -> Unit = {
            SoftCard {
                CardTitle("Health Connect")
                Text(
                    when (health) {
                        HealthState.Connected -> if (readsAllowed)
                            "Connected. Meals are added to Health Connect, and Chalkbites reads your calories burned, workouts and weight."
                        else "Connected for meals. Allow reading to use calories burned, workouts and weight."
                        HealthState.Disconnected -> "Send each meal's calories, protein, carbs and fat to Health Connect, and use your calories burned, workouts and weight here."
                        HealthState.NeedsInstall -> "Install or update the Health Connect app to link Chalkbites with it."
                        HealthState.Unavailable -> "Health Connect isn't available on this device."
                        null -> "Checking…"
                    },
                    fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (health) {
                        HealthState.Connected -> {
                            if (!readsAllowed) PrimaryButton("Allow reading") { connect.launch(vm.health.allPermissions) }
                            else PrimaryButton("Sync all meals") { vm.syncAllToHealth() }
                            GhostButton("Manage") { runCatching { ctx.startActivity(vm.health.settingsIntent()) } }
                        }
                        HealthState.Disconnected -> PrimaryButton("Connect") { connect.launch(vm.health.allPermissions) }
                        HealthState.NeedsInstall -> PrimaryButton("Get Health Connect") {
                            try { ctx.startActivity(vm.health.installIntent()) } catch (e: ActivityNotFoundException) { }
                        }
                        else -> {}
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Weight unit", color = p.ink, modifier = Modifier.padding(bottom = 6.dp))
                Segmented(listOf("lb", "kg"), unit, { it }) { unit = it }
            }
            }
            val drawingsCard: @Composable () -> Unit = {
            SoftCard {
                SwitchRow(
                    "Show photos as chalk drawings",
                    "Gemini AI redraws each meal photo as a colored-chalk drawing. Uses one extra API call per photo.",
                    illustrate,
                ) { illustrate = it }
            }
            }
            val backupCard: @Composable () -> Unit = {
            SoftCard {
                CardTitle("Backup")
                if (s.lastBackupDate.isNotBlank()) {
                    Text("Last backed up ${s.lastBackupDate}", fontSize = 14.sp, color = CarbsColor, modifier = Modifier.padding(bottom = 4.dp))
                }
                Text(
                    "Save every meal, favorite, drawing and setting to a file (Drive, Downloads, anywhere), and restore it on a new phone. Photos and your API key aren't included.",
                    fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(bottom = 10.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton("Back up") { backupFile.launch("chalkbites-backup-${LocalDate.now()}.json") }
                    GhostButton("Restore") { restoreFile.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
                }
                Spacer(Modifier.height(8.dp))
                GhostButton("Export meals as CSV") { csvFile.launch("chalkbites-meals-${LocalDate.now()}.csv") }
            }
            }
            val apiCard: @Composable () -> Unit = {
            SoftCard {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    CardTitle("Gemini AI")
                    Spacer(Modifier.weight(1f))
                    vm.geminiStatus?.let { status ->
                        Text(
                            status,
                            fontSize = 13.sp,
                            color = when (vm.geminiTestOk) {
                                true -> Color(0xFF8BC497)
                                false -> FatColor
                                null -> CarbsColor
                            },
                            maxLines = 2,
                        )
                    }
                }
                Text(
                    "Create a key at aistudio.google.com/apikey. Both new AQ. keys and restricted AIza keys are supported and sent via the x-goog-api-key header.",
                    fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                )
                OutlinedTextField(
                    value = key, onValueChange = { key = it.trim() }, label = { Text("Gemini API key") }, singleLine = true,
                    placeholder = { Text("AQ.… or AIza…") },
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (showKey) "Hide key" else "Show key")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Text("Model", fontSize = 13.sp, color = p.mute, modifier = Modifier.padding(bottom = 6.dp))
                Segmented(
                    app.macrolog.data.GEMINI_MODELS,
                    if (model in app.macrolog.data.GEMINI_MODELS) model else DEFAULT_MODEL,
                    { if (it.contains("3.8")) "3.8 Flash" else "3.5 Flash-Lite" },
                ) { model = it }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = model, onValueChange = { model = it.trim() }, label = { Text("Model ID") }, singleLine = true,
                    supportingText = { Text("Default: $DEFAULT_MODEL") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(if (vm.geminiTesting) "Testing..." else "Test & save") {
                        if (!vm.geminiTesting) vm.testGemini(key, model)
                    }
                    GhostButton("Save key") {
                        vm.saveSettings(s.copy(apiKey = key.trim(), model = model.trim().ifBlank { DEFAULT_MODEL }))
                        vm.geminiTestOk = true
                        vm.geminiStatus = "Saved"
                    }
                }
            }
            }
            var updateState by remember { mutableStateOf<app.macrolog.data.UpdateState>(app.macrolog.data.UpdateState.Idle) }
            val currentVer = remember { app.macrolog.data.AppUpdater.currentVersionName(ctx) }
            val updatesCard: @Composable () -> Unit = {
            SoftCard {
                CardTitle("App updates")
                Text("Version $currentVer · LimitlessWick/Chalkbites", fontSize = 13.sp, color = p.mute, modifier = Modifier.padding(bottom = 8.dp))
                when (val st = updateState) {
                    app.macrolog.data.UpdateState.Idle -> {
                        GhostButton("Check for updates") {
                            updateState = app.macrolog.data.UpdateState.Checking
                            scope.launch { updateState = app.macrolog.data.AppUpdater.checkForUpdate(ctx) }
                        }
                    }
                    app.macrolog.data.UpdateState.Checking -> {
                        Text("Checking GitHub Releases…", fontSize = 14.sp, color = CarbsColor)
                    }
                    is app.macrolog.data.UpdateState.UpToDate -> {
                        Text("You're up to date (v${st.currentVersion}).", fontSize = 14.sp, color = Color(0xFF8BC497), modifier = Modifier.padding(bottom = 6.dp))
                        GhostButton("Check again") {
                            updateState = app.macrolog.data.UpdateState.Checking
                            scope.launch { updateState = app.macrolog.data.AppUpdater.checkForUpdate(ctx) }
                        }
                    }
                    is app.macrolog.data.UpdateState.Available -> {
                        Text("Update available: v${st.release.version}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CarbsColor)
                        if (st.release.notes.isNotBlank()) {
                            Text(st.release.notes.take(240), fontSize = 13.sp, color = p.mute, modifier = Modifier.padding(vertical = 4.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        PrimaryButton("Download & install v${st.release.version}") {
                            updateState = app.macrolog.data.UpdateState.Downloading(st.release, 0)
                            scope.launch {
                                val res = app.macrolog.data.AppUpdater.downloadApk(ctx, st.release) { pct ->
                                    updateState = app.macrolog.data.UpdateState.Downloading(st.release, pct)
                                }
                                res.onSuccess { apk ->
                                    updateState = app.macrolog.data.UpdateState.Ready(apk, st.release)
                                    val msg = app.macrolog.data.AppUpdater.installApk(ctx, apk)
                                    if (msg != null) vm.message = msg
                                }.onFailure { err ->
                                    updateState = app.macrolog.data.UpdateState.Error(err.message ?: "Download failed.")
                                }
                            }
                        }
                    }
                    is app.macrolog.data.UpdateState.Downloading -> {
                        Text("Downloading v${st.release.version}… ${st.progress}%", fontSize = 14.sp, color = CarbsColor)
                    }
                    is app.macrolog.data.UpdateState.Ready -> {
                        PrimaryButton("Install v${st.release.version}") {
                            val msg = app.macrolog.data.AppUpdater.installApk(ctx, st.apk)
                            if (msg != null) vm.message = msg
                        }
                    }
                    is app.macrolog.data.UpdateState.Error -> {
                        Text(st.message, fontSize = 13.sp, color = FatColor, modifier = Modifier.padding(bottom = 6.dp))
                        GhostButton("Try again") {
                            updateState = app.macrolog.data.UpdateState.Checking
                            scope.launch { updateState = app.macrolog.data.AppUpdater.checkForUpdate(ctx) }
                        }
                    }
                }
            }
            }
            val chipsCard: @Composable () -> Unit = {
            SoftCard {
                CardTitle("Quick context chips")
                Text(
                    "Comma-separated tags shown when logging meals (e.g. Homemade, Olive oil, Air fried).",
                    fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(bottom = 8.dp),
                )
                OutlinedTextField(
                    value = contextTagsText,
                    onValueChange = { contextTagsText = it },
                    label = { Text("Chips") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                GhostButton("Reset to defaults") {
                    contextTagsText = app.macrolog.data.DEFAULT_CONTEXT_TAGS.joinToString(", ")
                }
            }
            }
            val themeCard: @Composable () -> Unit = {
            SoftCard {
                CardTitle("Chalked themes")
                Text("Switch boards anytime — updates the app, widget, and share card.", fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(bottom = 10.dp))
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CHALK_THEMES.forEach { t ->
                        val active = s.themeId == t.id
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .background(if (active) p.btn else p.soft)
                                .border(1.5.dp, if (active) p.btn else p.line, CircleShape)
                                .clickable { vm.saveSettings(s.copy(themeId = t.id), quiet = true) }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(t.board)
                                    .border(2.dp, t.yellow, CircleShape)
                            )
                            Text(t.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (active) p.btnInk else p.ink)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                SwitchRow(
                    "OLED Black",
                    "Pure black board background while keeping each theme's glow.",
                    s.oledBlack,
                ) { vm.saveSettings(s.copy(oledBlack = it), quiet = true) }
                Spacer(Modifier.height(10.dp))
                SwitchRow(
                    "Haptics & celebrations",
                    "Subtle taps on actions and confetti bursts when you hit protein.",
                    s.soundEffects,
                ) { vm.saveSettings(s.copy(soundEffects = it), quiet = true) }
                Spacer(Modifier.height(14.dp))
                CardTitle("Chalk figure")
                Text("Tap the figure on Today to flip Training / Rest day poses.", fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FIGURE_STYLES.forEach { (id, label) ->
                        val active = s.figureStyle == id
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                .background(if (active) p.chip else p.soft)
                                .border(1.5.dp, if (active) p.carbs else p.line, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                .clickable { vm.saveSettings(s.copy(figureStyle = id), quiet = true) }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ChalkFigure(style = id, training = true, size = 34.dp)
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (active) p.carbs else p.ink)
                        }
                    }
                }
            }
            }
            var selectedSection by rememberSaveable { mutableStateOf<String?>(null) }
            val activeGymDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                .filterIndexed { i, _ -> schedule.getOrNull(i) == '1' }
                .joinToString(", ")
                .ifBlank { "None" }
            val activeReminders = reminders.filter { it.on }.joinToString(", ") { reminderLabel(it.type) }.ifBlank { "Off" }
            val currentTheme = themeById(s.themeId)
            val menuItems = listOf(
                Triple("theme", "Theme & Figure", "${currentTheme.name}${if (s.oledBlack) " · OLED" else ""} · ${FIGURE_STYLES.firstOrNull { it.first == s.figureStyle }?.second ?: "Lifter"}"),
                Triple("gemini", "Gemini AI", if (key.isBlank()) "Tap to add API key" else "$model · ${vm.geminiStatus ?: "Ready"}"),
                Triple("goals", "Goals", "Rest ${kcal} · Training ${tKcal} kcal"),
                Triple("gym", "Gym days", "$activeGymDays${if (detect) " · workouts count too" else ""}"),
                Triple("reminders", "Reminders", activeReminders),
                Triple("health", "Health Connect", if (health == HealthState.Connected) "Connected" else "Not connected"),
                Triple("more", "Backup & more", "${if (s.lastBackupDate.isNotBlank()) "Backup ${s.lastBackupDate}" else "No backup yet"} · chips · v$currentVer"),
            )
            val menuList: @Composable () -> Unit = {
                SoftCard(padding = 6.dp) {
                    Column {
                        menuItems.forEachIndexed { idx, (id, title, sub) ->
                            val isSel = isWide() && (selectedSection ?: "theme") == id
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable { selectedSection = id }
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (isSel) p.carbs else p.ink)
                                    Text(sub, fontSize = 13.sp, color = p.mute, maxLines = 1)
                                }
                                Text("›", fontSize = 22.sp, color = p.mute)
                            }
                            if (idx < menuItems.lastIndex) {
                                androidx.compose.material3.HorizontalDivider(color = p.line.copy(alpha = 0.4f))
                            }
                        }
                    }
                }
            }
            val detailContent: @Composable (String) -> Unit = { section ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (section) {
                        "theme" -> { themeCard(); drawingsCard() }
                        "gemini" -> apiCard()
                        "goals" -> { goalsCard(); rebalanceCard() }
                        "gym" -> { trainingCard(); burnedCard() }
                        "reminders" -> remindersCard()
                        "health" -> healthCard()
                        else -> { chipsCard(); backupCard(); updatesCard() }
                    }
                }
            }

            if (isWide()) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(0.42f)) { menuList() }
                    Column(Modifier.weight(0.58f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        detailContent(selectedSection ?: "theme")
                    }
                }
            } else if (selectedSection == null) {
                menuList()
            } else {
                Text(
                    "‹ Back to Me",
                    fontSize = 15.sp,
                    color = p.mute,
                    modifier = Modifier.clickable { selectedSection = null }.padding(vertical = 4.dp),
                )
                detailContent(selectedSection!!)
            }

            if (calculator) {
                GoalCalculatorDialog(
                    start = profile ?: Profile(),
                    imperial = unit == "lb",
                    latestWeightKg = latestKg,
                    onDismiss = { calculator = false },
                ) { pr, r ->
                    profile = pr
                    kcal = r.rest.kcal.toString(); protein = r.rest.protein.toString(); carbs = r.rest.carbs.toString(); fat = r.rest.fat.toString()
                    tKcal = r.training.kcal.toString(); tProtein = r.training.protein.toString(); tCarbs = r.training.carbs.toString(); tFat = r.training.fat.toString()
                    calculator = false
                    vm.message = "Goals filled in. Tap Save to keep them."
                }
            }

            if (isWide() || selectedSection != null) {
            Row {
                Spacer(Modifier.weight(1f))
                PrimaryButton("Save") {
                    val d = AppSettings()
                    fun num(t: String, fallback: Int) = t.toIntOrNull() ?: fallback
                    val parsedTags = contextTagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                        .ifEmpty { app.macrolog.data.DEFAULT_CONTEXT_TAGS }
                    vm.saveSettings(
                        s.copy(
                            apiKey = key, model = model.ifBlank { DEFAULT_MODEL },
                            kcal = kcal.toIntOrNull()?.takeIf { it > 0 } ?: d.kcal,
                            protein = num(protein, d.protein), carbs = num(carbs, d.carbs), fat = num(fat, d.fat),
                            trainKcal = tKcal.toIntOrNull()?.takeIf { it > 0 } ?: d.trainKcal,
                            trainProtein = num(tProtein, d.trainProtein), trainCarbs = num(tCarbs, d.trainCarbs), trainFat = num(tFat, d.trainFat),
                            schedule = schedule, detectTraining = detect, eatBack = eatBack, weightUnit = unit,
                            rebalanceEnabled = rebalanceEnabled, rebalanceDays = rebalanceDays,
                            illustrate = illustrate, reminders = reminders, profile = profile ?: s.profile,
                            contextTags = parsedTags,
                        )
                    )
                    selectedSection = null
                }
            }
            }
        }
    }
}

@Composable
internal fun CardTitle(text: String) =
    Text(text, fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = LocalPalette.current.ink)

@Composable
internal fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = p.ink, fontSize = 17.sp)
            Text(detail, fontSize = 14.sp, color = p.mute)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = p.ink, checkedThumbColor = p.card),
        )
    }
}

@Composable
internal fun GoalField(label: String, value: String, color: androidx.compose.ui.graphics.Color? = null, onChange: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        if (color != null) { Dot(color); Spacer(Modifier.width(8.dp)) }
        Text(label, fontWeight = FontWeight.SemiBold, color = LocalPalette.current.ink, modifier = Modifier.weight(1f))
        OutlinedTextField(
            value = value, onValueChange = { t -> onChange(t.filter(Char::isDigit).take(5)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(110.dp),
        )
    }
}
