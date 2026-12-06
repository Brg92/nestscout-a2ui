package com.nestscout.a2ui.android.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NestScoutBaselineProfileGenerator {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun generateBaselineProfile() {
        baselineProfileRule.collect(
            packageName = "com.nestscout.a2ui.android.app",
            includeInStartupProfile = true,
        ) {
            pressHome()
            startActivityAndWait()

            device.wait(
                Until.hasObject(By.desc("Cerca")),
                2_000,
            ) || device.wait(Until.hasObject(By.text("Cerca")), 5_000)
            (device.findObject(By.desc("Cerca")) ?: device.findObject(By.text("Cerca")))?.click()
            device.wait(Until.hasObject(By.textContains("Bilocale luminoso")), 5_000)
        }
    }
}
