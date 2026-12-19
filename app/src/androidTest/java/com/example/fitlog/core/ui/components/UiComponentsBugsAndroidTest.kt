package com.example.fitlog.core.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.feature.today.components.NoteArea
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UiComponentsBugsAndroidTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun noteArea_staleExternalTextDuringRapidTyping_doesNotRevertTypedCharacters() {
        var externalText by mutableStateOf("")
        var latestEmitted = ""
        var holdExternalUpdate = false

        composeRule.setContent {
            FitLogTheme {
                NoteArea(
                    text = externalText,
                    onTextChange = {
                        latestEmitted = it
                        if (!holdExternalUpdate) {
                            externalText = it
                        }
                    },
                    onFocusChanged = {},
                    modifier = Modifier.testTag("note_area"),
                )
            }
        }

        val noteCd = composeRule.activity.getString(R.string.today_cd_note_editor)
        val editor = composeRule.onNodeWithContentDescription(noteCd)
        editor.performClick()
        editor.performTextInput("a")
        composeRule.waitForIdle()

        holdExternalUpdate = true
        editor.performTextInput("b")
        composeRule.waitForIdle()

        externalText = "a"
        composeRule.waitForIdle()

        editor.assertTextEquals("ab")
    }

    @OptIn(ExperimentalSharedTransitionApi::class)
    @Test
    fun sharedContainerBounds_withoutNavAnimatedContentScope_doesNotCrash() {
        composeRule.setContent {
            FitLogTheme {
                SharedTransitionLayout {
                    CompositionLocalProvider(LocalFitLogSharedTransitionScope provides this) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .fitLogSharedContainerBounds(
                                    key = "test_key",
                                    shape = RoundedCornerShape(8.dp),
                                ),
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun popoverHost_backPress_dismissesOpenMenu() {
        var expanded by mutableStateOf(true)
        var fallbackBackCalled = false

        composeRule.setContent {
            FitLogTheme {
                FitLogPopoverHost(modifier = Modifier.fillMaxSize()) {
                    FitLogPopoverAnchor<String>(
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        placement = FitLogPopoverPlacement.BelowStart,
                        onSelectKey = {},
                        trigger = { triggerMod ->
                            Text(
                                text = "Trigger",
                                modifier = triggerMod.clickable { expanded = true },
                            )
                        },
                        menuContent = {
                            Text("MenuItem")
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue(expanded)

        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
            if (expanded) {
                fallbackBackCalled = true
            }
        }
        composeRule.waitForIdle()

        assertFalse(expanded)
        assertFalse(fallbackBackCalled)
    }

    @Test
    fun swipeToDeleteRow_whenDeleteDoesNotRemoveItem_resetsBackToVisible() {
        var deleteCalled = false
        composeRule.setContent {
            FitLogTheme {
                SwipeToDeleteRow(
                    deleteDescription = "删除",
                    onDelete = { deleteCalled = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .testTag("swipe_row"),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Text("保留条目")
                    }
                }
            }
        }

        composeRule.onNodeWithTag("swipe_row").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertTrue(deleteCalled)

        composeRule.onNodeWithText("保留条目").assertIsDisplayed()
    }
}
