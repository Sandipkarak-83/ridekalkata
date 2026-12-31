package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AiChatRecord
import com.example.model.AiRouteRecommendation
import com.example.model.CaptainKyc
import com.example.data.stores.StoreKind
import com.example.data.stores.StoreMetricsRegistry
import com.example.model.KycStatus
import com.example.model.PaymentLedgerRecord
import com.example.model.PaymentMethod
import com.example.model.PaymentStatus
import com.example.model.RideBooking
import com.example.model.RideStatus
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.VehicleType
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class KolkataRepository(
    private val db: FirebaseFirestore,
    private val metrics: StoreMetricsRegistry? = null
) {

    constructor(context: Context, metrics: StoreMetricsRegistry? = null) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        metrics
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/profile/main"
        emitAll(
            db.collection("users").document(uid)
                .collection("profile").document("main")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> handleStreamError(error, uid, OperationType.GET, path) }
        )
    }

    fun observeCaptainKyc(): Flow<CaptainKyc?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/captainKyc/main"
        emitAll(
            db.collection("users").document(uid)
                .collection("captainKyc").document("main")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(CaptainKyc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> handleStreamError(error, uid, OperationType.GET, path) }
        )
    }

    fun observeRides(): Flow<List<RideBooking>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/rides"
        emitAll(
            db.collection("users").document(uid)
                .collection("rides")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(RideBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    metrics?.record(StoreKind.BOOKING_PAYMENT, list.size, 850L, "SYNC(${list.size})")
                    list
                }
                .catch { error -> handleStreamError(error, uid, OperationType.LIST, path) }
        )
    }

    fun observePayments(): Flow<List<PaymentLedgerRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/payments"
        emitAll(
            db.collection("users").document(uid)
                .collection("payments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentLedgerRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> handleStreamError(error, uid, OperationType.LIST, path) }
        )
    }

    fun observeAiChats(): Flow<List<AiChatRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/aiChats"
        emitAll(
            db.collection("users").document(uid)
                .collection("aiChats")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AiChatRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> handleStreamError(error, uid, OperationType.LIST, path) }
        )
    }

    private fun handleStreamError(
        error: Throwable,
        uid: String,
        operationType: OperationType,
        path: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    suspend fun saveProfile(
        role: UserRole,
        fullName: String,
        phone: String,
        email: String,
        preferredArea: String = "",
        existsAlready: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profile/main"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(80)
            val cleanPhone = phone.trim().take(20)
            val cleanEmail = email.trim().take(120)
            val cleanArea = preferredArea.trim().take(80)
            require(cleanName.isNotEmpty()) { "Full name is required." }
            require(cleanPhone.length in 8..20) { "Enter a valid phone number." }
            require(cleanEmail.length in 3..120 && cleanEmail.contains("@")) { "Enter a valid email ID." }

            val docRef = db.collection("users").document(uid)
                .collection("profile").document("main")
            docPath = docRef.path

            if (existsAlready) {
                val updates = mutableMapOf<String, Any>(
                    "role" to role.name,
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "email" to cleanEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanArea.isNotEmpty()) updates["preferredArea"] = cleanArea
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "role" to role.name,
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "email" to cleanEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanArea.isNotEmpty()) payload["preferredArea"] = cleanArea
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existsAlready) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun switchRole(role: UserRole, existsAlready: Boolean, fallbackName: String, fallbackEmail: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profile/main"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("profile").document("main")
            docPath = docRef.path
            if (existsAlready) {
                docRef.update(
                    mapOf(
                        "role" to role.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "role" to role.name,
                        "fullName" to fallbackName.ifBlank { "Kolkata User" }.take(80),
                        "phone" to "0000000000",
                        "email" to fallbackEmail.ifBlank { "user@kolkataride.app" }.take(120),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitCaptainKyc(
        fullName: String,
        phone: String,
        email: String,
        panNumber: String,
        bankAccountHolder: String,
        bankAccountNumber: String,
        bankIfsc: String,
        drivingLicenseNumber: String,
        vehicleType: VehicleType,
        vehicleNumber: String,
        licenseDocName: String,
        licenseDocUri: String,
        licenseBackDocName: String,
        licenseBackDocUri: String,
        panDocName: String,
        panDocUri: String,
        bikePhotoName: String,
        bikePhotoUri: String,
        existsAlready: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/captainKyc/main"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(80)
            val cleanPhone = phone.trim().take(20)
            val cleanEmail = email.trim().take(120)
            val cleanPan = panNumber.trim().uppercase()
            val cleanHolder = bankAccountHolder.trim().take(80)
            val cleanAccount = bankAccountNumber.filter { it.isDigit() }
            val cleanIfsc = bankIfsc.trim().uppercase()
            val cleanDl = drivingLicenseNumber.trim().uppercase().take(24)
            val cleanPlate = vehicleNumber.trim().uppercase().take(18)
            val cleanDlDoc = licenseDocName.trim().take(120)
            val cleanDlBackDoc = licenseBackDocName.trim().take(120)
            val cleanPanDoc = panDocName.trim().take(120)
            val cleanBikeDoc = bikePhotoName.trim().take(120)
            val cleanDlUri = licenseDocUri.trim().take(500)
            val cleanDlBackUri = licenseBackDocUri.trim().take(500)
            val cleanPanUri = panDocUri.trim().take(500)
            val cleanBikeUri = bikePhotoUri.trim().take(500)

            require(cleanName.length >= 2) { "Enter full legal name as on license." }
            require(cleanPhone.length in 8..20) { "Enter valid mobile number." }
            require(cleanEmail.contains("@") && cleanEmail.length >= 3) { "Enter valid email ID." }
            require(Regex("^[A-Z]{5}[0-9]{4}[A-Z]$").matches(cleanPan)) { "PAN format must be ABCDE1234F." }
            require(cleanHolder.length >= 2) { "Enter bank account holder name." }
            require(Regex("^[0-9]{9,18}$").matches(cleanAccount)) { "Bank account must be 9-18 digits." }
            require(Regex("^[A-Z]{4}0[A-Z0-9]{6}$").matches(cleanIfsc)) { "IFSC format must be e.g. SBIN0001234." }
            require(cleanDl.length >= 8) { "Enter valid driving license number." }
            require(cleanPlate.length >= 6) { "Enter valid vehicle number (e.g. WB 04 J 8291)." }
            require(cleanDlDoc.isNotEmpty()) { "Capture or select driving license front image." }
            require(cleanDlBackDoc.isNotEmpty()) { "Capture or select driving license back image." }
            require(cleanPanDoc.isNotEmpty()) { "Capture or select PAN card image." }
            require(cleanBikeDoc.isNotEmpty()) { "Capture or select bike / vehicle image." }

            val docRef = db.collection("users").document(uid)
                .collection("captainKyc").document("main")
            docPath = docRef.path

            if (existsAlready) {
                val updates = mutableMapOf<String, Any>(
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "email" to cleanEmail,
                    "panNumber" to cleanPan,
                    "bankAccountHolder" to cleanHolder,
                    "bankAccountNumber" to cleanAccount,
                    "bankIfsc" to cleanIfsc,
                    "drivingLicenseNumber" to cleanDl,
                    "vehicleType" to vehicleType.name,
                    "vehicleNumber" to cleanPlate,
                    "licenseDocName" to cleanDlDoc,
                    "licenseBackDocName" to cleanDlBackDoc,
                    "panDocName" to cleanPanDoc,
                    "bikePhotoName" to cleanBikeDoc,
                    "kycStatus" to KycStatus.SUBMITTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanDlUri.isNotEmpty()) updates["licenseDocUri"] = cleanDlUri
                if (cleanDlBackUri.isNotEmpty()) updates["licenseBackDocUri"] = cleanDlBackUri
                if (cleanPanUri.isNotEmpty()) updates["panDocUri"] = cleanPanUri
                if (cleanBikeUri.isNotEmpty()) updates["bikePhotoUri"] = cleanBikeUri
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "email" to cleanEmail,
                    "panNumber" to cleanPan,
                    "bankAccountHolder" to cleanHolder,
                    "bankAccountNumber" to cleanAccount,
                    "bankIfsc" to cleanIfsc,
                    "drivingLicenseNumber" to cleanDl,
                    "vehicleType" to vehicleType.name,
                    "vehicleNumber" to cleanPlate,
                    "licenseDocName" to cleanDlDoc,
                    "licenseBackDocName" to cleanDlBackDoc,
                    "panDocName" to cleanPanDoc,
                    "bikePhotoName" to cleanBikeDoc,
                    "kycStatus" to KycStatus.SUBMITTED.name,
                    "onlineAvailable" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanDlUri.isNotEmpty()) payload["licenseDocUri"] = cleanDlUri
                if (cleanDlBackUri.isNotEmpty()) payload["licenseBackDocUri"] = cleanDlBackUri
                if (cleanPanUri.isNotEmpty()) payload["panDocUri"] = cleanPanUri
                if (cleanBikeUri.isNotEmpty()) payload["bikePhotoUri"] = cleanBikeUri
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existsAlready) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleCaptainOnline(online: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/captainKyc/main"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("captainKyc").document("main")
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "onlineAvailable" to online,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun bookRide(
        pickup: String,
        drop: String,
        vehicleType: VehicleType,
        fareInr: Int,
        distanceKm: Double,
        etaMinutes: Int,
        routeShortcut: String,
        captainName: String,
        vehicleNumber: String,
        otpCode: String,
        parcelNote: String,
        paymentMethod: PaymentMethod = PaymentMethod.UPI
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rides"
        return try {
            val start = System.nanoTime()
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)
            val rideRef = userDoc.collection("rides").document()
            val paymentRef = userDoc.collection("payments").document()
            docPath = rideRef.path

            val safeFare = fareInr.coerceIn(10, 50000)
            val ridePayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "pickup" to pickup.trim().take(120),
                "drop" to drop.trim().take(120),
                "vehicleType" to vehicleType.name,
                "fareInr" to safeFare,
                "distanceKm" to distanceKm.coerceIn(0.2, 200.0),
                "etaMinutes" to etaMinutes.coerceIn(1, 180),
                "routeShortcut" to routeShortcut.trim().take(180),
                "captainName" to captainName.trim().take(80),
                "vehicleNumber" to vehicleNumber.trim().take(20),
                "otpCode" to otpCode.take(6),
                "paymentId" to paymentRef.id,
                "paymentMethod" to paymentMethod.name,
                "status" to RideStatus.BOOKED.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanNote = parcelNote.trim().take(160)
            if (cleanNote.isNotEmpty()) {
                ridePayload["parcelNote"] = cleanNote
            }

            val paymentPayload = mapOf<String, Any>(
                "userId" to uid,
                "rideId" to rideRef.id,
                "amountInr" to safeFare,
                "method" to paymentMethod.name,
                "status" to PaymentStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            // PostgreSQL-pattern ACID transaction: ride booking & payment ledger succeed or roll back together
            db.runTransaction { tx ->
                tx.set(rideRef, ridePayload)
                tx.set(paymentRef, paymentPayload)
                rideRef.id
            }.await()

            val micros = ((System.nanoTime() - start) / 1000L).coerceAtLeast(1L)
            metrics?.record(StoreKind.BOOKING_PAYMENT, 1, micros, "ACID TX BOOK+PAY")
            Result.success(rideRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRideStatus(rideId: String, status: RideStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/rides/$rideId"
        return try {
            val start = System.nanoTime()
            val uid = requireUserId()
            require(rideId.isNotBlank()) { "Ride ID cannot be blank." }
            val userDoc = db.collection("users").document(uid)
            val rideRef = userDoc.collection("rides").document(rideId)
            docPath = rideRef.path

            val targetPaymentStatus = when (status) {
                RideStatus.COMPLETED -> PaymentStatus.SETTLED
                RideStatus.CANCELLED -> PaymentStatus.REFUNDED
                else -> null
            }

            // Atomically update ride status + linked payment ledger status when terminating a trip
            db.runTransaction { tx ->
                val rideSnap = tx.get(rideRef)
                val paymentId = rideSnap.getString("paymentId").orEmpty()
                val paymentRef = if (paymentId.isNotBlank() && targetPaymentStatus != null) {
                    userDoc.collection("payments").document(paymentId)
                } else null
                val paymentSnap = paymentRef?.let { tx.get(it) }

                tx.update(
                    rideRef,
                    mapOf(
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (paymentRef != null && paymentSnap != null && paymentSnap.exists() &&
                    paymentSnap.getString("status") == PaymentStatus.PENDING.name
                ) {
                    tx.update(
                        paymentRef,
                        mapOf(
                            "status" to targetPaymentStatus!!.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            val micros = ((System.nanoTime() - start) / 1000L).coerceAtLeast(1L)
            metrics?.record(StoreKind.BOOKING_PAYMENT, 1, micros, "ACID TX ${status.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveUserChatMessage(text: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/aiChats"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("aiChats").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "sender" to "USER",
                    "text" to text.trim().take(4000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveAiChatMessage(recommendation: AiRouteRecommendation): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/aiChats"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("aiChats").document()
            docPath = docRef.path
            val body = buildString {
                append(recommendation.summary)
                if (recommendation.comparisonTip.isNotBlank()) {
                    append("\n\n")
                    append(recommendation.comparisonTip)
                }
            }.take(4000)

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "sender" to "AI",
                "text" to body,
                "recommendedVehicle" to recommendation.recommendedVehicle.name,
                "bestRoute" to recommendation.bestRouteShortcut.take(240),
                "estimatedMinutes" to recommendation.estimatedMinutes.coerceIn(0, 300),
                "estimatedFareInr" to recommendation.estimatedFareInr.coerceIn(0, 50000),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
