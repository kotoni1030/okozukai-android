package jp.local.okozukai.ui

import android.app.DatePickerDialog
import android.content.DialogInterface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import jp.local.okozukai.data.local.Category
import jp.local.okozukai.data.local.Entry
import jp.local.okozukai.model.amount
import jp.local.okozukai.model.cleanText
import jp.local.okozukai.model.date
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val editorDayLabel = DateTimeFormatter.ofPattern("M月d日", Locale.JAPAN)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EntryEditor(
    old: Entry?,
    categories: List<Category>,
    busy: Boolean,
    generation: Long,
    save: (String?, String, String, String, String, String, Long) -> Unit,
    delete: (String, Long) -> Unit,
    close: () -> Unit,
) {
    val expected = rememberSaveable { generation }
    val initialKind = old?.kind ?: "EXPENSE"
    val initialMoney = old?.amountYen?.toString().orEmpty()
    val initialCategory = old?.categoryId.orEmpty()
    val initialNote = old?.note.orEmpty()
    val today = LocalDate.now()
    val initialDay = rememberSaveable { old?.let { LocalDate.ofEpochDay(it.dateEpochDay) }?.toString() ?: today.toString() }
    var kind by rememberSaveable { mutableStateOf(initialKind) }
    var money by rememberSaveable { mutableStateOf(initialMoney) }
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    var day by rememberSaveable { mutableStateOf(initialDay) }
    var note by rememberSaveable { mutableStateOf(initialNote) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var moneyTouched by rememberSaveable { mutableStateOf(false) }
    var manualDate by rememberSaveable { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    var discarding by remember { mutableStateOf(false) }

    val dirty = kind != initialKind || money != initialMoney ||
        category != initialCategory || day != initialDay || note != initialNote
    val requestClose: () -> Unit = { if (!busy) { if (dirty) discarding = true else close() } }
    BackHandler { requestClose() }

    val colors = MaterialTheme.colorScheme
    val checkedDay = runCatching { date(day) }
    val parsedDay = checkedDay.getOrNull()
    val dayError = checkedDay.exceptionOrNull()?.message
    val amountError = runCatching { amount(money) }.exceptionOrNull()?.message
    val noteError = runCatching { cleanText(note, 0, 200) }.exceptionOrNull()?.message
    val valid = amountError == null && parsedDay != null && category.isNotEmpty() && noteError == null

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                if (old == null) "記録を追加" else "記録を編集",
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
            )
            TextButton(onClick = requestClose, enabled = !busy) { Text("キャンセル") }
        }
        HorizontalDivider(color = colors.outlineVariant)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LedgerPanel(highlighted = true) {
                Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((value, label) in listOf("EXPENSE" to "支出", "INCOME" to "収入")) {
                        EditorOption(
                            label, selected = kind == value, enabled = !busy, color = entryColor(value),
                            onClick = {
                                if (kind != value) {
                                    kind = value
                                    category = ""
                                }
                            },
                        )
                    }
                }
                EntryAmountField(
                    money, { moneyTouched = true; money = it }, kind, busy, autoFocus = old == null,
                    error = amountError.takeIf { attempted || moneyTouched },
                )
            }
            LedgerPanel {
                Text("カテゴリ", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    maxItemsInEachRow = 3,
                ) {
                    categories.filter { it.kind == kind && (it.isActive || it.id == old?.categoryId) }.forEach { item ->
                        val selected = category == item.id
                        EditorOption(
                            item.name, selected, !busy, if (selected) entryColor(kind) else colors.onSurface,
                            modifier = Modifier.fillMaxWidth(.32f),
                            onClick = { category = item.id },
                            showUnselectedDivider = true,
                        )
                    }
                }
                if (attempted && category.isEmpty()) Text(
                    "カテゴリを選択してください", color = colors.error, style = MaterialTheme.typography.bodySmall,
                )
            }
            LedgerPanel {
                val context = LocalContext.current
                TextButton(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(0.dp),
                    enabled = !busy,
                    onClick = {
                        val current = parsedDay ?: today
                        DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                day = LocalDate.of(year, month + 1, dayOfMonth).toString()
                                manualDate = false
                            },
                            current.year, current.monthValue - 1, current.dayOfMonth,
                        ).apply {
                            val zone = ZoneId.systemDefault()
                            datePicker.minDate = LocalDate.of(1900, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
                            datePicker.maxDate = LocalDate.of(2199, 12, 31).atStartOfDay(zone).toInstant().toEpochMilli()
                            setButton(DialogInterface.BUTTON_NEUTRAL, "直接入力") { _, _ -> manualDate = true }
                        }.show()
                    },
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("日付", Modifier.weight(1f), color = if (busy) colors.onSurfaceVariant else colors.onSurface)
                        val label = when (parsedDay) {
                            null -> "日付を選ぶ"
                            today -> "今日 · ${today.format(editorDayLabel)} ›"
                            else -> "${parsedDay.year}年${parsedDay.format(editorDayLabel)} ›"
                        }
                        Text(label, Modifier.weight(2f), textAlign = TextAlign.End,
                            color = if (busy) colors.onSurfaceVariant else colors.primary)
                    }
                }
                if (manualDate) {
                    TextField(
                        day, { day = it }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
                        label = { Text("日付（YYYY-MM-DD）") }, isError = dayError != null,
                        supportingText = dayError?.let { { Text(it) } },
                        colors = ledgerFieldColors(),
                    )
                }
                TextField(
                    note, { note = it }, Modifier.fillMaxWidth(), enabled = !busy,
                    label = { Text("メモ（任意）") }, isError = noteError != null,
                    supportingText = noteError?.let { { Text(it) } },
                    colors = ledgerFieldColors(), maxLines = 5,
                )
            }
            if (attempted && !valid) Text("入力内容を確認してください", color = colors.error)
            if (old != null) TextButton(onClick = { removing = true }, enabled = !busy) {
                Text("この記録を削除", color = colors.error)
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            Button(
                onClick = {
                    attempted = true
                    if (valid) save(old?.id, kind, money, category, day, note, expected)
                },
                enabled = !busy,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(if (busy) "保存中" else "保存") }
        }
    }
    if (discarding) Confirm("変更の破棄", "入力途中の変更を破棄しますか？", busy, { discarding = false }) {
        discarding = false
        close()
    }
    if (removing && old != null) Confirm(
        "記録の削除", "${LocalDate.ofEpochDay(old.dateEpochDay)}の${yen(old.amountYen)}を削除します。",
        busy, { removing = false },
    ) { removing = false; delete(old.id, expected) }
}

@Composable
private fun EditorOption(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    showUnselectedDivider: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.heightIn(min = 48.dp)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            label, Modifier.padding(horizontal = 4.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
            color = if (enabled) color else colors.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
        HorizontalDivider(
            Modifier.widthIn(min = 42.dp).then(if (showUnselectedDivider) Modifier.fillMaxWidth() else Modifier.width(42.dp)),
            color = when {
                selected -> color
                showUnselectedDivider -> colors.outlineVariant
                else -> Color.Transparent
            },
        )
    }
}

@Composable
private fun EntryAmountField(
    value: String,
    change: (String) -> Unit,
    kind: String,
    busy: Boolean,
    autoFocus: Boolean,
    error: String?,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        if (autoFocus) {
            focus.requestFocus()
            keyboard?.show()
        }
    }
    val tint = entryColor(kind)
    TextField(
        value, change, Modifier.fillMaxWidth().focusRequester(focus), enabled = !busy, singleLine = true,
        textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
        label = { Text("金額（円）") }, suffix = { if (value.isNotEmpty()) Text("円", color = tint) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        isError = error != null, supportingText = error?.let { { Text(it) } },
        colors = ledgerFieldColors(tint, labelTint = tint),
    )
}

@Composable
private fun ledgerFieldColors(
    tint: Color = MaterialTheme.colorScheme.onSurface,
    labelTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
): TextFieldColors {
    val colors = MaterialTheme.colorScheme
    return TextFieldDefaults.colors(
        focusedTextColor = tint,
        unfocusedTextColor = tint,
        focusedLabelColor = labelTint,
        unfocusedLabelColor = labelTint,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        errorContainerColor = Color.Transparent,
        unfocusedIndicatorColor = colors.outlineVariant,
    )
}
