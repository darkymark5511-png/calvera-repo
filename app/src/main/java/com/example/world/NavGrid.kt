package com.example.world

import com.example.core.Constants
import com.example.data.missions.DoorDef
import com.example.data.missions.RoomDef
import com.example.data.missions.StairDef
import kotlin.math.abs
import kotlin.math.floor

data class NavNode(val floor: Int, val gx: Int, val gz: Int)

class NavGrid(
    private val minX: Float,
    private val minZ: Float,
    private val maxX: Float,
    private val maxZ: Float,
    private val floors: Int
) {
    private val cellSize = Constants.NAV_CELL_SIZE
    val cols = ((maxX - minX) / cellSize).toInt().coerceAtLeast(8)
    val rows = ((maxZ - minZ) / cellSize).toInt().coerceAtLeast(8)
    private val walkable = Array(floors.coerceAtLeast(1)) { BooleanArray(cols * rows) { false } }
    private val doorBlocked = Array(floors.coerceAtLeast(1)) { BooleanArray(cols * rows) { false } }
    private val stairLinks = ArrayList<Pair<NavNode, NavNode>>()

    // Reusable buffers to minimize allocations
    private val openList = ArrayList<Int>(256)
    private val closedSet = HashSet<Int>(256)
    private val cameFrom = HashMap<Int, Int>(256)
    private val gScore = HashMap<Int, Float>(256)
    private val fScore = HashMap<Int, Float>(256)

    @Synchronized
    fun buildFromLayout(rooms: List<RoomDef>, doors: List<DoorDef>, stairs: List<StairDef>) {
        for (f in 0 until floors) {
            walkable[f].fill(false)
            doorBlocked[f].fill(false)
        }
        for (room in rooms) {
            if (room.floor !in 0 until floors) continue
            val gx0 = worldToGridX(room.minX + 0.35f)
            val gx1 = worldToGridX(room.maxX - 0.35f)
            val gz0 = worldToGridZ(room.minZ + 0.35f)
            val gz1 = worldToGridZ(room.maxZ - 0.35f)
            for (gz in gz0..gz1) {
                for (gx in gx0..gx1) {
                    walkable[room.floor][gz * cols + gx] = true
                }
            }
        }
        // Carve doorways
        for (door in doors) {
            if (door.floor !in 0 until floors) continue
            val gx = worldToGridX(door.x)
            val gz = worldToGridZ(door.z)
            for (dz in -1..1) {
                for (dx in -1..1) {
                    val nx = (gx + dx).coerceIn(0, cols - 1)
                    val nz = (gz + dz).coerceIn(0, rows - 1)
                    walkable[door.floor][nz * cols + nx] = true
                    if (door.locked || door.barricaded) {
                        doorBlocked[door.floor][nz * cols + nx] = true
                    }
                }
            }
        }
        stairLinks.clear()
        for (st in stairs) {
            if (st.fromFloor in 0 until floors && st.toFloor in 0 until floors) {
                val gx = worldToGridX(st.x)
                val gz = worldToGridZ(st.z)
                walkable[st.fromFloor][gz * cols + gx] = true
                walkable[st.toFloor][gz * cols + gx] = true
                stairLinks.add(NavNode(st.fromFloor, gx, gz) to NavNode(st.toFloor, gx, gz))
                stairLinks.add(NavNode(st.toFloor, gx, gz) to NavNode(st.fromFloor, gx, gz))
            }
        }
    }

    fun setDoorOpen(door: DoorDef, isOpen: Boolean) {
        setDoorState(door, isOpen, door.locked, door.barricaded, wedged = false)
    }

    @Synchronized
    fun setDoorState(door: DoorDef, isOpen: Boolean, locked: Boolean, barricaded: Boolean, wedged: Boolean) {
        if (door.floor !in 0 until floors) return
        val gx = worldToGridX(door.x)
        val gz = worldToGridZ(door.z)
        val blocked = !isOpen && (locked || barricaded || wedged)
        for (dz in -1..1) {
            for (dx in -1..1) {
                val nx = (gx + dx).coerceIn(0, cols - 1)
                val nz = (gz + dz).coerceIn(0, rows - 1)
                doorBlocked[door.floor][nz * cols + nx] = blocked
            }
        }
    }

    @Synchronized
    fun isWalkableWorld(floor: Int, x: Float, z: Float): Boolean {
        if (floor !in 0 until floors) return false
        val gx = worldToGridX(x)
        val gz = worldToGridZ(z)
        val idx = gz * cols + gx
        return walkable[floor][idx] && !doorBlocked[floor][idx]
    }

    @Synchronized
    fun findPath(
        startFloor: Int, startX: Float, startZ: Float,
        endFloor: Int, endX: Float, endZ: Float
    ): List<Triple<Int, Float, Float>> {
        val sf = startFloor.coerceIn(0, floors - 1)
        val ef = endFloor.coerceIn(0, floors - 1)
        val startKey = packKey(sf, worldToGridX(startX), worldToGridZ(startZ))
        val goalKey = packKey(ef, worldToGridX(endX), worldToGridZ(endZ))
        if (startKey == goalKey) return listOf(Triple(ef, endX, endZ))

        openList.clear()
        closedSet.clear()
        cameFrom.clear()
        gScore.clear()
        fScore.clear()

        openList.add(startKey)
        gScore[startKey] = 0f
        fScore[startKey] = heuristic(startKey, goalKey)

        var iterations = 0
        while (openList.isNotEmpty() && iterations < 550) {
            iterations++
            var bestIdx = 0
            var bestF = fScore[openList[0]] ?: Float.MAX_VALUE
            for (i in 1 until openList.size) {
                val f = fScore[openList[i]] ?: Float.MAX_VALUE
                if (f < bestF) {
                    bestF = f
                    bestIdx = i
                }
            }
            val current = openList.removeAt(bestIdx)
            if (current == goalKey) {
                return reconstruct(cameFrom, current, ef, endX, endZ)
            }
            closedSet.add(current)

            val cf = unpackFloor(current)
            val cx = unpackX(current)
            val cz = unpackZ(current)
            val currentG = gScore[current] ?: Float.MAX_VALUE

            // 4-way neighbors
            for (dir in 0 until 4) {
                val nx = cx + if (dir == 0) 1 else if (dir == 1) -1 else 0
                val nz = cz + if (dir == 2) 1 else if (dir == 3) -1 else 0
                if (nx !in 0 until cols || nz !in 0 until rows) continue
                val cellIdx = nz * cols + nx
                if (!walkable[cf][cellIdx] || doorBlocked[cf][cellIdx]) continue
                val nKey = packKey(cf, nx, nz)
                if (nKey in closedSet) continue
                val tentativeG = currentG + 1f
                if (tentativeG < (gScore[nKey] ?: Float.MAX_VALUE)) {
                    cameFrom[nKey] = current
                    gScore[nKey] = tentativeG
                    fScore[nKey] = tentativeG + heuristic(nKey, goalKey)
                    if (nKey !in openList) openList.add(nKey)
                }
            }

            // Stair transitions
            for ((fromN, toN) in stairLinks) {
                if (fromN.floor == cf && abs(fromN.gx - cx) <= 1 && abs(fromN.gz - cz) <= 1) {
                    val nKey = packKey(toN.floor, toN.gx, toN.gz)
                    if (nKey in closedSet) continue
                    val tentativeG = currentG + 4f
                    if (tentativeG < (gScore[nKey] ?: Float.MAX_VALUE)) {
                        cameFrom[nKey] = current
                        gScore[nKey] = tentativeG
                        fScore[nKey] = tentativeG + heuristic(nKey, goalKey)
                        if (nKey !in openList) openList.add(nKey)
                    }
                }
            }
        }
        return listOf(Triple(ef, endX, endZ))
    }

    private fun reconstruct(
        cameFrom: Map<Int, Int>,
        goalKey: Int,
        endFloor: Int,
        endX: Float,
        endZ: Float
    ): List<Triple<Int, Float, Float>> {
        val raw = ArrayList<Triple<Int, Float, Float>>()
        var cur: Int? = goalKey
        while (cur != null) {
            raw.add(Triple(unpackFloor(cur), gridToWorldX(unpackX(cur)), gridToWorldZ(unpackZ(cur))))
            cur = cameFrom[cur]
        }
        raw.reverse()
        if (raw.isNotEmpty()) raw[raw.lastIndex] = Triple(endFloor, endX, endZ)
        return raw
    }

    private fun heuristic(a: Int, b: Int): Float {
        val df = abs(unpackFloor(a) - unpackFloor(b)) * 12f
        val dx = abs(unpackX(a) - unpackX(b)).toFloat()
        val dz = abs(unpackZ(a) - unpackZ(b)).toFloat()
        return dx + dz + df
    }

    private fun packKey(f: Int, x: Int, z: Int): Int = (f shl 16) or ((z and 0xFF) shl 8) or (x and 0xFF)
    private fun unpackFloor(k: Int): Int = (k ushr 16) and 0xFF
    private fun unpackZ(k: Int): Int = (k ushr 8) and 0xFF
    private fun unpackX(k: Int): Int = k and 0xFF

    private fun worldToGridX(x: Float): Int = floor((x - minX) / cellSize).toInt().coerceIn(0, cols - 1)
    private fun worldToGridZ(z: Float): Int = floor((z - minZ) / cellSize).toInt().coerceIn(0, rows - 1)
    private fun gridToWorldX(gx: Int): Float = minX + (gx + 0.5f) * cellSize
    private fun gridToWorldZ(gz: Int): Float = minZ + (gz + 0.5f) * cellSize
}
