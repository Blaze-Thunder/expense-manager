package com.saik.expensemanager.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.saik.expensemanager.data.model.*
import com.saik.expensemanager.util.CurrencyUtils
import java.util.Locale

data class AccountBalanceDisplay(
    val formattedAmount: String,
    val label: String,
    val color: Color,
    val rawAdjustedValue: Double
)

object AccountUtils {

    /**
     * Single source of truth for account balance display.
     * Matches AccountsScreen:
     * - Credit card debt: Outstanding, red 0xFFC62828
     * - Credit card overpaid: Credit Balance, green 0xFF2E7D32
     * - Non-CC positive: Balance, green 0xFF2E7D32
     * - Non-CC negative: Balance, red 0xFFC62828
     */
    fun getAccountBalanceDisplay(
        account: Account,
        rawBalance: Double,
        currencySymbol: String
    ): AccountBalanceDisplay {
        return if (account.isCreditCard) {
            val outstanding = -rawBalance
            when {
                outstanding > 0 -> AccountBalanceDisplay(
                    formattedAmount = CurrencyUtils.formatAmount(outstanding, currencySymbol),
                    label = "Outstanding",
                    color = Color(0xFFC62828),
                    rawAdjustedValue = outstanding
                )
                outstanding < 0 -> AccountBalanceDisplay(
                    formattedAmount = CurrencyUtils.formatAmount(-outstanding, currencySymbol),
                    label = "Credit Balance",
                    color = Color(0xFF2E7D32),
                    rawAdjustedValue = outstanding
                )
                else -> AccountBalanceDisplay(
                    formattedAmount = CurrencyUtils.formatAmount(0.0, currencySymbol),
                    label = "Outstanding",
                    color = Color(0xFF2E7D32),
                    rawAdjustedValue = 0.0
                )
            }
        } else {
            AccountBalanceDisplay(
                formattedAmount = CurrencyUtils.formatAmount(rawBalance, currencySymbol),
                label = "Balance",
                color = if (rawBalance >= 0) Color(0xFF2E7D32) else Color(0xFFC62828),
                rawAdjustedValue = rawBalance
            )
        }
    }

    /**
     * Shared pure calculator used by MainViewModel.accountBalances and unit tests.
     */
    fun calculateAccountBalances(
        accounts: List<Account>,
        transactions: List<Transaction>,
        giftCards: List<GiftCard>
    ): Map<Long, Double> {
        val balances = accounts.associate { it.id to it.initialBalance }.toMutableMap()

        transactions.forEach { tx ->
            val amount = tx.amount
            balances[tx.linkedAccountId] = (balances[tx.linkedAccountId] ?: 0.0) + when (tx.type) {
                "INCOME" -> amount
                "EXPENSE", "TRANSFER" -> -amount
                else -> 0.0
            }
            if (tx.type == "TRANSFER" && tx.toAccountId != null) {
                balances[tx.toAccountId!!] = (balances[tx.toAccountId!!] ?: 0.0) + amount
            }
        }

        accounts.forEach { acc ->
            if (acc.type == "GIFT_CARD") {
                val unusedValue = giftCards
                    .filter { it.linkedAccountId == acc.id && !it.isUsed && !it.isExpired() }
                    .sumOf { it.amount }
                balances[acc.id] = unusedValue
            }
        }

        return balances
    }

    fun formatAccountType(type: String): String {
        return type.split('_')
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                }
            }
    }

    fun getAccountIcon(name: String): ImageVector {
        return when (name) {
            "AccountBalance" -> Icons.Default.AccountBalance
            "AccountBalanceWallet" -> Icons.Default.AccountBalanceWallet
            "Payments" -> Icons.Default.Payments
            "CreditCard" -> Icons.Default.CreditCard
            "Savings" -> Icons.Default.Savings
            "MonetizationOn" -> Icons.Default.MonetizationOn
            "Wallet" -> Icons.Default.Wallet
            "Paid" -> Icons.Default.Paid
            "LocalAtm" -> Icons.Default.LocalAtm
            "AttachMoney" -> Icons.Default.AttachMoney
            "CurrencyExchange" -> Icons.Default.CurrencyExchange
            "PriceChange" -> Icons.Default.PriceChange
            "Money" -> Icons.Default.Money
            else -> Icons.Default.AccountBalanceWallet
        }
    }

    val iconList = listOf(
        "Payments",
        "Wallet",
        "AccountBalanceWallet",
        "LocalAtm",
        "Money",
        "AttachMoney",
        "AccountBalance",
        "CreditCard",
        "Savings",
        "Paid",
        "MonetizationOn",
        "CurrencyExchange",
        "PriceChange"
    )
}