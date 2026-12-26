package app.macrolog

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.window.layout.WindowInfoTracker
import app.macrolog.data.AppUpdater
import app.macrolog.data.Reminders
import app.macrolog.data.UpdateState
import app.macrolog.ui.CarbsColor
import app.macrolog.ui.FoldInfo
import app.macrolog.ui.HomeScreen
import app.macrolog.ui.LocalFold
import app.macrolog.ui.LocalPalette
import app.macrolog.ui.LogMealScreen
import app.macrolog.ui.MacroTheme
import app.macrolog.ui.OnboardingScreen
import app.macrolog.ui.SettingsScreen
import app.macrolog.ui.TrendsScreen
import app.macrolog.ui.chalkboard
import app.macrolog.ui.isWide
import app.macrolog.ui.toFoldInfo
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** Set when a reminder is tapped: "log" opens logging, "checkin" opens Trends. */
    private val openTarget = mutableStateOf<String?>(null)

    /** Hinge position on foldables, kept current as the phone folds and unfolds. */
    private val fold = mutableStateOf(FoldInfo())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) openTarget.value = intent?.getStringExtra(Reminders.EXTRA_OPEN)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                WindowInfoTracker.getOrCreate(this@MainActivity).windowLayoutInfo(this@MainActivity)
                    .collect { fold.value = it.toFoldInfo() }
            }
        }
        setContent {
            CompositionLocalProvider(LocalFold provides fold.value) { App(openTarget) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(Reminders.EXTRA_OPEN)?.let { openTarget.value = it }
    }
}

private enum class AppTab { Today, Trends, Me }

@Composable
private fun App(openTarget: MutableState<String?>, vm: MacroViewModel = viewModel()) {
    var tab by rememberSaveable { mutableStateOf(AppTab.Today) }
    var logOpen by rememberSaveable { mutableStateOf(false) }
    var logStartMode by rememberSaveable { mutableStateOf<String?>(null) }
    val meals by vm.meals.collectAsStateWithLifecycle()
    val loaded by vm.loadedSettings.collectAsStateWithLifecycle()
    var setupDone by rememberSaveable { mutableStateOf(false) }
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var updateDismissed by rememberSaveable { mutableStateOf(false) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(openTarget.value) {
        when (openTarget.value) {
            "log" -> { vm.startNewMeal(); logStartMode = null; logOpen = true }
            "camera" -> { vm.startNewMeal(); logStartMode = "camera"; logOpen = true }
            "scan" -> { vm.startNewMeal(); logStartMode = "scan"; logOpen = true }
            "checkin" -> { logOpen = false; tab = AppTab.Trends }
        }
        openTarget.value = null
    }

    LaunchedEffect(loaded?.onboarded) {
        if (loaded?.onboarded == true && updateState == UpdateState.Idle) {
            val res = AppUpdater.checkForUpdate(ctx)
            if (res is UpdateState.Available) updateState = res
        }
    }

    val current = loaded
    MacroTheme(
        themeId = current?.themeId ?: "classic",
        oledBlack = current?.oledBlack ?: false,
        figureStyle = current?.figureStyle ?: "lifter",
    ) {
        val p = LocalPalette.current
        if (current == null) {
            Box(Modifier.fillMaxSize().chalkboard(p))
            return@MacroTheme
        }
        if (!current.onboarded && !setupDone) {
            Box(Modifier.fillMaxSize().chalkboard(p)) {
                OnboardingScreen(vm) { setupDone = true }
            }
            return@MacroTheme
        }
        AppShell(
            vm = vm,
            meals = meals,
            tab = tab,
            onTab = { tab = it },
            logOpen = logOpen,
            logStartMode = logStartMode,
            onOpenLog = { mode -> vm.startNewMeal(); logStartMode = mode; logOpen = true },
            onEditMeal = { vm.startEdit(it); logStartMode = null; logOpen = true },
            onCloseLog = { logStartMode = null; logOpen = false },
            updateState = updateState,
            onUpdateState = { updateState = it },
            updateDismissed = updateDismissed,
            onDismissUpdate = { updateDismissed = true },
            ctx = ctx,
            scope = scope,
        )
    }
}

@Composable
private fun AppShell(
    vm: MacroViewModel,
    meals: List<app.macrolog.data.Meal>,
    tab: AppTab,
    onTab: (AppTab) -> Unit,
    logOpen: Boolean,
    logStartMode: String?,
    onOpenLog: (String?) -> Unit,
    onEditMeal: (app.macrolog.data.Meal) -> Unit,
    onCloseLog: () -> Unit,
    updateState: UpdateState,
    onUpdateState: (UpdateState) -> Unit,
    updateDismissed: Boolean,
    onDismissUpdate: () -> Unit,
    ctx: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    val p = LocalPalette.current

    BackHandler(enabled = logOpen || tab != AppTab.Today) {
        if (logOpen) {
            vm.discardMeal()
            onCloseLog()
        } else {
            onTab(AppTab.Today)
        }
    }

    Box(Modifier.fillMaxSize().chalkboard(p)) {
        if (logOpen) {
            LogMealScreen(
                vm,
                mealNumber = meals.count { it.date == vm.mealDate.toString() } + 1,
                startMode = logStartMode,
                onClose = onCloseLog,
            )
        } else {
            val wide = isWide()
            val updateBanner: @Composable () -> Unit = {
                if (!updateDismissed) {
                    val st = updateState
                    if (st is UpdateState.Available || st is UpdateState.Downloading || st is UpdateState.Ready) {
                        Row(
                            Modifier.fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(p.panel)
                                .border(1.5.dp, p.carbs, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            when (st) {
                                is UpdateState.Available -> {
                                    Column(Modifier.weight(1f)) {
                                        Text("Update v${st.release.version} ready", color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        val note = st.release.notes.lineSequence().firstOrNull { it.isNotBlank() }?.take(72)
                                        if (!note.isNullOrBlank()) {
                                            Text(note, color = p.mute, fontSize = 12.sp, maxLines = 1)
                                        }
                                    }
                                    Text(
                                        "Later", color = p.mute, fontSize = 13.sp,
                                        modifier = Modifier.clickable { onDismissUpdate() }.padding(horizontal = 4.dp),
                                    )
                                    Box(
                                        Modifier.clip(RoundedCornerShape(99.dp)).background(p.btn)
                                            .clickable {
                                                onUpdateState(UpdateState.Downloading(st.release, 0))
                                                scope.launch {
                                                    val dl = AppUpdater.downloadApk(ctx, st.release) { pct ->
                                                        onUpdateState(UpdateState.Downloading(st.release, pct))
                                                    }
                                                    dl.onSuccess { apk ->
                                                        onUpdateState(UpdateState.Ready(apk, st.release))
                                                        AppUpdater.installApk(ctx, apk)?.let { vm.message = it }
                                                    }.onFailure { err ->
                                                        vm.message = err.message ?: "Update download failed."
                                                        onDismissUpdate()
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 5.dp),
                                    ) { Text("Update", color = p.btnInk, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                                }
                                is UpdateState.Downloading -> {
                                    Text("Downloading v${st.release.version}… ${st.progress}%", color = p.carbs, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                }
                                is UpdateState.Ready -> {
                                    Text("v${st.release.version} downloaded", color = p.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    Box(
                                        Modifier.clip(RoundedCornerShape(99.dp)).background(p.btn)
                                            .clickable { AppUpdater.installApk(ctx, st.apk)?.let { vm.message = it } }
                                            .padding(horizontal = 12.dp, vertical = 5.dp),
                                    ) { Text("Install", color = p.btnInk, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                                }
                                else -> {}
                            }
                        }
                    }
                }
            }
            val bannerVisible = !updateDismissed && (
                updateState is UpdateState.Available ||
                    updateState is UpdateState.Downloading ||
                    updateState is UpdateState.Ready
                )
            val tabContent: @Composable (Modifier) -> Unit = { m ->
                Column(m) {
                    updateBanner()
                    Box(
                        Modifier.weight(1f).fillMaxWidth()
                            .then(if (bannerVisible) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)
                    ) {
                        when (tab) {
                            AppTab.Today -> HomeScreen(
                                vm,
                                onLogMeal = { onOpenLog(null) },
                                onLogMode = { mode -> onOpenLog(mode) },
                                onEditMeal = onEditMeal,
                                onTrends = { onTab(AppTab.Trends) },
                                onSettings = { onTab(AppTab.Me) },
                            )
                            AppTab.Trends -> TrendsScreen(
                                vm,
                                onBack = { onTab(AppTab.Today) },
                                onOpenDay = { vm.goToDay(it); onTab(AppTab.Today) },
                            )
                            AppTab.Me -> SettingsScreen(
                                vm,
                                onBack = { onTab(AppTab.Today) },
                            )
                        }
                    }
                }
            }

            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    // NavigationRail on unfolded / wide screens
                    Row(Modifier.fillMaxHeight()) {
                        Column(
                            Modifier.width(76.dp).fillMaxHeight().background(p.panel)
                                .statusBarsPadding().navigationBarsPadding().padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TabNavItem("Today", Icons.Outlined.Today, tab == AppTab.Today) { onTab(AppTab.Today) }
                                TabNavItem("Trends", Icons.Outlined.BarChart, tab == AppTab.Trends) { onTab(AppTab.Trends) }
                                TabNavItem("Me", Icons.Outlined.Person, tab == AppTab.Me) { onTab(AppTab.Me) }
                            }
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).background(p.btn)
                                    .clickable { onOpenLog(null) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Add, "Add meal", tint = p.btnInk, modifier = Modifier.size(26.dp))
                            }
                        }
                        Box(Modifier.width(1.dp).fillMaxHeight().background(p.line))
                    }
                    tabContent(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    tabContent(Modifier.weight(1f).fillMaxWidth())
                    Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                    Row(
                        Modifier.fillMaxWidth().background(p.panel).navigationBarsPadding().height(68.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TabNavItem("Today", Icons.Outlined.Today, tab == AppTab.Today, Modifier.weight(1f)) { onTab(AppTab.Today) }
                        TabNavItem("Trends", Icons.Outlined.BarChart, tab == AppTab.Trends, Modifier.weight(1f)) { onTab(AppTab.Trends) }
                        TabNavItem("Me", Icons.Outlined.Person, tab == AppTab.Me, Modifier.weight(1f)) { onTab(AppTab.Me) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    val tint = if (selected) p.carbs else p.mute
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 6.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.width(24.dp).height(3.dp).clip(RoundedCornerShape(99.dp))
                .background(if (selected) p.carbs else Color.Transparent)
        )
        Spacer(Modifier.height(4.dp))
        Icon(icon, label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            color = tint,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
