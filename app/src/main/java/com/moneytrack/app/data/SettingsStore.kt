package com.moneytrack.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _currency = MutableStateFlow(prefs.getString("currency", "\$") ?: "\$")
    val currencyFlow: StateFlow<String> = _currency.asStateFlow()
    var currency: String
        get() = _currency.value
        set(v) { prefs.edit().putString("currency", v).apply(); _currency.value = v }

    private val _warn = MutableStateFlow(prefs.getInt("warnPercent", 80))
    val warnFlow: StateFlow<Int> = _warn.asStateFlow()
    var warnPercent: Int
        get() = _warn.value
        set(v) { prefs.edit().putInt("warnPercent", v).apply(); _warn.value = v }

    /** Overall cap for the whole month's spending. 0 = not set. */
    private val _budget = MutableStateFlow(prefs.getString("monthlyBudget", "0")?.toDoubleOrNull() ?: 0.0)
    val budgetFlow: StateFlow<Double> = _budget.asStateFlow()
    var monthlyBudget: Double
        get() = _budget.value
        set(v) { prefs.edit().putString("monthlyBudget", v.toString()).apply(); _budget.value = v }
}
