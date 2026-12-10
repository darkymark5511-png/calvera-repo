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
            // Floor 1: Lobby, Briefing Room & Interrogation Room
            RoomDef("hq_lobby", "Lobby", 0, -10f, 0f, 10f, 10f, SurfaceId.SLATE_TILE, SurfaceId.PAINTED_DRYWALL, 0xFFFFE2B8.toInt(), 0.88f, connectedRoomIds = listOf("hq_briefing", "hq_armory")),
            RoomDef("hq_briefing", "Briefing Room", 0, -10f, -10f, 10f, 0f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, 0xFFB8D4FF.toInt(), 0.90f, connectedRoomIds = listOf("hq_lobby", "hq_interrogation")),
            RoomDef("hq_interrogation", "Interrogation Room", 0, -10f, -18f, -2f, -10f, SurfaceId.POURED_CONCRETE, SurfaceId.PAINTED_DRYWALL, 0xFF9AC0E8.toInt(), 0.72f, connectedRoomIds = listOf("hq_briefing")),
            // Floor 2: Armory & Lockers
            RoomDef("hq_armory", "Armory", 1, -10f, 0f, 2f, 10f, SurfaceId.SLATE_TILE, SurfaceId.PAINTED_DRYWALL, 0xFFB8D4FF.toInt(), 0.90f, connectedRoomIds = listOf("hq_lobby", "hq_lockers", "hq_roster")),
            RoomDef("hq_lockers", "Operator Lockers", 1, 2f, -10f, 10f, 10f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, 0xFFFFE2B8.toInt(), 0.86f, connectedRoomIds = listOf("hq_armory")),
            // Floor 3: Roster Room & 3-Lane Firing Range
            RoomDef("hq_roster", "Roster Room", 2, -10f, 0f, 10f, 10f, SurfaceId.CARPET, SurfaceId.PAINTED_DRYWALL, 0xFFFFE2B8.toInt(), 0.86f, connectedRoomIds = listOf("hq_armory", "hq_range")),
            RoomDef("hq_range", "3-Lane Firing Range", 2, -10f, -14f, 10f, 0f, SurfaceId.POURED_CONCRETE, SurfaceId.BRUSHED_STEEL, 0xFFB8D4FF.toInt(), 0.90f, connectedRoomIds = listOf("hq_roster"))
        ),
        doors = listOf(
            DoorDef("d_hq_brief", "hq_lobby", "hq_briefing", 0, 0f, 0f, 0f, SurfaceId.OAK_VENEER),
            DoorDef("d_hq_interrog", "hq_briefing", "hq_interrogation", 0, -6f, -10f, 0f, SurfaceId.PAINTED_STEEL),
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
            PropPlacement("barrels", "hq_range", 2, 8.5f, -12.0f, 0f, SurfaceId.PAINTED_STEEL),
            // Floor 1 Interrogation Room
            PropPlacement("interrogation_table", "hq_interrogation", 0, -6.0f, -14.2f, 0f, SurfaceId.BRUSHED_STEEL),
            PropPlacement("metal_chair", "hq_interrogation", 0, -6.0f, -13.1f, 180f, SurfaceId.PAINTED_STEEL),
            PropPlacement("metal_chair", "hq_interrogation", 0, -6.0f, -15.3f, 0f, SurfaceId.PAINTED_STEEL),
            PropPlacement("light_switch_box", "hq_interrogation", 0, -4.4f, -10.35f, 0f)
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
            } else if (!isHq && room.floor == 0) {
                // Enclose ground-floor outdoor compounds with tall reinforced concrete/brick perimeter barriers
                addExposedOutdoorPerimeterWalls(
                    out = wallBoxes,
                    room = room,
                    sameFloorRooms = mission.rooms.filter { it.floor == 0 && it.id != room.id },
                    doors = doors,
                    wallH = 4.85f
                )
            }
        }

        // Prop collision boxes for cover and penetration (skip thin wall-mounted or tabletop props)
        for (prop in mission.props) {
            if (prop.propType == "unit_banner" || prop.propType == "wall_clock" || prop.propType == "framed_map" || prop.propType == "monitors_dual" || prop.propType == "light_switch_box") {
                continue
            }
            val py = prop.floor * FLOOR_HEIGHT
            val halfW = when (prop.propType) {
                "container", "racks", "server_rack" -> 1.25f
                "swat_bearcat" -> 1.45f
                "car", "police_cruiser", "forklift", "lift_car" -> 1.40f
                "reception_desk", "briefing_table" -> 1.15f
                "hesco_bastion" -> 1.08f
                "desk", "tables", "bed", "sofa", "dj_booth", "bar_counter" -> 0.95f
                "barrier", "fence_panel", "sandbag_wall" -> 0.85f
                "range_barricade" -> 0.72f
                "coffee_table" -> 0.60f
                "tree", "streetlamp", "floodlight_tripod" -> 0.28f
                "potted_plant", "flagpole", "chairs", "office_chair" -> 0.32f
                else -> 0.55f
            }
            val height = when (prop.propType) {
                "container", "racks", "lockers", "wardrobes", "server_rack" -> 2.15f
                "swat_bearcat" -> 2.15f
                "fence_panel", "range_barricade" -> 1.88f
                "hesco_bastion" -> 1.42f
                "car", "police_cruiser", "forklift", "flagpole", "potted_plant" -> 1.55f
                "streetlamp", "tree", "floodlight_tripod" -> 2.4f
                "barrier", "sandbag_wall" -> 0.92f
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
            HqStation("st_interrogation", "prompt_interact_interrogate", "INTERROGATE", 0, -6f, -13.6f),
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

    private fun addExposedOutdoorPerimeterWalls(
        out: MutableList<AabbBox>,
        room: RoomDef,
        sameFloorRooms: List<RoomDef>,
        doors: List<DoorInteractable>,
        wallH: Float
    ) {
        val halfThick = 0.14f
        val barrierSurf = SurfaceId.POURED_CONCRETE

        fun emitEdge(
            start: Float,
            end: Float,
            fixedCoord: Float,
            alongX: Boolean,
            outwardSign: Float
        ) {
            val blocked = ArrayList<Pair<Float, Float>>()
            for (other in sameFloorRooms) {
                if (alongX) {
                    val adjOut = if (outwardSign < 0f) {
                        other.minZ < fixedCoord - 0.05f && other.maxZ >= fixedCoord - 0.20f
                    } else {
                        other.maxZ > fixedCoord + 0.05f && other.minZ <= fixedCoord + 0.20f
                    }
                    if (adjOut) {
                        val ovStart = kotlin.math.max(start, other.minX)
                        val ovEnd = kotlin.math.min(end, other.maxX)
                        if (ovEnd - ovStart > 0.05f) blocked.add(ovStart to ovEnd)
                    }
                } else {
                    val adjOut = if (outwardSign < 0f) {
                        other.minX < fixedCoord - 0.05f && other.maxX >= fixedCoord - 0.20f
                    } else {
                        other.maxX > fixedCoord + 0.05f && other.minX <= fixedCoord + 0.20f
                    }
                    if (adjOut) {
                        val ovStart = kotlin.math.max(start, other.minZ)
                        val ovEnd = kotlin.math.min(end, other.maxZ)
                        if (ovEnd - ovStart > 0.05f) blocked.add(ovStart to ovEnd)
                    }
                }
            }
            for (door in doors) {
                if (door.def.floor != 0) continue
                val dFixed = if (alongX) door.def.z else door.def.x
                if (kotlin.math.abs(dFixed - fixedCoord) < 0.75f) {
                    val dc = if (alongX) door.def.x else door.def.z
                    blocked.add((dc - 0.80f) to (dc + 0.80f))
                }
            }
            val segments = subtractIntervals(start, end, blocked)
            val wallCenterCoord = fixedCoord + outwardSign * halfThick
            for ((sa, sb) in segments) {
                if (sb - sa > 0.20f) {
                    addWallSeg(out, sa, sb, wallCenterCoord, alongX, 0f, wallH, halfThick, barrierSurf, room.id)
                }
            }
        }

        // Skip ship-facing North quay edge on m09 marina_pier so the liner hull remains unobstructed
        if (room.id != "marina_pier") {
            emitEdge(room.minX, room.maxX, room.minZ, alongX = true, outwardSign = -1f)
        }
        emitEdge(room.minX, room.maxX, room.maxZ, alongX = true, outwardSign = 1f)
        emitEdge(room.minZ, room.maxZ, room.minX, alongX = false, outwardSign = -1f)
        emitEdge(room.minZ, room.maxZ, room.maxX, alongX = false, outwardSign = 1f)
    }

    private fun subtractIntervals(start: Float, end: Float, blocked: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
        if (blocked.isEmpty()) return listOf(start to end)
        val sorted = blocked.map {
            it.first.coerceIn(start, end) to it.second.coerceIn(start, end)
        }.filter { it.second > it.first + 0.01f }.sortedBy { it.first }
        val result = ArrayList<Pair<Float, Float>>()
        var cur = start
        for ((bs, be) in sorted) {
            if (bs > cur + 0.02f) result.add(cur to bs)
            if (be > cur) cur = be
        }
        if (end > cur + 0.02f) result.add(cur to end)
        return result
    }
}
