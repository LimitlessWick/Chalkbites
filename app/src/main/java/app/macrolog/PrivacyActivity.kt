package app.macrolog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.macrolog.ui.LocalPalette
import app.macrolog.ui.MacroTheme
import app.macrolog.ui.PrimaryButton
import app.macrolog.ui.chalkboard
import app.macrolog.ui.ChalkTitleFont

/**
 * Health Connect requires every app that asks for health permissions to show how it uses the data.
 * It opens this screen from its permission dialog and from its settings.
 */
class PrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MacroTheme {
                val p = LocalPalette.current
                Column(
                    Modifier.fillMaxSize().chalkboard(p).safeDrawingPadding()
                        .verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("How Chalkbites uses Health Connect", fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = ChalkTitleFont, color = p.ink)
                    Text(
                        "Chalkbites only writes to Health Connect. When you log a meal, it adds a nutrition record with the meal's " +
                            "name, meal type, time, calories, protein, carbs and fat. Deleting the meal in Chalkbites removes that record.",
                        color = p.ink,
                    )
                    Text(
                        "Chalkbites doesn't read any health data, and nothing from Health Connect leaves your phone. " +
                            "Meal photos, nutrition labels, and descriptions are sent to Google's Gemini API only to estimate macros and draw the meal illustration.",
                        color = p.ink,
                    )
                    Text("You can turn access off at any time in Health Connect's settings.", color = p.mute)
                    PrimaryButton("Done") { finish() }
                }
            }
        }
    }
}
