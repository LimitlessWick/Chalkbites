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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SoftCard(modifier: Modifier = Modifier, padding: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = p.card,
        border = BorderStroke(1.5.dp, p.line),
    ) { Column(Modifier.padding(padding), content = content) }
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
                    .background(if (on) p.card else Color.Transparent)
                    .clickable { onSelect(o) }
                    .heightIn(min = 36.dp)
                    .padding(horizontal = 13.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(o), fontSize = 14.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (on) p.ink else p.mute,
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
        color = if (on) p.card else p.ink,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (on) p.ink else Color.Transparent)
            .border(1.dp, if (on) p.ink else p.line, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 44.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = p.btn, contentColor = p.btnInk,
            disabledContainerColor = p.btn.copy(alpha = .35f), disabledContentColor = p.btnInk.copy(alpha = .8f),
        ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
    ) { Text(text, fontSize = 17.sp) }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    OutlinedButton(
        onClick = onClick, modifier = modifier.heightIn(min = 44.dp), shape = CircleShape,
        border = BorderStroke(1.dp, p.line),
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
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text("${value.toInt()}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
                if (over) FatColor else p.ink, -90f, 360f * frac, false, Offset(inset, inset), arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("%,d".format(value.toInt()), fontSize = 32.sp, fontWeight = FontWeight.Bold, fontFamily = ChalkTitleFont, color = p.ink)
            Text("of %,d kcal".format(goal), fontSize = 12.sp, color = p.mute)
            val left = goal - value.toInt()
            Text(
                if (left >= 0) "%,d left".format(left) else "%,d over".format(-left),
                fontSize = 12.sp, color = if (left >= 0) p.mute else FatColor,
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

