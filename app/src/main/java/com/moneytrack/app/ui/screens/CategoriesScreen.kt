@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.moneytrack.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneytrack.app.data.Category
import com.moneytrack.app.data.Kind
import com.moneytrack.app.ui.*
import com.moneytrack.app.util.Fmt

@Composable
fun CategoriesScreen(nav: androidx.navigation.NavController) {
    val vm = appVm { CategoriesVm(it.repo) }
    val cats by vm.cats.collectAsStateWithLifecycle()
    val cur = LocalCurrency.current
    var editing by remember { mutableStateOf<Category?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sources") },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                editing = Category(name = "", emoji = "\uD83D\uDCE6", kind = Kind.EXPENSE)
            }) { Icon(Icons.Filled.Add, "New source") }
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp)) {
            listOf(Kind.EXPENSE to "Expense sources", Kind.CREDIT to "Credit sources").forEach { (kind, title) ->
                item { SectionTitle(title, Modifier.padding(vertical = 8.dp)) }
                val list = cats.filter { it.kind == kind }
                item {
                    Card {
                        Column {
                            list.forEachIndexed { i, c ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { editing = c }.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(c.emoji, fontSize = 24.sp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(c.name, fontWeight = FontWeight.Medium)
                                        val limits = listOfNotNull(
                                            c.weeklyLimit?.let { "Week " + Fmt.money(it, cur) },
                                            c.monthlyLimit?.let { "Month " + Fmt.money(it, cur) }
                                        )
                                        if (limits.isNotEmpty()) Text(
                                            "Limit: " + limits.joinToString("  \u2022  "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (i < list.lastIndex) HorizontalDivider()
                            }
                            if (list.isEmpty()) Empty("None yet")
                        }
                    }
                }
            }
        }
    }

    editing?.let { c ->
        CategoryDialog(
            initial = c,
            onDismiss = { editing = null },
            onSave = { vm.save(it); editing = null },
            onDelete = if (c.id != 0L) ({ vm.remove(c); editing = null }) else null
        )
    }
}

@Composable
internal fun CategoryDialog(
    initial: Category,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(initial.name) }
    var emoji by remember { mutableStateOf(initial.emoji) }
    var kind by remember { mutableStateOf(initial.kind) }
    var weekly by remember { mutableStateOf(initial.weeklyLimit?.let { fmt(it) } ?: "") }
    var monthly by remember { mutableStateOf(initial.monthlyLimit?.let { fmt(it) } ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "New source" else "Edit source") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (initial.id == 0L) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = kind == Kind.EXPENSE, onClick = { kind = Kind.EXPENSE }, label = { Text("Expense") })
                        FilterChip(selected = kind == Kind.CREDIT, onClick = { kind = Kind.CREDIT }, label = { Text("Credit") })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(emoji, { emoji = it.take(4) }, label = { Text("Icon") }, singleLine = true, modifier = Modifier.width(84.dp))
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                if (kind == Kind.EXPENSE) {
                    OutlinedTextField(
                        weekly, { weekly = it }, label = { Text("Weekly limit (optional)") },
                        supportingText = { Text("e.g. 500 or 3k") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )
                    OutlinedTextField(
                        monthly, { monthly = it }, label = { Text("Monthly limit (optional)") },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (onDelete != null) Text(
                    "Deleting a source that has past entries archives it, so your history stays intact.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) { error = "Name is required"; return@TextButton }
                onSave(
                    initial.copy(
                        name = name.trim(), emoji = emoji.ifBlank { "\uD83D\uDCE6" }, kind = kind,
                        weeklyLimit = if (kind == Kind.EXPENSE) Fmt.parse(weekly)?.takeIf { it > 0 } else null,
                        monthlyLimit = if (kind == Kind.EXPENSE) Fmt.parse(monthly)?.takeIf { it > 0 } else null
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

private fun fmt(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
