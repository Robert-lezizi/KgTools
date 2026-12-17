package com.mchx.kgtools.data

import android.content.Context
import com.mchx.kgtools.util.Fmt
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors

class Repository(context: Context) {

    private val prefs = Prefs(context)
    private val session = SessionManager(context)

    private fun <T> withAuth(block: (String) -> T): T {
        val token = session.token()
        return try {
            block(token)
        } catch (e: KgApi.ApiException) {
            if (e.auth) block(session.relogin()) else throw e
        }
    }

    fun login(account: String, password: String): LoginData = KgApi.login(account, password)

    // ------------------------------------------------------------------ 初始化自动识别

    /**
     * 用账号档案自动识别班级与寝室，替代原来「从全校班级 / 楼栋 / 房间列表里手选」。
     *
     * 数据来源与 Python 版一致：
     *  - 班级：`/edu/zj_studentinfo/zjStudentinfo/{f_UserId}` 的 f_ClassID / f_ClassName
     *  - 寝室：`/welcomemanage/zjbeddistribution/getdormitoryinfo/{f_UserId}` 的 f_RID / f_BuildingName / f_Floor / f_RoomName / f_BedName
     */
    fun autoDetect(): SetupInfo = withAuth { token ->
        val userId = prefs.userId.ifBlank {
            throw KgApi.ApiException(401, "登录信息不完整，请重新登录", true)
        }
        val profile = KgApi.studentProfile(token, userId)
        val dorm = KgApi.studentDorm(token, userId)

        profile.classId?.takeIf { it.isNotBlank() }?.let { prefs.classId = it }
        profile.className?.takeIf { it.isNotBlank() }?.let { prefs.className = it }

        if (dorm != null && !dorm.roomId.isNullOrBlank()) {
            prefs.roomId = dorm.roomId.orEmpty()
            prefs.roomName = dorm.roomName.orEmpty()
            prefs.buildingName = dorm.buildingName.orEmpty()
            prefs.floor = dorm.floor.orEmpty()
        }
        SetupInfo(profile, dorm)
    }

    // ------------------------------------------------------------------ 全班寝室分数

    /**
     * 全班寝室分数报告。
     *
     * 班级学生名单接口里的寝室字段恒为 null，因此需要逐个学生查宿舍分配
     * （与 Python 脚本 `get_class_dorm_report` 的做法一致），再用 f_RID 去查寝成绩。
     * 63 人串行大约要 20 秒，这里用固定线程池并发，并做 10 分钟内存缓存。
     */
    fun classDormReport(date: String = Fmt.today(), force: Boolean = false): ClassDormReport {
        val key = date + "|" + prefs.classId
        if (!force) {
            cache[key]?.let { (time, report) ->
                if (System.currentTimeMillis() - time < CACHE_TTL) return report
            }
        }
        val report = withAuth { token -> buildClassDormReport(token, date) }
        cache[key] = System.currentTimeMillis() to report
        return report
    }

    private fun buildClassDormReport(token: String, date: String): ClassDormReport {
        val classId = prefs.classId.ifBlank {
            KgApi.studentProfile(token, prefs.userId).classId.orEmpty()
        }
        if (classId.isBlank()) throw KgApi.ApiException(-1, "没有获取到班级信息，请重新初始化")

        val className = prefs.className.ifBlank {
            KgApi.studentProfile(token, prefs.userId).className.orEmpty()
        }
        val classmates = KgApi.classStudents(token, classId)

        // 逐个学生查宿舍分配；走读返回 null。
        val dormByStudent = parallel(classmates.map { it.id.orEmpty() }.filter { it.isNotBlank() }) { studentId ->
            studentId to KgApi.studentDorm(token, studentId)
        }.toMap()

        val roomOrder = ArrayList<String>()
        val roomInfo = HashMap<String, StudentDorm>()
        val roomMembers = HashMap<String, MutableList<ClassDormMember>>()
        val dayStudents = ArrayList<ClassDormMember>()

        classmates.forEach { mate ->
            val name = mate.name.orEmpty()
            val no = mate.studentNo.orEmpty()
            val dorm = dormByStudent[mate.id.orEmpty()]
            if (dorm == null || dorm.roomId.isNullOrBlank()) {
                dayStudents.add(ClassDormMember(name, no, ""))
                return@forEach
            }
            val roomId = dorm.roomId.orEmpty()
            if (!roomInfo.containsKey(roomId)) {
                roomInfo[roomId] = dorm
                roomOrder.add(roomId)
                roomMembers[roomId] = ArrayList()
            }
            roomMembers[roomId]?.add(ClassDormMember(name, no, dorm.bed.orEmpty()))
        }

        // 并发查每个寝室的查寝成绩。
        val records = parallel(roomOrder) { roomId ->
            roomId to roomScores(token, roomId, date)
        }.toMap()

        val rooms = roomOrder.map { roomId ->
            val dorm = roomInfo[roomId]
            val pair = records[roomId]
            val members = roomMembers[roomId].orEmpty()
                .sortedWith(compareBy(Fmt.naturalComparator()) { it.bed })
            ClassRoomScore(
                roomId = roomId,
                buildingName = dorm?.buildingName.orEmpty(),
                floor = dorm?.floor.orEmpty(),
                roomName = dorm?.roomName.orEmpty(),
                members = members,
                morning = pair?.first,
                afternoon = pair?.second,
                mine = roomId == prefs.roomId
            )
        }.sortedWith(
            compareByDescending<ClassRoomScore> { it.average ?: -1.0 }
                .thenBy(Fmt.naturalComparator()) { it.roomName }
        )

        return ClassDormReport(
            className = className,
            date = date,
            rooms = rooms,
            dayStudents = dayStudents,
            totalStudents = classmates.size
        )
    }

    /** 取某个寝室在指定日期的上午 / 下午成绩（取最近的一条）。 */
    private fun roomScores(token: String, roomId: String, date: String): Pair<DormRecord?, DormRecord?> {
        val rows = try {
            KgApi.dormPage(token, roomId, 1, 20).rows.orEmpty().map { it.toRecord() }
        } catch (e: KgApi.ApiException) {
            if (e.auth) throw e else return null to null
        }
        val today = rows.filter { it.dateOnly == date }
        return today.firstOrNull { it.session == 1 } to today.firstOrNull { it.session == 2 }
    }

    /** 固定线程池并发执行；鉴权失效向上抛（交给 withAuth 重登），其它单项失败返回 null。 */
    private fun <T, R> parallel(items: List<T>, workers: Int = 8, block: (T) -> R?): List<R> {
        if (items.isEmpty()) return emptyList()
        val pool = Executors.newFixedThreadPool(minOf(workers, items.size))
        try {
            val futures = items.map { item ->
                pool.submit(Callable {
                    try {
                        block(item)
                    } catch (e: KgApi.ApiException) {
                        if (e.auth) throw e else null
                    } catch (e: Exception) {
                        null
                    }
                })
            }
            val result = ArrayList<R>(futures.size)
            futures.forEach { future ->
                try {
                    future.get()?.let { result.add(it) }
                } catch (e: ExecutionException) {
                    (e.cause as? KgApi.ApiException)?.takeIf { it.auth }?.let { throw it }
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
            return result
        } finally {
            pool.shutdown()
        }
    }

    // ------------------------------------------------------------------ 旧版手动初始化

    fun classes(date: String = Fmt.today()): List<ClassItem> = withAuth { token ->
        KgApi.classList(token, "", date)
    }

    fun buildings(): List<Building> = withAuth { token ->
        val rows = ArrayList<DormRow>()
        var page = 1
        while (page <= 10) {
            val result = KgApi.dormPage(token, "", page, 500)
            val pageRows = result.rows.orEmpty()
            rows.addAll(pageRows)
            if (pageRows.isEmpty() || page >= (result.total ?: 0)) break
            page++
        }
        val rooms = try {
            KgApi.dormRooms(token)
        } catch (e: Exception) {
            emptyList<RoomRow>()
        }
        aggregate(rows, rooms)
    }

    fun dormRecords(): List<DormRecord> = withAuth { token ->
        KgApi.dormPage(token, prefs.roomId, 1, 30).rows.orEmpty().map { it.toRecord() }
    }

    fun leaveSummary(date: String): ClassItem? = withAuth { token ->
        val list = KgApi.classList(token, prefs.classId, date)
        list.firstOrNull { it.classId.equals(prefs.classId, ignoreCase = true) }
            ?: list.firstOrNull()
    }

    fun leaveDetails(date: String): List<LeaveDetail> = withAuth { token ->
        KgApi.leaveDetail(token, prefs.classId, date)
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
        private const val CACHE_TTL = 10 * 60 * 1000L

        /** date|classId -> (时间戳, 报告) */
        private val cache = HashMap<String, Pair<Long, ClassDormReport>>()

        /** 学校固定宿舍楼 ID，用于当天尚无查寝记录时也能完成初始化选择。 */
        private val FALLBACK_BUILDINGS = mapOf(
            "c3b8572a-965f-426e-92ff-7263b8db3698" to "汇智楼",
            "09b0aa57-71b7-41a9-815f-d93d7cba20b7" to "知礼楼",
            "acfb7554-5465-4be4-bd1d-e8506b59b12e" to "致贤楼"
        )
    }
}
