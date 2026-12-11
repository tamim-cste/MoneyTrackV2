@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.moneytrack.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneytrack.app.data.Account
import com.moneytrack.app.ui.*
import com.moneytrack.app.ui.theme.ExpenseRed
import com.moneytrack.app.util.Fmt

@Composable
fun AccountsScreen() {
    val vm = appVm { AccountsVm(it.repo) }
    val rows by vm.rows.collectAsStateWithLifecycle()
    val cur = LocalCurrency.current
    var editing by remember { mutableStateOf<Account?>(null) }
    val total = rows.sumOf { it.balance }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Accounts") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = Account(name = "", emoji = "\uD83D\uDCB5") }) {
                Icon(Icons.Filled.Add, "New account")
            }
        }
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Text("Total assets", style = MaterialTheme.typography.labelLarge)
                        Text(
                            Fmt.money(total, cur), style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold, color = if (total < 0) ExpenseRed else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            item {
                Card {
                    Column {
                        rows.forEachIndexed { i, r ->
                            Row(
                                Modifier.fillMaxWidth().clickable { editing = r.acc }.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(r.acc.emoji, fontSize = 26.sp)
                                Spacer(Modifier.width(12.dp))
                                Text(r.acc.name, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                                Text(
                                    Fmt.money(r.balance, cur), fontWeight = FontWeight.SemiBold,
                                    color = if (r.balance < 0) ExpenseRed else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (i < rows.lastIndex) HorizontalDivider()
                        }
                        if (rows.isEmpty()) Empty("No accounts yet.")
                    }
                }
            }
            item {
                Text(
                    "Each entry you add is taken from (or added to) the account you choose, so balances stay up to date.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    editing?.let { a ->
        var name by remember { mutableStateOf(a.name) }
        var emoji by remember { mutableStateOf(a.emoji) }
        var opening by remember {
            mutableStateOf(if (a.openingBalance == 0.0) "" else Fmt.money(a.openingBalance, "").replace(",", ""))
        }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (a.id == 0L) "New account" else "Edit account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(emoji, { emoji = it.take(4) }, label = { Text("Icon") }, singleLine = true, modifier = Modifier.width(84.dp))
                        OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(
                        opening, { opening = it }, label = { Text("Opening balance") }, prefix = { Text(cur) },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (a.id != 0L) Text(
                        "Deleting an account that has entries archives it. You always keep at least one account.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isBlank()) { error = "Name is required"; return@TextButton }
                    vm.save(a.copy(name = name.trim(), emoji = emoji.ifBlank { "\uD83D\uDCB5" }, openingBalance = Fmt.parse(opening) ?: 0.0))
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (a.id != 0L) TextButton(onClick = { vm.remove(a); editing = null }) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { editing = null }) { Text("Cancel") }
                }
            }
        )
    }
}
