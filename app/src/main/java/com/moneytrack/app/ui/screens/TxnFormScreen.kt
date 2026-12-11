@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.moneytrack.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.moneytrack.app.data.Kind
import com.moneytrack.app.ui.*
import java.time.Instant
import java.time.ZoneOffset

@Composable
fun TxnFormScreen(nav: NavController, id: Long, kindArg: String) {
    val vm = appVm { TxnFormVm(it.repo, id, kindArg) }
    val cats by vm.categories.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val cur = LocalCurrency.current
    val isExpense = vm.kind == Kind.EXPENSE
    var showPicker by remember { mutableStateOf(false) }
    val visible = cats.filter { it.kind == vm.kind }
    val close = { nav.popBackStack(); Unit }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (vm.isEdit) "Edit entry" else if (isExpense) "Add expense" else "Add credit") },
                navigationIcon = { IconButton(onClick = { close() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (vm.isEdit) IconButton(onClick = { vm.delete(close) }) { Icon(Icons.Filled.Delete, "Delete") }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = isExpense,
                    onClick = { if (!isExpense) { vm.kind = Kind.EXPENSE; vm.categoryId = null } },
                    label = { Text("Expense") }
                )
                FilterChip(
                    selected = !isExpense,
                    onClick = { if (isExpense) { vm.kind = Kind.CREDIT; vm.categoryId = null } },
                    label = { Text("Credit (money received)") }
                )
            }

            OutlinedTextField(
                value = vm.amount, onValueChange = { vm.amount = it },
                label = { Text("Amount") }, prefix = { Text(cur) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            SectionTitle(if (isExpense) "Source" else "Credit type")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                visible.forEach { c ->
                    FilterChip(
                        selected = vm.categoryId == c.id,
                        onClick = { vm.categoryId = c.id },
                        label = { Text(c.emoji + " " + c.name) }
                    )
                }
            }

            SectionTitle(if (isExpense) "Paid from" else "Received in")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                accounts.forEach { a ->
                    FilterChip(
                        selected = vm.accountId == a.id,
                        onClick = { vm.accountId = a.id },
                        label = { Text(a.emoji + " " + a.name) }
                    )
                }
            }

            OutlinedTextField(
                value = vm.purpose, onValueChange = { vm.purpose = it },
                label = { Text(if (isExpense) "Purpose (what was it for?)" else "Note") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = vm.place, onValueChange = { vm.place = it },
                label = { Text(if (isExpense) "Where did you spend it?" else "Received from") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Date: " + vm.date.toString())
            }

            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = { vm.save(close) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(if (vm.isEdit) "Save changes" else "Save")
            }
        }
    }

    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = vm.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        vm.date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}
