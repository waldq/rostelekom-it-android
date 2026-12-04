package dev.waldq.rostelekom.ui.services

import dev.waldq.rostelekom.models.TariffCategory
import dev.waldq.rostelekom.models.TariffDto
import kotlin.uuid.Uuid

sealed class TariffsUiState {
    /**
     * 
     */
    data class Content(
        val showCurrentTariffDetails: Boolean = false,
        val pendingTariff: TariffDto? = null,
        val selectedCategory: TariffCategory,
        val tariffsByCategory: Map<TariffCategory, List<TariffDto>>,
        val subscriptionByCategory: Map<TariffCategory, Triple<TariffDto, String, Uuid>>,
    ) : TariffsUiState()

    /**
     * @property message текст ошибки
     */
    data class Error(val message: String) : TariffsUiState()

    data object Loading : TariffsUiState()
}