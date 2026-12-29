package com.saik.expensemanager.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saik.expensemanager.data.model.Account
import com.saik.expensemanager.data.model.Category
import com.saik.expensemanager.data.model.Transaction
import com.saik.expensemanager.data.model.isBalanceCorrection
import com.saik.expensemanager.ui.components.*
import com.saik.expensemanager.ui.theme.LocalAppColors
import com.saik.expensemanager.ui.viewmodel.MainViewModel
import com.saik.expensemanager.ui.viewmodel.ViewMode
import com.saik.expensemanager.util.CurrencyUtils
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    focusSearch: Boolean = false,
    onSearchFocusHandled: () -> Unit = {},
    onAddTransaction: (Transaction?) -> Unit = {},
    onManageTemplates: () -> Unit = {},
    onEditTransaction: (Transaction) -> Unit = {}
) {
    val budgetBooks by viewModel.activeBudgetBooks.collectAsStateWithLifecycle()
    val activeBook by viewModel.activeBudgetBook.collectAsStateWithLifecycle()
    val selectedCal by viewModel.transactionsCalendar.collectAsStateWithLifecycle()
    val customRange by viewModel.transactionsCustomRange.collectAsStateWithLifecycle()
    val transactions by viewModel.filteredTransactions.collectAsStateWithLifecycle()
    val allTransactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val accounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val categories by viewModel.allCategories.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val allTemplates by viewModel.allTemplates.collectAsStateWithLifecycle()

    val filterAccountIds by viewModel.filterAccountIds.collectAsStateWithLifecycle()
    val filterCategoryNames by viewModel.filterCategoryNames.collectAsStateWithLifecycle()
    val filterTransactionTypes by viewModel.filterTransactionTypes.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    val currentViewMode by viewModel.viewMode.collectAsStateWithLifecycle()

    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showPeriodPicker by rememberSaveable { mutableStateOf(false) }
    var selectedDayForSheet by remember { mutableStateOf<Calendar?>(null) }
    var dailyScrollRequest by remember { mutableStateOf<Long?>(null) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(focusSearch) {
        if (focusSearch) {
            focusRequester.requestFocus()
            keyboardController?.show()
            onSearchFocusHandled()
        }
    }

    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showSaveTemplateSheet by remember { mutableStateOf(false) }

    val currencySim = activeBook?.currencyCode ?: appSettings.currencyCode

    var lastTime by remember { mutableLongStateOf(selectedCal.timeInMillis) }
    var slideDirection by remember { mutableIntStateOf(1) }

    LaunchedEffect(selectedCal.timeInMillis) {
        if (selectedCal.timeInMillis != lastTime) {
            slideDirection = if (selectedCal.timeInMillis > lastTime) 1 else -1
            lastTime = selectedCal.timeInMillis
        }
    }

    val activeFilterCount = remember(
        filterAccountIds,
        filterCategoryNames,
        filterTransactionTypes
    ) {
        (if (filterTransactionTypes.isNotEmpty()) 1 else 0) +
                (if (filterCategoryNames.isNotEmpty()) 1 else 0) +
                (if (filterAccountIds.isNotEmpty()) 1 else 0)
    }
    val filterActive = activeFilterCount > 0

    val periodModes = remember {
        ViewMode.entries
            .filter { it != ViewMode.CYCLE }
            .map { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } }
    }
    val selectedModeLabel = currentViewMode.name.lowercase().replaceFirstChar { c -> c.uppercase() }

    val periodLabel = remember(currentViewMode, selectedCal, customRange) {
        if (customRange != null) {
            formatRangeTitle(customRange!!.first, customRange!!.second)
        } else {
            when (currentViewMode) {
                ViewMode.DAILY, ViewMode.CALENDAR ->
                    SimpleDateFormat("MMMM yyyy", Locale.US).format(selectedCal.time)
                ViewMode.WEEKLY -> formatWeekTitle(selectedCal)
                ViewMode.MONTHLY, ViewMode.YEARLY ->
                    SimpleDateFormat("yyyy", Locale.US).format(selectedCal.time)
                else -> ""
            }
        }
    }

    val totalSpent = remember(transactions) {
        transactions.filter { it.type == "EXPENSE" && !it.isBalanceCorrection }.sumOf { it.amount }
    }
    val totalIncome = remember(transactions) {
        transactions.filter { it.type == "INCOME" && !it.isBalanceCorrection }.sumOf { it.amount }
    }
    val netAmount = totalIncome - totalSpent

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Fixed header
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
                    onPrev = { viewModel.stepTransactions(-1) },
                    onNext = { viewModel.stepTransactions(1) },
                    canGoPrev = customRange == null,
                    canGoNext = customRange == null && viewModel.canStepTransactionsForward(),
                    onTitleClick = { showPeriodPicker = true },
                    trailing = {
                        PeriodModeDropdown(
                            modes = periodModes,
                            selectedMode = selectedModeLabel,
                            onModeSelected = { viewModel.setViewMode(ViewMode.valueOf(it.uppercase())) }
                        )
                    }
                )

                BudgetBookChipRow(
                    budgetBooks = budgetBooks,
                    activeBookId = activeBook?.id,
                    onBookSelected = { viewModel.selectBudgetBook(it) }
                )

                SearchAndFilterBar(
                    query = searchQuery,
                    onQueryChange = {
                        viewModel.setSearchQuery(it)
                        if (it.isEmpty()) focusManager.clearFocus()
                    },
                    placeholder = "Search notes or category",
                    isFilterActive = filterActive,
                    filterCount = activeFilterCount,
                    onFilterClick = { showFilterSheet = true },
                    focusRequester = focusRequester,
                    onClearClick = {
                        viewModel.setSearchQuery("")
                        focusManager.clearFocus()
                    }
                )

                if (filterActive) {
                    ActiveFilterChipsRow(
                        filterDateRange = null,
                        filterAccountIds = filterAccountIds,
                        filterCategoryNames = filterCategoryNames,
                        filterTransactionTypes = filterTransactionTypes,
                        accounts = accounts,
                        onClearFilters = { viewModel.clearFilters() },
                        onRemoveDate = {},
                        onRemoveAccount = { id -> viewModel.setFilterAccounts(filterAccountIds - id) },
                        onRemoveCategory = { name -> viewModel.setFilterCategories(filterCategoryNames - name) },
                        onRemoveTransactionType = { type -> viewModel.setFilterTransactionTypes(filterTransactionTypes - type) }
                    )
                }

                TxnsSummaryStrip(
                    spent = totalSpent,
                    income = totalIncome,
                    net = netAmount,
                    currencySim = currencySim,
                    modifier = Modifier.padding(horizontal = Dimens.SpacingLarge)
                )
            }

            var horizontalDragAmount by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(currentViewMode, selectedCal, searchQuery, customRange) {
                        if (searchQuery.isNotEmpty() || customRange != null || currentViewMode == ViewMode.MONTHLY || currentViewMode == ViewMode.YEARLY) {
                            return@pointerInput
                        }
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (horizontalDragAmount > 100) {
                                    viewModel.stepTransactions(-1)
                                } else if (horizontalDragAmount < -100) {
                                    viewModel.stepTransactions(1)
                                }
                                horizontalDragAmount = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                horizontalDragAmount += dragAmount
                            }
                        )
                    }
            ) {
                AnimatedContent(
                    targetState = selectedCal.timeInMillis,
                    transitionSpec = {
                        if (slideDirection > 0) {
                            (slideInHorizontally { it } + fadeIn()).togetherWith(slideOutHorizontally { -it } + fadeOut())
                        } else {
                            (slideInHorizontally { -it } + fadeIn()).togetherWith(slideOutHorizontally { it } + fadeOut())
                        }
                    },
                    label = "transactions_period_transition"
                ) { targetTime ->
                    val animatedCal = remember(targetTime) {
                        Calendar.getInstance().apply { timeInMillis = targetTime }
                    }

                    key(targetTime) {
                        if (searchQuery.isNotEmpty()) {
                            SearchResultsView(
                                transactions = transactions,
                                currencySim = currencySim,
                                categories = categories,
                                accounts = accounts,
                                onEditTransaction = onEditTransaction
                            )
                        } else {
                            when (currentViewMode) {
                                ViewMode.DAILY -> DailyListView(
                                    transactions = transactions,
                                    currencySim = currencySim,
                                    categories = categories,
                                    accounts = accounts,
                                    onEdit = onEditTransaction,
                                    initialScrollDate = dailyScrollRequest,
                                    onScrolled = { dailyScrollRequest = null }
                                )

                                ViewMode.WEEKLY -> DailyListView(
                                    transactions = transactions,
                                    currencySim = currencySim,
                                    categories = categories,
                                    accounts = accounts,
                                    onEdit = onEditTransaction
                                )

                                ViewMode.CALENDAR -> CalendarView(
                                    selectedCal = animatedCal,
                                    transactions = transactions,
                                    currencySim = currencySim,
                                    onDateClick = { cal -> selectedDayForSheet = cal }
                                )

                                ViewMode.MONTHLY -> MonthlyRedesignView(
                                    transactions = transactions,
                                    currencySim = currencySim,
                                    selectedCal = animatedCal,
                                    customRange = customRange,
                                    onMonthClick = { monthCal ->
                                        viewModel.clearTransactionsCustomRange()
                                        viewModel.setTransactionsDate(monthCal.timeInMillis)
                                        viewModel.setViewMode(ViewMode.DAILY)
                                    }
                                )

                                ViewMode.YEARLY -> YearlyRedesignView(
                                    transactions = transactions,
                                    allTransactions = allTransactions,
                                    activeBookId = activeBook?.id,
                                    currencySim = currencySim,
                                    selectedCal = animatedCal,
                                    hasCustomRange = customRange != null,
                                    onMonthClick = { monthCal ->
                                        viewModel.clearTransactionsCustomRange()
                                        viewModel.setTransactionsDate(monthCal.timeInMillis)
                                        viewModel.setViewMode(ViewMode.DAILY)
                                    },
                                    onYearClick = { year ->
                                        viewModel.clearTransactionsCustomRange()
                                        val cal = Calendar.getInstance().apply {
                                            set(Calendar.YEAR, year)
                                            set(Calendar.MONTH, 0)
                                            set(Calendar.DAY_OF_MONTH, 1)
                                            set(Calendar.HOUR_OF_DAY, 0)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }
                                        viewModel.setTransactionsDate(cal.timeInMillis)
                                    }
                                )

                                ViewMode.CYCLE -> {}
                            }
                        }
                    }
                }
            }
        }

        // FABs bottom-right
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

        // Today / Clear range pill bottom-left
        val nowCal = remember { Calendar.getInstance() }
        val isCurrentPeriod = remember(currentViewMode, selectedCal, customRange) {
            if (customRange != null) false
            else when (currentViewMode) {
                ViewMode.DAILY, ViewMode.CALENDAR -> sameMonth(selectedCal, nowCal)
                ViewMode.WEEKLY -> sameWeek(selectedCal, nowCal)
                ViewMode.MONTHLY, ViewMode.YEARLY -> selectedCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
                else -> true
            }
        }

        if (customRange != null || !isCurrentPeriod) {
            TodayFloatingButton(
                label = if (customRange != null) "✕ Clear range" else "↩ Today",
                onClick = {
                    if (customRange != null) {
                        viewModel.clearTransactionsCustomRange()
                    } else {
                        viewModel.goToTodayTransactions()
                    }
                    dailyScrollRequest = null
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = Dimens.SpacingLarge, bottom = Dimens.FloatingFabClearance)
            )
        }
    }

    if (selectedDayForSheet != null) {
        val dateMs = selectedDayForSheet!!.timeInMillis
        val dayTxs = transactions.filter {
            val itCal = Calendar.getInstance().apply { timeInMillis = it.dateTime }
            itCal.get(Calendar.YEAR) == selectedDayForSheet!!.get(Calendar.YEAR) &&
                    itCal.get(Calendar.DAY_OF_YEAR) == selectedDayForSheet!!.get(Calendar.DAY_OF_YEAR)
        }

        DayDetailBottomSheet(
            dateMs = dateMs,
            transactions = dayTxs,
            currencySim = currencySim,
            categories = categories,
            accounts = accounts,
            onDismiss = { selectedDayForSheet = null },
            onEditTransaction = onEditTransaction
        )
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            viewModel = viewModel,
            isStats = false,
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showPeriodPicker) {
        PeriodPickerBottomSheet(
            initialDateMs = selectedCal.timeInMillis,
            allowCustomRange = true,
            onDismiss = { showPeriodPicker = false },
            onSelectDate = { ms ->
                viewModel.setTransactionsDate(ms)
                if (viewModel.viewMode.value == ViewMode.DAILY) {
                    dailyScrollRequest = dayStartMs(ms)
                }
                showPeriodPicker = false
            },
            onSelectCustomRange = { from, to ->
                viewModel.setTransactionsCustomRange(from, to)
                showPeriodPicker = false
            }
        )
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailBottomSheet(
    dateMs: Long,
    transactions: List<Transaction>,
    currencySim: String,
    categories: List<Category>,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onEditTransaction: (Transaction) -> Unit
) {
    val appColors = LocalAppColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dayName = SimpleDateFormat("EEEE", Locale.US).format(Date(dateMs))
    val fullDate = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(dateMs))
    val dayNum = SimpleDateFormat("d", Locale.US).format(Date(dateMs))

    val income = transactions.filter { it.type == "INCOME" && !it.isBalanceCorrection }.sumOf { it.amount }
    val expense = transactions.filter { it.type == "EXPENSE" && !it.isBalanceCorrection }.sumOf { it.amount }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.SpacingLarge)
                .padding(bottom = 32.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            dayNum,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column {
                        Text(dayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(fullDate, style = MaterialTheme.typography.bodySmall, color = appColors.secondaryText)
                    }
                }
                Text(
                    CurrencyUtils.formatAmountWithSign(
                        income - expense,
                        currencySim,
                        if (income - expense >= 0) "INCOME" else "EXPENSE"
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (income - expense >= 0) appColors.positive else appColors.dues
                )
            }

            Spacer(modifier = Modifier.height(Dimens.SpacingLarge))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
            ) {
                SummaryStatCard("INCOME", income, appColors.positive.copy(alpha = 0.1f), appColors.positive, currencySim, Modifier.weight(1f))
                SummaryStatCard("EXPENSE", expense, appColors.dues.copy(alpha = 0.1f), appColors.dues, currencySim, Modifier.weight(1f))
                SummaryStatCard("NET", income - expense, MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f), MaterialTheme.colorScheme.secondary, currencySim, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(Dimens.SpacingLarge))

            if (transactions.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                    Text("No transactions on this day", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
                }
            } else {
                SecondaryCard {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        transactions.forEachIndexed { index, tx ->
                            CompactDayTransactionRow(
                                tx = tx,
                                currencySim = currencySim,
                                accounts = accounts,
                                onClick = {
                                    onDismiss()
                                    onEditTransaction(tx)
                                }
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
            }
        }
    }
}

@Composable
fun SummaryStatCard(
    label: String,
    amount: Double,
    bgColor: Color,
    contentColor: Color,
    currencySim: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(12.dp),
        color = bgColor
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val icon = when (label) {
                    "INCOME" -> Icons.Default.TrendingUp
                    "EXPENSE" -> Icons.Default.TrendingDown
                    else -> Icons.Default.HorizontalRule
                }
                Icon(icon, null, modifier = Modifier.size(12.dp), tint = contentColor)
                Text(label, style = MaterialTheme.typography.labelSmall, color = contentColor, fontWeight = FontWeight.Bold)
            }
            Text(
                CurrencyUtils.formatAmount(amount, currencySim).replace(".00", ""),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveFilterChipsRow(
    filterDateRange: Pair<Long, Long>?,
    filterAccountIds: Set<Long>,
    filterCategoryNames: Set<String>,
    filterTransactionTypes: Set<String> = emptySet(),
    accounts: List<Account>,
    onClearFilters: () -> Unit,
    onRemoveDate: () -> Unit,
    onRemoveAccount: (Long) -> Unit,
    onRemoveCategory: (String) -> Unit,
    onRemoveTransactionType: (String) -> Unit = {}
) {
    if (filterDateRange == null && filterAccountIds.isEmpty() && filterCategoryNames.isEmpty() && filterTransactionTypes.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Dimens.SpacingLarge, vertical = Dimens.SpacingSmall),
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InputChip(
            selected = true,
            onClick = onClearFilters,
            label = { Text("Clear All", style = MaterialTheme.typography.labelMedium) },
            trailingIcon = { Icon(Icons.Default.ClearAll, null, modifier = Modifier.size(14.dp)) }
        )

        filterDateRange?.let {
            val sdf = SimpleDateFormat("MMM d", Locale.US)
            InputChip(
                selected = true,
                onClick = onRemoveDate,
                label = { Text("${sdf.format(Date(it.first))} - ${sdf.format(Date(it.second))}", style = MaterialTheme.typography.labelMedium) },
                trailingIcon = { Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp)) }
            )
        }

        filterAccountIds.forEach { id ->
            val name = accounts.find { it.id == id }?.name ?: "Acc"
            InputChip(
                selected = true,
                onClick = { onRemoveAccount(id) },
                label = { Text(name, style = MaterialTheme.typography.labelMedium) },
                trailingIcon = { Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp)) }
            )
        }

        filterCategoryNames.forEach { name ->
            InputChip(
                selected = true,
                onClick = { onRemoveCategory(name) },
                label = { Text(name, style = MaterialTheme.typography.labelMedium) },
                trailingIcon = { Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp)) }
            )
        }

        filterTransactionTypes.forEach { type ->
            InputChip(
                selected = true,
                onClick = { onRemoveTransactionType(type) },
                label = { Text(type.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium) },
                trailingIcon = { Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp)) }
            )
        }
    }
}

@Composable
private fun TxnsSummaryStrip(
    spent: Double,
    income: Double,
    net: Double,
    currencySim: String,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    SecondaryCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Spent", style = MaterialTheme.typography.labelSmall, color = appColors.secondaryText)
                Text(
                    text = CurrencyUtils.formatAmountSmart(spent, currencySim),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = appColors.dues,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Income", style = MaterialTheme.typography.labelSmall, color = appColors.secondaryText)
                Text(
                    text = CurrencyUtils.formatAmountSmart(income, currencySim),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = appColors.positive,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Net", style = MaterialTheme.typography.labelSmall, color = appColors.secondaryText)
                Text(
                    text = CurrencyUtils.formatAmountWithSignSmart(net, currencySim),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        net > 0 -> appColors.positive
                        net < 0 -> appColors.dues
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun DailyListView(
    transactions: List<Transaction>,
    currencySim: String,
    categories: List<Category>,
    accounts: List<Account>,
    onEdit: (Transaction) -> Unit,
    initialScrollDate: Long? = null,
    onScrolled: (() -> Unit)? = null
) {
    val appColors = LocalAppColors.current
    val listState = rememberLazyListState()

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

    val requestedDay = remember(initialScrollDate) {
        initialScrollDate?.let { dayStartMs(it) }
    }
    val scrollTarget = remember(requestedDay, grouped) {
        if (requestedDay == null || grouped.isEmpty()) {
            null
        } else if (grouped.any { it.first == requestedDay }) {
            requestedDay
        } else {
            val earlier = grouped.map { it.first }.filter { it < requestedDay }.maxOrNull()
            val later = grouped.map { it.first }.filter { it > requestedDay }.minOrNull()
            earlier ?: later
        }
    }
    val highlightKey = remember(scrollTarget, requestedDay) {
        scrollTarget
    }

    LaunchedEffect(scrollTarget, grouped) {
        if (scrollTarget != null) {
            val index = grouped.indexOfFirst { it.first == scrollTarget }
            if (index >= 0) {
                listState.animateScrollToItem(index)
            }
            onScrolled?.invoke()
        } else if (initialScrollDate != null) {
            onScrolled?.invoke()
        }
    }

    if (grouped.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No transactions for this period",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Dimens.SpacingLarge,
            end = Dimens.SpacingLarge,
            top = 4.dp,
            bottom = 160.dp
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium)
    ) {
        items(grouped, key = { it.first }) { (dateMs, txs) ->
            val dayTotal = txs.filter { !it.isBalanceCorrection }.sumOf {
                when (it.type) {
                    "INCOME" -> it.amount
                    "EXPENSE" -> -it.amount
                    else -> 0.0
                }
            }
            val dateLabel = remember(dateMs) {
                SimpleDateFormat("EEE, d MMM", Locale.US).format(Date(dateMs))
            }
            val isHighlighted = highlightKey != null && dateMs == highlightKey

            val containerColor by animateColorAsState(
                targetValue = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surface,
                animationSpec = tween(300),
                label = "daily_card_bg"
            )
            val borderColor by animateColorAsState(
                targetValue = if (isHighlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                animationSpec = tween(300),
                label = "daily_card_border"
            )
            val borderWidth by animateDpAsState(
                targetValue = if (isHighlighted) 1.5.dp else 0.5.dp,
                animationSpec = tween(300),
                label = "daily_card_border_width"
            )

            SecondaryCard(
                colors = CardDefaults.cardColors(containerColor = containerColor),
                border = BorderStroke(borderWidth, borderColor)
            ) {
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
                            color = if (isHighlighted) MaterialTheme.colorScheme.primary else appColors.secondaryText
                        )
                        Text(
                            text = CurrencyUtils.formatAmountWithSignSmart(dayTotal, currencySim),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                dayTotal > 0 -> appColors.positive
                                dayTotal < 0 -> appColors.dues
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }

                    txs.forEachIndexed { index, tx ->
                        CompactDayTransactionRow(
                            tx = tx,
                            currencySim = currencySim,
                            accounts = accounts,
                            onClick = { onEdit(tx) }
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
        item {
            BottomFloatingNavSpacer(extraHeight = 124.dp)
        }
    }
}

@Composable
fun CalendarView(
    selectedCal: Calendar,
    transactions: List<Transaction>,
    currencySim: String,
    onDateClick: (Calendar) -> Unit
) {
    val appColors = LocalAppColors.current
    val year = selectedCal.get(Calendar.YEAR)
    val month = selectedCal.get(Calendar.MONTH)
    val today = Calendar.getInstance()

    val monthTxs = remember(transactions, year, month) {
        transactions.filter {
            val c = Calendar.getInstance().apply { timeInMillis = it.dateTime }
            c.get(Calendar.YEAR) == year && c.get(Calendar.MONTH) == month
        }
    }
    val txByDay = remember(monthTxs, year, month) {
        monthTxs.groupBy {
            val c = Calendar.getInstance().apply { timeInMillis = it.dateTime }
            c.get(Calendar.DAY_OF_MONTH)
        }
    }

    val firstCal = remember(year, month) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    val daysInMonth = firstCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val blankCount = (firstCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY + 7) % 7

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.SpacingLarge)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        ) {
            listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT").forEach { day ->
                Text(
                    text = day,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val cells = remember(year, month, blankCount, daysInMonth) {
            val list = mutableListOf<Int?>()
            repeat(blankCount) { list.add(null) }
            for (d in 1..daysInMonth) list.add(d)
            list
        }

        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    if (day == null) {
                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val cellCal = Calendar.getInstance().apply {
                            set(Calendar.YEAR, year)
                            set(Calendar.MONTH, month)
                            set(Calendar.DAY_OF_MONTH, day)
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        val dayTxs = txByDay[day].orEmpty()
                        val income = dayTxs.filter { it.type == "INCOME" && !it.isBalanceCorrection }.sumOf { it.amount }
                        val expense = dayTxs.filter { it.type == "EXPENSE" && !it.isBalanceCorrection }.sumOf { it.amount }
                        val net = income - expense
                        val isFuture = cellCal.after(today)
                        val isToday = sameDay(cellCal.timeInMillis, today.timeInMillis)
                        val isSelected = day == selectedCal.get(Calendar.DAY_OF_MONTH) &&
                                year == selectedCal.get(Calendar.YEAR) &&
                                month == selectedCal.get(Calendar.MONTH)

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                )
                                .border(
                                    0.5.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable(enabled = !isFuture) { onDateClick(cellCal) }
                                .padding(4.dp)
                        ) {
                            Text(
                                text = day.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    isToday -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.align(Alignment.TopStart)
                            )

                            if (!isFuture && (income != 0.0 || expense != 0.0)) {
                                Text(
                                    text = CurrencyUtils.formatAmountWithSignSmart(net, currencySim),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        net > 0 -> appColors.positive
                                        net < 0 -> appColors.dues
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.align(Alignment.BottomEnd)
                                )
                            }

                            if (isToday) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .align(Alignment.BottomStart)
                                )
                            }
                        }
                    }
                }
                repeat(7 - week.size) {
                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                }
            }
        }
    }
}

private data class MonthSummary(
    val monthMs: Long,
    val year: Int,
    val month: Int,
    val income: Double,
    val expense: Double,
    val net: Double
)

@Composable
fun MonthlyRedesignView(
    transactions: List<Transaction>,
    currencySim: String,
    selectedCal: Calendar,
    customRange: Pair<Long, Long>?,
    onMonthClick: (Calendar) -> Unit
) {
    val selectedYear = selectedCal.get(Calendar.YEAR)
    val now = Calendar.getInstance()

    val months = remember(transactions, selectedYear, customRange) {
        val list = mutableListOf<MonthSummary>()
        if (customRange != null) {
            val start = Calendar.getInstance().apply { timeInMillis = customRange.first }
            val end = Calendar.getInstance().apply { timeInMillis = customRange.second }
            val cursor = Calendar.getInstance().apply {
                set(Calendar.YEAR, start.get(Calendar.YEAR))
                set(Calendar.MONTH, start.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val endMonth = Calendar.getInstance().apply {
                set(Calendar.YEAR, end.get(Calendar.YEAR))
                set(Calendar.MONTH, end.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            while (!cursor.after(endMonth)) {
                val y = cursor.get(Calendar.YEAR)
                val m = cursor.get(Calendar.MONTH)
                val mStart = cursor.timeInMillis
                val mEnd = (cursor.clone() as Calendar).apply {
                    add(Calendar.MONTH, 1)
                    add(Calendar.MILLISECOND, -1)
                }.timeInMillis
                val mTxs = transactions.filter { it.dateTime in mStart..mEnd }
                val inc = mTxs.filter { it.type == "INCOME" && !it.isBalanceCorrection }.sumOf { it.amount }
                val exp = mTxs.filter { it.type == "EXPENSE" && !it.isBalanceCorrection }.sumOf { it.amount }
                list.add(MonthSummary(mStart, y, m, inc, exp, inc - exp))
                cursor.add(Calendar.MONTH, 1)
            }
            list.reversed()
        } else {
            val lastMonth = if (selectedYear == now.get(Calendar.YEAR)) now.get(Calendar.MONTH) else 11
            for (m in lastMonth downTo 0) {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, selectedYear)
                    set(Calendar.MONTH, m)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val mStart = cal.timeInMillis
                val mEnd = (cal.clone() as Calendar).apply {
                    add(Calendar.MONTH, 1)
                    add(Calendar.MILLISECOND, -1)
                }.timeInMillis
                val mTxs = transactions.filter { it.dateTime in mStart..mEnd }
                val inc = mTxs.filter { it.type == "INCOME" && !it.isBalanceCorrection }.sumOf { it.amount }
                val exp = mTxs.filter { it.type == "EXPENSE" && !it.isBalanceCorrection }.sumOf { it.amount }
                list.add(MonthSummary(mStart, selectedYear, m, inc, exp, inc - exp))
            }
        }
        list
    }

    val maxValue = remember(months) {
        months.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1.0) ?: 1.0
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Dimens.SpacingLarge,
            end = Dimens.SpacingLarge,
            top = 4.dp,
            bottom = 222.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(months, key = { it.monthMs }) { item ->
            val monthCal = Calendar.getInstance().apply { timeInMillis = item.monthMs }
            MonthOverviewCard(
                monthName = SimpleDateFormat("MMMM", Locale.US).format(monthCal.time),
                net = item.net,
                income = item.income,
                expense = item.expense,
                maxValue = maxValue,
                currencySim = currencySim,
                onClick = { onMonthClick(monthCal) }
            )
        }
    }
}

@Composable
private fun MonthOverviewCard(
    monthName: String,
    net: Double,
    income: Double,
    expense: Double,
    maxValue: Double,
    currencySim: String,
    onClick: () -> Unit
) {
    val appColors = LocalAppColors.current
    SecondaryCard(modifier = Modifier.clickable { onClick() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = monthName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = CurrencyUtils.formatAmountWithSignSmart(net, currencySim),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        net > 0 -> appColors.positive
                        net < 0 -> appColors.dues
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
            }

            MonthBar(fraction = (income / maxValue).toFloat(), color = appColors.positive)
            MonthBar(fraction = (expense / maxValue).toFloat(), color = appColors.dues)

            Text(
                text = "In ${CurrencyUtils.formatAmountSmart(income, currencySim)} · Spent ${CurrencyUtils.formatAmountSmart(expense, currencySim)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MonthBar(fraction: Float, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f).coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

@Composable
fun YearlyRedesignView(
    transactions: List<Transaction>,
    allTransactions: List<Transaction>,
    activeBookId: Long?,
    currencySim: String,
    selectedCal: Calendar,
    hasCustomRange: Boolean,
    onMonthClick: (Calendar) -> Unit,
    onYearClick: (Int) -> Unit
) {
    val appColors = LocalAppColors.current
    val selectedYear = selectedCal.get(Calendar.YEAR)

    val monthEntries = remember(transactions, selectedYear, hasCustomRange) {
        if (hasCustomRange) {
            val monthsPresent = transactions
                .filter { !it.isBalanceCorrection && it.type == "EXPENSE" }
                .groupBy { tx ->
                    val c = Calendar.getInstance().apply { timeInMillis = tx.dateTime }
                    c.get(Calendar.YEAR) * 12 + c.get(Calendar.MONTH)
                }
                .mapValues { (_, txs) -> txs.sumOf { it.amount } }
                .toSortedMap()
            monthsPresent.entries.map { (key, spend) ->
                val y = key / 12
                val m = key % 12
                val cal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, y); set(Calendar.MONTH, m); set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                Triple(cal, spend, SimpleDateFormat("MMM", Locale.US).format(cal.time).take(1))
            }
        } else {
            (0..11).map { month ->
                val start = Calendar.getInstance().apply {
                    set(Calendar.YEAR, selectedYear); set(Calendar.MONTH, month); set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val end = (Calendar.getInstance().apply {
                    timeInMillis = start.timeInMillis
                    add(Calendar.MONTH, 1)
                    add(Calendar.MILLISECOND, -1)
                }).timeInMillis
                val spend = transactions.filter {
                    it.dateTime in start.timeInMillis..end && it.type == "EXPENSE" && !it.isBalanceCorrection
                }.sumOf { it.amount }
                Triple(start, spend, listOf("J","F","M","A","M","J","J","A","S","O","N","D")[month])
            }
        }
    }

    val maxSpend = remember(monthEntries) {
        monthEntries.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
    }
    val highest = remember(monthEntries) {
        monthEntries.maxByOrNull { it.second }
    }

    val otherYears = remember(allTransactions, activeBookId, selectedYear, hasCustomRange) {
        if (hasCustomRange) emptyList()
        else {
            allTransactions
                .filter { activeBookId == null || it.linkedBudgetBookId == activeBookId || it.linkedBudgetBookId == -1L }
                .filter { !it.isBalanceCorrection && it.type != "TRANSFER" }
                .groupBy { Calendar.getInstance().apply { timeInMillis = it.dateTime }.get(Calendar.YEAR) }
                .map { (year, txs) ->
                    val inc = txs.filter { it.type == "INCOME" }.sumOf { it.amount }
                    val exp = txs.filter { it.type == "EXPENSE" }.sumOf { it.amount }
                    year to (inc - exp)
                }
                .filter { it.first != selectedYear }
                .sortedByDescending { it.first }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.SpacingLarge)
            .padding(top = 4.dp, bottom = 222.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SecondaryCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Spend by month · tap to open",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    monthEntries.forEach { (cal, spend, _) ->
                        val fraction = (spend / maxSpend).toFloat().coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { onMonthClick(cal) },
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(fraction.coerceAtLeast(if (spend > 0) 0.03f else 0.01f))
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(
                                        if (spend > 0) appColors.dues
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                                    )
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    monthEntries.forEach { (_, _, label) ->
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val highestText = if (highest != null && highest.second > 0.0) {
                    val highestMonth = SimpleDateFormat("MMMM", Locale.US).format(highest.first.time)
                    "Highest: $highestMonth, ${CurrencyUtils.formatAmountSmart(highest.second, currencySim)}"
                } else {
                    "Highest: None"
                }
                Text(
                    text = highestText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        otherYears.forEach { (year, net) ->
            SecondaryCard(modifier = Modifier.clickable { onYearClick(year) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = year.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = CurrencyUtils.formatAmountWithSignSmart(net, currencySim),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            net > 0 -> appColors.positive
                            net < 0 -> appColors.dues
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SearchResultsView(
    transactions: List<Transaction>,
    currencySim: String,
    categories: List<Category>,
    accounts: List<Account>,
    onEditTransaction: (Transaction) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.SpacingLarge)
    ) {
        TransactionListSection(
            transactions = transactions,
            categories = categories,
            accounts = accounts,
            currencySim = currencySim,
            onTransactionClick = onEditTransaction,
            showDateHeaders = true,
            modifier = Modifier
                .navigationBarsPadding()
                .padding(top = 4.dp, bottom = 160.dp)
        )
    }
}