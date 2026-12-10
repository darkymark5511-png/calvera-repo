package com.example.firebase

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.core.DetainedSuspect
import com.example.core.FireMode
import com.example.core.IntelPerkType
import com.example.core.OperatorAppearance
import com.example.core.PlayerLoadout
import com.example.core.SaveData
import com.example.core.WeaponTuning
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class FirebaseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun currentUser(): FirebaseUser? = auth.currentUser

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        val existing = auth.currentUser
        if (existing != null) {
            onAuthSuccess(existing)
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            ""
        }
        if (clientId.isBlank()) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(context, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val res = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    val user = res.user
                    if (user != null) onAuthSuccess(user) else onUnauthenticated()
                } else {
                    onUnauthenticated()
                }
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun signInWithGoogleInteractive(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit = {}
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            ""
        }
        if (clientId.isBlank()) {
            onAuthError("Google Sign-In configuration missing")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        scope.launch {
            try {
                val activity = context as? Activity
                val cred = if (activity != null) {
                    credentialManager.getCredential(activity, request).credential
                } else {
                    credentialManager.getCredential(context, request).credential
                }
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val res = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    val user = res.user
                    if (user != null) onAuthSuccess(user) else onAuthError("Authentication did not return user")
                } else {
                    onAuthError("Unexpected credential type")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Sign in failed")
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }

    suspend fun ensureUserProfile(user: FirebaseUser, defaultCallsign: String): Result<UserProfileDoc> {
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfileDoc(id = user.uid, userId = user.uid)
                return Result.success(existing)
            }
            val isBootAdmin = AdminBootstrap.isBootstrappedAdminEmail(user.email, user.isEmailVerified)
            val safeName = (user.displayName?.takeIf { it.isNotBlank() } ?: defaultCallsign).take(50)
            val safeCallsign = defaultCallsign.takeIf { it.isNotBlank() }?.take(32) ?: "Mercer"
            val payload = mapOf(
                "userId" to user.uid,
                "email" to (user.email ?: "").take(160),
                "displayName" to safeName,
                "callsign" to safeCallsign,
                "isAdmin" to isBootAdmin,
                "mustChangePassword" to false,
                "adminFullArsenal" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            if (isBootAdmin) {
                runCatching {
                    db.collection("admins").document(user.uid).set(
                        mapOf(
                            "userId" to user.uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            val createdSnap = docRef.get().await()
            val profile = createdSnap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfileDoc(
                    id = user.uid,
                    userId = user.uid,
                    email = user.email ?: "",
                    displayName = safeName,
                    callsign = safeCallsign,
                    isAdmin = isBootAdmin,
                    mustChangePassword = false,
                    adminFullArsenal = false
                )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfileDoc?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePublicLeaderboard(): Flow<List<MissionScoreDoc>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "scores"
        emitAll(
            db.collection(path)
                .whereEqualTo("isAdmin", false)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MissionScoreDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.score }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser != null) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncProgressToCloud(save: SaveData): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "progress/$uid"
        return try {
            val docRef = db.collection("progress").document(uid)
            val snap = docRef.get().await()
            val tuningsMap = save.loadout.weaponTunings.mapValues { (_, tune) ->
                val m = mutableMapOf<String, Any>(
                    "opticRailOffset" to tune.opticRailOffset.toDouble(),
                    "opticZoomTrim" to tune.opticZoomTrim.toDouble(),
                    "stockPullOffset" to tune.stockPullOffset.toDouble(),
                    "gasRecoilBias" to tune.gasRecoilBias.toDouble()
                )
                if (tune.preferredFireMode != null) m["preferredFireMode"] = tune.preferredFireMode.name
                m
            }
            val loadoutMap = mapOf(
                "primaryId" to save.loadout.primaryId,
                "sidearmId" to save.loadout.sidearmId,
                "nonLethalId" to save.loadout.nonLethalId,
                "grenadeId" to save.loadout.grenadeId,
                "equipmentIds" to save.loadout.equipmentIds,
                "primaryAttachments" to save.loadout.primaryAttachments,
                "sidearmAttachments" to save.loadout.sidearmAttachments,
                "weaponTunings" to tuningsMap
            )
            val appearanceMap = mapOf(
                "customName" to save.appearance.customName,
                "skinToneIdx" to save.appearance.skinToneIdx,
                "hairIdx" to save.appearance.hairIdx,
                "facialHairIdx" to save.appearance.facialHairIdx,
                "eyeColorIdx" to save.appearance.eyeColorIdx,
                "bodyBuild" to save.appearance.bodyBuild,
                "heightCm" to save.appearance.heightCm,
                "uniformId" to save.appearance.uniformId,
                "torsoArmorId" to save.appearance.torsoArmorId,
                "helmetId" to save.appearance.helmetId,
                "limbGuardId" to save.appearance.limbGuardId,
                "maskId" to save.appearance.maskId,
                "accessoryIds" to save.appearance.accessoryIds
            )
            val detainedList = save.detainedSuspects.map { d ->
                mapOf(
                    "id" to d.id,
                    "name" to d.name,
                    "missionId" to d.missionId,
                    "suspectRole" to d.suspectRole,
                    "intelPerk" to d.intelPerk.name,
                    "interrogated" to d.interrogated,
                    "stress" to d.stress,
                    "composure" to d.composure
                )
            }
            val perkList = save.unlockedIntelPerks.map { it.name }
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "careerDay" to save.careerDay,
                        "credits" to save.credits,
                        "unlockedItems" to save.unlockedItems.take(200),
                        "unlockedMissions" to save.unlockedMissions.take(20),
                        "missionRanks" to save.missionRanks,
                        "operatorLevels" to save.operatorLevels,
                        "operatorXp" to save.operatorXp,
                        "selectedSquadIds" to save.selectedSquadIds.take(4),
                        "loadout" to loadoutMap,
                        "appearance" to appearanceMap,
                        "tutorialCompleted" to save.tutorialCompleted,
                        "detainedSuspects" to detainedList,
                        "unlockedIntelPerks" to perkList,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "careerDay" to save.careerDay,
                        "credits" to save.credits,
                        "unlockedItems" to save.unlockedItems.take(200),
                        "unlockedMissions" to save.unlockedMissions.take(20),
                        "missionRanks" to save.missionRanks,
                        "operatorLevels" to save.operatorLevels,
                        "operatorXp" to save.operatorXp,
                        "selectedSquadIds" to save.selectedSquadIds.take(4),
                        "loadout" to loadoutMap,
                        "appearance" to appearanceMap,
                        "tutorialCompleted" to save.tutorialCompleted,
                        "detainedSuspects" to detainedList,
                        "unlockedIntelPerks" to perkList,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun loadProgressFromCloud(fallback: SaveData): Result<SaveData?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "progress/$uid"
        return try {
            val doc = db.collection("progress").document(uid).get().await()
            if (!doc.exists()) return Result.success(null)
            val data = doc.data ?: return Result.success(null)

            val unlockedItems = (data["unlockedItems"] as? List<*>)
                ?.mapNotNull { it as? String }
                ?.toSet()
                ?.takeIf { it.isNotEmpty() } ?: fallback.unlockedItems
            val unlockedMissions = (data["unlockedMissions"] as? List<*>)
                ?.mapNotNull { it as? String }
                ?.toSet()
                ?.takeIf { it.isNotEmpty() } ?: fallback.unlockedMissions
            val missionRanks = (data["missionRanks"] as? Map<*, *>)
                ?.entries
                ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
                ?.toMap() ?: fallback.missionRanks
            val opLevels = (data["operatorLevels"] as? Map<*, *>)
                ?.entries
                ?.mapNotNull { (k, v) -> if (k is String && v is Number) k to v.toInt() else null }
                ?.toMap()
                ?.takeIf { it.isNotEmpty() } ?: fallback.operatorLevels
            val opXp = (data["operatorXp"] as? Map<*, *>)
                ?.entries
                ?.mapNotNull { (k, v) -> if (k is String && v is Number) k to v.toInt() else null }
                ?.toMap()
                ?.takeIf { it.isNotEmpty() } ?: fallback.operatorXp
            val squadIds = (data["selectedSquadIds"] as? List<*>)
                ?.mapNotNull { it as? String }
                ?.takeIf { it.isNotEmpty() } ?: fallback.selectedSquadIds

            val lMap = data["loadout"] as? Map<*, *>
            val tuningsRaw = (lMap?.get("weaponTunings") as? Map<*, *>)
            val parsedTunings = if (tuningsRaw == null) fallback.loadout.weaponTunings else {
                val out = LinkedHashMap<String, WeaponTuning>()
                for ((k, v) in tuningsRaw) {
                    val wId = k as? String ?: continue
                    val m = v as? Map<*, *> ?: continue
                    val fmStr = m["preferredFireMode"] as? String
                    val fm = if (fmStr.isNullOrBlank()) null else runCatching { FireMode.valueOf(fmStr) }.getOrNull()
                    out[wId] = WeaponTuning(
                        opticRailOffset = (m["opticRailOffset"] as? Number)?.toFloat()?.coerceIn(-0.05f, 0.05f) ?: 0f,
                        opticZoomTrim = (m["opticZoomTrim"] as? Number)?.toFloat()?.coerceIn(0.85f, 1.15f) ?: 1f,
                        stockPullOffset = (m["stockPullOffset"] as? Number)?.toFloat()?.coerceIn(-0.04f, 0.04f) ?: 0f,
                        gasRecoilBias = (m["gasRecoilBias"] as? Number)?.toFloat()?.coerceIn(0.80f, 1.20f) ?: 1f,
                        preferredFireMode = fm
                    )
                }
                out
            }
            val loadout = if (lMap == null) fallback.loadout else PlayerLoadout(
                primaryId = lMap["primaryId"] as? String ?: fallback.loadout.primaryId,
                sidearmId = lMap["sidearmId"] as? String ?: fallback.loadout.sidearmId,
                nonLethalId = lMap["nonLethalId"] as? String ?: fallback.loadout.nonLethalId,
                grenadeId = lMap["grenadeId"] as? String ?: fallback.loadout.grenadeId,
                equipmentIds = (lMap["equipmentIds"] as? List<*>)?.mapNotNull { it as? String } ?: fallback.loadout.equipmentIds,
                primaryAttachments = (lMap["primaryAttachments"] as? Map<*, *>)?.entries?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }?.toMap() ?: fallback.loadout.primaryAttachments,
                sidearmAttachments = (lMap["sidearmAttachments"] as? Map<*, *>)?.entries?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }?.toMap() ?: fallback.loadout.sidearmAttachments,
                weaponTunings = parsedTunings
            )

            val aMap = data["appearance"] as? Map<*, *>
            val appearance = if (aMap == null) fallback.appearance else OperatorAppearance(
                customName = aMap["customName"] as? String ?: fallback.appearance.customName,
                skinToneIdx = (aMap["skinToneIdx"] as? Number)?.toInt() ?: fallback.appearance.skinToneIdx,
                hairIdx = (aMap["hairIdx"] as? Number)?.toInt() ?: fallback.appearance.hairIdx,
                facialHairIdx = (aMap["facialHairIdx"] as? Number)?.toInt() ?: fallback.appearance.facialHairIdx,
                eyeColorIdx = (aMap["eyeColorIdx"] as? Number)?.toInt() ?: fallback.appearance.eyeColorIdx,
                bodyBuild = aMap["bodyBuild"] as? String ?: fallback.appearance.bodyBuild,
                heightCm = (aMap["heightCm"] as? Number)?.toInt() ?: fallback.appearance.heightCm,
                uniformId = aMap["uniformId"] as? String ?: fallback.appearance.uniformId,
                torsoArmorId = aMap["torsoArmorId"] as? String ?: fallback.appearance.torsoArmorId,
                helmetId = aMap["helmetId"] as? String ?: fallback.appearance.helmetId,
                limbGuardId = aMap["limbGuardId"] as? String ?: fallback.appearance.limbGuardId,
                maskId = aMap["maskId"] as? String ?: fallback.appearance.maskId,
                accessoryIds = (aMap["accessoryIds"] as? List<*>)?.mapNotNull { it as? String } ?: fallback.appearance.accessoryIds
            )

            val cloudDetained = (data["detainedSuspects"] as? List<*>)
                ?.mapNotNull { item ->
                    val m = item as? Map<*, *> ?: return@mapNotNull null
                    val id = m["id"] as? String ?: return@mapNotNull null
                    val perk = runCatching { IntelPerkType.valueOf((m["intelPerk"] as? String) ?: "THREAT_COUNT") }
                        .getOrDefault(IntelPerkType.THREAT_COUNT)
                    DetainedSuspect(
                        id = id,
                        name = m["name"] as? String ?: "Detained Suspect",
                        missionId = m["missionId"] as? String ?: "m01",
                        suspectRole = m["suspectRole"] as? String ?: "Crew Member",
                        intelPerk = perk,
                        interrogated = m["interrogated"] as? Boolean ?: false,
                        stress = (m["stress"] as? Number)?.toInt()?.coerceIn(0, 100) ?: 22,
                        composure = (m["composure"] as? Number)?.toInt()?.coerceIn(0, 100) ?: 65
                    )
                }?.takeIf { it.isNotEmpty() } ?: fallback.detainedSuspects

            val cloudPerks = (data["unlockedIntelPerks"] as? List<*>)
                ?.mapNotNull { raw -> runCatching { IntelPerkType.valueOf(raw as? String ?: "") }.getOrNull() }
                ?.toSet() ?: emptySet()

            val merged = fallback.copy(
                careerDay = (data["careerDay"] as? Number)?.toInt()?.coerceAtLeast(1) ?: fallback.careerDay,
                credits = (data["credits"] as? Number)?.toInt()?.coerceAtLeast(0) ?: fallback.credits,
                unlockedItems = unlockedItems,
                unlockedMissions = unlockedMissions,
                missionRanks = missionRanks,
                operatorLevels = opLevels,
                operatorXp = opXp,
                selectedSquadIds = squadIds,
                loadout = loadout,
                appearance = appearance,
                tutorialCompleted = (data["tutorialCompleted"] as? Boolean) == true || fallback.tutorialCompleted,
                detainedSuspects = cloudDetained,
                unlockedIntelPerks = fallback.unlockedIntelPerks + cloudPerks
            )
            Result.success(merged)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun submitMissionScore(
        callsign: String,
        missionId: String,
        rank: String,
        score: Int,
        elapsedSec: Int,
        roeMode: String,
        isAdmin: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val safeCallsign = callsign.trim().ifBlank { "Mercer" }.take(32)
        val safeMissionId = if (missionId.matches(Regex("^m[0-9]{2}$"))) missionId else "m01"
        val docRef = db.collection("scores").document()
        val path = docRef.path
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "callsign" to safeCallsign,
                    "missionId" to safeMissionId,
                    "rank" to rank.take(2).ifBlank { "C" },
                    "score" to score.coerceIn(-50000, 500000),
                    "elapsedSec" to elapsedSec.coerceIn(0, 86400),
                    "roeMode" to roeMode.take(24).ifBlank { "DYNAMIC" },
                    "isAdmin" to isAdmin,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeAdminPasscodeSetup(newPasscode: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            val hash = AdminBootstrap.hashPasscode(uid, newPasscode)
            db.collection("users").document(uid).update(
                mapOf(
                    "adminPassHash" to hash,
                    "mustChangePassword" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setAdminFullArsenal(enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "adminFullArsenal" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminFetchAllUsers(): Result<List<UserProfileDoc>> {
        val path = "users"
        return try {
            val snap = db.collection(path).limit(100).get().await()
            Result.success(snap.toObjects(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun adminFetchAllScores(): Result<List<MissionScoreDoc>> {
        val path = "scores"
        return try {
            val snap = db.collection(path).limit(100).get().await()
            Result.success(
                snap.toObjects(MissionScoreDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.score }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun adminResetPlayerProgress(targetUid: String): Result<Unit> {
        val path = "progress/$targetUid"
        return try {
            require(targetUid.isNotBlank()) { "Target UID cannot be blank" }
            db.collection("progress").document(targetUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteScore(scoreId: String): Result<Unit> {
        val path = "scores/$scoreId"
        return try {
            require(scoreId.isNotBlank()) { "Score ID cannot be blank" }
            db.collection("scores").document(scoreId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
