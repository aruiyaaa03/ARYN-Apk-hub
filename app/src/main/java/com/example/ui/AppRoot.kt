package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.MaterialTheme
import kotlinx.coroutines.delay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.ApplicationListing
import com.example.data.MarketplaceRepository
import com.example.data.PlatformSettings
import com.example.data.UiState
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.AppDetailScreen
import com.example.ui.screens.DeveloperStudioScreen
import com.example.ui.screens.ExploreSearchScreen
import com.example.ui.screens.HomeStoreScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.ArynTheme
import com.example.ui.viewmodel.MarketplaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val MAIN_TABS = listOf(
    NavTab("Store", Icons.Filled.Storefront, Icons.Outlined.Storefront),
    NavTab("Explore", Icons.Filled.Explore, Icons.Outlined.Explore),
    NavTab("Library", Icons.Filled.Download, Icons.Outlined.Download),
    NavTab("Profile", Icons.Filled.Person, Icons.Outlined.Person)
)

private sealed interface OverlayRoute {
    data object None : OverlayRoute
    data class AppDetail(val app: ApplicationListing) : OverlayRoute
    data object DeveloperStudio : OverlayRoute
    data object AdminConsole : OverlayRoute
}

@Composable
fun AppRoot() {
    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        delay(1150L)
        showSplash = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val user = currentUser
        if (user == null) {
            ArynTheme(darkTheme = true) {
                AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
            }
        } else {
            key(user.uid) {
                val viewModel: MarketplaceViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            MarketplaceViewModel(
                                repository = MarketplaceRepository(db),
                                currentUserId = user.uid,
                                currentUserEmail = user.email,
                                currentUserEmailVerified = user.isEmailVerified
                            )
                        }
                    }
                )
                AuthenticatedAppShell(
                    viewModel = viewModel,
                    onSignedOut = { currentUser = null }
                )
            }
        }

        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut(animationSpec = tween(350))
        ) {
            ArynSplashScreen()
        }
    }
}

@Composable
private fun ArynSplashScreen() {
    val scale = remember { Animatable(0.82f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(420))
        scale.animateTo(1f, animationSpec = tween(520))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1A1014), Color(0xFF0A0D14))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .scale(scale.value)
                .alpha(alpha.value)
        ) {
            Image(
                painter = painterResource(id = R.drawable.aryn_brand_logo),
                contentDescription = stringResource(R.string.cd_brand_logo),
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(210.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "BY ARYN ZYQOR",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF94A3B8)
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    viewModel: MarketplaceViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val settingsState by viewModel.platformSettings.collectAsStateWithLifecycle()
    val publishedAppsState by viewModel.publishedApps.collectAsStateWithLifecycle()
    val subscriptionState by viewModel.developerSubscription.collectAsStateWithLifecycle()
    val devAppsState by viewModel.developerApps.collectAsStateWithLifecycle()
    val myMemPaymentsState by viewModel.myMembershipPayments.collectAsStateWithLifecycle()
    val myPurchasesState by viewModel.myPurchases.collectAsStateWithLifecycle()
    val devSalesState by viewModel.developerSales.collectAsStateWithLifecycle()
    val devPayoutsState by viewModel.developerPayouts.collectAsStateWithLifecycle()
    val downloadsState by viewModel.downloads.collectAsStateWithLifecycle()
    val wishlistState by viewModel.wishlist.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()
    val reviewsState by viewModel.activeAppReviews.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedPlatform by viewModel.selectedPlatform.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedPricing by viewModel.selectedPricing.collectAsStateWithLifecycle()

    val adminUsersState by viewModel.adminAllUsers.collectAsStateWithLifecycle()
    val adminSubsState by viewModel.adminAllSubscriptions.collectAsStateWithLifecycle()
    val adminAppsState by viewModel.adminAllApps.collectAsStateWithLifecycle()
    val adminMemPaymentsState by viewModel.adminAllMembershipPayments.collectAsStateWithLifecycle()
    val adminPurchasesState by viewModel.adminAllPurchases.collectAsStateWithLifecycle()
    val adminPayoutsState by viewModel.adminAllPayouts.collectAsStateWithLifecycle()
    val adminAuditLogsState by viewModel.adminAuditLogs.collectAsStateWithLifecycle()
    val adminReportsState by viewModel.adminAllReports.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var libraryInitialTab by remember { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }

    LaunchedEffect(viewModel) {
        viewModel.toastMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(overlay) {
        val targetAppId = (overlay as? OverlayRoute.AppDetail)?.app?.id
        viewModel.setActiveReviewApp(targetAppId)
    }

    val settings = (settingsState as? UiState.Success)?.data ?: PlatformSettings()
    val userProfile = (userProfileState as? UiState.Success)?.data
    val subscription = (subscriptionState as? UiState.Success)?.data
    val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val unreadCount = notifications.count { !it.readState }
    val myPurchases = (myPurchasesState as? UiState.Success)?.data ?: emptyList()

    // Keep AppDetail live-synced with publishedApps stream when open
    val liveDetailApp = (overlay as? OverlayRoute.AppDetail)?.let { detail ->
        (publishedAppsState as? UiState.Success)?.data?.firstOrNull { it.id == detail.app.id } ?: detail.app
    }

    ArynTheme(darkTheme = darkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && overlay is OverlayRoute.None) {
                        NavigationBar {
                            MAIN_TABS.forEachIndexed { idx, tab ->
                                NavigationBarItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    icon = {
                                        val iconVec = if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon
                                        if (idx == 2 && unreadCount > 0) {
                                            BadgedBox(badge = { Badge { Text(unreadCount.coerceAtMost(99).toString()) } }) {
                                                Icon(iconVec, contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(iconVec, contentDescription = tab.label)
                                        }
                                    },
                                    label = { Text(tab.label, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && overlay is OverlayRoute.None) {
                        NavigationRail {
                            MAIN_TABS.forEachIndexed { idx, tab ->
                                NavigationRailItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    icon = {
                                        val iconVec = if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon
                                        Icon(iconVec, contentDescription = tab.label)
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }

                    when (val currentOverlay = overlay) {
                        is OverlayRoute.AppDetail -> {
                            val app = liveDetailApp ?: currentOverlay.app
                            val wishlistItems = (wishlistState as? UiState.Success)?.data ?: emptyList()
                            val isSaved = wishlistItems.any { it.applicationId == app.id }
                            AppDetailScreen(
                                app = app,
                                settings = settings,
                                existingPurchase = myPurchases.firstOrNull { it.applicationId == app.id },
                                reviewsState = reviewsState,
                                currentUserId = viewModel.currentUserId,
                                isWishlisted = isSaved,
                                isBusy = isBusy,
                                onBack = { overlay = OverlayRoute.None },
                                onToggleWishlist = { viewModel.toggleWishlist(app, isSaved) },
                                onDownloadBuild = { platform, version, format, sizeMb ->
                                    viewModel.recordDownload(app, platform, version, format, sizeMb)
                                },
                                onSubmitPurchase = { method, recipient, sender, txn ->
                                    viewModel.submitPurchase(
                                        app, method, recipient, sender, txn, settings.commissionPercent
                                    )
                                },
                                onSubmitReview = { rating, comment ->
                                    viewModel.submitReview(app.id, rating, comment)
                                },
                                onSubmitReport = { reason, details ->
                                    viewModel.submitAppReport(app, reason, details)
                                },
                                onCopiedMessage = viewModel::emitMessage
                            )
                        }
                        OverlayRoute.DeveloperStudio -> {
                            DeveloperStudioScreen(
                                settings = settings,
                                subscription = subscription,
                                isAdminUser = viewModel.isAdminUser,
                                myAppsState = devAppsState,
                                myPaymentsState = myMemPaymentsState,
                                salesState = devSalesState,
                                payoutsState = devPayoutsState,
                                isBusy = isBusy,
                                onBack = { overlay = OverlayRoute.None },
                                onSubmitMembershipPayment = viewModel::submitMembershipPayment,
                                onSaveOrSubmitApp = viewModel::saveOrSubmitApp,
                                onRequestPayout = viewModel::requestPayout,
                                onCopiedMessage = viewModel::emitMessage
                            )
                        }
                        OverlayRoute.AdminConsole -> {
                            if (viewModel.isAdminUser) {
                                AdminConsoleScreen(
                                    settings = settings,
                                    usersState = adminUsersState,
                                    subsState = adminSubsState,
                                    appsState = adminAppsState,
                                    membershipPaymentsState = adminMemPaymentsState,
                                    purchasesState = adminPurchasesState,
                                    payoutsState = adminPayoutsState,
                                    auditLogsState = adminAuditLogsState,
                                    reportsState = adminReportsState,
                                    isBusy = isBusy,
                                    onBack = { overlay = OverlayRoute.None },
                                    onReviewMembership = { payment, approve, notes ->
                                        viewModel.adminReviewMembership(
                                            payment, approve, notes, settings.quarterlyDurationDays.toInt()
                                        )
                                    },
                                    onReviewApp = viewModel::adminReviewApp,
                                    onVerifyPurchase = viewModel::adminVerifyPurchase,
                                    onProcessPayout = viewModel::adminProcessPayout,
                                    onSaveSettings = viewModel::adminSaveSettings,
                                    onSeedCatalog = viewModel::adminSeedCatalog,
                                    onSaveOrPublishApp = viewModel::adminSaveOrPublishApp,
                                    onDeleteApp = viewModel::adminDeleteApp,
                                    onResolveReport = viewModel::adminResolveReport
                                )
                            } else {
                                overlay = OverlayRoute.None
                            }
                        }
                        OverlayRoute.None -> {
                            when (selectedTab) {
                                0 -> HomeStoreScreen(
                                    appsState = publishedAppsState,
                                    selectedPlatform = selectedPlatform,
                                    unreadNotifications = unreadCount,
                                    isAdminUser = viewModel.isAdminUser,
                                    onPlatformSelected = viewModel::selectPlatform,
                                    onOpenSearch = { selectedTab = 1 },
                                    onOpenNotifications = {
                                        libraryInitialTab = 3
                                        selectedTab = 2
                                    },
                                    onOpenApp = { overlay = OverlayRoute.AppDetail(it) },
                                    onSeedCatalog = viewModel::adminSeedCatalog
                                )
                                1 -> ExploreSearchScreen(
                                    appsState = publishedAppsState,
                                    searchQuery = searchQuery,
                                    selectedPlatform = selectedPlatform,
                                    selectedCategory = selectedCategory,
                                    selectedPricing = selectedPricing,
                                    onSearchChanged = viewModel::updateSearchQuery,
                                    onPlatformSelected = viewModel::selectPlatform,
                                    onCategorySelected = viewModel::selectCategory,
                                    onPricingSelected = viewModel::selectPricing,
                                    onOpenApp = { overlay = OverlayRoute.AppDetail(it) }
                                )
                                2 -> LibraryScreen(
                                    downloadsState = downloadsState,
                                    purchasesState = myPurchasesState,
                                    wishlistState = wishlistState,
                                    notificationsState = notificationsState,
                                    initialTab = libraryInitialTab,
                                    onMarkNotificationRead = viewModel::markNotificationRead,
                                    onOpenWishlistApp = { appId ->
                                        val match = (publishedAppsState as? UiState.Success)?.data?.firstOrNull { it.id == appId }
                                        if (match != null) {
                                            overlay = OverlayRoute.AppDetail(match)
                                        } else {
                                            viewModel.emitMessage("This saved app is no longer published.")
                                        }
                                    },
                                    onRemoveWishlist = viewModel::removeWishlistItem
                                )
                                3 -> ProfileScreen(
                                    userProfile = userProfile,
                                    userEmail = viewModel.currentUserEmail,
                                    subscription = subscription,
                                    isAdminUser = viewModel.isAdminUser,
                                    darkTheme = darkTheme,
                                    onToggleTheme = viewModel::toggleDarkTheme,
                                    onUpdateDisplayName = viewModel::updateDisplayName,
                                    onOpenDeveloperStudio = { overlay = OverlayRoute.DeveloperStudio },
                                    onOpenAdminConsole = {
                                        if (viewModel.isAdminUser) overlay = OverlayRoute.AdminConsole
                                    },
                                    onSignOut = {
                                        signOut(credentialManager, scope, onSignedOut)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
