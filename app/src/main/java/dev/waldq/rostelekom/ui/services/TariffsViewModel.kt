package dev.waldq.rostelekom.ui.services

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.waldq.rostelekom.data.repository.ApiException
import dev.waldq.rostelekom.data.repository.TariffsApi
import dev.waldq.rostelekom.models.CreateSubscriptionDto
import dev.waldq.rostelekom.models.SubscriptionStatus
import dev.waldq.rostelekom.models.SwitchTariffDto
import dev.waldq.rostelekom.models.TariffCategory
import dev.waldq.rostelekom.models.TariffDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.uuid.Uuid

class TariffsViewModel(
    val tariffsRepository: TariffsApi
) : ViewModel() {
    private val _uiState = MutableStateFlow<TariffsUiState>(TariffsUiState.Loading)
    val uiState = _uiState.asStateFlow()

    private fun updateContent(block: (TariffsUiState.Content) -> TariffsUiState.Content) {
        _uiState.update { state ->
            if (state is TariffsUiState.Content) block(state) else state
        }
    }

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            try {
                val tariffs = mutableMapOf<TariffCategory, List<TariffDto>>()
                TariffCategory.entries.forEach {
                    val pages = tariffsRepository.getTariffs(it)
                    tariffs[it] = pages.content
                }

                val subscriptionByCategory = mutableMapOf<TariffCategory, Triple<TariffDto, String, Uuid>>()
                val subscriptions = tariffsRepository.getMySubscriptions(page = 0, size = 3)
                subscriptions.content.forEach {
                    if (it.status == SubscriptionStatus.ACTIVE) {
                        subscriptionByCategory[it.tariffCategory] = Triple(
                            tariffsRepository.getTariff(it.tariffId.toString()),
                            it.nextChargeAt,
                            it.id
                        )
                    }
                }

                _uiState.value = TariffsUiState.Content(
                    selectedCategory = TariffCategory.INTERNET,
                    tariffsByCategory = tariffs.toMap(),
                    subscriptionByCategory = subscriptionByCategory.toMap(),
                )
            } catch (e: ApiException) {
                _uiState.value = TariffsUiState.Error(message = e.message)
            }
        }
    }

    fun changeSelectedCategory(category: TariffCategory) = updateContent {
        it.copy(selectedCategory = category)
    }


    fun switchTariff(newTariffId: Uuid, oldSubscriptionDto: Uuid) {
        viewModelScope.launch {
            try {
                val newSubscription = tariffsRepository.switchTariff(SwitchTariffDto(newTariffId), oldSubscriptionDto)
                val tariffOfNewSubscription = tariffsRepository.getTariff(newTariffId.toString())

                updateContent {
                    it.copy(
                        subscriptionByCategory = it.subscriptionByCategory
                                + (newSubscription.tariffCategory to Triple(tariffOfNewSubscription, newSubscription.nextChargeAt, newSubscription.id))
                    )
                }
            }
            catch (e: ApiException) {
                _uiState.value = TariffsUiState.Error(message = e.message)
            }
        }
    }

    fun subscribe(id: Uuid) {
        viewModelScope.launch {
            try {
                val newSubscription = tariffsRepository.subscribe(CreateSubscriptionDto(id))
                val tariffOfNewSubscription = tariffsRepository.getTariff(id.toString())

                updateContent {
                    it.copy(
                        subscriptionByCategory = it.subscriptionByCategory
                                + (newSubscription.tariffCategory to Triple(tariffOfNewSubscription, newSubscription.nextChargeAt, newSubscription.id))
                    )
                }
            }
            catch (e: ApiException) {
                _uiState.value = TariffsUiState.Error(message = e.message)
            }
        }
    }

    fun cancelSubscription(id: Uuid) {
        viewModelScope.launch {
            try {
                val canceledSubscription = tariffsRepository.cancelSubscription(id, true);

                updateContent {
                    it.copy(
                        subscriptionByCategory = it.subscriptionByCategory - canceledSubscription.tariffCategory
                    )
                }
            }
            catch (e: ApiException) {
                _uiState.value = TariffsUiState.Error(message = e.message)
            }
        }
    }

    fun changeShowCurrentTariffDetails() = updateContent {
        it.copy(showCurrentTariffDetails = !it.showCurrentTariffDetails)
    }

    fun changePendingTariff(tariff: TariffDto?) = updateContent {
        it.copy(pendingTariff = tariff)
    }
}