package com.example.myapplication.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.view.WindowCompat
import com.example.myapplication.calculator.*
import com.example.myapplication.data.HistoryEntry
import com.example.myapplication.viewmodel.CalculatorViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF173C37)
private val Green = Color(0xFF166B59)
private val Paper = Color(0xFFF5F4EF)

@Composable
fun CalculatorApp(model: CalculatorViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val history by model.history.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("appearance", Context.MODE_PRIVATE) }
    var dark by rememberSaveable { mutableStateOf(preferences.getBoolean("dark", false)) }
    var page by rememberSaveable { mutableStateOf("calculator") }
    var confirmClear by remember { mutableStateOf(false) }
    SideEffect {
        (context as? Activity)?.let { activity ->
            WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    val scheme = if (dark) darkColorScheme(primary = Color(0xFF8AD6BB), surface = Color(0xFF17211F),
        background = Color(0xFF101816), secondaryContainer = Color(0xFF30473F))
    else lightColorScheme(primary = Green, onPrimary = Color.White, background = Paper,
        surface = Paper, onSurface = Ink, secondaryContainer = Color(0xFFE1EAE2))
    MaterialTheme(colorScheme = scheme) {
        BackHandler(enabled = page != "calculator") { page = "calculator" }
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 20.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(when (page) { "history" -> "计算历史"; "about" -> "关于应用"; else -> "计算器" },
                            fontWeight = FontWeight.Bold, fontSize = 22.sp)
                        Text("KOTLIN / ANDROID", fontSize = 10.sp, letterSpacing = 2.sp,
                            color = MaterialTheme.colorScheme.primary)
                    }
                    if (page == "calculator") {
                        TextButton(onClick = { page = "history" }, modifier = Modifier.testTag("history")) { Text("历史") }
                        TextButton(onClick = { page = "about" }, modifier = Modifier.testTag("about")) { Text("关于") }
                    } else TextButton(onClick = { page = "calculator" }, modifier = Modifier.testTag("back")) { Text("返回") }
                }
                when (page) {
                    "history" -> HistoryScreen(history, onUse = {
                        model.dispatch(CalculatorAction.UseResult(it.result)); page = "calculator"
                    }, onClear = { confirmClear = true })
                    "about" -> AboutScreen(dark) {
                        dark = it; preferences.edit().putBoolean("dark", it).apply()
                    }
                    else -> CalculatorScreen(state, model::dispatch) {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("计算结果", state.result))
                    }
                }
            }
            if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false },
                title = { Text("清空计算历史？") }, text = { Text("所有记录将从本机删除。") },
                confirmButton = { TextButton(onClick = { model.clearHistory(); confirmClear = false },
                    modifier = Modifier.testTag("confirm_clear_history")) { Text("清空") } },
                dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } })
        }
    }
}

private fun pretty(value: String) = value.replace('*', '×').replace('/', '÷').replace('-', '−')

@Composable
private fun CalculatorScreen(state: CalculatorState, onAction: (CalculatorAction) -> Unit, onCopy: () -> Unit) {
    val landscape = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp
    if (landscape) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Display(state, onCopy, Modifier.weight(1f).fillMaxHeight())
            Keypad(onAction, Modifier.weight(1f).fillMaxHeight().padding(bottom = 8.dp))
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            Display(state, onCopy, Modifier.weight(1f).fillMaxWidth())
            Keypad(onAction, Modifier.fillMaxWidth().weight(1.35f).padding(bottom = 8.dp))
            Text("应用软件开发实操", modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                fontSize = 11.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Display(state: CalculatorState, onCopy: () -> Unit, modifier: Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.End) {
        Text(if (state.evaluated) "计算结果" else "输入算式", fontSize = 12.sp,
            color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(pretty(state.expression.ifEmpty { "0" }), modifier = Modifier.testTag("expression"),
            fontSize = if (state.expression.length > 22) 22.sp else 30.sp, textAlign = TextAlign.End,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        if (state.evaluated) Text(state.result, modifier = Modifier.testTag("result"),
            fontSize = if (state.result.length > 14) 30.sp else 52.sp, lineHeight = 56.sp,
            fontWeight = FontWeight.Medium, textAlign = TextAlign.End)
        else Text("=", fontSize = 34.sp, color = MaterialTheme.colorScheme.outline)
        Text(state.error ?: if (state.evaluated) "点击数字开始新计算" else "支持先乘除后加减与括号",
            modifier = Modifier.padding(top = 10.dp).testTag("status"),
            color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp, textAlign = TextAlign.End)
        if (state.evaluated) TextButton(onClick = onCopy, modifier = Modifier.testTag("copy")) { Text("复制结果") }
        Spacer(Modifier.height(12.dp))
    }
}

private data class Key(val label: String, val tag: String, val action: CalculatorAction, val kind: Int = 0)

@Composable
private fun Keypad(onAction: (CalculatorAction) -> Unit, modifier: Modifier) {
    val rows = listOf(
        listOf(Key("AC", "clear", CalculatorAction.Clear, 1), Key("( )", "parenthesis", CalculatorAction.Parenthesis, 1),
            Key("⌫", "delete", CalculatorAction.Backspace, 1), Key("÷", "divide", CalculatorAction.Operator('/'), 2)),
        listOf(Key("7", "7", CalculatorAction.Digit('7')), Key("8", "8", CalculatorAction.Digit('8')),
            Key("9", "9", CalculatorAction.Digit('9')), Key("×", "multiply", CalculatorAction.Operator('*'), 2)),
        listOf(Key("4", "4", CalculatorAction.Digit('4')), Key("5", "5", CalculatorAction.Digit('5')),
            Key("6", "6", CalculatorAction.Digit('6')), Key("−", "subtract", CalculatorAction.Operator('-'), 2)),
        listOf(Key("1", "1", CalculatorAction.Digit('1')), Key("2", "2", CalculatorAction.Digit('2')),
            Key("3", "3", CalculatorAction.Digit('3')), Key("+", "add", CalculatorAction.Operator('+'), 2)),
        listOf(Key("±", "sign", CalculatorAction.ToggleSign, 1), Key("0", "0", CalculatorAction.Digit('0')),
            Key(".", "decimal", CalculatorAction.Decimal), Key("=", "equals", CalculatorAction.Equals, 3))
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    val colors = MaterialTheme.colorScheme
                    val background = when (key.kind) {
                        3 -> colors.primary
                        2 -> colors.secondaryContainer
                        1 -> colors.surfaceVariant
                        else -> colors.surfaceContainerHighest
                    }
                    Button(onClick = { onAction(key.action) },
                        modifier = Modifier.weight(1f).fillMaxHeight().testTag("key_${key.tag}"),
                        shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = background,
                            contentColor = if (key.kind == 3) colors.onPrimary else colors.onSurface)) {
                        Text(key.label, fontSize = if (key.kind == 1) 22.sp else 28.sp,
                            fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryScreen(history: List<HistoryEntry>, onUse: (HistoryEntry) -> Unit, onClear: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("最近 ${history.size} 条 · 最多保存 100 条", Modifier.weight(1f), fontSize = 12.sp)
            TextButton(onClick = onClear, enabled = history.isNotEmpty(), modifier = Modifier.testTag("clear_history")) { Text("清空记录") }
        }
        if (history.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("暂无计算记录\n完成一次计算后，记录会保存在这里", textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("empty_history"))
        } else LazyColumn(Modifier.testTag("history_list"), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(history, key = { it.id }) { entry ->
                Column(Modifier.fillMaxWidth().clickable { onUse(entry) }.padding(vertical = 18.dp)
                    .testTag("history_${entry.id}")) {
                    Text(pretty(entry.expression), fontSize = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("= ${entry.result}", fontSize = 28.sp, fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary)
                    Text(SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(entry.createdAt)) + "  ·  点击复用结果",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun AboutScreen(dark: Boolean, onDarkChange: (Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text("计算器", fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text("版本：1.0\n应用软件开发实操项目", fontSize = 16.sp, lineHeight = 28.sp)
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("深色主题"); Text("设置自动保存在本机", fontSize = 12.sp) }
            Switch(checked = dark, onCheckedChange = onDarkChange, modifier = Modifier.testTag("dark_mode"))
        }
        Text("使用说明", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("输入数字和运算符后点击等号。乘除优先于加减，括号优先计算。± 切换当前数字的符号，AC 清空算式，⌫ 删除最后一个字符。",
            lineHeight = 26.sp)
        Text("精度与边界", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("每个数字最多输入 12 位有效数字。每次除法和最终显示最多保留 10 位小数，采用四舍五入。算式最多 256 个字符，结果最多 64 个字符。",
            lineHeight = 26.sp)
        Text("历史记录仅保存在本机，最多保留最近 100 条。本应用可离线使用。", lineHeight = 26.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
