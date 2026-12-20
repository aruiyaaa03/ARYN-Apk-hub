package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppBuild
import com.example.data.ApplicationListing
import com.example.data.MarketplaceLogic
import com.example.data.PlatformSettings
import com.example.data.Purchase
import com.example.data.Review
import com.example.data.UiState
import com.example.ui.components.AppArtworkTile
import com.example.ui.components.BdtPriceChip
import com.example.ui.components.CopyablePaymentRow
import com.example.ui.components.PlatformBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.ArynAmberDark
import com.example.ui.theme.ArynCyan
import com.example.ui.theme.ArynEmeraldDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDetailScreen(
    app: ApplicationListing,
    settings: PlatformSettings,
    existingPurchase: Purchase?,
    reviewsState: UiState<List<Review>>,
    currentUserId: String,
    isWishlisted: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onToggleWishlist: () -> Unit,
    onDownloadBuild: (platform: String, version: String, format: String, sizeMb: Double) -> Unit,
    onSubmitPurchase: (paymentMethod: String, recipientNumber: String, senderNumber: String, txnId: String) -> Unit,
    onSubmitReview: (rating: Int, comment: String) -> Unit,
    onSubmitReport: (reason: String, details: String) -> Unit,
    onCopiedMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val builds = remember(app) {
        if (app.builds.isNotEmpty()) {
            app.builds
        } else {
            listOf(
                AppBuild(
                    platform = app.supportedPlatforms.firstOrNull() ?: "android",
                    versionName = app.currentVersion,
                    versionCode = 1L,
                    architecture = app.architecture,
                    packageFormat = app.packageFormat,
                    fileClassification = app.fileClassification,
                    fileSizeMb = app.fileSizeMb,
                    minOsVersion = app.minOsVersion,
                    sha256Hash = app.sha256Hash.orEmpty(),
                    scanStatus = if (app.verified) "verified" else "pending_scan",
                    originalFilename = "${app.slug}-${app.currentVersion}${app.packageFormat}"
                )
            )
        }
    }

    var selectedBuildIndex by remember { mutableIntStateOf(0) }
    val activeBuild = builds.getOrElse(selectedBuildIndex) { builds.first() }
    val uriHandler = LocalUriHandler.current
    val resolvedDownloadUrl = activeBuild.downloadUrl.ifBlank { app.downloadUrl.orEmpty() }.trim()
    val hasRealDownloadUrl = resolvedDownloadUrl.startsWith("https://") || resolvedDownloadUrl.startsWith("http://")
    var showPurchaseDialog by remember { mutableStateOf(false) }
    var showReviewDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    val isPaid = app.pricingType == "paid" && app.priceBdt > 0.0
    val isOwner = app.developerId == currentUserId
    val isEntitled = !isPaid || isOwner || existingPurchase?.status == "verified"
    val isPurchasePending = existingPurchase?.status == "pending"

    val reviewsList = (reviewsState as? UiState.Success)?.data ?: emptyList()
    val liveAvgRating = if (reviewsList.isNotEmpty()) reviewsList.map { it.rating }.average() else app.ratingAvg
    val liveRatingCount = if (reviewsList.isNotEmpty()) reviewsList.size.toLong() else app.ratingCount

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopAppBar(
            title = { Text("Application Details", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
            },
            actions = {
                IconButton(
                    onClick = onToggleWishlist,
                    modifier = Modifier.testTag("toggle_wishlist_button")
                ) {
                    Icon(
                        imageVector = if (isWishlisted) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isWishlisted) "Remove from wishlist" else "Save to wishlist",
                        tint = if (isWishlisted) ArynAmberDark else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = { showReportDialog = true },
                    modifier = Modifier.testTag("report_app_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Flag,
                        contentDescription = "Report app"
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Card
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AppArtworkTile(iconKey = app.iconKey, appName = app.name, size = 76.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = app.name,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (app.verified) VerifiedBadge()
                        }
                        Text(
                            text = "${app.developerName} (@${app.developerUsername})",
                            style = MaterialTheme.typography.bodySmall,
                            color = ArynCyan
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BdtPriceChip(pricingType = app.pricingType, priceBdt = app.priceBdt)
                            StatusPill(status = app.status)
                        }
                    }
                }
            }

            // Metrics Strip
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        MetricMini(label = "Rating", value = String.format("%.1f ★", liveAvgRating), sub = "$liveRatingCount reviews")
                        MetricMini(label = "Downloads", value = "${app.downloadCount}", sub = "Total")
                        MetricMini(label = "Version", value = "v${activeBuild.versionName}", sub = activeBuild.packageFormat)
                        MetricMini(label = "Size", value = "${activeBuild.fileSizeMb} MB", sub = activeBuild.platform.uppercase())
                    }
                }
            }

            // Action CTA (Download / Buy / Pending Verification)
            item {
                when {
                    isEntitled && hasRealDownloadUrl -> {
                        Button(
                            onClick = {
                                onDownloadBuild(
                                    activeBuild.platform,
                                    activeBuild.versionName,
                                    activeBuild.packageFormat,
                                    activeBuild.fileSizeMb
                                )
                                runCatching { uriHandler.openUri(resolvedDownloadUrl) }
                                    .onFailure { onCopiedMessage("Could not open link: $resolvedDownloadUrl") }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("download_app_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ArynEmeraldDark)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Download ${MarketplaceLogic.formatPlatformLabel(activeBuild.platform)} (${activeBuild.packageFormat})",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                    isEntitled && !hasRealDownloadUrl -> {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = ArynAmberDark.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ArynAmberDark.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "No Installable Package Attached Yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ArynAmberDark
                                )
                                Text(
                                    text = "This listing is currently metadata only. An Admin or Developer must attach a real HTTPS download link (e.g., GitHub Release APK) before users can install it.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    isPurchasePending -> {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = ArynAmberDark.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ArynAmberDark.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = ArynAmberDark)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Purchase Pending Verification",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ArynAmberDark
                                    )
                                    Text(
                                        text = "Txn: ${existingPurchase?.transactionId} • Unlocks automatically once Admin verifies payment.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        val breakdown = MarketplaceLogic.calculateCommission(app.priceBdt, settings.commissionPercent)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { showPurchaseDialog = true },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("purchase_app_button")
                            ) {
                                Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Purchase App — ${MarketplaceLogic.formatBdt(app.priceBdt)}")
                            }
                            Text(
                                text = "Transparent ${breakdown.ratePercent}% marketplace commission (${MarketplaceLogic.formatBdt(breakdown.commissionBdt)}). Developer receives ${MarketplaceLogic.formatBdt(breakdown.developerNetBdt)}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Platform Build Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Platform Builds (${builds.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(builds.indices.toList()) { idx ->
                            val b = builds[idx]
                            FilterChip(
                                selected = idx == selectedBuildIndex,
                                onClick = { selectedBuildIndex = idx },
                                label = {
                                    Text("${MarketplaceLogic.formatPlatformLabel(b.platform)} ${b.packageFormat}")
                                },
                                modifier = Modifier.testTag("build_chip_$idx")
                            )
                        }
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlatformBadge(platform = activeBuild.platform, compact = false)
                                StatusPill(status = activeBuild.scanStatus)
                            }
                            MetaRow("Original File", activeBuild.originalFilename.ifBlank { "${app.slug}${activeBuild.packageFormat}" })
                            MetaRow("Classification", MarketplaceLogic.formatClassificationLabel(activeBuild.fileClassification))
                            MetaRow("Architecture", activeBuild.architecture)
                            MetaRow("Minimum OS", activeBuild.minOsVersion)
                            MetaRow("File Size", "${activeBuild.fileSizeMb} MB")
                            if (activeBuild.sha256Hash.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = ArynEmeraldDark, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "SHA-256: ${activeBuild.sha256Hash.take(20)}…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ArynEmeraldDark
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Version History Section
            item {
                val sortedVersions = remember(builds) {
                    builds.sortedByDescending { it.versionCode }
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = ArynCyan, modifier = Modifier.size(18.dp))
                            Text("Version History (${sortedVersions.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        sortedVersions.forEachIndexed { idx, ver ->
                            val vUrl = ver.downloadUrl.ifBlank { app.downloadUrl.orEmpty() }.trim()
                            val hasVUrl = vUrl.startsWith("https://") || vUrl.startsWith("http://")
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "v${ver.versionName} (code ${ver.versionCode})${if (idx == 0) " • Latest" else ""}",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = "${MarketplaceLogic.formatPlatformLabel(ver.platform)} • ${ver.packageFormat} • ${ver.fileSizeMb} MB",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (ver.releaseTag.isNotBlank()) {
                                            Text(
                                                text = "Tag: ${ver.releaseTag}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ArynCyan
                                            )
                                        }
                                    }
                                    if (isEntitled && hasVUrl) {
                                        OutlinedButton(
                                            onClick = {
                                                onDownloadBuild(ver.platform, ver.versionName, ver.packageFormat, ver.fileSizeMb)
                                                runCatching { uriHandler.openUri(vUrl) }
                                                    .onFailure { onCopiedMessage("Could not open link: $vUrl") }
                                            }
                                        ) {
                                            Icon(Icons.Filled.Download, contentDescription = "Download v${ver.versionName}", modifier = Modifier.size(16.dp))
                                        }
                                    } else {
                                        StatusPill(if (hasVUrl) "linked" else "no_file")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Description & Release Notes
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("About this software", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = app.fullDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!app.releaseNotes.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("What's New (v${app.currentVersion})", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = app.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!app.githubRepoUrl.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.Code, contentDescription = null, tint = ArynCyan, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "${app.githubRepoUrl}${if (!app.githubReleaseTag.isNullOrBlank()) " (${app.githubReleaseTag})" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArynCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Entitlement Notice if Purchased
            if (existingPurchase?.status == "verified") {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = ArynEmeraldDark.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, ArynEmeraldDark.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ArynEmeraldDark)
                            Text(
                                text = "Verified Purchase • Entitlement active forever",
                                style = MaterialTheme.typography.titleSmall,
                                color = ArynEmeraldDark
                            )
                        }
                    }
                }
            }

            // Reviews Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ratings & Reviews (${reviewsList.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedButton(
                        onClick = { showReviewDialog = true },
                        modifier = Modifier.testTag("write_review_button")
                    ) {
                        Text("Write Review")
                    }
                }
            }

            if (reviewsList.isEmpty()) {
                item {
                    Text(
                        text = "No user reviews yet. Share your experience with this release.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(reviewsList, key = { it.id }) { rev ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(rev.userName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "★".repeat(rev.rating.toInt().coerceIn(1, 5)),
                                    color = ArynAmberDark,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            Text(rev.comment, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(MarketplaceLogic.formatDate(rev.updatedAt ?: rev.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showPurchaseDialog) {
        PurchaseDialog(
            app = app,
            settings = settings,
            onDismiss = { showPurchaseDialog = false },
            onCopied = onCopiedMessage,
            onSubmit = { method, recipient, sender, txn ->
                showPurchaseDialog = false
                onSubmitPurchase(method, recipient, sender, txn)
            }
        )
    }

    if (showReviewDialog) {
        ReviewComposerDialog(
            appName = app.name,
            onDismiss = { showReviewDialog = false },
            onSubmit = { rating, comment ->
                showReviewDialog = false
                onSubmitReview(rating, comment)
            }
        )
    }

    if (showReportDialog) {
        ReportAppDialog(
            appName = app.name,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                showReportDialog = false
                onSubmitReport(reason, details)
            }
        )
    }
}

@Composable
private fun ReportAppDialog(
    appName: String,
    onDismiss: () -> Unit,
    onSubmit: (reason: String, details: String) -> Unit
) {
    val reasons = listOf(
        "broken_download" to "Broken Download",
        "suspicious_malware" to "Suspicious / Malware",
        "copyright_fake" to "Copyright / Fake",
        "misleading_info" to "Misleading Info",
        "other" to "Other"
    )
    var selectedReason by remember { mutableStateOf(reasons.first().first) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = ArynAmberDark)
                Text("Report $appName", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Select a reason:", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(reasons) { (key, label) ->
                        FilterChip(
                            selected = selectedReason == key,
                            onClick = { selectedReason = key },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(800) },
                    label = { Text("Details (5–800 chars)") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = details.trim().length >= 5,
                onClick = { onSubmit(selectedReason, details) },
                modifier = Modifier.testTag("submit_report_button")
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MetricMini(label: String, value: String, sub: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PurchaseDialog(
    app: ApplicationListing,
    settings: PlatformSettings,
    onDismiss: () -> Unit,
    onCopied: (String) -> Unit,
    onSubmit: (method: String, recipient: String, sender: String, txnId: String) -> Unit
) {
    val options = remember(settings) { MarketplaceLogic.buildPaymentOptions(settings) }
    val enabledOptions = options.filter { it.enabled }
    var selectedIdx by remember { mutableIntStateOf(0) }
    val selectedOption = enabledOptions.getOrNull(selectedIdx)
    var senderNumber by remember { mutableStateOf("") }
    var txnId by remember { mutableStateOf("") }
    val breakdown = remember(app.priceBdt, settings.commissionPercent) {
        MarketplaceLogic.calculateCommission(app.priceBdt, settings.commissionPercent)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Purchase ${app.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(settings.purchaseInstructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Amount Payable: ${MarketplaceLogic.formatBdt(breakdown.grossBdt)}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Includes ${breakdown.ratePercent}% platform fee (${MarketplaceLogic.formatBdt(breakdown.commissionBdt)}) • Dev receives ${MarketplaceLogic.formatBdt(breakdown.developerNetBdt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text("Payment Numbers", style = MaterialTheme.typography.labelLarge)
                options.forEach { opt ->
                    CopyablePaymentRow(opt.label, opt.number, opt.enabled, onCopied)
                }
                if (enabledOptions.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(enabledOptions.indices.toList()) { idx ->
                            FilterChip(
                                selected = idx == selectedIdx,
                                onClick = { selectedIdx = idx },
                                label = { Text(enabledOptions[idx].accountLabel) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = senderNumber,
                    onValueChange = { senderNumber = it },
                    label = { Text("Your Sender Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = txnId,
                    onValueChange = { txnId = it },
                    label = { Text("Transaction ID (TrxID)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Download unlocks after manual Admin verification.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedOption != null && senderNumber.trim().length >= 4 && txnId.trim().length >= 4,
                onClick = {
                    selectedOption?.let { onSubmit(it.id, it.number, senderNumber, txnId) }
                },
                modifier = Modifier.testTag("submit_purchase_button")
            ) {
                Text("Submit Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ReviewComposerDialog(
    appName: String,
    onDismiss: () -> Unit,
    onSubmit: (rating: Int, comment: String) -> Unit
) {
    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review $appName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    (1..5).forEach { star ->
                        IconButton(onClick = { rating = star }) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "$star star",
                                tint = ArynAmberDark,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it.take(600) },
                    label = { Text("Share your feedback") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = comment.trim().length >= 2,
                onClick = { onSubmit(rating, comment) }
            ) {
                Text("Post Review")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
