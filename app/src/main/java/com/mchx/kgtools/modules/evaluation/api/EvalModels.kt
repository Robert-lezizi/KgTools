package com.mchx.kgtools.modules.evaluation.api

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject

/** 教学评价模型 */
data class EvalStudent(val id: String, val name: String)

/** 参评教师 */
data class EvalTeacher(
    val id: String,
    val name: String,
    val batchId: String,
    val submitted: Boolean,
    val finished: Boolean,
    val description: String,
    val note: String
) {
    /** 是否已完成评教 */
    val done: Boolean get() = submitted || finished

    /** 列表展示的任课信息 */
    val roleText: String get() = note.ifBlank { "任课" }
}

/** 评教批次 */
data class EvalBatch(val name: String, val range: String)

/** 评教选项 */
data class EvalOption(
    val label: String,
    val raw: JsonObject,
    val selected: Boolean = false
)

/** 评教题目 */
data class EvalQuestion(
    val id: String,
    val title: String,
    val options: List<EvalOption>
)

/** 评教页面数据 */
data class EvalPage(
    val student: EvalStudent,
    val teachers: List<EvalTeacher>,
    val batch: EvalBatch
) {
    /** 已完成人数 */
    val doneCount: Int get() = teachers.count { it.done }

    /** 待评人数 */
    val todoCount: Int get() = teachers.count { !it.done }

    /** 批次编号 */
    val batchId: String get() = teachers.firstOrNull { it.batchId.isNotBlank() }?.batchId.orEmpty()

    /** 是否全部完成 */
    val allDone: Boolean get() = teachers.isNotEmpty() && todoCount == 0
}

/** 教学评价解析：兼容分组问卷与平铺选项两种返回结构 */
object EvalParse {

    private val QUESTION_KEYS = listOf(
        "f_QuestionName",
        "f_QuestionTitle",
        "f_QuestionContent",
        "f_Question",
        "f_Title",
        "f_Content",
        "f_Name",
        "f_ItemTitle"
    )

    private val OPTION_KEYS = listOf(
        "f_OptionName",
        "f_ItemName",
        "f_OptionContent",
        "f_OptionTitle",
        "f_OptionValue",
        "f_Value",
        "f_Content",
        "f_Title",
        "f_Name",
        "f_QuestionName"
    )

    private val CHILD_KEYS = listOf(
        "f_Options",
        "options",
        "itemList",
        "f_ItemList",
        "children",
        "f_QuestionItems",
        "f_OptionList",
        "optionList",
        "questionList",
        "f_QuestionList",
        "rows",
        "list"
    )

    private val SELECT_KEYS = listOf(
        "f_IsCheck",
        "f_IsChecked",
        "f_IsSelect",
        "f_IsSelected",
        "f_Selected",
        "f_Checked",
        "f_IsChoose"
    )

    private val IGNORE_FIELD = Regex(
        "(?i)(^f_id$|id$|code$|date|time|score|sort|order|week|num$|state$|status$|is[a-z])"
    )

    private fun text(obj: JsonObject, vararg keys: String): String {
        for (key in keys) {
            val element = obj.get(key) ?: continue
            if (element.isJsonNull || !element.isJsonPrimitive) continue
            val value = element.asString.trim()
            if (value.isNotEmpty()) return value
        }
        return ""
    }

    private fun truth(obj: JsonObject, vararg keys: String): Boolean {
        for (key in keys) {
            val element = obj.get(key) ?: continue
            if (element.isJsonNull || !element.isJsonPrimitive) continue
            val primitive = element.asJsonPrimitive
            if (primitive.isBoolean) return primitive.asBoolean
            val value = primitive.asString.trim().lowercase()
            if (value == "1" || value == "true" || value == "是" || value == "已提交" || value == "已完成") return true
            if (value.isEmpty() || value == "0" || value == "false" || value == "否") return false
        }
        return false
    }

    private fun arrayOf(element: JsonElement?): JsonArray? {
        if (element == null || element.isJsonNull) return null
        if (element.isJsonArray) return element.asJsonArray
        if (element.isJsonObject) {
            val obj = element.asJsonObject
            val inner = obj.get("rows") ?: obj.get("list") ?: obj.get("data")
            if (inner != null && inner.isJsonArray) return inner.asJsonArray
        }
        return null
    }

    private fun objectOf(element: JsonElement?): JsonObject? {
        if (element == null || element.isJsonNull) return null
        if (element.isJsonObject) return element.asJsonObject
        if (element.isJsonArray) {
            val array = element.asJsonArray
            if (array.size() > 0 && array.get(0).isJsonObject) return array.get(0).asJsonObject
        }
        return null
    }

    private fun shortDate(raw: String): String {
        val value = raw.trim()
        return if (value.length >= 10) value.substring(0, 10) else value
    }

    private fun childArray(obj: JsonObject): JsonArray? {
        for (key in CHILD_KEYS) {
            val element = obj.get(key) ?: continue
            if (element.isJsonArray) return element.asJsonArray
        }
        return null
    }

    /** 当前账号信息 */
    fun student(element: JsonElement?): EvalStudent {
        val obj = objectOf(element) ?: return EvalStudent("", "")
        return EvalStudent(
            id = text(obj, "f_ID", "f_StudentId", "f_StudentID", "f_UserId"),
            name = text(obj, "f_RealName", "f_StudentName", "f_Name", "f_UserName")
        )
    }

    /** 参评教师列表 */
    fun teachers(element: JsonElement?): List<EvalTeacher> {
        val rows = arrayOf(element) ?: return emptyList()
        val result = ArrayList<EvalTeacher>()
        for (index in 0 until rows.size()) {
            val item = rows.get(index)
            if (!item.isJsonObject) continue
            val obj = item.asJsonObject
            val name = text(obj, "f_TeacherName", "f_TeacherRealName", "f_Name", "f_RealName")
            val id = text(obj, "f_TeacherId", "f_TeacherID", "f_Teacherid", "f_ID")
            if (id.isEmpty() && name.isEmpty()) continue
            result.add(
                EvalTeacher(
                    id = id,
                    name = name.ifEmpty { "未命名教师" },
                    batchId = text(obj, "f_BatchId", "f_BatchID", "f_batchId"),
                    submitted = truth(obj, "f_IsSubmit", "f_IsSubmitted"),
                    finished = truth(obj, "f_IsFinish", "f_IsFinished"),
                    description = text(obj, "f_Description", "f_Remark"),
                    note = text(obj, "f_CourseName", "f_ClassName", "f_TeacherType", "f_TypeName")
                )
            )
        }
        return result
    }

    /** 评教批次 */
    fun batch(element: JsonElement?): EvalBatch {
        val root = objectOf(element) ?: return EvalBatch("", "")
        val obj = objectOf(root.get("zjEvaluationBatchEntity")) ?: root
        val name = text(obj, "f_BatchName", "f_Name", "f_Title", "f_BatchTitle")
        val start = shortDate(text(obj, "f_EvalDateStart", "f_StartDate", "f_BeginDate", "f_StartTime"))
        val end = shortDate(text(obj, "f_EvalDateEnd", "f_EndDate", "f_FinishDate", "f_EndTime"))
        val range = when {
            start.isNotEmpty() && end.isNotEmpty() -> "$start ~ $end"
            start.isNotEmpty() -> start
            end.isNotEmpty() -> end
            else -> ""
        }
        return EvalBatch(name, range)
    }

    /** 解析题目：优先按分组结构读取，其次按平铺选项自动归组 */
    fun questions(element: JsonElement?): List<EvalQuestion> {
        val root = element ?: return emptyList()
        val groups: JsonArray = when {
            root.isJsonArray -> root.asJsonArray
            root.isJsonObject -> {
                val obj = root.asJsonObject
                val inner = obj.get("list") ?: obj.get("questionList") ?: obj.get("rows")
                if (inner != null && inner.isJsonArray) inner.asJsonArray else JsonArray()
            }
            else -> JsonArray()
        }

        val result = ArrayList<EvalQuestion>()
        val flatRows = ArrayList<JsonObject>()

        for (index in 0 until groups.size()) {
            val group = groups.get(index)
            if (!group.isJsonObject) continue
            val obj = group.asJsonObject
            val children = childArray(obj)
            if (children == null || children.size() == 0) {
                flatRows.add(obj)
                continue
            }

            val nested = (0 until children.size()).any { child ->
                val item = children.get(child)
                item.isJsonObject && childArray(item.asJsonObject) != null
            }
            if (nested) {
                result.addAll(parseNested(children, result.size))
                continue
            }

            val options = optionList(children)
            val title = text(obj, *QUESTION_KEYS.toTypedArray())
                .ifBlank { repeatedTitle(children) }
            if (title.isNotBlank() && !options.isNullOrEmpty()) {
                result.add(
                    EvalQuestion(
                        id = text(obj, "f_ID", "f_QuestionId", "f_QuestionID", "f_ItemId"),
                        title = title,
                        options = options.orEmpty()
                    )
                )
            } else {
                for (child in 0 until children.size()) {
                    val item = children.get(child)
                    if (item.isJsonObject) flatRows.add(item.asJsonObject)
                }
            }
        }

        if (flatRows.isNotEmpty()) result.addAll(groupFlat(flatRows, result.size))
        return result.mapIndexed { index, question ->
            if (question.title.isBlank()) question.copy(title = "第 ${index + 1} 题") else question
        }
    }

    /** 分组下挂题目：questionList 里每一项都是一道题 */
    private fun parseNested(children: JsonArray, offset: Int): List<EvalQuestion> {
        val result = ArrayList<EvalQuestion>()
        for (index in 0 until children.size()) {
            val item = children.get(index)
            if (!item.isJsonObject) continue
            val obj = item.asJsonObject
            val options = optionList(childArray(obj)) ?: emptyList()
            val title = text(obj, *QUESTION_KEYS.toTypedArray())
            if (title.isBlank() || options.isEmpty()) continue
            result.add(
                EvalQuestion(
                    id = text(obj, "f_ID", "f_QuestionId", "f_QuestionID", "f_ItemId"),
                    title = title,
                    options = options
                )
            )
        }
        return result
    }

    /** 从子数组中读取选项 */
    private fun optionList(children: JsonArray?): List<EvalOption>? {
        if (children == null) return null
        val result = ArrayList<EvalOption>()
        for (index in 0 until children.size()) {
            val item = children.get(index)
            if (item.isJsonPrimitive) {
                val label = item.asString.trim()
                if (label.isNotEmpty()) result.add(EvalOption(label, JsonObject()))
                continue
            }
            if (!item.isJsonObject) continue
            val obj = item.asJsonObject
            val label = text(obj, *OPTION_KEYS.toTypedArray())
            if (label.isEmpty()) continue
            result.add(EvalOption(label, obj, selected(obj)))
        }
        return result
    }

    /** 子项共同携带的题目文本 */
    private fun repeatedTitle(children: JsonArray): String {
        val counts = LinkedHashMap<String, Int>()
        for (index in 0 until children.size()) {
            val item = children.get(index)
            if (!item.isJsonObject) continue
            val value = text(item.asJsonObject, *QUESTION_KEYS.toTypedArray())
            if (value.isEmpty()) continue
            counts[value] = (counts[value] ?: 0) + 1
        }
        return counts.entries.maxByOrNull { it.value }?.key.orEmpty()
    }

    /** 平铺选项自动归组：按重复出现的题目字段分组 */
    private fun groupFlat(rows: List<JsonObject>, offset: Int): List<EvalQuestion> {
        val fields = fieldStats(rows)
        val questionField = fields
            .filter { it.run >= 2 && it.distinct >= 1 && it.avgLength >= 2.0 }
            .sortedWith(
                compareByDescending<FieldStat> { it.priority }
                    .thenByDescending { it.avgLength }
            )
            .firstOrNull()
        val optionField = fields
            .filter { it.key != questionField?.key && it.avgLength >= 2.0 }
            .sortedWith(
                compareByDescending<FieldStat> { it.distinct }
                    .thenByDescending { it.priority }
                    .thenByDescending { it.avgLength }
            )
            .firstOrNull()

        if (questionField == null) {
            return chunkFallback(rows, offset)
        }

        val result = ArrayList<EvalQuestion>()
        var index = 0
        while (index < rows.size) {
            val title = questionField.values[index]
            val options = ArrayList<EvalOption>()
            var cursor = index
            while (cursor < rows.size && questionField.values[cursor] == title) {
                val label = optionField?.values?.getOrNull(cursor).orEmpty()
                    .ifBlank { bestText(rows[cursor], questionField.key) }
                if (label.isNotBlank()) {
                    options.add(EvalOption(label, rows[cursor], selected(rows[cursor])))
                }
                cursor++
            }
            if (title.isNotBlank() && !options.isNullOrEmpty()) {
                result.add(
                    EvalQuestion(
                        id = "q${offset + result.size + 1}",
                        title = title,
                        options = options.orEmpty()
                    )
                )
            }
            index = cursor
        }
        return result.ifEmpty { chunkFallback(rows, offset) }
    }

    /** 无法识别题目字段时，按四选一的常见结构兜底分组 */
    private fun chunkFallback(rows: List<JsonObject>, offset: Int): List<EvalQuestion> {
        if (rows.size < 4 || rows.size % 4 != 0) {
            return rows.mapIndexedNotNull { index, row ->
                val label = bestText(row, "")
                if (label.isBlank()) null else EvalQuestion(
                    id = "q${offset + index + 1}",
                    title = "第 ${offset + index + 1} 题",
                    options = listOf(EvalOption(label, row, selected(row)))
                )
            }
        }
        val result = ArrayList<EvalQuestion>()
        var index = 0
        while (index < rows.size) {
            val options = ArrayList<EvalOption>()
            for (step in 0 until 4) {
                val row = rows[index + step]
                val label = bestText(row, "")
                if (label.isNotBlank()) options.add(EvalOption(label, row, selected(row)))
            }
            result.add(
                EvalQuestion(
                    id = "q${offset + result.size + 1}",
                    title = "第 ${offset + result.size + 1} 题",
                    options = options
                )
            )
            index += 4
        }
        return result
    }

    /** 统计每个文本字段的重复特征 */
    private fun fieldStats(rows: List<JsonObject>): List<FieldStat> {
        val keys = LinkedHashSet<String>()
        rows.forEach { row -> row.entrySet().forEach { keys.add(it.key) } }
        val result = ArrayList<FieldStat>()
        keys.forEach { key ->
            if (IGNORE_FIELD.containsMatchIn(key)) return@forEach
            val values = rows.map { row -> text(row, key) }
            val filled = values.filter { it.isNotEmpty() }
            if (filled.size < rows.size / 2) return@forEach
            val distinct = filled.distinct().size
            val priority = when {
                key.contains("question", true) -> 4
                key.contains("title", true) -> 3
                key.contains("content", true) -> 2
                key.contains("name", true) -> 2
                key.contains("option", true) -> 1
                else -> 0
            }
            result.add(
                FieldStat(
                    key = key,
                    values = values,
                    distinct = distinct,
                    run = maxRun(values),
                    avgLength = if (filled.isEmpty()) 0.0 else filled.sumOf { it.length }.toDouble() / filled.size,
                    priority = priority
                )
            )
        }
        return result
    }

    private fun maxRun(values: List<String>): Int {
        var best = 0
        var current = 0
        var last: String? = null
        values.forEach { value ->
            current = if (value == last && value.isNotEmpty()) current + 1 else 1
            last = value
            if (current > best) best = current
        }
        return best
    }

    private fun bestText(row: JsonObject, exclude: String): String {
        var best = ""
        row.entrySet().forEach { entry ->
            if (entry.key == exclude) return@forEach
            val element = entry.value
            if (element == null || element.isJsonNull || !element.isJsonPrimitive) return@forEach
            if (!element.asJsonPrimitive.isString) return@forEach
            val value = element.asString.trim()
            if (value.length > best.length && !IGNORE_FIELD.containsMatchIn(entry.key)) best = value
        }
        return best
    }

    private fun selected(obj: JsonObject): Boolean {
        if (truth(obj, *SELECT_KEYS.toTypedArray())) return true
        val picked = text(obj, "selectid", "selectId", "f_SelectId", "f_SelectID")
        if (picked.isNotEmpty()) {
            val self = text(obj, "f_ID", "f_Id", "id")
            if (self.isEmpty() || picked == self) return true
        }
        return text(obj, "checkoption", "checkOption", "f_CheckOption").isNotEmpty()
    }

    /** 组装保存接口的选项列表 */
    fun payload(selections: List<Pair<EvalQuestion, EvalOption>>): JsonArray {
        val array = JsonArray()
        for ((_, option) in selections) {
            val copy = JsonObject()
            copy.addProperty("f_ID", "")
            for (entry in option.raw.entrySet()) {
                if (entry.key == "f_ID") continue
                copy.add(entry.key, entry.value)
            }
            array.add(copy)
        }
        return array
    }

    /** 文本字段统计结果 */
    private data class FieldStat(
        val key: String,
        val values: List<String>,
        val distinct: Int,
        val run: Int,
        val avgLength: Double,
        val priority: Int
    )
}
