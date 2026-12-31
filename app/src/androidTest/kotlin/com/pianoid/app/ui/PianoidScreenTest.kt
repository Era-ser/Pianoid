package com.pianoid.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.pianoid.app.audio.PianoTone
import org.junit.Rule
import org.junit.Test

class PianoidScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun toneChangeKeepsQuizAnswerAndSurvivesReopening() {
        var generation by mutableIntStateOf(0)
        compose.setContent {
            key(generation) { PianoidScreen(synthEngine = null) }
        }
        val original = PianoTone.entries.single { tone ->
            compose.onAllNodesWithText(tone.label).fetchSemanticsNodes().isNotEmpty()
        }
        val other = PianoTone.entries.first { it != original }

        compose.onNodeWithText("听音").assertIsDisplayed().performClick()
        compose.onNodeWithText("答案").performScrollTo().performClick()
        val answer = compose.onNodeWithText("答案：", substring = true)
            .fetchSemanticsNode().config[SemanticsProperties.Text].single().text

        compose.onNodeWithText("音色").assertIsDisplayed().performClick()
        compose.onNodeWithText(original.model, substring = true).assertIsSelected()
        compose.onNodeWithText(other.model, substring = true).performScrollTo().performClick()
        compose.onNodeWithText(answer).assertExists()
        compose.onNodeWithText("退出").assertIsDisplayed().performClick()
        compose.onNodeWithText(other.label).assertIsDisplayed()

        compose.runOnIdle { generation++ }
        compose.onNodeWithText(other.label).assertIsDisplayed()
        compose.onNodeWithText("音色").performClick()
        compose.onNodeWithText(other.model, substring = true).assertIsSelected()
        compose.onNodeWithText(original.model, substring = true).performScrollTo().performClick()
        compose.onNodeWithText(original.label).assertIsDisplayed()
    }
}
