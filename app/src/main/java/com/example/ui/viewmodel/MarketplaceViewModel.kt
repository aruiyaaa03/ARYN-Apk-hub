package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppReport
import com.example.data.ApplicationListing
import com.example.data.AuditLog
import com.example.data.DeveloperSubscription
import com.example.data.DownloadRecord
import com.example.data.MarketplaceLogic
import com.example.data.MarketplaceRepository
import com.example.data.MembershipPaymentRequest
import com.example.data.PayoutRequest
import com.example.data.PlatformSettings
import com.example.data.Purchase
import com.example.data.Review
import com.example.data.UiState
import com.example.data.UserNotification
import com.example.data.UserProfile
import com.example.data.WishlistItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MarketplaceViewModel(
    private val repository: MarketplaceRepository,
    val currentUserId: String,
    val currentUserEmail: String?,
    val currentUserEmailVerified: Boolean
) : ViewModel() {

    val isAdminUser: Boolean = currentUserEmailVerified && MarketplaceLogic.isAdminEmail(currentUserEmail)

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages = _toastMessages.asSharedFlow()

    private val _darkTheme = MutableStateFlow(true)
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedPlatform = MutableStateFlow("all")
    val selectedPlatform: StateFlow<String> = _selectedPlatform.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedPricing = MutableStateFlow("all")
    val selectedPricing: StateFlow<String> = _selectedPricing.asStateFlow()

    private val _activeAppIdForReviews = MutableStateFlow<String?>(null)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
                .onFailure { e -> _toastMessages.tryEmit(e.message ?: "Could not initialize profile") }
        }
    }

    private fun <T> Flow<T>.asUiState(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Stream error [$tag]", root)
                emit(UiState.Error(root.message ?: "Failed to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).asUiState("profile")

    val platformSettings: StateFlow<UiState<PlatformSettings>> =
        repository.observePlatformSettings(currentUserId).asUiState("settings")

    val publishedApps: StateFlow<UiState<List<ApplicationListing>>> =
        repository.observePublishedApps(currentUserId).asUiState("store_apps")

    val developerSubscription: StateFlow<UiState<DeveloperSubscription?>> =
        repository.observeDeveloperSubscription(currentUserId).asUiState("subscription")

    val developerApps: StateFlow<UiState<List<ApplicationListing>>> =
        repository.observeDeveloperApps(currentUserId).asUiState("developer_apps")

    val myMembershipPayments: StateFlow<UiState<List<MembershipPaymentRequest>>> =
        repository.observeMyMembershipPayments(currentUserId).asUiState("membership_payments")

    val myPurchases: StateFlow<UiState<List<Purchase>>> =
        repository.observeMyPurchases(currentUserId).asUiState("my_purchases")

    val developerSales: StateFlow<UiState<List<Purchase>>> =
        repository.observeDeveloperSales(currentUserId).asUiState("developer_sales")

    val developerPayouts: StateFlow<UiState<List<PayoutRequest>>> =
        repository.observeDeveloperPayouts(currentUserId).asUiState("developer_payouts")

    val downloads: StateFlow<UiState<List<DownloadRecord>>> =
        repository.observeDownloads(currentUserId).asUiState("downloads")

    val notifications: StateFlow<UiState<List<UserNotification>>> =
        repository.observeNotifications(currentUserId).asUiState("notifications")

    val wishlist: StateFlow<UiState<List<WishlistItem>>> =
        repository.observeWishlist(currentUserId).asUiState("wishlist")

    val activeAppReviews: StateFlow<UiState<List<Review>>> =
        _activeAppIdForReviews.flatMapLatest { appId ->
            if (appId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeAppReviews(appId, currentUserId)
        }.asUiState("reviews")

    // Admin-only streams (empty flows for non-admins to guarantee zero PERMISSION_DENIED)
    val adminAllApps: StateFlow<UiState<List<ApplicationListing>>> =
        (if (isAdminUser) repository.observeAllAppsAdmin(currentUserId) else flowOf(emptyList()))
            .asUiState("admin_apps")

    val adminAllUsers: StateFlow<UiState<List<UserProfile>>> =
        (if (isAdminUser) repository.observeAllUsersAdmin(currentUserId) else flowOf(emptyList()))
            .asUiState("admin_users")

    val adminAllSubscriptions: StateFlow<UiState<List<DeveloperSubscription>>> =
        (if (isAdminUser) repository.observeAllSubscriptionsAdmin(currentUserId) else flowOf(emptyList()))
            .asUiState("admin_subscriptions")

    val adminAllMembershipPayments: StateFlow<UiState<List<MembershipPaymentRequest>>> =
        (if (isAdminUser) repository.observeAllMembershipPaymentsAdmin(currentUserId) else flowOf(emptyList()))
            .asUiState("admin_membership_payments")

    val adminAllPurchases: StateFlow<UiState<List<Purchase>>> =
        (if (isAdminUser) repository.observeAllPurchasesAdmin(currentUserId) else flowOf(emptyList()))
            .asUiState("admin_purchases")

    val adminAllPayouts: StateFlow<UiState<List<PayoutRequest>>> =
        (if (isAdminUser) repository.observeAllPayoutsAdmin(currentUserId) else flowOf(emptyList()))
            .asUiState("admin_payouts")

    val adminAuditLogs: StateFlow<UiState<List<AuditLog>>> =
        (if (isAdminUser) repository.observeAuditLogsAdmin(currentUserId) else flowOf(emptyList()))
            .asUiState("admin_audit_logs")

    val adminAllReports: StateFlow<UiState<List<AppReport>>> =
        (if (isAdminUser) repository.observeAllReportsAdmin(currentUserId) else flowOf(emptyList()))
            .asUiState("admin_reports")

    fun emitMessage(message: String) {
        _toastMessages.tryEmit(message)
    }

    fun toggleDarkTheme(dark: Boolean) {
        _darkTheme.value = dark
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectPlatform(platform: String) {
        _selectedPlatform.value = platform
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun selectPricing(pricing: String) {
        _selectedPricing.value = pricing
    }

    fun setActiveReviewApp(appId: String?) {
        _activeAppIdForReviews.value = appId
    }

    private fun launchAction(successMsg: String? = null, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                block()
                    .onSuccess { if (successMsg != null) _toastMessages.tryEmit(successMsg) }
                    .onFailure { e -> _toastMessages.tryEmit(e.message ?: "Action failed. Please retry.") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateDisplayName(newName: String) {
        launchAction("Display name updated") {
            repository.updateDisplayName(newName)
        }
    }

    fun recordDownload(
        app: ApplicationListing,
        platform: String,
        version: String,
        format: String,
        sizeMb: Double
    ) {
        launchAction("Download recorded for ${app.name} (${MarketplaceLogic.formatPlatformLabel(platform)})") {
            repository.recordDownload(app, platform, version, format, sizeMb)
        }
    }

    fun submitReview(appId: String, rating: Int, comment: String) {
        launchAction("Review submitted") {
            repository.submitReview(appId, rating, comment)
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    fun toggleWishlist(app: ApplicationListing, currentlySaved: Boolean) {
        viewModelScope.launch {
            repository.toggleWishlist(app, currentlySaved)
                .onSuccess { nowSaved ->
                    _toastMessages.tryEmit(
                        if (nowSaved) "Saved ${app.name} to Wishlist"
                        else "Removed ${app.name} from Wishlist"
                    )
                }
                .onFailure { e -> _toastMessages.tryEmit(e.message ?: "Could not update wishlist") }
        }
    }

    fun removeWishlistItem(appId: String) {
        launchAction("Removed from Wishlist") {
            repository.removeWishlistItem(appId)
        }
    }

    fun submitAppReport(app: ApplicationListing, reason: String, details: String) {
        launchAction("Report submitted for Admin review. Thank you!") {
            repository.submitAppReport(app, reason, details)
        }
    }

    fun submitMembershipPayment(
        planType: String,
        amountBdt: Double,
        paymentMethod: String,
        recipientNumber: String,
        senderNumber: String,
        transactionId: String,
        proofNote: String
    ) {
        launchAction("Payment submitted — pending Admin verification") {
            repository.submitMembershipPayment(
                planType, amountBdt, paymentMethod, recipientNumber, senderNumber, transactionId, proofNote
            )
        }
    }

    fun submitPurchase(
        app: ApplicationListing,
        paymentMethod: String,
        recipientNumber: String,
        senderNumber: String,
        transactionId: String,
        commissionPercent: Double
    ) {
        launchAction("Purchase request submitted — unlocks after Admin verification") {
            repository.submitPurchase(
                app, paymentMethod, recipientNumber, senderNumber, transactionId, commissionPercent
            )
        }
    }

    fun saveOrSubmitApp(app: ApplicationListing, submitForReview: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.createOrSubmitApplication(app, submitForReview)
                    .onSuccess {
                        _toastMessages.tryEmit(
                            if (submitForReview) "App submitted for Admin review"
                            else "Draft saved"
                        )
                        onDone()
                    }
                    .onFailure { e -> _toastMessages.tryEmit(e.message ?: "Failed to save app") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun requestPayout(
        amountBdt: Double,
        availableBalanceBdt: Double,
        paymentMethod: String,
        accountNumber: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.requestPayout(amountBdt, availableBalanceBdt, paymentMethod, accountNumber)
                    .onSuccess {
                        _toastMessages.tryEmit("Payout request submitted")
                        onDone()
                    }
                    .onFailure { e -> _toastMessages.tryEmit(e.message ?: "Payout request failed") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- Admin Actions ---

    fun adminReviewMembership(payment: MembershipPaymentRequest, approve: Boolean, notes: String, quarterlyDays: Int) {
        launchAction(if (approve) "Membership approved & activated" else "Payment rejected") {
            repository.adminReviewMembershipPayment(payment, approve, notes, quarterlyDays)
        }
    }

    fun adminReviewApp(app: ApplicationListing, status: String, notes: String, verified: Boolean, featured: Boolean) {
        launchAction("${app.name} updated to ${MarketplaceLogic.formatStatusLabel(status)}") {
            repository.adminReviewApplication(app, status, notes, verified, featured)
        }
    }

    fun adminSaveOrPublishApp(app: ApplicationListing, publishImmediately: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.adminSaveOrPublishApplication(app, publishImmediately)
                    .onSuccess {
                        _toastMessages.tryEmit(
                            if (publishImmediately) "${app.name} published to Store!"
                            else "Draft saved"
                        )
                        onDone()
                    }
                    .onFailure { e -> _toastMessages.tryEmit(e.message ?: "Failed to save app") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun adminDeleteApp(app: ApplicationListing) {
        launchAction("Deleted ${app.name}") {
            repository.adminDeleteApplication(app)
        }
    }

    fun adminResolveReport(report: AppReport, newStatus: String, notes: String) {
        launchAction("Report marked as ${MarketplaceLogic.formatStatusLabel(newStatus)}") {
            repository.adminResolveReport(report, newStatus, notes)
        }
    }

    fun adminVerifyPurchase(purchase: Purchase, verify: Boolean, notes: String) {
        launchAction(if (verify) "Purchase verified & entitlement granted" else "Purchase rejected") {
            repository.adminVerifyPurchase(purchase, verify, notes)
        }
    }

    fun adminProcessPayout(payout: PayoutRequest, newStatus: String, txnRef: String, notes: String) {
        launchAction("Payout marked as ${MarketplaceLogic.formatStatusLabel(newStatus)}") {
            repository.adminProcessPayout(payout, newStatus, txnRef, notes)
        }
    }

    fun adminSaveSettings(settings: PlatformSettings) {
        launchAction("Platform payment & commission settings saved") {
            repository.updatePlatformSettings(settings)
        }
    }

    fun adminSeedCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.seedInitialCatalogIfEmpty()
                    .onSuccess { count ->
                        if (count > 0) _toastMessages.tryEmit("Published $count ARYN starter applications!")
                        else _toastMessages.tryEmit("Catalog already has applications.")
                    }
                    .onFailure { e -> _toastMessages.tryEmit(e.message ?: "Could not initialize starter catalog") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    companion object {
        private const val TAG = "MarketplaceVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
