@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.moneytrack.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.moneytrack.app.data.Freq
import com.moneytrack.app.data.Recurring
import com.moneytrack.app.ui.*
import com.moneytrack.app.util.Dates
import com.moneytrack.app.util.Fmt
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun RecurringScreen(nav: NavController) {
    val vm = appVm { RecurringVm(it.repo) }
    val bills by vm.items.collectAsStateWithLifecycle()
    val cats by vm.cats.collectAsStateWithLifecycle()
    val catMap by vm.catMap.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val cur = LocalCurrency.current
    var editing by remember { mutableStateOf<Recurring?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Recurring bills") },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                val cat = cats.firstOrNull { it.kind == com.moneytrack.app.data.Kind.EXPENSE }
                val acc = accounts.firstOrNull()
                if (cat != null && acc != null) {
                    editing = Recurring(
                        amount = 0.0, categoryId = cat.id, accountId = acc.id, purpose = "", place = "",
                        frequency = Freq.MONTHLY, nextDueMillis = Dates.startOfDay(LocalDate.now().plusDays(1))
                    )
                }
            }) { Icon(Icons.Filled.Add, "New bill") }
        }
    ) { pad ->
        if (bills.isEmpty()) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) {
                Empty("No recurring bills yet.\nAdd your internet, rent or subscriptions and they will be recorded automatically on the due date.")
            }
        } else {
            LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(bills.size) { i ->
                    val r = bills[i]
                    val c = catMap[r.categoryId]
                    Card(Modifier.fillMaxWidth().clickable { editing = r }) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text((c?.emoji ?: "") + " " + r.purpose.ifBlank { c?.name ?: "Bill" }, fontWeight = FontWeight.SemiBold)
                                Text(
                                    Fmt.money(r.amount, cur) + " \u2022 " + r.frequency.lowercase() + " \u2022 next " + Dates.label(r.nextDueMillis),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = r.active, onCheckedChange = { vm.save(r.copy(active = it)) })
                        }
                    }
                }
            }
        }
    }

    editing?.let { r ->
        var amount by remember { mutableStateOf(if (r.amount > 0) Fmt.money(r.amount, "").replace(",", "") else "") }
        var catId by remember { mutableStateOf(r.categoryId) }
        var accId by remember { mutableStateOf(r.accountId) }
        var purpose by remember { mutableStateOf(r.purpose) }
        var place by remember { mutableStateOf(r.place) }
        var freq by remember { mutableStateOf(r.frequency) }
        var due by remember { mutableStateOf(Dates.toDate(r.nextDueMillis)) }
        var showPicker by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (r.id == 0L) "New recurring bill" else "Edit bill") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        amount, { amount = it }, label = { Text("Amount") }, prefix = { Text(cur) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )
                    Text("Source", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        cats.filter { it.kind == com.moneytrack.app.data.Kind.EXPENSE }.forEach { c ->
                            FilterChip(selected = catId == c.id, onClick = { catId = c.id }, label = { Text(c.emoji + " " + c.name) })
                        }
                    }
                    Text("Paid from", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        accounts.forEach { a ->
                            FilterChip(selected = accId == a.id, onClick = { accId = a.id }, label = { Text(a.emoji + " " + a.name) })
                        }
                    }
                    OutlinedTextField(purpose, { purpose = it }, label = { Text("Purpose") }, singleLine = true)
                    OutlinedTextField(place, { place = it }, label = { Text("Paid to / place") }, singleLine = true)
                    Text("Repeats", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = freq == Freq.WEEKLY, onClick = { freq = Freq.WEEKLY }, label = { Text("Weekly") })
                        FilterChip(selected = freq == Freq.MONTHLY, onClick = { freq = Freq.MONTHLY }, label = { Text("Monthly") })
                        FilterChip(selected = freq == Freq.YEARLY, onClick = { freq = Freq.YEARLY }, label = { Text("Yearly") })
                    }
                    OutlinedButton(onClick = { showPicker = true }) { Text("Next due: " + due.toString()) }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val a = Fmt.parse(amount)
                    if (a == null || a <= 0) { error = "Enter a valid amount"; return@TextButton }
                    vm.save(
                        r.copy(
                            amount = a, categoryId = catId, accountId = accId, purpose = purpose.trim(),
                            place = place.trim(), frequency = freq, nextDueMillis = Dates.startOfDay(due)
                        )
                    )
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (r.id != 0L) TextButton(onClick = { vm.delete(r); editing = null }) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { editing = null }) { Text("Cancel") }
                }
            }
        )

        if (showPicker) {
            val state = rememberDatePickerState(
                initialSelectedDateMillis = due.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            )
            DatePickerDialog(
                onDismissRequest = { showPicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        state.selectedDateMillis?.let { due = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                        showPicker = false
                    }) { Text("OK") }
                },
                dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancel") } }
            ) { DatePicker(state = state) }
        }
    }
}
