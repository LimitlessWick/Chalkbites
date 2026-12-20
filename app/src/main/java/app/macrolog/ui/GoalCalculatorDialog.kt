package app.macrolog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.macrolog.data.ACTIVITY_LEVELS
import app.macrolog.data.GOAL_OPTIONS
import app.macrolog.data.GoalResult
import app.macrolog.data.Profile
import app.macrolog.data.calculateGoals
import kotlin.math.roundToInt

/**
 * Works out goals from body stats, activity and aim, then hands back the profile and the result.
 * Nothing is saved until the person taps "Use these goals" (and then Save in Settings).
 */
@Composable
fun GoalCalculatorDialog(
    start: Profile,
    imperial: Boolean,
    latestWeightKg: Double?,
    onDismiss: () -> Unit,
    onUse: (Profile, GoalResult) -> Unit,
) {
    val p = LocalPalette.current
    var sex by rememberSaveable { mutableStateOf(start.sex) }
    var age by rememberSaveable { mutableStateOf(start.age.toString()) }
    val startKg = latestWeightKg ?: start.weightKg
    var weight by rememberSaveable { mutableStateOf(fmt1(if (imperial) startKg * 2.20462 else startKg)) }
    var feet by rememberSaveable { mutableStateOf((start.heightCm / 30.48).toInt().toString()) }
    var inches by rememberSaveable { mutableStateOf(((start.heightCm / 2.54) % 12).roundToInt().toString()) }
    var cm by rememberSaveable { mutableStateOf(start.heightCm.roundToInt().toString()) }
    var activity by rememberSaveable { mutableIntStateOf(start.activity) }
    var goal by rememberSaveable { mutableIntStateOf(start.goal) }
    var proteinPerLb by rememberSaveable { mutableDoubleStateOf(start.proteinPerLb) }

    val weightKg = weight.toDoubleOrNull()?.let { if (imperial) it / 2.20462 else it }
    val heightCm = if (imperial) {
        val f = feet.toIntOrNull(); val i = inches.toIntOrNull() ?: 0
        f?.let { (it * 12 + i) * 2.54 }
    } else cm.toDoubleOrNull()
    val ageN = age.toIntOrNull()
    val valid = weightKg != null && weightKg in 30.0..350.0 && heightCm != null && heightCm in 120.0..230.0 && ageN != null && ageN in 14..100
    val profile = if (valid) Profile(sex, ageN!!, heightCm!!, weightKg!!, activity, goal, proteinPerLb) else null
    val result = profile?.let(::calculateGoals)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        SoftCard(modifier = Modifier.padding(16.dp).widthIn(max = 560.dp), padding = 18.dp) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Goal calculator", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = p.ink)
                Text("A starting point from your body and activity. Adjust after a couple of weeks of real results.", fontSize = 14.sp, color = p.mute)

                Segmented(listOf("male", "female"), sex, { if (it == "male") "Male" else "Female" }) { sex = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Age", age, Modifier.weight(1f)) { age = it }
                    NumField(if (imperial) "Weight (lb)" else "Weight (kg)", weight, Modifier.weight(1.4f), decimal = true) { weight = it }
                }
                if (imperial) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField("Height (ft)", feet, Modifier.weight(1f)) { feet = it }
                        NumField("(in)", inches, Modifier.weight(1f)) { inches = it }
                    }
                } else {
                    NumField("Height (cm)", cm, Modifier.fillMaxWidth()) { cm = it }
                }
                if (latestWeightKg != null) Text("Weight filled in from Health Connect.", fontSize = 13.sp, color = p.mute)

                Label("How active are you?")
                ACTIVITY_LEVELS.forEachIndexed { i, a -> Choice(a.label, a.detail, i == activity) { activity = i } }

                Label("What's your aim?")
                GOAL_OPTIONS.forEachIndexed { i, g -> Choice(g.label, null, i == goal) { goal = i } }

                Label("Protein: ${"%.2f".format(proteinPerLb).trimEnd('0').trimEnd('.')} g per lb of body weight")
                Slider(
                    value = proteinPerLb.toFloat(), onValueChange = { proteinPerLb = (it * 20).roundToInt() / 20.0 },
                    valueRange = 0.6f..1.2f, steps = 11,
                    colors = SliderDefaults.colors(thumbColor = p.ink, activeTrackColor = ProteinColor, inactiveTrackColor = p.soft),
                )
                Text("0.7–1.0 suits most people who lift.", fontSize = 13.sp, color = p.mute)

                if (result != null) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.soft).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Maintenance: about ${"%,d".format(result.maintenance)} kcal a day", color = p.ink)
                        ResultRow("Rest day", result.rest)
                        ResultRow("Training day", result.training)
                        if (result.clamped) Text("Calories are kept at 1,200 or more. For a bigger deficit, talk to a doctor or dietitian.", fontSize = 13.sp, color = FatColor)
                    }
                } else {
                    Text("Fill in age, weight and height to see your goals.", fontSize = 14.sp, color = p.mute)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    GhostButton("Cancel", onClick = onDismiss)
                    Spacer(Modifier.weight(1f))
                    PrimaryButton("Use these goals", enabled = result != null) { onUse(profile!!, result!!) }
                }
            }
        }
    }
}

@Composable
private fun ResultRow(label: String, g: app.macrolog.data.Goals) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = p.mute, modifier = Modifier.width(104.dp), fontSize = 15.sp)
        Text("${"%,d".format(g.kcal)} kcal · ${g.protein}P · ${g.carbs}C · ${g.fat}F", color = p.ink, fontSize = 16.sp)
    }
}

@Composable
private fun Label(text: String) = Text(text, color = LocalPalette.current.ink, fontSize = 18.sp, modifier = Modifier.padding(top = 6.dp))

@Composable
private fun Choice(title: String, detail: String?, on: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (on) p.ink else p.card)
            .border(1.5.dp, if (on) p.ink else p.line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(title, color = if (on) p.btnInk else p.ink, fontSize = 17.sp)
        if (detail != null) Text(detail, color = if (on) p.btnInk.copy(alpha = .75f) else p.mute, fontSize = 13.sp)
    }
}

@Composable
private fun NumField(label: String, value: String, modifier: Modifier, decimal: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { t -> onChange(t.filter { it.isDigit() || (decimal && it == '.') }.take(5)) },
        label = { Text(label) }, singleLine = true, modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
    )
}

private fun fmt1(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else "%.1f".format(d)
