package dev.waldq.rostelekom.ui.admin

import androidx.compose.ui.graphics.Color
import dev.waldq.rostelekom.models.AccountDto
import dev.waldq.rostelekom.models.AccountStatus
import dev.waldq.rostelekom.models.AdminUserDto
import dev.waldq.rostelekom.models.BillingPeriod
import dev.waldq.rostelekom.models.PaymentDto
import dev.waldq.rostelekom.models.SubscriptionDto
import dev.waldq.rostelekom.models.TariffCategory
import dev.waldq.rostelekom.models.TariffDto
import dev.waldq.rostelekom.ui.theme.BalanceEnd
import dev.waldq.rostelekom.ui.theme.BlueCard
import dev.waldq.rostelekom.ui.theme.OrangeCard
import dev.waldq.rostelekom.ui.theme.PurpleCard
import kotlin.uuid.Uuid

enum class AdminSection(val title: String) {
    TARIFFS("Тарифы"),
    SUBSCRIPTIONS("Подписки"),
    ACCOUNTS("Счета"),
    PAYMENTS("Платежи"),
    ADMINS("Администраторы"),
}

enum class AdminAccess { CHECKING, ALLOWED, DENIED, ERROR }

data class AdminUiState(
    val access: AdminAccess = AdminAccess.CHECKING,
    val isRoot: Boolean = false,
    val section: AdminSection = AdminSection.TARIFFS,
    val tariffs: List<TariffDto> = emptyList(),
    val category: TariffCategory? = TariffCategory.MOBILE,
    val page: Long = 0,
    val totalPages: Long = 0,
    val editor: TariffForm? = null,
    val subscription: AdminLookup<SubscriptionDto> = AdminLookup(),
    val account: AdminLookup<AccountDto> = AdminLookup(),
    val payment: AdminLookup<PaymentDto> = AdminLookup(),
    val administrators: AdminUsersUiState = AdminUsersUiState(),
    val confirmation: AdminAction? = null,
    val isBusy: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

data class AdminUsersUiState(
    val phone: String = "",
    val foundUser: AdminUserDto? = null,
    val users: List<AdminUserDto> = emptyList(),
    val page: Long = 0,
    val totalPages: Long = 0,
    val loaded: Boolean = false,
)

data class AdminLookup<T>(val id: String = "", val result: T? = null) {
}

enum class TariffAccent(val label: String, val color: Color) {
    PURPLE("Фиолетовый", PurpleCard),
    BLUE("Синий", BlueCard),
    ORANGE("Оранжевый", OrangeCard),
}

data class TariffForm(
    val id: String? = null,
    val name: String = "",
    val price: String = "",
    val category: TariffCategory = TariffCategory.MOBILE,
    val period: BillingPeriod = BillingPeriod.MONTH,
    val description: String = "",
    val packageText: String = "",
    val features: String = "",
    val accent: TariffAccent = TariffAccent.PURPLE,
    private val sourceDescription: String? = null,
) {
    constructor(
        id: Uuid,
        name: String,
        price: String,
        category: TariffCategory,
        period: BillingPeriod,
        sourceDescription: String
    ) : this()

    fun featureLines(): List<String> = features.lineSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .toList()

    fun descriptionPayload(): String? {
        if (id != null) {
            val original = fromDescription(sourceDescription)
            if (description == original.description && packageText == original.packageText &&
                features == original.features && accent == original.accent
            ) {
                return null
            }
        }

        if (id != null && packageText.isBlank() && features.isBlank() && accent == TariffAccent.PURPLE) {
            return description.trim()
        }

        return buildList {
            add(description.trim())
            add("Пакет: ${packageText.trim()}")
            add("Возможности:")
            featureLines().forEach { add("- $it") }
            add("Цвет карточки: ${accent.label}")
        }.joinToString("\n").trim()
    }

    companion object {
        fun from(tariff: TariffDto): TariffForm = fromDescription(tariff.description).copy(
            id = tariff.id.toString(),
            name = tariff.name,
            price = tariff.price.toPlainString(),
            category = tariff.category,
            period = tariff.billingPeriod,
            sourceDescription = tariff.description,
        )

        private fun fromDescription(value: String?): TariffForm {
            val text = value.orEmpty()
            val lines = text.lines()
            val packageIndex = lines.indexOfFirst { it.startsWith("Пакет: ") }
            if (packageIndex < 0) return TariffForm(description = text)

            val details = lines.drop(packageIndex + 1)
            val color = details.firstOrNull { it.startsWith("Цвет карточки: ") }
                ?.removePrefix("Цвет карточки: ")
            return TariffForm(
                description = lines.take(packageIndex).joinToString("\n").trim(),
                packageText = listOf(lines[packageIndex].removePrefix("Пакет: "))
                    .plus(details.takeWhile { it != "Возможности:" && !it.startsWith("Цвет карточки: ") })
                    .joinToString(" ").trim(),
                features = details.dropWhile { it != "Возможности:" }.drop(1)
                    .takeWhile { !it.startsWith("Цвет карточки: ") }
                    .filter { it.startsWith("- ") }
                    .joinToString("\n") { it.removePrefix("- ").trim() },
                accent = TariffAccent.entries.firstOrNull { it.label == color } ?: TariffAccent.PURPLE,
            )
        }
    }
}

sealed interface AdminAction {
    data class SetTariffActive(val tariff: TariffDto, val active: Boolean) : AdminAction
    data class CancelSubscription(val subscription: SubscriptionDto, val immediate: Boolean) : AdminAction
    data class ChangeAccountStatus(val account: AccountDto, val status: AccountStatus) : AdminAction
    data class UpdatePayment(val id: String, val confirm: Boolean) : AdminAction
    data class SetAdminRole(val user: AdminUserDto, val grant: Boolean) : AdminAction
}
