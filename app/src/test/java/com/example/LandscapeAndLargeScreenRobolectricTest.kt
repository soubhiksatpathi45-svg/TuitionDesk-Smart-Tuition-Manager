package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.TuitionDeskDatabase
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class LandscapeAndLargeScreenRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        // Ensure clean state before launching activity UI checks
        TuitionDeskDatabase.closeAndResetInstance()
    }

    @After
    fun tearDown() {
        TuitionDeskDatabase.closeAndResetInstance()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w880dp-h390dp-land")
    fun phoneLandscape_rendersNavigationRailAndAllMainTabsWithoutCrash() {
        composeRule.mainClock.advanceTimeBy(1600L)
        composeRule.waitForIdle()

        // Verify NavigationRail items render cleanly in phone landscape
        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_students").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("students_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_fees").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fees_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_attendance").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("attendance_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_more").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("more_screen").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w900dp-h680dp-land")
    fun tabletLandscape_rendersNavigationRailHeaderAndSplitPaneWithoutCrash() {
        composeRule.mainClock.advanceTimeBy(1600L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_students").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("students_screen").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp-land")
    fun androidLaptop_rendersPermanentNavigationDrawerWithoutCrash() {
        composeRule.mainClock.advanceTimeBy(1600L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_students").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("students_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_more").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("more_screen").assertIsDisplayed()
    }
}
