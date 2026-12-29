package com.saik.expensemanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saik.expensemanager.data.model.Account
import com.saik.expensemanager.data.model.BudgetBook
import com.saik.expensemanager.data.model.Category
import com.saik.expensemanager.data.model.Transaction
import com.saik.expensemanager.data.model.isBalanceCorrection
import com.saik.expensemanager.ui.screens.CategoryUtils
import com.saik.expensemanager.util.CurrencyUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically

// Design System Tokens
object Dimens {
    val SpacingSmall = 8.dp
    val SpacingMedium = 12.dp
    val SpacingLarge = 16.dp
    val SpacingExtraLarge = 24.dp
    
    val CardRadius = 16.dp
    val ListCardRadius = 12.dp

    // Translucent floating navigation bar height: 58dp surface + 24dp vertical margins = 82dp
    val FloatingNavHeight = 82.dp
    val ActionGap = 16.dp

    // Clearance for the floating translucent bottom navigation pill (82.dp + 16.dp gap = 98.dp)
    val FloatingNavClearance = 98.dp
    val FloatingFabClearance = 98.dp
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StandardTopAppBar(
    title: String,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        },
        navigationIcon = navigationIcon,
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        windowInsets = WindowInsets(0.dp) // Removed statusBars insets to manually control space
    )
}

@Composable
fun ContextBar(
    activeBook: BudgetBook?,
    budgetBooks: List<BudgetBook>,
    periodLabel: String,
    onBookSelected: (Long) -> Unit,
    onPrevClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier,
    showBudgetBookSelector: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.SpacingLarge),
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Budget Book Selector
        if (showBudgetBookSelector) {
            Box(modifier = Modifier.weight(1f)) {
                BudgetBookSelector(
                    activeBook = activeBook,
                    budgetBooks = budgetBooks,
                    onBookSelected = onBookSelected
                )
            }
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }

        // Period Navigation - Fixed width or wrapped to prevent squashing icons
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(40.dp),
            horizontalArrangement = Arrangement.End
        ) {
            IconButton(
                onClick = onPrevClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null, tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                text = periodLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Visible,
                softWrap = false
            )
            IconButton(
                onClick = onNextClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun BudgetBookSelector(
    activeBook: BudgetBook?,
    budgetBooks: List<BudgetBook>,
    onBookSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showBookDropdown by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(Dimens.SpacingSmall))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                .clickable { showBookDropdown = true }
                .padding(horizontal = Dimens.SpacingSmall),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Book, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(Dimens.SpacingSmall))
            Text(
                text = activeBook?.name ?: "No Budget",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.primary)
        }
        DropdownMenu(expanded = showBookDropdown, onDismissRequest = { showBookDropdown = false }) {
            budgetBooks.forEach { book ->
                DropdownMenuItem(
                    text = { Text(book.name, style = MaterialTheme.typography.bodyMedium) },
                    onClick = { onBookSelected(book.id); showBookDropdown = false }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SegmentedPeriodSelector(
    modes: List<String>,
    selectedMode: String,
    onModeSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    SingleChoiceSegmentedButtonRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.SpacingMedium)
    ) {
        modes.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = selectedMode == mode,
                onClick = { onModeSelected(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                icon = {}
            ) {
                Text(
                    text = mode,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Visible,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun PrimaryCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CardRadius),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        border = CardDefaults.outlinedCardBorder(enabled = true).copy(
            brush = SolidColor(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ),
        content = content
    )
}

@Composable
fun SecondaryCard(
    modifier: Modifier = Modifier,
    colors: CardColors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface
    ),
    border: BorderStroke? = CardDefaults.outlinedCardBorder(enabled = true).copy(
        brush = SolidColor(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ),
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CardRadius),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = colors,
        border = border,
        content = content
    )
}

@Composable
fun CompactDayTransactionRow(
    tx: Transaction,
    currencySim: String,
    accounts: List<Account>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val acc = remember(tx.linkedAccountId, accounts) { accounts.find { it.id == tx.linkedAccountId } }
    val accName = acc?.name ?: "Acc"
    val toAccName = remember(tx.type, tx.toAccountId, accounts) {
        if (tx.type == "TRANSFER") accounts.find { it.id == tx.toAccountId }?.name ?: "Acc" else null
    }
    val isFeeWaiverEligible = remember(tx, acc) {
        acc?.isCreditCard == true && acc.trackFeeWaiver && (
            (tx.type == "EXPENSE" && !tx.isBalanceCorrection) ||
                (tx.type == "INCOME" && (tx.category == "Refund" || tx.category == "Refunds"))
            )
    }

    val title = tx.description.ifEmpty {
        when (tx.type) {
            "TRANSFER" -> "Transfer"
            else -> tx.category
        }
    }

    val subtitle = if (tx.type == "TRANSFER") {
        if (toAccName != null) "$accName → $toAccName" else accName
    } else {
        val catLabel = if (!tx.subCategory.isNullOrEmpty()) tx.subCategory else tx.category
        "$catLabel · $accName"
    }

    val amountColor = when (tx.type) {
        "INCOME" -> Color(0xFF66BB6A)
        "EXPENSE" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (tx.description == "Balance Correction") FontWeight.Normal else FontWeight.SemiBold,
                color = if (tx.description == "Balance Correction") {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isFeeWaiverEligible) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Fee-waiver eligible",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        Text(
            text = CurrencyUtils.formatAmountWithSignSmart(tx.amount, currencySim, tx.type),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = amountColor,
            maxLines = 1
        )
    }
}

@Composable
fun TransactionCard(
    tx: Transaction,
    currencySim: String,
    categories: List<Category>,
    accounts: List<Account>,
    onClick: () -> Unit
) {
    CompactDayTransactionRow(
        tx = tx,
        currencySim = currencySim,
        accounts = accounts,
        onClick = onClick
    )
}

@Composable
fun TransactionListSection(
    transactions: List<Transaction>,
    categories: List<Category>,
    accounts: List<Account>,
    currencySim: String,
    onTransactionClick: (Transaction) -> Unit,
    showDateHeaders: Boolean = true,
    modifier: Modifier = Modifier,
    /// If provided, the daily closing balance for each date key (midnight epoch ms) is shown
    /// in a two-line right-aligned Column below the day's net total.  Only meaningful when
    /// showDateHeaders is true and the caller is rendering a single-account ledger.
    showDailyBalances: Map<Long, Double>? = null
) {
    val grouped = remember(transactions) {
        transactions.groupBy { 
            val cal = Calendar.getInstance().apply { timeInMillis = it.dateTime }
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        }.mapValues { (_, txs) ->
            txs.sortedWith(
                compareBy<Transaction> { it.isGeneratedFromRecurrence }
                    .thenByDescending { it.dateTime }
            )
        }.toList().sortedByDescending { it.first }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium)
    ) {
        if (!showDateHeaders) {
            SecondaryCard {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    transactions.forEachIndexed { index, tx ->
                        CompactDayTransactionRow(
                            tx = tx,
                            currencySim = currencySim,
                            accounts = accounts,
                            onClick = { onTransactionClick(tx) }
                        )
                        if (index < transactions.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                            )
                        }
                    }
                }
            }
        } else {
            grouped.forEach { (dateMs, txs) ->
                val dayTotal = txs.filter { !it.isBalanceCorrection }.sumOf { 
                    when (it.type) {
                        "INCOME" -> it.amount
                        "EXPENSE" -> -it.amount
                        else -> 0.0
                    }
                }
                val dailyBalance: Double? = showDailyBalances?.get(dateMs)
                val hasDailyBalance = dailyBalance != null
                val dateLabel = remember(dateMs) {
                    SimpleDateFormat("EEE, d MMM", Locale.US).format(Date(dateMs))
                }

                SecondaryCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f, fill = false),
                                maxLines = 2,
                                softWrap = true
                            )

                            if (hasDailyBalance) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = CurrencyUtils.formatAmountWithSignSmart(dayTotal, currencySim),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            dayTotal > 0 -> Color(0xFF66BB6A)
                                            dayTotal < 0 -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    val balanceColor = when {
                                        dailyBalance > 0 -> Color(0xFF4CAF50).copy(alpha = 0.6f)
                                        dailyBalance < 0 -> Color(0xFFEF5350).copy(alpha = 0.6f)
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    }
                                    Text(
                                        text = "Bal: " + CurrencyUtils.formatAmount(dailyBalance, currencySim),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = balanceColor,
                                        maxLines = 1
                                    )
                                }
                            } else {
                                Text(
                                    text = CurrencyUtils.formatAmountWithSignSmart(dayTotal, currencySim),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        dayTotal > 0 -> Color(0xFF66BB6A)
                                        dayTotal < 0 -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }

                        txs.forEachIndexed { index, tx ->
                            CompactDayTransactionRow(
                                tx = tx,
                                currencySim = currencySim,
                                accounts = accounts,
                                onClick = { onTransactionClick(tx) }
                            )
                            if (index < txs.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransactionListItem(
    tx: Transaction,
    currencySim: String,
    categories: List<Category>,
    accounts: List<Account>,
    onClick: () -> Unit
) {
    CompactDayTransactionRow(tx, currencySim, accounts, onClick)
}

@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.SpacingLarge, vertical = Dimens.SpacingSmall)
    )
}

@Composable
fun SummaryFlowItem(label: String, amount: Double, color: Color, currencySim: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(CurrencyUtils.formatAmount(amount, currencySim), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
fun BottomFloatingNavSpacer(extraHeight: androidx.compose.ui.unit.Dp = 0.dp) {
    Spacer(
        modifier = Modifier
            .navigationBarsPadding()
            .height(Dimens.FloatingNavClearance + extraHeight)
    )
}

@Composable
fun BudgetBookChipRow(
    budgetBooks: List<BudgetBook>,
    activeBookId: Long?,
    onBookSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    LaunchedEffect(activeBookId, budgetBooks) {
        val index = budgetBooks.indexOfFirst { it.id == activeBookId }
        if (index >= 0) {
            listState.animateScrollToItem(index)
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = Dimens.SpacingLarge),
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(budgetBooks, key = { _, book -> book.id }) { _, book ->
            val selected = book.id == activeBookId
            Surface(
                onClick = { onBookSelected(book.id) },
                shape = RoundedCornerShape(50),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.Transparent
                },
                border = if (selected) null else BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                )
            ) {
                Text(
                    text = book.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }
    }
}

@Composable
fun PeriodStepper(
    periodLabel: String,
    onPrevClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier,
    showArrows: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.SpacingLarge, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (showArrows) {
                IconButton(
                    onClick = onPrevClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous period",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(36.dp))
            }

            Text(
                text = periodLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (showArrows) {
                IconButton(
                    onClick = onNextClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next period",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(36.dp))
            }
        }

        if (trailingContent != null) {
            trailingContent()
        }
    }
}

@Composable
fun PeriodModeDropdown(
    modes: List<String>,
    selectedMode: String,
    onModeSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = selectedMode,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Select period mode",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            modes.forEach { mode ->
                val isSelected = mode == selectedMode
                DropdownMenuItem(
                    text = {
                        Text(
                            text = mode,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onModeSelected(mode)
                    }
                )
            }
        }
    }
}

@Composable
fun SearchAndFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    isFilterActive: Boolean,
    filterCount: Int = 0,
    onFilterClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onClearClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.SpacingLarge),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(44.dp),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (focusRequester != null) Modifier.focusRequester(focusRequester)
                            else Modifier
                        ),
                    singleLine = true,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    }
                )
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            if (onClearClick != null) onClearClick() else onQueryChange("")
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Surface(
            onClick = onFilterClick,
            modifier = Modifier.height(44.dp),
            shape = RoundedCornerShape(50),
            color = if (isFilterActive) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 18.dp)
            ) {
                BadgedBox(
                    badge = {
                        if (filterCount > 0) {
                            Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                Text(
                                    text = filterCount.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        } else if (isFilterActive) {
                            Badge(containerColor = MaterialTheme.colorScheme.primary)
                        }
                    }
                ) {
                    Text(
                        text = "Filter",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isFilterActive) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }
        }
    }
}
