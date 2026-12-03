package dev.waldq.rostelekom.models

import dev.waldq.rostelekom.models.serialization.Money
import kotlinx.serialization.Serializable

@Serializable
data class AdminUserDto(
    val id: String,
    val phone: String,
    val firstName: String? = null,
    val lastName: String? = null,
    val middleName: String? = null,
    val roles: Set<String>,
) {
    val isAdmin: Boolean
        get() = "ADMIN" in roles

    val isRoot: Boolean
        get() = "ROOT" in roles
}

@Serializable
data class CreateTariffDto(
    val name: String,
    val description: String,
    val category: TariffCategory,
    val price: Money,
    val billingPeriod: BillingPeriod,
)

@Serializable
data class UpdateTariffDto(
    val name: String? = null,
    val description: String? = null,
    val category: TariffCategory? = null,
    val price: Money? = null,
    val active: Boolean? = null,
)


@Serializable
data class ChangeAccountStatusDto(val accountStatus: AccountStatus)
