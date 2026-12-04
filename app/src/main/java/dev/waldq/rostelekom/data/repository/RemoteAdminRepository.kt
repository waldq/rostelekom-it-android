package dev.waldq.rostelekom.data.repository

import dev.waldq.rostelekom.data.remote.safeApiCall
import dev.waldq.rostelekom.models.ChangeAccountStatusDto
import dev.waldq.rostelekom.models.CreateTariffDto
import dev.waldq.rostelekom.models.TariffCategory
import dev.waldq.rostelekom.models.UpdateTariffDto
import kotlin.uuid.Uuid

class RemoteAdminRepository(private val api: AdminApi) : AdminApi {
    override suspend fun getAdmins(page: Long, size: Int) =
        safeApiCall { api.getAdmins(page, size) }

    override suspend fun findUserByPhone(phone: String) =
        safeApiCall { api.findUserByPhone(phone) }

    override suspend fun grantAdmin(userId: String) =
        safeApiCall { api.grantAdmin(userId) }

    override suspend fun revokeAdmin(userId: String) =
        safeApiCall { api.revokeAdmin(userId) }

    override suspend fun getTariffs(category: TariffCategory?, page: Long, size: Int) =
        safeApiCall { api.getTariffs(category, page, size) }

    override suspend fun getTariff(id: String) =
        safeApiCall { api.getTariff(id) }

    override suspend fun createTariff(body: CreateTariffDto) =
        safeApiCall { api.createTariff(body) }

    override suspend fun updateTariff(id: String, body: UpdateTariffDto) =
        safeApiCall { api.updateTariff(id, body) }

    override suspend fun archiveTariff(id: Uuid) =
        safeApiCall { api.archiveTariff(id) }

    override suspend fun getSubscription(id: String) =
        safeApiCall { api.getSubscription(id) }

    override suspend fun cancelSubscription(id: Uuid, immediate: Boolean) =
        safeApiCall { api.cancelSubscription(id, immediate) }

    override suspend fun getAccount(id: String) =
        safeApiCall { api.getAccount(id) }

    override suspend fun changeAccountStatus(id: String, body: ChangeAccountStatusDto) =
        safeApiCall { api.changeAccountStatus(id, body) }

    override suspend fun confirmPayment(id: String) =
        safeApiCall { api.confirmPayment(id) }

    override suspend fun cancelPayment(id: String) =
        safeApiCall { api.cancelPayment(id) }
}
