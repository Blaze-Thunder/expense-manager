package com.saik.expensemanager.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saik.expensemanager.data.model.Account
import com.saik.expensemanager.data.model.Transaction
import com.saik.expensemanager.ui.components.*
import com.saik.expensemanager.ui.theme.AppColors
import com.saik.expensemanager.ui.theme.LocalAppColors
import com.saik.expensemanager.ui.viewmodel.AccountSummary
import com.saik.expensemanager.ui.viewmodel.CreditCardDetailedInsights
import com.saik.expensemanager.ui.viewmodel.MainViewModel
import com.saik.expensemanager.ui.viewmodel.NetWorthSummary
import com.saik.expensemanager.ui.viewmodel.ViewMode
import com.saik.expensemanager.util.CurrencyUtils
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.core.animateDpAsState

private data class AccountGroup(
    val type: String,
    val title: String,
    val accounts: List<Account>
)

private fun groupKeyFor(account: Account): String =
    if (account.isCreditCard || account.type == "CREDIT_CARD") "CREDIT_CARD" else account.type

private fun buildAccountGroups(accounts: List<Account>): List<AccountGroup> {
    val fixed = listOf(
        "CREDIT_CARD" to "Credit cards",
        "BANK" to "Bank accounts",
        "WALLET" to "Digital wallets",
        "CASH" to "Cash",
        "GIFT_CARD" to "Gift cards"
    )
    val grouped = accounts.groupBy { groupKeyFor(it) }
    val result = fixed.map { (code, title) ->
        AccountGroup(
            type = code,
            title = title,
            accounts = grouped[code].orEmpty().sortedWith(
                compareBy<Account> { it.displayOrder }.thenBy { it.id }
            )
        )
    }.toMutableList()

    val fixedKeys = fixed.map { it.first }.toSet()
    grouped.keys.filter { it !in fixedKeys }.sorted().forEach { key ->
        result.add(
            AccountGroup(
                type = key,
                title = AccountUtils.formatAccountType(key),
                accounts = grouped[key].orEmpty().sortedWith(
                    compareBy<Account> { it.displayOrder }.thenBy { it.id }
                )
            )
        )
    }
    return result
}

private fun buildVisibleKeys(
    groups: List<AccountGroup>,
    expandedSections: Set<String>,
    showAllSections: Set<String>
): List<String> {
    val keys = mutableListOf<String>()
    keys += "screen_header"
    keys += "net_worth"

    groups.forEach { group ->
        keys += "group_header_${group.type}"
        if (expandedSections.contains(group.type)) {
            val all = group.accounts
            val visible = if (showAllSections.contains(group.type)) all else all.take(3)
            if (visible.isEmpty()) {
                keys += "empty_${group.type}"
            } else {
                visible.forEach { keys += "account_${it.id}" }
                if (!showAllSections.contains(group.type) && all.size > 3) {
                    keys += "show_more_${group.type}"
                }
            }
        }
    }
    keys += "bottom_spacer"
    return keys
}

private fun ordinal(day: Int): String {
    val suffix = if (day in 11..13) {
        "th"
    } else {
        when (day % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
    }
    return "$day$suffix"
}

private fun accountTypeLabel(account: Account): String {
    return when {
        account.isCreditCard || account.type == "CREDIT_CARD" -> "Credit card"
        account.type == "WALLET" -> "Wallet"
        account.type == "CASH" -> "Cash wallet"
        account.type == "BANK" -> "Bank account"
        account.type == "GIFT_CARD" -> "Gift card"
        else -> AccountUtils.formatAccountType(account.type)
    }
}

@Composable
fun AccountsScreen(
    viewModel: MainViewModel,
    initialAccountIdToDetail: Long? = null,
    revealAccountId: Long? = null,
    onRevealHandled: () -> Unit = {},
    onBackToAccountsList: ((Long?) -> Unit)? = null,
    onNavigateToGiftCards: ((Long?) -> Unit)? = null,
    onAddTransaction: (Transaction?) -> Unit = {},
    onEditTransaction: (Transaction) -> Unit = {},
    onAccountSelected: (Account) -> Unit = {},
) {
    var selectedAccountDetailId by rememberSaveable { mutableStateOf<Long?>(initialAccountIdToDetail) }
    var selectedPaymentHistoryAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    val accounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val accountBalances by viewModel.accountBalances.collectAsStateWithLifecycle()

    val selectedAccountDetail = remember(selectedAccountDetailId, accounts) {
        selectedAccountDetailId?.let { id -> accounts.find { it.id == id } }
    }
    val selectedPaymentHistoryAccount = remember(selectedPaymentHistoryAccountId, accounts) {
        selectedPaymentHistoryAccountId?.let { id -> accounts.find { it.id == id } }
    }

    androidx.activity.compose.BackHandler(
        enabled = (selectedAccountDetail != null) || (selectedPaymentHistoryAccount != null)
    ) {
        val returningId = selectedPaymentHistoryAccountId ?: selectedAccountDetailId
        selectedPaymentHistoryAccountId = null
        selectedAccountDetailId = null
        onBackToAccountsList?.invoke(returningId)
    }

    LaunchedEffect(initialAccountIdToDetail) {
        if ((initialAccountIdToDetail != null) && (initialAccountIdToDetail != -1L)) {
            selectedAccountDetailId = initialAccountIdToDetail
        }
    }

    AnimatedContent(
        targetState = when {
            selectedPaymentHistoryAccount != null -> "payment_history"
            selectedAccountDetail != null -> "detail"
            else -> "list"
        },
        transitionSpec = {
            if (targetState == "list") {
                (slideInHorizontally { -it / 2 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it } + fadeOut())
            } else {
                (slideInHorizontally { it } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 2 } + fadeOut())
            }
        },
        label = "accounts_navigation_view",
    ) { state ->
        when (state) {
            "list" -> {
                AccountsListView(
                    viewModel = viewModel,
                    revealAccountId = revealAccountId,
                    onRevealHandled = onRevealHandled,
                    onSelectAccount = {
                        selectedAccountDetailId = it.id
                        onAccountSelected(it)
                    },
                    onSelectPaymentHistory = {
                        selectedPaymentHistoryAccountId = it.id
                    },
                    onAddTransaction = onAddTransaction,
                    onNavigateToGiftCards = onNavigateToGiftCards ?: {}
                )
            }
            "detail" -> {
                selectedAccountDetail?.let { targetAccount ->
                    AccountDetailView(
                        account = targetAccount,
                        viewModel = viewModel,
                        accountBalance = accountBalances[targetAccount.id] ?: 0.0,
                        onBack = {
                            val returningId = selectedAccountDetailId
                            selectedAccountDetailId = null
                            onBackToAccountsList?.invoke(returningId)
                        },
                        onEditTransaction = onEditTransaction
                    )
                }
            }
            "payment_history" -> {
                selectedPaymentHistoryAccount?.let { targetAccount ->
                    PaymentHistoryScreen(
                        account = targetAccount,
                        viewModel = viewModel,
                        onBack = {
                            val returningId = selectedPaymentHistoryAccountId
                            selectedPaymentHistoryAccountId = null
                            onBackToAccountsList?.invoke(returningId)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AccountsListView(
    viewModel: MainViewModel,
    revealAccountId: Long? = null,
    onRevealHandled: () -> Unit = {},
    onSelectAccount: (Account) -> Unit,
    onSelectPaymentHistory: (Account) -> Unit = {},
    onNavigateToGiftCards: (Long?) -> Unit = {},
    onAddTransaction: (Transaction?) -> Unit = {}
) {
    val accounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val activeBook by viewModel.activeBudgetBook.collectAsStateWithLifecycle()
    val netWorth by viewModel.netWorthSummary.collectAsStateWithLifecycle()
    val groupTotals by viewModel.accountGroupTotals.collectAsStateWithLifecycle()
    val expandedSections by viewModel.expandedAccountSections.collectAsStateWithLifecycle()
    val showAllSections by viewModel.showAllInAccountSections.collectAsStateWithLifecycle()
    val expandedAccountId by viewModel.expandedAccountId.collectAsStateWithLifecycle()
    val accountBalances by viewModel.accountBalances.collectAsStateWithLifecycle()
    val ccTotal by viewModel.creditCardTotalSummary.collectAsStateWithLifecycle()

    val appColors = LocalAppColors.current
    val currencySim = activeBook?.currencyCode ?: appSettings.currencyCode
    val listState = rememberLazyListState()

    val openAccounts = remember(accounts) {
        accounts.filter { !it.isClosed && it.isActive }
    }
    val groups = remember(openAccounts) { buildAccountGroups(openAccounts) }

    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showReorderDialog by rememberSaveable { mutableStateOf(false) }
    var showCustomizeDialog by rememberSaveable { mutableStateOf(false) }
    var highlightAccountId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(highlightAccountId) {
        val id = highlightAccountId ?: return@LaunchedEffect
        delay(2000)
        if (highlightAccountId == id) highlightAccountId = null
    }

    LaunchedEffect(revealAccountId) {
        val id = revealAccountId ?: return@LaunchedEffect
        val accs = viewModel.allAccounts.value
        val target = accs.find { it.id == id && !it.isClosed && it.isActive }
        if (target == null) {
            onRevealHandled()
            return@LaunchedEffect
        }

        val groupKey = groupKeyFor(target)
        viewModel.setAccountSectionExpanded(groupKey, true)
        viewModel.showAllInAccountSection(groupKey)
        viewModel.setExpandedAccountId(target.id)

        val postExpanded = expandedSections + groupKey
        val postShowAll = showAllSections + groupKey
        val postGroups = buildAccountGroups(
            accs.filter { !it.isClosed && it.isActive }
        )
        val keys = buildVisibleKeys(postGroups, postExpanded, postShowAll)
        val targetIndex = keys.indexOf("account_${target.id}")

        withFrameNanos { }
        withFrameNanos { }

        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }

        highlightAccountId = target.id
        onRevealHandled()
    }

    val typeOrder = remember(appSettings.accountTypeOrder, accounts) {
        val saved = appSettings.accountTypeOrder.split(",").filter { it.isNotBlank() }
        val predefined = listOf("CASH", "WALLET", "BANK", "CREDIT_CARD", "GIFT_CARD")
        (predefined + saved + accounts.map { it.type }).distinct()
    }

    val typeTitles = mapOf(
        "CASH" to "Cash",
        "WALLET" to "Digital Wallets",
        "BANK" to "Bank Accounts",
        "CREDIT_CARD" to "Credit Cards",
        "GIFT_CARD" to "Gift Cards"
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = Dimens.SpacingLarge, vertical = Dimens.SpacingSmall),
            verticalArrangement = Arrangement.Top
        ) {
            item(key = "screen_header") {
                AccountsHeader(
                    onAddClick = { showAddDialog = true },
                    onReorderClick = { showReorderDialog = true },
                    onCustomizeClick = { showCustomizeDialog = true }
                )
            }

            item(key = "net_worth") {
                NetWorthCard(
                    summary = netWorth,
                    currencySim = currencySim,
                    modifier = Modifier.padding(bottom = Dimens.SpacingMedium)
                )
            }

            groups.forEach { group ->
                val isExpanded = expandedSections.contains(group.type)
                val showAll = showAllSections.contains(group.type)
                val allAccounts = group.accounts
                val visibleAccounts = if (!isExpanded) {
                    emptyList()
                } else if (showAll) {
                    allAccounts
                } else {
                    allAccounts.take(3)
                }
                val showMore = isExpanded && !showAll && allAccounts.size > 3
                val isEmpty = isExpanded && visibleAccounts.isEmpty()

                val headerShape = RoundedCornerShape(
                    topStart = Dimens.CardRadius,
                    topEnd = Dimens.CardRadius,
                    bottomStart = if (isExpanded) 0.dp else Dimens.CardRadius,
                    bottomEnd = if (isExpanded) 0.dp else Dimens.CardRadius
                )

                val isCreditGroup = group.type == "CREDIT_CARD"
                val headerTotalText = if (isCreditGroup) {
                    "${CurrencyUtils.formatAmount(ccTotal.first, currencySim)} due"
                } else {
                    CurrencyUtils.formatAmount(groupTotals[group.type] ?: 0.0, currencySim)
                }

                val payableNowText = if (isCreditGroup) {
                    "Payable now ${CurrencyUtils.formatAmount(ccTotal.second, currencySim)}"
                } else {
                    null
                }

                item(key = "group_header_${group.type}") {
                    val headerTotalColor = if (isCreditGroup && ccTotal.first > 0) {
                        appColors.dues
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }

                    GroupHeader(
                        title = group.title,
                        isExpanded = isExpanded,
                        onToggle = { viewModel.toggleAccountSectionExpansion(group.type) },
                        shape = headerShape,
                        bottomPadding = if (isExpanded) 0.dp else Dimens.SpacingMedium,
                        totalText = headerTotalText,
                        totalColor = headerTotalColor,
                        payableNowText = payableNowText
                    )
                }

                if (isExpanded) {
                    if (isEmpty) {
                        item(key = "empty_${group.type}") {
                            GroupEmptyRow(
                                message = if (group.type == "GIFT_CARD") {
                                    "No gift cards added"
                                } else {
                                    "No accounts in this group"
                                },
                                actionLabel = if (group.type == "GIFT_CARD") "View all cards" else null,
                                onAction = if (group.type == "GIFT_CARD") {
                                    { onNavigateToGiftCards(null) }
                                } else null
                            )
                        }
                    } else {
                        visibleAccounts.forEachIndexed { index, account ->
                            val isLastRow = index == visibleAccounts.lastIndex && !showMore
                            item(key = "account_${account.id}") {
                                AccountRow(
                                    account = account,
                                    balance = accountBalances[account.id] ?: account.currentBalance,
                                    currencySim = currencySim,
                                    viewModel = viewModel,
                                    isExpanded = expandedAccountId == account.id,
                                    isHighlighted = highlightAccountId == account.id,
                                    isLastInGroup = isLastRow,
                                    bottomPadding = if (isLastRow) Dimens.SpacingMedium else 0.dp,
                                    onToggle = { viewModel.toggleAccountExpansion(account.id) },
                                    onLedger = { onSelectAccount(account) },
                                    onHistory = { onSelectPaymentHistory(account) },
                                    onViewGiftCards = { onNavigateToGiftCards(account.id) },
                                    onPay = { amount ->
                                        val prefilledTx = Transaction(
                                            amount = amount,
                                            type = "TRANSFER",
                                            linkedAccountId = -1L,
                                            toAccountId = account.id,
                                            description = "Credit Card Payment",
                                            dateTime = System.currentTimeMillis(),
                                            linkedBudgetBookId = activeBook?.id ?: -1L,
                                            category = "",
                                            isCreditCardPayment = true
                                        )
                                        onAddTransaction(prefilledTx)
                                    },
                                    onAdjustConfirm = { target ->
                                        viewModel.correctAccountBalance(account, target)
                                    },
                                    onUpdateAccount = { viewModel.updateAccount(it) },
                                    onDeleteAccount = { viewModel.deleteAccount(it) },
                                    onToggleClosed = { viewModel.toggleAccountClosed(account) }
                                )
                            }
                        }

                        if (showMore) {
                            item(key = "show_more_${group.type}") {
                                ShowMoreRow(
                                    remaining = allAccounts.size - 3,
                                    onClick = { viewModel.showAllInAccountSection(group.type) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                BottomFloatingNavSpacer(extraHeight = 24.dp)
            }
        }
    }

    if (showAddDialog) {
        AddCustomAccountDialog(
            existingTypes = typeOrder,
            onAddAccount = { name, t, isCc, cStart, cEnd, icon, initialBal ->
                viewModel.addAccount(name, t, -1L, isCc, cStart, cEnd, icon, initialBal)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    if (showReorderDialog) {
        Dialog(
            onDismissRequest = { showReorderDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.SpacingLarge, vertical = Dimens.SpacingSmall),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Reorder accounts",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { showReorderDialog = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }
                    ReorderView(
                        accounts = accounts,
                        typeOrder = typeOrder,
                        typeTitles = typeTitles,
                        onAccountOrderChange = { viewModel.updateAccountOrder(it) },
                        onTypeOrderChange = { viewModel.updateAccountTypeOrder(it) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showCustomizeDialog) {
        val enabledCategories = remember(appSettings.homeAccountCategories) {
            if (appSettings.homeAccountCategories.isBlank()) emptySet()
            else appSettings.homeAccountCategories.split(",").toSet()
        }
        val predefinedTypes = listOf(
            "CASH" to "Cash",
            "WALLET" to "Digital Wallets",
            "BANK" to "Bank Accounts",
            "CREDIT_CARD" to "Credit Cards",
            "GIFT_CARD" to "Gift Cards"
        )
        val predefinedCodes = predefinedTypes.map { it.first }.toSet()
        val customTypes = remember(accounts) {
            accounts.map { it.type }.distinct()
                .filter { it !in predefinedCodes }
                .sorted()
                .map { it to AccountUtils.formatAccountType(it) }
        }
        CustomizeHomeAccountsDialog(
            enabledCategories = enabledCategories,
            allCategories = predefinedTypes + customTypes,
            onDismiss = { showCustomizeDialog = false },
            onSave = { selected ->
                viewModel.updateHomeAccountCategories(selected)
                showCustomizeDialog = false
            }
        )
    }
}

@Composable
private fun AccountsHeader(
    onAddClick: () -> Unit,
    onReorderClick: () -> Unit,
    onCustomizeClick: () -> Unit
) {
    val appColors = LocalAppColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = Dimens.SpacingMedium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Accounts",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Accounts options",
                    tint = appColors.secondaryText,
                    modifier = Modifier.size(22.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Reorder accounts") },
                    onClick = {
                        menuExpanded = false
                        onReorderClick()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Customize Home accounts") },
                    onClick = {
                        menuExpanded = false
                        onCustomizeClick()
                    }
                )
            }
        }

        Spacer(modifier = Modifier.width(4.dp))

        Button(
            onClick = onAddClick,
            modifier = Modifier.height(48.dp),
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                text = "+ Add",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GroupHeader(
    title: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    shape: RoundedCornerShape,
    bottomPadding: Dp,
    totalText: String,
    totalColor: Color,
    payableNowText: String? = null
) {
    val appColors = LocalAppColors.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = tween(220),
        label = "group_chevron"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier.clickable { onToggle() }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = Dimens.SpacingLarge, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = chevronRotation }
                )
                Spacer(modifier = Modifier.width(Dimens.SpacingSmall))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(Dimens.SpacingSmall))
                Text(
                    text = totalText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = totalColor,
                    maxLines = 1
                )
            }

            AnimatedVisibility(
                visible = isExpanded && payableNowText != null,
                enter = expandVertically(animationSpec = tween(200)) + fadeIn(tween(160)),
                exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(tween(120))
            ) {
                if (payableNowText != null) {
                    Text(
                        text = payableNowText,
                        style = MaterialTheme.typography.bodySmall,
                        color = appColors.secondaryText,
                        modifier = Modifier.padding(
                            start = Dimens.SpacingLarge,
                            end = Dimens.SpacingLarge,
                            bottom = Dimens.SpacingMedium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupEmptyRow(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val appColors = LocalAppColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = Dimens.SpacingMedium),
        shape = RoundedCornerShape(
            topStart = 0.dp,
            topEnd = 0.dp,
            bottomStart = Dimens.CardRadius,
            bottomEnd = Dimens.CardRadius
        ),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = Dimens.SpacingLarge, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = appColors.secondaryText,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (actionLabel != null && onAction != null) {
                TextButton(
                    onClick = onAction,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ShowMoreRow(
    remaining: Int,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = Dimens.SpacingMedium),
        shape = RoundedCornerShape(
            topStart = 0.dp,
            topEnd = 0.dp,
            bottomStart = Dimens.CardRadius,
            bottomEnd = Dimens.CardRadius
        ),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (remaining == 1) "Show 1 more card" else "Show $remaining more cards",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AccountRow(
    account: Account,
    balance: Double,
    currencySim: String,
    viewModel: MainViewModel,
    isExpanded: Boolean,
    isHighlighted: Boolean,
    isLastInGroup: Boolean,
    bottomPadding: Dp,
    onToggle: () -> Unit,
    onLedger: () -> Unit,
    onHistory: () -> Unit,
    onViewGiftCards: () -> Unit,
    onPay: (Double) -> Unit,
    onAdjustConfirm: (Double) -> Unit,
    onUpdateAccount: (Account) -> Unit,
    onDeleteAccount: (Account) -> Unit,
    onToggleClosed: () -> Unit
) {
    val appColors = LocalAppColors.current
    val isCreditCard = account.isCreditCard || account.type == "CREDIT_CARD"
    val isGiftCard = account.type == "GIFT_CARD"

    val insightsFlow = remember(account, isCreditCard) {
        if (isCreditCard) viewModel.computeCreditCardInsights(account) else null
    }
    val insightsState = if (insightsFlow != null) {
        insightsFlow.collectAsStateWithLifecycle(null)
    } else {
        remember { mutableStateOf<CreditCardDetailedInsights?>(null) }
    }
    val insights = insightsState.value

    val outstanding = insights?.outstandingBalance ?: (-balance)
    val balanceText = if (isCreditCard) {
        CurrencyUtils.formatAmount(outstanding, currencySim)
    } else {
        CurrencyUtils.formatAmount(balance, currencySim)
    }

    var showMenu by remember { mutableStateOf(false) }
    var showAdjust by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(220),
        label = "row_chevron"
    )

    val highlightProgress by animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0f,
        animationSpec = tween(400),
        label = "highlight_progress"
    )

    val insetH by animateDpAsState(
        targetValue = if (isHighlighted) 8.dp else 0.dp,
        animationSpec = tween(400),
        label = "highlight_inset_h"
    )
    val insetV by animateDpAsState(
        targetValue = if (isHighlighted) 6.dp else 0.dp,
        animationSpec = tween(400),
        label = "highlight_inset_v"
    )

    val normalBottomCorner = if (isLastInGroup) Dimens.CardRadius else 0.dp
    val cornerTop by animateDpAsState(
        targetValue = if (isHighlighted) 16.dp else 0.dp,
        animationSpec = tween(400),
        label = "highlight_corner_top"
    )
    val cornerBottom by animateDpAsState(
        targetValue = if (isHighlighted) 16.dp else normalBottomCorner,
        animationSpec = tween(400),
        label = "highlight_corner_bottom"
    )

    val containerShape = RoundedCornerShape(
        topStart = cornerTop,
        topEnd = cornerTop,
        bottomStart = cornerBottom,
        bottomEnd = cornerBottom
    )

    val backgroundColor by animateColorAsState(
        targetValue = when {
            isHighlighted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
            isExpanded -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(400),
        label = "row_bg"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        },
        animationSpec = tween(400),
        label = "row_border"
    )

    val iconTint = when {
        isCreditCard -> Color(0xFF7CC4FF)
        account.type == "WALLET" -> Color(0xFFFF8A80)
        account.type == "BANK" -> appColors.positive
        account.type == "CASH" -> appColors.positive
        account.type == "GIFT_CARD" -> appColors.dues
        else -> MaterialTheme.colorScheme.primary
    }
    val iconVector = if (isGiftCard) {
        Icons.Default.CardGiftcard
    } else {
        AccountUtils.getAccountIcon(account.iconName)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding)
            .padding(horizontal = insetH, vertical = insetV),
        shape = containerShape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clickable { onToggle() }
                    .padding(horizontal = Dimens.SpacingLarge, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconTint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(Dimens.SpacingMedium))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isCreditCard && isExpanded) {
                            val start = account.billingCycleStartDay.coerceIn(1, 31)
                            val end = account.billingCycleEndDay.coerceIn(1, 31)
                            "Cycle ${ordinal(start)} – ${ordinal(end)}"
                        } else {
                            accountTypeLabel(account)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = appColors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(Dimens.SpacingSmall))

                if (isCreditCard && isExpanded) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = balanceText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                outstanding > 0 -> appColors.dues
                                outstanding < 0 -> appColors.positive
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1
                        )
                        Text(
                            text = if (outstanding < 0) "Credit balance" else "Outstanding",
                            style = MaterialTheme.typography.labelSmall,
                            color = appColors.secondaryText,
                            maxLines = 1
                        )
                    }
                } else {
                    Text(
                        text = balanceText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = chevronRotation }
                )

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Account options",
                            tint = appColors.secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit account") },
                            onClick = {
                                showMenu = false
                                showEdit = true
                            }
                        )
                        if (!isGiftCard) {
                            DropdownMenuItem(
                                text = { Text("Adjust balance") },
                                onClick = {
                                    showMenu = false
                                    showAdjust = true
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (account.isClosed) "Reopen account" else "Close account") },
                            onClick = {
                                showMenu = false
                                onToggleClosed()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete account") },
                            onClick = {
                                showMenu = false
                                showDeleteConfirm = true
                            }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(animationSpec = tween(220)) + fadeIn(tween(160)),
                exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(tween(120))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.SpacingLarge)
                        .padding(bottom = Dimens.SpacingLarge)
                ) {
                    // Divider directly above expanded content: removed while highlighted,
                    // fades back in with the highlight fade-out.
                    AnimatedVisibility(
                        visible = !isHighlighted,
                        enter = fadeIn(tween(400)) + expandVertically(tween(400)),
                        exit = fadeOut(tween(400)) + shrinkVertically(tween(400))
                    ) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                        )
                    }

                    Spacer(modifier = Modifier.height(Dimens.SpacingMedium))

                    when {
                        isCreditCard -> {
                            CreditCardExpandedContent(
                                account = account,
                                data = insights,
                                currencySim = currencySim,
                                appColors = appColors,
                                onPay = onPay,
                                onLedger = onLedger,
                                onHistory = onHistory,
                                onAdjustClick = { showAdjust = true }
                            )
                        }
                        isGiftCard -> {
                            PillButton(
                                label = "View all cards",
                                filled = true,
                                onClick = onViewGiftCards,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        else -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium)
                            ) {
                                PillButton(
                                    label = "Detailed ledger",
                                    filled = true,
                                    onClick = onLedger,
                                    modifier = Modifier.weight(1f)
                                )
                                PillButton(
                                    label = "Adjust balance",
                                    filled = false,
                                    onClick = { showAdjust = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdjust) {
        AdjustBalanceDialog(
            account = account,
            currentCalculatedBalance = balance,
            currencySim = currencySim,
            onDismiss = { showAdjust = false },
            onConfirm = { target ->
                onAdjustConfirm(target)
            }
        )
    }

    if (showEdit) {
        EditAccountDialog(
            account = account,
            viewModel = viewModel,
            onUpdateAccount = { onUpdateAccount(it) },
            onDeleteAccount = { onDeleteAccount(it) },
            onCorrectBalance = { target -> onAdjustConfirm(target) },
            onDismiss = { showEdit = false }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete account") },
            text = { Text("Delete ${account.name}? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount(account)
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
@Composable
private fun CreditCardExpandedContent(
    account: Account,
    data: CreditCardDetailedInsights?,
    currencySim: String,
    appColors: AppColors,
    onPay: (Double) -> Unit,
    onLedger: () -> Unit,
    onHistory: () -> Unit,
    onAdjustClick: () -> Unit
) {
    if (data == null) return

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
    ) {
        MetricColumn(
            label = "Payable",
            value = CurrencyUtils.formatAmount(data.payableBalance, currencySim),
            valueColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        MetricColumn(
            label = "This cycle",
            value = CurrencyUtils.formatAmount(data.currentCycleSpend, currencySim),
            valueColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        MetricColumn(
            label = "Paid",
            value = CurrencyUtils.formatAmount(data.paidThisCycle, currencySim),
            valueColor = appColors.positive,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(Dimens.SpacingMedium))

    if (account.trackFeeWaiver && data.feeWaiverThreshold > 0) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Fee waiver",
                style = MaterialTheme.typography.bodySmall,
                color = appColors.secondaryText
            )
            if (data.isFeeThresholdReached) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = appColors.positive,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Reached",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = appColors.positive
                    )
                }
            } else {
                val percent = ((data.feeWaiverProgress / data.feeWaiverThreshold) * 100)
                    .toInt()
                    .coerceIn(0, 100)
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelSmall,
                    color = appColors.secondaryText,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val targetFraction = (data.feeWaiverProgress / data.feeWaiverThreshold)
            .coerceIn(0.0, 1.0)
            .toFloat()
        val animatedFraction by animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = tween(450),
            label = "fee_waiver_progress"
        )

        LinearProgressIndicator(
            progress = { animatedFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = if (data.isFeeThresholdReached) {
                appColors.positive
            } else {
                MaterialTheme.colorScheme.primary
            },
            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "${CurrencyUtils.formatAmountSmart(data.feeWaiverProgress, currencySim)} of " +
                    "${CurrencyUtils.formatAmountSmart(data.feeWaiverThreshold, currencySim)} · " +
                    "Credits ${CurrencyUtils.formatAmount(data.creditsAppliedThisCycle, currencySim)}",
            style = MaterialTheme.typography.bodySmall,
            color = appColors.secondaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    } else {
        Text(
            text = "Credits applied ${CurrencyUtils.formatAmount(data.creditsAppliedThisCycle, currencySim)}",
            style = MaterialTheme.typography.bodySmall,
            color = appColors.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    Spacer(modifier = Modifier.height(Dimens.SpacingMedium))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
    ) {
        PillButton(
            label = "Pay",
            filled = true,
            onClick = {
                val payAmount = if (data.payableBalance > 0) {
                    data.payableBalance
                } else {
                    data.outstandingBalance
                }
                onPay(payAmount)
            },
            modifier = Modifier.weight(1f)
        )
        PillButton(
            label = "Ledger",
            filled = false,
            onClick = onLedger,
            modifier = Modifier.weight(1f)
        )
        PillButton(
            label = "History",
            filled = false,
            onClick = onHistory,
            modifier = Modifier.weight(1f)
        )
        PillButton(
            label = "Adjust",
            filled = false,
            onClick = onAdjustClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MetricColumn(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = appColors.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PillButton(
    label: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(50),
        contentPadding = PaddingValues(horizontal = 4.dp),
        colors = if (filled) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NetWorthCard(
    summary: NetWorthSummary,
    currencySim: String,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    val assets = summary.totalAssets.coerceAtLeast(0.0)
    val dues = summary.totalCreditDues.coerceAtLeast(0.0)
    val total = assets + dues

    val targetFraction = if (total > 0) {
        (assets / total).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val fraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(500),
        label = "net_worth_bar"
    )

    val netWorthText = CurrencyUtils.formatAmount(summary.netWorth, currencySim)
    val netWorthStyle = when {
        netWorthText.length > 16 -> MaterialTheme.typography.headlineMedium
        else -> MaterialTheme.typography.headlineLarge
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Text(
                text = "Net worth",
                style = MaterialTheme.typography.bodyMedium,
                color = appColors.secondaryText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = netWorthText,
                style = netWorthStyle,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (total > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                ) {
                    if (assets > 0) {
                        Box(
                            modifier = Modifier
                                .weight(
                                    if (dues > 0) {
                                        fraction.coerceIn(0.001f, 0.999f)
                                    } else {
                                        1f
                                    }
                                )
                                .fillMaxHeight()
                                .background(appColors.positive)
                        )
                    }
                    if (dues > 0) {
                        Box(
                            modifier = Modifier
                                .weight(
                                    if (assets > 0) {
                                        (1f - fraction).coerceIn(0.001f, 0.999f)
                                    } else {
                                        1f
                                    }
                                )
                                .fillMaxHeight()
                                .background(appColors.dues)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(appColors.positive)
                        )
                        Text(
                            text = "Assets",
                            style = MaterialTheme.typography.labelMedium,
                            color = appColors.secondaryText,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = CurrencyUtils.formatAmount(summary.totalAssets, currencySim),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = appColors.positive,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(Dimens.SpacingMedium))

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(appColors.dues)
                        )
                        Text(
                            text = "Card dues",
                            style = MaterialTheme.typography.labelMedium,
                            color = appColors.secondaryText,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = CurrencyUtils.formatAmount(summary.totalCreditDues, currencySim),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = appColors.dues,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDetailView(
    account: Account,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    accountBalance: Double,
    onEditTransaction: (Transaction) -> Unit = {}
) {
    val accountsCal by viewModel.accountsCalendar.collectAsStateWithLifecycle()
    val accountsViewMode by viewModel.accountsViewMode.collectAsStateWithLifecycle()

    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val activeBook by viewModel.activeBudgetBook.collectAsStateWithLifecycle()
    val categories by viewModel.allCategories.collectAsStateWithLifecycle()
    val accounts by viewModel.allAccounts.collectAsStateWithLifecycle()

    val currencySim = activeBook?.currencyCode ?: appSettings.currencyCode
    val appColors = LocalAppColors.current

    var lastTime by remember { mutableLongStateOf(accountsCal.timeInMillis) }
    var slideDirection by remember { mutableIntStateOf(1) }

    LaunchedEffect(accountsCal.timeInMillis) {
        if (accountsCal.timeInMillis != lastTime) {
            slideDirection = if (accountsCal.timeInMillis > lastTime) 1 else -1
            lastTime = accountsCal.timeInMillis
        }
    }

    LaunchedEffect(account.id) {
        viewModel.setAccountsViewMode(ViewMode.DAILY, account)
    }

    val periodSummary by viewModel.computeAccountSummary(account.id, account)
        .collectAsStateWithLifecycle(AccountSummary(0.0, 0.0, 0.0, emptyList()))
    val groupedSummary by viewModel.computeAccountGroupedSummary(account.id, account)
        .collectAsStateWithLifecycle(emptyList())

    val displayTransactions = periodSummary.transactions

    val dailyBalances by viewModel.getDailyBalancesForAccount(account.id)
        .collectAsStateWithLifecycle(emptyMap())

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
            ) {
                val periodLabel = when (accountsViewMode) {
                    ViewMode.DAILY -> SimpleDateFormat("MMM yyyy", Locale.US).format(accountsCal.time)
                    ViewMode.MONTHLY, ViewMode.YEARLY -> SimpleDateFormat("yyyy", Locale.US).format(accountsCal.time)
                    else -> ""
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.SpacingLarge, vertical = Dimens.SpacingSmall),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }

                    Text(
                        account.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(
                            onClick = { viewModel.selectAccountsOffset(-1, account) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                null,
                                tint = MaterialTheme.colorScheme.primary
                            )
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
                            onClick = { viewModel.selectAccountsOffset(1, account) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                val modes = listOf("Daily", "Monthly", "Yearly")
                val selectedMode = when (accountsViewMode) {
                    ViewMode.DAILY -> "Daily"
                    ViewMode.MONTHLY -> "Monthly"
                    ViewMode.YEARLY -> "Yearly"
                    else -> "Monthly"
                }

                SegmentedPeriodSelector(
                    modes = modes,
                    selectedMode = selectedMode,
                    onModeSelected = { mode ->
                        val targetMode = when (mode) {
                            "Daily" -> ViewMode.DAILY
                            "Monthly" -> ViewMode.MONTHLY
                            "Yearly", "Annually" -> ViewMode.YEARLY
                            else -> ViewMode.MONTHLY
                        }
                        viewModel.setAccountsViewMode(targetMode, account)
                    }
                )

                Column(
                    modifier = Modifier.padding(
                        horizontal = Dimens.SpacingLarge,
                        vertical = Dimens.SpacingSmall
                    )
                ) {
                    val sdfHeader = SimpleDateFormat("dd.MM.yyyy", Locale.US)
                    val (startLabel, rangeLabel) = when (accountsViewMode) {
                        ViewMode.DAILY -> {
                            if (account.isCreditCard) {
                                val cycleStart = accountsCal
                                val cycleEnd = (cycleStart.clone() as Calendar).apply {
                                    add(Calendar.MONTH, 1)
                                    add(Calendar.DAY_OF_YEAR, -1)
                                }
                                "Statement" to
                                        "${sdfHeader.format(cycleStart.time)} ~ ${sdfHeader.format(cycleEnd.time)}"
                            } else {
                                val monthStart = (accountsCal.clone() as Calendar).apply {
                                    set(Calendar.DAY_OF_MONTH, 1)
                                }
                                val monthEnd = (monthStart.clone() as Calendar).apply {
                                    add(Calendar.MONTH, 1)
                                    add(Calendar.DAY_OF_YEAR, -1)
                                }
                                "Statement Period" to
                                        "${sdfHeader.format(monthStart.time)} ~ ${sdfHeader.format(monthEnd.time)}"
                            }
                        }
                        ViewMode.MONTHLY, ViewMode.YEARLY -> {
                            if (account.isCreditCard) {
                                val firstMonth = (accountsCal.clone() as Calendar).apply {
                                    set(Calendar.MONTH, 0)
                                    set(Calendar.DAY_OF_MONTH, 1)
                                }
                                val cycleStart = (firstMonth.clone() as Calendar).apply {
                                    set(Calendar.DAY_OF_MONTH, account.billingCycleStartDay)
                                }
                                val cycleEnd = (cycleStart.clone() as Calendar).apply {
                                    add(Calendar.YEAR, 1)
                                    add(Calendar.MILLISECOND, -1)
                                }
                                "Annual Period" to
                                        "${sdfHeader.format(cycleStart.time)} ~ ${sdfHeader.format(cycleEnd.time)}"
                            } else {
                                val yearStart = (accountsCal.clone() as Calendar).apply {
                                    set(Calendar.DAY_OF_YEAR, 1)
                                }
                                val yearEnd = (yearStart.clone() as Calendar).apply {
                                    add(Calendar.YEAR, 1)
                                    add(Calendar.MILLISECOND, -1)
                                }
                                "Annual Period" to
                                        "${sdfHeader.format(yearStart.time)} ~ ${sdfHeader.format(yearEnd.time)}"
                            }
                        }
                        else -> "" to ""
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            startLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = appColors.secondaryText
                        )
                        Icon(
                            Icons.Default.Edit,
                            null,
                            modifier = Modifier.size(16.dp),
                            tint = appColors.secondaryText
                        )
                    }
                    Text(
                        rangeLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(Dimens.SpacingMedium))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatementCol(
                            label = "Income",
                            amount = periodSummary.totalIncome,
                            color = appColors.positive,
                            currencySim = currencySim,
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.Start
                        )
                        StatementCol(
                            label = "Expense",
                            amount = periodSummary.totalExpense,
                            color = appColors.dues,
                            currencySim = currencySim,
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        )
                        val isCc = account.isCreditCard
                        val isPositive = accountBalance >= 0

                        StatementCol(
                            label = if (isCc) {
                                if (isPositive) "Credit Balance" else "Outstanding"
                            } else {
                                "Balance"
                            },
                            amount = if (isCc) kotlin.math.abs(accountBalance) else accountBalance,
                            color = if (isPositive) appColors.positive else appColors.dues,
                            currencySim = currencySim,
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        )
                    }
                }

                Spacer(modifier = Modifier.height(Dimens.SpacingSmall))
            }
        }
    ) { innerPadding ->
        var horizontalDragAmount by remember { mutableFloatStateOf(0f) }
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .pointerInput(accountsViewMode, accountsCal) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (horizontalDragAmount > 100) {
                                viewModel.selectAccountsOffset(-1)
                            } else if (horizontalDragAmount < -100) {
                                viewModel.selectAccountsOffset(1)
                            }
                            horizontalDragAmount = 0f
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        horizontalDragAmount += dragAmount
                    }
                }
        ) {
            AnimatedContent(
                targetState = accountsCal.timeInMillis,
                transitionSpec = {
                    if (slideDirection > 0) {
                        (slideInHorizontally { it } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it } + fadeOut())
                    } else {
                        (slideInHorizontally { -it } + fadeIn()) togetherWith
                                (slideOutHorizontally { it } + fadeOut())
                    }
                },
                label = "accounts_detail_period_transition"
            ) { targetTime ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = Dimens.SpacingLarge),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpacingLarge)
                ) {
                    SectionHeader(
                        when (accountsViewMode) {
                            ViewMode.DAILY -> "Transactions"
                            ViewMode.MONTHLY -> "Monthly Breakdown"
                            else -> ""
                        },
                        modifier = Modifier.padding(horizontal = 0.dp)
                    )

                    if (accountsViewMode == ViewMode.MONTHLY) {
                        if (groupedSummary.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "No records",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                items(groupedSummary.size) { index ->
                                    val item = groupedSummary[index]
                                    val isSelected = item.label ==
                                            SimpleDateFormat("MMM", Locale.US).format(Date(targetTime))

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                if (isSelected) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                        .copy(alpha = 0.15f)
                                                } else {
                                                    Color.Transparent
                                                }
                                            )
                                            .padding(
                                                horizontal = Dimens.SpacingLarge,
                                                vertical = 12.dp
                                            ),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1.2f)) {
                                            Text(
                                                item.label,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                item.dateRange,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = appColors.secondaryText
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.weight(3f),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.End,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    CurrencyUtils.formatAmount(
                                                        item.income,
                                                        currencySim,
                                                        false
                                                    ),
                                                    color = appColors.positive,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                            Column(
                                                horizontalAlignment = Alignment.End,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    CurrencyUtils.formatAmount(
                                                        item.expense,
                                                        currencySim,
                                                        false
                                                    ),
                                                    color = appColors.dues,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                            Column(
                                                horizontalAlignment = Alignment.End,
                                                modifier = Modifier.weight(1.2f)
                                            ) {
                                                Text(
                                                    CurrencyUtils.formatAmount(
                                                        item.net,
                                                        currencySim,
                                                        false
                                                    ),
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant
                                            .copy(alpha = 0.3f)
                                    )
                                }
                            }
                        }
                    } else if (accountsViewMode == ViewMode.YEARLY) {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f))
                    } else {
                        if (displayTransactions.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "No records",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        } else {
                            Box(modifier = Modifier.weight(1f)) {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
                                ) {
                                    item {
                                        TransactionListSection(
                                            transactions = displayTransactions,
                                            categories = categories,
                                            accounts = accounts,
                                            currencySim = currencySim,
                                            onTransactionClick = onEditTransaction,
                                            showDailyBalances = dailyBalances
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatementCol(
    label: String,
    amount: Double,
    color: Color,
    currencySim: String,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start
) {
    val appColors = LocalAppColors.current
    Column(modifier = modifier, horizontalAlignment = horizontalAlignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = appColors.secondaryText
        )
        Text(
            text = CurrencyUtils.formatAmount(amount, currencySim),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}