package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AtharUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeAndNavigationFlow_createsPropertyAndSwitchesTheme() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText("أثَر • ATHAR").assertIsDisplayed()

        // Add property from Home quick action
        composeRule.onNodeWithTag("home_quick_add_property").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("property_name_input").performTextInput("منزل التجربة")
        composeRule.onNodeWithTag("confirm_add_property").performClick()

        // Wait for dialog dismissal and Room flow update
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("confirm_add_property").fetchSemanticsNodes().isEmpty()
        }

        // Scroll Home LazyColumn down so the properties section composes into view
        composeRule.onNodeWithTag("home_list").performScrollToIndex(4)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("منزل التجربة").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasText("منزل التجربة"))
        composeRule.onNodeWithText("منزل التجربة").assertIsDisplayed()

        // Navigate to Places tab and verify property chip is shown
        composeRule.onNodeWithTag("nav_places").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("إدارة الأماكن والغرف").assertIsDisplayed()

        // Navigate to 3D Spatial Dollhouse tab (empty room guidance shown when no rooms yet)
        composeRule.onNodeWithTag("nav_spatial").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("أضف غرفة واحدة على الأقل لبناء مجسم المنزل").assertIsDisplayed()

        // Return to Home and navigate to Containers via home_containers_card
        composeRule.onNodeWithTag("nav_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasText("الصناديق"))
        composeRule.onNodeWithTag("home_containers_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("containers_back_button").performClick()
        composeRule.waitForIdle()

        // Navigate to Search tab
        composeRule.onNodeWithTag("nav_search").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_input").assertIsDisplayed()

        // Navigate to Settings tab and toggle Dark Mode
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_mode_DARK").performClick()
        composeRule.waitForIdle()
    }
}
