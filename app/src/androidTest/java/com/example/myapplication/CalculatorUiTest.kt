package com.example.myapplication

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.core.view.WindowCompat
import com.example.myapplication.data.HistoryDatabase
import com.example.myapplication.data.HistoryEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse

@RunWith(AndroidJUnit4::class)
class CalculatorUiTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @Before fun reset() {
        runBlocking { HistoryDatabase.get(rule.activity).historyDao().clear() }
        rule.onNodeWithTag("key_clear").performClick()
    }
    private fun key(name: String) { rule.onNodeWithTag("key_$name").performClick() }
    private fun result(expected: String) { rule.onNodeWithTag("result").assertTextEquals(expected) }

    @Test fun precedence() {
        key("2"); key("add"); key("3"); key("multiply"); key("4"); key("equals"); result("14")
    }
    @Test fun decimalPrecision() {
        key("0"); key("decimal"); key("1"); key("add"); key("0"); key("decimal"); key("2"); key("equals"); result("0.3")
    }
    @Test fun divisionErrorRecovery() {
        key("8"); key("divide"); key("0"); key("equals")
        rule.onNodeWithTag("status").assertTextEquals("除数不能为零")
        key("delete"); key("2"); key("equals"); result("4")
    }
    @Test fun historyReuse() {
        key("7"); key("add"); key("8"); key("equals"); result("15")
        rule.onNodeWithTag("history").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("= 15").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("= 15").performClick()
        key("add"); key("1"); key("equals"); result("16")
    }
    @Test fun clearingHistoryNeedsConfirmation() {
        key("1"); key("add"); key("2"); key("equals")
        rule.onNodeWithTag("history").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("= 3").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("clear_history").performClick()
        rule.onNodeWithTag("confirm_clear_history").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("empty_history").fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun activityRecreationKeepsInput() {
        key("1"); key("2"); key("add"); key("3")
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("expression").assertTextEquals("12+3")
        key("equals"); result("15")
    }
    @Test fun settingsAndTheme() {
        rule.onNodeWithText("计算器").assertIsDisplayed()
        assertEquals("计算器", rule.activity.getString(R.string.app_name))
        rule.onNodeWithTag("about").performClick()
        rule.onNodeWithText("设置").assertIsDisplayed()
        rule.onNodeWithTag("dark_mode").performClick()
        rule.onNodeWithTag("dark_mode").assertIsOn()
        rule.runOnIdle {
            assertFalse(WindowCompat.getInsetsController(rule.activity.window,
                rule.activity.window.decorView).isAppearanceLightStatusBars)
        }
        rule.onNodeWithTag("dark_mode").performClick()
        rule.onNodeWithTag("back").performClick()
        rule.onNodeWithTag("key_equals").assertExists()
    }
    @Test fun resultCanBeCopied() {
        key("9"); key("multiply"); key("9"); key("equals"); result("81")
        rule.onNodeWithTag("copy").performClick()
        rule.onNodeWithText("已复制结果").assertIsDisplayed()
        rule.runOnIdle {
            val clipboard = rule.activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            assertEquals("81", clipboard.primaryClip?.getItemAt(0)?.text.toString())
        }
    }

    @Test fun pastesExpressionAndCalculatesOnEquals() {
        rule.runOnIdle {
            val clipboard = checkNotNull(rule.activity.getSystemService(ClipboardManager::class.java))
            clipboard.setPrimaryClip(ClipData.newPlainText("算式", "2 + 3 × 4"))
        }
        rule.onNodeWithTag("paste").performClick()
        rule.onNodeWithTag("expression").assertTextEquals("2+3×4")
        rule.onNodeWithTag("result").assertDoesNotExist()
        key("equals")
        result("14")
    }

    @Test fun scientificModePreservesExpressionWhenSwitched() {
        rule.onNodeWithTag("scientific_mode").performClick()
        rule.onNodeWithTag("key_sin").performScrollTo().performClick()
        key("3"); key("0"); key("parenthesis")
        rule.onNodeWithTag("standard_mode").performScrollTo().performClick()
        rule.onNodeWithTag("key_sin").assertDoesNotExist()
        rule.onNodeWithTag("expression").assertTextEquals("sin(30)")
        key("equals")
        result("0.5")
    }

    @Test fun deletesOneAndThenMultipleHistoryEntries() {
        val entries = runBlocking {
            val dao = HistoryDatabase.get(rule.activity).historyDao()
            repeat(4) { value ->
                dao.insertAndTrim(HistoryEntry(expression = "$value", result = "$value"))
            }
            dao.observeAll().first()
        }
        rule.onNodeWithTag("history").performClick()
        fun entryTag(index: Int) = "history_${entries[index].id}"

        rule.waitUntil(5_000) { rule.onAllNodesWithTag(entryTag(0)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("delete_history_${entries[0].id}").performClick()
        rule.onNodeWithTag("confirm_delete_history").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithTag(entryTag(0)).fetchSemanticsNodes().isEmpty() }

        rule.onNodeWithTag("select_history").performClick()
        rule.onNodeWithTag(entryTag(1)).performClick().assertIsOn()
        rule.onNodeWithTag(entryTag(2)).performClick().assertIsOn()
        rule.onNodeWithTag("delete_selected_history").performClick()
        rule.onNodeWithTag("confirm_delete_history").performClick()
        rule.waitUntil(5_000) {
            rule.onAllNodesWithTag(entryTag(1)).fetchSemanticsNodes().isEmpty() &&
                rule.onAllNodesWithTag(entryTag(2)).fetchSemanticsNodes().isEmpty()
        }
        rule.onNodeWithTag(entryTag(3)).assertIsDisplayed()
    }
}
