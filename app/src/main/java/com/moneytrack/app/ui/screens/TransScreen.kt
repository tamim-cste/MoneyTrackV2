@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.moneytrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.moneytrack.app.data.Category
import com.moneytrack.app.data.Kind
import com.moneytrack.app.data.Txn
import com.moneytrack.app.ui.*
import com.moneytrack.app.ui.theme.CreditGreen
import com.moneytrack.app.ui.theme.ExpenseRed
import com.moneytrack.app.util.Dates
import com.moneytrack.app.util.Fmt
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TransScreen(nav: NavController) {
    val vm = appVm { TransVm(it.repo) }
    val month by vm.month.collectAsStateWithLifecycle()
    val txns by vm.txns.collectAsStateWithLifecycle()
    val cats by vm.cats.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    var selDay by remember(month) { mutableStateOf<LocalDate?>(null) }

    val income = txns.filter { it.kind == Kind.CREDIT }.sumOf { it.amount }
    val expense = txns.filter { it.kind == Kind.EXPENSE }.sumOf { it.amount }
    val open: (Txn) -> Unit = { nav.navigate(Routes.form(it.kind, it.id)) }

    Scaffold(
        topBar = {
            TopAppBar(title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppLogo(32.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("MoneyTrack", fontWeight = FontWeight.Bold)
                }
            })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { nav.navigate(Routes.form(Kind.EXPENSE)) }) {
                Icon(Icons.Filled.Add, "Add")
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad)) {
            Switcher(
                Dates.monthTitle(month),
                onPrev = { vm.month.value = month.minusMonths(1) },
                onNext = { vm.month.value = month.plusMonths(1) }
            )
            SummaryStrip(income, expense)
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Daily") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Calendar") })
            }
            if (tab == 0) DailyList(txns, cats, open)
            else CalendarView(month, txns, cats, selDay, { selDay = it }, open)
        }
    }
}

@Composable
private fun DailyList(txns: List<Txn>, cats: Map<Long, Category>, open: (Txn) -> Unit) {
    if (txns.isEmpty()) { Empty("No entries this month.\nTap + to add your first one."); return }
    val groups = txns.groupBy { Dates.toDate(it.dateMillis) }
    val fmt = DateTimeFormatter.ofPattern("dd EEE", Locale.getDefault())
    val cur = LocalCurrency.current
    LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
        groups.forEach { (date, list) ->
            item(key = date.toString()) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(date.format(fmt), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        val inc = list.filter { it.kind == Kind.CREDIT }.sumOf { it.amount }
                        val exp = list.filter { it.kind == Kind.EXPENSE }.sumOf { it.amount }
                        if (inc > 0) Text(Fmt.money(inc, cur), color = CreditGreen, style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(12.dp))
                        if (exp > 0) Text(Fmt.money(exp, cur), color = ExpenseRed, style = MaterialTheme.typography.labelLarge)
                    }
                    list.forEach { t -> TxnRow(t, cats[t.categoryId]) { open(t) } }
                }
            }
        }
    }
}

@Composable
private fun CalendarView(
    ym: java.time.YearMonth,
    txns: List<Txn>,
    cats: Map<Long, Category>,
    selDay: LocalDate?,
    onSelect: (LocalDate) -> Unit,
    open: (Txn) -> Unit
) {
    val byDay = txns.groupBy { Dates.toDate(it.dateMillis) }
    val offset = ym.atDay(1).dayOfWeek.value - 1          // Monday first
    val cells: List<LocalDate?> = List(offset) { null } + (1..ym.lengthOfMonth()).map { ym.atDay(it) }
    val rows = cells.chunked(7)
    val dayTxns = selDay?.let { byDay[it] }.orEmpty()

    LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
        item {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                        Text(it, Modifier.weight(1f), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                rows.forEach { r ->
                    Row(Modifier.fillMaxWidth()) {
                        for (i in 0 until 7) {
                            val d = r.getOrNull(i)
                            val list = d?.let { byDay[it] }.orEmpty()
                            val exp = list.filter { it.kind == Kind.EXPENSE }.sumOf { it.amount }
                            val inc = list.filter { it.kind == Kind.CREDIT }.sumOf { it.amount }
                            val sel = d != null && d == selDay
                            Column(
                                Modifier.weight(1f).height(54.dp).padding(1.dp)
                                    .then(if (sel) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)) else Modifier)
                                    .then(if (d != null) Modifier.clickable { onSelect(d) } else Modifier),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (d != null) {
                                    Text(d.dayOfMonth.toString(), fontSize = 13.sp,
                                        fontWeight = if (d == LocalDate.now()) FontWeight.Bold else FontWeight.Normal,
                                        color = if (d == LocalDate.now()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                    if (inc > 0) Text(Fmt.compact(inc), fontSize = 9.sp, color = CreditGreen, maxLines = 1)
                                    if (exp > 0) Text(Fmt.compact(exp), fontSize = 9.sp, color = ExpenseRed, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (selDay == null) item { Empty("Tap a day to see its entries.") }
        else if (dayTxns.isEmpty()) item { Empty("Nothing recorded on this day.") }
        else items(dayTxns, key = { it.id }) { t -> TxnRow(t, cats[t.categoryId]) { open(t) } }
    }
}
