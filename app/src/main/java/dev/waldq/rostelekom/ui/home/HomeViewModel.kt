package dev.waldq.rostelekom.ui.home

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.waldq.rostelekom.data.repository.ApiException
import dev.waldq.rostelekom.data.repository.BillingApi
import dev.waldq.rostelekom.data.repository.UserApi
import dev.waldq.rostelekom.models.AccountStatus
import dev.waldq.rostelekom.models.CreatePaymentDto
import dev.waldq.rostelekom.models.PaymentStatus
import dev.waldq.rostelekom.models.TransactionType
import dev.waldq.rostelekom.notifications.getReminders
import dev.waldq.rostelekom.ui.home.TransactionUi.Companion.toRuDate
import dev.waldq.rostelekom.validation.allowInputPaymentAmount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import kotlin.uuid.Uuid

@RequiresApi(Build.VERSION_CODES.O)
class HomeViewModel(
    private val userRepository: UserApi,
    private val billingRepository: BillingApi,
    private val appContext: Context,
) : ViewModel() {
    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState = _uiState.asStateFlow() // снаружи только неизменяемое состояние

    private var key = UUID.randomUUID().toString()

    // данные грузим сразу при открытии экрана
    init {
        load()
    }

    private fun updateContent(block: (HomeUiState.Content) -> HomeUiState.Content) {
        _uiState.update { state ->
            if (state is HomeUiState.Content) block(state) else state
        }
    }

    // TODO пока репозиториев для профиля и счёта нет, данные захардкожены.
    //  Потом здесь будут запросы /api/users/me, /api/billing/accounts/me и .../transactions
    @RequiresApi(Build.VERSION_CODES.O)
    fun load() {
        viewModelScope.launch { refresh() }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    suspend fun refresh() {
        try {
            fillUiState()
        } catch (e: ApiException) {
            _uiState.value =
                if (e.statusCode == 401) HomeUiState.SessionExpired else HomeUiState.Error(e.message)
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private suspend fun fillUiState() {
        val user = userRepository.getProfile()
        val greeting = "Добрый день, ${user.firstName}"
        try {
            val account = userRepository.getMyAccount()
            val transactions = userRepository.getMyTransactions() // транзакции для отображения
            _uiState.value = HomeUiState.Content(
                reminders = getReminders(appContext),
                showDatePicker = false,
                showTimePicker = false,
                notificationDate = null,
                notificationTime = null,
                showDialog = false,
                depositeValue = "",
                showDeposite = false,
                selectedItem = 0,
                greeting = greeting,
                balance = account.balance.toDouble(),
                accountNumber = "№ ${account.number.chunked(4).joinToString(" ")}",
                status = account.status,
                transactions = transactions.content.map {
                    TransactionUi(
                        id = it.id,
                        title = it.type.title,
                        date = toRuDate(it.createdAt),
                        amount = it.amount.toPlainString(),
                        isIncome = it.type != TransactionType.CHARGE,
                    )
                }.take(3),
            )
        } catch (e: ApiException) {
            if (e.statusCode == 404) {   // у нового юзера счёта ещё нет, это не ошибка
                _uiState.value =
                    HomeUiState.NoAccounts(greeting = greeting)
            } else throw e
        }
    }

    fun createAccount() {
        viewModelScope.launch {
            val account = userRepository.openAccount()
            val current = _uiState.value
            if (current is HomeUiState.NoAccounts)
                _uiState.value = HomeUiState.Content(
                    showDatePicker = false,
                    showTimePicker = false,
                    notificationDate = null,
                    notificationTime = null,
                    showDialog = false,
                    depositeValue = "",
                    showDeposite = false,
                    selectedItem = 0,
                    greeting = current.greeting,
                    balance = account.balance.toDouble(),
                    accountNumber = "№ ${account.number.chunked(4).joinToString(" ")}",
                    status = AccountStatus.ACTIVE,
                    transactions = emptyList()
                )
        }
    }

    fun changeShowDialog() = updateContent { it.copy(showDialog = !it.showDialog) }
    fun changeShowDatePicker() = updateContent { it.copy(showDatePicker = !it.showDatePicker) }
    fun changeShowTimePicker() = updateContent { it.copy(showTimePicker = !it.showTimePicker) }

    fun changeDate(date: LocalDate) = updateContent {
        it.copy(notificationDate = date, showDatePicker = false)
    }

    fun changeTime(time: LocalTime) = updateContent {
        it.copy(notificationTime = time, showTimePicker = false)
    }

    fun clearReminderSelection() = updateContent {
        it.copy(notificationDate = null, notificationTime = null, showDatePicker = false,
            showTimePicker = false)
    }

    fun updateReminders() = updateContent {
        it.copy(reminders = getReminders(appContext))
    }

    fun reminderTextChange(reminderText: String) = updateContent {
        it.copy(reminderText = reminderText)
    }

    fun updateDepositValue(value: String){
        if (!allowInputPaymentAmount(value)) return
        val current = _uiState.value
        if (current is HomeUiState.Content)
            _uiState.value = current.copy(depositeValue = value)
    }

    @SuppressLint("SuspiciousIndentation")
    fun changeShowDeposit(){
        val current = _uiState.value
        if (current is HomeUiState.Content)
            _uiState.value = current.copy(showDeposite = !current.showDeposite);
    }

    fun createPayment(amount: String, onUrl: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val current = _uiState.value
                if (current is HomeUiState.Content) {
                    val last = billingRepository.getMyPayments().content.firstOrNull()
                    if (last != null && last.status == PaymentStatus.PENDING && last.amount.toDouble() == amount.toDouble()) {
                        last.confirmationUrl?.let(onUrl)
                    } else {
                        val payment = billingRepository.createPayment(
                            key = Uuid.random().toString(),
                            body = CreatePaymentDto(amount)
                        )
                        payment.confirmationUrl?.let(onUrl)
                    }
                }
            } catch (e: ApiException) {
                Log.e("Home", "createPayment: ${e.statusCode} ${e.message}")
            }
        }
    }
}
