package jp.local.okozukai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import jp.local.okozukai.data.local.DayTotals
import jp.local.okozukai.data.local.Entry
import jp.local.okozukai.data.repository.MonthData
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayLabel = DateTimeFormatter.ofPattern("M月d日", Locale.JAPAN)
private val chartColors = listOf(
    Color(0xFFC4586C), Color(0xFFE7B575), Color(0xFF6F9B84), Color(0xFF8D9FCC),
    Color(0xFFB38BBA), Color(0xFFBCA36A), Color(0xFF82ABA8),
)

@Composable
internal fun History(
    data: MonthData,
    rows: List<Entry>,
    hasMore: Boolean,
    busy: Boolean,
    filter: String?,
    clearFilter: () -> Unit,
    more: () -> Unit,
    edit: (Entry) -> Unit,
) {
    val names = remember(data.categories) { data.categories.associate { it.id to it.name } }
    val days = remember(data.days) { data.days.associateBy { it.dateEpochDay } }
    val colors = MaterialTheme.colorScheme
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 80.dp),
    ) {
        item {
            MonthOverview(data, names)
            Spacer(Modifier.height(12.dp))
        }
        if (filter != null) item {
            LedgerPanel {
                Text("絞り込み：${names[filter] ?: "カテゴリ"}", fontWeight = FontWeight.SemiBold)
                Text("絞り込み結果 ${yen(data.categoryTotals.find { it.categoryId == filter }?.total ?: 0)}")
                TextButton(onClick = clearFilter, enabled = !busy) { Text("絞り込みを解除") }
            }
            Spacer(Modifier.height(12.dp))
        }
        item(key = "history-heading") {
            Text(
                "日別の記録",
                Modifier.historyOutline(colors.outlineVariant, top = true)
                    .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 4.dp),
                style = MaterialTheme.typography.titleSmall,
            )
        }
        if (rows.isEmpty() && !busy) item {
            Text(
                "まだ記録がありません",
                Modifier.historyOutline(colors.outlineVariant).padding(horizontal = 12.dp, vertical = 8.dp),
                color = colors.onSurfaceVariant,
            )
        }
        itemsIndexed(rows, key = { _, entry -> entry.id }) { index, entry ->
            val firstOfDay = rows.getOrNull(index - 1)?.dateEpochDay != entry.dateEpochDay
            Column(Modifier.historyOutline(colors.outlineVariant).padding(horizontal = 12.dp)) {
                if (firstOfDay) {
                    if (index != 0) HorizontalDivider(Modifier.padding(vertical = 4.dp), color = colors.outlineVariant)
                    DayHeading(entry.dateEpochDay, days[entry.dateEpochDay])
                }
                EntryRow(entry, names[entry.categoryId] ?: "カテゴリ", busy) { edit(entry) }
            }
        }
        item(key = "history-footer") {
            Spacer(Modifier.historyOutline(colors.outlineVariant, bottom = true).height(10.dp))
            if (hasMore) TextButton(onClick = more, enabled = !busy) { Text("続きを読む") }
        }
    }
}

// 枠を各行で描くと、同じ日に記録が集中しても明細を行単位で遅延描画できる。
private fun Modifier.historyOutline(color: Color, top: Boolean = false, bottom: Boolean = false) =
    fillMaxWidth().drawBehind {
        val stroke = 1.dp.toPx()
        val inset = stroke / 2
        val radius = 10.dp.toPx()
        val y = if (top) inset else -radius
        val end = if (bottom) size.height - inset else size.height + radius
        clipRect {
            drawRoundRect(
                color = color,
                topLeft = Offset(inset, y),
                size = Size(size.width - stroke, end - y),
                cornerRadius = CornerRadius(radius),
                style = Stroke(stroke),
            )
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthOverview(data: MonthData, names: Map<String, String>) {
    val expense = data.totals.expense
    val income = data.totals.income
    val expenseColor = entryColor("EXPENSE")
    LedgerPanel(highlighted = true) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text("今月の支出", color = expenseColor, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.CenterVertically))
            Text(yen(expense), color = expenseColor, style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold)
        }
        val parts = data.categoryTotals
        if (parts.isNotEmpty() && expense > 0L) {
            Row(Modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                parts.forEachIndexed { index, part ->
                    val color = chartColors[index % chartColors.size]
                    Box(Modifier.weight(part.total.toFloat()).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(color))
                }
            }
            parts.forEachIndexed { index, part ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(RoundedCornerShape(2.dp)).background(chartColors[index % chartColors.size]))
                    Spacer(Modifier.width(6.dp))
                    Text(names[part.categoryId] ?: "カテゴリ", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.width(8.dp))
                    val percentage = String.format(Locale.JAPAN, "%.1f%%", part.total.toDouble() / expense * 100)
                    Text("${yen(part.total)}  $percentage", color = expenseColor,
                        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End)
                }
            }
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("収入 ${yen(income)}", color = entryColor("INCOME"), style = MaterialTheme.typography.labelMedium)
            Text("収支 ${yen(income - expense)}", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayHeading(epochDay: Long, totals: DayTotals?) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            LocalDate.ofEpochDay(epochDay).format(dayLabel),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium,
        )
        if (totals != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (totals.income > 0L) Text("収入 ${yen(totals.income)}",
                    color = entryColor("INCOME"), style = MaterialTheme.typography.labelSmall)
                if (totals.expense > 0L) Text("支出 ${yen(totals.expense)}",
                    color = entryColor("EXPENSE"), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun EntryRow(entry: Entry, category: String, busy: Boolean, edit: () -> Unit) {
    val income = entry.kind == "INCOME"
    val signedAmount = (if (income) "＋" else "−") + yen(entry.amountYen)
    val spokenAmount = (if (income) "収入 " else "支出 ") + yen(entry.amountYen)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(enabled = !busy, onClickLabel = "記録を編集", onClick = edit)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(category, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            if (entry.note.isNotEmpty()) Text(entry.note, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            signedAmount,
            Modifier.widthIn(max = 184.dp).semantics { contentDescription = spokenAmount },
            style = MaterialTheme.typography.bodyMedium,
            color = entryColor(entry.kind),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
        )
    }
}
