package app.macrolog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.macrolog.CheckInState
import app.macrolog.MacroViewModel
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import app.macrolog.data.planFor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

private val SHORT_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEEE")

@Composable
fun TrendsScreen(vm: MacroViewModel, onBack: () -> Unit, onOpenDay: (LocalDate) -> Unit) {
    val p = LocalPalette.current
    val range by vm.trendDays.collectAsStateWithLifecycle()
    val totals by vm.trendTotals.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val from = today.minusDays(range - 1L)
    var workoutDays by remember { mutableStateOf<Set<LocalDate>>(emptySet()) }
    var weights by remember { mutableStateOf<List<Pair<LocalDate, Double>>>(emptyList()) }

    LaunchedEffect(range) {
        workoutDays = runCatching { vm.health.exerciseDays(from, today) }.getOrDefault(emptySet())
        weights = runCatching { vm.health.weights(today.minusDays(maxOf(range, 30) - 1L), today) }.getOrDefault(emptyList())
    }

    val days = (0 until range).map { from.plusDays(it.toLong()) }
    val byDate = totals.associateBy { LocalDate.parse(it.date) }
    val goals = days.associateWith { d -> planFor(s, d, d in workoutDays, null) }
    val logged = days.filter { (byDate[it]?.meals ?: 0) > 0 }
    fun avg(f: (LocalDate) -> Double) = if (logged.isEmpty()) 0.0 else logged.sumOf(f) / logged.size
    val avgKcal = avg { byDate[it]!!.kcal.toDouble() }
    val onTarget = logged.count { d -> val g = goals[d]!!.goals.kcal; abs(byDate[d]!!.kcal - g) <= g * 0.1 }
    val trainingCount = days.count { goals[it]!!.training }

    Scaffold(containerColor = Color.Transparent) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState())
                .wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 1100.dp).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChalkUnderlineTitle(if (range == 7) "This week" else "This month", Modifier.weight(1f), fontSize = 28.sp)
                Pill(onClick = {
                    shareWeeklySummary(
                        context = ctx,
                        title = if (range == 7) "This Week" else "This Month",
                        avgKcal = avgKcal.roundToInt(),
                        onTarget = "$onTarget/${logged.size}",
                        streakDays = streak,
                        avgProtein = avg { byDate[it]!!.protein.toDouble() }.roundToInt(),
                        avgCarbs = avg { byDate[it]!!.carbs.toDouble() }.roundToInt(),
                        avgFat = avg { byDate[it]!!.fat.toDouble() }.roundToInt(),
                        trainingDays = trainingCount,
                        totalDays = range,
                        themeId = s.themeId,
                        oledBlack = s.oledBlack,
                    )
                }) { Text("Share", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.ink) }
                Segmented(listOf(7, 30), range, { if (it == 7) "Week" else "Month" }) { vm.trendDays.value = it }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Avg calories", if (logged.isEmpty()) "–" else "${avgKcal.roundToInt()}", "per logged day", Modifier.weight(1f))
                StatTile("On target", "$onTarget/${logged.size}", "within 10%", Modifier.weight(1f))
                StatTile("Streak", "$streak", if (streak == 1) "day" else "days", Modifier.weight(1f))
            }

            CheckInCard(vm)

            val todayPlan by vm.plan.collectAsStateWithLifecycle()
            SoftCard {
                val why = when (todayPlan.source) {
                    app.macrolog.data.TrainingSource.Manual -> if (todayPlan.training) "Training goals · set by you" else "Rest goals · set by you"
                    app.macrolog.data.TrainingSource.Workout -> "Training goals · workout found in Health Connect"
                    app.macrolog.data.TrainingSource.Schedule -> if (todayPlan.training) "Training goals · from your schedule" else "Rest-day goals"
                }
                Text("Today's targets", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = p.ink)
                Text(why, fontSize = 14.sp, color = p.mute)
                todayPlan.burned?.let { burned ->
                    Text(
                        "Active calories burned: ${burned.roundToInt()} kcal" +
                            if (todayPlan.bonusKcal > 0) " · +${todayPlan.bonusKcal} added to goal" else "",
                        fontSize = 14.sp,
                        color = CarbsColor,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            val totalMeals by vm.totalMealCount.collectAsStateWithLifecycle()
            val proteinHitDays = logged.count { d -> (byDate[d]?.protein ?: 0) >= (goals[d]?.goals?.protein ?: Int.MAX_VALUE) }
            var selectedDay by remember(range) { mutableStateOf(logged.lastOrNull() ?: today) }

            val calories: @Composable () -> Unit = {
            SoftCard {
                Text("Calories", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = p.ink)
                Text("Tap any bar to inspect that day's macros.", fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(bottom = 8.dp))
                val sd = selectedDay.takeIf { it in days } ?: today
                val st = byDate[sd]
                val sg = goals[sd]
                if (sg != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(p.soft)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${dayName(sd)} · ${if (sg.training) "Training" else "Rest"}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (sg.training) p.carbs else p.protein,
                            )
                            Text(
                                "${st?.kcal ?: 0} / ${sg.goals.kcal} kcal · ${st?.protein ?: 0}P ${st?.carbs ?: 0}C ${st?.fat ?: 0}F",
                                fontSize = 13.sp,
                                color = p.ink,
                            )
                        }
                        Pill(onClick = { onOpenDay(sd) }) {
                            Text("Open", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.ink)
                        }
                    }
                }
                CalorieChart(
                    days = days,
                    values = days.map { byDate[it]?.kcal ?: 0 },
                    goals = days.map { goals[it]!!.goals.kcal },
                    training = days.map { goals[it]!!.training },
                    onTap = { selectedDay = it },
                )
                Text(
                    "Training days: $trainingCount of $range" + if (workoutDays.isNotEmpty()) " · ${workoutDays.count { it >= from }} with a workout" else "",
                    fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(top = 8.dp),
                )
            }
            }
            val milestones: @Composable () -> Unit = {
            SoftCard {
                Text("Milestone stamps", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = p.ink)
                Text("Earned automatically as you log.", fontSize = 13.sp, color = p.mute, modifier = Modifier.padding(bottom = 10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Streak", "${streak}d", if (streak >= 7) "Stamp earned!" else "Goal: 7d", Modifier.weight(1f))
                    StatTile("Protein", "$proteinHitDays", if (proteinHitDays >= 5) "Stamp earned!" else "Days hit", Modifier.weight(1f))
                    StatTile("Meals", "$totalMeals", if (totalMeals >= 30) "Stamp earned!" else "Goal: 30", Modifier.weight(1f))
                }
            }
            }
            val macros: @Composable () -> Unit = {
            SoftCard {
                Text("Average macros", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = p.ink)
                Text(
                    if (logged.isEmpty()) "Log a few meals to see averages." else "Per logged day, against your average goal.",
                    fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(bottom = 10.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MacroBar("Protein", avg { byDate[it]!!.protein.toDouble() }, avg { goals[it]!!.goals.protein.toDouble() }.roundToInt().coerceAtLeast(1), p.protein)
                    MacroBar("Carbs", avg { byDate[it]!!.carbs.toDouble() }, avg { goals[it]!!.goals.carbs.toDouble() }.roundToInt().coerceAtLeast(1), p.carbs)
                    MacroBar("Fat", avg { byDate[it]!!.fat.toDouble() }, avg { goals[it]!!.goals.fat.toDouble() }.roundToInt().coerceAtLeast(1), p.fat)
                }
            }
            }
            val micros: @Composable () -> Unit = {
            SoftCard {
                Text("Micronutrients", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = p.ink)
                Text(
                    if (logged.isEmpty()) "Log a few meals to see daily micro averages." else "Average per logged day over this period.",
                    fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(bottom = 10.dp),
                )
                val avgFiber = avg { byDate[it]!!.fiber.toDouble() }.roundToInt()
                val avgSugar = avg { byDate[it]!!.sugar.toDouble() }.roundToInt()
                val avgSodium = avg { byDate[it]!!.sodium.toDouble() }.roundToInt()
                val avgSat = avg { byDate[it]!!.satFat.toDouble() }.roundToInt()
                val avgPot = avg { byDate[it]!!.potassium.toDouble() }.roundToInt()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        StatTile("Fiber", "${avgFiber}g", "Ref ~30g", Modifier.weight(1f))
                        StatTile("Sugar", "${avgSugar}g", "Ref <36g", Modifier.weight(1f))
                        StatTile("Sat fat", "${avgSat}g", "Ref <20g", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        StatTile("Sodium", "%,d mg".format(avgSodium), "Ref <2,300mg", Modifier.weight(1f))
                        StatTile("Potassium", "%,d mg".format(avgPot), "Ref ~3,500mg", Modifier.weight(1f))
                    }
                }
            }
            }
            milestones()
            val weight: @Composable () -> Unit = {
            if (weights.size >= 1) {
                val lb = s.weightUnit == "lb"
                fun show(kg: Double) = if (lb) kg * 2.20462 else kg
                val unit = if (lb) "lb" else "kg"
                val latest = show(weights.last().second)
                val change = latest - show(weights.first().second)
                SoftCard {
                    Text("Weight", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = p.ink)
                    Text(
                        "Latest ${"%.1f".format(latest)} $unit" +
                            if (weights.size > 1) " · ${if (change >= 0) "+" else "−"}${"%.1f".format(abs(change))} $unit since ${weights.first().first.format(DateTimeFormatter.ofPattern("MMM d"))}" else "",
                        fontSize = 15.sp, color = p.mute, modifier = Modifier.padding(bottom = 10.dp),
                    )
                    if (weights.size > 1) WeightChart(weights.map { it.first to show(it.second) })
                    Text("From Health Connect", fontSize = 13.sp, color = p.mute, modifier = Modifier.padding(top = 6.dp))
                }
            }
            }
            if (isWide()) {
                // Unfolded: the calorie chart beside the macros and weight.
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1.2f)) { calories() }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { macros(); micros(); weight() }
                }
            } else {
                calories(); macros(); micros(); weight()
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CheckInCard(vm: MacroViewModel) {
    val p = LocalPalette.current
    val st = vm.checkin
    SoftCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, null, tint = CarbsColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Weekly check-in", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = p.ink, modifier = Modifier.weight(1f))
            if (st is CheckInState.Ready && st.checkIn.date.isNotBlank()) {
                val d = runCatching { LocalDate.parse(st.checkIn.date) }.getOrNull()
                if (d != null) Text(dayName(d), fontSize = 14.sp, color = p.mute)
            }
        }
        Spacer(Modifier.height(8.dp))
        when (st) {
            CheckInState.Idle -> Text(
                "Gemini AI looks over your last week: what went well, what to focus on, and whether your goals need a tweak.",
                fontSize = 15.sp, color = p.mute,
            )
            CheckInState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), color = p.ink, strokeWidth = 2.5.dp)
                Spacer(Modifier.width(12.dp)); Text("Looking over your week…", color = p.mute)
            }
            is CheckInState.Error -> Text(st.message, color = FatColor)
            is CheckInState.Ready -> {
                val c = st.checkIn
                Text(c.headline, fontSize = 19.sp, color = p.ink)
                if (c.wins.isNotEmpty()) {
                    Text("Went well", fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
                    c.wins.forEach { CheckLine("✓", ProteinColor, it) }
                }
                if (c.focus.isNotEmpty()) {
                    Text("Next week", fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
                    c.focus.forEach { CheckLine("→", CarbsColor, it) }
                }
                val rest = c.rest
                val training = c.training
                if (c.adjust && rest != null && rest.kcal > 0) {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(10.dp)).background(p.soft).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Suggested goals", color = p.ink, fontSize = 17.sp)
                        if (c.reason.isNotBlank()) Text(c.reason, fontSize = 14.sp, color = p.mute)
                        Text("Rest day: ${"%,d".format(rest.kcal)} kcal · ${rest.protein}P · ${rest.carbs}C · ${rest.fat}F", color = p.ink, fontSize = 15.sp)
                        if (training != null && training.kcal > 0) {
                            Text("Training day: ${"%,d".format(training.kcal)} kcal · ${training.protein}P · ${training.carbs}C · ${training.fat}F", color = p.ink, fontSize = 15.sp)
                        }
                        Text("Changes are kept within 10% of your current goals and never under 1,200 kcal.", fontSize = 13.sp, color = p.mute)
                        if (st.applied) Text("Saved as your goals.", color = ProteinColor)
                        else PrimaryButton("Use these goals") { vm.applyCheckInGoals() }
                    }
                }
            }
        }
        if (st !is CheckInState.Loading) {
            Spacer(Modifier.height(12.dp))
            GhostButton(if (st is CheckInState.Ready) "Check in again" else "Get my check-in") { vm.runCheckIn() }
        }
    }
}

@Composable
private fun CheckLine(mark: String, color: Color, text: String) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text(mark, color = color, fontSize = 16.sp, modifier = Modifier.width(22.dp))
        Text(text, color = LocalPalette.current.ink, fontSize = 16.sp)
    }
}

@Composable
private fun StatTile(label: String, value: String, sub: String, modifier: Modifier) {
    val p = LocalPalette.current
    Column(modifier.clip(RoundedCornerShape(10.dp)).background(p.soft).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(label, fontSize = 14.sp, color = p.mute)
        Text(value, fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = p.ink)
        Text(sub, fontSize = 12.sp, color = p.mute)
    }
}

/** Chalk bars of calories per day with a yellow goal mark on each. Bars well over goal turn red-pink. */
@Composable
private fun CalorieChart(days: List<LocalDate>, values: List<Int>, goals: List<Int>, training: List<Boolean>, onTap: (LocalDate) -> Unit) {
    val p = LocalPalette.current
    val n = days.size
    val top = (values + goals).maxOrNull()?.coerceAtLeast(1)?.times(1.12f) ?: 1f
    val described = days.indices.joinToString("; ") { "${dayName(days[it])}: ${values[it]} of ${goals[it]} kcal" }
    Canvas(
        Modifier.fillMaxWidth().height(180.dp).chalkGrain()
            .pointerInput(n) {
                detectTapGestures { o -> onTap(days[(o.x / (size.width / n.toFloat())).toInt().coerceIn(0, n - 1)]) }
            }
            .semantics { contentDescription = described },
    ) {
        val slot = size.width / n
        val barW = slot * if (n <= 7) 0.56f else 0.66f
        // baseline
        drawLine(p.line, Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx())
        for (i in 0 until n) {
            val x = i * slot + (slot - barW) / 2
            val h = values[i] / top * size.height
            val g = goals[i]
            val over = g > 0 && values[i] > g * 1.1f
            if (values[i] > 0) {
                drawRoundRect(
                    color = if (over) FatColor else p.ink.copy(alpha = 0.88f),
                    topLeft = Offset(x, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 5, barW / 5),
                )
            }
            if (training[i]) drawCircle(ProteinColor, radius = 2.5.dp.toPx(), center = Offset(i * slot + slot / 2, size.height - 6.dp.toPx() - h))
            val gy = size.height - g / top * size.height
            drawLine(
                CarbsColor, Offset(x - slot * 0.08f, gy), Offset(x + barW + slot * 0.08f, gy), 2.5.dp.toPx(),
                cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)),
            )
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        days.forEachIndexed { i, d ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val label = when {
                    n <= 7 -> d.format(SHORT_DAY)
                    i % 5 == 0 || i == n - 1 -> d.dayOfMonth.toString()
                    else -> ""
                }
                if (label.isNotEmpty()) Text(label, fontSize = 13.sp, color = if (d == LocalDate.now()) p.ink else p.mute, maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(unbounded = true))
            }
        }
    }
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Dot(ProteinColor, 7.dp); Text("training day", fontSize = 13.sp, color = p.mute)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(width = 14.dp, height = 3.dp).background(CarbsColor)); Text("goal", fontSize = 13.sp, color = p.mute)
        Spacer(Modifier.width(8.dp))
        Dot(FatColor, 7.dp); Text("over by 10%+", fontSize = 13.sp, color = p.mute)
    }
}

/** A chalk line through the last weigh-in of each day. */
@Composable
private fun WeightChart(points: List<Pair<LocalDate, Double>>) {
    val p = LocalPalette.current
    val first = points.first().first
    val span = (points.last().first.toEpochDay() - first.toEpochDay()).coerceAtLeast(1)
    val lo = points.minOf { it.second }
    val hi = points.maxOf { it.second }
    val pad = ((hi - lo) * 0.15).coerceAtLeast(0.5)
    Canvas(Modifier.fillMaxWidth().height(110.dp).chalkGrain()) {
        fun xy(d: LocalDate, v: Double) = Offset(
            (d.toEpochDay() - first.toEpochDay()).toFloat() / span * size.width,
            (size.height - ((v - (lo - pad)) / ((hi + pad) - (lo - pad)) * size.height)).toFloat(),
        )
        val path = Path()
        points.forEachIndexed { i, (d, v) -> val o = xy(d, v); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        drawPath(path, p.ink, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        points.forEach { (d, v) -> drawCircle(p.ink, 3.dp.toPx(), xy(d, v)) }
    }
}
