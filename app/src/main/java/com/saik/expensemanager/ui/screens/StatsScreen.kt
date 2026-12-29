package com.saik.expensemanager.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saik.expensemanager.data.model.Account
import com.saik.expensemanager.data.model.Category
import com.saik.expensemanager.data.model.Transaction
import com.saik.expensemanager.data.model.isBalanceCorrection
import com.saik.expensemanager.data.model.matchesCategoryFilter
import com.saik.expensemanager.ui.components.*
import com.saik.expensemanager.ui.theme.LocalAppColors
import com.saik.expensemanager.ui.viewmodel.MainViewModel
import com.saik.expensemanager.util.CurrencyUtils
import com.saik.expensemanager.util.FuzzySearch
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun StatsScreen(
    viewModel: MainViewModel,
    onEditTransaction: (Transaction) -> Unit = {}
) {
    val appColors = LocalAppColors.current
    val budgetBooks by viewModel.activeBudgetBooks.collectAsStateWithLifecycle()
    val activeBook by viewModel.activeBudgetBook.collectAsStateWithLifecycle()
    val selectedCal by viewModel.statsCalendar.collectAsStateWithLifecycle()
    val statsCustomRange by viewModel.statsCustomRange.collectAsStateWithLifecycle()
    val allTransactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val categories by viewModel.allCategories.collectAsStateWithLifecycle()
    val accounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    val filterAccountIds by viewModel.statsFilterAccountIds.collectAsStateWithLifecycle()
    val filterCategoryNames by viewModel.statsFilterCategoryNames.collectAsStateWithLifecycle()
    val filterTransactionTypes by viewModel.statsFilterTransactionTypes.collectAsStateWithLifecycle()

    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showPeriodPicker by rememberSaveable { mutableStateOf(false) }

    val statsPeriodMode by viewModel.statsViewMode.collectAsStateWithLifecycle()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var statsSearchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedStatsQuery by remember { mutableStateOf("") }
    LaunchedEffect(statsSearchQuery) {
        delay(300.milliseconds)
        debouncedStatsQuery = statsSearchQuery
    }

    var selectedDetailCategoryName by rememberSaveable { mutableStateOf<String?>(null) }

    androidx.activity.compose.BackHandler(enabled = selectedDetailCategoryName != null) {
        selectedDetailCategoryName = null
    }

    val currencySim = activeBook?.currencyCode ?: appSettings.currencyCode
    val periodModes = remember { listOf("Weekly", "Monthly", "Yearly", "Total") }
    val selectedModeLabel = periodModes[statsPeriodMode.coerceIn(0, 3)]

    // Default to EXPENSE when no type filter is active; follow Filter selections otherwise
    val effectiveTypes = remember(filterTransactionTypes) {
        if (filterTransactionTypes.isEmpty()) setOf("EXPENSE") else filterTransactionTypes
    }

    val totalCenterLabel = remember(effectiveTypes) {
        when (effectiveTypes) {
            setOf("EXPENSE") -> "Total spend"
            setOf("INCOME") -> "Total income"
            setOf("TRANSFER") -> "Total transfers"
            else -> "Total"
        }
    }

    val emptyTypeLabel = remember(effectiveTypes) {
        when (effectiveTypes) {
            setOf("EXPENSE") -> "expense"
            setOf("INCOME") -> "income"
            setOf("TRANSFER") -> "transfer"
            else -> "matching"
        }
    }

    val typeNoteText = remember(filterTransactionTypes) {
        if (filterTransactionTypes.isEmpty()) {
            "Showing expenses by default · Change via Filter"
        } else {
            val names = filterTransactionTypes.map { type ->
                type.lowercase(Locale.getDefault()).replaceFirstChar { it.uppercase() }
            }.sorted()
            "Showing ${names.joinToString(", ").lowercase(Locale.getDefault())} (from Filter)"
        }
    }

    val topPeriodText = remember(statsPeriodMode, selectedCal, statsCustomRange) {
        if (statsCustomRange != null) {
            formatRangeTitle(statsCustomRange!!.first, statsCustomRange!!.second)
        } else {
            when (statsPeriodMode) {
                0 -> formatWeekTitle(selectedCal)
                1 -> SimpleDateFormat("MMMM yyyy", Locale.US).format(selectedCal.time)
                2 -> SimpleDateFormat("yyyy", Locale.US).format(selectedCal.time)
                3 -> "All time"
                else -> ""
            }
        }
    }

    val relevantTransactions = remember(
        allTransactions,
        statsPeriodMode,
        selectedCal,
        activeBook,
        filterAccountIds,
        filterCategoryNames,
        statsCustomRange
    ) {
        val bookId = activeBook?.id ?: return@remember emptyList()
        val filteredByBook = allTransactions.filter { tx ->
            tx.linkedBudgetBookId == bookId || tx.linkedBudgetBookId == -1L
        }
        val filteredByFilters = filteredByBook.filter { tx ->
            val matchesAccount = filterAccountIds.isEmpty() ||
                    filterAccountIds.contains(tx.linkedAccountId) ||
                    (tx.toAccountId != null && filterAccountIds.contains(tx.toAccountId))
            val matchesCategory = tx.matchesCategoryFilter(filterCategoryNames)
            matchesAccount && matchesCategory
        }

        if (statsCustomRange != null) {
            return@remember filteredByFilters.filter {
                it.dateTime in statsCustomRange!!.first..statsCustomRange!!.second
            }
        }

        val targetYear = selectedCal.get(Calendar.YEAR)
        val targetMonth = selectedCal.get(Calendar.MONTH)
        val firstDay = selectedCal.firstDayOfWeek

        when (statsPeriodMode) {
            0 -> {
                val start = (selectedCal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_WEEK, firstDay)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val end = (start.clone() as Calendar).apply {
                    add(Calendar.DATE, 6)
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                filteredByFilters.filter { tx -> tx.dateTime in start.timeInMillis..end.timeInMillis }
            }
            1 -> filteredByFilters.filter { tx ->
                val txCal = Calendar.getInstance().apply { timeInMillis = tx.dateTime }
                txCal.get(Calendar.YEAR) == targetYear && txCal.get(Calendar.MONTH) == targetMonth
            }
            2 -> filteredByFilters.filter { tx ->
                val txCal = Calendar.getInstance().apply { timeInMillis = tx.dateTime }
                txCal.get(Calendar.YEAR) == targetYear
            }
            3 -> filteredByFilters
            else -> emptyList()
        }
    }

    val typedTransactions = remember(relevantTransactions, effectiveTypes, debouncedStatsQuery) {
        val query = debouncedStatsQuery
        val matchingTxs = relevantTransactions.filter { tx ->
            effectiveTypes.contains(tx.type) && !tx.isBalanceCorrection
        }

        if (query.isBlank()) {
            matchingTxs
        } else {
            matchingTxs.map { tx ->
                val catLabel = tx.category.ifBlank { if (tx.type == "TRANSFER") "Transfer" else "" }
                tx to FuzzySearch.similarity(query, "${tx.description} $catLabel ${tx.subCategory.orEmpty()}")
            }
                .filter { (_, score) -> score >= FuzzySearch.DEFAULT_THRESHOLD }
                .sortedWith(
                    compareByDescending<Pair<Transaction, Double>> { it.second }
                        .thenByDescending { it.first.dateTime }
                )
                .map { it.first }
        }
    }

    val totalSum = remember(typedTransactions) { typedTransactions.sumOf { it.amount } }
    val primaryColor = MaterialTheme.colorScheme.primary

    val categoryBreakdowns = remember(typedTransactions, categories, totalSum, primaryColor) {
        val groupedByMainCategory = typedTransactions.groupBy { tx ->
            if (tx.type == "TRANSFER" && tx.category.isBlank()) {
                "Transfer"
            } else {
                val match = categories.find { it.name.equals(tx.category, ignoreCase = true) }
                if (match?.parentId != null) {
                    categories.find { it.id == match.parentId }?.name ?: tx.category
                } else {
                    match?.name ?: tx.category.ifBlank { "Uncategorized" }
                }
            }
        }
        groupedByMainCategory.map { (name, txs) ->
            val sum = txs.sumOf { it.amount }
            val match = categories.find { it.name.equals(name, ignoreCase = true) }
            val color = when {
                name == "Transfer" && match == null -> primaryColor
                match != null -> Color(match.color)
                else -> Color(0xFF90A4AE)
            }
            CategoryBreakdownItem(
                categoryName = name,
                amount = sum,
                percentage = if (totalSum > 0) sum / totalSum else 0.0,
                color = color
            )
        }.sortedByDescending { it.amount }
    }

    // Strip always matches what is listed; transfers excluded
    val stripSpent = remember(typedTransactions) {
        typedTransactions.filter { it.type == "EXPENSE" && !it.isBalanceCorrection }.sumOf { it.amount }
    }
    val stripIncome = remember(typedTransactions) {
        typedTransactions.filter { it.type == "INCOME" && !it.isBalanceCorrection }.sumOf { it.amount }
    }
    val stripNet = stripIncome - stripSpent

    val activeFilterCount = remember(filterAccountIds, filterCategoryNames, filterTransactionTypes) {
        (if (filterTransactionTypes.isNotEmpty()) 1 else 0) +
                (if (filterCategoryNames.isNotEmpty()) 1 else 0) +
                (if (filterAccountIds.isNotEmpty()) 1 else 0)
    }
    val filterActive = activeFilterCount > 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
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
                if (selectedDetailCategoryName != null) {
                    StandardTopAppBar(
                        title = selectedDetailCategoryName!!,
                        navigationIcon = {
                            IconButton(onClick = { selectedDetailCategoryName = null }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Back"
                                )
                            }
                        }
                    )
                } else {
                    PeriodHeader(
                        title = topPeriodText,
                        onPrev = { viewModel.stepStats(-1) },
                        onNext = { viewModel.stepStats(1) },
                        canGoPrev = statsPeriodMode != 3 && statsCustomRange == null,
                        canGoNext = statsPeriodMode != 3 && statsCustomRange == null && viewModel.canStepStatsForward(),
                        onTitleClick = { if (statsPeriodMode != 3) showPeriodPicker = true },
                        showStepper = statsPeriodMode != 3,
                        trailing = {
                            PeriodModeDropdown(
                                modes = periodModes,
                                selectedMode = selectedModeLabel,
                                onModeSelected = { mode ->
                                    viewModel.setStatsViewMode(periodModes.indexOf(mode))
                                }
                            )
                        }
                    )

                    BudgetBookChipRow(
                        budgetBooks = budgetBooks,
                        activeBookId = activeBook?.id,
                        onBookSelected = { viewModel.selectBudgetBook(it) }
                    )

                    SearchAndFilterBar(
                        query = statsSearchQuery,
                        onQueryChange = {
                            statsSearchQuery = it
                            if (it.isEmpty()) focusManager.clearFocus()
                        },
                        placeholder = "Search category or note",
                        isFilterActive = filterActive,
                        filterCount = activeFilterCount,
                        onFilterClick = { showFilterSheet = true },
                        onClearClick = {
                            statsSearchQuery = ""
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
                            onClearFilters = { viewModel.clearStatsFilters() },
                            onRemoveDate = {},
                            onRemoveAccount = { id -> viewModel.setStatsFilterAccounts(filterAccountIds - id) },
                            onRemoveCategory = { name -> viewModel.setStatsFilterCategories(filterCategoryNames - name) },
                            onRemoveTransactionType = { type -> viewModel.setStatsFilterTransactionTypes(filterTransactionTypes - type) }
                        )
                    }

                    Text(
                        text = typeNoteText,
                        style = MaterialTheme.typography.labelSmall,
                        color = appColors.secondaryText,
                        modifier = Modifier.padding(horizontal = Dimens.SpacingLarge)
                    )
                }
            }

            // Scrollable content
            var horizontalDragAmount by remember { mutableFloatStateOf(0f) }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(statsPeriodMode, selectedCal, statsCustomRange) {
                        if (statsPeriodMode == 3 || statsCustomRange != null) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (horizontalDragAmount > 80) {
                                    viewModel.stepStats(-1)
                                } else if (horizontalDragAmount < -80) {
                                    viewModel.stepStats(1)
                                }
                                horizontalDragAmount = 0f
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                horizontalDragAmount += dragAmount
                            }
                        )
                    }
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.SpacingLarge),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpacingLarge)
            ) {
                if (selectedDetailCategoryName != null) {
                    CategoryDetailView(
                        mainCatName = selectedDetailCategoryName!!,
                        typedTransactions = typedTransactions,
                        categories = categories,
                        accounts = accounts,
                        centerLabel = totalCenterLabel,
                        currencySim = currencySim,
                        isPositiveTone = effectiveTypes == setOf("INCOME"),
                        onTransactionClick = onEditTransaction
                    )
                } else if (categoryBreakdowns.isEmpty()) {
                    StatsEmptyState(emptyTypeLabel)
                } else {
                    // Donut card: donut first, compact strip inside the card
                    SecondaryCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                InteractiveDonutChart(
                                    breakdowns = categoryBreakdowns,
                                    totalSum = totalSum,
                                    currencySim = currencySim,
                                    centerLabel = totalCenterLabel
                                )
                            }

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                StatsStripItem(
                                    label = "Spent",
                                    amount = stripSpent,
                                    color = appColors.dues,
                                    currencySim = currencySim
                                )
                                StatsStripItem(
                                    label = "Income",
                                    amount = stripIncome,
                                    color = appColors.positive,
                                    currencySim = currencySim
                                )
                                StatsStripItem(
                                    label = "Net",
                                    amount = stripNet,
                                    color = if (stripNet >= 0) appColors.positive else appColors.dues,
                                    currencySim = currencySim,
                                    signed = true
                                )
                            }
                        }
                    }

                    // Category breakdown card
                    SecondaryCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            categoryBreakdowns.forEach { cb ->
                                CategoryBreakdownListItem(
                                    item = cb,
                                    currencySim = currencySim,
                                    onClick = { selectedDetailCategoryName = cb.categoryName }
                                )
                            }
                        }
                    }
                }

                BottomFloatingNavSpacer()
            }
        }

        // Today / Clear range pill bottom-left
        val nowCal = remember { Calendar.getInstance() }
        val isCurrentStatsPeriod = remember(statsPeriodMode, selectedCal, statsCustomRange) {
            if (statsCustomRange != null || statsPeriodMode == 3) false
            else when (statsPeriodMode) {
                0 -> sameWeek(selectedCal, nowCal)
                1 -> sameMonth(selectedCal, nowCal)
                2 -> selectedCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
                else -> true
            }
        }

        if (statsPeriodMode != 3 && (statsCustomRange != null || !isCurrentStatsPeriod)) {
            TodayFloatingButton(
                label = if (statsCustomRange != null) "✕ Clear range" else "↩ Today",
                onClick = {
                    if (statsCustomRange != null) {
                        viewModel.clearStatsCustomRange()
                    } else {
                        viewModel.goToTodayStats()
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = Dimens.SpacingLarge, bottom = Dimens.FloatingNavClearance)
            )
        }
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            viewModel = viewModel,
            isStats = true,
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showPeriodPicker) {
        PeriodPickerBottomSheet(
            initialDateMs = selectedCal.timeInMillis,
            allowCustomRange = statsPeriodMode != 3,
            onDismiss = { showPeriodPicker = false },
            onSelectDate = { ms ->
                viewModel.setStatsDate(ms)
                showPeriodPicker = false
            },
            onSelectCustomRange = { from, to ->
                viewModel.setStatsCustomRange(from, to)
                showPeriodPicker = false
            }
        )
    }
}

@Composable
private fun StatsStripItem(
    label: String,
    amount: Double,
    color: Color,
    currencySim: String,
    signed: Boolean = false
) {
    val appColors = LocalAppColors.current
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = appColors.secondaryText
        )
        Text(
            text = if (signed) {
                CurrencyUtils.formatAmountWithSignSmart(amount, currencySim)
            } else {
                CurrencyUtils.formatAmountSmart(amount, currencySim)
            },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
fun CategoryDetailView(
    mainCatName: String,
    typedTransactions: List<Transaction>,
    categories: List<Category>,
    accounts: List<Account>,
    centerLabel: String,
    currencySim: String,
    isPositiveTone: Boolean = false,
    onTransactionClick: (Transaction) -> Unit
) {
    val appColors = LocalAppColors.current
    val categoryDetailedTransactions = remember(typedTransactions, categories, mainCatName) {
        val targetLower = mainCatName.lowercase(Locale.getDefault())
        typedTransactions.filter { tx ->
            if (targetLower == "transfer" && tx.type == "TRANSFER" && tx.category.isBlank()) {
                true
            } else {
                val match = categories.find { it.name.equals(tx.category, ignoreCase = true) }
                if (match != null) {
                    match.name.equals(mainCatName, ignoreCase = true) ||
                            (match.parentId != null && categories.find { it.id == match.parentId }?.name?.equals(mainCatName, ignoreCase = true) == true)
                } else {
                    tx.category.equals(mainCatName, ignoreCase = true)
                }
            }
        }
    }

    val totalDetailedSum = categoryDetailedTransactions.sumOf { it.amount }
    val primaryColor = MaterialTheme.colorScheme.primary

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingLarge)) {
        PrimaryCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.SpacingLarge),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = centerLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = appColors.secondaryText
                )
                Text(
                    text = CurrencyUtils.formatAmountSmart(totalDetailedSum, currencySim),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isPositiveTone) appColors.positive else appColors.dues
                )
            }
        }

        val subCategoryBreakdowns = remember(categoryDetailedTransactions, categories, totalDetailedSum, primaryColor) {
            categoryDetailedTransactions.groupBy { tx ->
                tx.subCategory?.takeIf { it.isNotBlank() } ?: tx.category.ifBlank { mainCatName }
            }.map { (name, txs) ->
                val sum = txs.sumOf { it.amount }
                val match = categories.find { it.name.equals(name, ignoreCase = true) }
                CategoryBreakdownItem(
                    categoryName = name,
                    amount = sum,
                    percentage = if (totalDetailedSum > 0) sum / totalDetailedSum else 0.0,
                    color = match?.let { Color(it.color) } ?: primaryColor
                )
            }.sortedByDescending { it.amount }
        }

        if (subCategoryBreakdowns.isNotEmpty()) {
            SecondaryCard {
                Column(
                    modifier = Modifier.padding(Dimens.SpacingLarge),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium)
                ) {
                    SectionHeader("Breakdown", modifier = Modifier.padding(horizontal = 0.dp))
                    subCategoryBreakdowns.forEach { CategoryBreakdownListItem(it, currencySim) }
                }
            }
        }

        SectionHeader("Transactions", modifier = Modifier.padding(horizontal = 0.dp))
        TransactionListSection(
            transactions = categoryDetailedTransactions,
            categories = categories,
            accounts = accounts,
            currencySim = currencySim,
            onTransactionClick = onTransactionClick
        )
    }
}

data class CategoryBreakdownItem(
    val categoryName: String,
    val amount: Double,
    val percentage: Double,
    val color: Color
)

@Composable
fun InteractiveDonutChart(
    breakdowns: List<CategoryBreakdownItem>,
    totalSum: Double,
    currencySim: String,
    centerLabel: String
) {
    val appColors = LocalAppColors.current
    val strokeWidth = 22.dp
    Box(
        modifier = Modifier.size(216.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(strokeWidth / 2)) {
            var startAngle = -90f
            val arcSize = Size(size.width, size.height)
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Butt)
            breakdowns.forEach { cb ->
                val sweep = (cb.percentage * 360f).toFloat()
                if (sweep > 0f) {
                    drawArc(
                        color = cb.color,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset.Zero,
                        size = arcSize,
                        style = stroke
                    )
                    startAngle += sweep
                }
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 34.dp)
        ) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.bodySmall,
                color = appColors.secondaryText,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = CurrencyUtils.formatAmountSmart(totalSum, currencySim),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CategoryBreakdownListItem(
    item: CategoryBreakdownItem,
    currencySim: String,
    onClick: (() -> Unit)? = null
) {
    val appColors = LocalAppColors.current
    val modifier = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    } else {
        Modifier.fillMaxWidth()
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.categoryName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = String.format(Locale.US, "%.1f%%", item.percentage * 100),
                    style = MaterialTheme.typography.bodyMedium,
                    color = appColors.secondaryText
                )
            }
            Text(
                text = CurrencyUtils.formatAmountSmart(item.amount, currencySim),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }

        val fraction = item.percentage.coerceIn(0.0, 1.0).toFloat()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
        ) {
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceAtLeast(0.02f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(item.color)
                )
            }
        }
    }
}

@Composable
fun StatsEmptyState(typeLabel: String) {
    val appColors = LocalAppColors.current
    SecondaryCard {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
            ) {
                Icon(
                    imageVector = Icons.Default.PieChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(56.dp)
                )
                Text(
                    text = "No $typeLabel records found",
                    style = MaterialTheme.typography.titleMedium,
                    color = appColors.secondaryText
                )
            }
        }
    }
}