@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.moneytrack.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneytrack.app.data.Category
import com.moneytrack.app.ui.*
import com.moneytrack.app.ui.theme.CreditGreen
import com.moneytrack.app.ui.theme.ExpenseRed
import com.moneytrack.app.util.Fmt
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun BudgetScreen() {
    val vm = appVm { BudgetVm(it.repo) }
    val s by vm.state.collectAsStateWithLifecycle()
    val budget by vm.budget.collectAsStateWithLifecycle()
    val cur = LocalCurrency.current
    var editBudget by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Category?>(null) }

    Scaffold(topBar = { TopAppBar(title = { Text("Budget") }) }) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            SectionTitle("Monthly budget", Modifier.weight(1f))
                            TextButton(onClick = { editBudget = true }) { Text(if (budget > 0) "Edit" else "Set") }
                        }
                        if (budget > 0) {
                            LimitBar("This month", s.monthSpent, budget)
                            val left = budget - s.monthSpent
                            if (left >= 0) {
                                Text(Fmt.money(left, cur) + " left", color = CreditGreen, fontWeight = FontWeight.SemiBold)
                                val daysLeft = YearMonth.now().lengthOfMonth() - LocalDate.now().dayOfMonth + 1
                                Text(
                                    "About " + Fmt.money(left / daysLeft, cur) + " per day for the rest of the month.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                Text("Over budget by " + Fmt.money(-left, cur), color = ExpenseRed, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Text("Set one number to cap all your spending this month. You get an alert when it nears or crosses.")
                        }
                    }
                }
            }
            item { SectionTitle("Limits per source") }
            item { Text("Tap a source to set a weekly or monthly limit.", style = MaterialTheme.typography.bodySmall) }
            items(s.rows, key = { it.cat.id }) { row ->
                Card(Modifier.fillMaxWidth().clickable { editing = row.cat }) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(row.cat.emoji + "  " + row.cat.name, fontWeight = FontWeight.SemiBold)
                        val w = row.cat.weeklyLimit
                        val m = row.cat.monthlyLimit
                        if (w == null && m == null) {
                            Text(
                                "No limit \u2022 spent " + Fmt.money(row.month, cur) + " this month",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        w?.let { LimitBar("This week", row.week, it) }
                        m?.let { LimitBar("This month", row.month, it) }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (editBudget) {
        var text by remember { mutableStateOf(if (budget > 0) Fmt.money(budget, "").replace(",", "") else "") }
        AlertDialog(
            onDismissRequest = { editBudget = false },
            title = { Text("Monthly budget") },
            text = {
                OutlinedTextField(
                    text, { text = it }, singleLine = true, label = { Text("Amount (e.g. 20000 or 20k)") },
                    prefix = { Text(cur) }
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.setBudget(Fmt.parse(text) ?: 0.0); editBudget = false }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (budget > 0) TextButton(onClick = { vm.setBudget(0.0); editBudget = false }) { Text("Remove") }
                    TextButton(onClick = { editBudget = false }) { Text("Cancel") }
                }
            }
        )
    }

    editing?.let { c ->
        CategoryDialog(
            initial = c,
            onDismiss = { editing = null },
            onSave = { vm.saveCategory(it); editing = null },
            onDelete = null
        )
    }
}
