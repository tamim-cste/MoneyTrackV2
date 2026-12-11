@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.moneytrack.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.moneytrack.app.AppContainer
import com.moneytrack.app.ui.SectionTitle

@Composable
fun SettingsScreen(nav: NavController, container: AppContainer) {
    val settings = container.settings
    val currency by settings.currencyFlow.collectAsStateWithLifecycle()
    val warn by settings.warnFlow.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Settings") },
            navigationIcon = {
                IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            }
        )
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionTitle("Currency symbol")
            OutlinedTextField(
                value = currency, onValueChange = { settings.currency = it.take(4) },
                singleLine = true, supportingText = { Text("Shown before every amount, e.g. \$, \u09F3, \u20AC") }
            )

            SectionTitle("Early warning")
            Text("Warn me when a limit is $warn% used (you always get an alert once it is crossed).")
            Slider(
                value = warn.toFloat(), onValueChange = { settings.warnPercent = it.toInt() },
                valueRange = 50f..100f, steps = 9
            )

            SectionTitle("Notifications")
            if (Build.VERSION.SDK_INT >= 33) {
                OutlinedButton(onClick = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                    Text("Allow notifications")
                }
            }
            OutlinedButton(onClick = {
                container.notifier.show(1, "MoneyTrack test alert", "Limit alerts will look like this.")
            }) { Text("Send a test alert") }

            Spacer(Modifier.height(8.dp))
            Text(
                "All data stays on this phone. MoneyTrack v2.0.0",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
