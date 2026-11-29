package com.example.engine

import com.example.model.PropType
import com.example.model.Room
import com.example.model.WorldProp
import kotlin.math.abs
import kotlin.math.hypot

object WorldMap3D {
    const val MAP_WIDTH = 28
    const val MAP_HEIGHT = 24

    // Wall material types:
    // 0 = Walkable floor
    // 1 = Bedroom wall
    // 2 = Hallway wall
    // 3 = Kitchen wall
    // 4 = Sister's room wall
    // 5 = Living room wall
    // 6 = Parents' room wall
    // 7 = Outdoor Pine / Fence
    // 8 = Friends' House wall
    // 9 = Bedroom Door (dynamic: walkable if !isDoorClosed)
    // 10 = Bathroom wall
    // 11 = Basement dark concrete wall
    // 12 = Garage brick wall
    private val baseGrid: Array<IntArray> = arrayOf(
        intArrayOf(7,10,10,10,10,10,10, 4,4,4,4,4,4,4, 7,7,7, 8,8,8,8,8,8,8,8,8,8,7), // y=0
        intArrayOf(7,10, 0, 0, 0, 0,10, 4,0,0,0,0,0,4, 7,7,7, 8,0,0,0,0,0,0,0,0,8,7), // y=1 (Bathroom x=2..5, Sister x=8..12, Friends x=18..25)
        intArrayOf(7,10, 0, 0, 0, 0,10, 4,0,0,0,0,0,4, 7,7,7, 8,0,0,0,0,0,0,0,0,8,7), // y=2
        intArrayOf(7,10, 0, 0, 0, 0,10, 4,0,0,0,0,0,4, 7,7,7, 8,0,0,0,0,0,0,0,0,8,7), // y=3
        intArrayOf(7,10,10, 0,10,10,10, 4,4,4,0,4,4,4, 7,7,7, 8,8,8,8,8,8,8,0,0,8,7), // y=4 (Doors: Bath->Bed at x=3, Sister->Hall at x=10, Friends->Alley at x=24..25)
        intArrayOf(7, 1, 1, 0, 1, 1, 1, 2,2,2,0,2,2,2, 7,3,3, 3,3,3,3,3,3, 0,0,0,7,7), // y=5 (Backyard alley x=23..25)
        intArrayOf(7, 1, 0, 0, 0, 0, 1, 2,0,0,0,0,0,2, 7,3,0, 0,0,0,0,0,3, 0,0,0,7,7), // y=6 (Bedroom x=2..5, Hall x=8..12, Kitchen x=16..21)
        intArrayOf(7, 1, 0, 0, 0, 0, 1, 2,0,0,0,0,0,2, 7,3,0, 0,0,0,0,0,3, 0,0,0,7,7), // y=7
        intArrayOf(7, 1, 0, 0, 0, 0, 9, 0,0,0,0,0,0,0, 0,0,0, 0,0,0,0,0,0, 0,0,0,7,7), // y=8 (Door 9 at (6,8); Hall<->Kitchen (13..15,8); Kitchen<->Backyard (22,8))
        intArrayOf(7, 1, 0, 0, 0, 0, 1, 2,0,0,0,0,0,2, 7,3,0, 0,0,0,0,0,3, 0,0,0,7,7), // y=9
        intArrayOf(7, 1, 1, 1, 1, 1, 1, 2,2,2,0,2,2,2, 7,3,3, 3,3,3,3,3,3, 0,0,0,7,7), // y=10 (Hall<->LivingRoom at x=10)
        intArrayOf(7,11,11,11,11,11,11, 5,5,5,0,5,5,5, 7,6,6, 6,6,6,6,6,6, 0,0,0,7,7), // y=11
        intArrayOf(7,11, 0, 0, 0, 0,11, 5,0,0,0,0,0,5, 7,6,0, 0,0,0,0,0,6, 0,0,0,7,7), // y=12 (Basement x=2..5, Living x=8..12, Parents x=16..21)
        intArrayOf(7,11, 0, 0, 0, 0, 0, 0,0,0,0,0,0,0, 0,0,0, 0,0,0,0,0,6, 0,0,0,7,7), // y=13 (Basement<->Living at (6..7,13); Living<->Parents at (14..15,13))
        intArrayOf(7,11, 0, 0, 0, 0,11, 5,0,0,0,0,0,5, 7,6,0, 0,0,0,0,0,6, 0,0,0,7,7), // y=14
        intArrayOf(7,11,11,11,11,11,11, 5,5,5,0,5,5,5, 7,6,6, 6,0,6,6,6,6, 0,0,0,7,7), // y=15 (Front Door (10,15); Parents<->Garage at (18,15))
        intArrayOf(7, 7, 7, 7, 7, 7, 7, 7,7,7,0,7,7,7, 7,12,0,0,0,0,0,0,12,0,0,0,7,7), // y=16 (Garage x=16..21)
        intArrayOf(7, 7, 7, 7, 7, 7, 7, 7,7,7,0,7,7,7, 7,12,0,0,0,0,0,0,12,0,0,0,7,7), // y=17
        intArrayOf(7, 7, 7, 7, 7, 7, 7, 7,7,7,0,7,7,7, 7,12,0,0,0,0,0,0,12,0,0,0,7,7), // y=18
        intArrayOf(7, 7, 7, 7, 7, 7, 7, 7,7,7,0,7,7,7, 7,12,12,12,0,12,12,12,12,0,0,0,7,7), // y=19 (Garage->Street at x=18)
        intArrayOf(7, 0, 0, 0, 0, 0, 0, 0,0,0,0,0,0,0, 0,0,0, 0,0,0,0,0,0, 0,0,0,7,7), // y=20 (Dark Street!)
        intArrayOf(7, 0, 0, 0, 0, 0, 0, 0,0,0,0,0,0,0, 0,0,0, 0,0,0,0,0,0, 0,0,0,7,7), // y=21
        intArrayOf(7, 0, 0, 0, 0, 0, 0, 0,0,0,0,0,0,0, 0,0,0, 0,0,0,0,0,0, 0,0,0,7,7), // y=22
        intArrayOf(7, 7, 7, 7, 7, 7, 7, 7,7,7,7,7,7,7, 7,7,7, 7,7,7,7,7,7, 7,7,7,7,7)  // y=23
    )

    val worldProps: List<WorldProp> = listOf(
        // Bedroom
        WorldProp("closet", PropType.CLOSET, 2.3f, 7.2f, 0.85f, 1.35f, Room.BEDROOM),
        WorldProp("pc_monitor", PropType.PC_MONITOR, 3.8f, 6.45f, 0.8f, 0.9f, Room.BEDROOM),
        WorldProp("escape_window", PropType.ESCAPE_WINDOW, 5.1f, 6.45f, 0.85f, 0.95f, Room.BEDROOM),
        WorldProp("my_bed", PropType.BED_PLAYER, 2.65f, 9.4f, 1.05f, 0.82f, Room.BEDROOM),
        WorldProp("light_switch", PropType.LIGHT_SWITCH, 5.65f, 7.4f, 0.45f, 0.65f, Room.BEDROOM),
        WorldProp("bedroom_door", PropType.DOOR_BEDROOM, 5.75f, 8.5f, 0.55f, 1.2f, Room.BEDROOM),

        // Bathroom
        WorldProp("energy_stash", PropType.ENERGY_STASH, 2.5f, 1.55f, 0.8f, 1.15f, Room.BATHROOM),
        WorldProp("haunted_mirror", PropType.HAUNTED_MIRROR, 5.0f, 1.55f, 0.85f, 1.25f, Room.BATHROOM),

        // Sister's Room
        WorldProp("candy_jar", PropType.CANDY_JAR, 8.7f, 1.55f, 0.7f, 0.95f, Room.SISTER_ROOM),
        WorldProp("fire_alarm", PropType.FIRE_ALARM, 12.3f, 1.55f, 0.5f, 0.75f, Room.SISTER_ROOM),

        // Hallway
        WorldProp("cursed_painting", PropType.CURSED_PAINTING, 12.6f, 7.0f, 0.75f, 0.95f, Room.HALLWAY),

        // Kitchen
        WorldProp("main_fridge", PropType.FRIDGE, 20.8f, 6.65f, 0.95f, 1.5f, Room.KITCHEN),
        WorldProp("kitchen_sink", PropType.KITCHEN_SINK, 19.0f, 6.55f, 0.85f, 0.9f, Room.KITCHEN),
        WorldProp("microwave", PropType.MICROWAVE, 17.2f, 6.55f, 0.75f, 0.8f, Room.KITCHEN),

        // Living Room
        WorldProp("wifi_router", PropType.ROUTER, 8.5f, 12.4f, 0.7f, 0.85f, Room.LIVING_ROOM),
        WorldProp("landline_phone", PropType.LANDLINE_PHONE, 10.4f, 12.4f, 0.55f, 0.75f, Room.LIVING_ROOM),
        WorldProp("smart_tv", PropType.SMART_TV, 12.2f, 12.4f, 0.95f, 1.05f, Room.LIVING_ROOM),
        WorldProp("old_radio", PropType.OLD_RADIO, 8.6f, 14.3f, 0.65f, 0.75f, Room.LIVING_ROOM),

        // Basement
        WorldProp("power_breaker", PropType.POWER_BREAKER, 2.4f, 12.5f, 0.85f, 1.25f, Room.BASEMENT),
        WorldProp("tape_recorder", PropType.TAPE_RECORDER, 4.9f, 14.3f, 0.75f, 0.85f, Room.BASEMENT),

        // Parents' Room
        WorldProp("medicine_cabinet", PropType.MEDICINE_CABINET, 16.5f, 12.45f, 0.8f, 1.05f, Room.PARENTS_ROOM),
        WorldProp("parents_bed", PropType.PARENTS_BED, 18.8f, 13.8f, 1.3f, 0.85f, Room.PARENTS_ROOM),
        WorldProp("parents_drawer", PropType.PARENTS_DRAWER, 21.2f, 12.45f, 0.85f, 0.95f, Room.PARENTS_ROOM),

        // Garage
        WorldProp("car_keys", PropType.CAR_KEYS, 20.8f, 17.5f, 0.85f, 1.0f, Room.GARAGE),

        // Dark Street
        WorldProp("delivery_box", PropType.DELIVERY_BOX, 4.5f, 21.2f, 0.85f, 0.85f, Room.DARK_STREET),
        WorldProp("street_sign", PropType.STREET_SIGN, 10.5f, 20.3f, 0.95f, 1.4f, Room.DARK_STREET),
        WorldProp("street_lamp_1", PropType.STREET_LAMP, 7.5f, 20.4f, 0.55f, 1.9f, Room.DARK_STREET),
        WorldProp("street_lamp_2", PropType.STREET_LAMP, 15.5f, 20.4f, 0.55f, 1.9f, Room.DARK_STREET),
        WorldProp("bakery_corner", PropType.BAKERY_CORNER, 3.2f, 22.4f, 1.4f, 1.6f, Room.DARK_STREET),
        WorldProp("bus_stop", PropType.BUS_STOP, 20.2f, 22.2f, 1.1f, 1.4f, Room.DARK_STREET),
        WorldProp("corner_store", PropType.CORNER_STORE, 25.0f, 22.5f, 1.5f, 1.7f, Room.DARK_STREET),

        // Friends' House
        WorldProp("friends_fridge", PropType.FRIENDS_FRIDGE, 18.6f, 1.6f, 0.95f, 1.5f, Room.FRIENDS_HOUSE),
        WorldProp("arcade_console", PropType.ARCADE_CONSOLE, 24.2f, 1.7f, 0.9f, 1.4f, Room.FRIENDS_HOUSE)
    )

    fun getTile(gx: Int, gy: Int, isDoorClosed: Boolean): Int {
        if (gx < 0 || gx >= MAP_WIDTH || gy < 0 || gy >= MAP_HEIGHT) return 7
        val v = baseGrid[gy][gx]
        if (v == 9 && !isDoorClosed) return 0
        return v
    }

    fun isWalkable(x: Float, y: Float, isDoorClosed: Boolean, radius: Float = 0.24f): Boolean {
        val offsets = arrayOf(
            -radius to -radius,
            radius to -radius,
            -radius to radius,
            radius to radius
        )
        for ((ox, oy) in offsets) {
            val gx = (x + ox).toInt()
            val gy = (y + oy).toInt()
            if (getTile(gx, gy, isDoorClosed) != 0) return false
        }
        return true
    }

    fun getRoomAt(x: Float, y: Float): Room {
        return when {
            x in 1f..6.8f && y < 5f -> Room.BATHROOM
            x in 7.2f..13.8f && y < 5f -> Room.SISTER_ROOM
            x in 17f..26f && y < 4.8f -> Room.FRIENDS_HOUSE
            x in 1f..6.8f && y in 5f..10.5f -> Room.BEDROOM
            x in 7f..14.2f && y in 5f..10.5f -> Room.HALLWAY
            x in 14.5f..22.5f && y in 5f..10.5f -> Room.KITCHEN
            x in 1f..6.8f && y in 11f..15.5f -> Room.BASEMENT
            x in 7f..14.2f && y in 11f..15.5f -> Room.LIVING_ROOM
            x in 14.5f..22.5f && y in 11f..15.5f -> Room.PARENTS_ROOM
            x in 15f..22.5f && y in 15.6f..19.5f -> Room.GARAGE
            y >= 19.6f -> Room.DARK_STREET
            else -> Room.BACKYARD
        }
    }

    fun getRoomCenter(room: Room): Pair<Float, Float> {
        return when (room) {
            Room.BEDROOM -> 3.8f to 8.4f
            Room.HALLWAY -> 10.5f to 8.4f
            Room.BATHROOM -> 3.8f to 2.5f
            Room.KITCHEN -> 18.8f to 8.0f
            Room.SISTER_ROOM -> 10.5f to 2.5f
            Room.LIVING_ROOM -> 10.5f to 13.2f
            Room.PARENTS_ROOM -> 18.8f to 13.2f
            Room.BASEMENT -> 3.8f to 13.2f
            Room.GARAGE -> 18.8f to 17.5f
            Room.DARK_STREET -> 10.5f to 21.2f
            Room.BACKYARD -> 24.5f to 10.5f
            Room.FRIENDS_HOUSE -> 21.5f to 2.5f
        }
    }

    fun findNearestInteractable(px: Float, py: Float): WorldProp? {
        var best: WorldProp? = null
        var bestDist = 1.75f
        for (prop in worldProps) {
            val d = hypot(prop.x - px, prop.y - py)
            if (d < bestDist) {
                bestDist = d
                best = prop
            }
        }
        return best
    }

    fun hasLineOfSight(x1: Float, y1: Float, x2: Float, y2: Float, isDoorClosed: Boolean): Boolean {
        val dist = hypot(x2 - x1, y2 - y1)
        if (dist < 0.1f) return true
        val steps = (dist * 6f).toInt().coerceAtLeast(2)
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val sx = x1 + (x2 - x1) * t
            val sy = y1 + (y2 - y1) * t
            if (getTile(sx.toInt(), sy.toInt(), isDoorClosed) != 0) return false
        }
        return true
    }

    fun nextStepToward(
        fromX: Float,
        fromY: Float,
        toX: Float,
        toY: Float,
        isDoorClosed: Boolean
    ): Pair<Float, Float> {
        val sx = fromX.toInt().coerceIn(0, MAP_WIDTH - 1)
        val sy = fromY.toInt().coerceIn(0, MAP_HEIGHT - 1)
        val tx = toX.toInt().coerceIn(0, MAP_WIDTH - 1)
        val ty = toY.toInt().coerceIn(0, MAP_HEIGHT - 1)
        if (sx == tx && sy == ty) return toX to toY

        val visited = Array(MAP_HEIGHT) { BooleanArray(MAP_WIDTH) }
        val parentX = Array(MAP_HEIGHT) { IntArray(MAP_WIDTH) { -1 } }
        val parentY = Array(MAP_HEIGHT) { IntArray(MAP_WIDTH) { -1 } }
        val queue = ArrayDeque<Pair<Int, Int>>()

        queue.add(sx to sy)
        visited[sy][sx] = true

        val dirs = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        var found = false

        while (queue.isNotEmpty()) {
            val (cx, cy) = queue.removeFirst()
            if (cx == tx && cy == ty) {
                found = true
                break
            }
            for ((dx, dy) in dirs) {
                val nx = cx + dx
                val ny = cy + dy
                if (nx in 0 until MAP_WIDTH && ny in 0 until MAP_HEIGHT &&
                    !visited[ny][nx] && getTile(nx, ny, isDoorClosed) == 0
                ) {
                    visited[ny][nx] = true
                    parentX[ny][nx] = cx
                    parentY[ny][nx] = cy
                    queue.add(nx to ny)
                }
            }
        }

        if (!found) return toX to toY

        var curX = tx
        var curY = ty
        while (true) {
            val px = parentX[curY][curX]
            val py = parentY[curY][curX]
            if (px == sx && py == sy) {
                return (curX + 0.5f) to (curY + 0.5f)
            }
            if (px == -1 || py == -1) break
            curX = px
            curY = py
        }
        return toX to toY
    }

    fun angleDiff(a: Float, b: Float): Float {
        var d = (b - a) % (2f * Math.PI.toFloat())
        if (d > Math.PI.toFloat()) d -= 2f * Math.PI.toFloat()
        if (d < -Math.PI.toFloat()) d += 2f * Math.PI.toFloat()
        return abs(d)
    }
}
