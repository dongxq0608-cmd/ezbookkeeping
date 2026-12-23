package com.ezbook.mobile.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ezbook.mobile.ui.components.HorizontalDivider
import com.ezbook.mobile.ui.components.LoadingBox
import com.ezbook.mobile.ui.theme.LedgerColors
import com.ezbook.mobile.ui.theme.LocalLedgerColors
import com.ezbook.mobile.util.Dates
import com.ezbook.mobile.util.Fmt
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    onOpenSettings: () -> Unit,
    viewModel: OverviewViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalLedgerColors.current
    val today = remember { LocalDate.now() }
    var selectedDate by remember { mutableStateOf(today) }

    LaunchedEffect(Unit) { viewModel.onEnter() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "概览",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "${today.monthValue}月${today.dayOfMonth}日 ${weekdayText(today.dayOfWeek)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "我的",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                state.loading && !state.hasData -> LoadingBox()

                state.error != null && !state.hasData -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = state.error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TextButton(onClick = { viewModel.refresh() }) { Text("重试") }
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
                ) {
                    state.error?.let { message ->
                        item {
                            Text(
                                text = message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                            )
                        }
                    }

                    item {
                        MonthCalendarCard(
                            year = today.year,
                            month = today.monthValue,
                            selectedDate = selectedDate,
                            stats = state.dayStats,
                            currency = state.currency,
                            onSelect = { selectedDate = it }
                        )
                    }
                    item { RangeCard(state, colors) }
                }
            }
        }
    }
}

private fun weekdayText(dayOfWeek: DayOfWeek): String =
    dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.SIMPLIFIED_CHINESE)

/* ------------------------- 收支日历 ------------------------- */

/** 首页收支日历：直接展示当月每日的支出 / 收入，点击某天高亮查看当日合计 */
@Composable
private fun MonthCalendarCard(
    year: Int,
    month: Int,
    selectedDate: LocalDate,
    stats: Map<LocalDate, CalendarDayStat>,
    currency: String,
    onSelect: (LocalDate) -> Unit
) {
    val ledgerColors = LocalLedgerColors.current
    val monthStart = LocalDate.of(year, month, 1)
    // 周一作为一周的第一天
    val leading = (monthStart.dayOfWeek.value + 6) % 7
    val daysInMonth = monthStart.lengthOfMonth()
    val today = LocalDate.now()

    val cells = remember(year, month) {
        val list = ArrayList<LocalDate?>(42)
        repeat(leading) { list.add(null) }
        for (day in 1..daysInMonth) {
            list.add(monthStart.withDayOfMonth(day))
        }
        while (list.size % 7 != 0) {
            list.add(null)
        }
        list
    }
    val selectedStat = stats[selectedDate]
    val selectedIncome = selectedStat?.income ?: 0L
    val selectedExpense = selectedStat?.expense ?: 0L

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Dates.monthLabel(year, month),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.weight(1f))
                if (selectedIncome > 0) {
                    Text(
                        text = "+${Fmt.moneyWithSymbol(selectedIncome, currency)}",
                        fontSize = 11.sp,
                        color = ledgerColors.income
                    )
                }
                if (selectedIncome > 0 && selectedExpense > 0) {
                    Spacer(Modifier.width(8.dp))
                }
                if (selectedExpense > 0) {
                    Text(
                        text = "-${Fmt.moneyWithSymbol(selectedExpense, currency)}",
                        fontSize = 11.sp,
                        color = ledgerColors.expense
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            cells.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        if (date == null) {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            )
                        } else {
                            CalendarDayCell(
                                modifier = Modifier.weight(1f),
                                date = date,
                                stat = stats[date],
                                selected = date == selectedDate,
                                isToday = date == today,
                                onClick = { onSelect(date) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 日历中的单日格子：日期 + 当日支出 / 收入 */
@Composable
private fun CalendarDayCell(
    date: LocalDate,
    stat: CalendarDayStat?,
    selected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ledgerColors = LocalLedgerColors.current
    val income = stat?.income ?: 0L
    val expense = stat?.expense ?: 0L
    val background = when {
        selected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else -> Color.Transparent
    }

    Column(
        modifier = modifier
            .height(48.dp)
            .padding(2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = if (selected || isToday) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1
        )
        if (expense > 0) {
            Text(
                text = "-${Fmt.compactMoney(expense)}",
                fontSize = 7.5.sp,
                lineHeight = 9.sp,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                } else {
                    ledgerColors.expense
                },
                maxLines = 1
            )
        }
        if (income > 0) {
            Text(
                text = "+${Fmt.compactMoney(income)}",
                fontSize = 7.5.sp,
                lineHeight = 9.sp,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                } else {
                    ledgerColors.income
                },
                maxLines = 1
            )
        }
    }
}

/* ------------------------- 今天 / 本周 / 本月 / 今年 ------------------------- */

@Composable
private fun RangeCard(state: OverviewUiState, colors: LedgerColors) {
    val ranges = remember { listOf(OverviewRange.TODAY, OverviewRange.WEEK, OverviewRange.MONTH, OverviewRange.YEAR) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp)) {
                Spacer(Modifier.weight(1f))
                Text(
                    text = "支出",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1.2f)
                )
                Text(
                    text = "收入",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1.2f)
                )
            }

            ranges.forEachIndexed { index, range ->
                val stat = state.stat(range)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = range.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = Fmt.moneyWithSymbol(stat.expense, state.currency),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.expense,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1.2f)
                    )
                    Text(
                        text = Fmt.moneyWithSymbol(stat.income, state.currency),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.income,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1.2f)
                    )
                }
                if (index < ranges.lastIndex) {
                    HorizontalDivider()
                }
            }
        }
    }
}
