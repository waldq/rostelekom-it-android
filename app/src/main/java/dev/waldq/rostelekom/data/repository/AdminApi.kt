package dev.waldq.rostelekom.data.repository

import dev.waldq.rostelekom.models.AccountDto
import dev.waldq.rostelekom.models.AdminUserDto
import dev.waldq.rostelekom.models.ChangeAccountStatusDto
import dev.waldq.rostelekom.models.CreateTariffDto
import dev.waldq.rostelekom.models.PagedModel
import dev.waldq.rostelekom.models.PaymentDto
import dev.waldq.rostelekom.models.SubscriptionDto
import dev.waldq.rostelekom.models.TariffCategory
import dev.waldq.rostelekom.models.TariffDto
import dev.waldq.rostelekom.models.UpdateTariffDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import kotlin.uuid.Uuid

interface AdminApi {
    @GET("api/admin/admins")
    suspend fun getAdmins(
        @Query("page") page: Long,
        @Query("size") size: Int,
    ): PagedModel<AdminUserDto>

    @GET("api/admin/users/by-phone")
    suspend fun findUserByPhone(@Query("phone") phone: String): AdminUserDto

    @PUT("api/admin/{userId}")
    suspend fun grantAdmin(@Path("userId") userId: String)

    @DELETE("api/admin/{userId}")
    suspend fun revokeAdmin(@Path("userId") userId: String)

    @GET("api/services/tariffs/all")
    suspend fun getTariffs(
        @Query("category") category: TariffCategory?,
        @Query("page") page: Long,
        @Query("size") size: Int,
    ): PagedModel<TariffDto>

    @GET("api/services/tariffs/{id}")
    suspend fun getTariff(@Path("id") id: String): TariffDto

    @POST("api/services/tariffs")
    suspend fun createTariff(@Body body: CreateTariffDto): TariffDto

    @PATCH("api/services/tariffs/{id}")
    suspend fun updateTariff(@Path("id") id: String, @Body body: UpdateTariffDto): TariffDto

    @DELETE("api/services/tariffs/{id}")
    suspend fun archiveTariff(@Path("id") id: Uuid): TariffDto

    @GET("api/services/subscriptions/{id}")
    suspend fun getSubscription(@Path("id") id: String): SubscriptionDto

    @POST("api/services/subscriptions/{id}/cancel")
    suspend fun cancelSubscription(
        @Path("id") id: Uuid,
        @Query("immediate") immediate: Boolean,
    ): SubscriptionDto

    @GET("api/billing/accounts/{id}")
    suspend fun getAccount(@Path("id") id: String): AccountDto

    @PATCH("api/billing/accounts/{id}/status")
    suspend fun changeAccountStatus(
        @Path("id") id: String,
        @Body body: ChangeAccountStatusDto,
    ): AccountDto

    @POST("api/billing/payments/{id}/confirm")
    suspend fun confirmPayment(@Path("id") id: String): PaymentDto

    @POST("api/billing/payments/{id}/cancel")
    suspend fun cancelPayment(@Path("id") id: String): PaymentDto
}
