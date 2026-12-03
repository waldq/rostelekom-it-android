package dev.waldq.rostelekom.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import dev.waldq.rostelekom.data.repository.AdminApi
import dev.waldq.rostelekom.data.repository.ApiException
import dev.waldq.rostelekom.models.ChangeAccountStatusDto
import dev.waldq.rostelekom.models.CreateTariffDto
import dev.waldq.rostelekom.models.TariffCategory
import dev.waldq.rostelekom.models.UpdateTariffDto

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: AdminApi,
    isRoot: Boolean,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AdminUiState(isRoot = isRoot))
    val uiState = _uiState.asStateFlow()

    init {
        checkAccess()
    }

    fun checkAccess() = request(requireAccess = false) {
        _uiState.update { it.copy(access = AdminAccess.CHECKING) }
        try {
            repository.getAdmins(page = 0, size = 1)
        } catch (e: ApiException) {
            val access = if (e.statusCode == 401 || e.statusCode == 403) AdminAccess.DENIED else AdminAccess.ERROR
            _uiState.update { it.copy(access = access) }
            throw e
        }
        _uiState.update { it.copy(access = AdminAccess.ALLOWED) }
        loadTariffs(0)
    }

    fun selectSection(section: AdminSection) {
        val state = _uiState.value
        if (state.isBusy || (section == AdminSection.ADMINS && !state.isRoot)) return
        _uiState.update { it.copy(section = section, error = null, notice = null) }
        if (section == AdminSection.ADMINS && !state.administrators.loaded) loadAdminPage(0)
    }

    fun selectCategory(category: TariffCategory?) = request {
        _uiState.update { it.copy(category = category, page = 0, totalPages = 0, tariffs = emptyList()) }
        loadTariffs(0)
    }

    fun reloadTariffs() = goToTariffPage(_uiState.value.page)

    fun goToTariffPage(page: Long) = request {
        loadTariffs(page)
    }

    private suspend fun loadTariffs(page: Long) {
        val category = _uiState.value.category
        var result = repository.getTariffs(category, page.coerceAtLeast(0), TARIFFS_PAGE_SIZE)
        val lastPage = (result.page.totalPages - 1).coerceAtLeast(0)
        if (result.page.number > lastPage) {
            result = repository.getTariffs(category, lastPage, TARIFFS_PAGE_SIZE)
        }
        _uiState.update {
            it.copy(tariffs = result.content, page = result.page.number, totalPages = result.page.totalPages)
        }
    }

    fun newTariff() {
        if (_uiState.value.isBusy) return
        _uiState.update {
            it.copy(
                editor = TariffForm(category = it.category ?: TariffCategory.MOBILE),
                error = null,
                notice = null,
                fieldErrors = emptyMap(),
            )
        }
    }

    fun editTariff(id: String) = request {
        val tariff = repository.getTariff(id)
        _uiState.update { it.copy(editor = TariffForm.from(tariff), fieldErrors = emptyMap()) }
    }

    fun updateEditor(form: TariffForm) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(editor = form, fieldErrors = emptyMap(), error = null) }
    }

    fun closeEditor() {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(editor = null, fieldErrors = emptyMap(), error = null) }
    }

    fun saveTariff() {
        val state = _uiState.value
        val form = state.editor ?: return
        if (state.isBusy) return

        val name = form.name.trim()
        val rawPrice = form.price.trim()
        val price = rawPrice.replace(',', '.').toBigDecimalOrNull()
        val description = form.descriptionPayload()
        val errors = buildMap {
            if (name.length !in 1..100) put("name", "Введите название до 100 символов.")
            if (!PRICE_PATTERN.matches(rawPrice) || price == null || price.signum() <= 0) {
                put("price", "Введите цену больше нуля. Допустимо до двух знаков после запятой.")
            }
            if (form.id == null && form.packageText.isBlank()) put("package", "Укажите пакет тарифа.")
            if (form.id == null && form.featureLines().isEmpty()) put("features", "Добавьте хотя бы одну возможность.")
            if ((description?.length ?: 0) > 500) {
                put("description", "Описание вместе с пакетом и возможностями ограничено 500 символами.")
            }
        }
        if (errors.isNotEmpty() || price == null) {
            _uiState.update { it.copy(fieldErrors = errors, error = null) }
            return
        }

        request {
            val saved = if (form.id == null) {
                repository.createTariff(CreateTariffDto(name, description.orEmpty(), form.category, price, form.period))
            } else {
                repository.updateTariff(
                    form.id,
                    UpdateTariffDto(name = name, description = description, category = form.category, price = price),
                )
            }
            _uiState.update { current ->
                val tariffs = current.tariffs.mapNotNull { tariff ->
                    when {
                        tariff.id != saved.id -> tariff
                        current.category == null || current.category == saved.category -> saved
                        else -> null
                    }
                }
                current.copy(
                    tariffs = tariffs,
                    editor = null,
                    fieldErrors = emptyMap(),
                    notice = if (form.id == null) "Тариф создан." else "Тариф обновлён.",
                )
            }
            loadTariffs(if (form.id == null) 0 else state.page)
        }
    }

    fun updateLookupId(section: AdminSection, id: String) {
        if (_uiState.value.isBusy) return
        _uiState.update { state ->
            val updated = when (section) {
                AdminSection.SUBSCRIPTIONS -> state.copy(subscription = AdminLookup(id))
                AdminSection.ACCOUNTS -> state.copy(account = AdminLookup(id))
                AdminSection.PAYMENTS -> state.copy(payment = AdminLookup(id))
                AdminSection.TARIFFS, AdminSection.ADMINS -> state
            }
            updated.copy(error = null, notice = null)
        }
    }

    fun updateAdminPhone(input: String) {
        if (_uiState.value.isBusy || !_uiState.value.isRoot) return
        val digits = input.filter { it in '0'..'9' }
        val phone = if (digits.length == 11 && digits.first() in "78") digits.drop(1) else digits.take(10)
        _uiState.update {
            it.copy(administrators = it.administrators.copy(phone = phone, foundUser = null), error = null, notice = null)
        }
    }

    fun findAdminUser() = request {
        val state = _uiState.value
        if (!state.isRoot) return@request
        val phone = state.administrators.phone
        if (phone.length != 10) return@request
        _uiState.update { it.copy(administrators = it.administrators.copy(foundUser = null)) }
        val user = repository.findUserByPhone("+7$phone")
        _uiState.update { it.copy(administrators = it.administrators.copy(foundUser = user)) }
    }

    fun loadAdminPage(page: Long) = request {
        if (_uiState.value.isRoot) loadAdmins(page)
    }

    private suspend fun loadAdmins(page: Long) {
        var result = repository.getAdmins(page.coerceAtLeast(0), ADMINS_PAGE_SIZE)
        val lastPage = (result.page.totalPages - 1).coerceAtLeast(0)
        if (result.page.number > lastPage) {
            result = repository.getAdmins(lastPage, ADMINS_PAGE_SIZE)
        }
        _uiState.update {
            it.copy(
                administrators = it.administrators.copy(
                    users = result.content,
                    page = result.page.number,
                    totalPages = result.page.totalPages,
                    loaded = true,
                ),
            )
        }
    }

    fun loadSubscription() = request {
        val id = checkedUuid(_uiState.value.subscription.id)
        val subscription = repository.getSubscription(id)
        _uiState.update { it.copy(subscription = AdminLookup(id, subscription)) }
    }

    fun loadAccount() = request {
        val id = checkedUuid(_uiState.value.account.id)
        val account = repository.getAccount(id)
        _uiState.update { it.copy(account = AdminLookup(id, account)) }
    }

    fun askToUpdatePayment(confirm: Boolean) {
        if (_uiState.value.isBusy) return
        val id = _uiState.value.payment.id.trim()
        if (!UUID_PATTERN.matches(id)) {
            _uiState.update { it.copy(error = "Введите корректный UUID платежа.", notice = null) }
            return
        }
        askConfirmation(AdminAction.UpdatePayment(id, confirm))
    }

    fun askConfirmation(action: AdminAction) {
        val state = _uiState.value
        if (state.isBusy || state.access != AdminAccess.ALLOWED) return
        if (action is AdminAction.SetAdminRole && (!state.isRoot || action.user.isRoot)) return
        _uiState.update { it.copy(confirmation = action, error = null, notice = null) }
    }

    fun dismissConfirmation() {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(confirmation = null) }
    }

    fun confirmAction() {
        val action = _uiState.value.confirmation ?: return
        request {
            _uiState.update { it.copy(confirmation = null) }
            when (action) {
                is AdminAction.SetTariffActive -> {
                    val tariff = if (action.active) {
                        repository.updateTariff(action.tariff.id.toString(), UpdateTariffDto(active = true))
                    } else {
                        repository.archiveTariff(action.tariff.id)
                    }
                    _uiState.update { state ->
                        state.copy(
                            tariffs = state.tariffs.map { if (it.id == tariff.id) tariff else it },
                            notice = if (tariff.active) "Тариф восстановлен." else "Тариф перемещён в архив.",
                        )
                    }
                    loadTariffs(_uiState.value.page)
                }
                is AdminAction.CancelSubscription -> {
                    val subscription = repository.cancelSubscription(action.subscription.id, action.immediate)
                    _uiState.update { it.copy(subscription = AdminLookup(subscription.id.toString(), subscription)) }
                }
                is AdminAction.ChangeAccountStatus -> {
                    val account = repository.changeAccountStatus(action.account.id, ChangeAccountStatusDto(action.status))
                    _uiState.update { it.copy(account = AdminLookup(account.id, account), notice = "Статус счёта обновлён.") }
                }
                is AdminAction.UpdatePayment -> {
                    val payment = if (action.confirm) {
                        repository.confirmPayment(action.id)
                    } else {
                        repository.cancelPayment(action.id)
                    }
                    _uiState.update { it.copy(payment = AdminLookup(payment.id, payment)) }
                }
                is AdminAction.SetAdminRole -> changeAdminRole(action)
            }
        }
    }

    private suspend fun changeAdminRole(action: AdminAction.SetAdminRole) {
        val state = _uiState.value
        val user = action.user
        if (!state.isRoot || user.isRoot) return
        if (action.grant) repository.grantAdmin(user.id) else repository.revokeAdmin(user.id)
        _uiState.update {
            val administrators = it.administrators
            val updated = user.copy(roles = if (action.grant) user.roles + "ADMIN" else user.roles - "ADMIN")
            it.copy(
                administrators = administrators.copy(
                    foundUser = if (administrators.foundUser?.id == user.id) updated else administrators.foundUser,
                    users = if (action.grant) administrators.users else administrators.users.filterNot { entry -> entry.id == user.id },
                ),
                notice = if (action.grant) "Роль администратора выдана." else "Роль администратора снята.",
            )
        }
        loadAdmins(state.administrators.page)
    }

    private fun request(requireAccess: Boolean = true, block: suspend () -> Unit) {
        val state = _uiState.value
        if (state.isBusy || (requireAccess && state.access != AdminAccess.ALLOWED)) return
        _uiState.update { it.copy(isBusy = true, error = null, notice = null, fieldErrors = emptyMap()) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: ApiException) {
                val message = when (e.statusCode) {
                    401 -> "Сессия истекла. Войди в приложение заново."
                    403 -> "Недостаточно прав для этой операции."
                    else -> e.message
                }
                _uiState.update { it.copy(error = message, fieldErrors = e.fieldErrors) }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun checkedUuid(value: String): String {
        val id = value.trim()
        if (!UUID_PATTERN.matches(id)) throw ApiException(0, "Введите корректный UUID.")
        return id
    }

    private companion object {
        const val ADMINS_PAGE_SIZE = 20
        const val TARIFFS_PAGE_SIZE = 20
        val UUID_PATTERN = Regex("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
        val PRICE_PATTERN = Regex("[0-9]{1,17}(?:[.,][0-9]{1,2})?")
    }
}
