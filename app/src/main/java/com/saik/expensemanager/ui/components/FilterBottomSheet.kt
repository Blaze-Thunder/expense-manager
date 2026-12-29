package com.saik.expensemanager.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saik.expensemanager.data.model.Account
import com.saik.expensemanager.data.model.Category
import com.saik.expensemanager.data.model.Transaction
import com.saik.expensemanager.data.model.isBalanceCorrection
import com.saik.expensemanager.data.model.matchesCategoryFilter
import com.saik.expensemanager.ui.screens.AccountUtils
import com.saik.expensemanager.ui.screens.CategoryUtils
import com.saik.expensemanager.ui.viewmodel.MainViewModel
import com.saik.expensemanager.ui.viewmodel.ViewMode
import java.text.SimpleDateFormat
import java.util.*

private const val TAB_CATEGORIES = "CATEGORIES"
private const val TAB_ACCOUNTS = "ACCOUNTS"

private const val PRESET_THIS_MONTH = "THIS_MONTH"
private const val PRESET_LAST_MONTH = "LAST_MONTH"
private const val PRESET_THREE_MONTHS = "THREE_MONTHS"
private const val PRESET_THIS_YEAR = "THIS_YEAR"
private const val PRESET_ALL_TIME = "ALL_TIME"
private const val PRESET_CUSTOM = "CUSTOM"

private val PredefinedAccountTypes = listOf("CASH", "WALLET", "BANK", "CREDIT_CARD", "GIFT_CARD")

private val AccountTypeTitles = mapOf(
    "CASH" to "Cash",
    "WALLET" to "Digital Wallets",
    "BANK" to "Bank Accounts",
    "CREDIT_CARD" to "Credit Cards",
    "GIFT_CARD" to "Gift Cards"
)

private data class AccountFilterGroup(
    val key: String,
    val title: String,
    val accounts: List<Account>
)

private data class CategoryNode(
    val parent: Category,
    val children: List<Category>
)

private sealed interface CategorySearchItem {
    data class Parent(val node: CategoryNode) : CategorySearchItem
    data class Child(val parent: Category, val child: Category) : CategorySearchItem
}

private val SetLongSaver = listSaver<Set<Long>, Long>(
    save = { it.toList() },
    restore = { it.toSet() }
)

private val SetStringSaver = listSaver<Set<String>, String>(
    save = { it.toList() },
    restore = { it.toSet() }
)

private val DateRangeSaver = listSaver<Pair<Long, Long>?, Long>(
    save = { range -> if (range == null) emptyList() else listOf(range.first, range.second) },
    restore = { list -> if (list.size == 2) list[0] to list[1] else null }
)

private fun monthRange(monthOffset: Int): Pair<Long, Long> {
    val startCal = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.MONTH, monthOffset)
    }
    val endCal = (startCal.clone() as Calendar).apply {
        add(Calendar.MONTH, 1)
        add(Calendar.MILLISECOND, -1)
    }
    return startCal.timeInMillis to endCal.timeInMillis
}

private fun computeDatePresets(): Map<String, Pair<Long, Long>> {
    val thisMonth = monthRange(0)
    val lastMonth = monthRange(-1)
    val threeMonths = monthRange(-2).first to thisMonth.second

    val yearStart = Calendar.getInstance().apply {
        set(Calendar.MONTH, 0)
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val yearEnd = (yearStart.clone() as Calendar).apply {
        add(Calendar.YEAR, 1)
        add(Calendar.MILLISECOND, -1)
    }

    return mapOf(
        PRESET_THIS_MONTH to thisMonth,
        PRESET_LAST_MONTH to lastMonth,
        PRESET_THREE_MONTHS to threeMonths,
        PRESET_THIS_YEAR to (yearStart.timeInMillis to yearEnd.timeInMillis)
    )
}

private fun formatDateRange(range: Pair<Long, Long>): String {
    val sdf = SimpleDateFormat("d MMM", Locale.US)
    return "${sdf.format(Date(range.first))} – ${sdf.format(Date(range.second))}"
}

private fun allowedCategoryTypes(isStats: Boolean, selectedTypes: Set<String>): Set<String> {
    val effective = if (isStats && selectedTypes.isEmpty()) setOf("EXPENSE") else selectedTypes
    if (effective.isEmpty()) return setOf("EXPENSE", "INCOME")
    return effective.filter { it == "EXPENSE" || it == "INCOME" }.toSet()
}

private fun buildCategoryNodes(categories: List<Category>, allowedTypes: Set<String>): List<CategoryNode> {
    if (allowedTypes.isEmpty()) return emptyList()
    val typeCats = categories.filter { it.type in allowedTypes }
    val parents = typeCats.filter { it.parentId == null }.distinctBy { it.name }
    val parentIds = parents.map { it.id }.toSet()
    val childrenByParent = typeCats
        .filter { it.parentId != null && it.parentId in parentIds }
        .groupBy { it.parentId }

    return parents.map { parent ->
        val children = (childrenByParent[parent.id] ?: emptyList()).distinctBy { it.name }
        CategoryNode(parent = parent, children = children)
    }
}

private fun validCategoryKeys(nodes: List<CategoryNode>): Set<String> {
    val keys = mutableSetOf<String>()
    nodes.forEach { node ->
        keys.add(node.parent.name)
        node.children.forEach { child ->
            keys.add("${node.parent.name}/${child.name}")
        }
    }
    return keys
}

private fun pruneCategoryKeys(selected: Set<String>, nodes: List<CategoryNode>): Set<String> {
    val valid = validCategoryKeys(nodes)
    return selected.intersect(valid)
}

private fun buildAccountGroups(accounts: List<Account>, query: String): List<AccountFilterGroup> {
    val byType = accounts.groupBy { it.type }
    val types = (PredefinedAccountTypes + byType.keys.filter { it !in PredefinedAccountTypes }.sorted())
        .filter { byType.containsKey(it) }

    val q = query.trim()
    return types.mapNotNull { type ->
        val title = AccountTypeTitles[type] ?: AccountUtils.formatAccountType(type)
        val sorted = (byType[type] ?: emptyList())
            .sortedWith(compareBy<Account> { it.displayOrder }.thenBy { it.name.lowercase(Locale.getDefault()) })
        val filtered = if (q.isEmpty()) {
            sorted
        } else {
            val groupMatches = title.contains(q, ignoreCase = true)
            sorted.filter { groupMatches || it.name.contains(q, ignoreCase = true) }
        }
        if (filtered.isEmpty()) null else AccountFilterGroup(key = type, title = title, accounts = filtered)
    }
}

private fun transactionsBaseRange(cal: Calendar, mode: ViewMode): Pair<Long, Long> {
    val start = (cal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return when (mode) {
        ViewMode.DAILY, ViewMode.MONTHLY, ViewMode.CYCLE -> {
            start.set(Calendar.DAY_OF_MONTH, 1)
            val end = (start.clone() as Calendar).apply {
                add(Calendar.MONTH, 1)
                add(Calendar.MILLISECOND, -1)
            }
            start.timeInMillis to end.timeInMillis
        }
        ViewMode.WEEKLY -> {
            start.set(Calendar.DAY_OF_WEEK, start.firstDayOfWeek)
            val end = (start.clone() as Calendar).apply {
                add(Calendar.DATE, 7)
                add(Calendar.MILLISECOND, -1)
            }
            start.timeInMillis to end.timeInMillis
        }
        ViewMode.YEARLY -> {
            start.set(Calendar.DAY_OF_YEAR, 1)
            val end = (start.clone() as Calendar).apply {
                add(Calendar.YEAR, 1)
                add(Calendar.MILLISECOND, -1)
            }
            start.timeInMillis to end.timeInMillis
        }
        ViewMode.CALENDAR -> {
            start.set(Calendar.DAY_OF_MONTH, 1)
            val offset = (start.get(Calendar.DAY_OF_WEEK) - start.firstDayOfWeek + 7) % 7
            start.add(Calendar.DAY_OF_MONTH, -offset)
            val end = (start.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, 42)
                add(Calendar.MILLISECOND, -1)
            }
            start.timeInMillis to end.timeInMillis
        }
    }
}

private fun statsBaseRange(cal: Calendar, mode: Int): Pair<Long, Long>? {
    val start = (cal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return when (mode) {
        0 -> {
            start.set(Calendar.DAY_OF_WEEK, start.firstDayOfWeek)
            val end = (start.clone() as Calendar).apply {
                add(Calendar.DATE, 6)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            start.timeInMillis to end.timeInMillis
        }
        1 -> {
            start.set(Calendar.DAY_OF_MONTH, 1)
            val end = (start.clone() as Calendar).apply {
                add(Calendar.MONTH, 1)
                add(Calendar.MILLISECOND, -1)
            }
            start.timeInMillis to end.timeInMillis
        }
        2 -> {
            start.set(Calendar.DAY_OF_YEAR, 1)
            val end = (start.clone() as Calendar).apply {
                add(Calendar.YEAR, 1)
                add(Calendar.MILLISECOND, -1)
            }
            start.timeInMillis to end.timeInMillis
        }
        3 -> null
        else -> null
    }
}

private fun countMatchingTransactions(
    allTransactions: List<Transaction>,
    activeBookId: Long?,
    isStats: Boolean,
    baseRange: Pair<Long, Long>?,
    dateRange: Pair<Long, Long>?,
    effectiveTypes: Set<String>,
    selectedCategoryNames: Set<String>,
    selectedAccountIds: Set<Long>
): Int {
    if (isStats && activeBookId == null) return 0
    val range = dateRange ?: baseRange
    return allTransactions.count { tx ->
        if (isStats && tx.isBalanceCorrection) return@count false
        if (activeBookId != null && tx.linkedBudgetBookId != activeBookId && tx.linkedBudgetBookId != -1L) {
            return@count false
        }
        if (range != null && tx.dateTime !in range.first..range.second) return@count false
        if (effectiveTypes.isNotEmpty() && !effectiveTypes.contains(tx.type)) return@count false
        if (selectedCategoryNames.isNotEmpty() && !tx.matchesCategoryFilter(selectedCategoryNames)) {
            return@count false
        }
        if (selectedAccountIds.isNotEmpty()) {
            val matches = selectedAccountIds.contains(tx.linkedAccountId) ||
                    (tx.toAccountId != null && selectedAccountIds.contains(tx.toAccountId))
            if (!matches) return@count false
        }
        true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterBottomSheet(
    viewModel: MainViewModel,
    isStats: Boolean = false,
    onDismiss: () -> Unit
) {
    val accounts by viewModel.allAccounts.collectAsState()
    val categories by viewModel.allCategories.collectAsState()
    val allTransactions by viewModel.allTransactions.collectAsState()
    val activeBook by viewModel.activeBudgetBook.collectAsState()
    val transactionsCal by viewModel.transactionsCalendar.collectAsState()
    val statsCal by viewModel.statsCalendar.collectAsState()
    val transactionsViewMode by viewModel.viewMode.collectAsState()
    val statsViewMode by viewModel.statsViewMode.collectAsState()

    val filterDateRange by (if (isStats) viewModel.statsFilterDateRange else viewModel.filterDateRange).collectAsState()
    val filterAccountIds by (if (isStats) viewModel.statsFilterAccountIds else viewModel.filterAccountIds).collectAsState()
    val filterCategoryNames by (if (isStats) viewModel.statsFilterCategoryNames else viewModel.filterCategoryNames).collectAsState()
    val filterTransactionTypes by (if (isStats) viewModel.statsFilterTransactionTypes else viewModel.filterTransactionTypes).collectAsState()

    val initialTypes = if (isStats && filterTransactionTypes.isEmpty()) setOf("EXPENSE") else filterTransactionTypes

    var tempDateRange by rememberSaveable(stateSaver = DateRangeSaver) { mutableStateOf(filterDateRange) }
    var tempAccountIds by rememberSaveable(stateSaver = SetLongSaver) { mutableStateOf(filterAccountIds) }
    var tempCategoryNames by rememberSaveable(stateSaver = SetStringSaver) { mutableStateOf(filterCategoryNames) }
    var tempTransactionTypes by rememberSaveable(stateSaver = SetStringSaver) { mutableStateOf(initialTypes) }

    var activeTab by rememberSaveable { mutableStateOf(TAB_CATEGORIES) }
    var categorySearch by rememberSaveable { mutableStateOf("") }
    var accountSearch by rememberSaveable { mutableStateOf("") }
    var openedParentId by rememberSaveable { mutableStateOf(-1L) }
    var showDateRangePicker by rememberSaveable { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val presets = remember { computeDatePresets() }

    val selectedDateKey = remember(tempDateRange, presets) {
        when {
            tempDateRange == null -> PRESET_ALL_TIME
            else -> presets.entries.firstOrNull { it.value == tempDateRange }?.key ?: PRESET_CUSTOM
        }
    }

    val allowedTypes = allowedCategoryTypes(isStats, tempTransactionTypes)
    val categoryNodes = remember(categories, allowedTypes) { buildCategoryNodes(categories, allowedTypes) }
    val activeCategoryNames = remember(tempCategoryNames, categoryNodes) {
        pruneCategoryKeys(tempCategoryNames, categoryNodes)
    }

    LaunchedEffect(categoryNodes) {
        val pruned = pruneCategoryKeys(tempCategoryNames, categoryNodes)
        if (pruned != tempCategoryNames) tempCategoryNames = pruned
        if (openedParentId >= 0L && categoryNodes.none { it.parent.id == openedParentId }) {
            openedParentId = -1L
        }
    }

    val effectiveDraftTypes = if (isStats) {
        if (tempTransactionTypes.isEmpty()) setOf("EXPENSE") else tempTransactionTypes
    } else {
        tempTransactionTypes
    }

    val typeSectionActive = if (isStats) {
        tempTransactionTypes.isNotEmpty() && tempTransactionTypes != setOf("EXPENSE")
    } else {
        tempTransactionTypes.isNotEmpty()
    }

    val filterCount = (if (tempDateRange != null) 1 else 0) +
            (if (typeSectionActive) 1 else 0) +
            (if (activeCategoryNames.isNotEmpty()) 1 else 0) +
            (if (tempAccountIds.isNotEmpty()) 1 else 0)

    val baseRange = remember(
        isStats,
        transactionsCal.timeInMillis,
        transactionsViewMode,
        statsCal.timeInMillis,
        statsViewMode
    ) {
        if (isStats) statsBaseRange(statsCal, statsViewMode)
        else transactionsBaseRange(transactionsCal, transactionsViewMode)
    }

    val matchingCount = remember(
        allTransactions,
        activeBook?.id,
        isStats,
        baseRange,
        tempDateRange,
        effectiveDraftTypes,
        activeCategoryNames,
        tempAccountIds
    ) {
        countMatchingTransactions(
            allTransactions = allTransactions,
            activeBookId = activeBook?.id,
            isStats = isStats,
            baseRange = baseRange,
            dateRange = tempDateRange,
            effectiveTypes = effectiveDraftTypes,
            selectedCategoryNames = activeCategoryNames,
            selectedAccountIds = tempAccountIds
        )
    }

    fun toggleParentCategory(parent: Category) {
        val current = activeCategoryNames
        val parentKey = parent.name
        val childPrefix = "$parentKey/"
        tempCategoryNames = if (current.contains(parentKey)) {
            current - parentKey
        } else {
            current.filterNot { it.startsWith(childPrefix) }.toSet() + parentKey
        }
    }

    fun toggleChildCategory(parent: Category, child: Category) {
        val current = activeCategoryNames
        val key = "${parent.name}/${child.name}"
        tempCategoryNames = if (current.contains(key)) {
            current - key
        } else {
            (current - parent.name) + key
        }
    }

    val clearAll: () -> Unit = {
        tempDateRange = null
        tempAccountIds = emptySet()
        tempCategoryNames = emptySet()
        tempTransactionTypes = if (isStats) setOf("EXPENSE") else emptySet()
        categorySearch = ""
        accountSearch = ""
        openedParentId = -1L
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(modifier = Modifier.fillMaxHeight(0.92f)) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filters",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = clearAll) {
                    Text("Clear all")
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            // Date row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dateChips = listOf(
                    PRESET_THIS_MONTH to "This month",
                    PRESET_LAST_MONTH to "Last month",
                    PRESET_THREE_MONTHS to "3 months",
                    PRESET_THIS_YEAR to "This year",
                    PRESET_ALL_TIME to "All time"
                )
                dateChips.forEach { (key, label) ->
                    FilterChip(
                        selected = selectedDateKey == key,
                        onClick = {
                            tempDateRange = if (key == PRESET_ALL_TIME) null else presets[key]
                        },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = if (selectedDateKey == key) {
                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
                val customLabel = if (selectedDateKey == PRESET_CUSTOM && tempDateRange != null) {
                    formatDateRange(tempDateRange!!)
                } else {
                    "Custom"
                }
                FilterChip(
                    selected = selectedDateKey == PRESET_CUSTOM,
                    onClick = { showDateRangePicker = true },
                    label = { Text(customLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = if (selectedDateKey == PRESET_CUSTOM) {
                        { Icon(Icons.Default.DateRange, null, modifier = Modifier.size(16.dp)) }
                    } else null
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Type row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val types = listOf(
                    "EXPENSE" to "Expense",
                    "INCOME" to "Income",
                    "TRANSFER" to "Transfer"
                )
                types.forEach { (code, label) ->
                    val selected = tempTransactionTypes.contains(code)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val newSet = if (selected) tempTransactionTypes - code else tempTransactionTypes + code
                            tempTransactionTypes = if (isStats && newSet.isEmpty()) setOf("EXPENSE") else newSet
                        },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Tabs
            TabRow(
                selectedTabIndex = if (activeTab == TAB_CATEGORIES) 0 else 1
            ) {
                Tab(
                    selected = activeTab == TAB_CATEGORIES,
                    onClick = { activeTab = TAB_CATEGORIES },
                    text = { Text("Categories") }
                )
                Tab(
                    selected = activeTab == TAB_ACCOUNTS,
                    onClick = { activeTab = TAB_ACCOUNTS },
                    text = { Text("Accounts") }
                )
            }

            // Search field
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                val searchValue = if (activeTab == TAB_CATEGORIES) categorySearch else accountSearch
                FilterSearchField(
                    value = searchValue,
                    onValueChange = {
                        if (activeTab == TAB_CATEGORIES) categorySearch = it else accountSearch = it
                    },
                    placeholder = if (activeTab == TAB_CATEGORIES) "Search categories..." else "Search accounts..."
                )
            }

            // Scrollable content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                if (activeTab == TAB_CATEGORIES) {
                    if (categorySearch.isNotBlank()) {
                        CategorySearchResults(
                            nodes = categoryNodes,
                            query = categorySearch,
                            selectedNames = activeCategoryNames,
                            onToggleParent = { toggleParentCategory(it) },
                            onToggleChild = { parent, child -> toggleChildCategory(parent, child) }
                        )
                    } else {
                        CategoryGrid(
                            nodes = categoryNodes,
                            selectedNames = activeCategoryNames,
                            openedParentId = if (openedParentId >= 0L) openedParentId else null,
                            onOpenParent = { openedParentId = it },
                            onToggleParent = { toggleParentCategory(it) },
                            onToggleChild = { parent, child -> toggleChildCategory(parent, child) },
                            onBackToParents = { openedParentId = -1L }
                        )
                    }
                } else {
                    AccountsFilterTab(
                        accounts = accounts,
                        selectedAccountIds = tempAccountIds,
                        searchQuery = accountSearch,
                        onToggleAccount = { id ->
                            tempAccountIds = if (tempAccountIds.contains(id)) {
                                tempAccountIds - id
                            } else {
                                tempAccountIds + id
                            }
                        },
                        onSelectAll = { ids -> tempAccountIds = tempAccountIds + ids },
                        onClear = { ids -> tempAccountIds = tempAccountIds - ids.toSet() }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Selected chips row
            SelectedFilterChipsRow(
                categoryNames = activeCategoryNames,
                accountIds = tempAccountIds,
                accounts = accounts,
                onRemoveCategory = { key -> tempCategoryNames = activeCategoryNames - key },
                onRemoveAccount = { id -> tempAccountIds = tempAccountIds - id }
            )

            // Footer
            Surface(
                tonalElevation = 2.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (matchingCount == 0) {
                            "No matches"
                        } else {
                            "Show $matchingCount transaction${if (matchingCount == 1) "" else "s"}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (matchingCount == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = {
                            val finalCategories = activeCategoryNames
                            val finalTypes = if (isStats) {
                                if (tempTransactionTypes.isEmpty() || tempTransactionTypes == setOf("EXPENSE")) {
                                    emptySet()
                                } else {
                                    tempTransactionTypes
                                }
                            } else {
                                tempTransactionTypes
                            }
                            if (isStats) {
                                viewModel.setStatsFilterDateRange(tempDateRange)
                                viewModel.setStatsFilterAccounts(tempAccountIds)
                                viewModel.setStatsFilterCategories(finalCategories)
                                viewModel.setStatsFilterTransactionTypes(finalTypes)
                            } else {
                                viewModel.setFilterDateRange(tempDateRange)
                                viewModel.setFilterAccounts(tempAccountIds)
                                viewModel.setFilterCategories(finalCategories)
                                viewModel.setFilterTransactionTypes(finalTypes)
                            }
                            onDismiss()
                        },
                        enabled = matchingCount > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        val label = when {
                            matchingCount == 0 -> "No matches"
                            filterCount == 0 -> "Apply"
                            filterCount == 1 -> "Apply 1 filter"
                            else -> "Apply $filterCount filters"
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showDateRangePicker) {
        val dateRangePickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = tempDateRange?.first,
            initialSelectedEndDateMillis = tempDateRange?.second
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val start = dateRangePickerState.selectedStartDateMillis
                    val end = dateRangePickerState.selectedEndDateMillis
                    if (start != null) {
                        tempDateRange = start to (end ?: start)
                    }
                    showDateRangePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) { Text("Cancel") }
            }
        ) {
            DateRangePicker(
                state = dateRangePickerState,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryGrid(
    nodes: List<CategoryNode>,
    selectedNames: Set<String>,
    openedParentId: Long?,
    onOpenParent: (Long) -> Unit,
    onToggleParent: (Category) -> Unit,
    onToggleChild: (Category, Category) -> Unit,
    onBackToParents: () -> Unit
) {
    val openedNode = nodes.firstOrNull { it.parent.id == openedParentId }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (openedNode != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(onClick = onBackToParents) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("All categories")
                }
                Text(
                    text = openedNode.parent.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val tileWidth = (maxWidth - 24.dp) / 4
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val parentKey = openedNode.parent.name
                    CategoryGridTile(
                        parent = openedNode.parent,
                        title = "All",
                        count = openedNode.children.size,
                        isSelected = selectedNames.contains(parentKey),
                        onClick = { onToggleParent(openedNode.parent) },
                        modifier = Modifier.width(tileWidth)
                    )
                    openedNode.children.forEach { child ->
                        val key = "${openedNode.parent.name}/${child.name}"
                        CategoryGridTile(
                            parent = child,
                            title = child.name,
                            isSelected = selectedNames.contains(key),
                            onClick = { onToggleChild(openedNode.parent, child) },
                            modifier = Modifier.width(tileWidth)
                        )
                    }
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val tileWidth = (maxWidth - 24.dp) / 4
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    nodes.forEach { node ->
                        val parentKey = node.parent.name
                        val isSelected = selectedNames.contains(parentKey) ||
                                node.children.any { selectedNames.contains("$parentKey/${it.name}") }
                        CategoryGridTile(
                            parent = node.parent,
                            title = node.parent.name,
                            count = node.children.size,
                            isSelected = isSelected,
                            onClick = {
                                if (node.children.isNotEmpty()) onOpenParent(node.parent.id)
                                else onToggleParent(node.parent)
                            },
                            modifier = Modifier.width(tileWidth)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategorySearchResults(
    nodes: List<CategoryNode>,
    query: String,
    selectedNames: Set<String>,
    onToggleParent: (Category) -> Unit,
    onToggleChild: (Category, Category) -> Unit
) {
    val q = query.trim()
    val items = remember(nodes, q) {
        buildList<CategorySearchItem> {
            nodes.forEach { node ->
                if (node.parent.name.contains(q, ignoreCase = true)) {
                    add(CategorySearchItem.Parent(node))
                }
                node.children.forEach { child ->
                    if (child.name.contains(q, ignoreCase = true)) {
                        add(CategorySearchItem.Child(node.parent, child))
                    }
                }
            }
        }
    }

    if (items.isEmpty()) {
        Text(
            text = "No matching categories",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 16.dp)
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val tileWidth = (maxWidth - 24.dp) / 4
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEach { item ->
                when (item) {
                    is CategorySearchItem.Parent -> {
                        val node = item.node
                        val parentKey = node.parent.name
                        val isSelected = selectedNames.contains(parentKey) ||
                                node.children.any { selectedNames.contains("$parentKey/${it.name}") }
                        CategoryGridTile(
                            parent = node.parent,
                            title = node.parent.name,
                            count = node.children.size,
                            isSelected = isSelected,
                            onClick = { onToggleParent(node.parent) },
                            modifier = Modifier.width(tileWidth)
                        )
                    }
                    is CategorySearchItem.Child -> {
                        val key = "${item.parent.name}/${item.child.name}"
                        CategoryGridTile(
                            parent = item.child,
                            title = item.child.name,
                            subtitle = item.parent.name,
                            isSelected = selectedNames.contains(key),
                            onClick = { onToggleChild(item.parent, item.child) },
                            modifier = Modifier.width(tileWidth)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryGridTile(
    parent: Category,
    title: String,
    subtitle: String? = null,
    count: Int = 0,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val catColor = Color(parent.color)
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 88.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) catColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 0.5.dp,
            color = if (isSelected) catColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 6.dp, vertical = 8.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CategoryFilterIconBadge(category = parent, size = 28.dp)
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            if (count > 0) {
                Text(
                    text = "$count sub",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountsFilterTab(
    accounts: List<Account>,
    selectedAccountIds: Set<Long>,
    searchQuery: String,
    onToggleAccount: (Long) -> Unit,
    onSelectAll: (List<Long>) -> Unit,
    onClear: (List<Long>) -> Unit
) {
    val groups = remember(accounts, searchQuery) { buildAccountGroups(accounts, searchQuery) }

    if (groups.isEmpty()) {
        Text(
            text = "No matching accounts",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 16.dp)
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        groups.forEach { group ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row {
                        TextButton(onClick = { onSelectAll(group.accounts.map { it.id }) }) {
                            Text("Select all")
                        }
                        TextButton(onClick = { onClear(group.accounts.map { it.id }) }) {
                            Text("Clear")
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    group.accounts.forEach { acc ->
                        val selected = selectedAccountIds.contains(acc.id)
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleAccount(acc.id) },
                            label = {
                                Text(
                                    text = acc.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = when {
                                        selected -> Icons.Default.Check
                                        acc.isClosed -> Icons.Default.Lock
                                        else -> AccountUtils.getAccountIcon(acc.iconName)
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedFilterChipsRow(
    categoryNames: Set<String>,
    accountIds: Set<Long>,
    accounts: List<Account>,
    onRemoveCategory: (String) -> Unit,
    onRemoveAccount: (Long) -> Unit
) {
    if (categoryNames.isEmpty() && accountIds.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        categoryNames.forEach { key ->
            InputChip(
                selected = true,
                onClick = { onRemoveCategory(key) },
                label = {
                    Text(
                        text = key.replace("/", " / "),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingIcon = {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                }
            )
        }
        accountIds.forEach { id ->
            val name = accounts.find { it.id == id }?.name ?: "Account"
            InputChip(
                selected = true,
                onClick = { onRemoveAccount(id) },
                label = {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingIcon = {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                }
            )
        }
    }
}

@Composable
private fun CategoryFilterIconBadge(
    category: Category,
    size: Dp
) {
    val catColor = Color(category.color)
    val isEmoji = category.iconName.isNotEmpty() && !CategoryUtils.iconList.contains(category.iconName)
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(catColor.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        if (isEmoji) {
            Text(
                text = category.iconName,
                fontSize = (size.value * 0.52f).sp
            )
        } else {
            Icon(
                imageVector = CategoryUtils.getCategoryIcon(category.iconName),
                contentDescription = null,
                tint = catColor,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

@Composable
fun CollapsibleSection(
    title: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    badgeCount: Int = 0,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(vertical = Dimens.SpacingMedium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (badgeCount > 0) {
                    Spacer(modifier = Modifier.width(Dimens.SpacingSmall))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = badgeCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Icon(
                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (isExpanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            content()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}

@Composable
fun FilterSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(Icons.Default.Search, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(8.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                        innerTextField()
                    }
                }
            )
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}