package app.macrolog.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import app.macrolog.MacroViewModel
import app.macrolog.R
import app.macrolog.data.HealthState
import app.macrolog.data.Profile
import app.macrolog.data.reminderLabel
import kotlinx.coroutines.launch
import java.time.LocalTime

private const val STEPS = 6

/** First-run setup: key, goals, gym days, Health Connect, reminders. Every step but the last can be skipped. */
@Composable
fun OnboardingScreen(vm: MacroViewModel, onDone: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf(vm.loadedSettings.value ?: vm.settings.value) }
    var key by rememberSaveable { mutableStateOf(vm.settings.value.apiKey) }
    var calculator by rememberSaveable { mutableStateOf(false) }
    var calculated by remember { mutableStateOf(false) }
    var health by remember { mutableStateOf<HealthState?>(null) }
    var pendingReminder by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(step) { if (step == 4) health = vm.health.state() }
    val connect = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        scope.launch {
            health = vm.health.state()
            if (granted.containsAll(vm.health.permissions)) vm.syncAllToHealth()
        }
    }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val t = pendingReminder
        if (ok && t != null) draft = draft.copy(reminders = draft.reminders.map { if (it.type == t) it.copy(on = true) else it })
        pendingReminder = null
    }

    fun finish() {
        vm.finishOnboarding(draft.copy(apiKey = key.trim()))
        onDone()
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding()
            .wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 560.dp).fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // progress dots
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.semantics { contentDescription = "Step ${step + 1} of $STEPS" }) {
            repeat(STEPS) { i ->
                Box(Modifier.size(if (i == step) 22.dp else 8.dp, 8.dp).clip(CircleShape).background(if (i <= step) p.ink else p.soft))
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (step) {
                0 -> {
                    Spacer(Modifier.height(24.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(170.dp).clip(CircleShape).background(p.card).border(1.5.dp, p.line, CircleShape), contentAlignment = Alignment.Center) {
                            Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(210.dp).chalkGrain())
                        }
                    }
                    Title("Chalkbites")
                    Body("Snap a meal and Gemini AI counts the macros, then draws it in chalk. Let's set up a few things. Each one takes a few seconds, and you can change all of it later in Me.")
                }
                1 -> {
                    Title("Your Gemini API key")
                    Body("Chalkbites uses your own Google Gemini API key to scan food photos, read nutrition labels, and draw meals. Create one at aistudio.google.com/apikey, then paste it here. It stays on this phone and is only sent to Google's Gemini API.")
                    OutlinedTextField(
                        value = key, onValueChange = { key = it.trim() }, label = { Text("Gemini API key") }, singleLine = true,
                        placeholder = { Text("AQ.… or AIza…") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GhostButton(if (vm.geminiTesting) "Testing..." else "Test & save") {
                            if (!vm.geminiTesting) vm.testGemini(key, draft.model)
                        }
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
                    Muted("No key yet? You can skip this and type in macros yourself until you add one.")
                }
                2 -> {
                    Title("Your goals")
                    Body("The calculator works out calories and macros from your body, activity and aim, with a bit more on gym days.")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Units", color = p.ink, modifier = Modifier.width(70.dp))
                        Segmented(listOf("lb", "kg"), draft.weightUnit, { it }) { draft = draft.copy(weightUnit = it) }
                    }
                    PrimaryButton(if (calculated) "Recalculate" else "Calculate my goals") { calculator = true }
                    SoftCard {
                        Text(if (calculated) "Your goals" else "Or set them yourself", color = p.ink, fontSize = 18.sp)
                        Spacer(Modifier.height(4.dp))
                        GoalField("Calories (kcal)", draft.kcal.toString()) { v -> draft = draft.copy(kcal = v.toIntOrNull() ?: 0) }
                        GoalField("Protein (g)", draft.protein.toString(), ProteinColor) { v -> draft = draft.copy(protein = v.toIntOrNull() ?: 0) }
                        GoalField("Carbs (g)", draft.carbs.toString(), CarbsColor) { v -> draft = draft.copy(carbs = v.toIntOrNull() ?: 0) }
                        GoalField("Fat (g)", draft.fat.toString(), FatColor) { v -> draft = draft.copy(fat = v.toIntOrNull() ?: 0) }
                        Muted("Those are rest-day goals. Training days: ${"%,d".format(draft.trainKcal)} kcal · ${draft.trainProtein}P · ${draft.trainCarbs}C · ${draft.trainFat}F (change in Settings).")
                    }
                }
                3 -> {
                    Title("Gym days")
                    Body("Pick the days you usually train. Those days use your training goals.")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WEEKDAYS.forEachIndexed { i, letter ->
                            val on = draft.schedule.getOrNull(i) == '1'
                            Box(
                                Modifier.size(42.dp).clip(CircleShape)
                                    .background(if (on) p.ink else Color.Transparent)
                                    .border(1.5.dp, if (on) p.ink else p.line, CircleShape)
                                    .clickable {
                                        draft = draft.copy(schedule = draft.schedule.padEnd(7, '0').toCharArray().also { it[i] = if (on) '0' else '1' }.concatToString())
                                    }
                                    .semantics { contentDescription = "${WEEKDAY_NAMES[i]}, ${if (on) "training" else "rest"}" },
                                contentAlignment = Alignment.Center,
                            ) { Text(letter, color = if (on) p.btnInk else p.ink, fontSize = 17.sp) }
                        }
                    }
                    SwitchRow(
                        "Count workouts as training days",
                        "If your gym tracker or watch saves workouts to Health Connect, those days count too.",
                        draft.detectTraining,
                    ) { draft = draft.copy(detectTraining = it) }
                }
                4 -> {
                    Title("Health Connect")
                    Body("Send your meals to Health Connect so Google Fit, Samsung Health and others see them, and use your calories burned, workouts and weight here.")
                    when (health) {
                        HealthState.Connected -> Muted("Connected.")
                        HealthState.Disconnected -> PrimaryButton("Connect Health Connect") { connect.launch(vm.health.allPermissions) }
                        HealthState.NeedsInstall -> PrimaryButton("Get Health Connect") { runCatching { ctx.startActivity(vm.health.installIntent()) } }
                        HealthState.Unavailable -> Muted("Health Connect isn't available on this phone. You can skip this.")
                        null -> Muted("Checking…")
                    }
                }
                else -> {
                    Title("Reminders")
                    Body("Get a nudge if you haven't logged a meal by a certain time. Nothing is sent once it's logged.")
                    draft.reminders.forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(reminderLabel(r.type), color = p.ink, fontSize = 18.sp, modifier = Modifier.weight(1f))
                            Pill(onClick = {
                                val t = runCatching { LocalTime.parse(r.time) }.getOrDefault(LocalTime.NOON)
                                TimePickerDialog(ctx, { _, h, m ->
                                    draft = draft.copy(reminders = draft.reminders.map { if (it.type == r.type) it.copy(time = "%02d:%02d".format(h, m)) else it })
                                }, t.hour, t.minute, false).show()
                            }) { Text(formatTime12h(r.time), color = p.ink, fontSize = 17.sp) }
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = r.on,
                                onCheckedChange = { on ->
                                    if (on && Build.VERSION.SDK_INT >= 33 &&
                                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        pendingReminder = r.type
                                        notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        draft = draft.copy(reminders = draft.reminders.map { if (it.type == r.type) it.copy(on = on) else it })
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = p.ink, checkedThumbColor = p.card),
                            )
                        }
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step > 0) GhostButton("Back") { step-- }
            Spacer(Modifier.weight(1f))
            if (step in 1..4) Text(
                "Skip", color = p.mute, fontSize = 17.sp,
                modifier = Modifier.clickable { step++ }.padding(horizontal = 10.dp, vertical = 10.dp),
            )
            when (step) {
                0 -> PrimaryButton("Get started") { step++ }
                STEPS - 1 -> PrimaryButton("Start logging") { finish() }
                else -> PrimaryButton("Next") { step++ }
            }
        }
    }

    if (calculator) {
        GoalCalculatorDialog(
            start = draft.profile ?: Profile(),
            imperial = draft.weightUnit == "lb",
            latestWeightKg = null,
            onDismiss = { calculator = false },
        ) { pr, r ->
            draft = draft.copy(
                profile = pr,
                kcal = r.rest.kcal, protein = r.rest.protein, carbs = r.rest.carbs, fat = r.rest.fat,
                trainKcal = r.training.kcal, trainProtein = r.training.protein, trainCarbs = r.training.carbs, trainFat = r.training.fat,
            )
            calculated = true
            calculator = false
        }
    }
}

@Composable
private fun Title(text: String) =
    Text(text, fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 34.sp, color = LocalPalette.current.ink)

@Composable
private fun Body(text: String) = Text(text, fontSize = 18.sp, color = LocalPalette.current.ink)

@Composable
private fun Muted(text: String) = Text(text, fontSize = 15.sp, color = LocalPalette.current.mute)
