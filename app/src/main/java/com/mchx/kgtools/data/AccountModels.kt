package com.mchx.kgtools.data

import com.google.gson.annotations.SerializedName

/** 登录结果 */
data class LoginData(
    val token: String = "",
    val user: User? = null
)

/** 登录用户 */
data class User(
    @SerializedName("f_UserId") val userId: String = "",
    @SerializedName("f_Account") val account: String = "",
    @SerializedName("f_RealName") val realName: String = "",
    @SerializedName("f_Telephone") val telephone: String? = null,
    @SerializedName("f_Type") val type: String? = null,
    @SerializedName("f_CompanyId") val companyId: String? = null
)

/** 学生档案 */
data class StudentProfile(
    @SerializedName("f_ID") val id: String? = null,
    @SerializedName("f_Name") val name: String? = null,
    @SerializedName("f_StudentNo") val studentNo: String? = null,
    @SerializedName("f_ClassID") val classId: String? = null,
    @SerializedName("f_ClassName") val className: String? = null,
    @SerializedName("f_MajorName") val majorName: String? = null,
    @SerializedName("f_TeacherName") val teacherName: String? = null,
    @SerializedName("f_Phone") val phone: String? = null,
    @SerializedName("f_SexString") val sex: String? = null
)

/** 学生宿舍分配 */
data class StudentDorm(
    @SerializedName("f_RID") val roomId: String? = null,
    @SerializedName("f_BID") val buildingId: String? = null,
    @SerializedName("f_FID") val floorId: String? = null,
    @SerializedName("f_BuildingName") val buildingName: String? = null,
    @SerializedName("f_Floor") val floor: String? = null,
    @SerializedName("f_RoomName") val roomName: String? = null,
    @SerializedName("f_BedName") val bed: String? = null
)

/** 班级同学 */
data class ClassmateRow(
    @SerializedName("f_ID") val id: String? = null,
    @SerializedName("f_Name") val name: String? = null,
    @SerializedName("f_StudentNo") val studentNo: String? = null,
    @SerializedName("f_Sex") val sex: String? = null
)
