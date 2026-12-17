package com.mchx.kgtools.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.mchx.kgtools.R
import com.mchx.kgtools.data.Building
import com.mchx.kgtools.data.ClassItem
import com.mchx.kgtools.data.Prefs
import com.mchx.kgtools.data.Repository
import com.mchx.kgtools.data.Room
import com.mchx.kgtools.data.SetupInfo
import com.mchx.kgtools.databinding.ActivitySetupBinding
import com.mchx.kgtools.util.Fmt
import com.mchx.kgtools.work.Scheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 初始化页（v1.1.0 重构）。
 *
 * 原来需要用户从「全校班级列表 + 全校楼栋 + 全校房间」里手选，容易选错，而且班级列表
 * 依赖当天请假数据、房间列表依赖当天查寝记录，数据没生成时根本选不了。
 * 现在改为登录后直接按学号自动识别：
 *  - 班级：`zjStudentinfo/{f_UserId}` 的 f_ClassID / f_ClassName
 *  - 寝室：`zjbeddistribution/getdormitoryinfo/{f_UserId}` 的 f_RID / 楼 / 层 / 房 / 床
 * 识别不到（走读或接口异常）时，再展开原来的手动选择作为兜底。
 */
class SetupActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySetupBinding
    private lateinit var prefs: Prefs
    private lateinit var repository: Repository

    private var info: SetupInfo? = null

    private var classes: List<ClassItem> = emptyList()
    private var buildings: List<Building> = emptyList()
    private var manualLoaded = false

    private var selectedClass: ClassItem? = null
    private var selectedBuilding: Building? = null
    private var selectedRoom: Room? = null

    private var fromProfile = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySetupBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)
        repository = Repository(this)
        fromProfile = intent.getBooleanExtra(EXTRA_FROM_PROFILE, false)

        if (fromProfile) {
            binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
            binding.toolbar.setNavigationOnClickListener { finish() }
        }

        binding.btnConfirm.setOnClickListener { confirm() }
        binding.btnRetry.setOnClickListener { load() }
        binding.tvManualToggle.setOnClickListener { toggleManual() }
        load()
    }

    // ------------------------------------------------------------------ 自动识别

    private fun load() {
        showLoading()
        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { repository.autoDetect() }
                info = result
                bindInfo(result)
                showContent()
                // 没识别到寝室时直接把手动选择展开，省得用户再点一次。
                if (!result.dormReady) expandManual()
            } catch (e: Exception) {
                showError(e.message ?: getString(R.string.common_network_error))
            }
        }
    }

    private fun bindInfo(result: SetupInfo) {
        val profile = result.profile
        binding.tvName.text = profile?.name.orEmpty().ifBlank { prefs.realName }
        binding.tvStudentNo.text = profile?.studentNo.orEmpty()
            .ifBlank { prefs.account }
            .let { if (it.isBlank()) "" else getString(R.string.setup_student_no, it) }

        binding.tvClass.text = profile?.className.orEmpty().ifBlank { prefs.className }
            .ifBlank { getString(R.string.setup_value_missing) }

        val major = profile?.majorName.orEmpty()
        binding.rowMajor.visibility = if (major.isBlank()) View.GONE else View.VISIBLE
        binding.tvMajor.text = major

        val teacher = profile?.teacherName.orEmpty()
        binding.rowTeacher.visibility = if (teacher.isBlank()) View.GONE else View.VISIBLE
        binding.tvTeacher.text = teacher

        val dorm = result.dorm
        if (dorm != null && !dorm.roomId.isNullOrBlank()) {
            binding.tvDorm.text = buildString {
                append(dorm.buildingName.orEmpty())
                if (!dorm.floor.isNullOrBlank()) append(" ").append(dorm.floor)
                append(" ").append(dorm.roomName.orEmpty()).append("室")
                if (!dorm.bed.isNullOrBlank()) append(" · ").append(dorm.bed).append("号床")
            }
            binding.tvDayHint.visibility = View.GONE
        } else {
            binding.tvDorm.text = getString(R.string.setup_dorm_day)
            binding.tvDayHint.visibility = View.VISIBLE
        }
    }

    // ------------------------------------------------------------------ 手动兜底

    private fun toggleManual() {
        if (binding.layoutManual.visibility == View.VISIBLE) {
            binding.layoutManual.visibility = View.GONE
            binding.tvManualToggle.setText(R.string.setup_manual_toggle)
        } else {
            expandManual()
        }
    }

    private fun expandManual() {
        binding.layoutManual.visibility = View.VISIBLE
        binding.tvManualToggle.setText(R.string.setup_manual_hide)
        if (manualLoaded) return
        manualLoaded = true
        binding.tvManualToggle.isEnabled = false
        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    repository.classes() to repository.buildings()
                }
                classes = result.first.sortedWith(
                    compareBy(Fmt.naturalComparator()) { it.className }
                )
                buildings = result.second
                bindClass()
                bindBuilding()
                preselect()
            } catch (e: Exception) {
                manualLoaded = false
                binding.tvManualToggle.isEnabled = true
                toastManualError(e.message ?: getString(R.string.common_network_error))
            }
        }
    }

    private fun bindClass() {
        val names = classes.map { it.className }
        binding.etClass.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, names)
        )
        binding.etClass.setOnItemClickListener { _, _, position, _ ->
            selectedClass = classes.getOrNull(position)
        }
    }

    private fun bindBuilding() {
        val names = buildings.map { it.name }
        binding.etBuilding.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, names)
        )
        binding.etBuilding.setOnItemClickListener { _, _, position, _ ->
            applyBuilding(buildings.getOrNull(position))
        }
    }

    private fun applyBuilding(building: Building?) {
        selectedBuilding = building
        selectedRoom = null
        binding.etRoom.setText("", false)
        val rooms = building?.rooms.orEmpty()
        binding.etRoom.setAdapter(
            ArrayAdapter(
                this,
                android.R.layout.simple_list_item_1,
                rooms.map { it.roomName }
            )
        )
        binding.etRoom.setOnItemClickListener { _, _, position, _ ->
            selectedRoom = rooms.getOrNull(position)
        }
    }

    private fun preselect() {
        val classIndex = classes.indexOfFirst { it.classId == prefs.classId }
        if (classIndex >= 0) {
            selectedClass = classes[classIndex]
            binding.etClass.setText(classes[classIndex].className, false)
        }

        val buildingIndex = buildings.indexOfFirst { it.name == prefs.buildingName }
        if (buildingIndex >= 0) {
            val building = buildings[buildingIndex]
            binding.etBuilding.setText(building.name, false)
            applyBuilding(building)
            val roomIndex = building.rooms.indexOfFirst { it.roomId == prefs.roomId }
            if (roomIndex >= 0) {
                selectedRoom = building.rooms[roomIndex]
                binding.etRoom.setText(building.rooms[roomIndex].roomName, false)
            }
        }
    }

    private fun toastManualError(message: String) {
        binding.tvSetupError.text = message
        binding.tvSetupError.visibility = View.VISIBLE
    }

    // ------------------------------------------------------------------ 确认

    private fun confirm() {
        binding.tvSetupError.visibility = View.GONE
        val current = info

        val manualClass = selectedClass
        val manualBuilding = selectedBuilding
        val manualRoom = selectedRoom

        if (manualClass != null && manualBuilding != null && manualRoom != null) {
            prefs.classId = manualClass.classId
            prefs.className = manualClass.className
            prefs.buildingName = manualBuilding.name
            prefs.roomId = manualRoom.roomId
            prefs.roomName = manualRoom.roomName
            prefs.floor = manualRoom.floor
        } else {
            if (prefs.classId.isBlank()) {
                toastManualError(getString(R.string.setup_error_no_class))
                return
            }
            if (prefs.roomId.isBlank() && current?.dorm != null) {
                // 有宿舍分配记录但没识别到房间（极少见），要求手动选。
                toastManualError(getString(R.string.setup_error_no_dorm))
                expandManual()
                return
            }
            // roomId 为空且 dorm == null：走读，允许直接完成。
        }

        prefs.setupDone = true
        Scheduler.scheduleAll(this)
        Scheduler.ensurePeriodic(this)

        if (fromProfile) {
            finish()
        } else {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
            finish()
        }
    }

    // ------------------------------------------------------------------ 视图状态

    private fun showLoading() {
        binding.layoutLoading.visibility = View.VISIBLE
        binding.layoutError.visibility = View.GONE
        binding.scrollContent.visibility = View.GONE
    }

    private fun showContent() {
        binding.layoutLoading.visibility = View.GONE
        binding.layoutError.visibility = View.GONE
        binding.scrollContent.visibility = View.VISIBLE
    }

    private fun showError(message: String) {
        binding.layoutLoading.visibility = View.GONE
        binding.scrollContent.visibility = View.GONE
        binding.layoutError.visibility = View.VISIBLE
        binding.tvError.text = message
    }

    companion object {
        const val EXTRA_FROM_PROFILE = "from_profile"
    }
}
