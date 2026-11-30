package com.example.world

import com.example.combat.AabbBox
import com.example.data.SurfaceId
import com.example.data.missions.DoorDef
import com.example.data.missions.LightingMode
import com.example.data.missions.MissionCategory
import com.example.data.missions.MissionData
import com.example.data.missions.PropPlacement
import com.example.data.missions.RoomDef
import com.example.data.missions.RuleModuleType
import com.example.data.missions.StairDef

data class HqStation(
    val id: String,
    val promptKey: String,
    val actionType: String, // BRIEFING, ARMORY, LOCKERS, ROSTER, RANGE_RESET
    val floor: Int,
    val x: Float,
    val z: Float,
    val operatorId: String = ""
)

data class RangeTarget(
    val id: String,
    val lane: Int,
    val x: Float,
    val z: Float,
    var hitDownTimer: Float = 0f,
    var hits: Int = 0
)

data class BuiltWorld(
    val mission: MissionData,
    val wallBoxes: List<AabbBox>,
    val floorBoxes: List<AabbBox>,
    val doors: List<DoorInteractable>,
    val navGrid: NavGrid,
    val portalCuller: RoomPortalCuller,
    val hqStations: List<HqStation>,
    val rangeTargets: List<RangeTarget>
)

object WorldBuilder {
    const val FLOOR_HEIGHT = 3.2f

    fun createHqMissionData(): MissionData = MissionData(
        id = "hq",
        orderIndex = 0,
        titleKey = "unit_crest",
        locationKey = "hq_lobby",
        briefingKey = "hq_briefing",
        debriefGoodKey = "hq_lobby",
        debriefBadKey = "hq_lobby",
        category = MissionCategory.SEARCH_CLEAR,
        lighting = LightingMode.EVENING,
        floors = 3,
        mapPinX = 0.5f,
        mapPinY = 0.5f,
        playerSpawnRoom = "hq_lobby",
        playerSpawnFloor = 0,
        playerSpawnX = 0f,
        playerSpawnZ = 6.5f,
        ruleModule = RuleModuleType.NONE,
        parTimeSec = 0,
        baseRewardCredits = 0,
        rooms = listOf(
            // Floor 1: Lobby & Briefing Room (Warm #FFE2B8 in Lobby, Cool #B8D4FF in Briefing)
            RoomDef("hq_lobby", "Lobby", 0, -10f, 0f, 10f, 10f, SurfaceId.SLATE_TILE, SurfaceId.PAINTED_DRYWALL, 0xFFFFE2B8.toInt(), 0.88f, connectedRoomIds = listOf("hq_briefing", "hq_armory")),
            RoomDef("hq_briefing", "Briefing Room", 0, -10f, -10f, 10f, 0f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, 0xFFB8D4FF.toInt(), 0.90f, connectedRoomIds = listOf("hq_lobby")),
            // Floor 2: Armory & Lockers
            RoomDef("hq_armory", "Armory", 1, -10f, 0f, 2f, 10f, SurfaceId.SLATE_TILE, SurfaceId.PAINTED_DRYWALL, 0xFFB8D4FF.toInt(), 0.90f, connectedRoomIds = listOf("hq_lobby", "hq_lockers", "hq_roster")),
            RoomDef("hq_lockers", "Operator Lockers", 1, 2f, -10f, 10f, 10f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, 0xFFFFE2B8.toInt(), 0.86f, connectedRoomIds = listOf("hq_armory")),
            // Floor 3: Roster Room & 3-Lane Firing Range
            RoomDef("hq_roster", "Roster Room", 2, -10f, 0f, 10f, 10f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, 0xFFFFE2B8.toInt(), 0.86f, connectedRoomIds = listOf("hq_armory", "hq_range")),
            RoomDef("hq_range", "3-Lane Firing Range", 2, -10f, -14f, 10f, 0f, SurfaceId.POURED_CONCRETE, SurfaceId.BRUSHED_STEEL, 0xFFB8D4FF.toInt(), 0.90f, connectedRoomIds = listOf("hq_roster"))
        ),
        doors = listOf(
            DoorDef("d_hq_brief", "hq_lobby", "hq_briefing", 0, 0f, 0f, 0f, SurfaceId.OAK_VENEER),
            DoorDef("d_hq_lock", "hq_armory", "hq_lockers", 1, 2f, 5f, 90f, SurfaceId.WOOD_DOOR),
            DoorDef("d_hq_range", "hq_roster", "hq_range", 2, 0f, 0f, 0f, SurfaceId.PAINTED_STEEL)
        ),
        stairs = listOf(
            StairDef("s_hq_1_2", 0, 1, -8f, 6.2f),
            StairDef("s_hq_2_3", 1, 2, -8f, 2.4f)
        ),
        props = listOf(
            // Floor 1 Lobby
            PropPlacement("reception_desk", "hq_lobby", 0, 0f, 3.2f, 0f, SurfaceId.OAK_VENEER),
            PropPlacement("monitors_dual", "hq_lobby", 0, 0f, 3.0f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("sofa", "hq_lobby", 0, 6.2f, 6.2f, 270f, SurfaceId.QUILTED_LEATHER),
            PropPlacement("sofa", "hq_lobby", 0, 3.8f, 8.2f, 180f, SurfaceId.QUILTED_LEATHER),
            PropPlacement("coffee_table", "hq_lobby", 0, 4.2f, 6.2f, 0f, SurfaceId.OAK_VENEER),
            PropPlacement("potted_plant", "hq_lobby", 0, -4.8f, 8.5f, 0f, SurfaceId.FOLIAGE),
            PropPlacement("potted_plant", "hq_lobby", 0, 8.5f, 8.5f, 0f, SurfaceId.FOLIAGE),
            PropPlacement("potted_plant", "hq_lobby", 0, -4.5f, 1.3f, 0f, SurfaceId.FOLIAGE),
            PropPlacement("flagpole", "hq_lobby", 0, -3.2f, 0.9f, 0f, SurfaceId.UNIT_BANNER),
            PropPlacement("flagpole", "hq_lobby", 0, 3.2f, 0.9f, 0f, SurfaceId.UNIT_BANNER),
            PropPlacement("unit_banner", "hq_lobby", 0, -6.0f, 0.24f, 0f, SurfaceId.UNIT_BANNER),
            PropPlacement("unit_banner", "hq_lobby", 0, 6.0f, 0.24f, 0f, SurfaceId.UNIT_BANNER),
            PropPlacement("wall_clock", "hq_lobby", 0, 0f, 9.75f, 180f, SurfaceId.WALL_CLOCK),
            PropPlacement("framed_map", "hq_lobby", 0, 9.75f, 4.5f, 270f, SurfaceId.FRAMED_MAP),
            // Floor 1 Briefing Room
            PropPlacement("briefing_table", "hq_briefing", 0, 0f, -5.0f, 0f, SurfaceId.OAK_VENEER),
            PropPlacement("chairs", "hq_briefing", 0, -1.8f, -5.0f, 90f, SurfaceId.CORDURA),
            PropPlacement("chairs", "hq_briefing", 0, 1.8f, -5.0f, 270f, SurfaceId.CORDURA),
            PropPlacement("chairs", "hq_briefing", 0, 0f, -3.5f, 0f, SurfaceId.CORDURA),
            PropPlacement("chairs", "hq_briefing", 0, 0f, -6.5f, 180f, SurfaceId.CORDURA),
            PropPlacement("monitors_dual", "hq_briefing", 0, 0f, -9.1f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("flagpole", "hq_briefing", 0, -7.8f, -8.5f, 0f, SurfaceId.UNIT_BANNER),
            PropPlacement("flagpole", "hq_briefing", 0, 7.8f, -8.5f, 0f, SurfaceId.UNIT_BANNER),
            PropPlacement("unit_banner", "hq_briefing", 0, -4.5f, -9.75f, 180f, SurfaceId.UNIT_BANNER),
            PropPlacement("unit_banner", "hq_briefing", 0, 4.5f, -9.75f, 180f, SurfaceId.UNIT_BANNER),
            PropPlacement("framed_map", "hq_briefing", 0, 9.75f, -5.0f, 270f, SurfaceId.FRAMED_MAP),
            // Floor 2 Armory & Lockers
            PropPlacement("racks", "hq_armory", 1, -4.2f, 4.0f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("racks", "hq_armory", 1, -4.2f, 7.2f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("desk", "hq_armory", 1, -1.2f, 2.2f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("monitors_dual", "hq_armory", 1, -1.2f, 2.1f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("wall_clock", "hq_armory", 1, -9.75f, 5.0f, 90f, SurfaceId.WALL_CLOCK),
            PropPlacement("lockers", "hq_lockers", 1, 8.4f, 4.5f, 270f, SurfaceId.PAINTED_STEEL),
            PropPlacement("lockers", "hq_lockers", 1, 8.4f, 0.0f, 270f, SurfaceId.PAINTED_STEEL),
            PropPlacement("lockers", "hq_lockers", 1, 8.4f, -4.5f, 270f, SurfaceId.PAINTED_STEEL),
            PropPlacement("sofa", "hq_lockers", 1, 4.5f, -6.5f, 0f, SurfaceId.QUILTED_LEATHER),
            PropPlacement("coffee_table", "hq_lockers", 1, 4.5f, -4.6f, 0f, SurfaceId.OAK_VENEER),
            PropPlacement("potted_plant", "hq_lockers", 1, 8.5f, 8.5f, 0f, SurfaceId.FOLIAGE),
            // Floor 3 Roster & Range
            PropPlacement("tables", "hq_roster", 2, 0f, 5.0f, 0f, SurfaceId.OAK_VENEER),
            PropPlacement("chairs", "hq_roster", 2, -1.4f, 5.0f, 90f, SurfaceId.CORDURA),
            PropPlacement("chairs", "hq_roster", 2, 1.4f, 5.0f, 270f, SurfaceId.CORDURA),
            PropPlacement("framed_map", "hq_roster", 2, 9.75f, 5.0f, 270f, SurfaceId.FRAMED_MAP),
            PropPlacement("potted_plant", "hq_roster", 2, 8.5f, 8.5f, 0f, SurfaceId.FOLIAGE),
            PropPlacement("crates", "hq_range", 2, -6.5f, -2.0f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("crates", "hq_range", 2, 6.5f, -2.0f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("barrels", "hq_range", 2, -8.5f, -12.0f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("barrels", "hq_range", 2, 8.5f, -12.0f, 0f, SurfaceId.PAINTED_STEEL)
        ),
        actors = emptyList(),
        evidence = emptyList(),
        objectives = emptyList()
    )

    fun build(mission: MissionData): BuiltWorld {
        val isHq = mission.id == "hq"
        val doors = mission.doors.map { DoorInteractable(it) }
        val wallBoxes = ArrayList<AabbBox>()
        val floorBoxes = ArrayList<AabbBox>()

        var minX = -15f
        var minZ = -15f
        var maxX = 15f
        var maxZ = 20f
        for (room in mission.rooms) {
            if (room.minX < minX) minX = room.minX
            if (room.minZ < minZ) minZ = room.minZ
            if (room.maxX > maxX) maxX = room.maxX
            if (room.maxZ > maxZ) maxZ = room.maxZ

            val fy = room.floor * FLOOR_HEIGHT
            floorBoxes.add(AabbBox(room.minX, fy - 0.15f, room.minZ, room.maxX, fy, room.maxZ, room.floorSurface, room.id))
            if (!room.isOutdoor) {
                // Perimeter wall segments offset inward per room so adjacent rooms never produce coplanar Z-fighting faces
                addWallWithDoorGaps(wallBoxes, room.minX, room.maxX, room.minZ, true, 1f, fy, room.wallSurface, doors, room.floor, room.id)
                addWallWithDoorGaps(wallBoxes, room.minX, room.maxX, room.maxZ, true, -1f, fy, room.wallSurface, doors, room.floor, room.id)
                addWallWithDoorGaps(wallBoxes, room.minZ, room.maxZ, room.minX, false, 1f, fy, room.wallSurface, doors, room.floor, room.id)
                addWallWithDoorGaps(wallBoxes, room.minZ, room.maxZ, room.maxX, false, -1f, fy, room.wallSurface, doors, room.floor, room.id)
            }
        }

        // Prop collision boxes for cover and penetration (skip thin wall-mounted or tabletop props)
        for (prop in mission.props) {
            if (prop.propType == "unit_banner" || prop.propType == "wall_clock" || prop.propType == "framed_map" || prop.propType == "monitors_dual") {
                continue
            }
            val py = prop.floor * FLOOR_HEIGHT
            val halfW = when (prop.propType) {
                "container", "racks" -> 1.35f
                "car", "forklift", "lift_car" -> 1.6f
                "reception_desk", "briefing_table" -> 1.15f
                "desk", "tables", "bed", "sofa", "dj_booth", "bar_counter" -> 0.95f
                "coffee_table" -> 0.60f
                "potted_plant", "flagpole", "chairs", "office_chair" -> 0.32f
                else -> 0.55f
            }
            val height = when (prop.propType) {
                "container", "racks", "lockers", "wardrobes" -> 2.1f
                "car", "forklift", "flagpole", "potted_plant" -> 1.55f
                "coffee_table" -> 0.52f
                else -> 0.95f
            }
            wallBoxes.add(AabbBox(prop.x - halfW, py, prop.z - halfW, prop.x + halfW, py + height, prop.z + halfW, prop.surface, prop.roomId))
        }

        val navGrid = NavGrid(minX - 1f, minZ - 1f, maxX + 1f, maxZ + 1f, mission.floors)
        navGrid.buildFromLayout(mission.rooms, mission.doors, mission.stairs)
        val portalCuller = RoomPortalCuller(mission.rooms, doors)

        val hqStations = if (isHq) listOf(
            HqStation("st_briefing", "prompt_interact_briefing", "BRIEFING", 0, 0f, -5f),
            HqStation("st_armory", "prompt_interact_armory", "ARMORY", 1, -2.2f, 3.8f),
            HqStation("st_lockers", "prompt_interact_locker", "LOCKERS", 1, 6f, 2f),
            HqStation("st_roster", "prompt_interact_roster", "ROSTER", 2, 0f, 5f),
            HqStation("st_range", "prompt_interact_range", "RANGE_RESET", 2, 0f, -1.5f)
        ) else emptyList()

        val rangeTargets = if (isHq) listOf(
            RangeTarget("rt_1", 0, -4.5f, -9.5f),
            RangeTarget("rt_2", 1, 0f, -11.5f),
            RangeTarget("rt_3", 2, 4.5f, -8.5f)
        ) else emptyList()

        return BuiltWorld(mission, wallBoxes, floorBoxes, doors, navGrid, portalCuller, hqStations, rangeTargets)
    }

    private fun addWallWithDoorGaps(
        out: MutableList<AabbBox>,
        start: Float,
        end: Float,
        fixedCoord: Float,
        alongX: Boolean,
        inwardSign: Float,
        floorY: Float,
        surface: SurfaceId,
        doors: List<DoorInteractable>,
        floor: Int,
        roomId: String
    ) {
        val wallH = FLOOR_HEIGHT - 0.14f
        val halfThick = 0.068f
        val insetCoord = fixedCoord + inwardSign * 0.072f
        val sTrim = start + 0.004f
        val eTrim = end - 0.004f

        val matchingDoors = doors.filter {
            it.def.floor == floor && if (alongX) kotlin.math.abs(it.def.z - fixedCoord) < 0.7f else kotlin.math.abs(it.def.x - fixedCoord) < 0.7f
        }.sortedBy { if (alongX) it.def.x else it.def.z }

        var cursor = sTrim
        val doorHeaderMinY = floorY + 2.29f
        val doorHeaderHeight = (wallH - 2.29f).coerceAtLeast(0.18f)
        for (door in matchingDoors) {
            val center = if (alongX) door.def.x else door.def.z
            val gapStart = (center - 0.66f).coerceAtLeast(sTrim)
            val gapEnd = (center + 0.66f).coerceAtMost(eTrim)
            if (gapStart - cursor > 0.12f) {
                addWallSeg(out, cursor, gapStart, insetCoord, alongX, floorY, wallH, halfThick, surface, roomId)
            }
            if (gapEnd - gapStart > 0.12f) {
                addWallSeg(out, gapStart, gapEnd, insetCoord, alongX, doorHeaderMinY, doorHeaderHeight, halfThick, surface, roomId)
            }
            cursor = kotlin.math.max(cursor, gapEnd)
        }
        if (eTrim - cursor > 0.12f) {
            addWallSeg(out, cursor, eTrim, insetCoord, alongX, floorY, wallH, halfThick, surface, roomId)
        }
    }

    private fun addWallSeg(
        out: MutableList<AabbBox>,
        a: Float,
        b: Float,
        fixed: Float,
        alongX: Boolean,
        fy: Float,
        h: Float,
        t: Float,
        surface: SurfaceId,
        roomId: String
    ) {
        if (alongX) {
            out.add(AabbBox(a, fy, fixed - t, b, fy + h, fixed + t, surface, roomId))
        } else {
            out.add(AabbBox(fixed - t, fy, a, fixed + t, fy + h, b, surface, roomId))
        }
    }
}
