package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppReport
import com.example.data.ApplicationListing
import com.example.data.AuditLog
import com.example.data.DeveloperSubscription
import com.example.data.MarketplaceLogic
import com.example.data.MembershipPaymentRequest
import com.example.data.PayoutRequest
import com.example.data.PlatformSettings
import com.example.data.Purchase
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.StatCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ArynAmberDark
import com.example.ui.theme.ArynCrimsonDark
import com.example.ui.theme.ArynCyan
import com.example.ui.theme.ArynEmeraldDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminConsoleScreen(
    settings: PlatformSettings,
    usersState: UiState<List<UserProfile>>,
    subsState: UiState<List<DeveloperSubscription>>,
    appsState: UiState<List<ApplicationListing>>,
    membershipPaymentsState: UiState<List<MembershipPaymentRequest>>,
    purchasesState: UiState<List<Purchase>>,
    payoutsState: UiState<List<PayoutRequest>>,
    auditLogsState: UiState<List<AuditLog>>,
    reportsState: UiState<List<AppReport>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onReviewMembership: (MembershipPaymentRequest, Boolean, String) -> Unit,
    onReviewApp: (ApplicationListing, String, String, Boolean, Boolean) -> Unit,
    onVerifyPurchase: (Purchase, Boolean, String) -> Unit,
    onProcessPayout: (PayoutRequest, String, String, String) -> Unit,
    onSaveSettings: (PlatformSettings) -> Unit,
    onSeedCatalog: () -> Unit,
    onSaveOrPublishApp: (ApplicationListing, Boolean, () -> Unit) -> Unit,
    onDeleteApp: (ApplicationListing) -> Unit,
    onResolveReport: (AppReport, String, String) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Apps", "Payments", "Payouts", "Reports", "Settings")

    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val subs = (subsState as? UiState.Success)?.data ?: emptyList()
    val apps = (appsState as? UiState.Success)?.data ?: emptyList()
    val memPayments = (membershipPaymentsState as? UiState.Success)?.data ?: emptyList()
    val purchases = (purchasesState as? UiState.Success)?.data ?: emptyList()
    val payouts = (payoutsState as? UiState.Success)?.data ?: emptyList()
    val logs = (auditLogsState as? UiState.Success)?.data ?: emptyList()
    val reports = (reportsState as? UiState.Success)?.data ?: emptyList()

    var appToReview by remember { mutableStateOf<ApplicationListing?>(null) }
    var showUploadAppDialog by remember { mutableStateOf(false) }
    var appToEdit by remember { mutableStateOf<ApplicationListing?>(null) }
    var appToDelete by remember { mutableStateOf<ApplicationListing?>(null) }
    var payoutToProcess by remember { mutableStateOf<PayoutRequest?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Control Panel") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label) }
                    )
                }
            }

            when (selectedTab) {
                // 0: Overview
                0 -> {
                    val activeQuarterly = subs.count { it.hasActiveAccess() && !it.lifetimeMember }
                    val lifetimeMembers = subs.count { it.status == "active" && it.lifetimeMember }
                    val membershipRev = memPayments.filter { it.status == "approved" }.sumOf { it.amountBdt }
                    val verifiedSales = purchases.filter { it.status == "verified" }
                    val appSalesRev = verifiedSales.sumOf { it.grossAmountBdt }
                    val commissionRev = verifiedSales.sumOf { it.commissionAmountBdt }
                    val pendingMem = memPayments.count { it.status == "pending" }
                    val pendingPur = purchases.count { it.status == "pending" }
                    val pendingApps = apps.count { it.status == "pending_review" }
                    val pendingPayouts = payouts.count { it.status == "pending" }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                StatCard("Total Users", "${users.size}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                StatCard("Published Apps", "${apps.count { it.status == "published" }}", ArynEmeraldDark, Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                StatCard("Quarterly / Life", "$activeQuarterly / $lifetimeMembers", ArynCyan, Modifier.weight(1f))
                                StatCard("Total Downloads", "${apps.sumOf { it.downloadCount }}", ArynCyan, Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                StatCard("Membership Rev", MarketplaceLogic.formatBdt(membershipRev), ArynEmeraldDark, Modifier.weight(1f))
                                StatCard("5% Commission", MarketplaceLogic.formatBdt(commissionRev), ArynAmberDark, Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                StatCard("App Sales Gross", MarketplaceLogic.formatBdt(appSalesRev), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                StatCard("Pending Queue", "${pendingApps + pendingMem + pendingPur + pendingPayouts}", ArynCrimsonDark, Modifier.weight(1f))
                            }
                        }
                        item {
                            Button(
                                onClick = {
                                    appToEdit = null
                                    showUploadAppDialog = true
                                },
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth().testTag("admin_upload_apk_button")
                            ) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null)
                                Text("  Upload / Publish App (APK)")
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = onSeedCatalog,
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth().testTag("admin_seed_catalog_button")
                            ) {
                                Text("Add Sample Preview Listings (No APK Files)")
                            }
                        }
                        item { Text("Recent Audit Logs (${logs.size})", style = MaterialTheme.typography.titleMedium) }
                        items(logs.take(15), key = { it.id }) { log ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(log.action.uppercase(), style = MaterialTheme.typography.labelSmall, color = ArynCyan)
                                    Text(log.summary, style = MaterialTheme.typography.bodySmall)
                                    Text("${log.actorEmail} • ${MarketplaceLogic.formatDateTime(log.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                // 1: Apps Management & Upload APK
                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Button(
                                onClick = {
                                    appToEdit = null
                                    showUploadAppDialog = true
                                },
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth().testTag("admin_apps_upload_apk_button")
                            ) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null)
                                Text("  Upload / Publish New App (APK)")
                            }
                        }
                        if (apps.isEmpty()) {
                            item { Text("No applications found. Tap Upload / Publish New App (APK) above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            items(apps, key = { it.id }) { app ->
                                val hasDownloadUrl = app.downloadUrl?.startsWith("http") == true ||
                                    app.builds.any { it.downloadUrl.startsWith("http") }
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(app.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                            StatusPill(app.status)
                                        }
                                        Text("${app.developerName} • v${app.currentVersion} • ${app.supportedPlatforms.joinToString()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = if (hasDownloadUrl) "APK/Download URL attached" else "No APK file URL attached (preview metadata only)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (hasDownloadUrl) ArynEmeraldDark else ArynAmberDark
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Button(onClick = { appToReview = app }) { Text("Review") }
                                            OutlinedButton(onClick = {
                                                appToEdit = app
                                                showUploadAppDialog = true
                                            }) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Edit or attach APK")
                                                Text(" APK")
                                            }
                                            IconButton(
                                                onClick = { appToDelete = app },
                                                modifier = Modifier.testTag("admin_delete_app_${app.id}")
                                            ) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Delete ${app.name}", tint = ArynCrimsonDark)
                                            }
                                        }
                                        if (app.status != "published") {
                                            OutlinedButton(
                                                onClick = { onReviewApp(app, "published", "Approved by Admin", true, app.featured) }
                                            ) { Text("Quick Approve") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2: Membership & Purchase Payments
                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item { Text("Developer Membership Payments (${memPayments.size})", style = MaterialTheme.typography.titleMedium) }
                        items(memPayments, key = { "mem_${it.id}" }) { mp ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${mp.userDisplayName} • ${mp.planType.uppercase()}", style = MaterialTheme.typography.titleSmall)
                                        StatusPill(mp.status)
                                    }
                                    Text("${MarketplaceLogic.formatBdt(mp.amountBdt)} via ${mp.paymentMethod.uppercase()} • From: ${mp.senderNumber}", style = MaterialTheme.typography.labelSmall)
                                    Text("TrxID: ${mp.transactionId} → ${mp.recipientNumber}", style = MaterialTheme.typography.labelSmall, color = ArynCyan)
                                    if (mp.status == "pending") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onReviewMembership(mp, true, "Verified & activated") },
                                                colors = ButtonDefaults.buttonColors(containerColor = ArynEmeraldDark)
                                            ) { Text("Approve") }
                                            OutlinedButton(
                                                onClick = { onReviewMembership(mp, false, "Transaction not matched") }
                                            ) { Text("Reject") }
                                        }
                                    }
                                }
                            }
                        }

                        item { Text("Paid App Purchases (${purchases.size})", style = MaterialTheme.typography.titleMedium) }
                        items(purchases, key = { "pur_${it.id}" }) { p ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(p.applicationName, style = MaterialTheme.typography.titleSmall)
                                        StatusPill(p.status)
                                    }
                                    Text("${p.userEmail} • ${MarketplaceLogic.formatBdt(p.grossAmountBdt)} (${p.commissionRatePercent}% fee = ${MarketplaceLogic.formatBdt(p.commissionAmountBdt)})", style = MaterialTheme.typography.labelSmall)
                                    Text("TrxID: ${p.transactionId} • ${p.paymentMethod.uppercase()} (${p.senderNumber})", style = MaterialTheme.typography.labelSmall, color = ArynCyan)
                                    if (p.status == "pending") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onVerifyPurchase(p, true, "Payment verified") },
                                                colors = ButtonDefaults.buttonColors(containerColor = ArynEmeraldDark)
                                            ) { Text("Verify & Unlock") }
                                            OutlinedButton(
                                                onClick = { onVerifyPurchase(p, false, "Invalid TrxID") }
                                            ) { Text("Reject") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3: Payouts
                3 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (payouts.isEmpty()) {
                            item { Text("No payout requests yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            items(payouts, key = { it.id }) { p ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${p.developerName} • ${MarketplaceLogic.formatBdt(p.amountBdt)}", style = MaterialTheme.typography.titleSmall)
                                            StatusPill(p.status)
                                        }
                                        Text("${p.paymentMethod.uppercase()}: ${p.accountNumber}", style = MaterialTheme.typography.labelSmall)
                                        if (p.status == "pending" || p.status == "approved") {
                                            Button(onClick = { payoutToProcess = p }) { Text("Process Payout") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4: User App Reports
                4 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (reports.isEmpty()) {
                            item { Text("No user reports submitted yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            items(reports, key = { it.id }) { rep ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(rep.applicationName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                            StatusPill(rep.status)
                                        }
                                        Text(
                                            "Reason: ${rep.reason.replace('_', ' ')}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ArynAmberDark
                                        )
                                        Text(rep.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(MarketplaceLogic.formatDateTime(rep.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (rep.status == "open" || rep.status == "reviewing") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { onResolveReport(rep, "resolved", "Reviewed & resolved by Admin") },
                                                    colors = ButtonDefaults.buttonColors(containerColor = ArynEmeraldDark)
                                                ) { Text("Resolve") }
                                                OutlinedButton(
                                                    onClick = { onResolveReport(rep, "dismissed", "Dismissed after review") }
                                                ) { Text("Dismiss") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5: Live Payment & Commission Settings
                5 -> {
                    AdminSettingsTab(settings = settings, isBusy = isBusy, onSaveSettings = onSaveSettings)
                }
            }
        }
    }

    appToReview?.let { app ->
        var notes by remember { mutableStateOf(app.reviewNotes ?: "") }
        var verified by remember { mutableStateOf(app.verified) }
        var featured by remember { mutableStateOf(app.featured) }
        AlertDialog(
            onDismissRequest = { appToReview = null },
            title = { Text("Review ${app.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = notes, onValueChange = { notes = it.take(1000) }, label = { Text("Review / Rejection Notes") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Verified Badge")
                        Switch(checked = verified, onCheckedChange = { verified = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Featured on Store")
                        Switch(checked = featured, onCheckedChange = { featured = it })
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        appToReview = null
                        onReviewApp(app, "rejected", notes, false, false)
                    }) { Text("Reject", color = ArynCrimsonDark) }
                    TextButton(onClick = {
                        appToReview = null
                        onReviewApp(app, "changes_requested", notes, verified, featured)
                    }) { Text("Changes") }
                    Button(onClick = {
                        appToReview = null
                        onReviewApp(app, "published", notes, verified, featured)
                    }) { Text("Approve") }
                }
            },
            dismissButton = { TextButton(onClick = { appToReview = null }) { Text("Close") } }
        )
    }

    payoutToProcess?.let { payout ->
        var txnRef by remember { mutableStateOf(payout.transactionRef ?: "") }
        var notes by remember { mutableStateOf(payout.adminNotes ?: "") }
        AlertDialog(
            onDismissRequest = { payoutToProcess = null },
            title = { Text("Process Payout (${MarketplaceLogic.formatBdt(payout.amountBdt)})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${payout.developerEmail} • ${payout.paymentMethod.uppercase()} ${payout.accountNumber}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = txnRef, onValueChange = { txnRef = it }, label = { Text("Transaction Reference") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Admin Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        payoutToProcess = null
                        onProcessPayout(payout, "rejected", txnRef, notes)
                    }) { Text("Reject", color = ArynCrimsonDark) }
                    Button(onClick = {
                        payoutToProcess = null
                        onProcessPayout(payout, "paid", txnRef, notes)
                    }) { Text("Mark Paid") }
                }
            },
            dismissButton = { TextButton(onClick = { payoutToProcess = null }) { Text("Cancel") } }
        )
    }

    if (showUploadAppDialog) {
        CreateEditAppDialog(
            existing = appToEdit,
            allowedFormats = settings.allowedFormats,
            isAdminMode = true,
            onDismiss = { showUploadAppDialog = false },
            onSubmit = { app, publishNow ->
                onSaveOrPublishApp(app, publishNow) { showUploadAppDialog = false }
            }
        )
    }

    appToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { appToDelete = null },
            title = { Text("Delete ${target.name}?") },
            text = {
                Text(
                    "This permanently removes this application listing from the store. Users will no longer see it.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ArynCrimsonDark),
                    onClick = {
                        appToDelete = null
                        onDeleteApp(target)
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { appToDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminSettingsTab(
    settings: PlatformSettings,
    isBusy: Boolean,
    onSaveSettings: (PlatformSettings) -> Unit
) {
    var nagad1 by remember(settings) { mutableStateOf(settings.nagadPrimary) }
    var nagad2 by remember(settings) { mutableStateOf(settings.nagadSecondary) }
    var upay by remember(settings) { mutableStateOf(settings.upayNumber) }
    var rocketNum by remember(settings) { mutableStateOf(settings.rocketNumber) }
    var rocketEnabled by remember(settings) { mutableStateOf(settings.rocketEnabled) }
    var bkashNum by remember(settings) { mutableStateOf(settings.bkashNumber) }
    var bkashEnabled by remember(settings) { mutableStateOf(settings.bkashEnabled) }
    var commText by remember(settings) { mutableStateOf(settings.commissionPercent.toString()) }
    var quarterlyPrice by remember(settings) { mutableStateOf(settings.quarterlyPriceBdt.toString()) }
    var quarterlyDays by remember(settings) { mutableStateOf(settings.quarterlyDurationDays.toString()) }
    var lifetimePrice by remember(settings) { mutableStateOf(settings.lifetimePriceBdt.toString()) }
    var memInstr by remember(settings) { mutableStateOf(settings.membershipInstructions) }
    var purInstr by remember(settings) { mutableStateOf(settings.purchaseInstructions) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Text("Manual Payment Numbers", style = MaterialTheme.typography.titleMedium) }
        item { OutlinedTextField(value = nagad1, onValueChange = { nagad1 = it }, label = { Text("Nagad Number 1") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = nagad2, onValueChange = { nagad2 = it }, label = { Text("Nagad Number 2") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = upay, onValueChange = { upay = it }, label = { Text("Upay Number") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Enable bKash", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = bkashEnabled, onCheckedChange = { bkashEnabled = it }, modifier = Modifier.testTag("toggle_bkash_switch"))
                    }
                    OutlinedTextField(value = bkashNum, onValueChange = { bkashNum = it }, label = { Text("bKash Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Enable Rocket", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = rocketEnabled, onCheckedChange = { rocketEnabled = it })
                    }
                    OutlinedTextField(value = rocketNum, onValueChange = { rocketNum = it }, label = { Text("Rocket Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item { Text("Commission & Membership Pricing", style = MaterialTheme.typography.titleMedium) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = commText, onValueChange = { commText = it }, label = { Text("Commission %") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = quarterlyDays, onValueChange = { quarterlyDays = it }, label = { Text("Quarterly Days") }, singleLine = true, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = quarterlyPrice, onValueChange = { quarterlyPrice = it }, label = { Text("Quarterly (৳)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = lifetimePrice, onValueChange = { lifetimePrice = it }, label = { Text("Lifetime (৳)") }, singleLine = true, modifier = Modifier.weight(1f))
            }
        }
        item { OutlinedTextField(value = memInstr, onValueChange = { memInstr = it }, label = { Text("Membership Payment Instructions") }, maxLines = 3, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = purInstr, onValueChange = { purInstr = it }, label = { Text("App Purchase Instructions") }, maxLines = 3, modifier = Modifier.fillMaxWidth()) }
        item {
            Button(
                enabled = !isBusy,
                onClick = {
                    onSaveSettings(
                        settings.copy(
                            commissionPercent = commText.toDoubleOrNull() ?: 5.0,
                            quarterlyPriceBdt = quarterlyPrice.toLongOrNull() ?: 200L,
                            quarterlyDurationDays = quarterlyDays.toLongOrNull() ?: 90L,
                            lifetimePriceBdt = lifetimePrice.toLongOrNull() ?: 799L,
                            nagadPrimary = nagad1,
                            nagadSecondary = nagad2,
                            upayNumber = upay,
                            rocketNumber = rocketNum,
                            rocketEnabled = rocketEnabled,
                            bkashNumber = bkashNum,
                            bkashEnabled = bkashEnabled,
                            membershipInstructions = memInstr,
                            purchaseInstructions = purInstr
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("save_admin_settings_button")
            ) {
                Text("Save Platform Settings")
            }
        }
    }
}
