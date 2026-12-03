package com.dailykhata.app

import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.onAllNodesWithText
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
        composeRule.onNodeWithText("Your Ledger").assertExists()

        composeRule.onAllNodesWithText("Parties").onLast().performClick()
        composeRule.onNodeWithText("Party Management").assertExists()

        composeRule.onAllNodesWithText("Reports").onLast().performClick()
        composeRule.onNodeWithText("Export CSV").assertExists()
        composeRule.onNodeWithText("Export PDF").assertExists()

        composeRule.onAllNodesWithText("Settings").onLast().performClick()
        composeRule.onNodeWithText("Language").assertExists()
        composeRule.onNodeWithText("App Lock & Biometric").assertExists()
    }

    @Test
    fun settingsLanguageSwitchUpdatesVisibleNavigationLabels() {
        composeRule.onAllNodesWithText("Settings").onLast().performClick()
        composeRule.onNodeWithText("Hindi").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("रिपोर्ट").assertExists()

        composeRule.onAllNodesWithText("सेटिंग्स").onLast().performClick()
        composeRule.onNodeWithText("अंग्रेज़ी").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Reports").assertExists()
    }

}
