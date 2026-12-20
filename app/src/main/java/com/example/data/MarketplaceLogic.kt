package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.firebase.Timestamp
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MarketplaceLogic {
    val ADMIN_EMAILS = setOf("aruiyaaa03@gmail.com", "aruiyaaa007@gmail.com")

    val PLATFORMS = listOf("android", "windows", "macos", "linux", "ios")

    val CATEGORIES = listOf(
        "Productivity",
        "Developer Tools",
        "Media & Design",
        "Security",
        "Utilities",
        "Communication",
        "Games"
    )

    fun isAdminEmail(email: String?): Boolean {
        if (email.isNullOrBlank()) return false
        return email.trim().lowercase(Locale.US) in ADMIN_EMAILS
    }

    /**
     * Exact decimal arithmetic for 5% (or configured) platform commission on paid app sales.
     * Example: gross = 1000.0, rate = 5.0 -> commission = 50.0, developerNet = 950.0
     */
    fun calculateCommission(grossBdt: Double, ratePercent: Double = 5.0): CommissionBreakdown {
        val gross = BigDecimal.valueOf(grossBdt.coerceAtLeast(0.0)).setScale(2, RoundingMode.HALF_UP)
        val rate = BigDecimal.valueOf(ratePercent.coerceIn(0.0, 50.0)).setScale(2, RoundingMode.HALF_UP)
        val commission = gross.multiply(rate)
            .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
        val net = gross.subtract(commission).setScale(2, RoundingMode.HALF_UP)
        return CommissionBreakdown(
            grossBdt = gross.toDouble(),
            ratePercent = rate.toDouble(),
            commissionBdt = commission.toDouble(),
            developerNetBdt = net.toDouble()
        )
    }

    fun buildPaymentOptions(settings: PlatformSettings): List<PaymentMethodOption> = listOf(
        PaymentMethodOption(
            id = "nagad",
            label = "Nagad (Primary)",
            number = settings.nagadPrimary,
            accountLabel = "Nagad #1",
            enabled = settings.nagadPrimary.isNotBlank()
        ),
        PaymentMethodOption(
            id = "nagad",
            label = "Nagad (Secondary)",
            number = settings.nagadSecondary,
            accountLabel = "Nagad #2",
            enabled = settings.nagadSecondary.isNotBlank()
        ),
        PaymentMethodOption(
            id = "upay",
            label = "Upay",
            number = settings.upayNumber,
            accountLabel = "Upay",
            enabled = settings.upayNumber.isNotBlank()
        ),
        PaymentMethodOption(
            id = "rocket",
            label = "Rocket",
            number = settings.rocketNumber,
            accountLabel = "Rocket",
            enabled = settings.rocketEnabled && settings.rocketNumber.isNotBlank()
        ),
        PaymentMethodOption(
            id = "bkash",
            label = "bKash",
            number = settings.bkashNumber,
            accountLabel = "bKash",
            enabled = settings.bkashEnabled && settings.bkashNumber.isNotBlank()
        )
    )

    fun extractExtension(fileName: String): String {
        val lower = fileName.lowercase(Locale.US)
        return when {
            lower.endsWith(".tar.gz") -> ".tar.gz"
            lower.endsWith(".tar.xz") -> ".tar.xz"
            lower.endsWith(".appimage") -> ".AppImage"
            fileName.contains(".") -> ".${fileName.substringAfterLast('.').lowercase(Locale.US)}"
            else -> ""
        }
    }

    fun classifyFileExtension(extension: String): String = when (extension.lowercase(Locale.US)) {
        ".apk", ".exe", ".msi", ".msix", ".dmg", ".pkg", ".appimage", ".deb", ".rpm", ".flatpak", ".ipa" ->
            "installable_app"
        ".aab" -> "app_package"
        ".pdf", ".txt" -> "documentation"
        ".zip", ".tar.gz", ".tar.xz" -> "archive"
        ".json" -> "supporting_resource"
        else -> "supporting_resource"
    }

    fun inferPlatformFromExtension(extension: String): String = when (extension.lowercase(Locale.US)) {
        ".apk", ".aab" -> "android"
        ".exe", ".msi", ".msix" -> "windows"
        ".dmg", ".pkg" -> "macos"
        ".appimage", ".deb", ".rpm", ".flatpak", ".tar.gz", ".tar.xz" -> "linux"
        ".ipa" -> "ios"
        else -> "android"
    }

    fun inspectLocalDocument(
        context: Context,
        uri: Uri,
        allowedFormats: List<String>
    ): Result<SelectedLocalPackage> = runCatching {
        var displayName = "package.bin"
        var sizeBytes = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
        var counted = 0L
        val buffer = ByteArray(8192)
        context.contentResolver.openInputStream(uri)?.use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
                counted += read
            }
        } ?: error("Could not read selected file.")

        val actualBytes = if (sizeBytes > 0L) sizeBytes else counted
        val hashHex = digest.digest().joinToString("") { "%02x".format(it) }
        val ext = extractExtension(displayName)
        val allowedLower = allowedFormats.map { it.lowercase(Locale.US) }.toSet()
        val isAllowed = ext.isNotBlank() && ext.lowercase(Locale.US) in allowedLower
        val sizeMb = BigDecimal.valueOf(actualBytes.toDouble() / (1024.0 * 1024.0))
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()

        SelectedLocalPackage(
            fileName = displayName,
            extension = ext.ifBlank { ".unknown" },
            fileSizeMb = sizeMb,
            sha256Hex = hashHex,
            classification = classifyFileExtension(ext),
            isAllowedFormat = isAllowed
        )
    }

    fun slugify(name: String): String = name
        .lowercase(Locale.US)
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .ifBlank { "app-${System.currentTimeMillis()}" }
        .take(90)

    fun formatBdt(amount: Double): String {
        val rounded = BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP)
        return if (rounded.stripTrailingZeros().scale() <= 0) {
            "৳${rounded.toBigInteger()}"
        } else {
            "৳${rounded.toPlainString()}"
        }
    }

    fun formatDate(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Pending"
        return SimpleDateFormat("dd MMM yyyy", Locale.US).format(date)
    }

    fun formatDateTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Just now"
        return SimpleDateFormat("dd MMM, HH:mm", Locale.US).format(date)
    }

    fun formatPlatformLabel(platform: String): String = when (platform.lowercase(Locale.US)) {
        "android" -> "Android"
        "windows" -> "Windows"
        "macos" -> "macOS"
        "linux" -> "Linux"
        "ios" -> "iOS"
        else -> platform.replaceFirstChar { it.uppercase() }
    }

    fun formatClassificationLabel(classification: String): String = when (classification) {
        "installable_app" -> "Installable Application"
        "app_package" -> "Application Package"
        "supporting_resource" -> "Supporting Resource"
        "documentation" -> "Documentation"
        "archive" -> "Archive"
        else -> classification
    }

    fun formatStatusLabel(status: String): String = status
        .split("_")
        .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
}
