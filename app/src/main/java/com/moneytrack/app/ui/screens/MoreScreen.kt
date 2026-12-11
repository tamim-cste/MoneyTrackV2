@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.moneytrack.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.moneytrack.app.AppContainer
import com.moneytrack.app.ui.AppLogo
import com.moneytrack.app.ui.Routes
import kotlinx.coroutines.launch

@Composable
fun MoreScreen(nav: NavController, container: AppContainer) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    @Composable
    fun Item(emoji: String, title: String, sub: String, onClick: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(emoji, fontSize = 26.sp)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, fontWeight = FontWeight.Medium)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("More") }) }) { pad ->
        Column(Modifier.padding(pad)) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                AppLogo(52.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("MoneyTrack", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Your money, your rules", style = MaterialTheme.typography.bodySmall)
                }
            }
            HorizontalDivider()
            Item("\uD83C\uDFF7\uFE0F", "Sources", "Add or change expense and credit categories") { nav.navigate(Routes.SOURCES) }
            Item("\uD83D\uDD01", "Recurring bills", "Internet, rent... added automatically when due") { nav.navigate(Routes.RECURRING) }
            Item("\uD83D\uDCE4", "Export data", "Share all entries as a CSV (spreadsheet) text") {
                scope.launch {
                    val csv = container.repo.exportCsv()
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "MoneyTrack export")
                        putExtra(Intent.EXTRA_TEXT, csv)
                    }
                    ctx.startActivity(Intent.createChooser(send, "Export").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            Item("\u2699\uFE0F", "Settings", "Currency, warning level, notifications") { nav.navigate(Routes.SETTINGS) }
        }
    }
}
