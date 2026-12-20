package app.macrolog.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo

/**
 * Where a foldable's hinge is, in window pixels.
 * - Tabletop: half-folded with a horizontal hinge (phone standing like a laptop). Content splits top / bottom.
 * - Book: a vertical hinge that's half-folded or that physically separates two screens. Content splits left / right at it.
 * Fully open (flat) foldables have neither, and just get the wide two-pane layout.
 */
data class FoldInfo(
    val tabletopHingeTopPx: Int? = null,
    val tabletopHingeHeightPx: Int = 0,
    val bookHingeLeftPx: Int? = null,
    val bookHingeWidthPx: Int = 0,
)

fun WindowLayoutInfo.toFoldInfo(): FoldInfo {
    val f = displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull() ?: return FoldInfo()
    val half = f.state == FoldingFeature.State.HALF_OPENED
    return when {
        half && f.orientation == FoldingFeature.Orientation.HORIZONTAL ->
            FoldInfo(tabletopHingeTopPx = f.bounds.top, tabletopHingeHeightPx = f.bounds.height())
        (half || f.isSeparating) && f.orientation == FoldingFeature.Orientation.VERTICAL ->
            FoldInfo(bookHingeLeftPx = f.bounds.left, bookHingeWidthPx = f.bounds.width())
        else -> FoldInfo()
    }
}

val LocalFold = compositionLocalOf { FoldInfo() }

/** Wide enough for two panes: an unfolded foldable, a tablet, or a phone in landscape. */
@Composable
fun isWide(): Boolean = LocalConfiguration.current.screenWidthDp >= 600

/** Two side-by-side panes. On a book-posture foldable the split sits exactly on the hinge. */
@Composable
fun TwoPane(
    modifier: Modifier,
    leftWeight: Float = 0.45f,
    gap: Dp = 16.dp,
    left: @Composable (Modifier) -> Unit,
    right: @Composable (Modifier) -> Unit,
) {
    val fold = LocalFold.current
    val density = LocalDensity.current
    var rootX by remember { mutableFloatStateOf(0f) }
    Row(modifier.onGloballyPositioned { rootX = it.positionInWindow().x }) {
        val hinge = fold.bookHingeLeftPx
        if (hinge != null && hinge - rootX > 0) {
            with(density) {
                left(Modifier.width((hinge - rootX).toDp()).fillMaxHeight())
                Spacer(Modifier.width(fold.bookHingeWidthPx.toDp().coerceAtLeast(0.dp)))
            }
            right(Modifier.weight(1f).fillMaxHeight())
        } else {
            left(Modifier.weight(leftWeight).fillMaxHeight())
            Spacer(Modifier.width(gap))
            right(Modifier.weight(1f - leftWeight).fillMaxHeight())
        }
    }
}

/** Tabletop posture: the top half above the hinge, the bottom half below it. */
@Composable
fun TopBottom(
    modifier: Modifier,
    top: @Composable (Modifier) -> Unit,
    bottom: @Composable (Modifier) -> Unit,
) {
    val fold = LocalFold.current
    val density = LocalDensity.current
    var rootY by remember { mutableFloatStateOf(0f) }
    Column(modifier.onGloballyPositioned { rootY = it.positionInWindow().y }) {
        val hinge = fold.tabletopHingeTopPx
        if (hinge != null && hinge - rootY > 0) {
            with(density) {
                top(Modifier.height((hinge - rootY).toDp()).fillMaxWidth())
                Spacer(Modifier.height(fold.tabletopHingeHeightPx.toDp().coerceAtLeast(0.dp)))
            }
        } else {
            top(Modifier.weight(1f).fillMaxWidth())
        }
        bottom(Modifier.weight(1f).fillMaxWidth())
    }
}
