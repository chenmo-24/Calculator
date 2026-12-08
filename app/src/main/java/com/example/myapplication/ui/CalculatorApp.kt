package com.example.myapplication.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.myapplication.calculator.CalculatorAction
import com.example.myapplication.calculator.CalculatorState
import com.example.myapplication.calculator.ScientificFunction
import com.example.myapplication.ui.theme.CalculatorTheme
import com.example.myapplication.viewmodel.CalculatorViewModel
import kotlinx.coroutines.launch

@Composable
fun CalculatorApp(model: CalculatorViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val history by model.history.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("appearance", Context.MODE_PRIVATE) }
    val clipboard = remember(context) { context.getSystemService(ClipboardManager::class.java) }
    var dark by rememberSaveable { mutableStateOf(preferences.getBoolean("dark", false)) }
    var scientific by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf("calculator") }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun notify(message: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    SideEffect {
        (context as? Activity)?.let { activity ->
            WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CalculatorTheme(dark) {
        BackHandler(enabled = page != "calculator") { page = "calculator" }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp)) {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when (page) {
                                "history" -> "计算历史"
                                "settings" -> "设置"
                                else -> "计算器"
                            },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (page == "calculator") {
                            TextButton(onClick = { page = "history" }, modifier = Modifier.testTag("history")) {
                                Text("历史")
                            }
                            TextButton(onClick = { page = "settings" }, modifier = Modifier.testTag("about")) {
                                Text("设置")
                            }
                        } else {
                            TextButton(onClick = { page = "calculator" }, modifier = Modifier.testTag("back")) {
                                Text("返回")
                            }
                        }
                    }
                    when (page) {
                        "history" -> HistoryScreen(
                            history = history,
                            onUse = {
                                model.dispatch(CalculatorAction.UseResult(it.result))
                                page = "calculator"
                            },
                            onDelete = { ids -> model.deleteHistory(ids) { notify("删除失败，请重试") } }
                        )
                        "settings" -> SettingsScreen(dark) {
                            dark = it
                            preferences.edit().putBoolean("dark", it).apply()
                        }
                        else -> CalculatorScreen(
                            state = state,
                            scientific = scientific,
                            onModeChange = { scientific = it },
                            onAction = model::dispatch,
                            onCopy = {
                                if (clipboard == null) {
                                    notify("无法访问剪贴板")
                                } else {
                                    clipboard.setPrimaryClip(ClipData.newPlainText("计算结果", state.result))
                                    notify("已复制结果")
                                }
                            },
                            onPaste = {
                                val text = clipboard?.primaryClip?.getItemAt(0)?.text
                                if (text.isNullOrBlank()) {
                                    notify("剪贴板中没有算式文本")
                                } else {
                                    model.dispatch(CalculatorAction.Paste(text.toString()))
                                }
                            }
                        )
                    }
                }
                SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

internal fun pretty(value: String): String =
    value.replace("sqrt(", "√(").replace('*', '×').replace('/', '÷').replace('-', '−')

@Composable
private fun CalculatorScreen(
    state: CalculatorState,
    scientific: Boolean,
    onModeChange: (Boolean) -> Unit,
    onAction: (CalculatorAction) -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight * 1.35f
        val keyHeight = if (landscape) {
            (maxHeight - 8.dp).coerceAtLeast(272.dp)
        } else {
            (maxHeight * 0.48f).coerceIn(280.dp, 410.dp)
        }
        val scientificHeight = if (scientific) 160.dp else 0.dp
        val displayHeight = (maxHeight - keyHeight - scientificHeight - 16.dp).coerceAtLeast(152.dp)

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
            if (landscape) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f)) {
                        Display(state, scientific, onModeChange, onCopy, onPaste,
                            Modifier.fillMaxWidth().heightIn(min = 128.dp))
                        if (scientific) ScientificKeys(onAction)
                    }
                    Keypad(StandardKeys, onAction, Modifier.weight(1f).height(keyHeight))
                }
            } else {
                Display(state, scientific, onModeChange, onCopy, onPaste, Modifier.fillMaxWidth()
                    .heightIn(min = displayHeight))
                if (scientific) ScientificKeys(onAction)
                Spacer(Modifier.height(8.dp))
                Keypad(StandardKeys, onAction, Modifier.fillMaxWidth().height(keyHeight))
            }
        }
    }
}

@Composable
private fun Display(
    state: CalculatorState,
    scientific: Boolean,
    onModeChange: (Boolean) -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    modifier: Modifier
) {
    Column(modifier, verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.End) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = !scientific,
                onClick = { onModeChange(false) },
                label = { Text("标准") },
                modifier = Modifier.testTag("standard_mode")
            )
            FilterChip(
                selected = scientific,
                onClick = { onModeChange(true) },
                label = { Text("科学") },
                modifier = Modifier.testTag("scientific_mode")
            )
            if (scientific) {
                Text("DEG", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.semantics { contentDescription = "角度制" })
            }
        }
        val expressionScroll = rememberScrollState()
        LaunchedEffect(state.expression, expressionScroll.maxValue) {
            if (expressionScroll.maxValue != Int.MAX_VALUE) expressionScroll.scrollTo(expressionScroll.maxValue)
        }
        Text(
            pretty(state.expression.ifEmpty { "0" }),
            modifier = Modifier.horizontalScroll(expressionScroll).testTag("expression"),
            fontSize = if (state.evaluated) 22.sp else 34.sp,
            lineHeight = 38.sp,
            maxLines = 1,
            softWrap = false,
            color = if (state.evaluated) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground
        )
        if (state.evaluated) {
            Text(
                state.result,
                modifier = Modifier.horizontalScroll(rememberScrollState()).testTag("result"),
                fontSize = if (state.result.length > 14) 34.sp else 48.sp,
                lineHeight = 52.sp,
                maxLines = 1,
                softWrap = false,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        state.error?.let {
            Text(it, modifier = Modifier.testTag("status"), color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onPaste, modifier = Modifier.testTag("paste")) { Text("粘贴算式") }
            if (state.evaluated) {
                TextButton(onClick = onCopy, modifier = Modifier.testTag("copy")) { Text("复制结果") }
            }
        }
    }
}

private enum class KeyKind { Number, Action, Operator, Function, Equals }

private data class Key(
    val label: String,
    val tag: String,
    val action: CalculatorAction,
    val kind: KeyKind
)

private fun digit(value: Char) = Key(value.toString(), value.toString(), CalculatorAction.Digit(value), KeyKind.Number)

private fun operator(label: String, tag: String, value: Char) =
    Key(label, tag, CalculatorAction.Operator(value), KeyKind.Operator)

private fun function(label: String, value: ScientificFunction) =
    Key(label, value.token, CalculatorAction.Function(value), KeyKind.Function)

private val StandardKeys = listOf(
    listOf(Key("AC", "clear", CalculatorAction.Clear, KeyKind.Action),
        Key("( )", "parenthesis", CalculatorAction.Parenthesis, KeyKind.Action),
        Key("⌫", "delete", CalculatorAction.Backspace, KeyKind.Action), operator("÷", "divide", '/')),
    listOf(digit('7'), digit('8'), digit('9'), operator("×", "multiply", '*')),
    listOf(digit('4'), digit('5'), digit('6'), operator("−", "subtract", '-')),
    listOf(digit('1'), digit('2'), digit('3'), operator("+", "add", '+')),
    listOf(Key("±", "sign", CalculatorAction.ToggleSign, KeyKind.Action), digit('0'),
        Key(".", "decimal", CalculatorAction.Decimal, KeyKind.Number), Key("=", "equals", CalculatorAction.Equals, KeyKind.Equals))
)

private val ScientificKeyRows = listOf(
    listOf(function("sin", ScientificFunction.SIN), function("cos", ScientificFunction.COS),
        function("tan", ScientificFunction.TAN)),
    listOf(function("√", ScientificFunction.SQRT), function("log", ScientificFunction.LOG),
        function("ln", ScientificFunction.LN)),
    listOf(operator("^", "power", '^'), Key("π", "pi", CalculatorAction.Constant('π'), KeyKind.Function),
        Key("e", "e", CalculatorAction.Constant('e'), KeyKind.Function))
)

@Composable
private fun ScientificKeys(onAction: (CalculatorAction) -> Unit) {
    Keypad(ScientificKeyRows, onAction, Modifier.fillMaxWidth().height(160.dp))
}

@Composable
private fun Keypad(rows: List<List<Key>>, onAction: (CalculatorAction) -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    val (background, foreground) = when (key.kind) {
                        KeyKind.Equals -> colors.primary to colors.onPrimary
                        KeyKind.Operator -> colors.secondaryContainer to colors.onSecondaryContainer
                        KeyKind.Action, KeyKind.Function -> colors.surfaceVariant to colors.onSurfaceVariant
                        KeyKind.Number -> colors.surfaceContainerHighest to colors.onSurface
                    }
                    Button(
                        onClick = { onAction(key.action) },
                        modifier = Modifier.weight(1f).fillMaxHeight().testTag("key_${key.tag}"),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = background, contentColor = foreground)
                    ) {
                        Text(key.label, fontSize = when (key.kind) {
                            KeyKind.Number -> 36.sp
                            KeyKind.Function -> 21.sp
                            KeyKind.Action -> 24.sp
                            else -> 30.sp
                        }, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(dark: Boolean, onDarkChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("深色主题", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = dark, onCheckedChange = onDarkChange, modifier = Modifier.testTag("dark_mode")
            .semantics { contentDescription = "深色主题" })
    }
}
