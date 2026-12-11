package com.example.core.licensing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

/**
 * Future commercial subscription & licensing architecture for Souqi POS.
 *
 * Security & Product Principles:
 * 1. Current v1 release does NOT block or lock any feature or limit sales; enforcementPolicy.enforceLimit = false.
 * 2. Activation codes are NEVER hardcoded or stored in plain text in the APK.
 * 3. Codes are single-use, plan-bound, store+device-bound on activation, and stored as cryptographic hashes server-side.
 * 4. ShamCash transfer verification is manual by the system owner via the separate Web Admin Dashboard.
 * 5. Once activated, the app operates 100% offline with signed/cached local license state and periodic background validation when online.
 */
@Serializable
enum class SubscriptionPlanCode(
    val titleAr: String,
    val priceUsd: Double,
    val durationDays: Int?,
    val maxFreeSales: Int?
) {
    FREE_TRIAL_40(
        titleAr = "الباقة المجانية (40 عملية بيع)",
        priceUsd = 0.0,
        durationDays = null,
        maxFreeSales = 40
    ),
    MONTHLY_4_USD(
        titleAr = "اشتراك شهري (مبيعات غير محدودة)",
        priceUsd = 4.0,
        durationDays = 30,
        maxFreeSales = null
    ),
    ANNUAL_40_USD(
        titleAr = "اشتراك سنوي (مبيعات غير محدودة)",
        priceUsd = 40.0,
        durationDays = 365,
        maxFreeSales = null
    )
}

@Serializable
enum class LicenseStatus(val labelAr: String) {
    UNRESTRICTED_V1("نسخة مفتوحة (الإصدار الأول)"),
    TRIAL_ACTIVE("تجريبي فعال"),
    ACTIVE("اشتراك فعال"),
    GRACE_OFFLINE("فعال دون إنترنت"),
    EXPIRED("منتهي الصلاحية"),
    REVOKED("ملغى من الإدارة"),
    SUSPENDED("معلّق")
}

@Serializable
data class LicenseEnforcementPolicy(
    val enforceSalesLimit: Boolean = false,
    val freeSalesQuotaPerStore: Int = 40,
    val offlineGracePeriodDays: Int = 14
)

@Serializable
data class LicenseSnapshot(
    val storeId: String,
    val deviceId: String,
    val plan: SubscriptionPlanCode = SubscriptionPlanCode.FREE_TRIAL_40,
    val status: LicenseStatus = LicenseStatus.UNRESTRICTED_V1,
    val completedSalesCount: Int = 0,
    val freeSalesLimit: Int = 40,
    val activatedAt: Long? = null,
    val expiresAt: Long? = null,
    val lastServerSyncAt: Long? = null,
    val licenseTokenHash: String = "",
    val policy: LicenseEnforcementPolicy = LicenseEnforcementPolicy()
) {
    val canSellOffline: Boolean
        get() = !policy.enforceSalesLimit ||
            status == LicenseStatus.UNRESTRICTED_V1 ||
            status == LicenseStatus.ACTIVE ||
            status == LicenseStatus.GRACE_OFFLINE ||
            (status == LicenseStatus.TRIAL_ACTIVE && completedSalesCount < freeSalesLimit)
}

@Serializable
data class ActivationSubmission(
    val storeId: String,
    val storeName: String,
    val deviceId: String,
    val activationCode: String
)

sealed interface ActivationResult {
    data class Activated(val snapshot: LicenseSnapshot) : ActivationResult
    data class PendingRemoteBackend(val messageAr: String) : ActivationResult
    data class Rejected(val reasonAr: String) : ActivationResult
}

/**
 * Contract for the future secure Backend API (to be connected to the separate Owner Web Dashboard).
 * No admin credentials, signing secrets, or code-generation logic belong inside the Android APK.
 */
interface LicenseBackendGateway {
    val isBackendConnected: Boolean
    suspend fun submitActivationCode(submission: ActivationSubmission): ActivationResult
    suspend fun verifyLicensePeriodically(storeId: String, deviceId: String, tokenHash: String): Result<LicenseSnapshot>
}

interface LicenseManager {
    fun observeLicense(): Flow<LicenseSnapshot>
    suspend fun submitActivationCode(storeName: String, code: String): ActivationResult
    suspend fun refreshPeriodicValidationIfOnline(): Result<Unit>
}

class OfflineFirstLicenseBackendStub : LicenseBackendGateway {
    override val isBackendConnected: Boolean = false

    override suspend fun submitActivationCode(submission: ActivationSubmission): ActivationResult {
        if (submission.activationCode.isBlank()) {
            return ActivationResult.Rejected("يرجى إدخال كود التفعيل الصادر بعد تأكيد التحويل")
        }
        return ActivationResult.PendingRemoteBackend(
            "الخادم غير مربوط حالياً. سيتم التحقق من الكود وربطه بهذا المتجر والجهاز عند ربط API لوحة الإدارة. جميع وظائف الإصدار الحالي تعمل مجاناً دون قيود."
        )
    }

    override suspend fun verifyLicensePeriodically(
        storeId: String,
        deviceId: String,
        tokenHash: String
    ): Result<LicenseSnapshot> {
        return Result.success(
            LicenseSnapshot(
                storeId = storeId,
                deviceId = deviceId,
                status = LicenseStatus.UNRESTRICTED_V1
            )
        )
    }
}

/**
 * Future Web Admin Dashboard & Backend API specification contracts.
 * Kept strictly as pure data contracts for documentation & clean REST/gRPC integration later.
 */
object AdminDashboardApiContract {
    const val BASE_PATH = "/api/v1/admin"
    const val ENDPOINT_CUSTOMERS = "$BASE_PATH/customers"
    const val ENDPOINT_STORES = "$BASE_PATH/stores"
    const val ENDPOINT_PLANS = "$BASE_PATH/plans"
    const val ENDPOINT_SHAMCASH_TRANSFERS = "$BASE_PATH/transfers/shamcash"
    const val ENDPOINT_ISSUE_ACTIVATION_CODE = "$BASE_PATH/licenses/issue-code"
    const val ENDPOINT_REVOKE_LICENSE = "$BASE_PATH/licenses/revoke"
    const val ENDPOINT_REVENUE_STATS = "$BASE_PATH/analytics/revenue"
    const val ENDPOINT_DEVICE_ACTIVATE = "/api/v1/public/licenses/activate"
    const val ENDPOINT_DEVICE_VERIFY = "/api/v1/public/licenses/verify"

    @Serializable
    data class AdminStoreRecordDto(
        val storeId: String,
        val storeName: String,
        val ownerName: String,
        val ownerPhone: String,
        val boundDeviceId: String?,
        val activePlan: SubscriptionPlanCode,
        val status: LicenseStatus,
        val expiresAt: Long?
    )

    @Serializable
    data class ManualTransferRecordDto(
        val transferId: String,
        val storeId: String,
        val provider: String = "ShamCash",
        val referenceNumber: String,
        val amountUsd: Double,
        val planRequested: SubscriptionPlanCode,
        val verifiedByAdmin: Boolean,
        val verifiedAt: Long?
    )

    @Serializable
    data class ActivationCodeAuditDto(
        val codeId: String,
        val codeHashSha256: String,
        val plan: SubscriptionPlanCode,
        val issuedForStoreId: String?,
        val boundDeviceId: String?,
        val startsAt: Long?,
        val expiresAt: Long?,
        val isRedeemed: Boolean,
        val isRevoked: Boolean
    )

    @Serializable
    data class RevenueAnalyticsDto(
        val totalStores: Int,
        val activePaidSubscriptions: Int,
        val monthlyRecurringRevenueUsd: Double,
        val annualPlansRevenueUsd: Double,
        val expiringInSevenDaysCount: Int
    )
}

class LocalLicenseManager(
    private val storeId: String,
    private val deviceId: String,
    private val gateway: LicenseBackendGateway = OfflineFirstLicenseBackendStub()
) : LicenseManager {
    private val _state = MutableStateFlow(
        LicenseSnapshot(
            storeId = storeId,
            deviceId = deviceId,
            status = LicenseStatus.UNRESTRICTED_V1,
            policy = LicenseEnforcementPolicy(enforceSalesLimit = false)
        )
    )

    override fun observeLicense(): Flow<LicenseSnapshot> = _state.asStateFlow()

    override suspend fun submitActivationCode(storeName: String, code: String): ActivationResult {
        return gateway.submitActivationCode(
            ActivationSubmission(
                storeId = storeId,
                storeName = storeName,
                deviceId = deviceId,
                activationCode = code.trim()
            )
        )
    }

    override suspend fun refreshPeriodicValidationIfOnline(): Result<Unit> {
        if (!gateway.isBackendConnected) return Result.success(Unit)
        val cur = _state.value
        return gateway.verifyLicensePeriodically(cur.storeId, cur.deviceId, cur.licenseTokenHash)
            .map { updated -> _state.value = updated }
    }
}
