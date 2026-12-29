package com.saik.expensemanager.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saik.expensemanager.data.model.Account
import com.saik.expensemanager.data.model.AppSettings
import com.saik.expensemanager.data.model.CardSpendStatus
import com.saik.expensemanager.data.model.Transaction
import com.saik.expensemanager.ui.components.*
import com.saik.expensemanager.ui.viewmodel.MainViewModel
import com.saik.expensemanager.util.CurrencyUtils
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateToAccounts: (Long?) -> Unit = {},
    onNavigateToGiftCards: () -> Unit = {},
    onNavigateToStats: (String) -> Unit = {},
    onNavigateToTransactions: () -> Unit = {},
    onAddTransaction: (Transaction?) -> Unit = {},
    onManageTemplates: () -> Unit = {},
    onEditTransaction: (Transaction) -> Unit = {}
) {
    val budgetBooks by viewModel.activeBudgetBooks.collectAsStateWithLifecycle()
    val activeBook by viewModel.activeBudgetBook.collectAsStateWithLifecycle()
    val selectedCal by viewModel.homeCalendar.collectAsStateWithLifecycle()
    val transactions by viewModel.homeFilteredTransactions.collectAsStateWithLifecycle()
    val currentMonthSummary by viewModel.currentMonthSummary.collectAsStateWithLifecycle()
    val totalAmountOwed by viewModel.totalAmountOwed.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val accounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val categories by viewModel.allCategories.collectAsStateWithLifecycle()
    val giftCards by viewModel.allGiftCards.collectAsStateWithLifecycle()
    val accountBalances by viewModel.accountBalances.collectAsStateWithLifecycle()
    val allTemplates by viewModel.allTemplates.collectAsStateWithLifecycle()
    val pendingCardAlerts by viewModel.pendingCardAlerts.collectAsStateWithLifecycle()
    var showPeriodPicker by rememberSaveable { mutableStateOf(false) }

    var showTemplatesSheet by rememberSaveable { mutableStateOf(false) }
    var showSaveTemplateSheet by rememberSaveable { mutableStateOf(false) }

    // Collapsible sections survive rotation and tab switches via rememberSaveable
    var isThresholdAlertsExpanded by rememberSaveable { mutableStateOf(false) }
    var isAccountsHomeExpanded by rememberSaveable { mutableStateOf(false) }

    val currencySim = activeBook?.currencyCode ?: appSettings.currencyCode
    val periodLabel = remember(selectedCal) {
        SimpleDateFormat("MMMM yyyy", Locale.US).format(selectedCal.time)
    }

    val availableGiftCards = remember(giftCards) {
        val now = System.currentTimeMillis()
        giftCards.filter {
            !it.isUsed && (it.purchaseDate + it.validityDays * 24L * 60 * 60 * 1000) > now
        }
    }
    val availableGiftCardValue = remember(availableGiftCards) {
        availableGiftCards.sumOf { it.amount }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Fixed header: period stepper + budget book chips
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
                    .padding(bottom = Dimens.SpacingSmall),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
            ) {
                PeriodHeader(
                    title = periodLabel,
                    onPrev = { viewModel.selectHomeOffset(-1) },
                    onNext = { viewModel.selectHomeOffset(1) },
                    canGoNext = remember(selectedCal) {
                        val now = Calendar.getInstance()
                        selectedCal.get(Calendar.YEAR) < now.get(Calendar.YEAR) ||
                                (selectedCal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                                        selectedCal.get(Calendar.MONTH) < now.get(Calendar.MONTH))
                    },
                    onTitleClick = { showPeriodPicker = true }
                )

                BudgetBookChipRow(
                    budgetBooks = budgetBooks,
                    activeBookId = activeBook?.id,
                    onBookSelected = { viewModel.selectBudgetBook(it) }
                )
            }

            // Vertically scrolling body (draws behind floating bottom pill nav)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.SpacingLarge),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpacingLarge)
            ) {
                // Budget Card (spent, limit, % used, over/left, overflow bar, daily pacing)
                HomeBudgetCard(
                    spent = currentMonthSummary.totalExpense,
                    monthlyLimit = activeBook?.monthlyLimit,
                    selectedCal = selectedCal,
                    currencySim = currencySim,
                    onClick = { onNavigateToStats("EXPENSE") }
                )

                // Summary tiles: I owe & Gift Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium)
                ) {
                    SecondaryCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateToAccounts(null) }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "I owe",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = CurrencyUtils.formatAmountSmart(totalAmountOwed, currencySim),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    SecondaryCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateToGiftCards() }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Gift Cards (${availableGiftCards.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Open gift cards",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = CurrencyUtils.formatAmountSmart(availableGiftCardValue, currencySim),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Collapsible Threshold Alerts
                ThresholdAlertCarousel(
                    pendingCards = pendingCardAlerts,
                    isExpanded = isThresholdAlertsExpanded,
                    onToggleExpand = { isThresholdAlertsExpanded = !isThresholdAlertsExpanded },
                    currencySim = currencySim,
                    onCardClick = { cardId -> onNavigateToAccounts(cardId) },
                    onSeeAllClick = { onNavigateToAccounts(null) }
                )

                // Collapsible Accounts
                AccountsHomeModule(
                    accounts = accounts,
                    accountBalances = accountBalances,
                    appSettings = appSettings,
                    isExpanded = isAccountsHomeExpanded,
                    onToggleExpand = { isAccountsHomeExpanded = !isAccountsHomeExpanded },
                    currencySim = currencySim,
                    onAccountClick = { accountId -> onNavigateToAccounts(accountId) },
                    onSeeAllClick = { onNavigateToAccounts(null) },
                    onSaveCategories = { newCategories ->
                        viewModel.updateHomeAccountCategories(newCategories)
                    }
                )

                // Recent transactions for selected budget
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = onNavigateToTransactions,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "See all ›",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (transactions.isEmpty()) {
                        SecondaryCard {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No transactions for this period",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        TransactionListSection(
                            transactions = transactions.take(10),
                            categories = categories,
                            accounts = accounts,
                            currencySim = currencySim,
                            onTransactionClick = { onEditTransaction(it) }
                        )
                    }
                }

                BottomFloatingNavSpacer(extraHeight = 124.dp)
            }
        }

        if (activeBook != null) {
            StaticTransactionFabs(
                onNewTransaction = { onAddTransaction(null) },
                onFromTemplate = { showTemplatesSheet = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = Dimens.SpacingLarge, bottom = Dimens.FloatingFabClearance)
            )
        }

        val nowCal = Calendar.getInstance()
        val isCurrentHomeMonth = selectedCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
                selectedCal.get(Calendar.MONTH) == nowCal.get(Calendar.MONTH)
        if (!isCurrentHomeMonth) {
            TodayFloatingButton(
                label = "↩ Today",
                onClick = { viewModel.goToTodayHome() },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = Dimens.SpacingLarge, bottom = Dimens.FloatingFabClearance)
            )
        }
    }

    if (showTemplatesSheet) {
        QuickTemplatesBottomSheet(
            templates = allTemplates,
            currencySim = currencySim,
            categories = categories,
            accounts = accounts,
            logInstantly = appSettings.logTemplatesInstantly,
            onLogInstantlyChange = { viewModel.updateLogTemplatesInstantly(it) },
            onDismiss = { showTemplatesSheet = false },
            onTemplateSelected = { template ->
                showTemplatesSheet = false
                if (appSettings.logTemplatesInstantly) {
                    viewModel.logTransactionFromTemplate(template)
                } else {
                    onAddTransaction(viewModel.getPrefillFromTemplate(template))
                }
            },
            onNewTemplate = {
                showTemplatesSheet = false
                showSaveTemplateSheet = true
            },
            onManageTemplates = {
                showTemplatesSheet = false
                onManageTemplates()
            }
        )
    }

    if (showSaveTemplateSheet) {
        SaveTemplateBottomSheet(
            viewModel = viewModel,
            onDismiss = { showSaveTemplateSheet = false },
            onConfirm = { template ->
                viewModel.addTemplate(
                    name = template.name,
                    amount = template.amount,
                    type = template.type,
                    category = template.category,
                    subCategory = template.subCategory,
                    accountId = template.linkedAccountId,
                    toAccountId = template.toAccountId,
                    budgetBookId = template.linkedBudgetBookId,
                    description = template.description,
                    iconName = template.iconName,
                    emojiValue = template.emojiValue,
                    colorHex = template.colorHex
                )
                showSaveTemplateSheet = false
            },
            accounts = accounts,
            categories = categories,
            budgetBooks = budgetBooks,
            currencySim = currencySim
        )
    }
    if (showPeriodPicker) {
        PeriodPickerBottomSheet(
            initialDateMs = selectedCal.timeInMillis,
            allowCustomRange = false,
            onDismiss = { showPeriodPicker = false },
            onSelectDate = { ms ->
                viewModel.setHomeDate(ms)
                showPeriodPicker = false
            }
        )
    }
}

@Composable
private fun HomeBudgetCard(
    spent: Double,
    monthlyLimit: Double?,
    selectedCal: Calendar,
    currencySim: String,
    onClick: () -> Unit
) {
    val now = remember { Calendar.getInstance() }
    val selectedYear = selectedCal.get(Calendar.YEAR)
    val selectedMonth = selectedCal.get(Calendar.MONTH)
    val nowYear = now.get(Calendar.YEAR)
    val nowMonth = now.get(Calendar.MONTH)

    val daysInMonth = selectedCal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
    val isCurrentMonth = selectedYear == nowYear && selectedMonth == nowMonth
    val isPastMonth = (selectedYear < nowYear) || (selectedYear == nowYear && selectedMonth < nowMonth)

    val daysElapsed = when {
        isCurrentMonth -> now.get(Calendar.DAY_OF_MONTH).coerceIn(1, daysInMonth)
        isPastMonth -> daysInMonth
        else -> 0
    }
    val daysLeft = when {
        isCurrentMonth -> (daysInMonth - now.get(Calendar.DAY_OF_MONTH)).coerceAtLeast(0)
        isPastMonth -> 0
        else -> daysInMonth
    }

    val headerLabel = if (isCurrentMonth) {
        "Spent this month"
    } else {
        "Spent in ${SimpleDateFormat("MMMM yyyy", Locale.US).format(selectedCal.time)}"
    }

    val hasValidLimit = monthlyLimit != null && monthlyLimit > 0.0
    val positiveColor = Color(0xFF66BB6A)
    val daysLeftText = if (daysLeft == 1) "1 day left" else "$daysLeft days left"
    val avgDaily = if (daysElapsed > 0) spent / daysElapsed else 0.0

    PrimaryCard(
        modifier = Modifier
            .animateContentSize()
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = headerLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = CurrencyUtils.formatAmountSmart(spent, currencySim),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (hasValidLimit) {
                val limit = monthlyLimit
                val ratio = spent / limit
                val percentUsed = (ratio * 100).toInt()
                val isOver = spent > limit
                val diff = abs(spent - limit)
                val plannedDaily = limit / daysInMonth

                Text(
                    text = "of ${CurrencyUtils.formatAmountSmart(limit, currencySim)} planned",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(2.dp))

                // Progress bar with distinct overflow segment
                BudgetOverflowProgressBar(
                    spent = spent,
                    limit = limit,
                    baseColor = MaterialTheme.colorScheme.primary,
                    overflowColor = MaterialTheme.colorScheme.error,
                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isOver) {
                            "${CurrencyUtils.formatAmountSmart(diff, currencySim)} over"
                        } else {
                            "${CurrencyUtils.formatAmountSmart(diff, currencySim)} left"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isOver) MaterialTheme.colorScheme.error else positiveColor
                    )

                    Text(
                        text = "$percentUsed% used",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                val pacingLine = when {
                    isOver -> buildList {
                        if (daysElapsed > 0) {
                            add("Avg ${CurrencyUtils.formatAmountSmart(avgDaily, currencySim)}/day")
                        }
                        add("plan ${CurrencyUtils.formatAmountSmart(plannedDaily, currencySim)}/day")
                        if (daysLeft > 0) add(daysLeftText)
                    }.joinToString(" · ")
                    daysLeft > 0 -> {
                        val safeDaily = (limit - spent).coerceAtLeast(0.0) / daysLeft
                        "Safe ${CurrencyUtils.formatAmountSmart(safeDaily, currencySim)}/day · $daysLeftText"
                    }
                    else -> buildList {
                        if (daysElapsed > 0) {
                            add("Avg ${CurrencyUtils.formatAmountSmart(avgDaily, currencySim)}/day")
                        }
                        add("plan ${CurrencyUtils.formatAmountSmart(plannedDaily, currencySim)}/day")
                    }.joinToString(" · ")
                }

                Text(
                    text = pacingLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "No monthly limit set",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val fallbackLine = buildList {
                    if (daysElapsed > 0) {
                        add("Avg ${CurrencyUtils.formatAmountSmart(avgDaily, currencySim)}/day")
                    }
                    if (isCurrentMonth && daysLeft > 0) {
                        add(daysLeftText)
                    }
                }.joinToString(" · ")

                if (fallbackLine.isNotEmpty()) {
                    Text(
                        text = fallbackLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun BudgetOverflowProgressBar(
    spent: Double,
    limit: Double,
    baseColor: Color,
    overflowColor: Color,
    trackColor: Color
) {
    val barHeight = 10.dp
    if (limit <= 0.0) return

    if (spent <= limit) {
        val fraction = (spent / limit).coerceIn(0.0, 1.0).toFloat()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(CircleShape)
                .background(trackColor)
        ) {
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(baseColor)
                )
            }
        }
    } else {
        val baseWeight = (limit / spent).toFloat().coerceIn(0.05f, 0.95f)
        val overflowWeight = (1f - baseWeight).coerceAtLeast(0.05f)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(baseWeight)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp))
                    .background(baseColor)
            )
            Box(
                modifier = Modifier
                    .weight(overflowWeight)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topEnd = 50.dp, bottomEnd = 50.dp))
                    .background(overflowColor)
            )
        }
    }
}

@Composable
fun ThresholdAlertCarousel(
    pendingCards: List<CardSpendStatus>,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    currencySim: String,
    onCardClick: (Long) -> Unit,
    onSeeAllClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (pendingCards.isEmpty()) {
            SecondaryCard {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "All spend thresholds met",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF66BB6A),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ArrowDropDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = if (isExpanded) "Collapse threshold alerts" else "Expand threshold alerts",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Threshold alerts (${pendingCards.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                TextButton(
                    onClick = onSeeAllClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "See all ›",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                LazyRow(
                    contentPadding = PaddingValues(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(pendingCards, key = { it.cardId }) { card ->
                        AlertTile(card, currencySim, onClick = { onCardClick(card.cardId) })
                    }
                }
            }
        }
    }
}

@Composable
fun AlertTile(card: CardSpendStatus, currencySim: String, onClick: () -> Unit) {
    val progress = if (card.threshold > 0) (card.currentSpend / card.threshold).coerceIn(0.0, 1.0) else 0.0
    val color = when {
        progress < 0.3 -> MaterialTheme.colorScheme.error
        progress < 0.7 -> Color(0xFFFF9800)
        else -> Color(0xFF66BB6A)
    }
    val remaining = (card.threshold - card.currentSpend).coerceAtLeast(0.0)
    val timeLeftLabel = remember(card.cycleEndMs) {
        card.cycleEndMs?.let { formatCycleTimeLeft(it) }
    }

    SecondaryCard(
        modifier = Modifier
            .width(172.dp)
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = card.cardName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )

            LinearProgressIndicator(
                progress = { progress.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = color,
                trackColor = color.copy(alpha = 0.16f)
            )

            Text(
                text = "${CurrencyUtils.formatAmountSmart(remaining, currencySim)} left",
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (timeLeftLabel != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = timeLeftLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

internal fun formatCycleTimeLeft(
    cycleEndMs: Long,
    nowMs: Long = System.currentTimeMillis()
): String {
    if (cycleEndMs <= nowMs) return "Ends today"

    val nowCal = Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val endCal = Calendar.getInstance().apply {
        timeInMillis = cycleEndMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    var months = (endCal.get(Calendar.YEAR) - nowCal.get(Calendar.YEAR)) * 12 +
        (endCal.get(Calendar.MONTH) - nowCal.get(Calendar.MONTH))
    if (endCal.get(Calendar.DAY_OF_MONTH) < nowCal.get(Calendar.DAY_OF_MONTH)) {
        months -= 1
    }

    if (months >= 1) {
        return if (months == 1) "1 month left" else "$months months left"
    }

    val diffMs = (endCal.timeInMillis - nowCal.timeInMillis).coerceAtLeast(0L)
    val days = ((diffMs + 43_200_000L) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "Ends today"
        days == 1 -> "1 day left"
        else -> "$days days left"
    }
}

@Composable
fun AccountsHomeModule(
    accounts: List<Account>,
    accountBalances: Map<Long, Double>,
    appSettings: AppSettings,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    currencySim: String,
    onAccountClick: (Long) -> Unit,
    onSeeAllClick: () -> Unit,
    onSaveCategories: (Set<String>) -> Unit
) {
    var showCustomizeDialog by rememberSaveable { mutableStateOf(false) }

    val enabledCategories = remember(appSettings.homeAccountCategories) {
        if (appSettings.homeAccountCategories.isBlank()) emptySet()
        else appSettings.homeAccountCategories.split(",").toSet()
    }

    val categoryOrder = remember(appSettings.accountTypeOrder) {
        if (appSettings.accountTypeOrder.isBlank()) {
            listOf("CASH", "WALLET", "BANK", "CREDIT_CARD", "GIFT_CARD")
        } else {
            appSettings.accountTypeOrder.split(",")
        }
    }

    val displayedAccounts = remember(accounts, enabledCategories, categoryOrder) {
        val activeAccounts = accounts.filter { it.isActive && !it.isClosed }
        val result = mutableListOf<Account>()

        categoryOrder.forEach { categoryCode ->
            if (enabledCategories.contains(categoryCode)) {
                val group = activeAccounts.filter { it.type == categoryCode }
                result.addAll(group)
            }
        }

        val unhandledTypes = enabledCategories.filter { cat -> !categoryOrder.contains(cat) }
        unhandledTypes.forEach { catCode ->
            val group = activeAccounts.filter { it.type == catCode }
            result.addAll(group)
        }

        result
    }

    val lazyListState = rememberLazyListState()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleExpand() },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ArrowDropDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = if (isExpanded) "Collapse accounts" else "Expand accounts",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Accounts",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { showCustomizeDialog = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "Customize",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onSeeAllClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "See all ›",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        AnimatedVisibility(visible = isExpanded) {
            if (displayedAccounts.isEmpty()) {
                SecondaryCard(modifier = Modifier.padding(top = 4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No accounts selected. Tap Customize to choose.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyRow(
                    state = lazyListState,
                    contentPadding = PaddingValues(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(displayedAccounts, key = { it.id }) { account ->
                        val balance = accountBalances[account.id] ?: account.currentBalance
                        AccountHomeCard(
                            account = account,
                            balance = balance,
                            currencySim = currencySim,
                            onClick = { onAccountClick(account.id) }
                        )
                    }
                }
            }
        }
    }

    if (showCustomizeDialog) {
        val predefinedTypes = listOf(
            "CASH" to "Cash",
            "WALLET" to "Digital Wallets",
            "BANK" to "Bank Accounts",
            "CREDIT_CARD" to "Credit Cards",
            "GIFT_CARD" to "Gift Cards"
        )
        val predefinedCodes = predefinedTypes.map { it.first }.toSet()
        val customTypes = remember(accounts) {
            accounts
                .map { it.type }
                .distinct()
                .filter { it !in predefinedCodes }
                .sorted()
                .map { it to AccountUtils.formatAccountType(it) }
        }
        val allCategoryPairs = predefinedTypes + customTypes

        CustomizeHomeAccountsDialog(
            enabledCategories = enabledCategories,
            allCategories = allCategoryPairs,
            onDismiss = { showCustomizeDialog = false },
            onSave = { selected ->
                onSaveCategories(selected)
                showCustomizeDialog = false
            }
        )
    }
}

@Composable
fun AccountHomeCard(
    account: Account,
    balance: Double,
    currencySim: String,
    onClick: () -> Unit
) {
    val formattedBalance = remember(balance, currencySim) {
        if (balance >= 0) {
            CurrencyUtils.formatAmountSmart(balance, currencySim)
        } else {
            "-${CurrencyUtils.formatAmountSmart(abs(balance), currencySim)}"
        }
    }

    val balanceTextStyle = when {
        formattedBalance.length > 14 -> MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
        formattedBalance.length > 10 -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        else -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
    }

    val balanceColor = when {
        balance > 0 -> Color(0xFF66BB6A)
        balance < 0 -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }

    SecondaryCard(
        modifier = Modifier
            .width(156.dp)
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = account.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = formattedBalance,
                style = balanceTextStyle,
                color = balanceColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun CustomizeHomeAccountsDialog(
    enabledCategories: Set<String>,
    allCategories: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    var selected by remember { mutableStateOf(enabledCategories) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Display on Home",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                allCategories.forEach { (code, name) ->
                    val isChecked = selected.contains(code)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selected = if (isChecked) selected - code else selected + code
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                selected = if (checked) selected + code else selected - code
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selected) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

}
