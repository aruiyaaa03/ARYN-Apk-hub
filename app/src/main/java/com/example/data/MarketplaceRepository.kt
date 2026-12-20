package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class MarketplaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun <T> Flow<T>.logFirestoreErrors(
        expectedUid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val ex = fsError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(ex, operationType, path)
        }
        throw error
    }

    // --- Profile & Settings ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.GET, path)
        )
    }

    fun observePlatformSettings(userId: String): Flow<PlatformSettings> = flow {
        val path = "platform_settings/marketplace"
        emitAll(
            db.collection("platform_settings").document("marketplace")
                .snapshots()
                .map { snap ->
                    snap.toObject(PlatformSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: PlatformSettings()
                }
                .logFirestoreErrors(userId, OperationType.GET, path)
        )
    }

    fun observeDeveloperSubscription(userId: String): Flow<DeveloperSubscription?> = flow {
        val path = "developer_subscriptions/$userId"
        emitAll(
            db.collection("developer_subscriptions").document(userId)
                .snapshots()
                .map { snap ->
                    snap.toObject(DeveloperSubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(userId, OperationType.GET, path)
        )
    }

    suspend fun ensureUserProfile(): Result<Unit> = runCatching {
        val user = auth.currentUser ?: error("Not signed in")
        val docRef = db.collection("users").document(user.uid)
        val snap = docRef.get().await()
        if (!snap.exists()) {
            val payload = mapOf(
                "userId" to user.uid,
                "displayName" to (user.displayName?.take(80)?.ifBlank { null } ?: "ARYN User"),
                "email" to (user.email?.take(160) ?: "${user.uid}@user.aryn.app"),
                "photoUrl" to user.photoUrl?.toString()?.take(600),
                "role" to "user",
                "accountStatus" to "active",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            addNotificationInternal(
                userId = user.uid,
                title = "Welcome to ARYN App Store",
                body = "Your account is active. Browse verified multi-platform software or apply for Developer Membership.",
                type = "system"
            )
        }
        // Admin bootstrap for initial settings if absent
        if (MarketplaceLogic.isAdminEmail(user.email) && user.isEmailVerified) {
            val settingsRef = db.collection("platform_settings").document("marketplace")
            if (!settingsRef.get().await().exists()) {
                updatePlatformSettings(PlatformSettings()).getOrThrow()
            }
        }
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid ?: "anon"}")
    }

    suspend fun updateDisplayName(newName: String): Result<Unit> = try {
        val uid = requireUserId()
        val clean = newName.trim()
        require(clean.length in 2..80) { "Display name must be between 2 and 80 characters." }
        db.collection("users").document(uid).update(
            mapOf(
                "displayName" to clean,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
        Result.failure(e)
    }

    // --- Applications ---

    fun observePublishedApps(userId: String): Flow<List<ApplicationListing>> = flow {
        val path = "applications"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "published")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ApplicationListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.featured }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeDeveloperApps(developerId: String): Flow<List<ApplicationListing>> = flow {
        val path = "applications"
        emitAll(
            db.collection(path)
                .whereEqualTo("developerId", developerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ApplicationListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(developerId, OperationType.LIST, path)
        )
    }

    fun observeAllAppsAdmin(adminUid: String): Flow<List<ApplicationListing>> = flow {
        val path = "applications"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ApplicationListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(adminUid, OperationType.LIST, path)
        )
    }

    fun observeAppReviews(appId: String, userId: String): Flow<List<Review>> = flow {
        val path = "reviews"
        emitAll(
            db.collection(path)
                .whereEqualTo("applicationId", appId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Review::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun createOrSubmitApplication(
        app: ApplicationListing,
        submitForReview: Boolean
    ): Result<String> {
        var docPath = "applications"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser!!
            val cleanName = app.name.trim()
            require(cleanName.length in 2..80) { "App name must be 2–80 characters." }
            require(app.shortDescription.trim().length in 5..180) { "Short description must be 5–180 characters." }
            require(app.fullDescription.trim().length in 10..3000) { "Full description must be 10–3000 characters." }
            require(app.supportedPlatforms.isNotEmpty()) { "Select at least one platform." }
            if (app.pricingType == "paid") {
                require(app.priceBdt > 0.0) { "Paid apps must have a price greater than ৳0." }
            }
            val ref = if (app.id.isNotBlank()) {
                db.collection("applications").document(app.id)
            } else {
                db.collection("applications").document()
            }
            docPath = ref.path
            val targetStatus = if (submitForReview) "pending_review" else "draft"
            val buildsPayload = app.builds.take(12).map { b ->
                mapOf(
                    "platform" to b.platform,
                    "versionName" to b.versionName,
                    "versionCode" to b.versionCode,
                    "architecture" to b.architecture,
                    "packageFormat" to b.packageFormat,
                    "fileClassification" to b.fileClassification,
                    "fileSizeMb" to b.fileSizeMb,
                    "minOsVersion" to b.minOsVersion,
                    "sha256Hash" to b.sha256Hash,
                    "scanStatus" to b.scanStatus,
                    "originalFilename" to b.originalFilename,
                    "downloadUrl" to b.downloadUrl,
                    "releaseTag" to b.releaseTag
                )
            }
            if (app.id.isBlank()) {
                val devName = (user.displayName?.ifBlank { null } ?: "ARYN Developer").take(80)
                val safeHandle = MarketplaceLogic.slugify(devName).replace("-", "")
                val devUsername = (if (safeHandle.length >= 3) safeHandle else "dev_${uid.take(6)}").take(40)
                val payload = mapOf(
                    "developerId" to uid,
                    "developerName" to devName,
                    "developerUsername" to devUsername,
                    "name" to cleanName,
                    "slug" to MarketplaceLogic.slugify(cleanName),
                    "shortDescription" to app.shortDescription.trim(),
                    "fullDescription" to app.fullDescription.trim(),
                    "category" to app.category,
                    "supportedPlatforms" to app.supportedPlatforms.take(6),
                    "pricingType" to app.pricingType,
                    "priceBdt" to if (app.pricingType == "paid") app.priceBdt else 0.0,
                    "currency" to "BDT",
                    "status" to targetStatus,
                    "currentVersion" to app.currentVersion.trim().ifBlank { "1.0.0" }.take(30),
                    "architecture" to app.architecture.trim().ifBlank { "arm64-v8a" }.take(60),
                    "packageFormat" to app.packageFormat.trim().ifBlank { ".apk" }.take(30),
                    "fileClassification" to app.fileClassification,
                    "fileSizeMb" to app.fileSizeMb.coerceAtLeast(0.0),
                    "minOsVersion" to app.minOsVersion.trim().ifBlank { "Android 8.0+" }.take(40),
                    "sha256Hash" to app.sha256Hash?.take(128)?.ifBlank { null },
                    "releaseNotes" to app.releaseNotes?.take(2000)?.ifBlank { null },
                    "downloadUrl" to app.downloadUrl?.take(600)?.ifBlank { null },
                    "githubRepoUrl" to app.githubRepoUrl?.take(300)?.ifBlank { null },
                    "githubReleaseTag" to app.githubReleaseTag?.take(60)?.ifBlank { null },
                    "iconKey" to MarketplaceLogic.sanitizeIconValue(app.iconKey),
                    "downloadCount" to 0L,
                    "ratingAvg" to 0.0,
                    "ratingCount" to 0L,
                    "verified" to false,
                    "featured" to false,
                    "builds" to buildsPayload,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "slug" to MarketplaceLogic.slugify(cleanName),
                    "shortDescription" to app.shortDescription.trim(),
                    "fullDescription" to app.fullDescription.trim(),
                    "category" to app.category,
                    "supportedPlatforms" to app.supportedPlatforms.take(6),
                    "pricingType" to app.pricingType,
                    "priceBdt" to if (app.pricingType == "paid") app.priceBdt else 0.0,
                    "status" to targetStatus,
                    "currentVersion" to app.currentVersion.trim().ifBlank { "1.0.0" }.take(30),
                    "architecture" to app.architecture.trim().ifBlank { "arm64-v8a" }.take(60),
                    "packageFormat" to app.packageFormat.trim().ifBlank { ".apk" }.take(30),
                    "fileClassification" to app.fileClassification,
                    "fileSizeMb" to app.fileSizeMb.coerceAtLeast(0.0),
                    "minOsVersion" to app.minOsVersion.trim().ifBlank { "Android 8.0+" }.take(40),
                    "builds" to buildsPayload,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                app.sha256Hash?.take(128)?.ifBlank { null }?.let { updates["sha256Hash"] = it }
                app.releaseNotes?.take(2000)?.ifBlank { null }?.let { updates["releaseNotes"] = it }
                app.downloadUrl?.take(600)?.ifBlank { null }?.let { updates["downloadUrl"] = it }
                app.githubRepoUrl?.take(300)?.ifBlank { null }?.let { updates["githubRepoUrl"] = it }
                app.githubReleaseTag?.take(60)?.ifBlank { null }?.let { updates["githubReleaseTag"] = it }
                updates["iconKey"] = MarketplaceLogic.sanitizeIconValue(app.iconKey) ?: FieldValue.delete()
                ref.update(updates).await()
            }

            if (submitForReview) {
                addNotificationInternal(
                    userId = uid,
                    title = "Application Submitted",
                    body = "$cleanName has been submitted for Admin review and security verification.",
                    type = "application"
                )
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordDownload(app: ApplicationListing, platform: String, version: String, format: String, sizeMb: Double): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Please sign in first."))
        return try {
            val dlRef = db.collection("users").document(uid).collection("downloads").document()
            val payload = mapOf(
                "applicationId" to app.id,
                "applicationName" to app.name.take(100),
                "platform" to platform.take(30),
                "versionName" to version.take(30),
                "packageFormat" to format.take(30),
                "fileSizeMb" to sizeMb.coerceAtLeast(0.0),
                "downloadedAt" to FieldValue.serverTimestamp()
            )
            dlRef.set(payload).await()
            db.collection("applications").document(app.id).update(
                mapOf(
                    "downloadCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/downloads")
            Result.failure(e)
        }
    }

    // --- Downloads & Notifications ---

    fun observeDownloads(userId: String): Flow<List<DownloadRecord>> = flow {
        val path = "users/$userId/downloads"
        emitAll(
            db.collection("users").document(userId).collection("downloads")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DownloadRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.downloadedAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeNotifications(userId: String): Flow<List<UserNotification>> = flow {
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid)
            .collection("notifications").document(notificationId)
            .update("readState", true)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/notifications/$notificationId")
        Result.failure(e)
    }

    private suspend fun addNotificationInternal(
        userId: String,
        title: String,
        body: String,
        type: String
    ) {
        runCatching {
            val payload = mapOf(
                "title" to title.take(120),
                "body" to body.take(600),
                "type" to type,
                "readState" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(userId).collection("notifications").document().set(payload).await()
        }
    }

    // --- Reviews ---

    suspend fun submitReview(appId: String, rating: Int, comment: String): Result<Unit> = try {
        val uid = requireUserId()
        val user = auth.currentUser!!
        val cleanComment = comment.trim()
        require(rating in 1..5) { "Rating must be between 1 and 5." }
        require(cleanComment.length in 2..600) { "Review comment must be 2–600 characters." }
        val reviewId = "${appId}_${uid}"
        val ref = db.collection("reviews").document(reviewId)
        val snap = ref.get().await()
        if (snap.exists()) {
            ref.update(
                mapOf(
                    "rating" to rating.toLong(),
                    "comment" to cleanComment,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val payload = mapOf(
                "applicationId" to appId,
                "userId" to uid,
                "userName" to (user.displayName?.ifBlank { null } ?: "ARYN User").take(80),
                "rating" to rating.toLong(),
                "comment" to cleanComment,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "reviews/${appId}_${auth.currentUser?.uid}")
        Result.failure(e)
    }

    // --- Membership Payments ---

    fun observeMyMembershipPayments(userId: String): Flow<List<MembershipPaymentRequest>> = flow {
        val path = "membership_payments"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MembershipPaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun submitMembershipPayment(
        planType: String,
        amountBdt: Double,
        paymentMethod: String,
        recipientNumber: String,
        senderNumber: String,
        transactionId: String,
        proofNote: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val user = auth.currentUser!!
        require(planType in setOf("quarterly", "lifetime")) { "Invalid plan selected." }
        require(senderNumber.trim().length in 4..40) { "Enter a valid sender number." }
        require(transactionId.trim().length in 4..80) { "Enter a valid Transaction ID." }
        val payload = mapOf(
            "userId" to uid,
            "userDisplayName" to (user.displayName?.ifBlank { null } ?: "ARYN Developer").take(80),
            "userEmail" to (user.email ?: "${uid}@user.aryn.app").take(160),
            "planType" to planType,
            "amountBdt" to amountBdt,
            "paymentMethod" to paymentMethod,
            "recipientNumber" to recipientNumber.trim().take(40),
            "senderNumber" to senderNumber.trim().take(40),
            "transactionId" to transactionId.trim().take(80),
            "proofNote" to proofNote.trim().take(500).ifBlank { null },
            "status" to "pending",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("membership_payments").document().set(payload).await()
        addNotificationInternal(
            userId = uid,
            title = "Membership Payment Submitted",
            body = "Your ${planType.replaceFirstChar { it.uppercase() }} request (${MarketplaceLogic.formatBdt(amountBdt)}, Txn: ${transactionId.trim()}) is pending Admin verification.",
            type = "membership"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "membership_payments")
        Result.failure(e)
    }

    // --- Purchases (5% Commission Snapshot) ---

    fun observeMyPurchases(userId: String): Flow<List<Purchase>> = flow {
        val path = "purchases"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Purchase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeDeveloperSales(developerId: String): Flow<List<Purchase>> = flow {
        val path = "purchases"
        emitAll(
            db.collection(path)
                .whereEqualTo("developerId", developerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Purchase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(developerId, OperationType.LIST, path)
        )
    }

    suspend fun submitPurchase(
        app: ApplicationListing,
        paymentMethod: String,
        recipientNumber: String,
        senderNumber: String,
        transactionId: String,
        commissionPercent: Double
    ): Result<Unit> = try {
        val uid = requireUserId()
        val user = auth.currentUser!!
        require(app.pricingType == "paid" && app.priceBdt > 0.0) { "This app is free to download." }
        require(senderNumber.trim().length in 4..40) { "Enter a valid sender number." }
        require(transactionId.trim().length in 4..80) { "Enter a valid Transaction ID." }

        val purchaseId = "${uid}_${app.id}"
        val existingSnap = db.collection("purchases").document(purchaseId).get().await()
        if (existingSnap.exists()) {
            val status = existingSnap.getString("status")
            if (status == "verified" || status == "pending") {
                return Result.failure(IllegalStateException("A purchase request for this app is already $status."))
            }
        }

        val breakdown = MarketplaceLogic.calculateCommission(app.priceBdt, commissionPercent)
        val payload = mapOf(
            "userId" to uid,
            "userEmail" to (user.email ?: "${uid}@user.aryn.app").take(160),
            "userDisplayName" to (user.displayName?.ifBlank { null } ?: "ARYN User").take(80),
            "applicationId" to app.id,
            "applicationName" to app.name.take(100),
            "developerId" to app.developerId,
            "paymentMethod" to paymentMethod,
            "recipientNumber" to recipientNumber.trim().take(40),
            "senderNumber" to senderNumber.trim().take(40),
            "transactionId" to transactionId.trim().take(80),
            "grossAmountBdt" to breakdown.grossBdt,
            "commissionRatePercent" to breakdown.ratePercent,
            "commissionAmountBdt" to breakdown.commissionBdt,
            "developerNetBdt" to breakdown.developerNetBdt,
            "status" to "pending",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("purchases").document(purchaseId).set(payload).await()
        addNotificationInternal(
            userId = uid,
            title = "Purchase Request Submitted",
            body = "${app.name} (${MarketplaceLogic.formatBdt(breakdown.grossBdt)}) is awaiting Admin verification.",
            type = "purchase"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "purchases")
        Result.failure(e)
    }

    // --- Developer Payouts ---

    fun observeDeveloperPayouts(developerId: String): Flow<List<PayoutRequest>> = flow {
        val path = "payout_requests"
        emitAll(
            db.collection(path)
                .whereEqualTo("developerId", developerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PayoutRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(developerId, OperationType.LIST, path)
        )
    }

    suspend fun requestPayout(
        amountBdt: Double,
        availableBalanceBdt: Double,
        paymentMethod: String,
        accountNumber: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val user = auth.currentUser!!
        require(amountBdt >= 1.0) { "Minimum payout amount is ৳1." }
        require(amountBdt <= availableBalanceBdt) { "Requested amount exceeds available balance (${MarketplaceLogic.formatBdt(availableBalanceBdt)})." }
        require(accountNumber.trim().length in 4..40) { "Enter a valid payout number." }
        val payload = mapOf(
            "developerId" to uid,
            "developerName" to (user.displayName?.ifBlank { null } ?: "ARYN Developer").take(80),
            "developerEmail" to (user.email ?: "${uid}@user.aryn.app").take(160),
            "amountBdt" to amountBdt,
            "paymentMethod" to paymentMethod,
            "accountNumber" to accountNumber.trim().take(40),
            "status" to "pending",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("payout_requests").document().set(payload).await()
        addNotificationInternal(
            userId = uid,
            title = "Payout Request Submitted",
            body = "Your withdrawal request for ${MarketplaceLogic.formatBdt(amountBdt)} via ${paymentMethod.uppercase()} is under review.",
            type = "payout"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "payout_requests")
        Result.failure(e)
    }

    // --- Admin Streams & Privileged Actions ---

    fun observeAllUsersAdmin(adminUid: String): Flow<List<UserProfile>> = flow {
        emitAll(
            db.collection("users").snapshots()
                .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(adminUid, OperationType.LIST, "users")
        )
    }

    fun observeAllSubscriptionsAdmin(adminUid: String): Flow<List<DeveloperSubscription>> = flow {
        emitAll(
            db.collection("developer_subscriptions").snapshots()
                .map { snap -> snap.toObjects(DeveloperSubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(adminUid, OperationType.LIST, "developer_subscriptions")
        )
    }

    fun observeAllMembershipPaymentsAdmin(adminUid: String): Flow<List<MembershipPaymentRequest>> = flow {
        emitAll(
            db.collection("membership_payments").snapshots()
                .map { snap ->
                    snap.toObjects(MembershipPaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(adminUid, OperationType.LIST, "membership_payments")
        )
    }

    fun observeAllPurchasesAdmin(adminUid: String): Flow<List<Purchase>> = flow {
        emitAll(
            db.collection("purchases").snapshots()
                .map { snap ->
                    snap.toObjects(Purchase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(adminUid, OperationType.LIST, "purchases")
        )
    }

    fun observeAllPayoutsAdmin(adminUid: String): Flow<List<PayoutRequest>> = flow {
        emitAll(
            db.collection("payout_requests").snapshots()
                .map { snap ->
                    snap.toObjects(PayoutRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(adminUid, OperationType.LIST, "payout_requests")
        )
    }

    fun observeAuditLogsAdmin(adminUid: String): Flow<List<AuditLog>> = flow {
        emitAll(
            db.collection("audit_logs").snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(adminUid, OperationType.LIST, "audit_logs")
        )
    }

    suspend fun adminReviewMembershipPayment(
        payment: MembershipPaymentRequest,
        approve: Boolean,
        adminNotes: String,
        quarterlyDays: Int = 90
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        val adminEmail = auth.currentUser?.email ?: "admin@aryn.app"
        val newStatus = if (approve) "approved" else "rejected"
        val updates = mutableMapOf<String, Any>(
            "status" to newStatus,
            "reviewedBy" to adminUid,
            "reviewedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (adminNotes.isNotBlank()) updates["adminNotes"] = adminNotes.trim().take(500)
        db.collection("membership_payments").document(payment.id).update(updates).await()

        if (approve) {
            val subRef = db.collection("developer_subscriptions").document(payment.userId)
            val existingSub = subRef.get().await().toObject(DeveloperSubscription::class.java)
            val isLifetime = payment.planType == "lifetime"
            val nowMs = System.currentTimeMillis()
            val subPayload = mutableMapOf<String, Any>(
                "userId" to payment.userId,
                "displayName" to payment.userDisplayName.take(80),
                "planType" to payment.planType,
                "status" to "active",
                "pricePaidBdt" to ((existingSub?.pricePaidBdt ?: 0.0) + payment.amountBdt),
                "lifetimeMember" to (isLifetime || existingSub?.lifetimeMember == true),
                "startedAt" to (existingSub?.startedAt ?: FieldValue.serverTimestamp()),
                "createdAt" to (existingSub?.createdAt ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!isLifetime && existingSub?.lifetimeMember != true) {
                val baseMs = maxOf(existingSub?.expiresAt?.toDate()?.time ?: nowMs, nowMs)
                val cal = Calendar.getInstance().apply {
                    timeInMillis = baseMs
                    add(Calendar.DAY_OF_YEAR, quarterlyDays)
                }
                subPayload["expiresAt"] = Timestamp(cal.time)
            }
            subRef.set(subPayload).await()
            db.collection("users").document(payment.userId).update(
                mapOf("role" to "developer", "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

        addNotificationInternal(
            userId = payment.userId,
            title = if (approve) "Developer Membership Activated!" else "Membership Payment Rejected",
            body = if (approve) {
                "Your ${payment.planType} membership is now active. Open Developer Studio to publish multi-platform apps."
            } else {
                "Payment Txn ${payment.transactionId} could not be verified. ${adminNotes.ifBlank { "Please contact support." }}"
            },
            type = "membership"
        )
        writeAuditLog(
            actorUid = adminUid,
            actorEmail = adminEmail,
            action = if (approve) "approve_membership" else "reject_membership",
            targetType = "membership_payment",
            targetId = payment.id,
            summary = "${if (approve) "Approved" else "Rejected"} ${payment.planType} (${MarketplaceLogic.formatBdt(payment.amountBdt)}) for ${payment.userEmail}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "membership_payments/${payment.id}")
        Result.failure(e)
    }

    suspend fun adminReviewApplication(
        app: ApplicationListing,
        newStatus: String,
        reviewNotes: String,
        verified: Boolean,
        featured: Boolean
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        val adminEmail = auth.currentUser?.email ?: "admin@aryn.app"
        val updates = mutableMapOf<String, Any>(
            "status" to newStatus,
            "verified" to verified,
            "featured" to featured,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (reviewNotes.isNotBlank()) updates["reviewNotes"] = reviewNotes.trim().take(1000)
        if (newStatus == "published" && app.publishedAt == null) {
            updates["publishedAt"] = FieldValue.serverTimestamp()
        }
        db.collection("applications").document(app.id).update(updates).await()
        addNotificationInternal(
            userId = app.developerId,
            title = "App Review: ${MarketplaceLogic.formatStatusLabel(newStatus)}",
            body = "${app.name} status updated to ${MarketplaceLogic.formatStatusLabel(newStatus)}. ${reviewNotes.trim()}",
            type = "application"
        )
        writeAuditLog(
            actorUid = adminUid,
            actorEmail = adminEmail,
            action = "review_app_$newStatus",
            targetType = "application",
            targetId = app.id,
            summary = "Set ${app.name} to $newStatus (verified=$verified, featured=$featured)"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "applications/${app.id}")
        Result.failure(e)
    }

    suspend fun adminSaveOrPublishApplication(
        app: ApplicationListing,
        publishImmediately: Boolean
    ): Result<String> {
        var docPath = "applications"
        return try {
            val adminUid = requireUserId()
            val adminEmail = auth.currentUser?.email ?: "admin@aryn.app"
            val user = auth.currentUser!!
            val cleanName = app.name.trim()
            require(cleanName.length in 2..80) { "App name must be 2–80 characters." }
            require(app.shortDescription.trim().length in 5..180) { "Short description must be 5–180 characters." }
            require(app.fullDescription.trim().length in 10..3000) { "Full description must be 10–3000 characters." }
            require(app.supportedPlatforms.isNotEmpty()) { "Select at least one platform." }
            if (app.pricingType == "paid") {
                require(app.priceBdt > 0.0) { "Paid apps must have a price greater than ৳0." }
            }
            val cleanUrl = app.downloadUrl?.trim().orEmpty()
            if (cleanUrl.isNotEmpty()) {
                require(cleanUrl.startsWith("https://") || cleanUrl.startsWith("http://")) {
                    "Download URL must start with https:// or http://"
                }
            }

            val ref = if (app.id.isNotBlank()) {
                db.collection("applications").document(app.id)
            } else {
                db.collection("applications").document()
            }
            docPath = ref.path
            val targetStatus = if (publishImmediately) "published" else "draft"
            val buildsPayload = app.builds.take(12).map { b ->
                mapOf(
                    "platform" to b.platform,
                    "versionName" to b.versionName,
                    "versionCode" to b.versionCode,
                    "architecture" to b.architecture,
                    "packageFormat" to b.packageFormat,
                    "fileClassification" to b.fileClassification,
                    "fileSizeMb" to b.fileSizeMb,
                    "minOsVersion" to b.minOsVersion,
                    "sha256Hash" to b.sha256Hash,
                    "scanStatus" to if (publishImmediately) "verified" else b.scanStatus,
                    "originalFilename" to b.originalFilename,
                    "downloadUrl" to b.downloadUrl.ifBlank { cleanUrl },
                    "releaseTag" to b.releaseTag
                )
            }
            if (app.id.isBlank()) {
                val payload = mapOf(
                    "developerId" to adminUid,
                    "developerName" to (app.developerName.ifBlank { "ARYN ZYQOR" }).take(80),
                    "developerUsername" to (app.developerUsername.ifBlank { "arynzyqor" }).take(40),
                    "name" to cleanName,
                    "slug" to MarketplaceLogic.slugify(cleanName),
                    "shortDescription" to app.shortDescription.trim(),
                    "fullDescription" to app.fullDescription.trim(),
                    "category" to app.category,
                    "supportedPlatforms" to app.supportedPlatforms.take(6),
                    "pricingType" to app.pricingType,
                    "priceBdt" to if (app.pricingType == "paid") app.priceBdt else 0.0,
                    "currency" to "BDT",
                    "status" to targetStatus,
                    "currentVersion" to app.currentVersion.trim().ifBlank { "1.0.0" }.take(30),
                    "architecture" to app.architecture.trim().ifBlank { "arm64-v8a" }.take(60),
                    "packageFormat" to app.packageFormat.trim().ifBlank { ".apk" }.take(30),
                    "fileClassification" to app.fileClassification,
                    "fileSizeMb" to app.fileSizeMb.coerceAtLeast(0.0),
                    "minOsVersion" to app.minOsVersion.trim().ifBlank { "Android 8.0+" }.take(40),
                    "sha256Hash" to app.sha256Hash?.take(128)?.ifBlank { null },
                    "releaseNotes" to app.releaseNotes?.take(2000)?.ifBlank { null },
                    "downloadUrl" to cleanUrl.take(600).ifBlank { null },
                    "githubRepoUrl" to app.githubRepoUrl?.take(300)?.ifBlank { null },
                    "githubReleaseTag" to app.githubReleaseTag?.take(60)?.ifBlank { null },
                    "iconKey" to MarketplaceLogic.sanitizeIconValue(app.iconKey),
                    "downloadCount" to 0L,
                    "ratingAvg" to 0.0,
                    "ratingCount" to 0L,
                    "verified" to publishImmediately,
                    "featured" to false,
                    "builds" to buildsPayload,
                    "publishedAt" to (if (publishImmediately) FieldValue.serverTimestamp() else null),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "slug" to MarketplaceLogic.slugify(cleanName),
                    "shortDescription" to app.shortDescription.trim(),
                    "fullDescription" to app.fullDescription.trim(),
                    "category" to app.category,
                    "supportedPlatforms" to app.supportedPlatforms.take(6),
                    "pricingType" to app.pricingType,
                    "priceBdt" to if (app.pricingType == "paid") app.priceBdt else 0.0,
                    "status" to targetStatus,
                    "currentVersion" to app.currentVersion.trim().ifBlank { "1.0.0" }.take(30),
                    "architecture" to app.architecture.trim().ifBlank { "arm64-v8a" }.take(60),
                    "packageFormat" to app.packageFormat.trim().ifBlank { ".apk" }.take(30),
                    "fileClassification" to app.fileClassification,
                    "fileSizeMb" to app.fileSizeMb.coerceAtLeast(0.0),
                    "minOsVersion" to app.minOsVersion.trim().ifBlank { "Android 8.0+" }.take(40),
                    "builds" to buildsPayload,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (publishImmediately) {
                    updates["verified"] = true
                    if (app.publishedAt == null) updates["publishedAt"] = FieldValue.serverTimestamp()
                }
                if (cleanUrl.isNotBlank()) updates["downloadUrl"] = cleanUrl.take(600)
                else updates["downloadUrl"] = FieldValue.delete()
                app.sha256Hash?.take(128)?.ifBlank { null }?.let { updates["sha256Hash"] = it }
                app.releaseNotes?.take(2000)?.ifBlank { null }?.let { updates["releaseNotes"] = it }
                app.githubRepoUrl?.take(300)?.ifBlank { null }?.let { updates["githubRepoUrl"] = it }
                app.githubReleaseTag?.take(60)?.ifBlank { null }?.let { updates["githubReleaseTag"] = it }
                updates["iconKey"] = MarketplaceLogic.sanitizeIconValue(app.iconKey) ?: FieldValue.delete()
                ref.update(updates).await()
            }
            writeAuditLog(
                actorUid = adminUid,
                actorEmail = adminEmail,
                action = if (publishImmediately) "admin_publish_app" else "admin_save_draft",
                targetType = "application",
                targetId = ref.id,
                summary = "${if (publishImmediately) "Published" else "Saved draft"} $cleanName (hasDownloadUrl=${cleanUrl.isNotBlank()})"
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteApplication(app: ApplicationListing): Result<Unit> = try {
        val adminUid = requireUserId()
        val adminEmail = auth.currentUser?.email ?: "admin@aryn.app"
        db.collection("applications").document(app.id).delete().await()
        writeAuditLog(
            actorUid = adminUid,
            actorEmail = adminEmail,
            action = "admin_delete_app",
            targetType = "application",
            targetId = app.id,
            summary = "Deleted application listing ${app.name}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "applications/${app.id}")
        Result.failure(e)
    }

    suspend fun adminVerifyPurchase(
        purchase: Purchase,
        verify: Boolean,
        adminNotes: String
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        val adminEmail = auth.currentUser?.email ?: "admin@aryn.app"
        val newStatus = if (verify) "verified" else "rejected"
        val updates = mutableMapOf<String, Any>(
            "status" to newStatus,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (verify) updates["verifiedAt"] = FieldValue.serverTimestamp()
        if (adminNotes.isNotBlank()) updates["adminNotes"] = adminNotes.trim().take(500)
        db.collection("purchases").document(purchase.id).update(updates).await()
        addNotificationInternal(
            userId = purchase.userId,
            title = if (verify) "Purchase Verified!" else "Purchase Payment Rejected",
            body = if (verify) {
                "Your entitlement for ${purchase.applicationName} is unlocked. You can now download all platform builds."
            } else {
                "Purchase Txn ${purchase.transactionId} for ${purchase.applicationName} was rejected. ${adminNotes.trim()}"
            },
            type = "purchase"
        )
        if (verify) {
            addNotificationInternal(
                userId = purchase.developerId,
                title = "New Paid App Sale!",
                body = "${purchase.applicationName} sold for ${MarketplaceLogic.formatBdt(purchase.grossAmountBdt)}. Net earned: ${MarketplaceLogic.formatBdt(purchase.developerNetBdt)} (after ${purchase.commissionRatePercent}% fee).",
                type = "purchase"
            )
        }
        writeAuditLog(
            actorUid = adminUid,
            actorEmail = adminEmail,
            action = if (verify) "verify_purchase" else "reject_purchase",
            targetType = "purchase",
            targetId = purchase.id,
            summary = "${if (verify) "Verified" else "Rejected"} sale ${purchase.applicationName} (${MarketplaceLogic.formatBdt(purchase.grossAmountBdt)}, comm=${MarketplaceLogic.formatBdt(purchase.commissionAmountBdt)})"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "purchases/${purchase.id}")
        Result.failure(e)
    }

    suspend fun adminProcessPayout(
        payout: PayoutRequest,
        newStatus: String,
        transactionRef: String,
        adminNotes: String
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        val adminEmail = auth.currentUser?.email ?: "admin@aryn.app"
        val updates = mutableMapOf<String, Any>(
            "status" to newStatus,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (transactionRef.isNotBlank()) updates["transactionRef"] = transactionRef.trim().take(100)
        if (adminNotes.isNotBlank()) updates["adminNotes"] = adminNotes.trim().take(500)
        if (newStatus == "paid" || newStatus == "rejected") {
            updates["processedAt"] = FieldValue.serverTimestamp()
        }
        db.collection("payout_requests").document(payout.id).update(updates).await()
        addNotificationInternal(
            userId = payout.developerId,
            title = "Payout ${MarketplaceLogic.formatStatusLabel(newStatus)}",
            body = "Your payout of ${MarketplaceLogic.formatBdt(payout.amountBdt)} is now $newStatus. ${if (transactionRef.isNotBlank()) "Ref: $transactionRef" else ""}",
            type = "payout"
        )
        writeAuditLog(
            actorUid = adminUid,
            actorEmail = adminEmail,
            action = "payout_$newStatus",
            targetType = "payout_request",
            targetId = payout.id,
            summary = "Marked payout ${MarketplaceLogic.formatBdt(payout.amountBdt)} for ${payout.developerEmail} as $newStatus"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "payout_requests/${payout.id}")
        Result.failure(e)
    }

    suspend fun updatePlatformSettings(settings: PlatformSettings): Result<Unit> = try {
        val adminUid = requireUserId()
        val adminEmail = auth.currentUser?.email ?: "admin@aryn.app"
        val payload = mapOf(
            "commissionPercent" to settings.commissionPercent.coerceIn(0.0, 50.0),
            "quarterlyPriceBdt" to settings.quarterlyPriceBdt.coerceAtLeast(0L),
            "quarterlyDurationDays" to settings.quarterlyDurationDays.coerceIn(1L, 3650L),
            "lifetimePriceBdt" to settings.lifetimePriceBdt.coerceAtLeast(0L),
            "nagadPrimary" to settings.nagadPrimary.trim().take(40),
            "nagadSecondary" to settings.nagadSecondary.trim().take(40),
            "upayNumber" to settings.upayNumber.trim().take(40),
            "rocketNumber" to settings.rocketNumber.trim().take(40),
            "rocketEnabled" to settings.rocketEnabled,
            "bkashNumber" to settings.bkashNumber.trim().take(40),
            "bkashEnabled" to settings.bkashEnabled,
            "membershipInstructions" to settings.membershipInstructions.trim().take(1000),
            "purchaseInstructions" to settings.purchaseInstructions.trim().take(1000),
            "allowedFormats" to settings.allowedFormats.take(30),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("platform_settings").document("marketplace").set(payload).await()
        writeAuditLog(
            actorUid = adminUid,
            actorEmail = adminEmail,
            action = "update_settings",
            targetType = "platform_settings",
            targetId = "marketplace",
            summary = "Updated payment/commission settings (comm=${settings.commissionPercent}%, bKash=${settings.bkashEnabled})"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "platform_settings/marketplace")
        Result.failure(e)
    }

    private suspend fun writeAuditLog(
        actorUid: String,
        actorEmail: String,
        action: String,
        targetType: String,
        targetId: String,
        summary: String
    ) {
        runCatching {
            val payload = mapOf(
                "actorUid" to actorUid.take(128),
                "actorEmail" to actorEmail.take(160),
                "action" to action.take(60),
                "targetType" to targetType.take(40),
                "targetId" to targetId.take(128),
                "summary" to summary.take(500),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("audit_logs").document().set(payload).await()
        }
    }

    /**
     * Admin-only helper to populate initial verified ARYN ZYQOR multi-platform software listings
     * if the marketplace catalog is empty.
     */
    suspend fun seedInitialCatalogIfEmpty(): Result<Int> = try {
        val adminUid = requireUserId()
        val adminEmail = auth.currentUser?.email ?: "admin@aryn.app"
        val existing = db.collection("applications").limit(1).get().await()
        if (!existing.isEmpty) return Result.success(0)

        val starters = listOf(
            mapOf(
                "developerId" to adminUid,
                "developerName" to "ARYN ZYQOR",
                "developerUsername" to "arynzyqor",
                "name" to "ARYN Photo Studio",
                "slug" to "aryn-photo-studio",
                "shortDescription" to "Non-destructive RAW photo editing & color grading across Android, Windows, macOS, and Linux.",
                "fullDescription" to "ARYN Photo Studio delivers GPU-accelerated layer masks, LUT color profiles, batch RAW export, and lossless HEIC/PNG workflows engineered by ARYN ZYQOR. Every platform build is SHA-256 checksummed for package integrity.",
                "category" to "Media & Design",
                "supportedPlatforms" to listOf("android", "windows", "macos", "linux"),
                "pricingType" to "paid",
                "priceBdt" to 1000.0,
                "currency" to "BDT",
                "status" to "published",
                "currentVersion" to "2.4.1",
                "architecture" to "arm64-v8a / x64 / arm64",
                "packageFormat" to ".apk",
                "fileClassification" to "installable_app",
                "fileSizeMb" to 48.6,
                "minOsVersion" to "Android 9.0+",
                "sha256Hash" to "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08",
                "releaseNotes" to "Added HDR10 export pipeline, faster brush engine, and Linux AppImage Wayland support.",
                "githubRepoUrl" to "https://github.com/arynzyqor/photo-studio",
                "githubReleaseTag" to "v2.4.1",
                "iconKey" to "photo_editor",
                "downloadCount" to 1842L,
                "ratingAvg" to 4.9,
                "ratingCount" to 128L,
                "verified" to true,
                "featured" to true,
                "builds" to listOf(
                    mapOf("platform" to "android", "versionName" to "2.4.1", "versionCode" to 241L, "architecture" to "arm64-v8a", "packageFormat" to ".apk", "fileClassification" to "installable_app", "fileSizeMb" to 48.6, "minOsVersion" to "Android 9.0+", "sha256Hash" to "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08", "scanStatus" to "verified", "originalFilename" to "aryn-photo-studio-2.4.1.apk", "downloadUrl" to "", "releaseTag" to "v2.4.1"),
                    mapOf("platform" to "windows", "versionName" to "2.4.1", "versionCode" to 241L, "architecture" to "x64", "packageFormat" to ".exe", "fileClassification" to "installable_app", "fileSizeMb" to 112.4, "minOsVersion" to "Windows 10+", "sha256Hash" to "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824", "scanStatus" to "verified", "originalFilename" to "ARYN-Photo-Setup-2.4.1-x64.exe", "downloadUrl" to "", "releaseTag" to "v2.4.1"),
                    mapOf("platform" to "macos", "versionName" to "2.4.1", "versionCode" to 241L, "architecture" to "arm64", "packageFormat" to ".dmg", "fileClassification" to "installable_app", "fileSizeMb" to 108.9, "minOsVersion" to "macOS 13+", "sha256Hash" to "486ea46224d1bb4fb680f34f7c9ad96a8f24ec88be73ea8e5a6c65260e9cb8a7", "scanStatus" to "verified", "originalFilename" to "ARYN-Photo-2.4.1-arm64.dmg", "downloadUrl" to "", "releaseTag" to "v2.4.1"),
                    mapOf("platform" to "linux", "versionName" to "2.4.1", "versionCode" to 241L, "architecture" to "x86_64", "packageFormat" to ".AppImage", "fileClassification" to "installable_app", "fileSizeMb" to 96.2, "minOsVersion" to "Ubuntu 22.04+", "sha256Hash" to "60303ae22b998861bce3b28f33eec1be758a213c86c93c076dbe9f558c11c752", "scanStatus" to "verified", "originalFilename" to "ARYN-Photo-2.4.1.AppImage", "downloadUrl" to "", "releaseTag" to "v2.4.1")
                ),
                "publishedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "developerId" to adminUid,
                "developerName" to "ARYN ZYQOR",
                "developerUsername" to "arynzyqor",
                "name" to "ZYQOR Code Studio",
                "slug" to "zyqor-code-studio",
                "shortDescription" to "Fast multi-language IDE with integrated Git, SSH terminal, and package checksum inspector.",
                "fullDescription" to "A lightweight developer workbench engineered for Kotlin, TypeScript, Python, and Rust workflows. Includes offline syntax indexing, SSH key vaults, and signed build verification.",
                "category" to "Developer Tools",
                "supportedPlatforms" to listOf("android", "windows", "macos", "linux"),
                "pricingType" to "free",
                "priceBdt" to 0.0,
                "currency" to "BDT",
                "status" to "published",
                "currentVersion" to "1.9.0",
                "architecture" to "Universal / x64 / arm64",
                "packageFormat" to ".apk",
                "fileClassification" to "installable_app",
                "fileSizeMb" to 34.2,
                "minOsVersion" to "Android 8.0+",
                "sha256Hash" to "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                "releaseNotes" to "New Gradle Kotlin DSL autocomplete, faster diff viewer, and deb package signing.",
                "githubRepoUrl" to "https://github.com/arynzyqor/code-studio",
                "githubReleaseTag" to "v1.9.0",
                "iconKey" to "code_studio",
                "downloadCount" to 3210L,
                "ratingAvg" to 4.8,
                "ratingCount" to 214L,
                "verified" to true,
                "featured" to true,
                "builds" to listOf(
                    mapOf("platform" to "android", "versionName" to "1.9.0", "versionCode" to 190L, "architecture" to "arm64-v8a", "packageFormat" to ".apk", "fileClassification" to "installable_app", "fileSizeMb" to 34.2, "minOsVersion" to "Android 8.0+", "sha256Hash" to "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", "scanStatus" to "verified", "originalFilename" to "zyqor-code-1.9.0.apk", "downloadUrl" to "", "releaseTag" to "v1.9.0"),
                    mapOf("platform" to "linux", "versionName" to "1.9.0", "versionCode" to 190L, "architecture" to "amd64", "packageFormat" to ".deb", "fileClassification" to "installable_app", "fileSizeMb" to 64.5, "minOsVersion" to "Debian 12+", "sha256Hash" to "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", "scanStatus" to "verified", "originalFilename" to "zyqor-code_1.9.0_amd64.deb", "downloadUrl" to "", "releaseTag" to "v1.9.0")
                ),
                "publishedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "developerId" to adminUid,
                "developerName" to "ARYN ZYQOR",
                "developerUsername" to "arynzyqor",
                "name" to "ARYN Vault Shield",
                "slug" to "aryn-vault-shield",
                "shortDescription" to "Zero-knowledge encrypted password vault with SHA-256 package scanner and TOTP authenticator.",
                "fullDescription" to "Protect API tokens, SSH keys, and account credentials using local AES-256-GCM encryption. Supports Windows MSIX, Android APK, macOS PKG, and iOS IPA enterprise builds.",
                "category" to "Security",
                "supportedPlatforms" to listOf("android", "windows", "macos", "ios"),
                "pricingType" to "paid",
                "priceBdt" to 450.0,
                "currency" to "BDT",
                "status" to "published",
                "currentVersion" to "3.1.2",
                "architecture" to "arm64-v8a / x64",
                "packageFormat" to ".apk",
                "fileClassification" to "installable_app",
                "fileSizeMb" to 18.4,
                "minOsVersion" to "Android 9.0+",
                "sha256Hash" to "88d4266fd4e6338d13b845fcf289579d209c897823b9217da3e161936f031589",
                "releaseNotes" to "Added hardware biometric unlock and automated TOTP backup verification.",
                "iconKey" to "vault",
                "downloadCount" to 964L,
                "ratingAvg" to 4.9,
                "ratingCount" to 79L,
                "verified" to true,
                "featured" to false,
                "builds" to listOf(
                    mapOf("platform" to "android", "versionName" to "3.1.2", "versionCode" to 312L, "architecture" to "arm64-v8a", "packageFormat" to ".apk", "fileClassification" to "installable_app", "fileSizeMb" to 18.4, "minOsVersion" to "Android 9.0+", "sha256Hash" to "88d4266fd4e6338d13b845fcf289579d209c897823b9217da3e161936f031589", "scanStatus" to "verified", "originalFilename" to "aryn-vault-3.1.2.apk", "downloadUrl" to "", "releaseTag" to "v3.1.2"),
                    mapOf("platform" to "windows", "versionName" to "3.1.2", "versionCode" to 312L, "architecture" to "x64", "packageFormat" to ".msix", "fileClassification" to "installable_app", "fileSizeMb" to 28.0, "minOsVersion" to "Windows 11+", "sha256Hash" to "5e884898da28047151d0e56f8dc6292773603d0d6aabbdd62a11ef721d1542d8", "scanStatus" to "verified", "originalFilename" to "ARYN-Vault-3.1.2.msix", "downloadUrl" to "", "releaseTag" to "v3.1.2")
                ),
                "publishedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "developerId" to adminUid,
                "developerName" to "ARYN ZYQOR",
                "developerUsername" to "arynzyqor",
                "name" to "Pulse File Bridge",
                "slug" to "pulse-file-bridge",
                "shortDescription" to "Encrypted LAN file transfer utility supporting Android, Windows, macOS, and Linux.",
                "fullDescription" to "Send multi-gigabyte archives, installers, and documents directly across devices on your local network without cloud compression or size limits.",
                "category" to "Utilities",
                "supportedPlatforms" to listOf("android", "windows", "linux"),
                "pricingType" to "free",
                "priceBdt" to 0.0,
                "currency" to "BDT",
                "status" to "published",
                "currentVersion" to "1.4.0",
                "architecture" to "arm64-v8a / x86_64",
                "packageFormat" to ".apk",
                "fileClassification" to "installable_app",
                "fileSizeMb" to 12.8,
                "minOsVersion" to "Android 8.0+",
                "sha256Hash" to "4e07408562bedb8b60ce05c1decfe3ad16b72230967de01f640b7e4729b49fce",
                "releaseNotes" to "Added resume support for interrupted transfers over Wi-Fi 6.",
                "iconKey" to "bridge",
                "downloadCount" to 1425L,
                "ratingAvg" to 4.7,
                "ratingCount" to 96L,
                "verified" to true,
                "featured" to false,
                "builds" to listOf(
                    mapOf("platform" to "android", "versionName" to "1.4.0", "versionCode" to 140L, "architecture" to "arm64-v8a", "packageFormat" to ".apk", "fileClassification" to "installable_app", "fileSizeMb" to 12.8, "minOsVersion" to "Android 8.0+", "sha256Hash" to "4e07408562bedb8b60ce05c1decfe3ad16b72230967de01f640b7e4729b49fce", "scanStatus" to "verified", "originalFilename" to "pulse-bridge-1.4.0.apk", "downloadUrl" to "", "releaseTag" to "v1.4.0"),
                    mapOf("platform" to "linux", "versionName" to "1.4.0", "versionCode" to 140L, "architecture" to "x86_64", "packageFormat" to ".flatpak", "fileClassification" to "installable_app", "fileSizeMb" to 22.1, "minOsVersion" to "Linux Kernel 5.15+", "sha256Hash" to "6b86b273ff34fce19d6b804eff5a3f5747ada4eaa22f1d49c01e52ddb7875b4b", "scanStatus" to "verified", "originalFilename" to "pulse-bridge-1.4.0.flatpak", "downloadUrl" to "", "releaseTag" to "v1.4.0")
                ),
                "publishedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        starters.forEach { data ->
            db.collection("applications").document().set(data).await()
        }
        writeAuditLog(
            actorUid = adminUid,
            actorEmail = adminEmail,
            action = "seed_catalog",
            targetType = "applications",
            targetId = "batch",
            summary = "Initialized marketplace with ${starters.size} ARYN ZYQOR multi-platform applications"
        )
        Result.success(starters.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "applications")
        Result.failure(e)
    }

    // --- Wishlist / Saved Apps ---

    fun observeWishlist(userId: String): Flow<List<WishlistItem>> = flow {
        val path = "users/$userId/wishlist"
        emitAll(
            db.collection("users").document(userId).collection("wishlist")
                .snapshots()
                .map { snap ->
                    snap.toObjects(WishlistItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.savedAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun toggleWishlist(app: ApplicationListing, currentlySaved: Boolean): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Please sign in first."))
        val ref = db.collection("users").document(uid).collection("wishlist").document(app.id)
        return try {
            if (currentlySaved) {
                ref.delete().await()
                Result.success(false)
            } else {
                val payload = mapOf(
                    "applicationId" to app.id,
                    "applicationName" to app.name.take(100),
                    "category" to app.category.take(60),
                    "pricingType" to app.pricingType,
                    "priceBdt" to app.priceBdt.coerceAtLeast(0.0),
                    "iconKey" to MarketplaceLogic.sanitizeIconValue(app.iconKey),
                    "savedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun removeWishlistItem(appId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Please sign in first."))
        val ref = db.collection("users").document(uid).collection("wishlist").document(appId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    // --- App Reports / Flagging ---

    suspend fun submitAppReport(app: ApplicationListing, reason: String, details: String): Result<Unit> = try {
        val uid = requireUserId()
        val cleanDetails = details.trim()
        require(reason in setOf("broken_download", "suspicious_malware", "copyright_fake", "misleading_info", "other")) {
            "Select a valid report reason."
        }
        require(cleanDetails.length in 5..800) { "Please provide 5–800 characters of details." }
        val payload = mapOf(
            "applicationId" to app.id,
            "applicationName" to app.name.take(100),
            "reporterUid" to uid,
            "reason" to reason,
            "details" to cleanDetails,
            "status" to "open",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("app_reports").document().set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "app_reports")
        Result.failure(e)
    }

    fun observeAllReportsAdmin(adminUid: String): Flow<List<AppReport>> = flow {
        val path = "app_reports"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(adminUid, OperationType.LIST, path)
        )
    }

    suspend fun adminResolveReport(report: AppReport, newStatus: String, adminNotes: String): Result<Unit> = try {
        val adminUid = requireUserId()
        val adminEmail = auth.currentUser?.email ?: "admin@aryn.app"
        val updates = mutableMapOf<String, Any>(
            "status" to newStatus,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (adminNotes.isNotBlank()) updates["adminNotes"] = adminNotes.trim().take(500)
        db.collection("app_reports").document(report.id).update(updates).await()
        writeAuditLog(
            actorUid = adminUid,
            actorEmail = adminEmail,
            action = "report_$newStatus",
            targetType = "app_report",
            targetId = report.id,
            summary = "Marked report on ${report.applicationName} (${report.reason}) as $newStatus"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "app_reports/${report.id}")
        Result.failure(e)
    }
}

