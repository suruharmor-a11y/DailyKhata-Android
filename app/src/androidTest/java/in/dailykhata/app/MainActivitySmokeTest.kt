package com.dailykhata.app

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.os.LocaleListCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivitySmokeTest {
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
    fun dashboardLaunchesAndPartyNavigationWorks() {
        waitForText("Your Ledger")
        composeRule.onNodeWithText("Your Ledger").assertIsDisplayed()
        composeRule.onNodeWithText("Parties").performClick()
        waitForText("Party Management")
        composeRule.onNodeWithText("Party Management").assertIsDisplayed()
    }

    @Test
    fun backupScreenCanBeOpened() {
        waitForText("Settings")
        composeRule.onNodeWithText("Settings").performClick()
        waitForText("Open Backup / Restore")
        composeRule.onNodeWithText("Open Backup / Restore").performScrollTo().performClick()
        waitForText("Backup and Restore")
        composeRule.onNodeWithText("Backup and Restore").assertIsDisplayed()
    }
}
