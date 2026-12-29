package com.mchx.kgtools.modules.contacts.api

import android.content.Context
import com.mchx.kgtools.core.BaseService
import com.mchx.kgtools.core.school.Contact
import com.mchx.kgtools.core.school.ContactGroup

/** 通讯录模块后端：教师分组与学生检索 */
class ContactService(context: Context) : BaseService(context) {

    /** 教师通讯录，按部门分组 */
    fun teacherBook(): List<ContactGroup> = withAuth { token ->
        ContactApi.teacherBook(token, "").mapNotNull { group ->
            val items = group.teachers.mapNotNull { ContactParse.teacher(it) }
            if (items.isEmpty()) {
                null
            } else {
                ContactGroup(
                    title = group.deptName.trim().ifBlank { "其他" },
                    items = items.sortedBy { it.name }
                )
            }
        }
    }

    /** 按关键字搜索学生 */
    fun searchStudents(keyword: String): List<Contact> = withAuth { token ->
        val key = keyword.trim()
        if (key.isEmpty()) return@withAuth emptyList()
        ContactApi.searchStudents(token, key).mapNotNull { row -> ContactParse.student(row) }
    }
}
