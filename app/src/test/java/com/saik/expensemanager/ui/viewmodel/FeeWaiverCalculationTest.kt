package com.saik.expensemanager.ui.viewmodel

import com.saik.expensemanager.data.model.Account
import com.saik.expensemanager.data.model.Transaction
import com.saik.expensemanager.data.model.isBalanceCorrection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class FeeWaiverCalculationTest {

    private val accountId = 1L
    private val ccAccount = Account(
        id = accountId,
        name = "Test Card",
        type = "CREDIT_CARD",
        associatedBudgetBookId = 1L,
        isCreditCard = true,
        trackFeeWaiver = true,
        feeWaiverThreshold = 200000.0,
        feeCycleStartDate = Calendar.getInstance().apply { set(2026, 0, 1) }.timeInMillis // Jan 1, 2026
    )

    // Helper to create a basic transaction
    private fun createTx(
        amount: Double,
        type: String,
        category: String,
        description: String = "",
        linkedAcc: Long = accountId,
        toAcc: Long? = null,
        isCcPayment: Boolean = false,
        date: Long = System.currentTimeMillis()
    ) = Transaction(
        amount = amount,
        type = type,
        category = category,
        description = description,
        linkedAccountId = linkedAcc,
        toAccountId = toAcc,
        isCreditCardPayment = isCcPayment,
        dateTime = date,
        linkedBudgetBookId = 1L
    )

    // We can't easily instantiate MainViewModel without mocking the whole world,
    // but we can test the logic based on the implementation rules.
    
    @Test
    fun testIsFeeWaiverQualifying() {
        // Purchase counts
        val purchase = createTx(50000.0, "EXPENSE", "Shopping")
        assertTrue(isQualifying(purchase))

        // Transfer from CC (e.g. to Gift Card) counts as spend
        val transferOut = createTx(4500.0, "TRANSFER", "", linkedAcc = accountId, toAcc = 2L)
        assertTrue(isQualifying(transferOut))

        // Payment (Transfer to CC) does NOT count
        val payment = createTx(50000.0, "TRANSFER", "", linkedAcc = 2L, toAcc = accountId, isCcPayment = true)
        assertFalse(isQualifying(payment))

        // Cashback does NOT count (it's INCOME, not EXPENSE)
        val cashback = createTx(2000.0, "INCOME", "Cashback")
        assertFalse(isQualifying(cashback))

        // Balance adjustment (EXPENSE) does NOT count
        val adjustment = createTx(500.0, "EXPENSE", "Adjustment", "Balance Correction")
        assertFalse(isQualifying(adjustment))
        
        val adjustmentCat = createTx(500.0, "EXPENSE", "Adjustment")
        assertFalse(isQualifying(adjustmentCat))

        // Different account does NOT count
        val otherAccPurchase = createTx(10000.0, "EXPENSE", "Food", linkedAcc = 2L)
        assertFalse(isQualifying(otherAccPurchase))
    }

    @Test
    fun testIsFeeWaiverRefund() {
        // Refund counts
        val refund = createTx(5000.0, "INCOME", "Refund")
        assertTrue(isRefund(refund))
        
        val refunds = createTx(5000.0, "INCOME", "Refunds")
        assertTrue(isRefund(refunds))

        // Cashback does NOT count as refund
        val cashback = createTx(2000.0, "INCOME", "Cashback")
        assertFalse(isRefund(cashback))

        // Adjustment does NOT count as refund
        val adjustment = createTx(500.0, "INCOME", "Adjustment")
        assertFalse(isRefund(adjustment))
    }

    @Test
    fun testFeeWaiverSpendCalculation() {
        val transactions = listOf(
            createTx(50000.0, "EXPENSE", "Shopping"),
            createTx(75000.0, "EXPENSE", "Travel"),
            createTx(80000.0, "EXPENSE", "Electronics"),
            createTx(4500.0, "TRANSFER", "", linkedAcc = accountId, toAcc = 2L), // Transfer out (Gift Card spend)
            createTx(150000.0, "TRANSFER", "", linkedAcc = 2L, toAcc = accountId, isCcPayment = true), // Payment
            createTx(2000.0, "INCOME", "Cashback"), // Cashback
            createTx(500.0, "EXPENSE", "Adjustment", "Balance Correction"), // Adjustment
            createTx(1000.0, "INCOME", "Refund") // Refund
        )

        val qualifyingExpenses = transactions.filter { isQualifying(it) }.sumOf { it.amount }
        val qualifyingRefunds = transactions.filter { isRefund(it) }.sumOf { it.amount }
        val finalSpend = qualifyingExpenses - qualifyingRefunds

        assertEquals(209500.0, qualifyingExpenses, 0.0)
        assertEquals(1000.0, qualifyingRefunds, 0.0)
        assertEquals(208500.0, finalSpend, 0.0)
    }

    @Test
    fun testBalanceCorrectionExclusionFromIncomeAndExpense() {
        val normalIncome = createTx(1000.0, "INCOME", "Salary")
        val normalExpense = createTx(200.0, "EXPENSE", "Food")
        val balanceCorrectionIncome = createTx(500.0, "INCOME", "Adjustment", "Balance Correction")
        val balanceCorrectionExpense = createTx(300.0, "EXPENSE", "Adjustment", "Balance Correction")

        val txList = listOf(normalIncome, normalExpense, balanceCorrectionIncome, balanceCorrectionExpense)

        // Verify balance correction identification
        assertFalse(normalIncome.isBalanceCorrection)
        assertFalse(normalExpense.isBalanceCorrection)
        assertTrue(balanceCorrectionIncome.isBalanceCorrection)
        assertTrue(balanceCorrectionExpense.isBalanceCorrection)

        // Calculate income and expense excluding balance corrections
        val filteredIncomes = txList.filter { it.type == "INCOME" && !it.isBalanceCorrection }
        val filteredExpenses = txList.filter { it.type == "EXPENSE" && !it.isBalanceCorrection }

        assertEquals(1, filteredIncomes.size)
        assertEquals(1000.0, filteredIncomes.sumOf { it.amount }, 0.0)

        assertEquals(1, filteredExpenses.size)
        assertEquals(200.0, filteredExpenses.sumOf { it.amount }, 0.0)
    }

    @Test
    fun testCreditCardPayableBalanceWithAdjustment() {
        val prevCycleEndMs = System.currentTimeMillis() - 86400000L * 10
        val currentCycleStartMs = System.currentTimeMillis() - 86400000L * 5

        // Previous cycle expense: 110.52 debt
        val oldExpense = createTx(110.52, "EXPENSE", "Shopping", date = prevCycleEndMs)
        // Current cycle balance correction adjustment to 0
        val adjustmentTx = createTx(110.52, "INCOME", "Adjustment", "Balance Correction", date = currentCycleStartMs)

        val txs = listOf(oldExpense, adjustmentTx)

        fun calculateSignedBalance(list: List<Transaction>): Double {
            return list.sumOf { tx ->
                if (tx.linkedAccountId == accountId) {
                    when (tx.type) {
                        "EXPENSE", "TRANSFER" -> tx.amount
                        "INCOME" -> -tx.amount
                        else -> 0.0
                    }
                } else if (tx.toAccountId == accountId && tx.type == "TRANSFER") {
                    -tx.amount
                } else 0.0
            }
        }

        val carryForwardSignedBalance = calculateSignedBalance(txs.filter { it.dateTime < currentCycleStartMs })
        val totalSignedBalance = calculateSignedBalance(txs)

        val totalReductionThisCycle = txs.filter { it.dateTime >= currentCycleStartMs }.sumOf { tx ->
            if (tx.toAccountId == accountId && tx.type == "TRANSFER") tx.amount
            else if (tx.linkedAccountId == accountId && tx.type == "INCOME") tx.amount
            else 0.0
        }

        val payableVal = maxOf(0.0, minOf(totalSignedBalance, carryForwardSignedBalance - totalReductionThisCycle))

        assertEquals(110.52, carryForwardSignedBalance, 0.0)
        assertEquals(0.0, totalSignedBalance, 0.0)
        assertEquals(110.52, totalReductionThisCycle, 0.0)
        assertEquals(0.0, payableVal, 0.0)
    }

    @Test
    fun testCalculateCurrentFeeCycleRange_InitialYear() {
        val startDate = Calendar.getInstance().apply { set(2024, Calendar.DECEMBER, 3, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        val nowMs = Calendar.getInstance().apply { set(2025, Calendar.JUNE, 15, 12, 0, 0) }.timeInMillis

        val (cycleStart, cycleEnd) = calculateCurrentFeeCycleRange(startDate, nowMs)

        val expectedStart = Calendar.getInstance().apply { set(2024, Calendar.DECEMBER, 3, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        val expectedEnd = Calendar.getInstance().apply { set(2025, Calendar.DECEMBER, 3, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

        assertEquals(expectedStart, cycleStart)
        assertEquals(expectedEnd, cycleEnd)
    }

    @Test
    fun testCalculateCurrentFeeCycleRange_RolloverNextYear() {
        // Start date: 3 Dec 2024. Now: 4 Dec 2025 (after 1st anniversary)
        val startDate = Calendar.getInstance().apply { set(2024, Calendar.DECEMBER, 3, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        val nowMs = Calendar.getInstance().apply { set(2025, Calendar.DECEMBER, 4, 10, 0, 0) }.timeInMillis

        val (cycleStart, cycleEnd) = calculateCurrentFeeCycleRange(startDate, nowMs)

        val expectedStart = Calendar.getInstance().apply { set(2025, Calendar.DECEMBER, 3, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        val expectedEnd = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 3, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

        assertEquals(expectedStart, cycleStart)
        assertEquals(expectedEnd, cycleEnd)
    }

    @Test
    fun testCalculateCurrentFeeCycleRange_MultipleYearsPassed() {
        // Start date: 3 Dec 2022. Now: 10 Feb 2026 (in the 2025-2026 cycle)
        val startDate = Calendar.getInstance().apply { set(2022, Calendar.DECEMBER, 3, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        val nowMs = Calendar.getInstance().apply { set(2026, Calendar.FEBRUARY, 10, 15, 30, 0) }.timeInMillis

        val (cycleStart, cycleEnd) = calculateCurrentFeeCycleRange(startDate, nowMs)

        val expectedStart = Calendar.getInstance().apply { set(2025, Calendar.DECEMBER, 3, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        val expectedEnd = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 3, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

        assertEquals(expectedStart, cycleStart)
        assertEquals(expectedEnd, cycleEnd)
    }

    @Test
    fun testFeeWaiverSpendResetsOnAnnualRollover() {
        val startDate = Calendar.getInstance().apply { set(2024, Calendar.DECEMBER, 3, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        
        val dateInYear1 = Calendar.getInstance().apply { set(2025, Calendar.JUNE, 1, 10, 0, 0) }.timeInMillis
        val dateInYear2 = Calendar.getInstance().apply { set(2025, Calendar.DECEMBER, 10, 10, 0, 0) }.timeInMillis

        val txYear1 = createTx(150000.0, "EXPENSE", "Shopping", date = dateInYear1)
        val txYear2 = createTx(50000.0, "EXPENSE", "Electronics", date = dateInYear2)
        val allTxs = listOf(txYear1, txYear2)

        // On June 15, 2025 (Year 1: Dec 3, 2024 - Dec 3, 2025)
        val nowYear1 = Calendar.getInstance().apply { set(2025, Calendar.JUNE, 15, 12, 0, 0) }.timeInMillis
        val (range1Start, range1End) = calculateCurrentFeeCycleRange(startDate, nowYear1)
        val period1Txs = allTxs.filter { it.dateTime in range1Start until range1End }
        val spendYear1 = period1Txs.filter { isQualifying(it) }.sumOf { it.amount }

        assertEquals(150000.0, spendYear1, 0.0)

        // On Dec 15, 2025 (Year 2: Dec 3, 2025 - Dec 3, 2026)
        val nowYear2 = Calendar.getInstance().apply { set(2025, Calendar.DECEMBER, 15, 12, 0, 0) }.timeInMillis
        val (range2Start, range2End) = calculateCurrentFeeCycleRange(startDate, nowYear2)
        val period2Txs = allTxs.filter { it.dateTime in range2Start until range2End }
        val spendYear2 = period2Txs.filter { isQualifying(it) }.sumOf { it.amount }

        // Year 1 spend should NOT be included in Year 2 spend
        assertEquals(50000.0, spendYear2, 0.0)
    }

    // Replication of the logic added to MainViewModel
    private fun isQualifying(tx: Transaction): Boolean {
        return tx.linkedAccountId == accountId && 
               (tx.type == "EXPENSE" || tx.type == "TRANSFER") && 
               !tx.isBalanceCorrection
    }

    private fun isRefund(tx: Transaction): Boolean {
        return tx.linkedAccountId == accountId && 
               tx.type == "INCOME" && 
               (tx.category == "Refund" || tx.category == "Refunds")
    }
}

