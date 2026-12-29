package com.saik.expensemanager.ui.screens

import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material3.*
import androidx.compose.material3.DatePickerDialog as ComposeDatePickerDialog
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saik.expensemanager.data.model.Account
import com.saik.expensemanager.data.model.Category
import com.saik.expensemanager.data.model.GiftCardBrand
import com.saik.expensemanager.data.model.GiftCardData
import com.saik.expensemanager.data.model.Transaction
import com.saik.expensemanager.data.model.TransactionTemplate
import com.saik.expensemanager.ui.components.*
import com.saik.expensemanager.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import com.saik.expensemanager.data.model.RepetitiveTransaction

enum class EntryActiveField {
    NONE,
    TITLE,
    AMOUNT,
    ACCOUNT,
    CATEGORY,
    TO_ACCOUNT,
    DATE,
    BUDGET_BOOK,
    NOTE,
    RECURRING_FREQUENCY,
    RECURRING_INTERVAL,
    RECURRING_DAY_OF_MONTH,
    RECURRING_UNTIL,
    RECURRING_OCCURRENCES
}

class GiftCardItemState(
    val id: String = UUID.randomUUID().toString(),
    initialBrand: GiftCardBrand = GiftCardBrand.AMAZON_PAY,
    initialCustomBrand: String = "",
    initialCode: String = "",
    initialAmount: String = "",
    initialValidityDays: String = "365",
    initialNote: String = "",
    initialIsExpanded: Boolean = true
) {
    var brand by mutableStateOf(initialBrand)
    var customBrandName by mutableStateOf(initialCustomBrand)
    var code by mutableStateOf(initialCode)
    var amount by mutableStateOf(initialAmount)
    var validityDays by mutableStateOf(initialValidityDays)
    var note by mutableStateOf(initialNote)
    var isExpanded by mutableStateOf(initialIsExpanded)
    var brandExpanded by mutableStateOf(false)
    var validityExpanded by mutableStateOf(false)
    var codeError by mutableStateOf<String?>(null)
    var amountError by mutableStateOf<String?>(null)
    var brandError by mutableStateOf<String?>(null)
    var validityError by mutableStateOf<String?>(null)
    val codeFocusRequester = FocusRequester()
}

sealed interface AmountEvalResult {
    data class Valid(val value: BigDecimal) : AmountEvalResult
    data object DivideByZero : AmountEvalResult
}

private val indianNumberLocale = Locale.forLanguageTag("en-IN")

private val indianIntegerFormatter = DecimalFormat(
    "#,##,##0",
    DecimalFormatSymbols(indianNumberLocale).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }
)

private val indianDecimalFormatter = DecimalFormat(
    "#,##,##0.00",
    DecimalFormatSymbols(indianNumberLocale).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }
)

fun formatIndianCurrency(value: BigDecimal): String {
    val rounded = value.setScale(2, RoundingMode.HALF_UP)
    val negative = rounded < BigDecimal.ZERO
    val absVal = rounded.abs()
    val stripped = absVal.stripTrailingZeros()
    val formatted = if (stripped.scale() <= 0) {
        indianIntegerFormatter.format(absVal)
    } else {
        indianDecimalFormatter.format(absVal)
    }
    val sign = if (negative) "-" else ""
    return "$sign₹$formatted"
}

fun BigDecimal.toPlainExpressionString(): String {
    val rounded = setScale(2, RoundingMode.HALF_UP)
    val stripped = rounded.stripTrailingZeros()
    return if (stripped.scale() <= 0) {
        stripped.toBigInteger().toString()
    } else {
        rounded.toPlainString()
    }
}

fun Double.toAmountExpressionString(): String =
    BigDecimal.valueOf(this).toPlainExpressionString()

private fun normalizeNumberString(raw: String): BigDecimal? {
    if (raw.isEmpty()) return null
    var s = raw
    if (s.endsWith(".")) s += "0"
    if (s.startsWith(".")) s = "0$s"
    return try {
        BigDecimal(s)
    } catch (_: Exception) {
        null
    }
}

fun evaluateAmountExpression(expr: String): AmountEvalResult {
    var clean = expr.filterNot { it.isWhitespace() }
    while (clean.isNotEmpty() && clean.last() in "+−×÷-*/") {
        clean = clean.dropLast(1)
    }
    if (clean.isEmpty()) {
        return AmountEvalResult.Valid(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
    }

    val additiveParts = clean.split(Regex("(?=[+\\-−])")).filter { it.isNotEmpty() }
    var total = BigDecimal.ZERO

    for (part in additiveParts) {
        var sign = 1
        var body = part
        if (body.startsWith("+")) {
            body = body.drop(1)
        } else if (body.startsWith("−") || body.startsWith("-")) {
            sign = -1
            body = body.drop(1)
        }
        if (body.isEmpty()) continue

        val multTokens = Regex("(?=[×÷*/])|(?<=[×÷*/])").split(body).filter { it.isNotEmpty() }
        if (multTokens.isEmpty()) continue

        var term = normalizeNumberString(multTokens[0]) ?: continue
        var idx = 1
        while (idx < multTokens.size - 1) {
            val op = multTokens[idx]
            val nextVal = normalizeNumberString(multTokens[idx + 1]) ?: break
            when (op) {
                "×", "*" -> term = term.multiply(nextVal)
                "÷", "/" -> {
                    if (nextVal.compareTo(BigDecimal.ZERO) == 0) {
                        return AmountEvalResult.DivideByZero
                    }
                    term = term.divide(nextVal, 12, RoundingMode.HALF_UP)
                }
            }
            idx += 2
        }

        total = if (sign > 0) total.add(term) else total.subtract(term)
    }

    return AmountEvalResult.Valid(total.setScale(2, RoundingMode.HALF_UP))
}

fun hasBinaryOperator(expr: String): Boolean {
    for (i in expr.indices) {
        val ch = expr[i]
        if (ch == '+' || ch == '×' || ch == '÷' || ch == '*' || ch == '/') return true
        if ((ch == '−' || ch == '-') && i > 0) return true
    }
    return false
}

fun formatExpressionForDisplay(expr: String): String {
    val sb = StringBuilder()
    for (i in expr.indices) {
        val ch = expr[i]
        val isOp = ch == '+' || ch == '×' || ch == '÷' || ch == '*' || ch == '/' ||
                ((ch == '−' || ch == '-') && i > 0)
        if (isOp) {
            val displayOp = when (ch) {
                '*' -> '×'
                '/' -> '÷'
                '-' -> '−'
                else -> ch
            }
            if (sb.isNotEmpty() && sb.last() != ' ') sb.append(' ')
            sb.append(displayOp)
            if (i < expr.lastIndex) sb.append(' ')
        } else {
            sb.append(ch)
        }
    }
    return sb.toString()
}

@Composable
private fun CalcKey(
    label: String,
    modifier: Modifier = Modifier,
    isOperator: Boolean = false,
    isEquals: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val baseBg = when {
        isEquals -> Color(0xFFF3A66B)
        isOperator -> Color(0xFF7A5432)
        else -> Color(0xFF47382D)
    }
    val bgColor = if (isPressed) {
        if (isEquals) Color(0xFFFFC48C)
        else if (isOperator) Color(0xFF936640)
        else Color(0xFF5C4A3C)
    } else baseBg

    val textColor = if (isEquals) Color.Black else Color(0xFFF4ECE4)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(
                width = 1.dp,
                color = if (isEquals) Color(0xFFF3A66B) else Color(0xFF6A5442),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = if (label == "=") 24.sp else 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor
        )
    }
}

@Composable
private fun AmountCalculatorKeypad(
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onOperator: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onEquals: () -> Unit
) {
    val keyHeight = 50.dp
    val spacing = 6.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(spacing)
    ) {
        Column(
            modifier = Modifier.weight(4f),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                CalcKey("1", Modifier.weight(1f).height(keyHeight)) { onDigit("1") }
                CalcKey("2", Modifier.weight(1f).height(keyHeight)) { onDigit("2") }
                CalcKey("3", Modifier.weight(1f).height(keyHeight)) { onDigit("3") }
                CalcKey("÷", Modifier.weight(1f).height(keyHeight), isOperator = true) { onOperator("÷") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                CalcKey("4", Modifier.weight(1f).height(keyHeight)) { onDigit("4") }
                CalcKey("5", Modifier.weight(1f).height(keyHeight)) { onDigit("5") }
                CalcKey("6", Modifier.weight(1f).height(keyHeight)) { onDigit("6") }
                CalcKey("×", Modifier.weight(1f).height(keyHeight), isOperator = true) { onOperator("×") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                CalcKey("7", Modifier.weight(1f).height(keyHeight)) { onDigit("7") }
                CalcKey("8", Modifier.weight(1f).height(keyHeight)) { onDigit("8") }
                CalcKey("9", Modifier.weight(1f).height(keyHeight)) { onDigit("9") }
                CalcKey("−", Modifier.weight(1f).height(keyHeight), isOperator = true) { onOperator("−") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                CalcKey(".", Modifier.weight(1f).height(keyHeight)) { onDecimal() }
                CalcKey("0", Modifier.weight(1f).height(keyHeight)) { onDigit("0") }
                CalcKey("00", Modifier.weight(1f).height(keyHeight)) { onDigit("00") }
                CalcKey("+", Modifier.weight(1f).height(keyHeight), isOperator = true) { onOperator("+") }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            CalcKey("⌫", Modifier.fillMaxWidth().height(keyHeight), isOperator = true) { onBackspace() }
            CalcKey("C", Modifier.fillMaxWidth().height(keyHeight), isOperator = true) { onClear() }
            CalcKey(
                "=",
                Modifier
                    .fillMaxWidth()
                    .height(keyHeight * 2 + spacing),
                isEquals = true
            ) { onEquals() }
        }
    }
}

@Composable
private fun AmountExpressionPanel(
    expressionDisplay: String,
    resultText: String,
    isError: Boolean
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(expressionDisplay) {
        delay(16)
        scrollState.animateScrollTo(scrollState.maxValue)
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.End
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState, enabled = false),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$expressionDisplay|",
                    style = TextStyle(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = resultText,
                style = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                ),
                maxLines = 1
            )
        }
    }
}

private fun currentNumberToken(expr: String): String {
    var i = expr.length - 1
    while (i >= 0 && expr[i] !in "+−×÷-*/") i--
    return expr.substring(i + 1)
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TransactionEntryScreen(
    viewModel: MainViewModel,
    initialTransaction: Transaction? = null,
    onDismiss: () -> Unit
) {
    val accounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val accountBalances by viewModel.accountBalances.collectAsStateWithLifecycle()
    val categories by viewModel.allCategories.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val budgetBooks by viewModel.budgetBooks.collectAsStateWithLifecycle()
    val activeBudgetBooks by viewModel.activeBudgetBooks.collectAsStateWithLifecycle()
    val activeBook by viewModel.activeBudgetBook.collectAsStateWithLifecycle()
    val allTransactions by viewModel.allTransactions.collectAsStateWithLifecycle()
    val allRepetitiveTransactions by viewModel.allRepetitiveTransactions.collectAsStateWithLifecycle()
    val allTemplates by viewModel.allTemplates.collectAsStateWithLifecycle()

    val currencySim = activeBook?.currencyCode ?: appSettings.currencyCode

    var amountExpression by rememberSaveable {
        mutableStateOf(initialTransaction?.amount?.toAmountExpressionString() ?: "")
    }
    var justEvaluated by rememberSaveable { mutableStateOf(false) }
    var type by remember { mutableStateOf(initialTransaction?.type ?: "EXPENSE") }
    var selectedCategoryName by remember { mutableStateOf(initialTransaction?.category ?: "") }
    var selectedSubCategoryName by remember { mutableStateOf(initialTransaction?.subCategory) }
    var selectedAccountId by remember { mutableLongStateOf(initialTransaction?.linkedAccountId ?: -1L) }
    var selectedBudgetBookId by remember {
        mutableLongStateOf(
            initialTransaction?.linkedBudgetBookId ?:
            budgetBooks.find { it.isDefault }?.id ?:
            activeBook?.id ?: -1L
        )
    }
    var toAccountId by remember { mutableLongStateOf(initialTransaction?.toAccountId ?: -1L) }
    var description by remember { mutableStateOf(initialTransaction?.description ?: "") }
    var note by remember { mutableStateOf(initialTransaction?.note ?: "") }
    var timestamp by remember { mutableLongStateOf(initialTransaction?.dateTime ?: System.currentTimeMillis()) }
    var linkedGiftCardId by remember { mutableLongStateOf(initialTransaction?.linkedGiftCardId ?: -1L) }
    var isCreditCardPayment by remember { mutableStateOf(initialTransaction?.isCreditCardPayment ?: true) }

    val toAccount = accounts.find { it.id == toAccountId }
    val showCcPaymentToggle = type == "TRANSFER" && toAccount?.isCreditCard == true
    val isTransferToGiftCard = type == "TRANSFER" && toAccount?.type == "GIFT_CARD"
    val giftCardItems = remember { mutableStateListOf<GiftCardItemState>() }

    // Recurrence state
    val rep = remember(initialTransaction, allRepetitiveTransactions) {
        initialTransaction?.repetitiveId?.let { id -> allRepetitiveTransactions.find { it.id == id } }
    }
    var isRepeat by remember(rep?.id) { mutableStateOf(rep != null) }
    var frequency by remember(rep?.id) { mutableStateOf(rep?.frequency ?: "MONTHLY") }
    var interval by remember(rep?.id) { mutableIntStateOf(rep?.interval ?: 1) }
    var endDate by remember(rep?.id) { mutableStateOf(rep?.endDate) }
    var occurrences by remember(rep?.id) { mutableStateOf(rep?.occurrences) }
    var dayOfWeek by remember(rep?.id) { mutableStateOf(rep?.dayOfWeek) }
    var dayOfMonth by remember(rep?.id) { mutableStateOf(rep?.dayOfMonth ?: 1) }
    var reflectionTiming by remember(rep?.id) { mutableStateOf(rep?.reflectionTiming ?: "ON_DATE") }

    // Active field bottom sheet state (survives rotation)
    var activeField by rememberSaveable { mutableStateOf(EntryActiveField.NONE) }

    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showDatePickerDialog by remember { mutableStateOf(false) }
    var showSaveTemplateSheet by remember { mutableStateOf(false) }
    var showLoadTemplatesSheet by remember { mutableStateOf(false) }

    // Add-new-category sheet state
    var showAddCategorySheet by remember { mutableStateOf(false) }
    var addCategoryParentId by remember { mutableStateOf<Long?>(null) }
    var isSavingCategory by remember { mutableStateOf(false) }

    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = timestamp)
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val dateTimeFormat = remember { SimpleDateFormat("EEE, dd MMM • hh:mm a", Locale.US) }

    val titleFocusRequester = remember { FocusRequester() }
    val noteFocusRequester = remember { FocusRequester() }
    val noteBringIntoViewRequester = remember { BringIntoViewRequester() }

    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val isEditing = initialTransaction != null && initialTransaction.id != 0L

    var bottomContainerHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val bottomContainerHeightDp = with(density) { bottomContainerHeightPx.toDp() }

    val dateBudgetBringIntoViewRequester = remember { BringIntoViewRequester() }
    val recurringBringIntoViewRequester = remember { BringIntoViewRequester() }

    val amountEvalResult = remember(amountExpression) { evaluateAmountExpression(amountExpression) }
    val evaluatedAmount: BigDecimal? = (amountEvalResult as? AmountEvalResult.Valid)?.value
    val isDivideByZero = amountEvalResult is AmountEvalResult.DivideByZero
    val displayAmountValue = evaluatedAmount ?: BigDecimal.ZERO
    val amountDisplayText = remember(displayAmountValue) { formatIndianCurrency(displayAmountValue) }

    LaunchedEffect(Unit) {
        if (!isEditing) {
            delay(150.milliseconds)
            activeField = EntryActiveField.TITLE
            titleFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    LaunchedEffect(activeField, bottomContainerHeightPx) {
        if (activeField == EntryActiveField.NONE) return@LaunchedEffect

        delay(150.milliseconds)

        when (activeField) {
            EntryActiveField.NOTE -> {
                noteBringIntoViewRequester.bringIntoView()
            }
            EntryActiveField.DATE,
            EntryActiveField.BUDGET_BOOK -> {
                dateBudgetBringIntoViewRequester.bringIntoView()
            }
            EntryActiveField.RECURRING_FREQUENCY,
            EntryActiveField.RECURRING_INTERVAL,
            EntryActiveField.RECURRING_DAY_OF_MONTH,
            EntryActiveField.RECURRING_UNTIL,
            EntryActiveField.RECURRING_OCCURRENCES -> {
                recurringBringIntoViewRequester.bringIntoView()
                scrollState.animateScrollTo(scrollState.maxValue)
            }
            else -> Unit
        }
    }

    BackHandler(enabled = activeField != EntryActiveField.NONE && !showAddCategorySheet) {
        activeField = EntryActiveField.NONE
        focusManager.clearFocus()
    }

    fun getFirstEmptyRequiredField(): EntryActiveField {
        val amountValid = amountEvalResult is AmountEvalResult.Valid &&
                amountEvalResult.value > BigDecimal.ZERO
        if (!amountValid) return EntryActiveField.AMOUNT
        if (selectedAccountId == -1L) return EntryActiveField.ACCOUNT
        if (type != "TRANSFER" && selectedCategoryName.isEmpty()) return EntryActiveField.CATEGORY
        if (type == "TRANSFER" && toAccountId == -1L) return EntryActiveField.TO_ACCOUNT
        return EntryActiveField.NONE
    }

    fun normalizeAmountExpressionIfValid() {
        val res = evaluateAmountExpression(amountExpression)
        if (res is AmountEvalResult.Valid) {
            amountExpression = res.value.toPlainExpressionString()
        }
        justEvaluated = false
    }

    fun advanceToNextStep(current: EntryActiveField) {
        when (current) {
            EntryActiveField.TITLE -> {
                focusManager.clearFocus()
                keyboardController?.hide()
                activeField = EntryActiveField.AMOUNT
            }
            EntryActiveField.AMOUNT -> {
                val res = evaluateAmountExpression(amountExpression)
                if (res is AmountEvalResult.Valid) {
                    amountExpression = res.value.toPlainExpressionString()
                    justEvaluated = false
                    activeField = EntryActiveField.ACCOUNT
                } else {
                    activeField = EntryActiveField.AMOUNT
                }
            }
            EntryActiveField.ACCOUNT -> {
                val nextRequired = getFirstEmptyRequiredField()
                activeField = if (nextRequired != EntryActiveField.NONE) nextRequired else EntryActiveField.NONE
            }
            EntryActiveField.CATEGORY, EntryActiveField.TO_ACCOUNT -> {
                val nextRequired = getFirstEmptyRequiredField()
                if (nextRequired != EntryActiveField.NONE && nextRequired != EntryActiveField.NOTE) {
                    activeField = nextRequired
                } else {
                    activeField = EntryActiveField.NONE
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
            }
            EntryActiveField.NOTE -> {
                activeField = EntryActiveField.NONE
                focusManager.clearFocus()
                keyboardController?.hide()
            }
            EntryActiveField.DATE, EntryActiveField.BUDGET_BOOK -> {
                val nextRequired = getFirstEmptyRequiredField()
                activeField = nextRequired
            }
            EntryActiveField.RECURRING_FREQUENCY -> activeField = EntryActiveField.RECURRING_INTERVAL
            EntryActiveField.RECURRING_INTERVAL -> activeField = EntryActiveField.RECURRING_DAY_OF_MONTH
            EntryActiveField.RECURRING_DAY_OF_MONTH -> activeField = EntryActiveField.RECURRING_UNTIL
            EntryActiveField.RECURRING_UNTIL -> activeField = EntryActiveField.RECURRING_OCCURRENCES
            EntryActiveField.RECURRING_OCCURRENCES -> activeField = EntryActiveField.NONE
            EntryActiveField.NONE -> {}
        }
    }

    val isAmountValid = amountEvalResult is AmountEvalResult.Valid &&
            amountEvalResult.value > BigDecimal.ZERO
    val isAccountValid = selectedAccountId != -1L
    val isCategoryValid = type == "TRANSFER" || selectedCategoryName.isNotEmpty()
    val isToAccountValid = type != "TRANSFER" || (toAccountId != -1L && toAccountId != selectedAccountId)
    val isEntryValid = isAmountValid && isAccountValid && isCategoryValid && isToAccountValid

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Scaffold(
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.statusBarsPadding()
                ) {
                    TopAppBar(
                        title = {
                            Text(
                                text = if (!isEditing) "New entry" else "Edit entry",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = {
                                if (activeField != EntryActiveField.NONE) {
                                    activeField = EntryActiveField.NONE
                                    focusManager.clearFocus()
                                } else {
                                    onDismiss()
                                }
                            }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        },
                        actions = {
                            IconButton(onClick = { showSaveTemplateSheet = true }) {
                                Icon(
                                    imageVector = Icons.Default.StarBorder,
                                    contentDescription = "Save as Template",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { showLoadTemplatesSheet = true }) {
                                Icon(
                                    imageVector = Icons.Default.Style,
                                    contentDescription = "Load Template",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (isEditing) {
                                IconButton(onClick = { showDeleteConfirmation = true }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Entry",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                    )
                }
            },
            contentWindowInsets = WindowInsets(0.dp)
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .padding(bottom = bottomContainerHeightDp + 16.dp)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        val types = listOf(
                            Triple("EXPENSE", "Expense", Color(0xFF81C784)),
                            Triple("INCOME", "Income", Color(0xFF81C784)),
                            Triple("TRANSFER", "Transfer", Color(0xFFF3A66B))
                        )

                        types.forEach { (typeCode, label, activeColor) ->
                            val isSelected = type == typeCode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) activeColor.copy(alpha = 0.25f) else Color.Transparent)
                                    .clickable {
                                        type = typeCode
                                        if (typeCode == "TRANSFER") {
                                            selectedCategoryName = "Transfer"
                                            selectedSubCategoryName = null
                                        } else if (selectedCategoryName == "Transfer") {
                                            selectedCategoryName = ""
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                val isTitleActive = activeField == EntryActiveField.TITLE
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clickable {
                            activeField = EntryActiveField.TITLE
                            titleFocusRequester.requestFocus()
                            keyboardController?.show()
                        },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                    border = BorderStroke(
                        width = if (isTitleActive) 2.dp else 1.dp,
                        color = if (isTitleActive) Color(0xFFF3A66B) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("✏️", fontSize = 16.sp)
                        BasicTextField(
                            value = description,
                            onValueChange = { description = it },
                            textStyle = TextStyle(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { advanceToNextStep(EntryActiveField.TITLE) }
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(titleFocusRequester)
                                .onFocusChanged {
                                    if (it.isFocused) activeField = EntryActiveField.TITLE
                                },
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (description.isEmpty()) {
                                        Text(
                                            text = "Title",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )
                    }
                }

                val isAmountActive = activeField == EntryActiveField.AMOUNT
                val amountFontSize = when {
                    amountDisplayText.length <= 8 -> 36.sp
                    amountDisplayText.length <= 11 -> 30.sp
                    amountDisplayText.length <= 14 -> 24.sp
                    amountDisplayText.length <= 18 -> 20.sp
                    else -> 16.sp
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clickable {
                            activeField = EntryActiveField.AMOUNT
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                    border = BorderStroke(
                        width = if (isAmountActive) 2.dp else 1.dp,
                        color = if (isAmountActive) Color(0xFFF3A66B) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = amountDisplayText,
                            style = TextStyle(
                                fontSize = amountFontSize,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val acc = accounts.find { it.id == selectedAccountId }
                    FieldTile(
                        label = if (type == "TRANSFER") "From account" else "Account",
                        value = acc?.name ?: "Select",
                        icon = Icons.Default.AccountBalanceWallet,
                        isActive = activeField == EntryActiveField.ACCOUNT,
                        isError = !isAccountValid && activeField != EntryActiveField.NONE,
                        onClick = {
                            activeField = EntryActiveField.ACCOUNT
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        },
                        modifier = Modifier.weight(1f)
                    )

                    if (type != "TRANSFER") {
                        val catDisplay = if (!selectedSubCategoryName.isNullOrEmpty()) {
                            "$selectedCategoryName / $selectedSubCategoryName"
                        } else selectedCategoryName.ifEmpty { "Select" }

                        FieldTile(
                            label = "Category",
                            value = catDisplay,
                            icon = Icons.Default.Label,
                            isActive = activeField == EntryActiveField.CATEGORY,
                            isError = !isCategoryValid && activeField != EntryActiveField.NONE,
                            onClick = {
                                activeField = EntryActiveField.CATEGORY
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        val toAcc = accounts.find { it.id == toAccountId }
                        FieldTile(
                            label = "To account",
                            value = toAcc?.name ?: "Select",
                            icon = Icons.AutoMirrored.Filled.Login,
                            isActive = activeField == EntryActiveField.TO_ACCOUNT,
                            isError = !isToAccountValid && activeField != EntryActiveField.NONE,
                            onClick = {
                                activeField = EntryActiveField.TO_ACCOUNT
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(dateBudgetBringIntoViewRequester),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val dateStr = remember(timestamp) {
                        val now = Calendar.getInstance()
                        val target = Calendar.getInstance().apply { timeInMillis = timestamp }
                        if (now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)) {
                            "Today"
                        } else {
                            SimpleDateFormat("dd MMM", Locale.US).format(Date(timestamp))
                        }
                    }

                    FieldTile(
                        label = "Date",
                        value = dateStr,
                        icon = Icons.Default.CalendarToday,
                        isActive = activeField == EntryActiveField.DATE,
                        onClick = {
                            activeField = EntryActiveField.DATE
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        },
                        modifier = Modifier.weight(1f)
                    )

                    val selectedBook = budgetBooks.find { it.id == selectedBudgetBookId }
                    FieldTile(
                        label = "Budget",
                        value = selectedBook?.name ?: "Select",
                        icon = Icons.Default.Book,
                        isActive = activeField == EntryActiveField.BUDGET_BOOK,
                        onClick = {
                            activeField = EntryActiveField.BUDGET_BOOK
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                val isNoteActive = activeField == EntryActiveField.NOTE
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .bringIntoViewRequester(noteBringIntoViewRequester)
                        .clickable {
                            activeField = EntryActiveField.NOTE
                            noteFocusRequester.requestFocus()
                            keyboardController?.show()
                        },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                    border = BorderStroke(
                        width = if (isNoteActive) 2.dp else 1.dp,
                        color = if (isNoteActive) Color(0xFFF3A66B) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("📝", fontSize = 16.sp)
                        BasicTextField(
                            value = note,
                            onValueChange = { note = it },
                            textStyle = TextStyle(
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { advanceToNextStep(EntryActiveField.NOTE) }
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(noteFocusRequester)
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        activeField = EntryActiveField.NOTE
                                    }
                                },
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (note.isEmpty()) {
                                        Text(
                                            text = "Note (additional details)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )
                    }
                }

                if (showCcPaymentToggle) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("💳", fontSize = 18.sp)
                                Column {
                                    Text("Credit card payment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Track this transfer as a bill payment", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Switch(
                                checked = isCreditCardPayment,
                                onCheckedChange = { isCreditCardPayment = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFF3A66B), checkedTrackColor = Color(0xFF8B5D33))
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(recurringBringIntoViewRequester),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("🔁", fontSize = 18.sp)
                                Text("Make recurring", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Switch(
                                checked = isRepeat,
                                onCheckedChange = { isRepeat = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFF3A66B), checkedTrackColor = Color(0xFF8B5D33))
                            )
                        }

                        if (isRepeat) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FieldTile(
                                    label = "Frequency",
                                    value = frequency,
                                    icon = Icons.Default.Sync,
                                    isActive = activeField == EntryActiveField.RECURRING_FREQUENCY,
                                    onClick = {
                                        activeField = EntryActiveField.RECURRING_FREQUENCY
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                FieldTile(
                                    label = "Interval",
                                    value = interval.toString(),
                                    icon = Icons.Default.Tag,
                                    isActive = activeField == EntryActiveField.RECURRING_INTERVAL,
                                    onClick = {
                                        activeField = EntryActiveField.RECURRING_INTERVAL
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FieldTile(
                                    label = "Day of month",
                                    value = dayOfMonth.toString(),
                                    icon = Icons.Default.CalendarToday,
                                    isActive = activeField == EntryActiveField.RECURRING_DAY_OF_MONTH,
                                    onClick = {
                                        activeField = EntryActiveField.RECURRING_DAY_OF_MONTH
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                val untilStr = endDate?.let { SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(it)) } ?: "No end"
                                FieldTile(
                                    label = "Until (optional)",
                                    value = untilStr,
                                    icon = Icons.Default.HourglassEmpty,
                                    isActive = activeField == EntryActiveField.RECURRING_UNTIL,
                                    onClick = {
                                        activeField = EntryActiveField.RECURRING_UNTIL
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(MaterialTheme.colorScheme.surface)
                .onSizeChanged { bottomContainerHeightPx = it.height }
                .imePadding()
                .then(
                    if (WindowInsets.ime.getBottom(density) > 0)
                        Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                    else Modifier
                )
        ) {
            val showBottomSheet = activeField != EntryActiveField.NONE && activeField != EntryActiveField.NOTE

            AnimatedVisibility(
                visible = showBottomSheet,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val headerTitle = when (activeField) {
                                EntryActiveField.TITLE -> "Templates and recent"
                                EntryActiveField.AMOUNT -> "Amount"
                                EntryActiveField.ACCOUNT -> if (type == "TRANSFER") "From account" else "Account"
                                EntryActiveField.TO_ACCOUNT -> "To account"
                                EntryActiveField.CATEGORY -> "Category"
                                EntryActiveField.DATE -> "Date and time"
                                EntryActiveField.BUDGET_BOOK -> "Budget Book"
                                EntryActiveField.RECURRING_FREQUENCY -> "Frequency"
                                EntryActiveField.RECURRING_INTERVAL -> "Interval"
                                EntryActiveField.RECURRING_DAY_OF_MONTH -> "Day of month"
                                EntryActiveField.RECURRING_UNTIL -> "Until"
                                EntryActiveField.RECURRING_OCCURRENCES -> "Occurrences"
                                else -> ""
                            }

                            Text(
                                text = headerTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            TextButton(
                                onClick = {
                                    if (activeField == EntryActiveField.AMOUNT) {
                                        normalizeAmountExpressionIfValid()
                                    }
                                    activeField = EntryActiveField.NONE
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Done", style = MaterialTheme.typography.labelLarge, color = Color(0xFFF3A66B))
                                    Icon(Icons.Default.ArrowDropDown, null, tint = Color(0xFFF3A66B))
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                        when (activeField) {
                            EntryActiveField.TITLE -> {
                                TemplatesAndRecentRow(
                                    templates = allTemplates,
                                    recentTransactions = allTransactions,
                                    accounts = accounts,
                                    categories = categories,
                                    onSelectTemplate = { tmpl ->
                                        description = tmpl.name
                                        selectedAccountId = tmpl.linkedAccountId
                                        if (tmpl.type != "TRANSFER") selectedCategoryName = tmpl.category
                                        type = tmpl.type
                                        amountExpression = tmpl.amount.toAmountExpressionString()
                                        justEvaluated = false
                                        advanceToNextStep(EntryActiveField.TITLE)
                                    },
                                    onSelectRecent = { tx ->
                                        description = tx.description.ifEmpty { tx.category }
                                        selectedAccountId = tx.linkedAccountId
                                        if (tx.type != "TRANSFER") selectedCategoryName = tx.category
                                        type = tx.type
                                        amountExpression = tx.amount.toAmountExpressionString()
                                        justEvaluated = false
                                        advanceToNextStep(EntryActiveField.TITLE)
                                    }
                                )
                            }

                            EntryActiveField.AMOUNT -> {
                                val hasOperator = hasBinaryOperator(amountExpression)
                                val showExpressionPanel = hasOperator || justEvaluated
                                if (showExpressionPanel) {
                                    val displayExpr = formatExpressionForDisplay(amountExpression)
                                    val resultText = when {
                                        isDivideByZero -> "= Cannot divide by 0"
                                        evaluatedAmount != null -> "= ${formatIndianCurrency(evaluatedAmount)}"
                                        else -> "= ₹0"
                                    }
                                    AmountExpressionPanel(
                                        expressionDisplay = displayExpr,
                                        resultText = resultText,
                                        isError = isDivideByZero
                                    )
                                }
                                AmountCalculatorKeypad(
                                    onDigit = { digit ->
                                        if (justEvaluated) {
                                            justEvaluated = false
                                            amountExpression = if (digit == "00") "0" else digit
                                        } else if (digit == "00") {
                                            val token = currentNumberToken(amountExpression)
                                            if (token.isEmpty()) {
                                                amountExpression = "0"
                                            } else if (token != "0") {
                                                amountExpression += "00"
                                            }
                                        } else {
                                            val token = currentNumberToken(amountExpression)
                                            if (token == "0") {
                                                if (digit != "0") {
                                                    amountExpression = amountExpression.dropLast(1) + digit
                                                }
                                            } else {
                                                amountExpression += digit
                                            }
                                        }
                                    },
                                    onDecimal = {
                                        if (justEvaluated) {
                                            justEvaluated = false
                                            amountExpression = "0."
                                        } else {
                                            val token = currentNumberToken(amountExpression)
                                            if (!token.contains(".")) {
                                                if (token.isEmpty()) {
                                                    amountExpression += "0."
                                                } else {
                                                    amountExpression += "."
                                                }
                                            }
                                        }
                                    },
                                    onOperator = { op ->
                                        val ops = setOf('+', '−', '×', '÷', '-', '*', '/')
                                        if (justEvaluated) {
                                            justEvaluated = false
                                            if (amountExpression.isNotEmpty()) {
                                                amountExpression += op
                                            } else {
                                                amountExpression = "0$op"
                                            }
                                        } else if (amountExpression.isNotEmpty()) {
                                            if (amountExpression.endsWith(".")) {
                                                amountExpression = amountExpression.dropLast(1)
                                            }
                                            if (amountExpression.isNotEmpty()) {
                                                if (amountExpression.last() in ops) {
                                                    amountExpression = amountExpression.dropLast(1) + op
                                                } else {
                                                    amountExpression += op
                                                }
                                            }
                                        }
                                    },
                                    onBackspace = {
                                        justEvaluated = false
                                        if (amountExpression.length > 1) {
                                            amountExpression = amountExpression.dropLast(1)
                                        } else {
                                            amountExpression = "0"
                                        }
                                    },
                                    onClear = {
                                        justEvaluated = false
                                        amountExpression = "0"
                                    },
                                    onEquals = {
                                        val res = evaluateAmountExpression(amountExpression)
                                        if (res is AmountEvalResult.Valid) {
                                            amountExpression = res.value.toPlainExpressionString()
                                            justEvaluated = true
                                        }
                                    }
                                )
                            }

                            EntryActiveField.ACCOUNT -> {
                                GroupedAccountSelectorContent(
                                    accounts = accounts,
                                    accountBalances = accountBalances,
                                    currencySim = currencySim,
                                    selectedAccountId = selectedAccountId,
                                    onAccountSelect = { acc ->
                                        selectedAccountId = acc.id
                                        advanceToNextStep(EntryActiveField.ACCOUNT)
                                    }
                                )
                            }

                            EntryActiveField.TO_ACCOUNT -> {
                                GroupedAccountSelectorContent(
                                    accounts = accounts,
                                    accountBalances = accountBalances,
                                    currencySim = currencySim,
                                    selectedAccountId = toAccountId,
                                    onAccountSelect = { acc ->
                                        toAccountId = acc.id
                                        advanceToNextStep(EntryActiveField.TO_ACCOUNT)
                                    }
                                )
                            }

                            EntryActiveField.CATEGORY -> {
                                CategoryGridSelectorContent(
                                    categories = categories,
                                    type = type,
                                    selectedCategoryName = selectedCategoryName,
                                    selectedSubCategoryName = selectedSubCategoryName,
                                    onSelectCategory = { parent, sub ->
                                        selectedCategoryName = parent
                                        selectedSubCategoryName = sub
                                        advanceToNextStep(EntryActiveField.CATEGORY)
                                    },
                                    onAddNewCategory = { parentId ->
                                        addCategoryParentId = parentId
                                        showAddCategorySheet = true
                                    }
                                )
                            }

                            EntryActiveField.DATE -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            timestamp = System.currentTimeMillis()
                                            advanceToNextStep(EntryActiveField.DATE)
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Text("Today", color = MaterialTheme.colorScheme.onSurface)
                                    }

                                    Button(
                                        onClick = {
                                            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                                            timestamp = cal.timeInMillis
                                            advanceToNextStep(EntryActiveField.DATE)
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Text("Yesterday", color = MaterialTheme.colorScheme.onSurface)
                                    }

                                    Button(
                                        onClick = {
                                            showDatePickerDialog = true
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF3A66B))
                                    ) {
                                        Text("Pick Date", color = Color.Black)
                                    }
                                }
                            }

                            EntryActiveField.BUDGET_BOOK -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    activeBudgetBooks.forEach { book ->
                                        val isSelected = book.id == selectedBudgetBookId
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                selectedBudgetBookId = book.id
                                                advanceToNextStep(EntryActiveField.BUDGET_BOOK)
                                            },
                                            label = { Text(book.name) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Color(0xFFF3A66B),
                                                selectedLabelColor = Color.Black
                                            )
                                        )
                                    }
                                }
                            }

                            EntryActiveField.RECURRING_FREQUENCY -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("DAILY", "WEEKLY", "MONTHLY", "YEARLY").forEach { freq ->
                                        FilterChip(
                                            selected = frequency == freq,
                                            onClick = {
                                                frequency = freq
                                                advanceToNextStep(EntryActiveField.RECURRING_FREQUENCY)
                                            },
                                            label = { Text(freq.lowercase().capitalize(Locale.US)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Color(0xFFF3A66B),
                                                selectedLabelColor = Color.Black
                                            )
                                        )
                                    }
                                }
                            }

                            EntryActiveField.RECURRING_INTERVAL -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(1, 2, 3, 6, 12).forEach { num ->
                                        FilterChip(
                                            selected = interval == num,
                                            onClick = {
                                                interval = num
                                                advanceToNextStep(EntryActiveField.RECURRING_INTERVAL)
                                            },
                                            label = { Text(num.toString()) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Color(0xFFF3A66B),
                                                selectedLabelColor = Color.Black
                                            )
                                        )
                                    }
                                }
                            }

                            EntryActiveField.RECURRING_DAY_OF_MONTH -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    (1..31).forEach { day ->
                                        FilterChip(
                                            selected = dayOfMonth == day,
                                            onClick = {
                                                dayOfMonth = day
                                                advanceToNextStep(EntryActiveField.RECURRING_DAY_OF_MONTH)
                                            },
                                            label = { Text(day.toString()) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Color(0xFFF3A66B),
                                                selectedLabelColor = Color.Black
                                            )
                                        )
                                    }
                                }
                            }

                            EntryActiveField.RECURRING_UNTIL -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = endDate == null,
                                        onClick = {
                                            endDate = null
                                            advanceToNextStep(EntryActiveField.RECURRING_UNTIL)
                                        },
                                        label = { Text("No end") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFF3A66B),
                                            selectedLabelColor = Color.Black
                                        )
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val cal = Calendar.getInstance().apply { add(Calendar.MONTH, 1) }
                                            endDate = cal.timeInMillis
                                            advanceToNextStep(EntryActiveField.RECURRING_UNTIL)
                                        },
                                        label = { Text("1 Month") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFF3A66B),
                                            selectedLabelColor = Color.Black
                                        )
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val cal = Calendar.getInstance().apply { add(Calendar.MONTH, 3) }
                                            endDate = cal.timeInMillis
                                            advanceToNextStep(EntryActiveField.RECURRING_UNTIL)
                                        },
                                        label = { Text("3 Months") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFF3A66B),
                                            selectedLabelColor = Color.Black
                                        )
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val cal = Calendar.getInstance().apply { add(Calendar.MONTH, 6) }
                                            endDate = cal.timeInMillis
                                            advanceToNextStep(EntryActiveField.RECURRING_UNTIL)
                                        },
                                        label = { Text("6 Months") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFF3A66B),
                                            selectedLabelColor = Color.Black
                                        )
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val cal = Calendar.getInstance().apply { add(Calendar.YEAR, 1) }
                                            endDate = cal.timeInMillis
                                            advanceToNextStep(EntryActiveField.RECURRING_UNTIL)
                                        },
                                        label = { Text("1 Year") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFF3A66B),
                                            selectedLabelColor = Color.Black
                                        )
                                    )
                                    FilterChip(
                                        selected = endDate != null,
                                        onClick = {
                                            showDatePickerDialog = true
                                        },
                                        label = { Text("Pick Date") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFF3A66B),
                                            selectedLabelColor = Color.Black
                                        )
                                    )
                                }
                            }

                            EntryActiveField.RECURRING_OCCURRENCES -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = occurrences == null,
                                        onClick = {
                                            occurrences = null
                                            advanceToNextStep(EntryActiveField.RECURRING_OCCURRENCES)
                                        },
                                        label = { Text("Optional") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFF3A66B),
                                            selectedLabelColor = Color.Black
                                        )
                                    )
                                    listOf(3, 6, 12, 24).forEach { count ->
                                        FilterChip(
                                            selected = occurrences == count,
                                            onClick = {
                                                occurrences = count
                                                advanceToNextStep(EntryActiveField.RECURRING_OCCURRENCES)
                                            },
                                            label = { Text("$count times") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Color(0xFFF3A66B),
                                                selectedLabelColor = Color.Black
                                            )
                                        )
                                    }
                                }
                            }

                            else -> {}
                        }
                    }
                }
            }

            EntryBottomActionBar(
                showNext = activeField != EntryActiveField.NONE &&
                        (activeField == EntryActiveField.AMOUNT || getFirstEmptyRequiredField() != EntryActiveField.NONE),
                isSaveEnabled = isEntryValid,
                onNextClick = { advanceToNextStep(activeField) },
                onSaveClick = {
                    val finalAmount = (amountEvalResult as? AmountEvalResult.Valid)?.value?.toDouble() ?: 0.0
                    if (isAmountValid && finalAmount > 0) {
                        val txCategory = if (type == "TRANSFER") "Transfer" else selectedCategoryName
                        val txSubCategory = if (type == "TRANSFER") null else selectedSubCategoryName
                        val txToAccountId = if (type == "TRANSFER") toAccountId else null
                        val ccPayment = if (type == "TRANSFER" && toAccount?.isCreditCard == true) {
                            isCreditCardPayment
                        } else {
                            false
                        }

                        val originalTx = initialTransaction
                        val existingRep = rep

                        if (isEditing && originalTx != null) {
                            val editedTx = originalTx.copy(
                                amount = finalAmount,
                                type = type,
                                category = txCategory,
                                subCategory = txSubCategory,
                                dateTime = timestamp,
                                linkedAccountId = selectedAccountId,
                                toAccountId = txToAccountId,
                                description = description,
                                linkedBudgetBookId = selectedBudgetBookId,
                                isCreditCardPayment = ccPayment,
                                note = note.ifBlank { null }
                            )

                            when {
                                existingRep != null && isRepeat -> {
                                    val updatedRep = existingRep.copy(
                                        amount = finalAmount,
                                        type = type,
                                        category = if (type == "TRANSFER") "" else selectedCategoryName,
                                        subCategory = txSubCategory,
                                        frequency = frequency,
                                        interval = interval,
                                        linkedAccountId = selectedAccountId,
                                        toAccountId = txToAccountId,
                                        linkedBudgetBookId = selectedBudgetBookId,
                                        description = description,
                                        endDate = endDate,
                                        occurrences = occurrences,
                                        dayOfWeek = dayOfWeek,
                                        dayOfMonth = dayOfMonth,
                                        reflectionTiming = reflectionTiming,
                                        linkedGiftCardId = if (linkedGiftCardId != -1L) linkedGiftCardId else null,
                                        isCreditCardPayment = ccPayment
                                    )
                                    viewModel.updateRecurringTransactionFromOccurrence(
                                        updatedTransaction = editedTx,
                                        updatedTemplate = updatedRep,
                                        deleteTemplate = false
                                    )
                                }

                                existingRep != null && !isRepeat -> {
                                    // Turning off recurrence for this occurrence:
                                    // keep other existing copies, detach this one, stop future generation.
                                    viewModel.updateRecurringTransactionFromOccurrence(
                                        updatedTransaction = editedTx.copy(
                                            repetitiveId = null,
                                            repetitiveOccurrenceDate = null,
                                            isGeneratedFromRecurrence = false
                                        ),
                                        updatedTemplate = existingRep,
                                        deleteTemplate = true
                                    )
                                }

                                isRepeat -> {
                                    // Converting an existing normal transaction into the first occurrence
                                    // of a recurring series. Do not backfill past occurrences.
                                    val template = RepetitiveTransaction(
                                        startDate = timestamp,
                                        amount = finalAmount,
                                        type = type,
                                        category = if (type == "TRANSFER") "" else selectedCategoryName,
                                        subCategory = txSubCategory,
                                        frequency = frequency,
                                        interval = interval,
                                        linkedAccountId = selectedAccountId,
                                        toAccountId = txToAccountId,
                                        linkedBudgetBookId = selectedBudgetBookId,
                                        description = description,
                                        endDate = endDate,
                                        occurrences = occurrences,
                                        dayOfWeek = dayOfWeek,
                                        dayOfMonth = dayOfMonth,
                                        reflectionTiming = reflectionTiming,
                                        linkedGiftCardId = if (linkedGiftCardId != -1L) linkedGiftCardId else null,
                                        isCreditCardPayment = ccPayment
                                    )
                                    viewModel.createRecurringFromExistingTransaction(
                                        transaction = editedTx,
                                        template = template
                                    )
                                }

                                else -> {
                                    viewModel.updateTransaction(editedTx)
                                }
                            }
                        } else if (isRepeat) {
                            viewModel.addRepetitiveTransaction(
                                startDateMs = timestamp,
                                amount = finalAmount,
                                type = type,
                                category = if (type == "TRANSFER") "" else selectedCategoryName,
                                frequency = frequency,
                                interval = interval,
                                accountId = selectedAccountId,
                                budgetBookId = selectedBudgetBookId,
                                description = description,
                                endDate = endDate,
                                occurrences = occurrences,
                                dayOfWeek = dayOfWeek,
                                dayOfMonth = dayOfMonth,
                                toAccountId = txToAccountId,
                                reflectionTiming = reflectionTiming,
                                subCategory = txSubCategory,
                                linkedGiftCardId = if (linkedGiftCardId != -1L) linkedGiftCardId else null,
                                isCreditCardPayment = ccPayment
                            )
                        } else {
                            viewModel.addTransaction(
                                amount = finalAmount,
                                type = type,
                                category = txCategory,
                                dateTimeMs = timestamp,
                                accountId = selectedAccountId,
                                budgetBookId = selectedBudgetBookId,
                                description = description,
                                toAccountId = txToAccountId,
                                subCategory = txSubCategory,
                                linkedGiftCardId = if (linkedGiftCardId != -1L) linkedGiftCardId else null,
                                isCreditCardPayment = ccPayment,
                                note = note.ifBlank { null }
                            )
                        }
                        onDismiss()
                    }
                }
            )
        }
    }

    if (showDatePickerDialog) {
        ComposeDatePickerDialog(
            onDismissRequest = { showDatePickerDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { dateMillis ->
                        if (activeField == EntryActiveField.RECURRING_UNTIL) {
                            endDate = dateMillis
                            advanceToNextStep(EntryActiveField.RECURRING_UNTIL)
                        } else {
                            val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
                            val timeCal = Calendar.getInstance().apply { timeInMillis = timestamp }
                            cal.set(Calendar.HOUR_OF_DAY, timeCal.get(Calendar.HOUR_OF_DAY))
                            cal.set(Calendar.MINUTE, timeCal.get(Calendar.MINUTE))

                            TimePickerDialog(context, { _, hh, mm ->
                                cal.set(Calendar.HOUR_OF_DAY, hh)
                                cal.set(Calendar.MINUTE, mm)
                                timestamp = cal.timeInMillis
                                advanceToNextStep(EntryActiveField.DATE)
                            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
                        }
                    }
                    showDatePickerDialog = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePickerDialog = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDeleteConfirmation && initialTransaction != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete Entry", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to permanently delete this transaction?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTransaction(initialTransaction)
                        showDeleteConfirmation = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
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
            currencySim = currencySim,
            initialTemplate = TransactionTemplate(
                name = description,
                amount = (amountEvalResult as? AmountEvalResult.Valid)?.value?.toDouble() ?: 0.0,
                type = type,
                category = selectedCategoryName,
                subCategory = selectedSubCategoryName,
                linkedAccountId = selectedAccountId,
                toAccountId = if (type == "TRANSFER") toAccountId else null,
                linkedBudgetBookId = selectedBudgetBookId,
                description = description
            )
        )
    }

    if (showLoadTemplatesSheet) {
        QuickTemplatesBottomSheet(
            templates = allTemplates,
            currencySim = currencySim,
            categories = categories,
            accounts = accounts,
            logInstantly = appSettings.logTemplatesInstantly,
            onLogInstantlyChange = { viewModel.updateLogTemplatesInstantly(it) },
            onDismiss = { showLoadTemplatesSheet = false },
            onTemplateSelected = { template ->
                showLoadTemplatesSheet = false
                if (appSettings.logTemplatesInstantly) {
                    viewModel.logTransactionFromTemplate(template)
                    onDismiss()
                } else {
                    val prefill = viewModel.getPrefillFromTemplate(template)
                    amountExpression = prefill.amount.toAmountExpressionString()
                    justEvaluated = false
                    type = prefill.type
                    selectedCategoryName = prefill.category
                    selectedSubCategoryName = prefill.subCategory
                    selectedAccountId = prefill.linkedAccountId
                    toAccountId = prefill.toAccountId ?: -1L
                    selectedBudgetBookId = prefill.linkedBudgetBookId
                    description = prefill.description
                    activeField = EntryActiveField.AMOUNT
                }
            },
            onNewTemplate = {
                showLoadTemplatesSheet = false
                showSaveTemplateSheet = true
            },
            onManageTemplates = {
                showLoadTemplatesSheet = false
            }
        )
    }

    // Add New Category Sheet
    if (showAddCategorySheet) {
        AddEditCategoryBottomSheet(
            onDismiss = {
                showAddCategorySheet = false
                addCategoryParentId = null
            },
            onConfirm = { name, catType, color, parentId, iconName ->
                if (isSavingCategory) return@AddEditCategoryBottomSheet

                val trimmed = name.trim()
                val reserved = setOf("Adjustment", "Transfer")
                if (trimmed.isEmpty() || reserved.any { it.equals(trimmed, ignoreCase = true) }) {
                    return@AddEditCategoryBottomSheet
                }
                val duplicate = categories.any { c ->
                    c.type == catType &&
                            c.parentId == parentId &&
                            c.name.equals(trimmed, ignoreCase = true)
                }
                if (duplicate) return@AddEditCategoryBottomSheet

                isSavingCategory = true
                viewModel.addCategory(
                    name = trimmed,
                    type = catType,
                    color = color,
                    parentId = parentId,
                    iconName = iconName
                ) {
                    isSavingCategory = false
                }

                val parentCat = parentId?.let { id -> categories.find { it.id == id } }
                selectedCategoryName = parentCat?.name ?: trimmed
                selectedSubCategoryName = if (parentId != null) trimmed else null

                showAddCategorySheet = false
                addCategoryParentId = null
                advanceToNextStep(EntryActiveField.CATEGORY)
            },
            categories = categories,
            initialType = type,
            initialParentId = addCategoryParentId,
            lockType = true
        )
    }
}