@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.moneytrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneytrack.app.data.Kind
import com.moneytrack.app.ui.*
import com.moneytrack.app.ui.theme.CreditGreen
import com.moneytrack.app.ui.theme.ExpenseRed
import com.moneytrack.app.util.Dates
import com.moneytrack.app.util.Fmt
import java.time.DayOfWeek
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private data class Slot(val label: String, val expense: Double, val credit: Double)

@Composable
fun StatsScreen() {
    val vm = appVm { StatsVm(it.repo) }
    val period by vm.period.collectAsStateWithLifecycle()
    val anchor by vm.anchor.collectAsStateWithLifecycle()
    val kind by vm.kind.collectAsStateWithLifecycle()
    val txns by vm.txns.collectAsStateWithLifecycle()
    val cats by vm.cats.collectAsStateWithLifecycle()
    val cur = LocalCurrency.current
    val isExpense = kind == Kind.EXPENSE
    val ym = YearMonth.from(anchor)
    val short = DateTimeFormatter.ofPattern("dd MMM", Locale.getDefault())

    val title = when (period) {
        Period.WEEK -> {
            val s = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            s.format(short) + " - " + s.plusDays(6).format(short)
        }
        Period.MONTH -> Dates.monthTitle(ym)
        Period.YEAR -> anchor.year.toString()
    }

    val slots = remember(txns, period, anchor) {
        val n = when (period) { Period.WEEK -> 7; Period.MONTH -> ym.lengthOfMonth(); Period.YEAR -> 12 }
        val weekStart = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        (0 until n).map { k ->
            val inSlot = txns.filter {
                val d = Dates.toDate(it.dateMillis)
                when (period) {
                    Period.WEEK -> d.dayOfWeek.value - 1 == k
                    Period.MONTH -> d.dayOfMonth - 1 == k
                    Period.YEAR -> d.monthValue - 1 == k
                }
            }
            val label = when (period) {
                Period.WEEK -> weekStart.plusDays(k.toLong()).format(DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.getDefault()))
                Period.MONTH -> ym.atDay(k + 1).format(DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.getDefault()))
                Period.YEAR -> Month.of(k + 1).getDisplayName(TextStyle.FULL, Locale.getDefault())
            }
            Slot(
                label,
                inSlot.filter { it.kind == Kind.EXPENSE }.sumOf { it.amount },
                inSlot.filter { it.kind == Kind.CREDIT }.sumOf { it.amount }
            )
        }
    }
    val chosen = remember(txns, kind) { txns.filter { it.kind == kind } }
    val total = chosen.sumOf { it.amount }
    val byCategory = remember(chosen) {
        chosen.groupBy { it.categoryId }.map { it.key to it.value.sumOf { t -> t.amount } }
            .sortedByDescending { it.second }
    }
    val accent = if (isExpense) ExpenseRed else CreditGreen

    Scaffold(topBar = { TopAppBar(title = { Text("Stats") }) }) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isExpense, onClick = { vm.kind.value = Kind.EXPENSE }, label = { Text("Expense") })
                    FilterChip(selected = !isExpense, onClick = { vm.kind.value = Kind.CREDIT }, label = { Text("Income") })
                    Spacer(Modifier.weight(1f))
                    FilterChip(selected = period == Period.WEEK, onClick = { vm.period.value = Period.WEEK }, label = { Text("Week") })
                    FilterChip(selected = period == Period.MONTH, onClick = { vm.period.value = Period.MONTH }, label = { Text("Month") })
                    FilterChip(selected = period == Period.YEAR, onClick = { vm.period.value = Period.YEAR }, label = { Text("Year") })
                }
            }
            item { Switcher(title, onPrev = { vm.shift(-1) }, onNext = { vm.shift(1) }) }

            item {
                Card {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Donut(
                            byCategory.map { it.second },
                            if (isExpense) "Expense" else "Income",
                            Fmt.money(total, cur)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (byCategory.isEmpty()) Text("No data in this period.")
                            byCategory.take(5).forEachIndexed { i, (id, sum) ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Palette[i % Palette.size]))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        (cats[id]?.name ?: "?"), Modifier.weight(1f), maxLines = 1,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text((sum / total * 100).toInt().toString() + "%", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card {
                    Column(Modifier.padding(16.dp)) {
                        SectionTitle(if (isExpense) "Spending trend" else "Income trend")
                        Spacer(Modifier.height(12.dp))
                        BarChart(slots.map { if (isExpense) it.expense else it.credit }, color = accent)
                        Spacer(Modifier.height(4.dp))
                        when (period) {
                            Period.WEEK -> Row(Modifier.fillMaxWidth()) {
                                listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Period.YEAR -> Row(Modifier.fillMaxWidth()) {
                                "JFMAMJJASOND".forEach {
                                    Text(it.toString(), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Period.MONTH -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("1", style = MaterialTheme.typography.labelSmall)
                                Text(slots.size.toString(), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            item { SectionTitle("By source") }
            item {
                Card {
                    if (byCategory.isEmpty()) Empty("Nothing recorded.")
                    else Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        byCategory.forEachIndexed { i, (id, sum) ->
                            val c = cats[id]
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text((c?.emoji ?: "") + " " + (c?.name ?: "Unknown"))
                                    Text(Fmt.money(sum, cur), fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { (sum / total).toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                    color = Palette[i % Palette.size]
                                )
                            }
                        }
                    }
                }
            }

            item { SectionTitle(if (period == Period.YEAR) "Month by month" else "Day by day") }
            item {
                val active = slots.filter { it.expense > 0 || it.credit > 0 }.reversed()
                Card {
                    if (active.isEmpty()) Empty("Nothing recorded.")
                    else Column {
                        active.forEach { r ->
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(r.label, Modifier.weight(1f))
                                if (r.credit > 0) Text("+" + Fmt.money(r.credit, cur), color = CreditGreen)
                                Spacer(Modifier.width(12.dp))
                                Text("-" + Fmt.money(r.expense, cur), color = ExpenseRed, fontWeight = FontWeight.SemiBold)
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}
