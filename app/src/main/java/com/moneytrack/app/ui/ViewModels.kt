package com.moneytrack.app.ui

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytrack.app.AppContainer
import com.moneytrack.app.MoneyApp
import com.moneytrack.app.data.*
import com.moneytrack.app.util.Dates
import com.moneytrack.app.util.Fmt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

@Composable
inline fun <reified T : ViewModel> appVm(crossinline build: (AppContainer) -> T): T {
    val container = (LocalContext.current.applicationContext as MoneyApp).container
    return viewModel(factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <V : ViewModel> create(modelClass: Class<V>): V = build(container) as V
    })
}

private fun <T> Flow<T>.hot(scope: CoroutineScope, initial: T) =
    stateIn(scope, SharingStarted.WhileSubscribed(5000), initial)

// ---------------- Transactions (home) ----------------
class TransVm(repo: Repository) : ViewModel() {
    val month = MutableStateFlow(YearMonth.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    val txns: StateFlow<List<Txn>> = month
        .flatMapLatest { val r = Dates.monthRange(it); repo.txns(r.first, r.second) }
        .hot(viewModelScope, emptyList())

    val cats = repo.categoryMap.hot(viewModelScope, emptyMap())
}

// ---------------- Stats ----------------
enum class Period { WEEK, MONTH, YEAR }

class StatsVm(repo: Repository) : ViewModel() {
    val period = MutableStateFlow(Period.MONTH)
    val anchor = MutableStateFlow(LocalDate.now())
    val kind = MutableStateFlow(Kind.EXPENSE)

    @OptIn(ExperimentalCoroutinesApi::class)
    val txns: StateFlow<List<Txn>> = combine(period, anchor) { p, a -> p to a }
        .flatMapLatest { (p, a) ->
            val r = when (p) {
                Period.WEEK -> Dates.weekRange(a)
                Period.MONTH -> Dates.monthRange(YearMonth.from(a))
                Period.YEAR -> Dates.yearRange(a.year)
            }
            repo.txns(r.first, r.second)
        }.hot(viewModelScope, emptyList())

    val cats = repo.categoryMap.hot(viewModelScope, emptyMap())

    fun shift(d: Long) {
        anchor.value = when (period.value) {
            Period.WEEK -> anchor.value.plusWeeks(d)
            Period.MONTH -> anchor.value.plusMonths(d)
            Period.YEAR -> anchor.value.plusYears(d)
        }
    }
}

// ---------------- Budget ----------------
class BudgetVm(private val repo: Repository) : ViewModel() {
    data class Row(val cat: Category, val week: Double, val month: Double)
    data class State(val monthSpent: Double = 0.0, val rows: List<Row> = emptyList())

    private val month = Dates.monthRange(YearMonth.now())
    private val week = Dates.weekRange(LocalDate.now())

    val state: StateFlow<State> = combine(
        repo.allCategories, repo.txns(month.first, month.second), repo.txns(week.first, week.second)
    ) { cats, m, w ->
        fun spent(l: List<Txn>, id: Long) = l.filter { it.kind == Kind.EXPENSE && it.categoryId == id }.sumOf { it.amount }
        State(
            monthSpent = m.filter { it.kind == Kind.EXPENSE }.sumOf { it.amount },
            rows = cats.filter { !it.archived && it.kind == Kind.EXPENSE }
                .map { Row(it, spent(w, it.id), spent(m, it.id)) }
        )
    }.hot(viewModelScope, State())

    val budget = repo.settings.budgetFlow
    fun setBudget(v: Double) { repo.settings.monthlyBudget = v }
    fun saveCategory(c: Category) { viewModelScope.launch { repo.saveCategory(c) } }
}

// ---------------- Accounts ----------------
class AccountsVm(private val repo: Repository) : ViewModel() {
    data class Row(val acc: Account, val balance: Double)

    val rows: StateFlow<List<Row>> = combine(repo.accounts, repo.accountNets) { accs, nets ->
        val m = nets.associate { it.accountId to it.net }
        accs.map { Row(it, it.openingBalance + (m[it.id] ?: 0.0)) }
    }.hot(viewModelScope, emptyList())

    fun save(a: Account) { viewModelScope.launch { repo.saveAccount(a) } }
    fun remove(a: Account) { viewModelScope.launch { repo.removeAccount(a) } }
}

// ---------------- Recurring ----------------
class RecurringVm(private val repo: Repository) : ViewModel() {
    val items = repo.recurring.hot(viewModelScope, emptyList())
    val cats = repo.categories.hot(viewModelScope, emptyList())
    val catMap = repo.categoryMap.hot(viewModelScope, emptyMap())
    val accounts = repo.accounts.hot(viewModelScope, emptyList())

    fun save(r: Recurring) { viewModelScope.launch { repo.saveRecurring(r); repo.processRecurring() } }
    fun delete(r: Recurring) { viewModelScope.launch { repo.deleteRecurring(r) } }
}

// ---------------- Add / edit ----------------
class TxnFormVm(private val repo: Repository, private val id: Long, initialKind: String) : ViewModel() {
    var kind by mutableStateOf(initialKind)
    var amount by mutableStateOf("")
    var categoryId by mutableStateOf<Long?>(null)
    var accountId by mutableStateOf<Long?>(null)
    var purpose by mutableStateOf("")
    var place by mutableStateOf("")
    var date by mutableStateOf(LocalDate.now())
    var error by mutableStateOf<String?>(null)
    private var time: LocalTime = LocalTime.now()
    private var original: Txn? = null

    val categories = repo.categories.hot(viewModelScope, emptyList())
    val accounts = repo.accounts.hot(viewModelScope, emptyList())
    val isEdit get() = id > 0

    init {
        viewModelScope.launch {
            val first = repo.accounts.first { it.isNotEmpty() }
            if (accountId == null) accountId = first.first().id
        }
        if (id > 0) viewModelScope.launch {
            repo.getTxn(id)?.let { t ->
                original = t
                kind = t.kind
                amount = if (t.amount % 1.0 == 0.0) t.amount.toLong().toString() else t.amount.toString()
                categoryId = t.categoryId
                accountId = t.accountId
                purpose = t.purpose
                place = t.place
                date = Dates.toDate(t.dateMillis)
                time = Dates.toTime(t.dateMillis)
            }
        }
    }

    fun save(onDone: () -> Unit) {
        val a = Fmt.parse(amount)
        if (a == null || a <= 0) { error = "Enter a valid amount"; return }
        val c = categoryId ?: run { error = "Pick a category"; return }
        val acc = accountId ?: run { error = "Pick an account"; return }
        error = null
        viewModelScope.launch {
            repo.saveTxn(
                Txn(
                    id = if (isEdit) id else 0,
                    kind = kind, amount = a, categoryId = c, accountId = acc,
                    purpose = purpose.trim(), place = place.trim(),
                    dateMillis = Dates.millis(date, time)
                )
            )
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        val t = original ?: return
        viewModelScope.launch { repo.deleteTxn(t); onDone() }
    }
}

// ---------------- Sources (categories) ----------------
class CategoriesVm(private val repo: Repository) : ViewModel() {
    val cats = repo.categories.hot(viewModelScope, emptyList())
    fun save(c: Category) { viewModelScope.launch { repo.saveCategory(c) } }
    fun remove(c: Category) { viewModelScope.launch { repo.removeCategory(c) } }
}
