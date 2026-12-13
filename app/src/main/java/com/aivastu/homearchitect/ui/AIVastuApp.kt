package com.aivastu.homearchitect.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aivastu.homearchitect.export.ExportManager
import com.aivastu.homearchitect.geometry.FloorLayout
import com.aivastu.homearchitect.geometry.HouseDesign
import com.aivastu.homearchitect.geometry.Room

private enum class AppScreen { CREATE, EDITOR, VIEWER3D, VASTU, SAVED, EXPORT }

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AIVastuApp(viewModel: AIVastuViewModel = hiltViewModel()) {
    var screen by remember { mutableStateOf(AppScreen.CREATE) }
    val design = viewModel.selectedDesign

    MaterialTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("AI Vastu Architect") },
                    actions = {
                        IconButton(onClick = viewModel::undo) { Icon(Icons.Default.Undo, "Undo") }
                        IconButton(onClick = viewModel::redo) { Icon(Icons.Default.Redo, "Redo") }
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = screen == AppScreen.CREATE,
                        onClick = { screen = AppScreen.CREATE },
                        icon = { Icon(Icons.Default.AutoAwesome, null) },
                        label = { Text("Create") }
                    )
                    NavigationBarItem(
                        selected = screen == AppScreen.EDITOR,
                        onClick = { screen = AppScreen.EDITOR },
                        icon = { Icon(Icons.Default.Edit, null) },
                        label = { Text("2D") }
                    )
                    NavigationBarItem(
                        selected = screen == AppScreen.VIEWER3D,
                        onClick = { screen = AppScreen.VIEWER3D },
                        icon = { Icon(Icons.Default.ViewInAr, null) },
                        label = { Text("3D") }
                    )
                    NavigationBarItem(
                        selected = screen == AppScreen.VASTU,
                        onClick = { screen = AppScreen.VASTU },
                        icon = { Icon(Icons.Default.Explore, null) },
                        label = { Text("Vastu") }
                    )
                    NavigationBarItem(
                        selected = screen == AppScreen.SAVED,
                        onClick = { screen = AppScreen.SAVED },
                        icon = { Icon(Icons.Default.Folder, null) },
                        label = { Text("Saved") }
                    )
                    NavigationBarItem(
                        selected = screen == AppScreen.EXPORT,
                        onClick = { screen = AppScreen.EXPORT },
                        icon = { Icon(Icons.Default.IosShare, null) },
                        label = { Text("Export") }
                    )
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (screen) {
                    AppScreen.CREATE -> CreateScreen(viewModel) {
                        screen = AppScreen.EDITOR
                    }
                    AppScreen.EDITOR -> EditorScreen(viewModel)
                    AppScreen.VIEWER3D -> Viewer3dScreen(viewModel)
                    AppScreen.VASTU -> VastuScreen(viewModel)
                    AppScreen.SAVED -> SavedScreen(viewModel)
                    AppScreen.EXPORT -> ExportScreen(viewModel)
                }
            }
        }
    }
}

@Composable
private fun CreateScreen(viewModel: AIVastuViewModel, onGenerated: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = viewModel.prompt,
                onValueChange = viewModel::updatePrompt,
                modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
                label = { Text("Describe the house") },
                supportingText = { Text(viewModel.status) }
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.generate(); onGenerated() }, modifier = Modifier.weight(1f)) {
                    Text("Generate offline")
                }
                OutlinedButton(onClick = viewModel::generateWithAI, modifier = Modifier.weight(1f)) {
                    Text("Try LiteRT-LM")
                }
            }
        }
        item {
            Text("Design alternatives", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(viewModel.alternatives) { index, design ->
                    AlternativeCard(design, viewModel.selectedAlternative == index) {
                        viewModel.selectAlternative(index)
                        onGenerated()
                    }
                }
            }
        }
        item {
            var modification by remember { mutableStateOf("") }
            OutlinedTextField(
                value = modification,
                onValueChange = { modification = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Natural-language modification") }
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = { viewModel.applyModification(modification) }, modifier = Modifier.fillMaxWidth()) {
                Text("Apply validated edit")
            }
        }
    }
}

@Composable
private fun AlternativeCard(design: HouseDesign, selected: Boolean, onSelect: () -> Unit) {
    ElevatedCard(
        onClick = onSelect,
        modifier = Modifier.width(220.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(design.title, fontWeight = FontWeight.Bold)
            Text("${design.requirements.plotWidthFeet.toInt()} x ${design.requirements.plotLengthFeet.toInt()} ft")
            Text("${design.floors.size} floor(s)")
            Text("Vastu ${design.vastu.score}/100")
            Text("${design.totalBuiltUpArea.toInt()} sq ft built")
        }
    }
}

@Composable
private fun RoomEditControls(room: Room, onResize: (Float, Float) -> Unit) {
    var width by remember(room.id) { mutableFloatStateOf(room.rect.width) }
    var height by remember(room.id) { mutableFloatStateOf(room.rect.height) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text("Width ${width.toInt()} ft")
            Slider(
                value = width,
                onValueChange = { width = it },
                onValueChangeFinished = { onResize(width, height) },
                valueRange = 6f..30f
            )
        }
        Column(Modifier.weight(1f)) {
            Text("Height ${height.toInt()} ft")
            Slider(
                value = height,
                onValueChange = { height = it },
                onValueChangeFinished = { onResize(width, height) },
                valueRange = 6f..30f
            )
        }
    }
}

@Composable
private fun EditorScreen(viewModel: AIVastuViewModel) {
    val design = viewModel.selectedDesign ?: return
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            design.floors.forEachIndexed { index, floor ->
                FilterChip(
                    selected = viewModel.selectedFloor == index,
                    onClick = { viewModel.selectFloor(index) },
                    label = { Text(floor.name) }
                )
            }
        }
        val layout = design.floors.getOrNull(viewModel.selectedFloor) ?: return
        Text("${layout.rooms.size} rooms • ${layout.builtUpArea.toInt()} sq ft • Drag to move")
        val selectedRoom = layout.rooms.firstOrNull { it.id == viewModel.selectedRoomId }
        if (selectedRoom != null) {
            RoomEditControls(selectedRoom) { width, height ->
                viewModel.resizeSelectedRoom(width, height)
            }
            TextButton(onClick = viewModel::deleteSelectedRoom) {
                Icon(Icons.Default.Delete, null)
                Spacer(Modifier.width(4.dp))
                Text("Remove selected room")
            }
        }
        Card(modifier = Modifier.fillMaxWidth().weight(1f)) {
            FloorCanvas(
                design = design,
                layout = layout,
                selectedId = viewModel.selectedRoomId,
                viewModel = viewModel,
                onSelected = { id -> viewModel.selectRoom(id) }
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            tonalElevation = 2.dp,
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(viewModel.status)
                Button(onClick = { viewModel.save() }) { Text("Save") }
            }
        }
    }
}

@Composable
private fun FloorCanvas(
    design: HouseDesign,
    layout: FloorLayout,
    selectedId: String?,
    viewModel: AIVastuViewModel,
    onSelected: (String?) -> Unit
) {
    Canvas(
        modifier = Modifier.fillMaxSize()
            .pointerInput(layout.floor) {
                detectTapGestures { offset ->
                    val scale = (size.width - 40f) / design.requirements.plotWidthFeet
                    val found = layout.rooms.firstOrNull {
                        val r = it.rect
                        val x = 20f + r.x * scale
                        val y = 20f + r.y * scale
                        offset.x in x..(x + r.width * scale) && offset.y in y..(y + r.height * scale)
                    }
                    onSelected(found?.id)
                }
            }
            .pointerInput(layout.floor, selectedId) {
                detectDragGestures { _, drag ->
                    val scale = (size.width - 40f) / design.requirements.plotWidthFeet
                    viewModel.moveSelectedRoom(drag.x / scale, drag.y / scale)
                }
            }
    ) {
        val scale = (size.width - 40f) / design.requirements.plotWidthFeet
        drawGrid(scale, size.width, size.height)
        layout.rooms.forEach { room ->
            val r = room.rect
            val left = 20f + r.x * scale
            val top = 20f + r.y * scale
            val width = r.width * scale
            val height = r.height * scale
            val fill = roomColor(room.name)
            drawRect(fill.copy(alpha = 0.75f), Offset(left, top), Size(width, height))
            drawRect(
                if (room.id == selectedId) Color(0xFFFF9800) else Color.DarkGray,
                Offset(left, top),
                Size(width, height),
                style = Stroke(if (room.id == selectedId) 5f else 2f)
            )
            drawContext.canvas.nativeCanvas.apply {
                val paint = android.graphics.Paint().apply {
                    color = android.graphics.Color.BLACK
                    textSize = 26f
                    isFakeBoldText = true
                }
                drawText(room.name, left + 8f, top + 28f, paint)
                paint.isFakeBoldText = false
                paint.textSize = 20f
                drawText("${r.width.toInt()} x ${r.height.toInt()} ft", left + 8f, top + 52f, paint)
            }
        }
        layout.stairs.forEach { stair ->
            val r = stair.rect
            val left = 20f + r.x * scale
            val top = 20f + r.y * scale
            drawRect(Color(0xFF8D6E63).copy(alpha = 0.7f), Offset(left, top), Size(r.width * scale, r.height * scale), style = Stroke(3f))
        }
    }
}

private fun DrawScope.drawGrid(scale: Float, width: Float, height: Float) {
    val grid = scale
    var x = 20f
    while (x < width) {
        drawLine(Color(0x22000000), Offset(x, 20f), Offset(x, height - 20f), 1f)
        x += grid
    }
}

private fun roomColor(name: String): Color = when {
    name.contains("bedroom", true) -> Color(0xFF90CAF9)
    name.contains("kitchen", true) -> Color(0xFFFFCC80)
    name.contains("bath", true) -> Color(0xFF80CBC4)
    name.contains("puja", true) -> Color(0xFFFFE082)
    name.contains("hall", true) -> Color(0xFFCE93D8)
    name.contains("terrace", true) -> Color(0xFFB0BEC5)
    else -> Color(0xFFD7CCC8)
}

@Composable
private fun Viewer3dScreen(viewModel: AIVastuViewModel) {
    val design = viewModel.selectedDesign ?: return
    val layout = design.floors.getOrNull(viewModel.selectedFloor) ?: return
    var angle by remember { mutableFloatStateOf(18f) }
    var floorHeight by remember { mutableFloatStateOf(1f) }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Rotation")
            Slider(value = angle, onValueChange = { angle = it }, valueRange = -45f..45f, modifier = Modifier.weight(1f))
            Text("Height")
            Slider(value = floorHeight, onValueChange = { floorHeight = it }, valueRange = 0.5f..2f, modifier = Modifier.width(120.dp))
        }
        Card(Modifier.fillMaxSize()) {
            Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
                detectDragGestures { _, drag -> angle += drag.x / 5f }
            }) {
                val scale = size.width / design.requirements.plotWidthFeet
                val baseY = size.height * 0.72f
                val cos = kotlin.math.cos(Math.toRadians(angle.toDouble())).toFloat()
                val sin = kotlin.math.sin(Math.toRadians(angle.toDouble())).toFloat()
                layout.rooms.forEachIndexed { index, room ->
                    val r = room.rect
                    val cx = r.x * scale
                    val cy = r.y * scale
                    val w = r.width * scale
                    val h = r.height * scale
                    val z = floorHeight * 38f
                    fun project(x: Float, y: Float, dz: Float): Offset {
                        val rx = x * cos - y * sin
                        val ry = x * sin + y * cos
                        return Offset(size.width / 2f + rx, baseY + ry * 0.45f - dz)
                    }
                    val p1 = project(cx, cy, z)
                    val p2 = project(cx + w, cy, z)
                    val p3 = project(cx + w, cy + h, z)
                    val p4 = project(cx, cy + h, z)
                    val path = Path().apply { moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); lineTo(p4.x, p4.y); close() }
                    drawPath(path, roomColor(room.name).copy(alpha = 0.9f))
                    drawPath(path, Color.DarkGray, style = Stroke(3f))
                }
            }
        }
    }
}

@Composable
private fun VastuScreen(viewModel: AIVastuViewModel) {
    val design = viewModel.selectedDesign ?: return
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Traditional Vastu assessment", style = MaterialTheme.typography.titleLarge)
                    Text("Score: ${design.vastu.score}/100", fontWeight = FontWeight.Bold)
                    Text("This is a configurable design preference, not a scientific or regulatory certification.")
                }
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(220.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = size.minDimension * 0.38f
                drawCircle(Color(0xFFE8F5E9), radius, Offset(cx, cy))
                drawCircle(Color.DarkGray, radius, Offset(cx, cy), style = Stroke(3f))
                drawLine(Color.DarkGray, Offset(cx, cy - radius), Offset(cx, cy + radius), 2f)
                drawLine(Color.DarkGray, Offset(cx - radius, cy), Offset(cx + radius, cy), 2f)
            }
        }
        itemsIndexed(design.vastu.findings) { _, finding ->
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(finding.roomName, fontWeight = FontWeight.Bold)
                    Text(finding.message)
                    Text("Preferred: ${finding.preferredDirections.joinToString { it.name }}")
                }
            }
        }
    }
}

@Composable
private fun SavedScreen(viewModel: AIVastuViewModel) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(viewModel.projects) { _, project ->
            ElevatedCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(project.name, fontWeight = FontWeight.Bold)
                        Text("${project.design.requirements.plotWidthFeet.toInt()} x ${project.design.requirements.plotLengthFeet.toInt()} ft")
                    }
                    IconButton(onClick = { viewModel.openProject(project) }) { Icon(Icons.Default.OpenInNew, "Open") }
                    IconButton(onClick = { viewModel.deleteProject(project) }) { Icon(Icons.Default.Delete, "Delete") }
                }
            }
        }
    }
}

@Composable
private fun ExportScreen(viewModel: AIVastuViewModel) {
    val context = LocalContext.current
    val design = viewModel.selectedDesign ?: return
    var result by remember { mutableStateOf("Exports are saved to device Downloads or Pictures.") }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(result)
            Button(onClick = { result = ExportManager.exportPng(context, design) ?: "PNG export failed" }) { Text("Export PNG") }
            Spacer(Modifier.height(8.dp))
            Button(onClick = { result = ExportManager.exportPdf(context, design) ?: "PDF export failed" }) { Text("Export PDF") }
            Spacer(Modifier.height(8.dp))
            Button(onClick = { result = ExportManager.exportJson(context, design) ?: "JSON export failed" }) { Text("Export JSON") }
            Spacer(Modifier.height(8.dp))
            Button(onClick = { result = ExportManager.exportSvg(context, design) ?: "SVG export failed" }) { Text("Export SVG") }
        }
    }
}
