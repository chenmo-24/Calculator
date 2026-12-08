package com.example.myapplication

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.core.view.WindowCompat
import com.example.myapplication.data.HistoryDatabase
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
    @Test fun aboutAndTheme() {
        rule.onNodeWithText("计算器").assertIsDisplayed()
        assertEquals("计算器", rule.activity.getString(R.string.app_name))
        rule.onNodeWithTag("about").performClick()
        rule.onNodeWithText("计算器").assertIsDisplayed()
        rule.onNodeWithText("版本：1.0\n应用软件开发实操项目").assertExists()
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
        rule.runOnIdle {
            val clipboard = rule.activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            assertEquals("81", clipboard.primaryClip?.getItemAt(0)?.text.toString())
        }
    }
}
