package dev.waldq.rostelekom.ui.admin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

import dev.waldq.rostelekom.R
import dev.waldq.rostelekom.di.AppContainer
import dev.waldq.rostelekom.models.*
import dev.waldq.rostelekom.ui.components.PhoneVisualTransformation
import dev.waldq.rostelekom.ui.theme.Orange
import dev.waldq.rostelekom.ui.theme.Purple
import dev.waldq.rostelekom.ui.theme.RostelekomitandroidTheme

@Composable
fun AdminRoute(onBack: () -> Unit) {
    val claims by AppContainer.tokenStorage.accessTokenClaims.collectAsStateWithLifecycle(
        initialValue = null
    )
    val session = claims
    if (session == null || !session.canOpenAdmin) {
        AdminAccessScreen(
            checking = session == null,
            message = "Нет доступа к админ-панели.",
            onBack = onBack,
        )
        return
    }

    val viewModel: AdminViewModel = viewModel(key = "admin:${session.sub}:${session.isRoot}") {
        AdminViewModel(AppContainer.adminRepository, session.isRoot)
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.access == AdminAccess.ALLOWED) {
        val enabled = !state.isBusy
        AdminScreen(
            state = state,
            onBack = onBack,
            onSectionSelected = viewModel::selectSection,
            onConfirm = viewModel::confirmAction,
            onDismissConfirmation = viewModel::dismissConfirmation,
        ) {
            when (state.section) {
                AdminSection.TARIFFS -> {
                    val form = state.editor
                    if (form == null) {
                        TariffCatalog(
                            tariffs = state.tariffs,
                            category = state.category,
                            page = state.page,
                            totalPages = state.totalPages,
                            enabled = enabled,
                            showEmptyMessage = state.error == null,
                            onCategorySelected = viewModel::selectCategory,
                            onCreate = viewModel::newTariff,
                            onRefresh = viewModel::reloadTariffs,
                            onEdit = viewModel::editTariff,
                            onActiveChange = viewModel::askConfirmation,
                            onPageChange = viewModel::goToTariffPage,
                        )
                    } else {
                        TariffEditor(
                            form = form,
                            errors = state.fieldErrors,
                            enabled = enabled,
                            onFormChange = viewModel::updateEditor,
                            onSave = viewModel::saveTariff,
                            onCancel = viewModel::closeEditor,
                        )
                    }
                }

                AdminSection.SUBSCRIPTIONS -> SubscriptionAdminSection(
                    lookup = state.subscription,
                    enabled = enabled,
                    onIdChange = { viewModel.updateLookupId(AdminSection.SUBSCRIPTIONS, it) },
                    onLookup = viewModel::loadSubscription,
                    onCancel = viewModel::askConfirmation,
                )

                AdminSection.ACCOUNTS -> AccountAdminSection(
                    lookup = state.account,
                    enabled = enabled,
                    onIdChange = { viewModel.updateLookupId(AdminSection.ACCOUNTS, it) },
                    onLookup = viewModel::loadAccount,
                    onStatusChange = viewModel::askConfirmation,
                )

                AdminSection.PAYMENTS -> PaymentAdminSection(
                    lookup = state.payment,
                    enabled = enabled,
                    onIdChange = { viewModel.updateLookupId(AdminSection.PAYMENTS, it) },
                    onPaymentAction = viewModel::askToUpdatePayment,
                )

                AdminSection.ADMINS -> if (state.isRoot) {
                    AdministratorsSection(
                        administrators = state.administrators,
                        enabled = enabled,
                        onPhoneChange = viewModel::updateAdminPhone,
                        onLookup = viewModel::findAdminUser,
                        onPageChange = viewModel::loadAdminPage,
                        onRoleChange = viewModel::askConfirmation,
                    )
                } else {
                    Unit
                }
            }
        }
    } else {
        AdminAccessScreen(
            checking = state.access == AdminAccess.CHECKING,
            message = state.error ?: "Нет доступа к админ-панели.",
            onBack = onBack,
            onRetry = if (state.access == AdminAccess.ERROR) viewModel::checkAccess else null,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminTopBar(onBack: () -> Unit) {
    TopAppBar(
        title = { Text("Админ-панель", style = MaterialTheme.typography.headlineLarge) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Назад")
            }
        },
    )
}

@Composable
private fun AdminAccessScreen(
    checking: Boolean,
    message: String,
    onBack: () -> Unit,
    onRetry: (() -> Unit)? = null,
) {
    Scaffold(
        topBar = { AdminTopBar(onBack) },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (checking) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Проверяем доступ…")
            } else {
                Text(message, color = MaterialTheme.colorScheme.error)
                if (onRetry != null) {
                    Button(onClick = onRetry) { Text("Повторить") }
                }
            }
        }
    }
}

@Composable
private fun AdminScreen(
    state: AdminUiState,
    onBack: () -> Unit,
    onSectionSelected: (AdminSection) -> Unit,
    onConfirm: () -> Unit,
    onDismissConfirmation: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    LaunchedEffect(state.section, state.editor?.id, state.editor != null) {
        scroll.scrollTo(0)
    }

    Scaffold(
        topBar = { AdminTopBar(onBack) },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(scroll)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val sections = AdminSection.entries.filter { it != AdminSection.ADMINS || state.isRoot }
            AdminChoices(sections, state.section, !state.isBusy, { it.title }, onSectionSelected)
            if (state.isBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            state.notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

            content()
        }
    }

    state.confirmation?.let { action ->
        AlertDialog(
            onDismissRequest = onDismissConfirmation,
            title = { Text(action.title()) },
            text = { Text(action.description()) },
            confirmButton = {
                Button(onClick = onConfirm, enabled = !state.isBusy) {
                    Text("Подтвердить")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissConfirmation, enabled = !state.isBusy) {
                    Text("Назад")
                }
            },
        )
    }
}

@Composable
private fun TariffCatalog(
    tariffs: List<TariffDto>,
    category: TariffCategory?,
    page: Long,
    totalPages: Long,
    enabled: Boolean,
    showEmptyMessage: Boolean,
    onCategorySelected: (TariffCategory?) -> Unit,
    onCreate: () -> Unit,
    onRefresh: () -> Unit,
    onEdit: (String) -> Unit,
    onActiveChange: (AdminAction.SetTariffActive) -> Unit,
    onPageChange: (Long) -> Unit,
) {
    AdminChoices(
        choices = listOf(null) + TariffCategory.entries,
        selected = category,
        enabled = enabled,
        label = { it?.label() ?: "Все" },
        onSelect = onCategorySelected,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onCreate, enabled = enabled) { Text("Создать тариф") }
        TextButton(onClick = onRefresh, enabled = enabled) { Text("Обновить") }
    }

    if (tariffs.isEmpty() && enabled && showEmptyMessage) Text("Тарифов пока нет.")

    tariffs.forEach { tariff ->
        AdminCard {
            Text(tariff.name, style = MaterialTheme.typography.titleMedium)
            Text("${tariff.category.label()} · ${tariff.price.toPlainString()} ${tariff.currency} ${tariff.billingPeriod.label()}")
            Text(if (tariff.active) "Активен" else "В архиве")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onEdit(tariff.id.toString()) }, enabled = enabled) {
                    Text("Изменить")
                }
                TextButton(
                    onClick = {
                        onActiveChange(
                            AdminAction.SetTariffActive(
                                tariff,
                                !tariff.active
                            )
                        )
                    },
                    enabled = enabled,
                ) {
                    Text(if (tariff.active) "В архив" else "Восстановить")
                }
            }
        }
    }

    AdminPagination(page, totalPages, enabled, onPageChange)
}

@Composable
private fun AdminPagination(
    page: Long,
    totalPages: Long,
    enabled: Boolean,
    onPageChange: (Long) -> Unit,
) {
    if (totalPages <= 1) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = { onPageChange(page - 1) },
            enabled = enabled && page > 0
        ) { Text("Назад") }
        Text("${page + 1} из $totalPages")
        TextButton(
            onClick = { onPageChange(page + 1) },
            enabled = enabled && page + 1 < totalPages,
        ) { Text("Далее") }
    }
}

@Composable
private fun TariffEditor(
    form: TariffForm,
    errors: Map<String, String>,
    enabled: Boolean,
    onFormChange: (TariffForm) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Text(
        if (form.id == null) "Новый тариф" else "Изменение тарифа",
        style = MaterialTheme.typography.titleLarge
    )

    AdminField(
        form.name,
        { onFormChange(form.copy(name = it)) },
        "Название",
        enabled,
        errors["name"]
    )
    AdminField(
        form.price,
        { onFormChange(form.copy(price = it)) },
        "Цена, ₽",
        enabled,
        errors["price"],
        keyboardType = KeyboardType.Decimal,
    )
    Text("Категория")
    AdminChoices(TariffCategory.entries, form.category, enabled, { it.label() }) {
        onFormChange(form.copy(category = it))
    }
    Text("Период оплаты")
    AdminChoices(BillingPeriod.entries, form.period, enabled && form.id == null, { it.label() }) {
        onFormChange(form.copy(period = it))
    }
    AdminField(
        form.description, { onFormChange(form.copy(description = it)) },
        "Описание", enabled, errors["description"], singleLine = false,
    )
    AdminField(
        form.packageText, { onFormChange(form.copy(packageText = it)) },
        "Пакет", enabled, errors["package"],
    )
    AdminField(
        form.features, { onFormChange(form.copy(features = it)) },
        "Возможности (по одной на строку)", enabled, errors["features"], singleLine = false,
    )
    Text("Цвет карточки")
    AdminChoices(TariffAccent.entries, form.accent, enabled, { it.label }) {
        onFormChange(form.copy(accent = it))
    }

    TariffPreview(form)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onSave, enabled = enabled) { Text("Сохранить") }
        TextButton(onClick = onCancel, enabled = enabled) { Text("Отмена") }
    }
}

@Composable
private fun TariffPreview(form: TariffForm) {
    val color = when (form.accent) {
        TariffAccent.PURPLE -> Purple
        TariffAccent.BLUE -> Color(0xFF1463E0)
        TariffAccent.ORANGE -> Orange
    }
    Text("Предпросмотр", style = MaterialTheme.typography.titleSmall)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.14f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(form.category.label(), style = MaterialTheme.typography.labelMedium)
            Text(
                form.name.ifBlank { "Название тарифа" },
                style = MaterialTheme.typography.titleLarge
            )
            if (form.description.isNotBlank()) Text(form.description)
            if (form.packageText.isNotBlank()) Text(
                form.packageText,
                style = MaterialTheme.typography.titleMedium
            )
            form.featureLines().forEach { Text("• $it") }
            Text(
                "${form.price.trim().ifBlank { "0" }} ₽ ${form.period.label()}",
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun SubscriptionAdminSection(
    lookup: AdminLookup<SubscriptionDto>,
    enabled: Boolean,
    onIdChange: (String) -> Unit,
    onLookup: () -> Unit,
    onCancel: (AdminAction.CancelSubscription) -> Unit,
) {
    AdminField(
        lookup.id,
        onIdChange,
        "UUID подписки",
        enabled,
    )
    Button(onClick = onLookup, enabled = enabled && lookup.id.isNotBlank()) {
        Text("Найти подписку")
    }

    val subscription = lookup.result ?: return
    AdminCard {
        Text(subscription.tariffName, style = MaterialTheme.typography.titleMedium)
        Text("Абонент · ${subscription.userId}")
        Text(subscription.status.label())
        Text("${subscription.price.toPlainString()} ${subscription.currency} ${subscription.billingPeriod.label()}")
        subscription.nextChargeAt?.let { Text("Следующее списание · $it") }
        if (subscription.cancelAtPeriodEnd) Text("Отмена запланирована на конец периода.")
        if (subscription.status == SubscriptionStatus.ACTIVE && !subscription.cancelAtPeriodEnd) {
            OutlinedButton(
                onClick = {
                    onCancel(
                        AdminAction.CancelSubscription(
                            subscription,
                            immediate = false
                        )
                    )
                },
                enabled = enabled,
            ) { Text("Отменить в конце периода") }
        }
        if (subscription.status != SubscriptionStatus.CANCELED) {
            OutlinedButton(
                onClick = {
                    onCancel(
                        AdminAction.CancelSubscription(
                            subscription,
                            immediate = true
                        )
                    )
                },
                enabled = enabled,
            ) { Text("Отменить сейчас") }
        }
    }
}

@Composable
private fun AccountAdminSection(
    lookup: AdminLookup<AccountDto>,
    enabled: Boolean,
    onIdChange: (String) -> Unit,
    onLookup: () -> Unit,
    onStatusChange: (AdminAction.ChangeAccountStatus) -> Unit,
) {
    AdminField(lookup.id, onIdChange, "UUID счёта", enabled)
    Button(onClick = onLookup, enabled = enabled && lookup.id.isNotBlank()) {
        Text("Найти счёт")
    }

    val account = lookup.result ?: return
    AdminCard {
        Text("Счёт ${account.number}", style = MaterialTheme.typography.titleMedium)
        Text("Баланс · ${account.balance.toPlainString()} ${account.currency}")
        Text(account.status.label())
        if (account.status != AccountStatus.CLOSED) {
            val status =
                if (account.status == AccountStatus.ACTIVE) AccountStatus.BLOCKED else AccountStatus.ACTIVE
            OutlinedButton(
                onClick = { onStatusChange(AdminAction.ChangeAccountStatus(account, status)) },
                enabled = enabled,
            ) { Text(if (status == AccountStatus.BLOCKED) "Заблокировать" else "Разблокировать") }
            TextButton(
                onClick = {
                    onStatusChange(
                        AdminAction.ChangeAccountStatus(
                            account,
                            AccountStatus.CLOSED
                        )
                    )
                },
                enabled = enabled,
            ) { Text("Закрыть счёт", color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun PaymentAdminSection(
    lookup: AdminLookup<PaymentDto>,
    enabled: Boolean,
    onIdChange: (String) -> Unit,
    onPaymentAction: (Boolean) -> Unit,
) {
    val payment = lookup.result
    val canUpdatePayment = enabled && lookup.id.isNotBlank() &&
            (payment == null || payment.status == PaymentStatus.PENDING)

    AdminField(
        lookup.id,
        onIdChange,
        "UUID платежа",
        enabled,
    )
    Button(onClick = { onPaymentAction(true) }, enabled = canUpdatePayment) {
        Text("Подтвердить платёж")
    }
    OutlinedButton(onClick = { onPaymentAction(false) }, enabled = canUpdatePayment) {
        Text("Отменить платёж")
    }

    if (payment != null) {
        AdminCard {
            Text(payment.status.label(), style = MaterialTheme.typography.titleMedium)
            Text("${payment.amount} ${payment.currency}")
            Text("UUID · ${payment.id}")
        }
    }
}

@Composable
private fun AdministratorsSection(
    administrators: AdminUsersUiState,
    enabled: Boolean,
    onPhoneChange: (String) -> Unit,
    onLookup: () -> Unit,
    onPageChange: (Long) -> Unit,
    onRoleChange: (AdminAction.SetAdminRole) -> Unit,
) {
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = administrators.phone,
        onValueChange = onPhoneChange,
        enabled = enabled,
        label = { Text("Номер телефона") },
        placeholder = { Text("(999) 123-45-67") },
        prefix = { Text("+7 ") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        visualTransformation = PhoneVisualTransformation,
        shape = RoundedCornerShape(10.dp),
        singleLine = true,
    )
    Button(onClick = onLookup, enabled = enabled && administrators.phone.length == 10) {
        Text("Найти пользователя")
    }
    administrators.foundUser?.let { AdminUserCard(it, enabled, onRoleChange) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Список администраторов", style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { onPageChange(administrators.page) }, enabled = enabled) {
            Text("Обновить")
        }
    }
    if (administrators.loaded && administrators.users.isEmpty()) Text("Администраторов пока нет.")
    administrators.users.filterNot { it.id == administrators.foundUser?.id }.forEach { user ->
        AdminUserCard(user, enabled, onRoleChange)
    }
    AdminPagination(administrators.page, administrators.totalPages, enabled, onPageChange)
}

@Composable
private fun AdminUserCard(
    user: AdminUserDto,
    enabled: Boolean,
    onRoleChange: (AdminAction.SetAdminRole) -> Unit,
) {
    AdminCard {
        val name = user.displayName()
        Text(name.ifBlank { user.phone }, style = MaterialTheme.typography.titleMedium)
        if (name.isNotBlank()) Text(user.phone)
        Text(
            when {
                user.isRoot -> "Главный администратор"
                user.isAdmin -> "Администратор"
                else -> "Пользователь"
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!user.isRoot) {
            TextButton(
                onClick = { onRoleChange(AdminAction.SetAdminRole(user, grant = !user.isAdmin)) },
                enabled = enabled,
            ) {
                Text(if (user.isAdmin) "Снять роль администратора" else "Назначить администратором")
            }
        }
    }
}

private fun AdminUserDto.displayName(): String =
    listOfNotNull(lastName, firstName, middleName).filter(String::isNotBlank).joinToString(" ")

@Composable
private fun AdminField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    error: String? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        maxLines = if (singleLine) 1 else 5,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        isError = error != null,
        supportingText = if (error == null) null else {
            { Text(error) }
        },
    )
}

@Composable
private fun <T> AdminChoices(
    choices: List<T>,
    selected: T,
    enabled: Boolean,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        choices.forEach { choice ->
            FilterChip(
                selected = choice == selected,
                onClick = { onSelect(choice) },
                enabled = enabled,
                label = { Text(label(choice)) },
            )
        }
    }
}

@Composable
private fun AdminCard(content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            content()
        }
    }
}

private fun AdminAction.title(): String = when (this) {
    is AdminAction.SetTariffActive -> if (active) "Восстановить тариф?" else "Убрать тариф в архив?"
    is AdminAction.CancelSubscription -> if (immediate) "Отменить подписку сейчас?" else "Отменить подписку в конце периода?"
    is AdminAction.ChangeAccountStatus -> when (status) {
        AccountStatus.ACTIVE -> "Разблокировать счёт?"
        AccountStatus.BLOCKED -> "Заблокировать счёт?"
        AccountStatus.CLOSED -> "Закрыть счёт?"
    }

    is AdminAction.UpdatePayment -> if (confirm) "Подтвердить платёж вручную?" else "Отменить платёж?"
    is AdminAction.SetAdminRole -> if (grant) "Назначить администратором?" else "Снять роль администратора?"
}

private fun AdminAction.description(): String = when (this) {
    is AdminAction.SetTariffActive -> if (active) {
        "Тариф «${tariff.name}» снова появится в каталоге."
    } else {
        "Тариф «${tariff.name}» исчезнет из каталога. Его можно будет восстановить."
    }

    is AdminAction.CancelSubscription -> "${subscription.tariffName} · ${subscription.id}"
    is AdminAction.ChangeAccountStatus -> if (status == AccountStatus.CLOSED) {
        "Счёт ${account.number}. После закрытия изменить статус будет нельзя."
    } else {
        "Счёт ${account.number}."
    }

    is AdminAction.UpdatePayment -> "Платёж $id."
    is AdminAction.SetAdminRole -> user.displayName().ifBlank { user.phone }
}

private fun TariffCategory.label() = when (this) {
    TariffCategory.MOBILE -> "Мобильная связь"
    TariffCategory.INTERNET -> "Интернет"
    TariffCategory.TV -> "Телевидение"
}

private fun BillingPeriod.label() = when (this) {
    BillingPeriod.MONTH -> "в месяц"
    BillingPeriod.MINUTE -> "в минуту"
}

private fun AccountStatus.label() = when (this) {
    AccountStatus.ACTIVE -> "Активен"
    AccountStatus.BLOCKED -> "Заблокирован"
    AccountStatus.CLOSED -> "Закрыт"
}

private fun SubscriptionStatus.label() = when (this) {
    SubscriptionStatus.ACTIVE -> "Активна"
    SubscriptionStatus.SUSPENDED -> "Приостановлена"
    SubscriptionStatus.CANCELED -> "Отменена"
}

private fun PaymentStatus.label() = when (this) {
    PaymentStatus.PENDING -> "В ожидании оплаты"
    PaymentStatus.SUCCEEDED -> "Оплачен"
    PaymentStatus.CANCELED -> "Отменён"
    PaymentStatus.REFUND_REQUIRED -> "Требуется возврат"
}

@Preview(showSystemUi = true, device = "spec:width=360dp,height=780dp")
@Composable
private fun AdminScreenPreview() {
    RostelekomitandroidTheme {
        AdminScreen(
            state = AdminUiState(),
            onBack = {},
            onSectionSelected = {},
            onConfirm = {},
            onDismissConfirmation = {},
        ) {
            TariffCatalog(
                tariffs = emptyList(),
                category = TariffCategory.MOBILE,
                page = 0,
                totalPages = 0,
                enabled = true,
                showEmptyMessage = true,
                onCategorySelected = {},
                onCreate = {},
                onRefresh = {},
                onEdit = {},
                onActiveChange = {},
                onPageChange = {},
            )
        }
    }
}
