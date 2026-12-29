package com.mchx.kgtools

import android.content.Context
import android.view.LayoutInflater
import androidx.appcompat.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 布局冒烟测试：确认关键页面与列表项能正常加载 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LayoutSmokeTest {

    /** 按应用主题加载布局 */
    private fun inflate(layout: Int) {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val context = ContextThemeWrapper(base, R.style.Theme_KgTools)
        LayoutInflater.from(context).inflate(layout, null)
    }

    @Test
    fun evaluationLayouts() {
        inflate(R.layout.activity_evaluation)
        inflate(R.layout.view_eval_steps)
        inflate(R.layout.item_eval_teacher)
    }

    @Test
    fun evaluationFormLayouts() {
        inflate(R.layout.activity_eval_form)
        inflate(R.layout.item_eval_question)
    }

    @Test
    fun leaveLayouts() {
        inflate(R.layout.activity_leave_record)
        inflate(R.layout.item_leave_record)
        inflate(R.layout.activity_leave_apply)
    }

    @Test
    fun mainLayouts() {
        inflate(R.layout.activity_main)
        inflate(R.layout.fragment_dorm)
        inflate(R.layout.fragment_class)
        inflate(R.layout.fragment_leave)
        inflate(R.layout.fragment_profile)
    }
}
