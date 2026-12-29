package com.mchx.kgtools.modules.contacts.api

import com.mchx.kgtools.core.school.Contact
import com.mchx.kgtools.core.school.TeacherRow
import com.mchx.kgtools.core.school.TxlStudentRow

/** 通讯录数据解析 */
object ContactParse {

    /** 教师记录转联系人 */
    fun teacher(row: TeacherRow): Contact? {
        val raw = row.name.trim()
        if (raw.isEmpty()) return null
        var name = raw
        var status = ""
        var phone = row.phone.trim()
        val match = Regex("^(.+?)\\s*[（(]([^（）()]*)[）)]\\s*[:：]\\s*(.*)$").find(raw)
        if (match != null) {
            val parsedName = match.groupValues[1].trim()
            if (parsedName.isNotEmpty()) {
                name = parsedName
                status = match.groupValues[2].trim()
                val parsedPhone = match.groupValues[3].trim()
                if (parsedPhone.isNotEmpty()) phone = parsedPhone
            }
        }
        return Contact(name, status, phone, "", false)
    }

    /** 学生记录转联系人 */
    fun student(row: TxlStudentRow): Contact? {
        val name = row.name.trim()
        if (name.isEmpty()) return null
        return Contact(
            name = name,
            status = "学生",
            phone = row.phone.trim(),
            detail = listOf(row.studentNo.trim(), row.className.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" · "),
            isStudent = true
        )
    }
}
