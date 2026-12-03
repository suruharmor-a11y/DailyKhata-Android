package com.dailykhata.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityScreenSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homePartiesReportsAndSettingsScreensRenderAndNavigate() {
        composeRule.onNodeWithText("Your Ledger").assertIsDisplayed()

        composeRule.onNodeWithText("Parties").performClick()
        composeRule.onNodeWithText("Party Management").assertIsDisplayed()

        composeRule.onNodeWithText("Reports").performClick()
        composeRule.onNodeWithText("Export CSV").assertIsDisplayed()
        composeRule.onNodeWithText("Export PDF").assertIsDisplayed()

        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Language").assertIsDisplayed()
        composeRule.onNodeWithText("App Lock & Biometric").assertIsDisplayed()
    }

    @Test
    fun settingsLanguageSwitchUpdatesVisibleNavigationLabels() {
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Hindi").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("रिपोर्ट").assertIsDisplayed()

        composeRule.onNodeWithText("सेटिंग्स").performClick()
        composeRule.onNodeWithText("अंग्रेज़ी").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Reports").assertIsDisplayed()
    }
}
