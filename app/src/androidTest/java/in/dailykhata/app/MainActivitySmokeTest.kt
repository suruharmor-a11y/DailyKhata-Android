package com.dailykhata.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivitySmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun dashboardLaunchesAndPartyNavigationWorks() {
        composeRule.onNodeWithText("Your Ledger").assertIsDisplayed()
        composeRule.onNodeWithText("Parties").performClick()
        composeRule.onNodeWithText("Party Management").assertIsDisplayed()
    }

    @Test
    fun backupScreenCanBeOpened() {
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Open Backup / Restore").performScrollTo().performClick()
        composeRule.onNodeWithText("Backup and Restore").assertIsDisplayed()
    }
}
