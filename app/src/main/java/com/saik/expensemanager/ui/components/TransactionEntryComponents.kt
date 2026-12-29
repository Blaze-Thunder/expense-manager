package com.saik.expensemanager.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saik.expensemanager.data.model.Account
import com.saik.expensemanager.data.model.Category
import com.saik.expensemanager.data.model.Transaction
import com.saik.expensemanager.data.model.TransactionTemplate
import com.saik.expensemanager.ui.screens.AccountUtils
import com.saik.expensemanager.ui.screens.CategoryUtils
import com.saik.expensemanager.util.CurrencyUtils
import java.util.Locale
import com.saik.expensemanager.ui.theme.LocalAppColors
import kotlin.math.abs

/**
 * Top Anchored Field Tile used in 2-column grid or single rows on the Entry screen.
 * Displays a leading icon, label, value text, and an amber border highlight when active.
 */
@Composable
fun FieldTile(
    label: String,
    value: String,
    icon: ImageVector? = null,
    customIcon: (@Composable () -> Unit)? = null,
    isActive: Boolean = false,
    isError: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        isError -> MaterialTheme.colorScheme.error
        isActive -> Color(0xFFF3A66B)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
        border = BorderStroke(
            width = if (isActive || isError) 2.dp else 1.dp,
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (customIcon != null) {
                    customIcon()
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isActive) Color(0xFFF3A66B) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Custom Numeric Keypad for Amount Sheet (4x4 Grid).
 * Keys:
 * Row 1: 1, 2, 3, ÷
 * Row 2: 4, 5, 6, ×
 * Row 3: 7, 8, 9, -
 * Row 4: ., 0, ⌫, +
 */
@Composable
fun CustomNumericKeypad(
    onDigitClick: (String) -> Unit,
    onOperatorClick: (String) -> Unit,
    onDecimalClick: () -> Unit,
    onBackspaceClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val keys = listOf(
        listOf("1", "2", "3", "÷"),
        listOf("4", "5", "6", "×"),
        listOf("7", "8", "9", "-"),
        listOf(".", "0", "⌫", "+")
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        keys.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    val isOperator = key in listOf("÷", "×", "-", "+")
                    val isBackspace = key == "⌫"

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clickable {
                                when (key) {
                                    "⌫" -> onBackspaceClick()
                                    "." -> onDecimalClick()
                                    "÷", "×", "-", "+" -> onOperatorClick(key)
                                    else -> onDigitClick(key)
                                }
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isOperator -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            isBackspace -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        },
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isBackspace) {
                                Icon(
                                    imageVector = Icons.Default.Backspace,
                                    contentDescription = "Backspace",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isOperator) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isOperator) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 22.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Grouped Collapsible Account Selector Sheet with Horizontal Card Rows & Type Filter Chips.
 */
/**
 * Grouped Collapsible Account Selector Sheet with Horizontal Card Rows & Type Filter Chips.
 */
@Composable
fun GroupedAccountSelectorContent(
    accounts: List<Account>,
    accountBalances: Map<Long, Double> = emptyMap(),
    currencySim: String,
    selectedAccountId: Long,
    onAccountSelect: (Account) -> Unit,
    onAddNewAccount: () -> Unit = {}
) {
    val appColors = LocalAppColors.current
    var searchQuery by remember { mutableStateOf("") }
    var activeTypeFilter by remember { mutableStateOf("ALL") }

    val accountTypeLabels = mapOf(
        "CASH" to "Cash",
        "WALLET" to "Digital Wallets",
        "BANK" to "Bank Accounts",
        "CREDIT_CARD" to "Credit Cards",
        "GIFT_CARD" to "Gift Cards"
    )

    val typeOrder = listOf("CASH", "WALLET", "BANK", "CREDIT_CARD", "GIFT_CARD")

    val filteredAccounts = remember(accounts, searchQuery, activeTypeFilter) {
        accounts.filter { acc ->
            val matchesSearch = searchQuery.isBlank() ||
                    acc.name.contains(searchQuery, ignoreCase = true) ||
                    (accountTypeLabels[acc.type]?.contains(searchQuery, ignoreCase = true) == true)
            val matchesType = activeTypeFilter == "ALL" || acc.type == activeTypeFilter
            matchesSearch && matchesType
        }
    }

    val groupedAccounts = remember(filteredAccounts, typeOrder) {
        typeOrder.mapNotNull { type ->
            val accs = filteredAccounts.filter { it.type == type }
            if (accs.isNotEmpty()) type to accs else null
        }
    }

    val collapsedState = remember { mutableStateMapOf<String, Boolean>() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search account...") },
            leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(20.dp)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, null, modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                focusedBorderColor = Color(0xFFF3A66B)
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (groupedAccounts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching accounts",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                groupedAccounts.forEach { (type, accList) ->
                    val groupLabel = accountTypeLabels[type] ?: type
                    val isCollapsed = collapsedState[type] ?: false

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { collapsedState[type] = !isCollapsed }
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCollapsed) Icons.Default.ChevronRight else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = Color(0xFFF3A66B),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "$groupLabel (${accList.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF3A66B)
                                )
                            }
                        }

                        if (!isCollapsed) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                accList.forEach { acc ->
                                    val isSelected = acc.id == selectedAccountId
                                    val rawBalance = accountBalances[acc.id] ?: 0.0
                                    val isCreditCard = acc.isCreditCard || acc.type == "CREDIT_CARD"

                                    val pickerBalanceText: String
                                    val pickerBalanceColor: Color

                                    if (isCreditCard) {
                                        val outstanding = -rawBalance
                                        when {
                                            outstanding > 0.0 -> {
                                                pickerBalanceText = "${CurrencyUtils.formatAmount(outstanding, currencySim)} Due"
                                                pickerBalanceColor = appColors.dues
                                            }
                                            outstanding < 0.0 -> {
                                                pickerBalanceText = CurrencyUtils.formatAmount(-outstanding, currencySim)
                                                pickerBalanceColor = appColors.positive
                                            }
                                            else -> {
                                                pickerBalanceText = CurrencyUtils.formatAmount(0.0, currencySim)
                                                pickerBalanceColor = appColors.secondaryText
                                            }
                                        }
                                    } else {
                                        when {
                                            rawBalance > 0.0 -> {
                                                pickerBalanceText = CurrencyUtils.formatAmount(rawBalance, currencySim)
                                                pickerBalanceColor = appColors.positive
                                            }
                                            rawBalance < 0.0 -> {
                                                pickerBalanceText = "-${CurrencyUtils.formatAmount(abs(rawBalance), currencySim)}"
                                                pickerBalanceColor = appColors.dues
                                            }
                                            else -> {
                                                pickerBalanceText = CurrencyUtils.formatAmount(0.0, currencySim)
                                                pickerBalanceColor = appColors.secondaryText
                                            }
                                        }
                                    }

                                    Surface(
                                        modifier = Modifier
                                            .widthIn(min = 130.dp, max = 160.dp)
                                            .height(68.dp)
                                            .clickable { onAccountSelect(acc) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSelected) Color(0xFFF3A66B).copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                        border = BorderStroke(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) Color(0xFFF3A66B) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .padding(10.dp)
                                                .fillMaxSize(),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = acc.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = pickerBalanceText,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = pickerBalanceColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val filterChips = listOf(
                "ALL" to "All",
                "CASH" to "Cash",
                "WALLET" to "Digital Wallets",
                "BANK" to "Bank Accounts",
                "CREDIT_CARD" to "Credit Cards",
                "GIFT_CARD" to "Gift Cards"
            )

            filterChips.forEach { (typeKey, label) ->
                val isSelected = activeTypeFilter == typeKey
                FilterChip(
                    selected = isSelected,
                    onClick = { activeTypeFilter = typeKey },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFFF3A66B),
                        selectedLabelColor = Color.Black
                    )
                )
            }
        }
    }
}

/**
 * 4-Column Grid Category Selector Sheet with Subcategory Drill-Down.
 */
@Composable
fun CategoryGridSelectorContent(
    categories: List<Category>,
    type: String,
    selectedCategoryName: String,
    selectedSubCategoryName: String?,
    onSelectCategory: (parent: String, sub: String?) -> Unit,
    onAddNewCategory: (Long?) -> Unit = {}
) {
    var activeParentCategory by remember { mutableStateOf<Category?>(null) }

    val parentCategories = remember(categories, type) {
        categories.filter { it.type == type && it.parentId == null }
    }

    val childCategories = remember(categories, type, activeParentCategory) {
        val parent = activeParentCategory
        if (parent != null) {
            categories.filter { it.type == type && it.parentId == parent.id }
        } else emptyList()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        if (activeParentCategory != null) {
            // Subcategory View Header with Back Control
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { activeParentCategory = null }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to categories")
                }
                Text(
                    text = activeParentCategory!!.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // 4-Column Grid for Subcategories (including "General" fallback + "New")
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
            ) {
                // Item 0: General option (select parent with no subcategory)
                item {
                    val isSelected = selectedCategoryName == activeParentCategory!!.name && selectedSubCategoryName == null
                    CategoryGridCell(
                        name = "General",
                        iconName = activeParentCategory!!.iconName,
                        colorHex = activeParentCategory!!.color,
                        isSelected = isSelected,
                        hasChildren = false,
                        onClick = {
                            onSelectCategory(activeParentCategory!!.name, null)
                        }
                    )
                }

                // Child Subcategories
                items(childCategories) { subCat ->
                    val isSelected = selectedCategoryName == activeParentCategory!!.name && selectedSubCategoryName == subCat.name
                    CategoryGridCell(
                        name = subCat.name,
                        iconName = subCat.iconName,
                        colorHex = subCat.color,
                        isSelected = isSelected,
                        hasChildren = false,
                        onClick = {
                            onSelectCategory(activeParentCategory!!.name, subCat.name)
                        }
                    )
                }

                // Item: Add New Subcategory under the active parent
                item {
                    CategoryGridCell(
                        name = "New",
                        iconName = "Add",
                        colorHex = 0xFFF3A66B.toInt(),
                        isSelected = false,
                        hasChildren = false,
                        onClick = { onAddNewCategory(activeParentCategory?.id) }
                    )
                }
            }
        } else {
            // Main Parent Categories Grid (4 columns)
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
            ) {
                items(parentCategories) { parent ->
                    val children = remember(categories, parent.id) {
                        categories.filter { it.type == type && it.parentId == parent.id }
                    }
                    val hasChildren = children.isNotEmpty()
                    val isSelected = selectedCategoryName == parent.name

                    CategoryGridCell(
                        name = parent.name,
                        iconName = parent.iconName,
                        colorHex = parent.color,
                        isSelected = isSelected,
                        hasChildren = hasChildren,
                        onClick = {
                            if (hasChildren) {
                                activeParentCategory = parent
                            } else {
                                onSelectCategory(parent.name, null)
                            }
                        }
                    )
                }

                // Item: Add New Parent Category
                item {
                    CategoryGridCell(
                        name = "New",
                        iconName = "Add",
                        colorHex = 0xFFF3A66B.toInt(),
                        isSelected = false,
                        hasChildren = false,
                        onClick = { onAddNewCategory(null) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryGridCell(
    name: String,
    iconName: String,
    colorHex: Int,
    isSelected: Boolean,
    hasChildren: Boolean,
    onClick: () -> Unit
) {
    val catColor = Color(colorHex)
    val isEmoji = iconName.isNotEmpty() && !CategoryUtils.iconList.contains(iconName)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) catColor.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) catColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier
                .padding(6.dp)
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                if (iconName == "Add") {
                    Icon(Icons.Default.Add, null, tint = catColor, modifier = Modifier.size(16.dp))
                } else if (isEmoji) {
                    Text(iconName, fontSize = 14.sp)
                } else {
                    Icon(
                        imageVector = CategoryUtils.getCategoryIcon(iconName),
                        contentDescription = null,
                        tint = catColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (hasChildren) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "›",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF3A66B)
                    )
                }
            }
        }
    }
}

/**
 * Horizontally scrolling row of Templates and Recent transactions displayed on the Title step.
 */
@Composable
fun TemplatesAndRecentRow(
    templates: List<TransactionTemplate>,
    recentTransactions: List<Transaction>,
    accounts: List<Account>,
    categories: List<Category>,
    onSelectTemplate: (TransactionTemplate) -> Unit,
    onSelectRecent: (Transaction) -> Unit,
    modifier: Modifier = Modifier
) {
    if (templates.isEmpty() && recentTransactions.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Templates
            templates.take(6).forEach { tmpl ->
                val acc = accounts.find { it.id == tmpl.linkedAccountId }
                val accName = acc?.name ?: ""
                Surface(
                    modifier = Modifier
                        .height(54.dp)
                        .widthIn(min = 110.dp, max = 150.dp)
                        .clickable { onSelectTemplate(tmpl) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("★", color = Color(0xFFF3A66B), fontSize = 14.sp)
                        Column {
                            Text(
                                text = tmpl.name.ifEmpty { tmpl.category },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (accName.isNotEmpty()) {
                                Text(
                                    text = accName,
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

            // Recent items
            recentTransactions.take(8).forEach { tx ->
                val acc = accounts.find { it.id == tx.linkedAccountId }
                val accName = acc?.name ?: ""
                val title = tx.description.ifEmpty { tx.category }
                val cat = categories.find { it.name == tx.category }
                val iconName = cat?.iconName ?: "Label"
                val isEmoji = iconName.isNotEmpty() && !CategoryUtils.iconList.contains(iconName)

                Surface(
                    modifier = Modifier
                        .height(54.dp)
                        .widthIn(min = 110.dp, max = 150.dp)
                        .clickable { onSelectRecent(tx) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isEmoji) {
                            Text(iconName, fontSize = 14.sp)
                        } else {
                            Icon(
                                imageVector = CategoryUtils.getCategoryIcon(iconName),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (accName.isNotEmpty()) {
                                Text(
                                    text = accName,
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
        }
    }
}

/**
 * Pinned Bottom Bar with `Next →` and `Save` buttons.
 */
@Composable
fun EntryBottomActionBar(
    showNext: Boolean,
    isSaveEnabled: Boolean,
    onNextClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var lastClickTime by remember { mutableLongStateOf(0L) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showNext) {
                Button(
                    onClick = onNextClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(
                        text = "Next →",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    if (now - lastClickTime > 800) {
                        lastClickTime = now
                        onSaveClick()
                    }
                },
                enabled = isSaveEnabled,
                modifier = Modifier
                    .weight(if (showNext) 1f else 2f)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFF3A66B),
                    contentColor = Color.Black,
                    disabledContainerColor = Color(0xFFF3A66B).copy(alpha = 0.35f),
                    disabledContentColor = Color.Black.copy(alpha = 0.35f)
                )
            ) {
                Text(
                    text = "Save",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
