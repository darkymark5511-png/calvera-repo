package com.example.world

import com.example.data.missions.RoomDef

class RoomPortalCuller(
    private val rooms: List<RoomDef>,
    private val doors: List<DoorInteractable>
) {
    private val roomById = rooms.associateBy { it.id }

    fun findRoomAt(floor: Int, x: Float, z: Float): RoomDef? {
        for (room in rooms) {
            if (room.floor == floor && x >= room.minX && x <= room.maxX && z >= room.minZ && z <= room.maxZ) {
                return room
            }
        }
        return rooms.firstOrNull { it.floor == floor } ?: rooms.firstOrNull()
    }

    fun computeVisibleRooms(playerFloor: Int, playerX: Float, playerZ: Float): Set<String> {
        val current = findRoomAt(playerFloor, playerX, playerZ) ?: return rooms.map { it.id }.toSet()
        val visible = LinkedHashSet<String>()
        visible.add(current.id)

        // When outdoors (or on a balcony/roof), include all outdoor zones and adjacent exterior-facing shells
        // so players never see black voids beyond the perimeter or building facade.
        if (current.isOutdoor) {
            for (r in rooms) {
                if (r.isOutdoor || r.floor == playerFloor || r.floor == playerFloor + 1) {
                    visible.add(r.id)
                }
            }
            for (outRoom in rooms) {
                if (!outRoom.isOutdoor) continue
                for (adjId in outRoom.connectedRoomIds) {
                    visible.add(adjId)
                }
            }
            return visible
        }

        // Indoors: always include 1-hop neighbors (even across closed doors to prevent jamb edge voids)
        // plus 2-hop rooms (through open doors or outdoor boundaries) and same-floor exterior anchors.
        for (r in rooms) {
            if (r.isOutdoor && (r.floor == playerFloor || r.floor == 0)) {
                visible.add(r.id)
            }
        }
        for (adjId in current.connectedRoomIds) {
            val adj = roomById[adjId] ?: continue
            visible.add(adjId)
            val doorBetween = doors.firstOrNull {
                (it.def.roomA == current.id && it.def.roomB == adjId) ||
                    (it.def.roomB == current.id && it.def.roomA == adjId)
            }
            val canSeeThrough = doorBetween == null || doorBetween.isOpen || adj.isOutdoor
            if (canSeeThrough) {
                for (hop2 in adj.connectedRoomIds) {
                    visible.add(hop2)
                }
            } else {
                // Even if door1 is closed, include 2-hop rooms already open on the far side of adj
                for (hop2 in adj.connectedRoomIds) {
                    val door2 = doors.firstOrNull {
                        (it.def.roomA == adjId && it.def.roomB == hop2) ||
                            (it.def.roomB == adjId && it.def.roomA == hop2)
                    }
                    if (door2 == null || door2.isOpen) visible.add(hop2)
                }
            }
        }
        return visible
    }
}
