package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val role: String = "user",
    val accountStatus: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "",
    val commissionPercent: Double = 5.0,
    val quarterlyPriceBdt: Long = 200L,
    val quarterlyDurationDays: Long = 90L,
    val lifetimePriceBdt: Long = 799L,
    val nagadPrimary: String = "+8801300530335",
    val nagadSecondary: String = "+8801408283592",
    val upayNumber: String = "+8801300530335",
    val rocketNumber: String = "",
    val rocketEnabled: Boolean = false,
    val bkashNumber: String = "",
    val bkashEnabled: Boolean = false,
    val membershipInstructions: String = "Send Money to an active Nagad or Upay number below, then submit your sender number and exact Transaction ID for manual Admin verification.",
    val purchaseInstructions: String = "Send Money matching the exact app price to an active receiving number below. Your download entitlement unlocks after Admin verifies your Transaction ID.",
    val allowedFormats: List<String> = DEFAULT_ALLOWED_FORMATS,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        val DEFAULT_ALLOWED_FORMATS = listOf(
            ".apk", ".aab",
            ".exe", ".msi", ".msix", ".zip",
            ".dmg", ".pkg",
            ".AppImage", ".deb", ".rpm", ".flatpak", ".tar.gz", ".tar.xz",
            ".ipa",
            ".pdf", ".txt", ".json"
        )
    }
}

@Keep
@IgnoreExtraProperties
data class DeveloperSubscription(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val planType: String = "none",
    val status: String = "inactive",
    val pricePaidBdt: Double = 0.0,
    val lifetimeMember: Boolean = false,
    val githubUsername: String? = null,
    val startedAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasActiveAccess(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (status != "active") return false
        if (lifetimeMember) return true
        val exp = expiresAt?.toDate()?.time ?: return false
        return exp > nowMillis
    }

    fun isExpiredNow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (lifetimeMember) return false
        if (status == "expired") return true
        val exp = expiresAt?.toDate()?.time ?: return false
        return status == "active" && exp <= nowMillis
    }
}

@Keep
@IgnoreExtraProperties
data class MembershipPaymentRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userDisplayName: String = "",
    val userEmail: String = "",
    val planType: String = "quarterly",
    val amountBdt: Double = 200.0,
    val paymentMethod: String = "nagad",
    val recipientNumber: String = "",
    val senderNumber: String = "",
    val transactionId: String = "",
    val proofNote: String? = null,
    val status: String = "pending",
    val adminNotes: String? = null,
    val reviewedBy: String? = null,
    val reviewedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppBuild(
    val platform: String = "android",
    val versionName: String = "1.0.0",
    val versionCode: Long = 1L,
    val architecture: String = "arm64-v8a",
    val packageFormat: String = ".apk",
    val fileClassification: String = "installable_app",
    val fileSizeMb: Double = 0.0,
    val minOsVersion: String = "Android 8.0+",
    val sha256Hash: String = "",
    val scanStatus: String = "verified",
    val originalFilename: String = "",
    val downloadUrl: String = "",
    val releaseTag: String = ""
)

@Keep
@IgnoreExtraProperties
data class ApplicationListing(
    @DocumentId val id: String = "",
    val developerId: String = "",
    val developerName: String = "",
    val developerUsername: String = "",
    val name: String = "",
    val slug: String = "",
    val shortDescription: String = "",
    val fullDescription: String = "",
    val category: String = "Productivity",
    val supportedPlatforms: List<String> = listOf("android"),
    val pricingType: String = "free",
    val priceBdt: Double = 0.0,
    val currency: String = "BDT",
    val status: String = "draft",
    val reviewNotes: String? = null,
    val currentVersion: String = "1.0.0",
    val architecture: String = "arm64-v8a",
    val packageFormat: String = ".apk",
    val fileClassification: String = "installable_app",
    val fileSizeMb: Double = 0.0,
    val minOsVersion: String = "Android 8.0+",
    val sha256Hash: String? = null,
    val releaseNotes: String? = null,
    val downloadUrl: String? = null,
    val githubRepoUrl: String? = null,
    val githubReleaseTag: String? = null,
    val iconKey: String? = null,
    val downloadCount: Long = 0L,
    val ratingAvg: Double = 0.0,
    val ratingCount: Long = 0L,
    val verified: Boolean = false,
    val featured: Boolean = false,
    val builds: List<AppBuild> = emptyList(),
    val publishedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Purchase(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userDisplayName: String = "",
    val applicationId: String = "",
    val applicationName: String = "",
    val developerId: String = "",
    val paymentMethod: String = "nagad",
    val recipientNumber: String = "",
    val senderNumber: String = "",
    val transactionId: String = "",
    val grossAmountBdt: Double = 0.0,
    val commissionRatePercent: Double = 5.0,
    val commissionAmountBdt: Double = 0.0,
    val developerNetBdt: Double = 0.0,
    val status: String = "pending",
    val adminNotes: String? = null,
    val verifiedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PayoutRequest(
    @DocumentId val id: String = "",
    val developerId: String = "",
    val developerName: String = "",
    val developerEmail: String = "",
    val amountBdt: Double = 0.0,
    val paymentMethod: String = "nagad",
    val accountNumber: String = "",
    val status: String = "pending",
    val transactionRef: String? = null,
    val adminNotes: String? = null,
    val processedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Review(
    @DocumentId val id: String = "",
    val applicationId: String = "",
    val userId: String = "",
    val userName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DownloadRecord(
    @DocumentId val id: String = "",
    val applicationId: String = "",
    val applicationName: String = "",
    val platform: String = "android",
    val versionName: String = "1.0.0",
    val packageFormat: String = ".apk",
    val fileSizeMb: Double = 0.0,
    @ServerTimestamp val downloadedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "system",
    val readState: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WishlistItem(
    @DocumentId val id: String = "",
    val applicationId: String = "",
    val applicationName: String = "",
    val category: String = "",
    val pricingType: String = "free",
    val priceBdt: Double = 0.0,
    val iconKey: String? = null,
    @ServerTimestamp val savedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppReport(
    @DocumentId val id: String = "",
    val applicationId: String = "",
    val applicationName: String = "",
    val reporterUid: String = "",
    val reason: String = "other",
    val details: String = "",
    val status: String = "open",
    val adminNotes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class PaymentMethodOption(
    val id: String,
    val label: String,
    val number: String,
    val accountLabel: String,
    val enabled: Boolean
)

data class CommissionBreakdown(
    val grossBdt: Double,
    val ratePercent: Double,
    val commissionBdt: Double,
    val developerNetBdt: Double
)

data class SelectedLocalPackage(
    val fileName: String,
    val extension: String,
    val fileSizeMb: Double,
    val sha256Hex: String,
    val classification: String,
    val isAllowedFormat: Boolean
)
