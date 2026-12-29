package com.mchx.kgtools.modules.dormscore.api

import android.content.Context
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.core.BaseService
import com.mchx.kgtools.data.Building
import com.mchx.kgtools.data.DormRecord
import com.mchx.kgtools.data.DormRow
import com.mchx.kgtools.data.Room
import com.mchx.kgtools.data.RoomRow
import com.mchx.kgtools.data.toRecord
import com.mchx.kgtools.util.Fmt

/** 查寝成绩模块后端：负责本人寝室成绩与宿舍楼房间数据 */
class DormService(context: Context) : BaseService(context) {

    /** 本人寝室最近的查寝记录 */
    fun dormRecords(): List<DormRecord> = withAuth { token ->
        DormApi.page(token, prefs.roomId, 1, 30).rows.orEmpty().map { it.toRecord() }
    }

    /** 宿舍楼与房间列表，用于手动选择寝室 */
    fun buildings(): List<Building> = withAuth { token ->
        val rows = ArrayList<DormRow>()
        var page = 1
        while (page <= 10) {
            val result = DormApi.page(token, "", page, 500)
            val pageRows = result.rows.orEmpty()
            rows.addAll(pageRows)
            if (pageRows.isEmpty() || page >= (result.total ?: 0)) break
            page++
        }
        val rooms = try {
            DormApi.rooms(token)
        } catch (e: Exception) {
            emptyList<RoomRow>()
        }
        aggregate(rows, rooms)
    }

    private fun aggregate(rows: List<DormRow>, tempRooms: List<RoomRow>): List<Building> {
        val names = HashMap<String, String>(FALLBACK_BUILDINGS)
        val floorByRoom = HashMap<String, String>()
        rows.forEach { row ->
            val buildingId = row.buildingId.orEmpty()
            val buildingName = row.buildingName.orEmpty().trim()
            if (buildingId.isNotBlank() && buildingName.isNotBlank()) {
                names[buildingId] = buildingName
            }
            val roomId = row.roomId.orEmpty()
            val floor = row.floor.orEmpty().trim()
            if (roomId.isNotBlank() && floor.isNotBlank()) {
                floorByRoom[roomId] = floor
            }
        }

        val grouped = LinkedHashMap<String, LinkedHashMap<String, Room>>()

        /** 追加一个房间，按楼栋归组并去重 */
        fun add(buildingId: String, room: Room) {
            if (room.roomId.isBlank() || room.roomName.isBlank()) return
            val name = names[buildingId]?.takeIf { it.isNotBlank() } ?: "其他宿舍楼"
            val rooms = grouped.getOrPut(name) { LinkedHashMap() }
            if (!rooms.containsKey(room.roomId)) rooms[room.roomId] = room
        }

        tempRooms.forEach { row ->
            val roomId = row.roomId?.trim().orEmpty()
            val roomName = row.roomName?.trim().orEmpty()
            val buildingId = row.buildingId?.trim().orEmpty()
            if (roomId.isBlank() || roomName.isBlank() || buildingId.isBlank()) return@forEach
            val floor = floorByRoom[roomId]
                ?: row.floor?.trim().orEmpty().ifBlank { guessFloor(roomName) }
            add(buildingId, Room(roomId, roomName, floor))
        }
        rows.forEach { row ->
            val roomId = row.roomId.orEmpty().trim()
            val floor = row.floor.orEmpty().trim().ifBlank { floorByRoom[roomId].orEmpty() }
            add(
                row.buildingId.orEmpty(),
                Room(roomId, row.roomName.orEmpty().trim(), floor)
            )
        }

        val roomComparator = Comparator<Room> { a, b ->
            val floorCompare = floorNumber(a.floor).compareTo(floorNumber(b.floor))
            if (floorCompare != 0) floorCompare
            else Fmt.naturalComparator().compare(a.roomName, b.roomName)
        }
        return grouped.map { (name, rooms) ->
            Building(name, rooms.values.sortedWith(roomComparator))
        }.sortedWith(compareBy(Fmt.naturalComparator()) { it.name })
    }

    private fun guessFloor(roomName: String): String {
        val digits = roomName.takeWhile { it.isDigit() }
        if (digits.length <= 2) return ""
        val floor = digits.dropLast(2).toIntOrNull() ?: return ""
        return "第${floor}层"
    }

    private fun floorNumber(floor: String): Int {
        val digits = floor.filter { it.isDigit() }
        return digits.toIntOrNull() ?: 0
    }

    companion object {
        private val FALLBACK_BUILDINGS = mapOf(
            "c3b8572a-965f-426e-92ff-7263b8db3698" to "汇智楼",
            "09b0aa57-71b7-41a9-815f-d93d7cba20b7" to "知礼楼",
            "acfb7554-5465-4be4-bd1d-e8506b59b12e" to "致贤楼"
        )
    }
}
