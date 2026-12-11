package com.moneytrack.app.data

import com.moneytrack.app.notify.BudgetNotifier
import com.moneytrack.app.util.Dates
import com.moneytrack.app.util.Fmt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** Single entry point for all data + business rules. UI never touches DAOs directly. */
class Repository(
    db: AppDatabase,
    val settings: SettingsStore,
    private val notifier: BudgetNotifier
) {
    private val cd = db.categoryDao()
    private val td = db.txnDao()
    private val ad = db.accountDao()
    private val rd = db.recurringDao()

    val categories: Flow<List<Category>> = cd.observeActive()
    val allCategories: Flow<List<Category>> = cd.observeAll()
    val categoryMap: Flow<Map<Long, Category>> = cd.observeAll().map { l -> l.associateBy { it.id } }
    val accounts: Flow<List<Account>> = ad.observeActive()
    val accountMap: Flow<Map<Long, Account>> = ad.observeAll().map { l -> l.associateBy { it.id } }
    val accountNets: Flow<List<AccountNet>> = td.observeAccountNets()
    val recurring: Flow<List<Recurring>> = rd.observeAll()

    fun txns(from: Long, to: Long) = td.observeRange(from, to)
    suspend fun getTxn(id: Long) = td.get(id)

    suspend fun saveTxn(t: Txn) {
        val id = if (t.id == 0L) td.insert(t) else { td.update(t); t.id }
        if (t.kind == Kind.EXPENSE) checkBudget(t.copy(id = id))
    }

    suspend fun deleteTxn(t: Txn) = td.delete(t)

    suspend fun saveCategory(c: Category) { if (c.id == 0L) cd.insert(c) else cd.update(c) }

    suspend fun removeCategory(c: Category) {
        if (cd.usage(c.id) > 0) cd.update(c.copy(archived = true)) else cd.delete(c)
    }

    suspend fun saveAccount(a: Account) { if (a.id == 0L) ad.insert(a) else ad.update(a) }

    /** Always keeps at least one account. Used accounts are archived so history stays correct. */
    suspend fun removeAccount(a: Account) {
        if (ad.activeCount() <= 1) return
        if (ad.usage(a.id) > 0) ad.update(a.copy(archived = true)) else ad.delete(a)
    }

    suspend fun saveRecurring(r: Recurring) { if (r.id == 0L) rd.insert(r) else rd.update(r) }
    suspend fun deleteRecurring(r: Recurring) = rd.delete(r)

    /** Posts every bill whose due date has arrived (catches up if the phone was off). */
    suspend fun processRecurring() {
        val today = LocalDate.now()
        for (r in rd.activeList()) {
            var due = Dates.toDate(r.nextDueMillis)
            var last: Txn? = null
            var guard = 0
            while (!due.isAfter(today) && guard++ < 400) {
                val t = Txn(
                    kind = Kind.EXPENSE, amount = r.amount, categoryId = r.categoryId,
                    purpose = r.purpose, place = r.place,
                    dateMillis = Dates.millis(due, LocalTime.NOON), accountId = r.accountId
                )
                td.insert(t)
                last = t
                due = when (r.frequency) {
                    Freq.WEEKLY -> due.plusWeeks(1)
                    Freq.YEARLY -> due.plusYears(1)
                    else -> due.plusMonths(1)
                }
            }
            if (last != null) {
                rd.update(r.copy(nextDueMillis = Dates.startOfDay(due)))
                checkBudget(last)
            }
        }
    }

    suspend fun exportCsv(): String {
        val cats = cd.all().associateBy { it.id }
        val accs = ad.all().associateBy { it.id }
        fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        val sb = StringBuilder("Date,Type,Amount,Source,Account,Purpose,Place\n")
        td.all().forEach { t ->
            sb.append(Dates.toDate(t.dateMillis)).append(',')
                .append(if (t.kind == Kind.EXPENSE) "Expense" else "Credit").append(',')
                .append(t.amount).append(',')
                .append(q(cats[t.categoryId]?.name ?: "")).append(',')
                .append(q(accs[t.accountId]?.name ?: "")).append(',')
                .append(q(t.purpose)).append(',')
                .append(q(t.place)).append('\n')
        }
        return sb.toString()
    }

    suspend fun seedIfEmpty() {
        if (cd.count() == 0) {
            val e = Kind.EXPENSE
            val c = Kind.CREDIT
            cd.insertAll(
                listOf(
                    Category(name = "Metro / Transport", emoji = "\uD83D\uDE87", kind = e),
                    Category(name = "Internet Bill", emoji = "\uD83C\uDF10", kind = e),
                    Category(name = "Lunch", emoji = "\uD83C\uDF71", kind = e),
                    Category(name = "Groceries", emoji = "\uD83D\uDED2", kind = e),
                    Category(name = "Mobile Recharge", emoji = "\uD83D\uDCF1", kind = e),
                    Category(name = "Utilities", emoji = "\uD83D\uDCA1", kind = e),
                    Category(name = "Health", emoji = "\uD83D\uDC8A", kind = e),
                    Category(name = "Shopping", emoji = "\uD83D\uDECD\uFE0F", kind = e),
                    Category(name = "Other", emoji = "\uD83D\uDCE6", kind = e),
                    Category(name = "Salary", emoji = "\uD83D\uDCBC", kind = c),
                    Category(name = "From Someone", emoji = "\uD83E\uDD1D", kind = c),
                    Category(name = "Refund", emoji = "\u21A9\uFE0F", kind = c),
                    Category(name = "Other Income", emoji = "\uD83D\uDCB0", kind = c)
                )
            )
        }
        if (ad.count() == 0) {
            ad.insertAll(
                listOf(
                    Account(name = "Cash", emoji = "\uD83D\uDCB5"),
                    Account(name = "Bank", emoji = "\uD83C\uDFE6"),
                    Account(name = "Mobile Wallet", emoji = "\uD83D\uDCF2")
                )
            )
        }
    }

    // ---------- Limit alerts ----------
    private suspend fun checkBudget(t: Txn) {
        val (wf, wt) = Dates.weekRange(LocalDate.now())
        val (mf, mt) = Dates.monthRange(YearMonth.now())
        val cat = cd.get(t.categoryId)
        if (cat != null) {
            val label = cat.emoji + " " + cat.name
            cat.weeklyLimit?.takeIf { it > 0 }?.let { limit ->
                if (t.dateMillis in wf..wt)
                    notifyLimit(1000 + cat.id.toInt() * 2, label, "week", td.spent(cat.id, wf, wt), limit)
            }
            cat.monthlyLimit?.takeIf { it > 0 }?.let { limit ->
                if (t.dateMillis in mf..mt)
                    notifyLimit(1001 + cat.id.toInt() * 2, label, "month", td.spent(cat.id, mf, mt), limit)
            }
        }
        val overall = settings.monthlyBudget
        if (overall > 0 && t.dateMillis in mf..mt) {
            notifyLimit(999, "\uD83D\uDCB0 Overall budget", "month", td.spentTotal(mf, mt), overall)
        }
    }

    private fun notifyLimit(nid: Int, label: String, period: String, spent: Double, limit: Double) {
        val cur = settings.currency
        val warn = settings.warnPercent
        when {
            spent > limit -> notifier.show(
                nid, "$label: $period limit crossed",
                "Spent ${Fmt.money(spent, cur)} of ${Fmt.money(limit, cur)} this $period " +
                    "(over by ${Fmt.money(spent - limit, cur)})."
            )
            spent >= limit * warn / 100.0 -> notifier.show(
                nid, "$label: nearing $period limit",
                "${(spent / limit * 100).toInt()}% used - ${Fmt.money(spent, cur)} of ${Fmt.money(limit, cur)} this $period."
            )
        }
    }
}
