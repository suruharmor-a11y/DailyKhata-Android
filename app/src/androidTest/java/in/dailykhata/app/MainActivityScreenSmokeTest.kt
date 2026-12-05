package com.dailykhata.app

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.os.LocaleListCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityScreenSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetAppLocaleToEnglish() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
        waitForText("Your Ledger")
    }

    private fun waitForText(value: String) {
        composeRule.waitUntil(timeoutMillis = 20_000) {
            composeRule.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun homePartiesReportsAndSettingsScreensRenderAndNavigate() {
        waitForText("Your Ledger")
        composeRule.onNodeWithText("Your Ledger").assertIsDisplayed()

        composeRule.onNodeWithText("Parties").performClick()
        waitForText("Party Management")
        composeRule.onNodeWithText("Party Management").assertIsDisplayed()

        composeRule.onNodeWithText("Reports").performClick()
        waitForText("Export CSV")
        composeRule.onNodeWithText("Export CSV").assertIsDisplayed()
        composeRule.onNodeWithText("Export PDF").assertIsDisplayed()

        composeRule.onNodeWithText("Settings").performClick()
        waitForText("Language")
        composeRule.onNodeWithText("Language").assertIsDisplayed()
        composeRule.onNodeWithText("App Lock & Biometric").assertIsDisplayed()
    }

    @Test
    fun settingsLanguageSwitchUpdatesVisibleNavigationLabels() {
        waitForText("Settings")
        composeRule.onNodeWithText("Settings").performClick()
        waitForText("Hindi")
        composeRule.onNodeWithText("Hindi").performClick()
        waitForText("रिपोर्ट")
        composeRule.onNodeWithText("रिपोर्ट").assertIsDisplayed()

        composeRule.onNodeWithText("सेटिंग्स").performClick()
        waitForText("अंग्रेज़ी")
        composeRule.onNodeWithText("अंग्रेज़ी").performClick()
        waitForText("Reports")
        composeRule.onNodeWithText("Reports").assertIsDisplayed()
    }
}
