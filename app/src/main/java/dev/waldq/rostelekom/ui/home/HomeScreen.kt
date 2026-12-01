package dev.waldq.rostelekom.ui.home

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.waldq.rostelekom.R
import dev.waldq.rostelekom.di.AppContainer
import dev.waldq.rostelekom.models.AccountStatus
import dev.waldq.rostelekom.notifications.Reminder
import dev.waldq.rostelekom.notifications.ScheduleResult
import dev.waldq.rostelekom.notifications.deleteReminder
import dev.waldq.rostelekom.notifications.getReminders
import dev.waldq.rostelekom.ui.components.AmountVisualTransformation
import dev.waldq.rostelekom.ui.components.createReminder
import dev.waldq.rostelekom.ui.theme.BalanceGradient
import dev.waldq.rostelekom.ui.theme.Green
import dev.waldq.rostelekom.ui.theme.RostelekomitandroidTheme
import dev.waldq.rostelekom.ui.theme.TransactionsCardColor
import dev.waldq.rostelekom.ui.theme.White
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeRoute(onSessionExpired: () -> Unit) {
    val context = LocalContext.current

    val viewModel: HomeViewModel = viewModel{ HomeViewModel(
        userRepository = AppContainer.userRepository,
        billingRepository = AppContainer.billingRepository,
        appContext = context.applicationContext,
    ) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }

    when (val state = uiState) {
        HomeUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Loading()
        }
        is HomeUiState.Content -> HomeScreen(
            content = state,
            onChangeShowDeposit = viewModel::changeShowDeposit,
            onChangeShowDialog = viewModel::changeShowDialog,
            onUpdateDepositValue = viewModel::updateDepositValue,
            onPay = { amount -> viewModel.createPayment(amount){ url ->
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                } catch (e: ActivityNotFoundException) {
                    Log.e("Home", "не могу открыть $url", e)
                }
            } },
            onChangeShowDatePicker = viewModel::changeShowDatePicker,
            onChangeShowTimePicker = viewModel::changeShowTimePicker,
            onChangeDate = viewModel::changeDate,
            onChangeTime = viewModel::changeTime,
            onClearReminderSelection = viewModel::clearReminderSelection,
            onUpdateReminders = viewModel::updateReminders,
            onReminderTextChange = viewModel::reminderTextChange

        )
        is HomeUiState.NoAccounts -> CreateAccount(state, viewModel::createAccount)
        is HomeUiState.SessionExpired -> LaunchedEffect(Unit) { onSessionExpired() }
        is HomeUiState.Error -> Text(state.message)   // TODO потом сделать нормальный экран
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("UseKtx", "QueryPermissionsNeeded")
@Composable
fun HomeScreen(
    content: HomeUiState.Content,
    onChangeShowDeposit: () -> Unit,
    onChangeShowDialog: () -> Unit,
    onUpdateDepositValue: (String) -> Unit,
    onPay: (String) -> Unit,
    onChangeShowDatePicker: () -> Unit,
    onChangeShowTimePicker: () -> Unit,
    onChangeDate: (LocalDate) -> Unit,
    onChangeTime: (LocalTime) -> Unit,
    onClearReminderSelection: () -> Unit,
    onUpdateReminders: () -> Unit,
    onReminderTextChange: (String) -> Unit,
    ) {
    val context = LocalContext.current
    
    Scaffold { innerPadding ->
        if (content.showDialog){
            AlertDialog(
                onDismissRequest = onChangeShowDialog, // Клик вне области или назад
                title = { Text("Создать уведомление") },
                text = {
                    ReminderManagementScreen(
                        content = content,
                        onChangeShowDatePicker = onChangeShowDatePicker,
                        onChangeShowTimePicker = onChangeShowTimePicker,
                        onChangeDate = onChangeDate,
                        onChangeTime = onChangeTime,
                        onUpdateReminders = onUpdateReminders,
                        onReminderTextChange = onReminderTextChange,
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val date = content.notificationDate
                            val time = content.notificationTime
                            val text = content.reminderText

                            if (date == null || time == null) {
                                Toast.makeText(
                                    context,
                                    "Выберите дату и время",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                // Проверяем разрешение на точные будильники
                                val alarmManager = context.getSystemService(
                                    Context.ALARM_SERVICE
                                ) as AlarmManager

                                if (
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                    !alarmManager.canScheduleExactAlarms()
                                ) {
                                    val intent = Intent(
                                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
                                    ).apply {
                                        data = "package:${context.packageName}".toUri()
                                    }

                                    context.startActivity(intent)
                                }

                                when (createReminder(context, date, time, text)) {

                                    ScheduleResult.SUCCESS -> {
                                        Toast.makeText(
                                            context,
                                            "Напоминание создано!",
                                            Toast.LENGTH_SHORT
                                        ).show()

                                        onUpdateReminders()
                                        onClearReminderSelection()
                                        onReminderTextChange("")
                                    }

                                    ScheduleResult.LIMIT_REACHED -> {
                                        Toast.makeText(
                                            context,
                                            "Максимум 3 напоминания!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }

                                    ScheduleResult.INVALID_DATE -> {
                                        Toast.makeText(
                                            context,
                                            "Выбранное время уже прошло",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }

                                    ScheduleResult.EXACT_ALARM_PERMISSION_REQUIRED -> {
                                        Toast.makeText(
                                            context,
                                            "Нет разрешения на точные будильники",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        }
                    ) {
                        Text(
                            if (getReminders(context).size < 3) {
                                "Создать напоминание"
                            } else {
                                "Лимит напоминаний достигнут"
                            }
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = onChangeShowDialog) { Text("Отмена") }
                }
            )
        }
        if (content.showDeposite) {
            ModalBottomSheet(
                onDismissRequest = onChangeShowDeposit,
            ) {
                Column(
                    modifier = Modifier
                        .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
                        .imePadding(), // чтобы клавиатура не закрывала кнопку
                ) {
                    Text(
                        text = "Пополнить баланс",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Деньги поступят на лицевой счёт сразу после подтверждения.",
                        modifier = Modifier.padding(top = 6.dp, bottom = 20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    OutlinedTextField(
                        value = content.depositeValue, //String.format(Locale("ru", "RU"), "%,.2f ₽", content.depositeValue),
                        onValueChange = onUpdateDepositValue,
                        visualTransformation = AmountVisualTransformation,
                        modifier = Modifier.fillMaxWidth(),
                        label = {Text("Сумма")},
                        suffix = { Text("₽") },
                        textStyle = MaterialTheme.typography.titleLarge,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )

                    Row(
                        modifier = Modifier.padding(top = 16.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(100.0 to "+100 ₽", 500.0 to "+500 ₽", 1000.0 to "+1 000 ₽").forEach { (value, label) ->
                            Button(
                                onClick = { onUpdateDepositValue((value + content.depositeAmount).toString()) }
                            ) {
                                Text(label)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onPay(content.depositeValue)
                            onUpdateDepositValue(("0.0"))
                            onChangeShowDeposit()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        enabled = content.depositeAmount > 1e-9,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    ) {
                        Text(if (content.depositeAmount > 1e-9) "Пополнить на ${content.depositeValue}" else "Введите сумму пополнения")
                    }
                }

            }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .padding(innerPadding),
            contentPadding = PaddingValues(13.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column {
                    Text(
                        text = "ЛИЧНЫЙ КАБИНЕТ",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.6.sp),
                    )
                    Text(
                        text = content.greeting,
                        modifier = Modifier.padding(top = 4.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.headlineLarge,
                    )
                }
            }

            item { BalanceCard(content) }

            item {
                Button(
                    onClick = onChangeShowDeposit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                ) {
                    Text("Пополнить баланс")
                }
            }

            item { TransactionsCard(content.transactions) }
        }

        Box(modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)) {
            Image(
                painter = painterResource(R.drawable.notification),
                contentDescription = "Фото календаря",
                modifier = Modifier
                    .align(Alignment.TopEnd)   // ← правый верхний угол
                    .size(48.dp)
                    .padding(top = 8.dp, end = 8.dp)
                    .clickable { onChangeShowDialog() },
                contentScale = ContentScale.Crop
            )
        }

    }
}

/**
 * Экран «У вас пока нет лицевого счёта». Показывается, когда бэк на запрос счёта ответил 404.
 * Состояния внутри нет, только вёрстка.
 *
 * @param onOpenAccount кнопка «Открыть счёт» (запрос `POST api/billing/accounts`).
 */
@Composable
fun NoAccountScreen(
    onOpenAccount: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(16.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp, // иначе Material подмешает в белый фиолетовый оттенок
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // квадрат со знаком рубля
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(20.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "₽",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                    )
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    text = "У вас пока нет лицевого счёта",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Откройте его, чтобы пополнять баланс и смотреть историю операций.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(24.dp))

                Button(
                    onClick = onOpenAccount,
                    modifier = Modifier.height(52.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                ) {
                    Text("Открыть счёт")
                }
            }
        }
    }
}

@Composable
fun CreateAccount(content: HomeUiState.NoAccounts, onCreateAccount: () -> Unit) {
   Scaffold() { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .padding(innerPadding),
            contentPadding = PaddingValues(13.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column {
                    Text(
                        text = "ЛИЧНЫЙ КАБИНЕТ",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.6.sp),
                    )
                    Text(
                        text = content.greeting,
                        modifier = Modifier.padding(top = 4.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.headlineLarge,
                    )
                }
            }
            item{ NoAccountScreen(onCreateAccount) }
        }
    }
}


@SuppressLint("UseKtx", "QueryPermissionsNeeded")
@Composable
private fun Loading(){
    val context = LocalContext.current
    var text = "Показать баланс"
    Button(onClick = {
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:*102#")
        }
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            text = "Установите приложение для набора номера"
        }
    }) {
        Text(text)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimePickerField(
    content: HomeUiState.Content,
    onChangeShowDatePicker: () -> Unit,
    onChangeShowTimePicker: () -> Unit,
    onChangeDate: (LocalDate) -> Unit,
    onChangeTime: (LocalTime) -> Unit,

){
    val futureSelectableDates = object : SelectableDates {

        override fun isSelectableDate(utcTimeMillis: Long): Boolean {
            val selectedDate = Instant.ofEpochMilli(utcTimeMillis)
                .atZone(ZoneOffset.UTC)
                .toLocalDate()

            return !selectedDate.isBefore(LocalDate.now())
        }

        override fun isSelectableYear(year: Int): Boolean {
            return year >= LocalDate.now().year
        }
    }
    var showDatePicker: Boolean = content.showDatePicker
    var showTimePicker: Boolean = content.showTimePicker
    val date: LocalDate? = content.notificationDate
    val time: LocalTime? = content.notificationTime

    val dateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
    val resultText = if (date != null && time != null) {
        LocalDateTime.of(date, time).format(dateTimeFormatter)
    } else {
        "Дата и время не выбраны"
    }

    Column(modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Выбрано: $resultText",
            style = MaterialTheme.typography.bodyLarge
        )

        Button(
            onClick = onChangeShowDatePicker,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (date == null) "Выбрать дату" else "Дата: $date")
        }

        Button(
            onClick = onChangeShowTimePicker,
            modifier = Modifier.fillMaxWidth(),
            enabled = date != null
        ) {
            Text(if (time == null) "Выбрать время" else "Время: $time")
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = date?.atStartOfDay(ZoneOffset.UTC)
                ?.toInstant()
                ?.toEpochMilli(),
            selectableDates = futureSelectableDates
        )

        DatePickerDialog(
            onDismissRequest = onChangeShowDatePicker,
            confirmButton = {
                TextButton(
                    onClick = {
                        // Преобразование миллисекунд в LocalDate
                        datePickerState.selectedDateMillis?.let { millis ->
                            onChangeDate(Instant.ofEpochMilli(millis)
                                .atZone(ZoneId.of("UTC"))
                                .toLocalDate())
                        }
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = onChangeShowDatePicker) {
                    Text("Отмена")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = time?.hour ?: 18,
            initialMinute = time?.minute ?: 0,
            is24Hour = true
        )

        var errorText by remember {
            mutableStateOf<String?>(null)
        }

        AlertDialog(
            onDismissRequest = onChangeShowTimePicker,
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = LocalTime.of(
                            timePickerState.hour,
                            timePickerState.minute
                        )

                        if (date == null) {
                            errorText = "Сначала выберите дату"
                            return@TextButton
                        }

                        val selectedDateTime = LocalDateTime.of(
                            date,
                            picked
                        )

                        if (selectedDateTime.isAfter(LocalDateTime.now())) {
                            errorText = null

                            // Вызываем только один раз
                            onChangeTime(picked)
                        } else {
                            errorText = "Выберите будущее время"
                        }
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = onChangeShowTimePicker) {
                    Text("Отмена")
                }
            },
            title = {
                Text("Выбор времени")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeInput(state = timePickerState)
                    errorText?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        )
    }
}


//fun CreateReminderButton(
//    content: HomeUiState.Content
//) {
//    val context = LocalContext.current
//
//    val reminderCount = getReminders(context).size
//
//    Button(
//        onClick = {
//            val date = content.notificationDate
//            val time = content.notificationTime
//
//            if (date == null || time == null) {
//                Toast.makeText(
//                    context,
//                    "Выберите дату и время",
//                    Toast.LENGTH_SHORT
//                ).show()
//
//                return@Button
//            }
//
//            // Проверяем разрешение на точные будильники
//            val alarmManager = context.getSystemService(
//                Context.ALARM_SERVICE
//            ) as AlarmManager
//
//            if (
//                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
//                !alarmManager.canScheduleExactAlarms()
//            ) {
//                val intent = Intent(
//                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
//                ).apply {
//                    data = "package:${context.packageName}".toUri()
//                }
//
//                context.startActivity(intent)
//                return@Button
//            }
//
//            when (createReminder(context, date, time)) {
//
//                ScheduleResult.SUCCESS -> {
//                    Toast.makeText(
//                        context,
//                        "Напоминание создано!",
//                        Toast.LENGTH_SHORT
//                    ).show()
//                }
//
//                ScheduleResult.LIMIT_REACHED -> {
//                    Toast.makeText(
//                        context,
//                        "Максимум 3 напоминания!",
//                        Toast.LENGTH_SHORT
//                    ).show()
//                }
//
//                ScheduleResult.INVALID_DATE -> {
//                    Toast.makeText(
//                        context,
//                        "Выбранное время уже прошло",
//                        Toast.LENGTH_SHORT
//                    ).show()
//                }
//
//                ScheduleResult.EXACT_ALARM_PERMISSION_REQUIRED -> {
//                    Toast.makeText(
//                        context,
//                        "Нет разрешения на точные будильники",
//                        Toast.LENGTH_SHORT
//                    ).show()
//                }
//            }
//        },
//        enabled = reminderCount < 3,
//        modifier = Modifier.fillMaxWidth()
//    ) {
//        Text(
//            if (reminderCount < 3) {
//                "Создать напоминание"
//            } else {
//                "Лимит напоминаний достигнут"
//            }
//        )
//    }
//}

@Composable
fun ReminderList(
    reminders: List<Reminder>,
    onDelete: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Мои напоминания",
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = "${reminders.size}/3",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (reminders.isEmpty()) {
            Text(
                text = "У вас пока нет напоминаний",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            reminders.forEach { reminder ->

                val dateTime = Instant
                    .ofEpochMilli(reminder.time)
                    .atZone(ZoneId.systemDefault())

                val formatted = dateTime.format(
                    DateTimeFormatter.ofPattern(
                        "dd.MM.yyyy · HH:mm",
                        Locale("ru")
                    )
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = reminder.text.ifBlank { "Напоминание" },
                                style = MaterialTheme.typography.titleMedium
                            )

                            Text(
                                text = formatted,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { onDelete(reminder.id) }
                        ) {
                            Text(
                                text = "✕",
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.clickable {
                                    onDelete(reminder.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun ReminderManagementScreen(
    content: HomeUiState.Content,
    onChangeShowDatePicker: () -> Unit,
    onChangeShowTimePicker: () -> Unit,
    onChangeDate: (LocalDate) -> Unit,
    onChangeTime: (LocalTime) -> Unit,
    onUpdateReminders: () -> Unit,
    onReminderTextChange: (String) -> Unit,
) {
    val context = LocalContext.current

    val reminders = content.reminders;
    val reminderText = content.reminderText

    Column(
        modifier = Modifier.fillMaxSize()
    ) {

        // Выбор даты и времени
        DateTimePickerField(
            content = content,
            onChangeShowDatePicker = onChangeShowDatePicker,
            onChangeShowTimePicker = onChangeShowTimePicker,
            onChangeDate = onChangeDate,
            onChangeTime = onChangeTime
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = reminderText,
            onValueChange = onReminderTextChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            label = {
                Text("Текст напоминания")
            },
            placeholder = {
                Text("Например: оплатить интернет")
            },
            minLines = 2,
            maxLines = 4
        )

        // Список напоминаний
        ReminderList(
            reminders = reminders,
            onDelete = { id ->
                deleteReminder(context, id)
                onUpdateReminders()

                Toast.makeText(
                    context,
                    "Напоминание удалено",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }
}


/**
 * Карточка баланса с градиентом: подпись и статус сверху, баланс, номер счёта.
 */
@Composable
private fun BalanceCard(content: HomeUiState.Content) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(BalanceGradient)
            .padding(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Текущий баланс",
                color = White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = content.statusText,
                modifier = Modifier
                    .background(White.copy(alpha = 0.16f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = White,
                style = MaterialTheme.typography.labelMedium,
            )
        }

        Text(
            text = String.format(Locale("ru", "RU"), "%,.2f ₽", content.balance),
            modifier = Modifier.padding(top = 12.dp, bottom = 16.dp),
            color = White,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 36.sp,
                lineHeight = 44.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
        )

        Text(
            text = "Лицевой счёт  ${content.accountNumber}",
            color = White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/**
 * Белая карточка «Последние операции». Если операций нет, внутри только надпись.
 */
@Composable
private fun TransactionsCard(transactions: List<TransactionUi>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = TransactionsCardColor,
        tonalElevation = 0.dp, // иначе Material подмешает в белый фиолетовый оттенок
        shadowElevation = 6.dp,
    ) {
        if (transactions.isEmpty()) {
            Text(
                text = "Операций пока нет",
                modifier = Modifier.padding(24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text(
                    text = "Последние операции",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                )
                transactions.forEachIndexed { index, transaction ->
                    if (index > 0) HorizontalDivider()
                    TransactionRow(transaction)
                }
            }
        }
    }
}

/**
 * Строка операции: иконка со знаком, название с датой и сумма. Приход зелёный, расход красный.
 */
@Composable
private fun TransactionRow(transaction: TransactionUi) {
    val accent = if (transaction.isIncome) Green else MaterialTheme.colorScheme.error

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(accent.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (transaction.isIncome) "+" else "−",
                color = accent,
                style = MaterialTheme.typography.titleLarge,
            )
        }

        Column(Modifier.weight(1f)) {
            Text(
                text = transaction.title,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            )
            Text(
                text = transaction.date,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Text(
            text = transaction.amount,
            color = accent,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
        )
    }
}

@Preview(showSystemUi = true, device = "spec:width=360dp,height=780dp")
@Composable
private fun HomeContentPreview() {
    RostelekomitandroidTheme {
        HomeScreen(
            content = HomeUiState.Content(
                showDatePicker = false,
                showTimePicker = false,
                notificationTime = null,
                notificationDate = null,
                showDialog = false,
                depositeValue = "0.0",
                showDeposite = false,
                selectedItem = 0,
                greeting = "Добрый день, Владимир!",
                balance = 6767.67,
                accountNumber = "№ 7701 2345 6789",
                status = AccountStatus.ACTIVE,
                transactions = listOf(
                    TransactionUi(
                        "1",
                        "Пополнение баланса",
                        "28 окт., 14:05",
                        "+500,00 ₽",
                        isIncome = true
                    ),
                    TransactionUi(
                        "2",
                        "Абонентская плата",
                        "25 окт., 00:00",
                        "−650,00 ₽",
                        isIncome = false
                    ),
                ),
            ),
            onChangeShowDeposit = {},
            onChangeShowDialog = {},
            onUpdateDepositValue = {},
            onPay = {},
            onChangeShowDatePicker = {},
            onChangeShowTimePicker = {},
            onChangeDate = {},
            onChangeTime = {},
            onClearReminderSelection = {},
            onUpdateReminders = {},
            onReminderTextChange = {}
        )
    }
}

@Preview(showSystemUi = true, device = "spec:width=360dp,height=780dp")
@Composable
private fun HomeContentWithAlertDialogPreview() {
    RostelekomitandroidTheme {
        HomeScreen(
            content = HomeUiState.Content(
                showDatePicker = false,
                showTimePicker = false,
                notificationTime = null,
                notificationDate = null,
                showDialog = true,
                depositeValue = "0.0",
                showDeposite = false,
                selectedItem = 0,
                greeting = "Добрый день, Владимир!",
                balance = 6767.67,
                accountNumber = "№ 7701 2345 6789",
                status = AccountStatus.ACTIVE,
                transactions = listOf(
                    TransactionUi(
                        "1",
                        "Пополнение баланса",
                        "28 окт., 14:05",
                        "+500,00 ₽",
                        isIncome = true
                    ),
                    TransactionUi(
                        "2",
                        "Абонентская плата",
                        "25 окт., 00:00",
                        "−650,00 ₽",
                        isIncome = false
                    ),
                ),
            ),
            onChangeShowDeposit = {},
            onChangeShowDialog = {},
            onUpdateDepositValue = {},
            onPay = {},
            onChangeShowDatePicker = {},
            onChangeShowTimePicker = {},
            onChangeDate = {},
            onChangeTime = {},
            onClearReminderSelection = {},
            onUpdateReminders = {},
            onReminderTextChange = {}
        )
    }
}

@Preview(showSystemUi = true, device = "spec:width=360dp,height=780dp")
@Composable
private fun HomeContentWithDepositePreview() {
    RostelekomitandroidTheme {
        HomeScreen(
            content = HomeUiState.Content(
                showDatePicker = false,
                showTimePicker = false,
                notificationTime = null,
                notificationDate = null,
                showDialog = false,
                depositeValue = "0.0",
                showDeposite = true,
                selectedItem = 0,
                greeting = "Добрый день, Владимир!",
                balance = 6767.67,
                accountNumber = "№ 7701 2345 6789",
                status = AccountStatus.ACTIVE,
                transactions = listOf(
                    TransactionUi(
                        "1",
                        "Пополнение баланса",
                        "28 окт., 14:05",
                        "+500,00 ₽",
                        isIncome = true
                    ),
                    TransactionUi(
                        "2",
                        "Абонентская плата",
                        "25 окт., 00:00",
                        "−650,00 ₽",
                        isIncome = false
                    ),
                ),
            ),
            onChangeShowDeposit = {},
            onChangeShowDialog = {},
            onUpdateDepositValue = {},
            onPay = {},
            onChangeShowDatePicker = {},
            onChangeShowTimePicker = {},
            onChangeDate = {},
            onChangeTime = {},
            onClearReminderSelection = {},
            onUpdateReminders = {},
            onReminderTextChange = {}
        )
    }
}