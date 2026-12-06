package com.nestscout.a2ui.android.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NestScoutStartupBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun startupAndOfflineReplay() {
        benchmarkRule.measureRepeated(
            packageName = TARGET_PACKAGE,
            metrics = listOf(StartupTimingMetric(), FrameTimingMetric()),
            iterations = 3,
            startupMode = StartupMode.COLD,
            compilationMode = CompilationMode.Partial(),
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

    companion object {
        private const val TARGET_PACKAGE = "com.nestscout.a2ui.android.app"
    }
}
