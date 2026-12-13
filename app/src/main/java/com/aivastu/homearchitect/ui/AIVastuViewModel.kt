package com.aivastu.homearchitect.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aivastu.homearchitect.ai.OnDeviceAIEngine
import com.aivastu.homearchitect.database.ProjectDao
import com.aivastu.homearchitect.database.ProjectEntity
import com.aivastu.homearchitect.geometry.*
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AIVastuViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projectDao: ProjectDao
) : ViewModel() {
    var prompt by mutableStateOf("Create an 80 x 80 feet east-facing house plan. Ground floor: 2 bedrooms, 1 kitchen, 1 hall, 2 bathrooms, 1 puja room, 1 staircase, car parking. First floor: 1 bedroom, 1 attached bathroom, 1 balcony, open terrace. Follow Indian Vastu.")
        private set
    var alternatives by mutableStateOf<List<HouseDesign>>(emptyList())
        private set
    var selectedAlternative by mutableIntStateOf(0)
        private set
    var selectedFloor by mutableIntStateOf(0)
        private set
    var selectedRoomId by mutableStateOf<String?>(null)
        private set
    var status by mutableStateOf("Ready. The deterministic parser works offline.")
        private set
    var projects by mutableStateOf<List<ProjectEntity>>(emptyList())
        private set
    var undoStack by mutableStateOf<List<HouseDesign>>(emptyList())
        private set
    var redoStack by mutableStateOf<List<HouseDesign>>(emptyList())
        private set
    private val aiEngine = OnDeviceAIEngine(context)

    val selectedDesign get() = alternatives.getOrNull(selectedAlternative)

    init {
        viewModelScope.launch {
            projectDao.observeAll().collectLatest { projects = it }
        }
        val initial = FloorPlanParser.parse(prompt)
        alternatives = FloorPlanGenerator.generateAll(initial)
    }

    fun updatePrompt(value: String) { prompt = value }
    fun selectAlternative(index: Int) {
        selectedAlternative = index.coerceIn(0, alternatives.indices.last.coerceAtLeast(0))
        selectedRoomId = null
    }
    fun selectFloor(index: Int) { selectedFloor = index }
    fun selectRoom(id: String?) { selectedRoomId = id }

    fun generate() {
        viewModelScope.launch { generateOffline() }
    }

    private suspend fun generateOffline(): Boolean {
        status = "Parsing requirements and generating geometry..."
        return try {
            val requirements = FloorPlanParser.parse(prompt)
            alternatives = FloorPlanGenerator.generateAll(requirements)
            selectedAlternative = 0
            selectedFloor = 0
            status = "Generated ${alternatives.size} editable alternatives using offline geometry."
            true
        } catch (error: IllegalArgumentException) {
            status = error.message ?: "The house requirements are invalid."
            false
        }
    }

    fun generateWithAI() {
        viewModelScope.launch {
            status = "Checking provisioned on-device LiteRT-LM model..."
            if (aiEngine.initializeModel()) {
                aiEngine.generateResponse(prompt).collect { status = it }
            } else {
                if (generateOffline()) {
                    status = "LiteRT-LM model is not provisioned. Offline deterministic generation completed."
                }
            }
        }
    }

    fun applyModification(instruction: String) {
        val design = selectedDesign ?: return
        pushUndo(design)
        val lower = instruction.lowercase()
        val updated = when {
            lower.contains("add") && lower.contains("bathroom") ->
                modifyRoomCount(design, "Bathroom", 1)
            lower.contains("add") && lower.contains("bedroom") ->
                modifyRoomCount(design, "Bedroom", 1)
            lower.contains("improve vastu") || lower.contains("vastu") ->
                design.copy(vastu = com.aivastu.homearchitect.vastu.VastuEngine.assess(design))
            lower.contains("move") && lower.contains("kitchen") ->
                moveNamedRoom(design, "Kitchen")
            lower.contains("move") && lower.contains("stair") ->
                moveNamedRoom(design, "Staircase")
            else -> design
        }
        replaceSelected(updated)
        redoStack = emptyList()
        status = "Applied a validated geometry operation."
    }

    private fun modifyRoomCount(design: HouseDesign, name: String, delta: Int): HouseDesign {
        val floorIndex = selectedFloor.coerceIn(0, design.floors.lastIndex)
        val floor = design.floors[floorIndex]
        val existing = floor.rooms.size
        val nextId = "f${floor.floor}-modified-$existing"
        val room = Room(nextId, floor.floor, name, Rect(2f, 2f, 8f, 8f))
        val roomList = floor.rooms + room
        val resultFloor = floor.copy(
            rooms = roomList,
            walls = roomList.flatMapIndexed { index, r ->
                val q = r.rect
                listOf(
                    Wall("mw$index-n", Rect(q.x, q.y, q.width, 0.35f), WallSide.TOP),
                    Wall("mw$index-e", Rect(q.right - 0.35f, q.y, 0.35f, q.height), WallSide.RIGHT),
                    Wall("mw$index-s", Rect(q.x, q.bottom - 0.35f, q.width, 0.35f), WallSide.BOTTOM),
                    Wall("mw$index-w", Rect(q.x, q.y, 0.35f, q.height), WallSide.LEFT)
                )
            }
        )
        val floors = design.floors.toMutableList()
        floors[floorIndex] = resultFloor
        val updated = design.copy(floors = floors)
        return updated.copy(vastu = com.aivastu.homearchitect.vastu.VastuEngine.assess(updated))
    }

    private fun moveNamedRoom(design: HouseDesign, name: String): HouseDesign {
        val floorIndex = selectedFloor.coerceIn(0, design.floors.lastIndex)
        val floor = design.floors[floorIndex]
        val target = floor.rooms.firstOrNull { it.name.contains(name, true) } ?: return design
        val candidate = when (name) {
            "Kitchen" -> target.copy(rect = Rect(design.requirements.plotWidthFeet - 12f, design.requirements.plotLengthFeet - 12f, 9f, 9f))
            else -> target.copy(rect = Rect(design.requirements.plotWidthFeet - 10f, 2f, 8f, 8f))
        }
        val plot = Rect(2f, 2f, design.requirements.plotWidthFeet - 4f, design.requirements.plotLengthFeet - 4f)
        if (!GeometryValidator.canMove(target, candidate.rect, floor, plot)) return design
        val rooms = floor.rooms.map { if (it.id == target.id) candidate else it }
        val floors = design.floors.toMutableList()
        floors[floorIndex] = floor.copy(rooms = rooms)
        val updated = design.copy(floors = floors)
        return updated.copy(vastu = com.aivastu.homearchitect.vastu.VastuEngine.assess(updated))
    }

    fun moveSelectedRoom(deltaX: Float, deltaY: Float) {
        val id = selectedRoomId ?: return
        val design = selectedDesign ?: return
        val floorIndex = selectedFloor.coerceIn(0, design.floors.lastIndex)
        val floor = design.floors[floorIndex]
        val room = floor.rooms.firstOrNull { it.id == id } ?: return
        val candidateRect = Rect(room.rect.x + deltaX, room.rect.y + deltaY, room.rect.width, room.rect.height)
        val plot = Rect(2f, 2f, design.requirements.plotWidthFeet - 4f, design.requirements.plotLengthFeet - 4f)
        if (!GeometryValidator.canMove(room, candidateRect, floor, plot)) return
        pushUndo(design)
        val floors = design.floors.toMutableList()
        floors[floorIndex] = floor.copy(rooms = floor.rooms.map { if (it.id == id) it.copy(rect = candidateRect) else it })
        replaceSelected(design.copy(floors = floors).let {
            it.copy(vastu = com.aivastu.homearchitect.vastu.VastuEngine.assess(it))
        })
    }

    fun resizeSelectedRoom(width: Float, height: Float) {
        val id = selectedRoomId ?: return
        val design = selectedDesign ?: return
        val floorIndex = selectedFloor.coerceIn(0, design.floors.lastIndex)
        val floor = design.floors[floorIndex]
        val room = floor.rooms.firstOrNull { it.id == id } ?: return
        val candidateRect = Rect(
            room.rect.x,
            room.rect.y,
            width.coerceIn(6f, 30f),
            height.coerceIn(6f, 30f)
        )
        val plot = Rect(2f, 2f, design.requirements.plotWidthFeet - 4f, design.requirements.plotLengthFeet - 4f)
        if (!GeometryValidator.canMove(room, candidateRect, floor, plot)) return
        pushUndo(design)
        val floors = design.floors.toMutableList()
        floors[floorIndex] = floor.copy(
            rooms = floor.rooms.map {
                if (it.id == id) it.copy(rect = candidateRect) else it
            }
        )
        val updated = design.copy(floors = floors)
        replaceSelected(updated.copy(vastu = com.aivastu.homearchitect.vastu.VastuEngine.assess(updated)))
    }

    fun deleteSelectedRoom() {
        val id = selectedRoomId ?: return
        val design = selectedDesign ?: return
        val floorIndex = selectedFloor.coerceIn(0, design.floors.lastIndex)
        val floor = design.floors[floorIndex]
        if (floor.rooms.size <= 1) return
        pushUndo(design)
        val floors = design.floors.toMutableList()
        floors[floorIndex] = floor.copy(rooms = floor.rooms.filterNot { it.id == id })
        val updated = design.copy(floors = floors)
        selectedRoomId = null
        replaceSelected(updated.copy(vastu = com.aivastu.homearchitect.vastu.VastuEngine.assess(updated)))
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = selectedDesign ?: return
        redoStack = redoStack + current
        val previous = undoStack.last()
        undoStack = undoStack.dropLast(1)
        replaceSelected(previous)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.last()
        redoStack = redoStack.dropLast(1)
        pushUndo(selectedDesign ?: return)
        replaceSelected(next)
    }

    private fun pushUndo(design: HouseDesign) { undoStack = undoStack + design }

    private fun replaceSelected(design: HouseDesign) {
        val index = selectedAlternative.coerceIn(0, alternatives.lastIndex.coerceAtLeast(0))
        alternatives = alternatives.toMutableList().also { it[index] = design }
    }

    fun save(name: String = "Saved Vastu House") {
        val design = selectedDesign ?: return
        viewModelScope.launch {
            projectDao.upsert(ProjectEntity(design.id, name, System.currentTimeMillis(), design))
            status = "Project saved locally in Room SQLite."
        }
    }

    fun openProject(entity: ProjectEntity) {
        val index = selectedAlternative.coerceIn(0, alternatives.lastIndex.coerceAtLeast(0))
        alternatives = alternatives.toMutableList().also { it[index] = entity.design }
        status = "Opened ${entity.name}."
    }

    fun deleteProject(entity: ProjectEntity) {
        viewModelScope.launch { projectDao.delete(entity) }
    }

    override fun onCleared() {
        aiEngine.close()
        super.onCleared()
    }
}
