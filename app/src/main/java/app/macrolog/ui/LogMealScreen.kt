package app.macrolog.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.filled.Star
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.macrolog.EstimateState
import app.macrolog.MEAL_TYPES
import app.macrolog.MacroViewModel
import app.macrolog.PORTIONS
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.US)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogMealScreen(vm: MacroViewModel, mealNumber: Int, startMode: String? = null, onClose: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val snack = remember { SnackbarHostState() }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val s by vm.settings.collectAsStateWithLifecycle()

    LaunchedEffect(vm.message) {
        val m = vm.message
        if (m != null && !m.endsWith("kcal") && !m.endsWith("updated")) { snack.showSnackbar(m); vm.message = null }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { uris ->
        if (uris.isNotEmpty()) vm.addPhotos(uris)
    }
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) cameraUri?.let { vm.addPhotos(listOf(it)) }
    }
    fun scanBarcode() {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
            .build()
        GmsBarcodeScanning.getClient(ctx, options).startScan()
            .addOnSuccessListener { code -> code.rawValue?.let(vm::addBarcode) }
            .addOnFailureListener { vm.message = "Couldn't open the barcode scanner." }
    }
    // Nutrition label: a photo that's read, then thrown away (it never becomes the meal's picture)
    var labelChooser by remember { mutableStateOf(false) }
    var labelUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val labelCamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) labelUri?.let(vm::readLabel)
    }
    val labelGallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(vm::readLabel)
    }
    fun scanLabel() { labelChooser = true }
    if (labelChooser) {
        AlertDialog(
            onDismissRequest = { labelChooser = false },
            containerColor = p.panel,
            title = { Text("Scan a nutrition label", fontFamily = ChalkTitleFont, fontWeight = FontWeight.Bold, color = p.ink) },
            text = { Text("Get the whole label in frame, straight on. Gemini AI reads the per-serving numbers and adds them as an item.", color = p.mute) },
            confirmButton = {
                PrimaryButton("Take photo") {
                    labelChooser = false
                    val dir = File(ctx.cacheDir, "camera").apply { mkdirs() }
                    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", File(dir, "label_${System.currentTimeMillis()}.jpg"))
                    labelUri = uri
                    runCatching { labelCamera.launch(uri) }
                        .onFailure { vm.message = "Couldn't open the camera on this device." }
                }
            },
            dismissButton = {
                GhostButton("Choose photo") {
                    labelChooser = false
                    labelGallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            },
        )
    }
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val spoken = res.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            vm.description = if (vm.description.isBlank()) spoken.take(500) else "${vm.description.trim()} $spoken".take(500)
        }
    }
    fun startVoiceInput() {
        val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Describe your meal")
        }
        runCatching { voiceLauncher.launch(intent) }
            .onFailure { vm.message = "Voice input isn't available on this device." }
    }
    fun pickPhotos() = gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    fun takePhoto() {
        val dir = File(ctx.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "shot_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        cameraUri = uri
        runCatching { camera.launch(uri) }
            .onFailure { vm.message = "Couldn't open the camera on this device." }
    }

    var startHandled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(startMode) {
        if (!startHandled && startMode != null) {
            startHandled = true
            when (startMode) {
                "camera" -> takePhoto()
                "scan" -> scanBarcode()
                "drink" -> vm.mealType = "Drink"
            }
        }
    }

    val topBar: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag(if (vm.editing != null) "Edit meal" else "Meal $mealNumber")
                Spacer(Modifier.weight(1f))
                vm.editing?.let { existing ->
                    GhostButton("Copy to today") {
                        vm.duplicateToToday(existing)
                        onClose()
                    }
                    Spacer(Modifier.width(8.dp))
                }
                IconButton(onClick = { vm.saveFavorite = !vm.saveFavorite }) {
                    Icon(
                        if (vm.saveFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        if (vm.saveFavorite) "Saved to favorites" else "Save to favorites",
                        tint = if (vm.saveFavorite) CarbsColor else p.mute,
                    )
                }
                Box(
                    Modifier.size(36.dp).clip(CircleShape).border(1.dp, p.line, CircleShape)
                        .clickable { vm.discardMeal(); onClose() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Close, "Close", tint = p.mute, modifier = Modifier.size(16.dp)) }
            }
    }
    val stageCard: @Composable (Dp?) -> Unit = { stageHeight ->
            SoftCard(padding = 12.dp) {
                Box(
                    Modifier.fillMaxWidth().then(if (stageHeight != null) Modifier.height(stageHeight) else Modifier.aspectRatio(1.15f)).clip(RoundedCornerShape(16.dp)).background(p.photo)
                        .clickable(enabled = vm.photos.isEmpty()) { pickPhotos() },
                    contentAlignment = Alignment.Center,
                ) {
                    val sel = vm.photos.getOrNull(vm.selectedPhoto)
                    if (sel != null) {
                        val drawn = vm.art[sel]
                        when {
                            drawn != null -> AsyncImage(model = drawn, contentDescription = "Illustration of your meal", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(8.dp).chalkGrain())
                            sel in vm.illustrating -> EmptyPlate(drawing = true)
                            else -> AsyncImage(model = sel, contentDescription = "Meal photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                        Text(
                            "${vm.selectedPhoto + 1} / ${vm.photos.size}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.align(Alignment.TopStart).padding(12.dp).clip(CircleShape)
                                .background(Color(0xBF141414)).padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    } else {
                        val kept = vm.standaloneArt
                        if (kept != null) {
                            AsyncImage(model = kept, contentDescription = "Chalk drawing of your meal", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(8.dp).chalkGrain())
                        } else {
                            EmptyPlate()
                        }
                    }
                    Row(Modifier.align(Alignment.TopEnd).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StagePill(onClick = { scanLabel() }) { Icon(Icons.AutoMirrored.Outlined.ReceiptLong, "Scan a nutrition label", tint = Color(0xFF151515), modifier = Modifier.size(16.dp)) }
                        StagePill(onClick = { scanBarcode() }) { Icon(Icons.Outlined.QrCodeScanner, "Scan a barcode", tint = Color(0xFF151515), modifier = Modifier.size(16.dp)) }
                        StagePill(onClick = { takePhoto() }) { Icon(Icons.Outlined.PhotoCamera, "Take photo", tint = Color(0xFF151515), modifier = Modifier.size(16.dp)) }
                        StagePill(onClick = { pickPhotos() }) { Text("+ Add Photo", color = Color(0xFF151515), fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                if (vm.photos.isNotEmpty()) {
                    Row(
                        Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        vm.photos.forEachIndexed { i, f ->
                            Box(Modifier.padding(top = 6.dp, start = 6.dp)) {
                                AsyncImage(
                                    model = vm.art[f] ?: f, contentDescription = "Photo ${i + 1}", contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)).background(p.photo)
                                        .then(if (vm.art[f] != null) Modifier.chalkGrain() else Modifier)
                                        .border(2.dp, if (i == vm.selectedPhoto) p.ink else Color.Transparent, RoundedCornerShape(12.dp))
                                        .clickable { vm.selectedPhoto = i },
                                )
                                Box(
                                    Modifier.offset((-7).dp, (-7).dp).size(22.dp).clip(CircleShape).background(DangerColor)
                                        .clickable { vm.removePhoto(i) },
                                    contentAlignment = Alignment.Center,
                                ) { Text("−", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                            }
                        }
                        if (vm.photos.size < 4) {
                            Box(
                                Modifier.padding(top = 6.dp).size(58.dp).clip(RoundedCornerShape(12.dp)).background(p.soft)
                                    .border(1.5.dp, p.line, RoundedCornerShape(12.dp)).clickable { pickPhotos() },
                                contentAlignment = Alignment.Center,
                            ) { Text("+", fontSize = 22.sp, color = p.mute) }
                        }
                    }
                }
            }
    }
    val detailsCard: @Composable () -> Unit = {
            SoftCard {
                Box(Modifier.horizontalScroll(rememberScrollState())) {
                    Segmented(MEAL_TYPES, vm.mealType, { it }) { vm.mealType = it }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(onClick = {
                        val d = vm.mealDate
                        DatePickerDialog(ctx, { _, y, m, day -> vm.mealDate = LocalDate.of(y, m + 1, day) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                    }) {
                        Icon(Icons.Outlined.CalendarToday, null, tint = p.ink, modifier = Modifier.size(15.dp))
                        Text(vm.mealDate.format(DATE_FMT), fontWeight = FontWeight.SemiBold, color = p.ink)
                    }
                    Pill(onClick = {
                        val t = vm.mealTime
                        TimePickerDialog(ctx, { _, h, m -> vm.mealTime = LocalTime.of(h, m) }, t.hour, t.minute, false).show()
                    }) {
                        Icon(Icons.Outlined.AccessTime, null, tint = p.ink, modifier = Modifier.size(15.dp))
                        Text(vm.mealTime.format(TIME_FMT), fontWeight = FontWeight.SemiBold, color = p.ink)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 14.dp), color = p.line)

                // description box, styled like the screenshot
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, p.line, RoundedCornerShape(16.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Meal description", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.ink, modifier = Modifier.weight(1f))
                        Tag("Optional")
                    }
                    Box {
                        if (vm.description.isEmpty()) {
                            Text("e.g. Ramen with greens, slices of beef and a boiled egg", color = p.mute, fontSize = 16.sp)
                        }
                        BasicTextField(
                            value = vm.description, onValueChange = { vm.description = it.take(500) },
                            textStyle = TextStyle(fontFamily = ChalkFont, fontSize = 16.sp, color = p.ink, lineHeight = 24.sp),
                            cursorBrush = SolidColor(p.ink),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
                        )
                    }
                    Text("QUICK CONTEXT", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.mute)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        s.contextTags.forEach { tag -> ContextChip(tag, tag in vm.contextTags) { vm.toggleTag(tag) } }
                    }
                    HorizontalDivider(color = p.line)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.clip(CircleShape).background(p.chip).padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.Image, null, tint = p.chipInk, modifier = Modifier.size(14.dp))
                            val n = vm.photos.size
                            Text(if (n == 0) "No photo" else "$n photo${if (n > 1) "s" else ""} attached", color = p.chipInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Pill(onClick = { startVoiceInput() }) {
                            Text("Speak", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                        }
                        Spacer(Modifier.weight(1f))
                        PrimaryButton(if (vm.estimate is EstimateState.Ready) "Re-estimate" else "Upload", enabled = vm.canEstimate) {
                            vm.runEstimate()
                            scope.launch { scroll.animateScrollTo(scroll.maxValue) }
                        }
                    }
                }
                if (vm.estimate == EstimateState.Idle) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Gemini AI estimates the macros from your photo and description. You can adjust everything before it's logged.",
                        fontSize = 13.sp, color = p.mute,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(top = 6.dp)) {
                        Text(
                            "Enter macros manually", fontSize = 16.sp, color = p.ink,
                            modifier = Modifier.clickable { vm.enterManually() }.padding(vertical = 6.dp),
                        )
                        Text(
                            if (vm.scanning) "Looking up…" else "Scan a barcode", fontSize = 16.sp, color = p.ink,
                            modifier = Modifier.clickable(enabled = !vm.scanning) { scanBarcode() }.padding(vertical = 6.dp),
                        )
                    }
                    Text(
                        if (vm.readingLabel) "Reading the label…" else "Scan a nutrition label", fontSize = 16.sp, color = p.ink,
                        modifier = Modifier.clickable(enabled = !vm.readingLabel) { scanLabel() }.padding(vertical = 6.dp),
                    )
                }
            }
    }
    val estimateSection: @Composable () -> Unit = {
            when (val e = vm.estimate) {
                EstimateState.Idle -> {}
                EstimateState.Loading -> SoftCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = p.ink, strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Estimating macros…", color = p.mute)
                    }
                }
                is EstimateState.Error -> SoftCard {
                    Text(e.message, color = p.ink)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GhostButton("Enter manually") { vm.enterManually() }
                        PrimaryButton("Try again") { vm.runEstimate() }
                    }
                }
                is EstimateState.Ready -> EstimateCard(vm, e, onScan = { scanBarcode() }, onLabel = { scanLabel() }) { vm.saveMeal(onClose) }
            }
    }
    val fold = LocalFold.current

    Scaffold(containerColor = Color.Transparent, snackbarHost = { SnackbarHost(snack) }) { pad ->
        val area = Modifier.fillMaxSize().padding(pad).imePadding()
        val hingeTop = fold.tabletopHingeTopPx
        when {
            // Tabletop: the meal picture fills the top half, the form scrolls in the bottom half.
            hingeTop != null -> TopBottom(
                area,
                top = { m ->
                    BoxWithConstraints(m.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        val h = (maxHeight - 64.dp).coerceAtLeast(120.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { topBar(); stageCard(h - 24.dp) }
                    }
                },
                bottom = { m ->
                    Column(
                        m.verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) { detailsCard(); estimateSection(); Spacer(Modifier.height(24.dp)) }
                },
            )
            // Unfolded / wide: the picture on the left, the form and estimate on the right (like the original design).
            isWide() -> TwoPane(
                area.padding(horizontal = 8.dp),
                leftWeight = 0.44f,
                left = { m ->
                    Column(
                        m.verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) { topBar(); stageCard(null) }
                },
                right = { m ->
                    Column(
                        m.verticalScroll(scroll).padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) { detailsCard(); estimateSection(); Spacer(Modifier.height(24.dp)) }
                },
            )
            else -> Column(
                area.verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                topBar(); stageCard(null); detailsCard(); estimateSection()
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    LaunchedEffect(vm.estimate) {
        if (vm.estimate is EstimateState.Ready) scroll.animateScrollTo(scroll.maxValue)
    }
}

@Composable
private fun StagePill(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(Color.White).clickable(onClick = onClick)
            .heightIn(min = 36.dp).padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun EmptyPlate(drawing: Boolean = false) {
    val p = LocalPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(120.dp)) {
            val c = Offset(size.width / 2, size.height / 2)
            drawCircle(Color.White.copy(alpha = .55f), size.minDimension / 2, c)
            drawCircle(p.photoInk.copy(alpha = .25f), size.minDimension / 2 * .74f, c, style = Stroke(2.dp.toPx()))
            if (!drawing) drawLine(p.photoInk.copy(alpha = .35f), Offset(size.width * .36f, size.height * .54f), Offset(size.width * .64f, size.height * .54f), 3.dp.toPx(), StrokeCap.Round)
        }
        if (drawing) CircularProgressIndicator(Modifier.size(28.dp), color = p.photoInk, strokeWidth = 2.5.dp)
        }
        Spacer(Modifier.height(10.dp))
        Text(if (drawing) "Drawing your meal…" else "Snap or add a photo of your meal", color = p.photoInk, fontSize = 14.sp)
    }
}

@Composable
private fun EstimateCard(vm: MacroViewModel, state: EstimateState.Ready, onScan: () -> Unit, onLabel: () -> Unit, onSave: () -> Unit) {
    val p = LocalPalette.current
    val t = vm.estimateTotals()
    SoftCard(padding = 20.dp) {
        Row(verticalAlignment = Alignment.Top) {
            BasicTextField(
                value = vm.mealName, onValueChange = { vm.mealName = it.take(80) }, singleLine = true,
                textStyle = TextStyle(fontFamily = ChalkTitleFont, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = p.ink),
                cursorBrush = SolidColor(p.ink), modifier = Modifier.weight(1f),
            )
            if (state.confidence.isNotBlank()) Tag("${state.confidence} confidence")
        }
        if (state.note.isNotBlank()) Text(state.note, color = p.mute, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TotalTile("Calories", "${t.kcal.roundToInt()}", p.ink, Modifier.weight(1f))
            TotalTile("Protein", "${t.protein.roundToInt()} g", ProteinColor, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TotalTile("Carbs", "${t.carbs.roundToInt()} g", CarbsColor, Modifier.weight(1f))
            TotalTile("Fat", "${t.fat.roundToInt()} g", FatColor, Modifier.weight(1f))
        }

        var itemsExpanded by rememberSaveable(vm.editing?.id) { mutableStateOf(vm.editing != null) }
        Row(
            Modifier.fillMaxWidth().clickable { itemsExpanded = !itemsExpanded }.padding(top = 18.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${vm.items.size} item${if (vm.items.size == 1) "" else "s"} · tap to ${if (itemsExpanded) "hide" else "check or edit"}",
                fontWeight = FontWeight.SemiBold,
                color = p.ink,
                modifier = Modifier.weight(1f),
            )
            Text(if (itemsExpanded) "Hide" else "Edit", fontSize = 13.sp, color = CarbsColor)
        }
        if (itemsExpanded) {
        vm.items.forEachIndexed { i, item ->
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = item.name, onValueChange = { item.name = it.take(80) }, singleLine = true,
                        textStyle = TextStyle(fontFamily = ChalkFont, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = p.ink),
                        cursorBrush = SolidColor(p.ink), modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { if (vm.items.size > 1) vm.items.removeAt(i) }) {
                        Icon(Icons.Filled.Close, "Remove ${item.name}", tint = p.mute, modifier = Modifier.size(16.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NumberBox("Grams", item.grams, Modifier.weight(1.1f)) { item.updateGrams(it) }
                    NumberBox("kcal", item.kcal, Modifier.weight(1.1f)) { item.kcal = it }
                    NumberBox("Protein", item.protein, Modifier.weight(1f)) { item.protein = it }
                    NumberBox("Carbs", item.carbs, Modifier.weight(1f)) { item.carbs = it }
                    NumberBox("Fat", item.fat, Modifier.weight(1f)) { item.fat = it }
                }
            }
            HorizontalDivider(color = p.line)
        }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Text(
                "+ Add item", color = p.mute, fontSize = 16.sp,
                modifier = Modifier.clickable {
                    itemsExpanded = true
                    vm.items.add(app.macrolog.EditItem.blank())
                }.padding(vertical = 12.dp),
            )
            Text(
                if (vm.scanning) "Looking up…" else "+ Barcode", color = p.mute, fontSize = 16.sp,
                modifier = Modifier.clickable(enabled = !vm.scanning) { onScan() }.padding(vertical = 12.dp),
            )
            Text(
                if (vm.readingLabel) "Reading…" else "+ Label", color = p.mute, fontSize = 16.sp,
                modifier = Modifier.clickable(enabled = !vm.readingLabel) { onLabel() }.padding(vertical = 12.dp),
            )
        }

        // Tweak with Gemini: adjust an existing meal in plain English without retaking the photo.
        var tweakInput by rememberSaveable(vm.editing?.id) { mutableStateOf("") }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = tweakInput,
                onValueChange = { tweakInput = it.take(140); if (vm.tweakError != null) vm.tweakError = null },
                placeholder = { Text("Tweak (e.g. only ate half, +2 tbsp ranch)", fontSize = 13.sp) },
                singleLine = true,
                enabled = !vm.tweaking,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (tweakInput.isNotBlank() && !vm.tweaking) CarbsColor else p.soft)
                    .clickable(enabled = tweakInput.isNotBlank() && !vm.tweaking) {
                        vm.tweakCurrentMeal(tweakInput) { tweakInput = "" }
                    }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (vm.tweaking) "…" else "Apply",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (tweakInput.isNotBlank() && !vm.tweaking) p.btnInk else p.mute,
                )
            }
        }
        vm.tweakError?.let { err ->
            Text(err, color = FatColor, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(12.dp))

        Text("Portion eaten", fontWeight = FontWeight.SemiBold, color = p.ink, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
        Segmented(PORTIONS, vm.portion, { if (it == 0.5) "½×" else "${it.toString().removeSuffix(".0")}×" }) { vm.portion = it }

        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            GhostButton("Discard") { vm.estimate = EstimateState.Idle; vm.items.clear() }
            Spacer(Modifier.weight(1f))
            PrimaryButton(if (vm.editing != null) "Save changes" else "Add to log", onClick = onSave)
        }
    }
}

@Composable
private fun TotalTile(label: String, value: String, color: Color, modifier: Modifier) {
    val p = LocalPalette.current
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(p.soft).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(color, 8.dp); Spacer(Modifier.width(6.dp))
            Text(label, fontSize = 13.sp, color = p.mute)
        }
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = p.ink)
    }
}
