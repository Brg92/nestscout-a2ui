package com.nestscout.a2ui.android.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivitySmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivity_launchesSearchRoute_andHydratesOfflineReplay() {
        composeRule.onNodeWithText("NestScout").assertIsDisplayed()
        composeRule.onNodeWithTag("search-empty-state").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("search-submit-button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Bilocale luminoso con terrazzo piantumato")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
