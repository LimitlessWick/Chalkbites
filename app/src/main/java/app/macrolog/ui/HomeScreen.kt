package app.macrolog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import app.macrolog.SuggestState
import app.macrolog.ai.Suggestion
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.macrolog.MacroViewModel
import app.macrolog.QuickItem
import androidx.compose.animation.animateContentSize
import app.macrolog.data.Meal
import app.macrolog.data.MealItem
import app.macrolog.data.TrainingSource
import app.macrolog.data.applyRebalanceToGoals
import app.macrolog.totals
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val DAY_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d")

fun dayName(d: LocalDate): String {
    val today = LocalDate.now()
    return when (d) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        today.plusDays(1) -> "Tomorrow"
        else -> d.format(DAY_FMT)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: MacroViewModel,
    onLogMeal: () -> Unit,
    onEditMeal: (Meal) -> Unit,
    onTrends: () -> Unit,
    onSettings: () -> Unit,
    onLogMode: (String?) -> Unit = { onLogMeal() },
) {
    val p = LocalPalette.current
    val meals by vm.meals.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val rebalance by vm.rebalance.collectAsStateWithLifecycle()
    val effectiveGoals = applyRebalanceToGoals(plan.goals, rebalance.trimKcal)
    val day by vm.day.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    val loggedDates by vm.loggedDateSet.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val totals = meals.totals()
    val slotOrder = listOf("Breakfast", "Lunch", "Dinner", "Snack", "Drink")
    val groupedSections = remember(meals) {
        val buckets = meals.groupBy { it.type }
        val known = slotOrder.filter { buckets.containsKey(it) }.map { it to buckets.getValue(it) }
        val other = buckets.filterKeys { it !in slotOrder }.toList()
        known + other
    }
    val collapsedSlots = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    val expandedMeals = remember { androidx.compose.runtime.mutableStateMapOf<Long, Boolean>() }
    var quickAdd by remember { mutableStateOf(false) }
    var suggestOpen by remember { mutableStateOf(false) }
    var quickMacrosOpen by remember { mutableStateOf(false) }
    var saveComboOpen by remember { mutableStateOf(false) }
    var microsOpen by rememberSaveable { mutableStateOf(false) }
    var burstKey by remember { mutableStateOf(0) }
    var tipText by remember { mutableStateOf<String?>(null) }
    var celebratedDay by rememberSaveable { mutableStateOf("") }

    // Celebrate with chalk-dust confetti when daily protein goal is crossed.
    LaunchedEffect(totals.protein, effectiveGoals.protein, day) {
        val dayKey = day.toString()
        if (effectiveGoals.protein > 0 && totals.protein >= effectiveGoals.protein && celebratedDay != dayKey && meals.isNotEmpty()) {
            celebratedDay = dayKey
            burstKey++
            if (settings.soundEffects) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }

    LifecycleResumeEffect(Unit) {
        vm.refreshDayHealth()
        onPauseOrDispose { }
    }
    LaunchedEffect(vm.message) {
        vm.message?.let { snack.showSnackbar(it); vm.message = null }
    }

    var addSheetOpen by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snack) },
        floatingActionButton = {
            if (!isWide()) {
                Box(
                    Modifier.fillMaxWidth().padding(start = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(64.dp).clip(CircleShape).background(p.btn)
                            .clickable {
                                if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                addSheetOpen = true
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Add, "Add a meal", tint = p.btnInk, modifier = Modifier.size(30.dp))
                    }
                }
            }
        },
    ) { pad ->
        val header: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChalkUnderlineTitle(dayName(day), Modifier.weight(1f), fontSize = 30.sp)
                    IconButton(onClick = { vm.shiftDay(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous day", tint = p.mute) }
                    Text(
                        day.format(DAY_FMT), color = p.mute, fontSize = 14.sp,
                        modifier = Modifier.clickable { vm.goToDay(LocalDate.now()) },
                    )
                    IconButton(onClick = { vm.shiftDay(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next day", tint = p.mute) }
                }
        }
        val dayRow: @Composable () -> Unit = {
                val accent = if (plan.training) p.carbs else p.protein
                val isToday = day == LocalDate.now()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.clip(CircleShape)
                            .background(accent)
                            .clickable {
                                if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                vm.toggleTraining()
                            }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(if (plan.training) Icons.Outlined.FitnessCenter else Icons.Outlined.SelfImprovement, null, tint = p.btnInk, modifier = Modifier.size(16.dp))
                        Text(if (plan.training) "Training day" else "Rest day", color = p.btnInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        Modifier.clip(CircleShape)
                            .background(p.panel)
                            .border(1.5.dp, p.line, CircleShape)
                            .clickable {
                                if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val label = "${dayName(day)} · ${day.format(DAY_FMT)}"
                                runCatching {
                                    shareTodayMacroCard(
                                        context = context,
                                        dayLabel = label,
                                        training = plan.training,
                                        eatenKcal = totals.kcal.toInt(),
                                        goalKcal = effectiveGoals.kcal,
                                        protein = totals.protein.toInt(),
                                        goalProtein = effectiveGoals.protein,
                                        carbs = totals.carbs.toInt(),
                                        goalCarbs = effectiveGoals.carbs,
                                        fat = totals.fat.toInt(),
                                        goalFat = effectiveGoals.fat,
                                        streakDays = streak,
                                        themeId = settings.themeId,
                                        oledBlack = settings.oledBlack,
                                        figureStyle = settings.figureStyle,
                                    )
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Outlined.Share, null, tint = p.ink, modifier = Modifier.size(15.dp))
                        Text(if (isToday) "Share today" else "Share day", color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
        }
        val rebalanceBanner: @Composable () -> Unit = {
            if (rebalance.overage > 0 && rebalance.rawTrim > 0) {
                val bgCol = if (rebalance.skipped) p.soft else p.carbs.copy(alpha = 0.14f)
                val borderCol = if (rebalance.skipped) p.line else p.carbs.copy(alpha = 0.6f)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgCol)
                        .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        if (rebalance.skipped) "Rebalance skipped for today"
                        else "Adjusted −${rebalance.rawTrim} kcal · ${rebalance.days}d rolling balance",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (rebalance.skipped) p.mute else p.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (rebalance.skipped) "Re-apply" else "Skip",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.carbs,
                        modifier = Modifier
                            .clickable {
                                if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                vm.toggleRebalanceSkip()
                            }
                            .padding(start = 10.dp),
                    )
                }
            }
        }
        val summary: @Composable () -> Unit = {
                HeroSummaryCard(
                    eatenKcal = totals.kcal,
                    goalKcal = effectiveGoals.kcal,
                    protein = totals.protein,
                    goalProtein = effectiveGoals.protein,
                    carbs = totals.carbs,
                    goalCarbs = effectiveGoals.carbs,
                    fat = totals.fat,
                    goalFat = effectiveGoals.fat,
                    training = plan.training,
                    onToggleDay = {
                        if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        vm.toggleTraining()
                    },
                    onFigureTap = {
                        if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val leftP = (effectiveGoals.protein - totals.protein.toInt()).coerceAtLeast(0)
                        val leftK = (effectiveGoals.kcal - totals.kcal.toInt()).coerceAtLeast(0)
                        tipText = if (leftP > 0) {
                            "${leftP}g protein left · ${leftK} kcal to go!"
                        } else {
                            "Protein target crushed (${totals.protein.toInt()}g)!"
                        }
                        if (leftP == 0) burstKey++
                        scope.launch {
                            kotlinx.coroutines.delay(3400)
                            tipText = null
                        }
                    },
                    tipText = tipText,
                )
        }
        val streakRow: @Composable () -> Unit = {
                StreakDotsRow(loggedDates = loggedDates, streak = streak)
        }
        val microsCard: @Composable () -> Unit = {
            SoftCard(
                Modifier.clickable {
                    if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    microsOpen = !microsOpen
                },
                padding = 12.dp,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Micros (totals)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.ink)
                    Text(
                        if (microsOpen) "Hide ▴" else "${totals.fiber.toInt()}g fiber · ${totals.sodium.toInt()}mg Na ▾",
                        fontSize = 12.sp,
                        color = p.mute,
                    )
                }
                if (microsOpen) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MicroChip("Fiber", "${totals.fiber.toInt()}g", p.protein, "~30g", Modifier.weight(1f))
                        MicroChip("Sugar", "${totals.sugar.toInt()}g", p.carbs, "<36g", Modifier.weight(1f))
                        MicroChip("Sat fat", "${totals.satFat.toInt()}g", p.fat, "<20g", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MicroChip("Sodium", "%,d mg".format(totals.sodium.toInt()), p.fat, "<2,300mg", Modifier.weight(1f))
                        MicroChip("Potassium", "%,d mg".format(totals.potassium.toInt()), p.protein, "~3,500mg", Modifier.weight(1f))
                    }
                }
            }
        }
        val gapChip: @Composable () -> Unit = {
                val leftK = (effectiveGoals.kcal - totals.kcal.toInt())
                val leftP = (effectiveGoals.protein - totals.protein.toInt()).coerceAtLeast(0)
                if (leftK > 60) {
                    SoftCard(
                        Modifier.clickable {
                            if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            suggestOpen = true
                        },
                        padding = 12.dp,
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Fill the gap: need ${leftP}g P · $leftK kcal", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.carbs)
                            Text("Ideas ›", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.carbs)
                        }
                    }
                }
        }
        val slotAccent: (String) -> Color = { slot ->
            when (slot) {
                "Breakfast" -> p.carbs
                "Lunch" -> p.protein
                "Dinner" -> p.fat
                "Drink" -> p.ok
                else -> p.mute
            }
        }
        val slotLabel: (String) -> String = { slot ->
            if (slot == "Drink") "Drinks" else slot
        }
        val slotHeader: @Composable (String, List<Meal>) -> Unit = { slot, list ->
            val st = list.totals()
            val collapsed = collapsedSlots[slot] == true
            val accent = slotAccent(slot)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        collapsedSlots[slot] = !collapsed
                    }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Dot(accent, 9.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        slotLabel(slot),
                        fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = ChalkTitleFont, color = p.ink,
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "${list.size}",
                        fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.ink,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(p.soft)
                            .padding(horizontal = 7.dp, vertical = 1.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${st.kcal.toInt()} kcal · ${st.protein.toInt()}g P",
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.mute,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (collapsed) "▸" else "▾", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent)
                }
                Spacer(Modifier.height(4.dp))
                HorizontalDivider(color = accent.copy(alpha = 0.45f), thickness = 1.5.dp)
            }
        }
        val emptyCard: @Composable () -> Unit = {
                    SoftCard(padding = 26.dp) {
                        Text(
                            "Nothing logged yet. Tap Log meal and snap a photo, or the lightning button to re-log a favorite.",
                            color = p.mute, modifier = Modifier.fillMaxWidth(),
                        )
                    }
        }
        val remove: (Meal) -> Unit = { meal ->
            vm.delete(meal)
            scope.launch {
                val r = snack.showSnackbar("${meal.name} removed", "Undo", duration = SnackbarDuration.Short)
                if (r == SnackbarResult.ActionPerformed) vm.restore(meal) else vm.forgetPhoto(meal)
            }
        }
        val scaleWithUndo: (Meal, Double) -> Unit = { meal, factor ->
            if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val prev = meal.copy()
            vm.scaleMeal(meal, factor)
            val label = if (factor < 1.0) "½×" else "1½×"
            scope.launch {
                val r = snack.showSnackbar("${meal.name} set to $label", "Undo", duration = SnackbarDuration.Short)
                if (r == SnackbarResult.ActionPerformed) vm.restore(prev)
            }
        }
        val fold = LocalFold.current
        val tabletop = fold.tabletopHingeTopPx != null
        val listBottom = pad.calculateBottomPadding() + 140.dp

        if (isWide() || tabletop) {
            // Unfolded or tabletop: non-scrolling Today summary on the left, quick actions + meal list on the right.
            val overview: @Composable (Modifier) -> Unit = { m ->
                Column(
                    m.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        header()
                        dayRow()
                        streakRow()
                        rebalanceBanner()
                        summary()
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        SoftCard(Modifier.weight(1f), padding = 10.dp) {
                            Text("Eaten today", fontSize = 12.sp, color = p.mute)
                            Text("${totals.kcal.toInt()} kcal", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = p.ink)
                        }
                        SoftCard(Modifier.weight(1f), padding = 10.dp) {
                            Text("Gemini AI", fontSize = 12.sp, color = p.mute)
                            Text(
                                vm.geminiStatus ?: if (settings.apiKey.isBlank()) "Add key in Me" else "Ready",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (vm.geminiTestOk == true) p.ok else if (vm.geminiTestOk == false) p.fat else p.carbs,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            val list: @Composable (Modifier) -> Unit = { m ->
                Column(m.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(p.btn)
                                .clickable { onLogMeal() }.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text("Snap meal", color = p.btnInk, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).border(1.5.dp, p.line, RoundedCornerShape(14.dp))
                                .clickable { addSheetOpen = true }.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text("More options", color = p.ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
                    }
                    LazyColumn(
                        Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item { microsCard() }
                        item { gapChip() }
                        if (meals.isEmpty()) {
                            item { emptyCard() }
                        } else {
                            groupedSections.forEach { (slot, slotMeals) ->
                                item(key = "hdr_$slot") { slotHeader(slot, slotMeals) }
                                if (collapsedSlots[slot] != true) {
                                    items(slotMeals, key = { it.id }) { meal ->
                                        val isExp = expandedMeals[meal.id] == true
                                        SwipeMealRow(
                                            meal = meal,
                                            expanded = isExp,
                                            onToggleExpand = {
                                                if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                expandedMeals[meal.id] = !isExp
                                            },
                                            onOpen = { onEditMeal(meal) },
                                            onScale = { f -> scaleWithUndo(meal, f) },
                                            onCopy = {
                                                if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                vm.duplicateToToday(meal)
                                            },
                                            onDelete = { remove(meal) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val area = Modifier.fillMaxSize().padding(top = pad.calculateTopPadding())
            if (tabletop) TopBottom(area, top = overview, bottom = list)
            else TwoPane(area.padding(horizontal = 8.dp), leftWeight = 0.46f, left = overview, right = list)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding() + 8.dp, bottom = listBottom),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { header() }
                item { dayRow() }
                item { streakRow() }
                item { rebalanceBanner() }
                item { summary() }
                item { microsCard() }
                item { gapChip() }
                if (meals.isEmpty()) {
                    item { emptyCard() }
                } else {
                    groupedSections.forEach { (slot, slotMeals) ->
                        item(key = "hdr_$slot") { slotHeader(slot, slotMeals) }
                        if (collapsedSlots[slot] != true) {
                            items(slotMeals, key = { it.id }) { meal ->
                                val isExp = expandedMeals[meal.id] == true
                                SwipeMealRow(
                                    meal = meal,
                                    expanded = isExp,
                                    onToggleExpand = {
                                        if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        expandedMeals[meal.id] = !isExp
                                    },
                                    onOpen = { onEditMeal(meal) },
                                    onScale = { f -> scaleWithUndo(meal, f) },
                                    onCopy = {
                                        if (settings.soundEffects) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        vm.duplicateToToday(meal)
                                    },
                                    onDelete = { remove(meal) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    ChalkConfetti(burstKey = burstKey)
    }

    if (addSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { addSheetOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.bg,
            contentColor = p.ink,
        ) {
            Column(
                Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Add a meal", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = p.ink)
                Box(
                    Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(16.dp)).background(p.btn)
                        .clickable { addSheetOpen = false; onLogMode("camera") }
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Column {
                        Text("Snap a photo", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = p.btnInk)
                        Text("Gemini AI counts it and draws it in chalk", fontSize = 13.sp, color = p.btnInk.copy(alpha = 0.78f))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(16.dp)).border(1.5.dp, p.line, RoundedCornerShape(16.dp))
                            .clickable { addSheetOpen = false; quickAdd = true },
                        contentAlignment = Alignment.Center,
                    ) { Text("Favorites", fontWeight = FontWeight.SemiBold, color = p.ink) }
                    Box(
                        Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(16.dp)).border(1.5.dp, p.line, RoundedCornerShape(16.dp))
                            .clickable { addSheetOpen = false; onLogMode("scan") },
                        contentAlignment = Alignment.Center,
                    ) { Text("Scan barcode", fontWeight = FontWeight.SemiBold, color = p.ink) }
                    Box(
                        Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(16.dp)).border(1.5.dp, p.line, RoundedCornerShape(16.dp))
                            .clickable { addSheetOpen = false; onLogMode("describe") },
                        contentAlignment = Alignment.Center,
                    ) { Text("Describe it", fontWeight = FontWeight.SemiBold, color = p.ink) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(p.soft)
                            .clickable { addSheetOpen = false; onLogMode("drink") }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("+ Drink", fontWeight = FontWeight.SemiBold, color = p.ink, fontSize = 13.sp) }
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(p.soft)
                            .clickable { addSheetOpen = false; quickMacrosOpen = true }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("+ Quick macros", fontWeight = FontWeight.SemiBold, color = p.ink, fontSize = 13.sp) }
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(p.soft)
                            .clickable {
                                addSheetOpen = false
                                vm.copyYesterday { copied ->
                                    scope.launch {
                                        val r = snack.showSnackbar(
                                            "Copied ${copied.size} meal${if (copied.size == 1) "" else "s"} from yesterday",
                                            "Undo",
                                            duration = SnackbarDuration.Short,
                                        )
                                        if (r == SnackbarResult.ActionPerformed) copied.forEach(vm::delete)
                                    }
                                }
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Copy yesterday", fontWeight = FontWeight.SemiBold, color = p.ink, fontSize = 13.sp) }
                }
                var yesterdaySlots by remember(addSheetOpen, day) { mutableStateOf<List<String>>(emptyList()) }
                LaunchedEffect(addSheetOpen, day) {
                    if (addSheetOpen) yesterdaySlots = vm.loadYesterdaySlots()
                }
                if (yesterdaySlots.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Repeat:", fontSize = 12.sp, color = p.mute, fontWeight = FontWeight.SemiBold)
                        yesterdaySlots.take(5).forEach { slot ->
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(p.soft)
                                    .border(1.dp, p.line, RoundedCornerShape(10.dp))
                                    .clickable {
                                        addSheetOpen = false
                                        vm.copyYesterdaySlot(slot) { copied ->
                                            scope.launch {
                                                val r = snack.showSnackbar(
                                                    "Repeated yesterday's $slot (${copied.size})",
                                                    "Undo",
                                                    duration = SnackbarDuration.Short,
                                                )
                                                if (r == SnackbarResult.ActionPerformed) copied.forEach(vm::delete)
                                            }
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(slot, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.ink)
                            }
                        }
                    }
                }
                if (settings.combos.isNotEmpty() || meals.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Meal combos", fontSize = 12.sp, color = p.mute, fontWeight = FontWeight.SemiBold)
                            if (meals.isNotEmpty()) {
                                Text(
                                    "+ Save combo",
                                    fontSize = 12.sp,
                                    color = p.carbs,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { addSheetOpen = false; saveComboOpen = true },
                                )
                            }
                        }
                        if (settings.combos.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                settings.combos.forEach { combo ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(p.soft)
                                            .border(1.dp, p.line, RoundedCornerShape(10.dp))
                                            .clickable {
                                                addSheetOpen = false
                                                vm.logCombo(combo) { logged ->
                                                    scope.launch {
                                                        val r = snack.showSnackbar(
                                                            "Logged ${combo.name} (${logged.size} meals)",
                                                            "Undo",
                                                            duration = SnackbarDuration.Short,
                                                        )
                                                        if (r == SnackbarResult.ActionPerformed) logged.forEach(vm::delete)
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(combo.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${combo.meals.size} meal${if (combo.meals.size == 1) "" else "s"} · ${combo.totalKcal} kcal · ${combo.totalProtein}g P", fontSize = 11.sp, color = p.mute)
                                        }
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Delete combo ${combo.name}",
                                            tint = p.mute,
                                            modifier = Modifier.size(18.dp).clickable { vm.deleteCombo(combo.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Box(
                    Modifier.fillMaxWidth().clickable { addSheetOpen = false; suggestOpen = true }.padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Not sure? What should I eat?", color = p.carbs, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (saveComboOpen) {
        var cName by remember { mutableStateOf("") }
        val picked = remember { androidx.compose.runtime.mutableStateListOf<Long>().apply { addAll(meals.map { it.id }) } }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { saveComboOpen = false },
            containerColor = p.panel,
            title = { Text("Save meal combo", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, color = p.ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cName,
                        onValueChange = { cName = it.take(50) },
                        label = { Text("Combo name (e.g. Post-workout)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Pick meals to include:", fontSize = 12.sp, color = p.mute)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                        meals.forEach { m ->
                            val isOn = m.id in picked
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isOn) p.carbs.copy(alpha = 0.16f) else p.soft)
                                    .border(1.dp, if (isOn) p.carbs else p.line, RoundedCornerShape(10.dp))
                                    .clickable { if (isOn) picked.remove(m.id) else picked.add(m.id) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(m.name, fontSize = 13.sp, color = p.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${m.kcal} kcal", fontSize = 12.sp, color = p.mute, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                PrimaryButton("Save combo") {
                    val chosen = meals.filter { it.id in picked }
                    if (cName.isNotBlank() && chosen.isNotEmpty()) {
                        vm.saveComboFromMeals(cName, chosen)
                        saveComboOpen = false
                    }
                }
            },
            dismissButton = { GhostButton("Cancel") { saveComboOpen = false } },
        )
    }

    if (quickMacrosOpen) {
        var qName by remember { mutableStateOf("") }
        var qKcal by remember { mutableStateOf("") }
        var qP by remember { mutableStateOf("") }
        var qC by remember { mutableStateOf("") }
        var qF by remember { mutableStateOf("") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { quickMacrosOpen = false },
            containerColor = p.panel,
            title = { Text("Quick macros", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, color = p.ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qName, onValueChange = { qName = it.take(60) },
                        label = { Text("Name (optional)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qKcal, onValueChange = { qKcal = it.filter(Char::isDigit).take(5) },
                            label = { Text("kcal") }, singleLine = true, modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = qP, onValueChange = { qP = it.filter(Char::isDigit).take(4) },
                            label = { Text("Protein") }, singleLine = true, modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qC, onValueChange = { qC = it.filter(Char::isDigit).take(4) },
                            label = { Text("Carbs") }, singleLine = true, modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = qF, onValueChange = { qF = it.filter(Char::isDigit).take(4) },
                            label = { Text("Fat") }, singleLine = true, modifier = Modifier.weight(1f),
                        )
                    }
                }
            },
            confirmButton = {
                PrimaryButton("Add") {
                    val kcalVal = qKcal.toIntOrNull() ?: 0
                    val pVal = qP.toIntOrNull() ?: 0
                    val cVal = qC.toIntOrNull() ?: 0
                    val fVal = qF.toIntOrNull() ?: 0
                    val finalKcal = if (kcalVal > 0) kcalVal else (pVal * 4 + cVal * 4 + fVal * 9)
                    if (finalKcal > 0) {
                        vm.quickLogMacros(qName, app.macrolog.guessMealType(), finalKcal, pVal, cVal, fVal)
                    }
                    quickMacrosOpen = false
                }
            },
            dismissButton = { GhostButton("Cancel") { quickMacrosOpen = false } },
        )
    }

    if (suggestOpen) {
        ModalBottomSheet(
            onDismissRequest = { suggestOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.panel,
            contentColor = p.ink,
        ) {
            SuggestSheet(vm) { sg -> vm.logSuggestion(sg); suggestOpen = false }
        }
    }

    if (quickAdd) {
        ModalBottomSheet(
            onDismissRequest = { quickAdd = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.panel,
            contentColor = p.ink,
        ) {
            QuickAddSheet(vm) { item -> vm.quickLog(item); quickAdd = false }
        }
    }
}

@Composable
private fun QuickAddSheet(vm: MacroViewModel, onPick: (QuickItem) -> Unit) {
    val p = LocalPalette.current
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val recents by vm.recents.collectAsStateWithLifecycle()
    val day by vm.day.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<QuickItem>>(emptyList()) }
    LaunchedEffect(query) {
        searchResults = if (query.isBlank()) emptyList() else vm.searchMeals(query)
    }
    LazyColumn(Modifier.navigationBarsPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Text("Quick add", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = p.ink)
            Text("Tap to log it ${if (day == LocalDate.now()) "now" else "on ${dayName(day)}"}.", color = p.mute)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(60) },
                label = { Text("Search meal history") },
                placeholder = { Text("e.g. chicken bowl, ramen") },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear search", tint = p.mute) }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }
        if (query.isNotBlank()) {
            item { SheetHeading("Search results (${searchResults.size})") }
            if (searchResults.isEmpty()) {
                item { Text("No past meals match \"$query\".", color = p.mute, modifier = Modifier.padding(vertical = 8.dp)) }
            } else {
                items(searchResults, key = { "s${it.name}${it.lastDate}" }) { q ->
                    val last = q.lastDate?.let { runCatching { dayName(LocalDate.parse(it)) }.getOrNull() }
                    QuickRow(q, subtitle = listOfNotNull(q.type, last).joinToString(" · "), onClick = { onPick(q) }, onDelete = null)
                }
            }
        } else {
            item { SheetHeading("Favorites") }
            if (favorites.isEmpty()) {
                item { Text("Tap the star when you log a meal to save it here.", color = p.mute, modifier = Modifier.padding(vertical = 6.dp)) }
            } else {
                items(favorites, key = { "f${it.id}" }) { f ->
                    val q = QuickItem(f.name, f.type, f.itemsJson, f.kcal, f.protein, f.carbs, f.fat, f.artPath, favorite = f)
                    QuickRow(q, subtitle = f.type, onClick = { onPick(q) }, onDelete = { vm.deleteFavorite(f) })
                }
            }
            item { Spacer(Modifier.height(6.dp)); SheetHeading("Recent") }
            if (recents.isEmpty()) {
                item { Text("Meals from the last two weeks show up here.", color = p.mute, modifier = Modifier.padding(vertical = 6.dp)) }
            } else {
                items(recents, key = { "r${it.name}" }) { q ->
                    val last = q.lastDate?.let { runCatching { dayName(LocalDate.parse(it)) }.getOrNull() }
                    QuickRow(q, subtitle = listOfNotNull(q.type, last).joinToString(" · "), onClick = { onPick(q) }, onDelete = null)
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun SuggestSheet(vm: MacroViewModel, onLog: (Suggestion) -> Unit) {
    val p = LocalPalette.current
    var request by rememberSaveable { mutableStateOf("") }
    val state = vm.suggest
    LazyColumn(Modifier.navigationBarsPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("What should I eat?", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = p.ink)
            Text("Gemini AI suggests meals that fit what's left of your day.", color = p.mute)
        }
        item {
            OutlinedTextField(
                value = request, onValueChange = { request = it.take(300) },
                label = { Text("Anything in mind? (optional)") },
                placeholder = { Text("High protein, I have eggs, rice and spinach") },
                modifier = Modifier.fillMaxWidth(), minLines = 2,
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                if (state is SuggestState.Ready) "New ideas" else "Get ideas",
                enabled = state !is SuggestState.Loading,
            ) { vm.suggestMeals(request) }
        }
        when (state) {
            SuggestState.Idle -> {}
            SuggestState.Loading -> item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = p.ink, strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(12.dp)); Text("Thinking…", color = p.mute)
                }
            }
            is SuggestState.Error -> item { Text(state.message, color = p.fat) }
            is SuggestState.Ready -> {
                item {
                    val l = state.left
                    Text(
                        "Left today: ${l.kcal} kcal · ${l.protein}g protein · ${l.carbs}g carbs · ${l.fat}g fat",
                        color = p.mute, fontSize = 15.sp,
                    )
                }
                items(state.list) { sg ->
                    SoftCard(padding = 14.dp) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(sg.name, fontSize = 19.sp, color = p.ink)
                                if (sg.why.isNotBlank()) Text(sg.why, fontSize = 14.sp, color = p.mute)
                            }
                            Text("${sg.kcal.roundToInt()}", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = p.ink)
                        }
                        Text(
                            sg.items.joinToString(" · ") { "${it.name} ${it.grams.roundToInt()}g" },
                            fontSize = 14.sp, color = p.mute, modifier = Modifier.padding(vertical = 6.dp),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${sg.protein.roundToInt()}g P · ${sg.carbs.roundToInt()}g C · ${sg.fat.roundToInt()}g F",
                                fontSize = 14.sp, color = p.mute, modifier = Modifier.weight(1f),
                            )
                            GhostButton("Log this") { onLog(sg) }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun SheetHeading(text: String) {
    val p = LocalPalette.current
    Column {
        Text(text, fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = p.ink)
        HorizontalDivider(color = p.line, modifier = Modifier.padding(top = 4.dp, bottom = 2.dp))
    }
}

@Composable
private fun QuickRow(q: QuickItem, subtitle: String, onClick: () -> Unit, onDelete: (() -> Unit)?) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumb(q.artPath, q.name, 48)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (q.favorite != null) { Icon(Icons.Filled.Star, null, tint = p.carbs, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)) }
                Text(q.name, fontSize = 17.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("$subtitle · ${q.protein}g P · ${q.carbs}g C · ${q.fat}g F", fontSize = 13.sp, color = p.mute, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("${q.kcal}", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = p.ink)
        if (onDelete != null) {
            IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, "Remove ${q.name} from favorites", tint = p.mute, modifier = Modifier.size(18.dp)) }
        } else {
            Spacer(Modifier.width(12.dp))
        }
    }
}

/** A meal's chalk drawing (or photo, or first letter) in a small rounded square. */
@Composable
fun Thumb(path: String?, name: String, sizeDp: Int, isArt: Boolean = path?.endsWith(".svg") == true) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(10.dp)
    if (path != null && File(path).exists()) {
        AsyncImage(
            model = File(path), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(sizeDp.dp).clip(shape).background(p.photo)
                .then(if (isArt) Modifier.chalkGrain() else Modifier),
        )
    } else {
        Box(Modifier.size(sizeDp.dp).clip(shape).background(p.photo), contentAlignment = Alignment.Center) {
            Text(name.take(1).uppercase(), fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, color = p.photoInk, fontSize = (sizeDp / 3).sp)
        }
    }
}

private val mealItemsJson = Json { ignoreUnknownKeys = true }
private val mealItemsSerializer = ListSerializer(MealItem.serializer())

@Composable
private fun MealRow(
    meal: Meal,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpen: () -> Unit,
    onScale: (Double) -> Unit,
) {
    val p = LocalPalette.current
    val items = remember(meal.itemsJson) {
        runCatching { mealItemsJson.decodeFromString(mealItemsSerializer, meal.itemsJson) }.getOrDefault(emptyList())
    }
    val hasMicros = meal.fiber > 0 || meal.sugar > 0 || meal.satFat > 0 || meal.sodium > 0 || meal.potassium > 0
    SoftCard(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggleExpand)
            .animateContentSize(),
        padding = 12.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Thumb(meal.artPath ?: meal.photoPath, meal.name, 54, isArt = meal.artPath != null)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(formatTime12h(meal.time), fontSize = 12.sp, color = p.mute)
                    Text(meal.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        MacroTag(p.protein, "${meal.protein}g P")
                        MacroTag(p.carbs, "${meal.carbs}g C")
                        MacroTag(p.fat, "${meal.fat}g F")
                    }
                }
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 2.dp)) {
                    Text("${meal.kcal}", fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = ChalkTitleFont, color = p.ink)
                    Text(if (expanded) "kcal ▴" else "kcal ▾", fontSize = 11.sp, color = p.mute)
                }
            }
            if (expanded) {
                HorizontalDivider(color = p.line, thickness = 1.dp)
                if (meal.context.isNotBlank()) {
                    Text("Tags: ${meal.context}", fontSize = 12.sp, color = p.mute)
                }
                if (meal.description.isNotBlank()) {
                    Text(meal.description, fontSize = 13.sp, color = p.ink)
                }
                if (hasMicros) {
                    val chips = buildList {
                        if (meal.fiber > 0) add("Fiber ${meal.fiber}g")
                        if (meal.sugar > 0) add("Sugar ${meal.sugar}g")
                        if (meal.satFat > 0) add("Sat fat ${meal.satFat}g")
                        if (meal.sodium > 0) add("Na ${meal.sodium}mg")
                        if (meal.potassium > 0) add("K ${meal.potassium}mg")
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        chips.take(3).forEach { label ->
                            Text(
                                label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.ink,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(p.soft)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (chips.size > 3) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            chips.drop(3).forEach { label ->
                                Text(
                                    label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = p.ink,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(p.soft)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
                if (items.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        items.forEach { it ->
                            val gStr = if (it.grams > 0) " (${it.grams.roundToInt()}g)" else ""
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "• ${it.name}$gStr",
                                    fontSize = 12.sp,
                                    color = p.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "${it.kcal.roundToInt()} kcal · ${it.protein.roundToInt()}P",
                                    fontSize = 12.sp,
                                    color = p.mute,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "½×", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.ink,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(p.soft)
                                .clickable { onScale(0.5) }.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                        Text(
                            "1½×", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.ink,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(p.soft)
                                .clickable { onScale(1.5) }.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                    Text(
                        "Edit",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.btnInk,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(p.btn)
                            .clickable(onClick = onOpen)
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

/** Swipe left to delete (Undo comes up below), swipe right to copy to today. Screen readers get custom actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeMealRow(
    meal: Meal,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpen: () -> Unit,
    onScale: (Double) -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    val p = LocalPalette.current
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { v ->
            when (v) {
                SwipeToDismissBoxValue.EndToStart -> { onDelete(); true }
                SwipeToDismissBoxValue.StartToEnd -> { onCopy(); false }
                else -> false
            }
        },
    )
    LaunchedEffect(meal) {
        if (state.currentValue != SwipeToDismissBoxValue.Settled) {
            state.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = true,
        modifier = Modifier.semantics {
            customActions = listOf(
                CustomAccessibilityAction("Copy ${meal.name}") { onCopy(); true },
                CustomAccessibilityAction("Delete ${meal.name}") { onDelete(); true },
            )
        },
        backgroundContent = {
            val dir = state.dismissDirection
            if (dir == SwipeToDismissBoxValue.Settled) {
                Spacer(Modifier.fillMaxSize())
            } else {
                val isCopy = dir == SwipeToDismissBoxValue.StartToEnd
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp))
                        .background(if (isCopy) p.protein else p.fat)
                        .padding(horizontal = 22.dp),
                    contentAlignment = if (isCopy) Alignment.CenterStart else Alignment.CenterEnd,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!isCopy) Icon(Icons.Outlined.DeleteOutline, null, tint = p.btnInk)
                        Text(if (isCopy) "↻ Copy" else "Delete", color = p.btnInk, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
    ) {
        val frostedBorder = Color.White.copy(alpha = if (p.isLight) 0.42f else 0.16f)
        val frostedSheenTop = Color.White.copy(alpha = if (p.isLight) 0.28f else 0.12f)
        val frostedSheenBot = p.panel.copy(alpha = if (p.isLight) 0.72f else 0.56f)
        Box(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(p.panel.copy(alpha = if (p.isLight) 0.80f else 0.74f))
                .border(1.dp, frostedBorder, RoundedCornerShape(16.dp)),
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .blur(18.dp)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(frostedSheenTop, Color.Transparent, frostedSheenBot),
                        ),
                    ),
            )
            MealRow(meal, expanded, onToggleExpand, onOpen, onScale)
        }
    }
}

@Composable
private fun MacroTag(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(color, 7.dp); Spacer(Modifier.width(4.dp))
        Text(text, fontSize = 14.sp, color = LocalPalette.current.mute)
    }
}

@Composable
private fun MicroChip(label: String, value: String, color: Color, hint: String = "", modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(p.soft)
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = p.ink)
        if (hint.isNotBlank()) Text(hint, fontSize = 11.sp, color = p.mute)
    }
}

