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
        for (adjId in current.connectedRoomIds) {
            val adj = roomById[adjId] ?: continue
            // Adjacent rooms on same floor or connected by stairs/open doors are visible
            val doorBetween = doors.firstOrNull {
                (it.def.roomA == current.id && it.def.roomB == adjId) ||
                    (it.def.roomB == current.id && it.def.roomA == adjId)
            }
            if (doorBetween == null || doorBetween.isOpen || current.isOutdoor || adj.isOutdoor) {
                visible.add(adjId)
                // Second hop through open doors
                for (hop2 in adj.connectedRoomIds) {
                    val door2 = doors.firstOrNull {
                        (it.def.roomA == adjId && it.def.roomB == hop2) ||
                            (it.def.roomB == adjId && it.def.roomA == hop2)
                    }
                    if (door2 != null && door2.isOpen) visible.add(hop2)
                }
            }
        }
        return visible
    }
}
