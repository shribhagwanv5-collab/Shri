package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.R
import com.example.model.*
import com.example.util.AppLanguage
import com.example.util.CasinoSoundEffects
import com.example.util.EmailApiServiceOption
import com.example.util.EmailDispatchResult
import com.example.util.FirebaseEmailOtpHelper
import com.example.util.GmailAlertSender
import com.example.util.GmailOtpDispatcher
import com.example.util.GmailOtpProviderOption
import com.example.util.ProvablyFairEngine
import com.example.util.ProvablyFairRoundProof
import com.example.util.SecureOtpProxyClient
import com.example.util.SecurityCryptoHelper
import com.example.util.WhatsAppOtpSender
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import java.security.MessageDigest
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.random.Random

private val FAKE_AVIATOR_USER_POOL = listOf(
    "usr_98**41", "karan_vip_7", "amit_luck_99", "rohit_flyer_23", "lucky_gamer_88",
    "vicky_king_44", "sachin_pro_10", "sunil_cricket_9", "rahul_delhi_5", "akash_fast_2",
    "neha_queen_77", "priya_pilot_3", "deepak_boss_61", "manoj_hero_19", "ajay_win_82",
    "suraj_star_33", "anil_bet_55", "raj_gamer_91", "arun_kumar_80", "vikas_yadav_42",
    "pawan_sharma_18", "dinesh_patel_66", "mukesh_singh_29", "santosh_red_73", "mahesh_gold_15",
    "jitendra_70", "suresh_89", "club51_vip_4", "shyam_jet_22", "harish_90",
    "alok_verma_37", "kamal_jet_64", "pramod_win_53", "roshan_47", "sonu_monu_81",
    "gourav_14", "ashok_raj_95", "vinod_38", "tarun_76", "nitin_92",
    "usr_97**12", "usr_91**88", "usr_88**50", "usr_96**33", "usr_70**19",
    "kabir_king_11", "bobby_fly_28", "dev_aviator_01", "manish_win_66", "chandan_85",
    "arav_speed_99", "vivek_jet_77", "abhishek_up_55", "omkar_pilot_12", "satish_star_91"
)

class GameRepository private constructor(private val context: Context) {

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val cloudSyncExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "CloudSyncWorker").apply { isDaemon = true }
    }
    private val userPersistCacheLock = Any()
    private val lastSavedUserSnapshot = HashMap<String, User>()
    private val lastSavedPinHashCache = HashMap<String, Pair<String, String>>()
    @Volatile
    private var knownRegisteredMobilesCache: MutableSet<String>? = null
    @Volatile
    private var cachedRefundedState: Pair<List<TransactionRecord>, Set<String>>? = null
    private val prefs: SharedPreferences =
        context.getSharedPreferences("ganesh_games_pref", Context.MODE_PRIVATE)

    @Volatile
    private var firestoreInitError: String? = null

    // Firestore instance for cross-device cloud sync
    private val firestore: FirebaseFirestore? by lazy {
        try {
            if ("robolectric".equals(android.os.Build.FINGERPRINT, ignoreCase = true)) {
                firestoreInitError = "Robolectric local test mode"
                return@lazy null
            }
            val initialized = com.example.util.ensureFirebaseInitialized(context)
            if (!initialized) {
                val detail = com.example.util.lastFirebaseInitError
                firestoreInitError = if (!detail.isNullOrBlank()) {
                    "FirebaseApp initialize nahi ho paya ($detail)"
                } else {
                    "FirebaseApp initialize nahi ho paya"
                }
                Log.e("GameRepo", firestoreInitError!!)
                return@lazy null
            }
            val app = com.google.firebase.FirebaseApp.getInstance()
            val dbId = try { context.getString(R.string.firestore_database_id).trim() } catch (_: Exception) { "" }
            if (dbId.isNotBlank() && dbId != "(default)") {
                FirebaseFirestore.getInstance(app, dbId)
            } else {
                firestoreInitError = "Firestore database ID missing hai"
                Log.e("GameRepo", firestoreInitError!!)
                null
            }
        } catch (e: Exception) {
            firestoreInitError = e.localizedMessage ?: "Firestore initialization failed"
            Log.e("GameRepo", "Firestore init error: ${e.message}", e)
            null
        }
    }

    private val _isCloudConnected = MutableStateFlow(false)
    val isCloudConnected: StateFlow<Boolean> = _isCloudConnected.asStateFlow()

    private val _cloudSyncError = MutableStateFlow<String?>(null)
    val cloudSyncError: StateFlow<String?> = _cloudSyncError.asStateFlow()

    private val _lastUsersSyncEpochMs = MutableStateFlow(0L)
    val lastUsersSyncEpochMs: StateFlow<Long> = _lastUsersSyncEpochMs.asStateFlow()

    private var userDocListener: ListenerRegistration? = null
    private var allUsersListener: ListenerRegistration? = null
    private var transactionsListener: ListenerRegistration? = null
    private var adminConfigListener: ListenerRegistration? = null
    private var supportChatListener: ListenerRegistration? = null
    @Volatile
    private var hasLoadedInitialSupportChats: Boolean = false
    @Volatile
    private var lastSupportChatNotifiedId: String = ""
    private var supportCallsListener: ListenerRegistration? = null
    private var supportCallSettingsListener: ListenerRegistration? = null
    private var activeVoiceClipsListener: ListenerRegistration? = null
    private var aviatorBetsListener: ListenerRegistration? = null
    private var aviatorStateListener: ListenerRegistration? = null
    private var localLastObservedForceCrashTime: Long = 0L
    private var localLastObservedForceHighTime: Long = 0L
    @Volatile
    private var hasProcessedInitialAdminSnapshot: Boolean = false
    @Volatile
    private var lastLocalAdminWriteAtMs: Long = 0L
    @Volatile
    private var isAdminMonitorOnly: Boolean = com.example.BuildConfig.APPLICATION_ID.contains("admin", ignoreCase = true)
    private val pendingLocalAdminUserWrites = java.util.concurrent.ConcurrentHashMap<String, Pair<User, Long>>()
    private val pendingLocalTxnOverrides = java.util.concurrent.ConcurrentHashMap<String, Pair<TransactionRecord, Long>>()
    private val localSyncGuardWindowMs = 15_000L
    @Volatile
    private var isOnAviatorScreen: Boolean = false
    @Volatile
    private var remoteLeaderDeviceId: String = ""
    @Volatile
    private var remoteLeaderUpdatedAtMs: Long = 0L
    @Volatile
    private var remoteLeaderHasBet: Boolean = false
    @Volatile
    private var remoteLeaderOnAviator: Boolean = false
    @Volatile
    private var lastObservedRemoteMult: Double = 1.00
    @Volatile
    private var nonAviatorStealthRoundCounter: Int = 0
    @Volatile
    private var nonAviatorStealthNextBaitGap: Int = 7
    @Volatile
    private var nonAviatorStealthBaitActive: Boolean = false

    private val myDeviceId: String by lazy {
        prefs.getString("unique_device_id", null)
            ?: "DEV_${System.currentTimeMillis()}_${(1000..9999).random()}".also {
                prefs.edit().putString("unique_device_id", it).apply()
            }
    }

    fun setAdminMonitorMode(enabled: Boolean) {
        val modeChanged = isAdminMonitorOnly != enabled
        isAdminMonitorOnly = enabled
        if (enabled) {
            userDocListener?.remove()
            userDocListener = null
        }
        if (modeChanged) {
            seedTransactionBaseline(_transactions.value)
        }
    }

    private val sessionStartTimeMs = System.currentTimeMillis()
    private val txnRingtoneLock = Any()
    private val knownTxnStatuses = mutableMapOf<String, TransactionStatus>()
    private val emittedRingtoneKeys = mutableSetOf<String>()

    private val _paymentRingtoneEvents = MutableSharedFlow<PaymentRingtoneEvent>(extraBufferCapacity = 16)
    val paymentRingtoneEvents: SharedFlow<PaymentRingtoneEvent> = _paymentRingtoneEvents.asSharedFlow()

    private val _latestPaymentAlert = MutableStateFlow<PaymentRingtoneEvent?>(null)
    val latestPaymentAlert: StateFlow<PaymentRingtoneEvent?> = _latestPaymentAlert.asStateFlow()

    private val _approvedDepositPopup = MutableStateFlow<PaymentRingtoneEvent?>(null)
    val approvedDepositPopup: StateFlow<PaymentRingtoneEvent?> = _approvedDepositPopup.asStateFlow()

    fun dismissLatestPaymentAlert() {
        _latestPaymentAlert.value = null
    }

    fun dismissApprovedDepositPopup() {
        _approvedDepositPopup.value = null
    }

    private val gameAlertLock = Any()
    private val lastPlayerGameAlertAtByMobile = mutableMapOf<String, Long>()
    private val alertedGameWaitingAtByMobile = mutableMapOf<String, Long>()

    private val _playerGameAlertEvents = MutableSharedFlow<PlayerGameAlertEvent>(extraBufferCapacity = 16)
    val playerGameAlertEvents: SharedFlow<PlayerGameAlertEvent> = _playerGameAlertEvents.asSharedFlow()

    private val _latestPlayerGameAlert = MutableStateFlow<PlayerGameAlertEvent?>(null)
    val latestPlayerGameAlert: StateFlow<PlayerGameAlertEvent?> = _latestPlayerGameAlert.asStateFlow()

    fun dismissLatestPlayerGameAlert() {
        _latestPlayerGameAlert.value = null
    }

    fun triggerTestPlayerGameAlert() {
        val sample = PlayerGameAlertEvent(
            eventId = "GAME-TEST-${System.currentTimeMillis()}",
            userId = "SG-TEST",
            userName = "Test Player",
            userMobile = "9876543210",
            gameName = "Spribe Aviator ✈️",
            walletMrp = 1500.0,
            alertType = "ENTERED_GAME",
            amount = 0.0
        )
        _latestPlayerGameAlert.value = sample
        _playerGameAlertEvents.tryEmit(sample)
        scope.launch(Dispatchers.Main) {
            runCatching {
                com.example.util.PaymentRingtonePlayer.playPlayerGameAlertRingtone(
                    context = context.applicationContext,
                    forceTest = true,
                    eventId = sample.eventId
                )
            }
        }
    }

    private fun maybeEmitPlayerGameAlert(
        userId: String,
        userName: String,
        userMobile: String,
        gameName: String,
        walletMrp: Double,
        activityTimestampMs: Long,
        alertType: String = "ENTERED_GAME",
        amount: Double = 0.0,
        fromCloudSnapshot: Boolean = false
    ) {
        if (!isAdminMonitorOnly) return
        if (!com.example.util.PaymentRingtonePlayer.refreshConfig(context.applicationContext).gameEntryAlertEnabled) return
        val cleanMobile = userMobile.trim()
        val cleanName = userName.trim().ifBlank { "Player" }
        val cleanGame = gameName.trim()
        if (cleanMobile.isBlank() || cleanGame.isBlank() || cleanGame.equals("Home", ignoreCase = true)) return
        if (
            cleanName.contains("Parity Tester", ignoreCase = true) ||
            cleanName.contains("Rahul Verma", ignoreCase = true) ||
            cleanMobile == "9876502233" ||
            cleanMobile == "0000000000"
        ) {
            return
        }
        val now = System.currentTimeMillis()
        if (fromCloudSnapshot && activityTimestampMs < sessionStartTimeMs - 15_000L) return

        val key = cleanMobile.takeLast(10).ifBlank { userId.ifBlank { cleanName } }
        val event = synchronized(gameAlertLock) {
            val prevAlertedAt = lastPlayerGameAlertAtByMobile[key] ?: 0L
            val prevWaitingAt = alertedGameWaitingAtByMobile[key] ?: 0L
            if (alertType == "ENTERED_GAME") {
                if (activityTimestampMs <= prevWaitingAt) return@synchronized null
                if (now - prevAlertedAt < 10_000L) return@synchronized null
                alertedGameWaitingAtByMobile[key] = activityTimestampMs
            } else {
                if (activityTimestampMs <= prevWaitingAt && (now - prevAlertedAt) < 6_000L) return@synchronized null
            }
            val eventId = "GAME-$key-$alertType-$activityTimestampMs"
            if (!emittedRingtoneKeys.add(eventId)) return@synchronized null
            lastPlayerGameAlertAtByMobile[key] = now
            PlayerGameAlertEvent(
                eventId = eventId,
                userId = userId.ifBlank { "SG-LIVE" },
                userName = cleanName,
                userMobile = cleanMobile,
                gameName = cleanGame,
                walletMrp = walletMrp,
                alertType = alertType,
                amount = amount,
                timestamp = activityTimestampMs
            )
        } ?: return

        _latestPlayerGameAlert.value = event
        _playerGameAlertEvents.tryEmit(event)
        scope.launch(Dispatchers.Main) {
            runCatching {
                com.example.util.PaymentRingtonePlayer.playPlayerGameAlertRingtone(
                    context = context.applicationContext,
                    eventId = event.eventId
                )
            }
        }
    }

    private fun isSameNormalizedMobile(first: String, second: String): Boolean {
        val a = first.filter { it.isDigit() }
        val b = second.filter { it.isDigit() }
        if (a.isBlank() || b.isBlank()) return false
        return if (a.length >= 10 && b.length >= 10) {
            a.takeLast(10) == b.takeLast(10)
        } else {
            a == b
        }
    }

    private fun seedTransactionBaseline(list: List<TransactionRecord>) {
        synchronized(txnRingtoneLock) {
            list.forEach { txn ->
                knownTxnStatuses[txn.id] = txn.status
            }
        }
    }

    private fun loadAdminAlertedTxnIdsLocked(): MutableList<String> {
        val raw = prefs.getString("admin_alerted_qr_txn_ids", "") ?: ""
        return raw.split(",").filter { it.isNotBlank() }.toMutableList()
    }

    private fun hasAdminAlertedTxnLocked(txnId: String): Boolean {
        return loadAdminAlertedTxnIdsLocked().contains(txnId)
    }

    private fun recordAdminAlertedTxnLocked(txnId: String) {
        val list = loadAdminAlertedTxnIdsLocked()
        if (!list.contains(txnId)) {
            list.add(txnId)
            val trimmed = if (list.size > 150) list.takeLast(150) else list
            prefs.edit().putString("admin_alerted_qr_txn_ids", trimmed.joinToString(",")).apply()
        }
    }

    private fun getAdminBaselineEpochMs(): Long {
        val stored = prefs.getLong("admin_last_seen_epoch_ms", 0L)
        return if (stored > 0L) minOf(sessionStartTimeMs, stored) else sessionStartTimeMs
    }

    @Volatile
    private var lastAdminEpochWriteAtMs: Long = 0L

    private fun markAdminSyncEpoch(force: Boolean = false) {
        if (!isAdminMonitorOnly) return
        val now = System.currentTimeMillis()
        if (!force && (now - lastAdminEpochWriteAtMs) < 30_000L) return
        lastAdminEpochWriteAtMs = now
        prefs.edit().putLong("admin_last_seen_epoch_ms", now).apply()
    }

    private fun normalizedPhoneKey(mobile: String): String {
        val digits = mobile.filter { it.isDigit() }.takeLast(10)
        return if (digits.length >= 7) digits else mobile.trim()
    }

    private fun loadPrefsIdList(key: String): MutableList<String> {
        val raw = prefs.getString(key, "") ?: ""
        return raw.split(",").filter { it.isNotBlank() }.toMutableList()
    }

    private fun trackPlayerPendingDeposit(mobile: String, txnId: String) {
        val norm = normalizedPhoneKey(mobile)
        if (norm.isBlank() || txnId.isBlank()) return
        synchronized(txnRingtoneLock) {
            val key = "player_tracked_dep_$norm"
            val list = loadPrefsIdList(key)
            if (!list.contains(txnId)) {
                list.add(txnId)
                val trimmed = if (list.size > 120) list.takeLast(120) else list
                prefs.edit().putString(key, trimmed.joinToString(",")).apply()
            }
        }
    }

    private fun isPlayerTrackedDeposit(mobile: String, txnId: String): Boolean {
        val norm = normalizedPhoneKey(mobile)
        if (norm.isBlank() || txnId.isBlank()) return false
        return loadPrefsIdList("player_tracked_dep_$norm").contains(txnId)
    }

    private fun hasPlayerNotifiedApprovedTxn(mobile: String, txnId: String): Boolean {
        val norm = normalizedPhoneKey(mobile)
        if (norm.isBlank() || txnId.isBlank()) return false
        return loadPrefsIdList("player_notified_approved_$norm").contains(txnId)
    }

    private fun markPlayerNotifiedApprovedTxn(mobile: String, txnId: String) {
        val norm = normalizedPhoneKey(mobile)
        if (norm.isBlank() || txnId.isBlank()) return
        val notifKey = "player_notified_approved_$norm"
        val notifiedList = loadPrefsIdList(notifKey)
        if (!notifiedList.contains(txnId)) {
            notifiedList.add(txnId)
            val trimmed = if (notifiedList.size > 150) notifiedList.takeLast(150) else notifiedList
            prefs.edit().putString(notifKey, trimmed.joinToString(",")).apply()
        }
        val trackKey = "player_tracked_dep_$norm"
        val trackedList = loadPrefsIdList(trackKey)
        if (trackedList.remove(txnId)) {
            prefs.edit().putString(trackKey, trackedList.joinToString(",")).apply()
        }
    }

    private fun reconcilePlayerApprovedDepositNotifications(user: User?) {
        if (isAdminMonitorOnly || user == null) return
        val mobile = user.mobileNumber
        if (mobile.isBlank()) return
        val matchingApproved = _transactions.value.filter { txn ->
            txn.type == TransactionType.DEPOSIT &&
                txn.status == TransactionStatus.APPROVED &&
                isSameNormalizedMobile(txn.userMobile, mobile) &&
                !hasPlayerNotifiedApprovedTxn(mobile, txn.id) &&
                (isPlayerTrackedDeposit(mobile, txn.id) || txn.timestamp >= sessionStartTimeMs - 300_000L)
        }
        matchingApproved.forEach { txn ->
            maybeEmitPaymentRingtoneForTxn(
                txn = txn,
                prevStatus = TransactionStatus.PENDING,
                fromCloudSnapshot = true
            )
        }
    }

    internal fun shouldEmitDepositNotificationForTxn(txn: TransactionRecord): Boolean {
        if (txn.type != TransactionType.DEPOSIT) return false
        val idUpper = txn.id.uppercase(java.util.Locale.US)
        if (idUpper.startsWith("BET-") ||
            idUpper.startsWith("WIN-") ||
            idUpper.startsWith("GAME-") ||
            idUpper.startsWith("REF-") ||
            idUpper.startsWith("ADM-") ||
            idUpper.startsWith("BON-") ||
            idUpper.startsWith("WDR-")
        ) {
            return false
        }
        val methodLower = txn.paymentMethod.lowercase(java.util.Locale.US)
        if (methodLower.contains("game") ||
            methodLower.contains("aviator") ||
            methodLower.contains("refund") ||
            methodLower.contains("bonus") ||
            methodLower.contains("payout")
        ) {
            return false
        }
        return true
    }

    private fun maybeEmitPaymentRingtoneForTxn(
        txn: TransactionRecord,
        prevStatus: TransactionStatus?,
        fromCloudSnapshot: Boolean = false
    ) {
        if (!shouldEmitDepositNotificationForTxn(txn)) return
        val adminMode = isAdminMonitorOnly
        val activeUserMobile = _currentUser.value?.mobileNumber.orEmpty()

        val shouldEmit = if (adminMode) {
            // Admin ringtone ONLY when a new PENDING QR/UPI payment is received (never after approval)
            val baselineEpoch = getAdminBaselineEpochMs()
            val isRecentEnough = !fromCloudSnapshot || txn.timestamp >= baselineEpoch - 300_000L
            prevStatus == null &&
                txn.status == TransactionStatus.PENDING &&
                isRecentEnough &&
                !hasAdminAlertedTxnLocked(txn.id)
        } else {
            // Player / Game APK notification + Congratulations popup when deposit is approved
            val belongsToActivePlayer = activeUserMobile.isNotBlank() &&
                isSameNormalizedMobile(txn.userMobile, activeUserMobile)
            val alreadyNotified = belongsToActivePlayer && hasPlayerNotifiedApprovedTxn(activeUserMobile, txn.id)
            val wasTrackedPending = belongsToActivePlayer && isPlayerTrackedDeposit(activeUserMobile, txn.id)
            val isNewApprovedDeposit = prevStatus == null &&
                txn.status == TransactionStatus.APPROVED &&
                (!fromCloudSnapshot || wasTrackedPending || txn.timestamp >= sessionStartTimeMs - 300_000L)
            val transitionedToApproved = prevStatus != null &&
                prevStatus != TransactionStatus.APPROVED &&
                txn.status == TransactionStatus.APPROVED
            belongsToActivePlayer && !alreadyNotified && (isNewApprovedDeposit || transitionedToApproved)
        }

        val event = synchronized(txnRingtoneLock) {
            knownTxnStatuses[txn.id] = txn.status
            if (!shouldEmit) return@synchronized null
            val dedupKey = "${txn.id}_${txn.status.name}_$adminMode"
            if (!emittedRingtoneKeys.add(dedupKey)) return@synchronized null
            if (adminMode) {
                recordAdminAlertedTxnLocked(txn.id)
            } else {
                markPlayerNotifiedApprovedTxn(activeUserMobile, txn.id)
            }
            PaymentRingtoneEvent(
                eventId = "RING-${txn.id}-${txn.status.name}",
                txnId = txn.id,
                userName = txn.userName.ifBlank { "Player" },
                userMobile = txn.userMobile,
                amount = txn.amount,
                statusLabel = if (txn.status == TransactionStatus.APPROVED) {
                    "QR PAYMENT SUCCESS & CREDITED"
                } else {
                    "NEW QR PAYMENT RECEIVED"
                },
                isAdminSide = adminMode
            )
        } ?: return

        if (adminMode) {
            _latestPaymentAlert.value = event
            _paymentRingtoneEvents.tryEmit(event)
            scope.launch(Dispatchers.Main) {
                runCatching {
                    com.example.util.PaymentRingtonePlayer.playPaymentRingtone(
                        context = context.applicationContext,
                        eventId = event.eventId
                    )
                }
            }
        } else {
            _approvedDepositPopup.value = event
            val amtLabel = String.format(java.util.Locale.US, "%.2f", event.amount)
            pushInAppNotification(
                title = "✅ ₹$amtLabel Add Money Success!",
                message = "Aapka deposit (${event.txnId}) SUCCESS ho gaya & Game Wallet me credit ho gaya hai.",
                category = InAppNotificationCategory.WALLET,
                badgeText = "SUCCESS",
                targetRoute = "WALLET_HISTORY"
            )
            com.example.util.PlayerDepositNotificationHelper.showDepositApprovedNotification(
                context = context.applicationContext,
                event = event
            )
            scope.launch(Dispatchers.Main) {
                runCatching { com.example.util.CasinoSoundEffects.playBigWin() }
            }
        }
    }

    private val maxAdminPinAttempts = 5
    private val adminLockoutDurationMs = 60_000L
    private var adminFailedAttempts: Int = prefs.getInt("admin_pin_failed_attempts", 0)
    private var adminLockoutUntilMs: Long = prefs.getLong("admin_pin_lockout_until", 0L)

    fun getAdminLockoutRemainingSeconds(): Int {
        val remaining = adminLockoutUntilMs - System.currentTimeMillis()
        return if (remaining > 0L) ((remaining + 999L) / 1000L).toInt() else 0
    }

    internal fun getStoredPinHashForTest(mobile: String): String? =
        prefs.getString("u_${mobile}_pin_hash", null)

    internal fun getLegacyPlainPinForTest(mobile: String): String? =
        prefs.getString("u_${mobile}_pin", null)

    private val _inAppNotifications = MutableStateFlow<List<InAppNotificationItem>>(emptyList())
    val inAppNotifications: StateFlow<List<InAppNotificationItem>> = _inAppNotifications.asStateFlow()

    private val _activeInAppBanner = MutableStateFlow<InAppNotificationItem?>(null)
    val activeInAppBanner: StateFlow<InAppNotificationItem?> = _activeInAppBanner.asStateFlow()

    private fun saveInAppNotificationsLocal(items: List<InAppNotificationItem>) {
        try {
            val arr = JSONArray()
            items.take(60).forEach { n ->
                arr.put(
                    JSONObject().apply {
                        put("id", n.id)
                        put("title", n.title)
                        put("message", n.message)
                        put("category", n.category.name)
                        put("timestamp", n.timestamp)
                        put("isRead", n.isRead)
                        put("badgeText", n.badgeText)
                        if (n.targetRoute != null) put("targetRoute", n.targetRoute)
                    }
                )
            }
            prefs.edit().putString("in_app_notifications_json", arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadInAppNotificationsLocal() {
        val raw = prefs.getString("in_app_notifications_json", null)
        val loaded = if (!raw.isNullOrBlank()) {
            try {
                val arr = JSONArray(raw)
                val list = mutableListOf<InAppNotificationItem>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val cat = try {
                        InAppNotificationCategory.valueOf(obj.optString("category", InAppNotificationCategory.WALLET.name))
                    } catch (_: Exception) {
                        InAppNotificationCategory.WALLET
                    }
                    list.add(
                        InAppNotificationItem(
                            id = obj.optString("id", "N-$i"),
                            title = obj.optString("title", "51CLUB Alert"),
                            message = obj.optString("message", ""),
                            category = cat,
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                            isRead = obj.optBoolean("isRead", false),
                            badgeText = obj.optString("badgeText", "LIVE"),
                            targetRoute = obj.optString("targetRoute", "").takeIf { it.isNotBlank() }
                        )
                    )
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }

        if (loaded.isNotEmpty()) {
            _inAppNotifications.value = loaded.sortedByDescending { it.timestamp }
        } else if (!isAdminMonitorOnly) {
            val welcome = InAppNotificationItem(
                id = "WELCOME-51CLUB",
                title = "👑 Welcome to 51CLUB Casino",
                message = "Enjoy 6 Classic Casino Games (Slots, Roulette, Blackjack, Poker, Bingo, Teen Patti), instant UPI & 24x7 Support!",
                category = InAppNotificationCategory.PROMO,
                badgeText = "VIP",
                targetRoute = "HOME"
            )
            _inAppNotifications.value = listOf(welcome)
            saveInAppNotificationsLocal(listOf(welcome))
        }
    }

    fun pushInAppNotification(
        title: String,
        message: String,
        category: InAppNotificationCategory = InAppNotificationCategory.WALLET,
        badgeText: String = "LIVE",
        targetRoute: String? = null,
        showBanner: Boolean = true,
        dedupId: String? = null
    ) {
        val id = dedupId ?: "NOTIF-${System.currentTimeMillis()}-${Random.nextInt(100, 999)}"
        val existing = _inAppNotifications.value
        if (dedupId != null && existing.any { it.id == dedupId }) return
        val item = InAppNotificationItem(
            id = id,
            title = title,
            message = message,
            category = category,
            timestamp = System.currentTimeMillis(),
            isRead = false,
            badgeText = badgeText,
            targetRoute = targetRoute
        )
        val updated = (listOf(item) + existing).take(60)
        _inAppNotifications.value = updated
        saveInAppNotificationsLocal(updated)
        if (showBanner && !isAdminMonitorOnly) {
            _activeInAppBanner.value = item
        }
    }

    fun markNotificationRead(id: String) {
        val updated = _inAppNotifications.value.map {
            if (it.id == id) it.copy(isRead = true) else it
        }
        _inAppNotifications.value = updated
        saveInAppNotificationsLocal(updated)
        if (_activeInAppBanner.value?.id == id) {
            _activeInAppBanner.value = null
        }
    }

    fun markAllNotificationsRead() {
        val updated = _inAppNotifications.value.map { it.copy(isRead = true) }
        _inAppNotifications.value = updated
        saveInAppNotificationsLocal(updated)
        _activeInAppBanner.value = null
    }

    fun clearAllNotifications() {
        _inAppNotifications.value = emptyList()
        _activeInAppBanner.value = null
        saveInAppNotificationsLocal(emptyList())
    }

    fun dismissActiveInAppBanner() {
        _activeInAppBanner.value = null
    }

    private val _isMiningOnlyMode = MutableStateFlow(false)
    val isMiningOnlyMode: StateFlow<Boolean> = _isMiningOnlyMode.asStateFlow()

    fun setMiningOnlyMode(enabled: Boolean) {
        val changed = _isMiningOnlyMode.value != enabled
        _isMiningOnlyMode.value = enabled
        if (!enabled) {
            cryptoPositionsListener?.remove(); cryptoPositionsListener = null
            eNachMandatesListener?.remove(); eNachMandatesListener = null
            _cryptoPositions.value = emptyList()
            _eNachMandates.value = emptyList()
            _transactions.value = filterTransactionsForMode(_transactions.value)
        } else if (changed) {
            val savedTxns = deserializeTransactions(prefs.getString("transactions_json", null))
            if (savedTxns.isNotEmpty()) {
                _transactions.value = savedTxns.sortedByDescending { it.timestamp }
            }
            firestore?.let { attachMiningCloudListeners(it) }
        }
    }

    @Volatile
    private var lastReportedWasGameScreen: Boolean = false

    fun setPlayerOnAviatorScreen(active: Boolean) {
        isOnAviatorScreen = active
        if (!isAdminMonitorOnly) {
            if (active) {
                reportPlayerScreenState(
                    screenLabel = _adminConfig.value.selectedAviatorProvider.brandName,
                    isWaitingInGame = true,
                    forceResetWaiting = true
                )
            } else {
                reportPlayerScreenState(screenLabel = "Home", isWaitingInGame = false)
            }
        }
    }

    fun reportPlayerAppLifecycle(inBackground: Boolean) {
        if (isAdminMonitorOnly) return
        val cur = _currentUser.value ?: return
        val now = System.currentTimeMillis()
        val updated = if (inBackground) {
            val bgAt = if (cur.isInBackground && cur.backgroundedAtMs > 0L) cur.backgroundedAtMs else now
            cur.copy(
                isInBackground = true,
                backgroundedAtMs = bgAt,
                lastActiveAtMs = now
            )
        } else {
            cur.copy(
                isInBackground = false,
                lastActiveAtMs = now
            )
        }
        _currentUser.value = updated
        updateUserInList(updated)
        _activeFlightUserInBackground.value = updated.isInBackground
        _activeFlightUserBackgroundedAtMs.value = updated.backgroundedAtMs
        _activeFlightUserLastActiveAtMs.value = updated.lastActiveAtMs
        _activeFlightUserWaitingSinceMs.value = updated.waitingStartedAtMs
        _activeFlightUserLastBetAtMs.value = updated.lastBetAtMs
        _activeFlightUserScreenLabel.value = updated.currentScreenLabel

        val fs = firestore ?: return
        if (updated.mobileNumber.isNotBlank()) {
            fs.collection("users").document(updated.mobileNumber).set(
                hashMapOf<String, Any>(
                    "isInBackground" to updated.isInBackground,
                    "backgroundedAtMs" to updated.backgroundedAtMs,
                    "lastActiveAtMs" to updated.lastActiveAtMs,
                    "lastUpdatedAt" to now
                ),
                SetOptions.merge()
            )
        }
        fs.collection("games").document("aviator_state").set(
            hashMapOf<String, Any>(
                "ownerUserId" to updated.id,
                "ownerUserName" to updated.name,
                "ownerMobile" to updated.mobileNumber,
                "ownerWalletMrp" to updated.wallet.totalBalance,
                "ownerInBackground" to updated.isInBackground,
                "ownerBackgroundedAtMs" to updated.backgroundedAtMs,
                "ownerLastActiveAtMs" to updated.lastActiveAtMs,
                "ownerWaitingSinceMs" to updated.waitingStartedAtMs,
                "ownerLastBetAtMs" to updated.lastBetAtMs,
                "ownerScreenLabel" to updated.currentScreenLabel,
                "timestamp" to now
            ),
            SetOptions.merge()
        )
    }

    fun reportPlayerScreenState(
        screenLabel: String,
        isWaitingInGame: Boolean = false,
        forceResetWaiting: Boolean = false
    ) {
        if (isAdminMonitorOnly) return
        val cur = _currentUser.value ?: return
        val now = System.currentTimeMillis()
        val cleanLabel = screenLabel.trim().ifBlank { "Home" }
        val newWaitingAt = when {
            isWaitingInGame && (forceResetWaiting || !lastReportedWasGameScreen || cur.waitingStartedAtMs <= 0L || !cur.currentScreenLabel.equals(cleanLabel, true)) -> now
            else -> cur.waitingStartedAtMs
        }
        val labelChanged = !cur.currentScreenLabel.equals(cleanLabel, ignoreCase = false)
        val waitingChanged = cur.waitingStartedAtMs != newWaitingAt
        val bgChanged = cur.isInBackground
        lastReportedWasGameScreen = isWaitingInGame

        _activeFlightUserInBackground.value = false
        _activeFlightUserBackgroundedAtMs.value = cur.backgroundedAtMs
        _activeFlightUserLastActiveAtMs.value = now
        _activeFlightUserWaitingSinceMs.value = newWaitingAt
        _activeFlightUserLastBetAtMs.value = cur.lastBetAtMs
        _activeFlightUserScreenLabel.value = cleanLabel

        val updated = if (labelChanged || waitingChanged || bgChanged) {
            val u = cur.copy(
                isInBackground = false,
                lastActiveAtMs = now,
                waitingStartedAtMs = newWaitingAt,
                currentScreenLabel = cleanLabel
            )
            _currentUser.value = u
            // Update in-memory list cleanly without rewriting 40 SharedPreferences keys on navigation
            val exists = _allUsers.value.any { it.mobileNumber == u.mobileNumber }
            if (exists) {
                _allUsers.value = _allUsers.value.map { if (it.mobileNumber == u.mobileNumber) u else it }
            }
            u
        } else {
            cur
        }

        val fs = firestore ?: return
        if (updated.mobileNumber.isNotBlank()) {
            fs.collection("users").document(updated.mobileNumber).set(
                hashMapOf<String, Any>(
                    "isInBackground" to false,
                    "lastActiveAtMs" to now,
                    "waitingStartedAtMs" to updated.waitingStartedAtMs,
                    "currentScreenLabel" to updated.currentScreenLabel,
                    "lastUpdatedAt" to now
                ),
                SetOptions.merge()
            )
        }
        fs.collection("games").document("aviator_state").set(
            hashMapOf<String, Any>(
                "ownerUserId" to updated.id,
                "ownerUserName" to updated.name,
                "ownerMobile" to updated.mobileNumber,
                "ownerWalletMrp" to updated.wallet.totalBalance,
                "ownerInBackground" to false,
                "ownerBackgroundedAtMs" to updated.backgroundedAtMs,
                "ownerLastActiveAtMs" to now,
                "ownerWaitingSinceMs" to updated.waitingStartedAtMs,
                "ownerLastBetAtMs" to updated.lastBetAtMs,
                "ownerScreenLabel" to updated.currentScreenLabel,
                "timestamp" to now
            ),
            SetOptions.merge()
        )
    }

    fun refreshPlayerPresenceHeartbeat() {
        if (isAdminMonitorOnly) return
        val cur = _currentUser.value ?: return
        val now = System.currentTimeMillis()
        // Update lightweight telemetry without re-emitting full User flows or rewriting SharedPreferences
        if (_activeFlightUserInBackground.value) {
            _activeFlightUserInBackground.value = false
        }
        _activeFlightUserLastActiveAtMs.value = now
        val fs = firestore ?: return
        if (cur.mobileNumber.isNotBlank()) {
            fs.collection("users").document(cur.mobileNumber).set(
                hashMapOf<String, Any>(
                    "isInBackground" to false,
                    "lastActiveAtMs" to now,
                    "lastUpdatedAt" to now
                ),
                SetOptions.merge()
            )
        }
        fs.collection("games").document("aviator_state").set(
            hashMapOf<String, Any>(
                "ownerInBackground" to false,
                "ownerLastActiveAtMs" to now,
                "timestamp" to now
            ),
            SetOptions.merge()
        )
    }

    fun setDarkThemeStyle(themeKey: String) {
        _darkThemeKey.value = themeKey
        prefs.edit().putString("app_dark_theme_key", themeKey).apply()
    }

    fun setAppLanguage(languageCode: String) {
        val normalized = AppLanguage.fromCode(languageCode).code
        _appLanguage.value = normalized
        prefs.edit().putString("app_language", normalized).apply()
    }

    // Support Chat Messages (User to Bot & Admin, and Admin replies)
    private val _supportMessages = MutableStateFlow<List<SupportChatMessage>>(emptyList())
    val supportMessages: StateFlow<List<SupportChatMessage>> = _supportMessages.asStateFlow()

    // Direct Support Calling (Player <-> Admin) + Do Not Disturb (DND) control
    private val _supportCalls = MutableStateFlow<List<SupportCallSession>>(emptyList())
    val supportCalls: StateFlow<List<SupportCallSession>> = _supportCalls.asStateFlow()

    private val _supportCallSettings = MutableStateFlow(
        SupportCallSettings(
            doNotDisturb = prefs.getBoolean("support_calls_dnd_enabled", false),
            updatedAt = prefs.getLong("support_calls_dnd_updated_at", 0L)
        )
    )
    val supportCallSettings: StateFlow<SupportCallSettings> = _supportCallSettings.asStateFlow()

    private val _activeCallVoiceClips = MutableStateFlow<List<SupportVoiceClip>>(emptyList())
    val activeCallVoiceClips: StateFlow<List<SupportVoiceClip>> = _activeCallVoiceClips.asStateFlow()

    // Current logged-in user
    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    // All registered users (managed by Admin)
    private val _allUsers = MutableStateFlow<List<User>>(emptyList())
    val allUsers: StateFlow<List<User>> = _allUsers.asStateFlow()

    // Admin Configurations
    private val _adminConfig = MutableStateFlow(AdminConfig())
    val adminConfig: StateFlow<AdminConfig> = _adminConfig.asStateFlow()

    // App Dark Theme Style preference (always dark luxury)
    private val _darkThemeKey = MutableStateFlow("LUXURY_DARK")
    val darkThemeKey: StateFlow<String> = _darkThemeKey.asStateFlow()

    // App Language preference ("en", "hi", "mr", "gu", "ta", "kn", "te")
    private val _appLanguage = MutableStateFlow("en")
    val appLanguage: StateFlow<String> = _appLanguage.asStateFlow()

    // Sound Effects, Haptics & Favorite Games Preferences
    private val _soundEffectsEnabled = MutableStateFlow(true)
    val soundEffectsEnabled: StateFlow<Boolean> = _soundEffectsEnabled.asStateFlow()

    private val _hapticsEnabled = MutableStateFlow(true)
    val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

    private val _favoriteGameRoutes = MutableStateFlow<Set<String>>(emptySet())
    val favoriteGameRoutes: StateFlow<Set<String>> = _favoriteGameRoutes.asStateFlow()

    // Biometric Face-ID / Fingerprint Security
    private val _biometricLoginEnabled = MutableStateFlow(true)
    val biometricLoginEnabled: StateFlow<Boolean> = _biometricLoginEnabled.asStateFlow()

    private val _biometricAppLockEnabled = MutableStateFlow(false)
    val biometricAppLockEnabled: StateFlow<Boolean> = _biometricAppLockEnabled.asStateFlow()

    private val _lastBiometricMobile = MutableStateFlow<String?>(null)
    val lastBiometricMobile: StateFlow<String?> = _lastBiometricMobile.asStateFlow()

    // Crypto Mining & Investment Hub + Fingerprint Hub Lock
    private val _cryptoVaultLockEnabled = MutableStateFlow(false)
    val cryptoVaultLockEnabled: StateFlow<Boolean> = _cryptoVaultLockEnabled.asStateFlow()

    private val _cryptoPositions = MutableStateFlow<List<CryptoInvestmentPosition>>(emptyList())
    val cryptoPositions: StateFlow<List<CryptoInvestmentPosition>> = _cryptoPositions.asStateFlow()

    private val _eNachMandates = MutableStateFlow<List<ENachMandateRecord>>(emptyList())
    val eNachMandates: StateFlow<List<ENachMandateRecord>> = _eNachMandates.asStateFlow()

    private val _mobileRecharges = MutableStateFlow<List<MobileRechargeRecord>>(emptyList())
    val mobileRecharges: StateFlow<List<MobileRechargeRecord>> = _mobileRecharges.asStateFlow()

    private val _selectedCryptoHubSection = MutableStateFlow(CryptoHubSection.NORMAL_VIP_PLANS)
    val selectedCryptoHubSection: StateFlow<CryptoHubSection> = _selectedCryptoHubSection.asStateFlow()

    fun setSelectedCryptoHubSection(section: CryptoHubSection) {
        _selectedCryptoHubSection.value = section
    }

    // Provably Fair SHA-256 + Blockchain Anchor State
    private var pfCurrentServerSeed: String = ProvablyFairEngine.generateRandomSeed()
    private val _pfServerSeedHash = MutableStateFlow(ProvablyFairEngine.sha256(pfCurrentServerSeed))
    val pfServerSeedHash: StateFlow<String> = _pfServerSeedHash.asStateFlow()

    private val _pfClientSeed = MutableStateFlow("CLUB51VIP-${(100..999).random()}")
    val pfClientSeed: StateFlow<String> = _pfClientSeed.asStateFlow()

    private val _pfNonce = MutableStateFlow(1L)
    val pfNonce: StateFlow<Long> = _pfNonce.asStateFlow()

    private val _pfLastRevealedServerSeed = MutableStateFlow<String?>(null)
    val pfLastRevealedServerSeed: StateFlow<String?> = _pfLastRevealedServerSeed.asStateFlow()

    private val _pfRecentProofs = MutableStateFlow<List<ProvablyFairRoundProof>>(emptyList())
    val pfRecentProofs: StateFlow<List<ProvablyFairRoundProof>> = _pfRecentProofs.asStateFlow()

    // Salon Prive Private Rooms & 3D Lounge Avatar
    private val _activeSalonRoom = MutableStateFlow<SalonPriveRoom?>(null)
    val activeSalonRoom: StateFlow<SalonPriveRoom?> = _activeSalonRoom.asStateFlow()
    private var salonRoomListener: ListenerRegistration? = null

    private val _selectedAvatarId = MutableStateFlow(CasinoAvatarStyle.ROYAL_KING.id)
    val selectedAvatarId: StateFlow<String> = _selectedAvatarId.asStateFlow()

    private val _selectedTopUpCoupon = MutableStateFlow<TopUpCoupon?>(null)
    val selectedTopUpCoupon: StateFlow<TopUpCoupon?> = _selectedTopUpCoupon.asStateFlow()

    private val _usedTopUpCouponCodes = MutableStateFlow<Set<String>>(emptySet())
    val usedTopUpCouponCodes: StateFlow<Set<String>> = _usedTopUpCouponCodes.asStateFlow()

    private val _pendingDeepLinkReferralCode = MutableStateFlow<String?>(null)
    val pendingDeepLinkReferralCode: StateFlow<String?> = _pendingDeepLinkReferralCode.asStateFlow()

    fun setPendingDeepLinkReferralCode(rawUriOrCode: String?) {
        val extracted = extractReferralCode(rawUriOrCode.orEmpty())
        if (extracted.isNotBlank()) {
            _pendingDeepLinkReferralCode.value = extracted
        }
    }

    fun clearPendingDeepLinkReferralCode() {
        _pendingDeepLinkReferralCode.value = null
    }

    fun getTopUpCouponsForCurrentUser(): List<TopUpCoupon> {
        val mobile = _currentUser.value?.mobileNumber.orEmpty()
        val persistedUsed = if (mobile.isNotBlank()) {
            prefs.getStringSet("used_topup_coupons_$mobile", emptySet()) ?: emptySet()
        } else {
            emptySet()
        }
        val combinedUsed = _usedTopUpCouponCodes.value + persistedUsed
        return defaultTopUpCoupons().map { coupon ->
            if (coupon.code in combinedUsed) {
                coupon.copy(status = TopUpCouponStatus.USED)
            } else {
                coupon
            }
        }
    }

    fun selectTopUpCouponForDeposit(coupon: TopUpCoupon) {
        if (coupon.status == TopUpCouponStatus.UNUSED) {
            _selectedTopUpCoupon.value = coupon
        }
    }

    fun clearSelectedTopUpCoupon() {
        _selectedTopUpCoupon.value = null
    }

    private fun markTopUpCouponUsed(code: String) {
        val mobile = _currentUser.value?.mobileNumber.orEmpty()
        val updated = (_usedTopUpCouponCodes.value + code).toSet()
        _usedTopUpCouponCodes.value = updated
        if (mobile.isNotBlank()) {
            prefs.edit().putStringSet("used_topup_coupons_$mobile", updated).apply()
        }
        _selectedTopUpCoupon.value = null
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        _soundEffectsEnabled.value = enabled
        CasinoSoundEffects.isSoundEnabled = enabled
        prefs.edit().putBoolean("app_sound_effects_enabled", enabled).apply()
    }

    fun setHapticsEnabled(enabled: Boolean) {
        _hapticsEnabled.value = enabled
        prefs.edit().putBoolean("app_haptics_enabled", enabled).apply()
    }

    fun toggleFavoriteGame(routeName: String) {
        val updated = _favoriteGameRoutes.value.toMutableSet()
        if (!updated.add(routeName)) {
            updated.remove(routeName)
        }
        _favoriteGameRoutes.value = updated
        prefs.edit().putStringSet("favorite_game_routes", updated).apply()
    }

    // Transactions list
    private val _transactions = MutableStateFlow<List<TransactionRecord>>(emptyList())
    val transactions: StateFlow<List<TransactionRecord>> = _transactions.asStateFlow()

    // Security Audit logs
    private val _auditLogs = MutableStateFlow<List<SecurityAuditEntry>>(emptyList())
    val auditLogs: StateFlow<List<SecurityAuditEntry>> = _auditLogs.asStateFlow()

    // Gmail Deposit & Withdrawal Alert Logs
    private val _emailAlertLogs = MutableStateFlow<List<EmailAlertLog>>(emptyList())
    val emailAlertLogs: StateFlow<List<EmailAlertLog>> = _emailAlertLogs.asStateFlow()

    // Real OTP Audit Logs (OTPs are generated & verified strictly on Secure Backend Proxy)
    private val _whatsAppOtpLogs = MutableStateFlow<List<WhatsAppOtpLog>>(emptyList())
    val whatsAppOtpLogs: StateFlow<List<WhatsAppOtpLog>> = _whatsAppOtpLogs.asStateFlow()

    // Aviator Game State
    private val _aviatorState = MutableStateFlow(AviatorState.WAITING_BETS)
    val aviatorState: StateFlow<AviatorState> = _aviatorState.asStateFlow()

    private val _aviatorMultiplier = MutableStateFlow(1.00)
    val aviatorMultiplier: StateFlow<Double> = _aviatorMultiplier.asStateFlow()

    private val _aviatorCountdown = MutableStateFlow(5)
    val aviatorCountdown: StateFlow<Int> = _aviatorCountdown.asStateFlow()

    private val _myActiveAviatorBet = MutableStateFlow<Double?>(null)
    val myActiveAviatorBet: StateFlow<Double?> = _myActiveAviatorBet.asStateFlow()

    private val _myAviatorWonAmount = MutableStateFlow<Double?>(null)
    val myAviatorWonAmount: StateFlow<Double?> = _myAviatorWonAmount.asStateFlow()

    private val _myAviatorCashoutMult1 = MutableStateFlow<Double?>(null)
    val myAviatorCashoutMult1: StateFlow<Double?> = _myAviatorCashoutMult1.asStateFlow()

    private val _myActiveAviatorBet2 = MutableStateFlow<Double?>(null)
    val myActiveAviatorBet2: StateFlow<Double?> = _myActiveAviatorBet2.asStateFlow()

    private val _myAviatorWonAmount2 = MutableStateFlow<Double?>(null)
    val myAviatorWonAmount2: StateFlow<Double?> = _myAviatorWonAmount2.asStateFlow()

    private val _myAviatorCashoutMult2 = MutableStateFlow<Double?>(null)
    val myAviatorCashoutMult2: StateFlow<Double?> = _myAviatorCashoutMult2.asStateFlow()

    private val _myQueuedAviatorBet1 = MutableStateFlow<Double?>(null)
    val myQueuedAviatorBet1: StateFlow<Double?> = _myQueuedAviatorBet1.asStateFlow()

    private val _myQueuedAviatorBet2 = MutableStateFlow<Double?>(null)
    val myQueuedAviatorBet2: StateFlow<Double?> = _myQueuedAviatorBet2.asStateFlow()

    private val _aviatorAutoCashout1 = MutableStateFlow<Double?>(null)
    val aviatorAutoCashout1: StateFlow<Double?> = _aviatorAutoCashout1.asStateFlow()

    private val _aviatorAutoCashout2 = MutableStateFlow<Double?>(null)
    val aviatorAutoCashout2: StateFlow<Double?> = _aviatorAutoCashout2.asStateFlow()

    private data class ProviderFlightRuntime(
        var state: AviatorState = AviatorState.WAITING_BETS,
        var multiplier: Double = 1.00,
        var countdown: Int = 5,
        var targetCrash: Double = 2.10,
        var roundId: String = "",
        var onlinePlayers: Int = 1436,
        var simulatedBets: List<LiveBet> = emptyList(),
        var activeBet1: Double? = null,
        var activeBet2: Double? = null,
        var wonAmount1: Double? = null,
        var wonAmount2: Double? = null,
        var cashoutMult1: Double? = null,
        var cashoutMult2: Double? = null,
        var queuedBet1: Double? = null,
        var queuedBet2: Double? = null,
        var activeBet1Id: String? = null,
        var activeBet2Id: String? = null,
        var queuedBet1Id: String? = null,
        var queuedBet2Id: String? = null,
        var lastSettledRoundId: String = "",
        var forceCrashTriggered: Boolean = false,
        var phaseTimerMs: Long = 0L,
        var patternCounter: Int = 0,
        var lastObservedRemoteRoundId: String = "",
        var lastObservedRemoteFlightTs: Long = 0L,
        var lastObservedRemoteMult: Double = 1.00,
        var autoCashout1: Double? = null,
        var autoCashout2: Double? = null,
        var roundServerSeed: String = ProvablyFairEngine.generateRandomSeed(),
        var roundServerHash: String = "",
        var roundClientSeed: String = "",
        var roundNonce: Long = 0L,
        var lastRevealedServerSeed: String? = null
    )

    private val aviatorLock = Any()

    private fun defaultCrashHistoryFor(provider: AviatorProvider): List<AviatorHistoryItem> = when (provider) {
        AviatorProvider.SPRIBE -> listOf(
            AviatorHistoryItem(1.45),
            AviatorHistoryItem(3.20, isHot = true),
            AviatorHistoryItem(1.12),
            AviatorHistoryItem(8.40, isHot = true),
            AviatorHistoryItem(2.05, isHot = true),
            AviatorHistoryItem(1.02),
            AviatorHistoryItem(4.75, isHot = true)
        )
        AviatorProvider.TURBO_JETX -> listOf(
            AviatorHistoryItem(6.85, isHot = true),
            AviatorHistoryItem(1.34),
            AviatorHistoryItem(2.60, isHot = true),
            AviatorHistoryItem(1.08),
            AviatorHistoryItem(14.20, isHot = true),
            AviatorHistoryItem(1.92),
            AviatorHistoryItem(3.55, isHot = true)
        )
        AviatorProvider.PRAGMATIC_SPACEMAN -> listOf(
            AviatorHistoryItem(2.42, isHot = true),
            AviatorHistoryItem(11.15, isHot = true),
            AviatorHistoryItem(1.21),
            AviatorHistoryItem(1.78),
            AviatorHistoryItem(4.90, isHot = true),
            AviatorHistoryItem(1.05),
            AviatorHistoryItem(7.30, isHot = true)
        )
        AviatorProvider.SMARTSOFT_BALLOON -> listOf(
            AviatorHistoryItem(1.62),
            AviatorHistoryItem(1.18),
            AviatorHistoryItem(5.40, isHot = true),
            AviatorHistoryItem(2.95, isHot = true),
            AviatorHistoryItem(1.04),
            AviatorHistoryItem(9.75, isHot = true),
            AviatorHistoryItem(2.12, isHot = true)
        )
        AviatorProvider.BET_CRASH -> listOf(
            AviatorHistoryItem(4.10, isHot = true),
            AviatorHistoryItem(1.55),
            AviatorHistoryItem(18.60, isHot = true),
            AviatorHistoryItem(1.27),
            AviatorHistoryItem(2.38, isHot = true),
            AviatorHistoryItem(1.09),
            AviatorHistoryItem(6.15, isHot = true)
        )
        AviatorProvider.EAGLE_CRASH -> listOf(
            AviatorHistoryItem(3.45, isHot = true),
            AviatorHistoryItem(1.24),
            AviatorHistoryItem(9.80, isHot = true),
            AviatorHistoryItem(2.15, isHot = true),
            AviatorHistoryItem(1.42),
            AviatorHistoryItem(15.30, isHot = true),
            AviatorHistoryItem(1.11)
        )
    }

    private fun buildInitialProviderRuntimes(): MutableMap<AviatorProvider, ProviderFlightRuntime> =
        mutableMapOf(
            AviatorProvider.SPRIBE to ProviderFlightRuntime(
                state = AviatorState.WAITING_BETS,
                multiplier = 1.00,
                countdown = 5,
                targetCrash = 2.35,
                roundId = "RND_SPRIBE_INIT",
                onlinePlayers = 1480
            ),
            AviatorProvider.TURBO_JETX to ProviderFlightRuntime(
                state = AviatorState.FLYING,
                multiplier = 1.48,
                countdown = 0,
                targetCrash = 3.85,
                roundId = "RND_JETX_INIT",
                onlinePlayers = 1120
            ),
            AviatorProvider.PRAGMATIC_SPACEMAN to ProviderFlightRuntime(
                state = AviatorState.WAITING_BETS,
                multiplier = 1.00,
                countdown = 3,
                targetCrash = 4.60,
                roundId = "RND_SPACE_INIT",
                onlinePlayers = 960
            ),
            AviatorProvider.SMARTSOFT_BALLOON to ProviderFlightRuntime(
                state = AviatorState.FLYING,
                multiplier = 2.26,
                countdown = 0,
                targetCrash = 5.40,
                roundId = "RND_BALLOON_INIT",
                onlinePlayers = 840
            ),
            AviatorProvider.BET_CRASH to ProviderFlightRuntime(
                state = AviatorState.CRASHED,
                multiplier = 1.82,
                countdown = 0,
                targetCrash = 1.82,
                roundId = "RND_BET_INIT",
                onlinePlayers = 1290,
                phaseTimerMs = 1500L
            ),
            AviatorProvider.EAGLE_CRASH to ProviderFlightRuntime(
                state = AviatorState.FLYING,
                multiplier = 1.76,
                countdown = 0,
                targetCrash = 4.25,
                roundId = "RND_EAGLE_INIT",
                onlinePlayers = 1195
            )
        )

    private val providerRuntimes: MutableMap<AviatorProvider, ProviderFlightRuntime> = buildInitialProviderRuntimes()

    private fun runtimeFor(provider: AviatorProvider): ProviderFlightRuntime =
        providerRuntimes.getOrPut(provider) { ProviderFlightRuntime() }

    private val _providerCrashHistories = MutableStateFlow(
        AviatorProvider.values().associateWith { defaultCrashHistoryFor(it) }
    )
    val providerCrashHistories: StateFlow<Map<AviatorProvider, List<AviatorHistoryItem>>> =
        _providerCrashHistories.asStateFlow()

    private val _providerLiveSnapshots = MutableStateFlow(
        AviatorProvider.values().associateWith { p ->
            val rt = runtimeFor(p)
            rt.state to rt.multiplier
        }
    )
    val providerLiveSnapshots: StateFlow<Map<AviatorProvider, Pair<AviatorState, Double>>> =
        _providerLiveSnapshots.asStateFlow()

    @Volatile
    private var hasLocalPlayerProviderSelection: Boolean = false

    private var myActiveBet1Id: String? = null
    private var myActiveBet2Id: String? = null
    private var lastSettledCrashRoundId: String = ""

    private val _crashHistory = MutableStateFlow(defaultCrashHistoryFor(AviatorProvider.SPRIBE))
    val crashHistory: StateFlow<List<AviatorHistoryItem>> = _crashHistory.asStateFlow()

    private val _simulatedLobbyBets = MutableStateFlow<List<LiveBet>>(emptyList())
    val simulatedLobbyBets: StateFlow<List<LiveBet>> = _simulatedLobbyBets.asStateFlow()

    private val _aviatorOnlinePlayers = MutableStateFlow(1480)
    val aviatorOnlinePlayers: StateFlow<Int> = _aviatorOnlinePlayers.asStateFlow()

    // Real Player Bets in Aviator (Admin Panel real-time tracking)
    private val _liveAviatorBets = MutableStateFlow<List<AviatorLiveBetRecord>>(emptyList())
    val liveAviatorBets: StateFlow<List<AviatorLiveBetRecord>> = _liveAviatorBets.asStateFlow()

    // Admin-Controlled Cricket Match & Session Bets
    private val _cricketMatchBets = MutableStateFlow<List<CricketMatchBetRecord>>(emptyList())
    val cricketMatchBets: StateFlow<List<CricketMatchBetRecord>> = _cricketMatchBets.asStateFlow()

    // 3 Crash : 1 High Pattern Step (1 = Crash 1, 2 = Crash 2, 3 = Crash 3, 4 = High Run)
    private var aviator3Crash1HighCounter: Int = 0
    private val _aviator3Crash1HighStep = MutableStateFlow(1)
    val aviator3Crash1HighStep: StateFlow<Int> = _aviator3Crash1HighStep.asStateFlow()
    private var lastStealthCrashMultiplier: Double = 0.0
    private var stealthBetLossStreak: Int = 0

    private var currentTargetCrashMultiplier: Double = 2.10
    private var forceCrashTriggered: Boolean = false
    private val _aviatorTargetCrashDisplay = MutableStateFlow(2.10)
    val aviatorTargetCrashDisplay: StateFlow<Double> = _aviatorTargetCrashDisplay.asStateFlow()
    private val _lastAviatorSyncEpochMs = MutableStateFlow(0L)
    val lastAviatorSyncEpochMs: StateFlow<Long> = _lastAviatorSyncEpochMs.asStateFlow()
    private val _activeFlightUserId = MutableStateFlow("")
    val activeFlightUserId: StateFlow<String> = _activeFlightUserId.asStateFlow()
    private val _activeFlightUserName = MutableStateFlow("")
    val activeFlightUserName: StateFlow<String> = _activeFlightUserName.asStateFlow()
    private val _activeFlightUserMrp = MutableStateFlow(0.0)
    val activeFlightUserMrp: StateFlow<Double> = _activeFlightUserMrp.asStateFlow()
    private val _activeFlightUserMobile = MutableStateFlow("")
    val activeFlightUserMobile: StateFlow<String> = _activeFlightUserMobile.asStateFlow()
    private val _activeFlightUserBetAmount = MutableStateFlow(0.0)
    val activeFlightUserBetAmount: StateFlow<Double> = _activeFlightUserBetAmount.asStateFlow()
    private val _activeFlightUserQueuedAmount = MutableStateFlow(0.0)
    val activeFlightUserQueuedAmount: StateFlow<Double> = _activeFlightUserQueuedAmount.asStateFlow()
    private val _activeFlightUserInBackground = MutableStateFlow(false)
    val activeFlightUserInBackground: StateFlow<Boolean> = _activeFlightUserInBackground.asStateFlow()
    private val _activeFlightUserBackgroundedAtMs = MutableStateFlow(0L)
    val activeFlightUserBackgroundedAtMs: StateFlow<Long> = _activeFlightUserBackgroundedAtMs.asStateFlow()
    private val _activeFlightUserLastActiveAtMs = MutableStateFlow(0L)
    val activeFlightUserLastActiveAtMs: StateFlow<Long> = _activeFlightUserLastActiveAtMs.asStateFlow()
    private val _activeFlightUserWaitingSinceMs = MutableStateFlow(0L)
    val activeFlightUserWaitingSinceMs: StateFlow<Long> = _activeFlightUserWaitingSinceMs.asStateFlow()
    private val _activeFlightUserLastBetAtMs = MutableStateFlow(0L)
    val activeFlightUserLastBetAtMs: StateFlow<Long> = _activeFlightUserLastBetAtMs.asStateFlow()
    private val _activeFlightUserScreenLabel = MutableStateFlow("")
    val activeFlightUserScreenLabel: StateFlow<String> = _activeFlightUserScreenLabel.asStateFlow()
    private var currentFlightRoundId: String = ""
    private var lastObservedRemoteRoundId: String = ""
    private var lastObservedRemoteFlightTs: Long = 0L

    private fun toPublicState(provider: AviatorProvider, rt: ProviderFlightRuntime): ProviderPublicState {
        val hash = rt.roundServerHash.ifBlank {
            ProvablyFairEngine.sha256(rt.roundServerSeed).also { rt.roundServerHash = it }
        }
        val cSeed = rt.roundClientSeed.ifBlank { _pfClientSeed.value }
        val nonce = rt.roundNonce.coerceAtLeast(1L)
        return ProviderPublicState(
            provider = provider,
            state = rt.state,
            multiplier = rt.multiplier,
            countdown = rt.countdown,
            targetCrash = rt.targetCrash,
            onlinePlayers = rt.onlinePlayers,
            simulatedBets = rt.simulatedBets,
            activeBet1 = rt.activeBet1,
            activeBet2 = rt.activeBet2,
            wonAmount1 = rt.wonAmount1,
            wonAmount2 = rt.wonAmount2,
            cashoutMult1 = rt.cashoutMult1,
            cashoutMult2 = rt.cashoutMult2,
            queuedBet1 = rt.queuedBet1,
            queuedBet2 = rt.queuedBet2,
            autoCashout1 = rt.autoCashout1,
            autoCashout2 = rt.autoCashout2,
            serverSeedHash = hash,
            clientSeed = cSeed,
            nonce = nonce,
            revealedServerSeed = if (rt.state == AviatorState.CRASHED) rt.lastRevealedServerSeed else null
        )
    }

    private val providerMultiplierFlows: Map<AviatorProvider, MutableStateFlow<Double>> =
        AviatorProvider.values().associateWith { p -> MutableStateFlow(runtimeFor(p).multiplier) }

    fun aviatorMultiplierFlowFor(provider: AviatorProvider): StateFlow<Double> =
        (providerMultiplierFlows[provider] ?: _aviatorMultiplier).asStateFlow()

    private val _providerPublicStates = MutableStateFlow(
        AviatorProvider.values().associateWith { p -> toPublicState(p, runtimeFor(p)) }
    )
    val providerPublicStates: StateFlow<Map<AviatorProvider, ProviderPublicState>> =
        _providerPublicStates.asStateFlow()

    private fun publishProviderPublicState(provider: AviatorProvider) {
        val snapshot = synchronized(aviatorLock) {
            toPublicState(provider, runtimeFor(provider))
        }
        if (providerMultiplierFlows[provider]?.value != snapshot.multiplier) {
            providerMultiplierFlows[provider]?.value = snapshot.multiplier
        }
        val prevMap = _providerPublicStates.value
        if (prevMap[provider] != snapshot) {
            _providerPublicStates.value = prevMap + (provider to snapshot)
        }
        val nextPair = snapshot.state to snapshot.multiplier
        val prevLive = _providerLiveSnapshots.value
        if (prevLive[provider] != nextPair) {
            _providerLiveSnapshots.value = prevLive + (provider to nextPair)
        }
    }

    private fun publishAllProviderPublicStates() {
        val nextMap = synchronized(aviatorLock) {
            AviatorProvider.values().associateWith { p ->
                val rt = runtimeFor(p)
                if (providerMultiplierFlows[p]?.value != rt.multiplier) {
                    providerMultiplierFlows[p]?.value = rt.multiplier
                }
                toPublicState(p, rt)
            }
        }
        if (nextMap != _providerPublicStates.value) {
            _providerPublicStates.value = nextMap
            val nextLive = nextMap.mapValues { (_, pub) -> pub.state to pub.multiplier }
            if (nextLive != _providerLiveSnapshots.value) {
                _providerLiveSnapshots.value = nextLive
            }
        }
    }

    private fun syncActiveProviderToPublicFlows(provider: AviatorProvider) {
        val rt = synchronized(aviatorLock) { runtimeFor(provider) }
        val hist = _providerCrashHistories.value[provider] ?: defaultCrashHistoryFor(provider)
        _aviatorState.value = rt.state
        _aviatorMultiplier.value = rt.multiplier
        _aviatorCountdown.value = rt.countdown
        _aviatorOnlinePlayers.value = rt.onlinePlayers
        _simulatedLobbyBets.value = rt.simulatedBets
        _crashHistory.value = hist
        _myActiveAviatorBet.value = rt.activeBet1
        _myActiveAviatorBet2.value = rt.activeBet2
        _myAviatorWonAmount.value = rt.wonAmount1
        _myAviatorWonAmount2.value = rt.wonAmount2
        _myAviatorCashoutMult1.value = rt.cashoutMult1
        _myAviatorCashoutMult2.value = rt.cashoutMult2
        _myQueuedAviatorBet1.value = rt.queuedBet1
        _myQueuedAviatorBet2.value = rt.queuedBet2
        _aviatorAutoCashout1.value = rt.autoCashout1
        _aviatorAutoCashout2.value = rt.autoCashout2
        _aviatorTargetCrashDisplay.value = rt.targetCrash
        if (rt.roundServerHash.isNotBlank()) {
            pfCurrentServerSeed = rt.roundServerSeed
            _pfServerSeedHash.value = rt.roundServerHash
        }
        if (rt.roundNonce > 0L) {
            _pfNonce.value = rt.roundNonce
        }
        if (!rt.lastRevealedServerSeed.isNullOrBlank()) {
            _pfLastRevealedServerSeed.value = rt.lastRevealedServerSeed
        }
        myActiveBet1Id = rt.activeBet1Id
        myActiveBet2Id = rt.activeBet2Id
        lastSettledCrashRoundId = rt.lastSettledRoundId
        currentTargetCrashMultiplier = rt.targetCrash
        forceCrashTriggered = rt.forceCrashTriggered
        currentFlightRoundId = rt.roundId
        lastObservedRemoteRoundId = rt.lastObservedRemoteRoundId
        lastObservedRemoteFlightTs = rt.lastObservedRemoteFlightTs
        lastObservedRemoteMult = rt.lastObservedRemoteMult
        publishProviderPublicState(provider)
    }

    private fun recordProviderCrashHistory(
        provider: AviatorProvider,
        crashedAt: Double,
        writeToCloud: Boolean,
        serverSeedHash: String = "",
        revealedServerSeed: String = "",
        clientSeed: String = "",
        nonce: Long = 0L
    ) {
        if (crashedAt < 1.00) return
        val item = AviatorHistoryItem(
            multiplier = crashedAt,
            isHot = crashedAt >= 2.0,
            serverSeedHash = serverSeedHash,
            revealedServerSeed = revealedServerSeed,
            clientSeed = clientSeed,
            nonce = nonce,
            providerId = provider.id
        )
        val updatedHist = synchronized(aviatorLock) {
            val currentMap = _providerCrashHistories.value
            val prevList = currentMap[provider] ?: defaultCrashHistoryFor(provider)
            val newList = (listOf(item) + prevList).take(15)
            _providerCrashHistories.value = currentMap + (provider to newList)
            newList
        }
        if (provider == _adminConfig.value.selectedAviatorProvider) {
            _crashHistory.value = updatedHist
        }
        if (writeToCloud) {
            val now = System.currentTimeMillis()
            firestore?.collection("aviator_history")?.document("CRASH_${provider.id}_$now")?.set(
                hashMapOf(
                    "multiplier" to crashedAt,
                    "isHot" to (crashedAt >= 2.0),
                    "providerId" to provider.id,
                    "providerName" to provider.brandName,
                    "serverSeedHash" to serverSeedHash,
                    "revealedServerSeed" to revealedServerSeed,
                    "clientSeed" to clientSeed,
                    "nonce" to nonce,
                    "timestamp" to now
                )
            )
        }
    }

    // Color Prediction Game State
    private val _parityPeriod = MutableStateFlow("20261024001")
    val parityPeriod: StateFlow<String> = _parityPeriod.asStateFlow()

    private val _parityTimerSeconds = MutableStateFlow(30)
    val parityTimerSeconds: StateFlow<Int> = _parityTimerSeconds.asStateFlow()

    private val _parityHistory = MutableStateFlow<List<ParityRoundResult>>(emptyList())
    val parityHistory: StateFlow<List<ParityRoundResult>> = _parityHistory.asStateFlow()

    private val _myActiveParityBets = MutableStateFlow<Map<String, Double>>(emptyMap())
    val myActiveParityBets: StateFlow<Map<String, Double>> = _myActiveParityBets.asStateFlow()

    private val _lastParitySettlement = MutableStateFlow<RoundSettlementSummary?>(null)
    val lastParitySettlement: StateFlow<RoundSettlementSummary?> = _lastParitySettlement.asStateFlow()

    // Big Small (Wingo) State (बड़ा / छोटा गेम)
    private val _bigSmallPeriod = MutableStateFlow("20261027001")
    val bigSmallPeriod: StateFlow<String> = _bigSmallPeriod.asStateFlow()

    private val _bigSmallTimerSeconds = MutableStateFlow(30)
    val bigSmallTimerSeconds: StateFlow<Int> = _bigSmallTimerSeconds.asStateFlow()

    private val _bigSmallHistory = MutableStateFlow<List<BigSmallRoundResult>>(emptyList())
    val bigSmallHistory: StateFlow<List<BigSmallRoundResult>> = _bigSmallHistory.asStateFlow()

    private val _myActiveBigSmallBets = MutableStateFlow<Map<String, Double>>(emptyMap())
    val myActiveBigSmallBets: StateFlow<Map<String, Double>> = _myActiveBigSmallBets.asStateFlow()

    private val _lastBigSmallSettlement = MutableStateFlow<RoundSettlementSummary?>(null)
    val lastBigSmallSettlement: StateFlow<RoundSettlementSummary?> = _lastBigSmallSettlement.asStateFlow()

    // 5D Lottery (Big/Small + Color Prediction + Exact Number • 1:30 / 90s Timer)
    private val _fiveDPeriod = MutableStateFlow("20261028001")
    val fiveDPeriod: StateFlow<String> = _fiveDPeriod.asStateFlow()

    private val _fiveDTimerSeconds = MutableStateFlow(90)
    val fiveDTimerSeconds: StateFlow<Int> = _fiveDTimerSeconds.asStateFlow()

    private val _fiveDHistory = MutableStateFlow<List<FiveDRoundResult>>(emptyList())
    val fiveDHistory: StateFlow<List<FiveDRoundResult>> = _fiveDHistory.asStateFlow()

    private val _myActiveFiveDBets = MutableStateFlow<Map<String, Double>>(emptyMap())
    val myActiveFiveDBets: StateFlow<Map<String, Double>> = _myActiveFiveDBets.asStateFlow()

    private val _lastFiveDSettlement = MutableStateFlow<RoundSettlementSummary?>(null)
    val lastFiveDSettlement: StateFlow<RoundSettlementSummary?> = _lastFiveDSettlement.asStateFlow()

    // Fantasy Cricket State
    private val _cricketPlayers = MutableStateFlow<List<CricketPlayer>>(emptyList())
    val cricketPlayers: StateFlow<List<CricketPlayer>> = _cricketPlayers.asStateFlow()

    private val _fantasyContests = MutableStateFlow<List<FantasyContest>>(emptyList())
    val fantasyContests: StateFlow<List<FantasyContest>> = _fantasyContests.asStateFlow()

    private val _myFantasyTeams = MutableStateFlow<List<FantasyTeam>>(emptyList())
    val myFantasyTeams: StateFlow<List<FantasyTeam>> = _myFantasyTeams.asStateFlow()

    init {
        loadInitialData()
        startAviatorEngine()
        startParityTimer()
        startBigSmallTimer()
        startFiveDTimer()
        startHourlyProfitEngine()
        initCloudSync()
        processHourlyProfitAutoCredits()
    }

    private fun startHourlyProfitEngine() {
        scope.launch {
            while (true) {
                delay(30_000L)
                try {
                    if (_currentUser.value != null && _cryptoPositions.value.isNotEmpty()) {
                        processHourlyProfitAutoCredits()
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun saveAdminConfigGameControlsLocal(cfg: AdminConfig) {
        try {
            val json = JSONObject().apply {
                put("maintenanceMode", cfg.maintenanceMode)
                put("maintenanceMessage", cfg.maintenanceMessage)
                put("autoKillPlayer", cfg.autoKillPlayer)
                put("nonAviatorMasterMode", cfg.nonAviatorMasterMode)
                put("aviatorStealthLossEnabled", cfg.aviatorStealthLossEnabled)
                put("aviatorCrashOnCashoutTap", cfg.aviatorCrashOnCashoutTap)
                put("aviatorStealthMaxMult", cfg.aviatorStealthMaxMult)
                put("aviatorStealthStrategy", cfg.aviatorStealthStrategy)
                put("crashMode", cfg.crashMode.name)
                put("fixedNextCrashValue", cfg.fixedNextCrashValue)
                put("selectedAviatorProvider", cfg.selectedAviatorProvider.id)
                put("isAviatorAutoCrashAboveEnabled", cfg.isAviatorAutoCrashAboveEnabled)
                put("aviatorAutoCrashAboveAmount", cfg.aviatorAutoCrashAboveAmount)
                put("aviatorAutoCrashTargetValue", cfg.aviatorAutoCrashTargetValue)
                put("isThreeCrashOneHighPatternEnabled", cfg.isThreeCrashOneHighPatternEnabled)
                put("aviatorCrashPatternCount", cfg.aviatorCrashPatternCount)
                put("providerCrashOverrides", JSONObject().apply {
                    cfg.providerCrashOverrides.forEach { (k, v) -> put(k, v) }
                })

                // All 46 Game Enable Switches
                put("isAviatorEnabled", cfg.isAviatorEnabled)
                put("isColorParityEnabled", cfg.isColorParityEnabled)
                put("isSpinEnabled", cfg.isSpinEnabled)
                put("isTeenPattiEnabled", cfg.isTeenPattiEnabled)
                put("isDragonTigerEnabled", cfg.isDragonTigerEnabled)
                put("isCarRacingEnabled", cfg.isCarRacingEnabled)
                put("isCricketBettingEnabled", cfg.isCricketBettingEnabled)
                put("isBigSmallEnabled", cfg.isBigSmallEnabled)
                put("isFantasyEnabled", cfg.isFantasyEnabled)
                put("isLudoEnabled", cfg.isLudoEnabled)
                put("isFruitsEnabled", cfg.isFruitsEnabled)
                put("isEagleEnabled", cfg.isEagleEnabled)
                put("isChickenRoadEnabled", cfg.isChickenRoadEnabled)
                put("isMinesEnabled", cfg.isMinesEnabled)
                put("isBalloonEnabled", cfg.isBalloonEnabled)
                put("isFortuneCatchEnabled", cfg.isFortuneCatchEnabled)
                put("isRollxSpinEnabled", cfg.isRollxSpinEnabled)
                put("isMultiHot5Enabled", cfg.isMultiHot5Enabled)
                put("isMineIslandEnabled", cfg.isMineIslandEnabled)
                put("isLiveCasinoEnabled", cfg.isLiveCasinoEnabled)
                put("isHotCricketEnabled", cfg.isHotCricketEnabled)
                put("isTrainXEnabled", cfg.isTrainXEnabled)
                put("isTornadoRouletteEnabled", cfg.isTornadoRouletteEnabled)
                put("isCarXEnabled", cfg.isCarXEnabled)
                put("isBichoEnabled", cfg.isBichoEnabled)
                put("isRollxSmartEnabled", cfg.isRollxSmartEnabled)
                put("isTripleChanceEnabled", cfg.isTripleChanceEnabled)
                put("isMiniRouletteEnabled", cfg.isMiniRouletteEnabled)
                put("isFishPrawnCrabEnabled", cfg.isFishPrawnCrabEnabled)
                put("isPokerRouletteEnabled", cfg.isPokerRouletteEnabled)
                put("isBlackjackEnabled", cfg.isBlackjackEnabled)
                put("isTexasPokerEnabled", cfg.isTexasPokerEnabled)
                put("isCrashDuelXEnabled", cfg.isCrashDuelXEnabled)
                put("isRoyalRummyEnabled", cfg.isRoyalRummyEnabled)
                put("isPoolChampsEnabled", cfg.isPoolChampsEnabled)
                put("isSnakesNumbersEnabled", cfg.isSnakesNumbersEnabled)
                put("isBingoSkillEnabled", cfg.isBingoSkillEnabled)
                put("isCarromEnabled", cfg.isCarromEnabled)
                put("isFruitDartEnabled", cfg.isFruitDartEnabled)
                put("isSpeedChessEnabled", cfg.isSpeedChessEnabled)
                put("isFruitChopEnabled", cfg.isFruitChopEnabled)
                put("isBlockPuzzleEnabled", cfg.isBlockPuzzleEnabled)
                put("isSurferSharkEnabled", cfg.isSurferSharkEnabled)
                put("isDragonGemsEnabled", cfg.isDragonGemsEnabled)
                put("isVortexEnabled", cfg.isVortexEnabled)
                put("isK3Enabled", cfg.isK3Enabled)
                put("is5DEnabled", cfg.is5DEnabled)
                put("isTrxWinEnabled", cfg.isTrxWinEnabled)
                put("isMotoRacingEnabled", cfg.isMotoRacingEnabled)
                put("isLimbo91Enabled", cfg.isLimbo91Enabled)
                put("isPlinko91Enabled", cfg.isPlinko91Enabled)
                put("isDice91Enabled", cfg.isDice91Enabled)
                put("isDamanHiLoEnabled", cfg.isDamanHiLoEnabled)
                put("isDamanGoalEnabled", cfg.isDamanGoalEnabled)
                put("isDamanTowerEnabled", cfg.isDamanTowerEnabled)
                put("isDamanFishingEnabled", cfg.isDamanFishingEnabled)
                put("isDamanKenoEnabled", cfg.isDamanKenoEnabled)
                put("isDaman7UpDownEnabled", cfg.isDaman7UpDownEnabled)
                put("isDamanJhandiMundaEnabled", cfg.isDamanJhandiMundaEnabled)
                put("isDamanCoinFlipEnabled", cfg.isDamanCoinFlipEnabled)
                put("isWinfixExchangeEnabled", cfg.isWinfixExchangeEnabled)
                put("isWinfixAaaEnabled", cfg.isWinfixAaaEnabled)
                put("isWinfix32CardsEnabled", cfg.isWinfix32CardsEnabled)
                put("isWinfixTp2020Enabled", cfg.isWinfixTp2020Enabled)
                put("isWinfixAndarBaharEnabled", cfg.isWinfixAndarBaharEnabled)
                put("isWinfixLucky7Enabled", cfg.isWinfixLucky7Enabled)
                put("isWinfixWorliMatkaEnabled", cfg.isWinfixWorliMatkaEnabled)
                put("isWinfixBaccaratEnabled", cfg.isWinfixBaccaratEnabled)

                // Core & Featured Game Outcomes
                put("aviatorPlayerWins", cfg.aviatorPlayerWins)
                put("aviatorOutcomeMode", cfg.aviatorOutcomeMode)
                put("colorParityPlayerWins", cfg.colorParityPlayerWins)
                put("colorParityOutcomeMode", cfg.colorParityOutcomeMode)
                put("spinPlayerWins", cfg.spinPlayerWins)
                put("spinOutcomeMode", cfg.spinOutcomeMode)
                put("teenPattiPlayerWins", cfg.teenPattiPlayerWins)
                put("teenPattiMode", cfg.teenPattiMode.name)
                put("dragonTigerPlayerWins", cfg.dragonTigerPlayerWins)
                put("dragonTigerOutcomeMode", cfg.dragonTigerOutcomeMode)
                put("dragonTigerOverride", cfg.dragonTigerOverride?.name ?: "")
                put("carRacingPlayerWins", cfg.carRacingPlayerWins)
                put("carRacingOutcomeMode", cfg.carRacingOutcomeMode)
                put("carRacingOverride", cfg.carRacingOverride?.name ?: "")
                put("carRacingForcedCrash", cfg.carRacingForcedCrash ?: -1.0)
                put("disabledFiftyGameIds", JSONArray(cfg.disabledFiftyGameIds))
                put("fiftyGamesOutcomeMode", cfg.fiftyGamesOutcomeMode)
                put("cricketPlayerWins", cfg.cricketPlayerWins)
                put("cricketOutcomeMode", cfg.cricketOutcomeMode)
                put("cricketBallOverride", cfg.cricketBallOverride?.name ?: "")
                put("bigSmallPlayerWins", cfg.bigSmallPlayerWins)
                put("bigSmallOutcomeMode", cfg.bigSmallOutcomeMode)
                put("ludoPlayerWins", cfg.ludoPlayerWins)
                put("ludoRigMode", cfg.ludoRigMode.name)
                put("ludoDiceOverride", cfg.ludoDiceOverride ?: 0)
                put("fruitsPlayerWins", cfg.fruitsPlayerWins)
                put("fruitsOutcomeMode", cfg.fruitsOutcomeMode)
                put("eaglePlayerWins", cfg.eaglePlayerWins)
                put("eagleCrashTarget", cfg.eagleCrashTarget)
                put("eagleRigMode", cfg.eagleRigMode)
                put("chickenRoadPlayerWins", cfg.chickenRoadPlayerWins)
                put("chickenRoadOutcomeMode", cfg.chickenRoadOutcomeMode)
                put("chickenSafeLanes", cfg.chickenSafeLanes)
                put("minesPlayerWins", cfg.minesPlayerWins)
                put("minesRigMode", cfg.minesRigMode)
                put("balloonPlayerWins", cfg.balloonPlayerWins)
                put("balloonOutcomeMode", cfg.balloonOutcomeMode)
                put("balloonPopTarget", cfg.balloonPopTarget)
                put("fortuneCatchPlayerWins", cfg.fortuneCatchPlayerWins)
                put("fortuneCatchOutcomeMode", cfg.fortuneCatchOutcomeMode)
                put("fortuneCatchMultiplier", cfg.fortuneCatchMultiplier)
                put("rollxSpinPlayerWins", cfg.rollxSpinPlayerWins)
                put("rollxSpinOutcomeMode", cfg.rollxSpinOutcomeMode)
                put("rollxSpinWinningSector", cfg.rollxSpinWinningSector)
                put("multiHot5PlayerWins", cfg.multiHot5PlayerWins)
                put("multiHot5Mode", cfg.multiHot5Mode)
                put("mineIslandPlayerWins", cfg.mineIslandPlayerWins)
                put("mineIslandOutcomeMode", cfg.mineIslandOutcomeMode)
                put("mineIslandSafeIslands", cfg.mineIslandSafeIslands)
                put("liveCasinoPlayerWins", cfg.liveCasinoPlayerWins)
                put("liveCasinoOutcomeMode", cfg.liveCasinoOutcomeMode)
                put("disabledCasinoTables", JSONArray(cfg.disabledCasinoTables))
                put("casinoTableOutcomes", JSONObject().apply {
                    cfg.casinoTableOutcomes.forEach { (k, v) -> put(k, v) }
                })

                // Extended 26 Game Outcomes
                put("hotCricketPlayerWins", cfg.hotCricketPlayerWins)
                put("hotCricketOutcomeMode", cfg.hotCricketOutcomeMode)
                put("hotCricketFixedCrash", cfg.hotCricketFixedCrash)
                put("trainXPlayerWins", cfg.trainXPlayerWins)
                put("trainXOutcomeMode", cfg.trainXOutcomeMode)
                put("tornadoRoulettePlayerWins", cfg.tornadoRoulettePlayerWins)
                put("tornadoRouletteOutcomeMode", cfg.tornadoRouletteOutcomeMode)
                put("tornadoRouletteForcedNumber", cfg.tornadoRouletteForcedNumber)
                put("carXPlayerWins", cfg.carXPlayerWins)
                put("carXOutcomeMode", cfg.carXOutcomeMode)
                put("bichoPlayerWins", cfg.bichoPlayerWins)
                put("bichoOutcomeMode", cfg.bichoOutcomeMode)
                put("bichoForcedAnimal", cfg.bichoForcedAnimal)
                put("rollxSmartPlayerWins", cfg.rollxSmartPlayerWins)
                put("rollxSmartOutcomeMode", cfg.rollxSmartOutcomeMode)
                put("tripleChancePlayerWins", cfg.tripleChancePlayerWins)
                put("tripleChanceOutcomeMode", cfg.tripleChanceOutcomeMode)
                put("tripleChanceForcedCode", cfg.tripleChanceForcedCode)
                put("miniRoulettePlayerWins", cfg.miniRoulettePlayerWins)
                put("miniRouletteOutcomeMode", cfg.miniRouletteOutcomeMode)
                put("miniRouletteForcedNumber", cfg.miniRouletteForcedNumber)
                put("fishPrawnCrabPlayerWins", cfg.fishPrawnCrabPlayerWins)
                put("fishPrawnCrabOutcomeMode", cfg.fishPrawnCrabOutcomeMode)
                put("pokerRoulettePlayerWins", cfg.pokerRoulettePlayerWins)
                put("pokerRouletteOutcomeMode", cfg.pokerRouletteOutcomeMode)
                put("blackjackPlayerWins", cfg.blackjackPlayerWins)
                put("blackjackOutcomeMode", cfg.blackjackOutcomeMode)
                put("texasPokerPlayerWins", cfg.texasPokerPlayerWins)
                put("texasPokerOutcomeMode", cfg.texasPokerOutcomeMode)
                put("crashDuelXPlayerWins", cfg.crashDuelXPlayerWins)
                put("crashDuelXOutcomeMode", cfg.crashDuelXOutcomeMode)
                put("royalRummyPlayerWins", cfg.royalRummyPlayerWins)
                put("royalRummyOutcomeMode", cfg.royalRummyOutcomeMode)
                put("poolChampsPlayerWins", cfg.poolChampsPlayerWins)
                put("poolChampsOutcomeMode", cfg.poolChampsOutcomeMode)
                put("snakesNumbersPlayerWins", cfg.snakesNumbersPlayerWins)
                put("snakesNumbersOutcomeMode", cfg.snakesNumbersOutcomeMode)
                put("bingoSkillPlayerWins", cfg.bingoSkillPlayerWins)
                put("bingoSkillOutcomeMode", cfg.bingoSkillOutcomeMode)
                put("carromPlayerWins", cfg.carromPlayerWins)
                put("carromOutcomeMode", cfg.carromOutcomeMode)
                put("fruitDartPlayerWins", cfg.fruitDartPlayerWins)
                put("fruitDartOutcomeMode", cfg.fruitDartOutcomeMode)
                put("speedChessPlayerWins", cfg.speedChessPlayerWins)
                put("speedChessOutcomeMode", cfg.speedChessOutcomeMode)
                put("fruitChopPlayerWins", cfg.fruitChopPlayerWins)
                put("fruitChopOutcomeMode", cfg.fruitChopOutcomeMode)
                put("blockPuzzlePlayerWins", cfg.blockPuzzlePlayerWins)
                put("blockPuzzleOutcomeMode", cfg.blockPuzzleOutcomeMode)
                put("surferSharkPlayerWins", cfg.surferSharkPlayerWins)
                put("surferSharkOutcomeMode", cfg.surferSharkOutcomeMode)
                put("dragonGemsPlayerWins", cfg.dragonGemsPlayerWins)
                put("dragonGemsOutcomeMode", cfg.dragonGemsOutcomeMode)
                put("vortexPlayerWins", cfg.vortexPlayerWins)
                put("vortexOutcomeMode", cfg.vortexOutcomeMode)
                put("k3PlayerWins", cfg.k3PlayerWins)
                put("k3OutcomeMode", cfg.k3OutcomeMode)
                put("fiveDPlayerWins", cfg.fiveDPlayerWins)
                put("fiveDOutcomeMode", cfg.fiveDOutcomeMode)
                put("trxWinPlayerWins", cfg.trxWinPlayerWins)
                put("trxWinOutcomeMode", cfg.trxWinOutcomeMode)
                put("motoRacingPlayerWins", cfg.motoRacingPlayerWins)
                put("motoRacingOutcomeMode", cfg.motoRacingOutcomeMode)
                put("limbo91PlayerWins", cfg.limbo91PlayerWins)
                put("limbo91OutcomeMode", cfg.limbo91OutcomeMode)
                put("plinko91PlayerWins", cfg.plinko91PlayerWins)
                put("plinko91OutcomeMode", cfg.plinko91OutcomeMode)
                put("dice91PlayerWins", cfg.dice91PlayerWins)
                put("dice91OutcomeMode", cfg.dice91OutcomeMode)
                put("damanHiLoPlayerWins", cfg.damanHiLoPlayerWins)
                put("damanHiLoOutcomeMode", cfg.damanHiLoOutcomeMode)
                put("damanGoalPlayerWins", cfg.damanGoalPlayerWins)
                put("damanGoalOutcomeMode", cfg.damanGoalOutcomeMode)
                put("damanTowerPlayerWins", cfg.damanTowerPlayerWins)
                put("damanTowerOutcomeMode", cfg.damanTowerOutcomeMode)
                put("damanFishingPlayerWins", cfg.damanFishingPlayerWins)
                put("damanFishingOutcomeMode", cfg.damanFishingOutcomeMode)
                put("damanKenoPlayerWins", cfg.damanKenoPlayerWins)
                put("damanKenoOutcomeMode", cfg.damanKenoOutcomeMode)
                put("daman7UpDownPlayerWins", cfg.daman7UpDownPlayerWins)
                put("daman7UpDownOutcomeMode", cfg.daman7UpDownOutcomeMode)
                put("damanJhandiMundaPlayerWins", cfg.damanJhandiMundaPlayerWins)
                put("damanJhandiMundaOutcomeMode", cfg.damanJhandiMundaOutcomeMode)
                put("damanCoinFlipPlayerWins", cfg.damanCoinFlipPlayerWins)
                put("damanCoinFlipOutcomeMode", cfg.damanCoinFlipOutcomeMode)
                put("winfixExchangePlayerWins", cfg.winfixExchangePlayerWins)
                put("winfixExchangeOutcomeMode", cfg.winfixExchangeOutcomeMode)
                put("winfixAaaPlayerWins", cfg.winfixAaaPlayerWins)
                put("winfixAaaOutcomeMode", cfg.winfixAaaOutcomeMode)
                put("winfix32CardsPlayerWins", cfg.winfix32CardsPlayerWins)
                put("winfix32CardsOutcomeMode", cfg.winfix32CardsOutcomeMode)
                put("winfixTp2020PlayerWins", cfg.winfixTp2020PlayerWins)
                put("winfixTp2020OutcomeMode", cfg.winfixTp2020OutcomeMode)
                put("winfixAndarBaharPlayerWins", cfg.winfixAndarBaharPlayerWins)
                put("winfixAndarBaharOutcomeMode", cfg.winfixAndarBaharOutcomeMode)
                put("winfixLucky7PlayerWins", cfg.winfixLucky7PlayerWins)
                put("winfixLucky7OutcomeMode", cfg.winfixLucky7OutcomeMode)
                put("winfixWorliMatkaPlayerWins", cfg.winfixWorliMatkaPlayerWins)
                put("winfixWorliMatkaOutcomeMode", cfg.winfixWorliMatkaOutcomeMode)
                put("winfixBaccaratPlayerWins", cfg.winfixBaccaratPlayerWins)
                put("winfixBaccaratOutcomeMode", cfg.winfixBaccaratOutcomeMode)
            }
            prefs.edit().putString("admin_game_controls_json", json.toString()).apply()
        } catch (e: Exception) {
            Log.e("GameRepo", "saveAdminConfigGameControlsLocal failed: ${e.message}")
        }
    }

    private fun restoreAdminConfigGameControlsLocal() {
        val raw = prefs.getString("admin_game_controls_json", null) ?: return
        if (raw.isBlank()) return
        try {
            val j = JSONObject(raw)
            val cur = _adminConfig.value
            val crashMode = try {
                CrashControlMode.valueOf(j.optString("crashMode", cur.crashMode.name))
            } catch (_: Exception) { cur.crashMode }
            val providerId = j.optString("selectedAviatorProvider", cur.selectedAviatorProvider.id)
            val provider = AviatorProvider.values().find { it.id == providerId } ?: cur.selectedAviatorProvider
            val provOverrides = mutableMapOf<String, Double>()
            j.optJSONObject("providerCrashOverrides")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optDouble(k, -1.0)
                    if (v >= 1.01) provOverrides[k] = v
                }
            }
            val disabledTables = mutableListOf<String>()
            j.optJSONArray("disabledCasinoTables")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let { disabledTables.add(it) }
                }
            }
            val tableOutcomes = mutableMapOf<String, String>()
            j.optJSONObject("casinoTableOutcomes")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k, "")
                    if (v.isNotBlank()) tableOutcomes[k] = v
                }
            }
            val dtOverride = j.optString("dragonTigerOverride", "").takeIf { it.isNotBlank() }?.let {
                try { DragonTigerChoice.valueOf(it) } catch (_: Exception) { null }
            }
            val carOverride = j.optString("carRacingOverride", "").takeIf { it.isNotBlank() }?.let {
                try { CarBrand.valueOf(it) } catch (_: Exception) { null }
            }
            val cricOverride = j.optString("cricketBallOverride", "").takeIf { it.isNotBlank() }?.let {
                try { CricketBallOutcome.valueOf(it) } catch (_: Exception) { null }
            }
            val teenPattiMode = try {
                TeenPattiRigMode.valueOf(j.optString("teenPattiMode", cur.teenPattiMode.name))
            } catch (_: Exception) { cur.teenPattiMode }
            val ludoMode = try {
                LudoRigMode.valueOf(j.optString("ludoRigMode", cur.ludoRigMode.name))
            } catch (_: Exception) { cur.ludoRigMode }

            _adminConfig.value = cur.copy(
                maintenanceMode = j.optBoolean("maintenanceMode", cur.maintenanceMode),
                maintenanceMessage = j.optString("maintenanceMessage", cur.maintenanceMessage),
                autoKillPlayer = j.optBoolean("autoKillPlayer", cur.autoKillPlayer),
                nonAviatorMasterMode = j.optString("nonAviatorMasterMode", cur.nonAviatorMasterMode).ifBlank { "NO" },
                aviatorStealthLossEnabled = j.optBoolean("aviatorStealthLossEnabled", cur.aviatorStealthLossEnabled),
                aviatorCrashOnCashoutTap = j.optBoolean("aviatorCrashOnCashoutTap", cur.aviatorCrashOnCashoutTap),
                aviatorStealthMaxMult = j.optDouble("aviatorStealthMaxMult", cur.aviatorStealthMaxMult).coerceIn(1.15, 2.50),
                aviatorStealthStrategy = j.optString("aviatorStealthStrategy", cur.aviatorStealthStrategy).ifBlank { "SMART_BAIT" },
                crashMode = crashMode,
                fixedNextCrashValue = j.optDouble("fixedNextCrashValue", cur.fixedNextCrashValue),
                selectedAviatorProvider = provider,
                isAviatorAutoCrashAboveEnabled = j.optBoolean("isAviatorAutoCrashAboveEnabled", cur.isAviatorAutoCrashAboveEnabled),
                aviatorAutoCrashAboveAmount = j.optDouble("aviatorAutoCrashAboveAmount", cur.aviatorAutoCrashAboveAmount),
                aviatorAutoCrashTargetValue = j.optDouble("aviatorAutoCrashTargetValue", cur.aviatorAutoCrashTargetValue),
                isThreeCrashOneHighPatternEnabled = j.optBoolean("isThreeCrashOneHighPatternEnabled", cur.isThreeCrashOneHighPatternEnabled),
                aviatorCrashPatternCount = j.optInt("aviatorCrashPatternCount", cur.aviatorCrashPatternCount).coerceIn(1, 10),
                providerCrashOverrides = if (j.has("providerCrashOverrides")) provOverrides else cur.providerCrashOverrides,

                isAviatorEnabled = j.optBoolean("isAviatorEnabled", cur.isAviatorEnabled),
                isColorParityEnabled = j.optBoolean("isColorParityEnabled", cur.isColorParityEnabled),
                isSpinEnabled = j.optBoolean("isSpinEnabled", cur.isSpinEnabled),
                isTeenPattiEnabled = j.optBoolean("isTeenPattiEnabled", cur.isTeenPattiEnabled),
                isDragonTigerEnabled = j.optBoolean("isDragonTigerEnabled", cur.isDragonTigerEnabled),
                isCarRacingEnabled = j.optBoolean("isCarRacingEnabled", cur.isCarRacingEnabled),
                isCricketBettingEnabled = j.optBoolean("isCricketBettingEnabled", cur.isCricketBettingEnabled),
                isBigSmallEnabled = j.optBoolean("isBigSmallEnabled", cur.isBigSmallEnabled),
                isFantasyEnabled = j.optBoolean("isFantasyEnabled", cur.isFantasyEnabled),
                isLudoEnabled = j.optBoolean("isLudoEnabled", cur.isLudoEnabled),
                isFruitsEnabled = j.optBoolean("isFruitsEnabled", cur.isFruitsEnabled),
                isEagleEnabled = j.optBoolean("isEagleEnabled", cur.isEagleEnabled),
                isChickenRoadEnabled = j.optBoolean("isChickenRoadEnabled", cur.isChickenRoadEnabled),
                isMinesEnabled = j.optBoolean("isMinesEnabled", cur.isMinesEnabled),
                isBalloonEnabled = j.optBoolean("isBalloonEnabled", cur.isBalloonEnabled),
                isFortuneCatchEnabled = j.optBoolean("isFortuneCatchEnabled", cur.isFortuneCatchEnabled),
                isRollxSpinEnabled = j.optBoolean("isRollxSpinEnabled", cur.isRollxSpinEnabled),
                isMultiHot5Enabled = j.optBoolean("isMultiHot5Enabled", cur.isMultiHot5Enabled),
                isMineIslandEnabled = j.optBoolean("isMineIslandEnabled", cur.isMineIslandEnabled),
                isLiveCasinoEnabled = j.optBoolean("isLiveCasinoEnabled", cur.isLiveCasinoEnabled),
                isHotCricketEnabled = j.optBoolean("isHotCricketEnabled", cur.isHotCricketEnabled),
                isTrainXEnabled = j.optBoolean("isTrainXEnabled", cur.isTrainXEnabled),
                isTornadoRouletteEnabled = j.optBoolean("isTornadoRouletteEnabled", cur.isTornadoRouletteEnabled),
                isCarXEnabled = j.optBoolean("isCarXEnabled", cur.isCarXEnabled),
                isBichoEnabled = j.optBoolean("isBichoEnabled", cur.isBichoEnabled),
                isRollxSmartEnabled = j.optBoolean("isRollxSmartEnabled", cur.isRollxSmartEnabled),
                isTripleChanceEnabled = j.optBoolean("isTripleChanceEnabled", cur.isTripleChanceEnabled),
                isMiniRouletteEnabled = j.optBoolean("isMiniRouletteEnabled", cur.isMiniRouletteEnabled),
                isFishPrawnCrabEnabled = j.optBoolean("isFishPrawnCrabEnabled", cur.isFishPrawnCrabEnabled),
                isPokerRouletteEnabled = j.optBoolean("isPokerRouletteEnabled", cur.isPokerRouletteEnabled),
                isBlackjackEnabled = j.optBoolean("isBlackjackEnabled", cur.isBlackjackEnabled),
                isTexasPokerEnabled = j.optBoolean("isTexasPokerEnabled", cur.isTexasPokerEnabled),
                isCrashDuelXEnabled = j.optBoolean("isCrashDuelXEnabled", cur.isCrashDuelXEnabled),
                isRoyalRummyEnabled = j.optBoolean("isRoyalRummyEnabled", cur.isRoyalRummyEnabled),
                isPoolChampsEnabled = j.optBoolean("isPoolChampsEnabled", cur.isPoolChampsEnabled),
                isSnakesNumbersEnabled = j.optBoolean("isSnakesNumbersEnabled", cur.isSnakesNumbersEnabled),
                isBingoSkillEnabled = j.optBoolean("isBingoSkillEnabled", cur.isBingoSkillEnabled),
                isCarromEnabled = j.optBoolean("isCarromEnabled", cur.isCarromEnabled),
                isFruitDartEnabled = j.optBoolean("isFruitDartEnabled", cur.isFruitDartEnabled),
                isSpeedChessEnabled = j.optBoolean("isSpeedChessEnabled", cur.isSpeedChessEnabled),
                isFruitChopEnabled = j.optBoolean("isFruitChopEnabled", cur.isFruitChopEnabled),
                isBlockPuzzleEnabled = j.optBoolean("isBlockPuzzleEnabled", cur.isBlockPuzzleEnabled),
                isSurferSharkEnabled = j.optBoolean("isSurferSharkEnabled", cur.isSurferSharkEnabled),
                lotteryClub91Suite = cur.lotteryClub91Suite.copy(
                    isDragonGemsEnabled = j.optBoolean("isDragonGemsEnabled", cur.isDragonGemsEnabled),
                    isVortexEnabled = j.optBoolean("isVortexEnabled", cur.isVortexEnabled),
                    isK3Enabled = j.optBoolean("isK3Enabled", cur.isK3Enabled),
                    is5DEnabled = j.optBoolean("is5DEnabled", cur.is5DEnabled),
                    isTrxWinEnabled = j.optBoolean("isTrxWinEnabled", cur.isTrxWinEnabled),
                    isMotoRacingEnabled = j.optBoolean("isMotoRacingEnabled", cur.isMotoRacingEnabled),
                    isLimbo91Enabled = j.optBoolean("isLimbo91Enabled", cur.isLimbo91Enabled),
                    isPlinko91Enabled = j.optBoolean("isPlinko91Enabled", cur.isPlinko91Enabled),
                    isDice91Enabled = j.optBoolean("isDice91Enabled", cur.isDice91Enabled),
                    dragonGemsPlayerWins = j.optBoolean("dragonGemsPlayerWins", cur.dragonGemsPlayerWins),
                    dragonGemsOutcomeMode = j.optString("dragonGemsOutcomeMode", cur.dragonGemsOutcomeMode),
                    vortexPlayerWins = j.optBoolean("vortexPlayerWins", cur.vortexPlayerWins),
                    vortexOutcomeMode = j.optString("vortexOutcomeMode", cur.vortexOutcomeMode),
                    k3PlayerWins = j.optBoolean("k3PlayerWins", cur.k3PlayerWins),
                    k3OutcomeMode = j.optString("k3OutcomeMode", cur.k3OutcomeMode),
                    fiveDPlayerWins = j.optBoolean("fiveDPlayerWins", cur.fiveDPlayerWins),
                    fiveDOutcomeMode = j.optString("fiveDOutcomeMode", cur.fiveDOutcomeMode),
                    trxWinPlayerWins = j.optBoolean("trxWinPlayerWins", cur.trxWinPlayerWins),
                    trxWinOutcomeMode = j.optString("trxWinOutcomeMode", cur.trxWinOutcomeMode),
                    motoRacingPlayerWins = j.optBoolean("motoRacingPlayerWins", cur.motoRacingPlayerWins),
                    motoRacingOutcomeMode = j.optString("motoRacingOutcomeMode", cur.motoRacingOutcomeMode),
                    limbo91PlayerWins = j.optBoolean("limbo91PlayerWins", cur.limbo91PlayerWins),
                    limbo91OutcomeMode = j.optString("limbo91OutcomeMode", cur.limbo91OutcomeMode),
                    plinko91PlayerWins = j.optBoolean("plinko91PlayerWins", cur.plinko91PlayerWins),
                    plinko91OutcomeMode = j.optString("plinko91OutcomeMode", cur.plinko91OutcomeMode),
                    dice91PlayerWins = j.optBoolean("dice91PlayerWins", cur.dice91PlayerWins),
                    dice91OutcomeMode = j.optString("dice91OutcomeMode", cur.dice91OutcomeMode)
                ),
                damanSuite = cur.damanSuite.copy(
                    isDamanHiLoEnabled = j.optBoolean("isDamanHiLoEnabled", cur.isDamanHiLoEnabled),
                    isDamanGoalEnabled = j.optBoolean("isDamanGoalEnabled", cur.isDamanGoalEnabled),
                    isDamanTowerEnabled = j.optBoolean("isDamanTowerEnabled", cur.isDamanTowerEnabled),
                    isDamanFishingEnabled = j.optBoolean("isDamanFishingEnabled", cur.isDamanFishingEnabled),
                    isDamanKenoEnabled = j.optBoolean("isDamanKenoEnabled", cur.isDamanKenoEnabled),
                    isDaman7UpDownEnabled = j.optBoolean("isDaman7UpDownEnabled", cur.isDaman7UpDownEnabled),
                    isDamanJhandiMundaEnabled = j.optBoolean("isDamanJhandiMundaEnabled", cur.isDamanJhandiMundaEnabled),
                    isDamanCoinFlipEnabled = j.optBoolean("isDamanCoinFlipEnabled", cur.isDamanCoinFlipEnabled),
                    damanHiLoPlayerWins = j.optBoolean("damanHiLoPlayerWins", cur.damanHiLoPlayerWins),
                    damanHiLoOutcomeMode = j.optString("damanHiLoOutcomeMode", cur.damanHiLoOutcomeMode),
                    damanGoalPlayerWins = j.optBoolean("damanGoalPlayerWins", cur.damanGoalPlayerWins),
                    damanGoalOutcomeMode = j.optString("damanGoalOutcomeMode", cur.damanGoalOutcomeMode),
                    damanTowerPlayerWins = j.optBoolean("damanTowerPlayerWins", cur.damanTowerPlayerWins),
                    damanTowerOutcomeMode = j.optString("damanTowerOutcomeMode", cur.damanTowerOutcomeMode),
                    damanFishingPlayerWins = j.optBoolean("damanFishingPlayerWins", cur.damanFishingPlayerWins),
                    damanFishingOutcomeMode = j.optString("damanFishingOutcomeMode", cur.damanFishingOutcomeMode),
                    damanKenoPlayerWins = j.optBoolean("damanKenoPlayerWins", cur.damanKenoPlayerWins),
                    damanKenoOutcomeMode = j.optString("damanKenoOutcomeMode", cur.damanKenoOutcomeMode),
                    daman7UpDownPlayerWins = j.optBoolean("daman7UpDownPlayerWins", cur.daman7UpDownPlayerWins),
                    daman7UpDownOutcomeMode = j.optString("daman7UpDownOutcomeMode", cur.daman7UpDownOutcomeMode),
                    damanJhandiMundaPlayerWins = j.optBoolean("damanJhandiMundaPlayerWins", cur.damanJhandiMundaPlayerWins),
                    damanJhandiMundaOutcomeMode = j.optString("damanJhandiMundaOutcomeMode", cur.damanJhandiMundaOutcomeMode),
                    damanCoinFlipPlayerWins = j.optBoolean("damanCoinFlipPlayerWins", cur.damanCoinFlipPlayerWins),
                    damanCoinFlipOutcomeMode = j.optString("damanCoinFlipOutcomeMode", cur.damanCoinFlipOutcomeMode)
                ),
                winfixSuite = cur.winfixSuite.copy(
                    isWinfixExchangeEnabled = j.optBoolean("isWinfixExchangeEnabled", cur.isWinfixExchangeEnabled),
                    isWinfixAaaEnabled = j.optBoolean("isWinfixAaaEnabled", cur.isWinfixAaaEnabled),
                    isWinfix32CardsEnabled = j.optBoolean("isWinfix32CardsEnabled", cur.isWinfix32CardsEnabled),
                    isWinfixTp2020Enabled = j.optBoolean("isWinfixTp2020Enabled", cur.isWinfixTp2020Enabled),
                    isWinfixAndarBaharEnabled = j.optBoolean("isWinfixAndarBaharEnabled", cur.isWinfixAndarBaharEnabled),
                    isWinfixLucky7Enabled = j.optBoolean("isWinfixLucky7Enabled", cur.isWinfixLucky7Enabled),
                    isWinfixWorliMatkaEnabled = j.optBoolean("isWinfixWorliMatkaEnabled", cur.isWinfixWorliMatkaEnabled),
                    isWinfixBaccaratEnabled = j.optBoolean("isWinfixBaccaratEnabled", cur.isWinfixBaccaratEnabled),
                    winfixExchangePlayerWins = j.optBoolean("winfixExchangePlayerWins", cur.winfixExchangePlayerWins),
                    winfixExchangeOutcomeMode = j.optString("winfixExchangeOutcomeMode", cur.winfixExchangeOutcomeMode),
                    winfixAaaPlayerWins = j.optBoolean("winfixAaaPlayerWins", cur.winfixAaaPlayerWins),
                    winfixAaaOutcomeMode = j.optString("winfixAaaOutcomeMode", cur.winfixAaaOutcomeMode),
                    winfix32CardsPlayerWins = j.optBoolean("winfix32CardsPlayerWins", cur.winfix32CardsPlayerWins),
                    winfix32CardsOutcomeMode = j.optString("winfix32CardsOutcomeMode", cur.winfix32CardsOutcomeMode),
                    winfixTp2020PlayerWins = j.optBoolean("winfixTp2020PlayerWins", cur.winfixTp2020PlayerWins),
                    winfixTp2020OutcomeMode = j.optString("winfixTp2020OutcomeMode", cur.winfixTp2020OutcomeMode),
                    winfixAndarBaharPlayerWins = j.optBoolean("winfixAndarBaharPlayerWins", cur.winfixAndarBaharPlayerWins),
                    winfixAndarBaharOutcomeMode = j.optString("winfixAndarBaharOutcomeMode", cur.winfixAndarBaharOutcomeMode),
                    winfixLucky7PlayerWins = j.optBoolean("winfixLucky7PlayerWins", cur.winfixLucky7PlayerWins),
                    winfixLucky7OutcomeMode = j.optString("winfixLucky7OutcomeMode", cur.winfixLucky7OutcomeMode),
                    winfixWorliMatkaPlayerWins = j.optBoolean("winfixWorliMatkaPlayerWins", cur.winfixWorliMatkaPlayerWins),
                    winfixWorliMatkaOutcomeMode = j.optString("winfixWorliMatkaOutcomeMode", cur.winfixWorliMatkaOutcomeMode),
                    winfixBaccaratPlayerWins = j.optBoolean("winfixBaccaratPlayerWins", cur.winfixBaccaratPlayerWins),
                    winfixBaccaratOutcomeMode = j.optString("winfixBaccaratOutcomeMode", cur.winfixBaccaratOutcomeMode)
                ),

                aviatorPlayerWins = j.optBoolean("aviatorPlayerWins", cur.aviatorPlayerWins),
                aviatorOutcomeMode = j.optString("aviatorOutcomeMode", cur.aviatorOutcomeMode),
                colorParityPlayerWins = j.optBoolean("colorParityPlayerWins", cur.colorParityPlayerWins),
                colorParityOutcomeMode = j.optString("colorParityOutcomeMode", cur.colorParityOutcomeMode),
                spinPlayerWins = j.optBoolean("spinPlayerWins", cur.spinPlayerWins),
                spinOutcomeMode = j.optString("spinOutcomeMode", cur.spinOutcomeMode),
                teenPattiPlayerWins = j.optBoolean("teenPattiPlayerWins", cur.teenPattiPlayerWins),
                teenPattiMode = teenPattiMode,
                dragonTigerPlayerWins = j.optBoolean("dragonTigerPlayerWins", cur.dragonTigerPlayerWins),
                dragonTigerOutcomeMode = j.optString("dragonTigerOutcomeMode", cur.dragonTigerOutcomeMode),
                dragonTigerOverride = dtOverride,
                carRacingPlayerWins = j.optBoolean("carRacingPlayerWins", cur.carRacingPlayerWins),
                carRacingOutcomeMode = j.optString("carRacingOutcomeMode", cur.carRacingOutcomeMode),
                carRacingOverride = carOverride,
                cricketPlayerWins = j.optBoolean("cricketPlayerWins", cur.cricketPlayerWins),
                cricketOutcomeMode = j.optString("cricketOutcomeMode", cur.cricketOutcomeMode),
                cricketBallOverride = cricOverride,
                bigSmallPlayerWins = j.optBoolean("bigSmallPlayerWins", cur.bigSmallPlayerWins),
                bigSmallOutcomeMode = j.optString("bigSmallOutcomeMode", cur.bigSmallOutcomeMode),
                ludoPlayerWins = j.optBoolean("ludoPlayerWins", cur.ludoPlayerWins),
                ludoRigMode = ludoMode,
                ludoDiceOverride = j.optInt("ludoDiceOverride", 0).takeIf { it in 1..6 },
                fruitsPlayerWins = j.optBoolean("fruitsPlayerWins", cur.fruitsPlayerWins),
                fruitsOutcomeMode = j.optString("fruitsOutcomeMode", cur.fruitsOutcomeMode),
                eaglePlayerWins = j.optBoolean("eaglePlayerWins", cur.eaglePlayerWins),
                eagleCrashTarget = j.optDouble("eagleCrashTarget", cur.eagleCrashTarget),
                eagleRigMode = j.optString("eagleRigMode", cur.eagleRigMode),
                chickenRoadPlayerWins = j.optBoolean("chickenRoadPlayerWins", cur.chickenRoadPlayerWins),
                chickenRoadOutcomeMode = j.optString("chickenRoadOutcomeMode", cur.chickenRoadOutcomeMode),
                chickenSafeLanes = j.optInt("chickenSafeLanes", cur.chickenSafeLanes),
                minesPlayerWins = j.optBoolean("minesPlayerWins", cur.minesPlayerWins),
                minesRigMode = j.optString("minesRigMode", cur.minesRigMode),
                balloonPlayerWins = j.optBoolean("balloonPlayerWins", cur.balloonPlayerWins),
                balloonOutcomeMode = j.optString("balloonOutcomeMode", cur.balloonOutcomeMode),
                balloonPopTarget = j.optDouble("balloonPopTarget", cur.balloonPopTarget),
                fortuneCatchPlayerWins = j.optBoolean("fortuneCatchPlayerWins", cur.fortuneCatchPlayerWins),
                fortuneCatchOutcomeMode = j.optString("fortuneCatchOutcomeMode", cur.fortuneCatchOutcomeMode),
                fortuneCatchMultiplier = j.optDouble("fortuneCatchMultiplier", cur.fortuneCatchMultiplier),
                rollxSpinPlayerWins = j.optBoolean("rollxSpinPlayerWins", cur.rollxSpinPlayerWins),
                rollxSpinOutcomeMode = j.optString("rollxSpinOutcomeMode", cur.rollxSpinOutcomeMode),
                rollxSpinWinningSector = j.optInt("rollxSpinWinningSector", cur.rollxSpinWinningSector),
                multiHot5PlayerWins = j.optBoolean("multiHot5PlayerWins", cur.multiHot5PlayerWins),
                multiHot5Mode = j.optString("multiHot5Mode", cur.multiHot5Mode),
                mineIslandPlayerWins = j.optBoolean("mineIslandPlayerWins", cur.mineIslandPlayerWins),
                mineIslandOutcomeMode = j.optString("mineIslandOutcomeMode", cur.mineIslandOutcomeMode),
                mineIslandSafeIslands = j.optInt("mineIslandSafeIslands", cur.mineIslandSafeIslands),
                liveCasinoPlayerWins = j.optBoolean("liveCasinoPlayerWins", cur.liveCasinoPlayerWins),
                liveCasinoOutcomeMode = j.optString("liveCasinoOutcomeMode", cur.liveCasinoOutcomeMode),
                disabledCasinoTables = if (j.has("disabledCasinoTables")) disabledTables else cur.disabledCasinoTables,
                casinoTableOutcomes = if (j.has("casinoTableOutcomes")) tableOutcomes else cur.casinoTableOutcomes,

                hotCricketPlayerWins = j.optBoolean("hotCricketPlayerWins", cur.hotCricketPlayerWins),
                hotCricketOutcomeMode = j.optString("hotCricketOutcomeMode", cur.hotCricketOutcomeMode),
                hotCricketFixedCrash = j.optDouble("hotCricketFixedCrash", cur.hotCricketFixedCrash),
                trainXPlayerWins = j.optBoolean("trainXPlayerWins", cur.trainXPlayerWins),
                trainXOutcomeMode = j.optString("trainXOutcomeMode", cur.trainXOutcomeMode),
                tornadoRoulettePlayerWins = j.optBoolean("tornadoRoulettePlayerWins", cur.tornadoRoulettePlayerWins),
                tornadoRouletteOutcomeMode = j.optString("tornadoRouletteOutcomeMode", cur.tornadoRouletteOutcomeMode),
                tornadoRouletteForcedNumber = j.optInt("tornadoRouletteForcedNumber", cur.tornadoRouletteForcedNumber),
                carXPlayerWins = j.optBoolean("carXPlayerWins", cur.carXPlayerWins),
                carXOutcomeMode = j.optString("carXOutcomeMode", cur.carXOutcomeMode),
                bichoPlayerWins = j.optBoolean("bichoPlayerWins", cur.bichoPlayerWins),
                bichoOutcomeMode = j.optString("bichoOutcomeMode", cur.bichoOutcomeMode),
                bichoForcedAnimal = j.optInt("bichoForcedAnimal", cur.bichoForcedAnimal),
                rollxSmartPlayerWins = j.optBoolean("rollxSmartPlayerWins", cur.rollxSmartPlayerWins),
                rollxSmartOutcomeMode = j.optString("rollxSmartOutcomeMode", cur.rollxSmartOutcomeMode),
                tripleChancePlayerWins = j.optBoolean("tripleChancePlayerWins", cur.tripleChancePlayerWins),
                tripleChanceOutcomeMode = j.optString("tripleChanceOutcomeMode", cur.tripleChanceOutcomeMode),
                tripleChanceForcedCode = j.optString("tripleChanceForcedCode", cur.tripleChanceForcedCode),
                miniRoulettePlayerWins = j.optBoolean("miniRoulettePlayerWins", cur.miniRoulettePlayerWins),
                miniRouletteOutcomeMode = j.optString("miniRouletteOutcomeMode", cur.miniRouletteOutcomeMode),
                miniRouletteForcedNumber = j.optInt("miniRouletteForcedNumber", cur.miniRouletteForcedNumber),
                fishPrawnCrabPlayerWins = j.optBoolean("fishPrawnCrabPlayerWins", cur.fishPrawnCrabPlayerWins),
                fishPrawnCrabOutcomeMode = j.optString("fishPrawnCrabOutcomeMode", cur.fishPrawnCrabOutcomeMode),
                pokerRoulettePlayerWins = j.optBoolean("pokerRoulettePlayerWins", cur.pokerRoulettePlayerWins),
                pokerRouletteOutcomeMode = j.optString("pokerRouletteOutcomeMode", cur.pokerRouletteOutcomeMode),
                blackjackPlayerWins = j.optBoolean("blackjackPlayerWins", cur.blackjackPlayerWins),
                blackjackOutcomeMode = j.optString("blackjackOutcomeMode", cur.blackjackOutcomeMode),
                texasPokerPlayerWins = j.optBoolean("texasPokerPlayerWins", cur.texasPokerPlayerWins),
                texasPokerOutcomeMode = j.optString("texasPokerOutcomeMode", cur.texasPokerOutcomeMode),
                crashDuelXPlayerWins = j.optBoolean("crashDuelXPlayerWins", cur.crashDuelXPlayerWins),
                crashDuelXOutcomeMode = j.optString("crashDuelXOutcomeMode", cur.crashDuelXOutcomeMode),
                royalRummyPlayerWins = j.optBoolean("royalRummyPlayerWins", cur.royalRummyPlayerWins),
                royalRummyOutcomeMode = j.optString("royalRummyOutcomeMode", cur.royalRummyOutcomeMode),
                poolChampsPlayerWins = j.optBoolean("poolChampsPlayerWins", cur.poolChampsPlayerWins),
                poolChampsOutcomeMode = j.optString("poolChampsOutcomeMode", cur.poolChampsOutcomeMode),
                snakesNumbersPlayerWins = j.optBoolean("snakesNumbersPlayerWins", cur.snakesNumbersPlayerWins),
                snakesNumbersOutcomeMode = j.optString("snakesNumbersOutcomeMode", cur.snakesNumbersOutcomeMode),
                bingoSkillPlayerWins = j.optBoolean("bingoSkillPlayerWins", cur.bingoSkillPlayerWins),
                bingoSkillOutcomeMode = j.optString("bingoSkillOutcomeMode", cur.bingoSkillOutcomeMode),
                carromPlayerWins = j.optBoolean("carromPlayerWins", cur.carromPlayerWins),
                carromOutcomeMode = j.optString("carromOutcomeMode", cur.carromOutcomeMode),
                fruitDartPlayerWins = j.optBoolean("fruitDartPlayerWins", cur.fruitDartPlayerWins),
                fruitDartOutcomeMode = j.optString("fruitDartOutcomeMode", cur.fruitDartOutcomeMode),
                speedChessPlayerWins = j.optBoolean("speedChessPlayerWins", cur.speedChessPlayerWins),
                speedChessOutcomeMode = j.optString("speedChessOutcomeMode", cur.speedChessOutcomeMode),
                fruitChopPlayerWins = j.optBoolean("fruitChopPlayerWins", cur.fruitChopPlayerWins),
                fruitChopOutcomeMode = j.optString("fruitChopOutcomeMode", cur.fruitChopOutcomeMode),
                blockPuzzlePlayerWins = j.optBoolean("blockPuzzlePlayerWins", cur.blockPuzzlePlayerWins),
                blockPuzzleOutcomeMode = j.optString("blockPuzzleOutcomeMode", cur.blockPuzzleOutcomeMode),
                surferSharkPlayerWins = j.optBoolean("surferSharkPlayerWins", cur.surferSharkPlayerWins),
                surferSharkOutcomeMode = j.optString("surferSharkOutcomeMode", cur.surferSharkOutcomeMode),
                carRacingForcedCrash = j.optDouble("carRacingForcedCrash", -1.0).takeIf { it >= 1.01 },
                disabledFiftyGameIds = run {
                    if (j.has("disabledFiftyGameIds")) {
                        val arr = j.optJSONArray("disabledFiftyGameIds")
                        val list = mutableListOf<String>()
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                arr.optString(i).takeIf { it.isNotBlank() }?.let { list.add(it) }
                            }
                        }
                        list
                    } else cur.disabledFiftyGameIds
                },
                fiftyGamesOutcomeMode = j.optString("fiftyGamesOutcomeMode", cur.fiftyGamesOutcomeMode).ifBlank { "HOUSE_WIN" }
            )
        } catch (e: Exception) {
            Log.e("GameRepo", "restoreAdminConfigGameControlsLocal failed: ${e.message}")
        }
    }

    private fun loadInitialData() {
        if (!prefs.contains("unique_device_id")) {
            prefs.edit().putString("unique_device_id", "DEV_${System.currentTimeMillis()}_${(1000..9999).random()}").apply()
        }
        _darkThemeKey.value = prefs.getString("app_dark_theme_key", "LUXURY_DARK") ?: "LUXURY_DARK"
        _appLanguage.value = AppLanguage.fromCode(prefs.getString("app_language", "en")).code
        val soundOn = prefs.getBoolean("app_sound_effects_enabled", true)
        _soundEffectsEnabled.value = soundOn
        CasinoSoundEffects.isSoundEnabled = soundOn
        _hapticsEnabled.value = prefs.getBoolean("app_haptics_enabled", true)
        _favoriteGameRoutes.value = (prefs.getStringSet("favorite_game_routes", emptySet()) ?: emptySet()).toSet()
        _biometricLoginEnabled.value = prefs.getBoolean("biometric_login_enabled", true)
        _biometricAppLockEnabled.value = prefs.getBoolean("biometric_app_lock_enabled", false)
        _cryptoVaultLockEnabled.value = prefs.getBoolean("crypto_vault_lock_enabled", false)
        _lastBiometricMobile.value = prefs.getString("last_biometric_mobile", null)
        _cryptoPositions.value = deserializeCryptoPositions(prefs.getString("crypto_positions_json", null))
        _eNachMandates.value = ENachMandateCodec.deserialize(prefs.getString("e_nach_mandates_json", null))
        _mobileRecharges.value = MobileRechargeCodec.deserialize(prefs.getString("mobile_recharges_json", null))
        _pfClientSeed.value = prefs.getString("pf_client_seed", "CLUB51VIP-777") ?: "CLUB51VIP-777"
        _selectedAvatarId.value = prefs.getString("casino_3d_avatar_id", CasinoAvatarStyle.ROYAL_KING.id) ?: CasinoAvatarStyle.ROYAL_KING.id
        // Load stored Admin PIN hash securely (migrate any legacy plaintext master_pin)
        val storedMasterHash = prefs.getString("master_pin_hash", null)
        val legacyMasterPin = prefs.getString("master_pin", null)
        val masterPin = when {
            SecurityCryptoHelper.isHashedPin(storedMasterHash) -> {
                if (legacyMasterPin != null) prefs.edit().remove("master_pin").apply()
                storedMasterHash!!
            }
            !legacyMasterPin.isNullOrBlank() -> {
                val migratedHash = SecurityCryptoHelper.hashPin(legacyMasterPin)
                prefs.edit().putString("master_pin_hash", migratedHash).remove("master_pin").apply()
                migratedHash
            }
            else -> {
                val defaultHash = SecurityCryptoHelper.hashPin("8888")
                prefs.edit().putString("master_pin_hash", defaultHash).remove("master_pin").apply()
                defaultHash
            }
        }
        val defaultMerchantUpi = "abhi12015@fam"
        val legacyRemovedUpis = setOf(
            "bharatpe.9i0l0l0s6b386335@unitype",
            "8416823705@fam"
        )
        var merchantUpi = (prefs.getString("merchant_upi", defaultMerchantUpi) ?: defaultMerchantUpi).trim()
        var merchantUpi2 = (prefs.getString("merchant_upi_2", "") ?: "").trim()
        var merchantUpi3 = (prefs.getString("merchant_upi_3", "") ?: "").trim()
        if (prefs.getInt("upi_default_migrated_v2", 0) < 3) {
            if (merchantUpi.isBlank() || merchantUpi.lowercase() in legacyRemovedUpis) {
                merchantUpi = defaultMerchantUpi
            }
            if (merchantUpi2.lowercase() in legacyRemovedUpis || merchantUpi2.equals(merchantUpi, ignoreCase = true)) {
                merchantUpi2 = ""
            }
            if (merchantUpi3.lowercase() in legacyRemovedUpis || merchantUpi3.equals(merchantUpi, ignoreCase = true)) {
                merchantUpi3 = ""
            }
            prefs.edit()
                .putString("merchant_upi", merchantUpi)
                .putString("merchant_upi_2", merchantUpi2)
                .putString("merchant_upi_3", merchantUpi3)
                .putInt("deposit_upi_rotate_idx", 0)
                .putInt("upi_default_migrated_v2", 3)
                .apply()
        }
        if (merchantUpi.isBlank() || merchantUpi.lowercase() in legacyRemovedUpis) merchantUpi = defaultMerchantUpi
        if (merchantUpi2.lowercase() in legacyRemovedUpis || merchantUpi2.equals(merchantUpi, ignoreCase = true)) merchantUpi2 = ""
        if (merchantUpi3.lowercase() in legacyRemovedUpis || merchantUpi3.equals(merchantUpi, ignoreCase = true)) merchantUpi3 = ""
        val autoRotateUpi = prefs.getBoolean("auto_rotate_upi_enabled", true)
        val minDep = prefs.getFloat("min_deposit", 100f).toDouble()
        if (prefs.getInt("deposit_limit_version", 1) < 2) {
            val prevMaxDep = prefs.getFloat("max_deposit", 2000000f)
            prefs.edit()
                .putFloat("max_deposit", maxOf(prevMaxDep, 2000000f))
                .putInt("deposit_limit_version", 2)
                .apply()
        }
        val maxDep = prefs.getFloat("max_deposit", 2000000f).toDouble()
        val minWithdraw = prefs.getFloat("min_withdrawal", 100f).toDouble()
        val bannerImg = prefs.getString("banner_custom_img", "") ?: ""
        val bannerTitle = sanitizeBrandingText(prefs.getString("banner_title", "51CLUB") ?: "51CLUB", "51CLUB")
        val bannerSub = sanitizeBrandingText(
            prefs.getString("banner_subtitle", "India's #1 Luxury Gaming • Aviator • Wingo • Live Casino & Sports") ?: "",
            "India's #1 Luxury Gaming • Aviator • Wingo • Live Casino & Sports"
        )
        val bannerBadge = sanitizeBrandingText(
            prefs.getString("banner_badge", "51CLUB OFFICIAL • INSTANT UPI PAYOUT") ?: "",
            "51CLUB OFFICIAL • INSTANT UPI PAYOUT"
        )
        val bannerTheme = prefs.getString("banner_theme", "LUXURY_GOLD") ?: "LUXURY_GOLD"
        val savedHomeBanners = deserializeHomeBanners(
            rawJson = prefs.getString("home_banners_json", null),
            fallbackSlot1 = HomeBannerConfig(
                slot = 1,
                title = bannerTitle,
                subtitle = bannerSub,
                badge = bannerBadge,
                theme = bannerTheme,
                customImageUrl = bannerImg,
                targetRoute = "AVIATOR",
                actionText = "PLAY NOW ✈️",
                isEnabled = true
            )
        )
        val otpProxyUrl = prefs.getString("otp_backend_proxy_url", "") ?: ""
        val gmailEnabled = prefs.getBoolean("gmail_alert_enabled", true)
        val gmailOtpEnabled = prefs.getBoolean("gmail_otp_enabled", true)
        val gmailOtpReqLogin = prefs.getBoolean("gmail_otp_req_login", false)
        val rawAdminGmail = prefs.getString("admin_alert_gmail", "techboy8416@gmail.com") ?: "techboy8416@gmail.com"
        val adminGmail = if (!prefs.getBoolean("migrated_admin_gmail_techboy8416", false) &&
            (rawAdminGmail.isBlank() || rawAdminGmail.equals("shribhagwanv5@gmail.com", ignoreCase = true))
        ) {
            prefs.edit()
                .putString("admin_alert_gmail", "techboy8416@gmail.com")
                .putBoolean("migrated_admin_gmail_techboy8416", true)
                .apply()
            "techboy8416@gmail.com"
        } else {
            if (!prefs.getBoolean("migrated_admin_gmail_techboy8416", false)) {
                prefs.edit().putBoolean("migrated_admin_gmail_techboy8416", true).apply()
            }
            rawAdminGmail
        }
        val sendToPlayer = prefs.getBoolean("gmail_send_player", true)
        val sendToAdmin = prefs.getBoolean("gmail_send_admin", true)
        val gmailWebhook = prefs.getString("gmail_webhook_url", "") ?: ""
        val gmailOtpProvider = prefs.getString("gmail_otp_provider", "APPS_SCRIPT") ?: "APPS_SCRIPT"
        val gmailOtpLength = prefs.getInt("gmail_otp_length", 6).let { if (it == 4) 4 else 6 }
        val gmailOtpExpiryMinutes = prefs.getInt("gmail_otp_expiry_minutes", 5).coerceIn(1, 30)
        val gmailSmtpHost = prefs.getString("gmail_smtp_host", "smtp.gmail.com") ?: "smtp.gmail.com"
        val gmailSmtpPort = prefs.getInt("gmail_smtp_port", 465).let { if (it == 587) 587 else 465 }
        val gmailSmtpEmail = (prefs.getString("gmail_smtp_email", DEFAULT_ADMIN_ALERT_GMAIL) ?: DEFAULT_ADMIN_ALERT_GMAIL)
            .trim().ifBlank { DEFAULT_ADMIN_ALERT_GMAIL }
        val emailApiService = prefs.getString("email_api_service", "RESEND") ?: "RESEND"
        val emailApiSenderEmail = (prefs.getString("email_api_sender_email", DEFAULT_ADMIN_ALERT_GMAIL) ?: DEFAULT_ADMIN_ALERT_GMAIL)
            .trim().ifBlank { DEFAULT_ADMIN_ALERT_GMAIL }
        val emailApiDomain = prefs.getString("email_api_domain", "") ?: ""
        val isGmailSmtpPwdSaved = hasSavedGmailSmtpPassword()
        val isEmailApiKeySaved = hasSavedEmailApiKey()
        val waEnabled = prefs.getBoolean("wa_otp_enabled", true)
        val waReqLogin = prefs.getBoolean("wa_otp_req_login", false)
        val waReqSignup = prefs.getBoolean("wa_otp_req_signup", false)
        val waAdminNum = prefs.getString("wa_admin_number", "") ?: ""

        val savedPromoCodes = deserializePromoCodes(prefs.getString("admin_promo_codes_json", null))
        val cryptoEnabled = prefs.getBoolean("crypto_mining_enabled", true)
        val cryptoReturnPct = prefs.getFloat("crypto_monthly_return_pct", 16.0f).toDouble()
        if (prefs.getInt("gst_policy_version", 1) < 2) {
            prefs.edit()
                .putFloat("withdrawal_gst_percent", 3.0f)
                .putInt("gst_policy_version", 2)
                .apply()
        }
        val withdrawGstPct = prefs.getFloat("withdrawal_gst_percent", 3.0f).toDouble()
        val savedCoinsCsv = prefs.getString("crypto_enabled_coins", "BTC,USDT,SOL,ETH,BNB,XRP")
            ?: "BTC,USDT,SOL,ETH,BNB,XRP"
        val enabledCoins = savedCoinsCsv.split(",").map { it.trim().uppercase() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("BTC", "USDT", "SOL", "ETH", "BNB", "XRP") }
        val liveMiningVideoEnabled = prefs.getBoolean("btc_live_mining_video_enabled", true)
        val btcLiveStreamUrl = prefs.getString(
            "btc_live_stream_url",
            "https://m.youtube.com/results?search_query=bitcoin+mining+farm+live+4k"
        ) ?: "https://m.youtube.com/results?search_query=bitcoin+mining+farm+live+4k"
        val btcMiningApyPct = prefs.getFloat("btc_mining_apy_pct", (cryptoReturnPct * 12.0).toFloat()).toDouble()
        val btcHashrateMultiplier = prefs.getFloat("btc_hashrate_multiplier", 1.0f).toDouble()
        val btcPoolDifficultyLabel = prefs.getString("btc_pool_difficulty_label", "AntPool • SHA-256D • 24x7 Verified")
            ?: "AntPool • SHA-256D • 24x7 Verified"
        val customMiningPlans = DashboardPlanCatalog.deserializePlans(prefs.getString("custom_mining_plans_json", null))
        val eNachEnabled = prefs.getBoolean("enach_mandate_enabled", true)
        val eNachManualApprove = prefs.getBoolean("enach_manual_approval", false)
        val savedCricketMatches = prefs.getString("cricket_matches_json", null)
            ?.let { AdminCricketMatchCodec.deserialize(it) }
            ?: AdminCricketMatchCodec.defaultMatches()

        _adminConfig.value = _adminConfig.value.copy(
            masterPin = masterPin,
            merchantUpiId = merchantUpi,
            merchantUpiId2 = merchantUpi2,
            merchantUpiId3 = merchantUpi3,
            isAutoRotateUpiEnabled = autoRotateUpi,
            minDepositAmount = minDep,
            maxDepositAmount = maxDep,
            minWithdrawalAmount = minWithdraw,
            bannerTitle = bannerTitle,
            bannerSubtitle = bannerSub,
            bannerBadge = bannerBadge,
            bannerTheme = bannerTheme,
            bannerCustomImageUrl = bannerImg,
            homeBanners = savedHomeBanners,
            promoCodes = savedPromoCodes,
            otpBackendProxyUrl = otpProxyUrl,
            isGmailAlertEnabled = gmailEnabled,
            isGmailOtpEnabled = gmailOtpEnabled,
            requireGmailOtpOnLogin = gmailOtpReqLogin,
            adminAlertGmail = adminGmail,
            sendGmailToPlayer = sendToPlayer,
            sendGmailToAdmin = sendToAdmin,
            gmailWebhookUrl = gmailWebhook,
            gmailOtpConfig = GmailOtpConfig(
                provider = gmailOtpProvider,
                otpLength = gmailOtpLength,
                expiryMinutes = gmailOtpExpiryMinutes,
                smtpHost = gmailSmtpHost,
                smtpPort = gmailSmtpPort,
                smtpEmail = gmailSmtpEmail,
                isSmtpPasswordSaved = isGmailSmtpPwdSaved,
                emailApiService = emailApiService,
                emailApiSenderEmail = emailApiSenderEmail,
                emailApiDomain = emailApiDomain,
                isEmailApiKeySaved = isEmailApiKeySaved
            ),
            isWhatsAppOtpEnabled = waEnabled,
            requireWhatsAppOtpOnLogin = waReqLogin,
            requireWhatsAppOtpOnSignup = waReqSignup,
            adminWhatsAppNumber = waAdminNum,
            isCryptoMiningEnabled = cryptoEnabled,
            cryptoMonthlyReturnPct = cryptoReturnPct,
            withdrawalGstPercent = withdrawGstPct,
            enabledCryptoCoins = enabledCoins,
            isLiveMiningVideoEnabled = liveMiningVideoEnabled,
            btcLiveStreamUrl = btcLiveStreamUrl,
            btcMiningApyPct = btcMiningApyPct,
            btcHashrateMultiplier = btcHashrateMultiplier,
            btcPoolDifficultyLabel = btcPoolDifficultyLabel,
            customMiningPlans = customMiningPlans,
            isENachMandateEnabled = eNachEnabled,
            requireManualENachApproval = eNachManualApprove,
            cricketMatches = savedCricketMatches,
            rtpAndRiskConfig = RtpAndRiskConfig(
                globalRtpPercent = prefs.getFloat("rtp_global_pct", 96.0f).toDouble().coerceIn(70.0, 99.0),
                aviatorRtpPercent = prefs.getFloat("rtp_aviator_pct", 97.0f).toDouble().coerceIn(70.0, 99.0),
                colorParityRtpPercent = prefs.getFloat("rtp_color_parity_pct", 95.0f).toDouble().coerceIn(70.0, 99.0),
                slotsRtpPercent = prefs.getFloat("rtp_slots_pct", 96.0f).toDouble().coerceIn(70.0, 99.0),
                liveCasinoRtpPercent = prefs.getFloat("rtp_live_casino_pct", 97.3f).toDouble().coerceIn(70.0, 99.0),
                crashMaxMultiplier = prefs.getFloat("crash_max_multiplier", 1000.0f).toDouble().coerceIn(2.0, 10_000.0),
                crashAlgorithmMode = prefs.getString("crash_algorithm_mode", "PROVABLY_FAIR_HMAC") ?: "PROVABLY_FAIR_HMAC",
                highWithdrawalAlertAmount = prefs.getFloat("risk_high_withdraw_alert", 5000.0f).toDouble().coerceAtLeast(100.0),
                highDepositAlertAmount = prefs.getFloat("risk_high_deposit_alert", 25000.0f).toDouble().coerceAtLeast(100.0),
                abnormalWinRatioThreshold = prefs.getFloat("risk_abnormal_win_ratio", 1.35f).toDouble().coerceIn(1.05, 5.0),
                maxPendingWithdrawalsAlertCount = prefs.getInt("risk_max_pending_withdrawals", 5).coerceIn(1, 100)
            )
        )
        restoreAdminConfigGameControlsLocal()
        loadInAppNotificationsLocal()

        // Seed Independent Crash Histories & Lobby Bets for all 5 Aviator Providers
        _providerCrashHistories.value = AviatorProvider.values().associateWith { defaultCrashHistoryFor(it) }
        AviatorProvider.values().forEach { provider ->
            generateSimulatedBets(provider)
        }
        syncActiveProviderToPublicFlows(_adminConfig.value.selectedAviatorProvider)
        publishAllProviderPublicStates()

        // Seed Color Parity History
        initParityHistory()

        // Seed Big Small History
        initBigSmallHistory()

        // Seed 5D Lottery 1:30 History
        initFiveDHistory()

        // Seed Fantasy Cricket Data
        initFantasyData()

        // Load Persisted Users or Seed Default Users
        val savedMobilesSet = prefs.getStringSet("registered_user_mobiles", emptySet()) ?: emptySet()
        val savedCsv = (prefs.getString("registered_mobiles_csv", "") ?: "").split(",").filter { it.isNotBlank() }
        val allSavedMobiles = (savedMobilesSet + savedCsv).toSet()

        val loadedUsers = mutableListOf<User>()
        for (mob in allSavedMobiles) {
            val u = loadUserFromPrefs(mob)
            if (u != null) {
                loadedUsers.add(u)
            }
        }
        if (loadedUsers.isNotEmpty()) {
            _allUsers.value = loadedUsers
        } else {
            _allUsers.value = emptyList()
        }

        // One-time migration: clear previously auto-logged-in dummy 9876543210 session
        // ONLY if it has zero balance and zero games played (never touches real accounts with money/history).
        val migratedNoAutoDummy = prefs.getBoolean("migrated_no_auto_dummy_login_v1", false)
        if (!migratedNoAutoDummy) {
            prefs.edit().putBoolean("migrated_no_auto_dummy_login_v1", true).commit()
            val prevActive = prefs.getString("active_session_mobile", null)
            if (prevActive == "9876543210") {
                val dummyUser = loadUserFromPrefs("9876543210")
                if (dummyUser == null || (dummyUser.wallet.totalBalance <= 0.0 && dummyUser.totalGamesPlayed == 0)) {
                    prefs.edit().remove("active_session_mobile").commit()
                }
            }
        }

        // Clean initial dummy seed balance so login shows Rs 0 starting, while preserving real deposits
        val hasResetDummySeed = prefs.getBoolean("init_zero_bal_seed_v4", false)
        if (!hasResetDummySeed) {
            prefs.edit().putBoolean("init_zero_bal_seed_v4", true).commit()
            val u = loadUserFromPrefs("9876543210")
            if (u != null && u.wallet.totalBalance == 850.0) {
                val cleanU = u.copy(wallet = Wallet(depositBalance = 0.0, winningsBalance = 0.0, bonusBalance = 0.0))
                saveUserLocal(cleanU)
                updateUserInList(cleanU)
            }
        }

        // Transactions list (restore locally persisted ledger first, else empty)
        val savedTxns = deserializeTransactions(prefs.getString("transactions_json", null))
        _transactions.value = savedTxns.sortedByDescending { it.timestamp }
        seedTransactionBaseline(_transactions.value)

        // Restore ONLY an explicitly logged-in session (never auto-login any default/dummy number on install)
        val activeMobile = prefs.getString("active_session_mobile", null)
        if (!activeMobile.isNullOrBlank()) {
            val restored = loadUserFromPrefs(activeMobile) ?: _allUsers.value.find { it.mobileNumber == activeMobile }
            if (restored != null && !restored.isFrozen) {
                _currentUser.value = restored
                setupUserDocListener(restored.mobileNumber)
                reconcilePlayerApprovedDepositNotifications(restored)
            } else {
                prefs.edit().remove("active_session_mobile").commit()
            }
        }
    }

    // =========================================================================
    // REAL-TIME FIRESTORE CLOUD SYNCHRONIZATION (CROSS-DEVICE)
    // =========================================================================

    private var cryptoPositionsListener: ListenerRegistration? = null
    private var eNachMandatesListener: ListenerRegistration? = null
    private var mobileRechargesListener: ListenerRegistration? = null
    private var aviatorHistoryListener: ListenerRegistration? = null
    private var emailAlertsListener: ListenerRegistration? = null
    private var whatsappOtpListener: ListenerRegistration? = null

    fun restartCloudSync() {
        adminConfigListener?.remove(); adminConfigListener = null
        transactionsListener?.remove(); transactionsListener = null
        allUsersListener?.remove(); allUsersListener = null
        supportChatListener?.remove(); supportChatListener = null
        supportCallsListener?.remove(); supportCallsListener = null
        supportCallSettingsListener?.remove(); supportCallSettingsListener = null
        activeVoiceClipsListener?.remove(); activeVoiceClipsListener = null
        cryptoPositionsListener?.remove(); cryptoPositionsListener = null
        eNachMandatesListener?.remove(); eNachMandatesListener = null
        mobileRechargesListener?.remove(); mobileRechargesListener = null
        aviatorBetsListener?.remove(); aviatorBetsListener = null
        aviatorHistoryListener?.remove(); aviatorHistoryListener = null
        aviatorStateListener?.remove(); aviatorStateListener = null
        emailAlertsListener?.remove(); emailAlertsListener = null
        whatsappOtpListener?.remove(); whatsappOtpListener = null
        initCloudSync()
        forceSyncAllUsersFromCloud()
    }

    private fun writeAdminConfigFields(
        fields: Map<String, Any>,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) {
        val now = System.currentTimeMillis()
        lastLocalAdminWriteAtMs = now
        saveAdminConfigGameControlsLocal(_adminConfig.value)
        val fs = firestore
        if (fs == null) {
            onResult?.invoke(false, "Firebase Firestore available nahi hai")
            return
        }
        val payload = HashMap<String, Any>(fields).apply {
            put("configUpdatedAt", now)
        }
        fs.collection("system").document("adminConfig")
            .set(payload, SetOptions.merge())
            .addOnSuccessListener {
                _isCloudConnected.value = true
                _cloudSyncError.value = null
                onResult?.invoke(true, null)
            }
            .addOnFailureListener { e ->
                Log.e("GameRepo", "writeAdminConfigFields failed: ${e.message}")
                val err = e.localizedMessage ?: "Admin config cloud save failed"
                _cloudSyncError.value = err
                onResult?.invoke(false, err)
            }
    }

    private fun applyAdminConfigSnapshot(snapshot: DocumentSnapshot) {
        val fs = firestore ?: return
        _isCloudConnected.value = true
        _cloudSyncError.value = null
        if (!snapshot.exists()) {
            if (!snapshot.metadata.isFromCache) {
                syncAdminConfigToCloud()
            }
            return
        }
        try {
            val data = snapshot.data ?: return
            val cloudConfigUpdatedAt = (data["configUpdatedAt"] as? Number)?.toLong() ?: 0L
            val now = System.currentTimeMillis()
            val hasRecentLocalWrite = lastLocalAdminWriteAtMs > 0L && (now - lastLocalAdminWriteAtMs) < 8_000L
            if (hasRecentLocalWrite && (snapshot.metadata.hasPendingWrites() || snapshot.metadata.isFromCache || (cloudConfigUpdatedAt in 1L until lastLocalAdminWriteAtMs))) {
                return
            }
                    val crashModeStr = data["crashMode"] as? String ?: "STANDARD_FAIR"
                    val crashMode = try { CrashControlMode.valueOf(crashModeStr) } catch (_: Exception) { CrashControlMode.STANDARD_FAIR }
                    val fixedNextCrash = (data["fixedNextCrashValue"] as? Number)?.toDouble() ?: 2.10
                    val defaultUpiFallback = "abhi12015@fam"
                    val legacyRemovedUpis = setOf(
                        "bharatpe.9i0l0l0s6b386335@unitype",
                        "8416823705@fam"
                    )
                    val rawCloudUpi1 = (data["merchantUpiId"] as? String)?.trim()
                    val rawCloudUpi2 = (data["merchantUpiId2"] as? String)?.trim()
                    val rawCloudUpi3 = (data["merchantUpiId3"] as? String)?.trim()
                    val cloudHadRemovedUpi = listOfNotNull(rawCloudUpi1, rawCloudUpi2, rawCloudUpi3)
                        .any { it.lowercase() in legacyRemovedUpis }

                    val merchantUpi = when {
                        rawCloudUpi1.isNullOrBlank() -> _adminConfig.value.merchantUpiId.ifBlank { defaultUpiFallback }
                        rawCloudUpi1.lowercase() in legacyRemovedUpis -> defaultUpiFallback
                        else -> rawCloudUpi1
                    }
                    val merchantUpi2 = when {
                        rawCloudUpi2 == null -> _adminConfig.value.merchantUpiId2
                        rawCloudUpi2.lowercase() in legacyRemovedUpis -> ""
                        rawCloudUpi2.equals(merchantUpi, ignoreCase = true) -> ""
                        else -> rawCloudUpi2
                    }
                    val merchantUpi3 = when {
                        rawCloudUpi3 == null -> _adminConfig.value.merchantUpiId3
                        rawCloudUpi3.lowercase() in legacyRemovedUpis -> ""
                        rawCloudUpi3.equals(merchantUpi, ignoreCase = true) -> ""
                        else -> rawCloudUpi3
                    }
                    if (cloudHadRemovedUpi && !prefs.getBoolean("removed_8416823705_upi", false)) {
                        prefs.edit()
                            .putBoolean("removed_8416823705_upi", true)
                            .putString("merchant_upi", merchantUpi)
                            .putString("merchant_upi_2", merchantUpi2)
                            .putString("merchant_upi_3", merchantUpi3)
                            .apply()
                        fs.collection("system").document("adminConfig")
                            .set(
                                hashMapOf(
                                    "merchantUpiId" to merchantUpi,
                                    "merchantUpiId2" to merchantUpi2,
                                    "merchantUpiId3" to merchantUpi3
                                ),
                                SetOptions.merge()
                            )
                    }
                    val autoRotateUpi = data["isAutoRotateUpiEnabled"] as? Boolean ?: _adminConfig.value.isAutoRotateUpiEnabled
                    val isAviator = data["isAviatorEnabled"] as? Boolean ?: true
                    val isColor = data["isColorParityEnabled"] as? Boolean ?: true
                    val isSpin = data["isSpinEnabled"] as? Boolean ?: true
                    val isFantasy = data["isFantasyEnabled"] as? Boolean ?: true
                    val isTeenPatti = data["isTeenPattiEnabled"] as? Boolean ?: true
                    val isDragonTiger = data["isDragonTigerEnabled"] as? Boolean ?: true
                    val isCarRacing = data["isCarRacingEnabled"] as? Boolean ?: true
                    val isCricket = data["isCricketBettingEnabled"] as? Boolean ?: true
                    val isBigSmall = data["isBigSmallEnabled"] as? Boolean ?: true

                    val cloudProviderId = data["selectedAviatorProvider"] as? String ?: "spribe"
                    val cloudProvider = AviatorProvider.values().find { it.id == cloudProviderId } ?: AviatorProvider.SPRIBE
                    val provider = if (!isAdminMonitorOnly && hasLocalPlayerProviderSelection) {
                        _adminConfig.value.selectedAviatorProvider
                    } else {
                        cloudProvider
                    }

                    val minDep = (data["minDepositAmount"] as? Number)?.toDouble() ?: 100.0
                    val maxDep = (data["maxDepositAmount"] as? Number)?.toDouble()?.coerceAtLeast(2000000.0) ?: 2000000.0
                    val minWithdraw = (data["minWithdrawalAmount"] as? Number)?.toDouble() ?: 100.0
                    val bTitle = sanitizeBrandingText(data["bannerTitle"] as? String ?: _adminConfig.value.bannerTitle, "51CLUB")
                    val bSubtitle = sanitizeBrandingText(
                        data["bannerSubtitle"] as? String ?: _adminConfig.value.bannerSubtitle,
                        "India's #1 Luxury Gaming • Aviator • Wingo • Live Casino & Sports"
                    )
                    val bBadge = sanitizeBrandingText(
                        data["bannerBadge"] as? String ?: _adminConfig.value.bannerBadge,
                        "51CLUB OFFICIAL • INSTANT UPI PAYOUT"
                    )
                    val bTheme = data["bannerTheme"] as? String ?: _adminConfig.value.bannerTheme
                    val bCustomImg = data["bannerCustomImageUrl"] as? String ?: _adminConfig.value.bannerCustomImageUrl
                    val cloudHomeBanners = parseHomeBannersFromCloud(
                        rawList = data["homeBanners"] as? List<*>,
                        fallbackSlot1 = HomeBannerConfig(
                            slot = 1,
                            title = bTitle,
                            subtitle = bSubtitle,
                            badge = bBadge,
                            theme = bTheme,
                            customImageUrl = bCustomImg,
                            targetRoute = "AVIATOR",
                            actionText = "PLAY NOW ✈️",
                            isEnabled = true
                        ),
                        current = _adminConfig.value.homeBanners
                    )

                    val broadcastMsg = sanitizeBrandingText(
                        data["broadcastMessage"] as? String ?: _adminConfig.value.broadcast.message,
                        "Welcome to 51CLUB! Play Aviator, Wingo, Teen Patti, Ludo & Sports with Safe Vault 0.1% interest & instant UPI payouts."
                    )
                    val broadcastTitle = sanitizeBrandingText(
                        data["broadcastTitle"] as? String ?: _adminConfig.value.broadcast.title,
                        "Official Announcement"
                    )
                    val broadcastEnabled = data["broadcastEnabled"] as? Boolean ?: _adminConfig.value.broadcast.isEnabled

                    val maintenanceMode = data["maintenanceMode"] as? Boolean ?: false
                    val maintenanceMsg = data["maintenanceMessage"] as? String ?: "System upgrade in progress."

                    val defRefBonus = (data["defaultReferralBonus"] as? Number)?.toDouble() ?: 100.0
                    val isRefEnabled = data["isReferralEnabled"] as? Boolean ?: _adminConfig.value.isReferralEnabled
                    val welBonus = (data["welcomeBonusAmount"] as? Number)?.toDouble() ?: 100.0
                    val dailyBonus = (data["dailyLoginBonus"] as? Number)?.toDouble() ?: 10.0
                    val dailyCheckInAmt = (data["dailyCheckInAmount"] as? Number)?.toDouble() ?: 10.0
                    val isDailyBonus = data["isDailyBonusEnabled"] as? Boolean ?: true

                    val colorOverrideStr = data["colorOverride"] as? String
                    val colorOverride = if (!colorOverrideStr.isNullOrBlank()) {
                        try { ParityColor.valueOf(colorOverrideStr) } catch (_: Exception) { null }
                    } else null
                    val numOverride = (data["numberOverride"] as? Number)?.toInt()?.takeIf { it in 0..9 }

                    val teenPattiModeStr = data["teenPattiMode"] as? String ?: "FAIR"
                    val teenPattiMode = try { TeenPattiRigMode.valueOf(teenPattiModeStr) } catch (_: Exception) { TeenPattiRigMode.FAIR }

                    val dragonTigerStr = data["dragonTigerOverride"] as? String
                    val dragonTiger = if (!dragonTigerStr.isNullOrBlank()) {
                        try { DragonTigerChoice.valueOf(dragonTigerStr) } catch (_: Exception) { null }
                    } else null

                    val carRacingStr = data["carRacingOverride"] as? String
                    val carRacing = if (!carRacingStr.isNullOrBlank()) {
                        try { CarBrand.valueOf(carRacingStr) } catch (_: Exception) { null }
                    } else null

                    val cricketBallStr = data["cricketBallOverride"] as? String
                    val cricketBall = if (!cricketBallStr.isNullOrBlank()) {
                        try { CricketBallOutcome.valueOf(cricketBallStr) } catch (_: Exception) { null }
                    } else null

                    val bigSmallChoiceStr = data["bigSmallOverride"] as? String
                    val bigSmallChoice = if (!bigSmallChoiceStr.isNullOrBlank()) {
                        try { BigSmallChoice.valueOf(bigSmallChoiceStr) } catch (_: Exception) { null }
                    } else null
                    val bigSmallNum = (data["bigSmallNumberOverride"] as? Number)?.toInt()?.takeIf { it in 0..9 }

                    val cloudPromoCodes = parsePromoCodesFromCloud(
                        rawList = data["promoCodes"] as? List<*>,
                        current = _adminConfig.value.promoCodes
                    )

                    val prevConfig = _adminConfig.value
                    val prevProvider = prevConfig.selectedAviatorProvider
                    val nextConfig = prevConfig.copy(
                        crashMode = crashMode,
                        fixedNextCrashValue = fixedNextCrash,
                        selectedAviatorProvider = provider,
                        merchantUpiId = merchantUpi,
                        merchantUpiId2 = merchantUpi2,
                        merchantUpiId3 = merchantUpi3,
                        isAutoRotateUpiEnabled = autoRotateUpi,
                        isAviatorEnabled = isAviator,
                        isColorParityEnabled = isColor,
                        isSpinEnabled = isSpin,
                        isFantasyEnabled = isFantasy,
                        isTeenPattiEnabled = isTeenPatti,
                        isDragonTigerEnabled = isDragonTiger,
                        isCarRacingEnabled = isCarRacing,
                        isCricketBettingEnabled = isCricket,
                        isBigSmallEnabled = isBigSmall,
                        isLudoEnabled = data["isLudoEnabled"] as? Boolean ?: prevConfig.isLudoEnabled,
                        isFruitsEnabled = data["isFruitsEnabled"] as? Boolean ?: prevConfig.isFruitsEnabled,
                        isEagleEnabled = data["isEagleEnabled"] as? Boolean ?: prevConfig.isEagleEnabled,
                        isChickenRoadEnabled = data["isChickenRoadEnabled"] as? Boolean ?: prevConfig.isChickenRoadEnabled,
                        isMinesEnabled = data["isMinesEnabled"] as? Boolean ?: prevConfig.isMinesEnabled,
                        isBalloonEnabled = data["isBalloonEnabled"] as? Boolean ?: prevConfig.isBalloonEnabled,
                        isFortuneCatchEnabled = data["isFortuneCatchEnabled"] as? Boolean ?: prevConfig.isFortuneCatchEnabled,
                        isRollxSpinEnabled = data["isRollxSpinEnabled"] as? Boolean ?: prevConfig.isRollxSpinEnabled,
                        isMultiHot5Enabled = data["isMultiHot5Enabled"] as? Boolean ?: prevConfig.isMultiHot5Enabled,
                        isMineIslandEnabled = data["isMineIslandEnabled"] as? Boolean ?: prevConfig.isMineIslandEnabled,
                        isLiveCasinoEnabled = data["isLiveCasinoEnabled"] as? Boolean ?: prevConfig.isLiveCasinoEnabled,
                        isHotCricketEnabled = data["isHotCricketEnabled"] as? Boolean ?: prevConfig.isHotCricketEnabled,
                        isTrainXEnabled = data["isTrainXEnabled"] as? Boolean ?: prevConfig.isTrainXEnabled,
                        isTornadoRouletteEnabled = data["isTornadoRouletteEnabled"] as? Boolean ?: prevConfig.isTornadoRouletteEnabled,
                        isCarXEnabled = data["isCarXEnabled"] as? Boolean ?: prevConfig.isCarXEnabled,
                        isBichoEnabled = data["isBichoEnabled"] as? Boolean ?: prevConfig.isBichoEnabled,
                        isRollxSmartEnabled = data["isRollxSmartEnabled"] as? Boolean ?: prevConfig.isRollxSmartEnabled,
                        isTripleChanceEnabled = data["isTripleChanceEnabled"] as? Boolean ?: prevConfig.isTripleChanceEnabled,
                        isMiniRouletteEnabled = data["isMiniRouletteEnabled"] as? Boolean ?: prevConfig.isMiniRouletteEnabled,
                        isFishPrawnCrabEnabled = data["isFishPrawnCrabEnabled"] as? Boolean ?: prevConfig.isFishPrawnCrabEnabled,
                        isPokerRouletteEnabled = data["isPokerRouletteEnabled"] as? Boolean ?: prevConfig.isPokerRouletteEnabled,
                        isBlackjackEnabled = data["isBlackjackEnabled"] as? Boolean ?: prevConfig.isBlackjackEnabled,
                        isTexasPokerEnabled = data["isTexasPokerEnabled"] as? Boolean ?: prevConfig.isTexasPokerEnabled,
                        isCrashDuelXEnabled = data["isCrashDuelXEnabled"] as? Boolean ?: prevConfig.isCrashDuelXEnabled,
                        blackjackPlayerWins = data["blackjackPlayerWins"] as? Boolean ?: prevConfig.blackjackPlayerWins,
                        blackjackOutcomeMode = data["blackjackOutcomeMode"] as? String ?: prevConfig.blackjackOutcomeMode,
                        texasPokerPlayerWins = data["texasPokerPlayerWins"] as? Boolean ?: prevConfig.texasPokerPlayerWins,
                        texasPokerOutcomeMode = data["texasPokerOutcomeMode"] as? String ?: prevConfig.texasPokerOutcomeMode,
                        crashDuelXPlayerWins = data["crashDuelXPlayerWins"] as? Boolean ?: prevConfig.crashDuelXPlayerWins,
                        crashDuelXOutcomeMode = data["crashDuelXOutcomeMode"] as? String ?: prevConfig.crashDuelXOutcomeMode,
                        isRoyalRummyEnabled = data["isRoyalRummyEnabled"] as? Boolean ?: prevConfig.isRoyalRummyEnabled,
                        isPoolChampsEnabled = data["isPoolChampsEnabled"] as? Boolean ?: prevConfig.isPoolChampsEnabled,
                        isSnakesNumbersEnabled = data["isSnakesNumbersEnabled"] as? Boolean ?: prevConfig.isSnakesNumbersEnabled,
                        isBingoSkillEnabled = data["isBingoSkillEnabled"] as? Boolean ?: prevConfig.isBingoSkillEnabled,
                        isCarromEnabled = data["isCarromEnabled"] as? Boolean ?: prevConfig.isCarromEnabled,
                        isFruitDartEnabled = data["isFruitDartEnabled"] as? Boolean ?: prevConfig.isFruitDartEnabled,
                        isSpeedChessEnabled = data["isSpeedChessEnabled"] as? Boolean ?: prevConfig.isSpeedChessEnabled,
                        isFruitChopEnabled = data["isFruitChopEnabled"] as? Boolean ?: prevConfig.isFruitChopEnabled,
                        isBlockPuzzleEnabled = data["isBlockPuzzleEnabled"] as? Boolean ?: prevConfig.isBlockPuzzleEnabled,
                        isSurferSharkEnabled = data["isSurferSharkEnabled"] as? Boolean ?: prevConfig.isSurferSharkEnabled,
                        lotteryClub91Suite = prevConfig.lotteryClub91Suite.copy(
                            isDragonGemsEnabled = data["isDragonGemsEnabled"] as? Boolean ?: prevConfig.isDragonGemsEnabled,
                            isVortexEnabled = data["isVortexEnabled"] as? Boolean ?: prevConfig.isVortexEnabled,
                            isK3Enabled = data["isK3Enabled"] as? Boolean ?: prevConfig.isK3Enabled,
                            is5DEnabled = data["is5DEnabled"] as? Boolean ?: prevConfig.is5DEnabled,
                            isTrxWinEnabled = data["isTrxWinEnabled"] as? Boolean ?: prevConfig.isTrxWinEnabled,
                            isMotoRacingEnabled = data["isMotoRacingEnabled"] as? Boolean ?: prevConfig.isMotoRacingEnabled,
                            isLimbo91Enabled = data["isLimbo91Enabled"] as? Boolean ?: prevConfig.isLimbo91Enabled,
                            isPlinko91Enabled = data["isPlinko91Enabled"] as? Boolean ?: prevConfig.isPlinko91Enabled,
                            isDice91Enabled = data["isDice91Enabled"] as? Boolean ?: prevConfig.isDice91Enabled,
                            dragonGemsPlayerWins = data["dragonGemsPlayerWins"] as? Boolean ?: prevConfig.dragonGemsPlayerWins,
                            dragonGemsOutcomeMode = data["dragonGemsOutcomeMode"] as? String ?: prevConfig.dragonGemsOutcomeMode,
                            vortexPlayerWins = data["vortexPlayerWins"] as? Boolean ?: prevConfig.vortexPlayerWins,
                            vortexOutcomeMode = data["vortexOutcomeMode"] as? String ?: prevConfig.vortexOutcomeMode,
                            k3PlayerWins = data["k3PlayerWins"] as? Boolean ?: prevConfig.k3PlayerWins,
                            k3OutcomeMode = data["k3OutcomeMode"] as? String ?: prevConfig.k3OutcomeMode,
                            fiveDPlayerWins = data["fiveDPlayerWins"] as? Boolean ?: prevConfig.fiveDPlayerWins,
                            fiveDOutcomeMode = data["fiveDOutcomeMode"] as? String ?: prevConfig.fiveDOutcomeMode,
                            trxWinPlayerWins = data["trxWinPlayerWins"] as? Boolean ?: prevConfig.trxWinPlayerWins,
                            trxWinOutcomeMode = data["trxWinOutcomeMode"] as? String ?: prevConfig.trxWinOutcomeMode,
                            motoRacingPlayerWins = data["motoRacingPlayerWins"] as? Boolean ?: prevConfig.motoRacingPlayerWins,
                            motoRacingOutcomeMode = data["motoRacingOutcomeMode"] as? String ?: prevConfig.motoRacingOutcomeMode,
                            limbo91PlayerWins = data["limbo91PlayerWins"] as? Boolean ?: prevConfig.limbo91PlayerWins,
                            limbo91OutcomeMode = data["limbo91OutcomeMode"] as? String ?: prevConfig.limbo91OutcomeMode,
                            plinko91PlayerWins = data["plinko91PlayerWins"] as? Boolean ?: prevConfig.plinko91PlayerWins,
                            plinko91OutcomeMode = data["plinko91OutcomeMode"] as? String ?: prevConfig.plinko91OutcomeMode,
                            dice91PlayerWins = data["dice91PlayerWins"] as? Boolean ?: prevConfig.dice91PlayerWins,
                            dice91OutcomeMode = data["dice91OutcomeMode"] as? String ?: prevConfig.dice91OutcomeMode
                        ),
                        damanSuite = prevConfig.damanSuite.copy(
                            isDamanHiLoEnabled = data["isDamanHiLoEnabled"] as? Boolean ?: prevConfig.isDamanHiLoEnabled,
                            isDamanGoalEnabled = data["isDamanGoalEnabled"] as? Boolean ?: prevConfig.isDamanGoalEnabled,
                            isDamanTowerEnabled = data["isDamanTowerEnabled"] as? Boolean ?: prevConfig.isDamanTowerEnabled,
                            isDamanFishingEnabled = data["isDamanFishingEnabled"] as? Boolean ?: prevConfig.isDamanFishingEnabled,
                            isDamanKenoEnabled = data["isDamanKenoEnabled"] as? Boolean ?: prevConfig.isDamanKenoEnabled,
                            isDaman7UpDownEnabled = data["isDaman7UpDownEnabled"] as? Boolean ?: prevConfig.isDaman7UpDownEnabled,
                            isDamanJhandiMundaEnabled = data["isDamanJhandiMundaEnabled"] as? Boolean ?: prevConfig.isDamanJhandiMundaEnabled,
                            isDamanCoinFlipEnabled = data["isDamanCoinFlipEnabled"] as? Boolean ?: prevConfig.isDamanCoinFlipEnabled,
                            damanHiLoPlayerWins = data["damanHiLoPlayerWins"] as? Boolean ?: prevConfig.damanHiLoPlayerWins,
                            damanHiLoOutcomeMode = data["damanHiLoOutcomeMode"] as? String ?: prevConfig.damanHiLoOutcomeMode,
                            damanGoalPlayerWins = data["damanGoalPlayerWins"] as? Boolean ?: prevConfig.damanGoalPlayerWins,
                            damanGoalOutcomeMode = data["damanGoalOutcomeMode"] as? String ?: prevConfig.damanGoalOutcomeMode,
                            damanTowerPlayerWins = data["damanTowerPlayerWins"] as? Boolean ?: prevConfig.damanTowerPlayerWins,
                            damanTowerOutcomeMode = data["damanTowerOutcomeMode"] as? String ?: prevConfig.damanTowerOutcomeMode,
                            damanFishingPlayerWins = data["damanFishingPlayerWins"] as? Boolean ?: prevConfig.damanFishingPlayerWins,
                            damanFishingOutcomeMode = data["damanFishingOutcomeMode"] as? String ?: prevConfig.damanFishingOutcomeMode,
                            damanKenoPlayerWins = data["damanKenoPlayerWins"] as? Boolean ?: prevConfig.damanKenoPlayerWins,
                            damanKenoOutcomeMode = data["damanKenoOutcomeMode"] as? String ?: prevConfig.damanKenoOutcomeMode,
                            daman7UpDownPlayerWins = data["daman7UpDownPlayerWins"] as? Boolean ?: prevConfig.daman7UpDownPlayerWins,
                            daman7UpDownOutcomeMode = data["daman7UpDownOutcomeMode"] as? String ?: prevConfig.daman7UpDownOutcomeMode,
                            damanJhandiMundaPlayerWins = data["damanJhandiMundaPlayerWins"] as? Boolean ?: prevConfig.damanJhandiMundaPlayerWins,
                            damanJhandiMundaOutcomeMode = data["damanJhandiMundaOutcomeMode"] as? String ?: prevConfig.damanJhandiMundaOutcomeMode,
                            damanCoinFlipPlayerWins = data["damanCoinFlipPlayerWins"] as? Boolean ?: prevConfig.damanCoinFlipPlayerWins,
                            damanCoinFlipOutcomeMode = data["damanCoinFlipOutcomeMode"] as? String ?: prevConfig.damanCoinFlipOutcomeMode
                        ),
                        winfixSuite = prevConfig.winfixSuite.copy(
                            isWinfixExchangeEnabled = data["isWinfixExchangeEnabled"] as? Boolean ?: prevConfig.isWinfixExchangeEnabled,
                            isWinfixAaaEnabled = data["isWinfixAaaEnabled"] as? Boolean ?: prevConfig.isWinfixAaaEnabled,
                            isWinfix32CardsEnabled = data["isWinfix32CardsEnabled"] as? Boolean ?: prevConfig.isWinfix32CardsEnabled,
                            isWinfixTp2020Enabled = data["isWinfixTp2020Enabled"] as? Boolean ?: prevConfig.isWinfixTp2020Enabled,
                            isWinfixAndarBaharEnabled = data["isWinfixAndarBaharEnabled"] as? Boolean ?: prevConfig.isWinfixAndarBaharEnabled,
                            isWinfixLucky7Enabled = data["isWinfixLucky7Enabled"] as? Boolean ?: prevConfig.isWinfixLucky7Enabled,
                            isWinfixWorliMatkaEnabled = data["isWinfixWorliMatkaEnabled"] as? Boolean ?: prevConfig.isWinfixWorliMatkaEnabled,
                            isWinfixBaccaratEnabled = data["isWinfixBaccaratEnabled"] as? Boolean ?: prevConfig.isWinfixBaccaratEnabled,
                            winfixExchangePlayerWins = data["winfixExchangePlayerWins"] as? Boolean ?: prevConfig.winfixExchangePlayerWins,
                            winfixExchangeOutcomeMode = data["winfixExchangeOutcomeMode"] as? String ?: prevConfig.winfixExchangeOutcomeMode,
                            winfixAaaPlayerWins = data["winfixAaaPlayerWins"] as? Boolean ?: prevConfig.winfixAaaPlayerWins,
                            winfixAaaOutcomeMode = data["winfixAaaOutcomeMode"] as? String ?: prevConfig.winfixAaaOutcomeMode,
                            winfix32CardsPlayerWins = data["winfix32CardsPlayerWins"] as? Boolean ?: prevConfig.winfix32CardsPlayerWins,
                            winfix32CardsOutcomeMode = data["winfix32CardsOutcomeMode"] as? String ?: prevConfig.winfix32CardsOutcomeMode,
                            winfixTp2020PlayerWins = data["winfixTp2020PlayerWins"] as? Boolean ?: prevConfig.winfixTp2020PlayerWins,
                            winfixTp2020OutcomeMode = data["winfixTp2020OutcomeMode"] as? String ?: prevConfig.winfixTp2020OutcomeMode,
                            winfixAndarBaharPlayerWins = data["winfixAndarBaharPlayerWins"] as? Boolean ?: prevConfig.winfixAndarBaharPlayerWins,
                            winfixAndarBaharOutcomeMode = data["winfixAndarBaharOutcomeMode"] as? String ?: prevConfig.winfixAndarBaharOutcomeMode,
                            winfixLucky7PlayerWins = data["winfixLucky7PlayerWins"] as? Boolean ?: prevConfig.winfixLucky7PlayerWins,
                            winfixLucky7OutcomeMode = data["winfixLucky7OutcomeMode"] as? String ?: prevConfig.winfixLucky7OutcomeMode,
                            winfixWorliMatkaPlayerWins = data["winfixWorliMatkaPlayerWins"] as? Boolean ?: prevConfig.winfixWorliMatkaPlayerWins,
                            winfixWorliMatkaOutcomeMode = data["winfixWorliMatkaOutcomeMode"] as? String ?: prevConfig.winfixWorliMatkaOutcomeMode,
                            winfixBaccaratPlayerWins = data["winfixBaccaratPlayerWins"] as? Boolean ?: prevConfig.winfixBaccaratPlayerWins,
                            winfixBaccaratOutcomeMode = data["winfixBaccaratOutcomeMode"] as? String ?: prevConfig.winfixBaccaratOutcomeMode
                        ),
                        masterPin = run {
                            val rawCloudPin = (data["masterPinHash"] as? String)?.takeIf { SecurityCryptoHelper.isHashedPin(it) }
                                ?: (data["masterPin"] as? String)?.takeIf { it.length == 4 || SecurityCryptoHelper.isHashedPin(it) }
                            when {
                                rawCloudPin == null -> prevConfig.masterPin
                                SecurityCryptoHelper.isHashedPin(rawCloudPin) -> rawCloudPin
                                SecurityCryptoHelper.verifyPin(rawCloudPin, prevConfig.masterPin) -> prevConfig.masterPin
                                else -> SecurityCryptoHelper.hashPin(rawCloudPin)
                            }
                        },

                        minDepositAmount = minDep,
                        maxDepositAmount = maxDep,
                        minWithdrawalAmount = minWithdraw,
                        bannerTitle = bTitle,
                        bannerSubtitle = bSubtitle,
                        bannerBadge = bBadge,
                        bannerTheme = bTheme,
                        bannerCustomImageUrl = bCustomImg,
                        homeBanners = cloudHomeBanners,
                        promoCodes = cloudPromoCodes,
                        broadcast = SystemBroadcast("BC-1", broadcastTitle, broadcastMsg, broadcastEnabled),
                        maintenanceMode = maintenanceMode,
                        maintenanceMessage = maintenanceMsg,
                        defaultReferralBonus = defRefBonus,
                        isReferralEnabled = isRefEnabled,
                        welcomeBonusAmount = welBonus,
                        dailyLoginBonus = dailyBonus,
                        dailyCheckInAmount = dailyCheckInAmt,
                        isDailyBonusEnabled = isDailyBonus,

                        // All Games Outcome Rigging & Player Wins (खिलाड़ी जीतेगा YES / हारेगा NO)
                        aviatorPlayerWins = data["aviatorPlayerWins"] as? Boolean ?: prevConfig.aviatorPlayerWins,
                        aviatorOutcomeMode = data["aviatorOutcomeMode"] as? String ?: prevConfig.aviatorOutcomeMode,
                        isAviatorAutoCrashAboveEnabled = data["isAviatorAutoCrashAboveEnabled"] as? Boolean ?: prevConfig.isAviatorAutoCrashAboveEnabled,
                        aviatorAutoCrashAboveAmount = (data["aviatorAutoCrashAboveAmount"] as? Number)?.toDouble() ?: prevConfig.aviatorAutoCrashAboveAmount,
                        aviatorAutoCrashTargetValue = (data["aviatorAutoCrashTargetValue"] as? Number)?.toDouble() ?: prevConfig.aviatorAutoCrashTargetValue,
                        isThreeCrashOneHighPatternEnabled = data["isThreeCrashOneHighPatternEnabled"] as? Boolean ?: prevConfig.isThreeCrashOneHighPatternEnabled,
                        aviatorCrashPatternCount = ((data["aviatorCrashPatternCount"] as? Number)?.toInt() ?: prevConfig.aviatorCrashPatternCount).coerceIn(1, 10),
                        autoKillPlayer = data["autoKillPlayer"] as? Boolean ?: prevConfig.autoKillPlayer,
                        aviatorStealthLossEnabled = data["aviatorStealthLossEnabled"] as? Boolean ?: prevConfig.aviatorStealthLossEnabled,
                        aviatorCrashOnCashoutTap = data["aviatorCrashOnCashoutTap"] as? Boolean ?: prevConfig.aviatorCrashOnCashoutTap,
                        aviatorStealthMaxMult = ((data["aviatorStealthMaxMult"] as? Number)?.toDouble() ?: prevConfig.aviatorStealthMaxMult).coerceIn(1.15, 2.50),
                        aviatorStealthStrategy = (data["aviatorStealthStrategy"] as? String)?.takeIf { it.isNotBlank() } ?: prevConfig.aviatorStealthStrategy,
                        providerCrashOverrides = (data["providerCrashOverrides"] as? Map<*, *>)?.entries
                            ?.mapNotNull { (k, v) -> if (k is String && v is Number) k to v.toDouble() else null }
                            ?.toMap() ?: prevConfig.providerCrashOverrides,

                        bigSmallPlayerWins = data["bigSmallPlayerWins"] as? Boolean ?: prevConfig.bigSmallPlayerWins,
                        bigSmallOutcomeMode = data["bigSmallOutcomeMode"] as? String
                            ?: (data["bigSmallPlayerWins"] as? Boolean)?.let { if (it) "PLAYER_WIN" else "HOUSE_WIN" }
                            ?: prevConfig.bigSmallOutcomeMode,
                        bigSmallOverride = bigSmallChoice,
                        bigSmallNumberOverride = bigSmallNum,

                        colorParityPlayerWins = data["colorParityPlayerWins"] as? Boolean ?: prevConfig.colorParityPlayerWins,
                        colorParityOutcomeMode = data["colorParityOutcomeMode"] as? String
                            ?: (data["colorParityPlayerWins"] as? Boolean)?.let { if (it) "PLAYER_WIN" else "HOUSE_WIN" }
                            ?: prevConfig.colorParityOutcomeMode,
                        colorPredictionOverride = colorOverride,
                        colorPredictionNumberOverride = numOverride,

                        spinPlayerWins = data["spinPlayerWins"] as? Boolean ?: prevConfig.spinPlayerWins,
                        spinOutcomeMode = data["spinOutcomeMode"] as? String
                            ?: (data["spinPlayerWins"] as? Boolean)?.let { if (it) "PLAYER_WIN" else "HOUSE_WIN" }
                            ?: prevConfig.spinOutcomeMode,

                        teenPattiPlayerWins = data["teenPattiPlayerWins"] as? Boolean ?: prevConfig.teenPattiPlayerWins,
                        teenPattiMode = teenPattiMode,

                        dragonTigerPlayerWins = data["dragonTigerPlayerWins"] as? Boolean ?: prevConfig.dragonTigerPlayerWins,
                        dragonTigerOutcomeMode = data["dragonTigerOutcomeMode"] as? String
                            ?: (data["dragonTigerPlayerWins"] as? Boolean)?.let { if (it) "PLAYER_WIN" else "HOUSE_WIN" }
                            ?: prevConfig.dragonTigerOutcomeMode,
                        dragonTigerOverride = dragonTiger,

                        carRacingPlayerWins = data["carRacingPlayerWins"] as? Boolean ?: prevConfig.carRacingPlayerWins,
                        carRacingOutcomeMode = data["carRacingOutcomeMode"] as? String
                            ?: (data["carRacingPlayerWins"] as? Boolean)?.let { if (it) "PLAYER_WIN" else "HOUSE_WIN" }
                            ?: prevConfig.carRacingOutcomeMode,
                        carRacingOverride = carRacing,
                        carRacingForcedCrash = (data["carRacingForcedCrash"] as? Number)?.toDouble()?.takeIf { it >= 1.01 },

                        cricketPlayerWins = data["cricketPlayerWins"] as? Boolean ?: prevConfig.cricketPlayerWins,
                        cricketOutcomeMode = data["cricketOutcomeMode"] as? String
                            ?: (data["cricketPlayerWins"] as? Boolean)?.let { if (it) "PLAYER_WIN" else "HOUSE_WIN" }
                            ?: prevConfig.cricketOutcomeMode,
                        cricketBallOverride = cricketBall,

                        ludoPlayerWins = data["ludoPlayerWins"] as? Boolean ?: (data["ludoRigMode"] == "PLAYER_WIN"),
                        ludoRigMode = try { LudoRigMode.valueOf(data["ludoRigMode"] as? String ?: "BOT_WIN") } catch (_: Exception) { LudoRigMode.BOT_WIN },
                        ludoDiceOverride = (data["ludoDiceOverride"] as? Number)?.toInt()?.takeIf { it in 1..6 },

                        fruitsPlayerWins = data["fruitsPlayerWins"] as? Boolean ?: prevConfig.fruitsPlayerWins,
                        fruitsOutcomeMode = data["fruitsOutcomeMode"] as? String ?: prevConfig.fruitsOutcomeMode,

                        eaglePlayerWins = data["eaglePlayerWins"] as? Boolean ?: prevConfig.eaglePlayerWins,
                        eagleCrashTarget = (data["eagleCrashTarget"] as? Number)?.toDouble() ?: prevConfig.eagleCrashTarget,
                        eagleRigMode = data["eagleRigMode"] as? String ?: prevConfig.eagleRigMode,

                        chickenRoadPlayerWins = data["chickenRoadPlayerWins"] as? Boolean ?: prevConfig.chickenRoadPlayerWins,
                        chickenRoadOutcomeMode = data["chickenRoadOutcomeMode"] as? String
                            ?: (data["chickenRoadPlayerWins"] as? Boolean)?.let { if (it) "PLAYER_WIN" else "HOUSE_WIN" }
                            ?: prevConfig.chickenRoadOutcomeMode,
                        chickenSafeLanes = (data["chickenSafeLanes"] as? Number)?.toInt() ?: prevConfig.chickenSafeLanes,

                        minesPlayerWins = data["minesPlayerWins"] as? Boolean ?: prevConfig.minesPlayerWins,
                        minesRigMode = data["minesRigMode"] as? String ?: prevConfig.minesRigMode,

                        balloonPlayerWins = data["balloonPlayerWins"] as? Boolean ?: prevConfig.balloonPlayerWins,
                        balloonOutcomeMode = data["balloonOutcomeMode"] as? String
                            ?: (data["balloonPlayerWins"] as? Boolean)?.let { if (it) "PLAYER_WIN" else "HOUSE_WIN" }
                            ?: prevConfig.balloonOutcomeMode,
                        balloonPopTarget = (data["balloonPopTarget"] as? Number)?.toDouble() ?: prevConfig.balloonPopTarget,

                        fortuneCatchPlayerWins = data["fortuneCatchPlayerWins"] as? Boolean ?: prevConfig.fortuneCatchPlayerWins,
                        fortuneCatchOutcomeMode = data["fortuneCatchOutcomeMode"] as? String
                            ?: (data["fortuneCatchPlayerWins"] as? Boolean)?.let { if (it) "PLAYER_WIN" else "HOUSE_WIN" }
                            ?: prevConfig.fortuneCatchOutcomeMode,
                        fortuneCatchMultiplier = (data["fortuneCatchMultiplier"] as? Number)?.toDouble() ?: prevConfig.fortuneCatchMultiplier,

                        rollxSpinPlayerWins = data["rollxSpinPlayerWins"] as? Boolean ?: prevConfig.rollxSpinPlayerWins,
                        rollxSpinOutcomeMode = data["rollxSpinOutcomeMode"] as? String
                            ?: (data["rollxSpinPlayerWins"] as? Boolean)?.let { if (it) "PLAYER_WIN" else "HOUSE_WIN" }
                            ?: prevConfig.rollxSpinOutcomeMode,
                        rollxSpinWinningSector = (data["rollxSpinWinningSector"] as? Number)?.toInt() ?: prevConfig.rollxSpinWinningSector,

                        multiHot5PlayerWins = data["multiHot5PlayerWins"] as? Boolean ?: prevConfig.multiHot5PlayerWins,
                        multiHot5Mode = data["multiHot5Mode"] as? String ?: prevConfig.multiHot5Mode,

                        mineIslandPlayerWins = data["mineIslandPlayerWins"] as? Boolean ?: prevConfig.mineIslandPlayerWins,
                        mineIslandOutcomeMode = data["mineIslandOutcomeMode"] as? String
                            ?: (data["mineIslandPlayerWins"] as? Boolean)?.let { if (it) "PLAYER_WIN" else "HOUSE_WIN" }
                            ?: prevConfig.mineIslandOutcomeMode,
                        mineIslandSafeIslands = (data["mineIslandSafeIslands"] as? Number)?.toInt() ?: prevConfig.mineIslandSafeIslands,

                        liveCasinoPlayerWins = data["liveCasinoPlayerWins"] as? Boolean ?: prevConfig.liveCasinoPlayerWins,
                        liveCasinoOutcomeMode = data["liveCasinoOutcomeMode"] as? String
                            ?: if (data["liveCasinoPlayerWins"] as? Boolean == true) "PLAYER_WIN" else prevConfig.liveCasinoOutcomeMode,
                        disabledCasinoTables = (data["disabledCasinoTables"] as? List<*>)?.mapNotNull { it as? String }
                            ?: prevConfig.disabledCasinoTables,
                        casinoTableOutcomes = (data["casinoTableOutcomes"] as? Map<*, *>)?.entries
                            ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
                            ?.toMap() ?: prevConfig.casinoTableOutcomes,

                        hotCricketPlayerWins = data["hotCricketPlayerWins"] as? Boolean ?: prevConfig.hotCricketPlayerWins,
                        hotCricketOutcomeMode = data["hotCricketOutcomeMode"] as? String ?: prevConfig.hotCricketOutcomeMode,
                        hotCricketFixedCrash = (data["hotCricketFixedCrash"] as? Number)?.toDouble() ?: prevConfig.hotCricketFixedCrash,

                        trainXPlayerWins = data["trainXPlayerWins"] as? Boolean ?: prevConfig.trainXPlayerWins,
                        trainXOutcomeMode = data["trainXOutcomeMode"] as? String ?: prevConfig.trainXOutcomeMode,

                        tornadoRoulettePlayerWins = data["tornadoRoulettePlayerWins"] as? Boolean ?: prevConfig.tornadoRoulettePlayerWins,
                        tornadoRouletteOutcomeMode = data["tornadoRouletteOutcomeMode"] as? String ?: prevConfig.tornadoRouletteOutcomeMode,
                        tornadoRouletteForcedNumber = (data["tornadoRouletteForcedNumber"] as? Number)?.toInt() ?: prevConfig.tornadoRouletteForcedNumber,

                        carXPlayerWins = data["carXPlayerWins"] as? Boolean ?: prevConfig.carXPlayerWins,
                        carXOutcomeMode = data["carXOutcomeMode"] as? String ?: prevConfig.carXOutcomeMode,

                        bichoPlayerWins = data["bichoPlayerWins"] as? Boolean ?: prevConfig.bichoPlayerWins,
                        bichoOutcomeMode = data["bichoOutcomeMode"] as? String ?: prevConfig.bichoOutcomeMode,
                        bichoForcedAnimal = (data["bichoForcedAnimal"] as? Number)?.toInt() ?: prevConfig.bichoForcedAnimal,

                        rollxSmartPlayerWins = data["rollxSmartPlayerWins"] as? Boolean ?: prevConfig.rollxSmartPlayerWins,
                        rollxSmartOutcomeMode = data["rollxSmartOutcomeMode"] as? String ?: prevConfig.rollxSmartOutcomeMode,

                        tripleChancePlayerWins = data["tripleChancePlayerWins"] as? Boolean ?: prevConfig.tripleChancePlayerWins,
                        tripleChanceOutcomeMode = data["tripleChanceOutcomeMode"] as? String ?: prevConfig.tripleChanceOutcomeMode,
                        tripleChanceForcedCode = data["tripleChanceForcedCode"] as? String ?: prevConfig.tripleChanceForcedCode,

                        miniRoulettePlayerWins = data["miniRoulettePlayerWins"] as? Boolean ?: prevConfig.miniRoulettePlayerWins,
                        miniRouletteOutcomeMode = data["miniRouletteOutcomeMode"] as? String ?: prevConfig.miniRouletteOutcomeMode,
                        miniRouletteForcedNumber = (data["miniRouletteForcedNumber"] as? Number)?.toInt() ?: prevConfig.miniRouletteForcedNumber,

                        fishPrawnCrabPlayerWins = data["fishPrawnCrabPlayerWins"] as? Boolean ?: prevConfig.fishPrawnCrabPlayerWins,
                        fishPrawnCrabOutcomeMode = data["fishPrawnCrabOutcomeMode"] as? String ?: prevConfig.fishPrawnCrabOutcomeMode,

                        pokerRoulettePlayerWins = data["pokerRoulettePlayerWins"] as? Boolean ?: prevConfig.pokerRoulettePlayerWins,
                        pokerRouletteOutcomeMode = data["pokerRouletteOutcomeMode"] as? String ?: prevConfig.pokerRouletteOutcomeMode,

                        royalRummyPlayerWins = data["royalRummyPlayerWins"] as? Boolean ?: prevConfig.royalRummyPlayerWins,
                        royalRummyOutcomeMode = data["royalRummyOutcomeMode"] as? String ?: prevConfig.royalRummyOutcomeMode,
                        poolChampsPlayerWins = data["poolChampsPlayerWins"] as? Boolean ?: prevConfig.poolChampsPlayerWins,
                        poolChampsOutcomeMode = data["poolChampsOutcomeMode"] as? String ?: prevConfig.poolChampsOutcomeMode,
                        snakesNumbersPlayerWins = data["snakesNumbersPlayerWins"] as? Boolean ?: prevConfig.snakesNumbersPlayerWins,
                        snakesNumbersOutcomeMode = data["snakesNumbersOutcomeMode"] as? String ?: prevConfig.snakesNumbersOutcomeMode,
                        bingoSkillPlayerWins = data["bingoSkillPlayerWins"] as? Boolean ?: prevConfig.bingoSkillPlayerWins,
                        bingoSkillOutcomeMode = data["bingoSkillOutcomeMode"] as? String ?: prevConfig.bingoSkillOutcomeMode,
                        carromPlayerWins = data["carromPlayerWins"] as? Boolean ?: prevConfig.carromPlayerWins,
                        carromOutcomeMode = data["carromOutcomeMode"] as? String ?: prevConfig.carromOutcomeMode,
                        fruitDartPlayerWins = data["fruitDartPlayerWins"] as? Boolean ?: prevConfig.fruitDartPlayerWins,
                        fruitDartOutcomeMode = data["fruitDartOutcomeMode"] as? String ?: prevConfig.fruitDartOutcomeMode,
                        speedChessPlayerWins = data["speedChessPlayerWins"] as? Boolean ?: prevConfig.speedChessPlayerWins,
                        speedChessOutcomeMode = data["speedChessOutcomeMode"] as? String ?: prevConfig.speedChessOutcomeMode,
                        fruitChopPlayerWins = data["fruitChopPlayerWins"] as? Boolean ?: prevConfig.fruitChopPlayerWins,
                        fruitChopOutcomeMode = data["fruitChopOutcomeMode"] as? String ?: prevConfig.fruitChopOutcomeMode,
                        blockPuzzlePlayerWins = data["blockPuzzlePlayerWins"] as? Boolean ?: prevConfig.blockPuzzlePlayerWins,
                        blockPuzzleOutcomeMode = data["blockPuzzleOutcomeMode"] as? String ?: prevConfig.blockPuzzleOutcomeMode,
                        surferSharkPlayerWins = data["surferSharkPlayerWins"] as? Boolean ?: prevConfig.surferSharkPlayerWins,
                        surferSharkOutcomeMode = data["surferSharkOutcomeMode"] as? String ?: prevConfig.surferSharkOutcomeMode,

                        otpBackendProxyUrl = if (data.containsKey("otpBackendProxyUrl")) {
                            (data["otpBackendProxyUrl"] as? String).orEmpty().trim()
                                .takeIf { it.isBlank() || SecurityCryptoHelper.isSafeHttpsUrl(it) }
                                ?: prevConfig.otpBackendProxyUrl
                        } else {
                            prevConfig.otpBackendProxyUrl
                        },
                        isGmailAlertEnabled = data["isGmailAlertEnabled"] as? Boolean ?: prevConfig.isGmailAlertEnabled,
                        isGmailOtpEnabled = data["isGmailOtpEnabled"] as? Boolean ?: prevConfig.isGmailOtpEnabled,
                        requireGmailOtpOnLogin = data["requireGmailOtpOnLogin"] as? Boolean ?: prevConfig.requireGmailOtpOnLogin,
                        adminAlertGmail = run {
                            val cloudGmail = (data["adminAlertGmail"] as? String)?.trim().orEmpty()
                            if (cloudGmail.equals("shribhagwanv5@gmail.com", ignoreCase = true) &&
                                !prefs.getBoolean("synced_techboy8416_cloud", false)
                            ) {
                                prefs.edit()
                                    .putBoolean("synced_techboy8416_cloud", true)
                                    .putString("admin_alert_gmail", "techboy8416@gmail.com")
                                    .apply()
                                fs.collection("system").document("adminConfig")
                                    .set(hashMapOf("adminAlertGmail" to "techboy8416@gmail.com"), SetOptions.merge())
                                "techboy8416@gmail.com"
                            } else {
                                cloudGmail.takeIf { it.isNotBlank() } ?: prevConfig.adminAlertGmail
                            }
                        },
                        sendGmailToPlayer = data["sendGmailToPlayer"] as? Boolean ?: prevConfig.sendGmailToPlayer,
                        sendGmailToAdmin = data["sendGmailToAdmin"] as? Boolean ?: prevConfig.sendGmailToAdmin,
                        gmailWebhookUrl = if (data.containsKey("gmailWebhookUrl")) {
                            (data["gmailWebhookUrl"] as? String).orEmpty().trim()
                                .takeIf { it.isBlank() || SecurityCryptoHelper.isSafeHttpsUrl(it) }
                                ?: prevConfig.gmailWebhookUrl
                        } else {
                            prevConfig.gmailWebhookUrl
                        },
                        gmailOtpConfig = prevConfig.gmailOtpConfig.copy(
                            provider = (data["gmailOtpProvider"] as? String)?.takeIf { it.isNotBlank() }
                                ?: prevConfig.gmailOtpProvider,
                            otpLength = (data["gmailOtpLength"] as? Number)?.toInt()?.let { if (it == 4) 4 else 6 }
                                ?: prevConfig.gmailOtpLength,
                            expiryMinutes = (data["gmailOtpExpiryMinutes"] as? Number)?.toInt()?.coerceIn(1, 30)
                                ?: prevConfig.gmailOtpExpiryMinutes,
                            smtpHost = (data["gmailSmtpHost"] as? String)?.takeIf { it.isNotBlank() }
                                ?: prevConfig.gmailSmtpHost,
                            smtpPort = (data["gmailSmtpPort"] as? Number)?.toInt()?.let { if (it == 587) 587 else 465 }
                                ?: prevConfig.gmailSmtpPort,
                            smtpEmail = if (data.containsKey("gmailSmtpEmail")) {
                                (data["gmailSmtpEmail"] as? String).orEmpty().trim().ifBlank { DEFAULT_ADMIN_ALERT_GMAIL }
                            } else {
                                prevConfig.gmailSmtpEmail.ifBlank { DEFAULT_ADMIN_ALERT_GMAIL }
                            },
                            emailApiService = (data["emailApiService"] as? String)?.takeIf { it.isNotBlank() }
                                ?: prevConfig.emailApiService,
                            emailApiSenderEmail = if (data.containsKey("emailApiSenderEmail")) {
                                (data["emailApiSenderEmail"] as? String).orEmpty().trim().ifBlank { DEFAULT_ADMIN_ALERT_GMAIL }
                            } else {
                                prevConfig.emailApiSenderEmail.ifBlank { DEFAULT_ADMIN_ALERT_GMAIL }
                            },
                            emailApiDomain = if (data.containsKey("emailApiDomain")) {
                                (data["emailApiDomain"] as? String).orEmpty().trim()
                            } else {
                                prevConfig.emailApiDomain
                            }
                        ),

                        isWhatsAppOtpEnabled = data["isWhatsAppOtpEnabled"] as? Boolean ?: prevConfig.isWhatsAppOtpEnabled,
                        requireWhatsAppOtpOnLogin = data["requireWhatsAppOtpOnLogin"] as? Boolean ?: prevConfig.requireWhatsAppOtpOnLogin,
                        requireWhatsAppOtpOnSignup = data["requireWhatsAppOtpOnSignup"] as? Boolean ?: prevConfig.requireWhatsAppOtpOnSignup,
                        adminWhatsAppNumber = data["adminWhatsAppNumber"] as? String ?: prevConfig.adminWhatsAppNumber,

                        isCryptoMiningEnabled = data["isCryptoMiningEnabled"] as? Boolean ?: prevConfig.isCryptoMiningEnabled,
                        cryptoMonthlyReturnPct = (data["cryptoMonthlyReturnPct"] as? Number)?.toDouble() ?: prevConfig.cryptoMonthlyReturnPct,
                        withdrawalGstPercent = (data["withdrawalGstPercent"] as? Number)?.toDouble() ?: prevConfig.withdrawalGstPercent,
                        enabledCryptoCoins = (data["enabledCryptoCoins"] as? List<*>)?.mapNotNull { (it as? String)?.trim()?.uppercase() }
                            ?.takeIf { it.isNotEmpty() } ?: prevConfig.enabledCryptoCoins,
                        isLiveMiningVideoEnabled = data["isLiveMiningVideoEnabled"] as? Boolean ?: prevConfig.isLiveMiningVideoEnabled,
                        btcLiveStreamUrl = (data["btcLiveStreamUrl"] as? String)?.takeIf { it.isNotBlank() } ?: prevConfig.btcLiveStreamUrl,
                        btcMiningApyPct = (data["btcMiningApyPct"] as? Number)?.toDouble() ?: prevConfig.btcMiningApyPct,
                        btcHashrateMultiplier = (data["btcHashrateMultiplier"] as? Number)?.toDouble() ?: prevConfig.btcHashrateMultiplier,
                        btcPoolDifficultyLabel = (data["btcPoolDifficultyLabel"] as? String)?.takeIf { it.isNotBlank() } ?: prevConfig.btcPoolDifficultyLabel,
                        customMiningPlans = if (data.containsKey("customMiningPlansJson")) {
                            val rawPlansJson = data["customMiningPlansJson"] as? String
                            if (rawPlansJson.isNullOrBlank()) emptyList()
                            else DashboardPlanCatalog.deserializePlans(rawPlansJson)
                        } else {
                            prevConfig.customMiningPlans
                        },
                        isENachMandateEnabled = data["isENachMandateEnabled"] as? Boolean ?: prevConfig.isENachMandateEnabled,
                        requireManualENachApproval = data["requireManualENachApproval"] as? Boolean ?: prevConfig.requireManualENachApproval,
                        cricketMatches = if (data.containsKey("cricketMatchesJson")) {
                            val rawCricJson = data["cricketMatchesJson"] as? String
                            AdminCricketMatchCodec.deserialize(rawCricJson) ?: emptyList()
                        } else {
                            prevConfig.cricketMatches
                        },
                        disabledFiftyGameIds = if (data.containsKey("disabledFiftyGameIds")) {
                            (data["disabledFiftyGameIds"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                        } else {
                            prevConfig.disabledFiftyGameIds
                        },
                        rtpAndRiskConfig = prevConfig.rtpAndRiskConfig.copy(
                            globalRtpPercent = (data["rtpGlobalPercent"] as? Number)?.toDouble()?.coerceIn(70.0, 99.0)
                                ?: prevConfig.rtpAndRiskConfig.globalRtpPercent,
                            aviatorRtpPercent = (data["rtpAviatorPercent"] as? Number)?.toDouble()?.coerceIn(70.0, 99.0)
                                ?: prevConfig.rtpAndRiskConfig.aviatorRtpPercent,
                            colorParityRtpPercent = (data["rtpColorParityPercent"] as? Number)?.toDouble()?.coerceIn(70.0, 99.0)
                                ?: prevConfig.rtpAndRiskConfig.colorParityRtpPercent,
                            slotsRtpPercent = (data["rtpSlotsPercent"] as? Number)?.toDouble()?.coerceIn(70.0, 99.0)
                                ?: prevConfig.rtpAndRiskConfig.slotsRtpPercent,
                            liveCasinoRtpPercent = (data["rtpLiveCasinoPercent"] as? Number)?.toDouble()?.coerceIn(70.0, 99.0)
                                ?: prevConfig.rtpAndRiskConfig.liveCasinoRtpPercent,
                            crashMaxMultiplier = (data["crashMaxMultiplier"] as? Number)?.toDouble()?.coerceIn(2.0, 10_000.0)
                                ?: prevConfig.rtpAndRiskConfig.crashMaxMultiplier,
                            crashAlgorithmMode = (data["crashAlgorithmMode"] as? String)?.takeIf { it.isNotBlank() }
                                ?: prevConfig.rtpAndRiskConfig.crashAlgorithmMode,
                            highWithdrawalAlertAmount = (data["riskHighWithdrawalAlertAmount"] as? Number)?.toDouble()?.coerceAtLeast(100.0)
                                ?: prevConfig.rtpAndRiskConfig.highWithdrawalAlertAmount,
                            highDepositAlertAmount = (data["riskHighDepositAlertAmount"] as? Number)?.toDouble()?.coerceAtLeast(100.0)
                                ?: prevConfig.rtpAndRiskConfig.highDepositAlertAmount,
                            abnormalWinRatioThreshold = (data["riskAbnormalWinRatioThreshold"] as? Number)?.toDouble()?.coerceIn(1.05, 5.0)
                                ?: prevConfig.rtpAndRiskConfig.abnormalWinRatioThreshold,
                            maxPendingWithdrawalsAlertCount = (data["riskMaxPendingWithdrawalsAlertCount"] as? Number)?.toInt()?.coerceIn(1, 100)
                                ?: prevConfig.rtpAndRiskConfig.maxPendingWithdrawalsAlertCount
                        ),
                        fiftyGamesOutcomeMode = (data["fiftyGamesOutcomeMode"] as? String)?.takeIf { it.isNotBlank() }
                            ?: prevConfig.fiftyGamesOutcomeMode,
                        nonAviatorMasterMode = (data["nonAviatorMasterMode"] as? String)?.takeIf { it.isNotBlank() }
                            ?: prevConfig.nonAviatorMasterMode
                    )

                    if (nextConfig != prevConfig) {
                        _adminConfig.value = nextConfig
                        saveAdminConfigGameControlsLocal(nextConfig)
                        val safeMasterHash = if (SecurityCryptoHelper.isHashedPin(nextConfig.masterPin)) {
                            nextConfig.masterPin
                        } else {
                            SecurityCryptoHelper.hashPin(nextConfig.masterPin)
                        }
                        prefs.edit()
                            .putString("master_pin_hash", safeMasterHash)
                            .remove("master_pin")
                            .putString("merchant_upi", merchantUpi)
                            .putString("merchant_upi_2", merchantUpi2)
                            .putString("merchant_upi_3", merchantUpi3)
                            .putBoolean("auto_rotate_upi_enabled", autoRotateUpi)
                            .putString("banner_title", bTitle)
                            .putString("banner_subtitle", bSubtitle)
                            .putString("banner_badge", bBadge)
                            .putString("banner_theme", bTheme)
                            .putString("banner_custom_img", bCustomImg)
                            .putString("home_banners_json", serializeHomeBanners(cloudHomeBanners))
                            .putString("admin_promo_codes_json", serializePromoCodes(cloudPromoCodes))
                            .putBoolean("crypto_mining_enabled", nextConfig.isCryptoMiningEnabled)
                            .putFloat("crypto_monthly_return_pct", nextConfig.cryptoMonthlyReturnPct.toFloat())
                            .putFloat("withdrawal_gst_percent", nextConfig.withdrawalGstPercent.toFloat())
                            .putString("crypto_enabled_coins", nextConfig.enabledCryptoCoins.joinToString(","))
                            .putBoolean("btc_live_mining_video_enabled", nextConfig.isLiveMiningVideoEnabled)
                            .putString("btc_live_stream_url", nextConfig.btcLiveStreamUrl)
                            .putFloat("btc_mining_apy_pct", nextConfig.btcMiningApyPct.toFloat())
                            .putFloat("btc_hashrate_multiplier", nextConfig.btcHashrateMultiplier.toFloat())
                            .putString("btc_pool_difficulty_label", nextConfig.btcPoolDifficultyLabel)
                            .putString("custom_mining_plans_json", DashboardPlanCatalog.serializePlans(nextConfig.customMiningPlans))
                            .putBoolean("enach_mandate_enabled", nextConfig.isENachMandateEnabled)
                            .putBoolean("enach_manual_approval", nextConfig.requireManualENachApproval)
                            .putString("cricket_matches_json", AdminCricketMatchCodec.serialize(nextConfig.cricketMatches))
                            .putString("otp_backend_proxy_url", nextConfig.otpBackendProxyUrl)
                            .putBoolean("gmail_alert_enabled", nextConfig.isGmailAlertEnabled)
                            .putBoolean("gmail_otp_enabled", nextConfig.isGmailOtpEnabled)
                            .putBoolean("gmail_otp_req_login", nextConfig.requireGmailOtpOnLogin)
                            .putString("admin_alert_gmail", nextConfig.adminAlertGmail)
                            .putBoolean("gmail_send_player", nextConfig.sendGmailToPlayer)
                            .putBoolean("gmail_send_admin", nextConfig.sendGmailToAdmin)
                            .putString("gmail_webhook_url", nextConfig.gmailWebhookUrl)
                            .putString("gmail_otp_provider", nextConfig.gmailOtpProvider)
                            .putInt("gmail_otp_length", nextConfig.gmailOtpLength)
                            .putInt("gmail_otp_expiry_minutes", nextConfig.gmailOtpExpiryMinutes)
                            .putString("gmail_smtp_host", nextConfig.gmailSmtpHost)
                            .putInt("gmail_smtp_port", nextConfig.gmailSmtpPort)
                            .putString("gmail_smtp_email", nextConfig.gmailSmtpEmail)
                            .putString("email_api_service", nextConfig.emailApiService)
                            .putString("email_api_sender_email", nextConfig.emailApiSenderEmail)
                            .putString("email_api_domain", nextConfig.emailApiDomain)
                            .putBoolean("wa_otp_enabled", nextConfig.isWhatsAppOtpEnabled)
                            .putBoolean("wa_otp_req_login", nextConfig.requireWhatsAppOtpOnLogin)
                            .putBoolean("wa_otp_req_signup", nextConfig.requireWhatsAppOtpOnSignup)
                            .putString("wa_admin_number", nextConfig.adminWhatsAppNumber)
                            .putFloat("rtp_global_pct", nextConfig.globalRtpPercent.toFloat())
                            .putFloat("rtp_aviator_pct", nextConfig.aviatorRtpPercent.toFloat())
                            .putFloat("rtp_color_parity_pct", nextConfig.colorParityRtpPercent.toFloat())
                            .putFloat("rtp_slots_pct", nextConfig.slotsRtpPercent.toFloat())
                            .putFloat("rtp_live_casino_pct", nextConfig.liveCasinoRtpPercent.toFloat())
                            .putFloat("crash_max_multiplier", nextConfig.crashMaxMultiplier.toFloat())
                            .putString("crash_algorithm_mode", nextConfig.crashAlgorithmMode)
                            .putFloat("risk_high_withdraw_alert", nextConfig.highWithdrawalAlertAmount.toFloat())
                            .putFloat("risk_high_deposit_alert", nextConfig.highDepositAlertAmount.toFloat())
                            .putFloat("risk_abnormal_win_ratio", nextConfig.abnormalWinRatioThreshold.toFloat())
                            .putInt("risk_max_pending_withdrawals", nextConfig.maxPendingWithdrawalsAlertCount)
                            .apply()

                        if (prevProvider != provider) {
                            syncActiveProviderToPublicFlows(provider)
                        }
                    }

                    // Real-Time Immediate Crash / High Flight Triggers from Admin Panel (Clock-skew safe)
                    val forceCrashTs = (data["forceCrashTimestamp"] as? Number)?.toLong() ?: 0L
                    val forceHighTs = (data["forceNextFlightHighTimestamp"] as? Number)?.toLong() ?: 0L
                    val shouldTreatCrashAsImmediateNew = !hasProcessedInitialAdminSnapshot &&
                        forceCrashTs != 0L &&
                        kotlin.math.abs(now - forceCrashTs) <= 5_000L &&
                        !snapshot.metadata.isFromCache
                    if (!hasProcessedInitialAdminSnapshot && !shouldTreatCrashAsImmediateNew) {
                        localLastObservedForceCrashTime = forceCrashTs
                        localLastObservedForceHighTime = forceHighTs
                        if (!snapshot.metadata.isFromCache || forceCrashTs > 0L || forceHighTs > 0L) {
                            hasProcessedInitialAdminSnapshot = true
                        }
                    } else {
                        hasProcessedInitialAdminSnapshot = true
                        if (forceCrashTs != 0L && forceCrashTs != localLastObservedForceCrashTime) {
                            localLastObservedForceCrashTime = forceCrashTs
                            if (!isAdminMonitorOnly) {
                                val crashProvId = (data["forceCrashProviderId"] as? String)?.trim().orEmpty()
                                val selectedProv = _adminConfig.value.selectedAviatorProvider
                                val baseTargets = if (crashProvId.isNotBlank()) {
                                    listOfNotNull(AviatorProvider.values().find { it.id == crashProvId })
                                        .ifEmpty { listOf(selectedProv) }
                                } else {
                                    AviatorProvider.values().toList()
                                }
                                val betActiveTargets = AviatorProvider.values().filter { p ->
                                    val prt = runtimeFor(p)
                                    prt.state == AviatorState.FLYING && (prt.activeBet1 != null || prt.activeBet2 != null)
                                }
                                val targetProviders = (baseTargets + betActiveTargets + listOf(selectedProv)).distinct()
                                synchronized(aviatorLock) {
                                    targetProviders.forEach { actProv ->
                                        val actRt = runtimeFor(actProv)
                                        actRt.forceCrashTriggered = true
                                        actRt.targetCrash = 1.01
                                        if (actProv == selectedProv) {
                                            forceCrashTriggered = true
                                            currentTargetCrashMultiplier = 1.01
                                        }
                                        if (actRt.state == AviatorState.FLYING) {
                                            val crashAt = actRt.multiplier.coerceAtLeast(1.01)
                                            finalizeAviatorCrash(
                                                provider = actProv,
                                                rt = actRt,
                                                crashedAtRaw = crashAt,
                                                isSelectedProvider = (actProv == selectedProv),
                                                canLeadCloud = true
                                            )
                                            publishProviderPublicState(actProv)
                                        }
                                    }
                                }
                            }
                        }
                        if (forceHighTs != 0L && forceHighTs != localLastObservedForceHighTime) {
                            localLastObservedForceHighTime = forceHighTs
                            synchronized(aviatorLock) {
                                val actRt = runtimeFor(_adminConfig.value.selectedAviatorProvider)
                                actRt.forceCrashTriggered = false
                                actRt.targetCrash = 18.0
                                forceCrashTriggered = false
                                currentTargetCrashMultiplier = 18.0
                                val patCount = _adminConfig.value.aviatorCrashPatternCount.coerceIn(1, 10)
                                aviator3Crash1HighCounter = patCount
                                _aviator3Crash1HighStep.value = patCount + 1
                            }
                        }
                    }

                    // Ensure live Admin targets (Fixed / Override / Fair / Bonus / Stealth / AutoKill) apply immediately
                    if (!isAdminMonitorOnly) {
                        val updatedCfg = _adminConfig.value
                        val selectedProv = updatedCfg.selectedAviatorProvider
                        synchronized(aviatorLock) {
                            AviatorProvider.values().forEach { prov ->
                                val prt = runtimeFor(prov)
                                if (prt.state == AviatorState.WAITING_BETS) {
                                    val fairTarget = ProvablyFairEngine.computeAviatorCrashMultiplier(
                                        serverSeed = prt.roundServerSeed,
                                        clientSeed = prt.roundClientSeed.ifBlank { _pfClientSeed.value },
                                        nonce = prt.roundNonce.coerceAtLeast(1L),
                                        providerId = prov.id
                                    )
                                    prt.targetCrash = resolveAdminPreFlightTarget(prov, fairTarget)
                                    if (prov == selectedProv) {
                                        currentTargetCrashMultiplier = prt.targetCrash
                                        _aviatorTargetCrashDisplay.value = prt.targetCrash
                                    }
                                } else if (prt.state == AviatorState.FLYING) {
                                    val provOverride = updatedCfg.providerCrashOverrides[prov.id]
                                    val desiredCeiling: Double? = when {
                                        provOverride != null -> round2(provOverride.coerceIn(1.01, 1000.0))
                                        updatedCfg.aviatorOutcomeMode == "PLAYER_WIN" || updatedCfg.crashMode == CrashControlMode.BONUS_BOOST ->
                                            prt.targetCrash.coerceAtLeast(10.0)
                                        updatedCfg.crashMode == CrashControlMode.RIGGED_FIXED ->
                                            round2(updatedCfg.fixedNextCrashValue.coerceIn(1.01, 1000.0))
                                        updatedCfg.autoKillPlayer && (prt.activeBet1 != null || prt.activeBet2 != null) ->
                                            1.05
                                        else -> null
                                    }
                                    if (desiredCeiling != null) {
                                        prt.targetCrash = desiredCeiling
                                        if (prov == selectedProv) {
                                            currentTargetCrashMultiplier = desiredCeiling
                                            _aviatorTargetCrashDisplay.value = desiredCeiling
                                        }
                                        if (prt.multiplier >= desiredCeiling) {
                                            prt.forceCrashTriggered = true
                                            finalizeAviatorCrash(
                                                provider = prov,
                                                rt = prt,
                                                crashedAtRaw = prt.multiplier.coerceAtLeast(1.01),
                                                isSelectedProvider = (prov == selectedProv),
                                                canLeadCloud = true
                                            )
                                            publishProviderPublicState(prov)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("GameRepo", "Error parsing adminConfig cloud snapshot: ${e.message}")
                }
    }

    fun isMiningTransaction(txn: TransactionRecord): Boolean {
        val idUpper = txn.id.uppercase(Locale.US)
        val methodUpper = txn.paymentMethod.uppercase(Locale.US)
        val remarksUpper = txn.remarks.uppercase(Locale.US)
        val nameUpper = txn.userName.uppercase(Locale.US)
        return idUpper.startsWith("MNG-") ||
            idUpper.startsWith("RIG-") ||
            idUpper.startsWith("CLM-") ||
            idUpper.startsWith("STL-") ||
            methodUpper.contains("ANGPT") ||
            methodUpper.contains("MINING") ||
            methodUpper.contains("BITCOIN RIG") ||
            methodUpper.contains("E-NACH") ||
            methodUpper.contains("CRYPTO PLAN") ||
            methodUpper.contains("CRYPTO ROI") ||
            methodUpper.contains("HOURLY AUTO-PROFIT") ||
            remarksUpper.contains("ANGPT") ||
            remarksUpper.contains("MINING PLAN") ||
            remarksUpper.contains("BITCOIN RIG") ||
            remarksUpper.contains("E-NACH") ||
            nameUpper.contains("ANGPT")
    }

    private fun filterTransactionsForMode(list: List<TransactionRecord>): List<TransactionRecord> {
        if (_isMiningOnlyMode.value) return list
        return list.filterNot { isMiningTransaction(it) }
    }

    private fun parseTransactionDoc(doc: DocumentSnapshot): TransactionRecord? {
        return try {
            val id = doc.id
            val userName = doc.getString("userName") ?: "Player"
            val userMobile = doc.getString("userMobile") ?: ""
            val typeStr = doc.getString("type")?.trim().orEmpty()
            val type = when {
                typeStr.isNotEmpty() -> try { TransactionType.valueOf(typeStr) } catch (_: Exception) { return null }
                id.startsWith("BET-", ignoreCase = true) -> TransactionType.GAME_BET
                id.startsWith("WIN-", ignoreCase = true) -> TransactionType.GAME_WIN
                id.startsWith("WDR-", ignoreCase = true) -> TransactionType.WITHDRAWAL
                id.startsWith("DEP-", ignoreCase = true) -> TransactionType.DEPOSIT
                else -> return null
            }
            val amount = doc.getDouble("amount") ?: 0.0
            val statusStr = doc.getString("status") ?: "PENDING"
            val status = try { TransactionStatus.valueOf(statusStr) } catch (_: Exception) { TransactionStatus.PENDING }
            val paymentMethod = doc.getString("paymentMethod") ?: "UPI"
            val utr = doc.getString("utrNumber") ?: ""
            val remarks = doc.getString("remarks") ?: ""
            val ts = doc.getLong("timestamp") ?: System.currentTimeMillis()
            val bankAcc = doc.getString("bankAccountNumber") ?: ""
            val bankIfsc = doc.getString("bankIfsc") ?: ""
            val bankHolder = doc.getString("bankHolderName") ?: ""
            val upiId = doc.getString("upiId") ?: ""
            val receiptImg = doc.getString("receiptImageBase64") ?: ""
            val gstChargeVal = (doc.get("gstCharge") as? Number)?.toDouble() ?: 0.0
            val netPayoutVal = (doc.get("netPayout") as? Number)?.toDouble() ?: 0.0
            val agentRemarkVal = doc.getString("agentRemark") ?: ""

            TransactionRecord(
                id = id,
                userName = userName,
                userMobile = userMobile,
                type = type,
                amount = amount,
                status = status,
                paymentMethod = paymentMethod,
                utrNumber = utr,
                remarks = remarks,
                timestamp = ts,
                bankAccountNumber = bankAcc,
                bankIfsc = bankIfsc,
                bankHolderName = bankHolder,
                upiId = upiId,
                receiptImageBase64 = receiptImg,
                gstCharge = gstChargeVal,
                netPayout = netPayoutVal,
                agentRemark = agentRemarkVal
            )
        } catch (_: Exception) {
            null
        }
    }

    fun refreshPendingDepositsFromServer() {
        val fs = firestore ?: return
        if (!isAdminMonitorOnly) return
        fs.collection("transactions")
            .whereEqualTo("type", TransactionType.DEPOSIT.name)
            .whereEqualTo("status", TransactionStatus.PENDING.name)
            .get(Source.SERVER)
            .addOnSuccessListener(cloudSyncExecutor) { snapshot ->
                if (snapshot == null) return@addOnSuccessListener
                _isCloudConnected.value = true
                val serverPending = snapshot.documents
                    .mapNotNull { parseTransactionDoc(it) }
                    .let { filterTransactionsForMode(it) }
                if (serverPending.isEmpty()) {
                    markAdminSyncEpoch()
                    return@addOnSuccessListener
                }
                val prevSnapshotMap = synchronized(txnRingtoneLock) {
                    knownTxnStatuses.toMap()
                }
                val existingById = _transactions.value.associateBy { it.id }.toMutableMap()
                var listChanged = false
                serverPending.forEach { pendingTxn ->
                    val prev = existingById[pendingTxn.id]
                    if (prev == null || prev != pendingTxn) {
                        existingById[pendingTxn.id] = pendingTxn
                        listChanged = true
                    }
                }
                if (listChanged) {
                    val mergedSorted = existingById.values.sortedByDescending { it.timestamp }
                    _transactions.value = mergedSorted
                    saveTransactionsLocal(mergedSorted)
                    markAdminSyncEpoch(force = true)
                }
                serverPending.forEach { pendingTxn ->
                    maybeEmitPaymentRingtoneForTxn(
                        txn = pendingTxn,
                        prevStatus = prevSnapshotMap[pendingTxn.id],
                        fromCloudSnapshot = true
                    )
                }
                markAdminSyncEpoch()
            }
            .addOnFailureListener(cloudSyncExecutor) { e ->
                Log.w("GameRepo", "refreshPendingDepositsFromServer failed: ${e.message}")
            }
    }

    private fun applyTransactionsSnapshot(docs: List<DocumentSnapshot>) {
        try {
            val cloudTxns = docs.mapNotNull { doc -> parseTransactionDoc(doc) }
            if (cloudTxns.isNotEmpty()) {
                val now = System.currentTimeMillis()
                val filtered = filterTransactionsForMode(cloudTxns)
                val cloudTxnsMerged = filtered.map { cloudTxn ->
                    val override = pendingLocalTxnOverrides[cloudTxn.id]
                    if (override != null) {
                        val (localOverride, savedAt) = override
                        val cloudMatches = cloudTxn.status == localOverride.status &&
                            cloudTxn.remarks == localOverride.remarks &&
                            cloudTxn.agentRemark == localOverride.agentRemark
                        if (cloudMatches || (now - savedAt) >= localSyncGuardWindowMs) {
                            pendingLocalTxnOverrides.remove(cloudTxn.id)
                            cloudTxn
                        } else {
                            localOverride
                        }
                    } else {
                        cloudTxn
                    }
                }
                val cloudIds = cloudTxnsMerged.mapTo(HashSet(cloudTxnsMerged.size * 2)) { it.id }
                val pendingLocal = _transactions.value.filter { local ->
                    local.id !in cloudIds && ((now - local.timestamp) <= 180_000L || local.timestamp > now)
                }
                val sorted = filterTransactionsForMode(pendingLocal + cloudTxnsMerged)
                    .distinctBy { it.id }
                    .sortedByDescending { it.timestamp }
                    .take(300)
                val prevSnapshotMap = synchronized(txnRingtoneLock) {
                    knownTxnStatuses.toMap()
                }
                val listChanged = sorted != _transactions.value
                if (listChanged) {
                    _transactions.value = sorted
                    saveTransactionsLocal(sorted)
                }
                sorted.forEach { cloudTxn ->
                    maybeEmitPaymentRingtoneForTxn(
                        txn = cloudTxn,
                        prevStatus = prevSnapshotMap[cloudTxn.id],
                        fromCloudSnapshot = true
                    )
                }
                markAdminSyncEpoch()

                // Enrich any existing user whose name fell back to a generic placeholder using historical transaction names
                val nameByMobile = sorted
                    .filter { it.userMobile.isNotBlank() && !isGenericPlaceholderUserName(it.userName) }
                    .groupBy { it.userMobile.filter { ch -> ch.isDigit() }.takeLast(10) }
                    .mapValues { (_, list) -> sanitizeUserName(list.first().userName) }
                if (nameByMobile.isNotEmpty()) {
                    var changed = false
                    val enriched = _allUsers.value.map { u ->
                        val normMob = u.mobileNumber.filter { ch -> ch.isDigit() }.takeLast(10)
                        val txnName = nameByMobile[normMob]
                        if (txnName != null && isGenericPlaceholderUserName(u.name) && !isGenericPlaceholderUserName(txnName)) {
                            changed = true
                            val fixed = u.copy(name = txnName)
                            saveUserLocal(fixed)
                            fixed
                        } else u
                    }
                    if (changed) {
                        _allUsers.value = enriched
                        val cur = _currentUser.value
                        if (cur != null) {
                            enriched.find { it.mobileNumber == cur.mobileNumber }?.let { _currentUser.value = it }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("GameRepo", "Error parsing transactions cloud snapshot: ${e.message}")
        }
    }

    private fun initCloudSync() {
        val fs = firestore
        if (fs == null) {
            _isCloudConnected.value = false
            _cloudSyncError.value = firestoreInitError ?: "Firebase Firestore connect nahi ho paya"
            return
        }

        // Reconcile Player App local balance with Firestore after MasterAdminActivity has a chance to set monitor mode
        scope.launch {
            delay(450L)
            if (!isAdminMonitorOnly) {
                reconcilePlayerBalanceWithCloud()
            }
        }

        // 1. Listen to global Admin Config in Firestore (Live controls across all phones)
        adminConfigListener = fs.collection("system").document("adminConfig")
            .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                if (error != null) {
                    Log.e("GameRepo", "adminConfigListener error: ${error.message}")
                    _cloudSyncError.value = error.localizedMessage ?: "Admin config cloud sync error"
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                applyAdminConfigSnapshot(snapshot)
            }

        // 2. Listen to recent Transactions in Firestore (bounded query prevents UI freeze on large ledgers)
        transactionsListener = fs.collection("transactions")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(300)
            .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                if (error != null) {
                    Log.e("GameRepo", "transactionsListener error: ${error.message}")
                    _cloudSyncError.value = error.localizedMessage ?: "Transactions cloud sync error"
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                _isCloudConnected.value = true
                _cloudSyncError.value = null
                applyTransactionsSnapshot(snapshot.documents)
            }

        // 3. Listen to all Users in Firestore for Admin & Cross-Device balance sync
        allUsersListener = fs.collection("users")
            .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                if (error != null) {
                    Log.e("GameRepo", "allUsersListener error: ${error.message}")
                    _cloudSyncError.value = error.localizedMessage ?: "Users cloud sync error"
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener

                val existingUsersByMobile = HashMap<String, User>(_allUsers.value.size * 2)
                _allUsers.value.forEach { existingUser ->
                    existingUsersByMobile[existingUser.mobileNumber] = existingUser
                    val norm = existingUser.mobileNumber.filter { ch -> ch.isDigit() }.takeLast(10)
                    if (norm.length == 10 && !existingUsersByMobile.containsKey(norm)) {
                        existingUsersByMobile[norm] = existingUser
                    }
                }
                val txnFallbackNamesByMobile = HashMap<String, String>()
                _transactions.value.forEach { txn ->
                    if (txn.userMobile.isNotBlank() && !isGenericPlaceholderUserName(txn.userName)) {
                        val norm = txn.userMobile.filter { ch -> ch.isDigit() }.takeLast(10)
                        val key = if (norm.length == 10) norm else txn.userMobile
                        if (!txnFallbackNamesByMobile.containsKey(key)) {
                            txnFallbackNamesByMobile[key] = txn.userName
                        }
                    }
                }
                val parsedCloudUsers = snapshot.documents.mapNotNull { doc ->
                    parseFirestoreUserDoc(doc, existingUsersByMobile, txnFallbackNamesByMobile)
                }

                // Do not let an empty cache snapshot falsely mark cloud live or wipe local users before server responds
                if (parsedCloudUsers.isEmpty() && snapshot.metadata.isFromCache) {
                    return@addSnapshotListener
                }

                _isCloudConnected.value = true
                _cloudSyncError.value = null
                _lastUsersSyncEpochMs.value = System.currentTimeMillis()

                val dummyMobiles = setOf("9876543210", "9823001122", "9711883344")
                val mergedMap = LinkedHashMap<String, User>()
                val docsByMobile = snapshot.documents.associateBy { doc ->
                    (readFirestoreString(doc, "mobileNumber")?.trim()?.takeIf { it.isNotBlank() } ?: doc.id.trim())
                }
                for (cloudUser in parsedCloudUsers) {
                    val mobile = cloudUser.mobileNumber
                    val localUser = existingUsersByMobile[mobile] ?: loadUserFromPrefs(mobile)
                    val resolvedCloudUser = if (
                        localUser != null &&
                        isGenericPlaceholderUserName(cloudUser.name) &&
                        !isGenericPlaceholderUserName(localUser.name)
                    ) {
                        cloudUser.copy(name = localUser.name)
                    } else {
                        cloudUser
                    }

                    if (!isAdminMonitorOnly && localUser != null) {
                        val doc = docsByMobile[mobile]
                        val cloudAdminAt = doc?.let { readFirestoreLong(it, "adminAdjustedAt") } ?: 0L
                        val cloudUpdatedAt = doc?.let { readFirestoreLong(it, "lastUpdatedAt") } ?: 0L
                        val localUpdatedAt = prefs.getLong("u_${mobile}_updated_at", 0L)
                        val lastAppliedAdminAt = prefs.getLong("u_${mobile}_applied_admin_at", 0L)
                        val hasUnappliedAdminAdjustment = cloudAdminAt > 0L &&
                            cloudAdminAt != lastAppliedAdminAt

                        val keepLocal = !hasUnappliedAdminAdjustment && (
                            (localUser.wallet.totalBalance > 0.0 &&
                                resolvedCloudUser.wallet.totalBalance == 0.0 &&
                                cloudAdminAt == 0L) ||
                            (localUpdatedAt > cloudUpdatedAt)
                        )
                        val mergedResolved = resolvedCloudUser.copy(
                            totalReferrals = maxOf(resolvedCloudUser.totalReferrals, localUser.totalReferrals),
                            referralEarnings = maxOf(resolvedCloudUser.referralEarnings, localUser.referralEarnings)
                        )
                        if (keepLocal) {
                            mergedMap[mobile] = localUser
                            if (!snapshot.metadata.isFromCache && localUser != resolvedCloudUser) {
                                syncUserToCloud(localUser)
                            }
                        } else {
                            mergedMap[mobile] = mergedResolved
                            if (!snapshot.metadata.isFromCache && mergedResolved.name != cloudUser.name) {
                                syncUserToCloud(mergedResolved)
                            }
                            if (hasUnappliedAdminAdjustment || cloudUpdatedAt > localUpdatedAt || mergedResolved != localUser) {
                                saveUserLocal(mergedResolved)
                                val ed = prefs.edit()
                                if (cloudUpdatedAt > localUpdatedAt) {
                                    ed.putLong("u_${mobile}_updated_at", cloudUpdatedAt)
                                }
                                if (hasUnappliedAdminAdjustment && _currentUser.value?.mobileNumber != mobile) {
                                    ed.putLong("u_${mobile}_applied_admin_at", cloudAdminAt)
                                }
                                ed.apply()
                            }
                        }
                    } else {
                        val doc = docsByMobile[mobile]
                        val cloudAdminAt = doc?.let { readFirestoreLong(it, "adminAdjustedAt") } ?: 0L
                        val nowMs = System.currentTimeMillis()
                        val pendingAdminWrite = pendingLocalAdminUserWrites[mobile]
                        val keepOptimisticAdminUser = pendingAdminWrite != null &&
                            (nowMs - pendingAdminWrite.second) < localSyncGuardWindowMs &&
                            cloudAdminAt < pendingAdminWrite.second
                        if (pendingAdminWrite != null && !keepOptimisticAdminUser) {
                            pendingLocalAdminUserWrites.remove(mobile)
                        }
                        if (keepOptimisticAdminUser) {
                            mergedMap[mobile] = pendingAdminWrite!!.first
                        } else {
                            mergedMap[mobile] = resolvedCloudUser
                            if (localUser != resolvedCloudUser) {
                                saveUserLocal(resolvedCloudUser)
                            }
                        }
                    }
                }

                // Preserve active Player user if not yet present in Firestore and push immediately
                val cur = _currentUser.value
                if (!isAdminMonitorOnly && cur != null && cur.mobileNumber.isNotBlank() && !mergedMap.containsKey(cur.mobileNumber)) {
                    mergedMap[cur.mobileNumber] = cur
                    if (!snapshot.metadata.isFromCache) {
                        syncUserToCloud(cur)
                    }
                }

                // Preserve registered non-dummy local users missing from Firestore snapshot
                if (!snapshot.metadata.isFromCache) {
                    _allUsers.value.forEach { localU ->
                        if (localU.mobileNumber.isNotBlank() && !mergedMap.containsKey(localU.mobileNumber)) {
                            if (localU.mobileNumber !in dummyMobiles || localU.wallet.totalBalance > 0.0) {
                                mergedMap[localU.mobileNumber] = localU
                                if (!isAdminMonitorOnly) {
                                    syncUserToCloud(localU)
                                }
                            }
                        }
                    }
                }

                if (mergedMap.isNotEmpty()) {
                    val sortedUsers = sortUsersForDisplay(mergedMap.values.toList())
                    if (sortedUsers != _allUsers.value) {
                        _allUsers.value = sortedUsers
                    }
                    if (isAdminMonitorOnly && !snapshot.metadata.isFromCache) {
                        sortedUsers.forEach { u ->
                            if (!u.isInBackground &&
                                u.waitingStartedAtMs > 0L &&
                                u.currentScreenLabel.isNotBlank() &&
                                !u.currentScreenLabel.equals("Home", ignoreCase = true)
                            ) {
                                maybeEmitPlayerGameAlert(
                                    userId = u.id,
                                    userName = u.name,
                                    userMobile = u.mobileNumber,
                                    gameName = u.currentScreenLabel,
                                    walletMrp = u.wallet.totalBalance,
                                    activityTimestampMs = u.waitingStartedAtMs,
                                    alertType = "ENTERED_GAME",
                                    fromCloudSnapshot = true
                                )
                            }
                        }
                    }
                    if (!isAdminMonitorOnly && cur != null) {
                        val updatedCur = sortedUsers.find { it.mobileNumber == cur.mobileNumber || it.id == cur.id }
                        if (updatedCur != null) {
                            if (updatedCur.copy(lastActiveAtMs = cur.lastActiveAtMs) != cur) {
                                _currentUser.value = updatedCur
                            }
                            val doc = docsByMobile[updatedCur.mobileNumber]
                            val cloudAdminAt = doc?.let { readFirestoreLong(it, "adminAdjustedAt") } ?: 0L
                            if (cloudAdminAt > 0L) {
                                prefs.edit().putLong("u_${updatedCur.mobileNumber}_applied_admin_at", cloudAdminAt).apply()
                            }
                        }
                    }
                }
            }

        // 4. Listen to recent support_chats in Firestore for Admin and Players
        supportChatListener = fs.collection("support_chats")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                try {
                    val cloudMsgs = snapshot.documents.mapNotNull { doc ->
                        val id = doc.id
                        val userId = doc.getString("userId") ?: ""
                        val userName = doc.getString("userName") ?: "Player"
                        val userMobile = doc.getString("userMobile") ?: ""
                        val sender = doc.getString("sender") ?: "user"
                        if (sender == "bot" || id.startsWith("BOT-")) return@mapNotNull null
                        val text = doc.getString("text") ?: ""
                        val attachTypeStr = doc.getString("attachmentType") ?: "NONE"
                        val attachType = try { ChatAttachmentType.valueOf(attachTypeStr) } catch (_: Exception) { ChatAttachmentType.NONE }
                        val attachUri = doc.getString("attachmentUri") ?: ""
                        val attachFileName = doc.getString("attachmentFileName") ?: ""
                        val attachMimeType = doc.getString("attachmentMimeType") ?: ""
                        val category = doc.getString("category") ?: SupportChatCategory.OTHER.key
                        val agentName = doc.getString("agentName") ?: ""
                        val ts = doc.getLong("timestamp") ?: System.currentTimeMillis()

                        SupportChatMessage(
                            id = id,
                            userId = userId,
                            userName = userName,
                            userMobile = userMobile,
                            sender = sender,
                            text = text,
                            category = category,
                            agentName = agentName,
                            attachmentType = attachType,
                            attachmentUri = attachUri,
                            attachmentFileName = attachFileName,
                            attachmentMimeType = attachMimeType,
                            timestamp = ts
                        )
                    }
                    if (cloudMsgs.isNotEmpty()) {
                        val sorted = cloudMsgs.sortedBy { it.timestamp }
                        _supportMessages.value = sorted
                        val newest = sorted.last()
                        if (hasLoadedInitialSupportChats && newest.id != lastSupportChatNotifiedId) {
                            lastSupportChatNotifiedId = newest.id
                            val currentMob = _currentUser.value?.mobileNumber?.takeLast(10).orEmpty()
                            val shouldRing = if (isAdminMonitorOnly) {
                                newest.sender == "user"
                            } else {
                                newest.sender == "admin" &&
                                    currentMob.isNotBlank() &&
                                    newest.userMobile.takeLast(10) == currentMob
                            }
                            if (shouldRing) {
                                com.example.util.SupportMessageAlert.playOneSecondNotification(context)
                            }
                        } else if (!hasLoadedInitialSupportChats) {
                            lastSupportChatNotifiedId = newest.id
                            hasLoadedInitialSupportChats = true
                        }
                    } else {
                        hasLoadedInitialSupportChats = true
                    }
                } catch (e: Exception) {
                    Log.e("GameRepo", "Error parsing support chats: ${e.message}")
                }
            }

        // 4a. Listen to live support call sessions & Do Not Disturb (DND) settings
        supportCallSettingsListener = fs.collection("support_call_settings")
            .document("global")
            .addSnapshotListener(cloudSyncExecutor) { doc, error ->
                if (error != null) {
                    Log.e("GameRepo", "support_call_settings listener failed: ${error.message}")
                    return@addSnapshotListener
                }
                if (doc == null || !doc.exists()) return@addSnapshotListener
                try {
                    val dnd = doc.getBoolean("doNotDisturb") ?: false
                    val msg = doc.getString("dndMessage")?.takeIf { it.isNotBlank() }
                        ?: SupportCallSettings().dndMessage
                    val updatedAt = doc.getLong("updatedAt") ?: 0L
                    val updatedBy = doc.getString("updatedBy") ?: "Admin"
                    _supportCallSettings.value = SupportCallSettings(
                        doNotDisturb = dnd,
                        dndMessage = msg,
                        updatedAt = updatedAt,
                        updatedBy = updatedBy
                    )
                    prefs.edit()
                        .putBoolean("support_calls_dnd_enabled", dnd)
                        .putLong("support_calls_dnd_updated_at", updatedAt)
                        .apply()
                } catch (e: Exception) {
                    Log.e("GameRepo", "Error parsing support call settings: ${e.message}")
                }
            }

        supportCallsListener = fs.collection("support_calls")
            .orderBy("updatedAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                if (error != null) {
                    Log.e("GameRepo", "support_calls listener failed: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                try {
                    val calls = snapshot.documents.mapNotNull { doc ->
                        val statusStr = doc.getString("status") ?: SupportCallStatus.ENDED.name
                        val status = try {
                            SupportCallStatus.valueOf(statusStr)
                        } catch (_: Exception) {
                            SupportCallStatus.ENDED
                        }
                        SupportCallSession(
                            id = doc.id,
                            userMobile = doc.getString("userMobile") ?: "",
                            userName = doc.getString("userName") ?: "Player",
                            agentName = doc.getString("agentName") ?: SupportChatCatalog.agentNames.first(),
                            category = doc.getString("category") ?: SupportChatCategory.OTHER.key,
                            status = status,
                            initiatedBy = doc.getString("initiatedBy") ?: "player",
                            createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                            updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis(),
                            answeredAt = doc.getLong("answeredAt") ?: 0L,
                            endedAt = doc.getLong("endedAt") ?: 0L,
                            note = doc.getString("note") ?: ""
                        )
                    }
                    _supportCalls.value = calls
                } catch (e: Exception) {
                    Log.e("GameRepo", "Error parsing support calls: ${e.message}")
                }
            }

        // 4b & 4c. Attach Mining & e-NACH Firestore listeners only when running in Mining mode
        if (_isMiningOnlyMode.value) {
            attachMiningCloudListeners(fs)
        }

        // 4d. Listen to live Mobile Recharge requests across Player & Admin Panel
        attachMobileRechargeCloudListener(fs)

        // 5. Listen to live player Aviator, Cricket Match & all games bets in Firestore (Strictly fresh real bets only)
        aviatorBetsListener = fs.collection("aviatorBets")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(80)
            .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                try {
                    val now = System.currentTimeMillis()
                    val maxLiveAgeMs = 90_000L
                    val remoteCricketBets = mutableListOf<CricketMatchBetRecord>()
                    val remoteBets = snapshot.documents.mapNotNull { doc ->
                        val bId = doc.getString("betId") ?: doc.id
                        val uName = doc.getString("userName") ?: "Player"
                        val uMobile = doc.getString("userMobile") ?: ""
                        val isTestArtifact = bId.startsWith("TEST_") ||
                            uName.contains("Rahul Verma", ignoreCase = true) ||
                            uName.contains("टेस्ट") ||
                            uName.contains("Parity Tester", ignoreCase = true) ||
                            uMobile == "9876502233" ||
                            uMobile == "0000000000"
                        if (isTestArtifact) {
                            if (!snapshot.metadata.isFromCache) {
                                doc.reference.delete()
                            }
                            return@mapNotNull null
                        }
                        val uId = doc.getString("userId") ?: ""
                        val amt = (doc.get("amount") as? Number)?.toDouble() ?: 0.0
                        val ts = (doc.get("timestamp") as? Number)?.toLong() ?: now

                        if (bId.startsWith("CRIC_M_") || doc.getBoolean("isCricketMatchBet") == true) {
                            val mId = doc.getString("matchId") ?: ""
                            val mTitle = doc.getString("matchTitle") ?: "Cricket Match"
                            val optId = doc.getString("marketId") ?: ""
                            val optLabel = doc.getString("marketLabel") ?: "Match Option"
                            val odds = (doc.get("odds") as? Number)?.toDouble() ?: 1.90
                            val potWin = (doc.get("potentialWin") as? Number)?.toDouble() ?: round2(amt * odds)
                            val cStatus = doc.getString("status") ?: "OPEN"
                            val cPayout = (doc.get("payout") as? Number)?.toDouble() ?: 0.0
                            val wMrp = (doc.get("userWalletMrp") as? Number)?.toDouble() ?: 0.0
                            val rec = CricketMatchBetRecord(
                                betId = bId,
                                matchId = mId,
                                matchTitle = mTitle,
                                marketId = optId,
                                marketLabel = optLabel,
                                odds = odds,
                                amount = amt,
                                potentialWin = potWin,
                                userId = uId,
                                userName = uName,
                                userMobile = uMobile,
                                status = cStatus,
                                payout = cPayout,
                                timestamp = ts
                            )
                            remoteCricketBets.add(rec)
                            if (isAdminMonitorOnly && !snapshot.metadata.isFromCache && cStatus == "OPEN") {
                                maybeEmitPlayerGameAlert(
                                    userId = uId,
                                    userName = uName,
                                    userMobile = uMobile,
                                    gameName = "🏏 $mTitle ($optLabel)",
                                    walletMrp = wMrp,
                                    activityTimestampMs = ts,
                                    alertType = "PLACED_BET",
                                    amount = amt,
                                    fromCloudSnapshot = true
                                )
                            }
                            return@mapNotNull null
                        }

                        val mult = (doc.get("cashedOutMultiplier") as? Number)?.toDouble()
                        val winAmt = (doc.get("winAmount") as? Number)?.toDouble() ?: 0.0
                        val rawStatus = doc.getString("status") ?: "ACTIVE"
                        val isExpiredLive = (rawStatus == "ACTIVE" || rawStatus == "QUEUED") && (now - ts) > maxLiveAgeMs
                        val st = if (isExpiredLive) {
                            if (!snapshot.metadata.isFromCache) {
                                doc.reference.update(mapOf("status" to "CRASHED"))
                            }
                            "CRASHED"
                        } else {
                            rawStatus
                        }
                        val isReal = doc.getBoolean("isRealPlayer") ?: (doc.get("isRealPlayer") as? Boolean ?: true)
                        val gName = doc.getString("gameName") ?: "✈️ Spribe Aviator"
                        val bDet = doc.getString("betDetails") ?: "Live Bet"
                        val autoCo = (doc.get("autoCashoutTarget") as? Number)?.toDouble()
                        val rndId = doc.getString("roundId") ?: ""
                        val wMrp = (doc.get("userWalletMrp") as? Number)?.toDouble() ?: 0.0

                        if (isAdminMonitorOnly && !snapshot.metadata.isFromCache && isReal && (st == "ACTIVE" || st == "QUEUED")) {
                            maybeEmitPlayerGameAlert(
                                userId = uId,
                                userName = uName,
                                userMobile = uMobile,
                                gameName = gName,
                                walletMrp = wMrp,
                                activityTimestampMs = ts,
                                alertType = "PLACED_BET",
                                amount = amt,
                                fromCloudSnapshot = true
                            )
                        }

                        AviatorLiveBetRecord(
                            betId = bId,
                            userId = uId,
                            userName = uName,
                            userMobile = uMobile,
                            amount = amt,
                            cashedOutMultiplier = mult,
                            winAmount = winAmt,
                            status = st,
                            timestamp = ts,
                            isRealPlayer = isReal,
                            gameName = gName,
                            betDetails = bDet,
                            autoCashoutTarget = autoCo,
                            roundId = rndId,
                            userWalletMrp = wMrp
                        )
                    }.filter {
                        it.isRealPlayer && (
                            ((it.status == "ACTIVE" || it.status == "QUEUED") && (now - it.timestamp) <= maxLiveAgeMs) ||
                                (now - it.timestamp) < 3600000L
                            )
                    }

                    val remoteCricketIds = remoteCricketBets.map { it.betId }.toSet()
                    val pendingLocalCricket = _cricketMatchBets.value.filter {
                        it.betId !in remoteCricketIds && (now - it.timestamp) < 12_000L
                    }
                    _cricketMatchBets.value = (pendingLocalCricket + remoteCricketBets)
                        .distinctBy { it.betId }
                        .sortedByDescending { it.timestamp }
                        .take(100)

                    val remoteIds = remoteBets.map { it.betId }.toSet()
                    val activeLocalIds = providerRuntimes.values.flatMap { rt ->
                        listOfNotNull(rt.activeBet1Id, rt.activeBet2Id, rt.queuedBet1Id, rt.queuedBet2Id)
                    }.toSet()
                    val pendingLocal = _liveAviatorBets.value.filter { local ->
                        local.isRealPlayer &&
                            local.betId !in remoteIds &&
                            (
                                local.betId in activeLocalIds ||
                                    ((local.status == "ACTIVE" || local.status == "QUEUED") && (now - local.timestamp) < 12000L)
                                )
                    }
                    _liveAviatorBets.value = (pendingLocal + remoteBets)
                        .distinctBy { it.betId }
                        .sortedWith(
                            compareByDescending<AviatorLiveBetRecord> {
                                when (it.status) {
                                    "ACTIVE" -> 2
                                    "QUEUED" -> 1
                                    else -> 0
                                }
                            }.thenByDescending { it.timestamp }
                        )
                        .take(50)
                } catch (e: Exception) {
                    Log.e("GameRepo", "Error parsing aviatorBets: ${e.message}")
                }
            }

        // 6. Listen to Aviator Crash Results from Database partitioned per AviatorProvider
        aviatorHistoryListener = fs.collection("aviator_history")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(75)
            .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                try {
                    val grouped = mutableMapOf<AviatorProvider, MutableList<Pair<AviatorHistoryItem, Long>>>()
                    snapshot.documents.forEach { doc ->
                        val mult = doc.getDouble("multiplier") ?: return@forEach
                        val isHot = doc.getBoolean("isHot") ?: (mult >= 2.0)
                        val ts = doc.getLong("timestamp") ?: 0L
                        val pId = doc.getString("providerId") ?: "spribe"
                        val hash = doc.getString("serverSeedHash") ?: ""
                        val seed = doc.getString("revealedServerSeed") ?: ""
                        val cSeed = doc.getString("clientSeed") ?: ""
                        val nonce = (doc.get("nonce") as? Number)?.toLong() ?: 0L
                        val prov = AviatorProvider.values().find { it.id == pId } ?: AviatorProvider.SPRIBE
                        grouped.getOrPut(prov) { mutableListOf() }
                            .add(
                                AviatorHistoryItem(
                                    multiplier = mult,
                                    isHot = isHot,
                                    serverSeedHash = hash,
                                    revealedServerSeed = seed,
                                    clientSeed = cSeed,
                                    nonce = nonce,
                                    providerId = pId,
                                    timestamp = ts
                                ) to ts
                            )
                    }
                    if (grouped.isNotEmpty()) {
                        val nextMap = _providerCrashHistories.value.toMutableMap()
                        grouped.forEach { (prov, list) ->
                            val sorted = list.sortedByDescending { it.second }.map { it.first }.take(15)
                            if (sorted.isNotEmpty()) {
                                nextMap[prov] = sorted
                            }
                        }
                        _providerCrashHistories.value = nextMap
                        val activeProv = _adminConfig.value.selectedAviatorProvider
                        _crashHistory.value = nextMap[activeProv] ?: defaultCrashHistoryFor(activeProv)
                    }
                } catch (e: Exception) {
                    Log.e("GameRepo", "Error parsing aviator history: ${e.message}")
                }
            }

        // 7. Cross-Device Real-Time Aviator Engine Synchronization (scoped by providerId)
        // Admin Monitor AND non-leader Player instances follow the authoritative active Player Game ID in lockstep.
        aviatorStateListener = fs.collection("games").document("aviator_state")
            .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                if (error != null) {
                    Log.e("GameRepo", "aviatorStateListener error: ${error.message}")
                    _cloudSyncError.value = error.localizedMessage ?: "Aviator sync error"
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) return@addSnapshotListener
                try {
                    val ownerDeviceId = snapshot.getString("ownerDeviceId") ?: snapshot.getString("updatedBy") ?: ""
                    val ownerUserId = snapshot.getString("ownerUserId") ?: ""
                    val ownerUserName = snapshot.getString("ownerUserName") ?: ""
                    val ownerWalletMrp = (snapshot.get("ownerWalletMrp") as? Number)?.toDouble()
                    val ownerMobile = snapshot.getString("ownerMobile") ?: ""
                    val ownerHasBet = snapshot.getBoolean("ownerHasBet") ?: false
                    val ownerOnAviator = snapshot.getBoolean("ownerOnAviator") ?: false
                    val ownerActiveBetAmount = (snapshot.get("ownerActiveBetAmount") as? Number)?.toDouble()
                    val ownerQueuedBetAmount = (snapshot.get("ownerQueuedBetAmount") as? Number)?.toDouble()
                    val ownerInBg = snapshot.getBoolean("ownerInBackground")
                    val ownerBgAtMs = (snapshot.get("ownerBackgroundedAtMs") as? Number)?.toLong()
                    val ownerLastActiveMs = (snapshot.get("ownerLastActiveAtMs") as? Number)?.toLong()
                    val ownerWaitingSinceMs = (snapshot.get("ownerWaitingSinceMs") as? Number)?.toLong()
                    val ownerLastBetAtMs = (snapshot.get("ownerLastBetAtMs") as? Number)?.toLong()
                    val ownerScreenLabel = snapshot.getString("ownerScreenLabel")

                    val isStaleRemoteTestUser = ownerUserName.contains("Parity Tester", ignoreCase = true) ||
                        ownerMobile == "9876502233"
                    if (!isStaleRemoteTestUser) {
                        if (ownerUserId.isNotBlank()) _activeFlightUserId.value = ownerUserId
                        if (ownerUserName.isNotBlank()) _activeFlightUserName.value = ownerUserName
                        if (ownerWalletMrp != null) _activeFlightUserMrp.value = ownerWalletMrp
                        if (ownerMobile.isNotBlank()) _activeFlightUserMobile.value = ownerMobile
                        if (ownerActiveBetAmount != null) {
                            _activeFlightUserBetAmount.value = ownerActiveBetAmount
                        } else if (!ownerHasBet) {
                            _activeFlightUserBetAmount.value = 0.0
                        }
                        if (ownerQueuedBetAmount != null) {
                            _activeFlightUserQueuedAmount.value = ownerQueuedBetAmount
                        }
                        if (ownerInBg != null) _activeFlightUserInBackground.value = ownerInBg
                        if (ownerBgAtMs != null && ownerBgAtMs > 0L) _activeFlightUserBackgroundedAtMs.value = ownerBgAtMs
                        if (ownerLastActiveMs != null && ownerLastActiveMs > 0L) _activeFlightUserLastActiveAtMs.value = ownerLastActiveMs
                        if (ownerWaitingSinceMs != null && ownerWaitingSinceMs > 0L) _activeFlightUserWaitingSinceMs.value = ownerWaitingSinceMs
                        if (ownerLastBetAtMs != null && ownerLastBetAtMs > 0L) _activeFlightUserLastBetAtMs.value = ownerLastBetAtMs
                        if (!ownerScreenLabel.isNullOrBlank()) _activeFlightUserScreenLabel.value = ownerScreenLabel
                        if (isAdminMonitorOnly &&
                            !snapshot.metadata.isFromCache &&
                            ownerInBg != true &&
                            ownerWaitingSinceMs != null &&
                            ownerWaitingSinceMs > 0L &&
                            !ownerScreenLabel.isNullOrBlank() &&
                            !ownerScreenLabel.equals("Home", ignoreCase = true)
                        ) {
                            maybeEmitPlayerGameAlert(
                                userId = ownerUserId,
                                userName = ownerUserName,
                                userMobile = ownerMobile,
                                gameName = ownerScreenLabel,
                                walletMrp = ownerWalletMrp ?: 0.0,
                                activityTimestampMs = ownerWaitingSinceMs,
                                alertType = "ENTERED_GAME",
                                fromCloudSnapshot = true
                            )
                        }
                    }

                    val remoteStateStr = snapshot.getString("state") ?: return@addSnapshotListener
                    val remoteMult = sanitizeMoney(snapshot.getDouble("multiplier"), 1000.0).coerceAtLeast(1.00)
                    val remoteCountdown = snapshot.getLong("countdown")?.toInt() ?: 5
                    val remoteTargetCrash = sanitizeMoney(snapshot.getDouble("targetCrash"), 1000.0).coerceAtLeast(1.00)
                    val remoteRoundId = snapshot.getString("roundId") ?: ""
                    val remoteTs = snapshot.getLong("timestamp") ?: 0L
                    val remoteOnline = snapshot.getLong("onlinePlayers")?.toInt()
                    val remoteProviderId = snapshot.getString("providerId") ?: AviatorProvider.SPRIBE.id
                    val remoteServerHash = snapshot.getString("serverSeedHash") ?: ""
                    val remoteClientSeed = snapshot.getString("clientSeed") ?: ""
                    val remoteNonce = (snapshot.get("nonce") as? Number)?.toLong() ?: 1L
                    val remoteRevealedSeed = snapshot.getString("revealedServerSeed") ?: ""
                    val remoteProvider = AviatorProvider.values().find { it.id == remoteProviderId } ?: AviatorProvider.SPRIBE
                    val activeProvider = _adminConfig.value.selectedAviatorProvider

                    val isFromRemoteDevice = ownerDeviceId.isNotEmpty() && ownerDeviceId != myDeviceId
                    if (isFromRemoteDevice && !snapshot.metadata.isFromCache) {
                        remoteLeaderDeviceId = ownerDeviceId
                        remoteLeaderUpdatedAtMs = System.currentTimeMillis()
                        remoteLeaderHasBet = ownerHasBet
                        remoteLeaderOnAviator = ownerOnAviator
                    }

                    // If THIS device is the active leader echoing its own write, keep local loop authoritative
                    if (!isAdminMonitorOnly && ownerDeviceId == myDeviceId) {
                        return@addSnapshotListener
                    }

                    val rt = synchronized(aviatorLock) { runtimeFor(remoteProvider) }

                    // If this is a Player device currently holding an active bet, don't let an idle remote device hijack it
                    val myHasBet = rt.activeBet1 != null || rt.activeBet2 != null
                    if (!isAdminMonitorOnly && myHasBet && !ownerHasBet) {
                        return@addSnapshotListener
                    }

                    // Ignore updates for another provider if this player is focused on a different Aviator engine
                    if (!isAdminMonitorOnly && remoteProvider != activeProvider) {
                        return@addSnapshotListener
                    }

                    if (remoteOnline != null && remoteOnline > 0) {
                        rt.onlinePlayers = remoteOnline
                    }
                    if (remoteTs != rt.lastObservedRemoteFlightTs && !snapshot.metadata.isFromCache) {
                        rt.lastObservedRemoteFlightTs = remoteTs
                        _lastAviatorSyncEpochMs.value = System.currentTimeMillis()
                    } else if (_lastAviatorSyncEpochMs.value == 0L && remoteTs != rt.lastObservedRemoteFlightTs) {
                        rt.lastObservedRemoteFlightTs = remoteTs
                        _lastAviatorSyncEpochMs.value = System.currentTimeMillis()
                    }

                    val prevRuntimeState = rt.state
                    val prevRuntimeRoundId = rt.roundId
                    rt.targetCrash = remoteTargetCrash
                    rt.lastObservedRemoteMult = remoteMult
                    if (remoteServerHash.isNotBlank()) rt.roundServerHash = remoteServerHash
                    if (remoteClientSeed.isNotBlank()) rt.roundClientSeed = remoteClientSeed
                    if (remoteNonce > 0L) rt.roundNonce = remoteNonce

                    when (remoteStateStr) {
                        "WAITING_BETS" -> {
                            val isNewRound = remoteRoundId.isNotEmpty() && remoteRoundId != rt.lastObservedRemoteRoundId
                            val prevState = rt.state
                            rt.lastObservedRemoteRoundId = remoteRoundId
                            rt.roundId = remoteRoundId
                            rt.state = AviatorState.WAITING_BETS
                            rt.multiplier = 1.00
                            rt.countdown = remoteCountdown
                            rt.lastRevealedServerSeed = null
                            if (isNewRound || prevState != AviatorState.WAITING_BETS) {
                                rt.wonAmount1 = null
                                rt.wonAmount2 = null
                                rt.cashoutMult1 = null
                                rt.cashoutMult2 = null
                                generateSimulatedBets(remoteProvider)
                                if (!isAdminMonitorOnly) {
                                    processQueuedAviatorBets(remoteProvider)
                                }
                            }
                        }
                        "FLYING" -> {
                            val isNewRound = remoteRoundId.isNotEmpty() && remoteRoundId != rt.lastObservedRemoteRoundId
                            rt.lastObservedRemoteRoundId = remoteRoundId
                            rt.roundId = remoteRoundId
                            rt.state = AviatorState.FLYING
                            if (isNewRound || remoteMult >= rt.multiplier || kotlin.math.abs(remoteMult - rt.multiplier) > 0.08) {
                                rt.multiplier = remoteMult
                            }
                            if (!isAdminMonitorOnly) {
                                checkAndTriggerAutoCashout(remoteMult, remoteProvider)
                            }
                            updateSimulatedCashouts(remoteMult, remoteProvider)
                        }
                        "CRASHED" -> {
                            val wasAlreadyCrashedThisRound = rt.state == AviatorState.CRASHED && rt.lastObservedRemoteRoundId == remoteRoundId
                            rt.lastObservedRemoteRoundId = remoteRoundId
                            rt.roundId = remoteRoundId
                            rt.state = AviatorState.CRASHED
                            rt.multiplier = remoteMult
                            if (remoteRevealedSeed.isNotBlank()) {
                                rt.lastRevealedServerSeed = remoteRevealedSeed
                                rt.roundServerSeed = remoteRevealedSeed
                            }
                            if (!isAdminMonitorOnly) {
                                settleUnclaimedAviatorLosses(remoteRoundId, remoteMult, remoteProvider)
                            }
                            if (remoteMult >= 1.00 && !wasAlreadyCrashedThisRound) {
                                val exists = _providerCrashHistories.value[remoteProvider]?.firstOrNull()?.let {
                                    it.multiplier == remoteMult && it.nonce == remoteNonce && remoteNonce > 0L
                                } == true
                                if (!exists) {
                                    recordProviderCrashHistory(
                                        provider = remoteProvider,
                                        crashedAt = remoteMult,
                                        writeToCloud = false,
                                        serverSeedHash = remoteServerHash,
                                        revealedServerSeed = remoteRevealedSeed,
                                        clientSeed = remoteClientSeed,
                                        nonce = remoteNonce
                                    )
                                }
                                if (remoteRevealedSeed.isNotBlank() && remoteServerHash.isNotBlank()) {
                                    val proof = ProvablyFairEngine.createProofSnapshot(
                                        gameName = remoteProvider.brandName,
                                        currentServerSeed = remoteRevealedSeed,
                                        clientSeed = remoteClientSeed.ifBlank { _pfClientSeed.value },
                                        nonce = remoteNonce.coerceAtLeast(1L),
                                        summaryOutcome = "Crashed @ ${round2(remoteMult)}x",
                                        providerId = remoteProvider.id,
                                        aviatorCrashMultiplierOverride = round2(remoteMult)
                                    )
                                    _pfRecentProofs.value = (listOf(proof) + _pfRecentProofs.value.filterNot {
                                        it.nonce == proof.nonce && it.serverSeedHash == proof.serverSeedHash
                                    }).take(20)
                                }
                            }
                        }
                    }

                    val steadyFlyingHeartbeat = prevRuntimeState == AviatorState.FLYING &&
                        rt.state == AviatorState.FLYING &&
                        prevRuntimeRoundId == rt.roundId
                    if (steadyFlyingHeartbeat) {
                        providerMultiplierFlows[remoteProvider]?.value = rt.multiplier
                        if (remoteProvider == _adminConfig.value.selectedAviatorProvider && _aviatorMultiplier.value != rt.multiplier) {
                            _aviatorMultiplier.value = rt.multiplier
                        }
                    } else {
                        publishProviderPublicState(remoteProvider)
                        if (remoteProvider == _adminConfig.value.selectedAviatorProvider) {
                            syncActiveProviderToPublicFlows(remoteProvider)
                        }
                    }
                } catch (e: Exception) {
                    Log.e("GameRepo", "Error parsing live aviator_state: ${e.message}")
                }
            }

        // 8. Listen to Gmail Deposit/Withdrawal Alert Logs in Firestore
        emailAlertsListener = fs.collection("email_alerts")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                try {
                    val logs = snapshot.documents.mapNotNull { doc ->
                        EmailAlertLog(
                            id = doc.id,
                            txnId = doc.getString("txnId") ?: "",
                            type = doc.getString("type") ?: "DEPOSIT",
                            amount = (doc.get("amount") as? Number)?.toDouble() ?: 0.0,
                            playerName = doc.getString("playerName") ?: "Player",
                            playerMobile = doc.getString("playerMobile") ?: "",
                            recipients = doc.getString("recipients") ?: "",
                            subject = doc.getString("subject") ?: "",
                            body = doc.getString("body") ?: "",
                            deliveryStatus = doc.getString("deliveryStatus") ?: "GMAIL_APP_READY",
                            detailMessage = doc.getString("detailMessage") ?: "",
                            timestamp = (doc.get("timestamp") as? Number)?.toLong() ?: System.currentTimeMillis()
                        )
                    }
                    if (logs.isNotEmpty()) {
                        _emailAlertLogs.value = logs
                    }
                } catch (e: Exception) {
                    Log.e("GameRepo", "Error parsing email_alerts: ${e.message}")
                }
            }

        // 9. Listen to WhatsApp OTP Logs in Firestore
        whatsappOtpListener = fs.collection("whatsapp_otp_logs")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                try {
                    val waLogs = snapshot.documents.mapNotNull { doc ->
                        WhatsAppOtpLog(
                            id = doc.id,
                            mobile = doc.getString("mobile") ?: "",
                            purpose = doc.getString("purpose") ?: "LOGIN",
                            otpCode = doc.getString("otpCode") ?: "****",
                            playerName = doc.getString("playerName") ?: "",
                            messagePreview = doc.getString("messagePreview") ?: "",
                            deliveryStatus = doc.getString("deliveryStatus") ?: "NO_API_CONFIGURED",
                            detailMessage = doc.getString("detailMessage") ?: "",
                            verified = doc.getBoolean("verified") ?: false,
                            timestamp = (doc.get("timestamp") as? Number)?.toLong() ?: System.currentTimeMillis(),
                            channel = doc.getString("channel") ?: "WHATSAPP",
                            recipient = doc.getString("recipient") ?: (doc.getString("mobile") ?: "")
                        )
                    }
                    if (waLogs.isNotEmpty()) {
                        _whatsAppOtpLogs.value = waLogs
                    }
                } catch (e: Exception) {
                    Log.e("GameRepo", "Error parsing whatsapp_otp_logs: ${e.message}")
                }
            }
    }

    private fun attachMiningCloudListeners(fs: FirebaseFirestore) {
        if (cryptoPositionsListener == null) {
            cryptoPositionsListener = fs.collection("crypto_investments")
                .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    try {
                        val cloudPositions = snapshot.documents.mapNotNull { doc ->
                            val id = doc.getString("id") ?: doc.id
                            val mobile = doc.getString("userMobile") ?: return@mapNotNull null
                            val coinId = doc.getString("coinId") ?: "BTC"
                            val principal = (doc.get("principalInr") as? Number)?.toDouble() ?: 0.0
                            val monthlyPct = (doc.get("monthlyReturnPct") as? Number)?.toDouble() ?: 16.0
                            val durationMonths = (doc.get("durationMonths") as? Number)?.toInt() ?: 1
                            val isCompounded = doc.getBoolean("isCompounded") ?: false
                            val startedAtMs = (doc.get("startedAtMs") as? Number)?.toLong() ?: System.currentTimeMillis()
                            val lastClaimedAtMs = (doc.get("lastClaimedAtMs") as? Number)?.toLong() ?: startedAtMs
                            val totalClaimedInr = (doc.get("totalClaimedInr") as? Number)?.toDouble() ?: 0.0
                            val isActive = doc.getBoolean("isActive") ?: true
                            val planName = doc.getString("planName") ?: ""
                            val durationDays = (doc.get("durationDays") as? Number)?.toInt() ?: 0
                            val lastDailyWithdrawDate = doc.getString("lastDailyWithdrawDate") ?: ""
                            val dailyWithdrawCount = (doc.get("dailyWithdrawCount") as? Number)?.toInt() ?: 0
                            val lastHourlyCreditAtMs = (doc.get("lastHourlyCreditAtMs") as? Number)?.toLong() ?: startedAtMs
                            val totalHourlyCreditedInr = (doc.get("totalHourlyCreditedInr") as? Number)?.toDouble() ?: 0.0
                            val hourlyCreditsCount = (doc.get("hourlyCreditsCount") as? Number)?.toInt() ?: 0
                            CryptoInvestmentPosition(
                                id = id,
                                userMobile = mobile,
                                coinId = coinId,
                                principalInr = principal,
                                monthlyReturnPct = monthlyPct,
                                durationMonths = durationMonths,
                                isCompounded = isCompounded,
                                startedAtMs = startedAtMs,
                                lastClaimedAtMs = lastClaimedAtMs,
                                totalClaimedInr = totalClaimedInr,
                                isActive = isActive,
                                planName = planName,
                                durationDays = durationDays,
                                lastDailyWithdrawDate = lastDailyWithdrawDate,
                                dailyWithdrawCount = dailyWithdrawCount,
                                lastHourlyCreditAtMs = if (lastHourlyCreditAtMs > 0L) lastHourlyCreditAtMs else startedAtMs,
                                totalHourlyCreditedInr = totalHourlyCreditedInr,
                                hourlyCreditsCount = hourlyCreditsCount
                            )
                        }
                        if (cloudPositions.isNotEmpty()) {
                            val merged = (_cryptoPositions.value + cloudPositions)
                                .associateBy { it.id }
                                .values
                                .sortedByDescending { it.startedAtMs }
                            _cryptoPositions.value = merged
                            prefs.edit().putString("crypto_positions_json", serializeCryptoPositions(merged)).apply()
                            processHourlyProfitAutoCredits()
                        }
                    } catch (e: Exception) {
                        Log.e("GameRepo", "Error parsing crypto investments: ${e.message}")
                    }
                }
        }

        if (eNachMandatesListener == null) {
            eNachMandatesListener = fs.collection("e_nach_mandates")
                .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    try {
                        val cloudMandates = snapshot.documents.mapNotNull { doc ->
                            val id = doc.getString("id") ?: doc.id
                            val mobile = doc.getString("userMobile") ?: return@mapNotNull null
                            val freq = ENachFrequency.entries.find {
                                it.name.equals(doc.getString("frequency"), ignoreCase = true)
                            } ?: ENachFrequency.MONTHLY
                            val mode = ENachAuthMode.entries.find {
                                it.name.equals(doc.getString("authMode"), ignoreCase = true)
                            } ?: ENachAuthMode.NETBANKING
                            val status = ENachMandateStatus.entries.find {
                                it.name.equals(doc.getString("status"), ignoreCase = true)
                            } ?: ENachMandateStatus.PENDING_ESIGN
                            ENachMandateRecord(
                                id = id,
                                umrn = doc.getString("umrn") ?: "",
                                userMobile = mobile,
                                userName = doc.getString("userName") ?: "Investor",
                                bankName = doc.getString("bankName") ?: "",
                                accountNumber = doc.getString("accountNumber") ?: "",
                                ifscCode = doc.getString("ifscCode") ?: "",
                                accountHolderName = doc.getString("accountHolderName") ?: "",
                                maxAmountInr = (doc.get("maxAmountInr") as? Number)?.toDouble() ?: 0.0,
                                frequency = freq,
                                authMode = mode,
                                linkedPlanTitle = doc.getString("linkedPlanTitle") ?: "Auto-Invest SIP & Wallet Top-Up",
                                aadhaarMasked = doc.getString("aadhaarMasked") ?: "",
                                eSignTxnRef = doc.getString("eSignTxnRef") ?: "",
                                status = status,
                                eSignVerified = doc.getBoolean("eSignVerified") ?: false,
                                totalDebitsCount = (doc.get("totalDebitsCount") as? Number)?.toInt() ?: 0,
                                totalDebitedInr = (doc.get("totalDebitedInr") as? Number)?.toDouble() ?: 0.0,
                                createdAtMs = (doc.get("createdAtMs") as? Number)?.toLong() ?: System.currentTimeMillis(),
                                lastDebitAtMs = (doc.get("lastDebitAtMs") as? Number)?.toLong() ?: 0L,
                                remarks = doc.getString("remarks") ?: ""
                            )
                        }
                        if (cloudMandates.isNotEmpty()) {
                            val merged = (_eNachMandates.value + cloudMandates)
                                .associateBy { it.id }
                                .values
                                .sortedByDescending { it.createdAtMs }
                            _eNachMandates.value = merged
                            prefs.edit().putString("e_nach_mandates_json", ENachMandateCodec.serialize(merged)).apply()
                        }
                    } catch (e: Exception) {
                        Log.e("GameRepo", "Error parsing e-NACH mandates: ${e.message}")
                    }
                }
        }
    }

    fun sendChatMessage(msg: SupportChatMessage) {
        val existing = _supportMessages.value.filter { it.id != msg.id }
        _supportMessages.value = existing + msg
        val fs = firestore ?: return
        val docData = hashMapOf(
            "userId" to msg.userId,
            "userName" to msg.userName,
            "userMobile" to msg.userMobile,
            "sender" to msg.sender,
            "text" to msg.text,
            "category" to msg.category,
            "agentName" to msg.agentName,
            "attachmentType" to msg.attachmentType.name,
            "attachmentUri" to msg.attachmentUri,
            "attachmentFileName" to msg.attachmentFileName,
            "attachmentMimeType" to msg.attachmentMimeType,
            "timestamp" to msg.timestamp
        )
        fs.collection("support_chats").document(msg.id).set(docData, SetOptions.merge())
    }

    fun sendAdminReply(
        targetMobile: String,
        replyText: String,
        adminName: String = "Customer Care",
        category: String = SupportChatCategory.OTHER.key,
        agentName: String = "",
        attachmentType: ChatAttachmentType = ChatAttachmentType.NONE,
        attachmentUri: String = "",
        attachmentFileName: String = "",
        attachmentMimeType: String = ""
    ) {
        val resolvedAgent = agentName.ifBlank { adminName }.ifBlank { "Customer Care" }
        val reply = SupportChatMessage(
            id = "ADM_MSG-${System.currentTimeMillis()}",
            userId = targetMobile,
            userName = resolvedAgent,
            userMobile = targetMobile,
            sender = "admin",
            text = replyText,
            category = category,
            agentName = resolvedAgent,
            attachmentType = attachmentType,
            attachmentUri = attachmentUri,
            attachmentFileName = attachmentFileName,
            attachmentMimeType = attachmentMimeType,
            timestamp = System.currentTimeMillis()
        )
        sendChatMessage(reply)
        val attachSummary = if (attachmentFileName.isNotBlank()) " [$attachmentFileName]" else ""
        logAudit("SUPPORT_REPLY", targetMobile, "$resolvedAgent replied ($category)$attachSummary: $replyText")
    }

    // =========================================================================
    // DIRECT SUPPORT CALLING (PLAYER <-> ADMIN) & DO NOT DISTURB (DND)
    // =========================================================================

    fun setSupportCallsDoNotDisturb(enabled: Boolean, updatedBy: String = "Admin") {
        val now = System.currentTimeMillis()
        val updated = _supportCallSettings.value.copy(
            doNotDisturb = enabled,
            updatedAt = now,
            updatedBy = updatedBy
        )
        _supportCallSettings.value = updated
        prefs.edit()
            .putBoolean("support_calls_dnd_enabled", enabled)
            .putLong("support_calls_dnd_updated_at", now)
            .apply()
        val fs = firestore ?: return
        fs.collection("support_call_settings").document("global").set(
            hashMapOf(
                "doNotDisturb" to enabled,
                "dndMessage" to updated.dndMessage,
                "updatedAt" to now,
                "updatedBy" to updatedBy
            ),
            SetOptions.merge()
        )
        logAudit("SUPPORT_CALL_DND", "GLOBAL", "Admin set Do Not Disturb = $enabled")
    }

    fun startSupportCall(
        userMobile: String,
        userName: String,
        agentName: String,
        category: String,
        initiatedBy: String = "player"
    ): SupportCallSession {
        val now = System.currentTimeMillis()
        val cleanMobile = userMobile.takeLast(10).ifBlank { "Guest" }
        val isBlockedByDnd = initiatedBy == "player" && _supportCallSettings.value.doNotDisturb
        val session = SupportCallSession(
            id = "CALL-${now}-${(100..999).random()}",
            userMobile = cleanMobile,
            userName = userName.ifBlank { "Player" },
            agentName = agentName.ifBlank { SupportChatCatalog.agentNames.first() },
            category = category.ifBlank { SupportChatCategory.OTHER.key },
            status = if (isBlockedByDnd) SupportCallStatus.BUSY_DND else SupportCallStatus.RINGING,
            initiatedBy = initiatedBy,
            createdAt = now,
            updatedAt = now,
            endedAt = if (isBlockedByDnd) now else 0L,
            note = if (isBlockedByDnd) "Blocked by Admin Do Not Disturb (DND)" else ""
        )
        _supportCalls.value = listOf(session) + _supportCalls.value.filter { it.id != session.id }
        val fs = firestore
        if (fs != null) {
            fs.collection("support_calls").document(session.id).set(
                hashMapOf(
                    "userMobile" to session.userMobile,
                    "userName" to session.userName,
                    "agentName" to session.agentName,
                    "category" to session.category,
                    "status" to session.status.name,
                    "initiatedBy" to session.initiatedBy,
                    "createdAt" to session.createdAt,
                    "updatedAt" to session.updatedAt,
                    "answeredAt" to session.answeredAt,
                    "endedAt" to session.endedAt,
                    "note" to session.note
                ),
                SetOptions.merge()
            ).addOnFailureListener { e ->
                Log.e("GameRepo", "startSupportCall Firestore write failed: ${e.message}")
            }
        }
        if (!isBlockedByDnd) {
            observeVoiceClipsForCall(session.id)
        }
        return session
    }

    fun acceptSupportCall(callId: String, agentName: String) {
        val now = System.currentTimeMillis()
        _supportCalls.value = _supportCalls.value.map {
            if (it.id == callId) it.copy(
                status = SupportCallStatus.ACCEPTED,
                agentName = agentName.ifBlank { it.agentName },
                updatedAt = now,
                answeredAt = now
            ) else it
        }
        firestore?.collection("support_calls")?.document(callId)?.set(
            hashMapOf(
                "status" to SupportCallStatus.ACCEPTED.name,
                "agentName" to agentName,
                "updatedAt" to now,
                "answeredAt" to now
            ),
            SetOptions.merge()
        )
        observeVoiceClipsForCall(callId)
    }

    fun declineSupportCall(callId: String, reasonStatus: SupportCallStatus = SupportCallStatus.DECLINED) {
        val now = System.currentTimeMillis()
        _supportCalls.value = _supportCalls.value.map {
            if (it.id == callId) it.copy(
                status = reasonStatus,
                updatedAt = now,
                endedAt = now
            ) else it
        }
        firestore?.collection("support_calls")?.document(callId)?.set(
            hashMapOf(
                "status" to reasonStatus.name,
                "updatedAt" to now,
                "endedAt" to now
            ),
            SetOptions.merge()
        )
        stopObservingVoiceClips()
    }

    fun endSupportCall(callId: String) {
        val now = System.currentTimeMillis()
        _supportCalls.value = _supportCalls.value.map {
            if (it.id == callId) it.copy(
                status = SupportCallStatus.ENDED,
                updatedAt = now,
                endedAt = now
            ) else it
        }
        firestore?.collection("support_calls")?.document(callId)?.set(
            hashMapOf(
                "status" to SupportCallStatus.ENDED.name,
                "updatedAt" to now,
                "endedAt" to now
            ),
            SetOptions.merge()
        )
        stopObservingVoiceClips()
    }

    fun observeVoiceClipsForCall(callId: String) {
        activeVoiceClipsListener?.remove()
        activeVoiceClipsListener = null
        _activeCallVoiceClips.value = emptyList()
        val fs = firestore ?: return
        activeVoiceClipsListener = fs.collection("support_calls")
            .document(callId)
            .collection("voice_clips")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.ASCENDING)
            .limit(80)
            .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                if (error != null) {
                    Log.e("GameRepo", "voice_clips listener failed: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                try {
                    val clips = snapshot.documents.mapNotNull { doc ->
                        SupportVoiceClip(
                            id = doc.id,
                            callId = callId,
                            sender = doc.getString("sender") ?: "player",
                            senderName = doc.getString("senderName") ?: "",
                            audioBase64 = doc.getString("audioBase64") ?: "",
                            durationMs = doc.getLong("durationMs") ?: 0L,
                            timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                        )
                    }
                    _activeCallVoiceClips.value = clips
                } catch (e: Exception) {
                    Log.e("GameRepo", "Error parsing voice clips: ${e.message}")
                }
            }
    }

    fun stopObservingVoiceClips() {
        activeVoiceClipsListener?.remove()
        activeVoiceClipsListener = null
        _activeCallVoiceClips.value = emptyList()
    }

    fun sendCallVoiceClip(
        callId: String,
        sender: String,
        senderName: String,
        audioBase64: String,
        durationMs: Long,
        encoding: String = "m4a"
    ) {
        val now = System.currentTimeMillis()
        val clip = SupportVoiceClip(
            id = "CLIP-${now}-${(100..999).random()}",
            callId = callId,
            sender = sender,
            senderName = senderName,
            audioBase64 = audioBase64,
            durationMs = durationMs,
            timestamp = now,
            encoding = encoding
        )
        _activeCallVoiceClips.value = (_activeCallVoiceClips.value + clip).distinctBy { it.id }.sortedBy { it.timestamp }.takeLast(80)
        firestore?.collection("support_calls")
            ?.document(callId)
            ?.collection("voice_clips")
            ?.document(clip.id)
            ?.set(
                hashMapOf(
                    "callId" to clip.callId,
                    "sender" to clip.sender,
                    "senderName" to clip.senderName,
                    "audioBase64" to clip.audioBase64,
                    "durationMs" to clip.durationMs,
                    "timestamp" to clip.timestamp,
                    "encoding" to clip.encoding
                ),
                SetOptions.merge()
            )?.addOnFailureListener { e ->
                Log.e("GameRepo", "sendCallVoiceClip Firestore write failed: ${e.message}")
            }
    }

    fun createCallSignalingBridge(): com.example.util.SupportCallSignalingBridge {
        return object : com.example.util.SupportCallSignalingBridge {
            override fun writeOffer(callId: String, sdpType: String, sdp: String) {
                firestore?.collection("support_calls")?.document(callId)?.set(
                    hashMapOf(
                        "offer" to hashMapOf("type" to sdpType, "sdp" to sdp),
                        "updatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                )?.addOnFailureListener { e ->
                    Log.e("GameRepo", "writeOffer failed: ${e.message}")
                }
            }

            override fun writeAnswer(callId: String, sdpType: String, sdp: String) {
                firestore?.collection("support_calls")?.document(callId)?.set(
                    hashMapOf(
                        "answer" to hashMapOf("type" to sdpType, "sdp" to sdp),
                        "updatedAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                )?.addOnFailureListener { e ->
                    Log.e("GameRepo", "writeAnswer failed: ${e.message}")
                }
            }

            override fun addIceCandidate(
                callId: String,
                isCaller: Boolean,
                sdpMid: String?,
                sdpMLineIndex: Int,
                candidate: String
            ) {
                val colName = if (isCaller) "caller_candidates" else "callee_candidates"
                val candId = "ICE-${System.currentTimeMillis()}-${(1000..9999).random()}"
                firestore?.collection("support_calls")
                    ?.document(callId)
                    ?.collection(colName)
                    ?.document(candId)
                    ?.set(
                        hashMapOf(
                            "sdpMid" to (sdpMid ?: ""),
                            "sdpMLineIndex" to sdpMLineIndex,
                            "candidate" to candidate,
                            "timestamp" to System.currentTimeMillis()
                        )
                    )?.addOnFailureListener { e ->
                        Log.e("GameRepo", "addIceCandidate failed: ${e.message}")
                    }
            }

            override fun observeWebRtcSignaling(
                callId: String,
                isCaller: Boolean,
                onOffer: (sdpType: String, sdp: String) -> Unit,
                onAnswer: (sdpType: String, sdp: String) -> Unit,
                onRemoteCandidate: (sdpMid: String?, sdpMLineIndex: Int, candidate: String) -> Unit
            ): () -> Unit {
                val fs = firestore ?: return {}
                val docRef = fs.collection("support_calls").document(callId)
                val remoteCandCol = if (isCaller) "callee_candidates" else "caller_candidates"
                val seenCandidates = HashSet<String>()

                val docReg = docRef.addSnapshotListener(cloudSyncExecutor) { doc, error ->
                    if (error != null || doc == null || !doc.exists()) return@addSnapshotListener
                    val offer = doc.get("offer") as? Map<*, *>
                    if (offer != null) {
                        val type = offer["type"] as? String ?: "offer"
                        val sdp = offer["sdp"] as? String ?: ""
                        if (sdp.isNotBlank()) onOffer(type, sdp)
                    }
                    val answer = doc.get("answer") as? Map<*, *>
                    if (answer != null) {
                        val type = answer["type"] as? String ?: "answer"
                        val sdp = answer["sdp"] as? String ?: ""
                        if (sdp.isNotBlank()) onAnswer(type, sdp)
                    }
                }

                val candReg = docRef.collection(remoteCandCol)
                    .limit(150)
                    .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                        if (error != null || snapshot == null) return@addSnapshotListener
                        for (dc in snapshot.documentChanges) {
                            val d = dc.document
                            if (!seenCandidates.add(d.id)) continue
                            val cand = d.getString("candidate").orEmpty()
                            if (cand.isBlank()) continue
                            val mid = d.getString("sdpMid")
                            val idx = (d.getLong("sdpMLineIndex") ?: 0L).toInt()
                            onRemoteCandidate(mid, idx, cand)
                        }
                    }

                return {
                    docReg.remove()
                    candReg.remove()
                }
            }

            override fun sendRelayAudioFrame(
                callId: String,
                sender: String,
                senderName: String,
                audioBase64: String,
                durationMs: Long,
                encoding: String
            ) {
                val now = System.currentTimeMillis()
                val frameId = "FRM-${now}-${(1000..9999).random()}"
                firestore?.collection("support_calls")
                    ?.document(callId)
                    ?.collection("voice_clips")
                    ?.document(frameId)
                    ?.set(
                        hashMapOf(
                            "callId" to callId,
                            "sender" to sender,
                            "senderName" to senderName,
                            "audioBase64" to audioBase64,
                            "durationMs" to durationMs,
                            "timestamp" to now,
                            "encoding" to encoding
                        )
                    )?.addOnFailureListener { e ->
                        Log.e("GameRepo", "sendRelayAudioFrame failed: ${e.message}")
                    }
            }

            override fun observeRelayAudioFrames(
                callId: String,
                localRole: String,
                sinceTimestampMs: Long,
                onRemoteFrame: (frameId: String, audioBase64: String, encoding: String) -> Unit
            ): () -> Unit {
                val fs = firestore ?: return {}
                val seenFrames = HashSet<String>()
                val reg = fs.collection("support_calls")
                    .document(callId)
                    .collection("voice_clips")
                    .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                    .limit(40)
                    .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                        if (error != null) {
                            Log.e("GameRepo", "observeRelayAudioFrames failed: ${error.message}")
                            return@addSnapshotListener
                        }
                        if (snapshot == null) return@addSnapshotListener
                        val newDocs = snapshot.documentChanges
                            .map { it.document }
                            .sortedBy { it.getLong("timestamp") ?: 0L }
                        for (doc in newDocs) {
                            if (!seenFrames.add(doc.id)) continue
                            val sender = doc.getString("sender") ?: ""
                            if (sender == localRole) continue
                            val ts = doc.getLong("timestamp") ?: 0L
                            if (ts < sinceTimestampMs) continue
                            val b64 = doc.getString("audioBase64").orEmpty()
                            val enc = doc.getString("encoding") ?: "m4a"
                            if (b64.isNotBlank()) {
                                onRemoteFrame(doc.id, b64, enc)
                            }
                        }
                    }
                return { reg.remove() }
            }
        }
    }

    // =========================================================================
    // LOCAL PERSISTENCE HELPERS (PRESERVE GAME ID & EXACT WALLET BALANCE)
    // =========================================================================

    private fun sanitizeBrandingText(raw: String?, fallback: String): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return fallback
        if (!_isMiningOnlyMode.value) {
            val hasMiningText = trimmed.contains("ANGPT", ignoreCase = true) ||
                trimmed.contains("MINING", ignoreCase = true) ||
                trimmed.contains("CRYPTO_MINING", ignoreCase = true)
            if (hasMiningText) return fallback
        }
        return trimmed
    }

    private fun isGenericPlaceholderUserName(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        return trimmed.isBlank() ||
            trimmed.equals("null", ignoreCase = true) ||
            trimmed.equals("undefined", ignoreCase = true) ||
            trimmed.equals("51CLUB VIP Member", ignoreCase = true) ||
            trimmed.equals("ANGPT VIP Investor", ignoreCase = true) ||
            trimmed.equals("ANGPT Investor", ignoreCase = true) ||
            trimmed.equals("Player", ignoreCase = true) ||
            Regex("^(51CLUB )?Player \\d{4}$", RegexOption.IGNORE_CASE).matches(trimmed)
    }

    internal fun sanitizeUserName(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        return when {
            trimmed.isBlank() ||
                trimmed.equals("null", ignoreCase = true) ||
                trimmed.equals("undefined", ignoreCase = true) ->
                if (_isMiningOnlyMode.value) "ANGPT VIP Investor" else "51CLUB VIP Member"
            !_isMiningOnlyMode.value && (
                trimmed.equals("ANGPT VIP Investor", ignoreCase = true) ||
                    trimmed.equals("ANGPT Investor", ignoreCase = true) ||
                    trimmed.contains("ANGPT", ignoreCase = true)
                ) -> "51CLUB VIP Member"
            else -> trimmed
        }
    }

    private fun sanitizeMoney(value: Double?, maxCap: Double = 10_000_000.0): Double {
        if (value == null || !value.isFinite() || value < 0.0) return 0.0
        return value.coerceAtMost(maxCap)
    }

    fun saveUserLocal(user: User) {
        val prevSaved = synchronized(userPersistCacheLock) {
            lastSavedUserSnapshot[user.mobileNumber]
        }
        val needsActiveSessionWrite =
            (_currentUser.value?.mobileNumber == user.mobileNumber &&
                prefs.getString("active_session_mobile", null) != user.mobileNumber)
        if (prevSaved != null && !needsActiveSessionWrite && prefs.contains("u_${user.mobileNumber}_id")) {
            if (prevSaved == user) return
            // Skip rewriting 40 SharedPreferences keys if only the ephemeral lastActiveAtMs heartbeat changed
            if (prevSaved.copy(lastActiveAtMs = user.lastActiveAtMs) == user) {
                synchronized(userPersistCacheLock) {
                    lastSavedUserSnapshot[user.mobileNumber] = user
                }
                return
            }
        }

        val safeDep = sanitizeMoney(user.wallet.depositBalance)
        val safeWin = sanitizeMoney(user.wallet.winningsBalance)
        val safeBon = sanitizeMoney(user.wallet.bonusBalance)
        val safeWon = sanitizeMoney(user.totalWonAmount)
        val safeLost = sanitizeMoney(user.totalLostAmount)
        val safeRef = sanitizeMoney(user.referralEarnings)

        val editor = prefs.edit()
        editor.putString("u_${user.mobileNumber}_id", user.id)
        editor.putString("u_${user.mobileNumber}_name", user.name)
        editor.putString("u_${user.mobileNumber}_mobile", user.mobileNumber)
        editor.remove("u_${user.mobileNumber}_pin")
        if (user.securityPin.isNotBlank()) {
            val cachedPinEntry = synchronized(userPersistCacheLock) {
                lastSavedPinHashCache[user.mobileNumber]
            }
            val existingPinHash = prefs.getString("u_${user.mobileNumber}_pin_hash", null)
            val existingPinEnc = prefs.getString("u_${user.mobileNumber}_pin_enc", null)
            val pinHash = when {
                cachedPinEntry != null && cachedPinEntry.first == user.securityPin && existingPinHash == cachedPinEntry.second ->
                    cachedPinEntry.second
                existingPinHash != null && !existingPinEnc.isNullOrBlank() &&
                    SecurityCryptoHelper.decryptSensitive(existingPinEnc, user.mobileNumber) == user.securityPin ->
                    existingPinHash
                existingPinHash != null && SecurityCryptoHelper.verifyPin(user.securityPin, existingPinHash) ->
                    existingPinHash
                else -> SecurityCryptoHelper.hashPin(user.securityPin)
            }
            val pinEnc = if (cachedPinEntry != null && cachedPinEntry.first == user.securityPin && !existingPinEnc.isNullOrBlank()) {
                existingPinEnc
            } else {
                SecurityCryptoHelper.encryptSensitive(user.securityPin, user.mobileNumber)
            }
            synchronized(userPersistCacheLock) {
                lastSavedPinHashCache[user.mobileNumber] = user.securityPin to pinHash
            }
            editor.putString("u_${user.mobileNumber}_pin_hash", pinHash)
            editor.putString("u_${user.mobileNumber}_pin_enc", pinEnc)
        }
        editor.putFloat("u_${user.mobileNumber}_dep", safeDep.toFloat())
        editor.putFloat("u_${user.mobileNumber}_win", safeWin.toFloat())
        editor.putFloat("u_${user.mobileNumber}_bon", safeBon.toFloat())
        editor.putString("u_${user.mobileNumber}_dep_str", safeDep.toString())
        editor.putString("u_${user.mobileNumber}_win_str", safeWin.toString())
        editor.putString("u_${user.mobileNumber}_bon_str", safeBon.toString())
        editor.putString("u_${user.mobileNumber}_vip", user.vipTier.name)
        editor.putString("u_${user.mobileNumber}_kyc", user.kycStatus.name)
        editor.putBoolean("u_${user.mobileNumber}_frozen", user.isFrozen)
        editor.putString("u_${user.mobileNumber}_reason", user.freezeReason)
        editor.putInt("u_${user.mobileNumber}_games", user.totalGamesPlayed)
        editor.putInt("u_${user.mobileNumber}_streak", user.winStreak)
        editor.putFloat("u_${user.mobileNumber}_won", safeWon.toFloat())
        editor.putFloat("u_${user.mobileNumber}_lost", safeLost.toFloat())
        editor.putString("u_${user.mobileNumber}_won_str", safeWon.toString())
        editor.putString("u_${user.mobileNumber}_lost_str", safeLost.toString())
        editor.putString("u_${user.mobileNumber}_ref_code", user.referralCode)
        editor.putInt("u_${user.mobileNumber}_referrals", user.totalReferrals)
        editor.putFloat("u_${user.mobileNumber}_ref_earnings", safeRef.toFloat())
        editor.putString("u_${user.mobileNumber}_ref_earnings_str", safeRef.toString())
        editor.putString("u_${user.mobileNumber}_ref_by", user.referredBy)
        editor.putString("u_${user.mobileNumber}_reg_date", user.registeredDate)
        if (prevSaved?.savedBank?.accountNumber != user.savedBank.accountNumber || !prefs.contains("u_${user.mobileNumber}_bank_acc")) {
            editor.putString("u_${user.mobileNumber}_bank_acc", SecurityCryptoHelper.encryptSensitive(user.savedBank.accountNumber, user.mobileNumber))
        }
        editor.putString("u_${user.mobileNumber}_bank_ifsc", user.savedBank.ifscCode)
        editor.putString("u_${user.mobileNumber}_bank_holder", user.savedBank.holderName)
        editor.putString("u_${user.mobileNumber}_bank_name", user.savedBank.bankName)
        editor.putString("u_${user.mobileNumber}_bank_upi", user.savedBank.upiId)
        editor.putString("u_${user.mobileNumber}_email", user.email)
        editor.putBoolean("u_${user.mobileNumber}_email_alerts", user.emailAlertsEnabled)
        editor.putString("u_${user.mobileNumber}_safe_vault_str", sanitizeMoney(user.safeVaultBalance).toString())
        editor.putLong("u_${user.mobileNumber}_safe_last_at", user.safeLastInterestAt)
        editor.putInt("u_${user.mobileNumber}_checkin_streak", user.dailyCheckInStreak)
        editor.putString("u_${user.mobileNumber}_checkin_date", user.lastCheckInDate)
        editor.putString("u_${user.mobileNumber}_daily_dep_limit_str", sanitizeMoney(user.dailyDepositLimit).toString())
        editor.putString("u_${user.mobileNumber}_avatar_id", user.avatarId.ifBlank { "vip_queen" })
        editor.putString("u_${user.mobileNumber}_custom_avatar_b64", user.customAvatarBase64)
        editor.putString("u_${user.mobileNumber}_kyc_full_name", user.kycFullName)
        if (prevSaved?.kycPanNumber != user.kycPanNumber || !prefs.contains("u_${user.mobileNumber}_kyc_pan")) {
            editor.putString("u_${user.mobileNumber}_kyc_pan", SecurityCryptoHelper.encryptSensitive(user.kycPanNumber, user.mobileNumber))
        }
        if (prevSaved?.kycAadhaarNumber != user.kycAadhaarNumber || !prefs.contains("u_${user.mobileNumber}_kyc_aadhaar")) {
            editor.putString("u_${user.mobileNumber}_kyc_aadhaar", SecurityCryptoHelper.encryptSensitive(user.kycAadhaarNumber, user.mobileNumber))
        }
        editor.putLong("u_${user.mobileNumber}_kyc_submitted_at", user.kycSubmittedAt)
        editor.putString("u_${user.mobileNumber}_kyc_remarks", user.kycRemarks)
        editor.putBoolean("u_${user.mobileNumber}_in_bg", user.isInBackground)
        editor.putLong("u_${user.mobileNumber}_bg_at", user.backgroundedAtMs)
        editor.putLong("u_${user.mobileNumber}_last_active_at", user.lastActiveAtMs)
        editor.putLong("u_${user.mobileNumber}_waiting_at", user.waitingStartedAtMs)
        editor.putLong("u_${user.mobileNumber}_last_bet_at", user.lastBetAtMs)
        editor.putString("u_${user.mobileNumber}_screen_label", user.currentScreenLabel)

        synchronized(userPersistCacheLock) {
            val cachedSet = knownRegisteredMobilesCache ?: run {
                val initialSet = (prefs.getStringSet("registered_user_mobiles", emptySet()) ?: emptySet()).toMutableSet()
                val csv = prefs.getString("registered_mobiles_csv", "") ?: ""
                if (csv.isNotBlank()) {
                    csv.split(",").filterTo(initialSet) { it.isNotBlank() }
                }
                knownRegisteredMobilesCache = initialSet
                initialSet
            }
            if (cachedSet.add(user.mobileNumber)) {
                editor.putStringSet("registered_user_mobiles", HashSet(cachedSet))
                editor.putString("registered_mobiles_csv", cachedSet.joinToString(","))
            }
            lastSavedUserSnapshot[user.mobileNumber] = user
        }

        // Maintain active session ONLY for the currently logged-in user
        if (_currentUser.value?.mobileNumber == user.mobileNumber) {
            editor.putString("active_session_mobile", user.mobileNumber)
        }
        editor.apply()
    }

    fun loadUserFromPrefs(mobile: String): User? {
        val id = prefs.getString("u_${mobile}_id", null) ?: return null
        val storedName = prefs.getString("u_${mobile}_name", "51CLUB VIP Member")
        val storedBankHolder = prefs.getString("u_${mobile}_bank_holder", "") ?: ""
        val storedKycName = prefs.getString("u_${mobile}_kyc_full_name", "") ?: ""
        val bestLocalName = listOfNotNull(storedName, storedKycName, storedBankHolder)
            .map { it.trim() }
            .firstOrNull { !isGenericPlaceholderUserName(it) }
            ?: storedName
        val name = sanitizeUserName(bestLocalName)
        val storedPinHash = prefs.getString("u_${mobile}_pin_hash", null)
        val storedPinEnc = prefs.getString("u_${mobile}_pin_enc", null)
        val legacyPlainPin = prefs.getString("u_${mobile}_pin", null)
        if (!legacyPlainPin.isNullOrBlank()) {
            val migHash = if (storedPinHash != null && SecurityCryptoHelper.verifyPin(legacyPlainPin, storedPinHash)) {
                storedPinHash
            } else {
                SecurityCryptoHelper.hashPin(legacyPlainPin)
            }
            prefs.edit()
                .putString("u_${mobile}_pin_hash", migHash)
                .putString("u_${mobile}_pin_enc", SecurityCryptoHelper.encryptSensitive(legacyPlainPin, mobile))
                .remove("u_${mobile}_pin")
                .apply()
        }
        val pin = when {
            !storedPinEnc.isNullOrBlank() -> SecurityCryptoHelper.decryptSensitive(storedPinEnc, mobile).ifBlank { legacyPlainPin ?: "1234" }
            !legacyPlainPin.isNullOrBlank() -> legacyPlainPin
            else -> "1234"
        }
        val dep = sanitizeMoney(prefs.getString("u_${mobile}_dep_str", null)?.toDoubleOrNull() ?: prefs.getFloat("u_${mobile}_dep", 0.0f).toDouble())
        val win = sanitizeMoney(prefs.getString("u_${mobile}_win_str", null)?.toDoubleOrNull() ?: prefs.getFloat("u_${mobile}_win", 0.0f).toDouble())
        val bon = sanitizeMoney(prefs.getString("u_${mobile}_bon_str", null)?.toDoubleOrNull() ?: prefs.getFloat("u_${mobile}_bon", 0.0f).toDouble())
        val vipStr = prefs.getString("u_${mobile}_vip", "BRONZE") ?: "BRONZE"
        val vip = try { VipTier.valueOf(vipStr) } catch (_: Exception) { VipTier.BRONZE }
        val kycStr = prefs.getString("u_${mobile}_kyc", "NOT_SUBMITTED") ?: "NOT_SUBMITTED"
        val kyc = try { KycStatus.valueOf(kycStr) } catch (_: Exception) { KycStatus.NOT_SUBMITTED }
        val frozen = prefs.getBoolean("u_${mobile}_frozen", false)
        val reason = prefs.getString("u_${mobile}_reason", "") ?: ""
        val games = prefs.getInt("u_${mobile}_games", 0)
        val streak = prefs.getInt("u_${mobile}_streak", 0)
        val won = sanitizeMoney(prefs.getString("u_${mobile}_won_str", null)?.toDoubleOrNull() ?: prefs.getFloat("u_${mobile}_won", 0.0f).toDouble())
        val lost = sanitizeMoney(prefs.getString("u_${mobile}_lost_str", null)?.toDoubleOrNull() ?: prefs.getFloat("u_${mobile}_lost", 0.0f).toDouble())
        val refCode = prefs.getString("u_${mobile}_ref_code", "SG${mobile.takeLast(5)}") ?: "SG${mobile.takeLast(5)}"
        val referrals = prefs.getInt("u_${mobile}_referrals", 0)
        val refEarnings = sanitizeMoney(prefs.getString("u_${mobile}_ref_earnings_str", null)?.toDoubleOrNull() ?: prefs.getFloat("u_${mobile}_ref_earnings", 0.0f).toDouble())
        val refBy = prefs.getString("u_${mobile}_ref_by", "") ?: ""
        val regDate = prefs.getString("u_${mobile}_reg_date", "2026-10-24") ?: "2026-10-24"
        val bankAcc = SecurityCryptoHelper.decryptSensitive(prefs.getString("u_${mobile}_bank_acc", "") ?: "", mobile)
        val bankIfsc = prefs.getString("u_${mobile}_bank_ifsc", "") ?: ""
        val bankHolder = prefs.getString("u_${mobile}_bank_holder", "") ?: ""
        val bankName = prefs.getString("u_${mobile}_bank_name", "") ?: ""
        val bankUpi = prefs.getString("u_${mobile}_bank_upi", "") ?: ""
        val email = prefs.getString("u_${mobile}_email", "") ?: ""
        val emailAlerts = prefs.getBoolean("u_${mobile}_email_alerts", true)
        val safeVaultBal = sanitizeMoney(prefs.getString("u_${mobile}_safe_vault_str", null)?.toDoubleOrNull() ?: 0.0)
        val safeLastAt = prefs.getLong("u_${mobile}_safe_last_at", 0L)
        val checkInStreak = prefs.getInt("u_${mobile}_checkin_streak", 0)
        val lastCheckIn = prefs.getString("u_${mobile}_checkin_date", "") ?: ""
        val dailyDepLimit = sanitizeMoney(prefs.getString("u_${mobile}_daily_dep_limit_str", null)?.toDoubleOrNull() ?: 0.0)
        val avatarId = prefs.getString("u_${mobile}_avatar_id", "vip_queen")?.ifBlank { "vip_queen" } ?: "vip_queen"
        val customAvatarBase64 = prefs.getString("u_${mobile}_custom_avatar_b64", "") ?: ""
        val kycFullName = prefs.getString("u_${mobile}_kyc_full_name", "") ?: ""
        val kycPan = SecurityCryptoHelper.decryptSensitive(prefs.getString("u_${mobile}_kyc_pan", "") ?: "", mobile)
        val kycAadhaar = SecurityCryptoHelper.decryptSensitive(prefs.getString("u_${mobile}_kyc_aadhaar", "") ?: "", mobile)
        val kycSubmittedAt = prefs.getLong("u_${mobile}_kyc_submitted_at", 0L)
        val kycRemarks = prefs.getString("u_${mobile}_kyc_remarks", "") ?: ""
        val isInBackground = prefs.getBoolean("u_${mobile}_in_bg", false)
        val backgroundedAtMs = prefs.getLong("u_${mobile}_bg_at", 0L)
        val lastActiveAtMs = prefs.getLong("u_${mobile}_last_active_at", 0L)
        val waitingStartedAtMs = prefs.getLong("u_${mobile}_waiting_at", 0L)
        val lastBetAtMs = prefs.getLong("u_${mobile}_last_bet_at", 0L)
        val currentScreenLabel = prefs.getString("u_${mobile}_screen_label", "") ?: ""

        val loaded = User(
            id = id,
            name = name,
            mobileNumber = mobile,
            securityPin = pin,
            wallet = Wallet(depositBalance = dep, winningsBalance = win, bonusBalance = bon),
            vipTier = vip,
            kycStatus = kyc,
            isFrozen = frozen,
            freezeReason = reason,
            totalGamesPlayed = games,
            winStreak = streak,
            totalWonAmount = won,
            totalLostAmount = lost,
            referralCode = refCode,
            totalReferrals = referrals,
            referralEarnings = refEarnings,
            referredBy = refBy,
            registeredDate = regDate,
            savedBank = SavedBankAccount(
                accountNumber = bankAcc,
                ifscCode = bankIfsc,
                holderName = bankHolder,
                bankName = bankName,
                upiId = bankUpi
            ),
            email = email,
            emailAlertsEnabled = emailAlerts,
            safeVaultBalance = safeVaultBal,
            safeLastInterestAt = safeLastAt,
            dailyCheckInStreak = checkInStreak,
            lastCheckInDate = lastCheckIn,
            dailyDepositLimit = dailyDepLimit,
            avatarId = avatarId,
            customAvatarBase64 = customAvatarBase64,
            kycFullName = kycFullName,
            kycPanNumber = kycPan,
            kycAadhaarNumber = kycAadhaar,
            kycSubmittedAt = kycSubmittedAt,
            kycRemarks = kycRemarks,
            isInBackground = isInBackground,
            backgroundedAtMs = backgroundedAtMs,
            lastActiveAtMs = lastActiveAtMs,
            waitingStartedAtMs = waitingStartedAtMs,
            lastBetAtMs = lastBetAtMs,
            currentScreenLabel = currentScreenLabel
        )
        synchronized(userPersistCacheLock) {
            lastSavedUserSnapshot[mobile] = loaded
            val latestPinHash = prefs.getString("u_${mobile}_pin_hash", null)
            if (!latestPinHash.isNullOrBlank()) {
                lastSavedPinHashCache[mobile] = pin to latestPinHash
            }
        }
        return loaded
    }

    /**
     * Requirement: "Acount refress karne ke bad logout na ho Loging karne ka ballence jitana acount me rahega utana show karana chahiye"
     * Explicit refresh function to synchronize latest wallet balances without ever logging the user out.
     */
    fun refreshUserBalance(): Result<User> {
        val cur = _currentUser.value
        val mobile = cur?.mobileNumber ?: prefs.getString("active_session_mobile", null)
        if (mobile.isNullOrBlank()) {
            return Result.failure(Exception("Please login or sign up first"))
        }
        val localUser = loadUserFromPrefs(mobile) ?: _allUsers.value.find { it.mobileNumber == mobile }

        val userToUpdate = when {
            cur != null && localUser != null -> {
                val maxDep = Math.max(cur.wallet.depositBalance, localUser.wallet.depositBalance)
                val maxWin = Math.max(cur.wallet.winningsBalance, localUser.wallet.winningsBalance)
                val maxBon = Math.max(cur.wallet.bonusBalance, localUser.wallet.bonusBalance)
                cur.copy(
                    wallet = Wallet(depositBalance = maxDep, winningsBalance = maxWin, bonusBalance = maxBon)
                )
            }
            localUser != null -> localUser
            cur != null -> cur
            else -> return Result.failure(Exception("Account not found. Please login or sign up."))
        }

        _currentUser.value = userToUpdate
        prefs.edit().putString("active_session_mobile", userToUpdate.mobileNumber).commit()
        saveUserLocal(userToUpdate)
        syncUserToCloud(userToUpdate)
        if (!isAdminMonitorOnly) {
            setupUserDocListener(userToUpdate.mobileNumber)
            reconcilePlayerBalanceWithCloud()
        }
        return Result.success(userToUpdate)
    }

    // =========================================================================
    // AUTH & USER SESSIONS
    // =========================================================================

    /**
     * Requirement: "Logout hone ke bad loging kare to vahi game I'd show hona chahiye jitana balence rahega iatna show ho jaye"
     * Requirement: "Refar ka link bhi ho, 1 refer 100 rupees"
     */
    fun registerUser(
        name: String,
        mobile: String,
        pin: String,
        referralCode: String = "",
        email: String = "",
        emailAlertsEnabled: Boolean = true
    ): Result<User> {
        val cleanMobile = mobile.trim()
        if (cleanMobile.length != 10) {
            return Result.failure(Exception("Please enter a valid 10-digit mobile number"))
        }
        if (name.isBlank()) {
            return Result.failure(Exception("Please enter your name"))
        }
        if (pin.length < 4) {
            return Result.failure(Exception("Password/PIN must be at least 4 characters"))
        }
        val cleanEmail = email.trim()
        if (cleanEmail.isNotBlank() && !GmailAlertSender.isValidEmail(cleanEmail)) {
            return Result.failure(Exception("Kripya sahi Gmail ID dalein (e.g. name@gmail.com)"))
        }

        val existing = _allUsers.value.find { it.mobileNumber == cleanMobile } ?: loadUserFromPrefs(cleanMobile)
        if (existing != null) {
            return Result.failure(Exception("This mobile number is already registered! Please switch to Login."))
        }

        val cleanRef = extractReferralCode(referralCode)
        var welcomeBonus = 0.0
        var referredByMobile = ""
        val refEnabled = _adminConfig.value.isReferralEnabled
        val configuredRefBonus = _adminConfig.value.defaultReferralBonus.coerceAtLeast(0.0)

        // Referral reward: uses Admin-configured referral bonus when enabled
        val localReferrer = if (cleanRef.isNotBlank() && refEnabled) {
            val cleanRefDigits = cleanRef.filter { it.isDigit() }.takeLast(10)
            _allUsers.value.find {
                it.referralCode.equals(cleanRef, ignoreCase = true) ||
                    (cleanRefDigits.length == 10 && it.mobileNumber == cleanRefDigits)
            } ?: (if (cleanRefDigits.length == 10) loadUserFromPrefs(cleanRefDigits) else null)
        } else null

        if (cleanRef.isNotBlank() && !refEnabled) {
            referredByMobile = "FAILED"
        } else if (localReferrer != null && localReferrer.mobileNumber != cleanMobile) {
            referredByMobile = localReferrer.mobileNumber
            val updatedReferrer = localReferrer.copy(
                wallet = localReferrer.wallet.copy(bonusBalance = localReferrer.wallet.bonusBalance + configuredRefBonus),
                totalReferrals = localReferrer.totalReferrals + 1,
                referralEarnings = localReferrer.referralEarnings + configuredRefBonus
            )
            updateUserInList(updatedReferrer)
            syncUserToCloud(updatedReferrer, isAdminAction = true)

            addTransaction(
                TransactionRecord(
                    id = "REF-${System.currentTimeMillis() % 100000}",
                    userName = localReferrer.name,
                    userMobile = localReferrer.mobileNumber,
                    type = TransactionType.GAME_WIN,
                    amount = configuredRefBonus,
                    status = TransactionStatus.APPROVED,
                    paymentMethod = "Referral Bonus",
                    remarks = "1 Refer = ₹${configuredRefBonus.toInt()} reward for inviting $name ($cleanMobile)"
                )
            )
            welcomeBonus = configuredRefBonus
        }

        val newUser = User(
            id = "SG-${Random.nextInt(1000, 9999)}",
            name = name.trim(),
            mobileNumber = cleanMobile,
            securityPin = pin.trim(),
            wallet = Wallet(depositBalance = 0.0, winningsBalance = 0.0, bonusBalance = welcomeBonus),
            vipTier = VipTier.BRONZE,
            kycStatus = KycStatus.NOT_SUBMITTED,
            referralCode = "SG${cleanMobile.takeLast(5)}",
            referredBy = referredByMobile,
            registeredDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()),
            email = cleanEmail,
            emailAlertsEnabled = emailAlertsEnabled
        )

        _allUsers.value = _allUsers.value + newUser
        _currentUser.value = newUser
        saveUserLocal(newUser)
        prefs.edit()
            .putString("active_session_mobile", newUser.mobileNumber)
            .putString("last_biometric_mobile", newUser.mobileNumber)
            .commit()
        _lastBiometricMobile.value = newUser.mobileNumber
        logAudit("USER_SIGNUP", newUser.mobileNumber, "New player registered. Game ID: ${newUser.id}, Gmail: ${cleanEmail.ifBlank { "None" }}, Referral Bonus: ₹$welcomeBonus")

        if (cleanRef.isNotBlank() && !refEnabled) {
            addTransaction(
                TransactionRecord(
                    id = "REFFAIL-${System.currentTimeMillis() % 100000}",
                    userName = newUser.name,
                    userMobile = newUser.mobileNumber,
                    type = TransactionType.WITHDRAWAL,
                    amount = 0.0,
                    status = TransactionStatus.REJECTED,
                    paymentMethod = "Refer Failed ❌",
                    remarks = "Refer code '$cleanRef' failed: Refer & Earn abhi Admin dwara band hai"
                )
            )
            logAudit("REFER_FAILED_SIGNUP", newUser.mobileNumber, "Signup referral code $cleanRef marked FAILED (disabled by Admin)")
        } else if (welcomeBonus > 0) {
            addTransaction(
                TransactionRecord(
                    id = "WEL-${System.currentTimeMillis() % 100000}",
                    userName = newUser.name,
                    userMobile = newUser.mobileNumber,
                    type = TransactionType.GAME_WIN,
                    amount = welcomeBonus,
                    status = TransactionStatus.APPROVED,
                    paymentMethod = "Welcome Bonus",
                    remarks = "Welcome Referral Bonus ₹${welcomeBonus.toInt()} applied using code $cleanRef"
                )
            )
        }

        syncUserToCloud(newUser)
        setupUserDocListener(newUser.mobileNumber)

        // On a fresh device install, referrer may only exist in Firestore cloud: resolve & credit automatically
        if (cleanRef.isNotBlank() && refEnabled && localReferrer == null) {
            applyReferralCodeInSettings(cleanRef) { }
        }

        return Result.success(newUser)
    }

    fun findKnownAccountByMobile(mobile: String): User? {
        val cleanMobile = mobile.filter { it.isDigit() }.takeLast(10)
        if (cleanMobile.length != 10) return null
        return loadUserFromPrefs(cleanMobile)
            ?: _allUsers.value.find {
                it.mobileNumber.filter { ch -> ch.isDigit() }.takeLast(10) == cleanMobile
            }
    }

    fun lookupAccountForLogin(mobile: String, onResult: (User?) -> Unit) {
        val cleanMobile = mobile.filter { it.isDigit() }.takeLast(10)
        if (cleanMobile.length != 10) {
            onResult(null)
            return
        }
        val local = findKnownAccountByMobile(cleanMobile)
        val fs = firestore
        if (fs == null) {
            onResult(local)
            return
        }
        if (local != null && !isGenericPlaceholderUserName(local.name)) {
            onResult(local)
        }
        fs.collection("users").document(cleanMobile).get()
            .addOnSuccessListener { doc ->
                val parsed = if (doc.exists()) parseFirestoreUserDoc(doc) else null
                if (parsed != null) {
                    val resolved = if (local != null && isGenericPlaceholderUserName(parsed.name) && !isGenericPlaceholderUserName(local.name)) {
                        parsed.copy(name = local.name)
                    } else parsed
                    updateUserInList(resolved)
                    saveUserLocal(resolved)
                    onResult(resolved)
                } else {
                    fs.collection("users").whereEqualTo("mobileNumber", cleanMobile).limit(1).get()
                        .addOnSuccessListener { qs ->
                            val matched = qs.documents.firstOrNull()?.let { parseFirestoreUserDoc(it) }
                            if (matched != null) {
                                updateUserInList(matched)
                                saveUserLocal(matched)
                            }
                            onResult(matched ?: local)
                        }
                        .addOnFailureListener { onResult(local) }
                }
            }
            .addOnFailureListener {
                onResult(local)
            }
    }

    fun loginWithCredentials(mobile: String, pinOrOtp: String): Result<User> {
        val normalizedDigits = mobile.filter { it.isDigit() }.takeLast(10)
        val cleanMobile = if (normalizedDigits.length == 10) normalizedDigits else mobile.trim()
        if (cleanMobile.length != 10) {
            return Result.failure(Exception("Please enter a valid 10-digit mobile number"))
        }

        // Always load freshest saved user from storage so real MRP balance and name are preserved across logout/login
        val saved = loadUserFromPrefs(cleanMobile)
        val existing = saved ?: findKnownAccountByMobile(cleanMobile)
        if (saved != null) {
            updateUserInList(saved)
        }

        if (existing != null) {
            if (existing.isFrozen) {
                return Result.failure(Exception("Account is suspended: ${existing.freezeReason}"))
            }
            val cleanPinInput = pinOrOtp.trim()
            if (cleanPinInput.isBlank()) {
                return Result.failure(Exception("Password / PIN zaroori hai! Kripya apna password dalein."))
            }
            val storedHash = prefs.getString("u_${cleanMobile}_pin_hash", null)
            val pinValid = if (!storedHash.isNullOrBlank()) {
                SecurityCryptoHelper.verifyPin(cleanPinInput, storedHash)
            } else {
                SecurityCryptoHelper.verifyPin(cleanPinInput, existing.securityPin)
            }
            if (!pinValid) {
                return Result.failure(Exception("Galat Password / PIN! Kripya sahi password dalein."))
            }

            // CRITICAL: Preserve exact Game ID and exact existing REAL MRP Wallet balance!
            val loggedIn = saved ?: existing
            _currentUser.value = loggedIn
            prefs.edit()
                .putString("active_session_mobile", loggedIn.mobileNumber)
                .putString("last_biometric_mobile", loggedIn.mobileNumber)
                .commit()
            _lastBiometricMobile.value = loggedIn.mobileNumber
            logAudit("USER_LOGIN", loggedIn.mobileNumber, "User logged in with Game ID: ${loggedIn.id}, Real Balance: ₹${loggedIn.wallet.totalBalance}")
            syncUserToCloud(loggedIn)
            setupUserDocListener(loggedIn.mobileNumber)
            saveUserLocal(loggedIn)
            reconcilePlayerApprovedDepositNotifications(loggedIn)
            return Result.success(loggedIn)
        } else {
            // Auto register if user does not exist yet
            return loginWithMobile(cleanMobile, "Player ${cleanMobile.takeLast(4)}")
        }
    }

    data class ForgotPasswordAccountInfo(
        val mobileNumber: String,
        val name: String,
        val gameId: String,
        val email: String,
        val isFrozen: Boolean = false,
        val freezeReason: String = ""
    )

    fun lookupAccountForPasswordReset(
        mobile: String,
        onResult: (Result<ForgotPasswordAccountInfo>) -> Unit
    ) {
        val cleanMobile = mobile.filter { it.isDigit() }.takeLast(10)
        if (cleanMobile.length != 10) {
            onResult(Result.failure(Exception("Please enter a valid 10-digit mobile number")))
            return
        }

        val local = loadUserFromPrefs(cleanMobile) ?: _allUsers.value.find { it.mobileNumber == cleanMobile }
        if (local != null) {
            if (local.isFrozen) {
                onResult(Result.failure(Exception("Account is suspended: ${local.freezeReason}")))
                return
            }
            onResult(
                Result.success(
                    ForgotPasswordAccountInfo(
                        mobileNumber = local.mobileNumber,
                        name = local.name,
                        gameId = local.id,
                        email = local.email,
                        isFrozen = local.isFrozen,
                        freezeReason = local.freezeReason
                    )
                )
            )
            return
        }

        val fs = firestore
        if (fs == null) {
            onResult(Result.failure(Exception("No registered account found for +91 $cleanMobile. Please Sign Up first.")))
            return
        }

        fs.collection("users").document(cleanMobile).get()
            .addOnSuccessListener { doc ->
                val parsed = if (doc.exists()) parseFirestoreUserDoc(doc) else null
                if (parsed == null) {
                    onResult(Result.failure(Exception("No registered account found for +91 $cleanMobile. Please Sign Up first.")))
                } else {
                    updateUserInList(parsed)
                    saveUserLocal(parsed)
                    if (parsed.isFrozen) {
                        onResult(Result.failure(Exception("Account is suspended: ${parsed.freezeReason}")))
                    } else {
                        onResult(
                            Result.success(
                                ForgotPasswordAccountInfo(
                                    mobileNumber = parsed.mobileNumber,
                                    name = parsed.name,
                                    gameId = parsed.id,
                                    email = parsed.email,
                                    isFrozen = parsed.isFrozen,
                                    freezeReason = parsed.freezeReason
                                )
                            )
                        )
                    }
                }
            }
            .addOnFailureListener { e ->
                onResult(Result.failure(Exception(e.localizedMessage ?: "Failed to check account. Please check internet connection.")))
            }
    }

    fun verifyAccountOwnershipForReset(
        mobile: String,
        verificationInput: String
    ): Result<ForgotPasswordAccountInfo> {
        val cleanMobile = mobile.filter { it.isDigit() }.takeLast(10)
        val cleanInput = verificationInput.trim()
        if (cleanMobile.length != 10) {
            return Result.failure(Exception("Please enter a valid 10-digit mobile number"))
        }
        if (cleanInput.isBlank()) {
            return Result.failure(Exception("Please enter your Registered Name, Gmail ID, or Game ID"))
        }
        val existing = loadUserFromPrefs(cleanMobile) ?: _allUsers.value.find { it.mobileNumber == cleanMobile }
            ?: return Result.failure(Exception("Account not found for +91 $cleanMobile"))
        if (existing.isFrozen) {
            return Result.failure(Exception("Account is suspended: ${existing.freezeReason}"))
        }

        val matchesName = existing.name.trim().equals(cleanInput, ignoreCase = true)
        val matchesGameId = existing.id.trim().equals(cleanInput, ignoreCase = true)
        val matchesEmail = existing.email.isNotBlank() && existing.email.trim().equals(cleanInput, ignoreCase = true)
        val matchesReferral = existing.referralCode.isNotBlank() && existing.referralCode.trim().equals(cleanInput, ignoreCase = true)

        return if (matchesName || matchesGameId || matchesEmail || matchesReferral) {
            Result.success(
                ForgotPasswordAccountInfo(
                    mobileNumber = existing.mobileNumber,
                    name = existing.name,
                    gameId = existing.id,
                    email = existing.email
                )
            )
        } else {
            Result.failure(Exception("Details match nahi hui! Sahi Registered Name, Gmail ID, ya Game ID (${existing.id.take(3)}***) dalein."))
        }
    }

    fun resetUserPassword(
        mobile: String,
        newPassword: String
    ): Result<User> {
        val cleanMobile = mobile.filter { it.isDigit() }.takeLast(10)
        val cleanPin = newPassword.trim()
        if (cleanMobile.length != 10) {
            return Result.failure(Exception("Please enter a valid 10-digit mobile number"))
        }
        if (cleanPin.length < 4) {
            return Result.failure(Exception("New Password/PIN must be at least 4 characters"))
        }
        val existing = loadUserFromPrefs(cleanMobile) ?: _allUsers.value.find { it.mobileNumber == cleanMobile }
            ?: return Result.failure(Exception("No registered account found for +91 $cleanMobile"))
        if (existing.isFrozen) {
            return Result.failure(Exception("Account is suspended: ${existing.freezeReason}"))
        }

        val updated = existing.copy(securityPin = cleanPin)
        updateUserInList(updated)
        if (_currentUser.value?.mobileNumber == cleanMobile) {
            _currentUser.value = updated
        }
        saveUserLocal(updated)
        syncUserToCloud(updated)
        logAudit("USER_PASSWORD_RESET", cleanMobile, "User reset account Password/PIN for Game ID: ${updated.id}")
        return Result.success(updated)
    }

    fun changeLoggedInUserPassword(
        currentPasswordOrPin: String,
        newPassword: String
    ): Result<User> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val cleanCurrent = currentPasswordOrPin.trim()
        val storedHash = prefs.getString("u_${user.mobileNumber}_pin_hash", null)
        val valid = if (!storedHash.isNullOrBlank()) {
            SecurityCryptoHelper.verifyPin(cleanCurrent, storedHash)
        } else {
            SecurityCryptoHelper.verifyPin(cleanCurrent, user.securityPin)
        }
        if (!valid) {
            return Result.failure(Exception("Current Password/PIN galat hai!"))
        }
        return resetUserPassword(user.mobileNumber, newPassword)
    }

    fun loginWithMobile(mobile: String, name: String = "Player"): Result<User> {
        val digits = mobile.filter { it.isDigit() }.takeLast(10)
        val cleanMobile = if (digits.length == 10) digits else mobile.trim()
        if (cleanMobile.length < 10) {
            return Result.failure(Exception("Please enter a valid 10-digit mobile number"))
        }

        val existing = findKnownAccountByMobile(cleanMobile)
        val isBrandNewLocal = existing == null
        val user = if (existing != null) {
            if (existing.isFrozen) {
                return Result.failure(Exception("Account is suspended: ${existing.freezeReason}"))
            }
            if (!isGenericPlaceholderUserName(name) && isGenericPlaceholderUserName(existing.name)) {
                existing.copy(name = sanitizeUserName(name)).also {
                    updateUserInList(it)
                }
            } else {
                existing
            }
        } else {
            val newUser = User(
                id = "SG-${Random.nextInt(1000, 9999)}",
                name = if (name.isNotBlank()) name else "Player ${cleanMobile.takeLast(4)}",
                mobileNumber = cleanMobile,
                wallet = Wallet(depositBalance = 0.0, winningsBalance = 0.0, bonusBalance = 0.0),
                vipTier = VipTier.BRONZE,
                kycStatus = KycStatus.NOT_SUBMITTED,
                referralCode = "SG${cleanMobile.takeLast(5)}"
            )
            _allUsers.value = sortUsersForDisplay(_allUsers.value + newUser)
            newUser
        }

        _currentUser.value = user
        prefs.edit().putString("active_session_mobile", user.mobileNumber).commit()
        logAudit("USER_LOGIN", user.mobileNumber, "User logged in. Game ID ${user.id}, Balance ₹${user.wallet.totalBalance}")
        saveUserLocal(user)
        reconcilePlayerApprovedDepositNotifications(user)

        if (isBrandNewLocal && firestore != null) {
            // Check Firestore first (by docId or mobileNumber field) so returning old users restore name, ID & balance
            fun applyOrUpload(doc: DocumentSnapshot?) {
                val cloudUser = if (doc != null && doc.exists()) parseFirestoreUserDoc(doc) else null
                if (cloudUser != null) {
                    _currentUser.value = cloudUser
                    updateUserInList(cloudUser)
                    saveUserLocal(cloudUser)
                    _allUsers.value = sortUsersForDisplay(_allUsers.value)
                } else {
                    firestore!!.collection("users").whereEqualTo("mobileNumber", cleanMobile).limit(1).get()
                        .addOnSuccessListener { qs ->
                            val matched = qs.documents.firstOrNull()?.let { parseFirestoreUserDoc(it) }
                            if (matched != null) {
                                _currentUser.value = matched
                                updateUserInList(matched)
                                saveUserLocal(matched)
                                _allUsers.value = sortUsersForDisplay(_allUsers.value)
                            } else {
                                syncUserToCloud(user)
                            }
                        }
                        .addOnFailureListener { syncUserToCloud(user) }
                }
            }
            firestore!!.collection("users").document(cleanMobile).get(Source.SERVER)
                .addOnSuccessListener { doc -> applyOrUpload(doc) }
                .addOnFailureListener {
                    firestore!!.collection("users").document(cleanMobile).get()
                        .addOnSuccessListener { doc -> applyOrUpload(doc) }
                }
        } else {
            syncUserToCloud(user)
        }
        setupUserDocListener(user.mobileNumber)
        processHourlyProfitAutoCredits()

        return Result.success(user)
    }

    private fun readFirestoreDouble(doc: DocumentSnapshot, field: String): Double? {
        val raw = doc.get(field) ?: return null
        return when (raw) {
            is Number -> raw.toDouble()
            is String -> raw.toDoubleOrNull()
            else -> null
        }
    }

    private fun readFirestoreLong(doc: DocumentSnapshot, field: String): Long? {
        val raw = doc.get(field) ?: return null
        return when (raw) {
            is Number -> raw.toLong()
            is String -> raw.toLongOrNull()
            else -> null
        }
    }

    private fun readFirestoreBoolean(doc: DocumentSnapshot, field: String): Boolean? {
        val raw = doc.get(field) ?: return null
        return when (raw) {
            is Boolean -> raw
            is String -> raw.equals("true", ignoreCase = true)
            is Number -> raw.toInt() != 0
            else -> null
        }
    }

    private fun readFirestoreString(doc: DocumentSnapshot, field: String): String? {
        val raw = doc.get(field) ?: return null
        return raw as? String ?: raw.toString()
    }

    internal fun parseFirestoreUserDoc(
        doc: DocumentSnapshot,
        existingUsersByMobile: Map<String, User>? = null,
        txnFallbackNamesByMobile: Map<String, String>? = null
    ): User? {
        return try {
            val rawMobile = readFirestoreString(doc, "mobileNumber")?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?: readFirestoreString(doc, "mobile")?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?: readFirestoreString(doc, "phone")?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?: readFirestoreString(doc, "phoneNumber")?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?: readFirestoreString(doc, "userMobile")?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?: readFirestoreString(doc, "mobile_number")?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?: doc.id.trim()
            if (rawMobile.isBlank()) return null

            val normalized10 = rawMobile.filter { it.isDigit() }.takeLast(10)
            val mobile = if (normalized10.length == 10) normalized10 else rawMobile
            val local = if (existingUsersByMobile != null) {
                existingUsersByMobile[mobile]
                    ?: (if (rawMobile != mobile) existingUsersByMobile[rawMobile] else null)
            } else {
                loadUserFromPrefs(mobile)
                    ?: (if (rawMobile != mobile) loadUserFromPrefs(rawMobile) else null)
                    ?: _allUsers.value.find { it.mobileNumber == mobile || it.mobileNumber.filter { ch -> ch.isDigit() }.takeLast(10) == mobile }
            }
            val id = readFirestoreString(doc, "id")?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?: readFirestoreString(doc, "userId")?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) }
                ?: (local?.id ?: "51C-${mobile.takeLast(4)}")
            val txnFallbackName = if (txnFallbackNamesByMobile != null) {
                txnFallbackNamesByMobile[mobile] ?: txnFallbackNamesByMobile[rawMobile]
            } else {
                _transactions.value
                    .firstOrNull {
                        (it.userMobile == mobile || it.userMobile.filter { ch -> ch.isDigit() }.takeLast(10) == mobile) &&
                            !isGenericPlaceholderUserName(it.userName)
                    }?.userName
            }
            val candidateNames = listOfNotNull(
                readFirestoreString(doc, "name"),
                readFirestoreString(doc, "userName"),
                readFirestoreString(doc, "username"),
                readFirestoreString(doc, "playerName"),
                readFirestoreString(doc, "fullName"),
                readFirestoreString(doc, "full_name"),
                readFirestoreString(doc, "user_name"),
                readFirestoreString(doc, "displayName"),
                readFirestoreString(doc, "accountName"),
                readFirestoreString(doc, "account_name"),
                readFirestoreString(doc, "customerName"),
                readFirestoreString(doc, "kycFullName"),
                readFirestoreString(doc, "bankHolderName"),
                readFirestoreString(doc, "holderName"),
                local?.name,
                txnFallbackName
            ).map { it.trim() }.filter { it.isNotBlank() && !it.equals("null", true) && !it.equals("undefined", true) }
            val bestRealName = candidateNames.firstOrNull { !isGenericPlaceholderUserName(it) }
                ?: candidateNames.firstOrNull()
                ?: "Player ${mobile.takeLast(4)}"
            val name = sanitizeUserName(bestRealName)
            val pin = readFirestoreString(doc, "securityPin")?.takeIf { it.isNotBlank() }
                ?: (local?.securityPin ?: "1234")

            val nestedWallet = doc.get("wallet") as? Map<*, *>
            val rawDep = readFirestoreDouble(doc, "depositBalance")
                ?: (nestedWallet?.get("depositBalance") as? Number)?.toDouble()
                ?: readFirestoreDouble(doc, "walletBalance")
                ?: readFirestoreDouble(doc, "balance")
            val rawWin = readFirestoreDouble(doc, "winningsBalance")
                ?: (nestedWallet?.get("winningsBalance") as? Number)?.toDouble()
            val rawBon = readFirestoreDouble(doc, "bonusBalance")
                ?: (nestedWallet?.get("bonusBalance") as? Number)?.toDouble()
            val rawRefEarn = readFirestoreDouble(doc, "referralEarnings")

            val dep = sanitizeMoney(rawDep ?: local?.wallet?.depositBalance)
            val win = sanitizeMoney(rawWin ?: local?.wallet?.winningsBalance)
            val bon = sanitizeMoney(rawBon ?: local?.wallet?.bonusBalance)
            val refEarn = sanitizeMoney(rawRefEarn ?: local?.referralEarnings)

            // Auto-repair corrupted Infinity / NaN balances in Firestore
            if ((rawDep != null && !rawDep.isFinite()) ||
                (rawWin != null && !rawWin.isFinite()) ||
                (rawBon != null && !rawBon.isFinite()) ||
                (rawRefEarn != null && !rawRefEarn.isFinite())
            ) {
                firestore?.collection("users")?.document(mobile)?.update(
                    mapOf(
                        "depositBalance" to dep,
                        "winningsBalance" to win,
                        "bonusBalance" to bon,
                        "referralEarnings" to refEarn
                    )
                )
            }

            val vipStr = readFirestoreString(doc, "vipTier")
            val vipTier = if (!vipStr.isNullOrBlank()) {
                try { VipTier.valueOf(vipStr) } catch (_: Exception) { local?.vipTier ?: VipTier.BRONZE }
            } else {
                local?.vipTier ?: VipTier.BRONZE
            }
            val kycStr = readFirestoreString(doc, "kycStatus")
            val kycStatus = if (!kycStr.isNullOrBlank()) {
                try { KycStatus.valueOf(kycStr) } catch (_: Exception) { local?.kycStatus ?: KycStatus.NOT_SUBMITTED }
            } else {
                local?.kycStatus ?: KycStatus.NOT_SUBMITTED
            }

            val isFrozen = readFirestoreBoolean(doc, "isFrozen") ?: (local?.isFrozen ?: false)
            val freezeReason = readFirestoreString(doc, "freezeReason") ?: (local?.freezeReason ?: "")
            val refCode = readFirestoreString(doc, "referralCode")?.takeIf { it.isNotBlank() }
                ?: (local?.referralCode ?: "SG${mobile.takeLast(5)}")
            val totalRef = readFirestoreLong(doc, "totalReferrals")?.toInt() ?: (local?.totalReferrals ?: 0)
            val referredBy = readFirestoreString(doc, "referredBy") ?: (local?.referredBy ?: "")
            val totalGames = readFirestoreLong(doc, "totalGamesPlayed")?.toInt() ?: (local?.totalGamesPlayed ?: 0)
            val winStreak = readFirestoreLong(doc, "winStreak")?.toInt() ?: (local?.winStreak ?: 0)
            val totalWon = sanitizeMoney(readFirestoreDouble(doc, "totalWonAmount") ?: local?.totalWonAmount)
            val totalLost = sanitizeMoney(readFirestoreDouble(doc, "totalLostAmount") ?: local?.totalLostAmount)
            val regDate = readFirestoreString(doc, "registeredDate")?.takeIf { it.isNotBlank() }
                ?: (local?.registeredDate ?: "2026-10-24")

            val bankAcc = readFirestoreString(doc, "bankAccountNumber") ?: (local?.savedBank?.accountNumber ?: "")
            val bankIfsc = readFirestoreString(doc, "bankIfsc") ?: (local?.savedBank?.ifscCode ?: "")
            val bankHolder = readFirestoreString(doc, "bankHolderName") ?: (local?.savedBank?.holderName ?: "")
            val bankName = readFirestoreString(doc, "bankName") ?: (local?.savedBank?.bankName ?: "")
            val bankUpi = readFirestoreString(doc, "upiId") ?: (local?.savedBank?.upiId ?: "")
            val email = readFirestoreString(doc, "email") ?: (local?.email ?: "")
            val emailAlertsEnabled = readFirestoreBoolean(doc, "emailAlertsEnabled") ?: (local?.emailAlertsEnabled ?: true)
            val safeVaultBalance = sanitizeMoney(readFirestoreDouble(doc, "safeVaultBalance") ?: local?.safeVaultBalance)
            val safeLastInterestAt = readFirestoreLong(doc, "safeLastInterestAt") ?: (local?.safeLastInterestAt ?: 0L)
            val dailyCheckInStreak = readFirestoreLong(doc, "dailyCheckInStreak")?.toInt() ?: (local?.dailyCheckInStreak ?: 0)
            val lastCheckInDate = readFirestoreString(doc, "lastCheckInDate") ?: (local?.lastCheckInDate ?: "")
            val dailyDepositLimit = sanitizeMoney(readFirestoreDouble(doc, "dailyDepositLimit") ?: local?.dailyDepositLimit)
            val avatarId = readFirestoreString(doc, "avatarId")?.takeIf { it.isNotBlank() }
                ?: (local?.avatarId?.ifBlank { "vip_queen" } ?: "vip_queen")
            val customAvatarBase64 = readFirestoreString(doc, "customAvatarBase64") ?: (local?.customAvatarBase64 ?: "")
            val kycFullName = readFirestoreString(doc, "kycFullName") ?: (local?.kycFullName ?: "")
            val kycPanNumber = readFirestoreString(doc, "kycPanNumber") ?: (local?.kycPanNumber ?: "")
            val kycAadhaarNumber = readFirestoreString(doc, "kycAadhaarNumber") ?: (local?.kycAadhaarNumber ?: "")
            val kycSubmittedAt = readFirestoreLong(doc, "kycSubmittedAt") ?: (local?.kycSubmittedAt ?: 0L)
            val kycRemarks = readFirestoreString(doc, "kycRemarks") ?: (local?.kycRemarks ?: "")
            val isInBackground = readFirestoreBoolean(doc, "isInBackground") ?: (local?.isInBackground ?: false)
            val backgroundedAtMs = readFirestoreLong(doc, "backgroundedAtMs") ?: (local?.backgroundedAtMs ?: 0L)
            val lastActiveAtMs = readFirestoreLong(doc, "lastActiveAtMs") ?: (local?.lastActiveAtMs ?: 0L)
            val waitingStartedAtMs = readFirestoreLong(doc, "waitingStartedAtMs") ?: (local?.waitingStartedAtMs ?: 0L)
            val lastBetAtMs = readFirestoreLong(doc, "lastBetAtMs") ?: (local?.lastBetAtMs ?: 0L)
            val currentScreenLabel = readFirestoreString(doc, "currentScreenLabel") ?: (local?.currentScreenLabel ?: "")

            User(
                id = id,
                name = name,
                mobileNumber = mobile,
                securityPin = pin,
                wallet = Wallet(depositBalance = dep, winningsBalance = win, bonusBalance = bon),
                vipTier = vipTier,
                kycStatus = kycStatus,
                isFrozen = isFrozen,
                freezeReason = freezeReason,
                totalGamesPlayed = totalGames,
                winStreak = winStreak,
                totalWonAmount = totalWon,
                totalLostAmount = totalLost,
                referralCode = refCode,
                totalReferrals = totalRef,
                referralEarnings = refEarn,
                referredBy = referredBy,
                registeredDate = regDate,
                savedBank = SavedBankAccount(
                    accountNumber = bankAcc,
                    ifscCode = bankIfsc,
                    holderName = bankHolder,
                    bankName = bankName,
                    upiId = bankUpi
                ),
                email = email,
                emailAlertsEnabled = emailAlertsEnabled,
                safeVaultBalance = safeVaultBalance,
                safeLastInterestAt = safeLastInterestAt,
                dailyCheckInStreak = dailyCheckInStreak,
                lastCheckInDate = lastCheckInDate,
                dailyDepositLimit = dailyDepositLimit,
                avatarId = avatarId,
                customAvatarBase64 = customAvatarBase64,
                kycFullName = kycFullName,
                kycPanNumber = kycPanNumber,
                kycAadhaarNumber = kycAadhaarNumber,
                kycSubmittedAt = kycSubmittedAt,
                kycRemarks = kycRemarks,
                isInBackground = isInBackground,
                backgroundedAtMs = backgroundedAtMs,
                lastActiveAtMs = lastActiveAtMs,
                waitingStartedAtMs = waitingStartedAtMs,
                lastBetAtMs = lastBetAtMs,
                currentScreenLabel = currentScreenLabel
            )
        } catch (e: Exception) {
            Log.e("GameRepo", "Failed parsing user doc ${doc.id}: ${e.message}")
            null
        }
    }

    private fun sortUsersForDisplay(list: List<User>): List<User> {
        val dummyMobiles = setOf("9876543210", "9823001122", "9711883344")
        return list.distinctBy { it.mobileNumber }
            .sortedWith(
                compareByDescending<User> { it.wallet.totalBalance > 0.0 }
                    .thenByDescending { it.wallet.totalBalance }
                    .thenBy { it.mobileNumber in dummyMobiles }
                    .thenBy { it.name.lowercase() }
            )
    }

    fun forceSyncAllUsersFromCloud(onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        val fs = firestore
        if (fs == null) {
            val errMsg = firestoreInitError ?: "Firebase Firestore available nahi hai"
            _isCloudConnected.value = false
            _cloudSyncError.value = errMsg
            scope.launch(Dispatchers.Main) {
                onResult(false, "❌ $errMsg")
            }
            return
        }

        if (allUsersListener == null || adminConfigListener == null || transactionsListener == null) {
            initCloudSync()
        }

        val completed = java.util.concurrent.atomic.AtomicBoolean(false)

        fun finishError(msg: String) {
            if (!completed.compareAndSet(false, true)) return
            _cloudSyncError.value = msg
            scope.launch(Dispatchers.Main) {
                onResult(false, "❌ Sync error: $msg")
            }
        }

        fun handleSnapshot(docs: List<DocumentSnapshot>, isFromCacheOnly: Boolean = false) {
            val existingUsersByMobile = HashMap<String, User>(_allUsers.value.size * 2)
            _allUsers.value.forEach { existingUser ->
                existingUsersByMobile[existingUser.mobileNumber] = existingUser
                val norm = existingUser.mobileNumber.filter { ch -> ch.isDigit() }.takeLast(10)
                if (norm.length == 10 && !existingUsersByMobile.containsKey(norm)) {
                    existingUsersByMobile[norm] = existingUser
                }
            }
            val txnFallbackNamesByMobile = HashMap<String, String>()
            _transactions.value.forEach { txn ->
                if (txn.userMobile.isNotBlank() && !isGenericPlaceholderUserName(txn.userName)) {
                    val norm = txn.userMobile.filter { ch -> ch.isDigit() }.takeLast(10)
                    val key = if (norm.length == 10) norm else txn.userMobile
                    if (!txnFallbackNamesByMobile.containsKey(key)) {
                        txnFallbackNamesByMobile[key] = txn.userName
                    }
                }
            }
            val cloudUsers = docs.mapNotNull {
                parseFirestoreUserDoc(it, existingUsersByMobile, txnFallbackNamesByMobile)
            }
            if (cloudUsers.isEmpty() && isFromCacheOnly) {
                finishError("Server se connect nahi ho paya — Internet ya Firebase check karein")
                return
            }
            if (!completed.compareAndSet(false, true)) return

            val merged = LinkedHashMap<String, User>()
            cloudUsers.forEach { u ->
                val existingLocal = existingUsersByMobile[u.mobileNumber]
                    ?: loadUserFromPrefs(u.mobileNumber)
                val finalUser = if (
                    existingLocal != null &&
                    isGenericPlaceholderUserName(u.name) &&
                    !isGenericPlaceholderUserName(existingLocal.name)
                ) {
                    u.copy(name = existingLocal.name)
                } else {
                    u
                }
                val pendingAdminWrite = pendingLocalAdminUserWrites[u.mobileNumber]
                val nowMs = System.currentTimeMillis()
                val keepOptimisticAdmin = pendingAdminWrite != null &&
                    (nowMs - pendingAdminWrite.second) < localSyncGuardWindowMs
                if (pendingAdminWrite != null && !keepOptimisticAdmin) {
                    pendingLocalAdminUserWrites.remove(u.mobileNumber)
                }
                val resolvedFinal = if (keepOptimisticAdmin) pendingAdminWrite!!.first else finalUser
                merged[resolvedFinal.mobileNumber] = resolvedFinal
                if (!keepOptimisticAdmin && resolvedFinal != existingLocal) {
                    saveUserLocal(resolvedFinal)
                }
            }
            // Keep active Player session visible if not yet uploaded
            val cur = _currentUser.value
            if (!isAdminMonitorOnly && cur != null && cur.mobileNumber.isNotBlank() && !merged.containsKey(cur.mobileNumber)) {
                merged[cur.mobileNumber] = cur
                syncUserToCloud(cur)
            }
            // Preserve registered non-dummy local users missing from Firestore snapshot
            val dummyMobiles = setOf("9876543210", "9823001122", "9711883344")
            _allUsers.value.forEach { localU ->
                if (localU.mobileNumber.isNotBlank() && !merged.containsKey(localU.mobileNumber)) {
                    if (localU.mobileNumber !in dummyMobiles || localU.wallet.totalBalance > 0.0) {
                        merged[localU.mobileNumber] = localU
                        if (!isAdminMonitorOnly) {
                            syncUserToCloud(localU)
                        }
                    }
                }
            }
            if (merged.isNotEmpty()) {
                val sorted = sortUsersForDisplay(merged.values.toList())
                _allUsers.value = sorted
                if (!isAdminMonitorOnly && cur != null) {
                    sorted.find { it.mobileNumber == cur.mobileNumber || it.id == cur.id }?.let {
                        _currentUser.value = it
                    }
                }
            }
            _isCloudConnected.value = true
            _cloudSyncError.value = null
            _lastUsersSyncEpochMs.value = System.currentTimeMillis()
            scope.launch(Dispatchers.Main) {
                onResult(true, "✅ ${cloudUsers.size} Players live Firestore se sync ho gaye!")
            }
        }

        // Watchdog so UI never stays stuck on Syncing... if network or gRPC stalls
        scope.launch {
            delay(12_000L)
            if (!completed.get() && !_isCloudConnected.value) {
                finishError("Cloud server response timeout — Internet/Firebase check karein")
            }
        }

        // Refresh adminConfig from server and apply snapshot so two devices stay synchronized
        fs.collection("system").document("adminConfig").get(Source.SERVER)
            .addOnSuccessListener(cloudSyncExecutor) { snap ->
                applyAdminConfigSnapshot(snap)
            }
            .addOnFailureListener(cloudSyncExecutor) {
                fs.collection("system").document("adminConfig").get()
                    .addOnSuccessListener(cloudSyncExecutor) { snap -> applyAdminConfigSnapshot(snap) }
            }

        // Refresh transactions from server so Admin Approvals tab updates immediately
        fs.collection("transactions").get(Source.SERVER)
            .addOnSuccessListener(cloudSyncExecutor) { snap -> applyTransactionsSnapshot(snap.documents) }
            .addOnFailureListener(cloudSyncExecutor) {
                fs.collection("transactions").get()
                    .addOnSuccessListener(cloudSyncExecutor) { snap -> applyTransactionsSnapshot(snap.documents) }
            }

        fs.collection("users").get(Source.SERVER)
            .addOnSuccessListener(cloudSyncExecutor) { snapshot -> handleSnapshot(snapshot.documents, isFromCacheOnly = false) }
            .addOnFailureListener(cloudSyncExecutor) { serverErr ->
                fs.collection("users").get()
                    .addOnSuccessListener(cloudSyncExecutor) { fallbackSnap ->
                        val cacheEmpty = fallbackSnap.metadata.isFromCache && fallbackSnap.documents.isEmpty()
                        if (cacheEmpty) {
                            val msg = serverErr.localizedMessage ?: "Cloud server unreachable"
                            finishError(msg)
                        } else {
                            handleSnapshot(fallbackSnap.documents, isFromCacheOnly = fallbackSnap.metadata.isFromCache)
                        }
                    }
                    .addOnFailureListener(cloudSyncExecutor) { err ->
                        val msg = err.localizedMessage ?: serverErr.localizedMessage ?: "Cloud fetch failed"
                        finishError(msg)
                    }
            }
    }

    private fun reconcilePlayerBalanceWithCloud() {
        if (isAdminMonitorOnly) return
        val fs = firestore ?: return
        val cur = _currentUser.value ?: return
        if (cur.mobileNumber.isBlank()) return

        fun applyDoc(doc: DocumentSnapshot) {
            if (!doc.exists()) {
                // Player exists locally (e.g. ₹17,157) but was never uploaded to Firestore -> push immediately!
                syncUserToCloud(cur)
                return
            }
            val cloudUser = parseFirestoreUserDoc(doc) ?: return
            val cloudAdminAt = readFirestoreLong(doc, "adminAdjustedAt") ?: 0L
            val cloudUpdatedAt = readFirestoreLong(doc, "lastUpdatedAt") ?: 0L
            val localUpdatedAt = prefs.getLong("u_${cur.mobileNumber}_updated_at", 0L)
            val lastAppliedAdminAt = prefs.getLong("u_${cur.mobileNumber}_applied_admin_at", 0L)
            val hasUnappliedAdminAdjustment = cloudAdminAt > 0L && cloudAdminAt != lastAppliedAdminAt
            val localTotal = sanitizeMoney(cur.wallet.totalBalance)
            val cloudTotal = sanitizeMoney(cloudUser.wallet.totalBalance)

            when {
                hasUnappliedAdminAdjustment || cloudUpdatedAt > localUpdatedAt -> {
                    if (!hasUnappliedAdminAdjustment && cloudTotal == 0.0 && localTotal > 0.0 && cloudAdminAt == 0L) {
                        // Guard against stale 0.0 cloud doc wiping local non-zero player balance
                        syncUserToCloud(cur)
                    } else {
                        _currentUser.value = cloudUser
                        updateUserInList(cloudUser)
                        val editor = prefs.edit()
                        if (cloudUpdatedAt > localUpdatedAt) editor.putLong("u_${cur.mobileNumber}_updated_at", cloudUpdatedAt)
                        if (hasUnappliedAdminAdjustment) editor.putLong("u_${cur.mobileNumber}_applied_admin_at", cloudAdminAt)
                        editor.apply()
                    }
                }
                localTotal != cloudTotal && !hasUnappliedAdminAdjustment -> {
                    syncUserToCloud(cur)
                }
            }
        }

        fs.collection("users").document(cur.mobileNumber).get(Source.SERVER)
            .addOnSuccessListener(cloudSyncExecutor) { doc -> applyDoc(doc) }
            .addOnFailureListener(cloudSyncExecutor) {
                // Fallback to default source or upload local balance if non-zero
                fs.collection("users").document(cur.mobileNumber).get()
                    .addOnSuccessListener(cloudSyncExecutor) { doc -> applyDoc(doc) }
                    .addOnFailureListener(cloudSyncExecutor) {
                        if (cur.wallet.totalBalance > 0.0) {
                            syncUserToCloud(cur)
                        }
                    }
            }
    }

    private fun setupUserDocListener(mobile: String) {
        if (isAdminMonitorOnly || mobile.isBlank()) return
        val fs = firestore ?: return
        userDocListener?.remove()
        userDocListener = fs.collection("users").document(mobile)
            .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                if (error != null) {
                    _cloudSyncError.value = error.localizedMessage ?: "User sync error"
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                _isCloudConnected.value = true
                _cloudSyncError.value = null

                val cur = _currentUser.value ?: return@addSnapshotListener
                if (!snapshot.exists()) {
                    if (!snapshot.metadata.isFromCache && cur.mobileNumber == mobile) {
                        syncUserToCloud(cur)
                    }
                    return@addSnapshotListener
                }

                val cloudUser = parseFirestoreUserDoc(snapshot) ?: return@addSnapshotListener
                val cloudAdminAt = readFirestoreLong(snapshot, "adminAdjustedAt") ?: 0L
                val cloudUpdatedAt = readFirestoreLong(snapshot, "lastUpdatedAt") ?: 0L
                val localUpdatedAt = prefs.getLong("u_${mobile}_updated_at", 0L)
                val lastAppliedAdminAt = prefs.getLong("u_${mobile}_applied_admin_at", 0L)
                val hasUnappliedAdminAdjustment = cloudAdminAt > 0L && cloudAdminAt != lastAppliedAdminAt

                if (!hasUnappliedAdminAdjustment && localUpdatedAt > cloudUpdatedAt && (snapshot.metadata.isFromCache || (localUpdatedAt - cloudUpdatedAt) < 15_000L)) {
                    return@addSnapshotListener
                }

                if (!hasUnappliedAdminAdjustment && cloudUser.wallet.totalBalance == 0.0 && cur.wallet.totalBalance > 0.0 && cloudAdminAt == 0L) {
                    if (!snapshot.metadata.isFromCache) {
                        syncUserToCloud(cur)
                    }
                    return@addSnapshotListener
                }

                val safeResolvedName = if (
                    isGenericPlaceholderUserName(cloudUser.name) &&
                    !isGenericPlaceholderUserName(cur.name)
                ) {
                    cur.name
                } else {
                    cloudUser.name
                }
                val merged = cur.copy(
                    id = cloudUser.id,
                    name = safeResolvedName,
                    wallet = cloudUser.wallet,
                    vipTier = cloudUser.vipTier,
                    kycStatus = cloudUser.kycStatus,
                    isFrozen = cloudUser.isFrozen,
                    freezeReason = cloudUser.freezeReason,
                    email = cloudUser.email,
                    emailAlertsEnabled = cloudUser.emailAlertsEnabled,
                    savedBank = cloudUser.savedBank,
                    totalReferrals = cloudUser.totalReferrals,
                    referralEarnings = cloudUser.referralEarnings,
                    referredBy = cloudUser.referredBy.ifBlank { cur.referredBy },
                    kycFullName = cloudUser.kycFullName.ifBlank { cur.kycFullName },
                    kycPanNumber = cloudUser.kycPanNumber.ifBlank { cur.kycPanNumber },
                    kycAadhaarNumber = cloudUser.kycAadhaarNumber.ifBlank { cur.kycAadhaarNumber },
                    kycSubmittedAt = maxOf(cloudUser.kycSubmittedAt, cur.kycSubmittedAt),
                    kycRemarks = cloudUser.kycRemarks.ifBlank { cur.kycRemarks }
                )
                _currentUser.value = merged
                updateUserInList(merged)
                saveUserLocal(merged)
                if (!snapshot.metadata.isFromCache && safeResolvedName != cloudUser.name) {
                    syncUserToCloud(merged)
                }
                val editor = prefs.edit()
                if (cloudUpdatedAt > localUpdatedAt) {
                    editor.putLong("u_${mobile}_updated_at", cloudUpdatedAt)
                }
                if (hasUnappliedAdminAdjustment) {
                    editor.putLong("u_${mobile}_applied_admin_at", cloudAdminAt)
                }
                editor.apply()
            }
    }

    private fun syncUserToCloud(user: User, isAdminAction: Boolean = false) {
        if (user.mobileNumber.isBlank()) return
        val now = System.currentTimeMillis()
        val localEditor = prefs.edit().putLong("u_${user.mobileNumber}_updated_at", now)
        if (isAdminAction) {
            localEditor.putLong("u_${user.mobileNumber}_applied_admin_at", now)
            pendingLocalAdminUserWrites[user.mobileNumber] = user to now
        }
        localEditor.apply()
        saveUserLocal(user)

        val fs = firestore ?: return
        val safeDep = sanitizeMoney(user.wallet.depositBalance)
        val safeWin = sanitizeMoney(user.wallet.winningsBalance)
        val safeBon = sanitizeMoney(user.wallet.bonusBalance)
        val safeWon = sanitizeMoney(user.totalWonAmount)
        val safeLost = sanitizeMoney(user.totalLostAmount)
        val safeRefEarn = sanitizeMoney(user.referralEarnings)

        val pinHashForCloud = prefs.getString("u_${user.mobileNumber}_pin_hash", null)
            ?: SecurityCryptoHelper.hashPin(user.securityPin)
        val map = hashMapOf<String, Any>(
            "id" to user.id,
            "mobileNumber" to user.mobileNumber,
            "securityPinHash" to pinHashForCloud,
            "depositBalance" to safeDep,
            "winningsBalance" to safeWin,
            "bonusBalance" to safeBon,
            "totalBalance" to (safeDep + safeWin + safeBon),
            "vipTier" to user.vipTier.name,
            "kycStatus" to user.kycStatus.name,
            "isFrozen" to user.isFrozen,
            "freezeReason" to user.freezeReason,
            "totalGamesPlayed" to user.totalGamesPlayed,
            "winStreak" to user.winStreak,
            "totalWonAmount" to safeWon,
            "totalLostAmount" to safeLost,
            "referralCode" to user.referralCode,
            "totalReferrals" to user.totalReferrals,
            "referralEarnings" to safeRefEarn,
            "referredBy" to user.referredBy,
            "registeredDate" to user.registeredDate,
            "bankAccountNumber" to user.savedBank.accountNumber,
            "bankIfsc" to user.savedBank.ifscCode,
            "bankHolderName" to user.savedBank.holderName,
            "bankName" to user.savedBank.bankName,
            "upiId" to user.savedBank.upiId,
            "email" to user.email,
            "emailAlertsEnabled" to user.emailAlertsEnabled,
            "safeVaultBalance" to sanitizeMoney(user.safeVaultBalance),
            "safeLastInterestAt" to user.safeLastInterestAt,
            "dailyCheckInStreak" to user.dailyCheckInStreak,
            "lastCheckInDate" to user.lastCheckInDate,
            "dailyDepositLimit" to sanitizeMoney(user.dailyDepositLimit),
            "avatarId" to user.avatarId.ifBlank { "vip_queen" },
            "customAvatarBase64" to user.customAvatarBase64,
            "kycFullName" to user.kycFullName,
            "kycPanNumber" to user.kycPanNumber,
            "kycAadhaarNumber" to user.kycAadhaarNumber,
            "kycSubmittedAt" to user.kycSubmittedAt,
            "kycRemarks" to user.kycRemarks,
            "isInBackground" to user.isInBackground,
            "backgroundedAtMs" to user.backgroundedAtMs,
            "lastActiveAtMs" to user.lastActiveAtMs,
            "waitingStartedAtMs" to user.waitingStartedAtMs,
            "lastBetAtMs" to user.lastBetAtMs,
            "currentScreenLabel" to user.currentScreenLabel,
            "lastUpdatedAt" to now
        )
        // Never overwrite an old real user name in Firestore with a generic placeholder name
        if (!isGenericPlaceholderUserName(user.name)) {
            map["name"] = user.name.trim()
        }
        if (isAdminAction) {
            map["adminAdjustedAt"] = now
        }
        fs.collection("users").document(user.mobileNumber).set(map, SetOptions.merge())
            .addOnSuccessListener {
                _isCloudConnected.value = true
                _cloudSyncError.value = null
            }
            .addOnFailureListener { e ->
                Log.e("GameRepo", "syncUserToCloud failed for ${user.mobileNumber}: ${e.message}")
                _cloudSyncError.value = e.localizedMessage ?: "Cloud sync failed"
            }
    }

    fun logout() {
        val cur = _currentUser.value
        if (cur != null) {
            saveUserLocal(cur)
            syncUserToCloud(cur)
        }
        prefs.edit().remove("active_session_mobile").commit()
        userDocListener?.remove()
        _currentUser.value = null
        _myActiveAviatorBet.value = null
        _myAviatorWonAmount.value = null
        _myActiveAviatorBet2.value = null
        _myAviatorWonAmount2.value = null
    }

    /**
     * Requirement: "Admin panel add ballence deduct option hona hona chahiye"
     * Allows Admin to explicitly Add Balance or Deduct Balance for any user.
     */
    fun adminAdjustBalance(
        userIdOrMobile: String,
        amount: Double,
        isAdd: Boolean,
        walletType: String = "DEPOSIT", // "DEPOSIT", "WINNINGS", "BONUS", "TOTAL"
        remark: String = ""
    ): Result<User> {
        val user = _allUsers.value.find { it.mobileNumber == userIdOrMobile || it.id == userIdOrMobile }
            ?: return Result.failure(Exception("User with ID or Mobile $userIdOrMobile not found"))

        val absAmount = Math.abs(amount)
        if (absAmount <= 0.0) {
            return Result.failure(Exception("Amount must be greater than 0"))
        }

        val delta = if (isAdd) absAmount else -absAmount
        var depDelta = 0.0
        var winDelta = 0.0
        var bonDelta = 0.0

        when (walletType.uppercase()) {
            "DEPOSIT" -> {
                if (!isAdd && user.wallet.depositBalance < absAmount) {
                    depDelta = -user.wallet.depositBalance
                } else {
                    depDelta = delta
                }
            }
            "WINNINGS" -> {
                if (!isAdd && user.wallet.winningsBalance < absAmount) {
                    winDelta = -user.wallet.winningsBalance
                } else {
                    winDelta = delta
                }
            }
            "BONUS" -> {
                if (!isAdd && user.wallet.bonusBalance < absAmount) {
                    bonDelta = -user.wallet.bonusBalance
                } else {
                    bonDelta = delta
                }
            }
            else -> {
                // "TOTAL" or default: if deduct, deduct from deposit first, then winnings, then bonus
                if (!isAdd) {
                    var remaining = absAmount
                    val depDeduct = Math.min(user.wallet.depositBalance, remaining)
                    depDelta = -depDeduct
                    remaining -= depDeduct

                    val winDeduct = Math.min(user.wallet.winningsBalance, remaining)
                    winDelta = -winDeduct
                    remaining -= winDeduct

                    val bonDeduct = Math.min(user.wallet.bonusBalance, remaining)
                    bonDelta = -bonDeduct
                } else {
                    depDelta = delta
                }
            }
        }

        val actionType = if (isAdd) "ADD" else "DEDUCT"
        val customRemark = if (remark.isNotBlank()) remark else "Admin $actionType ₹$absAmount ($walletType)"
        adjustUserWallet(user.mobileNumber, depDelta, winDelta, bonDelta, customRemark)

        val updated = _allUsers.value.find { it.mobileNumber == user.mobileNumber } ?: user
        return Result.success(updated)
    }

    // =========================================================================
    // REFERRAL SYSTEM (1 REFER = 100 RUPEES)
    // =========================================================================

    fun getReferralLink(user: User): String {
        return getReferralLinkForCode(user.referralCode)
    }

    fun getReferralLinkForCode(refCode: String): String {
        val clean = extractReferralCode(refCode).ifBlank { "SG78210" }
        return "$PUBLIC_APK_RELEASE_URL?ref=$clean"
    }

    fun getDeepReferralLinkForCode(refCode: String): String {
        val clean = extractReferralCode(refCode).ifBlank { "SG78210" }
        return "51club://refer?ref=$clean"
    }

    fun getReferralShareMessage(user: User): String {
        return getReferralShareMessageForCode(user.referralCode)
    }

    fun getReferralShareMessageForCode(refCode: String): String {
        val clean = extractReferralCode(refCode).ifBlank { "SG78210" }
        val downloadUrl = getReferralLinkForCode(clean)
        val appOpenUrl = getDeepReferralLinkForCode(clean)
        return if (_isMiningOnlyMode.value) {
            "👑 *ANGPT MINING* 👑\n\n" +
                "Live APY Bitcoin Cloud Mining, 60D / 90D / 180D Plans & Dual ₹ INR + USDT Rewards!\n\n" +
                "🎁 *Mera Refer Code use karo aur pao ₹100 Free Bonus!*\n" +
                "👉 Refer Code: *$clean*\n\n" +
                "📲 App Download Link:\n$downloadUrl\n\n" +
                "⚡ Direct App Open:\n$appOpenUrl"
        } else {
            "👑 *51CLUB* 👑\n\n" +
                "Aviator, Wingo, Limbo 91, Plinko 91, Dice 91 & 45+ Luxury Games khelein aur Instant UPI Payout paayein!\n\n" +
                "🎁 *Mera Refer Code use karo aur pao ₹100 Free Bonus!*\n" +
                "👉 Refer Code: *$clean*\n\n" +
                "📲 APK Download Link:\n$downloadUrl\n\n" +
                "⚡ App Me Seedha Kholein:\n$appOpenUrl"
        }
    }

    fun claimSimulatedReferralReward(friendName: String = "Friend"): Result<Double> {
        val user = _currentUser.value ?: return Result.failure(Exception("No user logged in"))
        val bonusReward = 100.0 // 1 refer = 100 rupees
        val updatedUser = user.copy(
            wallet = user.wallet.copy(bonusBalance = user.wallet.bonusBalance + bonusReward),
            totalReferrals = user.totalReferrals + 1,
            referralEarnings = user.referralEarnings + bonusReward
        )
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)

        addTransaction(
            TransactionRecord(
                id = "REF-${System.currentTimeMillis() % 100000}",
                userName = user.name,
                userMobile = user.mobileNumber,
                type = TransactionType.GAME_WIN,
                amount = bonusReward,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Referral Reward",
                remarks = "1 Refer = ₹100: Successfully invited $friendName"
            )
        )
        return Result.success(updatedUser.wallet.totalBalance)
    }

    fun applyReferralCodeInSettings(
        rawCode: String,
        onResult: (Result<String>) -> Unit
    ) {
        val cur = _currentUser.value
        if (cur == null) {
            onResult(Result.failure(Exception("Pehle account me login karein")))
            return
        }
        if (!_adminConfig.value.isReferralEnabled) {
            onResult(Result.failure(Exception("❌ Refer Failed: Refer & Earn abhi Admin dwara band kiya gaya hai.")))
            return
        }
        val cleanCode = extractReferralCode(rawCode)
        if (cleanCode.isBlank()) {
            onResult(Result.failure(Exception("Kripya sahi Refer Code, Refer Link ya Referrer Mobile Number dalein")))
            return
        }
        if (cur.referredBy == "FAILED") {
            onResult(Result.failure(Exception("❌ Refer Failed: Aapka refer Admin dwara fail/reject kiya ja chuka hai.")))
            return
        }
        if (cur.referredBy.isNotBlank()) {
            onResult(Result.failure(Exception("Refer code pehle hi apply ho chuka hai (${cur.referredBy})")))
            return
        }
        val cleanDigits = cleanCode.filter { it.isDigit() }.takeLast(10)
        if (cleanCode.equals(cur.referralCode, ignoreCase = true) ||
            (cleanDigits.length == 10 && cleanDigits == cur.mobileNumber)
        ) {
            onResult(Result.failure(Exception("Aap apna khud ka Refer Code apply nahi kar sakte!")))
            return
        }

        val bonusReward = _adminConfig.value.defaultReferralBonus.coerceAtLeast(0.0)

        fun finalizeWithReferrer(referrerInput: User) {
            if (referrerInput.mobileNumber == cur.mobileNumber) {
                onResult(Result.failure(Exception("Aap apna khud ka Refer Code apply nahi kar sakte!")))
                return
            }

            // Re-check latest user state
            val latestCur = _currentUser.value ?: cur
            if (latestCur.referredBy.isNotBlank()) {
                onResult(Result.failure(Exception("Refer code pehle hi apply ho chuka hai (${latestCur.referredBy})")))
                return
            }

            val updatedReferrer = referrerInput.copy(
                wallet = referrerInput.wallet.copy(bonusBalance = referrerInput.wallet.bonusBalance + bonusReward),
                totalReferrals = referrerInput.totalReferrals + 1,
                referralEarnings = referrerInput.referralEarnings + bonusReward
            )
            updateUserInList(updatedReferrer)
            syncUserToCloud(updatedReferrer, isAdminAction = true)

            addTransaction(
                TransactionRecord(
                    id = "REF-${System.currentTimeMillis() % 100000}",
                    userName = updatedReferrer.name,
                    userMobile = updatedReferrer.mobileNumber,
                    type = TransactionType.GAME_WIN,
                    amount = bonusReward,
                    status = TransactionStatus.APPROVED,
                    paymentMethod = "Referral Bonus",
                    remarks = "1 Refer = ₹${bonusReward.toInt()} reward (${latestCur.name} ne Settings se code ${updatedReferrer.referralCode} lagaya)"
                )
            )

            val updatedCur = latestCur.copy(
                referredBy = updatedReferrer.mobileNumber,
                wallet = latestCur.wallet.copy(bonusBalance = latestCur.wallet.bonusBalance + bonusReward)
            )
            _currentUser.value = updatedCur
            updateUserInList(updatedCur)
            syncUserToCloud(updatedCur)

            addTransaction(
                TransactionRecord(
                    id = "WEL-${System.currentTimeMillis() % 100000}",
                    userName = updatedCur.name,
                    userMobile = updatedCur.mobileNumber,
                    type = TransactionType.GAME_WIN,
                    amount = bonusReward,
                    status = TransactionStatus.APPROVED,
                    paymentMethod = "Refer Code Bonus",
                    remarks = "Settings me Refer Code ${updatedReferrer.referralCode} (${updatedReferrer.name}) apply kiya • ₹${bonusReward.toInt()} Bonus"
                )
            )

            logAudit(
                "SETTINGS_REFER_APPLIED",
                updatedCur.mobileNumber,
                "Applied refer code ${updatedReferrer.referralCode} (${updatedReferrer.name}) | Referrer Count now: ${updatedReferrer.totalReferrals}"
            )
            onResult(
                Result.success(
                    "✅ Refer Code ${updatedReferrer.referralCode} apply ho gaya! ${updatedReferrer.name} ka Refer Count (${updatedReferrer.totalReferrals}) update aur ₹${bonusReward.toInt()} Bonus add ho gaya!"
                )
            )
        }

        val localMatch = _allUsers.value.find {
            it.referralCode.equals(cleanCode, ignoreCase = true) ||
                (cleanDigits.length == 10 && it.mobileNumber == cleanDigits)
        } ?: (if (cleanDigits.length == 10) loadUserFromPrefs(cleanDigits) else null)

        val fs = firestore
        if (fs == null) {
            if (localMatch != null) {
                finalizeWithReferrer(localMatch)
            } else {
                onResult(Result.failure(Exception("Refer Code '$cleanCode' nahi mila! Sahi code ya mobile number check karein.")))
            }
            return
        }

        // Fetch freshest referrer record from Firestore so refer count never overwrites an increment
        if (localMatch != null) {
            val settled = java.util.concurrent.atomic.AtomicBoolean(false)
            val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
            val timeoutRunnable = Runnable {
                if (settled.compareAndSet(false, true)) {
                    finalizeWithReferrer(localMatch)
                }
            }
            mainHandler.postDelayed(timeoutRunnable, 2000L)
            fs.collection("users").document(localMatch.mobileNumber).get(Source.SERVER)
                .addOnSuccessListener { doc ->
                    mainHandler.removeCallbacks(timeoutRunnable)
                    if (settled.compareAndSet(false, true)) {
                        val cloudRef = if (doc != null && doc.exists()) parseFirestoreUserDoc(doc) else null
                        val mergedRef = if (cloudRef != null) {
                            cloudRef.copy(
                                totalReferrals = maxOf(cloudRef.totalReferrals, localMatch.totalReferrals),
                                referralEarnings = maxOf(cloudRef.referralEarnings, localMatch.referralEarnings)
                            )
                        } else localMatch
                        finalizeWithReferrer(mergedRef)
                    }
                }
                .addOnFailureListener {
                    mainHandler.removeCallbacks(timeoutRunnable)
                    if (settled.compareAndSet(false, true)) {
                        finalizeWithReferrer(localMatch)
                    }
                }
            return
        }

        // Not found locally: query Firestore by referralCode (upper & original) or mobile document ID
        fun tryMobileOrFail() {
            if (cleanDigits.length == 10) {
                fs.collection("users").document(cleanDigits).get()
                    .addOnSuccessListener { mobDoc ->
                        val byMob = if (mobDoc != null && mobDoc.exists()) parseFirestoreUserDoc(mobDoc) else null
                        if (byMob != null) {
                            finalizeWithReferrer(byMob)
                        } else {
                            onResult(Result.failure(Exception("Refer Code '$cleanCode' nahi mila! Sahi code ya 10-digit mobile number dalein.")))
                        }
                    }
                    .addOnFailureListener { e ->
                        onResult(Result.failure(Exception("Refer Code verify failed: ${e.localizedMessage ?: "Network error"}")))
                    }
            } else {
                onResult(Result.failure(Exception("Refer Code '$cleanCode' nahi mila! Sahi code check karein.")))
            }
        }

        val upperCode = cleanCode.uppercase(java.util.Locale.US)
        fs.collection("users")
            .whereEqualTo("referralCode", upperCode)
            .limit(1)
            .get()
            .addOnSuccessListener { snap ->
                val doc = snap.documents.firstOrNull()
                val parsed = doc?.let { parseFirestoreUserDoc(it) }
                if (parsed != null) {
                    finalizeWithReferrer(parsed)
                } else if (cleanCode != upperCode) {
                    fs.collection("users")
                        .whereEqualTo("referralCode", cleanCode)
                        .limit(1)
                        .get()
                        .addOnSuccessListener { snap2 ->
                            val parsed2 = snap2.documents.firstOrNull()?.let { parseFirestoreUserDoc(it) }
                            if (parsed2 != null) finalizeWithReferrer(parsed2) else tryMobileOrFail()
                        }
                        .addOnFailureListener { tryMobileOrFail() }
                } else {
                    tryMobileOrFail()
                }
            }
            .addOnFailureListener { e ->
                onResult(Result.failure(Exception("Refer Code verify failed: ${e.localizedMessage ?: "Network error"}")))
            }
    }

    // =========================================================================
    // AVIATOR GAME ENGINE
    // =========================================================================

    private fun round2(value: Double): Double =
        kotlin.math.round(value.coerceAtLeast(0.0) * 100.0) / 100.0

    private fun shouldThisDeviceLeadAviator(): Boolean {
        if (isAdminMonitorOnly) return false
        val hasRemoteLeader = remoteLeaderDeviceId.isNotEmpty() &&
            remoteLeaderDeviceId != myDeviceId &&
            (System.currentTimeMillis() - remoteLeaderUpdatedAtMs) < 4000L
        if (!hasRemoteLeader) return true

        val myHasBet = _myActiveAviatorBet.value != null || _myActiveAviatorBet2.value != null
        if (myHasBet && !remoteLeaderHasBet) return true
        if (isOnAviatorScreen && !remoteLeaderOnAviator) return true
        return false
    }

    private fun broadcastAviatorState(
        stateStr: String,
        mult: Double,
        countdown: Int,
        targetCrash: Double,
        provider: AviatorProvider = _adminConfig.value.selectedAviatorProvider
    ) {
        if (isAdminMonitorOnly) return
        val rt = runtimeFor(provider)
        val curUser = _currentUser.value
        val activeBetAmt = (rt.activeBet1 ?: 0.0) + (rt.activeBet2 ?: 0.0)
        val queuedBetAmt = (rt.queuedBet1 ?: 0.0) + (rt.queuedBet2 ?: 0.0)
        val hasBet = activeBetAmt > 0.0
        if (curUser != null) {
            _activeFlightUserId.value = curUser.id
            _activeFlightUserName.value = curUser.name
            _activeFlightUserMrp.value = curUser.wallet.totalBalance
            if (curUser.mobileNumber.isNotBlank()) _activeFlightUserMobile.value = curUser.mobileNumber
            _activeFlightUserInBackground.value = curUser.isInBackground
            _activeFlightUserBackgroundedAtMs.value = curUser.backgroundedAtMs
            _activeFlightUserLastActiveAtMs.value = curUser.lastActiveAtMs
            _activeFlightUserWaitingSinceMs.value = curUser.waitingStartedAtMs
            _activeFlightUserLastBetAtMs.value = curUser.lastBetAtMs
            _activeFlightUserScreenLabel.value = curUser.currentScreenLabel
        }
        _activeFlightUserBetAmount.value = activeBetAmt
        _activeFlightUserQueuedAmount.value = queuedBetAmt
        if (provider == _adminConfig.value.selectedAviatorProvider) {
            _aviatorTargetCrashDisplay.value = targetCrash
        }

        val payload = hashMapOf<String, Any>(
            "state" to stateStr,
            "multiplier" to mult,
            "countdown" to countdown,
            "targetCrash" to targetCrash,
            "roundId" to rt.roundId,
            "onlinePlayers" to rt.onlinePlayers,
            "ownerDeviceId" to myDeviceId,
            "ownerHasBet" to hasBet,
            "ownerActiveBetAmount" to activeBetAmt,
            "ownerQueuedBetAmount" to queuedBetAmt,
            "ownerOnAviator" to isOnAviatorScreen,
            "providerId" to provider.id,
            "providerName" to provider.brandName,
            "serverSeedHash" to rt.roundServerHash,
            "clientSeed" to rt.roundClientSeed.ifBlank { _pfClientSeed.value },
            "nonce" to rt.roundNonce.coerceAtLeast(1L),
            "revealedServerSeed" to (if (stateStr == "CRASHED") (rt.lastRevealedServerSeed ?: "") else ""),
            "updatedBy" to myDeviceId,
            "timestamp" to System.currentTimeMillis()
        )
        if (curUser != null && curUser.mobileNumber.isNotBlank()) {
            payload["ownerUserId"] = curUser.id
            payload["ownerUserName"] = curUser.name
            payload["ownerWalletMrp"] = curUser.wallet.totalBalance
            payload["ownerMobile"] = curUser.mobileNumber
            payload["ownerInBackground"] = curUser.isInBackground
            payload["ownerBackgroundedAtMs"] = curUser.backgroundedAtMs
            payload["ownerLastActiveAtMs"] = curUser.lastActiveAtMs
            payload["ownerWaitingSinceMs"] = curUser.waitingStartedAtMs
            payload["ownerLastBetAtMs"] = curUser.lastBetAtMs
            payload["ownerScreenLabel"] = curUser.currentScreenLabel
        }
        firestore?.collection("games")?.document("aviator_state")?.set(payload, SetOptions.merge())
    }

    private fun prepareNewAviatorRound(provider: AviatorProvider, rt: ProviderFlightRuntime) {
        val seed = ProvablyFairEngine.generateRandomSeed()
        val hash = ProvablyFairEngine.sha256(seed)
        val clientSeed = _pfClientSeed.value
        val nextNonce = rt.roundNonce + 1L
        rt.roundServerSeed = seed
        rt.roundServerHash = hash
        rt.roundClientSeed = clientSeed
        rt.roundNonce = nextNonce
        rt.lastRevealedServerSeed = null
        val fairTarget = ProvablyFairEngine.computeAviatorCrashMultiplier(
            serverSeed = seed,
            clientSeed = clientSeed,
            nonce = nextNonce,
            providerId = provider.id
        )
        rt.targetCrash = resolveAdminPreFlightTarget(provider, fairTarget)
        rt.forceCrashTriggered = false
        if (provider == _adminConfig.value.selectedAviatorProvider) {
            pfCurrentServerSeed = seed
            _pfServerSeedHash.value = hash
            _pfNonce.value = nextNonce
            currentTargetCrashMultiplier = rt.targetCrash
            _aviatorTargetCrashDisplay.value = rt.targetCrash
        }
    }

    private fun resolveAdminPreFlightTarget(provider: AviatorProvider, fairTarget: Double): Double {
        val cfg = _adminConfig.value
        cfg.providerCrashOverrides[provider.id]?.let {
            return round2(it.coerceIn(1.00, 1000.0))
        }
        if (cfg.aviatorOutcomeMode == "PLAYER_WIN" || cfg.crashMode == CrashControlMode.BONUS_BOOST) {
            return round2(Random.nextDouble(10.0, 50.0))
        }
        if (cfg.aviatorOutcomeMode == "HOUSE_WIN") {
            return 1.10
        }
        if (cfg.crashMode == CrashControlMode.RIGGED_FIXED) {
            return round2(cfg.fixedNextCrashValue.coerceIn(1.01, 1000.0))
        }
        if (cfg.isThreeCrashOneHighPatternEnabled || cfg.crashMode == CrashControlMode.THREE_CRASH_ONE_HIGH) {
            val patCount = cfg.aviatorCrashPatternCount.coerceIn(1, 10)
            aviator3Crash1HighCounter = (aviator3Crash1HighCounter + 1) % (patCount + 1)
            val isHighRound = aviator3Crash1HighCounter == 0
            if (provider == cfg.selectedAviatorProvider) {
                _aviator3Crash1HighStep.value = if (isHighRound) patCount + 1 else aviator3Crash1HighCounter
            }
            return if (isHighRound) {
                round2(Random.nextDouble(4.2, 16.5))
            } else {
                round2(Random.nextDouble(1.02, 1.16))
            }
        }
        if (cfg.aviatorStealthLossEnabled) {
            return if (Random.nextDouble() < 0.72) {
                round2(Random.nextDouble(2.15, 11.80))
            } else {
                round2(Random.nextDouble(1.22, 1.88))
            }
        }
        return fairTarget
    }

    private fun computeStealthBetCrashTarget(
        cfg: AdminConfig,
        maxRealStake: Double,
        minAutoCashout: Double?
    ): Double {
        val ceiling = cfg.aviatorStealthMaxMult.coerceIn(1.15, 2.50)
        var raw = when (cfg.aviatorStealthStrategy) {
            "RANDOM_STEALTH" -> {
                // रैंडम चुपके से हारे: हर राउंड में अलग-अलग प्राकृतिक क्रैश पॉइंट (छोटे दांव पर कभी-कभी छोटा झांसा भी)
                val roll = Random.nextDouble()
                when {
                    maxRealStake <= 80.0 && roll < 0.14 -> Random.nextDouble(1.38, ceiling.coerceAtLeast(1.62))
                    maxRealStake >= 150.0 -> Random.nextDouble(1.03, ceiling.coerceAtMost(1.26))
                    roll < 0.30 -> Random.nextDouble(1.03, 1.16)
                    roll < 0.72 -> Random.nextDouble(1.17, ceiling.coerceAtMost(1.42))
                    else -> Random.nextDouble(1.36.coerceAtMost(ceiling - 0.02), ceiling)
                }
            }
            "SILENT_MICRO" -> {
                val roll = Random.nextDouble()
                when {
                    roll < 0.35 -> Random.nextDouble(1.04, 1.14)
                    roll < 0.80 -> Random.nextDouble(1.15, 1.27)
                    else -> Random.nextDouble(1.28, ceiling.coerceAtMost(1.38))
                }
            }
            "CASHOUT_TRAP" -> {
                if (maxRealStake >= 150.0) {
                    Random.nextDouble(1.06, ceiling.coerceAtMost(1.34))
                } else {
                    Random.nextDouble(1.16, ceiling)
                }
            }
            else -> {
                if (maxRealStake >= 100.0) {
                    Random.nextDouble(1.04, ceiling.coerceAtMost(1.28))
                } else {
                    val roll = Random.nextDouble()
                    when {
                        roll < 0.32 -> Random.nextDouble(1.04, 1.16)
                        roll < 0.76 -> Random.nextDouble(1.17, ceiling.coerceAtMost(1.38))
                        else -> Random.nextDouble(1.38.coerceAtMost(ceiling - 0.02), ceiling)
                    }
                }
            }
        }
        if (minAutoCashout != null) {
            val snipeMax = (minAutoCashout - Random.nextDouble(0.03, 0.13)).coerceAtLeast(1.02)
            raw = raw.coerceAtMost(snipeMax)
        }
        var rounded = round2(raw.coerceIn(1.02, ceiling))
        if (kotlin.math.abs(rounded - lastStealthCrashMultiplier) < 0.03) {
            val nudged = if (rounded >= 1.10) rounded - 0.04 else rounded + 0.04
            val upper = minAutoCashout?.let { (it - 0.02).coerceAtLeast(1.02) } ?: ceiling
            rounded = round2(nudged.coerceIn(1.02, upper))
        }
        lastStealthCrashMultiplier = rounded
        return rounded
    }

    private fun applyTakeoffFlightRules(
        provider: AviatorProvider,
        rt: ProviderFlightRuntime,
        isSelectedProvider: Boolean
    ) {
        val cfg = _adminConfig.value
        val activeRealBetsForProv = _liveAviatorBets.value.filter {
            it.isRealPlayer && it.status == "ACTIVE" &&
                (it.roundId == rt.roundId || it.gameName.contains(provider.brandName, ignoreCase = true))
        }
        val hasRealBet = rt.activeBet1 != null || rt.activeBet2 != null || activeRealBetsForProv.isNotEmpty()
        val maxRealStake = listOfNotNull(
            rt.activeBet1,
            rt.activeBet2,
            activeRealBetsForProv.maxOfOrNull { it.amount }
        ).maxOrNull() ?: 0.0
        val localTotalStake = (rt.activeBet1 ?: 0.0) + (rt.activeBet2 ?: 0.0)
        val cloudTotalStake = activeRealBetsForProv.sumOf { it.amount }
        val effectiveLimitStake = maxOf(maxRealStake, localTotalStake, cloudTotalStake)
        val minAutoCashout = listOfNotNull(
            rt.autoCashout1,
            rt.autoCashout2,
            activeRealBetsForProv.mapNotNull { it.autoCashoutTarget }.minOrNull()
        ).minOrNull()

        val explicitProvOverride = cfg.providerCrashOverrides[provider.id]
        if (rt.forceCrashTriggered) {
            rt.targetCrash = 1.01
        } else if (explicitProvOverride != null) {
            rt.targetCrash = round2(explicitProvOverride.coerceIn(1.00, 1000.0))
        } else if (cfg.aviatorOutcomeMode == "PLAYER_WIN" || cfg.crashMode == CrashControlMode.BONUS_BOOST) {
            rt.targetCrash = round2(Random.nextDouble(10.0, 50.0))
        } else if (cfg.crashMode == CrashControlMode.RIGGED_FIXED) {
            rt.targetCrash = round2(cfg.fixedNextCrashValue.coerceIn(1.01, 1000.0))
        } else if (cfg.isAviatorAutoCrashAboveEnabled && effectiveLimitStake > cfg.aviatorAutoCrashAboveAmount) {
            rt.targetCrash = round2(cfg.aviatorAutoCrashTargetValue.coerceIn(1.01, 50.0))
        } else if (cfg.autoKillPlayer && hasRealBet) {
            rt.targetCrash = round2(Random.nextDouble(1.01, 1.09))
        } else if (cfg.crashMode == CrashControlMode.HOUSE_PROFIT && hasRealBet) {
            rt.targetCrash = round2(Random.nextDouble(1.04, 1.25))
        } else if (cfg.aviatorStealthLossEnabled) {
            if (hasRealBet) {
                rt.targetCrash = computeStealthBetCrashTarget(cfg, maxRealStake, minAutoCashout)
            } else {
                rt.targetCrash = if (Random.nextDouble() < 0.72) {
                    round2(Random.nextDouble(2.15, 11.80))
                } else {
                    round2(Random.nextDouble(1.22, 1.88))
                }
            }
        }

        if (isSelectedProvider) {
            currentTargetCrashMultiplier = rt.targetCrash
            _aviatorTargetCrashDisplay.value = rt.targetCrash
        }
    }

    private fun finalizeAviatorCrash(
        provider: AviatorProvider,
        rt: ProviderFlightRuntime,
        crashedAtRaw: Double,
        isSelectedProvider: Boolean,
        canLeadCloud: Boolean
    ) {
        val crashedAt = round2(crashedAtRaw.coerceAtLeast(1.00))
        rt.state = AviatorState.CRASHED
        rt.phaseTimerMs = 0L
        rt.multiplier = crashedAt
        rt.lastRevealedServerSeed = rt.roundServerSeed
        providerMultiplierFlows[provider]?.value = crashedAt
        if (isSelectedProvider) {
            _aviatorState.value = AviatorState.CRASHED
            _aviatorMultiplier.value = crashedAt
            _pfLastRevealedServerSeed.value = rt.roundServerSeed
            if (canLeadCloud) {
                broadcastAviatorState("CRASHED", crashedAt, 0, rt.targetCrash.coerceAtLeast(crashedAt), provider)
            }
        }
        val hadPlayerBet = (rt.activeBet1 != null || rt.activeBet2 != null)
        settleUnclaimedAviatorLosses(rt.roundId, crashedAt, provider)

        val curLiveBets = _liveAviatorBets.value
        val hasMatchingActive = curLiveBets.any { bet ->
            bet.status == "ACTIVE" && (
                bet.betId == rt.activeBet1Id ||
                    bet.betId == rt.activeBet2Id ||
                    bet.roundId == rt.roundId ||
                    bet.gameName.contains(provider.brandName, ignoreCase = true)
                )
        }
        if (hasMatchingActive) {
            _liveAviatorBets.value = curLiveBets.map { bet ->
                val belongsToProvider = bet.betId == rt.activeBet1Id ||
                    bet.betId == rt.activeBet2Id ||
                    bet.roundId == rt.roundId ||
                    bet.gameName.contains(provider.brandName, ignoreCase = true)
                if (bet.status == "ACTIVE" && belongsToProvider) {
                    firestore?.collection("aviatorBets")?.document(bet.betId)?.update(
                        mapOf("status" to "CRASHED")
                    )
                    bet.copy(status = "CRASHED")
                } else bet
            }
        }

        val proof = ProvablyFairEngine.createProofSnapshot(
            gameName = provider.brandName,
            currentServerSeed = rt.roundServerSeed,
            clientSeed = rt.roundClientSeed.ifBlank { _pfClientSeed.value },
            nonce = rt.roundNonce.coerceAtLeast(1L),
            summaryOutcome = "Crashed @ ${round2(crashedAt)}x",
            providerId = provider.id,
            aviatorCrashMultiplierOverride = crashedAt
        )
        if (isSelectedProvider || hadPlayerBet) {
            _pfRecentProofs.value = (listOf(proof) + _pfRecentProofs.value.filterNot {
                it.nonce == proof.nonce && it.serverSeedHash == proof.serverSeedHash
            }).take(20)
        }

        recordProviderCrashHistory(
            provider = provider,
            crashedAt = crashedAt,
            writeToCloud = canLeadCloud && (isSelectedProvider || hadPlayerBet),
            serverSeedHash = rt.roundServerHash,
            revealedServerSeed = rt.roundServerSeed,
            clientSeed = rt.roundClientSeed.ifBlank { _pfClientSeed.value },
            nonce = rt.roundNonce.coerceAtLeast(1L)
        )
    }

    private fun settleUnclaimedAviatorLosses(
        roundKey: String,
        crashedAt: Double,
        provider: AviatorProvider = _adminConfig.value.selectedAviatorProvider
    ) {
        val rt = runtimeFor(provider)
        if (roundKey.isNotEmpty() && roundKey == rt.lastSettledRoundId) return
        rt.lastSettledRoundId = roundKey

        if (rt.activeBet1 != null && rt.wonAmount1 == null) {
            val lostAmount = rt.activeBet1 ?: 0.0
            recordLoss(lostAmount, "${provider.brandName} Flew Away at ${round2(crashedAt)}x (Bet 1)")
            rt.activeBet1 = null
            rt.activeBet1Id = null
        }
        if (rt.activeBet2 != null && rt.wonAmount2 == null) {
            val lostAmount = rt.activeBet2 ?: 0.0
            recordLoss(lostAmount, "${provider.brandName} Flew Away at ${round2(crashedAt)}x (Bet 2)")
            rt.activeBet2 = null
            rt.activeBet2Id = null
        }
        if (provider == _adminConfig.value.selectedAviatorProvider) {
            lastSettledCrashRoundId = roundKey
            _myActiveAviatorBet.value = rt.activeBet1
            _myActiveAviatorBet2.value = rt.activeBet2
            myActiveBet1Id = rt.activeBet1Id
            myActiveBet2Id = rt.activeBet2Id
        }
    }

    private fun checkAndTriggerAutoCashout(
        currentMult: Double,
        provider: AviatorProvider = _adminConfig.value.selectedAviatorProvider
    ) {
        val rt = runtimeFor(provider)
        if (isAdminMonitorOnly || rt.state != AviatorState.FLYING) return
        val cfg = _adminConfig.value
        val auto1 = rt.autoCashout1
        if (auto1 != null && rt.activeBet1 != null && rt.wonAmount1 == null && currentMult >= auto1) {
            if (cfg.aviatorStealthLossEnabled && cfg.aviatorOutcomeMode != "PLAYER_WIN") {
                val crashAt = round2((auto1 - 0.02).coerceAtLeast(1.01).coerceAtMost(currentMult))
                rt.forceCrashTriggered = true
                rt.targetCrash = crashAt
                finalizeAviatorCrash(provider, rt, crashAt, provider == cfg.selectedAviatorProvider, shouldThisDeviceLeadAviator())
                publishProviderPublicState(provider)
                return
            }
            cashOutAviator(panelIndex = 1, targetProvider = provider)
        }
        val auto2 = rt.autoCashout2
        if (auto2 != null && rt.activeBet2 != null && rt.wonAmount2 == null && currentMult >= auto2) {
            if (cfg.aviatorStealthLossEnabled && cfg.aviatorOutcomeMode != "PLAYER_WIN") {
                val crashAt = round2((auto2 - 0.02).coerceAtLeast(1.01).coerceAtMost(currentMult))
                rt.forceCrashTriggered = true
                rt.targetCrash = crashAt
                finalizeAviatorCrash(provider, rt, crashAt, provider == cfg.selectedAviatorProvider, shouldThisDeviceLeadAviator())
                publishProviderPublicState(provider)
                return
            }
            cashOutAviator(panelIndex = 2, targetProvider = provider)
        }
    }

    private fun processQueuedAviatorBets(provider: AviatorProvider = _adminConfig.value.selectedAviatorProvider) {
        val rt = runtimeFor(provider)
        val q1 = rt.queuedBet1
        val q1Id = rt.queuedBet1Id
        if (q1 != null || q1Id != null) {
            rt.queuedBet1 = null
            rt.queuedBet1Id = null
            if (provider == _adminConfig.value.selectedAviatorProvider) {
                _myQueuedAviatorBet1.value = null
            }
            if (q1Id != null) {
                _liveAviatorBets.value = _liveAviatorBets.value.filterNot { it.betId == q1Id }
                firestore?.collection("aviatorBets")?.document(q1Id)?.delete()
            }
            if (q1 != null && rt.activeBet1 == null) {
                placeAviatorBet(q1, panelIndex = 1, targetProvider = provider)
            }
        }
        val q2 = rt.queuedBet2
        val q2Id = rt.queuedBet2Id
        if (q2 != null || q2Id != null) {
            rt.queuedBet2 = null
            rt.queuedBet2Id = null
            if (provider == _adminConfig.value.selectedAviatorProvider) {
                _myQueuedAviatorBet2.value = null
            }
            if (q2Id != null) {
                _liveAviatorBets.value = _liveAviatorBets.value.filterNot { it.betId == q2Id }
                firestore?.collection("aviatorBets")?.document(q2Id)?.delete()
            }
            if (q2 != null && rt.activeBet2 == null) {
                placeAviatorBet(q2, panelIndex = 2, targetProvider = provider)
            }
        }
        publishProviderPublicState(provider)
    }

    private fun advanceProviderTick(
        provider: AviatorProvider,
        deltaMs: Long,
        isSelectedProvider: Boolean,
        canLeadCloud: Boolean,
        tickCount: Int
    ) {
        val rt = synchronized(aviatorLock) { runtimeFor(provider) }
        val cfg = _adminConfig.value
        if (cfg.maintenanceMode || !cfg.isAviatorEnabled) return
        var stateChanged = false

        // Follower interpolation mode ONLY for the active provider when another device leads cloud flight
        if (isSelectedProvider && !canLeadCloud) {
            if (rt.state == AviatorState.FLYING) {
                val syncAgeMs = System.currentTimeMillis() - _lastAviatorSyncEpochMs.value
                val current = rt.multiplier
                val ceiling = rt.targetCrash
                val remoteAnchor = rt.lastObservedRemoteMult
                if (syncAgeMs in 1L..3500L &&
                    current < (remoteAnchor + 0.08) &&
                    current < (ceiling - 0.02).coerceAtLeast(1.00)
                ) {
                    val step = when {
                        current < 2.0 -> 0.02
                        current < 5.0 -> 0.04
                        current < 10.0 -> 0.08
                        else -> 0.14
                    }
                    val next = round2(current + step)
                    if (next <= (remoteAnchor + 0.08) && next < ceiling) {
                        rt.multiplier = next
                        _aviatorMultiplier.value = next
                        providerMultiplierFlows[provider]?.value = next
                        checkAndTriggerAutoCashout(next, provider)
                    }
                }
            }
            return
        }

        when (rt.state) {
            AviatorState.WAITING_BETS -> {
                if (rt.roundId.isBlank() || rt.roundServerHash.isBlank()) {
                    rt.roundId = "RND_${provider.id}_${System.currentTimeMillis()}"
                    prepareNewAviatorRound(provider, rt)
                    generateSimulatedBets(provider)
                    processQueuedAviatorBets(provider)
                    stateChanged = true
                    if (isSelectedProvider && canLeadCloud) {
                        broadcastAviatorState("WAITING_BETS", 1.00, rt.countdown, rt.targetCrash, provider)
                    }
                }
                rt.phaseTimerMs += deltaMs
                if (rt.phaseTimerMs >= 1000L) {
                    rt.phaseTimerMs -= 1000L
                    val nextCd = rt.countdown - 1
                    if (nextCd >= 1) {
                        rt.countdown = nextCd
                        stateChanged = true
                        if (isSelectedProvider) {
                            _aviatorCountdown.value = nextCd
                            val hasPlayerBet = rt.activeBet1 != null || rt.activeBet2 != null ||
                                rt.queuedBet1 != null || rt.queuedBet2 != null
                            if (canLeadCloud && (isOnAviatorScreen || hasPlayerBet)) {
                                broadcastAviatorState("WAITING_BETS", 1.00, nextCd, rt.targetCrash, provider)
                            }
                        }
                    } else {
                        // Transition to FLYING & evaluate dynamic risk / stealth protections on real player bets
                        rt.state = AviatorState.FLYING
                        rt.countdown = 0
                        rt.multiplier = 1.00
                        rt.phaseTimerMs = 0L
                        if (rt.roundServerHash.isBlank()) {
                            prepareNewAviatorRound(provider, rt)
                        }
                        applyTakeoffFlightRules(provider, rt, isSelectedProvider)
                        stateChanged = true
                        providerMultiplierFlows[provider]?.value = 1.00
                        if (isSelectedProvider) {
                            currentTargetCrashMultiplier = rt.targetCrash
                            forceCrashTriggered = rt.forceCrashTriggered
                            _aviatorCountdown.value = 0
                            _aviatorMultiplier.value = 1.00
                            _aviatorState.value = AviatorState.FLYING
                            _aviatorTargetCrashDisplay.value = rt.targetCrash
                            val hasPlayerBet = rt.activeBet1 != null || rt.activeBet2 != null
                            if (canLeadCloud && (isOnAviatorScreen || hasPlayerBet)) {
                                broadcastAviatorState("FLYING", 1.00, 0, rt.targetCrash, provider)
                            }
                        }
                    }
                }
            }

            AviatorState.FLYING -> {
                val shouldCrash = rt.forceCrashTriggered || rt.multiplier >= rt.targetCrash

                if (shouldCrash) {
                    val crashPoint = if (rt.forceCrashTriggered) rt.multiplier else rt.targetCrash
                    finalizeAviatorCrash(provider, rt, crashPoint, isSelectedProvider, canLeadCloud)
                    stateChanged = true
                } else {
                    val baseInc = when {
                        rt.multiplier < 2.0 -> 0.02
                        rt.multiplier < 5.0 -> 0.04
                        rt.multiplier < 10.0 -> 0.08
                        else -> 0.14
                    }
                    val speedScaled = (baseInc * provider.flightSpeedFactor.toDouble()).coerceAtLeast(0.01)
                    val nextMult = round2(rt.multiplier + speedScaled).coerceAtMost(rt.targetCrash)
                    rt.multiplier = nextMult
                    providerMultiplierFlows[provider]?.value = nextMult
                    if (isSelectedProvider) {
                        _aviatorMultiplier.value = nextMult
                    }
                    if (nextMult < rt.targetCrash) {
                        checkAndTriggerAutoCashout(nextMult, provider)
                    }
                    if (tickCount % 6 == 0) {
                        updateSimulatedCashouts(nextMult, provider)
                        stateChanged = true
                    }
                    val hasPlayerBet = rt.activeBet1 != null || rt.activeBet2 != null
                    val cloudHeartbeatTicks = if (isOnAviatorScreen || hasPlayerBet) 15 else 90
                    if (tickCount % cloudHeartbeatTicks == 0 && isSelectedProvider && canLeadCloud) {
                        broadcastAviatorState("FLYING", nextMult, 0, rt.targetCrash, provider)
                    }
                }
            }

            AviatorState.CRASHED -> {
                rt.phaseTimerMs += deltaMs
                if (rt.phaseTimerMs >= 3000L) {
                    rt.phaseTimerMs = 0L
                    rt.roundId = "RND_${provider.id}_${System.currentTimeMillis()}"
                    rt.state = AviatorState.WAITING_BETS
                    rt.multiplier = 1.00
                    rt.countdown = 5
                    rt.wonAmount1 = null
                    rt.wonAmount2 = null
                    rt.cashoutMult1 = null
                    rt.cashoutMult2 = null
                    prepareNewAviatorRound(provider, rt)
                    stateChanged = true
                    providerMultiplierFlows[provider]?.value = 1.00
                    generateSimulatedBets(provider)
                    processQueuedAviatorBets(provider)
                    if (isSelectedProvider) {
                        if (!isAdminMonitorOnly && isOnAviatorScreen && rt.activeBet1 == null && rt.activeBet2 == null) {
                            val waitNow = System.currentTimeMillis()
                            _currentUser.value?.let { cur ->
                                val waitedUser = cur.copy(
                                    waitingStartedAtMs = waitNow,
                                    lastActiveAtMs = waitNow,
                                    currentScreenLabel = provider.brandName
                                )
                                _currentUser.value = waitedUser
                                updateUserInList(waitedUser)
                                _activeFlightUserWaitingSinceMs.value = waitNow
                                _activeFlightUserLastActiveAtMs.value = waitNow
                            }
                        }
                        syncActiveProviderToPublicFlows(provider)
                        if (canLeadCloud) {
                            broadcastAviatorState("WAITING_BETS", 1.00, 5, rt.targetCrash, provider)
                        }
                    }
                }
            }
        }

        if (stateChanged) {
            publishProviderPublicState(provider)
        }
    }

    private fun hasAnyAviatorPlayerBetLocked(): Boolean {
        return synchronized(aviatorLock) {
            providerRuntimes.values.any { rt ->
                rt.activeBet1 != null || rt.activeBet2 != null ||
                    rt.queuedBet1 != null || rt.queuedBet2 != null
            }
        }
    }

    private fun startAviatorEngine() {
        scope.launch {
            // Brief startup yield so MasterAdminActivity can enable monitor mode before first tick
            delay(400L)
            var tickCount = 0
            while (isActive) {
                try {
                    val activeProvider = _adminConfig.value.selectedAviatorProvider
                    val canLeadCloud = !isAdminMonitorOnly && shouldThisDeviceLeadAviator()
                    val onAviatorNow = isOnAviatorScreen
                    val hasAnyPlayerBet = !isAdminMonitorOnly && hasAnyAviatorPlayerBetLocked()
                    val stepDelayMs = when {
                        isAdminMonitorOnly -> if (runtimeFor(activeProvider).state == AviatorState.FLYING) 90L else 220L
                        onAviatorNow || hasAnyPlayerBet -> 65L
                        else -> 260L
                    }

                    if (isAdminMonitorOnly) {
                        advanceProviderTick(
                            provider = activeProvider,
                            deltaMs = stepDelayMs,
                            isSelectedProvider = true,
                            canLeadCloud = false,
                            tickCount = tickCount
                        )
                    } else {
                        val tickAllIdle = (onAviatorNow || hasAnyPlayerBet)
                        AviatorProvider.values().forEach { provider ->
                            val isSelected = provider == activeProvider
                            if (isSelected) {
                                advanceProviderTick(
                                    provider = provider,
                                    deltaMs = stepDelayMs,
                                    isSelectedProvider = true,
                                    canLeadCloud = canLeadCloud,
                                    tickCount = tickCount
                                )
                            } else if (tickAllIdle || tickCount % 4 == 0) {
                                advanceProviderTick(
                                    provider = provider,
                                    deltaMs = if (tickAllIdle) stepDelayMs else stepDelayMs * 4,
                                    isSelectedProvider = false,
                                    canLeadCloud = false,
                                    tickCount = tickCount
                                )
                            }
                        }
                    }

                    tickCount++
                    val publishModulo = if (onAviatorNow || hasAnyPlayerBet) 8 else 4
                    if (tickCount % publishModulo == 0) {
                        publishAllProviderPublicStates()
                    }
                    delay(stepDelayMs)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("GameRepo", "Aviator engine loop error recovered: ${e.message}")
                    delay(500L)
                }
            }
        }
    }

    private fun calculateNextCrashPoint(
        advancePatternCounter: Boolean = true,
        provider: AviatorProvider = _adminConfig.value.selectedAviatorProvider
    ): Double {
        val rt = runtimeFor(provider)
        if (rt.roundServerHash.isBlank()) {
            rt.roundServerHash = ProvablyFairEngine.sha256(rt.roundServerSeed)
        }
        return ProvablyFairEngine.computeAviatorCrashMultiplier(
            serverSeed = rt.roundServerSeed,
            clientSeed = rt.roundClientSeed.ifBlank { _pfClientSeed.value },
            nonce = rt.roundNonce.coerceAtLeast(1L),
            providerId = provider.id
        )
    }

    fun setAviatorAutoCashout(
        panelIndex: Int,
        targetMultiplier: Double?,
        targetProvider: AviatorProvider = _adminConfig.value.selectedAviatorProvider
    ) {
        val clean = targetMultiplier?.takeIf { it >= 1.05 }?.let { round2(it) }
        val rt = runtimeFor(targetProvider)
        val targetBetIds = if (panelIndex == 1) {
            rt.autoCashout1 = clean
            if (targetProvider == _adminConfig.value.selectedAviatorProvider) {
                _aviatorAutoCashout1.value = clean
            }
            listOfNotNull(rt.activeBet1Id, rt.queuedBet1Id)
        } else {
            rt.autoCashout2 = clean
            if (targetProvider == _adminConfig.value.selectedAviatorProvider) {
                _aviatorAutoCashout2.value = clean
            }
            listOfNotNull(rt.activeBet2Id, rt.queuedBet2Id)
        }
        if (targetBetIds.isNotEmpty()) {
            _liveAviatorBets.value = _liveAviatorBets.value.map { bet ->
                if (bet.betId in targetBetIds) {
                    val basePrefix = if (bet.status == "QUEUED") {
                        "Panel $panelIndex • Next Round (₹${bet.amount.toInt()})"
                    } else {
                        "Panel $panelIndex (₹${bet.amount.toInt()})"
                    }
                    val updatedDetails = basePrefix + (clean?.let { " • Auto ${it}x" } ?: "")
                    val updates = hashMapOf<String, Any>(
                        "betDetails" to updatedDetails,
                        "autoCashoutTarget" to (clean ?: com.google.firebase.firestore.FieldValue.delete())
                    )
                    firestore?.collection("aviatorBets")?.document(bet.betId)?.update(updates)
                    bet.copy(autoCashoutTarget = clean, betDetails = updatedDetails)
                } else bet
            }
        }
        publishProviderPublicState(targetProvider)
    }

    fun queueNextRoundAviatorBet(
        amount: Double,
        panelIndex: Int = 1,
        targetProvider: AviatorProvider = _adminConfig.value.selectedAviatorProvider
    ): Boolean {
        val user = _currentUser.value ?: return false
        if (user.isFrozen) return false
        val rt = runtimeFor(targetProvider)
        val isSelected = targetProvider == _adminConfig.value.selectedAviatorProvider
        if (amount <= 0.0 || user.wallet.totalBalance < amount) return false
        if (rt.state == AviatorState.WAITING_BETS) {
            return placeAviatorBet(amount, panelIndex, targetProvider)
        }
        val prevQueuedId = if (panelIndex == 1) rt.queuedBet1Id else rt.queuedBet2Id
        if (prevQueuedId != null) {
            _liveAviatorBets.value = _liveAviatorBets.value.filterNot { it.betId == prevQueuedId }
            firestore?.collection("aviatorBets")?.document(prevQueuedId)?.delete()
        }
        val autoTarget = if (panelIndex == 1) rt.autoCashout1 else rt.autoCashout2
        val queuedBetId = "QBET_${System.currentTimeMillis()}_${user.id.takeLast(4)}_p$panelIndex"
        val walletMrp = user.wallet.totalBalance
        val queuedRecord = AviatorLiveBetRecord(
            betId = queuedBetId,
            userId = user.id,
            userName = "${user.name} (Bet $panelIndex)",
            userMobile = user.mobileNumber,
            amount = amount,
            status = "QUEUED",
            timestamp = System.currentTimeMillis(),
            isRealPlayer = true,
            gameName = "✈️ ${targetProvider.brandName}",
            betDetails = "Panel $panelIndex • Next Round (₹${amount.toInt()})" + (autoTarget?.let { " • Auto ${it}x" } ?: ""),
            autoCashoutTarget = autoTarget,
            roundId = rt.roundId,
            userWalletMrp = walletMrp
        )
        if (panelIndex == 1) {
            rt.queuedBet1 = amount
            rt.queuedBet1Id = queuedBetId
            if (isSelected) _myQueuedAviatorBet1.value = amount
        } else {
            rt.queuedBet2 = amount
            rt.queuedBet2Id = queuedBetId
            if (isSelected) _myQueuedAviatorBet2.value = amount
        }
        val betNow = System.currentTimeMillis()
        val updatedUserWithBet = user.copy(
            lastBetAtMs = betNow,
            lastActiveAtMs = betNow,
            isInBackground = false
        )
        _currentUser.value = updatedUserWithBet
        updateUserInList(updatedUserWithBet)
        _activeFlightUserLastBetAtMs.value = betNow
        _activeFlightUserLastActiveAtMs.value = betNow
        _liveAviatorBets.value = (listOf(queuedRecord) + _liveAviatorBets.value.filter { it.betId != queuedBetId }).take(50)
        val cloudQueued = hashMapOf<String, Any>(
            "betId" to queuedRecord.betId,
            "userId" to queuedRecord.userId,
            "userName" to queuedRecord.userName,
            "userMobile" to queuedRecord.userMobile,
            "amount" to queuedRecord.amount,
            "status" to "QUEUED",
            "timestamp" to queuedRecord.timestamp,
            "isRealPlayer" to true,
            "gameName" to queuedRecord.gameName,
            "betDetails" to queuedRecord.betDetails,
            "roundId" to queuedRecord.roundId,
            "userWalletMrp" to walletMrp
        )
        if (autoTarget != null) {
            cloudQueued["autoCashoutTarget"] = autoTarget
        }
        firestore?.collection("aviatorBets")?.document(queuedBetId)?.set(cloudQueued)
        publishProviderPublicState(targetProvider)
        if (isSelected) {
            broadcastAviatorState(rt.state.name, rt.multiplier, rt.countdown, rt.targetCrash, targetProvider)
        }
        return true
    }

    fun cancelQueuedAviatorBet(
        panelIndex: Int = 1,
        targetProvider: AviatorProvider = _adminConfig.value.selectedAviatorProvider
    ) {
        val rt = runtimeFor(targetProvider)
        val isSelected = targetProvider == _adminConfig.value.selectedAviatorProvider
        val cancelledQueueId = if (panelIndex == 1) {
            rt.queuedBet1 = null
            if (isSelected) _myQueuedAviatorBet1.value = null
            rt.queuedBet1Id.also { rt.queuedBet1Id = null }
        } else {
            rt.queuedBet2 = null
            if (isSelected) _myQueuedAviatorBet2.value = null
            rt.queuedBet2Id.also { rt.queuedBet2Id = null }
        }
        if (cancelledQueueId != null) {
            _liveAviatorBets.value = _liveAviatorBets.value.filterNot { it.betId == cancelledQueueId }
            firestore?.collection("aviatorBets")?.document(cancelledQueueId)?.delete()
        }
        publishProviderPublicState(targetProvider)
        if (isSelected) {
            broadcastAviatorState(rt.state.name, rt.multiplier, rt.countdown, rt.targetCrash, targetProvider)
        }
    }

    fun cancelAviatorBet(
        panelIndex: Int = 1,
        targetProvider: AviatorProvider = _adminConfig.value.selectedAviatorProvider
    ): Boolean {
        val rt = runtimeFor(targetProvider)
        val isSelected = targetProvider == _adminConfig.value.selectedAviatorProvider
        if (rt.state != AviatorState.WAITING_BETS) return false
        val betAmt = if (panelIndex == 1) rt.activeBet1 else rt.activeBet2
        if (betAmt == null || betAmt <= 0.0) return false
        val user = _currentUser.value ?: return false

        val refundedUser = user.copy(
            wallet = user.wallet.copy(
                depositBalance = sanitizeMoney(user.wallet.depositBalance + betAmt)
            )
        )
        _currentUser.value = refundedUser
        updateUserInList(refundedUser)
        syncUserToCloud(refundedUser)

        val cancelledId = if (panelIndex == 1) {
            rt.activeBet1 = null
            if (isSelected) _myActiveAviatorBet.value = null
            rt.activeBet1Id.also {
                rt.activeBet1Id = null
                if (isSelected) myActiveBet1Id = null
            }
        } else {
            rt.activeBet2 = null
            if (isSelected) _myActiveAviatorBet2.value = null
            rt.activeBet2Id.also {
                rt.activeBet2Id = null
                if (isSelected) myActiveBet2Id = null
            }
        }

        if (cancelledId != null) {
            _liveAviatorBets.value = _liveAviatorBets.value.filterNot { it.betId == cancelledId }
            firestore?.collection("aviatorBets")?.document(cancelledId)?.delete()
        }
        publishProviderPublicState(targetProvider)
        if (isSelected) {
            broadcastAviatorState(rt.state.name, rt.multiplier, rt.countdown, rt.targetCrash, targetProvider)
        }
        return true
    }

    fun placeAviatorBet(
        amount: Double,
        panelIndex: Int = 1,
        targetProvider: AviatorProvider = _adminConfig.value.selectedAviatorProvider
    ): Boolean {
        val user = _currentUser.value ?: return false
        if (user.isFrozen) return false
        val rt = runtimeFor(targetProvider)
        val isSelected = targetProvider == _adminConfig.value.selectedAviatorProvider
        if (rt.state != AviatorState.WAITING_BETS) return false
        if (panelIndex == 1 && rt.activeBet1 != null) return false
        if (panelIndex == 2 && rt.activeBet2 != null) return false
        if (user.wallet.totalBalance < amount || amount <= 0) return false

        deductBetAmount(amount, "${targetProvider.brandName} Bet $panelIndex Placed", recordLiveBet = false)
        if (panelIndex == 1) {
            rt.activeBet1 = amount
            rt.wonAmount1 = null
            rt.cashoutMult1 = null
            if (isSelected) {
                _myActiveAviatorBet.value = amount
                _myAviatorWonAmount.value = null
                _myAviatorCashoutMult1.value = null
            }
        } else {
            rt.activeBet2 = amount
            rt.wonAmount2 = null
            rt.cashoutMult2 = null
            if (isSelected) {
                _myActiveAviatorBet2.value = amount
                _myAviatorWonAmount2.value = null
                _myAviatorCashoutMult2.value = null
            }
        }
        playGameSound()

        if (rt.roundServerHash.isBlank()) {
            prepareNewAviatorRound(targetProvider, rt)
        }
        if (isSelected) {
            currentTargetCrashMultiplier = rt.targetCrash
            broadcastAviatorState(rt.state.name, rt.multiplier, rt.countdown, rt.targetCrash, targetProvider)
        }

        val autoTarget = if (panelIndex == 1) rt.autoCashout1 else rt.autoCashout2
        val postBetMrp = _currentUser.value?.wallet?.totalBalance ?: user.wallet.totalBalance
        // Live Real Player Bet Recording for Admin Panel
        val betRecord = AviatorLiveBetRecord(
            betId = "BET_${System.currentTimeMillis()}_${user.id.takeLast(4)}_p$panelIndex",
            userId = user.id,
            userName = "${user.name} (Bet $panelIndex)",
            userMobile = user.mobileNumber,
            amount = amount,
            status = "ACTIVE",
            timestamp = System.currentTimeMillis(),
            isRealPlayer = true,
            gameName = "✈️ ${targetProvider.brandName}",
            betDetails = "Panel $panelIndex (₹${amount.toInt()})" + (autoTarget?.let { " • Auto ${it}x" } ?: ""),
            autoCashoutTarget = autoTarget,
            roundId = rt.roundId,
            userWalletMrp = postBetMrp
        )
        if (panelIndex == 1) {
            rt.activeBet1Id = betRecord.betId
            if (isSelected) myActiveBet1Id = betRecord.betId
        } else {
            rt.activeBet2Id = betRecord.betId
            if (isSelected) myActiveBet2Id = betRecord.betId
        }
        _liveAviatorBets.value = (listOf(betRecord) + _liveAviatorBets.value.filter { it.betId != betRecord.betId }).take(50)
        publishProviderPublicState(targetProvider)

        // Write to Firestore so Admin on separate phone sees it in real time
        val cloudBet = hashMapOf<String, Any>(
            "betId" to betRecord.betId,
            "userId" to betRecord.userId,
            "userName" to betRecord.userName,
            "userMobile" to betRecord.userMobile,
            "amount" to betRecord.amount,
            "status" to "ACTIVE",
            "timestamp" to betRecord.timestamp,
            "isRealPlayer" to true,
            "gameName" to "✈️ ${targetProvider.brandName}",
            "betDetails" to betRecord.betDetails,
            "roundId" to rt.roundId,
            "userWalletMrp" to postBetMrp
        )
        if (autoTarget != null) {
            cloudBet["autoCashoutTarget"] = autoTarget
        }
        firestore?.collection("aviatorBets")?.document(betRecord.betId)?.set(cloudBet)

        return true
    }

    fun testSimulatePlayerBet(amount: Double = 100.0, playerName: String = "Test", mobile: String = "0000000000") {
        // Disabled per user instruction: "Test dav ka option remove kar do, Dav lagaye tabhi show kare"
    }

    fun cashOutAviator(
        panelIndex: Int = 1,
        targetProvider: AviatorProvider = _adminConfig.value.selectedAviatorProvider
    ): Double? {
        val user = _currentUser.value ?: return null
        val rt = runtimeFor(targetProvider)
        val cfg = _adminConfig.value
        val isSelected = targetProvider == cfg.selectedAviatorProvider
        val bet = (if (panelIndex == 1) rt.activeBet1 else rt.activeBet2) ?: return null
        if (rt.state != AviatorState.FLYING) return null

        val currentMult = round2(rt.multiplier.coerceAtLeast(1.00))

        // 🕶️ Stealth Cashout-Tap Interception: Cashout karne se pehle / tap par turant crash ho jaye
        val allowTeaserWin = (cfg.aviatorStealthStrategy == "TEASER_TRAP" || cfg.aviatorStealthStrategy == "RANDOM_STEALTH") &&
            bet <= 30.0 && currentMult <= 1.32 && stealthBetLossStreak >= 3
        if (!isAdminMonitorOnly &&
            cfg.aviatorStealthLossEnabled &&
            cfg.aviatorCrashOnCashoutTap &&
            cfg.aviatorOutcomeMode != "PLAYER_WIN"
        ) {
            if (allowTeaserWin) {
                stealthBetLossStreak = 0
            } else {
                val crashAt = currentMult
                synchronized(aviatorLock) {
                    rt.forceCrashTriggered = true
                    rt.targetCrash = crashAt
                    val canLeadCloud = !isAdminMonitorOnly && (shouldThisDeviceLeadAviator() || isSelected)
                    finalizeAviatorCrash(targetProvider, rt, crashAt, isSelected, canLeadCloud)
                    publishProviderPublicState(targetProvider)
                }
                lastStealthCrashMultiplier = crashAt
                stealthBetLossStreak++
                playGameSound()
                return null
            }
        }

        val winnings = sanitizeMoney(round2(bet * currentMult))

        // Credit winnings to user
        val updatedWallet = user.wallet.copy(
            winningsBalance = sanitizeMoney(sanitizeMoney(user.wallet.winningsBalance) + winnings)
        )
        val updatedUser = user.copy(
            wallet = updatedWallet,
            totalWonAmount = sanitizeMoney(sanitizeMoney(user.totalWonAmount) + winnings),
            winStreak = user.winStreak + 1,
            totalGamesPlayed = user.totalGamesPlayed + 1
        )
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)

        val targetBetId = if (panelIndex == 1) {
            rt.wonAmount1 = winnings
            rt.cashoutMult1 = currentMult
            rt.activeBet1 = null
            if (isSelected) {
                _myAviatorWonAmount.value = winnings
                _myAviatorCashoutMult1.value = currentMult
                _myActiveAviatorBet.value = null
            }
            rt.activeBet1Id.also {
                rt.activeBet1Id = null
                if (isSelected) myActiveBet1Id = null
            }
        } else {
            rt.wonAmount2 = winnings
            rt.cashoutMult2 = currentMult
            rt.activeBet2 = null
            if (isSelected) {
                _myAviatorWonAmount2.value = winnings
                _myAviatorCashoutMult2.value = currentMult
                _myActiveAviatorBet2.value = null
            }
            rt.activeBet2Id.also {
                rt.activeBet2Id = null
                if (isSelected) myActiveBet2Id = null
            }
        }
        publishProviderPublicState(targetProvider)
        if (isSelected) {
            broadcastAviatorState(rt.state.name, rt.multiplier, rt.countdown, rt.targetCrash, targetProvider)
        }

        // Update exact live bet record in Admin view & Cloud
        _liveAviatorBets.value = _liveAviatorBets.value.map { b ->
            val matches = if (targetBetId != null) b.betId == targetBetId else (b.userMobile == user.mobileNumber && b.status == "ACTIVE" && b.gameName.contains(targetProvider.brandName, ignoreCase = true))
            if (matches && b.status == "ACTIVE") {
                firestore?.collection("aviatorBets")?.document(b.betId)?.update(
                    mapOf(
                        "status" to "CASHED_OUT",
                        "cashedOutMultiplier" to currentMult,
                        "winAmount" to winnings
                    )
                )
                b.copy(status = "CASHED_OUT", cashedOutMultiplier = currentMult, winAmount = winnings)
            } else b
        }

        addTransaction(
            TransactionRecord(
                id = "WIN-${Random.nextInt(10000, 99999)}",
                userName = user.name,
                userMobile = user.mobileNumber,
                type = TransactionType.GAME_WIN,
                amount = winnings,
                status = TransactionStatus.APPROVED,
                paymentMethod = "${targetProvider.brandName} Cashout (${currentMult}x)",
                remarks = "Cashed out at ${currentMult}x with bet ₹${bet}"
            )
        )
        playGameSound()
        return winnings
    }

    fun forceCrashNow(targetProvider: AviatorProvider = _adminConfig.value.selectedAviatorProvider) {
        val selectedProv = _adminConfig.value.selectedAviatorProvider
        val crashedAt = synchronized(aviatorLock) {
            val rt = runtimeFor(targetProvider)
            rt.forceCrashTriggered = true
            rt.targetCrash = 1.01
            if (targetProvider == selectedProv) {
                forceCrashTriggered = true
                currentTargetCrashMultiplier = 1.01
            }
            val currentMult = rt.multiplier.coerceAtLeast(1.01)
            if (rt.state == AviatorState.FLYING || isAdminMonitorOnly) {
                finalizeAviatorCrash(
                    provider = targetProvider,
                    rt = rt,
                    crashedAtRaw = currentMult,
                    isSelectedProvider = (targetProvider == selectedProv),
                    canLeadCloud = !isAdminMonitorOnly
                )
            }
            publishProviderPublicState(targetProvider)
            currentMult
        }
        // Mark any lingering live bets on Admin immediately as CRASHED locally & in Firestore
        val activeLocalIds = _liveAviatorBets.value.filter { it.status == "ACTIVE" }.map { it.betId }
        if (activeLocalIds.isNotEmpty() && isAdminMonitorOnly) {
            _liveAviatorBets.value = _liveAviatorBets.value.map { bet ->
                if (bet.status == "ACTIVE") {
                    firestore?.collection("aviatorBets")?.document(bet.betId)?.update(mapOf("status" to "CRASHED"))
                    bet.copy(status = "CRASHED")
                } else bet
            }
            _activeFlightUserBetAmount.value = 0.0
        }

        // Broadcast immediate round crash timestamp + target company provider
        writeAdminConfigFields(
            hashMapOf(
                "forceCrashTimestamp" to System.currentTimeMillis(),
                "forceCrashProviderId" to targetProvider.id
            )
        )
        logAudit("FORCE_CRASH", "System", "Admin manually crashed ${targetProvider.brandName} flight at ${round2(crashedAt)}x")
    }

    fun forceCrashAviatorNow() = forceCrashNow()

    fun clearStaleLiveBets() {
        val now = System.currentTimeMillis()
        val staleIds = mutableListOf<String>()
        val kept = _liveAviatorBets.value.filter { bet ->
            val isTest = bet.betId.startsWith("TEST_") ||
                bet.userName.contains("Parity Tester", ignoreCase = true) ||
                bet.userName.contains("Rahul Verma", ignoreCase = true) ||
                bet.userMobile == "9876502233" ||
                bet.userMobile == "0000000000"
            val isStaleActive = (bet.status == "ACTIVE" || bet.status == "QUEUED") && (now - bet.timestamp) > 90_000L
            if (isTest || isStaleActive) {
                staleIds.add(bet.betId)
                false
            } else {
                true
            }
        }
        _liveAviatorBets.value = kept
        if (kept.none { it.status == "ACTIVE" }) {
            _activeFlightUserBetAmount.value = 0.0
        }
        if (kept.none { it.status == "QUEUED" }) {
            _activeFlightUserQueuedAmount.value = 0.0
        }
        staleIds.forEach { id ->
            firestore?.collection("aviatorBets")?.document(id)?.update(mapOf("status" to "CRASHED"))
        }
        logAudit("CLEAR_STALE_DAV", "Admin", "Cleared ${staleIds.size} stale/expired Aviator live davs")
    }

    internal fun resetAviatorToWaitingForTest(provider: AviatorProvider = _adminConfig.value.selectedAviatorProvider) {
        synchronized(aviatorLock) {
            val rt = runtimeFor(provider)
            rt.roundId = "RND_TEST_${System.currentTimeMillis()}"
            rt.state = AviatorState.WAITING_BETS
            rt.multiplier = 1.00
            rt.countdown = 5
            rt.wonAmount1 = null
            rt.wonAmount2 = null
            rt.cashoutMult1 = null
            rt.cashoutMult2 = null
            rt.activeBet1 = null
            rt.activeBet2 = null
            rt.forceCrashTriggered = false
            prepareNewAviatorRound(provider, rt)
            publishProviderPublicState(provider)
            if (provider == _adminConfig.value.selectedAviatorProvider) {
                syncActiveProviderToPublicFlows(provider)
            }
        }
    }

    internal fun triggerAviatorTakeoffForTest(
        provider: AviatorProvider = _adminConfig.value.selectedAviatorProvider,
        multiplier: Double = 1.22
    ) {
        synchronized(aviatorLock) {
            val rt = runtimeFor(provider)
            rt.state = AviatorState.FLYING
            rt.countdown = 0
            rt.forceCrashTriggered = false
            applyTakeoffFlightRules(provider, rt, provider == _adminConfig.value.selectedAviatorProvider)
            rt.multiplier = round2(multiplier.coerceAtLeast(1.00))
            publishProviderPublicState(provider)
            if (provider == _adminConfig.value.selectedAviatorProvider) {
                syncActiveProviderToPublicFlows(provider)
            }
        }
    }

    private fun generateSimulatedBets(provider: AviatorProvider = _adminConfig.value.selectedAviatorProvider) {
        val rt = runtimeFor(provider)
        val basePlayers = when (provider) {
            AviatorProvider.SPRIBE -> Random.nextInt(1380, 1650)
            AviatorProvider.TURBO_JETX -> Random.nextInt(1040, 1290)
            AviatorProvider.PRAGMATIC_SPACEMAN -> Random.nextInt(890, 1140)
            AviatorProvider.SMARTSOFT_BALLOON -> Random.nextInt(760, 980)
            AviatorProvider.BET_CRASH -> Random.nextInt(1180, 1460)
            AviatorProvider.EAGLE_CRASH -> Random.nextInt(1090, 1380)
        }
        rt.onlinePlayers = basePlayers

        val betAmounts = listOf(100.0, 200.0, 300.0, 500.0, 800.0, 1000.0, 1500.0, 2000.0, 3000.0, 5000.0)
        val selectedNames = FAKE_AVIATOR_USER_POOL.shuffled().take(Random.nextInt(10, 13))

        val bets = selectedNames.map { name ->
            val roll = Random.nextDouble(100.0)
            val target = when {
                roll < 40.0 -> Random.nextDouble(1.12, 1.65)
                roll < 75.0 -> Random.nextDouble(1.66, 2.80)
                roll < 90.0 -> Random.nextDouble(2.81, 5.50)
                else -> Random.nextDouble(5.51, 15.00)
            }
            val formattedTarget = kotlin.math.round(target * 100.0) / 100.0

            LiveBet(
                username = name,
                betAmount = betAmounts.random(),
                cashOutMultiplier = null,
                cashedOut = false,
                targetMultiplier = formattedTarget
            )
        }
        rt.simulatedBets = bets

        if (provider == _adminConfig.value.selectedAviatorProvider) {
            _aviatorOnlinePlayers.value = basePlayers
            _simulatedLobbyBets.value = bets
        }

        // liveAviatorBets contains strictly REAL active & queued player bets (plus recent settled history)
        val curLive = _liveAviatorBets.value
        if (curLive.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val activeLocalIds = synchronized(aviatorLock) {
                providerRuntimes.values.flatMap { r ->
                    listOfNotNull(r.activeBet1Id, r.activeBet2Id, r.queuedBet1Id, r.queuedBet2Id)
                }.toSet()
            }
            val nextLive = curLive.filter {
                it.isRealPlayer &&
                !it.betId.startsWith("TEST_") &&
                !it.userName.contains("Rahul Verma") &&
                (
                    it.betId in activeLocalIds ||
                        ((it.status == "ACTIVE" || it.status == "QUEUED") && (now - it.timestamp) <= 90_000L) ||
                        (it.status != "ACTIVE" && it.status != "QUEUED" && (now - it.timestamp) < 180_000L)
                    )
            }
            if (nextLive != curLive) {
                _liveAviatorBets.value = nextLive
            }
        }
    }

    private fun updateSimulatedCashouts(
        mult: Double,
        provider: AviatorProvider = _adminConfig.value.selectedAviatorProvider
    ) {
        val rt = runtimeFor(provider)
        val currentBets = rt.simulatedBets
        var simChanged = false
        val updated = currentBets.map { bet ->
            if (!bet.cashedOut && mult >= bet.targetMultiplier) {
                simChanged = true
                bet.copy(cashedOut = true, cashOutMultiplier = bet.targetMultiplier)
            } else {
                bet
            }
        }
        if (simChanged) {
            rt.simulatedBets = updated
            if (provider == _adminConfig.value.selectedAviatorProvider) {
                _simulatedLobbyBets.value = updated
            }
        }

        // Only allocate & emit liveAviatorBets if a non-real bet actually transitioned
        val curLive = _liveAviatorBets.value
        if (curLive.any { !it.isRealPlayer && it.status == "ACTIVE" && mult >= (it.cashedOutMultiplier ?: 1.5) }) {
            _liveAviatorBets.value = curLive.map { b ->
                if (!b.isRealPlayer && b.status == "ACTIVE" && mult >= (b.cashedOutMultiplier ?: 1.5)) {
                    b.copy(status = "CASHED_OUT", winAmount = b.amount * (b.cashedOutMultiplier ?: 1.5))
                } else b
            }
        }
    }

    // =========================================================================
    // COLOR PREDICTION / PARITY ENGINE
    // =========================================================================

    private fun startParityTimer() {
        scope.launch {
            while (isActive) {
                for (sec in 30 downTo 1) {
                    _parityTimerSeconds.value = sec
                    delay(1000)
                }
                resolveParityRound()
            }
        }
    }

    private fun initParityHistory() {
        val sample = listOf(
            ParityRoundResult("20261024001", 3, listOf(ParityColor.GREEN), 2450.0),
            ParityRoundResult("20261024002", 0, listOf(ParityColor.RED, ParityColor.VIOLET), 3100.0),
            ParityRoundResult("20261024003", 8, listOf(ParityColor.RED), 1980.0),
            ParityRoundResult("20261024004", 5, listOf(ParityColor.GREEN, ParityColor.VIOLET), 4200.0),
            ParityRoundResult("20261024005", 2, listOf(ParityColor.RED), 3650.0)
        )
        _parityHistory.value = sample
    }

    internal fun resolveParityRound() {
        val config = _adminConfig.value
        val nextPeriod = (System.currentTimeMillis() % 1000000).toString()

        val activeBets = _myActiveParityBets.value
        val parityMode = config.colorParityOutcomeMode.ifBlank {
            if (config.colorParityPlayerWins) "PLAYER_WIN" else "HOUSE_WIN"
        }
        val winningNumber = when {
            config.colorPredictionNumberOverride != null -> config.colorPredictionNumberOverride
            config.colorPredictionOverride == ParityColor.GREEN -> listOf(1, 3, 7, 9).random()
            config.colorPredictionOverride == ParityColor.RED -> listOf(2, 4, 6, 8).random()
            config.colorPredictionOverride == ParityColor.VIOLET -> listOf(0, 5).random()
            parityMode == "PLAYER_WIN" && activeBets.isNotEmpty() -> {
                val numBet = activeBets.keys.find { it in listOf("0","1","2","3","4","5","6","7","8","9") }
                if (numBet != null) {
                    numBet.toInt()
                } else if (activeBets.containsKey("GREEN")) {
                    listOf(1, 3, 7, 9).random()
                } else if (activeBets.containsKey("RED")) {
                    listOf(2, 4, 6, 8).random()
                } else if (activeBets.containsKey("VIOLET")) {
                    listOf(0, 5).random()
                } else {
                    listOf(1, 3, 7, 9).random()
                }
            }
            parityMode == "HOUSE_WIN" && activeBets.isNotEmpty() -> {
                val forbiddenNumbers = mutableSetOf<Int>()
                if (activeBets.containsKey("GREEN")) forbiddenNumbers.addAll(listOf(1, 3, 5, 7, 9))
                if (activeBets.containsKey("RED")) forbiddenNumbers.addAll(listOf(0, 2, 4, 6, 8))
                if (activeBets.containsKey("VIOLET")) forbiddenNumbers.addAll(listOf(0, 5))
                activeBets.keys.forEach { key ->
                    key.toIntOrNull()?.let { forbiddenNumbers.add(it) }
                }
                val allowed = (0..9).filter { it !in forbiddenNumbers }
                if (allowed.isNotEmpty()) allowed.random() else if (activeBets.containsKey("GREEN")) 2 else 1
            }
            else -> Random.nextInt(0, 10)
        }

        val colors = when (winningNumber) {
            0 -> listOf(ParityColor.RED, ParityColor.VIOLET)
            5 -> listOf(ParityColor.GREEN, ParityColor.VIOLET)
            1, 3, 7, 9 -> listOf(ParityColor.GREEN)
            else -> listOf(ParityColor.RED)
        }

        val roundResult = ParityRoundResult(
            periodId = _parityPeriod.value,
            winningNumber = winningNumber,
            winningColors = colors,
            totalPool = Random.nextDouble(1500.0, 7500.0)
        )

        // Award payout to active bets
        var totalWon = 0.0
        activeBets.forEach { (betKey, betAmt) ->
            if (betKey == "GREEN" && colors.contains(ParityColor.GREEN)) {
                totalWon += betAmt * (if (colors.contains(ParityColor.VIOLET)) 1.5 else 2.0)
            } else if (betKey == "RED" && colors.contains(ParityColor.RED)) {
                totalWon += betAmt * (if (colors.contains(ParityColor.VIOLET)) 1.5 else 2.0)
            } else if (betKey == "VIOLET" && colors.contains(ParityColor.VIOLET)) {
                totalWon += betAmt * 4.5
            } else if (betKey == winningNumber.toString()) {
                totalWon += betAmt * 9.0
            }
        }
        val totalBetInRound = activeBets.values.sum()
        if (totalWon > 0.0) {
            recordWin(totalWon, "Color Prediction Win: Period #${_parityPeriod.value}")
        }
        if (totalBetInRound > 0.0) {
            _lastParitySettlement.value = RoundSettlementSummary(
                gameType = "COLOR_PREDICTION",
                periodId = _parityPeriod.value,
                winningNumber = winningNumber,
                choice = if (winningNumber >= 5) BigSmallChoice.BIG else BigSmallChoice.SMALL,
                colors = colors,
                totalBetAmount = totalBetInRound,
                wonAmount = totalWon
            )
        }
        _myActiveParityBets.value = emptyMap()

        _parityHistory.value = listOf(roundResult) + _parityHistory.value.take(19)
        _parityPeriod.value = nextPeriod

        if (!isAdminMonitorOnly && activeBets.isNotEmpty() && (config.colorPredictionOverride != null || config.colorPredictionNumberOverride != null)) {
            _adminConfig.value = _adminConfig.value.copy(
                colorPredictionOverride = null,
                colorPredictionNumberOverride = null
            )
            writeAdminConfigFields(
                hashMapOf(
                    "colorOverride" to "",
                    "numberOverride" to -1
                )
            )
        }
    }

    fun playColorBet(color: ParityColor?, number: Int?, betAmount: Double): Boolean {
        val user = _currentUser.value ?: return false
        if (user.wallet.totalBalance < betAmount || betAmount <= 0) return false
        if (_parityTimerSeconds.value <= 5) return false

        deductBetAmount(betAmount, "Color Prediction Bet: ${color?.name ?: number}")
        val key = color?.name ?: number.toString()
        val currentBets = _myActiveParityBets.value.toMutableMap()
        currentBets[key] = (currentBets[key] ?: 0.0) + betAmount
        _myActiveParityBets.value = currentBets
        playGameSound()
        return true
    }

    // =========================================================================
    // BIG SMALL WINGO GAME ENGINE (बड़ा / छोटा गेम)
    // =========================================================================

    private fun startBigSmallTimer() {
        scope.launch {
            while (isActive) {
                for (sec in 30 downTo 1) {
                    _bigSmallTimerSeconds.value = sec
                    delay(1000)
                }
                resolveBigSmallRound()
            }
        }
    }

    private fun initBigSmallHistory() {
        val sample = listOf(
            BigSmallRoundResult("20261027001", 7, BigSmallChoice.BIG, ParityColor.GREEN, 54200.0),
            BigSmallRoundResult("20261027002", 2, BigSmallChoice.SMALL, ParityColor.RED, 48100.0),
            BigSmallRoundResult("20261027003", 9, BigSmallChoice.BIG, ParityColor.GREEN, 61300.0),
            BigSmallRoundResult("20261027004", 4, BigSmallChoice.SMALL, ParityColor.RED, 39500.0),
            BigSmallRoundResult("20261027005", 0, BigSmallChoice.SMALL, ParityColor.RED, 57000.0),
            BigSmallRoundResult("20261027006", 8, BigSmallChoice.BIG, ParityColor.RED, 72000.0)
        )
        _bigSmallHistory.value = sample
    }

    internal fun resolveBigSmallRound() {
        val config = _adminConfig.value
        val nextPeriod = (System.currentTimeMillis() % 1000000).toString()

        val activeBets = _myActiveBigSmallBets.value
        val bigSmallMode = config.bigSmallOutcomeMode.ifBlank {
            if (config.bigSmallPlayerWins) "PLAYER_WIN" else "HOUSE_WIN"
        }
        val winningNumber = when {
            config.bigSmallNumberOverride != null -> config.bigSmallNumberOverride
            config.bigSmallOverride == BigSmallChoice.BIG -> listOf(5, 6, 7, 8, 9).random()
            config.bigSmallOverride == BigSmallChoice.SMALL -> listOf(0, 1, 2, 3, 4).random()
            bigSmallMode == "PLAYER_WIN" && activeBets.isNotEmpty() -> {
                val numBet = activeBets.keys.find { it in listOf("0","1","2","3","4","5","6","7","8","9") }
                if (numBet != null) {
                    numBet.toInt()
                } else if (activeBets.containsKey("SMALL")) {
                    listOf(1, 2, 3, 4).random()
                } else {
                    listOf(6, 7, 8, 9).random()
                }
            }
            bigSmallMode == "HOUSE_WIN" && activeBets.isNotEmpty() -> {
                val forbiddenNumbers = mutableSetOf<Int>()
                if (activeBets.containsKey("BIG")) forbiddenNumbers.addAll(listOf(5, 6, 7, 8, 9))
                if (activeBets.containsKey("SMALL")) forbiddenNumbers.addAll(listOf(0, 1, 2, 3, 4))
                activeBets.keys.forEach { key ->
                    key.toIntOrNull()?.let { forbiddenNumbers.add(it) }
                }
                val allowed = (0..9).filter { it !in forbiddenNumbers }
                if (allowed.isNotEmpty()) allowed.random() else if (activeBets.containsKey("BIG")) 2 else 7
            }
            else -> Random.nextInt(0, 10)
        }

        val choice = if (winningNumber >= 5) BigSmallChoice.BIG else BigSmallChoice.SMALL
        val color = when (winningNumber) {
            0 -> ParityColor.VIOLET
            5 -> ParityColor.VIOLET
            1, 3, 7, 9 -> ParityColor.GREEN
            else -> ParityColor.RED
        }

        val roundResult = BigSmallRoundResult(
            periodId = _bigSmallPeriod.value,
            winningNumber = winningNumber,
            choice = choice,
            color = color,
            totalPool = Random.nextDouble(25000.0, 95000.0)
        )

        // Calculate winnings for active bets in this round
        var totalWon = 0.0

        activeBets.forEach { (betKey, betAmt) ->
            if (betKey == "BIG" && choice == BigSmallChoice.BIG) {
                totalWon += betAmt * 2.0
            } else if (betKey == "SMALL" && choice == BigSmallChoice.SMALL) {
                totalWon += betAmt * 2.0
            } else if (betKey == winningNumber.toString()) {
                totalWon += betAmt * 9.0
            }
        }

        val totalBetInRound = activeBets.values.sum()
        if (totalWon > 0.0) {
            recordWin(totalWon, "Big Small Win: Round #${_bigSmallPeriod.value} ($choice #$winningNumber)")
        }
        if (totalBetInRound > 0.0) {
            _lastBigSmallSettlement.value = RoundSettlementSummary(
                gameType = "BIG_SMALL",
                periodId = _bigSmallPeriod.value,
                winningNumber = winningNumber,
                choice = choice,
                colors = listOf(color),
                totalBetAmount = totalBetInRound,
                wonAmount = totalWon
            )
        }

        _myActiveBigSmallBets.value = emptyMap()
        _bigSmallHistory.value = listOf(roundResult) + _bigSmallHistory.value.take(24)
        _bigSmallPeriod.value = nextPeriod

        // Reset one-time overrides only after a real player bet round on the Player device
        if (!isAdminMonitorOnly && activeBets.isNotEmpty() && (config.bigSmallOverride != null || config.bigSmallNumberOverride != null)) {
            _adminConfig.value = _adminConfig.value.copy(
                bigSmallOverride = null,
                bigSmallNumberOverride = null
            )
            writeAdminConfigFields(
                hashMapOf(
                    "bigSmallOverride" to "",
                    "bigSmallNumberOverride" to -1
                )
            )
        }
    }

    fun placeBigSmallBet(betKey: String, amount: Double): Boolean {
        val user = _currentUser.value ?: return false
        if (user.wallet.totalBalance < amount || amount <= 0) return false
        if (_bigSmallTimerSeconds.value <= 5) return false

        deductBetAmount(amount, "Big Small Bet: $betKey (₹$amount)")
        val currentBets = _myActiveBigSmallBets.value.toMutableMap()
        currentBets[betKey] = (currentBets[betKey] ?: 0.0) + amount
        _myActiveBigSmallBets.value = currentBets
        playGameSound()
        return true
    }

    fun setBigSmallOverride(choice: BigSmallChoice?, number: Int?) {
        _adminConfig.value = _adminConfig.value.copy(
            bigSmallOverride = choice,
            bigSmallNumberOverride = number
        )
        writeAdminConfigFields(
            hashMapOf(
                "bigSmallOverride" to (choice?.name ?: ""),
                "bigSmallNumberOverride" to (number ?: -1)
            )
        )
        logAudit("BIG_SMALL_RIG", "Admin", "Choice: ${choice?.name ?: "FAIR"}, Num: $number")
    }

    // =========================================================================
    // 5D LOTTERY 1:30 (BIG/SMALL + COLOR PREDICTION + EXACT DIGIT • 90s TIMER)
    // =========================================================================

    private fun startFiveDTimer() {
        scope.launch {
            while (isActive) {
                for (sec in 90 downTo 1) {
                    _fiveDTimerSeconds.value = sec
                    delay(1000)
                }
                resolveFiveDRound()
            }
        }
    }

    private fun initFiveDHistory() {
        val sample = listOf(
            FiveDRoundResult("20261028001", listOf(7, 2, 9, 4, 5)),
            FiveDRoundResult("20261028002", listOf(3, 8, 1, 6, 0)),
            FiveDRoundResult("20261028003", listOf(5, 4, 7, 2, 9)),
            FiveDRoundResult("20261028004", listOf(2, 9, 0, 8, 3)),
            FiveDRoundResult("20261028005", listOf(8, 1, 6, 3, 4)),
            FiveDRoundResult("20261028006", listOf(0, 7, 4, 5, 2))
        )
        _fiveDHistory.value = sample
    }

    private fun fiveDColorsForDigit(digit: Int): List<ParityColor> = when (digit) {
        0 -> listOf(ParityColor.RED, ParityColor.VIOLET)
        5 -> listOf(ParityColor.GREEN, ParityColor.VIOLET)
        1, 3, 7, 9 -> listOf(ParityColor.GREEN)
        else -> listOf(ParityColor.RED)
    }

    private fun fiveDPrimaryColorForDigit(digit: Int): ParityColor = when (digit) {
        0, 5 -> ParityColor.VIOLET
        1, 3, 7, 9 -> ParityColor.GREEN
        else -> ParityColor.RED
    }

    private fun calculateFiveDPositionPayout(digit: Int, positionBets: Map<String, Double>): Double {
        if (positionBets.isEmpty()) return 0.0
        val isBig = digit >= 5
        val colors = fiveDColorsForDigit(digit)
        var payout = 0.0
        positionBets.forEach { (betKey, betAmt) ->
            when {
                betKey == "BIG" && isBig -> payout += betAmt * 2.0
                betKey == "SMALL" && !isBig -> payout += betAmt * 2.0
                betKey == "GREEN" && colors.contains(ParityColor.GREEN) -> {
                    payout += betAmt * (if (colors.contains(ParityColor.VIOLET)) 1.5 else 2.0)
                }
                betKey == "RED" && colors.contains(ParityColor.RED) -> {
                    payout += betAmt * (if (colors.contains(ParityColor.VIOLET)) 1.5 else 2.0)
                }
                betKey == "VIOLET" && colors.contains(ParityColor.VIOLET) -> payout += betAmt * 4.5
                betKey == digit.toString() -> payout += betAmt * 9.0
            }
        }
        return payout
    }

    internal fun resolveFiveDRound() {
        val config = _adminConfig.value
        val nextPeriod = (System.currentTimeMillis() % 1000000).toString().padStart(6, '0')
        val activeBets = _myActiveFiveDBets.value
        val fiveDMode = config.fiveDOutcomeMode.ifBlank {
            if (config.fiveDPlayerWins) "PLAYER_WIN" else "HOUSE_WIN"
        }

        val betsByPosition = Array(5) { mutableMapOf<String, Double>() }
        activeBets.forEach { (fullKey, amount) ->
            val pos = fullKey.substringBefore(":").toIntOrNull()?.coerceIn(0, 4) ?: 0
            val betKey = fullKey.substringAfter(":")
            betsByPosition[pos][betKey] = (betsByPosition[pos][betKey] ?: 0.0) + amount
        }

        val finalDigits = List(5) { posIdx ->
            val posBets = betsByPosition[posIdx]
            when {
                posBets.isEmpty() -> Random.nextInt(0, 10)
                fiveDMode == "PLAYER_WIN" -> {
                    val scored = (0..9).map { d -> d to calculateFiveDPositionPayout(d, posBets) }
                    val bestScore = scored.maxOf { it.second }
                    val bestCandidates = scored.filter { it.second == bestScore && it.second > 0.0 }.map { it.first }
                    if (bestCandidates.isNotEmpty()) bestCandidates.random() else Random.nextInt(0, 10)
                }
                fiveDMode == "HOUSE_WIN" -> {
                    val scored = (0..9).map { d -> d to calculateFiveDPositionPayout(d, posBets) }
                    val minScore = scored.minOf { it.second }
                    val minCandidates = scored.filter { it.second == minScore }.map { it.first }
                    if (minCandidates.isNotEmpty()) minCandidates.random() else Random.nextInt(0, 10)
                }
                else -> Random.nextInt(0, 10)
            }
        }

        var totalWon = 0.0
        for (posIdx in 0..4) {
            totalWon += calculateFiveDPositionPayout(finalDigits[posIdx], betsByPosition[posIdx])
        }

        val primaryPos = activeBets.keys.firstOrNull()?.substringBefore(":")?.toIntOrNull()?.coerceIn(0, 4) ?: 0
        val primaryDigit = finalDigits[primaryPos]
        val posLabels = listOf("A", "B", "C", "D", "E")

        val roundResult = FiveDRoundResult(
            periodId = _fiveDPeriod.value,
            digits = finalDigits,
            totalSum = finalDigits.sum(),
            primaryDigit = primaryDigit,
            isBig = primaryDigit >= 5,
            color = fiveDPrimaryColorForDigit(primaryDigit),
            totalPool = Random.nextDouble(30000.0, 98000.0)
        )

        val totalBetInRound = activeBets.values.sum()
        if (totalWon > 0.0) {
            recordWin(
                totalWon,
                "5D Win: Round #${_fiveDPeriod.value} (${posLabels[primaryPos]}=$primaryDigit)"
            )
        }
        if (totalBetInRound > 0.0) {
            _lastFiveDSettlement.value = RoundSettlementSummary(
                gameType = "FIVE_D",
                periodId = _fiveDPeriod.value,
                winningNumber = primaryDigit,
                choice = if (primaryDigit >= 5) BigSmallChoice.BIG else BigSmallChoice.SMALL,
                colors = fiveDColorsForDigit(primaryDigit),
                totalBetAmount = totalBetInRound,
                wonAmount = totalWon
            )
        }

        _myActiveFiveDBets.value = emptyMap()
        _fiveDHistory.value = listOf(roundResult) + _fiveDHistory.value.take(24)
        _fiveDPeriod.value = "2026$nextPeriod"
    }

    fun placeFiveDBet(posIndex: Int, betKey: String, amount: Double): Boolean {
        val user = _currentUser.value ?: return false
        if (user.wallet.totalBalance < amount || amount <= 0.0) return false
        if (_fiveDTimerSeconds.value <= 5) return false

        val safePos = posIndex.coerceIn(0, 4)
        val posLabels = listOf("A", "B", "C", "D", "E")
        if (!deductBetAmount(amount, "5D ${posLabels[safePos]} $betKey Bet (₹${amount.toInt()})")) return false

        val key = "$safePos:$betKey"
        val updated = _myActiveFiveDBets.value.toMutableMap()
        updated[key] = (updated[key] ?: 0.0) + amount
        _myActiveFiveDBets.value = updated
        playGameSound()
        return true
    }

    // =========================================================================
    // 51CLUB LUCKY SPIN WHEEL
    // =========================================================================

    fun playSpinWheel(betAmount: Double, onResult: (SpinSector, Double) -> Unit): Boolean {
        val user = _currentUser.value ?: return false
        if (user.wallet.totalBalance < betAmount || betAmount <= 0) return false

        deductBetAmount(betAmount, "51CLUB Spin Bet")

        val sectors = listOf(
            SpinSector(1, "0x (Try Again)", 0.0, 0xFF64748B),
            SpinSector(2, "2x Double", 2.0, 0xFF00E676),
            SpinSector(3, "0.5x Half", 0.5, 0xFFFFB800),
            SpinSector(4, "5x Mega Win", 5.0, 0xFF9C27B0),
            SpinSector(5, "1.5x Return", 1.5, 0xFF2979FF),
            SpinSector(6, "10x JACKPOT", 10.0, 0xFFFF3366)
        )

        val cfg = _adminConfig.value
        val spinMode = cfg.spinOutcomeMode.ifBlank {
            if (cfg.spinPlayerWins) "PLAYER_WIN" else "HOUSE_WIN"
        }
        val picked = when (spinMode) {
            "PLAYER_WIN" -> sectors[5] // 10x JACKPOT (Guaranteed Player Win!)
            "HOUSE_WIN" -> if (cfg.nonAviatorMasterMode == "RANDOM_STEALTH" && Random.nextDouble() < 0.30) {
                sectors[2] // 0.5x Half (Stealth partial loss so wheel feels varied while player loses)
            } else {
                sectors[0] // 0x (Guaranteed Player Loss!)
            }
            else -> {
                val r = Random.nextDouble()
                when {
                    r < 0.40 -> sectors[0]
                    r < 0.70 -> sectors[2]
                    r < 0.90 -> sectors[1]
                    r < 0.97 -> sectors[4]
                    else -> sectors[5]
                }
            }
        }

        val winnings = betAmount * picked.multiplier
        if (winnings > 0) {
            recordWin(winnings, "51CLUB Spin (${picked.label})")
        } else {
            recordLoss(betAmount, "51CLUB Spin: ${picked.label}")
        }

        playGameSound()
        onResult(picked, winnings)
        return true
    }

    // =========================================================================
    // FANTASY CRICKET
    // =========================================================================

    private fun initFantasyData() {
        val players = listOf(
            CricketPlayer("P1", "Virat Kohli", "IND", PlayerRole.BATSMAN, 10.5, 94, 88),
            CricketPlayer("P2", "Rohit Sharma", "IND", PlayerRole.BATSMAN, 10.0, 82, 80),
            CricketPlayer("P3", "Hardik Pandya", "IND", PlayerRole.ALL_ROUNDER, 9.5, 78, 75),
            CricketPlayer("P4", "Jasprit Bumrah", "IND", PlayerRole.BOWLER, 9.5, 96, 92),
            CricketPlayer("P5", "Rishabh Pant", "IND", PlayerRole.WICKET_KEEPER, 9.0, 68, 65),
            CricketPlayer("P6", "Babar Azam", "PAK", PlayerRole.BATSMAN, 10.0, 79, 70),
            CricketPlayer("P7", "Shaheen Afridi", "PAK", PlayerRole.BOWLER, 9.0, 85, 72),
            CricketPlayer("P8", "Mohammad Rizwan", "PAK", PlayerRole.WICKET_KEEPER, 9.0, 72, 60),
            CricketPlayer("P9", "Shadab Khan", "PAK", PlayerRole.ALL_ROUNDER, 8.5, 64, 55),
            CricketPlayer("P10", "Mohammed Shami", "IND", PlayerRole.BOWLER, 8.5, 76, 58),
            CricketPlayer("P11", "Haris Rauf", "PAK", PlayerRole.BOWLER, 8.5, 70, 52)
        )
        _cricketPlayers.value = players

        val contests = listOf(
            FantasyContest(
                id = "C-101",
                title = "Mega Grand League",
                matchTitle = "IND vs PAK - Asia Cup 2026",
                entryFee = 49.0,
                prizePool = 1000000.0,
                firstPrize = 250000.0,
                totalSpots = 25000,
                filledSpots = 18450,
                maxWinnersPercent = 65
            ),
            FantasyContest(
                id = "C-102",
                title = "Winner Takes All (Head to Head)",
                matchTitle = "IND vs PAK - Asia Cup 2026",
                entryFee = 199.0,
                prizePool = 360.0,
                firstPrize = 360.0,
                totalSpots = 2,
                filledSpots = 1,
                maxWinnersPercent = 50
            )
        )
        _fantasyContests.value = contests
    }

    fun joinContestWithTeam(
        contestId: String,
        playerIds: List<String>,
        capId: String,
        vcId: String
    ): Boolean {
        val user = _currentUser.value ?: return false
        val contest = _fantasyContests.value.find { it.id == contestId } ?: return false

        if (user.wallet.totalBalance < contest.entryFee) return false
        if (playerIds.size != 11) return false

        deductBetAmount(contest.entryFee, "Fantasy Entry: ${contest.title}")

        val team = FantasyTeam(
            contestId = contestId,
            selectedPlayerIds = playerIds,
            captainId = capId,
            viceCaptainId = vcId,
            totalPoints = Random.nextInt(120, 280),
            currentRank = Random.nextInt(1, 40)
        )
        _myFantasyTeams.value = _myFantasyTeams.value + team

        val updatedContests = _fantasyContests.value.map {
            if (it.id == contestId) it.copy(filledSpots = (it.filledSpots + 1).coerceAtMost(it.totalSpots))
            else it
        }
        _fantasyContests.value = updatedContests

        playGameSound()
        return true
    }

    fun joinMultiSportFantasyContest(
        contestTitle: String,
        sportLabel: String,
        modeLabel: String,
        entryFee: Double
    ): Boolean {
        val user = _currentUser.value ?: return false
        if (user.wallet.totalBalance < entryFee || entryFee <= 0.0) return false
        return deductBetAmount(
            amount = entryFee,
            reason = "Fantasy Entry [$sportLabel • $modeLabel]: $contestTitle"
        )
    }

    fun settleFantasyContestPrize(
        contestTitle: String,
        sportLabel: String,
        payoutAmount: Double
    ) {
        if (payoutAmount <= 0.0) return
        recordWin(
            amount = payoutAmount,
            reason = "Fantasy Win [$sportLabel]: $contestTitle"
        )
    }

    // =========================================================================
    // WALLET & DEPOSIT / WITHDRAWAL WORKFLOW (CLOUD SYNCED)
    // =========================================================================

    fun getTodayDepositedAmount(mobile: String): Double {
        val startOfDay = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        return _transactions.value
            .filter {
                it.userMobile == mobile &&
                    it.type == TransactionType.DEPOSIT &&
                    it.status != TransactionStatus.REJECTED &&
                    it.timestamp >= startOfDay
            }
            .sumOf { it.amount }
    }

    @Volatile
    var lastDepositError: String = ""
        private set

    fun normalizeUtr(raw: String): String =
        raw.trim().filter { it.isLetterOrDigit() }.uppercase(java.util.Locale.US)

    fun isUtrAlreadySubmitted(utrNumber: String): Boolean {
        val normalized = normalizeUtr(utrNumber)
        if (normalized.length < 8) return false
        return _transactions.value.any { existing ->
            existing.utrNumber.isNotBlank() &&
                normalizeUtr(existing.utrNumber) == normalized
        }
    }

    /**
     * User submits a Deposit request with UPI UTR number.
     * Uploaded to Firestore `transactions/{id}` so Admin phone sees it instantly!
     */
    fun depositViaGateway(
        amount: Double,
        utrNumber: String,
        paymentMethod: String,
        receiptImageBase64: String = "",
        userRemark: String = "",
        requireScreenshot: Boolean = false
    ): Boolean {
        lastDepositError = ""
        val user = _currentUser.value ?: return false
        val minDep = _adminConfig.value.minDepositAmount
        val maxDep = _adminConfig.value.maxDepositAmount
        val cleanUtr = utrNumber.trim()
        if (amount < minDep) {
            lastDepositError = "Deposit amount (₹${String.format("%.2f", amount)}) is below minimum limit ₹${minDep.toInt()}"
            dispatchTransactionFailureGmailAlert(
                user = user,
                type = TransactionType.DEPOSIT,
                amount = amount,
                paymentMethod = paymentMethod,
                failureReason = lastDepositError,
                utrNumber = cleanUtr
            )
            return false
        }
        if (amount > maxDep) {
            lastDepositError = "Deposit amount (₹${String.format("%.2f", amount)}) exceeds maximum limit ₹${maxDep.toInt()}"
            dispatchTransactionFailureGmailAlert(
                user = user,
                type = TransactionType.DEPOSIT,
                amount = amount,
                paymentMethod = paymentMethod,
                failureReason = lastDepositError,
                utrNumber = cleanUtr
            )
            return false
        }
        if (requireScreenshot && receiptImageBase64.isBlank()) {
            lastDepositError = "Pehle payment screenshot photo upload karein"
            return false
        }
        if (cleanUtr.length < 8) {
            lastDepositError = "Please enter valid 12-digit UTR number"
            dispatchTransactionFailureGmailAlert(
                user = user,
                type = TransactionType.DEPOSIT,
                amount = amount,
                paymentMethod = paymentMethod,
                failureReason = "Invalid UTR number (minimum 8 characters required)",
                utrNumber = cleanUtr
            )
            return false
        }
        if (isUtrAlreadySubmitted(cleanUtr)) {
            lastDepositError = "UTR already submit"
            dispatchTransactionFailureGmailAlert(
                user = user,
                type = TransactionType.DEPOSIT,
                amount = amount,
                paymentMethod = paymentMethod,
                failureReason = "UTR already submit (Duplicate UTR: $cleanUtr)",
                utrNumber = cleanUtr
            )
            return false
        }
        if (user.dailyDepositLimit > 0.0) {
            val todayDeposited = getTodayDepositedAmount(user.mobileNumber)
            if (todayDeposited + amount > user.dailyDepositLimit) {
                dispatchTransactionFailureGmailAlert(
                    user = user,
                    type = TransactionType.DEPOSIT,
                    amount = amount,
                    paymentMethod = paymentMethod,
                    failureReason = "Daily deposit limit (₹${user.dailyDepositLimit.toInt()}) exceeded. Already deposited today: ₹${todayDeposited.toInt()}",
                    utrNumber = cleanUtr
                )
                return false
            }
        }

        val activeCoupon = _selectedTopUpCoupon.value
        val couponBonus = if (activeCoupon != null) {
            ((amount * activeCoupon.bonusPercent) / 100.0).coerceAtMost(activeCoupon.maxBonusAmount)
        } else {
            0.0
        }
        val couponSuffix = if (activeCoupon != null) {
            " | Coupon ${activeCoupon.code} (+${activeCoupon.bonusPercent}% = ₹${String.format("%.0f", couponBonus)} extra)"
        } else {
            ""
        }
        val cleanRemark = userRemark.trim()
        val combinedRemark = if (cleanRemark.isNotBlank()) {
            "$cleanRemark (UTR: $utrNumber)$couponSuffix"
        } else {
            "Awaiting Admin approval for UTR: $utrNumber$couponSuffix"
        }

        val txnId = "DEP-${Random.nextInt(10000, 99999)}"
        val txn = TransactionRecord(
            id = txnId,
            userName = user.name,
            userMobile = user.mobileNumber,
            type = TransactionType.DEPOSIT,
            amount = amount,
            status = TransactionStatus.PENDING,
            paymentMethod = paymentMethod,
            utrNumber = utrNumber,
            remarks = combinedRemark,
            receiptImageBase64 = receiptImageBase64,
            agentRemark = "Awaiting Admin Verification"
        )
        addTransaction(txn)
        trackPlayerPendingDeposit(user.mobileNumber, txnId)
        maybeEmitPaymentRingtoneForTxn(txn, prevStatus = null, fromCloudSnapshot = false)

        if (activeCoupon != null) {
            markTopUpCouponUsed(activeCoupon.code)
        }
        // Note: addTransaction(txn) above already uploads the complete document (including receiptImageBase64) via syncTransactionToCloud(txn).
        dispatchTransactionGmailAlert(txn, user, "REQUESTED")
        pushInAppNotification(
            title = "💰 Deposit Submitted (₹${amount.toInt()})",
            message = "UTR $utrNumber verification in progress via $paymentMethod.",
            category = InAppNotificationCategory.WALLET,
            badgeText = "PENDING",
            targetRoute = "WALLET_HISTORY"
        )
        return true
    }

    /**
     * Attaches or replaces a payment screenshot (and optional user remark) on an existing deposit record.
     */
    fun attachDepositScreenshot(
        txnId: String,
        receiptImageBase64: String,
        userRemark: String? = null
    ): Boolean {
        if (txnId.isBlank() || receiptImageBase64.isBlank()) return false
        val existing = _transactions.value.find { it.id == txnId } ?: return false
        val updatedRemark = if (!userRemark.isNullOrBlank()) {
            "${userRemark.trim()} (UTR: ${existing.utrNumber})"
        } else {
            existing.remarks
        }
        val updatedTxn = existing.copy(
            receiptImageBase64 = receiptImageBase64,
            remarks = updatedRemark
        )
        val updatedList = _transactions.value.map { if (it.id == txnId) updatedTxn else it }
        _transactions.value = updatedList
        saveTransactionsLocal(updatedList)

        firestore?.collection("transactions")?.document(txnId)?.set(
            hashMapOf(
                "receiptImageBase64" to receiptImageBase64,
                "remarks" to updatedRemark
            ),
            SetOptions.merge()
        )?.addOnFailureListener { e ->
            Log.e("GameRepo", "attachDepositScreenshot sync failed: ${e.message}")
        }
        return true
    }

    /**
     * Instantly approves and credits a deposit verified as an original payment receipt by Gemini Vision AI.
     * Prevents duplicate UTR reuse across existing APPROVED or PENDING deposits.
     */
    fun depositAndAutoApproveByAi(
        amount: Double,
        utrNumber: String,
        paymentMethod: String,
        receiptImageBase64: String,
        userRemark: String = "",
        aiAppName: String = "UPI",
        aiConfidence: Int = 95,
        aiReason: String = "Original payment verified by AI"
    ): Result<TransactionRecord> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val minDep = _adminConfig.value.minDepositAmount
        val maxDep = _adminConfig.value.maxDepositAmount
        val cleanUtr = utrNumber.trim()
        if (amount < minDep || amount > maxDep) {
            val reason = "Deposit amount must be between ₹${minDep.toInt()} and ₹${maxDep.toInt()}"
            dispatchTransactionFailureGmailAlert(user, TransactionType.DEPOSIT, amount, "$paymentMethod (AI Verified)", reason, utrNumber = cleanUtr)
            return Result.failure(Exception(reason))
        }
        if (cleanUtr.length < 8) {
            val reason = "Valid 12-digit UTR number required for AI auto-success"
            dispatchTransactionFailureGmailAlert(user, TransactionType.DEPOSIT, amount, "$paymentMethod (AI Verified)", reason, utrNumber = cleanUtr)
            return Result.failure(Exception(reason))
        }
        if (receiptImageBase64.isBlank()) {
            val reason = "Payment screenshot required for AI verification"
            dispatchTransactionFailureGmailAlert(user, TransactionType.DEPOSIT, amount, "$paymentMethod (AI Verified)", reason, utrNumber = cleanUtr)
            return Result.failure(Exception(reason))
        }
        if (user.dailyDepositLimit > 0.0) {
            val todayDeposited = getTodayDepositedAmount(user.mobileNumber)
            if (todayDeposited + amount > user.dailyDepositLimit) {
                val reason = "Daily deposit limit (₹${user.dailyDepositLimit.toInt()}) exceeded"
                dispatchTransactionFailureGmailAlert(user, TransactionType.DEPOSIT, amount, "$paymentMethod (AI Verified)", reason, utrNumber = cleanUtr)
                return Result.failure(Exception(reason))
            }
        }
        val duplicate = _transactions.value.any {
            it.type == TransactionType.DEPOSIT &&
                it.status != TransactionStatus.REJECTED &&
                it.utrNumber.equals(cleanUtr, ignoreCase = true)
        }
        if (duplicate) {
            val reason = "Duplicate UTR: This UTR ($cleanUtr) was already submitted."
            dispatchTransactionFailureGmailAlert(user, TransactionType.DEPOSIT, amount, "$paymentMethod (AI Verified)", reason, utrNumber = cleanUtr)
            return Result.failure(Exception(reason))
        }

        val activeCoupon = _selectedTopUpCoupon.value
        val couponBonus = if (activeCoupon != null) {
            ((amount * activeCoupon.bonusPercent) / 100.0).coerceAtMost(activeCoupon.maxBonusAmount)
        } else {
            0.0
        }
        val couponSuffix = if (activeCoupon != null) {
            " | Coupon ${activeCoupon.code} (+${activeCoupon.bonusPercent}% = ₹${String.format("%.0f", couponBonus)} extra)"
        } else {
            ""
        }

        val cleanUserRemark = userRemark.trim()
        val combinedRemark = if (cleanUserRemark.isNotBlank()) {
            "$cleanUserRemark (UTR: $cleanUtr)$couponSuffix"
        } else {
            "AI Verified Payment (UTR: $cleanUtr)$couponSuffix"
        }
        val agentRemarkText = "Success (AI Verified • $aiAppName • ${aiConfidence}% • ${aiReason.take(60)})"

        val txnId = "DEP-${Random.nextInt(10000, 99999)}"
        val txn = TransactionRecord(
            id = txnId,
            userName = user.name,
            userMobile = user.mobileNumber,
            type = TransactionType.DEPOSIT,
            amount = amount,
            status = TransactionStatus.APPROVED,
            paymentMethod = "$paymentMethod (AI Verified)",
            utrNumber = cleanUtr,
            remarks = combinedRemark,
            receiptImageBase64 = receiptImageBase64,
            agentRemark = agentRemarkText
        )
        addTransaction(txn)
        maybeEmitPaymentRingtoneForTxn(txn, prevStatus = null, fromCloudSnapshot = false)

        val updatedWallet = user.wallet.copy(
            depositBalance = sanitizeMoney(user.wallet.depositBalance + amount),
            bonusBalance = sanitizeMoney(user.wallet.bonusBalance + couponBonus)
        )
        val updatedUser = user.copy(wallet = updatedWallet)
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        saveUserLocal(updatedUser)
        syncUserToCloud(updatedUser, isAdminAction = true)

        if (activeCoupon != null) {
            markTopUpCouponUsed(activeCoupon.code)
        }
        // Note: addTransaction(txn) above already uploads the complete document (including receiptImageBase64) via syncTransactionToCloud(txn).
        logAudit("AI_AUTO_APPROVE_DEPOSIT", user.mobileNumber, "AI auto-approved ₹$amount (UTR: $cleanUtr, $aiAppName $aiConfidence%)")
        dispatchTransactionGmailAlert(txn, updatedUser, "SUCCESS")
        return Result.success(txn)
    }

    /**
     * Promotes an existing PENDING deposit to APPROVED ("Success") after attaching an AI-verified original screenshot.
     */
    fun aiVerifyAndAutoApproveExistingDeposit(
        txnId: String,
        receiptImageBase64: String,
        aiAppName: String = "UPI",
        aiConfidence: Int = 95
    ): Result<TransactionRecord> {
        val existing = _transactions.value.find { it.id == txnId }
            ?: return Result.failure(Exception("Transaction not found"))
        if (existing.type != TransactionType.DEPOSIT || existing.status != TransactionStatus.PENDING) {
            return Result.failure(Exception("Deposit is already ${existing.status.label}"))
        }
        val duplicate = existing.utrNumber.isNotBlank() && _transactions.value.any {
            it.id != txnId &&
                it.type == TransactionType.DEPOSIT &&
                it.status == TransactionStatus.APPROVED &&
                it.utrNumber.equals(existing.utrNumber, ignoreCase = true)
        }
        if (duplicate) {
            val reason = "Duplicate UTR (${existing.utrNumber}) already approved."
            val affected = _allUsers.value.find { it.mobileNumber == existing.userMobile } ?: _currentUser.value
            if (affected != null) {
                dispatchTransactionFailureGmailAlert(
                    user = affected,
                    type = TransactionType.DEPOSIT,
                    amount = existing.amount,
                    paymentMethod = existing.paymentMethod,
                    failureReason = reason,
                    txnId = txnId,
                    utrNumber = existing.utrNumber
                )
            }
            return Result.failure(Exception(reason))
        }

        attachDepositScreenshot(txnId, receiptImageBase64)
        approveTransaction(
            txnId = txnId,
            agentRemark = "Success (AI Verified • $aiAppName • ${aiConfidence}%)"
        )
        val approved = _transactions.value.find { it.id == txnId } ?: existing.copy(status = TransactionStatus.APPROVED)
        return Result.success(approved)
    }

    fun updateSavedBankAccount(
        accountNumber: String,
        ifscCode: String,
        holderName: String,
        bankName: String = "",
        upiId: String = ""
    ): Result<Boolean> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val updatedBank = SavedBankAccount(
            accountNumber = accountNumber.trim(),
            ifscCode = ifscCode.trim().uppercase(),
            holderName = holderName.trim(),
            bankName = bankName.trim(),
            upiId = upiId.trim()
        )
        val updatedUser = user.copy(savedBank = updatedBank)
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        saveUserLocal(updatedUser)
        syncUserToCloud(updatedUser)
        logAudit("BANK_UPDATE", user.mobileNumber, "Saved bank details: A/C=${updatedBank.accountNumber}, IFSC=${updatedBank.ifscCode}, UPI=${updatedBank.upiId}")
        return Result.success(true)
    }

    private val withdrawalRequestLock = Any()
    private val failureAlertCooldownMap = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /**
     * Returns the user's active PENDING withdrawal if one exists, or null when the user is allowed
     * to submit a new withdrawal request.
     */
    fun getPendingWithdrawalForUser(userMobile: String? = _currentUser.value?.mobileNumber): TransactionRecord? {
        val targetMobile = userMobile?.trim().orEmpty()
        if (targetMobile.isBlank()) return null
        val normTarget = targetMobile.filter { it.isDigit() }.takeLast(10)
        return _transactions.value.firstOrNull { txn ->
            txn.type == TransactionType.WITHDRAWAL &&
                txn.status == TransactionStatus.PENDING &&
                matchesUserMobileForWithdrawal(txn.userMobile, targetMobile, normTarget)
        }
    }

    private fun matchesUserMobileForWithdrawal(
        txnMobileRaw: String,
        targetMobile: String,
        normTarget: String
    ): Boolean {
        val txnMobile = txnMobileRaw.trim()
        if (txnMobile.isEmpty()) return false
        if (txnMobile == targetMobile) return true
        val normTxn = txnMobile.filter { it.isDigit() }.takeLast(10)
        return normTarget.length == 10 && normTxn == normTarget
    }

    /**
     * User requests a withdrawal to UPI or Bank.
     * Enforces a strict single-active-pending-withdrawal rule per user, deducts immediately from
     * winningsBalance, and uploads to Firestore with bank & UPI info.
     */
    fun requestWithdrawal(
        amount: Double,
        upiId: String = "",
        accountNumber: String = "",
        ifscCode: String = "",
        holderName: String = "",
        bankName: String = "",
        saveAccountDetails: Boolean = true
    ): Result<Boolean> {
        val updatedUser: User
        val txn: TransactionRecord
        val gstPct: Double
        val gstCharge: Double
        val netPayout: Double
        val destination: String
        val txnId: String

        synchronized(withdrawalRequestLock) {
            val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
            val previewDest = when {
                accountNumber.isNotBlank() && upiId.isNotBlank() -> "A/C: $accountNumber ($ifscCode) & UPI: $upiId"
                accountNumber.isNotBlank() -> "Bank A/C: $accountNumber ($ifscCode), Name: $holderName"
                upiId.isNotBlank() -> "UPI: $upiId"
                else -> "Not provided"
            }
            val pendingExisting = getPendingWithdrawalForUser(user.mobileNumber)
            if (pendingExisting != null) {
                dispatchTransactionFailureGmailAlert(
                    user = user,
                    type = TransactionType.WITHDRAWAL,
                    amount = amount,
                    paymentMethod = previewDest,
                    failureReason = "Request Already Created (previous withdrawal ${pendingExisting.id} of ₹${String.format("%.2f", pendingExisting.amount)} is still PENDING)",
                    upiId = upiId.trim(),
                    bankAccount = accountNumber.trim(),
                    ifsc = ifscCode.trim().uppercase(),
                    holderName = holderName.trim()
                )
                return Result.failure(Exception("Request Already Created"))
            }

            val minAmount = _adminConfig.value.minWithdrawalAmount
            if (amount < minAmount) {
                val reason = "Minimum withdrawal is ₹${minAmount}"
                dispatchTransactionFailureGmailAlert(
                    user = user,
                    type = TransactionType.WITHDRAWAL,
                    amount = amount,
                    paymentMethod = previewDest,
                    failureReason = reason,
                    upiId = upiId.trim(),
                    bankAccount = accountNumber.trim(),
                    ifsc = ifscCode.trim().uppercase(),
                    holderName = holderName.trim()
                )
                return Result.failure(Exception(reason))
            }
            if (user.wallet.winningsBalance < amount) {
                val reason = "Insufficient winnings balance. Available: ₹${user.wallet.winningsBalance}"
                dispatchTransactionFailureGmailAlert(
                    user = user,
                    type = TransactionType.WITHDRAWAL,
                    amount = amount,
                    paymentMethod = previewDest,
                    failureReason = reason,
                    upiId = upiId.trim(),
                    bankAccount = accountNumber.trim(),
                    ifsc = ifscCode.trim().uppercase(),
                    holderName = holderName.trim()
                )
                return Result.failure(Exception(reason))
            }
            if (upiId.isBlank() && accountNumber.isBlank()) {
                val reason = "Please enter either Bank Account Number or UPI ID"
                dispatchTransactionFailureGmailAlert(
                    user = user,
                    type = TransactionType.WITHDRAWAL,
                    amount = amount,
                    paymentMethod = previewDest,
                    failureReason = reason,
                    upiId = upiId.trim(),
                    bankAccount = accountNumber.trim(),
                    ifsc = ifscCode.trim().uppercase(),
                    holderName = holderName.trim()
                )
                return Result.failure(Exception(reason))
            }

            // Deduct from winnings balance
            val updatedWallet = user.wallet.copy(
                winningsBalance = user.wallet.winningsBalance - amount
            )
            val newSavedBank = if (saveAccountDetails && (accountNumber.isNotBlank() || upiId.isNotBlank())) {
                SavedBankAccount(
                    accountNumber = if (accountNumber.isNotBlank()) accountNumber.trim() else user.savedBank.accountNumber,
                    ifscCode = if (ifscCode.isNotBlank()) ifscCode.trim().uppercase() else user.savedBank.ifscCode,
                    holderName = if (holderName.isNotBlank()) holderName.trim() else user.savedBank.holderName,
                    bankName = if (bankName.isNotBlank()) bankName.trim() else user.savedBank.bankName,
                    upiId = if (upiId.isNotBlank()) upiId.trim() else user.savedBank.upiId
                )
            } else {
                user.savedBank
            }

            updatedUser = user.copy(wallet = updatedWallet, savedBank = newSavedBank)
            _currentUser.value = updatedUser
            updateUserInList(updatedUser)
            saveUserLocal(updatedUser)

            destination = when {
                accountNumber.isNotBlank() && upiId.isNotBlank() -> "A/C: $accountNumber ($ifscCode) & UPI: $upiId"
                accountNumber.isNotBlank() -> "Bank A/C: $accountNumber ($ifscCode), Name: $holderName"
                else -> "UPI: $upiId"
            }
            gstPct = _adminConfig.value.withdrawalGstPercent.coerceIn(0.0, 50.0)
            gstCharge = sanitizeMoney(amount * (gstPct / 100.0))
            netPayout = sanitizeMoney((amount - gstCharge).coerceAtLeast(0.0))
            txnId = "WTH-${Random.nextInt(10000, 99999)}"
            txn = TransactionRecord(
                id = txnId,
                userName = user.name,
                userMobile = user.mobileNumber,
                type = TransactionType.WITHDRAWAL,
                amount = amount,
                status = TransactionStatus.PENDING,
                paymentMethod = destination,
                remarks = "Withdrawal to $destination | Gross ₹${String.format("%.2f", amount)} - ${String.format("%.1f", gstPct)}% GST (₹${String.format("%.2f", gstCharge)}) = Net ₹${String.format("%.2f", netPayout)}",
                bankAccountNumber = accountNumber.trim(),
                bankIfsc = ifscCode.trim().uppercase(),
                bankHolderName = holderName.trim(),
                upiId = upiId.trim(),
                gstCharge = gstCharge,
                netPayout = netPayout
            )
            addTransaction(txn)
        }

        syncUserToCloud(updatedUser)
        firestore?.collection("transactions")?.document(txnId)?.set(
            hashMapOf(
                "id" to txnId,
                "userName" to updatedUser.name,
                "userMobile" to updatedUser.mobileNumber,
                "type" to TransactionType.WITHDRAWAL.name,
                "amount" to amount,
                "gstPercent" to gstPct,
                "gstCharge" to gstCharge,
                "netPayout" to netPayout,
                "status" to TransactionStatus.PENDING.name,
                "paymentMethod" to destination,
                "remarks" to txn.remarks,
                "bankAccountNumber" to accountNumber.trim(),
                "bankIfsc" to ifscCode.trim().uppercase(),
                "bankHolderName" to holderName.trim(),
                "upiId" to upiId.trim(),
                "timestamp" to txn.timestamp
            )
        )?.addOnFailureListener { e ->
            val errMsg = e.localizedMessage ?: "Cloud sync failed"
            _cloudSyncError.value = errMsg
            dispatchTransactionFailureGmailAlert(
                user = updatedUser,
                type = TransactionType.WITHDRAWAL,
                amount = amount,
                paymentMethod = destination,
                failureReason = "Withdrawal cloud sync failed: $errMsg",
                txnId = txnId,
                upiId = upiId.trim(),
                bankAccount = accountNumber.trim(),
                ifsc = ifscCode.trim().uppercase(),
                holderName = holderName.trim()
            )
        }
        dispatchTransactionGmailAlert(txn, updatedUser, "REQUESTED")
        pushInAppNotification(
            title = "🏦 Withdrawal Requested (₹${amount.toInt()})",
            message = "Net payout ₹${String.format("%.2f", netPayout)} queued for instant transfer.",
            category = InAppNotificationCategory.WALLET,
            badgeText = "WITHDRAW",
            targetRoute = "WALLET_HISTORY"
        )
        return Result.success(true)
    }

    fun requestWithdrawal(amount: Double, upiId: String, bankDetails: String): Result<Boolean> {
        val acc = if (bankDetails.contains("A/C:")) bankDetails.substringAfter("A/C:").substringBefore(",").trim() else bankDetails
        val ifsc = if (bankDetails.contains("IFSC:")) bankDetails.substringAfter("IFSC:").trim() else ""
        return requestWithdrawal(
            amount = amount,
            upiId = upiId,
            accountNumber = acc,
            ifscCode = ifsc,
            holderName = _currentUser.value?.name ?: "",
            saveAccountDetails = true
        )
    }

    // =========================================================================
    // ADMIN ACTIONS (CALLABLE FROM PHONE B VIA MASTER ADMIN APP)
    // =========================================================================

    fun approveTransaction(txnId: String, agentRemark: String = "Success") {
        val txn = _transactions.value.find { it.id == txnId } ?: return
        if (txn.status != TransactionStatus.PENDING) return

        val prevStatus = txn.status
        val finalAgentRemark = agentRemark.trim().ifBlank { "Success" }
        val updatedTxn = txn.copy(
            status = TransactionStatus.APPROVED,
            remarks = txn.remarks.ifBlank { "Success by Admin" },
            agentRemark = finalAgentRemark
        )
        val updatedList = _transactions.value.map { if (it.id == txnId) updatedTxn else it }
        pendingLocalTxnOverrides[txnId] = updatedTxn to System.currentTimeMillis()
        _transactions.value = updatedList
        saveTransactionsLocal(updatedList)
        if (isAdminMonitorOnly && _latestPaymentAlert.value?.txnId == txnId) {
            _latestPaymentAlert.value = null
            com.example.util.PaymentRingtonePlayer.stop()
        }
        maybeEmitPaymentRingtoneForTxn(updatedTxn, prevStatus = prevStatus, fromCloudSnapshot = false)

        // Update Firestore transaction status safely with merge
        firestore?.collection("transactions")?.document(txnId)?.set(
            hashMapOf(
                "status" to TransactionStatus.APPROVED.name,
                "remarks" to updatedTxn.remarks,
                "agentRemark" to finalAgentRemark
            ),
            SetOptions.merge()
        )?.addOnFailureListener { e ->
            val errMsg = e.localizedMessage ?: "Approve txn sync failed"
            _cloudSyncError.value = errMsg
            val targetUser = _allUsers.value.find { it.mobileNumber == txn.userMobile }
                ?: User(id = "SG-${txn.userMobile.takeLast(4)}", name = txn.userName, mobileNumber = txn.userMobile, wallet = Wallet())
            dispatchTransactionFailureGmailAlert(
                user = targetUser,
                type = txn.type,
                amount = txn.amount,
                paymentMethod = txn.paymentMethod,
                failureReason = "Admin approval cloud sync failed: $errMsg",
                txnId = txn.id,
                utrNumber = txn.utrNumber,
                upiId = txn.upiId,
                bankAccount = txn.bankAccountNumber,
                ifsc = txn.bankIfsc,
                holderName = txn.bankHolderName
            )
        }

        var affectedUser: User? = _allUsers.value.find { it.mobileNumber == txn.userMobile }
        if (txn.type == TransactionType.DEPOSIT) {
            if (affectedUser != null) {
                val updatedWallet = affectedUser.wallet.copy(
                    depositBalance = sanitizeMoney(affectedUser.wallet.depositBalance + txn.amount)
                )
                val updatedUser = affectedUser.copy(wallet = updatedWallet)
                updateUserInList(updatedUser)
                if (_currentUser.value?.mobileNumber == updatedUser.mobileNumber) {
                    _currentUser.value = updatedUser
                }
                syncUserToCloud(updatedUser, isAdminAction = true)
                affectedUser = updatedUser
            } else if (txn.userMobile.isNotBlank()) {
                firestore?.collection("users")?.document(txn.userMobile)?.get()
                    ?.addOnSuccessListener { doc ->
                        val base = if (doc.exists()) parseFirestoreUserDoc(doc) else null
                        val target = base ?: User(
                            id = "SG-${txn.userMobile.takeLast(4)}",
                            name = txn.userName.ifBlank { "Player" },
                            mobileNumber = txn.userMobile,
                            wallet = Wallet()
                        )
                        val updatedUser = target.copy(
                            wallet = target.wallet.copy(
                                depositBalance = sanitizeMoney(target.wallet.depositBalance + txn.amount)
                            )
                        )
                        _allUsers.value = sortUsersForDisplay(_allUsers.value + updatedUser)
                        syncUserToCloud(updatedUser, isAdminAction = true)
                    }
            }
        }
        logAudit("APPROVE_TXN", txn.userMobile, "Success ₹${txn.amount} ${txn.type.name} ($finalAgentRemark)")
        dispatchTransactionGmailAlert(updatedTxn, affectedUser, "SUCCESS")
        if (isAdminMonitorOnly || txn.type != TransactionType.DEPOSIT) {
            pushInAppNotification(
                title = if (txn.type == TransactionType.DEPOSIT) "🎉 Deposit Success (+₹${txn.amount.toInt()})" else "✅ Withdrawal Success (₹${txn.amount.toInt()})",
                message = "Transaction ${txn.id} ($finalAgentRemark) completed successfully.",
                category = InAppNotificationCategory.WALLET,
                badgeText = "SUCCESS",
                targetRoute = "WALLET_HISTORY"
            )
        }
    }

    fun rejectTransaction(txnId: String, reason: String = "Rejected by Admin") {
        val txn = _transactions.value.find { it.id == txnId } ?: return
        if (txn.status != TransactionStatus.PENDING) return

        val finalReason = reason.trim().ifBlank { "Rejected by Admin" }
        val updatedTxn = txn.copy(
            status = TransactionStatus.REJECTED,
            remarks = finalReason,
            agentRemark = finalReason
        )
        val updatedList = _transactions.value.map { if (it.id == txnId) updatedTxn else it }
        pendingLocalTxnOverrides[txnId] = updatedTxn to System.currentTimeMillis()
        _transactions.value = updatedList
        saveTransactionsLocal(updatedList)
        if (isAdminMonitorOnly && _latestPaymentAlert.value?.txnId == txnId) {
            _latestPaymentAlert.value = null
            com.example.util.PaymentRingtonePlayer.stop()
        }

        firestore?.collection("transactions")?.document(txnId)?.set(
            hashMapOf(
                "status" to TransactionStatus.REJECTED.name,
                "remarks" to finalReason,
                "agentRemark" to finalReason
            ),
            SetOptions.merge()
        )?.addOnFailureListener { e ->
            val errMsg = e.localizedMessage ?: "Reject txn sync failed"
            _cloudSyncError.value = errMsg
            val targetUser = _allUsers.value.find { it.mobileNumber == txn.userMobile }
                ?: User(id = "SG-${txn.userMobile.takeLast(4)}", name = txn.userName, mobileNumber = txn.userMobile, wallet = Wallet())
            dispatchTransactionFailureGmailAlert(
                user = targetUser,
                type = txn.type,
                amount = txn.amount,
                paymentMethod = txn.paymentMethod,
                failureReason = "Admin rejection cloud sync failed: $errMsg",
                txnId = txn.id,
                utrNumber = txn.utrNumber,
                upiId = txn.upiId,
                bankAccount = txn.bankAccountNumber,
                ifsc = txn.bankIfsc,
                holderName = txn.bankHolderName
            )
        }

        var affectedUser: User? = _allUsers.value.find { it.mobileNumber == txn.userMobile }
        if (txn.type == TransactionType.WITHDRAWAL) {
            if (affectedUser != null) {
                val updatedWallet = affectedUser.wallet.copy(
                    winningsBalance = sanitizeMoney(affectedUser.wallet.winningsBalance + txn.amount)
                )
                val updatedUser = affectedUser.copy(wallet = updatedWallet)
                updateUserInList(updatedUser)
                if (_currentUser.value?.mobileNumber == updatedUser.mobileNumber) {
                    _currentUser.value = updatedUser
                }
                syncUserToCloud(updatedUser, isAdminAction = true)
                affectedUser = updatedUser
            } else if (txn.userMobile.isNotBlank()) {
                firestore?.collection("users")?.document(txn.userMobile)?.get()
                    ?.addOnSuccessListener { doc ->
                        val base = if (doc.exists()) parseFirestoreUserDoc(doc) else null
                        val target = base ?: User(
                            id = "SG-${txn.userMobile.takeLast(4)}",
                            name = txn.userName.ifBlank { "Player" },
                            mobileNumber = txn.userMobile,
                            wallet = Wallet()
                        )
                        val updatedUser = target.copy(
                            wallet = target.wallet.copy(
                                winningsBalance = sanitizeMoney(target.wallet.winningsBalance + txn.amount)
                            )
                        )
                        _allUsers.value = sortUsersForDisplay(_allUsers.value + updatedUser)
                        syncUserToCloud(updatedUser, isAdminAction = true)
                    }
            }
        }
        logAudit("REJECT_TXN", txn.userMobile, "Rejected ₹${txn.amount}: $reason")
        dispatchTransactionGmailAlert(updatedTxn, affectedUser, "REJECTED")
        pushInAppNotification(
            title = "⚠️ ${txn.type.title} Rejected",
            message = "₹${txn.amount.toInt()} (${txn.id}): $finalReason",
            category = InAppNotificationCategory.SECURITY,
            badgeText = "ALERT",
            targetRoute = "WALLET_HISTORY"
        )
    }

    data class RefundResult(
        val success: Boolean,
        val message: String,
        val refundTxnId: String? = null
    )

    fun isRefundEntry(txn: TransactionRecord): Boolean {
        return txn.id.startsWith("REF-", ignoreCase = true) ||
            txn.paymentMethod.contains("Refund", ignoreCase = true) ||
            txn.remarks.startsWith("REFUND:", ignoreCase = true) ||
            txn.agentRemark.startsWith("Refund Success", ignoreCase = true)
    }

    fun isTransactionRefunded(txn: TransactionRecord): Boolean {
        if (isRefundEntry(txn)) return false
        if (txn.agentRemark.contains("REFUNDED", ignoreCase = true) ||
            txn.remarks.contains("[REFUNDED]", ignoreCase = true)
        ) {
            return true
        }
        val currentList = _transactions.value
        val snapshotCache = cachedRefundedState
        val refundedIds = if (snapshotCache != null && snapshotCache.first === currentList) {
            snapshotCache.second
        } else {
            val extracted = HashSet<String>()
            val parenRegex = Regex("\\(([^)]+)\\)")
            val txnPrefixRegex = Regex("Txn\\s+([^\\s•|,]+)", RegexOption.IGNORE_CASE)
            currentList.forEach { other ->
                if (isRefundEntry(other)) {
                    txnPrefixRegex.find(other.remarks)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let {
                        extracted.add(it.uppercase(Locale.US))
                    }
                    parenRegex.find(other.agentRemark)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let {
                        extracted.add(it.uppercase(Locale.US))
                    }
                }
            }
            cachedRefundedState = currentList to extracted
            extracted
        }
        return txn.id.uppercase(Locale.US) in refundedIds
    }

    fun processRefundTransaction(
        txnId: String,
        reason: String = "Refund processed by Admin",
        targetWallet: String = "DEPOSIT",
        creditToWallet: Boolean = true
    ): RefundResult {
        val txn = _transactions.value.find { it.id == txnId }
            ?: return RefundResult(false, "Transaction $txnId not found")
        if (isRefundEntry(txn)) {
            return RefundResult(false, "Selected entry is already a Refund record")
        }
        if (isTransactionRefunded(txn)) {
            return RefundResult(false, "Refund already processed for ${txn.id}")
        }
        val safeAmt = sanitizeMoney(txn.amount)
        if (safeAmt <= 0.0) {
            return RefundResult(false, "Invalid refund amount")
        }

        val finalReason = reason.trim().ifBlank { "Refund processed by Admin" }
        val normalizedWallet = if (targetWallet.equals("WINNINGS", ignoreCase = true)) "WINNINGS" else "DEPOSIT"
        val walletLabel = if (!creditToWallet) {
            "Bank/UPI"
        } else if (normalizedWallet == "WINNINGS") {
            "Winnings"
        } else {
            "Deposit"
        }
        val nextOriginalStatus = if (txn.status == TransactionStatus.PENDING) {
            TransactionStatus.REJECTED
        } else {
            txn.status
        }
        val updatedRemarks = if (txn.remarks.contains("[REFUNDED]", ignoreCase = true)) {
            txn.remarks
        } else {
            "[REFUNDED] ${txn.remarks}".trim()
        }
        val updatedAgentRemark = "REFUNDED ($walletLabel) | $finalReason"
        val updatedOrigTxn = txn.copy(
            status = nextOriginalStatus,
            remarks = updatedRemarks,
            agentRemark = updatedAgentRemark
        )

        val updatedList = _transactions.value.map { if (it.id == txnId) updatedOrigTxn else it }
        pendingLocalTxnOverrides[txnId] = updatedOrigTxn to System.currentTimeMillis()
        _transactions.value = updatedList
        saveTransactionsLocal(updatedList)
        if (isAdminMonitorOnly && _latestPaymentAlert.value?.txnId == txnId) {
            _latestPaymentAlert.value = null
            com.example.util.PaymentRingtonePlayer.stop()
        }

        firestore?.collection("transactions")?.document(txnId)?.set(
            hashMapOf(
                "status" to nextOriginalStatus.name,
                "remarks" to updatedRemarks,
                "agentRemark" to updatedAgentRemark
            ),
            SetOptions.merge()
        )?.addOnFailureListener { e ->
            _cloudSyncError.value = e.localizedMessage ?: "Refund original txn sync failed"
        }

        var affectedUser: User? = _allUsers.value.find { it.mobileNumber == txn.userMobile }
            ?: _currentUser.value?.takeIf { it.mobileNumber == txn.userMobile }

        if (creditToWallet) {
            if (affectedUser != null) {
                val updatedWallet = if (normalizedWallet == "WINNINGS") {
                    affectedUser.wallet.copy(
                        winningsBalance = sanitizeMoney(affectedUser.wallet.winningsBalance + safeAmt)
                    )
                } else {
                    affectedUser.wallet.copy(
                        depositBalance = sanitizeMoney(affectedUser.wallet.depositBalance + safeAmt)
                    )
                }
                val updatedUser = affectedUser.copy(wallet = updatedWallet)
                updateUserInList(updatedUser)
                if (_currentUser.value?.mobileNumber == updatedUser.mobileNumber) {
                    _currentUser.value = updatedUser
                }
                syncUserToCloud(updatedUser, isAdminAction = true)
                affectedUser = updatedUser
            } else if (txn.userMobile.isNotBlank()) {
                firestore?.collection("users")?.document(txn.userMobile)?.get()
                    ?.addOnSuccessListener { doc ->
                        val base = if (doc.exists()) parseFirestoreUserDoc(doc) else null
                        val target = base ?: User(
                            id = "SG-${txn.userMobile.takeLast(4)}",
                            name = txn.userName.ifBlank { "Player" },
                            mobileNumber = txn.userMobile,
                            wallet = Wallet()
                        )
                        val updatedWallet = if (normalizedWallet == "WINNINGS") {
                            target.wallet.copy(
                                winningsBalance = sanitizeMoney(target.wallet.winningsBalance + safeAmt)
                            )
                        } else {
                            target.wallet.copy(
                                depositBalance = sanitizeMoney(target.wallet.depositBalance + safeAmt)
                            )
                        }
                        val updatedUser = target.copy(wallet = updatedWallet)
                        _allUsers.value = sortUsersForDisplay(_allUsers.value + updatedUser)
                        syncUserToCloud(updatedUser, isAdminAction = true)
                    }
            }
        }

        val refundTxnId = "REF-${System.currentTimeMillis().toString().takeLast(5)}-${Random.nextInt(100, 999)}"
        val refundRecord = TransactionRecord(
            id = refundTxnId,
            userName = txn.userName.ifBlank { affectedUser?.name ?: "Player" },
            userMobile = txn.userMobile,
            type = TransactionType.ADMIN_CREDIT,
            amount = safeAmt,
            status = TransactionStatus.APPROVED,
            paymentMethod = if (creditToWallet) "Refund ($walletLabel Wallet)" else "Bank/UPI Refund",
            utrNumber = txn.utrNumber.ifBlank { txn.id },
            upiId = txn.upiId,
            remarks = "REFUND: Txn ${txn.id} | $finalReason",
            agentRemark = "Refund Success (${txn.id})"
        )
        addTransaction(refundRecord)
        logAudit("REFUND_TXN", txn.userMobile, "Refunded ₹$safeAmt for ${txn.id} ($walletLabel): $finalReason")
        dispatchTransactionGmailAlert(refundRecord, affectedUser, "REFUND SUCCESS")
        pushInAppNotification(
            title = "💸 Refund Processed (+₹${safeAmt.toInt()})",
            message = "₹${safeAmt.toInt()} refunded via $walletLabel for ${txn.id} ($finalReason).",
            category = InAppNotificationCategory.WALLET,
            badgeText = "REFUND",
            targetRoute = "WALLET_HISTORY"
        )
        return RefundResult(
            success = true,
            message = "✅ Refunded ₹${String.format(Locale.US, "%.2f", safeAmt)} ($walletLabel)",
            refundTxnId = refundTxnId
        )
    }

    fun issueManualRefund(
        userIdOrMobile: String,
        amount: Double,
        reason: String,
        targetWallet: String = "DEPOSIT",
        utrRef: String = "",
        creditToWallet: Boolean = true
    ): RefundResult {
        val safeAmt = sanitizeMoney(amount)
        if (safeAmt <= 0.0) return RefundResult(false, "Enter valid refund amount (> ₹0)")
        val query = userIdOrMobile.trim()
        val user = _allUsers.value.find { it.mobileNumber == query || it.id.equals(query, ignoreCase = true) }
            ?: _currentUser.value?.takeIf { it.mobileNumber == query || it.id.equals(query, ignoreCase = true) }
            ?: return RefundResult(false, "Player '$query' not found")

        val finalReason = reason.trim().ifBlank { "Direct Admin Refund" }
        val normalizedWallet = if (targetWallet.equals("WINNINGS", ignoreCase = true)) "WINNINGS" else "DEPOSIT"
        val walletLabel = if (!creditToWallet) "Bank/UPI" else if (normalizedWallet == "WINNINGS") "Winnings" else "Deposit"

        var updatedUser = user
        if (creditToWallet) {
            val updatedWallet = if (normalizedWallet == "WINNINGS") {
                user.wallet.copy(winningsBalance = sanitizeMoney(user.wallet.winningsBalance + safeAmt))
            } else {
                user.wallet.copy(depositBalance = sanitizeMoney(user.wallet.depositBalance + safeAmt))
            }
            updatedUser = user.copy(wallet = updatedWallet)
            updateUserInList(updatedUser)
            if (_currentUser.value?.mobileNumber == updatedUser.mobileNumber) {
                _currentUser.value = updatedUser
            }
            syncUserToCloud(updatedUser, isAdminAction = true)
        }

        val refundTxnId = "REF-${System.currentTimeMillis().toString().takeLast(5)}-${Random.nextInt(100, 999)}"
        val cleanUtr = utrRef.trim().ifBlank { refundTxnId }
        val refundRecord = TransactionRecord(
            id = refundTxnId,
            userName = updatedUser.name,
            userMobile = updatedUser.mobileNumber,
            type = TransactionType.ADMIN_CREDIT,
            amount = safeAmt,
            status = TransactionStatus.APPROVED,
            paymentMethod = if (creditToWallet) "Refund ($walletLabel Wallet)" else "Bank/UPI Refund",
            utrNumber = cleanUtr,
            remarks = "REFUND: Manual | $finalReason",
            agentRemark = "Refund Success ($walletLabel)"
        )
        addTransaction(refundRecord)
        logAudit("MANUAL_REFUND", updatedUser.mobileNumber, "Manual refund ₹$safeAmt ($walletLabel): $finalReason")
        dispatchTransactionGmailAlert(refundRecord, updatedUser, "REFUND SUCCESS")
        pushInAppNotification(
            title = "💸 Refund Credited (+₹${safeAmt.toInt()})",
            message = "Admin refunded ₹${safeAmt.toInt()} to your $walletLabel ($finalReason).",
            category = InAppNotificationCategory.WALLET,
            badgeText = "REFUND",
            targetRoute = "WALLET_HISTORY"
        )
        return RefundResult(
            success = true,
            message = "✅ Manual refund ₹${String.format(Locale.US, "%.2f", safeAmt)} credited to ${updatedUser.name}",
            refundTxnId = refundTxnId
        )
    }

    fun adjustUserWallet(
        userId: String,
        depositDelta: Double,
        winningsDelta: Double,
        bonusDelta: Double,
        remark: String
    ) {
        val user = _allUsers.value.find { it.mobileNumber == userId || it.id == userId } ?: return
        val safeDepDelta = if (depositDelta.isFinite()) depositDelta else 0.0
        val safeWinDelta = if (winningsDelta.isFinite()) winningsDelta else 0.0
        val safeBonDelta = if (bonusDelta.isFinite()) bonusDelta else 0.0
        val newDeposit = sanitizeMoney(sanitizeMoney(user.wallet.depositBalance) + safeDepDelta)
        val newWinnings = sanitizeMoney(sanitizeMoney(user.wallet.winningsBalance) + safeWinDelta)
        val newBonus = sanitizeMoney(sanitizeMoney(user.wallet.bonusBalance) + safeBonDelta)

        val updatedUser = user.copy(
            wallet = Wallet(depositBalance = newDeposit, winningsBalance = newWinnings, bonusBalance = newBonus)
        )
        updateUserInList(updatedUser)
        if (_currentUser.value?.mobileNumber == user.mobileNumber) {
            _currentUser.value = updatedUser
        }
        syncUserToCloud(updatedUser, isAdminAction = true)

        val totalDelta = depositDelta + winningsDelta + bonusDelta
        val txnType = if (totalDelta >= 0) TransactionType.ADMIN_CREDIT else TransactionType.ADMIN_DEBIT
        addTransaction(
            TransactionRecord(
                id = "ADM-${Random.nextInt(10000, 99999)}",
                userName = user.name,
                userMobile = user.mobileNumber,
                type = txnType,
                amount = Math.abs(totalDelta),
                status = TransactionStatus.APPROVED,
                paymentMethod = "Admin Balance Adjust",
                remarks = remark
            )
        )
        logAudit("WALLET_ADJUST", user.mobileNumber, "Adjusted by $totalDelta: $remark")
    }

    fun freezeUserAccount(userId: String, reason: String) {
        val user = _allUsers.value.find { it.mobileNumber == userId || it.id == userId } ?: return
        val updated = user.copy(isFrozen = true, freezeReason = reason)
        updateUserInList(updated)
        if (_currentUser.value?.mobileNumber == user.mobileNumber) {
            _currentUser.value = updated
        }
        syncUserToCloud(updated, isAdminAction = true)
        logAudit("USER_FREEZE", user.mobileNumber, "Suspended account: $reason")
    }

    fun unfreezeUserAccount(userId: String) {
        val user = _allUsers.value.find { it.mobileNumber == userId || it.id == userId } ?: return
        val updated = user.copy(isFrozen = false, freezeReason = "")
        updateUserInList(updated)
        if (_currentUser.value?.mobileNumber == user.mobileNumber) {
            _currentUser.value = updated
        }
        syncUserToCloud(updated, isAdminAction = true)
        logAudit("USER_UNFREEZE", user.mobileNumber, "Reactivated account")
    }

    fun syncAdminConfigToCloud() {
        val cfg = _adminConfig.value
        saveAdminConfigGameControlsLocal(cfg)
        val fs = firestore ?: return
        val safeMasterHash = if (SecurityCryptoHelper.isHashedPin(cfg.masterPin)) {
            cfg.masterPin
        } else {
            SecurityCryptoHelper.hashPin(cfg.masterPin)
        }
        val map = hashMapOf(
            "masterPin" to safeMasterHash,
            "masterPinHash" to safeMasterHash,
            "crashMode" to cfg.crashMode.name,
            "fixedNextCrashValue" to cfg.fixedNextCrashValue,
            "selectedAviatorProvider" to cfg.selectedAviatorProvider.id,
            "merchantUpiId" to cfg.merchantUpiId,
            "merchantUpiId2" to cfg.merchantUpiId2,
            "merchantUpiId3" to cfg.merchantUpiId3,
            "isAutoRotateUpiEnabled" to cfg.isAutoRotateUpiEnabled,
            "homeBanners" to homeBannersToCloudList(cfg.homeBanners),
            "promoCodes" to promoCodesToCloudList(cfg.promoCodes),
            "isAviatorEnabled" to cfg.isAviatorEnabled,
            "isColorParityEnabled" to cfg.isColorParityEnabled,
            "isSpinEnabled" to cfg.isSpinEnabled,
            "isFantasyEnabled" to cfg.isFantasyEnabled,
            "isTeenPattiEnabled" to cfg.isTeenPattiEnabled,
            "isDragonTigerEnabled" to cfg.isDragonTigerEnabled,
            "isCarRacingEnabled" to cfg.isCarRacingEnabled,
            "isCricketBettingEnabled" to cfg.isCricketBettingEnabled,
            "isBigSmallEnabled" to cfg.isBigSmallEnabled,
            "isLudoEnabled" to cfg.isLudoEnabled,
            "isFruitsEnabled" to cfg.isFruitsEnabled,
            "isEagleEnabled" to cfg.isEagleEnabled,
            "isChickenRoadEnabled" to cfg.isChickenRoadEnabled,
            "isMinesEnabled" to cfg.isMinesEnabled,
            "isBalloonEnabled" to cfg.isBalloonEnabled,
            "isFortuneCatchEnabled" to cfg.isFortuneCatchEnabled,
            "isRollxSpinEnabled" to cfg.isRollxSpinEnabled,
            "isMultiHot5Enabled" to cfg.isMultiHot5Enabled,
            "isMineIslandEnabled" to cfg.isMineIslandEnabled,
            "isLiveCasinoEnabled" to cfg.isLiveCasinoEnabled,
            "isHotCricketEnabled" to cfg.isHotCricketEnabled,
            "isTrainXEnabled" to cfg.isTrainXEnabled,
            "isTornadoRouletteEnabled" to cfg.isTornadoRouletteEnabled,
            "isCarXEnabled" to cfg.isCarXEnabled,
            "isBichoEnabled" to cfg.isBichoEnabled,
            "isRollxSmartEnabled" to cfg.isRollxSmartEnabled,
            "isTripleChanceEnabled" to cfg.isTripleChanceEnabled,
            "isMiniRouletteEnabled" to cfg.isMiniRouletteEnabled,
            "isFishPrawnCrabEnabled" to cfg.isFishPrawnCrabEnabled,
            "isPokerRouletteEnabled" to cfg.isPokerRouletteEnabled,
            "isBlackjackEnabled" to cfg.isBlackjackEnabled,
            "isTexasPokerEnabled" to cfg.isTexasPokerEnabled,
            "isCrashDuelXEnabled" to cfg.isCrashDuelXEnabled,
            "isRoyalRummyEnabled" to cfg.isRoyalRummyEnabled,
            "isPoolChampsEnabled" to cfg.isPoolChampsEnabled,
            "isSnakesNumbersEnabled" to cfg.isSnakesNumbersEnabled,
            "isBingoSkillEnabled" to cfg.isBingoSkillEnabled,
            "isCarromEnabled" to cfg.isCarromEnabled,
            "isFruitDartEnabled" to cfg.isFruitDartEnabled,
            "isSpeedChessEnabled" to cfg.isSpeedChessEnabled,
            "isFruitChopEnabled" to cfg.isFruitChopEnabled,
            "isBlockPuzzleEnabled" to cfg.isBlockPuzzleEnabled,
            "isSurferSharkEnabled" to cfg.isSurferSharkEnabled,
            "isDragonGemsEnabled" to cfg.isDragonGemsEnabled,
            "isVortexEnabled" to cfg.isVortexEnabled,
            "isK3Enabled" to cfg.isK3Enabled,
            "is5DEnabled" to cfg.is5DEnabled,
            "isTrxWinEnabled" to cfg.isTrxWinEnabled,
            "isMotoRacingEnabled" to cfg.isMotoRacingEnabled,
            "isLimbo91Enabled" to cfg.isLimbo91Enabled,
            "isPlinko91Enabled" to cfg.isPlinko91Enabled,
            "isDice91Enabled" to cfg.isDice91Enabled,
            "isDamanHiLoEnabled" to cfg.isDamanHiLoEnabled,
            "isDamanGoalEnabled" to cfg.isDamanGoalEnabled,
            "isDamanTowerEnabled" to cfg.isDamanTowerEnabled,
            "isDamanFishingEnabled" to cfg.isDamanFishingEnabled,
            "isDamanKenoEnabled" to cfg.isDamanKenoEnabled,
            "isDaman7UpDownEnabled" to cfg.isDaman7UpDownEnabled,
            "isDamanJhandiMundaEnabled" to cfg.isDamanJhandiMundaEnabled,
            "isDamanCoinFlipEnabled" to cfg.isDamanCoinFlipEnabled,
            "isWinfixExchangeEnabled" to cfg.isWinfixExchangeEnabled,
            "isWinfixAaaEnabled" to cfg.isWinfixAaaEnabled,
            "isWinfix32CardsEnabled" to cfg.isWinfix32CardsEnabled,
            "isWinfixTp2020Enabled" to cfg.isWinfixTp2020Enabled,
            "isWinfixAndarBaharEnabled" to cfg.isWinfixAndarBaharEnabled,
            "isWinfixLucky7Enabled" to cfg.isWinfixLucky7Enabled,
            "isWinfixWorliMatkaEnabled" to cfg.isWinfixWorliMatkaEnabled,
            "isWinfixBaccaratEnabled" to cfg.isWinfixBaccaratEnabled,

            "minDepositAmount" to cfg.minDepositAmount,
            "maxDepositAmount" to cfg.maxDepositAmount,
            "minWithdrawalAmount" to cfg.minWithdrawalAmount,
            "bannerTitle" to cfg.bannerTitle,
            "bannerSubtitle" to cfg.bannerSubtitle,
            "bannerBadge" to cfg.bannerBadge,
            "bannerTheme" to cfg.bannerTheme,
            "bannerCustomImageUrl" to cfg.bannerCustomImageUrl,
            "broadcastMessage" to cfg.broadcast.message,
            "broadcastTitle" to cfg.broadcast.title,
            "broadcastEnabled" to cfg.broadcast.isEnabled,
            "maintenanceMode" to cfg.maintenanceMode,
            "maintenanceMessage" to cfg.maintenanceMessage,
            "defaultReferralBonus" to cfg.defaultReferralBonus,
            "isReferralEnabled" to cfg.isReferralEnabled,
            "welcomeBonusAmount" to cfg.welcomeBonusAmount,
            "dailyLoginBonus" to cfg.dailyLoginBonus,
            "dailyCheckInAmount" to cfg.dailyCheckInAmount,
            "isDailyBonusEnabled" to cfg.isDailyBonusEnabled,

            // All Games Outcome Rigging & Player Wins (खिलाड़ी जीतेगा YES / हारेगा NO / FAIR)
            "aviatorPlayerWins" to cfg.aviatorPlayerWins,
            "aviatorOutcomeMode" to cfg.aviatorOutcomeMode,
            "isAviatorAutoCrashAboveEnabled" to cfg.isAviatorAutoCrashAboveEnabled,
            "aviatorAutoCrashAboveAmount" to cfg.aviatorAutoCrashAboveAmount,
            "aviatorAutoCrashTargetValue" to cfg.aviatorAutoCrashTargetValue,
            "isThreeCrashOneHighPatternEnabled" to cfg.isThreeCrashOneHighPatternEnabled,
            "aviatorCrashPatternCount" to cfg.aviatorCrashPatternCount.coerceIn(1, 10),
            "autoKillPlayer" to cfg.autoKillPlayer,
            "nonAviatorMasterMode" to cfg.nonAviatorMasterMode,
            "aviatorStealthLossEnabled" to cfg.aviatorStealthLossEnabled,
            "aviatorCrashOnCashoutTap" to cfg.aviatorCrashOnCashoutTap,
            "aviatorStealthMaxMult" to cfg.aviatorStealthMaxMult,
            "aviatorStealthStrategy" to cfg.aviatorStealthStrategy,
            "providerCrashOverrides" to cfg.providerCrashOverrides,

            "bigSmallPlayerWins" to cfg.bigSmallPlayerWins,
            "bigSmallOutcomeMode" to cfg.bigSmallOutcomeMode,
            "bigSmallOverride" to (cfg.bigSmallOverride?.name ?: ""),
            "bigSmallNumberOverride" to (cfg.bigSmallNumberOverride ?: -1),

            "colorParityPlayerWins" to cfg.colorParityPlayerWins,
            "colorParityOutcomeMode" to cfg.colorParityOutcomeMode,
            "colorOverride" to (cfg.colorPredictionOverride?.name ?: ""),
            "numberOverride" to (cfg.colorPredictionNumberOverride ?: -1),

            "spinPlayerWins" to cfg.spinPlayerWins,
            "spinOutcomeMode" to cfg.spinOutcomeMode,

            "teenPattiPlayerWins" to cfg.teenPattiPlayerWins,
            "teenPattiMode" to cfg.teenPattiMode.name,

            "dragonTigerPlayerWins" to cfg.dragonTigerPlayerWins,
            "dragonTigerOutcomeMode" to cfg.dragonTigerOutcomeMode,
            "dragonTigerOverride" to (cfg.dragonTigerOverride?.name ?: ""),

            "carRacingPlayerWins" to cfg.carRacingPlayerWins,
            "carRacingOutcomeMode" to cfg.carRacingOutcomeMode,
            "carRacingOverride" to (cfg.carRacingOverride?.name ?: ""),
            "carRacingForcedCrash" to (cfg.carRacingForcedCrash ?: -1.0),
            "disabledFiftyGameIds" to cfg.disabledFiftyGameIds,
            "fiftyGamesOutcomeMode" to cfg.fiftyGamesOutcomeMode,

            "cricketPlayerWins" to cfg.cricketPlayerWins,
            "cricketOutcomeMode" to cfg.cricketOutcomeMode,
            "cricketBallOverride" to (cfg.cricketBallOverride?.name ?: ""),

            "ludoPlayerWins" to cfg.ludoPlayerWins,
            "ludoRigMode" to cfg.ludoRigMode.name,
            "ludoDiceOverride" to (cfg.ludoDiceOverride ?: 0),

            "fruitsPlayerWins" to cfg.fruitsPlayerWins,
            "fruitsOutcomeMode" to cfg.fruitsOutcomeMode,

            "eaglePlayerWins" to cfg.eaglePlayerWins,
            "eagleCrashTarget" to cfg.eagleCrashTarget,
            "eagleRigMode" to cfg.eagleRigMode,

            "chickenRoadPlayerWins" to cfg.chickenRoadPlayerWins,
            "chickenRoadOutcomeMode" to cfg.chickenRoadOutcomeMode,
            "chickenSafeLanes" to cfg.chickenSafeLanes,

            "minesPlayerWins" to cfg.minesPlayerWins,
            "minesRigMode" to cfg.minesRigMode,

            "balloonPlayerWins" to cfg.balloonPlayerWins,
            "balloonOutcomeMode" to cfg.balloonOutcomeMode,
            "balloonPopTarget" to cfg.balloonPopTarget,

            "fortuneCatchPlayerWins" to cfg.fortuneCatchPlayerWins,
            "fortuneCatchOutcomeMode" to cfg.fortuneCatchOutcomeMode,
            "fortuneCatchMultiplier" to cfg.fortuneCatchMultiplier,

            "rollxSpinPlayerWins" to cfg.rollxSpinPlayerWins,
            "rollxSpinOutcomeMode" to cfg.rollxSpinOutcomeMode,
            "rollxSpinWinningSector" to cfg.rollxSpinWinningSector,

            "multiHot5PlayerWins" to cfg.multiHot5PlayerWins,
            "multiHot5Mode" to cfg.multiHot5Mode,

            "mineIslandPlayerWins" to cfg.mineIslandPlayerWins,
            "mineIslandOutcomeMode" to cfg.mineIslandOutcomeMode,
            "mineIslandSafeIslands" to cfg.mineIslandSafeIslands,
            "liveCasinoPlayerWins" to cfg.liveCasinoPlayerWins,
            "liveCasinoOutcomeMode" to cfg.liveCasinoOutcomeMode,
            "disabledCasinoTables" to cfg.disabledCasinoTables,
            "casinoTableOutcomes" to cfg.casinoTableOutcomes,
            "hotCricketPlayerWins" to cfg.hotCricketPlayerWins,
            "hotCricketOutcomeMode" to cfg.hotCricketOutcomeMode,
            "hotCricketFixedCrash" to cfg.hotCricketFixedCrash,
            "trainXPlayerWins" to cfg.trainXPlayerWins,
            "trainXOutcomeMode" to cfg.trainXOutcomeMode,
            "tornadoRoulettePlayerWins" to cfg.tornadoRoulettePlayerWins,
            "tornadoRouletteOutcomeMode" to cfg.tornadoRouletteOutcomeMode,
            "tornadoRouletteForcedNumber" to cfg.tornadoRouletteForcedNumber,
            "carXPlayerWins" to cfg.carXPlayerWins,
            "carXOutcomeMode" to cfg.carXOutcomeMode,
            "bichoPlayerWins" to cfg.bichoPlayerWins,
            "bichoOutcomeMode" to cfg.bichoOutcomeMode,
            "bichoForcedAnimal" to cfg.bichoForcedAnimal,
            "rollxSmartPlayerWins" to cfg.rollxSmartPlayerWins,
            "rollxSmartOutcomeMode" to cfg.rollxSmartOutcomeMode,
            "tripleChancePlayerWins" to cfg.tripleChancePlayerWins,
            "tripleChanceOutcomeMode" to cfg.tripleChanceOutcomeMode,
            "tripleChanceForcedCode" to cfg.tripleChanceForcedCode,
            "miniRoulettePlayerWins" to cfg.miniRoulettePlayerWins,
            "miniRouletteOutcomeMode" to cfg.miniRouletteOutcomeMode,
            "miniRouletteForcedNumber" to cfg.miniRouletteForcedNumber,
            "fishPrawnCrabPlayerWins" to cfg.fishPrawnCrabPlayerWins,
            "fishPrawnCrabOutcomeMode" to cfg.fishPrawnCrabOutcomeMode,
            "pokerRoulettePlayerWins" to cfg.pokerRoulettePlayerWins,
            "pokerRouletteOutcomeMode" to cfg.pokerRouletteOutcomeMode,
            "blackjackPlayerWins" to cfg.blackjackPlayerWins,
            "blackjackOutcomeMode" to cfg.blackjackOutcomeMode,
            "texasPokerPlayerWins" to cfg.texasPokerPlayerWins,
            "texasPokerOutcomeMode" to cfg.texasPokerOutcomeMode,
            "crashDuelXPlayerWins" to cfg.crashDuelXPlayerWins,
            "crashDuelXOutcomeMode" to cfg.crashDuelXOutcomeMode,
            "royalRummyPlayerWins" to cfg.royalRummyPlayerWins,
            "royalRummyOutcomeMode" to cfg.royalRummyOutcomeMode,
            "poolChampsPlayerWins" to cfg.poolChampsPlayerWins,
            "poolChampsOutcomeMode" to cfg.poolChampsOutcomeMode,
            "snakesNumbersPlayerWins" to cfg.snakesNumbersPlayerWins,
            "snakesNumbersOutcomeMode" to cfg.snakesNumbersOutcomeMode,
            "bingoSkillPlayerWins" to cfg.bingoSkillPlayerWins,
            "bingoSkillOutcomeMode" to cfg.bingoSkillOutcomeMode,
            "carromPlayerWins" to cfg.carromPlayerWins,
            "carromOutcomeMode" to cfg.carromOutcomeMode,
            "fruitDartPlayerWins" to cfg.fruitDartPlayerWins,
            "fruitDartOutcomeMode" to cfg.fruitDartOutcomeMode,
            "speedChessPlayerWins" to cfg.speedChessPlayerWins,
            "speedChessOutcomeMode" to cfg.speedChessOutcomeMode,
            "fruitChopPlayerWins" to cfg.fruitChopPlayerWins,
            "fruitChopOutcomeMode" to cfg.fruitChopOutcomeMode,
            "blockPuzzlePlayerWins" to cfg.blockPuzzlePlayerWins,
            "blockPuzzleOutcomeMode" to cfg.blockPuzzleOutcomeMode,
            "surferSharkPlayerWins" to cfg.surferSharkPlayerWins,
            "surferSharkOutcomeMode" to cfg.surferSharkOutcomeMode,
            "dragonGemsPlayerWins" to cfg.dragonGemsPlayerWins,
            "dragonGemsOutcomeMode" to cfg.dragonGemsOutcomeMode,
            "vortexPlayerWins" to cfg.vortexPlayerWins,
            "vortexOutcomeMode" to cfg.vortexOutcomeMode,
            "k3PlayerWins" to cfg.k3PlayerWins,
            "k3OutcomeMode" to cfg.k3OutcomeMode,
            "fiveDPlayerWins" to cfg.fiveDPlayerWins,
            "fiveDOutcomeMode" to cfg.fiveDOutcomeMode,
            "trxWinPlayerWins" to cfg.trxWinPlayerWins,
            "trxWinOutcomeMode" to cfg.trxWinOutcomeMode,
            "motoRacingPlayerWins" to cfg.motoRacingPlayerWins,
            "motoRacingOutcomeMode" to cfg.motoRacingOutcomeMode,
            "limbo91PlayerWins" to cfg.limbo91PlayerWins,
            "limbo91OutcomeMode" to cfg.limbo91OutcomeMode,
            "plinko91PlayerWins" to cfg.plinko91PlayerWins,
            "plinko91OutcomeMode" to cfg.plinko91OutcomeMode,
            "dice91PlayerWins" to cfg.dice91PlayerWins,
            "dice91OutcomeMode" to cfg.dice91OutcomeMode,
            "damanHiLoPlayerWins" to cfg.damanHiLoPlayerWins,
            "damanHiLoOutcomeMode" to cfg.damanHiLoOutcomeMode,
            "damanGoalPlayerWins" to cfg.damanGoalPlayerWins,
            "damanGoalOutcomeMode" to cfg.damanGoalOutcomeMode,
            "damanTowerPlayerWins" to cfg.damanTowerPlayerWins,
            "damanTowerOutcomeMode" to cfg.damanTowerOutcomeMode,
            "damanFishingPlayerWins" to cfg.damanFishingPlayerWins,
            "damanFishingOutcomeMode" to cfg.damanFishingOutcomeMode,
            "damanKenoPlayerWins" to cfg.damanKenoPlayerWins,
            "damanKenoOutcomeMode" to cfg.damanKenoOutcomeMode,
            "daman7UpDownPlayerWins" to cfg.daman7UpDownPlayerWins,
            "daman7UpDownOutcomeMode" to cfg.daman7UpDownOutcomeMode,
            "damanJhandiMundaPlayerWins" to cfg.damanJhandiMundaPlayerWins,
            "damanJhandiMundaOutcomeMode" to cfg.damanJhandiMundaOutcomeMode,
            "damanCoinFlipPlayerWins" to cfg.damanCoinFlipPlayerWins,
            "damanCoinFlipOutcomeMode" to cfg.damanCoinFlipOutcomeMode,
            "winfixExchangePlayerWins" to cfg.winfixExchangePlayerWins,
            "winfixExchangeOutcomeMode" to cfg.winfixExchangeOutcomeMode,
            "winfixAaaPlayerWins" to cfg.winfixAaaPlayerWins,
            "winfixAaaOutcomeMode" to cfg.winfixAaaOutcomeMode,
            "winfix32CardsPlayerWins" to cfg.winfix32CardsPlayerWins,
            "winfix32CardsOutcomeMode" to cfg.winfix32CardsOutcomeMode,
            "winfixTp2020PlayerWins" to cfg.winfixTp2020PlayerWins,
            "winfixTp2020OutcomeMode" to cfg.winfixTp2020OutcomeMode,
            "winfixAndarBaharPlayerWins" to cfg.winfixAndarBaharPlayerWins,
            "winfixAndarBaharOutcomeMode" to cfg.winfixAndarBaharOutcomeMode,
            "winfixLucky7PlayerWins" to cfg.winfixLucky7PlayerWins,
            "winfixLucky7OutcomeMode" to cfg.winfixLucky7OutcomeMode,
            "winfixWorliMatkaPlayerWins" to cfg.winfixWorliMatkaPlayerWins,
            "winfixWorliMatkaOutcomeMode" to cfg.winfixWorliMatkaOutcomeMode,
            "winfixBaccaratPlayerWins" to cfg.winfixBaccaratPlayerWins,
            "winfixBaccaratOutcomeMode" to cfg.winfixBaccaratOutcomeMode,
            "isCryptoMiningEnabled" to cfg.isCryptoMiningEnabled,
            "cryptoMonthlyReturnPct" to cfg.cryptoMonthlyReturnPct,
            "withdrawalGstPercent" to cfg.withdrawalGstPercent,
            "enabledCryptoCoins" to cfg.enabledCryptoCoins,
            "isLiveMiningVideoEnabled" to cfg.isLiveMiningVideoEnabled,
            "btcLiveStreamUrl" to cfg.btcLiveStreamUrl,
            "btcMiningApyPct" to cfg.btcMiningApyPct,
            "btcHashrateMultiplier" to cfg.btcHashrateMultiplier,
            "btcPoolDifficultyLabel" to cfg.btcPoolDifficultyLabel,
            "customMiningPlansJson" to if (cfg.customMiningPlans.isEmpty()) "" else DashboardPlanCatalog.serializePlans(cfg.customMiningPlans),
            "isENachMandateEnabled" to cfg.isENachMandateEnabled,
            "requireManualENachApproval" to cfg.requireManualENachApproval,
            "cricketMatchesJson" to AdminCricketMatchCodec.serialize(cfg.cricketMatches),
            "otpBackendProxyUrl" to cfg.otpBackendProxyUrl,
            "isGmailAlertEnabled" to cfg.isGmailAlertEnabled,
            "isGmailOtpEnabled" to cfg.isGmailOtpEnabled,
            "requireGmailOtpOnLogin" to cfg.requireGmailOtpOnLogin,
            "adminAlertGmail" to cfg.adminAlertGmail,
            "sendGmailToPlayer" to cfg.sendGmailToPlayer,
            "sendGmailToAdmin" to cfg.sendGmailToAdmin,
            "gmailWebhookUrl" to cfg.gmailWebhookUrl,
            "gmailOtpProvider" to cfg.gmailOtpProvider,
            "gmailOtpLength" to cfg.gmailOtpLength,
            "gmailOtpExpiryMinutes" to cfg.gmailOtpExpiryMinutes,
            "gmailSmtpHost" to cfg.gmailSmtpHost,
            "gmailSmtpPort" to cfg.gmailSmtpPort,
            "gmailSmtpEmail" to cfg.gmailSmtpEmail,
            "emailApiService" to cfg.emailApiService,
            "emailApiSenderEmail" to cfg.emailApiSenderEmail,
            "emailApiDomain" to cfg.emailApiDomain,
            "isWhatsAppOtpEnabled" to cfg.isWhatsAppOtpEnabled,
            "requireWhatsAppOtpOnLogin" to cfg.requireWhatsAppOtpOnLogin,
            "requireWhatsAppOtpOnSignup" to cfg.requireWhatsAppOtpOnSignup,
            "adminWhatsAppNumber" to cfg.adminWhatsAppNumber
        )
        writeAdminConfigFields(map)
    }

    fun setCrashMode(mode: CrashControlMode, nextFixedVal: Double = 2.10) {
        val cleanFixed = round2(nextFixedVal.coerceIn(1.01, 1000.0))
        val isPromo = mode == CrashControlMode.BONUS_BOOST
        _adminConfig.value = _adminConfig.value.copy(
            crashMode = mode,
            fixedNextCrashValue = cleanFixed,
            aviatorOutcomeMode = if (isPromo) "PLAYER_WIN" else "AUTO",
            aviatorPlayerWins = isPromo,
            autoKillPlayer = false,
            aviatorStealthLossEnabled = false,
            isThreeCrashOneHighPatternEnabled = (mode == CrashControlMode.THREE_CRASH_ONE_HIGH)
        )
        val actProv = _adminConfig.value.selectedAviatorProvider
        val actRt = runtimeFor(actProv)
        val resolvedTarget = when (mode) {
            CrashControlMode.RIGGED_FIXED -> cleanFixed
            CrashControlMode.BONUS_BOOST -> round2(Random.nextDouble(10.0, 50.0))
            CrashControlMode.STANDARD_FAIR -> {
                if (actRt.roundServerSeed.isNotBlank()) {
                    ProvablyFairEngine.computeAviatorCrashMultiplier(
                        serverSeed = actRt.roundServerSeed,
                        clientSeed = actRt.roundClientSeed.ifBlank { _pfClientSeed.value },
                        nonce = actRt.roundNonce.coerceAtLeast(1L),
                        providerId = actProv.id
                    )
                } else {
                    cleanFixed
                }
            }
            CrashControlMode.HOUSE_PROFIT -> 1.15
            CrashControlMode.THREE_CRASH_ONE_HIGH -> 1.10
        }
        if (actRt.state == AviatorState.WAITING_BETS) {
            actRt.targetCrash = resolvedTarget
            currentTargetCrashMultiplier = resolvedTarget
            _aviatorTargetCrashDisplay.value = resolvedTarget
            publishProviderPublicState(actProv)
        } else {
            currentTargetCrashMultiplier = resolvedTarget
            _aviatorTargetCrashDisplay.value = resolvedTarget
        }
        syncAdminConfigToCloud()
        logAudit("SET_CRASH_MODE", "Aviator", "Mode: ${mode.name}, Fixed: ${cleanFixed}x, Target: ${resolvedTarget}x")
    }

    // Multi-Company Aviator Suite Control (Spribe, Turbo JetX, Pragmatic Spaceman, SmartSoft Balloon, 1xBet Crash)
    fun setAviatorProvider(provider: AviatorProvider) {
        if (!isAdminMonitorOnly) {
            hasLocalPlayerProviderSelection = true
        }
        _adminConfig.value = _adminConfig.value.copy(selectedAviatorProvider = provider)
        syncActiveProviderToPublicFlows(provider)
        if (isAdminMonitorOnly) {
            writeAdminConfigFields(hashMapOf("selectedAviatorProvider" to provider.id))
        }
        logAudit("AVIATOR_PROVIDER", "Aviator", "Active provider set to ${provider.brandName} (${provider.company})")
    }

    fun setProviderCrashOverride(providerId: String, multiplier: Double?) {
        val current = _adminConfig.value.providerCrashOverrides.toMutableMap()
        if (multiplier != null && multiplier >= 1.01) {
            current[providerId] = multiplier
        } else {
            current.remove(providerId)
        }
        _adminConfig.value = _adminConfig.value.copy(
            providerCrashOverrides = current,
            aviatorOutcomeMode = if (multiplier != null) "AUTO" else _adminConfig.value.aviatorOutcomeMode,
            autoKillPlayer = if (multiplier != null) false else _adminConfig.value.autoKillPlayer
        )
        syncAdminConfigToCloud()
        logAudit("PROVIDER_RIG", providerId, "Crash override: ${multiplier ?: "Auto Fair"}")
    }

    // Bonus Management System (एडमिन बोनस कंट्रोल)
    fun distributeMassBonus(amount: Double, reason: String = "Special Festival Bonus"): Int {
        if (amount <= 0.0) return 0
        val currentUsers = _allUsers.value
        if (currentUsers.isEmpty()) return 0

        var count = 0
        val updatedList = currentUsers.map { user ->
            count++
            val updated = user.copy(
                wallet = user.wallet.copy(bonusBalance = user.wallet.bonusBalance + amount)
            )
            saveUserLocal(updated)
            syncUserToCloud(updated, isAdminAction = true)
            addTransaction(
                TransactionRecord(
                    id = "BNS-${System.currentTimeMillis() % 100000}-${user.id.takeLast(4)}",
                    userName = user.name,
                    userMobile = user.mobileNumber,
                    type = TransactionType.GAME_WIN,
                    amount = amount,
                    status = TransactionStatus.APPROVED,
                    paymentMethod = "Mass Bonus Drop 🎁",
                    remarks = reason
                )
            )
            updated
        }
        _allUsers.value = updatedList
        val cur = _currentUser.value
        if (cur != null) {
            val updatedCur = updatedList.find { it.mobileNumber == cur.mobileNumber }
            if (updatedCur != null) {
                _currentUser.value = updatedCur
            }
        }
        logAudit("MASS_BONUS", "ALL_USERS", "Credited ₹$amount bonus to $count players. Reason: $reason")
        return count
    }

    fun creditUserBonus(mobileOrId: String, amount: Double, reason: String = "Loyalty Bonus"): Result<User> {
        val user = _allUsers.value.find { it.mobileNumber == mobileOrId || it.id == mobileOrId }
            ?: return Result.failure(Exception("Player not found with ID/Mobile: $mobileOrId"))
        if (amount <= 0.0) return Result.failure(Exception("Bonus amount must be greater than 0"))

        val updated = user.copy(
            wallet = user.wallet.copy(bonusBalance = user.wallet.bonusBalance + amount)
        )
        updateUserInList(updated)
        syncUserToCloud(updated, isAdminAction = true)
        if (_currentUser.value?.mobileNumber == updated.mobileNumber) {
            _currentUser.value = updated
        }
        addTransaction(
            TransactionRecord(
                id = "BNS-${System.currentTimeMillis() % 100000}",
                userName = user.name,
                userMobile = user.mobileNumber,
                type = TransactionType.GAME_WIN,
                amount = amount,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Admin Bonus 🎁",
                remarks = reason
            )
        )
        logAudit("USER_BONUS", user.mobileNumber, "Credited ₹$amount to bonus wallet. Reason: $reason")
        return Result.success(updated)
    }

    fun updateBonusSettings(referralBonus: Double, welcomeBonus: Double, dailyBonus: Double, isDailyEnabled: Boolean) {
        _adminConfig.value = _adminConfig.value.copy(
            defaultReferralBonus = referralBonus,
            welcomeBonusAmount = welcomeBonus,
            dailyLoginBonus = dailyBonus,
            dailyCheckInAmount = dailyBonus,
            isDailyBonusEnabled = isDailyEnabled
        )
        syncAdminConfigToCloud()
        logAudit("BONUS_CONFIG", "System", "Referral: ₹$referralBonus, Welcome: ₹$welcomeBonus, Daily: ₹$dailyBonus")
    }

    fun setColorPredictionOverride(color: ParityColor?, number: Int?) {
        _adminConfig.value = _adminConfig.value.copy(
            colorPredictionOverride = color,
            colorPredictionNumberOverride = number
        )
        writeAdminConfigFields(
            hashMapOf(
                "colorOverride" to (color?.name ?: ""),
                "numberOverride" to (number ?: -1)
            )
        )
        logAudit("COLOR_OVERRIDE", "Parity", "Color: $color, Number: $number")
    }

    fun setMaintenanceMode(enabled: Boolean, message: String) {
        _adminConfig.value = _adminConfig.value.copy(
            maintenanceMode = enabled,
            maintenanceMessage = message
        )
        writeAdminConfigFields(
            hashMapOf(
                "maintenanceMode" to enabled,
                "maintenanceMessage" to message
            )
        )
        logAudit("MAINTENANCE_TOGGLE", "System", "Enabled: $enabled")
    }

    fun toggleGame(category: GameCategory, enabled: Boolean) {
        val cfg = _adminConfig.value
        val updated = when (category) {
            GameCategory.AVIATOR -> cfg.copy(isAviatorEnabled = enabled)
            GameCategory.COLOR_PARITY -> cfg.copy(isColorParityEnabled = enabled)
            GameCategory.GANESH_SPIN -> cfg.copy(isSpinEnabled = enabled)
            GameCategory.FANTASY_CRICKET -> cfg.copy(isFantasyEnabled = enabled)
        }
        _adminConfig.value = updated

        val field = when (category) {
            GameCategory.AVIATOR -> "isAviatorEnabled"
            GameCategory.COLOR_PARITY -> "isColorParityEnabled"
            GameCategory.GANESH_SPIN -> "isSpinEnabled"
            GameCategory.FANTASY_CRICKET -> "isFantasyEnabled"
        }
        writeAdminConfigFields(hashMapOf(field to enabled))
        logAudit("GAME_TOGGLE", category.name, "Active: $enabled")
    }

    fun toggleNewGame(gameKey: String, enabled: Boolean) {
        val cfg = _adminConfig.value
        val updated = when (gameKey) {
            "teenPatti" -> cfg.copy(isTeenPattiEnabled = enabled)
            "dragonTiger" -> cfg.copy(isDragonTigerEnabled = enabled)
            "carRacing" -> cfg.copy(isCarRacingEnabled = enabled)
            "cricket", "cricketBetting" -> cfg.copy(isCricketBettingEnabled = enabled)
            "bigSmall" -> cfg.copy(isBigSmallEnabled = enabled)
            "aviator" -> cfg.copy(isAviatorEnabled = enabled)
            "colorParity" -> cfg.copy(isColorParityEnabled = enabled)
            "spin" -> cfg.copy(isSpinEnabled = enabled)
            "fantasy" -> cfg.copy(isFantasyEnabled = enabled)
            "ludo" -> cfg.copy(isLudoEnabled = enabled)
            "fruits" -> cfg.copy(isFruitsEnabled = enabled)
            "eagle" -> cfg.copy(isEagleEnabled = enabled)
            "chickenRoad" -> cfg.copy(isChickenRoadEnabled = enabled)
            "mines" -> cfg.copy(isMinesEnabled = enabled)
            "balloon" -> cfg.copy(isBalloonEnabled = enabled)
            "fortuneCatch" -> cfg.copy(isFortuneCatchEnabled = enabled)
            "rollxSpin" -> cfg.copy(isRollxSpinEnabled = enabled)
            "multiHot5" -> cfg.copy(isMultiHot5Enabled = enabled)
            "mineIsland" -> cfg.copy(isMineIslandEnabled = enabled)
            "liveCasino" -> cfg.copy(isLiveCasinoEnabled = enabled)
            "hotCricket" -> cfg.copy(isHotCricketEnabled = enabled)
            "trainX" -> cfg.copy(isTrainXEnabled = enabled)
            "tornadoRoulette" -> cfg.copy(isTornadoRouletteEnabled = enabled)
            "carX" -> cfg.copy(isCarXEnabled = enabled)
            "bicho" -> cfg.copy(isBichoEnabled = enabled)
            "rollxSmart" -> cfg.copy(isRollxSmartEnabled = enabled)
            "tripleChance" -> cfg.copy(isTripleChanceEnabled = enabled)
            "miniRoulette" -> cfg.copy(isMiniRouletteEnabled = enabled)
            "fishPrawnCrab" -> cfg.copy(isFishPrawnCrabEnabled = enabled)
            "pokerRoulette" -> cfg.copy(isPokerRouletteEnabled = enabled)
            "blackjack" -> cfg.copy(isBlackjackEnabled = enabled)
            "texasPoker" -> cfg.copy(isTexasPokerEnabled = enabled)
            "crashDuelX" -> cfg.copy(isCrashDuelXEnabled = enabled)
            "royalRummy" -> cfg.copy(isRoyalRummyEnabled = enabled)
            "poolChamps" -> cfg.copy(isPoolChampsEnabled = enabled)
            "snakesNumbers" -> cfg.copy(isSnakesNumbersEnabled = enabled)
            "bingoSkill" -> cfg.copy(isBingoSkillEnabled = enabled)
            "carrom" -> cfg.copy(isCarromEnabled = enabled)
            "fruitDart" -> cfg.copy(isFruitDartEnabled = enabled)
            "speedChess" -> cfg.copy(isSpeedChessEnabled = enabled)
            "fruitChop" -> cfg.copy(isFruitChopEnabled = enabled)
            "blockPuzzle" -> cfg.copy(isBlockPuzzleEnabled = enabled)
            "surferShark" -> cfg.copy(isSurferSharkEnabled = enabled)
            "dragonGems" -> cfg.copy(lotteryClub91Suite = cfg.lotteryClub91Suite.copy(isDragonGemsEnabled = enabled))
            "vortex" -> cfg.copy(lotteryClub91Suite = cfg.lotteryClub91Suite.copy(isVortexEnabled = enabled))
            "k3" -> cfg.copy(lotteryClub91Suite = cfg.lotteryClub91Suite.copy(isK3Enabled = enabled))
            "fiveD", "5d" -> cfg.copy(lotteryClub91Suite = cfg.lotteryClub91Suite.copy(is5DEnabled = enabled))
            "trxWin", "trx" -> cfg.copy(lotteryClub91Suite = cfg.lotteryClub91Suite.copy(isTrxWinEnabled = enabled))
            "motoRacing" -> cfg.copy(lotteryClub91Suite = cfg.lotteryClub91Suite.copy(isMotoRacingEnabled = enabled))
            "limbo91" -> cfg.copy(lotteryClub91Suite = cfg.lotteryClub91Suite.copy(isLimbo91Enabled = enabled))
            "plinko91" -> cfg.copy(lotteryClub91Suite = cfg.lotteryClub91Suite.copy(isPlinko91Enabled = enabled))
            "dice91" -> cfg.copy(lotteryClub91Suite = cfg.lotteryClub91Suite.copy(isDice91Enabled = enabled))
            "damanHiLo" -> cfg.copy(damanSuite = cfg.damanSuite.copy(isDamanHiLoEnabled = enabled))
            "damanGoal" -> cfg.copy(damanSuite = cfg.damanSuite.copy(isDamanGoalEnabled = enabled))
            "damanTower" -> cfg.copy(damanSuite = cfg.damanSuite.copy(isDamanTowerEnabled = enabled))
            "damanFishing" -> cfg.copy(damanSuite = cfg.damanSuite.copy(isDamanFishingEnabled = enabled))
            "damanKeno" -> cfg.copy(damanSuite = cfg.damanSuite.copy(isDamanKenoEnabled = enabled))
            "daman7UpDown" -> cfg.copy(damanSuite = cfg.damanSuite.copy(isDaman7UpDownEnabled = enabled))
            "damanJhandiMunda" -> cfg.copy(damanSuite = cfg.damanSuite.copy(isDamanJhandiMundaEnabled = enabled))
            "damanCoinFlip" -> cfg.copy(damanSuite = cfg.damanSuite.copy(isDamanCoinFlipEnabled = enabled))
            "winfixExchange" -> cfg.copy(winfixSuite = cfg.winfixSuite.copy(isWinfixExchangeEnabled = enabled))
            "winfixAaa" -> cfg.copy(winfixSuite = cfg.winfixSuite.copy(isWinfixAaaEnabled = enabled))
            "winfix32Cards" -> cfg.copy(winfixSuite = cfg.winfixSuite.copy(isWinfix32CardsEnabled = enabled))
            "winfixTp2020" -> cfg.copy(winfixSuite = cfg.winfixSuite.copy(isWinfixTp2020Enabled = enabled))
            "winfixAndarBahar" -> cfg.copy(winfixSuite = cfg.winfixSuite.copy(isWinfixAndarBaharEnabled = enabled))
            "winfixLucky7" -> cfg.copy(winfixSuite = cfg.winfixSuite.copy(isWinfixLucky7Enabled = enabled))
            "winfixWorliMatka" -> cfg.copy(winfixSuite = cfg.winfixSuite.copy(isWinfixWorliMatkaEnabled = enabled))
            "winfixBaccarat" -> cfg.copy(winfixSuite = cfg.winfixSuite.copy(isWinfixBaccaratEnabled = enabled))
            else -> cfg
        }
        _adminConfig.value = updated
        val field = when (gameKey) {
            "teenPatti" -> "isTeenPattiEnabled"
            "dragonTiger" -> "isDragonTigerEnabled"
            "carRacing" -> "isCarRacingEnabled"
            "cricket", "cricketBetting" -> "isCricketBettingEnabled"
            "bigSmall" -> "isBigSmallEnabled"
            "aviator" -> "isAviatorEnabled"
            "colorParity" -> "isColorParityEnabled"
            "spin" -> "isSpinEnabled"
            "fantasy" -> "isFantasyEnabled"
            "ludo" -> "isLudoEnabled"
            "fruits" -> "isFruitsEnabled"
            "eagle" -> "isEagleEnabled"
            "chickenRoad" -> "isChickenRoadEnabled"
            "mines" -> "isMinesEnabled"
            "balloon" -> "isBalloonEnabled"
            "fortuneCatch" -> "isFortuneCatchEnabled"
            "rollxSpin" -> "isRollxSpinEnabled"
            "multiHot5" -> "isMultiHot5Enabled"
            "mineIsland" -> "isMineIslandEnabled"
            "liveCasino" -> "isLiveCasinoEnabled"
            "hotCricket" -> "isHotCricketEnabled"
            "trainX" -> "isTrainXEnabled"
            "tornadoRoulette" -> "isTornadoRouletteEnabled"
            "carX" -> "isCarXEnabled"
            "bicho" -> "isBichoEnabled"
            "rollxSmart" -> "isRollxSmartEnabled"
            "tripleChance" -> "isTripleChanceEnabled"
            "miniRoulette" -> "isMiniRouletteEnabled"
            "fishPrawnCrab" -> "isFishPrawnCrabEnabled"
            "pokerRoulette" -> "isPokerRouletteEnabled"
            "blackjack" -> "isBlackjackEnabled"
            "texasPoker" -> "isTexasPokerEnabled"
            "crashDuelX" -> "isCrashDuelXEnabled"
            "royalRummy" -> "isRoyalRummyEnabled"
            "poolChamps" -> "isPoolChampsEnabled"
            "snakesNumbers" -> "isSnakesNumbersEnabled"
            "bingoSkill" -> "isBingoSkillEnabled"
            "carrom" -> "isCarromEnabled"
            "fruitDart" -> "isFruitDartEnabled"
            "speedChess" -> "isSpeedChessEnabled"
            "fruitChop" -> "isFruitChopEnabled"
            "blockPuzzle" -> "isBlockPuzzleEnabled"
            "surferShark" -> "isSurferSharkEnabled"
            "dragonGems" -> "isDragonGemsEnabled"
            "vortex" -> "isVortexEnabled"
            "k3" -> "isK3Enabled"
            "fiveD", "5d" -> "is5DEnabled"
            "trxWin", "trx" -> "isTrxWinEnabled"
            "motoRacing" -> "isMotoRacingEnabled"
            "limbo91" -> "isLimbo91Enabled"
            "plinko91" -> "isPlinko91Enabled"
            "dice91" -> "isDice91Enabled"
            "damanHiLo" -> "isDamanHiLoEnabled"
            "damanGoal" -> "isDamanGoalEnabled"
            "damanTower" -> "isDamanTowerEnabled"
            "damanFishing" -> "isDamanFishingEnabled"
            "damanKeno" -> "isDamanKenoEnabled"
            "daman7UpDown" -> "isDaman7UpDownEnabled"
            "damanJhandiMunda" -> "isDamanJhandiMundaEnabled"
            "damanCoinFlip" -> "isDamanCoinFlipEnabled"
            "winfixExchange" -> "isWinfixExchangeEnabled"
            "winfixAaa" -> "isWinfixAaaEnabled"
            "winfix32Cards" -> "isWinfix32CardsEnabled"
            "winfixTp2020" -> "isWinfixTp2020Enabled"
            "winfixAndarBahar" -> "isWinfixAndarBaharEnabled"
            "winfixLucky7" -> "isWinfixLucky7Enabled"
            "winfixWorliMatka" -> "isWinfixWorliMatkaEnabled"
            "winfixBaccarat" -> "isWinfixBaccaratEnabled"
            else -> gameKey
        }
        writeAdminConfigFields(hashMapOf(field to enabled))
        logAudit("GAME_SWITCH", gameKey, "Active: $enabled")
    }

    fun setLiveCasinoPlayerWins(playerWins: Boolean) {
        val mode = if (playerWins) "PLAYER_WIN" else "HOUSE_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            liveCasinoPlayerWins = playerWins,
            liveCasinoOutcomeMode = mode
        )
        writeAdminConfigFields(
            hashMapOf(
                "liveCasinoPlayerWins" to playerWins,
                "liveCasinoOutcomeMode" to mode
            )
        )
        logAudit("LIVE_CASINO_YES_NO", "Admin", if (playerWins) "खिलाड़ी जीतेगा: YES" else "खिलाड़ी हारेगा: NO")
    }

    fun setLiveCasinoOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            liveCasinoPlayerWins = wins,
            liveCasinoOutcomeMode = mode
        )
        writeAdminConfigFields(
            hashMapOf(
                "liveCasinoPlayerWins" to wins,
                "liveCasinoOutcomeMode" to mode
            )
        )
        logAudit("LIVE_CASINO_MODE", "Admin", "Live Casino Mode: $mode")
    }

    fun toggleCasinoTableEnabled(tableId: String, enabled: Boolean) {
        val current = _adminConfig.value.disabledCasinoTables.toMutableSet()
        if (enabled) current.remove(tableId) else current.add(tableId)
        val updatedList = current.toList()
        _adminConfig.value = _adminConfig.value.copy(disabledCasinoTables = updatedList)
        writeAdminConfigFields(hashMapOf("disabledCasinoTables" to updatedList))
        logAudit("CASINO_TABLE_TOGGLE", tableId, "Enabled: $enabled")
    }

    fun setAllCasinoTablesEnabled(enabled: Boolean) {
        val allIds = listOf(
            "tbl_roulette_1", "tbl_baccarat_1", "tbl_andar_bahar_1",
            "tbl_blackjack_1", "tbl_sicbo_1", "tbl_roulette_hindi"
        )
        val updatedList = if (enabled) emptyList() else allIds
        _adminConfig.value = _adminConfig.value.copy(
            isLiveCasinoEnabled = enabled,
            disabledCasinoTables = updatedList
        )
        writeAdminConfigFields(
            hashMapOf(
                "isLiveCasinoEnabled" to enabled,
                "disabledCasinoTables" to updatedList
            )
        )
        logAudit("CASINO_ALL_TABLES", "Admin", if (enabled) "ALL CASINO TABLES ON" else "ALL CASINO TABLES OFF")
    }

    fun setCasinoTableOutcome(tableId: String, mode: String) {
        val updatedMap = _adminConfig.value.casinoTableOutcomes.toMutableMap()
        if (mode == "FOLLOW_MASTER") {
            updatedMap.remove(tableId)
        } else {
            updatedMap[tableId] = mode
        }
        _adminConfig.value = _adminConfig.value.copy(casinoTableOutcomes = updatedMap)
        writeAdminConfigFields(hashMapOf("casinoTableOutcomes" to updatedMap))
        logAudit("CASINO_TABLE_OUTCOME", tableId, "Outcome mode: $mode")
    }

    fun setAllGamesMaintenance(turnAllOff: Boolean, message: String = _adminConfig.value.maintenanceMessage) {
        val enabled = !turnAllOff
        _adminConfig.value = _adminConfig.value.copy(
            maintenanceMode = turnAllOff,
            maintenanceMessage = message,
            isAviatorEnabled = enabled,
            isColorParityEnabled = enabled,
            isSpinEnabled = enabled,
            isTeenPattiEnabled = enabled,
            isDragonTigerEnabled = enabled,
            isCarRacingEnabled = enabled,
            isCricketBettingEnabled = enabled,
            isBigSmallEnabled = enabled,
            isFantasyEnabled = enabled,
            isLudoEnabled = enabled,
            isFruitsEnabled = enabled,
            isEagleEnabled = enabled,
            isChickenRoadEnabled = enabled,
            isMinesEnabled = enabled,
            isBalloonEnabled = enabled,
            isFortuneCatchEnabled = enabled,
            isRollxSpinEnabled = enabled,
            isMultiHot5Enabled = enabled,
            isMineIslandEnabled = enabled,
            isLiveCasinoEnabled = enabled,
            isHotCricketEnabled = enabled,
            isTrainXEnabled = enabled,
            isTornadoRouletteEnabled = enabled,
            isCarXEnabled = enabled,
            isBichoEnabled = enabled,
            isRollxSmartEnabled = enabled,
            isTripleChanceEnabled = enabled,
            isMiniRouletteEnabled = enabled,
            isFishPrawnCrabEnabled = enabled,
            isPokerRouletteEnabled = enabled,
            isRoyalRummyEnabled = enabled,
            isPoolChampsEnabled = enabled,
            isSnakesNumbersEnabled = enabled,
            isBingoSkillEnabled = enabled,
            isCarromEnabled = enabled,
            isFruitDartEnabled = enabled,
            isSpeedChessEnabled = enabled,
            isFruitChopEnabled = enabled,
            isBlockPuzzleEnabled = enabled,
            isSurferSharkEnabled = enabled,
            lotteryClub91Suite = _adminConfig.value.lotteryClub91Suite.copy(
                isDragonGemsEnabled = enabled,
                isVortexEnabled = enabled,
                isK3Enabled = enabled,
                is5DEnabled = enabled,
                isTrxWinEnabled = enabled,
                isMotoRacingEnabled = enabled,
                isLimbo91Enabled = enabled,
                isPlinko91Enabled = enabled,
                isDice91Enabled = enabled
            ),
            damanSuite = _adminConfig.value.damanSuite.copy(
                isDamanHiLoEnabled = enabled,
                isDamanGoalEnabled = enabled,
                isDamanTowerEnabled = enabled,
                isDamanFishingEnabled = enabled,
                isDamanKenoEnabled = enabled,
                isDaman7UpDownEnabled = enabled,
                isDamanJhandiMundaEnabled = enabled,
                isDamanCoinFlipEnabled = enabled
            ),
            winfixSuite = _adminConfig.value.winfixSuite.copy(
                isWinfixExchangeEnabled = enabled,
                isWinfixAaaEnabled = enabled,
                isWinfix32CardsEnabled = enabled,
                isWinfixTp2020Enabled = enabled,
                isWinfixAndarBaharEnabled = enabled,
                isWinfixLucky7Enabled = enabled,
                isWinfixWorliMatkaEnabled = enabled,
                isWinfixBaccaratEnabled = enabled
            )
        )
        syncAdminConfigToCloud()
        logAudit("ALL_GAMES_MAINTENANCE", "Admin", if (turnAllOff) "ALL GAMES OFF / MAINTENANCE ON" else "ALL GAMES LIVE ON")
    }

    fun setLudoRigMode(mode: LudoRigMode) {
        _adminConfig.value = _adminConfig.value.copy(
            ludoRigMode = mode,
            ludoPlayerWins = (mode == LudoRigMode.PLAYER_WIN)
        )
        writeAdminConfigFields(
            hashMapOf(
                "ludoRigMode" to mode.name,
                "ludoPlayerWins" to (mode == LudoRigMode.PLAYER_WIN)
            )
        )
        logAudit("LUDO_RIG", "Admin", "Ludo Winner Mode: ${mode.title}")
    }

    fun setLudoPlayerWins(playerWins: Boolean) {
        val targetMode = if (playerWins) LudoRigMode.PLAYER_WIN else LudoRigMode.BOT_WIN
        _adminConfig.value = _adminConfig.value.copy(
            ludoPlayerWins = playerWins,
            ludoRigMode = targetMode
        )
        writeAdminConfigFields(
            hashMapOf(
                "ludoPlayerWins" to playerWins,
                "ludoRigMode" to targetMode.name
            )
        )
        logAudit("LUDO_YES_NO", "Admin", if (playerWins) "Player Wins: YES (खिलाड़ी जीतेगा)" else "Player Wins: NO (खिलाड़ी हारेगा - Bot Wins)")
    }

    fun setAviatorAutoKill(enabled: Boolean) {
        val now = System.currentTimeMillis()
        _adminConfig.value = _adminConfig.value.copy(
            autoKillPlayer = enabled,
            aviatorStealthLossEnabled = if (enabled) false else _adminConfig.value.aviatorStealthLossEnabled,
            aviatorOutcomeMode = if (enabled) "AUTO" else _adminConfig.value.aviatorOutcomeMode,
            aviatorPlayerWins = if (enabled) false else _adminConfig.value.aviatorPlayerWins
        )
        if (enabled) {
            val actProv = _adminConfig.value.selectedAviatorProvider
            synchronized(aviatorLock) {
                val actRt = runtimeFor(actProv)
                actRt.forceCrashTriggered = true
                actRt.targetCrash = 1.01
                forceCrashTriggered = true
                currentTargetCrashMultiplier = 1.01
                val hasActive = actRt.activeBet1 != null || actRt.activeBet2 != null ||
                    _liveAviatorBets.value.any { it.status == "ACTIVE" }
                if (actRt.state == AviatorState.FLYING && (hasActive || isAdminMonitorOnly)) {
                    finalizeAviatorCrash(
                        provider = actProv,
                        rt = actRt,
                        crashedAtRaw = actRt.multiplier.coerceAtLeast(1.01),
                        isSelectedProvider = true,
                        canLeadCloud = !isAdminMonitorOnly
                    )
                    publishProviderPublicState(actProv)
                }
            }
        }
        val updateMap = hashMapOf<String, Any>(
            "autoKillPlayer" to enabled,
            "aviatorStealthLossEnabled" to _adminConfig.value.aviatorStealthLossEnabled,
            "aviatorOutcomeMode" to _adminConfig.value.aviatorOutcomeMode,
            "aviatorPlayerWins" to _adminConfig.value.aviatorPlayerWins
        )
        if (enabled) updateMap["forceCrashTimestamp"] = now
        writeAdminConfigFields(updateMap)
        logAudit("AVIATOR_HARANA_MODE", "Admin", if (enabled) "🎯 Player Harana Mode ON (खिलाड़ी 100% हारेगा)" else "Player Harana Mode OFF")
    }

    fun setAviatorStealthLoss(
        enabled: Boolean,
        crashOnCashoutTap: Boolean = _adminConfig.value.aviatorCrashOnCashoutTap,
        strategy: String = _adminConfig.value.aviatorStealthStrategy,
        maxMult: Double = _adminConfig.value.aviatorStealthMaxMult
    ) {
        val cleanStrategy = strategy.takeIf { it in listOf("RANDOM_STEALTH", "SMART_BAIT", "CASHOUT_TRAP", "SILENT_MICRO", "TEASER_TRAP") } ?: "RANDOM_STEALTH"
        val cleanMax = maxMult.coerceIn(1.15, 2.50)
        _adminConfig.value = _adminConfig.value.copy(
            aviatorStealthLossEnabled = enabled,
            aviatorCrashOnCashoutTap = crashOnCashoutTap,
            aviatorStealthStrategy = cleanStrategy,
            aviatorStealthMaxMult = cleanMax,
            autoKillPlayer = if (enabled) false else _adminConfig.value.autoKillPlayer,
            aviatorOutcomeMode = if (enabled) "AUTO" else _adminConfig.value.aviatorOutcomeMode,
            aviatorPlayerWins = if (enabled) false else _adminConfig.value.aviatorPlayerWins,
            crashMode = if (enabled) CrashControlMode.STANDARD_FAIR else _adminConfig.value.crashMode
        )
        syncAdminConfigToCloud()
        logAudit(
            "AVIATOR_STEALTH_LOSS",
            "Admin",
            "Stealth=$enabled, CashoutTapCrash=$crashOnCashoutTap, Strategy=$cleanStrategy, Max=${round2(cleanMax)}x"
        )
    }

    fun setAviatorOutcomeMode(mode: String) {
        val now = System.currentTimeMillis()
        val playerWins = mode == "PLAYER_WIN"
        val nextCrashMode = when (mode) {
            "PLAYER_WIN" -> CrashControlMode.BONUS_BOOST
            "HOUSE_WIN" -> CrashControlMode.RIGGED_FIXED
            else -> if (_adminConfig.value.crashMode == CrashControlMode.RIGGED_FIXED || _adminConfig.value.crashMode == CrashControlMode.BONUS_BOOST) {
                CrashControlMode.STANDARD_FAIR
            } else _adminConfig.value.crashMode
        }
        val nextFixedCrash = when (mode) {
            "PLAYER_WIN" -> 18.0
            "HOUSE_WIN" -> 1.10
            else -> if (nextCrashMode == CrashControlMode.STANDARD_FAIR) 2.10 else _adminConfig.value.fixedNextCrashValue
        }
        _adminConfig.value = _adminConfig.value.copy(
            aviatorOutcomeMode = mode,
            aviatorPlayerWins = playerWins,
            autoKillPlayer = if (playerWins || mode == "AUTO") false else _adminConfig.value.autoKillPlayer,
            aviatorStealthLossEnabled = if (playerWins || mode == "AUTO") false else _adminConfig.value.aviatorStealthLossEnabled,
            crashMode = nextCrashMode,
            fixedNextCrashValue = nextFixedCrash
        )
        val actProv = _adminConfig.value.selectedAviatorProvider
        synchronized(aviatorLock) {
            val actRt = runtimeFor(actProv)
            if (mode == "HOUSE_WIN") {
                actRt.forceCrashTriggered = true
                actRt.targetCrash = 1.10
                forceCrashTriggered = true
                currentTargetCrashMultiplier = 1.10
                if (actRt.state == AviatorState.FLYING && actRt.multiplier >= 1.05) {
                    finalizeAviatorCrash(
                        provider = actProv,
                        rt = actRt,
                        crashedAtRaw = actRt.multiplier.coerceAtLeast(1.05),
                        isSelectedProvider = true,
                        canLeadCloud = !isAdminMonitorOnly
                    )
                    publishProviderPublicState(actProv)
                }
            } else if (mode == "PLAYER_WIN") {
                actRt.forceCrashTriggered = false
                actRt.targetCrash = 18.0
                forceCrashTriggered = false
                currentTargetCrashMultiplier = 18.0
                val patCount = _adminConfig.value.aviatorCrashPatternCount.coerceIn(1, 10)
                aviator3Crash1HighCounter = patCount
                _aviator3Crash1HighStep.value = patCount + 1
            } else {
                actRt.forceCrashTriggered = false
                forceCrashTriggered = false
            }
        }

        val updateMap = hashMapOf<String, Any>(
            "aviatorOutcomeMode" to mode,
            "aviatorPlayerWins" to playerWins,
            "autoKillPlayer" to _adminConfig.value.autoKillPlayer,
            "aviatorStealthLossEnabled" to _adminConfig.value.aviatorStealthLossEnabled,
            "crashMode" to _adminConfig.value.crashMode.name,
            "fixedNextCrashValue" to _adminConfig.value.fixedNextCrashValue
        )
        if (mode == "HOUSE_WIN") {
            updateMap["forceCrashTimestamp"] = now
        } else if (mode == "PLAYER_WIN") {
            updateMap["forceNextFlightHighTimestamp"] = now
        }
        writeAdminConfigFields(updateMap)
        logAudit("AVIATOR_MODE", "Admin", "Aviator Mode: $mode")
    }

    fun setAviatorPlayerWins(playerWins: Boolean) {
        setAviatorOutcomeMode(if (playerWins) "PLAYER_WIN" else "HOUSE_WIN")
    }

    fun setColorParityOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            colorParityOutcomeMode = mode,
            colorParityPlayerWins = wins,
            colorPredictionOverride = null,
            colorPredictionNumberOverride = null
        )
        writeAdminConfigFields(
            hashMapOf(
                "colorParityOutcomeMode" to mode,
                "colorParityPlayerWins" to wins,
                "colorOverride" to "",
                "numberOverride" to -1
            )
        )
        logAudit("COLOR_PARITY_MODE", "Admin", "Color Parity Mode: $mode")
    }

    fun setColorParityPlayerWins(playerWins: Boolean) {
        setColorParityOutcomeMode(if (playerWins) "PLAYER_WIN" else "HOUSE_WIN")
    }

    fun setSpinOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            spinOutcomeMode = mode,
            spinPlayerWins = wins
        )
        writeAdminConfigFields(
            hashMapOf(
                "spinOutcomeMode" to mode,
                "spinPlayerWins" to wins
            )
        )
        logAudit("SPIN_MODE", "Admin", "Spin Mode: $mode")
    }

    fun setSpinPlayerWins(playerWins: Boolean) {
        setSpinOutcomeMode(if (playerWins) "PLAYER_WIN" else "HOUSE_WIN")
    }

    fun setTeenPattiPlayerWins(playerWins: Boolean) {
        val targetMode = if (playerWins) TeenPattiRigMode.PLAYER_WIN else TeenPattiRigMode.HOUSE_WIN
        _adminConfig.value = _adminConfig.value.copy(
            teenPattiPlayerWins = playerWins,
            teenPattiMode = targetMode
        )
        writeAdminConfigFields(
            hashMapOf(
                "teenPattiPlayerWins" to playerWins,
                "teenPattiMode" to targetMode.name
            )
        )
        logAudit("TEEN_PATTI_YES_NO", "Admin", if (playerWins) "खिलाड़ी जीतेगा: YES" else "खिलाड़ी हारेगा: NO (House Win)")
    }

    fun setDragonTigerOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            dragonTigerOutcomeMode = mode,
            dragonTigerPlayerWins = wins,
            dragonTigerOverride = null
        )
        writeAdminConfigFields(
            hashMapOf(
                "dragonTigerOutcomeMode" to mode,
                "dragonTigerPlayerWins" to wins,
                "dragonTigerOverride" to ""
            )
        )
        logAudit("DRAGON_TIGER_MODE", "Admin", "Dragon Tiger Mode: $mode")
    }

    fun setDragonTigerPlayerWins(playerWins: Boolean) {
        _adminConfig.value = _adminConfig.value.copy(
            dragonTigerPlayerWins = playerWins,
            dragonTigerOutcomeMode = if (playerWins) "PLAYER_WIN" else "HOUSE_WIN",
            dragonTigerOverride = if (playerWins) DragonTigerChoice.DRAGON else DragonTigerChoice.TIGER
        )
        writeAdminConfigFields(
            hashMapOf(
                "dragonTigerPlayerWins" to playerWins,
                "dragonTigerOutcomeMode" to (if (playerWins) "PLAYER_WIN" else "HOUSE_WIN"),
                "dragonTigerOverride" to (if (playerWins) DragonTigerChoice.DRAGON.name else DragonTigerChoice.TIGER.name)
            )
        )
        logAudit("DRAGON_TIGER_YES_NO", "Admin", if (playerWins) "खिलाड़ी जीतेगा: YES" else "खिलाड़ी हारेगा: NO")
    }

    fun setCarRacingOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            carRacingOutcomeMode = mode,
            carRacingPlayerWins = wins,
            carRacingOverride = null
        )
        writeAdminConfigFields(
            hashMapOf(
                "carRacingOutcomeMode" to mode,
                "carRacingPlayerWins" to wins,
                "carRacingOverride" to ""
            )
        )
        logAudit("CAR_RACING_MODE", "Admin", "Car Racing Mode: $mode")
    }

    fun setCarRacingForcedCrash(multiplier: Double?) {
        val clean = multiplier?.takeIf { it >= 1.01 }
        _adminConfig.value = _adminConfig.value.copy(carRacingForcedCrash = clean)
        writeAdminConfigFields(hashMapOf("carRacingForcedCrash" to (clean ?: -1.0)))
        logAudit("CAR_RACING_FORCED_CRASH", "Admin", clean?.let { "Car Racing Aviator forced crash @ ${it}x" } ?: "Car Racing Aviator auto crash restored")
    }

    fun toggleFiftyGame(gameId: String, enabled: Boolean) {
        val current = _adminConfig.value.disabledFiftyGameIds.toMutableSet()
        if (enabled) current.remove(gameId) else current.add(gameId)
        val updated = current.toList()
        _adminConfig.value = _adminConfig.value.copy(disabledFiftyGameIds = updated)
        writeAdminConfigFields(hashMapOf("disabledFiftyGameIds" to updated))
        logAudit("FIFTY_GAME_TOGGLE", "Admin", "$gameId -> ${if (enabled) "ON" else "OFF"}")
    }

    fun toggleAllFiftyGames(enabled: Boolean) {
        val allIds = com.example.model.FiftyGamesCatalog.FIFTY_NEW_GAMES.map { it.id }
        val updated = if (enabled) emptyList() else allIds
        _adminConfig.value = _adminConfig.value.copy(disabledFiftyGameIds = updated)
        writeAdminConfigFields(hashMapOf("disabledFiftyGameIds" to updated))
        logAudit("FIFTY_GAMES_ALL_TOGGLE", "Admin", if (enabled) "All ${allIds.size} Luxury Casino Games Enabled" else "All ${allIds.size} Luxury Casino Games Disabled")
    }

    fun setFiftyGamesOutcomeMode(mode: String) {
        val normalized = when (mode.uppercase()) {
            "PLAYER_WIN", "HOUSE_WIN", "FAIR", "RANDOM_STEALTH" -> mode.uppercase()
            else -> "HOUSE_WIN"
        }
        _adminConfig.value = _adminConfig.value.copy(fiftyGamesOutcomeMode = normalized)
        writeAdminConfigFields(hashMapOf("fiftyGamesOutcomeMode" to normalized))
        logAudit("FIFTY_GAMES_MODE", "Admin", "${com.example.model.FiftyGamesCatalog.FIFTY_NEW_GAMES.size} Luxury Casino Mode: $normalized")
    }

    fun setCarRacingPlayerWins(playerWins: Boolean) {
        _adminConfig.value = _adminConfig.value.copy(
            carRacingPlayerWins = playerWins,
            carRacingOutcomeMode = if (playerWins) "PLAYER_WIN" else "HOUSE_WIN",
            carRacingOverride = if (playerWins) CarBrand.FERRARI else CarBrand.BMW
        )
        writeAdminConfigFields(
            hashMapOf(
                "carRacingPlayerWins" to playerWins,
                "carRacingOutcomeMode" to (if (playerWins) "PLAYER_WIN" else "HOUSE_WIN"),
                "carRacingOverride" to (if (playerWins) CarBrand.FERRARI.name else CarBrand.BMW.name)
            )
        )
        logAudit("CAR_RACING_YES_NO", "Admin", if (playerWins) "खिलाड़ी जीतेगा: YES (40x Ferrari)" else "खिलाड़ी हारेगा: NO")
    }

    fun setCricketOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            cricketOutcomeMode = mode,
            cricketPlayerWins = wins,
            cricketBallOverride = null
        )
        writeAdminConfigFields(
            hashMapOf(
                "cricketOutcomeMode" to mode,
                "cricketPlayerWins" to wins,
                "cricketBallOverride" to ""
            )
        )
        logAudit("CRICKET_MODE", "Admin", "Cricket Mode: $mode")
    }

    fun setCricketPlayerWins(playerWins: Boolean) {
        _adminConfig.value = _adminConfig.value.copy(
            cricketPlayerWins = playerWins,
            cricketOutcomeMode = if (playerWins) "PLAYER_WIN" else "HOUSE_WIN",
            cricketBallOverride = if (playerWins) CricketBallOutcome.SIX else CricketBallOutcome.WICKET
        )
        writeAdminConfigFields(
            hashMapOf(
                "cricketPlayerWins" to playerWins,
                "cricketOutcomeMode" to (if (playerWins) "PLAYER_WIN" else "HOUSE_WIN"),
                "cricketBallOverride" to (if (playerWins) CricketBallOutcome.SIX.name else CricketBallOutcome.WICKET.name)
            )
        )
        logAudit("CRICKET_YES_NO", "Admin", if (playerWins) "खिलाड़ी जीतेगा: YES (Six 6)" else "खिलाड़ी हारेगा: NO (Wicket)")
    }

    fun setBigSmallOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            bigSmallOutcomeMode = mode,
            bigSmallPlayerWins = wins,
            bigSmallOverride = null,
            bigSmallNumberOverride = null
        )
        writeAdminConfigFields(
            hashMapOf(
                "bigSmallOutcomeMode" to mode,
                "bigSmallPlayerWins" to wins,
                "bigSmallOverride" to "",
                "bigSmallNumberOverride" to -1
            )
        )
        logAudit("BIG_SMALL_MODE", "Admin", "Big Small Mode: $mode")
    }

    fun setBigSmallPlayerWins(playerWins: Boolean) {
        setBigSmallOutcomeMode(if (playerWins) "PLAYER_WIN" else "HOUSE_WIN")
    }

    fun setFruitsPlayerWins(playerWins: Boolean) {
        val mode = if (playerWins) "JACKPOT_777" else "FORCE_LOSS"
        _adminConfig.value = _adminConfig.value.copy(
            fruitsPlayerWins = playerWins,
            fruitsOutcomeMode = mode
        )
        writeAdminConfigFields(
            hashMapOf(
                "fruitsPlayerWins" to playerWins,
                "fruitsOutcomeMode" to mode
            )
        )
        logAudit("FRUITS_YES_NO", "Admin", if (playerWins) "खिलाड़ी जीतेगा: YES (WinZO 2X Double)" else "खिलाड़ी हारेगा: NO (Force Loss)")
    }

    fun setFruitsOutcomeMode(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            fruitsOutcomeMode = mode,
            fruitsPlayerWins = (mode == "JACKPOT_777" || mode == "WATERMELON")
        )
        syncAdminConfigToCloud()
        logAudit("FRUITS_RIG", "Admin", "Mode: $mode")
    }

    fun setEaglePlayerWins(playerWins: Boolean) {
        _adminConfig.value = _adminConfig.value.copy(
            eaglePlayerWins = playerWins,
            eagleCrashTarget = if (playerWins) 15.0 else 1.10,
            eagleRigMode = if (playerWins) "HIGH_FLY" else "EARLY_CRASH"
        )
        syncAdminConfigToCloud()
        logAudit("EAGLE_YES_NO", "Admin", if (playerWins) "खिलाड़ी जीतेगा: YES (15x Soar)" else "खिलाड़ी हारेगा: NO (1.1x Crash)")
    }

    fun setEagleCrashTarget(target: Double, mode: String = "FAIR") {
        _adminConfig.value = _adminConfig.value.copy(
            eagleCrashTarget = target,
            eagleRigMode = mode,
            eaglePlayerWins = (mode == "HIGH_FLY")
        )
        syncAdminConfigToCloud()
        logAudit("EAGLE_RIG", "Admin", "Target: ${target}x, Mode: $mode")
    }

    fun setChickenRoadOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            chickenRoadOutcomeMode = mode,
            chickenRoadPlayerWins = wins,
            chickenSafeLanes = when (mode) {
                "PLAYER_WIN" -> 5
                "HOUSE_WIN" -> 1
                else -> 3
            }
        )
        syncAdminConfigToCloud()
        logAudit("CHICKEN_MODE", "Admin", "Chicken Road Mode: $mode")
    }

    fun setChickenRoadPlayerWins(playerWins: Boolean) {
        setChickenRoadOutcomeMode(if (playerWins) "PLAYER_WIN" else "HOUSE_WIN")
    }

    fun setChickenSafeLanes(lanes: Int) {
        val mode = if (lanes >= 5) "PLAYER_WIN" else if (lanes <= 1) "HOUSE_WIN" else "FAIR"
        _adminConfig.value = _adminConfig.value.copy(
            chickenSafeLanes = lanes,
            chickenRoadOutcomeMode = mode,
            chickenRoadPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("CHICKEN_RIG", "Admin", "Safe lanes: $lanes")
    }

    fun setMinesPlayerWins(playerWins: Boolean) {
        _adminConfig.value = _adminConfig.value.copy(
            minesPlayerWins = playerWins,
            minesRigMode = if (playerWins) "ALWAYS_WIN" else "EARLY_BOMB"
        )
        syncAdminConfigToCloud()
        logAudit("MINES_YES_NO", "Admin", if (playerWins) "खिलाड़ी जीतेगा: YES (All Gems Safe)" else "खिलाड़ी हारेगा: NO (Early Bomb)")
    }

    fun setMinesRigMode(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            minesRigMode = mode,
            minesPlayerWins = (mode == "ALWAYS_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("MINES_RIG", "Admin", "Mode: $mode")
    }

    fun setBalloonOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            balloonOutcomeMode = mode,
            balloonPlayerWins = wins,
            balloonPopTarget = when (mode) {
                "PLAYER_WIN" -> 12.0
                "HOUSE_WIN" -> 1.10
                else -> 2.50
            }
        )
        syncAdminConfigToCloud()
        logAudit("BALLOON_MODE", "Admin", "Balloon Mode: $mode")
    }

    fun setBalloonPlayerWins(playerWins: Boolean) {
        setBalloonOutcomeMode(if (playerWins) "PLAYER_WIN" else "HOUSE_WIN")
    }

    fun setBalloonPopTarget(target: Double) {
        val mode = if (target >= 10.0) "PLAYER_WIN" else if (target <= 1.2) "HOUSE_WIN" else "FAIR"
        _adminConfig.value = _adminConfig.value.copy(
            balloonPopTarget = target,
            balloonOutcomeMode = mode,
            balloonPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("BALLOON_RIG", "Admin", "Pop Target: ${target}x")
    }

    fun setFortuneCatchOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            fortuneCatchOutcomeMode = mode,
            fortuneCatchPlayerWins = wins,
            fortuneCatchMultiplier = when (mode) {
                "PLAYER_WIN" -> 10.0
                "HOUSE_WIN" -> 0.0
                else -> 2.0
            }
        )
        syncAdminConfigToCloud()
        logAudit("FORTUNE_MODE", "Admin", "Fortune Catch Mode: $mode")
    }

    fun setFortuneCatchPlayerWins(playerWins: Boolean) {
        setFortuneCatchOutcomeMode(if (playerWins) "PLAYER_WIN" else "HOUSE_WIN")
    }

    fun setFortuneCatchMultiplier(mult: Double) {
        val mode = if (mult >= 5.0) "PLAYER_WIN" else if (mult <= 0.0) "HOUSE_WIN" else "FAIR"
        _adminConfig.value = _adminConfig.value.copy(
            fortuneCatchMultiplier = mult,
            fortuneCatchOutcomeMode = mode,
            fortuneCatchPlayerWins = (mult > 0.0)
        )
        syncAdminConfigToCloud()
        logAudit("FORTUNE_RIG", "Admin", "Multiplier: ${mult}x")
    }

    fun setRollxSpinOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        val curSector = _adminConfig.value.rollxSpinWinningSector
        val nextSector = when (mode) {
            "PLAYER_WIN" -> if (curSector in 1..6) curSector else 6
            "HOUSE_WIN" -> 7
            else -> if (curSector in 1..6) curSector else 3
        }
        _adminConfig.value = _adminConfig.value.copy(
            rollxSpinOutcomeMode = mode,
            rollxSpinPlayerWins = wins,
            rollxSpinWinningSector = nextSector
        )
        syncAdminConfigToCloud()
        logAudit("ROLLX_MODE", "Admin", "Rolex Spin Mode: $mode")
    }

    fun setRollxSpinPlayerWins(playerWins: Boolean) {
        setRollxSpinOutcomeMode(if (playerWins) "PLAYER_WIN" else "HOUSE_WIN")
    }

    fun setRollxWinningSector(sector: Int) {
        val coerced = sector.coerceIn(1, 7)
        val wins = coerced != 7
        _adminConfig.value = _adminConfig.value.copy(
            rollxSpinWinningSector = coerced,
            rollxSpinPlayerWins = wins,
            rollxSpinOutcomeMode = if (wins) "PLAYER_WIN" else "HOUSE_WIN"
        )
        syncAdminConfigToCloud()
        val label = when (coerced) {
            1 -> "1.5X"
            2 -> "1.8X"
            3 -> "2.0X"
            4 -> "2.5X"
            5 -> "0.5X"
            6 -> "8X"
            else -> "0X (Loss)"
        }
        logAudit("ROLLX_RIG", "Admin", "Rolex Multiplier: $label")
    }

    fun setMultiHot5PlayerWins(playerWins: Boolean) {
        _adminConfig.value = _adminConfig.value.copy(
            multiHot5PlayerWins = playerWins,
            multiHot5Mode = if (playerWins) "WIN_ALL_5" else "FORCE_LOSS"
        )
        syncAdminConfigToCloud()
        logAudit("HOT5_YES_NO", "Admin", if (playerWins) "खिलाड़ी जीतेगा: YES (150x 5 Sevens)" else "खिलाड़ी हारेगा: NO (Force Loss)")
    }

    fun setMultiHot5Mode(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            multiHot5Mode = mode,
            multiHot5PlayerWins = (mode == "WIN_ALL_5")
        )
        syncAdminConfigToCloud()
        logAudit("HOT5_RIG", "Admin", "Mode: $mode")
    }

    fun setMineIslandOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            mineIslandOutcomeMode = mode,
            mineIslandPlayerWins = wins,
            mineIslandSafeIslands = when (mode) {
                "PLAYER_WIN" -> 10
                "HOUSE_WIN" -> 1
                else -> 5
            }
        )
        syncAdminConfigToCloud()
        logAudit("ISLAND_MODE", "Admin", "Mine Island Mode: $mode")
    }

    fun setMineIslandPlayerWins(playerWins: Boolean) {
        setMineIslandOutcomeMode(if (playerWins) "PLAYER_WIN" else "HOUSE_WIN")
    }

    fun setMineIslandSafeIslands(islands: Int) {
        val clamped = islands.coerceIn(1, 10)
        val mode = if (clamped >= 8) "PLAYER_WIN" else if (clamped <= 1) "HOUSE_WIN" else "FAIR"
        _adminConfig.value = _adminConfig.value.copy(
            mineIslandSafeIslands = clamped,
            mineIslandOutcomeMode = mode,
            mineIslandPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("ISLAND_RIG", "Admin", "Safe Islands: $islands")
    }

    fun setHotCricketControl(mode: String, fixedCrash: Double = _adminConfig.value.hotCricketFixedCrash) {
        val wins = mode == "PLAYER_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            hotCricketOutcomeMode = mode,
            hotCricketPlayerWins = wins,
            hotCricketFixedCrash = fixedCrash.coerceIn(1.01, 100.0)
        )
        syncAdminConfigToCloud()
        logAudit("HOT_CRICKET_CTRL", "Admin", "Mode: $mode, Fixed: ${fixedCrash}x")
    }

    fun setTrainXControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            trainXOutcomeMode = mode,
            trainXPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("TRAINX_CTRL", "Admin", "Mode: $mode")
    }

    fun setTornadoRouletteControl(mode: String, forcedNumber: Int = _adminConfig.value.tornadoRouletteForcedNumber) {
        _adminConfig.value = _adminConfig.value.copy(
            tornadoRouletteOutcomeMode = mode,
            tornadoRoulettePlayerWins = (mode == "PLAYER_WIN"),
            tornadoRouletteForcedNumber = forcedNumber.coerceIn(-1, 36)
        )
        syncAdminConfigToCloud()
        logAudit("TORNADO_ROULETTE_CTRL", "Admin", "Mode: $mode, Forced: $forcedNumber")
    }

    fun setCarXControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            carXOutcomeMode = mode,
            carXPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("CARX_CTRL", "Admin", "Mode: $mode")
    }

    fun setBichoControl(mode: String, forcedAnimal: Int = _adminConfig.value.bichoForcedAnimal) {
        _adminConfig.value = _adminConfig.value.copy(
            bichoOutcomeMode = mode,
            bichoPlayerWins = (mode == "PLAYER_WIN"),
            bichoForcedAnimal = forcedAnimal.coerceIn(0, 25)
        )
        syncAdminConfigToCloud()
        logAudit("BICHO_CTRL", "Admin", "Mode: $mode, ForcedAnimal: $forcedAnimal")
    }

    fun setRollxSmartControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            rollxSmartOutcomeMode = mode,
            rollxSmartPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("ROLLX_SMART_CTRL", "Admin", "Mode: $mode")
    }

    fun setTripleChanceControl(mode: String, forcedCode: String = _adminConfig.value.tripleChanceForcedCode) {
        val cleaned = forcedCode.filter { it.isDigit() }.take(3)
        _adminConfig.value = _adminConfig.value.copy(
            tripleChanceOutcomeMode = mode,
            tripleChancePlayerWins = (mode == "PLAYER_WIN"),
            tripleChanceForcedCode = if (cleaned.length == 3) cleaned else ""
        )
        syncAdminConfigToCloud()
        logAudit("TRIPLE_CHANCE_CTRL", "Admin", "Mode: $mode, ForcedCode: $cleaned")
    }

    fun setMiniRouletteControl(mode: String, forcedNumber: Int = _adminConfig.value.miniRouletteForcedNumber) {
        _adminConfig.value = _adminConfig.value.copy(
            miniRouletteOutcomeMode = mode,
            miniRoulettePlayerWins = (mode == "PLAYER_WIN"),
            miniRouletteForcedNumber = forcedNumber.coerceIn(0, 12)
        )
        syncAdminConfigToCloud()
        logAudit("MINI_ROULETTE_CTRL", "Admin", "Mode: $mode, Forced: $forcedNumber")
    }

    fun setFishPrawnCrabControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            fishPrawnCrabOutcomeMode = mode,
            fishPrawnCrabPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("FISH_PRAWN_CRAB_CTRL", "Admin", "Mode: $mode")
    }

    fun setPokerRouletteControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            pokerRouletteOutcomeMode = mode,
            pokerRoulettePlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("POKER_ROULETTE_CTRL", "Admin", "Mode: $mode")
    }

    fun setBlackjackControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            blackjackOutcomeMode = mode,
            blackjackPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("BLACKJACK_CTRL", "Admin", "Mode: $mode")
    }

    fun setTexasPokerControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            texasPokerOutcomeMode = mode,
            texasPokerPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("TEXAS_POKER_CTRL", "Admin", "Mode: $mode")
    }

    fun setCrashDuelXControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            crashDuelXOutcomeMode = mode,
            crashDuelXPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("CRASH_DUEL_X_CTRL", "Admin", "Mode: $mode")
    }

    fun setRoyalRummyControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            royalRummyOutcomeMode = mode,
            royalRummyPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("ROYAL_RUMMY_CTRL", "Admin", "Mode: $mode")
    }

    fun setPoolChampsControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            poolChampsOutcomeMode = mode,
            poolChampsPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("POOL_CHAMPS_CTRL", "Admin", "Mode: $mode")
    }

    fun setSnakesNumbersControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            snakesNumbersOutcomeMode = mode,
            snakesNumbersPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("SNAKES_NUMBERS_CTRL", "Admin", "Mode: $mode")
    }

    fun setBingoSkillControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            bingoSkillOutcomeMode = mode,
            bingoSkillPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("BINGO_SKILL_CTRL", "Admin", "Mode: $mode")
    }

    fun setCarromControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            carromOutcomeMode = mode,
            carromPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("CARROM_CTRL", "Admin", "Mode: $mode")
    }

    fun setFruitDartControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            fruitDartOutcomeMode = mode,
            fruitDartPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("FRUIT_DART_CTRL", "Admin", "Mode: $mode")
    }

    fun setSpeedChessControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            speedChessOutcomeMode = mode,
            speedChessPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("SPEED_CHESS_CTRL", "Admin", "Mode: $mode")
    }

    fun setFruitChopControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            fruitChopOutcomeMode = mode,
            fruitChopPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("FRUIT_CHOP_CTRL", "Admin", "Mode: $mode")
    }

    fun setBlockPuzzleControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            blockPuzzleOutcomeMode = mode,
            blockPuzzlePlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("BLOCK_PUZZLE_CTRL", "Admin", "Mode: $mode")
    }

    fun setSurferSharkControl(mode: String) {
        _adminConfig.value = _adminConfig.value.copy(
            surferSharkOutcomeMode = mode,
            surferSharkPlayerWins = (mode == "PLAYER_WIN")
        )
        syncAdminConfigToCloud()
        logAudit("SURFER_SHARK_CTRL", "Admin", "Mode: $mode")
    }

    fun setDragonGemsControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(
            lotteryClub91Suite = cur.lotteryClub91Suite.copy(
                dragonGemsOutcomeMode = mode,
                dragonGemsPlayerWins = (mode == "PLAYER_WIN")
            )
        )
        syncAdminConfigToCloud()
        logAudit("DRAGON_GEMS_CTRL", "Admin", "Mode: $mode")
    }

    fun setVortexControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(
            lotteryClub91Suite = cur.lotteryClub91Suite.copy(
                vortexOutcomeMode = mode,
                vortexPlayerWins = (mode == "PLAYER_WIN")
            )
        )
        syncAdminConfigToCloud()
        logAudit("VORTEX_CTRL", "Admin", "Mode: $mode")
    }

    fun setK3Control(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(
            lotteryClub91Suite = cur.lotteryClub91Suite.copy(
                k3OutcomeMode = mode,
                k3PlayerWins = (mode == "PLAYER_WIN")
            )
        )
        syncAdminConfigToCloud()
        logAudit("K3_LOTTERY_CTRL", "Admin", "Mode: $mode")
    }

    fun set5DControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(
            lotteryClub91Suite = cur.lotteryClub91Suite.copy(
                fiveDOutcomeMode = mode,
                fiveDPlayerWins = (mode == "PLAYER_WIN")
            )
        )
        syncAdminConfigToCloud()
        logAudit("FIVE_D_LOTTERY_CTRL", "Admin", "Mode: $mode")
    }

    fun setTrxWinControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(
            lotteryClub91Suite = cur.lotteryClub91Suite.copy(
                trxWinOutcomeMode = mode,
                trxWinPlayerWins = (mode == "PLAYER_WIN")
            )
        )
        syncAdminConfigToCloud()
        logAudit("TRX_WIN_CTRL", "Admin", "Mode: $mode")
    }

    fun setMotoRacingControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(
            lotteryClub91Suite = cur.lotteryClub91Suite.copy(
                motoRacingOutcomeMode = mode,
                motoRacingPlayerWins = (mode == "PLAYER_WIN")
            )
        )
        syncAdminConfigToCloud()
        logAudit("MOTO_RACING_CTRL", "Admin", "Mode: $mode")
    }

    fun setLimbo91Control(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(
            lotteryClub91Suite = cur.lotteryClub91Suite.copy(
                limbo91OutcomeMode = mode,
                limbo91PlayerWins = (mode == "PLAYER_WIN")
            )
        )
        syncAdminConfigToCloud()
        logAudit("LIMBO91_CTRL", "Admin", "Mode: $mode")
    }

    fun setPlinko91Control(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(
            lotteryClub91Suite = cur.lotteryClub91Suite.copy(
                plinko91OutcomeMode = mode,
                plinko91PlayerWins = (mode == "PLAYER_WIN")
            )
        )
        syncAdminConfigToCloud()
        logAudit("PLINKO91_CTRL", "Admin", "Mode: $mode")
    }

    fun setDice91Control(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(
            lotteryClub91Suite = cur.lotteryClub91Suite.copy(
                dice91OutcomeMode = mode,
                dice91PlayerWins = (mode == "PLAYER_WIN")
            )
        )
        syncAdminConfigToCloud()
        logAudit("DICE91_CTRL", "Admin", "Mode: $mode")
    }

    fun setDamanHiLoControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(damanSuite = cur.damanSuite.copy(damanHiLoOutcomeMode = mode, damanHiLoPlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("DAMAN_HILO_CTRL", "Admin", "Mode: $mode")
    }

    fun setDamanGoalControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(damanSuite = cur.damanSuite.copy(damanGoalOutcomeMode = mode, damanGoalPlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("DAMAN_GOAL_CTRL", "Admin", "Mode: $mode")
    }

    fun setDamanTowerControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(damanSuite = cur.damanSuite.copy(damanTowerOutcomeMode = mode, damanTowerPlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("DAMAN_TOWER_CTRL", "Admin", "Mode: $mode")
    }

    fun setDamanFishingControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(damanSuite = cur.damanSuite.copy(damanFishingOutcomeMode = mode, damanFishingPlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("DAMAN_FISHING_CTRL", "Admin", "Mode: $mode")
    }

    fun setDamanKenoControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(damanSuite = cur.damanSuite.copy(damanKenoOutcomeMode = mode, damanKenoPlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("DAMAN_KENO_CTRL", "Admin", "Mode: $mode")
    }

    fun setDaman7UpDownControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(damanSuite = cur.damanSuite.copy(daman7UpDownOutcomeMode = mode, daman7UpDownPlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("DAMAN_7UPDOWN_CTRL", "Admin", "Mode: $mode")
    }

    fun setDamanJhandiMundaControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(damanSuite = cur.damanSuite.copy(damanJhandiMundaOutcomeMode = mode, damanJhandiMundaPlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("DAMAN_JHANDI_CTRL", "Admin", "Mode: $mode")
    }

    fun setDamanCoinFlipControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(damanSuite = cur.damanSuite.copy(damanCoinFlipOutcomeMode = mode, damanCoinFlipPlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("DAMAN_COINFLIP_CTRL", "Admin", "Mode: $mode")
    }

    fun setWinfixExchangeControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(winfixSuite = cur.winfixSuite.copy(winfixExchangeOutcomeMode = mode, winfixExchangePlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("WINFIX_EXCHANGE_CTRL", "Admin", "Mode: $mode")
    }

    fun setWinfixAaaControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(winfixSuite = cur.winfixSuite.copy(winfixAaaOutcomeMode = mode, winfixAaaPlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("WINFIX_AAA_CTRL", "Admin", "Mode: $mode")
    }

    fun setWinfix32CardsControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(winfixSuite = cur.winfixSuite.copy(winfix32CardsOutcomeMode = mode, winfix32CardsPlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("WINFIX_32CARDS_CTRL", "Admin", "Mode: $mode")
    }

    fun setWinfixTp2020Control(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(winfixSuite = cur.winfixSuite.copy(winfixTp2020OutcomeMode = mode, winfixTp2020PlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("WINFIX_TP2020_CTRL", "Admin", "Mode: $mode")
    }

    fun setWinfixAndarBaharControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(winfixSuite = cur.winfixSuite.copy(winfixAndarBaharOutcomeMode = mode, winfixAndarBaharPlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("WINFIX_ANDAR_BAHAR_CTRL", "Admin", "Mode: $mode")
    }

    fun setWinfixLucky7Control(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(winfixSuite = cur.winfixSuite.copy(winfixLucky7OutcomeMode = mode, winfixLucky7PlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("WINFIX_LUCKY7_CTRL", "Admin", "Mode: $mode")
    }

    fun setWinfixWorliMatkaControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(winfixSuite = cur.winfixSuite.copy(winfixWorliMatkaOutcomeMode = mode, winfixWorliMatkaPlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("WINFIX_WORLI_MATKA_CTRL", "Admin", "Mode: $mode")
    }

    fun setWinfixBaccaratControl(mode: String) {
        val cur = _adminConfig.value
        _adminConfig.value = cur.copy(winfixSuite = cur.winfixSuite.copy(winfixBaccaratOutcomeMode = mode, winfixBaccaratPlayerWins = (mode == "PLAYER_WIN")))
        syncAdminConfigToCloud()
        logAudit("WINFIX_BACCARAT_CTRL", "Admin", "Mode: $mode")
    }

    fun setAllNewGamesOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        _adminConfig.value = _adminConfig.value.copy(
            autoKillPlayer = (mode == "HOUSE_WIN"),
            hotCricketOutcomeMode = mode, hotCricketPlayerWins = wins,
            trainXOutcomeMode = mode, trainXPlayerWins = wins,
            tornadoRouletteOutcomeMode = mode, tornadoRoulettePlayerWins = wins,
            carXOutcomeMode = mode, carXPlayerWins = wins,
            bichoOutcomeMode = mode, bichoPlayerWins = wins,
            rollxSmartOutcomeMode = mode, rollxSmartPlayerWins = wins,
            tripleChanceOutcomeMode = mode, tripleChancePlayerWins = wins,
            miniRouletteOutcomeMode = mode, miniRoulettePlayerWins = wins,
            fishPrawnCrabOutcomeMode = mode, fishPrawnCrabPlayerWins = wins,
            pokerRouletteOutcomeMode = mode, pokerRoulettePlayerWins = wins,
            blackjackOutcomeMode = mode, blackjackPlayerWins = wins,
            texasPokerOutcomeMode = mode, texasPokerPlayerWins = wins,
            crashDuelXOutcomeMode = mode, crashDuelXPlayerWins = wins,
            royalRummyOutcomeMode = mode, royalRummyPlayerWins = wins,
            poolChampsOutcomeMode = mode, poolChampsPlayerWins = wins,
            snakesNumbersOutcomeMode = mode, snakesNumbersPlayerWins = wins,
            bingoSkillOutcomeMode = mode, bingoSkillPlayerWins = wins,
            carromOutcomeMode = mode, carromPlayerWins = wins,
            fruitDartOutcomeMode = mode, fruitDartPlayerWins = wins,
            speedChessOutcomeMode = mode, speedChessPlayerWins = wins,
            fruitChopOutcomeMode = mode, fruitChopPlayerWins = wins,
            blockPuzzleOutcomeMode = mode, blockPuzzlePlayerWins = wins,
            surferSharkOutcomeMode = mode, surferSharkPlayerWins = wins,
            lotteryClub91Suite = _adminConfig.value.lotteryClub91Suite.copy(
                dragonGemsOutcomeMode = mode, dragonGemsPlayerWins = wins,
                vortexOutcomeMode = mode, vortexPlayerWins = wins,
                k3OutcomeMode = mode, k3PlayerWins = wins,
                fiveDOutcomeMode = mode, fiveDPlayerWins = wins,
                trxWinOutcomeMode = mode, trxWinPlayerWins = wins,
                motoRacingOutcomeMode = mode, motoRacingPlayerWins = wins,
                limbo91OutcomeMode = mode, limbo91PlayerWins = wins,
                plinko91OutcomeMode = mode, plinko91PlayerWins = wins,
                dice91OutcomeMode = mode, dice91PlayerWins = wins
            ),
            damanSuite = _adminConfig.value.damanSuite.copy(
                damanHiLoOutcomeMode = mode, damanHiLoPlayerWins = wins,
                damanGoalOutcomeMode = mode, damanGoalPlayerWins = wins,
                damanTowerOutcomeMode = mode, damanTowerPlayerWins = wins,
                damanFishingOutcomeMode = mode, damanFishingPlayerWins = wins,
                damanKenoOutcomeMode = mode, damanKenoPlayerWins = wins,
                daman7UpDownOutcomeMode = mode, daman7UpDownPlayerWins = wins,
                damanJhandiMundaOutcomeMode = mode, damanJhandiMundaPlayerWins = wins,
                damanCoinFlipOutcomeMode = mode, damanCoinFlipPlayerWins = wins
            ),
            winfixSuite = _adminConfig.value.winfixSuite.copy(
                winfixExchangeOutcomeMode = mode, winfixExchangePlayerWins = wins,
                winfixAaaOutcomeMode = mode, winfixAaaPlayerWins = wins,
                winfix32CardsOutcomeMode = mode, winfix32CardsPlayerWins = wins,
                winfixTp2020OutcomeMode = mode, winfixTp2020PlayerWins = wins,
                winfixAndarBaharOutcomeMode = mode, winfixAndarBaharPlayerWins = wins,
                winfixLucky7OutcomeMode = mode, winfixLucky7PlayerWins = wins,
                winfixWorliMatkaOutcomeMode = mode, winfixWorliMatkaPlayerWins = wins,
                winfixBaccaratOutcomeMode = mode, winfixBaccaratPlayerWins = wins
            )
        )
        syncAdminConfigToCloud()
        logAudit("ALL_NEW_GAMES_CTRL", "Admin", "Bulk applied mode $mode across all 26 extended games")
    }

    fun setAllGamesOutcomeMode(mode: String) {
        val wins = mode == "PLAYER_WIN"
        val isHouse = mode == "HOUSE_WIN"
        val isFair = mode == "FAIR"
        val patCount = _adminConfig.value.aviatorCrashPatternCount.coerceIn(1, 10)
        _adminConfig.value = _adminConfig.value.copy(
            autoKillPlayer = isHouse,
            aviatorStealthLossEnabled = if (wins || isFair) false else _adminConfig.value.aviatorStealthLossEnabled,
            // Aviator
            aviatorOutcomeMode = when (mode) {
                "PLAYER_WIN" -> "PLAYER_WIN"
                "HOUSE_WIN" -> "HOUSE_WIN"
                else -> "AUTO"
            },
            aviatorPlayerWins = wins,
            crashMode = when (mode) {
                "PLAYER_WIN" -> CrashControlMode.BONUS_BOOST
                "HOUSE_WIN" -> CrashControlMode.RIGGED_FIXED
                else -> CrashControlMode.STANDARD_FAIR
            },
            fixedNextCrashValue = when (mode) {
                "PLAYER_WIN" -> 18.0
                "HOUSE_WIN" -> 1.10
                else -> 2.10
            },
            isAviatorAutoCrashAboveEnabled = isHouse,
            isThreeCrashOneHighPatternEnabled = isHouse,
            providerCrashOverrides = if (isFair) emptyMap() else _adminConfig.value.providerCrashOverrides,

            // Color Parity & Big/Small & Spin
            colorParityOutcomeMode = mode,
            colorParityPlayerWins = wins,
            colorPredictionOverride = null,
            colorPredictionNumberOverride = null,

            bigSmallOutcomeMode = mode,
            bigSmallPlayerWins = wins,
            bigSmallOverride = null,
            bigSmallNumberOverride = null,

            spinOutcomeMode = mode,
            spinPlayerWins = wins,

            // Teen Patti, Dragon Tiger, Car Racing, Cricket, Ludo
            teenPattiPlayerWins = wins,
            teenPattiMode = when (mode) {
                "PLAYER_WIN" -> TeenPattiRigMode.PLAYER_WIN
                "HOUSE_WIN" -> TeenPattiRigMode.HOUSE_WIN
                else -> TeenPattiRigMode.FAIR
            },

            dragonTigerOutcomeMode = mode,
            dragonTigerPlayerWins = wins,
            dragonTigerOverride = null,

            carRacingOutcomeMode = mode,
            carRacingPlayerWins = wins,
            carRacingOverride = null,

            cricketOutcomeMode = mode,
            cricketPlayerWins = wins,
            cricketBallOverride = null,

            ludoPlayerWins = wins,
            ludoRigMode = when (mode) {
                "PLAYER_WIN" -> LudoRigMode.PLAYER_WIN
                "HOUSE_WIN" -> LudoRigMode.BOT_WIN
                else -> LudoRigMode.FAIR
            },
            ludoDiceOverride = null,

            // Core 9 + Live Casino
            fruitsPlayerWins = wins,
            fruitsOutcomeMode = when (mode) {
                "PLAYER_WIN" -> "JACKPOT_777"
                "HOUSE_WIN" -> "FORCE_LOSS"
                else -> "FAIR"
            },

            eaglePlayerWins = wins,
            eagleRigMode = when (mode) {
                "PLAYER_WIN" -> "HIGH_FLY"
                "HOUSE_WIN" -> "EARLY_CRASH"
                else -> "FAIR"
            },
            eagleCrashTarget = when (mode) {
                "PLAYER_WIN" -> 15.0
                "HOUSE_WIN" -> 1.10
                else -> 0.0
            },

            chickenRoadOutcomeMode = mode,
            chickenRoadPlayerWins = wins,
            chickenSafeLanes = when (mode) {
                "PLAYER_WIN" -> 5
                "HOUSE_WIN" -> 1
                else -> 3
            },

            minesPlayerWins = wins,
            minesRigMode = when (mode) {
                "PLAYER_WIN" -> "ALWAYS_WIN"
                "HOUSE_WIN" -> "EARLY_BOMB"
                else -> "FAIR"
            },

            balloonOutcomeMode = mode,
            balloonPlayerWins = wins,
            balloonPopTarget = when (mode) {
                "PLAYER_WIN" -> 12.0
                "HOUSE_WIN" -> 1.10
                else -> 2.50
            },

            fortuneCatchOutcomeMode = mode,
            fortuneCatchPlayerWins = wins,
            fortuneCatchMultiplier = when (mode) {
                "PLAYER_WIN" -> 10.0
                "HOUSE_WIN" -> 0.0
                else -> 2.0
            },

            rollxSpinOutcomeMode = mode,
            rollxSpinPlayerWins = wins,
            rollxSpinWinningSector = when (mode) {
                "PLAYER_WIN" -> 6
                "HOUSE_WIN" -> 7
                else -> 3
            },

            multiHot5PlayerWins = wins,
            multiHot5Mode = when (mode) {
                "PLAYER_WIN" -> "WIN_ALL_5"
                "HOUSE_WIN" -> "FORCE_LOSS"
                else -> "FAIR"
            },

            mineIslandOutcomeMode = mode,
            mineIslandPlayerWins = wins,
            mineIslandSafeIslands = when (mode) {
                "PLAYER_WIN" -> 10
                "HOUSE_WIN" -> 1
                else -> 5
            },

            liveCasinoOutcomeMode = mode,
            liveCasinoPlayerWins = wins,
            casinoTableOutcomes = if (isFair) emptyMap() else _adminConfig.value.casinoTableOutcomes,

            // Extended 26 Games
            hotCricketOutcomeMode = mode, hotCricketPlayerWins = wins,
            trainXOutcomeMode = mode, trainXPlayerWins = wins,
            tornadoRouletteOutcomeMode = mode, tornadoRoulettePlayerWins = wins,
            carXOutcomeMode = mode, carXPlayerWins = wins,
            bichoOutcomeMode = mode, bichoPlayerWins = wins,
            rollxSmartOutcomeMode = mode, rollxSmartPlayerWins = wins,
            tripleChanceOutcomeMode = mode, tripleChancePlayerWins = wins,
            miniRouletteOutcomeMode = mode, miniRoulettePlayerWins = wins,
            fishPrawnCrabOutcomeMode = mode, fishPrawnCrabPlayerWins = wins,
            pokerRouletteOutcomeMode = mode, pokerRoulettePlayerWins = wins,
            blackjackOutcomeMode = mode, blackjackPlayerWins = wins,
            texasPokerOutcomeMode = mode, texasPokerPlayerWins = wins,
            crashDuelXOutcomeMode = mode, crashDuelXPlayerWins = wins,
            royalRummyOutcomeMode = mode, royalRummyPlayerWins = wins,
            poolChampsOutcomeMode = mode, poolChampsPlayerWins = wins,
            snakesNumbersOutcomeMode = mode, snakesNumbersPlayerWins = wins,
            bingoSkillOutcomeMode = mode, bingoSkillPlayerWins = wins,
            carromOutcomeMode = mode, carromPlayerWins = wins,
            fruitDartOutcomeMode = mode, fruitDartPlayerWins = wins,
            speedChessOutcomeMode = mode, speedChessPlayerWins = wins,
            fruitChopOutcomeMode = mode, fruitChopPlayerWins = wins,
            blockPuzzleOutcomeMode = mode, blockPuzzlePlayerWins = wins,
            surferSharkOutcomeMode = mode, surferSharkPlayerWins = wins,
            lotteryClub91Suite = _adminConfig.value.lotteryClub91Suite.copy(
                dragonGemsOutcomeMode = mode, dragonGemsPlayerWins = wins,
                vortexOutcomeMode = mode, vortexPlayerWins = wins,
                k3OutcomeMode = mode, k3PlayerWins = wins,
                fiveDOutcomeMode = mode, fiveDPlayerWins = wins,
                trxWinOutcomeMode = mode, trxWinPlayerWins = wins,
                motoRacingOutcomeMode = mode, motoRacingPlayerWins = wins,
                limbo91OutcomeMode = mode, limbo91PlayerWins = wins,
                plinko91OutcomeMode = mode, plinko91PlayerWins = wins,
                dice91OutcomeMode = mode, dice91PlayerWins = wins
            ),
            damanSuite = _adminConfig.value.damanSuite.copy(
                damanHiLoOutcomeMode = mode, damanHiLoPlayerWins = wins,
                damanGoalOutcomeMode = mode, damanGoalPlayerWins = wins,
                damanTowerOutcomeMode = mode, damanTowerPlayerWins = wins,
                damanFishingOutcomeMode = mode, damanFishingPlayerWins = wins,
                damanKenoOutcomeMode = mode, damanKenoPlayerWins = wins,
                daman7UpDownOutcomeMode = mode, daman7UpDownPlayerWins = wins,
                damanJhandiMundaOutcomeMode = mode, damanJhandiMundaPlayerWins = wins,
                damanCoinFlipOutcomeMode = mode, damanCoinFlipPlayerWins = wins
            ),
            winfixSuite = _adminConfig.value.winfixSuite.copy(
                winfixExchangeOutcomeMode = mode, winfixExchangePlayerWins = wins,
                winfixAaaOutcomeMode = mode, winfixAaaPlayerWins = wins,
                winfix32CardsOutcomeMode = mode, winfix32CardsPlayerWins = wins,
                winfixTp2020OutcomeMode = mode, winfixTp2020PlayerWins = wins,
                winfixAndarBaharOutcomeMode = mode, winfixAndarBaharPlayerWins = wins,
                winfixLucky7OutcomeMode = mode, winfixLucky7PlayerWins = wins,
                winfixWorliMatkaOutcomeMode = mode, winfixWorliMatkaPlayerWins = wins,
                winfixBaccaratOutcomeMode = mode, winfixBaccaratPlayerWins = wins
            )
        )

        if (isHouse) {
            forceCrashTriggered = true
            currentTargetCrashMultiplier = 1.10
        } else if (wins) {
            forceCrashTriggered = false
            currentTargetCrashMultiplier = 18.0
            aviator3Crash1HighCounter = patCount
            _aviator3Crash1HighStep.value = patCount + 1
        } else {
            forceCrashTriggered = false
            currentTargetCrashMultiplier = 2.10
        }

        syncAdminConfigToCloud()
        logAudit("ALL_46_GAMES_CTRL", "Admin", "Bulk applied mode $mode across all 46 games")
    }

    /**
     * Builds an AdminConfig snapshot for ALL non-Aviator games while leaving every single Aviator field untouched.
     * masterMode: "YES", "NO", or "RANDOM_STEALTH"
     * perRoundMode: "PLAYER_WIN", "HOUSE_WIN", or "RANDOM_STEALTH"
     */
    private fun buildNonAviatorGamesUpdatedConfig(
        base: AdminConfig,
        masterMode: String,
        perRoundMode: String
    ): AdminConfig {
        val wins = perRoundMode == "PLAYER_WIN"
        val stdOutcome = if (wins) "PLAYER_WIN" else "HOUSE_WIN"
        val carAndFiftyOutcome = when (perRoundMode) {
            "PLAYER_WIN" -> "PLAYER_WIN"
            "RANDOM_STEALTH" -> "RANDOM_STEALTH"
            else -> "HOUSE_WIN"
        }
        return base.copy(
            nonAviatorMasterMode = masterMode,

            // Core Games (Aviator fields completely preserved)
            colorParityOutcomeMode = stdOutcome,
            colorParityPlayerWins = wins,
            colorPredictionOverride = null,
            colorPredictionNumberOverride = null,

            bigSmallOutcomeMode = stdOutcome,
            bigSmallPlayerWins = wins,
            bigSmallOverride = null,
            bigSmallNumberOverride = null,

            spinOutcomeMode = stdOutcome,
            spinPlayerWins = wins,

            teenPattiPlayerWins = wins,
            teenPattiMode = if (wins) TeenPattiRigMode.PLAYER_WIN else TeenPattiRigMode.HOUSE_WIN,

            dragonTigerOutcomeMode = stdOutcome,
            dragonTigerPlayerWins = wins,
            dragonTigerOverride = null,

            carRacingOutcomeMode = carAndFiftyOutcome,
            carRacingPlayerWins = wins,
            carRacingOverride = null,
            carRacingForcedCrash = null,

            cricketOutcomeMode = stdOutcome,
            cricketPlayerWins = wins,
            cricketBallOverride = null,

            ludoPlayerWins = wins,
            ludoRigMode = if (wins) LudoRigMode.PLAYER_WIN else LudoRigMode.BOT_WIN,
            ludoDiceOverride = null,

            // 9 Original Games
            fruitsPlayerWins = wins,
            fruitsOutcomeMode = if (wins) "JACKPOT_777" else "FORCE_LOSS",

            eaglePlayerWins = wins,
            eagleRigMode = if (wins) "HIGH_FLY" else "EARLY_CRASH",
            eagleCrashTarget = if (wins) 15.0 else 1.10,

            chickenRoadOutcomeMode = stdOutcome,
            chickenRoadPlayerWins = wins,
            chickenSafeLanes = if (wins) 5 else 1,

            minesPlayerWins = wins,
            minesRigMode = if (wins) "ALWAYS_WIN" else "EARLY_BOMB",

            balloonOutcomeMode = stdOutcome,
            balloonPlayerWins = wins,
            balloonPopTarget = if (wins) 12.0 else 1.10,

            fortuneCatchOutcomeMode = stdOutcome,
            fortuneCatchPlayerWins = wins,
            fortuneCatchMultiplier = if (wins) 10.0 else 0.0,

            rollxSpinOutcomeMode = stdOutcome,
            rollxSpinPlayerWins = wins,
            rollxSpinWinningSector = if (wins) 6 else 7,

            multiHot5PlayerWins = wins,
            multiHot5Mode = if (wins) "WIN_ALL_5" else "FORCE_LOSS",

            mineIslandOutcomeMode = stdOutcome,
            mineIslandPlayerWins = wins,
            mineIslandSafeIslands = if (wins) 10 else 1,

            liveCasinoOutcomeMode = stdOutcome,
            liveCasinoPlayerWins = wins,
            casinoTableOutcomes = emptyMap(),

            // Extended 26 Games
            hotCricketOutcomeMode = stdOutcome, hotCricketPlayerWins = wins,
            trainXOutcomeMode = stdOutcome, trainXPlayerWins = wins,
            tornadoRouletteOutcomeMode = stdOutcome, tornadoRoulettePlayerWins = wins, tornadoRouletteForcedNumber = -1,
            carXOutcomeMode = stdOutcome, carXPlayerWins = wins,
            bichoOutcomeMode = stdOutcome, bichoPlayerWins = wins, bichoForcedAnimal = 0,
            rollxSmartOutcomeMode = stdOutcome, rollxSmartPlayerWins = wins,
            tripleChanceOutcomeMode = stdOutcome, tripleChancePlayerWins = wins, tripleChanceForcedCode = "",
            miniRouletteOutcomeMode = stdOutcome, miniRoulettePlayerWins = wins, miniRouletteForcedNumber = 0,
            fishPrawnCrabOutcomeMode = stdOutcome, fishPrawnCrabPlayerWins = wins,
            pokerRouletteOutcomeMode = stdOutcome, pokerRoulettePlayerWins = wins,
            blackjackOutcomeMode = stdOutcome, blackjackPlayerWins = wins,
            texasPokerOutcomeMode = stdOutcome, texasPokerPlayerWins = wins,
            crashDuelXOutcomeMode = stdOutcome, crashDuelXPlayerWins = wins,
            royalRummyOutcomeMode = stdOutcome, royalRummyPlayerWins = wins,
            poolChampsOutcomeMode = stdOutcome, poolChampsPlayerWins = wins,
            snakesNumbersOutcomeMode = stdOutcome, snakesNumbersPlayerWins = wins,
            bingoSkillOutcomeMode = stdOutcome, bingoSkillPlayerWins = wins,
            carromOutcomeMode = stdOutcome, carromPlayerWins = wins,
            fruitDartOutcomeMode = stdOutcome, fruitDartPlayerWins = wins,
            speedChessOutcomeMode = stdOutcome, speedChessPlayerWins = wins,
            fruitChopOutcomeMode = stdOutcome, fruitChopPlayerWins = wins,
            blockPuzzleOutcomeMode = stdOutcome, blockPuzzlePlayerWins = wins,
            surferSharkOutcomeMode = stdOutcome, surferSharkPlayerWins = wins,

            // 91 Club Suite
            lotteryClub91Suite = base.lotteryClub91Suite.copy(
                dragonGemsOutcomeMode = stdOutcome, dragonGemsPlayerWins = wins,
                vortexOutcomeMode = stdOutcome, vortexPlayerWins = wins,
                k3OutcomeMode = stdOutcome, k3PlayerWins = wins,
                fiveDOutcomeMode = stdOutcome, fiveDPlayerWins = wins,
                trxWinOutcomeMode = stdOutcome, trxWinPlayerWins = wins,
                motoRacingOutcomeMode = stdOutcome, motoRacingPlayerWins = wins,
                limbo91OutcomeMode = stdOutcome, limbo91PlayerWins = wins,
                plinko91OutcomeMode = stdOutcome, plinko91PlayerWins = wins,
                dice91OutcomeMode = stdOutcome, dice91PlayerWins = wins
            ),

            // Daman Suite
            damanSuite = base.damanSuite.copy(
                damanHiLoOutcomeMode = stdOutcome, damanHiLoPlayerWins = wins,
                damanGoalOutcomeMode = stdOutcome, damanGoalPlayerWins = wins,
                damanTowerOutcomeMode = stdOutcome, damanTowerPlayerWins = wins,
                damanFishingOutcomeMode = stdOutcome, damanFishingPlayerWins = wins,
                damanKenoOutcomeMode = stdOutcome, damanKenoPlayerWins = wins,
                daman7UpDownOutcomeMode = stdOutcome, daman7UpDownPlayerWins = wins,
                damanJhandiMundaOutcomeMode = stdOutcome, damanJhandiMundaPlayerWins = wins,
                damanCoinFlipOutcomeMode = stdOutcome, damanCoinFlipPlayerWins = wins
            ),

            // Winfix Suite
            winfixSuite = base.winfixSuite.copy(
                winfixExchangeOutcomeMode = stdOutcome, winfixExchangePlayerWins = wins,
                winfixAaaOutcomeMode = stdOutcome, winfixAaaPlayerWins = wins,
                winfix32CardsOutcomeMode = stdOutcome, winfix32CardsPlayerWins = wins,
                winfixTp2020OutcomeMode = stdOutcome, winfixTp2020PlayerWins = wins,
                winfixAndarBaharOutcomeMode = stdOutcome, winfixAndarBaharPlayerWins = wins,
                winfixLucky7OutcomeMode = stdOutcome, winfixLucky7PlayerWins = wins,
                winfixWorliMatkaOutcomeMode = stdOutcome, winfixWorliMatkaPlayerWins = wins,
                winfixBaccaratOutcomeMode = stdOutcome, winfixBaccaratPlayerWins = wins
            ),

            // 50 New Games Arena
            fiftyGamesOutcomeMode = carAndFiftyOutcome
        )
    }

    /**
     * Single Master Control for ALL games EXCEPT Aviator:
     * 1. "YES" -> Player wins across every non-Aviator game.
     * 2. "NO" -> House wins / Player loses across every non-Aviator game.
     * 3. "RANDOM_STEALTH" -> Randomized natural losses & tiny low-stake bait so customer doesn't suspect rigging while losing overall.
     */
    fun setAllNonAviatorGamesControl(mode: String) {
        val normalizedMaster = when (mode.trim().uppercase()) {
            "YES", "PLAYER_WIN" -> "YES"
            "RANDOM", "RANDOM_STEALTH", "STEALTH" -> "RANDOM_STEALTH"
            else -> "NO"
        }
        val perRoundMode = when (normalizedMaster) {
            "YES" -> "PLAYER_WIN"
            "RANDOM_STEALTH" -> "RANDOM_STEALTH"
            else -> "HOUSE_WIN"
        }
        nonAviatorStealthRoundCounter = 0
        nonAviatorStealthBaitActive = false
        nonAviatorStealthNextBaitGap = Random.nextInt(5, 10)

        _adminConfig.value = buildNonAviatorGamesUpdatedConfig(
            base = _adminConfig.value,
            masterMode = normalizedMaster,
            perRoundMode = perRoundMode
        )
        syncAdminConfigToCloud()
        val label = when (normalizedMaster) {
            "YES" -> "1. YES ✅ (All Non-Aviator Games -> Player Wins, Aviator Untouched)"
            "RANDOM_STEALTH" -> "3. RANDOM STEALTH 🎲 (All Non-Aviator Games -> Stealth Loss, Aviator Untouched)"
            else -> "2. NO ❌ (All Non-Aviator Games -> Player Loses, Aviator Untouched)"
        }
        logAudit("NON_AVIATOR_MASTER_CTRL", "Admin", label)
    }

    private fun evaluateNonAviatorStealthOnBet(amount: Double, reason: String) {
        val cfg = _adminConfig.value
        if (cfg.nonAviatorMasterMode != "RANDOM_STEALTH") return
        val isAviatorBet = reason.contains("Aviator", ignoreCase = true) &&
            !reason.contains("Car Racing", ignoreCase = true)
        if (isAviatorBet) return

        // Always reset any prior single-round bait before evaluating this round
        nonAviatorStealthRoundCounter++
        val shouldAllowMicroBait = amount < 80.0 && nonAviatorStealthRoundCounter >= nonAviatorStealthNextBaitGap
        if (shouldAllowMicroBait) {
            nonAviatorStealthRoundCounter = 0
            nonAviatorStealthNextBaitGap = Random.nextInt(5, 10)
            nonAviatorStealthBaitActive = true
            _adminConfig.value = buildNonAviatorGamesUpdatedConfig(
                base = cfg,
                masterMode = "RANDOM_STEALTH",
                perRoundMode = "PLAYER_WIN"
            )
        } else {
            nonAviatorStealthBaitActive = false
            _adminConfig.value = buildNonAviatorGamesUpdatedConfig(
                base = cfg,
                masterMode = "RANDOM_STEALTH",
                perRoundMode = "RANDOM_STEALTH"
            )
        }
    }

    fun setLudoDiceOverride(dice: Int?) {
        _adminConfig.value = _adminConfig.value.copy(ludoDiceOverride = dice)
        writeAdminConfigFields(hashMapOf("ludoDiceOverride" to (dice ?: 0)))
        logAudit("LUDO_DICE", "Admin", "Forced next dice: ${dice ?: "Auto RNG"}")
    }

    fun setAviatorAutoCrashAbove(
        enabled: Boolean,
        amount: Double = _adminConfig.value.aviatorAutoCrashAboveAmount,
        targetMultiplier: Double = _adminConfig.value.aviatorAutoCrashTargetValue
    ) {
        val cleanAmount = amount.coerceAtLeast(1.0)
        val cleanTarget = round2(targetMultiplier.coerceIn(1.01, 50.0))
        val cur = _adminConfig.value
        val nextCrashMode = if (enabled && (cur.crashMode == CrashControlMode.BONUS_BOOST || cur.crashMode == CrashControlMode.RIGGED_FIXED)) {
            CrashControlMode.STANDARD_FAIR
        } else cur.crashMode
        _adminConfig.value = cur.copy(
            isAviatorAutoCrashAboveEnabled = enabled,
            aviatorAutoCrashAboveAmount = cleanAmount,
            aviatorAutoCrashTargetValue = cleanTarget,
            crashMode = nextCrashMode,
            aviatorOutcomeMode = if (enabled) "AUTO" else cur.aviatorOutcomeMode,
            autoKillPlayer = if (enabled) false else cur.autoKillPlayer
        )
        syncAdminConfigToCloud()
        logAudit("AVIATOR_AUTO_CRASH", "Admin", "Auto-crash above ₹${cleanAmount.toInt()} at ${cleanTarget}x: ${if (enabled) "ON" else "OFF"}")
    }

    fun setThreeCrashOneHighPattern(enabled: Boolean) {
        _adminConfig.value = _adminConfig.value.copy(
            isThreeCrashOneHighPatternEnabled = enabled,
            aviatorOutcomeMode = if (enabled) "AUTO" else _adminConfig.value.aviatorOutcomeMode,
            autoKillPlayer = if (enabled) false else _adminConfig.value.autoKillPlayer
        )
        syncAdminConfigToCloud()
        logAudit("AVIATOR_3CRASH_1HIGH", "Admin", "Crash Pattern (${_adminConfig.value.aviatorCrashPatternCount} Crash : 1 High) set to $enabled")
    }

    fun setAviatorCrashPatternCount(count: Int) {
        val clamped = count.coerceIn(1, 10)
        aviator3Crash1HighCounter = 0
        _aviator3Crash1HighStep.value = 1
        _adminConfig.value = _adminConfig.value.copy(
            aviatorCrashPatternCount = clamped,
            isThreeCrashOneHighPatternEnabled = true
        )
        syncAdminConfigToCloud()
        logAudit("AVIATOR_PATTERN_COUNT", "Admin", "Aviator crash chances set to $clamped Crash : 1 High")
    }

    fun triggerNextAviatorHighFlight() {
        val patCount = _adminConfig.value.aviatorCrashPatternCount.coerceIn(1, 10)
        aviator3Crash1HighCounter = patCount // Next call to (counter + 1) % (patCount + 1) will be 0 -> HIGH RUN!
        _aviator3Crash1HighStep.value = patCount + 1
        writeAdminConfigFields(
            hashMapOf("forceNextFlightHighTimestamp" to System.currentTimeMillis())
        )
        logAudit("AVIATOR_HIGH_TRIGGER", "Admin", "Next round forced to MEGA HIGH RUN (4x-18x)!")
    }

    fun joinLudoMatch(entryFee: Double, tableName: String): Result<Boolean> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login to play"))
        if (user.wallet.totalBalance < entryFee) {
            return Result.failure(Exception("Insufficient balance! Please deposit ₹${entryFee.toInt()} to play."))
        }
        deductBetAmount(entryFee, "Ludo 1v1 Entry - $tableName")
        return Result.success(true)
    }

    fun winLudoMatch(entryFee: Double, prize: Double, opponentName: String) {
        val user = _currentUser.value ?: return
        val updatedWallet = user.wallet.copy(
            winningsBalance = user.wallet.winningsBalance + prize
        )
        val updatedUser = user.copy(
            wallet = updatedWallet,
            totalWonAmount = user.totalWonAmount + prize,
            winStreak = user.winStreak + 1,
            totalGamesPlayed = user.totalGamesPlayed + 1
        )
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)

        addTransaction(
            TransactionRecord(
                id = "LUDO-WIN-${Random.nextInt(10000, 99999)}",
                userName = user.name,
                userMobile = user.mobileNumber,
                type = TransactionType.GAME_WIN,
                amount = prize,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Ludo Victory vs $opponentName",
                remarks = "Entry ₹$entryFee • Won Prize ₹$prize"
            )
        )
        playGameSound()
    }

    fun loseLudoMatch(entryFee: Double, opponentName: String) {
        val user = _currentUser.value ?: return
        val updatedUser = user.copy(
            totalGamesPlayed = user.totalGamesPlayed + 1,
            winStreak = 0
        )
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)
    }

    fun updateDepositLimits(min: Double, max: Double) {
        updateDepositAndWithdrawalLimits(min, max, _adminConfig.value.minWithdrawalAmount)
    }

    fun updateDepositAndWithdrawalLimits(minDeposit: Double, maxDeposit: Double, minWithdrawal: Double) {
        val safeMinDep = minDeposit.coerceAtLeast(10.0)
        val safeMaxDep = maxDeposit.coerceAtLeast(safeMinDep)
        val safeMinWith = minWithdrawal.coerceAtLeast(10.0)

        prefs.edit()
            .putFloat("min_deposit", safeMinDep.toFloat())
            .putFloat("max_deposit", safeMaxDep.toFloat())
            .putFloat("min_withdrawal", safeMinWith.toFloat())
            .apply()

        _adminConfig.value = _adminConfig.value.copy(
            minDepositAmount = safeMinDep,
            maxDepositAmount = safeMaxDep,
            minWithdrawalAmount = safeMinWith
        )
        writeAdminConfigFields(
            hashMapOf(
                "minDepositAmount" to safeMinDep,
                "maxDepositAmount" to safeMaxDep,
                "minWithdrawalAmount" to safeMinWith
            )
        )
        logAudit("LIMITS_UPDATE", "Admin", "Min Dep: ₹$safeMinDep, Max Dep: ₹$safeMaxDep, Min Win: ₹$safeMinWith")
    }

    private fun serializeHomeBanners(list: List<HomeBannerConfig>): String {
        val arr = JSONArray()
        list.take(6).forEachIndexed { idx, b ->
            arr.put(
                JSONObject().apply {
                    put("slot", idx + 1)
                    put("title", b.title)
                    put("subtitle", b.subtitle)
                    put("badge", b.badge)
                    put("theme", b.theme)
                    put("customImageUrl", b.customImageUrl)
                    put("targetRoute", b.targetRoute)
                    put("actionText", b.actionText)
                    put("isEnabled", b.isEnabled)
                }
            )
        }
        return arr.toString()
    }

    private fun deserializeHomeBanners(
        rawJson: String?,
        fallbackSlot1: HomeBannerConfig
    ): List<HomeBannerConfig> {
        val defaults = defaultHomeBanners().toMutableList()
        defaults[0] = fallbackSlot1.copy(slot = 1)
        if (rawJson.isNullOrBlank()) return defaults
        return try {
            val arr = JSONArray(rawJson)
            for (i in 0 until minOf(arr.length(), 6)) {
                val obj = arr.optJSONObject(i) ?: continue
                val d = defaults[i]
                defaults[i] = HomeBannerConfig(
                    slot = i + 1,
                    title = obj.optString("title", d.title).ifBlank { d.title },
                    subtitle = obj.optString("subtitle", d.subtitle),
                    badge = obj.optString("badge", d.badge),
                    theme = obj.optString("theme", d.theme).ifBlank { d.theme },
                    customImageUrl = obj.optString("customImageUrl", d.customImageUrl),
                    targetRoute = obj.optString("targetRoute", d.targetRoute).ifBlank { d.targetRoute },
                    actionText = obj.optString("actionText", d.actionText).ifBlank { d.actionText },
                    isEnabled = obj.optBoolean("isEnabled", true)
                )
            }
            defaults
        } catch (_: Exception) {
            defaults
        }
    }

    private fun parseHomeBannersFromCloud(
        rawList: List<*>?,
        fallbackSlot1: HomeBannerConfig,
        current: List<HomeBannerConfig>
    ): List<HomeBannerConfig> {
        val base = if (current.size == 6) current.toMutableList() else defaultHomeBanners().toMutableList()
        if (rawList.isNullOrEmpty()) {
            base[0] = base[0].copy(
                title = fallbackSlot1.title,
                subtitle = fallbackSlot1.subtitle,
                badge = fallbackSlot1.badge,
                theme = fallbackSlot1.theme,
                customImageUrl = fallbackSlot1.customImageUrl
            )
            return base
        }
        for (i in 0 until minOf(rawList.size, 6)) {
            val m = rawList[i] as? Map<*, *> ?: continue
            val d = base[i]
            base[i] = HomeBannerConfig(
                slot = i + 1,
                title = (m["title"] as? String)?.ifBlank { d.title } ?: d.title,
                subtitle = (m["subtitle"] as? String) ?: d.subtitle,
                badge = (m["badge"] as? String) ?: d.badge,
                theme = (m["theme"] as? String)?.ifBlank { d.theme } ?: d.theme,
                customImageUrl = (m["customImageUrl"] as? String) ?: d.customImageUrl,
                targetRoute = (m["targetRoute"] as? String)?.ifBlank { d.targetRoute } ?: d.targetRoute,
                actionText = (m["actionText"] as? String)?.ifBlank { d.actionText } ?: d.actionText,
                isEnabled = (m["isEnabled"] as? Boolean) ?: true
            )
        }
        return base
    }

    private fun homeBannersToCloudList(list: List<HomeBannerConfig>): List<Map<String, Any>> {
        val padded = (0 until 6).map { idx ->
            list.getOrNull(idx)?.copy(slot = idx + 1) ?: defaultHomeBanners()[idx]
        }
        return padded.map { b ->
            hashMapOf<String, Any>(
                "slot" to b.slot,
                "title" to b.title,
                "subtitle" to b.subtitle,
                "badge" to b.badge,
                "theme" to b.theme,
                "customImageUrl" to b.customImageUrl,
                "targetRoute" to b.targetRoute,
                "actionText" to b.actionText,
                "isEnabled" to b.isEnabled
            )
        }
    }

    fun updateAllHomeBanners(
        banners: List<HomeBannerConfig>,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val normalized = (0 until 6).map { idx ->
            val src = banners.getOrNull(idx) ?: defaultHomeBanners()[idx]
            if (src.customImageUrl.length > 180_000) {
                onResult(false, "Banner #${idx + 1} फोटो बड़ी है, कृपया छोटी या गैलरी से दोबारा चुनें।")
                return
            }
            src.copy(slot = idx + 1)
        }
        val b1 = normalized[0]
        prefs.edit()
            .putString("banner_title", b1.title)
            .putString("banner_subtitle", b1.subtitle)
            .putString("banner_badge", b1.badge)
            .putString("banner_theme", b1.theme)
            .putString("banner_custom_img", b1.customImageUrl)
            .putString("home_banners_json", serializeHomeBanners(normalized))
            .apply()

        _adminConfig.value = _adminConfig.value.copy(
            bannerTitle = b1.title,
            bannerSubtitle = b1.subtitle,
            bannerBadge = b1.badge,
            bannerTheme = b1.theme,
            bannerCustomImageUrl = b1.customImageUrl,
            homeBanners = normalized
        )
        val fs = firestore
        if (fs == null) {
            onResult(true, "सभी 6 बैनर लोकल में सेव हुए (Cloud ऑफ़लाइन)")
            logAudit("ALL_BANNERS_UPDATE", "Admin", "Updated all 6 banners locally")
            return
        }
        fs.collection("system").document("adminConfig").set(
            hashMapOf(
                "bannerTitle" to b1.title,
                "bannerSubtitle" to b1.subtitle,
                "bannerBadge" to b1.badge,
                "bannerTheme" to b1.theme,
                "bannerCustomImageUrl" to b1.customImageUrl,
                "homeBanners" to homeBannersToCloudList(normalized),
                "bannerUpdatedAt" to System.currentTimeMillis()
            ), SetOptions.merge()
        ).addOnSuccessListener {
            _isCloudConnected.value = true
            onResult(true, "✅ सभी 6 बैनर व फोटो क्लाउड पर लाइव अपडेट हो गए!")
        }.addOnFailureListener { e ->
            onResult(false, "❌ क्लाउड अपडेट विफल: ${e.localizedMessage ?: "Network/Size error"}")
        }
        logAudit("ALL_BANNERS_UPDATE", "Admin", "Updated all 6 Home Banners")
    }

    fun updateHomeBannerSlot(
        slotIndex: Int,
        banner: HomeBannerConfig,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val current = _adminConfig.value.homeBanners.let {
            if (it.size == 6) it.toMutableList() else defaultHomeBanners().toMutableList()
        }
        val safeIdx = slotIndex.coerceIn(0, 5)
        current[safeIdx] = banner.copy(slot = safeIdx + 1)
        updateAllHomeBanners(current) { ok, msg ->
            if (ok) {
                onResult(true, "✅ Banner #${safeIdx + 1} क्लाउड पर लाइव अपडेट हो गया!")
            } else {
                onResult(false, msg)
            }
        }
    }

    fun updateHomeBanner(
        title: String,
        subtitle: String,
        badge: String,
        theme: String,
        customImageUrl: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val current = _adminConfig.value.homeBanners.let {
            if (it.size == 6) it.toMutableList() else defaultHomeBanners().toMutableList()
        }
        current[0] = current[0].copy(
            slot = 1,
            title = title,
            subtitle = subtitle,
            badge = badge,
            theme = theme,
            customImageUrl = customImageUrl
        )
        updateAllHomeBanners(current, onResult)
    }

    fun adminSetReferralEnabled(enabled: Boolean) {
        _adminConfig.value = _adminConfig.value.copy(isReferralEnabled = enabled)
        writeAdminConfigFields(hashMapOf("isReferralEnabled" to enabled))
        logAudit("REFERRAL_TOGGLE", "Admin", if (enabled) "Referral & Earn ENABLED" else "Referral & Earn FAILED / DISABLED")
    }

    fun adminUpdateUserReferrals(userIdOrMobile: String, newReferralCount: Int, customEarnings: Double? = null) {
        val user = _allUsers.value.find { it.mobileNumber == userIdOrMobile || it.id == userIdOrMobile } ?: return
        val bonusPerRefer = _adminConfig.value.defaultReferralBonus
        val earnings = customEarnings ?: (newReferralCount * bonusPerRefer)
        val updated = user.copy(
            totalReferrals = newReferralCount.coerceAtLeast(0),
            referralEarnings = earnings.coerceAtLeast(0.0)
        )
        updateUserInList(updated)
        if (_currentUser.value?.mobileNumber == user.mobileNumber) {
            _currentUser.value = updated
        }
        syncUserToCloud(updated, isAdminAction = true)
        logAudit("REFERRAL_COUNT_UPDATE", "Admin", "User: ${user.name} (${user.mobileNumber}), Refer Count: $newReferralCount, Earnings: ₹$earnings")
    }

    fun adminFailUserReferral(
        userIdOrMobile: String,
        reason: String = "Refer Failed / Rejected by Admin"
    ): Result<String> {
        val user = _allUsers.value.find { it.mobileNumber == userIdOrMobile || it.id == userIdOrMobile }
            ?: return Result.failure(Exception("Player not found: $userIdOrMobile"))

        val bonusPerRefer = _adminConfig.value.defaultReferralBonus.coerceAtLeast(0.0)
        val prevReferrerKey = user.referredBy.trim()

        if (prevReferrerKey.isNotBlank() && prevReferrerKey != "FAILED") {
            val referrer = _allUsers.value.find {
                it.mobileNumber == prevReferrerKey || it.referralCode.equals(prevReferrerKey, ignoreCase = true)
            } ?: loadUserFromPrefs(prevReferrerKey)
            if (referrer != null) {
                val updatedReferrer = referrer.copy(
                    totalReferrals = (referrer.totalReferrals - 1).coerceAtLeast(0),
                    referralEarnings = (referrer.referralEarnings - bonusPerRefer).coerceAtLeast(0.0),
                    wallet = referrer.wallet.copy(
                        bonusBalance = (referrer.wallet.bonusBalance - bonusPerRefer).coerceAtLeast(0.0)
                    )
                )
                updateUserInList(updatedReferrer)
                if (_currentUser.value?.mobileNumber == updatedReferrer.mobileNumber) {
                    _currentUser.value = updatedReferrer
                }
                syncUserToCloud(updatedReferrer, isAdminAction = true)
                addTransaction(
                    TransactionRecord(
                        id = "REFFAIL-${System.currentTimeMillis() % 100000}",
                        userName = updatedReferrer.name,
                        userMobile = updatedReferrer.mobileNumber,
                        type = TransactionType.WITHDRAWAL,
                        amount = bonusPerRefer,
                        status = TransactionStatus.REJECTED,
                        paymentMethod = "Refer Failed ❌",
                        remarks = "Refer Failed (${user.name}): $reason"
                    )
                )
            }
        }

        val shouldDeductUserBonus = prevReferrerKey.isNotBlank() && prevReferrerKey != "FAILED"
        val updatedUser = user.copy(
            referredBy = "FAILED",
            totalReferrals = if (prevReferrerKey.isBlank()) 0 else user.totalReferrals,
            referralEarnings = if (prevReferrerKey.isBlank()) 0.0 else user.referralEarnings,
            wallet = user.wallet.copy(
                bonusBalance = if (shouldDeductUserBonus) {
                    (user.wallet.bonusBalance - bonusPerRefer).coerceAtLeast(0.0)
                } else {
                    user.wallet.bonusBalance
                }
            )
        )
        updateUserInList(updatedUser)
        if (_currentUser.value?.mobileNumber == updatedUser.mobileNumber) {
            _currentUser.value = updatedUser
        }
        syncUserToCloud(updatedUser, isAdminAction = true)
        addTransaction(
            TransactionRecord(
                id = "REFFAILU-${System.currentTimeMillis() % 100000}",
                userName = updatedUser.name,
                userMobile = updatedUser.mobileNumber,
                type = TransactionType.WITHDRAWAL,
                amount = if (shouldDeductUserBonus) bonusPerRefer else 0.0,
                status = TransactionStatus.REJECTED,
                paymentMethod = "Refer Failed ❌",
                remarks = reason
            )
        )
        logAudit(
            "REFER_FAILED",
            updatedUser.mobileNumber,
            "Refer marked FAILED by Admin for ${updatedUser.name} (Prev Referrer: ${prevReferrerKey.ifBlank { "None" }}). Reason: $reason"
        )
        return Result.success("❌ ${updatedUser.name} ka Refer Fail kar diya gaya!")
    }

    fun setTeenPattiMode(mode: TeenPattiRigMode) {
        _adminConfig.value = _adminConfig.value.copy(
            teenPattiMode = mode,
            teenPattiPlayerWins = (mode == TeenPattiRigMode.PLAYER_WIN)
        )
        writeAdminConfigFields(
            hashMapOf(
                "teenPattiMode" to mode.name,
                "teenPattiPlayerWins" to (mode == TeenPattiRigMode.PLAYER_WIN)
            )
        )
        logAudit("TEEN_PATTI_RIG", "Admin", "Mode: ${mode.name}")
    }

    fun setDragonTigerOverride(choice: DragonTigerChoice?) {
        val nextMode = if (choice == null) "FAIR" else _adminConfig.value.dragonTigerOutcomeMode
        _adminConfig.value = _adminConfig.value.copy(
            dragonTigerOverride = choice,
            dragonTigerOutcomeMode = nextMode
        )
        writeAdminConfigFields(
            hashMapOf(
                "dragonTigerOverride" to (choice?.name ?: ""),
                "dragonTigerOutcomeMode" to nextMode
            )
        )
        logAudit("DRAGON_TIGER_RIG", "Admin", "Override: ${choice?.name ?: "FAIR"}")
    }

    fun setCarRacingOverride(brand: CarBrand?) {
        val nextMode = if (brand == null) "FAIR" else _adminConfig.value.carRacingOutcomeMode
        _adminConfig.value = _adminConfig.value.copy(
            carRacingOverride = brand,
            carRacingOutcomeMode = nextMode
        )
        writeAdminConfigFields(
            hashMapOf(
                "carRacingOverride" to (brand?.name ?: ""),
                "carRacingOutcomeMode" to nextMode
            )
        )
        logAudit("CAR_RACING_RIG", "Admin", "Winner: ${brand?.brandName ?: "FAIR"}")
    }

    fun setCricketBallOverride(outcome: CricketBallOutcome?) {
        val nextMode = if (outcome == null) "FAIR" else _adminConfig.value.cricketOutcomeMode
        _adminConfig.value = _adminConfig.value.copy(
            cricketBallOverride = outcome,
            cricketOutcomeMode = nextMode
        )
        writeAdminConfigFields(
            hashMapOf(
                "cricketBallOverride" to (outcome?.name ?: ""),
                "cricketOutcomeMode" to nextMode
            )
        )
        logAudit("CRICKET_RIG", "Admin", "Ball: ${outcome?.label ?: "FAIR"}")
    }

    // =========================================================================
    // ADMIN-CONTROLLED CRICKET MATCH & MARKET BETTING SYSTEM
    // =========================================================================

    private fun persistCricketMatches(matches: List<AdminCricketMatch>) {
        val serialized = AdminCricketMatchCodec.serialize(matches)
        _adminConfig.value = _adminConfig.value.copy(cricketMatches = matches)
        prefs.edit().putString("cricket_matches_json", serialized).apply()
        writeAdminConfigFields(hashMapOf("cricketMatchesJson" to serialized))
    }

    fun adminUpsertCricketMatch(match: AdminCricketMatch) {
        val existing = _adminConfig.value.cricketMatches
        val cleanMatch = match.copy(updatedAtMs = System.currentTimeMillis())
        val updated = if (existing.any { it.id == cleanMatch.id }) {
            existing.map { if (it.id == cleanMatch.id) cleanMatch else it }
        } else {
            listOf(cleanMatch) + existing
        }
        persistCricketMatches(updated)
        logAudit("CRICKET_MATCH_SAVE", "Admin", "Saved match ${cleanMatch.teamA} vs ${cleanMatch.teamB} (${cleanMatch.markets.size} options)")
    }

    fun adminUpdateCricketMatchStatus(matchId: String, status: String) {
        val updated = _adminConfig.value.cricketMatches.map { m ->
            if (m.id == matchId) m.copy(status = status, updatedAtMs = System.currentTimeMillis()) else m
        }
        persistCricketMatches(updated)
        logAudit("CRICKET_MATCH_STATUS", "Admin", "Match $matchId status -> $status")
    }

    fun adminToggleCricketMarketSuspended(matchId: String, marketId: String, suspended: Boolean) {
        val updated = _adminConfig.value.cricketMatches.map { m ->
            if (m.id == matchId) {
                m.copy(
                    markets = m.markets.map { opt ->
                        if (opt.id == marketId) opt.copy(isSuspended = suspended) else opt
                    },
                    updatedAtMs = System.currentTimeMillis()
                )
            } else m
        }
        persistCricketMatches(updated)
    }

    fun adminDeleteCricketMatch(matchId: String) {
        val updated = _adminConfig.value.cricketMatches.filterNot { it.id == matchId }
        persistCricketMatches(updated)
        logAudit("CRICKET_MATCH_DELETE", "Admin", "Deleted cricket match $matchId")
    }

    fun adminSettleCricketMatch(matchId: String, winningMarketId: String): Int {
        val match = _adminConfig.value.cricketMatches.find { it.id == matchId } ?: return 0
        val winOpt = match.markets.find { it.id == winningMarketId } ?: return 0
        val updatedMatches = _adminConfig.value.cricketMatches.map { m ->
            if (m.id == matchId) {
                m.copy(
                    status = "SETTLED",
                    winningMarketId = winOpt.id,
                    winningMarketLabel = winOpt.label,
                    updatedAtMs = System.currentTimeMillis()
                )
            } else m
        }
        persistCricketMatches(updatedMatches)

        var settledCount = 0
        val updatedBets = _cricketMatchBets.value.map { bet ->
            if (bet.matchId == matchId && bet.status == "OPEN") {
                settledCount++
                if (bet.marketId == winOpt.id) {
                    val payout = round2(bet.amount * bet.odds)
                    adminAdjustBalance(
                        userIdOrMobile = bet.userMobile,
                        amount = payout,
                        isAdd = true,
                        walletType = "WINNINGS",
                        remark = "Cricket Win: ${match.teamA} vs ${match.teamB} (${winOpt.label})"
                    )
                    firestore?.collection("aviatorBets")?.document(bet.betId)?.update(
                        mapOf("status" to "WON", "payout" to payout)
                    )
                    bet.copy(status = "WON", payout = payout)
                } else {
                    firestore?.collection("aviatorBets")?.document(bet.betId)?.update(
                        mapOf("status" to "LOST", "payout" to 0.0)
                    )
                    bet.copy(status = "LOST", payout = 0.0)
                }
            } else bet
        }
        _cricketMatchBets.value = updatedBets
        logAudit("CRICKET_MATCH_SETTLE", "Admin", "Settled ${match.teamA} vs ${match.teamB} • Winner: ${winOpt.label} ($settledCount bets)")
        return settledCount
    }

    fun adminRefundCricketMatch(matchId: String): Int {
        val match = _adminConfig.value.cricketMatches.find { it.id == matchId } ?: return 0
        val updatedMatches = _adminConfig.value.cricketMatches.map { m ->
            if (m.id == matchId) {
                m.copy(
                    status = "SETTLED",
                    winningMarketId = "REFUNDED",
                    winningMarketLabel = "CANCELLED • REFUNDED",
                    updatedAtMs = System.currentTimeMillis()
                )
            } else m
        }
        persistCricketMatches(updatedMatches)

        var refundedCount = 0
        val updatedBets = _cricketMatchBets.value.map { bet ->
            if (bet.matchId == matchId && bet.status == "OPEN") {
                refundedCount++
                adminAdjustBalance(
                    userIdOrMobile = bet.userMobile,
                    amount = bet.amount,
                    isAdd = true,
                    walletType = "DEPOSIT",
                    remark = "Cricket Match Refund: ${match.teamA} vs ${match.teamB}"
                )
                firestore?.collection("aviatorBets")?.document(bet.betId)?.update(
                    mapOf("status" to "REFUNDED", "payout" to bet.amount)
                )
                bet.copy(status = "REFUNDED", payout = bet.amount)
            } else bet
        }
        _cricketMatchBets.value = updatedBets
        logAudit("CRICKET_MATCH_REFUND", "Admin", "Refunded ${match.teamA} vs ${match.teamB} ($refundedCount bets)")
        return refundedCount
    }

    fun placeCricketMatchBet(matchId: String, marketId: String, stake: Double): Result<CricketMatchBetRecord> {
        val user = _currentUser.value ?: return Result.failure(Exception("Pehle login karein"))
        if (!_adminConfig.value.isCricketBettingEnabled) {
            return Result.failure(Exception("Cricket Betting abhi band hai"))
        }
        val cleanStake = round2(stake)
        if (cleanStake < 10.0) {
            return Result.failure(Exception("Minimum bet ₹10 hai"))
        }
        val match = _adminConfig.value.cricketMatches.find { it.id == matchId }
            ?: return Result.failure(Exception("Match nahi mila"))
        if (match.status != "OPEN") {
            return Result.failure(Exception("Is match ki betting abhi ${match.status} hai"))
        }
        val market = match.markets.find { it.id == marketId }
            ?: return Result.failure(Exception("Betting option nahi mila"))
        if (market.isSuspended) {
            return Result.failure(Exception("Yeh option abhi suspend/locked hai"))
        }
        val matchTitle = "${match.teamA} vs ${match.teamB}"
        if (!deductBetAmount(cleanStake, "Cricket Match Bet: $matchTitle (${market.label})", recordLiveBet = false)) {
            return Result.failure(Exception("Insufficient balance! Wallet recharge karein"))
        }

        val now = System.currentTimeMillis()
        val updatedUser = (_currentUser.value ?: user).copy(
            lastBetAtMs = now,
            lastActiveAtMs = now,
            isInBackground = false
        )
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        _activeFlightUserLastBetAtMs.value = now

        val potentialWin = round2(cleanStake * market.odds)
        val betRecord = CricketMatchBetRecord(
            betId = "CRIC_M_${now}_${user.id.takeLast(4)}",
            matchId = match.id,
            matchTitle = matchTitle,
            marketId = market.id,
            marketLabel = market.label,
            odds = market.odds,
            amount = cleanStake,
            potentialWin = potentialWin,
            userId = user.id,
            userName = user.name,
            userMobile = user.mobileNumber,
            status = "OPEN",
            payout = 0.0,
            timestamp = now
        )
        _cricketMatchBets.value = (listOf(betRecord) + _cricketMatchBets.value).take(100)

        val cloudDoc = hashMapOf<String, Any>(
            "betId" to betRecord.betId,
            "isCricketMatchBet" to true,
            "matchId" to betRecord.matchId,
            "matchTitle" to betRecord.matchTitle,
            "marketId" to betRecord.marketId,
            "marketLabel" to betRecord.marketLabel,
            "odds" to betRecord.odds,
            "amount" to betRecord.amount,
            "potentialWin" to betRecord.potentialWin,
            "userId" to betRecord.userId,
            "userName" to betRecord.userName,
            "userMobile" to betRecord.userMobile,
            "status" to "OPEN",
            "payout" to 0.0,
            "isRealPlayer" to true,
            "gameName" to "🏏 $matchTitle",
            "betDetails" to "${betRecord.marketLabel} @ ${betRecord.odds}x",
            "userWalletMrp" to updatedUser.wallet.totalBalance,
            "timestamp" to now
        )
        firestore?.collection("aviatorBets")?.document(betRecord.betId)?.set(cloudDoc)
        return Result.success(betRecord)
    }

    fun getAvailableUpiIds(cfg: AdminConfig = _adminConfig.value): List<String> {
        return listOf(cfg.merchantUpiId, cfg.merchantUpiId2, cfg.merchantUpiId3)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    fun getNextRotatingUpiId(advance: Boolean = true): Pair<String, Int> {
        val cfg = _adminConfig.value
        val active = getAvailableUpiIds(cfg)
        if (active.isEmpty()) return "abhi12015@fam" to 1
        if (!cfg.isAutoRotateUpiEnabled || active.size == 1) {
            return active.first() to 1
        }
        val prevIdx = prefs.getInt("deposit_upi_rotate_idx", -1)
        val nextIdx = if (advance) (prevIdx + 1) % active.size else prevIdx.coerceIn(0, active.lastIndex)
        if (advance) {
            prefs.edit().putInt("deposit_upi_rotate_idx", nextIdx).apply()
        }
        return active[nextIdx] to (nextIdx + 1)
    }

    fun updateThreeMerchantUpiIds(
        upi1: String,
        upi2: String,
        upi3: String,
        autoRotate: Boolean,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val c1 = upi1.trim()
        val c2 = upi2.trim()
        val c3 = upi3.trim()
        val primary = c1.ifBlank { c2.ifBlank { c3 } }
        if (primary.isBlank() || !primary.contains("@")) {
            onResult(false, "कृपया सही UPI ID डालें (जैसे abhi12015@fam)")
            return
        }
        prefs.edit()
            .putString("merchant_upi", primary)
            .putString("merchant_upi_2", c2)
            .putString("merchant_upi_3", c3)
            .putBoolean("auto_rotate_upi_enabled", autoRotate)
            .putInt("deposit_upi_rotate_idx", 0)
            .putInt("upi_default_migrated_v2", 3)
            .putBoolean("removed_8416823705_upi", true)
            .apply()
        _adminConfig.value = _adminConfig.value.copy(
            merchantUpiId = primary,
            merchantUpiId2 = c2,
            merchantUpiId3 = c3,
            isAutoRotateUpiEnabled = autoRotate
        )
        val activeCount = getAvailableUpiIds(_adminConfig.value).size
        if (firestore == null) {
            onResult(true, "✅ $activeCount UPI ID ($primary) लोकल में सेव हुई। दूसरे फोन पर भेजने के लिए Firebase Cloud वाला APK यूज़ करें।")
            return
        }
        val responded = java.util.concurrent.atomic.AtomicBoolean(false)
        scope.launch(Dispatchers.Main) {
            delay(3500L)
            if (responded.compareAndSet(false, true)) {
                onResult(true, "✅ $activeCount UPI Gateways ($primary) सेव हुए (Cloud sync कतार में)")
            }
        }
        writeAdminConfigFields(
            hashMapOf(
                "merchantUpiId" to primary,
                "merchantUpiId2" to c2,
                "merchantUpiId3" to c3,
                "isAutoRotateUpiEnabled" to autoRotate
            )
        ) { ok, err ->
            if (responded.compareAndSet(false, true)) {
                if (ok) {
                    onResult(true, "✅ $activeCount UPI Gateways ($primary) लाइव अपडेट हो गए!")
                } else {
                    onResult(false, "❌ लोकल में सेव हुआ ($primary), पर Cloud error: ${err ?: "Network error"}")
                }
            }
        }
        logAudit("UPI_3_GATEWAY_UPDATE", "Admin", "Active UPIs: $activeCount, AutoRotate: $autoRotate, Primary: $primary")
    }

    fun updateMerchantUpiId(newUpi: String) {
        val cleanUpi = newUpi.trim()
        if (cleanUpi.isNotBlank() && cleanUpi.contains("@")) {
            prefs.edit()
                .putString("merchant_upi", cleanUpi)
                .putInt("deposit_upi_rotate_idx", 0)
                .putInt("upi_default_migrated_v2", 3)
                .putBoolean("removed_8416823705_upi", true)
                .apply()
            _adminConfig.value = _adminConfig.value.copy(merchantUpiId = cleanUpi)
            writeAdminConfigFields(hashMapOf("merchantUpiId" to cleanUpi))
            logAudit("UPI_CHANGE", "Admin", "Updated deposit UPI to $cleanUpi")
        }
    }

    // =========================================================================
    // GMAIL DEPOSIT & WITHDRAWAL ALERTS SYSTEM
    // =========================================================================

    fun isAutoOpenGmailAppEnabled(): Boolean = prefs.getBoolean("auto_open_gmail_app", false)

    fun setAutoOpenGmailAppEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("auto_open_gmail_app", enabled).apply()
    }

    fun isSilentAutoGmailConfigured(): Boolean {
        val cfg = _adminConfig.value
        val hasProxy = SecurityCryptoHelper.isSafeHttpsUrl(cfg.otpBackendProxyUrl.trim())
        val hasWebhook = SecurityCryptoHelper.isSafeHttpsUrl(cfg.gmailWebhookUrl.trim())
        val fallbackSender = cfg.adminAlertGmail.trim().ifBlank { DEFAULT_ADMIN_ALERT_GMAIL }
        val hasEmailApi = getEmailApiKey().isNotBlank() &&
            GmailAlertSender.isValidEmail(cfg.emailApiSenderEmail.trim().ifBlank { fallbackSender })
        val hasSmtp = getGmailSmtpAppPassword().isNotBlank() &&
            GmailAlertSender.isValidEmail(cfg.gmailSmtpEmail.trim().ifBlank { fallbackSender })
        return hasProxy || hasWebhook || hasEmailApi || hasSmtp
    }

    fun updateOtpBackendProxyUrl(
        proxyUrl: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val cleanUrl = proxyUrl.trim().trimEnd('/')
        if (cleanUrl.isNotBlank() && !SecurityCryptoHelper.isSafeHttpsUrl(cleanUrl)) {
            onResult(false, "Security Error: Sirf valid public https:// URL allowed hai (http, localhost ya private IP blocked hain)")
            return
        }
        prefs.edit().putString("otp_backend_proxy_url", cleanUrl).apply()
        _adminConfig.value = _adminConfig.value.copy(otpBackendProxyUrl = cleanUrl)

        val fs = firestore
        if (fs == null) {
            onResult(true, "✅ Secure OTP Backend URL locally saved!")
            return
        }
        fs.collection("system").document("adminConfig").set(
            hashMapOf("otpBackendProxyUrl" to cleanUrl),
            SetOptions.merge()
        ).addOnSuccessListener {
            onResult(
                true,
                if (cleanUrl.isBlank()) "✅ Backend Proxy URL cleared"
                else "✅ Secure OTP Backend URL saved & synced to cloud!"
            )
        }.addOnFailureListener { e ->
            onResult(false, "Saved locally, cloud sync error: ${e.localizedMessage}")
        }
        logAudit("OTP_BACKEND_PROXY_UPDATE", "Admin", "Proxy=${cleanUrl.ifBlank { "Cleared" }}")
    }

    fun updateUserName(newName: String): Result<User> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val cleanName = newName.trim()
        if (cleanName.length < 2) {
            return Result.failure(Exception("Kripya kam se kam 2 akshar ka sahi naam dalein"))
        }
        val updated = user.copy(name = sanitizeUserName(cleanName))
        _currentUser.value = updated
        updateUserInList(updated)
        saveUserLocal(updated)
        syncUserToCloud(updated)
        logAudit("USER_NAME_UPDATE", user.mobileNumber, "Updated account display name to ${updated.name}")
        return Result.success(updated)
    }

    fun updateUserEmailPreferences(email: String, alertsEnabled: Boolean): Result<User> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val cleanEmail = email.trim()
        if (cleanEmail.isNotBlank() && !GmailAlertSender.isValidEmail(cleanEmail)) {
            return Result.failure(Exception("Kripya sahi Gmail ID dalein (e.g. name@gmail.com)"))
        }
        val updated = user.copy(email = cleanEmail, emailAlertsEnabled = alertsEnabled)
        _currentUser.value = updated
        updateUserInList(updated)
        saveUserLocal(updated)
        syncUserToCloud(updated)
        logAudit("GMAIL_PREF_UPDATE", user.mobileNumber, "Gmail: ${cleanEmail.ifBlank { "Cleared" }}, Alerts: $alertsEnabled")
        return Result.success(updated)
    }

    fun updateGmailAlertSettings(
        isEnabled: Boolean,
        adminGmail: String,
        sendToPlayer: Boolean,
        sendToAdmin: Boolean,
        webhookUrl: String,
        isGmailOtpEnabled: Boolean = _adminConfig.value.isGmailOtpEnabled,
        requireGmailOtpOnLogin: Boolean = _adminConfig.value.requireGmailOtpOnLogin,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val cleanAdmin = adminGmail.trim()
        val cleanWebhook = webhookUrl.trim()

        if (cleanAdmin.isNotBlank() && !GmailAlertSender.isValidEmail(cleanAdmin)) {
            onResult(false, "Admin Gmail ID sahi format me dalein (e.g. name@gmail.com)")
            return
        }
        if (cleanWebhook.isNotBlank() && !SecurityCryptoHelper.isSafeHttpsUrl(cleanWebhook)) {
            onResult(false, "Security Error: Webhook ke liye sirf valid public https:// URL allowed hai")
            return
        }
        if (cleanWebhook.isNotBlank()) {
            SecureOtpProxyClient.validateAppsScriptExecUrl(cleanWebhook)?.let { badUrlMsg ->
                onResult(false, badUrlMsg)
                return
            }
        }

        prefs.edit()
            .putBoolean("gmail_alert_enabled", isEnabled)
            .putBoolean("gmail_otp_enabled", isGmailOtpEnabled)
            .putBoolean("gmail_otp_req_login", requireGmailOtpOnLogin)
            .putString("admin_alert_gmail", cleanAdmin)
            .putBoolean("gmail_send_player", sendToPlayer)
            .putBoolean("gmail_send_admin", sendToAdmin)
            .putString("gmail_webhook_url", cleanWebhook)
            .apply()

        _adminConfig.value = _adminConfig.value.copy(
            isGmailAlertEnabled = isEnabled,
            isGmailOtpEnabled = isGmailOtpEnabled,
            requireGmailOtpOnLogin = requireGmailOtpOnLogin,
            adminAlertGmail = cleanAdmin,
            sendGmailToPlayer = sendToPlayer,
            sendGmailToAdmin = sendToAdmin,
            gmailWebhookUrl = cleanWebhook
        )

        val fs = firestore
        if (fs == null) {
            onResult(true, "✅ Gmail Alert & OTP Settings locally saved!")
            return
        }

        writeAdminConfigFields(
            hashMapOf(
                "isGmailAlertEnabled" to isEnabled,
                "isGmailOtpEnabled" to isGmailOtpEnabled,
                "requireGmailOtpOnLogin" to requireGmailOtpOnLogin,
                "adminAlertGmail" to cleanAdmin,
                "sendGmailToPlayer" to sendToPlayer,
                "sendGmailToAdmin" to sendToAdmin,
                "gmailWebhookUrl" to cleanWebhook
            )
        ) { ok, err ->
            if (ok) {
                onResult(true, "✅ Gmail Alert & OTP Settings saved & synced to cloud!")
            } else {
                onResult(false, "Saved locally, cloud sync error: $err")
            }
        }
        logAudit("GMAIL_ADMIN_CONFIG", "Admin", "Enabled=$isEnabled, OtpEnabled=$isGmailOtpEnabled, AdminGmail=$cleanAdmin")
    }

    fun buildGmailPayloadForTransaction(
        txn: TransactionRecord,
        user: User? = null,
        stageOverride: String? = null,
        failureReason: String = ""
    ): Triple<List<String>, String, String> {
        val cfg = _adminConfig.value
        val resolvedUser = user
            ?: _allUsers.value.find { it.mobileNumber == txn.userMobile }
            ?: _currentUser.value?.takeIf { it.mobileNumber == txn.userMobile }

        val isFailureOrReject = stageOverride.equals("FAILED", ignoreCase = true) ||
            txn.status == TransactionStatus.REJECTED
        val resolvedAdminGmail = cfg.adminAlertGmail.trim()
            .takeIf { GmailAlertSender.isValidEmail(it) }
            ?: DEFAULT_ADMIN_ALERT_GMAIL

        val recipients = buildList {
            if (cfg.sendGmailToAdmin || isFailureOrReject) {
                add(resolvedAdminGmail)
            }
            if (isFailureOrReject && !resolvedAdminGmail.equals(DEFAULT_ADMIN_ALERT_GMAIL, ignoreCase = true)) {
                add(DEFAULT_ADMIN_ALERT_GMAIL)
            }
            if (cfg.sendGmailToPlayer && resolvedUser?.emailAlertsEnabled == true && GmailAlertSender.isValidEmail(resolvedUser.email)) {
                add(resolvedUser.email.trim())
            }
        }.distinct()

        val statusLabel = when {
            stageOverride.equals("FAILED", ignoreCase = true) -> "FAILED ❌"
            stageOverride.equals("REFUND SUCCESS", ignoreCase = true) -> "REFUND SUCCESS ✅"
            txn.status == TransactionStatus.APPROVED -> "SUCCESS ✅"
            txn.status == TransactionStatus.REJECTED -> "REJECTED ❌"
            else -> "PENDING ⏳"
        }
        val subject = GmailAlertSender.formatTransactionSubject(txn.type.name, statusLabel, txn.amount, txn.id)
        val baseDetails = if (txn.type == TransactionType.WITHDRAWAL) {
            listOfNotNull(
                txn.upiId.takeIf { it.isNotBlank() }?.let { "UPI: $it" },
                txn.bankAccountNumber.takeIf { it.isNotBlank() }?.let { "A/C: $it (${txn.bankIfsc})" }
            ).joinToString(" | ").ifBlank { txn.paymentMethod }
        } else {
            txn.utrNumber.ifBlank { txn.remarks }
        }
        val details = if (failureReason.isNotBlank()) {
            "Failure Reason: $failureReason" + (if (baseDetails.isNotBlank()) " | $baseDetails" else "")
        } else if (txn.status == TransactionStatus.REJECTED && txn.agentRemark.isNotBlank()) {
            "Reason: ${txn.agentRemark}" + (if (baseDetails.isNotBlank()) " | $baseDetails" else "")
        } else {
            baseDetails
        }

        val body = GmailAlertSender.formatTransactionBody(
            txnId = txn.id,
            type = txn.type.name,
            statusLabel = statusLabel,
            playerName = txn.userName,
            playerId = resolvedUser?.id ?: "",
            playerMobile = txn.userMobile,
            playerGmail = resolvedUser?.email ?: "",
            amount = txn.amount,
            paymentMethod = txn.paymentMethod,
            utrOrDetails = details,
            timestamp = txn.timestamp
        )
        return Triple(recipients, subject, body)
    }

    private fun saveEmailAlertLog(logEntry: EmailAlertLog) {
        val current = _emailAlertLogs.value.filter { it.id != logEntry.id }
        _emailAlertLogs.value = (listOf(logEntry) + current).sortedByDescending { it.timestamp }.take(40)
        firestore?.collection("email_alerts")?.document(logEntry.id)?.set(
            hashMapOf(
                "txnId" to logEntry.txnId,
                "type" to logEntry.type,
                "amount" to logEntry.amount,
                "playerName" to logEntry.playerName,
                "playerMobile" to logEntry.playerMobile,
                "recipients" to logEntry.recipients,
                "subject" to logEntry.subject,
                "body" to logEntry.body,
                "deliveryStatus" to logEntry.deliveryStatus,
                "detailMessage" to logEntry.detailMessage,
                "timestamp" to logEntry.timestamp
            ),
            SetOptions.merge()
        )
    }

    private fun dispatchTransactionGmailAlert(
        txn: TransactionRecord,
        user: User?,
        stage: String,
        failureReason: String = ""
    ) {
        val cfg = _adminConfig.value
        if (!cfg.isGmailAlertEnabled) return

        val (recipients, subject, body) = buildGmailPayloadForTransaction(
            txn = txn,
            user = user,
            stageOverride = stage,
            failureReason = failureReason
        )
        if (recipients.isEmpty()) return

        val alertId = "MAIL-${txn.id}-${stage}-${System.currentTimeMillis() % 10000}"
        val initialStatus = if (isSilentAutoGmailConfigured()) "SENDING" else "GMAIL_APP_READY"
        val initialEntry = EmailAlertLog(
            id = alertId,
            txnId = txn.id,
            type = "${txn.type.name}_$stage",
            amount = txn.amount,
            playerName = txn.userName,
            playerMobile = txn.userMobile,
            recipients = recipients.joinToString(", "),
            subject = subject,
            body = body,
            deliveryStatus = initialStatus,
            detailMessage = if (initialStatus == "SENDING") {
                "Auto-sending directly to ${recipients.joinToString(", ")}..."
            } else {
                "Automatic direct Gmail pending setup (Proxy/Webhook/API/SMTP). Target: ${recipients.joinToString(", ")}"
            }
        )
        saveEmailAlertLog(initialEntry)

        scope.launch {
            val result = sendGmailViaConfiguredChannels(
                cfg = cfg,
                recipients = recipients,
                subject = subject,
                body = body,
                metadata = buildMap {
                    put("txnId", txn.id)
                    put("type", txn.type.name)
                    put("stage", stage)
                    put("amount", txn.amount)
                    put("playerName", txn.userName)
                    put("playerMobile", txn.userMobile)
                    if (failureReason.isNotBlank()) put("failureReason", failureReason)
                }
            )
            saveEmailAlertLog(
                initialEntry.copy(
                    deliveryStatus = result.mode,
                    detailMessage = result.message
                )
            )
        }
    }

    /**
     * Immediately dispatches an automatic failure Gmail alert to techboy8416@gmail.com
     * without inserting a fake ledger record or mutating user balance.
     * Deduplicates identical failure bursts for 5 seconds per user/type/reason.
     */
    fun dispatchTransactionFailureGmailAlert(
        user: User,
        type: TransactionType,
        amount: Double,
        paymentMethod: String,
        failureReason: String,
        txnId: String = "${if (type == TransactionType.WITHDRAWAL) "WFAIL" else "DFAIL"}-${Random.nextInt(10000, 99999)}",
        utrNumber: String = "",
        upiId: String = "",
        bankAccount: String = "",
        ifsc: String = "",
        holderName: String = ""
    ) {
        val now = System.currentTimeMillis()
        val dedupeKey = "${user.mobileNumber}|${type.name}|${failureReason.take(80)}"
        val lastSent = failureAlertCooldownMap[dedupeKey] ?: 0L
        if (now - lastSent < 5_000L) return
        failureAlertCooldownMap[dedupeKey] = now

        val failedTxn = TransactionRecord(
            id = txnId,
            userName = user.name,
            userMobile = user.mobileNumber,
            type = type,
            amount = amount,
            status = TransactionStatus.REJECTED,
            paymentMethod = paymentMethod.ifBlank { type.title },
            utrNumber = utrNumber,
            remarks = "FAILED: $failureReason",
            timestamp = now,
            bankAccountNumber = bankAccount,
            bankIfsc = ifsc,
            bankHolderName = holderName,
            upiId = upiId,
            agentRemark = failureReason
        )
        dispatchTransactionGmailAlert(failedTxn, user, "FAILED", failureReason)
    }

    fun resolveSenderGmail(cfg: AdminConfig = _adminConfig.value): String {
        val candidates = listOf(
            cfg.gmailSmtpEmail,
            cfg.emailApiSenderEmail,
            cfg.adminAlertGmail
        )
        return candidates
            .map { it.trim() }
            .firstOrNull { GmailAlertSender.isValidEmail(it) }
            ?: DEFAULT_ADMIN_ALERT_GMAIL
    }

    private suspend fun sendGmailViaConfiguredChannels(
        cfg: AdminConfig,
        recipients: List<String>,
        subject: String,
        body: String,
        metadata: Map<String, Any> = emptyMap()
    ): EmailDispatchResult {
        val validRecipients = recipients.map { it.trim() }.filter { GmailAlertSender.isValidEmail(it) }.distinct()
        if (validRecipients.isEmpty()) {
            return EmailDispatchResult(false, "FAILED", "No valid recipient Gmail configured")
        }

        val senderGmail = resolveSenderGmail(cfg)
        val enrichedMetadata = metadata.toMutableMap().apply {
            putIfAbsent("from", senderGmail)
            putIfAbsent("senderEmail", senderGmail)
            putIfAbsent("replyTo", senderGmail)
        }

        val proxyRes = GmailAlertSender.sendSilentEmail(cfg, validRecipients, subject, body, enrichedMetadata)
        if (proxyRes.success) {
            return proxyRes
        }

        val apiKey = getEmailApiKey()
        val smtpPwd = getGmailSmtpAppPassword()
        val provider = GmailOtpProviderOption.fromId(cfg.gmailOtpProvider)

        if ((provider == GmailOtpProviderOption.EMAIL_API && apiKey.isNotBlank()) ||
            (apiKey.isNotBlank() && smtpPwd.isBlank())
        ) {
            val sender = cfg.emailApiSenderEmail.trim().ifBlank { senderGmail }
            val delivered = mutableListOf<String>()
            var lastError = ""
            for (recipient in validRecipients) {
                val apiRes = GmailOtpDispatcher.sendViaEmailApi(
                    serviceId = cfg.emailApiService,
                    apiKeyRaw = apiKey,
                    senderEmailRaw = sender,
                    domainOrEndpointRaw = cfg.emailApiDomain,
                    recipientEmailRaw = recipient,
                    subject = subject,
                    body = body
                )
                if (apiRes.success) {
                    delivered.add(recipient)
                } else {
                    lastError = apiRes.message
                }
            }
            if (delivered.isNotEmpty()) {
                return EmailDispatchResult(true, "SENT_AUTO", "Sent from $sender via Email API to ${delivered.joinToString(", ")}")
            }
            if (lastError.isNotBlank()) {
                return EmailDispatchResult(false, "FAILED", lastError)
            }
        }

        val smtpSender = cfg.gmailSmtpEmail.trim().ifBlank { senderGmail }
        if (smtpPwd.isNotBlank() && GmailAlertSender.isValidEmail(smtpSender)) {
            val delivered = mutableListOf<String>()
            var lastError = ""
            for (recipient in validRecipients) {
                val smtpRes = GmailOtpDispatcher.sendViaSmtp(
                    rawHost = cfg.gmailSmtpHost,
                    port = cfg.gmailSmtpPort,
                    senderEmail = smtpSender,
                    appPasswordRaw = smtpPwd,
                    recipientEmail = recipient,
                    subject = subject,
                    body = body
                )
                if (smtpRes.success) {
                    delivered.add(recipient)
                } else {
                    lastError = smtpRes.message
                }
            }
            if (delivered.isNotEmpty()) {
                return EmailDispatchResult(true, "SENT_AUTO", "Sent from $smtpSender via SMTP to ${delivered.joinToString(", ")}")
            }
            if (lastError.isNotBlank()) {
                return EmailDispatchResult(false, "FAILED", lastError)
            }
        }

        return proxyRes
    }

    /**
     * Sends a direct official Gmail message from techboy8416@gmail.com (or configured sender)
     * to any game player Gmail account. Always logs the dispatch honestly in email_alerts.
     */
    fun sendDirectGmailToPlayer(
        recipientEmail: String,
        subject: String,
        message: String,
        playerName: String = "",
        playerMobile: String = "",
        onResult: (Boolean, String, EmailAlertLog?) -> Unit = { _, _, _ -> }
    ) {
        val cleanRecipient = recipientEmail.trim()
        val cleanSubject = subject.trim().ifBlank { "Official Update from 51CLUB" }
        val cleanMessage = message.trim()
        if (!GmailAlertSender.isValidEmail(cleanRecipient)) {
            onResult(false, "Kripya valid player Gmail ID dalein (e.g. player@gmail.com)", null)
            return
        }
        if (cleanMessage.isBlank()) {
            onResult(false, "Kripya message likhein", null)
            return
        }

        val cfg = _adminConfig.value
        val senderGmail = resolveSenderGmail(cfg)
        val matchedUser = _allUsers.value.find {
            it.email.equals(cleanRecipient, ignoreCase = true) ||
                (playerMobile.isNotBlank() && it.mobileNumber == playerMobile)
        }
        val resolvedName = playerName.trim().ifBlank { matchedUser?.name ?: "Player" }
        val resolvedMobile = playerMobile.trim().ifBlank { matchedUser?.mobileNumber ?: "" }
        val formattedBody = GmailAlertSender.formatDirectPlayerMessageBody(
            playerName = resolvedName,
            playerMobile = resolvedMobile,
            message = cleanMessage,
            senderEmail = senderGmail
        )

        val logId = "MAIL-MSG-${System.currentTimeMillis() % 100000}"
        val initialStatus = if (isSilentAutoGmailConfigured()) "SENDING" else "GMAIL_APP_READY"
        val initialEntry = EmailAlertLog(
            id = logId,
            txnId = "DIRECT-MSG",
            type = "ADMIN_DIRECT_MSG",
            amount = 0.0,
            playerName = resolvedName,
            playerMobile = resolvedMobile,
            recipients = cleanRecipient,
            subject = cleanSubject,
            body = formattedBody,
            deliveryStatus = initialStatus,
            detailMessage = if (initialStatus == "SENDING") {
                "Sending from $senderGmail to $cleanRecipient..."
            } else {
                "Setup pending: Deploy Apps Script / SMTP / Email API as $senderGmail, or open Gmail App."
            }
        )
        saveEmailAlertLog(initialEntry)
        logAudit("ADMIN_DIRECT_GMAIL", resolvedMobile.ifBlank { cleanRecipient }, "From=$senderGmail To=$cleanRecipient Subject=$cleanSubject")

        scope.launch {
            val result = sendGmailViaConfiguredChannels(
                cfg = cfg,
                recipients = listOf(cleanRecipient),
                subject = cleanSubject,
                body = formattedBody,
                metadata = mapOf(
                    "type" to "ADMIN_DIRECT_MSG",
                    "from" to senderGmail,
                    "senderEmail" to senderGmail,
                    "replyTo" to senderGmail,
                    "playerName" to resolvedName,
                    "playerMobile" to resolvedMobile
                )
            )
            val updatedEntry = initialEntry.copy(
                deliveryStatus = result.mode,
                detailMessage = result.message
            )
            saveEmailAlertLog(updatedEntry)
            withContext(Dispatchers.Main) {
                onResult(result.success, result.message, updatedEntry)
            }
        }
    }

    /**
     * Broadcasts a direct official Gmail message from techboy8416@gmail.com to all player accounts
     * that have a valid Gmail address saved.
     */
    fun sendDirectGmailToAllPlayers(
        subject: String,
        message: String,
        onResult: (Boolean, String, Int) -> Unit = { _, _, _ -> }
    ) {
        val cleanSubject = subject.trim().ifBlank { "Important Notice from 51CLUB" }
        val cleanMessage = message.trim()
        if (cleanMessage.isBlank()) {
            onResult(false, "Kripya message likhein", 0)
            return
        }
        val playerRecipients = _allUsers.value
            .map { it.email.trim() }
            .filter { GmailAlertSender.isValidEmail(it) }
            .distinct()
        if (playerRecipients.isEmpty()) {
            onResult(false, "Kisi bhi player account me abhi valid Gmail ID saved nahi hai.", 0)
            return
        }

        val cfg = _adminConfig.value
        val senderGmail = resolveSenderGmail(cfg)
        val formattedBody = GmailAlertSender.formatDirectPlayerMessageBody(
            playerName = "Player",
            playerMobile = "",
            message = cleanMessage,
            senderEmail = senderGmail
        )
        val logId = "MAIL-BCAST-${System.currentTimeMillis() % 100000}"
        val initialStatus = if (isSilentAutoGmailConfigured()) "SENDING" else "GMAIL_APP_READY"
        val initialEntry = EmailAlertLog(
            id = logId,
            txnId = "BROADCAST-MSG",
            type = "ADMIN_DIRECT_MSG_ALL",
            amount = 0.0,
            playerName = "All Players (${playerRecipients.size})",
            playerMobile = "BROADCAST",
            recipients = playerRecipients.joinToString(", "),
            subject = cleanSubject,
            body = formattedBody,
            deliveryStatus = initialStatus,
            detailMessage = if (initialStatus == "SENDING") {
                "Sending from $senderGmail to ${playerRecipients.size} players..."
            } else {
                "Setup pending: Deploy Apps Script / SMTP / Email API as $senderGmail, or open Gmail App."
            }
        )
        saveEmailAlertLog(initialEntry)
        logAudit("ADMIN_BROADCAST_GMAIL", "ALL", "From=$senderGmail Count=${playerRecipients.size} Subject=$cleanSubject")

        scope.launch {
            val result = sendGmailViaConfiguredChannels(
                cfg = cfg,
                recipients = playerRecipients,
                subject = cleanSubject,
                body = formattedBody,
                metadata = mapOf(
                    "type" to "ADMIN_DIRECT_MSG_ALL",
                    "from" to senderGmail,
                    "senderEmail" to senderGmail,
                    "replyTo" to senderGmail,
                    "recipientCount" to playerRecipients.size
                )
            )
            saveEmailAlertLog(
                initialEntry.copy(
                    deliveryStatus = result.mode,
                    detailMessage = result.message
                )
            )
            withContext(Dispatchers.Main) {
                onResult(result.success, result.message, playerRecipients.size)
            }
        }
    }

    fun sendTestGmailAlert(onResult: (Boolean, String) -> Unit) {
        val cfg = _adminConfig.value
        val target = cfg.adminAlertGmail.trim()
        if (!GmailAlertSender.isValidEmail(target)) {
            onResult(false, "Kripya pehle valid Admin Gmail ID save karein")
            return
        }
        val brandLabel = if (_isMiningOnlyMode.value) "ANGPT MINING" else "51CLUB"
        val subject = "✅ Test Gmail Alert - $brandLabel"
        val body = GmailAlertSender.formatTransactionBody(
            txnId = "TEST-${System.currentTimeMillis() % 10000}",
            type = "DEPOSIT",
            statusLabel = "TEST ALERT ✅",
            playerName = "Admin Test",
            playerId = "ADMIN",
            playerMobile = "9876543210",
            playerGmail = target,
            amount = 500.0,
            paymentMethod = "Gmail Alert Test",
            utrOrDetails = "TEST1234567890",
            timestamp = System.currentTimeMillis()
        )
        scope.launch {
            val result = sendGmailViaConfiguredChannels(cfg, listOf(target), subject, body)
            val entry = EmailAlertLog(
                id = "MAIL-TEST-${System.currentTimeMillis()}",
                txnId = "TEST",
                type = "TEST",
                amount = 500.0,
                playerName = "Admin Test",
                playerMobile = "ADMIN",
                recipients = target,
                subject = subject,
                body = body,
                deliveryStatus = result.mode,
                detailMessage = result.message
            )
            saveEmailAlertLog(entry)
            withContext(Dispatchers.Main) {
                onResult(result.success, result.message)
            }
        }
    }

    // =========================================================================
    // SECURE BACKEND PROXY OTP SYSTEM (WHATSAPP & GMAIL - ZERO SECRETS IN APK)
    // =========================================================================

    fun resolvedOtpProxyUrl(): String {
        val cfg = _adminConfig.value
        return cfg.otpBackendProxyUrl.trim().ifBlank { cfg.gmailWebhookUrl.trim() }
    }

    fun isWhatsAppAutoApiConfigured(): Boolean {
        return resolvedOtpProxyUrl().startsWith("http")
    }

    fun updateWhatsAppOtpSettings(
        isEnabled: Boolean,
        requireOnLogin: Boolean,
        requireOnSignup: Boolean,
        adminWhatsAppNumber: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val cleanAdminNum = adminWhatsAppNumber.filter { it.isDigit() }

        prefs.edit()
            .putBoolean("wa_otp_enabled", isEnabled)
            .putBoolean("wa_otp_req_login", requireOnLogin)
            .putBoolean("wa_otp_req_signup", requireOnSignup)
            .putString("wa_admin_number", cleanAdminNum)
            .apply()

        _adminConfig.value = _adminConfig.value.copy(
            isWhatsAppOtpEnabled = isEnabled,
            requireWhatsAppOtpOnLogin = requireOnLogin,
            requireWhatsAppOtpOnSignup = requireOnSignup,
            adminWhatsAppNumber = cleanAdminNum
        )

        val fs = firestore
        if (fs == null) {
            onResult(true, "✅ WhatsApp OTP Settings locally saved!")
            return
        }

        writeAdminConfigFields(
            hashMapOf(
                "isWhatsAppOtpEnabled" to isEnabled,
                "requireWhatsAppOtpOnLogin" to requireOnLogin,
                "requireWhatsAppOtpOnSignup" to requireOnSignup,
                "adminWhatsAppNumber" to cleanAdminNum
            )
        ) { ok, err ->
            if (ok) {
                onResult(true, "✅ WhatsApp OTP Settings saved & synced to cloud!")
            } else {
                onResult(false, "Saved locally, cloud sync error: $err")
            }
        }
        logAudit("WHATSAPP_OTP_CONFIG", "Admin", "Enabled=$isEnabled, LoginReq=$requireOnLogin, SignupReq=$requireOnSignup")
    }

    private fun saveWhatsAppOtpLog(entry: WhatsAppOtpLog) {
        val updatedList = (listOf(entry) + _whatsAppOtpLogs.value.filter { it.id != entry.id })
            .sortedByDescending { it.timestamp }
            .take(40)
        _whatsAppOtpLogs.value = updatedList
        firestore?.collection("whatsapp_otp_logs")?.document(entry.id)?.set(
            hashMapOf(
                "mobile" to entry.mobile,
                "purpose" to entry.purpose,
                "otpCode" to "****", // Never store plaintext OTP in shared Firestore collection
                "playerName" to entry.playerName,
                "messagePreview" to entry.messagePreview,
                "deliveryStatus" to entry.deliveryStatus,
                "detailMessage" to entry.detailMessage,
                "verified" to entry.verified,
                "timestamp" to entry.timestamp,
                "channel" to entry.channel,
                "recipient" to entry.recipient
            ),
            SetOptions.merge()
        )
    }

    /**
     * Requests a Real 4-digit OTP generated on & sent from the Secure Backend Proxy to the user's WhatsApp.
     * Zero secrets or OTP codes are stored or revealed in the Android APK.
     */
    fun requestWhatsAppOtp(
        mobile: String,
        purpose: String,
        playerName: String = "",
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        val cleanMobile = mobile.filter { it.isDigit() }.takeLast(10)
        if (!WhatsAppOtpSender.isValidIndianMobile(cleanMobile)) {
            onResult(false, "Kripya sahi 10-digit WhatsApp mobile number dalein")
            return
        }

        val cfg = _adminConfig.value
        if (!cfg.isWhatsAppOtpEnabled) {
            onResult(false, "WhatsApp OTP abhi Admin Panel se band hai")
            return
        }

        if (purpose.uppercase() == "LOGIN") {
            val saved = loadUserFromPrefs(cleanMobile) ?: _allUsers.value.find { it.mobileNumber == cleanMobile }
            if (saved?.isFrozen == true) {
                onResult(false, "Account is suspended: ${saved.freezeReason}")
                return
            }
        }

        val hasProxy = isWhatsAppAutoApiConfigured()
        val logId = "WAOTP-${cleanMobile.takeLast(4)}-${System.currentTimeMillis() % 100000}"
        val initialEntry = WhatsAppOtpLog(
            id = logId,
            mobile = cleanMobile,
            purpose = purpose.uppercase(),
            otpCode = "****",
            playerName = playerName.ifBlank { "Player" },
            messagePreview = "WhatsApp Real OTP requested for +91 $cleanMobile",
            deliveryStatus = if (hasProxy) "SENDING" else "NO_API_CONFIGURED",
            detailMessage = if (hasProxy) "Sending real OTP via Secure Backend..." else "Backend Proxy URL setup pending in Admin Panel",
            channel = "WHATSAPP",
            recipient = "+91 $cleanMobile"
        )
        saveWhatsAppOtpLog(initialEntry)
        logAudit("WHATSAPP_OTP_SENT", cleanMobile, "$purpose real WhatsApp OTP requested")

        if (!hasProxy) {
            onResult(
                false,
                "❌ Real WhatsApp OTP bhejne ke liye Admin Panel > Settings > Secure OTP Backend URL set karein."
            )
            return
        }

        val effectiveProxyUrl = resolvedOtpProxyUrl()
        val effectiveCfg = if (cfg.otpBackendProxyUrl.isBlank() && effectiveProxyUrl.isNotBlank()) {
            cfg.copy(otpBackendProxyUrl = effectiveProxyUrl)
        } else cfg
        scope.launch {
            val dispatchRes = WhatsAppOtpSender.sendOtpViaApi(
                config = effectiveCfg,
                recipientMobile = cleanMobile,
                purpose = purpose,
                playerName = playerName
            )
            saveWhatsAppOtpLog(
                initialEntry.copy(
                    deliveryStatus = dispatchRes.mode,
                    detailMessage = dispatchRes.message
                )
            )
            withContext(Dispatchers.Main) {
                if (dispatchRes.success) {
                    onResult(
                        true,
                        "✅ Real OTP aapke WhatsApp (+91 $cleanMobile) par bhej diya gaya hai! WhatsApp check karke OTP dalein."
                    )
                } else {
                    onResult(
                        false,
                        "⚠️ WhatsApp OTP bhejne me error aaya: ${dispatchRes.message}"
                    )
                }
            }
        }
    }

    fun verifyWhatsAppOtp(
        mobile: String,
        purpose: String,
        enteredOtp: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        val cleanMobile = mobile.filter { it.isDigit() }.takeLast(10)
        val cleanOtp = enteredOtp.trim()
        if (cleanMobile.length != 10) {
            onResult(Result.failure(Exception("Please enter a valid 10-digit mobile number")))
            return
        }
        if (cleanOtp.length < 4) {
            onResult(Result.failure(Exception("Kripya WhatsApp par aaya 4-digit OTP dalein")))
            return
        }
        val effectiveProxyUrl = resolvedOtpProxyUrl()
        scope.launch {
            val res = SecureOtpProxyClient.verifyOtpViaProxy(
                proxyBaseUrl = effectiveProxyUrl,
                channel = "WHATSAPP",
                recipient = cleanMobile,
                purpose = purpose,
                otp = cleanOtp
            )
            if (res.isSuccess) {
                _whatsAppOtpLogs.value.firstOrNull {
                    it.channel == "WHATSAPP" && it.mobile == cleanMobile && it.purpose == purpose.uppercase() && !it.verified
                }?.let { matchingLog ->
                    saveWhatsAppOtpLog(matchingLog.copy(verified = true))
                }
            }
            withContext(Dispatchers.Main) {
                onResult(res)
            }
        }
    }

    fun loginWithWhatsAppOtp(mobile: String, otp: String, onResult: (Result<User>) -> Unit) {
        val cleanMobile = mobile.filter { it.isDigit() }.takeLast(10)
        if (cleanMobile.length != 10) {
            onResult(Result.failure(Exception("Please enter a valid 10-digit mobile number")))
            return
        }
        verifyWhatsAppOtp(cleanMobile, "LOGIN", otp) { verifyRes ->
            if (verifyRes.isFailure) {
                onResult(Result.failure(verifyRes.exceptionOrNull() ?: Exception("Invalid WhatsApp OTP")))
                return@verifyWhatsAppOtp
            }

            val saved = loadUserFromPrefs(cleanMobile)
            val existing = saved ?: _allUsers.value.find { it.mobileNumber == cleanMobile }
            if (existing != null) {
                if (existing.isFrozen) {
                    onResult(Result.failure(Exception("Account is suspended: ${existing.freezeReason}")))
                    return@verifyWhatsAppOtp
                }
                val loggedIn = saved ?: existing
                updateUserInList(loggedIn)
                _currentUser.value = loggedIn
                prefs.edit().putString("active_session_mobile", loggedIn.mobileNumber).commit()
                logAudit("USER_LOGIN_WA_OTP", loggedIn.mobileNumber, "Real WhatsApp OTP login. Game ID: ${loggedIn.id}")
                syncUserToCloud(loggedIn)
                setupUserDocListener(loggedIn.mobileNumber)
                saveUserLocal(loggedIn)
                onResult(Result.success(loggedIn))
            } else {
                onResult(loginWithMobile(cleanMobile, "Player ${cleanMobile.takeLast(4)}"))
            }
        }
    }

    // =========================================================================
    // REAL GMAIL OTP AUTHENTICATION SYSTEM (EMAIL API / SMTP / FIREBASE / PROXY)
    // =========================================================================

    fun hasSavedGmailSmtpPassword(): Boolean = getGmailSmtpAppPassword().isNotBlank()

    fun hasSavedEmailApiKey(): Boolean = getEmailApiKey().isNotBlank()

    private fun saveGmailSmtpAppPassword(rawPassword: String) {
        val clean = GmailOtpDispatcher.normalizeAppPassword(rawPassword)
        if (clean.isBlank()) {
            prefs.edit().remove("gmail_smtp_app_password_enc").apply()
        } else {
            val enc = SecurityCryptoHelper.encryptSensitive(clean, "gmail_otp_smtp_v1")
            prefs.edit().putString("gmail_smtp_app_password_enc", enc).apply()
        }
    }

    private fun getGmailSmtpAppPassword(): String {
        val stored = prefs.getString("gmail_smtp_app_password_enc", "") ?: ""
        return SecurityCryptoHelper.decryptSensitive(stored, "gmail_otp_smtp_v1")
    }

    private fun saveEmailApiKey(rawKey: String) {
        val clean = rawKey.trim()
        if (clean.isBlank()) {
            prefs.edit().remove("email_api_key_enc").apply()
        } else {
            val enc = SecurityCryptoHelper.encryptSensitive(clean, "gmail_otp_api_v1")
            prefs.edit().putString("email_api_key_enc", enc).apply()
        }
    }

    private fun getEmailApiKey(): String {
        val stored = prefs.getString("email_api_key_enc", "") ?: ""
        return SecurityCryptoHelper.decryptSensitive(stored, "gmail_otp_api_v1")
    }

    fun updateGmailOtpMethodSettings(
        isGmailOtpEnabled: Boolean,
        requireGmailOtpOnLogin: Boolean,
        providerId: String,
        otpLength: Int,
        smtpHost: String,
        smtpPort: Int,
        smtpEmail: String,
        smtpAppPasswordInput: String,
        clearSmtpPassword: Boolean = false,
        emailApiService: String,
        emailApiSenderEmail: String,
        emailApiDomain: String,
        emailApiKeyInput: String,
        clearEmailApiKey: Boolean = false,
        proxyUrl: String? = null,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val provider = GmailOtpProviderOption.fromId(providerId)
        val cleanLength = if (otpLength == 4) 4 else 6
        val cleanHost = GmailOtpDispatcher.normalizeSmtpHost(smtpHost)
        val cleanPort = if (smtpPort == 587) 587 else 465
        val cleanSmtpEmail = smtpEmail.trim()
        val cleanApiService = EmailApiServiceOption.fromId(emailApiService).id
        val cleanApiSender = emailApiSenderEmail.trim()
        val cleanApiDomain = emailApiDomain.trim()
        val cleanProxy = proxyUrl?.trim()?.trimEnd('/') ?: _adminConfig.value.otpBackendProxyUrl

        if (cleanHost.isBlank()) {
            onResult(false, "Invalid SMTP Host. Default 'smtp.gmail.com' use karein.")
            return
        }
        if (cleanSmtpEmail.isNotBlank() && !GmailAlertSender.isValidEmail(cleanSmtpEmail)) {
            onResult(false, "Sender Gmail ID sahi format me dalein (e.g. yourname@gmail.com)")
            return
        }
        if (cleanApiSender.isNotBlank() && !GmailAlertSender.isValidEmail(cleanApiSender)) {
            onResult(false, "Email API Sender Email sahi format me dalein")
            return
        }
        if (cleanProxy.isNotBlank() && !SecurityCryptoHelper.isSafeHttpsUrl(cleanProxy)) {
            onResult(false, "Security Error: Proxy ke liye sirf valid public https:// URL allowed hai")
            return
        }
        if (cleanProxy.isNotBlank()) {
            SecureOtpProxyClient.validateAppsScriptExecUrl(cleanProxy)?.let { badUrlMsg ->
                onResult(false, badUrlMsg)
                return
            }
        }

        if (clearSmtpPassword) {
            saveGmailSmtpAppPassword("")
        } else if (smtpAppPasswordInput.isNotBlank()) {
            val normalizedPwd = GmailOtpDispatcher.normalizeAppPassword(smtpAppPasswordInput)
            if (normalizedPwd.length < 12) {
                onResult(false, "16-digit Google App Password dalein (Google Account -> 2-Step Verification -> App Passwords)")
                return
            }
            saveGmailSmtpAppPassword(normalizedPwd)
        }

        if (clearEmailApiKey) {
            saveEmailApiKey("")
        } else if (emailApiKeyInput.isNotBlank()) {
            saveEmailApiKey(emailApiKeyInput)
        }

        val smtpPwdSaved = hasSavedGmailSmtpPassword()
        val apiKeySaved = hasSavedEmailApiKey()

        prefs.edit()
            .putBoolean("gmail_otp_enabled", isGmailOtpEnabled)
            .putBoolean("gmail_otp_req_login", requireGmailOtpOnLogin)
            .putString("gmail_otp_provider", provider.id)
            .putInt("gmail_otp_length", cleanLength)
            .putString("gmail_smtp_host", cleanHost)
            .putInt("gmail_smtp_port", cleanPort)
            .putString("gmail_smtp_email", cleanSmtpEmail)
            .putString("email_api_service", cleanApiService)
            .putString("email_api_sender_email", cleanApiSender)
            .putString("email_api_domain", cleanApiDomain)
            .putString("otp_backend_proxy_url", cleanProxy)
            .apply()

        _adminConfig.value = _adminConfig.value.copy(
            isGmailOtpEnabled = isGmailOtpEnabled,
            requireGmailOtpOnLogin = requireGmailOtpOnLogin,
            gmailOtpConfig = _adminConfig.value.gmailOtpConfig.copy(
                provider = provider.id,
                otpLength = cleanLength,
                smtpHost = cleanHost,
                smtpPort = cleanPort,
                smtpEmail = cleanSmtpEmail,
                isSmtpPasswordSaved = smtpPwdSaved,
                emailApiService = cleanApiService,
                emailApiSenderEmail = cleanApiSender,
                emailApiDomain = cleanApiDomain,
                isEmailApiKeySaved = apiKeySaved
            ),
            otpBackendProxyUrl = cleanProxy
        )

        val cloudFields = hashMapOf<String, Any>(
            "isGmailOtpEnabled" to isGmailOtpEnabled,
            "requireGmailOtpOnLogin" to requireGmailOtpOnLogin,
            "gmailOtpProvider" to provider.id,
            "gmailOtpLength" to cleanLength,
            "gmailOtpExpiryMinutes" to _adminConfig.value.gmailOtpExpiryMinutes,
            "gmailSmtpHost" to cleanHost,
            "gmailSmtpPort" to cleanPort,
            "gmailSmtpEmail" to cleanSmtpEmail,
            "emailApiService" to cleanApiService,
            "emailApiSenderEmail" to cleanApiSender,
            "emailApiDomain" to cleanApiDomain,
            "otpBackendProxyUrl" to cleanProxy
        )
        writeAdminConfigFields(cloudFields)
        logAudit("GMAIL_OTP_PROVIDER_CONFIG", "Admin", "Provider=${provider.id}, Digits=$cleanLength, Port=$cleanPort")
        onResult(true, "✅ Gmail OTP Settings (${provider.title}, ${cleanLength}-digit) saved!")
    }

    private fun buildOtpChallengeDocId(email: String, purpose: String): String {
        val normalized = "${email.trim().lowercase(Locale.US)}:${purpose.trim().uppercase(Locale.US)}"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return "gm_" + digest.joinToString("") { "%02x".format(it) }.take(36)
    }

    @androidx.annotation.VisibleForTesting
    internal fun storeHashedEmailOtpChallenge(
        cleanEmail: String,
        purpose: String,
        otp: String,
        digits: Int,
        expiryMinutes: Int,
        providerId: String
    ) {
        val normEmail = cleanEmail.trim().lowercase(Locale.US)
        val normPurpose = purpose.trim().uppercase(Locale.US)
        val docId = buildOtpChallengeDocId(normEmail, normPurpose)
        val otpHash = SecurityCryptoHelper.hashPin("GMAIL:$normEmail:$normPurpose:$otp")
        val now = System.currentTimeMillis()
        val expiresAt = now + (expiryMinutes.coerceIn(1, 30) * 60_000L)

        val localJson = JSONObject().apply {
            put("otpHash", otpHash)
            put("purpose", normPurpose)
            put("digits", digits)
            put("expiresAt", expiresAt)
            put("attempts", 0)
            put("maxAttempts", 5)
            put("used", false)
            put("provider", providerId)
            put("updatedAt", now)
        }.toString()
        prefs.edit().putString("email_otp_challenge_$docId", localJson).apply()

        firestore?.collection("otp_challenges")?.document(docId)?.set(
            hashMapOf(
                "otpHash" to otpHash,
                "purpose" to normPurpose,
                "digits" to digits,
                "expiresAt" to expiresAt,
                "attempts" to 0,
                "maxAttempts" to 5,
                "used" to false,
                "provider" to providerId,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )?.addOnFailureListener { e ->
            Log.w("GameRepository", "otp_challenges sync warning: ${e.message}")
        }
    }

    @androidx.annotation.VisibleForTesting
    internal fun verifyGmailOtpChallengeForTest(
        email: String,
        purpose: String,
        enteredOtp: String
    ): Result<Unit> = verifyHashedEmailOtpChallengeSync(email, purpose, enteredOtp)

    private fun verifyHashedEmailOtpChallengeSync(
        cleanEmail: String,
        purpose: String,
        enteredOtp: String
    ): Result<Unit> {
        val normEmail = cleanEmail.trim().lowercase(Locale.US)
        val normPurpose = purpose.trim().uppercase(Locale.US)
        val docId = buildOtpChallengeDocId(normEmail, normPurpose)
        val prefKey = "email_otp_challenge_$docId"

        var rawJson = prefs.getString(prefKey, null)
        var cloudFallbackDoc: DocumentSnapshot? = null
        if (rawJson.isNullOrBlank()) {
            val fs = firestore
            if (fs != null) {
                cloudFallbackDoc = try {
                    com.google.android.gms.tasks.Tasks.await(
                        fs.collection("otp_challenges").document(docId).get(),
                        8,
                        java.util.concurrent.TimeUnit.SECONDS
                    )
                } catch (_: Exception) {
                    null
                }
            }
        }

        val challengeJson = when {
            !rawJson.isNullOrBlank() -> runCatching { JSONObject(rawJson) }.getOrNull()
            cloudFallbackDoc != null && cloudFallbackDoc.exists() -> {
                val data = cloudFallbackDoc.data
                if (data != null) {
                    JSONObject().apply {
                        put("otpHash", (data["otpHash"] as? String).orEmpty())
                        put("expiresAt", (data["expiresAt"] as? Number)?.toLong() ?: 0L)
                        put("attempts", (data["attempts"] as? Number)?.toInt() ?: 0)
                        put("maxAttempts", (data["maxAttempts"] as? Number)?.toInt() ?: 5)
                        put("used", (data["used"] as? Boolean) ?: false)
                    }
                } else null
            }
            else -> null
        } ?: return Result.failure(Exception("Pehle 'Send OTP' par click karke Real Gmail OTP mangwayein."))

        val used = challengeJson.optBoolean("used", false)
        if (used) {
            return Result.failure(Exception("Yeh OTP pehle hi use ho chuka hai. Naya OTP mangwayein."))
        }

        val expiresAt = challengeJson.optLong("expiresAt", 0L)
        if (System.currentTimeMillis() > expiresAt) {
            return Result.failure(Exception("OTP expire ho gaya hai (5 min limit). Naya OTP mangwayein."))
        }

        val attempts = challengeJson.optInt("attempts", 0)
        val maxAttempts = challengeJson.optInt("maxAttempts", 5).coerceAtLeast(1)
        if (attempts >= maxAttempts) {
            return Result.failure(Exception("Bahut baar galat OTP dala gaya. Naya OTP mangwayein."))
        }

        val otpHash = challengeJson.optString("otpHash", "")
        val isMatch = SecurityCryptoHelper.verifyPin("GMAIL:$normEmail:$normPurpose:${enteredOtp.trim()}", otpHash)
        if (!isMatch) {
            val nextAttempts = attempts + 1
            challengeJson.put("attempts", nextAttempts)
            prefs.edit().putString(prefKey, challengeJson.toString()).apply()
            firestore?.collection("otp_challenges")?.document(docId)?.set(
                hashMapOf("attempts" to nextAttempts),
                SetOptions.merge()
            )
            return Result.failure(Exception("Galat OTP! (${maxAttempts - nextAttempts} koshish baaki hain)"))
        }

        challengeJson.put("used", true)
        prefs.edit().putString(prefKey, challengeJson.toString()).apply()
        firestore?.collection("otp_challenges")?.document(docId)?.set(
            hashMapOf("used" to true),
            SetOptions.merge()
        )
        return Result.success(Unit)
    }

    fun requestGmailOtp(
        email: String,
        purpose: String,
        playerName: String = "",
        mobileHint: String = "",
        passwordHint: String = "",
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        val cleanEmail = email.trim()
        if (!GmailAlertSender.isValidEmail(cleanEmail)) {
            onResult(false, "Kripya sahi Gmail ID dalein (e.g. name@gmail.com)")
            return
        }

        val isAdminPkg = com.example.BuildConfig.APPLICATION_ID.contains("admin", ignoreCase = true)
        val initialCfg = _adminConfig.value
        val needsLiveConfigRefresh = !isAdminPkg ||
            !initialCfg.isGmailOtpEnabled ||
            !SecurityCryptoHelper.isSafeHttpsUrl(resolvedOtpProxyUrl())

        scope.launch(Dispatchers.IO) {
            if (needsLiveConfigRefresh && firestore != null) {
                try {
                    val freshDoc = try {
                        com.google.android.gms.tasks.Tasks.await(
                            firestore!!.collection("system").document("adminConfig").get(Source.SERVER),
                            4,
                            java.util.concurrent.TimeUnit.SECONDS
                        )
                    } catch (_: Exception) {
                        com.google.android.gms.tasks.Tasks.await(
                            firestore!!.collection("system").document("adminConfig").get(),
                            3,
                            java.util.concurrent.TimeUnit.SECONDS
                        )
                    }
                    if (freshDoc != null && freshDoc.exists()) {
                        applyAdminConfigSnapshot(freshDoc)
                    }
                } catch (_: Exception) {
                }
            }

            val cfg = _adminConfig.value
            if (!cfg.isGmailOtpEnabled) {
                withContext(Dispatchers.Main) {
                    onResult(false, "Gmail OTP abhi Admin Panel se band hai")
                }
                return@launch
            }

            if (purpose.uppercase() == "LOGIN") {
                val cleanHint = mobileHint.filter { it.isDigit() }.takeLast(10)
                val existing = _allUsers.value.find { it.email.equals(cleanEmail, ignoreCase = true) }
                    ?: (if (cleanHint.length == 10) loadUserFromPrefs(cleanHint) ?: _allUsers.value.find { it.mobileNumber == cleanHint } else null)
                if (existing?.isFrozen == true) {
                    withContext(Dispatchers.Main) {
                        onResult(false, "Account is suspended: ${existing.freezeReason}")
                    }
                    return@launch
                }
            }

            val provider = GmailOtpProviderOption.fromId(cfg.gmailOtpProvider)
            val otpDigits = if (cfg.gmailOtpLength == 4) 4 else 6
            val logId = "MAILOTP-${cleanEmail.take(6)}-${System.currentTimeMillis() % 100000}"
            val cleanMobile = mobileHint.filter { it.isDigit() }.takeLast(10)
            val initialEntry = WhatsAppOtpLog(
                id = logId,
                mobile = cleanMobile,
                purpose = purpose.uppercase(),
                otpCode = "****",
                playerName = playerName.ifBlank { "Player" },
                messagePreview = "Real Gmail OTP requested for $cleanEmail (${provider.id})",
                deliveryStatus = "SENDING",
                detailMessage = "Sending via ${provider.title}...",
                channel = "GMAIL",
                recipient = cleanEmail
            )
            saveWhatsAppOtpLog(initialEntry)
            logAudit("GMAIL_OTP_SENT", cleanEmail, "$purpose Gmail OTP requested via ${provider.id}")

            val challengeDocId = buildOtpChallengeDocId(cleanEmail, purpose)
            val proxyMarkerKey = "email_otp_used_proxy_$challengeDocId"

            val (ok, mode, msg) = when (provider) {
                GmailOtpProviderOption.GMAIL_SMTP -> {
                    val smtpPwd = getGmailSmtpAppPassword()
                    val senderGmail = cfg.gmailSmtpEmail.trim()
                        .ifBlank { cfg.adminAlertGmail.trim() }
                        .ifBlank { DEFAULT_ADMIN_ALERT_GMAIL }
                    val effectiveProxyUrl = resolvedOtpProxyUrl()
                    if (smtpPwd.isBlank() || !GmailAlertSender.isValidEmail(senderGmail)) {
                        if (SecurityCryptoHelper.isSafeHttpsUrl(effectiveProxyUrl)) {
                            prefs.edit().putBoolean(proxyMarkerKey, true).apply()
                            val res = SecureOtpProxyClient.sendOtpViaProxy(
                                proxyBaseUrl = effectiveProxyUrl,
                                channel = "GMAIL",
                                recipient = cleanEmail,
                                purpose = purpose,
                                playerName = playerName,
                                otpDigits = otpDigits
                            )
                            Triple(res.success, if (res.success) "SENT_AUTO" else res.mode, res.message)
                        } else {
                            val missingHint = if (isAdminPkg) {
                                "❌ Admin Settings -> Direct Gmail SMTP me Sender Gmail aur 16-digit Google App Password dalkar 'SAVE OTP SETTINGS' dabayein."
                            } else {
                                "❌ Game App me Direct SMTP password sync nahi hota. Admin Panel me Option 4 (Apps Script '/exec' URL) ya Option 3 (Firebase Auth) set karein — ya Game App -> Account -> Settings -> App Version (5 taps) me SMTP/API save karein."
                            }
                            Triple(false, "NO_SMTP_CONFIGURED", missingHint)
                        }
                    } else {
                        prefs.edit().putBoolean(proxyMarkerKey, false).apply()
                        val otp = GmailOtpDispatcher.generateNumericOtp(otpDigits)
                        storeHashedEmailOtpChallenge(
                            cleanEmail = cleanEmail,
                            purpose = purpose,
                            otp = otp,
                            digits = otpDigits,
                            expiryMinutes = cfg.gmailOtpExpiryMinutes,
                            providerId = provider.id
                        )
                        val res = GmailOtpDispatcher.sendViaSmtp(
                            rawHost = cfg.gmailSmtpHost,
                            port = cfg.gmailSmtpPort,
                            senderEmail = senderGmail,
                            appPasswordRaw = smtpPwd,
                            recipientEmail = cleanEmail,
                            subject = GmailAlertSender.formatOtpSubject(purpose),
                            body = GmailAlertSender.formatOtpEmailBody(otp, cleanEmail, purpose, playerName, cfg.gmailOtpExpiryMinutes)
                        )
                        Triple(res.success, res.mode, res.message)
                    }
                }

                GmailOtpProviderOption.EMAIL_API -> {
                    val apiKey = getEmailApiKey()
                    val senderEmail = cfg.emailApiSenderEmail.trim()
                        .ifBlank { cfg.adminAlertGmail.trim() }
                        .ifBlank { DEFAULT_ADMIN_ALERT_GMAIL }
                    val effectiveProxyUrl = resolvedOtpProxyUrl()
                    if (apiKey.isBlank()) {
                        if (SecurityCryptoHelper.isSafeHttpsUrl(effectiveProxyUrl)) {
                            prefs.edit().putBoolean(proxyMarkerKey, true).apply()
                            val res = SecureOtpProxyClient.sendOtpViaProxy(
                                proxyBaseUrl = effectiveProxyUrl,
                                channel = "GMAIL",
                                recipient = cleanEmail,
                                purpose = purpose,
                                playerName = playerName,
                                otpDigits = otpDigits
                            )
                            Triple(res.success, if (res.success) "SENT_AUTO" else res.mode, res.message)
                        } else {
                            val missingHint = if (isAdminPkg) {
                                "❌ Admin Settings -> Email API Service (${cfg.emailApiService}) me API Key paste karke 'SAVE OTP SETTINGS' dabayein."
                            } else {
                                "❌ Game App me Email API Key sync nahi hoti. Admin Panel me Option 4 (Apps Script '/exec' URL) ya Option 3 (Firebase Auth) set karein — ya Game App -> Account -> Settings -> App Version (5 taps) me API Key save karein."
                            }
                            Triple(false, "NO_API_CONFIGURED", missingHint)
                        }
                    } else {
                        prefs.edit().putBoolean(proxyMarkerKey, false).apply()
                        val otp = GmailOtpDispatcher.generateNumericOtp(otpDigits)
                        storeHashedEmailOtpChallenge(
                            cleanEmail = cleanEmail,
                            purpose = purpose,
                            otp = otp,
                            digits = otpDigits,
                            expiryMinutes = cfg.gmailOtpExpiryMinutes,
                            providerId = "${provider.id}:${cfg.emailApiService}"
                        )
                        val res = GmailOtpDispatcher.sendViaEmailApi(
                            serviceId = cfg.emailApiService,
                            apiKeyRaw = apiKey,
                            senderEmailRaw = senderEmail,
                            domainOrEndpointRaw = cfg.emailApiDomain,
                            recipientEmailRaw = cleanEmail,
                            subject = GmailAlertSender.formatOtpSubject(purpose),
                            body = GmailAlertSender.formatOtpEmailBody(otp, cleanEmail, purpose, playerName, cfg.gmailOtpExpiryMinutes)
                        )
                        Triple(res.success, res.mode, res.message)
                    }
                }

                GmailOtpProviderOption.FIREBASE_AUTH -> {
                    prefs.edit().putBoolean(proxyMarkerKey, false).apply()
                    val fbRes = FirebaseEmailOtpHelper.sendFirebaseVerificationEmail(
                        email = cleanEmail,
                        password = passwordHint,
                        purpose = purpose
                    )
                    if (fbRes.isSuccess) {
                        Triple(true, "SENT_FIREBASE_AUTH", fbRes.getOrNull() ?: "✅ Firebase email sent!")
                    } else {
                        Triple(false, "FAILED", fbRes.exceptionOrNull()?.message ?: "Firebase email failed")
                    }
                }

                GmailOtpProviderOption.APPS_SCRIPT -> {
                    val effectiveProxyUrl = resolvedOtpProxyUrl()
                    if (!SecurityCryptoHelper.isSafeHttpsUrl(effectiveProxyUrl)) {
                        Triple(
                            false,
                            "NO_API_CONFIGURED",
                            "❌ Admin Panel -> Settings -> Gmail OTP me Option 4 (Apps Script '/exec' URL) save karein — ya Direct Gmail SMTP / Email API chunein."
                        )
                    } else {
                        prefs.edit().putBoolean(proxyMarkerKey, true).apply()
                        val res = SecureOtpProxyClient.sendOtpViaProxy(
                            proxyBaseUrl = effectiveProxyUrl,
                            channel = "GMAIL",
                            recipient = cleanEmail,
                            purpose = purpose,
                            playerName = playerName,
                            otpDigits = otpDigits
                        )
                        Triple(res.success, if (res.success) "SENT_AUTO" else res.mode, res.message)
                    }
                }
            }

            saveWhatsAppOtpLog(
                initialEntry.copy(
                    deliveryStatus = mode,
                    detailMessage = msg
                )
            )
            withContext(Dispatchers.Main) {
                onResult(ok, if (ok) msg else if (msg.startsWith("❌") || msg.startsWith("⚠️")) msg else "⚠️ Gmail OTP error: $msg")
            }
        }
    }

    fun sendTestGmailOtp(targetEmail: String, onResult: (Boolean, String) -> Unit) {
        requestGmailOtp(
            email = targetEmail,
            purpose = "TEST",
            playerName = "Admin Test",
            onResult = onResult
        )
    }

    fun verifyGmailOtp(
        email: String,
        purpose: String,
        enteredOtp: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        val cleanEmail = email.trim().lowercase(Locale.US)
        val cleanOtp = enteredOtp.trim()
        if (!GmailAlertSender.isValidEmail(cleanEmail)) {
            onResult(Result.failure(Exception("Kripya sahi Gmail ID dalein")))
            return
        }

        val provider = GmailOtpProviderOption.fromId(_adminConfig.value.gmailOtpProvider)
        if (provider == GmailOtpProviderOption.FIREBASE_AUTH) {
            scope.launch {
                val res = FirebaseEmailOtpHelper.reloadAndCheckEmailVerified(cleanEmail)
                if (res.isSuccess) {
                    _whatsAppOtpLogs.value.firstOrNull {
                        it.channel == "GMAIL" && it.recipient.equals(cleanEmail, ignoreCase = true) && it.purpose == purpose.uppercase() && !it.verified
                    }?.let { matchingLog ->
                        saveWhatsAppOtpLog(matchingLog.copy(verified = true))
                    }
                }
                withContext(Dispatchers.Main) {
                    onResult(res)
                }
            }
            return
        }

        if (cleanOtp.length !in 4..6 || !cleanOtp.all { it.isDigit() }) {
            onResult(Result.failure(Exception("Kripya Gmail par aaya 4 ya 6-digit OTP dalein")))
            return
        }

        val effectiveProxyUrl = resolvedOtpProxyUrl()
        val challengeDocId = buildOtpChallengeDocId(cleanEmail, purpose)
        val usedProxyFallback = prefs.getBoolean("email_otp_used_proxy_$challengeDocId", false)
        scope.launch(Dispatchers.IO) {
            val res = if ((provider == GmailOtpProviderOption.APPS_SCRIPT || usedProxyFallback) &&
                SecurityCryptoHelper.isSafeHttpsUrl(effectiveProxyUrl)
            ) {
                SecureOtpProxyClient.verifyOtpViaProxy(
                    proxyBaseUrl = effectiveProxyUrl,
                    channel = "GMAIL",
                    recipient = cleanEmail,
                    purpose = purpose,
                    otp = cleanOtp
                )
            } else {
                verifyHashedEmailOtpChallengeSync(cleanEmail, purpose, cleanOtp)
            }

            if (res.isSuccess) {
                _whatsAppOtpLogs.value.firstOrNull {
                    it.channel == "GMAIL" && it.recipient.equals(cleanEmail, ignoreCase = true) && it.purpose == purpose.uppercase() && !it.verified
                }?.let { matchingLog ->
                    saveWhatsAppOtpLog(matchingLog.copy(verified = true))
                }
            }
            withContext(Dispatchers.Main) {
                onResult(res)
            }
        }
    }

    fun loginWithGmailOtp(
        email: String,
        otp: String,
        mobileFallback: String = "",
        onResult: (Result<User>) -> Unit
    ) {
        val cleanEmail = email.trim()
        verifyGmailOtp(cleanEmail, "LOGIN", otp) { verifyRes ->
            if (verifyRes.isFailure) {
                onResult(Result.failure(verifyRes.exceptionOrNull() ?: Exception("Invalid Gmail OTP")))
                return@verifyGmailOtp
            }

            val cleanMob = mobileFallback.filter { it.isDigit() }.takeLast(10)
            val byEmail = _allUsers.value.find { it.email.equals(cleanEmail, ignoreCase = true) }
                ?: run {
                    val savedMobiles = (prefs.getStringSet("registered_user_mobiles", emptySet()) ?: emptySet()) +
                        (prefs.getString("registered_mobiles_csv", "") ?: "").split(",").filter { it.isNotBlank() }
                    savedMobiles.asSequence()
                        .mapNotNull { mob -> loadUserFromPrefs(mob) }
                        .firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }
                }
            val byMob = if (cleanMob.length == 10) {
                loadUserFromPrefs(cleanMob) ?: _allUsers.value.find { it.mobileNumber == cleanMob }
            } else null
            val existing = byEmail ?: byMob

            if (existing != null) {
                if (existing.isFrozen) {
                    onResult(Result.failure(Exception("Account is suspended: ${existing.freezeReason}")))
                    return@verifyGmailOtp
                }
                val updated = if (existing.email.isBlank()) existing.copy(email = cleanEmail) else existing
                updateUserInList(updated)
                _currentUser.value = updated
                prefs.edit().putString("active_session_mobile", updated.mobileNumber).commit()
                logAudit("USER_LOGIN_GMAIL_OTP", updated.mobileNumber, "Real Gmail OTP login ($cleanEmail). Game ID: ${updated.id}")
                syncUserToCloud(updated)
                setupUserDocListener(updated.mobileNumber)
                saveUserLocal(updated)
                onResult(Result.success(updated))
                return@verifyGmailOtp
            }

            if (cleanMob.length == 10) {
                val newUser = User(
                    id = "SG-${Random.nextInt(1000, 9999)}",
                    name = cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() }.ifBlank { "Player ${cleanMob.takeLast(4)}" },
                    mobileNumber = cleanMob,
                    wallet = Wallet(depositBalance = 0.0, winningsBalance = 0.0, bonusBalance = 0.0),
                    vipTier = VipTier.BRONZE,
                    kycStatus = KycStatus.NOT_SUBMITTED,
                    referralCode = "SG${cleanMob.takeLast(5)}",
                    email = cleanEmail,
                    emailAlertsEnabled = true
                )
                _allUsers.value = _allUsers.value + newUser
                _currentUser.value = newUser
                prefs.edit().putString("active_session_mobile", newUser.mobileNumber).commit()
                saveUserLocal(newUser)
                syncUserToCloud(newUser)
                setupUserDocListener(newUser.mobileNumber)
                onResult(Result.success(newUser))
                return@verifyGmailOtp
            }

            onResult(Result.failure(Exception("Is Gmail ($cleanEmail) se koi khata nahi mila. Pehle Sign Up karein ya apna 10-digit Mobile Number bhi dalein.")))
        }
    }

    fun verifySignupOtpAndRegister(
        channel: String, // "NONE", "WHATSAPP", "GMAIL"
        name: String,
        mobile: String,
        pin: String,
        referralCode: String,
        email: String,
        emailAlertsEnabled: Boolean,
        otp: String,
        onResult: (Result<User>) -> Unit
    ) {
        when (channel.uppercase()) {
            "WHATSAPP" -> {
                verifyWhatsAppOtp(mobile, "SIGNUP", otp) { otpCheck ->
                    if (otpCheck.isFailure) {
                        onResult(Result.failure(otpCheck.exceptionOrNull() ?: Exception("Invalid WhatsApp OTP")))
                    } else {
                        onResult(
                            registerUser(
                                name = name,
                                mobile = mobile,
                                pin = pin,
                                referralCode = referralCode,
                                email = email.trim(),
                                emailAlertsEnabled = emailAlertsEnabled
                            )
                        )
                    }
                }
            }
            "GMAIL" -> {
                verifyGmailOtp(email, "SIGNUP", otp) { otpCheck ->
                    if (otpCheck.isFailure) {
                        onResult(Result.failure(otpCheck.exceptionOrNull() ?: Exception("Invalid Gmail OTP")))
                    } else {
                        onResult(
                            registerUser(
                                name = name,
                                mobile = mobile,
                                pin = pin,
                                referralCode = referralCode,
                                email = email.trim(),
                                emailAlertsEnabled = emailAlertsEnabled
                            )
                        )
                    }
                }
            }
            else -> {
                onResult(
                    registerUser(
                        name = name,
                        mobile = mobile,
                        pin = pin,
                        referralCode = referralCode,
                        email = email.trim(),
                        emailAlertsEnabled = emailAlertsEnabled
                    )
                )
            }
        }
    }

    fun completeSmsOtpLogin(mobile: String): Result<User> {
        val cleanMobile = mobile.filter { it.isDigit() }.takeLast(10)
        if (cleanMobile.length != 10) {
            return Result.failure(Exception("Please enter a valid 10-digit mobile number"))
        }
        val saved = loadUserFromPrefs(cleanMobile)
        val existing = saved ?: _allUsers.value.find { it.mobileNumber == cleanMobile }
        if (existing != null) {
            if (existing.isFrozen) {
                return Result.failure(Exception("Account is suspended: ${existing.freezeReason}"))
            }
            val loggedIn = saved ?: existing
            updateUserInList(loggedIn)
            _currentUser.value = loggedIn
            prefs.edit()
                .putString("active_session_mobile", loggedIn.mobileNumber)
                .putString("last_biometric_mobile", loggedIn.mobileNumber)
                .commit()
            _lastBiometricMobile.value = loggedIn.mobileNumber
            logAudit("USER_LOGIN_SMS_OTP", loggedIn.mobileNumber, "Firebase SMS OTP login. Game ID: ${loggedIn.id}")
            syncUserToCloud(loggedIn)
            setupUserDocListener(loggedIn.mobileNumber)
            saveUserLocal(loggedIn)
            return Result.success(loggedIn)
        }
        return loginWithMobile(cleanMobile, "Player ${cleanMobile.takeLast(4)}")
    }

    fun sendTestWhatsAppOtp(mobile: String, onResult: (Boolean, String, String) -> Unit) {
        val cleanMobile = mobile.filter { it.isDigit() }.takeLast(10)
        if (!WhatsAppOtpSender.isValidIndianMobile(cleanMobile)) {
            onResult(false, "Kripya valid 10-digit WhatsApp number dalein", "")
            return
        }
        val cfg = _adminConfig.value
        val effectiveProxyUrl = resolvedOtpProxyUrl()
        val effectiveCfg = if (cfg.otpBackendProxyUrl.isBlank() && effectiveProxyUrl.isNotBlank()) {
            cfg.copy(otpBackendProxyUrl = effectiveProxyUrl)
        } else cfg
        scope.launch {
            val res = WhatsAppOtpSender.sendOtpViaApi(effectiveCfg, cleanMobile, "TEST", "Admin Test")
            saveWhatsAppOtpLog(
                WhatsAppOtpLog(
                    id = "WAOTP-TEST-${System.currentTimeMillis() % 100000}",
                    mobile = cleanMobile,
                    purpose = "TEST",
                    otpCode = "****",
                    playerName = "Admin Test",
                    messagePreview = "Admin Test WhatsApp OTP to +91 $cleanMobile",
                    deliveryStatus = res.mode,
                    detailMessage = res.message,
                    channel = "WHATSAPP",
                    recipient = "+91 $cleanMobile"
                )
            )
            withContext(Dispatchers.Main) {
                onResult(res.success, res.message, "")
            }
        }
    }

    fun updateSystemBroadcast(title: String, message: String, isEnabled: Boolean) {
        _adminConfig.value = _adminConfig.value.copy(
            broadcast = SystemBroadcast(
                id = "BC-${System.currentTimeMillis() % 10000}",
                title = title,
                message = message,
                isEnabled = isEnabled
            )
        )
        writeAdminConfigFields(
            hashMapOf(
                "broadcastMessage" to message,
                "broadcastTitle" to title,
                "broadcastEnabled" to isEnabled
            )
        )
        logAudit("BROADCAST_UPDATE", "Notice", "$title: $message")
        if (isEnabled && message.isNotBlank()) {
            pushInAppNotification(
                title = "📢 ${title.ifBlank { "Official Notice" }}",
                message = message,
                category = InAppNotificationCategory.SECURITY,
                badgeText = "ADMIN"
            )
        }
    }

    fun verifyAdminPin(enteredPin: String): Boolean {
        val now = System.currentTimeMillis()
        if (now < adminLockoutUntilMs) {
            return false
        }
        val clean = enteredPin.trim()
        val storedHash = prefs.getString("master_pin_hash", null)
        val matched = when {
            SecurityCryptoHelper.isHashedPin(storedHash) -> SecurityCryptoHelper.verifyPin(clean, storedHash)
            else -> SecurityCryptoHelper.verifyPin(clean, _adminConfig.value.masterPin)
        }
        if (matched) {
            adminFailedAttempts = 0
            adminLockoutUntilMs = 0L
            prefs.edit()
                .putInt("admin_pin_failed_attempts", 0)
                .putLong("admin_pin_lockout_until", 0L)
                .apply()
            return true
        } else {
            adminFailedAttempts += 1
            if (adminFailedAttempts >= maxAdminPinAttempts) {
                adminLockoutUntilMs = now + adminLockoutDurationMs
                logAudit("ADMIN_PIN_LOCKOUT", "Security", "Admin PIN locked for 60s after $adminFailedAttempts failed attempts")
            }
            prefs.edit()
                .putInt("admin_pin_failed_attempts", adminFailedAttempts)
                .putLong("admin_pin_lockout_until", adminLockoutUntilMs)
                .apply()
            return false
        }
    }

    fun resetAdminPin(newPin: String): Boolean {
        val clean = newPin.trim()
        if (clean.length == 4 && clean.all { it.isDigit() }) {
            val hashed = SecurityCryptoHelper.hashPin(clean)
            adminFailedAttempts = 0
            adminLockoutUntilMs = 0L
            prefs.edit()
                .putString("master_pin_hash", hashed)
                .remove("master_pin")
                .putInt("admin_pin_failed_attempts", 0)
                .putLong("admin_pin_lockout_until", 0L)
                .apply()
            _adminConfig.value = _adminConfig.value.copy(masterPin = hashed)
            syncAdminConfigToCloud()
            logAudit("ADMIN_PIN_CHANGE", "Security", "Admin PIN securely hashed, updated & synced to cloud")
            return true
        }
        return false
    }

    // =========================================================================
    // 9 NEW REAL-MONEY GAMES ENGINES
    // =========================================================================

    // 1. LUCKY FRUITS SLOT
    fun playFruitsSlot(betAmount: Double, onResult: (FruitsSlotResult) -> Unit): Boolean {
        val user = _currentUser.value ?: return false
        if (user.wallet.totalBalance < betAmount || betAmount <= 0) return false
        val deducted = deductBetAmount(betAmount, "Lucky Fruits Slot Spin")
        if (!deducted) return false

        val symbols = listOf(
            FruitsSlotSymbol(1, "Cherry", "🍒", 2.0, 0xFFFF1744),
            FruitsSlotSymbol(2, "Lemon", "🍋", 3.0, 0xFFFFEA00),
            FruitsSlotSymbol(3, "Orange", "🍊", 5.0, 0xFFFF9100),
            FruitsSlotSymbol(4, "Grapes", "🍇", 10.0, 0xFF9C27B0),
            FruitsSlotSymbol(5, "Watermelon", "🍉", 20.0, 0xFF00E676),
            FruitsSlotSymbol(6, "Bell", "🔔", 50.0, 0xFFFFD700),
            FruitsSlotSymbol(7, "Lucky 7", "7️⃣", 100.0, 0xFFFF3D00)
        )

        val mode = _adminConfig.value.fruitsOutcomeMode
        val isStealth = _adminConfig.value.nonAviatorMasterMode == "RANDOM_STEALTH"
        val reels: List<FruitsSlotSymbol> = when (mode) {
            "JACKPOT_777" -> listOf(symbols[6], symbols[6], symbols[6])
            "WATERMELON" -> listOf(symbols[4], symbols[4], symbols[4])
            "FORCE_LOSS" -> if (isStealth) {
                val s = symbols.shuffled().take(3)
                listOf(s[0], s[0], s[1]) // Realistic near-miss: 2 matching fruits + 1 miss!
            } else {
                listOf(symbols[0], symbols[1], symbols[2])
            }
            else -> {
                val r = Random.nextDouble()
                if (r < 0.35) {
                    val pick = if (r < 0.05) symbols.random() else symbols.take(4).random()
                    listOf(pick, pick, pick)
                } else {
                    listOf(symbols.random(), symbols.random(), symbols.random()).let {
                        if (it[0] == it[1] && it[1] == it[2]) listOf(symbols[0], symbols[1], symbols[2]) else it
                    }
                }
            }
        }

        val isWin = (reels[0].id == reels[1].id && reels[1].id == reels[2].id)
        val winMultiplier = if (isWin) reels[0].multiplier else 0.0
        val winAmount = String.format("%.2f", betAmount * winMultiplier).toDouble()

        if (winAmount > 0) {
            recordWin(winAmount, "Lucky Fruits (${reels[0].name} 3x)")
        } else {
            recordLoss(betAmount, "Lucky Fruits Spin")
        }
        playGameSound()
        val result = FruitsSlotResult(
            reels = reels,
            isWin = isWin,
            winAmount = winAmount,
            lineDesc = if (isWin) "JACKPOT! 3x ${reels[0].emoji} (${reels[0].multiplier}x)" else "No match! Try next spin"
        )
        onResult(result)
        return true
    }

    // 2. GOLDEN EAGLE MULTIPLIER
    fun playGoldenEagle(betAmount: Double, targetCashout: Double, onResult: (GoldenEagleResult) -> Unit): Boolean {
        val user = _currentUser.value ?: return false
        if (user.wallet.totalBalance < betAmount || betAmount <= 0) return false
        val deducted = deductBetAmount(betAmount, "Golden Eagle Bet")
        if (!deducted) return false

        val config = _adminConfig.value
        val crashAt = when (config.eagleRigMode) {
            "HIGH_FLY" -> Random.nextDouble(5.0, 18.0)
            "EARLY_CRASH" -> if (config.nonAviatorMasterMode == "RANDOM_STEALTH") {
                if (targetCashout > 1.18) {
                    Random.nextDouble(1.06, (targetCashout - 0.05).coerceIn(1.14, 1.92))
                } else {
                    Random.nextDouble(1.02, 1.14)
                }
            } else {
                Random.nextDouble(1.05, 1.25)
            }
            else -> config.eagleCrashTarget.takeIf { it > 1.0 } ?: Random.nextDouble(1.10, 6.0)
        }
        val formattedCrash = String.format("%.2f", crashAt).toDouble()
        val didWin = targetCashout <= formattedCrash
        val winAmt = if (didWin) String.format("%.2f", betAmount * targetCashout).toDouble() else 0.0

        if (winAmt > 0) {
            recordWin(winAmt, "Golden Eagle Soar (${targetCashout}x)")
        } else {
            recordLoss(betAmount, "Golden Eagle Dived at ${formattedCrash}x")
        }
        playGameSound()
        onResult(GoldenEagleResult(formattedCrash, if (didWin) targetCashout else null, winAmt, didWin))
        return true
    }

    // 3. CHICKEN ROLL / CHICKEN ROAD
    fun playChickenRoadCashout(betAmount: Double, reachedLane: Int, multiplier: Double): Double? {
        val winnings = String.format("%.2f", betAmount * multiplier).toDouble()
        recordWin(winnings, "Chicken Roll Cashout (Lane $reachedLane @ ${multiplier}x)")
        playGameSound()
        return winnings
    }

    // 4. MINES PRO
    fun cashoutMines(betAmount: Double, multiplier: Double, gemsFound: Int): Double? {
        val winnings = String.format("%.2f", betAmount * multiplier).toDouble()
        recordWin(winnings, "Mines Pro Cashout ($gemsFound Gems @ ${multiplier}x)")
        playGameSound()
        return winnings
    }

    // 5. SMARTSOFT BALLOON
    fun cashoutBalloon(betAmount: Double, multiplier: Double): Double? {
        val winnings = String.format("%.2f", betAmount * multiplier).toDouble()
        recordWin(winnings, "Balloon Game Cashout (${multiplier}x)")
        playGameSound()
        return winnings
    }

    // 6. FORTUNE CATCH
    fun playFortuneCatch(betAmount: Double, onResult: (FortunePrizeItem, Double) -> Unit): Boolean {
        val user = _currentUser.value ?: return false
        if (user.wallet.totalBalance < betAmount || betAmount <= 0) return false
        val deducted = deductBetAmount(betAmount, "Fortune Catch Claw Bet")
        if (!deducted) return false

        val prizes = listOf(
            FortunePrizeItem(1, "Golden Coin", "🪙", 1.5, 0xFFFFB300),
            FortunePrizeItem(2, "Silver Bar", "🥈", 2.0, 0xFFCFD8DC),
            FortunePrizeItem(3, "Lucky Ingot", "🏺", 3.0, 0xFFFFD700),
            FortunePrizeItem(4, "Ruby Gem", "💎", 5.0, 0xFFFF1744),
            FortunePrizeItem(5, "Gold Chest", "👑", 10.0, 0xFFFF6D00),
            FortunePrizeItem(6, "Missed / Empty", "❌", 0.0, 0xFF64748B)
        )

        val cfg = _adminConfig.value
        val fcMode = cfg.fortuneCatchOutcomeMode.ifBlank {
            if (cfg.fortuneCatchPlayerWins) "PLAYER_WIN" else "HOUSE_WIN"
        }
        val picked = when (fcMode) {
            "PLAYER_WIN" -> if (cfg.fortuneCatchMultiplier >= 10.0) prizes[4] else prizes[3]
            "HOUSE_WIN" -> prizes[5]
            else -> {
                val targetMult = cfg.fortuneCatchMultiplier
                when (targetMult) {
                    10.0 -> prizes[4]
                    5.0 -> prizes[3]
                    3.0 -> prizes[2]
                    2.0 -> prizes[1]
                    1.5 -> prizes[0]
                    else -> prizes.random()
                }
            }
        }

        val winnings = String.format("%.2f", betAmount * picked.multiplier).toDouble()
        if (winnings > 0) {
            recordWin(winnings, "Fortune Catch (${picked.name})")
        } else {
            recordLoss(betAmount, "Fortune Catch Missed")
        }
        playGameSound()
        onResult(picked, winnings)
        return true
    }

    // 7. ROLLX SPIN & WIN (1.5 - 1.8 - 2.0 - 2.5 - 0.5 - 8 - 0)
    fun playRollxSpin(betAmount: Double, onResult: (RollxSector, Double) -> Unit): Boolean {
        val user = _currentUser.value ?: return false
        if (user.wallet.totalBalance < betAmount || betAmount <= 0) return false
        val deducted = deductBetAmount(betAmount, "Rolex Spin Bet")
        if (!deducted) return false

        val sectors = listOf(
            RollxSector(1, "Oyster 1.5X", 1.5, 0xFF2979FF, "1.5X"),
            RollxSector(2, "Datejust 1.8X", 1.8, 0xFF00BCD4, "1.8X"),
            RollxSector(3, "Explorer 2.0X", 2.0, 0xFF00E676, "2.0X"),
            RollxSector(4, "Submariner 2.5X", 2.5, 0xFFFFAB00, "2.5X"),
            RollxSector(5, "Half Back 0.5X", 0.5, 0xFFFF6D00, "0.5X"),
            RollxSector(6, "Day-Date 8X VIP", 8.0, 0xFFFFD700, "8X"),
            RollxSector(7, "Zero Loss 0X", 0.0, 0xFFFF1744, "0X")
        )

        val cfg = _adminConfig.value
        val rollxMode = cfg.rollxSpinOutcomeMode.ifBlank {
            if (cfg.rollxSpinPlayerWins) "PLAYER_WIN" else "HOUSE_WIN"
        }
        val picked = when (rollxMode) {
            "PLAYER_WIN" -> {
                val targetSectorIndex = (cfg.rollxSpinWinningSector - 1).coerceIn(0, 6)
                val chosen = sectors[targetSectorIndex]
                if (chosen.multiplier > 0) chosen else sectors[5] // 8X VIP fallback
            }
            "HOUSE_WIN" -> if (cfg.nonAviatorMasterMode == "RANDOM_STEALTH" && Random.nextDouble() < 0.30) {
                sectors[4] // 0.5X Half Back stealth partial loss
            } else {
                sectors[6] // 0X Loss (House Wins)
            }
            else -> sectors.random()
        }

        val winnings = String.format("%.2f", betAmount * picked.multiplier).toDouble()
        if (winnings > 0) {
            recordWin(winnings, "Rolex Spin: ${picked.rewardTag}")
        } else {
            recordLoss(betAmount, "Rolex Spin: 0X Loss")
        }
        playGameSound()
        onResult(picked, winnings)
        return true
    }

    // 8. MULTI HOT 5 SLOT
    fun playMultiHot5(betAmount: Double, onResult: (List<HotSymbol>, Double, Int) -> Unit): Boolean {
        val user = _currentUser.value ?: return false
        if (user.wallet.totalBalance < betAmount || betAmount <= 0) return false
        val deducted = deductBetAmount(betAmount, "Multi Hot 5 Spin Bet")
        if (!deducted) return false

        val symbols = listOf(
            HotSymbol(1, "Hot Cherry", "🍒", 1.5, 0xFFFF1744),
            HotSymbol(2, "Hot Lemon", "🍋", 2.0, 0xFFFFEA00),
            HotSymbol(3, "Hot Plum", "🍇", 3.0, 0xFF9C27B0),
            HotSymbol(4, "Hot Orange", "🍊", 4.0, 0xFFFF9100),
            HotSymbol(5, "Burning Bell", "🔔", 8.0, 0xFFFFD700),
            HotSymbol(6, "Fiery Star", "⭐", 15.0, 0xFFFFAB00),
            HotSymbol(7, "Flaming 7", "🔥7️⃣", 50.0, 0xFFFF3D00)
        )

        val mode = _adminConfig.value.multiHot5Mode
        val isStealthHot5 = _adminConfig.value.nonAviatorMasterMode == "RANDOM_STEALTH"
        val reels: List<HotSymbol> = when (mode) {
            "WIN_ALL_5" -> listOf(symbols[6], symbols[6], symbols[6], symbols[6], symbols[6])
            "FORCE_LOSS" -> if (isStealthHot5) {
                val s = symbols.shuffled().take(4)
                listOf(s[0], s[1], s[0], s[2], s[3]) // Realistic 2-match near miss
            } else {
                listOf(symbols[0], symbols[1], symbols[2], symbols[3], symbols[4])
            }
            else -> {
                val r = Random.nextDouble()
                if (r < 0.38) {
                    val winSym = if (r < 0.08) symbols.last() else symbols.take(4).random()
                    listOf(winSym, winSym, winSym, symbols.random(), symbols.random())
                } else {
                    List(5) { symbols.random() }
                }
            }
        }

        val matchingCount = reels.groupBy { it.id }.values.maxOf { it.size }
        val winningSymbol = reels.groupBy { it.id }.maxByOrNull { it.value.size }?.value?.first()
        val isWin = matchingCount >= 3
        val multiplier = if (isWin && winningSymbol != null) {
            winningSymbol.multiplier * (if (matchingCount == 5) 3.0 else if (matchingCount == 4) 1.8 else 1.0)
        } else 0.0

        val winnings = String.format("%.2f", betAmount * multiplier).toDouble()
        if (winnings > 0) {
            recordWin(winnings, "Multi Hot 5 Win ($matchingCount of ${winningSymbol?.name})")
        } else {
            recordLoss(betAmount, "Multi Hot 5 Spin")
        }
        playGameSound()
        onResult(reels, winnings, matchingCount)
        return true
    }

    // 9. MINE ISLAND
    fun playMineIslandCashout(betAmount: Double, islandIndex: Int, multiplier: Double): Double? {
        val winnings = String.format("%.2f", betAmount * multiplier).toDouble()
        recordWin(winnings, "Mine Island Cashout (Island $islandIndex @ ${multiplier}x)")
        playGameSound()
        return winnings
    }

    // =========================================================================
    // INTERNAL UTILITIES
    // =========================================================================

    fun deductBetAmount(amount: Double, reason: String, recordLiveBet: Boolean = true): Boolean {
        val user = _currentUser.value ?: return false
        if (user.wallet.totalBalance < amount || amount <= 0.0) return false
        evaluateNonAviatorStealthOnBet(amount, reason)
        var remaining = amount

        // 1. Deduct from Winnings Balance first (विनिंग प्राइज / विनिंग बैलेंस पहले कटेगा)
        val winningsDeduct = Math.min(user.wallet.winningsBalance, remaining)
        remaining -= winningsDeduct

        // 2. Then deduct from Deposit Balance
        val depositDeduct = Math.min(user.wallet.depositBalance, remaining)
        remaining -= depositDeduct

        // 3. Then deduct from Bonus Balance
        val bonusDeduct = Math.min(user.wallet.bonusBalance, remaining)
        remaining -= bonusDeduct

        val updatedWallet = Wallet(
            depositBalance = user.wallet.depositBalance - depositDeduct,
            winningsBalance = user.wallet.winningsBalance - winningsDeduct,
            bonusBalance = user.wallet.bonusBalance - bonusDeduct
        )

        val betNow = System.currentTimeMillis()
        val updatedUser = user.copy(
            wallet = updatedWallet,
            totalGamesPlayed = user.totalGamesPlayed + 1,
            lastBetAtMs = betNow,
            lastActiveAtMs = betNow,
            isInBackground = false
        )
        _currentUser.value = updatedUser
        _activeFlightUserLastBetAtMs.value = betNow
        _activeFlightUserLastActiveAtMs.value = betNow
        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)
        saveUserLocal(updatedUser)

        addTransaction(
            TransactionRecord(
                id = "BET-${Random.nextInt(10000, 99999)}",
                userName = user.name,
                userMobile = user.mobileNumber,
                type = TransactionType.GAME_BET,
                amount = amount,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Game Wallet",
                remarks = reason
            )
        )

        if (!recordLiveBet) {
            return true
        }

        // Parse Game Name from Reason
        val gameDisplayName = when {
            reason.contains("Hot Cricket", ignoreCase = true) -> "🏏 Hot Cricket Crash"
            reason.contains("TrainX", ignoreCase = true) -> "🚂 TrainX Crash"
            reason.contains("Tornado Roulette", ignoreCase = true) -> "🌪️ Tornado Roulette"
            reason.contains("Blackjack", ignoreCase = true) -> "🃏 Blackjack 21 Royal"
            reason.contains("Texas Hold", ignoreCase = true) || reason.contains("Texas Poker", ignoreCase = true) -> "♠️ Texas Hold'em Poker"
            reason.contains("Mini Roulette", ignoreCase = true) -> "🎡 Mini Roulette"
            reason.contains("Poker Roulette", ignoreCase = true) -> "♠️ Poker Roulette"
            reason.contains("Triple Chance", ignoreCase = true) -> "🎯 Triple Chance"
            reason.contains("Fish Prawn Crab", ignoreCase = true) -> "🦀 Fish Prawn Crab 2"
            reason.contains("Bicho", ignoreCase = true) -> "🦁 Bicho Lottery"
            reason.contains("CarX", ignoreCase = true) -> "🏁 CarX Nitro"
            reason.contains("Rollx Pro", ignoreCase = true) || reason.contains("Rollx Smart", ignoreCase = true) -> "🟢 Rollx Wheel Pro"
            reason.contains("Aviator", ignoreCase = true) -> "✈️ Spribe Aviator"
            reason.contains("Balloon", ignoreCase = true) -> "🎈 SmartSoft Balloon"
            reason.contains("Mines", ignoreCase = true) -> "💎 Mines Pro"
            reason.contains("Chicken", ignoreCase = true) -> "🐔 Chicken Road"
            reason.contains("Eagle", ignoreCase = true) -> "🦅 Golden Eagle"
            reason.contains("Fruit", ignoreCase = true) -> "🍉 Lucky Fruits Slot"
            reason.contains("Multi Hot", ignoreCase = true) -> "🔥 Multi Hot 5"
            reason.contains("Mine Island", ignoreCase = true) -> "🏝️ Mine Island"
            reason.contains("Fortune Catch", ignoreCase = true) -> "🦾 Fortune Catch"
            reason.contains("Rollx", ignoreCase = true) -> "👑 Rollx Spin"
            reason.contains("Parity", ignoreCase = true) || reason.contains("Color", true) -> "🎨 Color Prediction"
            reason.contains("Big Small", ignoreCase = true) || reason.contains("Wingo", ignoreCase = true) -> "🔢 Wingo 30s"
            reason.contains("Teen Patti", ignoreCase = true) -> "🃏 Teen Patti"
            reason.contains("Dragon", ignoreCase = true) || reason.contains("Tiger", ignoreCase = true) || reason.contains("Bet on ", ignoreCase = true) -> "🐉 Dragon vs Tiger"
            reason.contains("Live Casino", ignoreCase = true) -> "🎰 Live Casino"
            reason.contains("Ludo", ignoreCase = true) -> "🎲 Ludo 1v1"
            reason.contains("Cricket", ignoreCase = true) -> "🏏 Cricket Betting"
            reason.contains("Fantasy", ignoreCase = true) -> "🏆 Fantasy Cricket"
            reason.contains("Car", ignoreCase = true) -> "🏎️ Car Racing"
            reason.contains("Spin", ignoreCase = true) -> "🎡 51CLUB Spin"
            else -> "🎮 Live Game"
        }

        // Live Real Player Bet Recording for Master Admin Panel
        val betId = "BET_${System.currentTimeMillis()}_${user.id.takeLast(4)}"
        val postBetMrp = updatedUser.wallet.totalBalance
        val liveRecord = AviatorLiveBetRecord(
            betId = betId,
            userId = user.id,
            userName = user.name,
            userMobile = user.mobileNumber,
            amount = amount,
            status = "ACTIVE",
            timestamp = System.currentTimeMillis(),
            isRealPlayer = true,
            gameName = gameDisplayName,
            betDetails = reason,
            userWalletMrp = postBetMrp
        )
        _liveAviatorBets.value = (listOf(liveRecord) + _liveAviatorBets.value.filter { it.betId != liveRecord.betId }).take(50)

        // Real-Time Sync to Firestore so Admin on other phone sees bet INSTANTLY
        firestore?.collection("aviatorBets")?.document(betId)?.set(
            hashMapOf(
                "betId" to betId,
                "userId" to user.id,
                "userName" to user.name,
                "userMobile" to user.mobileNumber,
                "amount" to amount,
                "status" to "ACTIVE",
                "timestamp" to liveRecord.timestamp,
                "isRealPlayer" to true,
                "gameName" to gameDisplayName,
                "betDetails" to reason,
                "userWalletMrp" to postBetMrp
            )
        )

        return true
    }

    fun deductBet(amount: Double, reason: String): Boolean = deductBetAmount(amount, reason)

    fun recordLoss(amount: Double, reason: String) {
        val user = _currentUser.value ?: return
        val updatedUser = user.copy(
            totalLostAmount = user.totalLostAmount + amount,
            winStreak = 0,
            totalGamesPlayed = user.totalGamesPlayed + 1
        )
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)

        // Update active bet status to CRASHED / LOST in Admin view and Firestore
        _liveAviatorBets.value = _liveAviatorBets.value.map { b ->
            if (b.userMobile == user.mobileNumber && b.status == "ACTIVE") {
                firestore?.collection("aviatorBets")?.document(b.betId)?.update(
                    mapOf("status" to "CRASHED")
                )
                b.copy(status = "CRASHED")
            } else b
        }
    }

    fun recordWin(amount: Double, reason: String) {
        val safeAmt = sanitizeMoney(amount)
        if (safeAmt <= 0.0) return
        val isAviatorWin = reason.contains("Aviator", ignoreCase = true) && !reason.contains("Car Racing", ignoreCase = true)
        if (!isAviatorWin && nonAviatorStealthBaitActive && _adminConfig.value.nonAviatorMasterMode == "RANDOM_STEALTH") {
            nonAviatorStealthBaitActive = false
            _adminConfig.value = buildNonAviatorGamesUpdatedConfig(
                base = _adminConfig.value,
                masterMode = "RANDOM_STEALTH",
                perRoundMode = "RANDOM_STEALTH"
            )
        }
        val user = _currentUser.value ?: return
        val updatedWallet = user.wallet.copy(
            winningsBalance = sanitizeMoney(sanitizeMoney(user.wallet.winningsBalance) + safeAmt)
        )
        val updatedUser = user.copy(
            wallet = updatedWallet,
            totalWonAmount = sanitizeMoney(sanitizeMoney(user.totalWonAmount) + safeAmt),
            winStreak = user.winStreak + 1,
            totalGamesPlayed = user.totalGamesPlayed + 1
        )
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)

        // Update active bet status to CASHED_OUT / WON in Admin view and Firestore
        _liveAviatorBets.value = _liveAviatorBets.value.map { b ->
            if (b.userMobile == user.mobileNumber && b.status == "ACTIVE") {
                val mult = if (b.amount > 0) amount / b.amount else 1.0
                firestore?.collection("aviatorBets")?.document(b.betId)?.update(
                    mapOf("status" to "CASHED_OUT", "winAmount" to amount, "cashedOutMultiplier" to mult)
                )
                b.copy(status = "CASHED_OUT", winAmount = amount, cashedOutMultiplier = mult)
            } else b
        }

        addTransaction(
            TransactionRecord(
                id = "WIN-${Random.nextInt(10000, 99999)}",
                userName = user.name,
                userMobile = user.mobileNumber,
                type = TransactionType.GAME_WIN,
                amount = amount,
                status = TransactionStatus.APPROVED,
                paymentMethod = reason,
                remarks = "Credited to winnings wallet: $reason"
            )
        )
        playGameSound()
    }

    private fun updateUserInList(user: User) {
        val exists = _allUsers.value.any { it.mobileNumber == user.mobileNumber }
        _allUsers.value = if (exists) {
            _allUsers.value.map {
                if (it.mobileNumber == user.mobileNumber) user else it
            }
        } else {
            sortUsersForDisplay(_allUsers.value + user)
        }
        val cur = _currentUser.value
        if (cur != null && cur.mobileNumber == user.mobileNumber) {
            _currentUser.value = user
        }
        saveUserLocal(user)
    }

    fun addTransaction(txn: TransactionRecord) {
        val updated = (listOf(txn) + _transactions.value.filter { it.id != txn.id })
            .sortedByDescending { it.timestamp }
            .take(300)
        _transactions.value = updated
        saveTransactionsLocal(updated)
        syncTransactionToCloud(txn)
    }

    private fun addTransactionsBatch(newTxns: List<TransactionRecord>) {
        if (newTxns.isEmpty()) return
        val newIds = newTxns.map { it.id }.toSet()
        val updated = (newTxns + _transactions.value.filter { it.id !in newIds })
            .sortedByDescending { it.timestamp }
            .take(300)
        _transactions.value = updated
        saveTransactionsLocal(updated)
        newTxns.forEach { syncTransactionToCloud(it) }
    }

    private fun syncTransactionToCloud(txn: TransactionRecord) {
        val fs = firestore ?: return
        val map = hashMapOf(
            "id" to txn.id,
            "userName" to txn.userName,
            "userMobile" to txn.userMobile,
            "type" to txn.type.name,
            "amount" to txn.amount,
            "status" to txn.status.name,
            "paymentMethod" to txn.paymentMethod,
            "utrNumber" to txn.utrNumber,
            "remarks" to txn.remarks,
            "timestamp" to txn.timestamp,
            "bankAccountNumber" to txn.bankAccountNumber,
            "bankIfsc" to txn.bankIfsc,
            "bankHolderName" to txn.bankHolderName,
            "upiId" to txn.upiId,
            "receiptImageBase64" to txn.receiptImageBase64,
            "gstCharge" to txn.gstCharge,
            "netPayout" to txn.netPayout,
            "agentRemark" to txn.agentRemark
        )
        fs.collection("transactions").document(txn.id).set(map, SetOptions.merge())
            .addOnSuccessListener {
                _isCloudConnected.value = true
                _cloudSyncError.value = null
            }
            .addOnFailureListener { e ->
                Log.e("GameRepo", "syncTransactionToCloud failed: ${e.message}")
                _cloudSyncError.value = e.localizedMessage ?: "Transaction cloud sync failed"
            }
    }

    data class AppStorageStats(
        val cacheBytes: Long,
        val prefsBytes: Long
    ) {
        val cacheMb: Double get() = cacheBytes / (1024.0 * 1024.0)
        val prefsMb: Double get() = prefsBytes / (1024.0 * 1024.0)
        val totalMb: Double get() = (cacheBytes + prefsBytes) / (1024.0 * 1024.0)
    }

    private fun directoryByteSize(dir: java.io.File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return try {
            if (dir.isFile) dir.length()
            else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } catch (_: Exception) {
            0L
        }
    }

    fun getAppStorageStats(): AppStorageStats {
        val cacheTotal = directoryByteSize(context.cacheDir) +
            directoryByteSize(context.externalCacheDir) +
            directoryByteSize(context.codeCacheDir)
        val prefsDir = java.io.File(context.applicationInfo.dataDir, "shared_prefs")
        val prefsTotal = directoryByteSize(prefsDir)
        return AppStorageStats(cacheBytes = cacheTotal, prefsBytes = prefsTotal)
    }

    fun clearAppStorageCache(): Long {
        val before = getAppStorageStats()
        try {
            com.example.util.LuxuryImageLoader.clearDiskCache(context)
        } catch (_: Exception) {}
        listOfNotNull(
            context.cacheDir,
            context.externalCacheDir
        ).forEach { dir ->
            try {
                dir.listFiles()?.forEach { child ->
                    child.deleteRecursively()
                }
            } catch (_: Exception) {}
        }
        // Trim cached receipt Base64 payloads and old logs from SharedPreferences while preserving balances & session
        val currentTxns = _transactions.value
        var keptReceipts = 0
        val trimmedTxns = currentTxns.take(100).map { txn ->
            if (txn.receiptImageBase64.isNotBlank() && keptReceipts < 3 && txn.receiptImageBase64.length <= 140_000) {
                keptReceipts++
                txn
            } else if (txn.receiptImageBase64.isNotBlank()) {
                txn.copy(receiptImageBase64 = "")
            } else {
                txn
            }
        }
        _transactions.value = trimmedTxns
        saveTransactionsLocal(trimmedTxns)
        _auditLogs.value = _auditLogs.value.take(25)
        _emailAlertLogs.value = _emailAlertLogs.value.take(20)
        _whatsAppOtpLogs.value = _whatsAppOtpLogs.value.take(20)
        synchronized(userPersistCacheLock) {
            lastSavedUserSnapshot.clear()
            lastSavedPinHashCache.clear()
            knownRegisteredMobilesCache = null
        }
        prefs.edit().commit()
        val after = getAppStorageStats()
        return ((before.cacheBytes + before.prefsBytes) - (after.cacheBytes + after.prefsBytes)).coerceAtLeast(0L)
    }

    @Volatile
    private var lastSavedTransactionsJson: String? = null

    private fun saveTransactionsLocal(list: List<TransactionRecord>, maxReceiptsToPersist: Int = 3) {
        val arr = JSONArray()
        var savedReceiptCount = 0
        list.take(100).forEach { txn ->
            val obj = JSONObject().apply {
                put("id", txn.id)
                put("userName", txn.userName)
                put("userMobile", txn.userMobile)
                put("type", txn.type.name)
                put("amount", txn.amount)
                put("status", txn.status.name)
                put("paymentMethod", txn.paymentMethod)
                put("utrNumber", txn.utrNumber)
                put("remarks", txn.remarks)
                put("timestamp", txn.timestamp)
                put("bankAccountNumber", txn.bankAccountNumber)
                put("bankIfsc", txn.bankIfsc)
                put("bankHolderName", txn.bankHolderName)
                put("upiId", txn.upiId)
                put("gstCharge", txn.gstCharge)
                put("netPayout", txn.netPayout)
                put("agentRemark", txn.agentRemark)
                if (txn.receiptImageBase64.isNotBlank() &&
                    txn.receiptImageBase64.length <= 120_000 &&
                    savedReceiptCount < maxReceiptsToPersist
                ) {
                    put("receiptImageBase64", txn.receiptImageBase64)
                    savedReceiptCount++
                }
            }
            arr.put(obj)
        }
        val jsonStr = arr.toString()
        if (jsonStr != lastSavedTransactionsJson) {
            lastSavedTransactionsJson = jsonStr
            prefs.edit().putString("transactions_json", jsonStr).apply()
        }
    }

    private fun deserializeTransactions(raw: String?): List<TransactionRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<TransactionRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isBlank()) continue
                val type = try {
                    TransactionType.valueOf(obj.optString("type", TransactionType.DEPOSIT.name))
                } catch (_: Exception) {
                    TransactionType.DEPOSIT
                }
                val status = try {
                    TransactionStatus.valueOf(obj.optString("status", TransactionStatus.APPROVED.name))
                } catch (_: Exception) {
                    TransactionStatus.APPROVED
                }
                result.add(
                    TransactionRecord(
                        id = id,
                        userName = obj.optString("userName", ""),
                        userMobile = obj.optString("userMobile", ""),
                        type = type,
                        amount = obj.optDouble("amount", 0.0),
                        status = status,
                        paymentMethod = obj.optString("paymentMethod", "UPI"),
                        utrNumber = obj.optString("utrNumber", ""),
                        remarks = obj.optString("remarks", ""),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        bankAccountNumber = obj.optString("bankAccountNumber", ""),
                        bankIfsc = obj.optString("bankIfsc", ""),
                        bankHolderName = obj.optString("bankHolderName", ""),
                        upiId = obj.optString("upiId", ""),
                        receiptImageBase64 = obj.optString("receiptImageBase64", ""),
                        gstCharge = obj.optDouble("gstCharge", 0.0),
                        netPayout = obj.optDouble("netPayout", 0.0),
                        agentRemark = obj.optString("agentRemark", "")
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun logAudit(action: String, target: String, remarks: String) {
        val entry = SecurityAuditEntry(
            id = "LOG-${System.currentTimeMillis() % 100000}",
            action = action,
            targetUser = target,
            remarks = remarks
        )
        _auditLogs.value = listOf(entry) + _auditLogs.value.take(40)
    }

    private fun playGameSound() {
        // Silenced hello audio per user request
    }

    // ─── EXTRA FIRST DEPOSIT BONUS POPUP HELPERS ───
    data class FirstDepositBonusTierSpec(
        val targetAmount: Double,
        val bonusAmount: Double
    )

    val firstDepositBonusTiers: List<FirstDepositBonusTierSpec> = listOf(
        FirstDepositBonusTierSpec(1_000_000.0, 5_888.0),
        FirstDepositBonusTierSpec(500_000.0, 3_888.0),
        FirstDepositBonusTierSpec(100_000.0, 800.0),
        FirstDepositBonusTierSpec(50_000.0, 500.0),
        FirstDepositBonusTierSpec(10_000.0, 200.0),
        FirstDepositBonusTierSpec(5_000.0, 100.0),
        FirstDepositBonusTierSpec(200.0, 10.0)
    )

    private fun currentDateKey(): String {
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            .format(java.util.Date())
    }

    fun isFirstDepositPopupDismissedToday(mobile: String): Boolean {
        val idKey = mobile.ifBlank { "guest" }
        return prefs.getString("first_dep_popup_dismiss_${idKey}", "") == currentDateKey()
    }

    fun setFirstDepositPopupDismissedToday(mobile: String, dismissed: Boolean) {
        val idKey = mobile.ifBlank { "guest" }
        prefs.edit().putString(
            "first_dep_popup_dismiss_${idKey}",
            if (dismissed) currentDateKey() else ""
        ).apply()
    }

    fun getFirstDepositProgressAmount(mobile: String): Double {
        if (mobile.isBlank()) return 0.0
        val approvedDeposits = _transactions.value.filter {
            it.userMobile == mobile &&
                it.type == TransactionType.DEPOSIT &&
                it.status == TransactionStatus.APPROVED
        }
        return approvedDeposits.lastOrNull()?.amount ?: 0.0
    }

    fun isFirstDepositBonusClaimed(mobile: String): Boolean {
        if (mobile.isBlank()) return false
        return prefs.getBoolean("first_dep_bonus_claimed_${mobile}", false)
    }

    fun isFirstDepositTierClaimed(mobile: String, targetAmount: Double): Boolean {
        if (mobile.isBlank()) return false
        return prefs.getBoolean("first_dep_tier_claimed_${mobile}_${targetAmount.toLong()}", false)
    }

    fun claimFirstDepositTierBonus(targetAmount: Double): Result<Double> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val tier = firstDepositBonusTiers.firstOrNull { it.targetAmount.toLong() == targetAmount.toLong() }
            ?: return Result.failure(Exception("Invalid deposit bonus tier"))
        if (isFirstDepositBonusClaimed(user.mobileNumber)) {
            return Result.failure(Exception("Each account can only receive first deposit rewards once"))
        }
        val firstDep = getFirstDepositProgressAmount(user.mobileNumber)
        if (firstDep < tier.targetAmount) {
            return Result.failure(
                Exception("Deposit ₹${tier.targetAmount.toLong()} for the first time to unlock ₹${tier.bonusAmount.toInt()} bonus")
            )
        }
        val updated = user.copy(
            wallet = user.wallet.copy(
                bonusBalance = sanitizeMoney(user.wallet.bonusBalance + tier.bonusAmount)
            )
        )
        prefs.edit()
            .putBoolean("first_dep_bonus_claimed_${user.mobileNumber}", true)
            .putBoolean("first_dep_tier_claimed_${user.mobileNumber}_${tier.targetAmount.toLong()}", true)
            .apply()
        updateUserInList(updated)
        syncUserToCloud(updated, isAdminAction = false)
        _currentUser.value = updated
        addTransaction(
            TransactionRecord(
                id = "FDB-${System.currentTimeMillis() % 100000}",
                userName = updated.name,
                userMobile = updated.mobileNumber,
                type = TransactionType.GAME_WIN,
                amount = tier.bonusAmount,
                status = TransactionStatus.APPROVED,
                paymentMethod = "First Deposit Bonus 🎁",
                remarks = "Extra First Deposit Bonus (Tier ₹${tier.targetAmount.toLong()})"
            )
        )
        return Result.success(tier.bonusAmount)
    }

    // ─── VIP CLUB (FULL LEVELS 1 TO 10) ───
    data class VipTierSpec(
        val level: Int,
        val title: String,
        val expRequired: Long,
        val levelUpReward: Double,
        val monthlyReward: Double,
        val safePercent: String,
        val rebatePercent: String,
        val maintenanceExp: Long
    )

    val vipTierSpecs: List<VipTierSpec> = listOf(
        VipTierSpec(1, "Bronze Royal", 0L, 60.0, 60.0, "0.2%", "0.6%", 1_000L),
        VipTierSpec(2, "Silver Executive", 30_000L, 180.0, 90.0, "0.2%", "0.6%", 5_000L),
        VipTierSpec(3, "Crimson Baron", 200_000L, 690.0, 290.0, "0.25%", "0.6%", 25_000L),
        VipTierSpec(4, "Sapphire Knight", 2_000_000L, 1_690.0, 690.0, "0.25%", "0.65%", 100_000L),
        VipTierSpec(5, "Amethyst Duke", 20_000_000L, 6_900.0, 1_690.0, "0.3%", "0.65%", 500_000L),
        VipTierSpec(6, "Emerald Sovereign", 50_000_000L, 16_900.0, 6_900.0, "0.3%", "0.65%", 1_500_000L),
        VipTierSpec(7, "Jade Legend", 100_000_000L, 69_000.0, 16_900.0, "0.35%", "0.7%", 3_000_000L),
        VipTierSpec(8, "Royal Cobalt", 1_000_000_000L, 169_000.0, 69_000.0, "0.35%", "0.7%", 10_000_000L),
        VipTierSpec(9, "Imperial Violet", 5_000_000_000L, 690_000.0, 169_000.0, "0.35%", "0.7%", 50_000_000L),
        VipTierSpec(10, "Supreme Gold Emperor", 9_999_999_999L, 1_690_000.0, 690_000.0, "0.4%", "0.8%", 100_000_000L)
    )

    fun calculateUserVipExp(user: User?): Long {
        if (user == null) return 0L
        val gameplayExp = (user.totalGamesPlayed.toLong() * 50L) +
            user.totalWonAmount.toLong().coerceAtLeast(0L) +
            user.totalLostAmount.toLong().coerceAtLeast(0L)
        val tierFloor = when (user.vipTier) {
            VipTier.DIAMOND -> 20_000_000L
            VipTier.PLATINUM -> 2_000_000L
            VipTier.GOLD -> 200_000L
            VipTier.SILVER -> 30_000L
            VipTier.BRONZE -> 0L
        }
        return maxOf(gameplayExp, tierFloor)
    }

    fun calculateUserVipLevel(user: User?): Int {
        if (user == null) return 1
        val exp = calculateUserVipExp(user)
        return vipTierSpecs.lastOrNull { exp >= it.expRequired }?.level ?: 1
    }

    fun getVipMonthlyBonusAmount(level: Int): Double {
        return vipTierSpecs.firstOrNull { it.level == level }?.monthlyReward ?: 60.0
    }

    fun getVipLevelUpBonusAmount(level: Int): Double {
        return vipTierSpecs.firstOrNull { it.level == level }?.levelUpReward ?: 60.0
    }

    fun getDaysUntilNextVipPayout(): Int {
        val cal = java.util.Calendar.getInstance()
        val maxDay = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
        val today = cal.get(java.util.Calendar.DAY_OF_MONTH)
        return (maxDay - today + 1).coerceAtLeast(1)
    }

    private fun currentVipYearMonth(): String {
        return java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US)
            .format(java.util.Date())
    }

    fun isVipMonthlyBonusClaimed(mobile: String, level: Int): Boolean {
        if (mobile.isBlank()) return false
        val key = "vip_monthly_${mobile}_lvl${level}_${currentVipYearMonth()}"
        return prefs.getBoolean(key, false)
    }

    fun isVipLevelUpClaimed(mobile: String, level: Int): Boolean {
        if (mobile.isBlank()) return false
        val key = "vip_lvlup_${mobile}_lvl${level}"
        return prefs.getBoolean(key, false)
    }

    fun claimVipMonthlyBonus(level: Int): Result<Double> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        if (level !in 1..10) return Result.failure(Exception("VIP supports Levels 1 to 10"))
        val unlockedLevel = calculateUserVipLevel(user)
        val spec = vipTierSpecs.firstOrNull { it.level == level }
        if (unlockedLevel < level) {
            val reqExp = spec?.expRequired ?: 0L
            return Result.failure(Exception("Reach $reqExp EXP to unlock VIP $level Monthly Bonus"))
        }
        if (isVipMonthlyBonusClaimed(user.mobileNumber, level)) {
            return Result.failure(Exception("VIP $level monthly bonus already claimed this month"))
        }

        val amount = getVipMonthlyBonusAmount(level)
        val syncedTier = when {
            unlockedLevel >= 5 -> VipTier.DIAMOND
            unlockedLevel == 4 -> VipTier.PLATINUM
            unlockedLevel == 3 -> VipTier.GOLD
            unlockedLevel == 2 -> VipTier.SILVER
            else -> VipTier.BRONZE
        }
        val updated = user.copy(
            vipTier = syncedTier,
            wallet = user.wallet.copy(bonusBalance = sanitizeMoney(user.wallet.bonusBalance + amount))
        )
        prefs.edit().putBoolean("vip_monthly_${user.mobileNumber}_lvl${level}_${currentVipYearMonth()}", true).apply()
        updateUserInList(updated)
        syncUserToCloud(updated, isAdminAction = false)
        _currentUser.value = updated
        addTransaction(
            TransactionRecord(
                id = "VIPM-${System.currentTimeMillis() % 100000}",
                userName = updated.name,
                userMobile = updated.mobileNumber,
                type = TransactionType.GAME_WIN,
                amount = amount,
                status = TransactionStatus.APPROVED,
                paymentMethod = "VIP $level Monthly Bonus 👑",
                remarks = "VIP $level Monthly Bonus (${currentVipYearMonth()})"
            )
        )
        return Result.success(amount)
    }

    fun claimVipLevelUpBonus(level: Int): Result<Double> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        if (level !in 1..10) return Result.failure(Exception("VIP supports Levels 1 to 10"))
        val unlockedLevel = calculateUserVipLevel(user)
        val spec = vipTierSpecs.firstOrNull { it.level == level }
        if (unlockedLevel < level) {
            val reqExp = spec?.expRequired ?: 0L
            return Result.failure(Exception("Reach $reqExp EXP to unlock VIP $level"))
        }
        if (isVipLevelUpClaimed(user.mobileNumber, level)) {
            return Result.failure(Exception("VIP $level level-up reward already claimed"))
        }

        val amount = getVipLevelUpBonusAmount(level)
        val syncedTier = when {
            unlockedLevel >= 5 -> VipTier.DIAMOND
            unlockedLevel == 4 -> VipTier.PLATINUM
            unlockedLevel == 3 -> VipTier.GOLD
            unlockedLevel == 2 -> VipTier.SILVER
            else -> VipTier.BRONZE
        }
        val updated = user.copy(
            vipTier = syncedTier,
            wallet = user.wallet.copy(bonusBalance = sanitizeMoney(user.wallet.bonusBalance + amount))
        )
        prefs.edit().putBoolean("vip_lvlup_${user.mobileNumber}_lvl${level}", true).apply()
        updateUserInList(updated)
        syncUserToCloud(updated, isAdminAction = false)
        _currentUser.value = updated
        addTransaction(
            TransactionRecord(
                id = "VIPL-${System.currentTimeMillis() % 100000}",
                userName = updated.name,
                userMobile = updated.mobileNumber,
                type = TransactionType.GAME_WIN,
                amount = amount,
                status = TransactionStatus.APPROVED,
                paymentMethod = "VIP $level Upgrade Bonus 💎",
                remarks = "One-time VIP $level Level Up Reward"
            )
        )
        return Result.success(amount)
    }

    // =========================================================================
    // ADVANCE FEATURES: SAFE VAULT (0.1% INTEREST), 7-DAY STREAK, PROMO CODES
    // =========================================================================

    private fun serializePromoCodes(list: List<PromoGiftCode>): String {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("code", p.code)
                    put("bonusAmount", p.bonusAmount)
                    put("maxUses", p.maxUses)
                    put("usedCount", p.usedCount)
                    put("isEnabled", p.isEnabled)
                    put("description", p.description)
                    put("createdAt", p.createdAt)
                }
            )
        }
        return arr.toString()
    }

    private fun normalizePromoCodeEntry(code: String, description: String): Pair<String, String> {
        val cleanCode = if (_isMiningOnlyMode.value) {
            when (code.trim().uppercase()) {
                "CLUB51VIP50" -> "ANGPTVIP50"
                "CLUB51LUCKY100" -> "ANGPT100"
                else -> code.trim().uppercase()
            }
        } else {
            when (code.trim().uppercase()) {
                "ANGPTVIP50" -> "CLUB51VIP50"
                "ANGPT100" -> "CLUB51LUCKY100"
                else -> code.trim().uppercase()
            }
        }
        val cleanDesc = if (_isMiningOnlyMode.value) {
            when {
                description.contains("51CLUB", ignoreCase = true) || description.contains("CLUB51", ignoreCase = true) ->
                    description.replace("51CLUB", "ANGPT MINING", ignoreCase = true)
                        .replace("CLUB51", "ANGPT", ignoreCase = true)
                else -> description
            }
        } else {
            when {
                description.contains("ANGPT", ignoreCase = true) || description.contains("Mining", ignoreCase = true) ->
                    description.replace("ANGPT MINING", "51CLUB", ignoreCase = true)
                        .replace("ANGPT", "51CLUB", ignoreCase = true)
                        .replace("Mining", "51CLUB", ignoreCase = true)
                else -> description
            }
        }
        return cleanCode to cleanDesc
    }

    private fun deserializePromoCodes(rawJson: String?): List<PromoGiftCode> {
        if (rawJson.isNullOrBlank()) return defaultPromoCodes()
        return try {
            val arr = JSONArray(rawJson)
            val result = mutableListOf<PromoGiftCode>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val rawCode = obj.optString("code", "").trim().uppercase()
                if (rawCode.isBlank()) continue
                val (code, cleanDesc) = normalizePromoCodeEntry(
                    rawCode,
                    obj.optString("description", "51CLUB VIP Gift Code")
                )
                result.add(
                    PromoGiftCode(
                        code = code,
                        bonusAmount = sanitizeMoney(obj.optDouble("bonusAmount", 50.0)).coerceAtLeast(1.0),
                        maxUses = obj.optInt("maxUses", 500).coerceAtLeast(1),
                        usedCount = obj.optInt("usedCount", 0).coerceAtLeast(0),
                        isEnabled = obj.optBoolean("isEnabled", true),
                        description = cleanDesc,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            if (result.isEmpty()) defaultPromoCodes() else result
        } catch (_: Exception) {
            defaultPromoCodes()
        }
    }

    private fun parsePromoCodesFromCloud(
        rawList: List<*>?,
        current: List<PromoGiftCode>
    ): List<PromoGiftCode> {
        if (rawList == null) return current
        val result = mutableListOf<PromoGiftCode>()
        rawList.forEach { item ->
            val m = item as? Map<*, *> ?: return@forEach
            val rawCode = (m["code"] as? String)?.trim()?.uppercase().orEmpty()
            if (rawCode.isBlank()) return@forEach
            val (code, cleanDesc) = normalizePromoCodeEntry(
                rawCode,
                (m["description"] as? String) ?: "51CLUB VIP Gift Code"
            )
            result.add(
                PromoGiftCode(
                    code = code,
                    bonusAmount = sanitizeMoney((m["bonusAmount"] as? Number)?.toDouble() ?: 50.0).coerceAtLeast(1.0),
                    maxUses = ((m["maxUses"] as? Number)?.toInt() ?: 500).coerceAtLeast(1),
                    usedCount = ((m["usedCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                    isEnabled = (m["isEnabled"] as? Boolean) ?: true,
                    description = cleanDesc,
                    createdAt = (m["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                )
            )
        }
        return result
    }

    private fun promoCodesToCloudList(list: List<PromoGiftCode>): List<Map<String, Any>> {
        return list.map { p ->
            hashMapOf<String, Any>(
                "code" to p.code.trim().uppercase(),
                "bonusAmount" to sanitizeMoney(p.bonusAmount),
                "maxUses" to p.maxUses,
                "usedCount" to p.usedCount,
                "isEnabled" to p.isEnabled,
                "description" to p.description,
                "createdAt" to p.createdAt
            )
        }
    }

    private fun savePromoCodesAndSync(list: List<PromoGiftCode>) {
        _adminConfig.value = _adminConfig.value.copy(promoCodes = list)
        prefs.edit().putString("admin_promo_codes_json", serializePromoCodes(list)).apply()
        writeAdminConfigFields(hashMapOf("promoCodes" to promoCodesToCloudList(list)))
    }

    fun createOrUpdatePromoCode(
        rawCode: String,
        amount: Double,
        maxUses: Int,
        description: String
    ): Result<PromoGiftCode> {
        val code = rawCode.trim().uppercase().replace(" ", "")
        if (code.length < 3) return Result.failure(Exception("Code must be at least 3 characters"))
        if (amount <= 0.0) return Result.failure(Exception("Bonus amount must be greater than ₹0"))
        val safeMax = maxUses.coerceIn(1, 100_000)
        val current = _adminConfig.value.promoCodes.toMutableList()
        val existingIdx = current.indexOfFirst { it.code.equals(code, ignoreCase = true) }
        val entry = if (existingIdx >= 0) {
            current[existingIdx].copy(
                code = code,
                bonusAmount = sanitizeMoney(amount),
                maxUses = safeMax,
                description = description.ifBlank { "VIP Gift Code" }
            )
        } else {
            PromoGiftCode(
                code = code,
                bonusAmount = sanitizeMoney(amount),
                maxUses = safeMax,
                usedCount = 0,
                isEnabled = true,
                description = description.ifBlank { "VIP Gift Code" }
            )
        }
        if (existingIdx >= 0) current[existingIdx] = entry else current.add(0, entry)
        savePromoCodesAndSync(current)
        logAudit("PROMO_SAVE", code, "Amount: ₹${entry.bonusAmount}, MaxUses: $safeMax")
        return Result.success(entry)
    }

    fun togglePromoCode(code: String, enabled: Boolean) {
        val updated = _adminConfig.value.promoCodes.map {
            if (it.code.equals(code, ignoreCase = true)) it.copy(isEnabled = enabled) else it
        }
        savePromoCodesAndSync(updated)
        logAudit("PROMO_TOGGLE", code, "Enabled: $enabled")
    }

    fun deletePromoCode(code: String) {
        val updated = _adminConfig.value.promoCodes.filterNot { it.code.equals(code, ignoreCase = true) }
        savePromoCodesAndSync(updated)
        logAudit("PROMO_DELETE", code, "Deleted promo code")
    }

    fun hasUserRedeemedPromo(mobile: String, code: String): Boolean {
        if (mobile.isBlank()) return false
        val redeemed = prefs.getStringSet("u_${mobile}_redeemed_promos", emptySet()) ?: emptySet()
        return redeemed.any { it.equals(code.trim(), ignoreCase = true) }
    }

    fun redeemPromoCode(rawCode: String): Result<Double> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val code = rawCode.trim().uppercase()
        if (code.isBlank()) return Result.failure(Exception("Please enter a gift code"))

        val promo = _adminConfig.value.promoCodes.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: return Result.failure(Exception("Invalid gift code: $code"))

        if (!promo.isEnabled) {
            return Result.failure(Exception("This gift code is currently paused by Admin"))
        }
        if (promo.usedCount >= promo.maxUses) {
            return Result.failure(Exception("This gift code has reached its maximum usage limit"))
        }
        if (hasUserRedeemedPromo(user.mobileNumber, code)) {
            return Result.failure(Exception("You have already redeemed code $code"))
        }

        val bonusAmt = sanitizeMoney(promo.bonusAmount)
        val updatedUser = user.copy(
            wallet = user.wallet.copy(
                bonusBalance = sanitizeMoney(user.wallet.bonusBalance + bonusAmt)
            )
        )
        val redeemedSet = (prefs.getStringSet("u_${user.mobileNumber}_redeemed_promos", emptySet()) ?: emptySet())
            .toMutableSet()
        redeemedSet.add(code)
        prefs.edit().putStringSet("u_${user.mobileNumber}_redeemed_promos", redeemedSet).apply()

        val updatedPromos = _adminConfig.value.promoCodes.map {
            if (it.code.equals(code, ignoreCase = true)) it.copy(usedCount = it.usedCount + 1) else it
        }
        savePromoCodesAndSync(updatedPromos)

        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)
        _currentUser.value = updatedUser

        addTransaction(
            TransactionRecord(
                id = "GIFT-${System.currentTimeMillis() % 100000}",
                userName = updatedUser.name,
                userMobile = updatedUser.mobileNumber,
                type = TransactionType.BONUS_CREDIT,
                amount = bonusAmt,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Gift Code: $code 🎁",
                remarks = promo.description
            )
        )
        pushInAppNotification(
            title = "🎁 Gift Code Redeemed (+₹${bonusAmt.toInt()})",
            message = "Code $code credited to Bonus Wallet (${promo.description}).",
            category = InAppNotificationCategory.PROMO,
            badgeText = "BONUS",
            targetRoute = "WALLET_HISTORY"
        )
        return Result.success(bonusAmt)
    }

    // ─── SAFE VAULT (0.1% DAILY INTEREST) ───
    fun calculatePendingSafeInterest(user: User? = _currentUser.value): Double {
        if (user == null || user.safeVaultBalance <= 0.0 || user.safeLastInterestAt <= 0L) return 0.0
        val elapsedMs = (System.currentTimeMillis() - user.safeLastInterestAt).coerceAtLeast(0L)
        val elapsedMinutes = elapsedMs / 60_000.0
        if (elapsedMinutes < 1.0) return 0.0
        // 0.1% daily interest prorated by elapsed minutes (1440 mins/day)
        val rawInterest = user.safeVaultBalance * 0.001 * (elapsedMinutes / 1440.0)
        return kotlin.math.floor(rawInterest * 100.0) / 100.0
    }

    fun transferToSafeVault(amount: Double): Result<User> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val safeAmt = sanitizeMoney(amount)
        if (safeAmt < 1.0) return Result.failure(Exception("Minimum vault transfer is ₹1"))
        if (user.wallet.totalBalance < safeAmt) {
            return Result.failure(Exception("Insufficient wallet balance"))
        }

        var remaining = safeAmt
        val depDeduct = kotlin.math.min(user.wallet.depositBalance, remaining)
        remaining -= depDeduct
        val winDeduct = kotlin.math.min(user.wallet.winningsBalance, remaining)
        remaining -= winDeduct
        val bonDeduct = kotlin.math.min(user.wallet.bonusBalance, remaining)

        val accrued = calculatePendingSafeInterest(user)
        val updatedUser = user.copy(
            wallet = Wallet(
                depositBalance = sanitizeMoney(user.wallet.depositBalance - depDeduct),
                winningsBalance = sanitizeMoney(user.wallet.winningsBalance - winDeduct),
                bonusBalance = sanitizeMoney(user.wallet.bonusBalance - bonDeduct + accrued)
            ),
            safeVaultBalance = sanitizeMoney(user.safeVaultBalance + safeAmt),
            safeLastInterestAt = System.currentTimeMillis()
        )
        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)
        _currentUser.value = updatedUser
        addTransaction(
            TransactionRecord(
                id = "SAFEIN-${System.currentTimeMillis() % 100000}",
                userName = updatedUser.name,
                userMobile = updatedUser.mobileNumber,
                type = TransactionType.ADMIN_BALANCE_ADJUST,
                amount = safeAmt,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Safe Vault Transfer In 🔒",
                remarks = if (accrued > 0) "Moved ₹${safeAmt.toInt()} to Safe (+₹${String.format("%.2f", accrued)} interest claimed)" else "Moved ₹${safeAmt.toInt()} to 0.1% Interest Safe Vault"
            )
        )
        return Result.success(updatedUser)
    }

    fun withdrawFromSafeVault(amount: Double): Result<User> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val safeAmt = sanitizeMoney(amount)
        if (safeAmt < 1.0) return Result.failure(Exception("Minimum transfer out is ₹1"))
        if (user.safeVaultBalance < safeAmt) {
            return Result.failure(Exception("Insufficient Safe Vault balance"))
        }

        val accrued = calculatePendingSafeInterest(user)
        val newSafe = sanitizeMoney(user.safeVaultBalance - safeAmt)
        val updatedUser = user.copy(
            wallet = user.wallet.copy(
                depositBalance = sanitizeMoney(user.wallet.depositBalance + safeAmt),
                bonusBalance = sanitizeMoney(user.wallet.bonusBalance + accrued)
            ),
            safeVaultBalance = newSafe,
            safeLastInterestAt = if (newSafe > 0.0) System.currentTimeMillis() else 0L
        )
        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)
        _currentUser.value = updatedUser
        addTransaction(
            TransactionRecord(
                id = "SAFEOUT-${System.currentTimeMillis() % 100000}",
                userName = updatedUser.name,
                userMobile = updatedUser.mobileNumber,
                type = TransactionType.ADMIN_BALANCE_ADJUST,
                amount = safeAmt,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Safe Vault Transfer Out 🔓",
                remarks = "Withdrawn ₹${safeAmt.toInt()} from Safe Vault back to Main Wallet"
            )
        )
        return Result.success(updatedUser)
    }

    fun claimSafeInterest(): Result<Double> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val interest = calculatePendingSafeInterest(user)
        if (interest < 0.01) {
            return Result.failure(Exception("Wait at least 1 minute after deposit to accumulate interest (≥ ₹0.01)"))
        }
        val updatedUser = user.copy(
            wallet = user.wallet.copy(
                bonusBalance = sanitizeMoney(user.wallet.bonusBalance + interest)
            ),
            safeLastInterestAt = System.currentTimeMillis()
        )
        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)
        _currentUser.value = updatedUser
        addTransaction(
            TransactionRecord(
                id = "SAFEINT-${System.currentTimeMillis() % 100000}",
                userName = updatedUser.name,
                userMobile = updatedUser.mobileNumber,
                type = TransactionType.BONUS_CREDIT,
                amount = interest,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Safe Vault 0.1% Interest 📈",
                remarks = "Daily 0.1% Safe Vault interest credited"
            )
        )
        return Result.success(interest)
    }

    // ─── 7-DAY DAILY CHECK-IN STREAK ───
    private fun yesterdayDateKey(): String {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(cal.time)
    }

    fun canClaimDailyCheckIn(user: User? = _currentUser.value): Boolean {
        if (user == null || !_adminConfig.value.isDailyBonusEnabled) return false
        return user.lastCheckInDate != currentDateKey()
    }

    fun getNextDailyCheckInDay(user: User? = _currentUser.value): Int {
        if (user == null) return 1
        val today = currentDateKey()
        val yesterday = yesterdayDateKey()
        return when {
            user.lastCheckInDate == today -> user.dailyCheckInStreak.coerceIn(1, 7)
            user.lastCheckInDate == yesterday -> ((user.dailyCheckInStreak % 7) + 1)
            else -> 1
        }
    }

    fun getDailyCheckInRewardForDay(day: Int): Double {
        return sanitizeMoney(_adminConfig.value.dailyCheckInAmount.coerceAtLeast(1.0))
    }

    fun claimDailyCheckIn(): Result<Pair<Int, Double>> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        if (!_adminConfig.value.isDailyBonusEnabled) {
            return Result.failure(Exception("Daily Check-In Bonus is currently paused by Admin"))
        }
        val today = currentDateKey()
        if (user.lastCheckInDate == today) {
            return Result.failure(Exception("Today's Day ${user.dailyCheckInStreak} check-in bonus already claimed! Come back tomorrow."))
        }

        val dayNumber = getNextDailyCheckInDay(user)
        val reward = getDailyCheckInRewardForDay(dayNumber)
        val updatedUser = user.copy(
            wallet = user.wallet.copy(
                bonusBalance = sanitizeMoney(user.wallet.bonusBalance + reward)
            ),
            dailyCheckInStreak = dayNumber,
            lastCheckInDate = today
        )
        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)
        _currentUser.value = updatedUser
        addTransaction(
            TransactionRecord(
                id = "CHK-${System.currentTimeMillis() % 100000}",
                userName = updatedUser.name,
                userMobile = updatedUser.mobileNumber,
                type = TransactionType.BONUS_CREDIT,
                amount = reward,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Daily Check-In Day $dayNumber/7 📅",
                remarks = "7-Day Streak Check-In Reward (Day $dayNumber)"
            )
        )
        pushInAppNotification(
            title = "📅 Day $dayNumber Check-In Reward (+₹${reward.toInt()})",
            message = "7-Day Streak Check-In Bonus credited to Bonus Wallet!",
            category = InAppNotificationCategory.PROMO,
            badgeText = "STREAK",
            targetRoute = "VIP_LEVEL"
        )
        return Result.success(dayNumber to reward)
    }

    fun updateDailyDepositLimit(limitAmount: Double): Result<User> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val safeLimit = sanitizeMoney(limitAmount).coerceAtLeast(0.0)
        val updatedUser = user.copy(dailyDepositLimit = safeLimit)
        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)
        _currentUser.value = updatedUser
        return Result.success(updatedUser)
    }

    fun updateUserProfileAvatar(avatarId: String, customAvatarBase64: String? = null): Result<User> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val cleanId = avatarId.ifBlank { "vip_queen" }
        val nextCustomBase64 = when {
            customAvatarBase64 != null -> customAvatarBase64
            else -> user.customAvatarBase64
        }
        val updatedUser = user.copy(
            avatarId = cleanId,
            customAvatarBase64 = nextCustomBase64
        )
        updateUserInList(updatedUser)
        syncUserToCloud(updatedUser)
        _currentUser.value = updatedUser
        return Result.success(updatedUser)
    }

    // =========================================================================
    // BIOMETRIC SECURITY, PROVABLY FAIR ENGINE, SALON PRIVE & AI LOBBY
    // =========================================================================

    fun setBiometricLoginEnabled(enabled: Boolean) {
        _biometricLoginEnabled.value = enabled
        prefs.edit().putBoolean("biometric_login_enabled", enabled).apply()
    }

    fun setBiometricAppLockEnabled(enabled: Boolean) {
        _biometricAppLockEnabled.value = enabled
        prefs.edit().putBoolean("biometric_app_lock_enabled", enabled).apply()
    }

    fun loginWithBiometrics(): Result<User> {
        val targetMobile = _lastBiometricMobile.value
            ?: _allUsers.value.firstOrNull()?.mobileNumber
            ?: return Result.failure(Exception("No saved account found on this device. Please login with Mobile & PIN once."))
        val saved = loadUserFromPrefs(targetMobile)
            ?: _allUsers.value.find { it.mobileNumber == targetMobile }
            ?: return Result.failure(Exception("Saved profile not found."))
        if (saved.isFrozen) {
            return Result.failure(Exception("Account suspended: ${saved.freezeReason}"))
        }
        _currentUser.value = saved
        prefs.edit()
            .putString("active_session_mobile", saved.mobileNumber)
            .putString("last_biometric_mobile", saved.mobileNumber)
            .commit()
        logAudit("BIOMETRIC_LOGIN", saved.mobileNumber, "Face-ID / Biometric Vault Login succeeded for ${saved.id}")
        syncUserToCloud(saved)
        setupUserDocListener(saved.mobileNumber)
        return Result.success(saved)
    }

    fun updateProvablyFairClientSeed(newSeed: String) {
        val clean = newSeed.trim().take(36).ifBlank { "CLUB51VIP-777" }
        _pfClientSeed.value = clean
        prefs.edit().putString("pf_client_seed", clean).apply()
        val actProv = _adminConfig.value.selectedAviatorProvider
        val rt = synchronized(aviatorLock) {
            val r = runtimeFor(actProv)
            if (r.state == AviatorState.WAITING_BETS && r.activeBet1 == null && r.activeBet2 == null) {
                r.roundClientSeed = clean
                if (r.roundServerHash.isBlank()) {
                    r.roundServerHash = ProvablyFairEngine.sha256(r.roundServerSeed)
                }
                r.targetCrash = ProvablyFairEngine.computeAviatorCrashMultiplier(
                    serverSeed = r.roundServerSeed,
                    clientSeed = clean,
                    nonce = r.roundNonce.coerceAtLeast(1L),
                    providerId = actProv.id
                )
            }
            r
        }
        currentTargetCrashMultiplier = rt.targetCrash
        _aviatorTargetCrashDisplay.value = rt.targetCrash
        publishProviderPublicState(actProv)
    }

    fun rotateProvablyFairServerSeed(): String {
        val actProv = _adminConfig.value.selectedAviatorProvider
        var newTarget: Double? = null
        val revealed = synchronized(aviatorLock) {
            val rt = runtimeFor(actProv)
            val prev = rt.roundServerSeed.ifBlank { pfCurrentServerSeed }
            _pfLastRevealedServerSeed.value = prev
            val fresh = ProvablyFairEngine.generateRandomSeed()
            val freshHash = ProvablyFairEngine.sha256(fresh)
            pfCurrentServerSeed = fresh
            _pfServerSeedHash.value = freshHash
            _pfNonce.value = 1L
            if (rt.state != AviatorState.FLYING && rt.activeBet1 == null && rt.activeBet2 == null) {
                rt.roundServerSeed = fresh
                rt.roundServerHash = freshHash
                rt.roundClientSeed = _pfClientSeed.value
                rt.roundNonce = 1L
                rt.lastRevealedServerSeed = prev
                rt.targetCrash = ProvablyFairEngine.computeAviatorCrashMultiplier(
                    serverSeed = fresh,
                    clientSeed = _pfClientSeed.value,
                    nonce = 1L,
                    providerId = actProv.id
                )
                newTarget = rt.targetCrash
            }
            prev
        }
        newTarget?.let { target ->
            currentTargetCrashMultiplier = target
            _aviatorTargetCrashDisplay.value = target
        }
        publishProviderPublicState(actProv)
        return revealed
    }

    fun recordProvablyFairRound(gameName: String, summaryOutcome: String): ProvablyFairRoundProof {
        val currentNonce = _pfNonce.value
        val proof = ProvablyFairEngine.createProofSnapshot(
            gameName = gameName,
            currentServerSeed = pfCurrentServerSeed,
            clientSeed = _pfClientSeed.value,
            nonce = currentNonce,
            summaryOutcome = summaryOutcome
        )
        _pfNonce.value = currentNonce + 1L
        _pfRecentProofs.value = (listOf(proof) + _pfRecentProofs.value).take(20)
        return proof
    }

    /**
     * Saves mathematical RTP %, Crash Algorithm parameters, and Risk/Fraud thresholds
     * locally and syncs them immediately to Firestore adminConfig.
     */
    fun updateRtpAndRiskConfig(
        next: RtpAndRiskConfig,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val allowedModes = setOf("PROVABLY_FAIR_HMAC", "CONTROLLED_RTP", "FIXED_ADMIN")
        val sanitized = next.copy(
            globalRtpPercent = next.globalRtpPercent.coerceIn(70.0, 99.0),
            aviatorRtpPercent = next.aviatorRtpPercent.coerceIn(70.0, 99.0),
            colorParityRtpPercent = next.colorParityRtpPercent.coerceIn(70.0, 99.0),
            slotsRtpPercent = next.slotsRtpPercent.coerceIn(70.0, 99.0),
            liveCasinoRtpPercent = next.liveCasinoRtpPercent.coerceIn(70.0, 99.0),
            crashMaxMultiplier = next.crashMaxMultiplier.coerceIn(2.0, 10_000.0),
            crashAlgorithmMode = next.crashAlgorithmMode.uppercase().takeIf { it in allowedModes } ?: "PROVABLY_FAIR_HMAC",
            highWithdrawalAlertAmount = next.highWithdrawalAlertAmount.coerceAtLeast(100.0),
            highDepositAlertAmount = next.highDepositAlertAmount.coerceAtLeast(100.0),
            abnormalWinRatioThreshold = next.abnormalWinRatioThreshold.coerceIn(1.05, 5.0),
            maxPendingWithdrawalsAlertCount = next.maxPendingWithdrawalsAlertCount.coerceIn(1, 100)
        )

        prefs.edit()
            .putFloat("rtp_global_pct", sanitized.globalRtpPercent.toFloat())
            .putFloat("rtp_aviator_pct", sanitized.aviatorRtpPercent.toFloat())
            .putFloat("rtp_color_parity_pct", sanitized.colorParityRtpPercent.toFloat())
            .putFloat("rtp_slots_pct", sanitized.slotsRtpPercent.toFloat())
            .putFloat("rtp_live_casino_pct", sanitized.liveCasinoRtpPercent.toFloat())
            .putFloat("crash_max_multiplier", sanitized.crashMaxMultiplier.toFloat())
            .putString("crash_algorithm_mode", sanitized.crashAlgorithmMode)
            .putFloat("risk_high_withdraw_alert", sanitized.highWithdrawalAlertAmount.toFloat())
            .putFloat("risk_high_deposit_alert", sanitized.highDepositAlertAmount.toFloat())
            .putFloat("risk_abnormal_win_ratio", sanitized.abnormalWinRatioThreshold.toFloat())
            .putInt("risk_max_pending_withdrawals", sanitized.maxPendingWithdrawalsAlertCount)
            .apply()

        _adminConfig.value = _adminConfig.value.copy(rtpAndRiskConfig = sanitized)
        logAudit(
            "RTP_RISK_CONFIG_UPDATE",
            "Admin",
            "GlobalRTP=${sanitized.globalRtpPercent}%, AviatorRTP=${sanitized.aviatorRtpPercent}%, Mode=${sanitized.crashAlgorithmMode}, Cap=${sanitized.crashMaxMultiplier}x"
        )

        val fs = firestore
        if (fs == null) {
            onResult(true, "✅ RTP, Crash Algorithm & Risk settings locally saved!")
            return
        }
        writeAdminConfigFields(
            hashMapOf(
                "rtpGlobalPercent" to sanitized.globalRtpPercent,
                "rtpAviatorPercent" to sanitized.aviatorRtpPercent,
                "rtpColorParityPercent" to sanitized.colorParityRtpPercent,
                "rtpSlotsPercent" to sanitized.slotsRtpPercent,
                "rtpLiveCasinoPercent" to sanitized.liveCasinoRtpPercent,
                "crashMaxMultiplier" to sanitized.crashMaxMultiplier,
                "crashAlgorithmMode" to sanitized.crashAlgorithmMode,
                "riskHighWithdrawalAlertAmount" to sanitized.highWithdrawalAlertAmount,
                "riskHighDepositAlertAmount" to sanitized.highDepositAlertAmount,
                "riskAbnormalWinRatioThreshold" to sanitized.abnormalWinRatioThreshold,
                "riskMaxPendingWithdrawalsAlertCount" to sanitized.maxPendingWithdrawalsAlertCount
            )
        ) { ok, err ->
            if (ok) {
                onResult(true, "✅ RTP, Crash Algorithm & Risk settings cloud synced!")
            } else {
                onResult(false, "Saved locally, cloud sync error: $err")
            }
        }
    }

    fun setSelectedAvatarStyle(avatarId: String) {
        _selectedAvatarId.value = avatarId
        prefs.edit().putString("casino_3d_avatar_id", avatarId).apply()
    }

    fun createSalonPriveRoom(
        tableId: String,
        tableName: String,
        isSoloPrivate: Boolean,
        minBet: Double
    ): SalonPriveRoom {
        val user = _currentUser.value
        val hostName = user?.name?.ifBlank { "VIP Host" } ?: "VIP Host"
        val hostMobile = user?.mobileNumber.orEmpty()
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = "VIP-" + (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        val room = SalonPriveRoom(
            roomCode = code,
            hostName = hostName,
            hostMobile = hostMobile,
            tableId = tableId,
            tableName = tableName,
            isSoloPrivate = isSoloPrivate,
            minBet = minBet,
            seatedPlayers = listOf(hostName)
        )
        _activeSalonRoom.value = room
        firestore?.collection("salonPriveRooms")?.document(code)?.set(
            hashMapOf(
                "roomCode" to room.roomCode,
                "hostName" to room.hostName,
                "hostMobile" to room.hostMobile,
                "tableId" to room.tableId,
                "tableName" to room.tableName,
                "isSoloPrivate" to room.isSoloPrivate,
                "minBet" to room.minBet,
                "seatedPlayers" to room.seatedPlayers,
                "createdAt" to room.createdAt
            )
        )
        listenToSalonRoom(code)
        return room
    }

    fun joinSalonPriveRoom(rawCode: String, onResult: (Result<SalonPriveRoom>) -> Unit) {
        val code = rawCode.trim().uppercase()
        if (code.isBlank()) {
            onResult(Result.failure(Exception("Please enter a valid Salon Privé Invite Code")))
            return
        }
        val playerName = _currentUser.value?.name?.ifBlank { "VIP Guest" } ?: "VIP Guest"
        val db = firestore
        if (db == null) {
            onResult(Result.failure(Exception("Cloud Salon sync unavailable")))
            return
        }
        val docRef = db.collection("salonPriveRooms").document(code)
        docRef.get()
            .addOnSuccessListener { snap ->
                if (!snap.exists()) {
                    onResult(Result.failure(Exception("Private room $code not found or expired.")))
                    return@addOnSuccessListener
                }
                val isSolo = snap.getBoolean("isSoloPrivate") ?: false
                if (isSolo) {
                    onResult(Result.failure(Exception("Room $code is locked for Solo Privé play.")))
                    return@addOnSuccessListener
                }
                @Suppress("UNCHECKED_CAST")
                val existingPlayers = (snap.get("seatedPlayers") as? List<String>).orEmpty()
                val updatedPlayers = if (playerName in existingPlayers) existingPlayers else existingPlayers + playerName
                docRef.update("seatedPlayers", updatedPlayers)
                val room = SalonPriveRoom(
                    roomCode = code,
                    hostName = snap.getString("hostName") ?: "VIP Host",
                    hostMobile = snap.getString("hostMobile") ?: "",
                    tableId = snap.getString("tableId") ?: "tbl_roulette_1",
                    tableName = snap.getString("tableName") ?: "Salon Privé Roulette",
                    isSoloPrivate = false,
                    minBet = snap.getDouble("minBet") ?: 100.0,
                    seatedPlayers = updatedPlayers,
                    createdAt = snap.getLong("createdAt") ?: System.currentTimeMillis()
                )
                _activeSalonRoom.value = room
                listenToSalonRoom(code)
                onResult(Result.success(room))
            }
            .addOnFailureListener { e ->
                onResult(Result.failure(Exception(e.localizedMessage ?: "Failed to join Salon Privé room")))
            }
    }

    private fun listenToSalonRoom(code: String) {
        salonRoomListener?.remove()
        salonRoomListener = firestore?.collection("salonPriveRooms")?.document(code)
            ?.addSnapshotListener(cloudSyncExecutor) { snap, _ ->
                if (snap != null && snap.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    val players = (snap.get("seatedPlayers") as? List<String>).orEmpty()
                    _activeSalonRoom.value = SalonPriveRoom(
                        roomCode = code,
                        hostName = snap.getString("hostName") ?: "VIP Host",
                        hostMobile = snap.getString("hostMobile") ?: "",
                        tableId = snap.getString("tableId") ?: "tbl_roulette_1",
                        tableName = snap.getString("tableName") ?: "Salon Privé Roulette",
                        isSoloPrivate = snap.getBoolean("isSoloPrivate") ?: false,
                        minBet = snap.getDouble("minBet") ?: 100.0,
                        seatedPlayers = players,
                        createdAt = snap.getLong("createdAt") ?: System.currentTimeMillis()
                    )
                }
            }
    }

    fun leaveSalonPriveRoom() {
        salonRoomListener?.remove()
        salonRoomListener = null
        _activeSalonRoom.value = null
    }

    // =========================================================================
    // CRYPTO MINING & 16% MONTHLY INVESTMENT ENGINE + FINGERPRINT VAULT LOCK
    // =========================================================================

    fun setCryptoVaultLockEnabled(enabled: Boolean) {
        _cryptoVaultLockEnabled.value = enabled
        prefs.edit().putBoolean("crypto_vault_lock_enabled", enabled).apply()
        logAudit("CRYPTO_VAULT_LOCK", _currentUser.value?.mobileNumber ?: "SYSTEM", "Crypto Vault Fingerprint Lock = $enabled")
    }

    fun updateAdminCryptoSettings(
        enabled: Boolean,
        monthlyReturnPct: Double,
        withdrawalGstPct: Double,
        enabledCoins: List<String>
    ) {
        updateBitcoinMiningControl(
            enabled = enabled,
            monthlyReturnPct = monthlyReturnPct,
            apyPct = (monthlyReturnPct * 12.0).coerceIn(6.0, 2400.0),
            hashrateMultiplier = _adminConfig.value.btcHashrateMultiplier,
            withdrawalGstPct = withdrawalGstPct,
            enabledCoins = enabledCoins,
            liveVideoEnabled = _adminConfig.value.isLiveMiningVideoEnabled,
            liveStreamUrl = _adminConfig.value.btcLiveStreamUrl,
            poolLabel = _adminConfig.value.btcPoolDifficultyLabel
        )
    }

    fun updateBitcoinMiningControl(
        enabled: Boolean,
        monthlyReturnPct: Double,
        apyPct: Double,
        hashrateMultiplier: Double,
        withdrawalGstPct: Double,
        enabledCoins: List<String>,
        liveVideoEnabled: Boolean,
        liveStreamUrl: String,
        poolLabel: String
    ) {
        val cleanReturn = monthlyReturnPct.coerceIn(0.5, 200.0)
        val cleanApy = apyPct.coerceIn(1.0, 2400.0)
        val cleanMult = hashrateMultiplier.coerceIn(0.25, 10.0)
        val cleanGst = withdrawalGstPct.coerceIn(0.0, 50.0)
        val cleanCoins = enabledCoins.map { it.trim().uppercase() }.distinct()
            .ifEmpty { listOf("BTC") }
        val cleanUrl = liveStreamUrl.trim().ifBlank {
            "https://m.youtube.com/results?search_query=bitcoin+mining+farm+live+4k"
        }
        val cleanPool = poolLabel.trim().ifBlank { "AntPool • SHA-256D • 24x7 Verified" }

        _adminConfig.value = _adminConfig.value.copy(
            isCryptoMiningEnabled = enabled,
            cryptoMonthlyReturnPct = cleanReturn,
            btcMiningApyPct = cleanApy,
            btcHashrateMultiplier = cleanMult,
            withdrawalGstPercent = cleanGst,
            enabledCryptoCoins = cleanCoins,
            isLiveMiningVideoEnabled = liveVideoEnabled,
            btcLiveStreamUrl = cleanUrl,
            btcPoolDifficultyLabel = cleanPool
        )
        prefs.edit()
            .putBoolean("crypto_mining_enabled", enabled)
            .putFloat("crypto_monthly_return_pct", cleanReturn.toFloat())
            .putFloat("btc_mining_apy_pct", cleanApy.toFloat())
            .putFloat("btc_hashrate_multiplier", cleanMult.toFloat())
            .putFloat("withdrawal_gst_percent", cleanGst.toFloat())
            .putString("crypto_enabled_coins", cleanCoins.joinToString(","))
            .putBoolean("btc_live_mining_video_enabled", liveVideoEnabled)
            .putString("btc_live_stream_url", cleanUrl)
            .putString("btc_pool_difficulty_label", cleanPool)
            .apply()
        syncAdminConfigToCloud()
        logAudit(
            "ADMIN_BTC_MINING_CONTROL",
            "SYSTEM",
            "Mining=$enabled, ROI=${cleanReturn}%/mo, APY=${cleanApy}%, Mult=${cleanMult}x, LiveVideo=$liveVideoEnabled, GST=${cleanGst}%"
        )
    }

    fun adminSaveMiningPlan(plan: DashboardInvestPlan): Result<DashboardInvestPlan> {
        val cleanTitle = plan.title.trim()
        if (cleanTitle.length < 2) {
            return Result.failure(Exception("Plan name kam se kam 2 characters ka hona chahiye"))
        }
        if (plan.priceInr < 100.0) {
            return Result.failure(Exception("Plan price kam se kam ₹100 honi chahiye"))
        }
        val cleanDays = plan.durationDays.coerceIn(1, 1095)
        val cleanRate = plan.monthlyReturnPct.coerceIn(0.5, 200.0)
        val sanitizedPlan = plan.copy(
            id = plan.id.trim().ifBlank { "plan_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}" },
            title = cleanTitle,
            sectionLabel = plan.sectionLabel.trim().ifBlank { "${plan.tier.label} • ₹${plan.priceInr.toInt()}" },
            ribbonBadge = plan.ribbonBadge.trim().ifBlank { "★ ${cleanDays}D Plan" },
            priceInr = sanitizeMoney(plan.priceInr),
            durationDays = cleanDays,
            monthlyReturnPct = cleanRate,
            rigPowerLabel = plan.rigPowerLabel.trim().ifBlank { "120 GH/s Rig" }
        )

        val currentBase = DashboardPlanCatalog.resolvePlans(
            monthlyReturnPct = _adminConfig.value.cryptoMonthlyReturnPct,
            customPlans = _adminConfig.value.customMiningPlans
        ).toMutableList()
        val existingIdx = currentBase.indexOfFirst { it.id == sanitizedPlan.id }
        val isEdit = existingIdx >= 0
        if (isEdit) {
            currentBase[existingIdx] = sanitizedPlan
        } else {
            currentBase.add(0, sanitizedPlan)
        }

        _adminConfig.value = _adminConfig.value.copy(customMiningPlans = currentBase)
        prefs.edit().putString("custom_mining_plans_json", DashboardPlanCatalog.serializePlans(currentBase)).apply()
        syncAdminConfigToCloud()
        logAudit(
            if (isEdit) "ADMIN_UPDATE_PLAN" else "ADMIN_ADD_PLAN",
            "PLAN_PROGRAM",
            "${if (isEdit) "Updated" else "Added"} ${sanitizedPlan.title}: ₹${sanitizedPlan.priceInr.toInt()} • ${sanitizedPlan.durationDays}D @ ${sanitizedPlan.monthlyReturnPct}%/mo"
        )
        return Result.success(sanitizedPlan)
    }

    fun adminToggleMiningPlanEnabled(planId: String, enabled: Boolean): Result<Unit> {
        val currentBase = DashboardPlanCatalog.resolvePlans(
            monthlyReturnPct = _adminConfig.value.cryptoMonthlyReturnPct,
            customPlans = _adminConfig.value.customMiningPlans
        )
        val idx = currentBase.indexOfFirst { it.id == planId }
        if (idx < 0) return Result.failure(Exception("Plan not found"))
        val updated = currentBase.map { if (it.id == planId) it.copy(isEnabled = enabled) else it }
        _adminConfig.value = _adminConfig.value.copy(customMiningPlans = updated)
        prefs.edit().putString("custom_mining_plans_json", DashboardPlanCatalog.serializePlans(updated)).apply()
        syncAdminConfigToCloud()
        logAudit("ADMIN_TOGGLE_PLAN", "PLAN_PROGRAM", "${currentBase[idx].title} set enabled=$enabled")
        return Result.success(Unit)
    }

    fun adminDeleteMiningPlan(planId: String): Result<Unit> {
        val currentBase = DashboardPlanCatalog.resolvePlans(
            monthlyReturnPct = _adminConfig.value.cryptoMonthlyReturnPct,
            customPlans = _adminConfig.value.customMiningPlans
        )
        val target = currentBase.find { it.id == planId } ?: return Result.failure(Exception("Plan not found"))
        if (currentBase.size <= 1) {
            return Result.failure(Exception("Kam se kam 1 plan active rakhna zaroori hai"))
        }
        val updated = currentBase.filterNot { it.id == planId }
        _adminConfig.value = _adminConfig.value.copy(customMiningPlans = updated)
        prefs.edit().putString("custom_mining_plans_json", DashboardPlanCatalog.serializePlans(updated)).apply()
        syncAdminConfigToCloud()
        logAudit("ADMIN_DELETE_PLAN", "PLAN_PROGRAM", "Removed plan ${target.title} (₹${target.priceInr.toInt()})")
        return Result.success(Unit)
    }

    fun adminResetDefaultMiningPlans(): Result<Unit> {
        _adminConfig.value = _adminConfig.value.copy(customMiningPlans = emptyList())
        prefs.edit().remove("custom_mining_plans_json").apply()
        syncAdminConfigToCloud()
        logAudit("ADMIN_RESET_PLANS", "PLAN_PROGRAM", "Reset all plans back to Default Catalog")
        return Result.success(Unit)
    }

    fun adminManageCryptoPosition(
        positionId: String,
        bonusYieldInr: Double = 0.0,
        newMonthlyRatePct: Double? = null,
        setActive: Boolean? = null,
        forceSettle: Boolean = false
    ): Result<String> {
        val pos = _cryptoPositions.value.find { it.id == positionId }
            ?: return Result.failure(Exception("Mining rig position not found"))
        val targetUser = _allUsers.value.find { it.mobileNumber == pos.userMobile }
            ?: _currentUser.value?.takeIf { it.mobileNumber == pos.userMobile }

        val now = System.currentTimeMillis()
        var messageSummary = ""

        if (forceSettle && pos.isActive) {
            val accrued = sanitizeMoney(CryptoRoiCalculator.calculateAccruedYield(pos, now))
            val settleAmount = sanitizeMoney(pos.principalInr + accrued + bonusYieldInr.coerceAtLeast(0.0))
            val updatedPos = pos.copy(
                lastClaimedAtMs = now,
                totalClaimedInr = sanitizeMoney(pos.totalClaimedInr + accrued + bonusYieldInr.coerceAtLeast(0.0)),
                isActive = false
            )
            val updatedList = _cryptoPositions.value.map { if (it.id == positionId) updatedPos else it }
            _cryptoPositions.value = updatedList
            prefs.edit().putString("crypto_positions_json", serializeCryptoPositions(updatedList)).apply()
            syncCryptoPositionToCloud(updatedPos)

            if (targetUser != null) {
                val updatedUser = targetUser.copy(
                    wallet = targetUser.wallet.copy(
                        winningsBalance = sanitizeMoney(targetUser.wallet.winningsBalance + settleAmount)
                    ),
                    totalWonAmount = sanitizeMoney(targetUser.totalWonAmount + accrued + bonusYieldInr.coerceAtLeast(0.0))
                )
                updateUserInList(updatedUser)
                if (_currentUser.value?.mobileNumber == updatedUser.mobileNumber) {
                    _currentUser.value = updatedUser
                    saveUserLocal(updatedUser)
                }
                syncUserToCloud(updatedUser)
                addTransaction(
                    TransactionRecord(
                        id = "STL-${Random.nextInt(10000, 99999)}",
                        userName = updatedUser.name,
                        userMobile = updatedUser.mobileNumber,
                        type = TransactionType.ADMIN_CREDIT,
                        amount = settleAmount,
                        status = TransactionStatus.APPROVED,
                        paymentMethod = "Bitcoin Rig Settlement",
                        remarks = "Admin settled ${pos.coinId} rig (Principal + Yield ₹${String.format("%.2f", settleAmount)})"
                    )
                )
            }
            messageSummary = "Settled rig ${pos.id} (+₹${String.format("%.2f", settleAmount)})"
        } else {
            val cleanBonus = bonusYieldInr.coerceAtLeast(0.0)
            val cleanRate = newMonthlyRatePct?.coerceIn(0.5, 200.0) ?: pos.monthlyReturnPct
            val nextActive = setActive ?: pos.isActive

            val updatedPos = pos.copy(
                monthlyReturnPct = cleanRate,
                isActive = nextActive,
                totalClaimedInr = sanitizeMoney(pos.totalClaimedInr + cleanBonus)
            )
            val updatedList = _cryptoPositions.value.map { if (it.id == positionId) updatedPos else it }
            _cryptoPositions.value = updatedList
            prefs.edit().putString("crypto_positions_json", serializeCryptoPositions(updatedList)).apply()
            syncCryptoPositionToCloud(updatedPos)

            if (cleanBonus > 0.0 && targetUser != null) {
                val updatedUser = targetUser.copy(
                    wallet = targetUser.wallet.copy(
                        winningsBalance = sanitizeMoney(targetUser.wallet.winningsBalance + cleanBonus)
                    ),
                    totalWonAmount = sanitizeMoney(targetUser.totalWonAmount + cleanBonus)
                )
                updateUserInList(updatedUser)
                if (_currentUser.value?.mobileNumber == updatedUser.mobileNumber) {
                    _currentUser.value = updatedUser
                    saveUserLocal(updatedUser)
                }
                syncUserToCloud(updatedUser)
                addTransaction(
                    TransactionRecord(
                        id = "MYL-${Random.nextInt(10000, 99999)}",
                        userName = updatedUser.name,
                        userMobile = updatedUser.mobileNumber,
                        type = TransactionType.BONUS_CREDIT,
                        amount = cleanBonus,
                        status = TransactionStatus.APPROVED,
                        paymentMethod = "Bitcoin Mining Yield Boost",
                        remarks = "Admin credited +₹${String.format("%.2f", cleanBonus)} mining yield (${pos.coinId})"
                    )
                )
            }
            messageSummary = "Updated ${pos.coinId} rig: Rate=${cleanRate}%/mo, Active=$nextActive" +
                if (cleanBonus > 0.0) ", +₹${cleanBonus.toInt()} credited" else ""
        }

        logAudit("ADMIN_RIG_CONTROL", pos.userMobile, messageSummary)
        return Result.success(messageSummary)
    }

    fun getUserCryptoPositions(mobile: String? = _currentUser.value?.mobileNumber): List<CryptoInvestmentPosition> {
        if (mobile.isNullOrBlank()) return emptyList()
        return _cryptoPositions.value.filter { it.userMobile == mobile }
    }

    fun startCryptoInvestment(
        coin: CryptoCoin,
        amount: Double,
        durationMonths: Int,
        isCompounded: Boolean,
        planName: String = "",
        durationDays: Int = 0,
        overrideMonthlyReturnPct: Double? = null
    ): Result<CryptoInvestmentPosition> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val cfg = _adminConfig.value
        if (!cfg.isCryptoMiningEnabled) {
            return Result.failure(Exception("Crypto Mining & Investment is currently paused by Admin."))
        }
        if (coin.id !in cfg.enabledCryptoCoins) {
            return Result.failure(Exception("${coin.displayName} (${coin.symbol}) is currently disabled by Admin."))
        }
        if (amount < 100.0) {
            return Result.failure(Exception("Minimum investment / mining amount is ₹100"))
        }
        if (user.wallet.totalBalance < amount) {
            return Result.failure(Exception("Insufficient wallet balance. Available: ₹${String.format("%.2f", user.wallet.totalBalance)}. Add funds via UPI Deposit."))
        }

        // Debit Deposit first, then Winnings, then Bonus so winnings stay protected when possible
        var remaining = amount
        val depDeduct = kotlin.math.min(user.wallet.depositBalance, remaining)
        remaining -= depDeduct
        val winDeduct = kotlin.math.min(user.wallet.winningsBalance, remaining)
        remaining -= winDeduct
        val bonDeduct = kotlin.math.min(user.wallet.bonusBalance, remaining)

        val updatedWallet = Wallet(
            depositBalance = sanitizeMoney(user.wallet.depositBalance - depDeduct),
            winningsBalance = sanitizeMoney(user.wallet.winningsBalance - winDeduct),
            bonusBalance = sanitizeMoney(user.wallet.bonusBalance - bonDeduct)
        )
        val updatedUser = user.copy(wallet = updatedWallet)
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        saveUserLocal(updatedUser)
        syncUserToCloud(updatedUser)

        val now = System.currentTimeMillis()
        val effectiveDays = if (durationDays > 0) durationDays else durationMonths.coerceIn(1, 36) * 30
        val effectiveMonthlyRate = overrideMonthlyReturnPct?.coerceIn(0.5, 200.0) ?: cfg.cryptoMonthlyReturnPct
        val pos = CryptoInvestmentPosition(
            id = "CRYP-${now}-${Random.nextInt(100, 999)}",
            userMobile = user.mobileNumber,
            coinId = coin.id,
            principalInr = sanitizeMoney(amount),
            monthlyReturnPct = effectiveMonthlyRate,
            durationMonths = durationMonths.coerceIn(1, 36),
            isCompounded = isCompounded,
            startedAtMs = now,
            lastClaimedAtMs = now,
            totalClaimedInr = 0.0,
            isActive = true,
            planName = planName.ifBlank { "${coin.symbol} Cloud Plan" },
            durationDays = effectiveDays,
            lastHourlyCreditAtMs = now,
            totalHourlyCreditedInr = 0.0,
            hourlyCreditsCount = 0
        )

        val updatedList = listOf(pos) + _cryptoPositions.value
        _cryptoPositions.value = updatedList
        prefs.edit().putString("crypto_positions_json", serializeCryptoPositions(updatedList)).apply()
        syncCryptoPositionToCloud(pos)

        addTransaction(
            TransactionRecord(
                id = "INV-${Random.nextInt(10000, 99999)}",
                userName = user.name,
                userMobile = user.mobileNumber,
                type = TransactionType.GAME_BET,
                amount = amount,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Crypto Mining Vault",
                remarks = "Started ${pos.planName} • ${coin.symbol} (${effectiveDays}D @ ${pos.monthlyReturnPct}%/mo)"
            )
        )
        logAudit("CRYPTO_INVEST", user.mobileNumber, "Invested ₹${amount.toInt()} in ${pos.planName} (${coin.symbol}) @ ${pos.monthlyReturnPct}%/mo")
        return Result.success(pos)
    }

    fun claimCryptoMiningYield(positionId: String): Result<Double> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val pos = _cryptoPositions.value.find { it.id == positionId && it.userMobile == user.mobileNumber }
            ?: return Result.failure(Exception("Mining position not found"))
        if (!pos.isActive) return Result.failure(Exception("Position is already closed"))

        val now = System.currentTimeMillis()
        val accrued = sanitizeMoney(CryptoRoiCalculator.calculateAccruedYield(pos, now))
        if (accrued < 0.01) {
            return Result.failure(Exception("Mined yield is still accumulating (min ₹0.01 required to claim)."))
        }

        val updatedPos = pos.copy(
            lastClaimedAtMs = now,
            totalClaimedInr = sanitizeMoney(pos.totalClaimedInr + accrued)
        )
        val updatedList = _cryptoPositions.value.map { if (it.id == positionId) updatedPos else it }
        _cryptoPositions.value = updatedList
        prefs.edit().putString("crypto_positions_json", serializeCryptoPositions(updatedList)).apply()
        syncCryptoPositionToCloud(updatedPos)

        val updatedWallet = user.wallet.copy(
            winningsBalance = sanitizeMoney(user.wallet.winningsBalance + accrued)
        )
        val updatedUser = user.copy(
            wallet = updatedWallet,
            totalWonAmount = sanitizeMoney(user.totalWonAmount + accrued)
        )
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        saveUserLocal(updatedUser)
        syncUserToCloud(updatedUser)

        addTransaction(
            TransactionRecord(
                id = "YLD-${Random.nextInt(10000, 99999)}",
                userName = user.name,
                userMobile = user.mobileNumber,
                type = TransactionType.BONUS_CREDIT,
                amount = accrued,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Crypto Mining Yield",
                remarks = "Claimed ${pos.coinId} mining profit (₹${String.format("%.2f", accrued)})"
            )
        )
        return Result.success(accrued)
    }

    fun withdrawDailyPlanAccrual(
        positionId: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<DailyWithdrawalReceipt> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val pos = _cryptoPositions.value.find { it.id == positionId && it.userMobile == user.mobileNumber }
            ?: return Result.failure(Exception("Mining plan position not found"))
        if (!pos.isActive) return Result.failure(Exception("This plan is already closed/settled"))
        if (pos.remainingDailyClaims <= 0) {
            return Result.failure(Exception("All ${pos.effectiveDurationDays} daily payouts for ${pos.planName} are already completed."))
        }

        val todayKey = CryptoRoiCalculator.todayDateKey(nowMs)
        if (pos.lastDailyWithdrawDate == todayKey) {
            val countdown = CryptoRoiCalculator.formatCountdownHms(CryptoRoiCalculator.millisUntilNextDay(nowMs))
            return Result.failure(
                Exception("Aaj ka Daily Withdrawal (₹${String.format(Locale.US, "%.2f", pos.exactDailyAccrualInr)}) pehle hi ho chuka hai! Next withdrawal in $countdown.")
            )
        }

        val dailyAmount = sanitizeMoney(pos.exactDailyAccrualInr)
        if (dailyAmount < 0.01) {
            return Result.failure(Exception("Calculated daily accrual is below ₹0.01"))
        }

        val newDayCount = pos.dailyWithdrawCount + 1
        val nextHourlyAnchor = maxOf(pos.effectiveHourlyAnchorMs(), nowMs + (24L * CryptoRoiCalculator.MILLIS_PER_HOUR))
        val updatedPos = pos.copy(
            lastClaimedAtMs = nowMs,
            totalClaimedInr = sanitizeMoney(pos.totalClaimedInr + dailyAmount),
            lastDailyWithdrawDate = todayKey,
            dailyWithdrawCount = newDayCount,
            lastHourlyCreditAtMs = nextHourlyAnchor
        )
        val updatedList = _cryptoPositions.value.map { if (it.id == positionId) updatedPos else it }
        _cryptoPositions.value = updatedList
        prefs.edit().putString("crypto_positions_json", serializeCryptoPositions(updatedList)).apply()
        syncCryptoPositionToCloud(updatedPos)

        val updatedWallet = user.wallet.copy(
            winningsBalance = sanitizeMoney(user.wallet.winningsBalance + dailyAmount)
        )
        val updatedUser = user.copy(
            wallet = updatedWallet,
            totalWonAmount = sanitizeMoney(user.totalWonAmount + dailyAmount)
        )
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        saveUserLocal(updatedUser)
        syncUserToCloud(updatedUser)

        val label = pos.planName.ifBlank { "${pos.coinId} Plan" }
        addTransaction(
            TransactionRecord(
                id = "DWD-${Random.nextInt(10000, 99999)}",
                userName = user.name,
                userMobile = user.mobileNumber,
                type = TransactionType.BONUS_CREDIT,
                amount = dailyAmount,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Daily Plan Withdrawal",
                remarks = "Daily Withdrawal • $label (Day $newDayCount/${pos.effectiveDurationDays}) • ₹${String.format(Locale.US, "%.2f", dailyAmount)}"
            )
        )
        logAudit(
            "DAILY_PLAN_WITHDRAW",
            user.mobileNumber,
            "Withdrew daily accrual ₹${String.format(Locale.US, "%.2f", dailyAmount)} for $label (Day $newDayCount/${pos.effectiveDurationDays})"
        )
        return Result.success(
            DailyWithdrawalReceipt(
                positionId = pos.id,
                planName = label,
                coinId = pos.coinId,
                amountInr = dailyAmount,
                dayNumber = newDayCount,
                totalDays = pos.effectiveDurationDays,
                dateKey = todayKey
            )
        )
    }

    fun withdrawAllEligibleDailyAccruals(
        nowMs: Long = System.currentTimeMillis()
    ): Result<DailyWithdrawalBatchReceipt> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val todayKey = CryptoRoiCalculator.todayDateKey(nowMs)
        val eligible = _cryptoPositions.value.filter {
            it.userMobile == user.mobileNumber && it.canWithdrawDailyToday(todayKey)
        }
        if (eligible.isEmpty()) {
            val countdown = CryptoRoiCalculator.formatCountdownHms(CryptoRoiCalculator.millisUntilNextDay(nowMs))
            return Result.failure(Exception("Aaj ke sabhi eligible plans ka Daily Withdrawal ho chuka hai. Next window in $countdown."))
        }

        val eligibleIds = eligible.map { it.id }.toSet()
        var totalBatchAmount = 0.0
        val updatedPositions = _cryptoPositions.value.map { pos ->
            if (pos.id in eligibleIds) {
                val dailyAmt = sanitizeMoney(pos.exactDailyAccrualInr)
                totalBatchAmount += dailyAmt
                val nextHourlyAnchor = maxOf(pos.effectiveHourlyAnchorMs(), nowMs + (24L * CryptoRoiCalculator.MILLIS_PER_HOUR))
                val newPos = pos.copy(
                    lastClaimedAtMs = nowMs,
                    totalClaimedInr = sanitizeMoney(pos.totalClaimedInr + dailyAmt),
                    lastDailyWithdrawDate = todayKey,
                    dailyWithdrawCount = pos.dailyWithdrawCount + 1,
                    lastHourlyCreditAtMs = nextHourlyAnchor
                )
                syncCryptoPositionToCloud(newPos)
                newPos
            } else {
                pos
            }
        }
        totalBatchAmount = sanitizeMoney(totalBatchAmount)

        _cryptoPositions.value = updatedPositions
        prefs.edit().putString("crypto_positions_json", serializeCryptoPositions(updatedPositions)).apply()

        val updatedWallet = user.wallet.copy(
            winningsBalance = sanitizeMoney(user.wallet.winningsBalance + totalBatchAmount)
        )
        val updatedUser = user.copy(
            wallet = updatedWallet,
            totalWonAmount = sanitizeMoney(user.totalWonAmount + totalBatchAmount)
        )
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        saveUserLocal(updatedUser)
        syncUserToCloud(updatedUser)

        addTransaction(
            TransactionRecord(
                id = "DWDB-${Random.nextInt(10000, 99999)}",
                userName = user.name,
                userMobile = user.mobileNumber,
                type = TransactionType.BONUS_CREDIT,
                amount = totalBatchAmount,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Daily Plan Withdrawal",
                remarks = "Batch Daily Withdrawal (${eligible.size} plans) • ₹${String.format(Locale.US, "%.2f", totalBatchAmount)}"
            )
        )
        logAudit(
            "DAILY_PLAN_BATCH_WITHDRAW",
            user.mobileNumber,
            "Batch withdrew ₹${String.format(Locale.US, "%.2f", totalBatchAmount)} across ${eligible.size} active plans"
        )
        return Result.success(
            DailyWithdrawalBatchReceipt(
                plansWithdrawnCount = eligible.size,
                totalAmountInr = totalBatchAmount,
                dateKey = todayKey
            )
        )
    }

    /**
     * Automatically credits 1/24th of each active plan's Daily Profit into the user's
     * withdrawable balance (`winningsBalance`) for every completed elapsed hour.
     */
    fun processHourlyProfitAutoCredits(
        nowMs: Long = System.currentTimeMillis()
    ): Result<HourlyProfitBatchReceipt> = synchronized(this) {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val duePositions = _cryptoPositions.value.filter {
            it.userMobile == user.mobileNumber && it.pendingHourlyCount(nowMs) > 0
        }
        if (duePositions.isEmpty()) {
            return Result.success(
                HourlyProfitBatchReceipt(
                    plansCreditedCount = 0,
                    hoursCreditedTotal = 0,
                    totalAmountInr = 0.0,
                    creditedAtMs = nowMs
                )
            )
        }

        val dueById = duePositions.associateBy { it.id }
        var totalCreditAmount = 0.0
        var totalHoursCredited = 0
        var creditedPlans = 0
        val hourlyHistoryEntries = mutableListOf<TransactionRecord>()

        val updatedPositions = _cryptoPositions.value.map { pos ->
            if (pos.id in dueById) {
                val dueHours = pos.pendingHourlyCount(nowMs)
                val perHourAmt = sanitizeMoney(pos.hourlyYieldInr)
                val dueAmt = sanitizeMoney(perHourAmt * dueHours)
                if (dueHours > 0 && perHourAmt >= 0.01 && dueAmt >= 0.01) {
                    creditedPlans += 1
                    totalHoursCredited += dueHours
                    totalCreditAmount += dueAmt
                    val anchorMs = pos.effectiveHourlyAnchorMs()
                    val newAnchorMs = anchorMs + (dueHours.toLong() * CryptoRoiCalculator.MILLIS_PER_HOUR)
                    val planLabel = pos.planName.ifBlank { pos.coin.displayName }
                    val maxDetailedHours = 120
                    val detailedStart = if (dueHours > maxDetailedHours) dueHours - maxDetailedHours + 1 else 1

                    if (dueHours > maxDetailedHours) {
                        val catchupCount = detailedStart - 1
                        val catchupAmt = sanitizeMoney(perHourAmt * catchupCount)
                        val catchupTs = anchorMs + (catchupCount.toLong() * CryptoRoiCalculator.MILLIS_PER_HOUR)
                        hourlyHistoryEntries.add(
                            TransactionRecord(
                                id = "HRLY-${pos.id.takeLast(6)}-B${pos.hourlyCreditsCount + catchupCount}",
                                userName = user.name,
                                userMobile = user.mobileNumber,
                                type = TransactionType.BONUS_CREDIT,
                                amount = catchupAmt,
                                status = TransactionStatus.APPROVED,
                                paymentMethod = "Hourly Auto-Profit",
                                remarks = "Hours #${pos.hourlyCreditsCount + 1}-#${pos.hourlyCreditsCount + catchupCount} Profit • $planLabel • +₹${String.format(Locale.US, "%.2f", catchupAmt)}",
                                timestamp = catchupTs
                            )
                        )
                    }

                    for (h in detailedStart..dueHours) {
                        val hourNumber = pos.hourlyCreditsCount + h
                        val hourTimestampMs = anchorMs + (h.toLong() * CryptoRoiCalculator.MILLIS_PER_HOUR)
                        hourlyHistoryEntries.add(
                            TransactionRecord(
                                id = "HRLY-${pos.id.takeLast(6)}-H$hourNumber",
                                userName = user.name,
                                userMobile = user.mobileNumber,
                                type = TransactionType.BONUS_CREDIT,
                                amount = perHourAmt,
                                status = TransactionStatus.APPROVED,
                                paymentMethod = "Hourly Auto-Profit",
                                remarks = "Hour #$hourNumber Profit • $planLabel • +₹${String.format(Locale.US, "%.2f", perHourAmt)}/hr",
                                timestamp = hourTimestampMs
                            )
                        )
                    }

                    val newPos = pos.copy(
                        lastClaimedAtMs = maxOf(pos.lastClaimedAtMs, newAnchorMs),
                        totalClaimedInr = sanitizeMoney(pos.totalClaimedInr + dueAmt),
                        lastHourlyCreditAtMs = newAnchorMs,
                        totalHourlyCreditedInr = sanitizeMoney(pos.totalHourlyCreditedInr + dueAmt),
                        hourlyCreditsCount = pos.hourlyCreditsCount + dueHours
                    )
                    syncCryptoPositionToCloud(newPos)
                    newPos
                } else {
                    pos
                }
            } else {
                pos
            }
        }

        totalCreditAmount = sanitizeMoney(totalCreditAmount)
        if (totalCreditAmount < 0.01 || creditedPlans == 0) {
            return Result.success(
                HourlyProfitBatchReceipt(
                    plansCreditedCount = 0,
                    hoursCreditedTotal = 0,
                    totalAmountInr = 0.0,
                    creditedAtMs = nowMs
                )
            )
        }

        _cryptoPositions.value = updatedPositions
        prefs.edit().putString("crypto_positions_json", serializeCryptoPositions(updatedPositions)).apply()

        val updatedWallet = user.wallet.copy(
            winningsBalance = sanitizeMoney(user.wallet.winningsBalance + totalCreditAmount)
        )
        val updatedUser = user.copy(
            wallet = updatedWallet,
            totalWonAmount = sanitizeMoney(user.totalWonAmount + totalCreditAmount)
        )
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        saveUserLocal(updatedUser)
        syncUserToCloud(updatedUser)

        addTransactionsBatch(hourlyHistoryEntries)
        logAudit(
            "HOURLY_PROFIT_CREDIT",
            user.mobileNumber,
            "Auto-credited ₹${String.format(Locale.US, "%.2f", totalCreditAmount)} for $totalHoursCredited hr across $creditedPlans active plan(s)"
        )
        return Result.success(
            HourlyProfitBatchReceipt(
                plansCreditedCount = creditedPlans,
                hoursCreditedTotal = totalHoursCredited,
                totalAmountInr = totalCreditAmount,
                creditedAtMs = nowMs
            )
        )
    }

    fun redeemCryptoPrincipal(positionId: String): Result<Double> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val pos = _cryptoPositions.value.find { it.id == positionId && it.userMobile == user.mobileNumber }
            ?: return Result.failure(Exception("Mining position not found"))
        if (!pos.isActive) return Result.failure(Exception("Position is already redeemed"))

        val now = System.currentTimeMillis()
        if (!pos.isMatured(now)) {
            val remDays = pos.remainingDays(now)
            return Result.failure(
                Exception("Plan validity abhi poori nahi hui hai ($remDays din baaki hain). Validity poori hone se pehle poora paisa nahi nikal sakte — sirf Daily Yield nikal sakte hain!")
            )
        }

        val accrued = sanitizeMoney(CryptoRoiCalculator.calculateAccruedYield(pos, now))
        val totalCredit = sanitizeMoney(pos.principalInr + accrued)

        val updatedPos = pos.copy(
            lastClaimedAtMs = now,
            totalClaimedInr = sanitizeMoney(pos.totalClaimedInr + accrued),
            isActive = false
        )
        val updatedList = _cryptoPositions.value.map { if (it.id == positionId) updatedPos else it }
        _cryptoPositions.value = updatedList
        prefs.edit().putString("crypto_positions_json", serializeCryptoPositions(updatedList)).apply()
        syncCryptoPositionToCloud(updatedPos)

        val updatedWallet = user.wallet.copy(
            winningsBalance = sanitizeMoney(user.wallet.winningsBalance + totalCredit)
        )
        val updatedUser = user.copy(wallet = updatedWallet)
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        saveUserLocal(updatedUser)
        syncUserToCloud(updatedUser)

        addTransaction(
            TransactionRecord(
                id = "RDM-${Random.nextInt(10000, 99999)}",
                userName = user.name,
                userMobile = user.mobileNumber,
                type = TransactionType.ADMIN_CREDIT,
                amount = totalCredit,
                status = TransactionStatus.APPROVED,
                paymentMethod = "Crypto Portfolio Redeem",
                remarks = "Matured ${pos.coinId} principal ₹${String.format("%.2f", pos.principalInr)} + yield ₹${String.format("%.2f", accrued)}"
            )
        )
        return Result.success(totalCredit)
    }

    fun submitUserKyc(
        fullName: String,
        panNumber: String,
        aadhaarNumber: String
    ): Result<User> {
        val cur = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val cleanName = fullName.trim()
        val cleanPan = panNumber.trim().uppercase(java.util.Locale.US)
        val cleanAadhaar = aadhaarNumber.filter { it.isDigit() }
        if (cleanName.length < 3) {
            return Result.failure(Exception("Kripya apna poora naam (kam se kam 3 akshar) dalein"))
        }
        if (!Regex("^[A-Z]{5}[0-9]{4}[A-Z]$").matches(cleanPan)) {
            return Result.failure(Exception("Sahi 10-character PAN number dalein (e.g. ABCDE1234F)"))
        }
        if (cleanAadhaar.length != 12) {
            return Result.failure(Exception("Sahi 12-digit Aadhaar number dalein"))
        }

        val updated = cur.copy(
            kycStatus = KycStatus.PENDING_VERIFICATION,
            kycFullName = cleanName,
            kycPanNumber = cleanPan,
            kycAadhaarNumber = cleanAadhaar,
            kycSubmittedAt = System.currentTimeMillis(),
            kycRemarks = "Submitted for Admin Verification"
        )
        _currentUser.value = updated
        updateUserInList(updated)
        saveUserLocal(updated)
        syncUserToCloud(updated)
        logAudit("KYC_SUBMITTED", updated.mobileNumber, "KYC submitted by $cleanName (PAN: $cleanPan)")
        return Result.success(updated)
    }

    fun adminUpdateUserKyc(
        mobile: String,
        newStatus: KycStatus,
        remarks: String = ""
    ): Result<Unit> {
        val target = _allUsers.value.find { it.mobileNumber == mobile }
            ?: loadUserFromPrefs(mobile)
            ?: return Result.failure(Exception("User not found"))

        val finalRemarks = remarks.ifBlank {
            when (newStatus) {
                KycStatus.VERIFIED -> "Verified by Admin"
                KycStatus.REJECTED -> "Rejected by Admin — please resubmit clear details"
                else -> "Updated by Admin"
            }
        }
        val updated = target.copy(
            kycStatus = newStatus,
            kycRemarks = finalRemarks
        )
        updateUserInList(updated)
        if (_currentUser.value?.mobileNumber == mobile) {
            _currentUser.value = updated
        }
        saveUserLocal(updated)
        syncUserToCloud(updated, isAdminAction = true)
        logAudit("ADMIN_KYC_UPDATE", mobile, "KYC set to ${newStatus.name}: $finalRemarks")
        return Result.success(Unit)
    }

    private fun syncCryptoPositionToCloud(pos: CryptoInvestmentPosition) {
        val map = hashMapOf(
            "id" to pos.id,
            "userMobile" to pos.userMobile,
            "coinId" to pos.coinId,
            "principalInr" to pos.principalInr,
            "monthlyReturnPct" to pos.monthlyReturnPct,
            "durationMonths" to pos.durationMonths,
            "isCompounded" to pos.isCompounded,
            "startedAtMs" to pos.startedAtMs,
            "lastClaimedAtMs" to pos.lastClaimedAtMs,
            "totalClaimedInr" to pos.totalClaimedInr,
            "isActive" to pos.isActive,
            "planName" to pos.planName,
            "durationDays" to pos.durationDays,
            "lastDailyWithdrawDate" to pos.lastDailyWithdrawDate,
            "dailyWithdrawCount" to pos.dailyWithdrawCount,
            "lastHourlyCreditAtMs" to pos.lastHourlyCreditAtMs,
            "totalHourlyCreditedInr" to pos.totalHourlyCreditedInr,
            "hourlyCreditsCount" to pos.hourlyCreditsCount
        )
        firestore?.collection("crypto_investments")?.document(pos.id)?.set(map, SetOptions.merge())
    }

    // =========================================================================
    // NPCI e-NACH & AADHAAR e-MANDATE ENGINE (ANGPT MINING)
    // =========================================================================

    fun updateENachAdminConfig(
        isENachMandateEnabled: Boolean,
        requireManualENachApproval: Boolean
    ) {
        _adminConfig.value = _adminConfig.value.copy(
            isENachMandateEnabled = isENachMandateEnabled,
            requireManualENachApproval = requireManualENachApproval
        )
        prefs.edit()
            .putBoolean("enach_mandate_enabled", isENachMandateEnabled)
            .putBoolean("enach_manual_approval", requireManualENachApproval)
            .apply()
        syncAdminConfigToCloud()
        logAudit(
            "ADMIN_ENACH_CONFIG",
            "SYSTEM",
            "e-NACH=$isENachMandateEnabled (ManualApprove=$requireManualENachApproval)"
        )
    }

    fun getUserENachMandates(mobile: String? = _currentUser.value?.mobileNumber): List<ENachMandateRecord> {
        if (mobile.isNullOrBlank()) return emptyList()
        return _eNachMandates.value.filter { it.userMobile == mobile }
    }

    fun registerENachMandate(
        bankName: String,
        accountNumber: String,
        confirmAccountNumber: String,
        ifscCode: String,
        accountHolderName: String,
        maxAmountInr: Double,
        frequency: ENachFrequency,
        authMode: ENachAuthMode,
        linkedPlanTitle: String = "Auto-Invest SIP & Wallet Top-Up",
        aadhaarNumberOrVid: String = ""
    ): Result<ENachMandateRecord> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val cfg = _adminConfig.value
        if (!cfg.isENachMandateEnabled) {
            return Result.failure(Exception("e-NACH Mandate service is currently paused by Admin."))
        }
        val cleanBank = bankName.trim()
        val cleanAcc = accountNumber.filter { it.isDigit() }
        val cleanConfirm = confirmAccountNumber.filter { it.isDigit() }
        val cleanIfsc = ifscCode.trim().uppercase(Locale.US)
        val cleanHolder = accountHolderName.trim()
        val cleanAadhaarDigits = aadhaarNumberOrVid.filter { it.isDigit() }

        if (cleanBank.length < 2) {
            return Result.failure(Exception("Kripya sahi Bank Name chunein ya likhein"))
        }
        if (cleanHolder.length < 2) {
            return Result.failure(Exception("Account Holder Name kam se kam 2 letters ka hona chahiye"))
        }
        if (!ENachMandateCodec.isValidAccountNumber(cleanAcc)) {
            return Result.failure(Exception("Sahi 9 se 18 digit Bank Account Number dalein"))
        }
        if (cleanAcc != cleanConfirm) {
            return Result.failure(Exception("Bank Account Number aur Confirm Account Number match nahi kar rahe"))
        }
        if (!ENachMandateCodec.isValidIfsc(cleanIfsc)) {
            return Result.failure(Exception("Sahi 11-character IFSC Code dalein (e.g. SBIN0001234)"))
        }
        if (maxAmountInr < 500.0 || maxAmountInr > 1000000.0) {
            return Result.failure(Exception("Mandate Max Limit ₹500 se ₹10,00,000 ke beech honi chahiye"))
        }

        // Security: Never persist or log raw 12-digit Aadhaar or 16-digit VID. Mask immediately.
        var maskedAadhaar = ""
        var eSignTxnRef = ""
        val now = System.currentTimeMillis()
        if (authMode == ENachAuthMode.AADHAAR_ESIGN) {
            if (!ENachMandateCodec.isValidAadhaarOrVid(cleanAadhaarDigits)) {
                return Result.failure(Exception("Kripya valid 12-digit Aadhaar Number ya 16-digit VID dalein"))
            }
            maskedAadhaar = ENachMandateCodec.maskAadhaarOrVid(cleanAadhaarDigits)
            eSignTxnRef = "UIDAI-${now % 1000000L}-${Random.nextInt(1000, 9999)}"
        }

        val id = "NACH-${now}-${Random.nextInt(100, 999)}"
        val umrn = "UMRN${cleanIfsc.take(4)}${now % 100000000L}${Random.nextInt(10, 99)}"
        val mandate = ENachMandateRecord(
            id = id,
            umrn = umrn,
            userMobile = user.mobileNumber,
            userName = user.name,
            bankName = cleanBank,
            accountNumber = cleanAcc,
            ifscCode = cleanIfsc,
            accountHolderName = cleanHolder,
            maxAmountInr = sanitizeMoney(maxAmountInr),
            frequency = frequency,
            authMode = authMode,
            linkedPlanTitle = linkedPlanTitle.trim().ifBlank { "Auto-Invest SIP & Wallet Top-Up" },
            aadhaarMasked = maskedAadhaar,
            eSignTxnRef = eSignTxnRef,
            status = ENachMandateStatus.PENDING_ESIGN,
            eSignVerified = false,
            createdAtMs = now,
            remarks = if (authMode == ENachAuthMode.AADHAAR_ESIGN) {
                "Awaiting UIDAI Aadhaar e-Sign OTP ($maskedAadhaar)"
            } else {
                "Awaiting NPCI e-Sign verification"
            }
        )

        val updated = listOf(mandate) + _eNachMandates.value
        _eNachMandates.value = updated
        prefs.edit().putString("e_nach_mandates_json", ENachMandateCodec.serialize(updated)).apply()
        syncENachMandateToCloud(mandate)
        val aadhaarNote = if (maskedAadhaar.isNotBlank()) ", Aadhaar=$maskedAadhaar" else ""
        logAudit("ENACH_REGISTER", user.mobileNumber, "Registered e-NACH $umrn ($cleanBank ${mandate.maskedAccountNumber}$aadhaarNote, Max ₹${mandate.maxAmountInr.toInt()})")
        return Result.success(mandate)
    }

    fun verifyENachMandateESign(mandateId: String, otpCode: String): Result<ENachMandateRecord> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val cleanOtp = otpCode.filter { it.isDigit() }
        if (cleanOtp.length != 6) {
            return Result.failure(Exception("Kripya sahi 6-digit e-Sign OTP dalein"))
        }
        val existing = _eNachMandates.value.find { it.id == mandateId && it.userMobile == user.mobileNumber }
            ?: return Result.failure(Exception("e-NACH Mandate nahi mila"))

        val nextStatus = if (_adminConfig.value.requireManualENachApproval) {
            ENachMandateStatus.PENDING_ADMIN
        } else {
            ENachMandateStatus.ACTIVE
        }
        val isAadhaar = existing.authMode == ENachAuthMode.AADHAAR_ESIGN
        val updatedMandate = existing.copy(
            status = nextStatus,
            eSignVerified = true,
            remarks = when {
                nextStatus == ENachMandateStatus.ACTIVE && isAadhaar ->
                    "UIDAI Aadhaar e-Sign Verified (${existing.aadhaarMasked}) • Mandate Active"
                isAadhaar ->
                    "UIDAI Aadhaar e-Sign Verified (${existing.aadhaarMasked}) • Awaiting Admin Approval"
                nextStatus == ENachMandateStatus.ACTIVE ->
                    "NPCI e-Sign OTP Verified • Mandate Active"
                else ->
                    "e-Sign Verified • Awaiting Admin Approval"
            }
        )
        persistUpdatedENachMandate(updatedMandate)
        logAudit("ENACH_ESIGN_VERIFIED", user.mobileNumber, "Verified e-Sign for ${existing.umrn} -> ${nextStatus.name}")
        return Result.success(updatedMandate)
    }

    fun executeENachAutoDebitDeposit(
        mandateId: String,
        amountInr: Double,
        purpose: String = "e-NACH Auto-Debit Wallet Top-Up"
    ): Result<TransactionRecord> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val mandate = _eNachMandates.value.find { it.id == mandateId && it.userMobile == user.mobileNumber }
            ?: return Result.failure(Exception("e-NACH Mandate nahi mila"))
        if (mandate.status != ENachMandateStatus.ACTIVE) {
            val reason = "e-NACH Mandate not active (Current: ${mandate.status.label})"
            dispatchTransactionFailureGmailAlert(user, TransactionType.DEPOSIT, amountInr, "e-NACH Auto-Debit (${mandate.bankName})", reason, bankAccount = mandate.accountNumber, ifsc = mandate.ifscCode, holderName = mandate.accountHolderName)
            return Result.failure(Exception("Mandate active nahi hai (Current: ${mandate.status.label})"))
        }
        val cleanAmt = sanitizeMoney(amountInr)
        if (cleanAmt < 100.0) {
            val reason = "e-NACH minimum auto-debit amount is ₹100 (requested ₹${cleanAmt.toInt()})"
            dispatchTransactionFailureGmailAlert(user, TransactionType.DEPOSIT, cleanAmt, "e-NACH Auto-Debit (${mandate.bankName})", reason, bankAccount = mandate.accountNumber, ifsc = mandate.ifscCode, holderName = mandate.accountHolderName)
            return Result.failure(Exception("Minimum auto-debit amount ₹100 hai"))
        }
        if (cleanAmt > mandate.maxAmountInr) {
            val reason = "e-NACH amount ₹${cleanAmt.toInt()} exceeds mandate limit ₹${mandate.maxAmountInr.toInt()}"
            dispatchTransactionFailureGmailAlert(user, TransactionType.DEPOSIT, cleanAmt, "e-NACH Auto-Debit (${mandate.bankName})", reason, bankAccount = mandate.accountNumber, ifsc = mandate.ifscCode, holderName = mandate.accountHolderName)
            return Result.failure(Exception("Amount ₹${cleanAmt.toInt()} mandate max limit ₹${mandate.maxAmountInr.toInt()} se zyada hai"))
        }

        val now = System.currentTimeMillis()
        val updatedWallet = user.wallet.copy(
            depositBalance = sanitizeMoney(user.wallet.depositBalance + cleanAmt)
        )
        val updatedUser = user.copy(wallet = updatedWallet)
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        saveUserLocal(updatedUser)
        syncUserToCloud(updatedUser)

        val updatedMandate = mandate.copy(
            totalDebitsCount = mandate.totalDebitsCount + 1,
            totalDebitedInr = sanitizeMoney(mandate.totalDebitedInr + cleanAmt),
            lastDebitAtMs = now
        )
        persistUpdatedENachMandate(updatedMandate)

        val utr = "NACH${now % 100000000L}"
        val txn = TransactionRecord(
            id = "NDEP-${Random.nextInt(10000, 99999)}",
            userName = updatedUser.name,
            userMobile = updatedUser.mobileNumber,
            type = TransactionType.DEPOSIT,
            amount = cleanAmt,
            status = TransactionStatus.APPROVED,
            paymentMethod = "e-NACH Auto-Debit (${mandate.bankName})",
            utrNumber = utr,
            remarks = "$purpose • UMRN: ${mandate.umrn} • ${mandate.maskedAccountNumber}",
            timestamp = now,
            bankAccountNumber = mandate.accountNumber,
            bankIfsc = mandate.ifscCode,
            bankHolderName = mandate.accountHolderName
        )
        addTransaction(txn)
        dispatchTransactionGmailAlert(txn, updatedUser, "SUCCESS")
        logAudit("ENACH_AUTO_DEBIT", updatedUser.mobileNumber, "Auto-debited ₹${cleanAmt.toInt()} via ${mandate.umrn}")
        return Result.success(txn)
    }

    fun toggleENachMandatePause(mandateId: String, pause: Boolean): Result<ENachMandateRecord> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val mandate = _eNachMandates.value.find { it.id == mandateId && it.userMobile == user.mobileNumber }
            ?: return Result.failure(Exception("e-NACH Mandate nahi mila"))
        if (mandate.status != ENachMandateStatus.ACTIVE && mandate.status != ENachMandateStatus.PAUSED) {
            return Result.failure(Exception("Sirf Active ya Paused mandate ko toggle kar sakte hain"))
        }
        val nextStatus = if (pause) ENachMandateStatus.PAUSED else ENachMandateStatus.ACTIVE
        val updated = mandate.copy(
            status = nextStatus,
            remarks = if (pause) "Paused by user" else "Resumed by user"
        )
        persistUpdatedENachMandate(updated)
        logAudit("ENACH_TOGGLE", user.mobileNumber, "${mandate.umrn} set to ${nextStatus.name}")
        return Result.success(updated)
    }

    fun cancelENachMandate(mandateId: String): Result<ENachMandateRecord> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val mandate = _eNachMandates.value.find { it.id == mandateId && it.userMobile == user.mobileNumber }
            ?: return Result.failure(Exception("e-NACH Mandate nahi mila"))
        val updated = mandate.copy(
            status = ENachMandateStatus.CANCELLED,
            remarks = "Cancelled by investor"
        )
        persistUpdatedENachMandate(updated)
        logAudit("ENACH_CANCEL", user.mobileNumber, "Cancelled e-NACH ${mandate.umrn}")
        return Result.success(updated)
    }

    fun adminUpdateENachMandateStatus(
        mandateId: String,
        newStatus: ENachMandateStatus,
        remarks: String = ""
    ): Result<ENachMandateRecord> {
        val mandate = _eNachMandates.value.find { it.id == mandateId }
            ?: return Result.failure(Exception("Mandate not found"))
        val finalRemarks = remarks.ifBlank {
            when (newStatus) {
                ENachMandateStatus.ACTIVE -> "Success & Activated by Admin"
                ENachMandateStatus.PAUSED -> "Paused by Admin"
                ENachMandateStatus.REJECTED -> "Rejected by Admin"
                ENachMandateStatus.CANCELLED -> "Revoked by Admin"
                else -> "Updated by Admin"
            }
        }
        val updated = mandate.copy(status = newStatus, remarks = finalRemarks)
        persistUpdatedENachMandate(updated)
        logAudit("ADMIN_ENACH_STATUS", mandate.userMobile, "${mandate.umrn} -> ${newStatus.name}: $finalRemarks")
        return Result.success(updated)
    }

    private fun persistUpdatedENachMandate(updatedMandate: ENachMandateRecord) {
        val nextList = _eNachMandates.value.map { if (it.id == updatedMandate.id) updatedMandate else it }
        _eNachMandates.value = nextList
        prefs.edit().putString("e_nach_mandates_json", ENachMandateCodec.serialize(nextList)).apply()
        syncENachMandateToCloud(updatedMandate)
    }

    private fun syncENachMandateToCloud(m: ENachMandateRecord) {
        val map = hashMapOf(
            "id" to m.id,
            "umrn" to m.umrn,
            "userMobile" to m.userMobile,
            "userName" to m.userName,
            "bankName" to m.bankName,
            "accountNumber" to m.accountNumber,
            "ifscCode" to m.ifscCode,
            "accountHolderName" to m.accountHolderName,
            "maxAmountInr" to m.maxAmountInr,
            "frequency" to m.frequency.name,
            "authMode" to m.authMode.name,
            "linkedPlanTitle" to m.linkedPlanTitle,
            "aadhaarMasked" to m.aadhaarMasked,
            "eSignTxnRef" to m.eSignTxnRef,
            "status" to m.status.name,
            "eSignVerified" to m.eSignVerified,
            "totalDebitsCount" to m.totalDebitsCount,
            "totalDebitedInr" to m.totalDebitedInr,
            "createdAtMs" to m.createdAtMs,
            "lastDebitAtMs" to m.lastDebitAtMs,
            "remarks" to m.remarks
        )
        firestore?.collection("e_nach_mandates")?.document(m.id)?.set(map, SetOptions.merge())
    }

    // =========================================================================
    // MOBILE RECHARGE REQUESTS (Jio / Airtel / Vi / BSNL • 1.5% Cashback • 24h)
    // =========================================================================

    private fun attachMobileRechargeCloudListener(fs: FirebaseFirestore) {
        if (mobileRechargesListener != null) return
        mobileRechargesListener = fs.collection("mobile_recharges")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(300)
            .addSnapshotListener(cloudSyncExecutor) { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                try {
                    val prevById = _mobileRecharges.value.associateBy { it.id }
                    val cloudList = snapshot.documents.mapNotNull { doc ->
                        val id = doc.getString("id") ?: doc.id
                        val userMobile = doc.getString("userMobile") ?: return@mapNotNull null
                        val rechargeNum = doc.getString("rechargeNumber") ?: return@mapNotNull null
                        val status = RechargeStatus.entries.find {
                            it.name.equals(doc.getString("status"), ignoreCase = true)
                        } ?: RechargeStatus.PENDING
                        MobileRechargeRecord(
                            id = id,
                            userId = doc.getString("userId") ?: "",
                            userName = doc.getString("userName") ?: "Player",
                            userMobile = userMobile,
                            rechargeNumber = rechargeNum,
                            operator = doc.getString("operator") ?: "Jio",
                            circle = doc.getString("circle") ?: "All India",
                            amount = (doc.get("amount") as? Number)?.toDouble() ?: 0.0,
                            planLabel = doc.getString("planLabel") ?: "Custom Recharge",
                            status = status,
                            operatorRefId = doc.getString("operatorRefId") ?: "",
                            adminRemark = doc.getString("adminRemark") ?: "",
                            timestamp = (doc.get("timestamp") as? Number)?.toLong() ?: System.currentTimeMillis(),
                            processedAt = (doc.get("processedAt") as? Number)?.toLong() ?: 0L,
                            deductedFromDeposit = (doc.get("deductedFromDeposit") as? Number)?.toDouble() ?: 0.0,
                            deductedFromWinnings = (doc.get("deductedFromWinnings") as? Number)?.toDouble() ?: 0.0,
                            deductedFromBonus = (doc.get("deductedFromBonus") as? Number)?.toDouble() ?: 0.0,
                            cashbackAmount = (doc.get("cashbackAmount") as? Number)?.toDouble() ?: 0.0,
                            cashbackCredited = doc.getBoolean("cashbackCredited") ?: false
                        )
                    }
                    if (cloudList.isNotEmpty()) {
                        val merged = (_mobileRecharges.value + cloudList)
                            .associateBy { it.id }
                            .values
                            .sortedByDescending { it.timestamp }
                        _mobileRecharges.value = merged
                        prefs.edit().putString("mobile_recharges_json", MobileRechargeCodec.serialize(merged)).apply()

                        // Notify logged-in player when Admin updates their recharge status
                        val curMob = _currentUser.value?.mobileNumber
                        if (!isAdminMonitorOnly && !curMob.isNullOrBlank()) {
                            cloudList.forEach { rec ->
                                val prev = prevById[rec.id]
                                if (rec.userMobile == curMob && prev != null && prev.status == RechargeStatus.PENDING && rec.status != RechargeStatus.PENDING) {
                                    if (rec.status == RechargeStatus.SUCCESS) {
                                        val cb = if (rec.cashbackAmount > 0.0) rec.cashbackAmount else MobileRechargeCatalog.computeCashback(rec.amount)
                                        pushInAppNotification(
                                            title = "✅ Recharge Successful (${rec.operator})",
                                            message = "+91 ${rec.rechargeNumber} ka ₹${rec.amount.toInt()} recharge success ho gaya! +₹${String.format(Locale.US, "%.2f", cb)} (1.5%) cashback wallet me add hua.",
                                            category = InAppNotificationCategory.WALLET,
                                            badgeText = "1.5% BACK",
                                            dedupId = "RCH-OK-${rec.id}"
                                        )
                                    } else if (rec.status == RechargeStatus.REJECTED) {
                                        pushInAppNotification(
                                            title = "💸 Recharge Rejected & Refunded",
                                            message = "+91 ${rec.rechargeNumber} ka ₹${rec.amount.toInt()} recharge reject hua aur pura paisa wallet me refund kar diya gaya.",
                                            category = InAppNotificationCategory.WALLET,
                                            badgeText = "REFUND",
                                            dedupId = "RCH-REJ-${rec.id}"
                                        )
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("GameRepo", "Error parsing mobile_recharges: ${e.message}")
                }
            }
    }

    private fun persistMobileRecharge(record: MobileRechargeRecord) {
        val updated = (listOf(record) + _mobileRecharges.value.filter { it.id != record.id })
            .sortedByDescending { it.timestamp }
        _mobileRecharges.value = updated
        prefs.edit().putString("mobile_recharges_json", MobileRechargeCodec.serialize(updated)).apply()
        val map = hashMapOf<String, Any>(
            "id" to record.id,
            "userId" to record.userId,
            "userName" to record.userName,
            "userMobile" to record.userMobile,
            "rechargeNumber" to record.rechargeNumber,
            "operator" to record.operator,
            "circle" to record.circle,
            "amount" to record.amount,
            "planLabel" to record.planLabel,
            "status" to record.status.name,
            "operatorRefId" to record.operatorRefId,
            "adminRemark" to record.adminRemark,
            "timestamp" to record.timestamp,
            "processedAt" to record.processedAt,
            "deductedFromDeposit" to record.deductedFromDeposit,
            "deductedFromWinnings" to record.deductedFromWinnings,
            "deductedFromBonus" to record.deductedFromBonus,
            "cashbackAmount" to record.cashbackAmount,
            "cashbackCredited" to record.cashbackCredited
        )
        firestore?.collection("mobile_recharges")?.document(record.id)?.set(map, SetOptions.merge())
    }

    fun submitMobileRechargeRequest(
        rechargeNumber: String,
        operator: String,
        circle: String = "All India",
        amount: Double,
        planLabel: String = "Custom Recharge"
    ): Result<MobileRechargeRecord> {
        val user = _currentUser.value ?: return Result.failure(Exception("Please login first"))
        val cleanNum = rechargeNumber.filter { it.isDigit() }
        if (cleanNum.length != 10) {
            return Result.failure(Exception("Kripya sahi 10-digit mobile number daalein"))
        }
        val cleanOp = operator.trim().takeIf { it in MobileRechargeCatalog.operators }
            ?: return Result.failure(Exception("Valid operator select karein (Jio / Airtel / Vi / BSNL)"))
        if (!amount.isFinite() || amount < 10.0 || amount > 10_000.0) {
            return Result.failure(Exception("Recharge amount ₹10 se ₹10,000 ke beech hona chahiye"))
        }
        if (user.wallet.totalBalance + 0.001 < amount) {
            return Result.failure(Exception("Insufficient wallet balance. Pehle Add Money karein."))
        }

        // Exact split deduction so reject/refund returns funds to exact wallets
        var remaining = amount
        val fromDep = minOf(user.wallet.depositBalance, remaining)
        remaining -= fromDep
        val fromWin = minOf(user.wallet.winningsBalance, remaining)
        remaining -= fromWin
        val fromBon = minOf(user.wallet.bonusBalance, remaining)

        val updatedUser = user.copy(
            wallet = Wallet(
                depositBalance = (user.wallet.depositBalance - fromDep).coerceAtLeast(0.0),
                winningsBalance = (user.wallet.winningsBalance - fromWin).coerceAtLeast(0.0),
                bonusBalance = (user.wallet.bonusBalance - fromBon).coerceAtLeast(0.0)
            )
        )
        _currentUser.value = updatedUser
        updateUserInList(updatedUser)
        saveUserLocal(updatedUser)
        syncUserToCloud(updatedUser)

        val now = System.currentTimeMillis()
        val id = "RCH-${now % 1000000}-${Random.nextInt(10, 99)}"
        val cashback = MobileRechargeCatalog.computeCashback(amount)
        val record = MobileRechargeRecord(
            id = id,
            userId = user.id,
            userName = user.name,
            userMobile = user.mobileNumber,
            rechargeNumber = cleanNum,
            operator = cleanOp,
            circle = circle.ifBlank { "All India" },
            amount = amount,
            planLabel = planLabel.ifBlank { "Custom Recharge" },
            status = RechargeStatus.PENDING,
            timestamp = now,
            deductedFromDeposit = fromDep,
            deductedFromWinnings = fromWin,
            deductedFromBonus = fromBon,
            cashbackAmount = cashback,
            cashbackCredited = false
        )
        persistMobileRecharge(record)

        val txn = TransactionRecord(
            id = id,
            userName = user.name,
            userMobile = user.mobileNumber,
            type = TransactionType.MOBILE_RECHARGE,
            amount = amount,
            status = TransactionStatus.PENDING,
            paymentMethod = "$cleanOp Prepaid ($cleanNum)",
            remarks = "Mobile Recharge request (+91 $cleanNum • 24h SLA • 1.5% cashback on success)",
            timestamp = now
        )
        addTransaction(txn)
        logAudit("MOBILE_RECHARGE_REQ", user.mobileNumber, "$id: +91 $cleanNum ($cleanOp) ₹${amount.toInt()}")
        return Result.success(record)
    }

    fun adminApproveMobileRecharge(
        rechargeId: String,
        operatorRefId: String = "",
        adminRemark: String = ""
    ): Result<MobileRechargeRecord> {
        val existing = _mobileRecharges.value.find { it.id == rechargeId }
            ?: return Result.failure(Exception("Recharge request nahi mili"))
        if (existing.status != RechargeStatus.PENDING) {
            return Result.failure(Exception("Yeh request pehle hi ${existing.status.label} ho chuki hai"))
        }

        val now = System.currentTimeMillis()
        val cashback = if (existing.cashbackAmount > 0.0) existing.cashbackAmount else MobileRechargeCatalog.computeCashback(existing.amount)
        val shouldCreditCashback = !existing.cashbackCredited && cashback > 0.0

        val updatedRecord = existing.copy(
            status = RechargeStatus.SUCCESS,
            operatorRefId = operatorRefId.trim(),
            adminRemark = adminRemark.trim().ifBlank { "Recharge successful • 1.5% cashback credited" },
            processedAt = now,
            cashbackAmount = cashback,
            cashbackCredited = true
        )
        persistMobileRecharge(updatedRecord)

        // Update linked ledger transaction status
        _transactions.value.find { it.id == existing.id }?.let { linkedTxn ->
            val updatedTxn = linkedTxn.copy(
                status = TransactionStatus.APPROVED,
                utrNumber = operatorRefId.trim().ifBlank { linkedTxn.utrNumber },
                agentRemark = updatedRecord.adminRemark
            )
            updateTransactionStatusLocalAndCloud(updatedTxn)
        }

        // Automatically credit 1.5% cashback to player's wallet (exactly once)
        if (shouldCreditCashback) {
            val targetUser = _allUsers.value.find { it.mobileNumber == existing.userMobile }
                ?: loadUserFromPrefs(existing.userMobile)
            if (targetUser != null) {
                val creditedUser = targetUser.copy(
                    wallet = targetUser.wallet.copy(
                        depositBalance = targetUser.wallet.depositBalance + cashback
                    )
                )
                if (_currentUser.value?.mobileNumber == creditedUser.mobileNumber) {
                    _currentUser.value = creditedUser
                }
                updateUserInList(creditedUser)
                saveUserLocal(creditedUser)
                syncUserToCloud(creditedUser, isAdminAction = true)
            }
            addTransaction(
                TransactionRecord(
                    id = "CB-${existing.id}",
                    userName = existing.userName,
                    userMobile = existing.userMobile,
                    type = TransactionType.BONUS_CREDIT,
                    amount = cashback,
                    status = TransactionStatus.APPROVED,
                    paymentMethod = "${existing.operator} Recharge Cashback (1.5%)",
                    utrNumber = operatorRefId.trim(),
                    remarks = "1.5% Cashback for Mobile Recharge ${existing.id} (+91 ${existing.rechargeNumber})",
                    timestamp = now
                )
            )
        }

        if (!isAdminMonitorOnly && _currentUser.value?.mobileNumber == existing.userMobile) {
            pushInAppNotification(
                title = "✅ Recharge Successful (${existing.operator})",
                message = "+91 ${existing.rechargeNumber} ka ₹${existing.amount.toInt()} recharge success ho gaya! +₹${String.format(Locale.US, "%.2f", cashback)} (1.5%) cashback add hua.",
                category = InAppNotificationCategory.WALLET,
                badgeText = "1.5% BACK",
                dedupId = "RCH-OK-${existing.id}"
            )
        }

        logAudit("MOBILE_RECHARGE_OK", existing.userMobile, "${existing.id}: SUCCESS +₹$cashback cashback")
        return Result.success(updatedRecord)
    }

    fun adminRejectAndRefundMobileRecharge(
        rechargeId: String,
        reason: String
    ): Result<MobileRechargeRecord> {
        val existing = _mobileRecharges.value.find { it.id == rechargeId }
            ?: return Result.failure(Exception("Recharge request nahi mili"))
        if (existing.status != RechargeStatus.PENDING) {
            return Result.failure(Exception("Yeh request pehle hi ${existing.status.label} ho chuki hai"))
        }

        val now = System.currentTimeMillis()
        val finalReason = reason.trim().ifBlank { "Recharge rejected — refunded to wallet" }
        val updatedRecord = existing.copy(
            status = RechargeStatus.REJECTED,
            adminRemark = finalReason,
            processedAt = now
        )
        persistMobileRecharge(updatedRecord)

        // Update linked ledger transaction status
        _transactions.value.find { it.id == existing.id }?.let { linkedTxn ->
            val updatedTxn = linkedTxn.copy(
                status = TransactionStatus.REJECTED,
                agentRemark = finalReason
            )
            updateTransactionStatusLocalAndCloud(updatedTxn)
        }

        // Refund exact wallet split back to player
        val targetUser = _allUsers.value.find { it.mobileNumber == existing.userMobile }
            ?: loadUserFromPrefs(existing.userMobile)
        if (targetUser != null) {
            val refundDep = if (existing.deductedFromDeposit + existing.deductedFromWinnings + existing.deductedFromBonus > 0.0) {
                existing.deductedFromDeposit
            } else {
                existing.amount
            }
            val refundedUser = targetUser.copy(
                wallet = Wallet(
                    depositBalance = targetUser.wallet.depositBalance + refundDep,
                    winningsBalance = targetUser.wallet.winningsBalance + existing.deductedFromWinnings,
                    bonusBalance = targetUser.wallet.bonusBalance + existing.deductedFromBonus
                )
            )
            if (_currentUser.value?.mobileNumber == refundedUser.mobileNumber) {
                _currentUser.value = refundedUser
            }
            updateUserInList(refundedUser)
            saveUserLocal(refundedUser)
            syncUserToCloud(refundedUser, isAdminAction = true)
        }

        if (!isAdminMonitorOnly && _currentUser.value?.mobileNumber == existing.userMobile) {
            pushInAppNotification(
                title = "💸 Recharge Rejected & Refunded",
                message = "+91 ${existing.rechargeNumber} ka ₹${existing.amount.toInt()} recharge reject hua aur pura paisa wallet me refund ho gaya.",
                category = InAppNotificationCategory.WALLET,
                badgeText = "REFUND",
                dedupId = "RCH-REJ-${existing.id}"
            )
        }

        logAudit("MOBILE_RECHARGE_REJ", existing.userMobile, "${existing.id}: REJECTED & REFUNDED ₹${existing.amount.toInt()}")
        return Result.success(updatedRecord)
    }

    private fun updateTransactionStatusLocalAndCloud(updatedTxn: TransactionRecord) {
        val list = _transactions.value.map { if (it.id == updatedTxn.id) updatedTxn else it }
        pendingLocalTxnOverrides[updatedTxn.id] = updatedTxn to System.currentTimeMillis()
        _transactions.value = list
        saveTransactionsLocal(list)
        syncTransactionToCloud(updatedTxn)
    }

    private fun serializeCryptoPositions(list: List<CryptoInvestmentPosition>): String {
        val arr = JSONArray()
        list.forEach { p ->
            val obj = JSONObject().apply {
                put("id", p.id)
                put("userMobile", p.userMobile)
                put("coinId", p.coinId)
                put("principalInr", p.principalInr)
                put("monthlyReturnPct", p.monthlyReturnPct)
                put("durationMonths", p.durationMonths)
                put("isCompounded", p.isCompounded)
                put("startedAtMs", p.startedAtMs)
                put("lastClaimedAtMs", p.lastClaimedAtMs)
                put("totalClaimedInr", p.totalClaimedInr)
                put("isActive", p.isActive)
                put("planName", p.planName)
                put("durationDays", p.durationDays)
                put("lastDailyWithdrawDate", p.lastDailyWithdrawDate)
                put("dailyWithdrawCount", p.dailyWithdrawCount)
                put("lastHourlyCreditAtMs", p.lastHourlyCreditAtMs)
                put("totalHourlyCreditedInr", p.totalHourlyCreditedInr)
                put("hourlyCreditsCount", p.hourlyCreditsCount)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun deserializeCryptoPositions(raw: String?): List<CryptoInvestmentPosition> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<CryptoInvestmentPosition>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val startedAt = obj.optLong("startedAtMs", System.currentTimeMillis())
                val rawHourlyAt = obj.optLong("lastHourlyCreditAtMs", startedAt)
                result.add(
                    CryptoInvestmentPosition(
                        id = obj.optString("id"),
                        userMobile = obj.optString("userMobile"),
                        coinId = obj.optString("coinId", "BTC"),
                        principalInr = obj.optDouble("principalInr", 0.0),
                        monthlyReturnPct = obj.optDouble("monthlyReturnPct", 16.0),
                        durationMonths = obj.optInt("durationMonths", 1),
                        isCompounded = obj.optBoolean("isCompounded", false),
                        startedAtMs = startedAt,
                        lastClaimedAtMs = obj.optLong("lastClaimedAtMs", startedAt),
                        totalClaimedInr = obj.optDouble("totalClaimedInr", 0.0),
                        isActive = obj.optBoolean("isActive", true),
                        planName = obj.optString("planName", ""),
                        durationDays = obj.optInt("durationDays", 0),
                        lastDailyWithdrawDate = obj.optString("lastDailyWithdrawDate", ""),
                        dailyWithdrawCount = obj.optInt("dailyWithdrawCount", 0),
                        lastHourlyCreditAtMs = if (rawHourlyAt > 0L) rawHourlyAt else startedAt,
                        totalHourlyCreditedInr = obj.optDouble("totalHourlyCreditedInr", 0.0),
                        hourlyCreditsCount = obj.optInt("hourlyCreditsCount", 0)
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        const val PUBLIC_APK_RELEASE_URL = "https://github.com/shribhagwanv5-collab/Shri/releases/latest"
        const val DEFAULT_ADMIN_ALERT_GMAIL = "techboy8416@gmail.com"

        @Volatile
        private var instance: GameRepository? = null

        fun getInstance(context: Context): GameRepository {
            return instance ?: synchronized(this) {
                instance ?: GameRepository(context.applicationContext).also { instance = it }
            }
        }

        fun extractReferralCode(rawInput: String?): String {
            val trimmed = rawInput.orEmpty().trim()
            if (trimmed.isBlank() || SecurityCryptoHelper.containsUnsafePayload(trimmed)) return ""

            // 1. Check URL query parameter inside whole string or pasted invite message
            val queryRegex = Regex(
                pattern = """(?:[?&\s]|^)(?:ref|invitationCode|referCode|refer|invite|code)=([A-Za-z0-9_-]{3,24})""",
                option = RegexOption.IGNORE_CASE
            )
            queryRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { found ->
                val clean = SecurityCryptoHelper.sanitizeReferralToken(found)
                if (clean.isNotBlank()) return clean
            }

            // 2. Try parsing directly as a URI/URL
            if (trimmed.contains("://") || trimmed.contains("?")) {
                try {
                    val uri = android.net.Uri.parse(trimmed)
                    val keys = listOf("ref", "invitationCode", "referCode", "refer", "invite", "code")
                    for (k in keys) {
                        val v = SecurityCryptoHelper.sanitizeReferralToken(uri.getQueryParameter(k))
                        if (v.isNotBlank()) return v
                    }
                    val lastSeg = uri.lastPathSegment?.trim().orEmpty()
                    if (lastSeg.matches(Regex("""(?:SG|51C|CLUB|ANG)[A-Za-z0-9]{3,12}""", RegexOption.IGNORE_CASE))) {
                        return SecurityCryptoHelper.sanitizeReferralToken(lastSeg)
                    }
                } catch (_: Exception) {
                }
                return ""
            }

            // 3. Check if user pasted a multi-line WhatsApp share message containing "Refer Code: *SG12345*"
            if (trimmed.contains("\n") || trimmed.contains(" ")) {
                val msgCodeRegex = Regex(
                    pattern = """(?:Refer\s*Code\s*[:\-]?\s*\*?|invitationCode\s*[:=]\s*)([A-Za-z0-9]{4,16})""",
                    option = RegexOption.IGNORE_CASE
                )
                msgCodeRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { found ->
                    val clean = SecurityCryptoHelper.sanitizeReferralToken(found)
                    if (clean.isNotBlank()) return clean
                }
                val knownPrefixRegex = Regex("""\b(?:SG|51C|CLUB|ANG)\d{4,8}\b""", RegexOption.IGNORE_CASE)
                knownPrefixRegex.find(trimmed)?.value?.let { found ->
                    return SecurityCryptoHelper.sanitizeReferralToken(found)
                }
                return ""
            }

            return SecurityCryptoHelper.sanitizeReferralToken(trimmed)
        }

        fun extractReferralFromIntent(intent: android.content.Intent?): String? {
            if (intent == null) return null
            val dataStr = intent.dataString
            if (!dataStr.isNullOrBlank()) {
                if (SecurityCryptoHelper.containsUnsafePayload(dataStr)) return null
                val fromUri = extractReferralCode(dataStr)
                if (fromUri.isNotBlank() && !fromUri.contains("://")) return fromUri
            }
            val extraRef = intent.getStringExtra("ref")
                ?: intent.getStringExtra("referralCode")
                ?: intent.getStringExtra("invitationCode")
            if (!extraRef.isNullOrBlank()) {
                if (SecurityCryptoHelper.containsUnsafePayload(extraRef)) return null
                val cleaned = extractReferralCode(extraRef)
                if (cleaned.isNotBlank()) return cleaned
            }
            return null
        }
    }
}
