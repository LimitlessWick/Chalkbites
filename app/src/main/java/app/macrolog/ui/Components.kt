package app.macrolog.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Chalked-style dashed card surface. */
@Composable
fun SoftCard(modifier: Modifier = Modifier, padding: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    val radius = 16.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(p.card)
            .drawBehind {
                val strokePx = 1.5.dp.toPx()
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f * density, 6f * density), 0f)
                drawRoundRect(
                    color = p.line,
                    topLeft = Offset(strokePx / 2, strokePx / 2),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
                    style = Stroke(width = strokePx, pathEffect = dash),
                )
            },
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

/** Signature angled chalk underline for major headings. */
@Composable
fun ChalkUnderlineTitle(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 30.sp,
) {
    val p = LocalPalette.current
    Column(modifier) {
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            fontFamily = ChalkTitleFont,
            color = p.ink,
        )
        Box(
            Modifier
                .padding(top = 1.dp)
                .width((text.length * 10).coerceIn(36, 120).dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(p.carbs)
        )
    }
}

/** Chalked's wooden chalk ledge divider. */
@Composable
fun ChalkLedge(modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(
        modifier
            .fillMaxWidth()
            .height(5.dp)
            .background(Brush.verticalGradient(listOf(p.ledge1, p.ledge2)))
    )
}

/** Compact colored macro pill with dashed chalk border and inner progress bar. */
@Composable
fun MacroPill(
    label: String,
    value: Double,
    goal: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val frac = if (goal > 0) (value / goal).toFloat().coerceIn(0f, 1f) else 0f
    val pct = (frac * 100f).roundToInt()
    val radius = 13.dp
    Column(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(p.ink.copy(alpha = if (p.isLight) 0.05f else 0.06f))
            .drawBehind {
                val strokePx = 1.4.dp.toPx()
                val dash = PathEffect.dashPathEffect(floatArrayOf(7f * density, 4f * density), 0f)
                drawRoundRect(
                    color = color.copy(alpha = 0.85f),
                    topLeft = Offset(strokePx / 2, strokePx / 2),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
                    style = Stroke(width = strokePx, pathEffect = dash),
                )
            }
            .padding(horizontal = 9.dp, vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
            Text("$pct%", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${value.toInt()}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.ink)
            Text("/${goal}g", fontSize = 11.sp, color = p.mute, modifier = Modifier.padding(bottom = 1.dp))
        }
        Spacer(Modifier.height(5.dp))
        Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(p.soft)) {
            Box(Modifier.fillMaxWidth(frac).height(5.dp).clip(CircleShape).background(color))
        }
    }
}

/** Hero remaining-calories card with reactive chalk figure, progress bar, and 3-column macro pills. */
@Composable
fun HeroSummaryCard(
    eatenKcal: Double,
    goalKcal: Int,
    protein: Double,
    goalProtein: Int,
    carbs: Double,
    goalCarbs: Int,
    fat: Double,
    goalFat: Int,
    training: Boolean,
    onToggleDay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val figureStyle = LocalFigureStyle.current
    val left = goalKcal - eatenKcal.toInt()
    val frac = if (goalKcal > 0) (eatenKcal / goalKcal).toFloat().coerceIn(0f, 1f) else 0f
    val pct = (frac * 100f).roundToInt()
    val accent = if (left < 0) DangerColor else if (training) p.carbs else p.protein

    SoftCard(modifier = modifier, padding = 16.dp) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text("REMAINING TODAY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.mute)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "%,d".format(if (left >= 0) left else -left),
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ChalkTitleFont,
                        color = if (left >= 0) p.ink else DangerColor,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (left >= 0) "left" else "over",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ChalkTitleFont,
                        color = accent,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                Text(
                    "%,d / %,d kcal".format(eatenKcal.toInt(), goalKcal) + " · $pct%",
                    fontSize = 13.sp,
                    color = p.mute,
                )
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(p.soft)
                    .clickable(onClick = onToggleDay)
                    .padding(6.dp),
                contentAlignment = Alignment.Center,
            ) {
                ChalkFigure(style = figureStyle, training = training, size = 56.dp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(p.soft)) {
            Box(Modifier.fillMaxWidth(frac).height(10.dp).clip(CircleShape).background(accent))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MacroPill("Protein", protein, goalProtein, p.protein, Modifier.weight(1f))
            MacroPill("Carbs", carbs, goalCarbs, p.carbs, Modifier.weight(1f))
            MacroPill("Fat", fat, goalFat, p.fat, Modifier.weight(1f))
        }
    }
}

@Composable
fun Pill(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier
            .clip(CircleShape)
            .background(p.soft)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 36.dp)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) { content() }
}

@Composable
fun Tag(text: String) {
    val p = LocalPalette.current
    Text(
        text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.mute,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(p.soft).padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

/** The rounded "Breakfast | Lunch | Dinner | Snack" switch. */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.clip(CircleShape).background(p.soft).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(if (on) p.btn else Color.Transparent)
                    .clickable { onSelect(o) }
                    .heightIn(min = 36.dp)
                    .padding(horizontal = 13.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(o), fontSize = 14.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (on) p.btnInk else p.mute,
                )
            }
        }
    }
}

@Composable
fun ContextChip(text: String, on: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Text(
        (if (on) "✓ " else "+ ") + text,
        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        color = if (on) p.btnInk else p.ink,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (on) p.btn else Color.Transparent)
            .border(1.dp, if (on) p.btn else p.line, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 44.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = p.btn, contentColor = p.btnInk,
            disabledContainerColor = p.btn.copy(alpha = .35f), disabledContentColor = p.btnInk.copy(alpha = .8f),
        ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
    ) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    OutlinedButton(
        onClick = onClick, modifier = modifier.heightIn(min = 44.dp), shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, p.line),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    ) { Text(text, fontSize = 17.sp, color = p.ink) }
}

@Composable
fun Dot(color: Color, size: Dp = 9.dp) = Box(Modifier.size(size).clip(CircleShape).background(color))

@Composable
fun MacroBar(label: String, value: Double, goal: Int, color: Color) {
    val p = LocalPalette.current
    val frac = if (goal > 0) (value / goal).toFloat().coerceIn(0f, 1f) else 0f
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Dot(color); Spacer(Modifier.width(8.dp))
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.ink, modifier = Modifier.weight(1f))
            Text("${value.toInt()}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.ink)
            Text(" / $goal g", color = p.mute, fontSize = 14.sp)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(p.soft)) {
            Box(Modifier.fillMaxWidth(frac).height(10.dp).clip(CircleShape).background(color))
        }
    }
}

@Composable
fun CalorieRing(value: Double, goal: Int, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val frac = if (goal > 0) (value / goal).toFloat().coerceIn(0f, 1f) else 0f
    val over = value > goal
    Box(modifier.size(148.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(148.dp)) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(p.soft, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(
                if (over) DangerColor else p.btn, -90f, 360f * frac, false, Offset(inset, inset), arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("%,d".format(value.toInt()), fontSize = 32.sp, fontWeight = FontWeight.Bold, fontFamily = ChalkTitleFont, color = p.ink)
            Text("of %,d kcal".format(goal), fontSize = 12.sp, color = p.mute)
            val left = goal - value.toInt()
            Text(
                if (left >= 0) "%,d left".format(left) else "%,d over".format(-left),
                fontSize = 12.sp, color = if (left >= 0) p.mute else DangerColor,
            )
        }
    }
}

/** Small labelled number box used in the estimate editor. */
@Composable
fun NumberBox(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    val p = LocalPalette.current
    Column(modifier) {
        Text(label, fontSize = 11.sp, color = p.mute, fontWeight = FontWeight.SemiBold)
        BasicTextField(
            value = value,
            onValueChange = { t -> onChange(t.filter { it.isDigit() || it == '.' || it == ',' }.take(6)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = TextStyle(fontFamily = ChalkFont, fontSize = 17.sp, color = p.ink, textAlign = TextAlign.End),
            cursorBrush = SolidColor(p.ink),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 3.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(p.soft)
                .padding(horizontal = 8.dp, vertical = 9.dp),
        )
    }
}

private val TIME_12H: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.US)

/** Formats a stored HH:mm string as 12-hour time (e.g. "2:00 PM"). */
fun formatTime12h(hhmm: String): String =
    runCatching { java.time.LocalTime.parse(hhmm).format(TIME_12H) }.getOrDefault(hhmm)
