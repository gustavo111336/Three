package com.example.network

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.model.Difficulty
import com.example.model.GameState
import com.example.model.Room
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class MultiplayerRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val nightNumber: Long = 1L,
    val difficulty: String = Difficulty.SURVIVOR.name,
    val status: String = "waiting",
    val memberUids: List<String> = emptyList(),
    val doorClosed: Boolean = false,
    val lightOn: Boolean = true,
    val breakerFixed: Boolean = true,
    val tvDistracted: Boolean = false,
    val routerHacked: Boolean = false,
    val fridgeRaided: Boolean = false,
    val friendsFridgeRaided: Boolean = false,
    val microwaveUsed: Boolean = false,
    val fireAlarmActive: Boolean = false,
    val drawerLooted: Boolean = false,
    val energyDrinkUsed: Boolean = false,
    val carKeysCollected: Boolean = false,
    val ifoodCollected: Boolean = false,
    val arcadePlayed: Boolean = false,
    val cleibitosLeft: Long = 4L,
    val resultMessage: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomPlayer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val memberUids: List<String> = emptyList(),
    val x: Double = 3.8,
    val y: Double = 8.4,
    val yaw: Double = 0.0,
    val room: String = Room.BEDROOM.name,
    val hiding: Boolean = false,
    val alive: Boolean = true,
    val downed: Boolean = false,
    val battery: Long = 100L,
    val hunger: Long = 10L,
    val lastAction: String = "Pronto",
    val rescuedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class CoopEventType {
    CHAT,
    GIVE_BATTERY,
    GIVE_FOOD,
    GIVE_CANDY,
    GIVE_COINS,
    CALM_ALLY,
    DISTRACT_FAMILY,
    SOS_PING,
    REVIVE
}

@Keep
@IgnoreExtraProperties
data class CoopHelpEvent(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val targetUserId: String = "ALL",
    val memberUids: List<String> = emptyList(),
    val eventType: String = CoopEventType.CHAT.name,
    val amount: Long = 0L,
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

class FirebaseMultiplayerRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Usuário precisa estar conectado com Google para jogar multiplayer.")
    }

    private fun safeName(raw: String): String {
        return raw.trim().ifEmpty { "Sobrevivente" }.take(40)
    }

    private fun isValidRoomCode(code: String): Boolean {
        return code.length in 4..8 && code.all { it.isLetterOrDigit() || it == '_' || it == '-' }
    }

    fun observeMyActiveRooms(): Flow<List<MultiplayerRoom>> = flow {
        val uid = requireUserId()
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MultiplayerRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomCode: String): Flow<MultiplayerRoom?> = flow {
        val uid = requireUserId()
        require(isValidRoomCode(roomCode)) { "Código de sala inválido." }
        val path = "rooms/$roomCode"
        emitAll(
            db.collection("rooms").document(roomCode)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(MultiplayerRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePlayers(roomCode: String): Flow<List<RoomPlayer>> = flow {
        val uid = requireUserId()
        require(isValidRoomCode(roomCode)) { "Código de sala inválido." }
        val path = "rooms/$roomCode/players"
        emitAll(
            db.collection("rooms").document(roomCode).collection("players")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RoomPlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeHelpEvents(roomCode: String): Flow<List<CoopHelpEvent>> = flow {
        val uid = requireUserId()
        require(isValidRoomCode(roomCode)) { "Código de sala inválido." }
        val path = "rooms/$roomCode/events"
        emitAll(
            db.collection("rooms").document(roomCode).collection("events")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CoopHelpEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRoom(
        roomCode: String,
        hostName: String,
        nightNumber: Int,
        difficulty: Difficulty
    ): Result<MultiplayerRoom> {
        val path = "rooms/$roomCode"
        return try {
            val uid = requireUserId()
            require(isValidRoomCode(roomCode)) { "Código de sala inválido" }
            val cleanName = safeName(hostName)
            val night = nightNumber.coerceIn(1, 11).toLong()
            val payload = mapOf(
                "roomCode" to roomCode,
                "hostId" to uid,
                "hostName" to cleanName,
                "nightNumber" to night,
                "difficulty" to difficulty.name,
                "status" to "waiting",
                "memberUids" to listOf(uid),
                "doorClosed" to false,
                "lightOn" to true,
                "breakerFixed" to true,
                "tvDistracted" to false,
                "routerHacked" to false,
                "fridgeRaided" to false,
                "friendsFridgeRaided" to false,
                "microwaveUsed" to false,
                "fireAlarmActive" to false,
                "drawerLooted" to false,
                "energyDrinkUsed" to false,
                "carKeysCollected" to false,
                "ifoodCollected" to false,
                "arcadePlayed" to false,
                "cleibitosLeft" to 4L,
                "resultMessage" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(roomCode).set(payload).await()

            val playerPayload = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "memberUids" to listOf(uid),
                "x" to 3.8,
                "y" to 8.4,
                "yaw" to -1.57,
                "room" to Room.BEDROOM.name,
                "hiding" to false,
                "alive" to true,
                "downed" to false,
                "battery" to 100L,
                "hunger" to 12L,
                "lastAction" to "Host pronto",
                "rescuedBy" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(roomCode).collection("players").document(uid)
                .set(playerPayload).await()

            val snap = db.collection("rooms").document(roomCode).get().await()
            val created = snap.toObject(MultiplayerRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: MultiplayerRoom(
                    id = roomCode,
                    roomCode = roomCode,
                    hostId = uid,
                    hostName = cleanName,
                    nightNumber = night,
                    difficulty = difficulty.name,
                    status = "waiting",
                    memberUids = listOf(uid)
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(roomCode: String, playerName: String): Result<MultiplayerRoom> {
        val path = "rooms/$roomCode"
        return try {
            val uid = requireUserId()
            require(isValidRoomCode(roomCode)) { "Código de sala deve ter 4 dígitos." }
            val roomRef = db.collection("rooms").document(roomCode)
            val snap = roomRef.get().await()
            val room = snap.toObject(MultiplayerRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Sala $roomCode não encontrada na nuvem."))

            if (room.status !in listOf("waiting", "playing")) {
                return Result.failure(IllegalStateException("Esta partida já foi encerrada."))
            }

            val updatedMembers = if (uid in room.memberUids) {
                room.memberUids
            } else {
                if (room.memberUids.size >= 4) {
                    return Result.failure(IllegalStateException("A sala $roomCode já está lotada (4/4 jogadores)."))
                }
                val next = room.memberUids + uid
                roomRef.update(
                    mapOf(
                        "memberUids" to next,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                next
            }

            val cleanName = safeName(playerName)
            val playerRef = roomRef.collection("players").document(uid)
            val existingPlayer = playerRef.get().await()
            if (!existingPlayer.exists()) {
                playerRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "memberUids" to updatedMembers,
                        "x" to 3.8,
                        "y" to 8.4,
                        "yaw" to -1.57,
                        "room" to Room.BEDROOM.name,
                        "hiding" to false,
                        "alive" to true,
                        "downed" to false,
                        "battery" to 100L,
                        "hunger" to 12L,
                        "lastAction" to "Entrou na sala",
                        "rescuedBy" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                playerRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(room.copy(memberUids = updatedMembers))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startMatchAsHost(
        roomCode: String,
        nightNumber: Int,
        difficulty: Difficulty,
        blackoutStart: Boolean
    ): Result<Unit> {
        val path = "rooms/$roomCode"
        return try {
            requireUserId()
            require(isValidRoomCode(roomCode)) { "Código de sala inválido" }
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "nightNumber" to nightNumber.coerceIn(1, 11).toLong(),
                    "difficulty" to difficulty.name,
                    "status" to "playing",
                    "doorClosed" to false,
                    "lightOn" to !blackoutStart,
                    "breakerFixed" to !blackoutStart,
                    "tvDistracted" to false,
                    "routerHacked" to false,
                    "fridgeRaided" to false,
                    "friendsFridgeRaided" to false,
                    "microwaveUsed" to false,
                    "fireAlarmActive" to false,
                    "drawerLooted" to false,
                    "energyDrinkUsed" to false,
                    "carKeysCollected" to false,
                    "ifoodCollected" to false,
                    "arcadePlayed" to false,
                    "cleibitosLeft" to 4L,
                    "resultMessage" to "",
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

    suspend fun syncSharedHouseState(roomCode: String, state: GameState, status: String = "playing", resultMessage: String = ""): Result<Unit> {
        val path = "rooms/$roomCode"
        return try {
            requireUserId()
            if (!isValidRoomCode(roomCode)) return Result.success(Unit)
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "doorClosed" to state.isDoorClosed,
                    "lightOn" to state.isLightOn,
                    "breakerFixed" to state.breakerFixed,
                    "tvDistracted" to state.tvDistracted,
                    "routerHacked" to state.routerHacked,
                    "fridgeRaided" to state.fridgeRaided,
                    "friendsFridgeRaided" to state.friendsFridgeRaided,
                    "microwaveUsed" to state.microwaveUsed,
                    "fireAlarmActive" to state.isFireAlarmActive,
                    "drawerLooted" to state.drawerLooted,
                    "energyDrinkUsed" to state.energyDrinkUsed,
                    "carKeysCollected" to state.carKeysCollected,
                    "ifoodCollected" to state.ifoodCollected,
                    "arcadePlayed" to state.arcadePlayed,
                    "cleibitosLeft" to state.parentsBedCleibitosCount.coerceIn(0, 4).toLong(),
                    "status" to status,
                    "resultMessage" to resultMessage.take(240),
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

    suspend fun updateOwnPlayerState(
        roomCode: String,
        displayName: String,
        memberUids: List<String>,
        state: GameState,
        lastAction: String
    ): Result<Unit> {
        var path = "rooms/$roomCode/players"
        return try {
            val uid = requireUserId()
            if (!isValidRoomCode(roomCode)) return Result.success(Unit)
            val members = if (uid in memberUids) memberUids.take(4) else (listOf(uid) + memberUids).distinct().take(4)
            path = "rooms/$roomCode/players/$uid"
            val docRef = db.collection("rooms").document(roomCode).collection("players").document(uid)
            val hiding = state.isHidingInCloset || state.isHidingUnderMyBed || state.isHidingUnderParentsBed
            docRef.update(
                mapOf(
                    "displayName" to safeName(displayName),
                    "memberUids" to members,
                    "x" to state.playerX.toDouble().coerceIn(0.0, 30.0),
                    "y" to state.playerY.toDouble().coerceIn(0.0, 30.0),
                    "yaw" to state.playerYaw.toDouble().coerceIn(-1000.0, 1000.0),
                    "room" to state.playerRoom.name.take(32),
                    "hiding" to hiding,
                    "alive" to !state.isGameOver,
                    "downed" to state.isDowned,
                    "battery" to state.battery.toLong().coerceIn(0L, 100L),
                    "hunger" to state.hunger.toLong().coerceIn(0L, 100L),
                    "lastAction" to lastAction.take(64),
                    "rescuedBy" to if (state.isDowned) "" else "",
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

    suspend fun reviveTeammate(
        roomCode: String,
        targetUserId: String,
        rescuerName: String
    ): Result<Unit> {
        val path = "rooms/$roomCode/players/$targetUserId"
        return try {
            val uid = requireUserId()
            require(isValidRoomCode(roomCode)) { "Código de sala inválido" }
            require(targetUserId.isNotBlank() && targetUserId != uid) { "Jogador alvo inválido" }
            db.collection("rooms").document(roomCode).collection("players").document(targetUserId)
                .update(
                    mapOf(
                        "downed" to false,
                        "alive" to true,
                        "rescuedBy" to uid,
                        "lastAction" to "Resgatado por ${safeName(rescuerName)}!".take(64),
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

    suspend fun sendHelpEvent(
        roomCode: String,
        senderName: String,
        targetUserId: String,
        memberUids: List<String>,
        eventType: CoopEventType,
        amount: Int,
        message: String
    ): Result<Unit> {
        var path = "rooms/$roomCode/events"
        return try {
            val uid = requireUserId()
            require(isValidRoomCode(roomCode)) { "Código de sala inválido" }
            val members = if (uid in memberUids) memberUids.take(4) else (listOf(uid) + memberUids).distinct().take(4)
            val docRef = db.collection("rooms").document(roomCode).collection("events").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "senderId" to uid,
                    "senderName" to safeName(senderName),
                    "targetUserId" to targetUserId.ifBlank { "ALL" }.take(128),
                    "memberUids" to members,
                    "eventType" to eventType.name,
                    "amount" to amount.coerceIn(0, 100).toLong(),
                    "message" to message.take(160),
                    "createdAt" to FieldValue.serverTimestamp()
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
}
