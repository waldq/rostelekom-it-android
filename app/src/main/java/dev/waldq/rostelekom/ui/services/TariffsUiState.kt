package dev.waldq.rostelekom.ui.services

import dev.waldq.rostelekom.models.PageDto
import dev.waldq.rostelekom.models.SubscriptionDto
import dev.waldq.rostelekom.models.TariffCategory
import dev.waldq.rostelekom.models.TariffDto

sealed class TariffsUiState {
    /**
     * 
     */
    data class Content(
        val showCurrentTariffDetails: Boolean = false,
        val pendingTariff: TariffDto? = null,
        val selectedCategory: TariffCategory,
        val tariffsByCategory: Map<TariffCategory, List<TariffDto>>,
        val subscriptionByCategory: Map<TariffCategory, Pair<TariffDto, String>>,
    ) : TariffsUiState()

    /**
     * @property message текст ошибки
     */
    data class Error(val message: String) : TariffsUiState()

    data object Loading : TariffsUiState()
}