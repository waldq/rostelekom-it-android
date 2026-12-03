package dev.waldq.rostelekom.ui.home

import android.os.Build
import androidx.annotation.RequiresApi
import dev.waldq.rostelekom.models.AccountStatus
import dev.waldq.rostelekom.notifications.Reminder
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Состояние главного экрана: либо грузимся, либо показываем данные.
 */
sealed interface HomeUiState {

    data object SessionExpired : HomeUiState // Если не авторизован
    data class Error(val message: String) : HomeUiState // Иная ошибка
    data object Loading : HomeUiState

    data class NoAccounts(
        val greeting: String,
    ): HomeUiState

    /**
     * @property greeting приветствие целиком: «Добрый день, Владимир!».
     * @property balance баланс уже строкой: «1 250,00 ₽».
     * @property accountNumber номер лицевого счёта: «№ 7701 2345 6789».
     * @property status статус счёта.
     * @property transactions последние операции, новые первыми.
     */
    data class Content(
        val reminderText: String = "",
        val showDatePicker: Boolean,
        val showTimePicker: Boolean,
        val notificationDate: LocalDate?,
        val notificationTime: LocalTime?,
        val showDialog: Boolean,
        val depositeValue: String,
        val showDeposite: Boolean,
        val selectedItem: Int,
        val greeting: String,
        val balance: Double? = null,
        val accountNumber: String? = null,
        val status: AccountStatus? = null,
        val transactions: List<TransactionUi>,
        val reminders: List<Reminder> = emptyList(),
    ) : HomeUiState {

        val depositeAmount: Double
            get() = depositeValue?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
        val statusText = when (status) {
            null -> "Не существует"
            AccountStatus.ACTIVE -> "Активен"
            AccountStatus.BLOCKED -> "Заблокирован"
            AccountStatus.CLOSED -> "Закрыт"
        }
    }
}

/**
 * Одна строка в списке операций.
 *
 * @property amount сумма со знаком: «+500,00 ₽».
 * @property isIncome приход (зелёный) или расход (красный).
 */
data class TransactionUi(
    val id: String,
    val title: String,
    val date: String,
    val amount: String,
    val isIncome: Boolean,
){
    companion object {
        @RequiresApi(Build.VERSION_CODES.O)
        fun toRuDate(date: String): String {
            return ZonedDateTime.parse(date)
                .withZoneSameInstant(java.time.ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss", Locale("ru")))
        }
    }
}