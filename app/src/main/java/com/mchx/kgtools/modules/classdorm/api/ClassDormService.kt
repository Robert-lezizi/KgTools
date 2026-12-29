package com.mchx.kgtools.modules.classdorm.api

import android.content.Context
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.core.BaseService
import com.mchx.kgtools.data.ClassDormMember
import com.mchx.kgtools.data.ClassDormReport
import com.mchx.kgtools.data.ClassRoomScore
import com.mchx.kgtools.data.DormRecord
import com.mchx.kgtools.data.StudentDorm
import com.mchx.kgtools.data.toRecord
import com.mchx.kgtools.modules.auth.api.AuthApi
import com.mchx.kgtools.modules.dormscore.api.DormApi
import com.mchx.kgtools.util.Fmt
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors

/** 全班寝室成绩模块后端：汇总班级成员、宿舍分配与当天查寝分数 */
class ClassDormService(context: Context) : BaseService(context) {

    /** 全班寝室成绩报告 */
    fun classDormReport(date: String = Fmt.today(), force: Boolean = false): ClassDormReport {
        val key = date + "|" + prefs.classId
        if (!force) {
            cache[key]?.let { (time, report) ->
                if (System.currentTimeMillis() - time < CACHE_TTL) return report
            }
        }
        val report = withAuth { token -> build(token, date) }
        cache[key] = System.currentTimeMillis() to report
        return report
    }

    private fun build(token: String, date: String): ClassDormReport {
        var classId = prefs.classId
        var className = prefs.className
        if (classId.isBlank() || className.isBlank()) {
            val uid = prefs.userId
            if (uid.isNotBlank()) {
                val profile = AuthApi.profile(token, uid)
                if (classId.isBlank()) {
                    classId = profile?.classId.orEmpty()
                    if (classId.isNotBlank()) prefs.classId = classId
                }
                if (className.isBlank()) {
                    className = profile?.className.orEmpty()
                    if (className.isNotBlank()) prefs.className = className
                }
            }
        }
        if (classId.isBlank()) throw ApiException(-1, "没有获取到班级信息，请重新初始化")
        val classmates = ClassDormApi.classmates(token, classId)

        val dormByStudent = parallel(
            classmates.map { it.id.orEmpty() }.filter { it.isNotBlank() }
        ) { studentId ->
            studentId to AuthApi.dorm(token, studentId)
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

    private fun roomScores(
        token: String,
        roomId: String,
        date: String
    ): Pair<DormRecord?, DormRecord?> {
        val rows = try {
            DormApi.page(token, roomId, 1, 20).rows.orEmpty().map { it.toRecord() }
        } catch (e: ApiException) {
            if (e.auth) throw e else return null to null
        }
        val today = rows.filter { it.dateOnly == date }
        return today.firstOrNull { it.session == 1 } to today.firstOrNull { it.session == 2 }
    }

    private fun <T, R> parallel(
        items: List<T>,
        workers: Int = 8,
        block: (T) -> R?
    ): List<R> {
        if (items.isEmpty()) return emptyList()
        val pool = Executors.newFixedThreadPool(minOf(workers, items.size))
        try {
            val futures = items.map { item ->
                pool.submit(Callable {
                    try {
                        block(item)
                    } catch (e: ApiException) {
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
                    (e.cause as? ApiException)?.takeIf { it.auth }?.let { throw it }
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
            return result
        } finally {
            pool.shutdown()
        }
    }

    companion object {
        private const val CACHE_TTL = 10 * 60 * 1000L

        private val cache = HashMap<String, Pair<Long, ClassDormReport>>()
    }
}
