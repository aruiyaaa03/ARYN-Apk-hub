package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppBuild
import com.example.data.ApplicationListing
import com.example.data.DeveloperSubscription
import com.example.data.MarketplaceLogic
import com.example.data.MembershipPaymentRequest
import com.example.data.PayoutRequest
import com.example.data.PlatformSettings
import com.example.data.Purchase
import com.example.data.SelectedLocalPackage
import com.example.data.UiState
import com.example.ui.components.AppArtworkTile
import com.example.ui.components.CopyablePaymentRow
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PlatformBadge
import com.example.ui.components.StatCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ArynAmberDark
import com.example.ui.theme.ArynCrimsonDark
import com.example.ui.theme.ArynCyan
import com.example.ui.theme.ArynEmeraldDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeveloperStudioScreen(
    settings: PlatformSettings,
    subscription: DeveloperSubscription?,
    isAdminUser: Boolean,
    myAppsState: UiState<List<ApplicationListing>>,
    myPaymentsState: UiState<List<MembershipPaymentRequest>>,
    salesState: UiState<List<Purchase>>,
    payoutsState: UiState<List<PayoutRequest>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSubmitMembershipPayment: (planType: String, amountBdt: Double, method: String, recipient: String, sender: String, txnId: String, note: String) -> Unit,
    onSaveOrSubmitApp: (ApplicationListing, Boolean, () -> Unit) -> Unit,
    onRequestPayout: (amount: Double, available: Double, method: String, account: String, () -> Unit) -> Unit,
    onCopiedMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val hasActiveAccess = isAdminUser || subscription?.hasActiveAccess() == true
    val isExpired = !isAdminUser && subscription?.isExpiredNow() == true

    var selectedTab by remember { mutableIntStateOf(if (hasActiveAccess) 0 else 2) }
    var paymentPlanTarget by remember { mutableStateOf<Pair<String, Double>?>(null) }
    var showCreateAppDialog by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<ApplicationListing?>(null) }
    var showPayoutDialog by remember { mutableStateOf(false) }

    val verifiedSales = (salesState as? UiState.Success)?.data?.filter { it.status == "verified" } ?: emptyList()
    val payoutsList = (payoutsState as? UiState.Success)?.data ?: emptyList()
    val grossSales = verifiedSales.sumOf { it.grossAmountBdt }
    val totalCommission = verifiedSales.sumOf { it.commissionAmountBdt }
    val netEarnings = verifiedSales.sumOf { it.developerNetBdt }
    val paidOut = payoutsList.filter { it.status == "paid" }.sumOf { it.amountBdt }
    val pendingPayout = payoutsList.filter { it.status == "pending" || it.status == "approved" }.sumOf { it.amountBdt }
    val availableBalance = (netEarnings - paidOut - pendingPayout).coerceAtLeast(0.0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Developer Studio") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        floatingActionButton = {
            if (hasActiveAccess && selectedTab == 0) {
                FloatingActionButton(
                    onClick = {
                        editingApp = null
                        showCreateAppDialog = true
                    },
                    modifier = Modifier.testTag("create_app_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Create Application")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                listOf("Apps", "Earnings", "Membership").forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title) }
                    )
                }
            }

            when (selectedTab) {
                // Tab 0: Developer Apps
                0 -> {
                    val apps = (myAppsState as? UiState.Success)?.data ?: emptyList()
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!hasActiveAccess) {
                            item {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = (if (isExpired) ArynCrimsonDark else ArynAmberDark).copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, (if (isExpired) ArynCrimsonDark else ArynAmberDark).copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.Warning, contentDescription = null, tint = if (isExpired) ArynCrimsonDark else ArynAmberDark)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isExpired) "Quarterly Membership Expired" else "Membership Required",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (isExpired) ArynCrimsonDark else ArynAmberDark
                                            )
                                            Text(
                                                text = if (isExpired) {
                                                    "New app creation & uploads are blocked. Existing published apps and buyer entitlements remain live."
                                                } else {
                                                    "Activate Quarterly (৳${settings.quarterlyPriceBdt}) or Lifetime (৳${settings.lifetimePriceBdt}) membership to publish apps."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            item {
                                Button(onClick = { selectedTab = 2 }, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (isExpired) "Renew Membership" else "Choose Membership Plan")
                                }
                            }
                        }

                        if (apps.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Filled.AttachFile,
                                    title = "No developer apps yet",
                                    subtitle = if (hasActiveAccess) {
                                        "Tap + to create a multi-platform listing, inspect a real local file's SHA-256 hash, and submit for Admin review."
                                    } else {
                                        "Once your membership is verified, you can create and manage software listings here."
                                    }
                                )
                            }
                        } else {
                            items(apps, key = { it.id }) { app ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            AppArtworkTile(app.iconKey, app.name, size = 48.dp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(app.name, style = MaterialTheme.typography.titleSmall)
                                                Text("v${app.currentVersion} • ${app.downloadsSummaryText()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            StatusPill(app.status)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            app.supportedPlatforms.take(4).forEach { PlatformBadge(it, compact = true) }
                                        }
                                        if (!app.reviewNotes.isNullOrBlank()) {
                                            Text("Admin note: ${app.reviewNotes}", style = MaterialTheme.typography.bodySmall, color = ArynAmberDark)
                                        }
                                        if (hasActiveAccess) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        editingApp = app
                                                        showCreateAppDialog = true
                                                    }
                                                ) { Text("Edit / Add Build") }
                                                if (app.status == "draft" || app.status == "changes_requested" || app.status == "rejected") {
                                                    Button(onClick = { onSaveOrSubmitApp(app, true) {} }) {
                                                        Text("Submit for Review")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Tab 1: Earnings & Payouts
                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                StatCard("Gross Sales", MarketplaceLogic.formatBdt(grossSales), ArynCyan, Modifier.weight(1f))
                                StatCard("Platform Fee", MarketplaceLogic.formatBdt(totalCommission), ArynAmberDark, Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                StatCard("Net Earnings", MarketplaceLogic.formatBdt(netEarnings), ArynEmeraldDark, Modifier.weight(1f))
                                StatCard("Available", MarketplaceLogic.formatBdt(availableBalance), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                StatCard("Pending Payout", MarketplaceLogic.formatBdt(pendingPayout), ArynAmberDark, Modifier.weight(1f))
                                StatCard("Paid Out", MarketplaceLogic.formatBdt(paidOut), ArynEmeraldDark, Modifier.weight(1f))
                            }
                        }
                        item {
                            Button(
                                onClick = { showPayoutDialog = true },
                                enabled = availableBalance >= 1.0 && !isBusy,
                                modifier = Modifier.fillMaxWidth().testTag("request_payout_button")
                            ) {
                                Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Request Payout (${MarketplaceLogic.formatBdt(availableBalance)} available)")
                            }
                        }
                        item { Text("Verified Sales Ledger", style = MaterialTheme.typography.titleMedium) }
                        if (verifiedSales.isEmpty()) {
                            item {
                                Text("No verified paid app sales yet. Commission (${settings.commissionPercent}%) is applied only to paid app sales.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            items(verifiedSales, key = { it.id }) { s ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(s.applicationName, style = MaterialTheme.typography.titleSmall)
                                            Text("+${MarketplaceLogic.formatBdt(s.developerNetBdt)}", style = MaterialTheme.typography.titleSmall, color = ArynEmeraldDark)
                                        }
                                        Text(
                                            "Gross ${MarketplaceLogic.formatBdt(s.grossAmountBdt)} − ${s.commissionRatePercent}% fee (${MarketplaceLogic.formatBdt(s.commissionAmountBdt)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        item { Text("Payout History", style = MaterialTheme.typography.titleMedium) }
                        if (payoutsList.isEmpty()) {
                            item { Text("No payout requests submitted yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            items(payoutsList, key = { it.id }) { p ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("${MarketplaceLogic.formatBdt(p.amountBdt)} via ${p.paymentMethod.uppercase()}", style = MaterialTheme.typography.titleSmall)
                                            Text(p.accountNumber + (if (!p.transactionRef.isNullOrBlank()) " • Ref: ${p.transactionRef}" else ""), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        StatusPill(p.status)
                                    }
                                }
                            }
                        }
                    }
                }

                // Tab 2: Membership Plans & Manual Payment History
                2 -> {
                    val payments = (myPaymentsState as? UiState.Success)?.data ?: emptyList()
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Banner
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier.fillMaxWidth().height(150.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_developer_studio_1797669001094),
                                        contentDescription = stringResource(R.string.cd_developer_banner),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(
                                            Brush.horizontalGradient(listOf(Color(0xE60A0D14), Color(0x800A0D14)))
                                        )
                                    )
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(18.dp),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = if (subscription?.lifetimeMember == true) "Lifetime Developer Active"
                                            else if (subscription?.hasActiveAccess() == true) "Quarterly Member Active"
                                            else if (isExpired) "Membership Expired"
                                            else "Become a Verified Developer",
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = when {
                                                subscription?.lifetimeMember == true -> "Permanent publishing access • No expiry"
                                                subscription?.hasActiveAccess() == true -> "Expires on ${MarketplaceLogic.formatDate(subscription.expiresAt)}"
                                                else -> "0% commission on membership fees • ${settings.commissionPercent}% only on paid app sales"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFCBD5E1)
                                        )
                                    }
                                }
                            }
                        }

                        // Plan A: Quarterly
                        item {
                            MembershipPlanCard(
                                title = "Quarterly Membership",
                                price = MarketplaceLogic.formatBdt(settings.quarterlyPriceBdt.toDouble()),
                                duration = "${settings.quarterlyDurationDays} Days • Manual renewal",
                                perks = listOf(
                                    "Create & publish multi-platform applications",
                                    "Renew before expiry to extend by ${settings.quarterlyDurationDays} days",
                                    "Keep existing published apps live even after expiry"
                                ),
                                accent = ArynCyan,
                                buttonLabel = if (subscription?.hasActiveAccess() == true && !subscription.lifetimeMember) "Renew +${settings.quarterlyDurationDays} Days" else "Select Quarterly",
                                onSelect = { paymentPlanTarget = "quarterly" to settings.quarterlyPriceBdt.toDouble() }
                            )
                        }

                        // Plan B: Lifetime
                        item {
                            MembershipPlanCard(
                                title = "Lifetime Membership",
                                price = MarketplaceLogic.formatBdt(settings.lifetimePriceBdt.toDouble()),
                                duration = "One-time payment • Never expires",
                                perks = listOf(
                                    "Permanent Developer Studio access without renewal",
                                    "Unlimited multi-platform builds & version updates",
                                    "Retain 95% of every verified paid application sale"
                                ),
                                accent = ArynEmeraldDark,
                                buttonLabel = if (subscription?.lifetimeMember == true) "Already Lifetime" else "Upgrade to Lifetime",
                                enabled = subscription?.lifetimeMember != true,
                                onSelect = { paymentPlanTarget = "lifetime" to settings.lifetimePriceBdt.toDouble() }
                            )
                        }

                        // Payment Configuration Info
                        item {
                            val options = MarketplaceLogic.buildPaymentOptions(settings)
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Official Manual Payment Numbers", style = MaterialTheme.typography.titleSmall)
                                    Text(settings.membershipInstructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    options.forEach { opt ->
                                        CopyablePaymentRow(opt.label, opt.number, opt.enabled, onCopiedMessage)
                                    }
                                }
                            }
                        }

                        if (payments.isNotEmpty()) {
                            item { Text("My Membership Payment History", style = MaterialTheme.typography.titleMedium) }
                            items(payments, key = { it.id }) { pay ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${pay.planType.replaceFirstChar { it.uppercase() }} • ${MarketplaceLogic.formatBdt(pay.amountBdt)}", style = MaterialTheme.typography.titleSmall)
                                            StatusPill(pay.status)
                                        }
                                        Text("${pay.paymentMethod.uppercase()} • TrxID: ${pay.transactionId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (!pay.adminNotes.isNullOrBlank()) {
                                            Text("Admin note: ${pay.adminNotes}", style = MaterialTheme.typography.bodySmall, color = ArynAmberDark)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    paymentPlanTarget?.let { (planType, amount) ->
        MembershipPaymentDialog(
            planType = planType,
            amountBdt = amount,
            settings = settings,
            onDismiss = { paymentPlanTarget = null },
            onCopied = onCopiedMessage,
            onSubmit = { method, recipient, sender, txn, note ->
                paymentPlanTarget = null
                onSubmitMembershipPayment(planType, amount, method, recipient, sender, txn, note)
            }
        )
    }

    if (showCreateAppDialog) {
        CreateEditAppDialog(
            existing = editingApp,
            allowedFormats = settings.allowedFormats,
            onDismiss = { showCreateAppDialog = false },
            onSubmit = { app, submit ->
                onSaveOrSubmitApp(app, submit) { showCreateAppDialog = false }
            }
        )
    }

    if (showPayoutDialog) {
        RequestPayoutDialog(
            availableBalance = availableBalance,
            onDismiss = { showPayoutDialog = false },
            onSubmit = { amount, method, number ->
                onRequestPayout(amount, availableBalance, method, number) { showPayoutDialog = false }
            }
        )
    }
}

private fun ApplicationListing.downloadsSummaryText(): String =
    "$downloadCount dl • ${if (pricingType == "paid") MarketplaceLogic.formatBdt(priceBdt) else "Free"}"

@Composable
private fun MembershipPlanCard(
    title: String,
    price: String,
    duration: String,
    perks: List<String>,
    accent: Color,
    buttonLabel: String,
    enabled: Boolean = true,
    onSelect: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(price, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = accent)
            }
            Text(duration, style = MaterialTheme.typography.labelMedium, color = accent)
            perks.forEach { perk ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Text(perk, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onSelect,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().testTag("select_plan_$title")
            ) {
                Text(buttonLabel)
            }
        }
    }
}

@Composable
private fun MembershipPaymentDialog(
    planType: String,
    amountBdt: Double,
    settings: PlatformSettings,
    onDismiss: () -> Unit,
    onCopied: (String) -> Unit,
    onSubmit: (method: String, recipient: String, sender: String, txnId: String, note: String) -> Unit
) {
    val options = remember(settings) { MarketplaceLogic.buildPaymentOptions(settings) }
    val enabledOptions = options.filter { it.enabled }
    var selectedIdx by remember { mutableIntStateOf(0) }
    val selected = enabledOptions.getOrNull(selectedIdx)
    var sender by remember { mutableStateOf("") }
    var txnId by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${planType.replaceFirstChar { it.uppercase() }} Payment (${MarketplaceLogic.formatBdt(amountBdt)})") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(settings.membershipInstructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                OutlinedTextField(value = sender, onValueChange = { sender = it }, label = { Text("Sender Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = txnId, onValueChange = { txnId = it }, label = { Text("Transaction ID (TrxID)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = note, onValueChange = { note = it.take(500) }, label = { Text("Optional Proof / Screenshot Link") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                Text("Pending payments never grant Developer permissions before Admin verification.", style = MaterialTheme.typography.labelSmall, color = ArynAmberDark)
            }
        },
        confirmButton = {
            Button(
                enabled = selected != null && sender.trim().length >= 4 && txnId.trim().length >= 4,
                onClick = { selected?.let { onSubmit(it.id, it.number, sender, txnId, note) } }
            ) { Text("Submit Request") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
internal fun CreateEditAppDialog(
    existing: ApplicationListing?,
    allowedFormats: List<String>,
    isAdminMode: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (ApplicationListing, submitOrPublish: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var shortDesc by remember { mutableStateOf(existing?.shortDescription ?: "") }
    var fullDesc by remember { mutableStateOf(existing?.fullDescription ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: MarketplaceLogic.CATEGORIES.first()) }
    var platforms by remember { mutableStateOf(existing?.supportedPlatforms?.toSet() ?: setOf("android")) }
    var pricingType by remember { mutableStateOf(existing?.pricingType ?: "free") }
    var priceText by remember { mutableStateOf(if ((existing?.priceBdt ?: 0.0) > 0) existing!!.priceBdt.toString() else "") }
    var version by remember { mutableStateOf(existing?.currentVersion ?: "1.0.0") }
    var arch by remember { mutableStateOf(existing?.architecture ?: "arm64-v8a") }
    var minOs by remember { mutableStateOf(existing?.minOsVersion ?: "Android 8.0+") }
    var releaseNotes by remember { mutableStateOf(existing?.releaseNotes ?: "") }
    var githubRepo by remember { mutableStateOf(existing?.githubRepoUrl ?: "") }
    var githubTag by remember { mutableStateOf(existing?.githubReleaseTag ?: "") }
    var downloadUrl by remember { mutableStateOf(existing?.downloadUrl ?: existing?.builds?.firstOrNull()?.downloadUrl.orEmpty()) }
    var iconKey by remember { mutableStateOf(existing?.iconKey) }
    var isEncodingLogo by remember { mutableStateOf(false) }
    var logoError by remember { mutableStateOf<String?>(null) }
    var inspectedPkg by remember { mutableStateOf<SelectedLocalPackage?>(null) }
    var inspectError by remember { mutableStateOf<String?>(null) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            isEncodingLogo = true
            logoError = null
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    MarketplaceLogic.encodeLogoFromUri(context, uri)
                }
                res.onSuccess { encoded ->
                    iconKey = encoded
                }.onFailure { e ->
                    logoError = e.localizedMessage ?: "Could not load selected logo."
                }
                isEncodingLogo = false
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            MarketplaceLogic.inspectLocalDocument(context, uri, allowedFormats)
                .onSuccess { pkg ->
                    inspectedPkg = pkg
                    inspectError = if (!pkg.isAllowedFormat) "Extension ${pkg.extension} is not in Admin allowed formats." else null
                    val inferredPlat = MarketplaceLogic.inferPlatformFromExtension(pkg.extension)
                    platforms = platforms + inferredPlat
                }
                .onFailure { e -> inspectError = e.message }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    isAdminMode && existing == null -> "Upload & Publish App (APK)"
                    isAdminMode && existing != null -> "Edit / Attach APK — ${existing.name}"
                    existing == null -> "Create Application"
                    else -> "Edit ${existing.name}"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // App Logo Picker (Gallery)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AppArtworkTile(
                                iconKey = iconKey,
                                appName = name.ifBlank { "App" },
                                size = 60.dp
                            )
                            if (isEncodingLogo) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("App Logo", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (iconKey?.startsWith("data:image/") == true) "Custom gallery logo ready" else "Upload a PNG, JPG, or WebP from gallery",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (iconKey?.startsWith("data:image/") == true) ArynEmeraldDark else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        logoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !isEncodingLogo,
                                    modifier = Modifier.testTag("pick_app_logo_button")
                                ) {
                                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (iconKey.isNullOrBlank()) "Upload Logo" else "Change Logo")
                                }
                                if (!iconKey.isNullOrBlank()) {
                                    IconButton(
                                        onClick = {
                                            iconKey = null
                                            logoError = null
                                        },
                                        modifier = Modifier.testTag("remove_app_logo_button")
                                    ) {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            contentDescription = "Remove app logo",
                                            tint = ArynCrimsonDark
                                        )
                                    }
                                }
                            }
                            logoError?.let { err ->
                                Text(err, style = MaterialTheme.typography.labelSmall, color = ArynCrimsonDark)
                            }
                        }
                    }
                }

                OutlinedTextField(value = name, onValueChange = { name = it.take(80) }, label = { Text("App Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = shortDesc, onValueChange = { shortDesc = it.take(180) }, label = { Text("Short Summary (5–180 chars)") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fullDesc, onValueChange = { fullDesc = it.take(3000) }, label = { Text("Full Description (10+ chars)") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())

                Text("Category", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MarketplaceLogic.CATEGORIES) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }

                Text("Supported Platforms", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MarketplaceLogic.PLATFORMS) { plat ->
                        val active = plat in platforms
                        FilterChip(
                            selected = active,
                            onClick = {
                                platforms = if (active && platforms.size > 1) platforms - plat else platforms + plat
                            },
                            label = { Text(MarketplaceLogic.formatPlatformLabel(plat)) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = pricingType == "free", onClick = { pricingType = "free" }, label = { Text("Free") })
                    FilterChip(selected = pricingType == "paid", onClick = { pricingType = "paid" }, label = { Text("Paid (BDT)") })
                }
                if (pricingType == "paid") {
                    OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Price (৳ BDT)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = version, onValueChange = { version = it }, label = { Text("Version") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = arch, onValueChange = { arch = it }, label = { Text("Arch") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = minOs, onValueChange = { minOs = it }, label = { Text("Minimum OS Version") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = releaseNotes, onValueChange = { releaseNotes = it.take(2000) }, label = { Text("Release Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = downloadUrl,
                    onValueChange = { downloadUrl = it.take(600) },
                    label = { Text("Direct Download / APK URL (HTTPS)") },
                    placeholder = { Text("https://github.com/.../app-release.apk") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Paste a direct HTTPS APK or installer URL so users can download and install this release.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(value = githubRepo, onValueChange = { githubRepo = it.take(300) }, label = { Text("GitHub Repo URL (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = githubTag, onValueChange = { githubTag = it.take(60) }, label = { Text("Release Tag (e.g., v1.0.0)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                // Real Android File Picker SHA-256 Inspection
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Select Local APK / Package (SHA-256)")
                }
                Text(
                    "Note: Selecting a local file computes its real filename, size, format & SHA-256 checksum on-device. Binary storage upload requires cloud storage or a hosted HTTPS link above.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                inspectedPkg?.let { pkg ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = if (pkg.isAllowedFormat) ArynEmeraldDark else ArynCrimsonDark, modifier = Modifier.size(14.dp))
                                Text("${pkg.fileName} (${pkg.fileSizeMb} MB)", style = MaterialTheme.typography.labelSmall)
                            }
                            Text("Type: ${MarketplaceLogic.formatClassificationLabel(pkg.classification)}", style = MaterialTheme.typography.labelSmall)
                            Text("SHA-256: ${pkg.sha256Hex.take(24)}…", style = MaterialTheme.typography.labelSmall, color = ArynEmeraldDark)
                        }
                    }
                }
                inspectError?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = ArynCrimsonDark)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val cleanDownloadUrl = downloadUrl.trim()
                val urlValid = cleanDownloadUrl.isEmpty() ||
                    cleanDownloadUrl.startsWith("https://") ||
                    cleanDownloadUrl.startsWith("http://")
                val buildListing = {
                    val pkg = inspectedPkg
                    val newBuilds = if (pkg != null && pkg.isAllowedFormat) {
                        val b = AppBuild(
                            platform = MarketplaceLogic.inferPlatformFromExtension(pkg.extension),
                            versionName = version.ifBlank { "1.0.0" },
                            versionCode = ((existing?.builds?.size ?: 0) + 1).toLong(),
                            architecture = arch.ifBlank { "arm64-v8a" },
                            packageFormat = pkg.extension,
                            fileClassification = pkg.classification,
                            fileSizeMb = pkg.fileSizeMb,
                            minOsVersion = minOs.ifBlank { "Android 8.0+" },
                            sha256Hash = pkg.sha256Hex,
                            scanStatus = if (isAdminMode) "verified" else "pending_scan",
                            originalFilename = pkg.fileName,
                            downloadUrl = cleanDownloadUrl,
                            releaseTag = githubTag
                        )
                        (existing?.builds ?: emptyList()) + b
                    } else {
                        (existing?.builds ?: emptyList()).map { b ->
                            if (cleanDownloadUrl.isNotBlank() && b.downloadUrl.isBlank()) {
                                b.copy(downloadUrl = cleanDownloadUrl)
                            } else {
                                b
                            }
                        }
                    }
                    (existing ?: ApplicationListing()).copy(
                        name = name,
                        shortDescription = shortDesc,
                        fullDescription = fullDesc,
                        category = category,
                        supportedPlatforms = platforms.toList(),
                        pricingType = pricingType,
                        priceBdt = priceText.toDoubleOrNull() ?: 0.0,
                        currentVersion = version.ifBlank { "1.0.0" },
                        architecture = arch.ifBlank { "arm64-v8a" },
                        packageFormat = inspectedPkg?.extension ?: existing?.packageFormat ?: ".apk",
                        fileClassification = inspectedPkg?.classification ?: existing?.fileClassification ?: "installable_app",
                        fileSizeMb = inspectedPkg?.fileSizeMb ?: existing?.fileSizeMb ?: 0.0,
                        minOsVersion = minOs.ifBlank { "Android 8.0+" },
                        sha256Hash = inspectedPkg?.sha256Hex ?: existing?.sha256Hash,
                        releaseNotes = releaseNotes,
                        downloadUrl = cleanDownloadUrl.ifBlank { null },
                        githubRepoUrl = githubRepo,
                        githubReleaseTag = githubTag,
                        iconKey = iconKey,
                        builds = newBuilds
                    )
                }
                val formValid = !isEncodingLogo &&
                    name.trim().length >= 2 &&
                    shortDesc.trim().length >= 5 &&
                    fullDesc.trim().length >= 10 &&
                    urlValid
                TextButton(
                    onClick = { onSubmit(buildListing(), false) },
                    enabled = formValid
                ) { Text("Draft") }
                Button(
                    onClick = { onSubmit(buildListing(), true) },
                    enabled = formValid
                ) { Text(if (isAdminMode) "Publish Now" else "Submit") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RequestPayoutDialog(
    availableBalance: Double,
    onDismiss: () -> Unit,
    onSubmit: (amount: Double, method: String, number: String) -> Unit
) {
    var amountText by remember { mutableStateOf(availableBalance.toString()) }
    var method by remember { mutableStateOf("nagad") }
    var accountNumber by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request Payout") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Available Balance: ${MarketplaceLogic.formatBdt(availableBalance)}", style = MaterialTheme.typography.titleSmall, color = ArynEmeraldDark)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("nagad", "upay", "bkash", "rocket").forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.uppercase()) })
                    }
                }
                OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("Amount (৳ BDT)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = accountNumber, onValueChange = { accountNumber = it }, label = { Text("Receiving Account Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            val amt = amountText.toDoubleOrNull() ?: 0.0
            Button(
                enabled = amt in 1.0..availableBalance && accountNumber.trim().length >= 4,
                onClick = { onSubmit(amt, method, accountNumber) }
            ) { Text("Submit Request") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
