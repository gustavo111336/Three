package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.BuildConfig
import com.example.Content
import com.example.GenerateContentRequest
import com.example.Part
import com.example.R
import com.example.RetrofitClient
import com.example.engine.AudioAndVoiceManager
import com.example.engine.WorldMap3D
import com.example.model.ANALOG_LORE_TAPES
import com.example.model.CoopPlayerState
import com.example.model.Difficulty
import com.example.model.FridgeItem
import com.example.model.GameState
import com.example.model.LoreTape
import com.example.model.NpcEntity
import com.example.model.NpcType
import com.example.model.PropType
import com.example.model.Room
import com.example.model.SHOP_ITEMS
import com.example.network.CoopEventType
import com.example.network.CoopHelpEvent
import com.example.network.FirebaseMultiplayerRepository
import com.example.network.LanMultiplayerManager
import com.example.network.MultiplayerRoom
import com.example.network.RoomPlayer
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class GameViewModel(
    val audioManager: AudioAndVoiceManager,
    private val mpRepo: FirebaseMultiplayerRepository,
    val currentUserId: String,
    val currentUserName: String,
    val isGoogleUser: Boolean = false
) : ViewModel() {

    companion object {
        fun factory(
            userId: String,
            userName: String,
            isGoogleUser: Boolean = false
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val audio = AudioAndVoiceManager(app.applicationContext)
                val repo = FirebaseMultiplayerRepository(db)
                GameViewModel(
                    audioManager = audio,
                    mpRepo = repo,
                    currentUserId = userId,
                    currentUserName = userName.ifBlank { "Sobrevivente" },
                    isGoogleUser = isGoogleUser
                )
            }
        }
    }

    private val _uiState = MutableStateFlow(
        GameState(
            activeCloudUserId = currentUserId,
            activeCloudUserName = currentUserName,
            isGoogleAuthUser = isGoogleUser
        )
    )
    val uiState: StateFlow<GameState> = _uiState

    private val lanManager = LanMultiplayerManager()

    private var frameLoopJob: Job? = null
    private var aiLogicJob: Job? = null
    private var miniGameJob: Job? = null
    private var brotherAiJob: Job? = null

    private var myRoomsJob: Job? = null
    private var cloudRoomJob: Job? = null
    private var cloudPlayersJob: Job? = null
    private var cloudEventsJob: Job? = null
    private val seenCloudEventIds = HashSet<String>()
    private var isFirstEventsSnapshot = true

    private var moveInputX = 0f
    private var moveInputY = 0f
    private var enzoLookMoved = false
    private var lastEnzoScreamAt = 0L
    private var lastEnzoTriggerMs = 0L
    private var lastLanSyncTime = 0L
    private var lastCloudSyncTime = 0L

    init {
        _uiState.update {
            it.copy(
                localIpAddress = lanManager.getLocalIpAddress(),
                activeCloudUserId = currentUserId,
                activeCloudUserName = currentUserName,
                isGoogleAuthUser = isGoogleUser
            )
        }
        observeMyCloudRooms()
    }

    override fun onCleared() {
        super.onCleared()
        stopAllLoops()
        stopCloudListeners()
        myRoomsJob?.cancel()
        audioManager.release()
        lanManager.stop()
    }

    private fun stopAllLoops() {
        frameLoopJob?.cancel()
        aiLogicJob?.cancel()
        miniGameJob?.cancel()
        audioManager.stopMicMonitoring()
    }

    fun navigateTo(view: String) {
        if (view != "IN_GAME") {
            stopAllLoops()
            audioManager.stopSpeaking()
        }
        _uiState.update {
            it.copy(
                currentView = view,
                localIpAddress = lanManager.getLocalIpAddress()
            )
        }
    }

    fun setDifficulty(diff: Difficulty) {
        _uiState.update { it.copy(difficulty = diff) }
    }

    fun selectNight(night: Int) {
        val st = _uiState.value
        val maxNight = if (st.unlockedSecretNight11) 11 else 10
        _uiState.update { it.copy(currentNight = night.coerceIn(1, maxNight), showLocationPermissionDialog = (night == 2 && !st.hasLocationPermission)) }
    }

    fun requestLocationPermission() {
        _uiState.update { it.copy(showLocationPermissionDialog = true) }
    }

    fun setUserLocation(street: String, neighborhood: String, city: String) {
        _uiState.update {
            it.copy(
                userRealStreetName = street,
                userRealNeighborhood = neighborhood,
                userRealCity = city,
                hasLocationPermission = true,
                showLocationPermissionDialog = false,
                isManualStreetInputDialog = false
            )
        }
        addChatMessage("LOCALIZAÇÃO RECURSIVA ATIVADA: Rua real configurada para a Noite 2 -> $street ($neighborhood, $city).")
    }

    fun dismissLocationDialog() {
        _uiState.update { it.copy(showLocationPermissionDialog = false) }
    }

    fun toggleManualStreetInput() {
        _uiState.update { it.copy(isManualStreetInputDialog = !it.isManualStreetInputDialog, showLocationPermissionDialog = false) }
    }

    fun updateHostIpInput(ip: String) {
        _uiState.update { it.copy(hostIpInput = ip) }
    }

    // --- VOICE & MIC ---
    fun startVoiceDetection(hasPermission: Boolean) {
        if (!hasPermission) return
        audioManager.startMicMonitoring(
            scope = viewModelScope,
            isMutedProvider = { _uiState.value.isMicMuted },
            thresholdProvider = { _uiState.value.micSensitivityThreshold },
            onDbUpdate = { db, speaking ->
                _uiState.update { it.copy(voiceChatDbLevel = db, voiceChatSpeaking = speaking) }
            },
            onScreamDetected = {
                viewModelScope.launch {
                    triggerGameOver("Mãe", "GRITO DETECTADO NO MICROFONE! A Mãe ouviu e lançou o CHINELO VOADOR 3D!")
                }
            }
        )
    }

    fun stopVoiceDetection() {
        audioManager.stopMicMonitoring()
        _uiState.update { it.copy(voiceChatDbLevel = 0f, voiceChatSpeaking = false) }
    }

    fun toggleMicMute() {
        _uiState.update { it.copy(isMicMuted = !it.isMicMuted) }
    }

    fun updateMicSensitivityThreshold(threshold: Float) {
        _uiState.update { it.copy(micSensitivityThreshold = threshold) }
    }

    fun toggleTts() {
        _uiState.update { it.copy(ttsEnabled = !it.ttsEnabled) }
    }

    private fun observeMyCloudRooms() {
        if (!isGoogleUser || currentUserId.isBlank()) return
        myRoomsJob?.cancel()
        myRoomsJob = viewModelScope.launch {
            mpRepo.observeMyActiveRooms()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { rooms ->
                    _uiState.update { it.copy(myRoomsHistory = rooms.take(5)) }
                }
        }
    }

    private fun stopCloudListeners() {
        cloudRoomJob?.cancel()
        cloudPlayersJob?.cancel()
        cloudEventsJob?.cancel()
        cloudRoomJob = null
        cloudPlayersJob = null
        cloudEventsJob = null
        seenCloudEventIds.clear()
        isFirstEventsSnapshot = true
    }

    // --- REAL ONLINE CLOUD MULTIPLAYER (FIREBASE FIRESTORE) ---
    fun createMultiplayerLobby() {
        if (!isGoogleUser) {
            _uiState.update {
                it.copy(
                    multiplayerStatusText = "Salas Online na Nuvem exigem Conta Google. Troque para Conta Google ou use LAN Wi-Fi / Bot!"
                )
            }
            return
        }
        val code = (1000..9999).random().toString()
        val st = _uiState.value
        _uiState.update {
            it.copy(
                isMultiplayer = true,
                isOnlineCloudMultiplayer = true,
                isMultiplayerHost = true,
                multiplayerCode = code,
                isMultiplayerConnected = false,
                roomMemberUids = listOf(currentUserId),
                remotePlayers = emptyList(),
                multiplayerStatusText = "Criando sala online #$code no Firebase...",
                currentView = "MULTIPLAYER_LOBBY"
            )
        }
        viewModelScope.launch {
            val res = mpRepo.createRoom(code, currentUserName, st.currentNight, st.difficulty)
            res.onSuccess { room ->
                _uiState.update {
                    it.copy(
                        roomMemberUids = room.memberUids,
                        multiplayerStatusText = "Sala online #$code aberta! Compartilhe o código com até 3 amigos."
                    )
                }
                attachCloudRoomListeners(code)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isOnlineCloudMultiplayer = false,
                        multiplayerStatusText = "Erro ao criar sala: ${err.localizedMessage ?: "Falha na nuvem"}"
                    )
                }
            }
        }
    }

    fun joinMultiplayerLobby(code: String) {
        if (!isGoogleUser) {
            _uiState.update {
                it.copy(
                    multiplayerStatusText = "Salas Online na Nuvem exigem Conta Google. Troque para Conta Google ou use LAN Wi-Fi!"
                )
            }
            return
        }
        val cleanCode = code.trim()
        if (cleanCode.length != 4) return
        _uiState.update {
            it.copy(
                isMultiplayer = true,
                isOnlineCloudMultiplayer = true,
                isMultiplayerHost = false,
                multiplayerCode = cleanCode,
                isMultiplayerConnected = false,
                remotePlayers = emptyList(),
                multiplayerStatusText = "Conectando na sala online #$cleanCode...",
                currentView = "MULTIPLAYER_LOBBY"
            )
        }
        viewModelScope.launch {
            val res = mpRepo.joinRoom(cleanCode, currentUserName)
            res.onSuccess { room ->
                val isHost = room.hostId == currentUserId
                val nightCfg = NightObjectivesHelper.configFor(room.nightNumber.toInt().coerceIn(1, 11))
                val diff = Difficulty.entries.firstOrNull { it.name == room.difficulty } ?: Difficulty.SURVIVOR
                _uiState.update {
                    it.copy(
                        isMultiplayerHost = isHost,
                        currentNight = nightCfg.nightNumber,
                        difficulty = diff,
                        roomMemberUids = room.memberUids,
                        multiplayerStatusText = "Conectado na sala #$cleanCode (${room.memberUids.size}/4 jogadores)!"
                    )
                }
                attachCloudRoomListeners(cleanCode)
                if (room.status == "playing") {
                    startGame(syncFromRoom = room)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isMultiplayerConnected = false,
                        multiplayerStatusText = err.localizedMessage ?: "Sala #$cleanCode não encontrada."
                    )
                }
            }
        }
    }

    private fun attachCloudRoomListeners(roomCode: String) {
        stopCloudListeners()
        seenCloudEventIds.clear()
        isFirstEventsSnapshot = true

        cloudRoomJob = viewModelScope.launch {
            mpRepo.observeRoom(roomCode)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    _uiState.update {
                        it.copy(multiplayerStatusText = "Erro de conexão na sala: ${fsErr?.message ?: error.localizedMessage}")
                    }
                }
                .collect { room ->
                    if (room == null) return@collect
                    handleCloudRoomSnapshot(room)
                }
        }

        cloudPlayersJob = viewModelScope.launch {
            mpRepo.observePlayers(roomCode)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { players ->
                    handleCloudPlayersSnapshot(players)
                }
        }

        cloudEventsJob = viewModelScope.launch {
            mpRepo.observeHelpEvents(roomCode)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { events ->
                    handleCloudEventsSnapshot(events)
                }
        }
    }

    private fun handleCloudRoomSnapshot(room: MultiplayerRoom) {
        val prev = _uiState.value
        val memberCount = room.memberUids.size
        val diff = Difficulty.entries.firstOrNull { it.name == room.difficulty } ?: prev.difficulty
        val membersChanged = room.memberUids != prev.roomMemberUids

        _uiState.update { st ->
            st.copy(
                roomMemberUids = room.memberUids,
                currentNight = room.nightNumber.toInt().coerceIn(1, 11),
                difficulty = diff,
                isDoorClosed = if (st.isGameStarted) room.doorClosed else st.isDoorClosed,
                isLightOn = if (st.isGameStarted) room.lightOn else st.isLightOn,
                breakerFixed = if (st.isGameStarted) room.breakerFixed else st.breakerFixed,
                isBlackout = if (st.isGameStarted) !room.breakerFixed else st.isBlackout,
                tvDistracted = if (st.isGameStarted) room.tvDistracted else st.tvDistracted,
                routerHacked = if (st.isGameStarted) room.routerHacked else st.routerHacked,
                fridgeRaided = if (st.isGameStarted) room.fridgeRaided else st.fridgeRaided,
                friendsFridgeRaided = if (st.isGameStarted) room.friendsFridgeRaided else st.friendsFridgeRaided,
                microwaveUsed = if (st.isGameStarted) room.microwaveUsed else st.microwaveUsed,
                isFireAlarmActive = if (st.isGameStarted) room.fireAlarmActive else st.isFireAlarmActive,
                drawerLooted = if (st.isGameStarted) room.drawerLooted else st.drawerLooted,
                energyDrinkUsed = if (st.isGameStarted) room.energyDrinkUsed else st.energyDrinkUsed,
                carKeysCollected = if (st.isGameStarted) room.carKeysCollected else st.carKeysCollected,
                ifoodCollected = if (st.isGameStarted) room.ifoodCollected else st.ifoodCollected,
                arcadePlayed = if (st.isGameStarted) room.arcadePlayed else st.arcadePlayed,
                parentsBedCleibitosCount = if (st.isGameStarted) room.cleibitosLeft.toInt().coerceIn(0, 4) else st.parentsBedCleibitosCount,
                multiplayerStatusText = if (memberCount >= 2) {
                    "Sala #${room.roomCode} ONLINE ($memberCount/4 jogadores prontos)"
                } else {
                    "Sala #${room.roomCode} aberta! Aguardando amigo digitar o código..."
                }
            )
        }

        if (membersChanged) {
            // Keep our player doc's denormalized memberUids up to date so new joiners see us immediately
            viewModelScope.launch {
                mpRepo.updateOwnPlayerState(
                    roomCode = room.roomCode,
                    displayName = currentUserName,
                    memberUids = room.memberUids,
                    state = _uiState.value,
                    lastAction = "Sincronizado"
                )
            }
        }

        if (room.status == "playing" && prev.currentView == "MULTIPLAYER_LOBBY") {
            startGame(syncFromRoom = room)
        } else if (room.status == "won" && prev.isGameStarted && !prev.hasWon) {
            winGame(room.resultMessage.ifBlank { "VITÓRIA COOP! Sua equipe completou a Noite ${room.nightNumber}!" })
        }
    }

    private fun handleCloudPlayersSnapshot(players: List<RoomPlayer>) {
        val ownDoc = players.firstOrNull { it.userId == currentUserId }
        val wasDowned = _uiState.value.isDowned
        if (wasDowned && ownDoc != null && !ownDoc.downed && ownDoc.alive) {
            // A teammate just revived us in Firestore!
            val saviorMsg = ownDoc.lastAction.ifBlank { "Seu amigo resgatou você!" }
            _uiState.update {
                it.copy(
                    isDowned = false,
                    downedTimerSeconds = 0,
                    sanity = minOf(100f, it.sanity + 25f),
                    coopHelpBanner = "RESGATADO! $saviorMsg (+25% Sanidade)"
                )
            }
            addChatMessage("COOP RESGATE: $saviorMsg")
        }

        val remotes = players.filter { it.userId != currentUserId }.map { rp ->
            val r = Room.entries.firstOrNull { it.name == rp.room } ?: Room.BEDROOM
            CoopPlayerState(
                id = rp.userId,
                name = rp.displayName.ifBlank { "Amigo" },
                x = rp.x.toFloat(),
                y = rp.y.toFloat(),
                yaw = rp.yaw.toFloat(),
                room = r,
                isHiding = rp.hiding,
                isAlive = rp.alive,
                isDowned = rp.downed,
                battery = rp.battery.toInt().coerceIn(0, 100),
                hunger = rp.hunger.toInt().coerceIn(0, 100),
                lastAction = rp.lastAction.ifBlank { r.title }
            )
        }

        _uiState.update { st ->
            st.copy(
                remotePlayers = remotes,
                coopPlayer = remotes.firstOrNull() ?: st.coopPlayer,
                isMultiplayerConnected = remotes.isNotEmpty() || st.roomMemberUids.size > 1
            )
        }
    }

    private fun handleCloudEventsSnapshot(events: List<CoopHelpEvent>) {
        if (isFirstEventsSnapshot) {
            isFirstEventsSnapshot = false
            events.forEach { seenCloudEventIds.add(it.id) }
            return
        }
        for (evt in events) {
            if (!seenCloudEventIds.add(evt.id)) continue
            val isForMe = evt.targetUserId == currentUserId || evt.targetUserId == "ALL"
            val fromOther = evt.senderId != currentUserId
            val type = CoopEventType.entries.firstOrNull { it.name == evt.eventType } ?: CoopEventType.CHAT

            when (type) {
                CoopEventType.GIVE_BATTERY -> {
                    if (fromOther && isForMe) {
                        val amt = evt.amount.toInt().coerceAtLeast(15)
                        _uiState.update {
                            it.copy(
                                battery = minOf(100f, it.battery + amt),
                                coopHelpBanner = "${evt.senderName} enviou +$amt% BATERIA para você!"
                            )
                        }
                        audioManager.playHeartbeatThump()
                    }
                    addChatMessage("AJUDA: ${evt.senderName} enviou +${evt.amount}% de Bateria!")
                }
                CoopEventType.GIVE_FOOD -> {
                    if (fromOther && isForMe) {
                        val amt = evt.amount.toInt().coerceAtLeast(20)
                        _uiState.update {
                            it.copy(
                                hunger = maxOf(0f, it.hunger - amt),
                                coopHelpBanner = "${evt.senderName} compartilhou LANCHE (-$amt% Fome)!"
                            )
                        }
                    }
                    addChatMessage("AJUDA: ${evt.senderName} mandou lanche (-${evt.amount}% Fome)!")
                }
                CoopEventType.GIVE_CANDY -> {
                    if (fromOther && isForMe) {
                        val amt = evt.amount.toInt().coerceAtLeast(1)
                        _uiState.update {
                            it.copy(
                                candies = it.candies + amt,
                                coopHelpBanner = "${evt.senderName} enviou +$amt BALA para você!"
                            )
                        }
                    }
                    addChatMessage("AJUDA: ${evt.senderName} transferiu +${evt.amount} Bala!")
                }
                CoopEventType.GIVE_COINS -> {
                    if (fromOther && isForMe) {
                        val amt = evt.amount.toInt().coerceAtLeast(1)
                        _uiState.update {
                            it.copy(
                                coins = it.coins + amt,
                                coopHelpBanner = "${evt.senderName} enviou +$amt MOEDAS!"
                            )
                        }
                    }
                    addChatMessage("AJUDA: ${evt.senderName} enviou +${evt.amount} Moedas!")
                }
                CoopEventType.CALM_ALLY -> {
                    if (fromOther && isForMe) {
                        _uiState.update {
                            it.copy(
                                sanity = minOf(100f, it.sanity + 35f),
                                phantomWatcherActive = false,
                                coopHelpBanner = "${evt.senderName} acalmou você (+35% Sanidade)!"
                            )
                        }
                        audioManager.playHeartbeatThump()
                    }
                    addChatMessage("COOP APOIO: ${evt.senderName} enviou calma (+35% Sanidade)!")
                }
                CoopEventType.DISTRACT_FAMILY -> {
                    if (fromOther) {
                        val senderPlayer = _uiState.value.remotePlayers.firstOrNull { it.id == evt.senderId }
                        if (senderPlayer != null) {
                            _uiState.update { st ->
                                st.copy(
                                    coopHelpBanner = "${evt.senderName} atraiu a família pra longe de você!",
                                    npcs = st.npcs.map { npc ->
                                        if (npc.type == NpcType.MOM || npc.type == NpcType.DAD || npc.type == NpcType.GRANDPA) {
                                            npc.copy(targetX = senderPlayer.x, targetY = senderPlayer.y, isRunning = true, speechBubble = "ISCA COOP!")
                                        } else npc
                                    }
                                )
                            }
                        }
                    }
                    addChatMessage("DISTRAÇÃO: ${evt.senderName}: ${evt.message}")
                }
                CoopEventType.SOS_PING -> {
                    if (fromOther) {
                        audioManager.playGlitchBeep()
                        _uiState.update { it.copy(coopHelpBanner = "SOS DE ${evt.senderName.uppercase()}: ${evt.message}") }
                    }
                    addChatMessage("SOS: ${evt.senderName} -> ${evt.message}")
                }
                CoopEventType.REVIVE -> {
                    addChatMessage("RESGATE: ${evt.senderName} -> ${evt.message}")
                }
                CoopEventType.CHAT -> {
                    if (fromOther) addChatMessage("${evt.senderName}: ${evt.message}")
                }
            }
        }
    }

    fun clearCoopBanner() {
        _uiState.update { it.copy(coopHelpBanner = null) }
    }

    // --- PLAYER-TO-PLAYER CO-OP HELP ACTIONS ---
    fun rescueTeammate(targetId: String) {
        val st = _uiState.value
        val target = st.remotePlayers.firstOrNull { it.id == targetId } ?: return
        if (!target.isDowned) return

        val updatedRemotes = st.remotePlayers.map {
            if (it.id == targetId) it.copy(isDowned = false, isAlive = true, lastAction = "Resgatado!") else it
        }
        _uiState.update {
            it.copy(
                remotePlayers = updatedRemotes,
                coopPlayer = updatedRemotes.firstOrNull() ?: it.coopPlayer,
                coins = it.coins + 3
            )
        }
        addChatMessage("Você resgatou ${target.name}! (+3 Moedas)")
        if (st.isOnlineCloudMultiplayer && st.multiplayerCode.isNotBlank()) {
            viewModelScope.launch {
                mpRepo.reviveTeammate(st.multiplayerCode, targetId, currentUserName)
                mpRepo.sendHelpEvent(
                    roomCode = st.multiplayerCode,
                    senderName = currentUserName,
                    targetUserId = targetId,
                    memberUids = st.roomMemberUids,
                    eventType = CoopEventType.REVIVE,
                    amount = 0,
                    message = "Salvou ${target.name} do chinelo!"
                )
            }
        }
    }

    fun sendBatteryToTeammate(targetId: String) {
        val st = _uiState.value
        if (st.battery < 25f) {
            addChatMessage("Bateria insuficiente para doar (mínimo 25%).")
            return
        }
        val target = st.remotePlayers.firstOrNull { it.id == targetId } ?: return
        _uiState.update { it.copy(battery = maxOf(5f, it.battery - 20f)) }
        addChatMessage("Você enviou +20% de Bateria para ${target.name}!")
        if (st.isOnlineCloudMultiplayer && st.multiplayerCode.isNotBlank()) {
            viewModelScope.launch {
                mpRepo.sendHelpEvent(
                    roomCode = st.multiplayerCode,
                    senderName = currentUserName,
                    targetUserId = targetId,
                    memberUids = st.roomMemberUids,
                    eventType = CoopEventType.GIVE_BATTERY,
                    amount = 20,
                    message = "Transferiu +20% Bateria!"
                )
            }
        }
    }

    fun sendFoodToTeammate(targetId: String) {
        val st = _uiState.value
        if (st.coins < 1 && st.hunger > 75f) {
            addChatMessage("Sem reservas para compartilhar comida agora.")
            return
        }
        val target = st.remotePlayers.firstOrNull { it.id == targetId } ?: return
        _uiState.update { it.copy(coins = maxOf(0, it.coins - 1)) }
        addChatMessage("Você mandou um lanche para ${target.name} (-30% Fome)!")
        if (st.isOnlineCloudMultiplayer && st.multiplayerCode.isNotBlank()) {
            viewModelScope.launch {
                mpRepo.sendHelpEvent(
                    roomCode = st.multiplayerCode,
                    senderName = currentUserName,
                    targetUserId = targetId,
                    memberUids = st.roomMemberUids,
                    eventType = CoopEventType.GIVE_FOOD,
                    amount = 30,
                    message = "Enviou lanche (-30% Fome)!"
                )
            }
        }
    }

    fun sendCandyToTeammate(targetId: String) {
        val st = _uiState.value
        if (st.candies < 1) {
            addChatMessage("Você não tem balas para enviar!")
            return
        }
        val target = st.remotePlayers.firstOrNull { it.id == targetId } ?: return
        _uiState.update { it.copy(candies = it.candies - 1) }
        addChatMessage("Você enviou +1 Bala para ${target.name}!")
        if (st.isOnlineCloudMultiplayer && st.multiplayerCode.isNotBlank()) {
            viewModelScope.launch {
                mpRepo.sendHelpEvent(
                    roomCode = st.multiplayerCode,
                    senderName = currentUserName,
                    targetUserId = targetId,
                    memberUids = st.roomMemberUids,
                    eventType = CoopEventType.GIVE_CANDY,
                    amount = 1,
                    message = "Mandou +1 Bala!"
                )
            }
        }
    }

    fun calmTeammate(targetId: String) {
        val st = _uiState.value
        if (st.coins < 1) {
            addChatMessage("Precisa de 1 Moeda para mandar reforço mental pro amigo!")
            return
        }
        val target = st.remotePlayers.firstOrNull { it.id == targetId } ?: return
        _uiState.update { it.copy(coins = maxOf(0, it.coins - 1)) }
        addChatMessage("Você mandou apoio psicológico para ${target.name} (+35% Sanidade)!")
        if (st.isOnlineCloudMultiplayer && st.multiplayerCode.isNotBlank()) {
            viewModelScope.launch {
                mpRepo.sendHelpEvent(
                    roomCode = st.multiplayerCode,
                    senderName = currentUserName,
                    targetUserId = targetId,
                    memberUids = st.roomMemberUids,
                    eventType = CoopEventType.CALM_ALLY,
                    amount = 35,
                    message = "Acalmou você (+35% Sanidade)!"
                )
            }
        }
    }

    fun distractFamilyForTeammates() {
        val st = _uiState.value
        if (st.coopDistractCooldown > 0) return
        _uiState.update { cur ->
            cur.copy(
                noiseLevel = 92f,
                coopDistractCooldown = 14,
                npcs = cur.npcs.map {
                    if (it.type == NpcType.MOM || it.type == NpcType.DAD || it.type == NpcType.GRANDPA) {
                        it.copy(targetX = cur.playerX, targetY = cur.playerY, isRunning = true, speechBubble = "VEM CA!")
                    } else it
                }
            )
        }
        audioManager.playGlitchBeep()
        addChatMessage("ISCA COOP: Você chamou a atenção da família para salvar seus amigos!")
        if (st.isOnlineCloudMultiplayer && st.multiplayerCode.isNotBlank()) {
            viewModelScope.launch {
                mpRepo.sendHelpEvent(
                    roomCode = st.multiplayerCode,
                    senderName = currentUserName,
                    targetUserId = "ALL",
                    memberUids = st.roomMemberUids,
                    eventType = CoopEventType.DISTRACT_FAMILY,
                    amount = 0,
                    message = "Estou atraindo a família em ${st.playerRoom.title}! Corram!"
                )
            }
        }
    }

    fun sendSosHelpPing() {
        val st = _uiState.value
        val msg = if (st.isDowned) {
            "CAÍDO em ${st.playerRoom.title}! Me resgate em ${st.downedTimerSeconds}s!"
        } else {
            "Preciso de ajuda em ${st.playerRoom.title}! (Bat ${st.battery.toInt()}%)"
        }
        addChatMessage("Você pediu SOCORRO: $msg")
        if (st.isOnlineCloudMultiplayer && st.multiplayerCode.isNotBlank()) {
            viewModelScope.launch {
                mpRepo.sendHelpEvent(
                    roomCode = st.multiplayerCode,
                    senderName = currentUserName,
                    targetUserId = "ALL",
                    memberUids = st.roomMemberUids,
                    eventType = CoopEventType.SOS_PING,
                    amount = 0,
                    message = msg
                )
            }
        }
    }

    fun activateSimulatedCoopPartner() {
        stopCloudListeners()
        val bot = CoopPlayerState(
            id = "P2_BOT",
            name = "Gustavo (Bot Coop)",
            x = 3.2f,
            y = 8.4f,
            room = Room.BEDROOM,
            isAlive = true,
            lastAction = "Pronto para ajudar"
        )
        _uiState.update {
            it.copy(
                isMultiplayer = true,
                isOnlineCloudMultiplayer = false,
                isMultiplayerConnected = true,
                multiplayerStatusText = "Parceiro Bot local sincronizado (Modo Treino)!",
                coopPlayer = bot,
                remotePlayers = listOf(bot)
            )
        }
    }

    fun sendQuickChat(text: String) {
        addChatMessage("Você: $text")
        val st = _uiState.value
        if (st.isOnlineCloudMultiplayer && st.multiplayerCode.isNotBlank()) {
            viewModelScope.launch {
                mpRepo.sendHelpEvent(
                    roomCode = st.multiplayerCode,
                    senderName = currentUserName,
                    targetUserId = "ALL",
                    memberUids = st.roomMemberUids,
                    eventType = CoopEventType.CHAT,
                    amount = 0,
                    message = text
                )
            }
        } else if (st.isMultiplayer && st.isMultiplayerConnected) {
            lanManager.sendStateUpdate(
                scope = viewModelScope,
                x = st.playerX,
                y = st.playerY,
                yaw = st.playerYaw,
                room = st.playerRoom,
                isHiding = st.isHidingInCloset || st.isHidingUnderMyBed || st.isHidingUnderParentsBed,
                isAlive = !st.isGameOver,
                doorClosed = st.isDoorClosed,
                fridgeRaided = st.fridgeRaided,
                chatLine = text
            )
        }
    }

    fun startMultiplayerGame() {
        val st = _uiState.value
        if (st.isOnlineCloudMultiplayer && st.multiplayerCode.isNotBlank()) {
            val cfg = NightObjectivesHelper.configFor(st.currentNight)
            viewModelScope.launch {
                mpRepo.startMatchAsHost(st.multiplayerCode, st.currentNight, st.difficulty, cfg.blackoutStart)
            }
            startGame()
        } else {
            if (!st.isMultiplayerConnected) activateSimulatedCoopPartner()
            startGame()
        }
    }

    private fun syncSharedHouseToCloud(status: String = "playing", resultMsg: String = "") {
        val st = _uiState.value
        if (!st.isOnlineCloudMultiplayer || st.multiplayerCode.isBlank()) return
        viewModelScope.launch {
            mpRepo.syncSharedHouseState(st.multiplayerCode, st, status, resultMsg)
        }
    }

    // --- START NIGHT (1..10) ---
    fun startGame(syncFromRoom: MultiplayerRoom? = null) {
        stopAllLoops()
        val prev = _uiState.value
        val targetNight = syncFromRoom?.nightNumber?.toInt()?.coerceIn(1, 11) ?: prev.currentNight
        val targetDiff = syncFromRoom?.let { r -> Difficulty.entries.firstOrNull { it.name == r.difficulty } } ?: prev.difficulty
        val cfg = NightObjectivesHelper.configFor(targetNight)
        val spawn = WorldMap3D.getRoomCenter(cfg.startRoom)
        val startYaw = if (cfg.startRoom == Room.DARK_STREET) 0f else -1.57f
        val initialNpcs = createInitialFamilyNpcs(cfg.nightNumber)
        lastEnzoTriggerMs = System.currentTimeMillis()

        val introMessages = mutableListOf(
            "NOITE ${cfg.nightNumber} — ${cfg.title.uppercase()}: ${cfg.objectiveSummary}"
        )
        if (cfg.nightNumber == 11) {
            introMessages.add("ANOMALIA DIMENSIONAL: O espaço-tempo colapsou! Móveis flutuam fora de lugar, olhos com asas vigiam o vazio e a casa inteira está bugada!")
        }
        if (cfg.blackoutStart) {
            introMessages.add("APAGÃO! O disjuntor no Porão caiu — use a lanterna para religar!")
        }
        if (targetDiff == Difficulty.BABY) {
            introMessages.add("Modo Bebê ativo: NPCs não atacam. Explore os 12 cômodos em 3D!")
        }
        if (prev.isMultiplayer) {
            introMessages.add("COOP ATIVO: Você pode resgatar aliados caídos, doar bateria, lanche, balas e atrair a família!")
        }

        _uiState.update {
            GameState(
                currentView = "IN_GAME",
                currentNight = cfg.nightNumber,
                highestUnlockedNight = prev.highestUnlockedNight,
                difficulty = targetDiff,
                isGameStarted = true,
                playerX = spawn.first,
                playerY = spawn.second,
                playerYaw = startYaw,
                playerRoom = cfg.startRoom,
                timeMinutes = cfg.startMinutes,
                isLightOn = syncFromRoom?.lightOn ?: (!cfg.blackoutStart && cfg.startRoom == Room.BEDROOM),
                isDoorClosed = syncFromRoom?.doorClosed ?: false,
                isBlackout = if (syncFromRoom != null) !syncFromRoom.breakerFixed else cfg.blackoutStart,
                breakerFixed = syncFromRoom?.breakerFixed ?: !cfg.blackoutStart,
                tvDistracted = syncFromRoom?.tvDistracted ?: false,
                routerHacked = syncFromRoom?.routerHacked ?: false,
                fridgeRaided = syncFromRoom?.fridgeRaided ?: false,
                friendsFridgeRaided = syncFromRoom?.friendsFridgeRaided ?: false,
                microwaveUsed = syncFromRoom?.microwaveUsed ?: false,
                isFireAlarmActive = syncFromRoom?.fireAlarmActive ?: false,
                drawerLooted = syncFromRoom?.drawerLooted ?: false,
                energyDrinkUsed = syncFromRoom?.energyDrinkUsed ?: false,
                carKeysCollected = syncFromRoom?.carKeysCollected ?: false,
                ifoodCollected = syncFromRoom?.ifoodCollected ?: false,
                arcadePlayed = syncFromRoom?.arcadePlayed ?: false,
                parentsBedCleibitosCount = syncFromRoom?.cleibitosLeft?.toInt()?.coerceIn(0, 4) ?: 4,
                isFlashlightOn = true,
                battery = 100f,
                stamina = 100f,
                hunger = 12f,
                thirst = 18f,
                waterDrunkCount = 0,
                sanity = when (targetDiff) {
                    Difficulty.BABY -> 100f
                    Difficulty.HARD -> 76f
                    else -> 84f
                },
                sanityMeds = 1,
                noiseLures = 1,
                hasNightVision = prev.hasNightVision,
                discoveredLoreTapes = prev.discoveredLoreTapes,
                coins = maxOf(6, prev.coins),
                npcs = initialNpcs,
                chatMessages = introMessages,
                enzoGuidanceText = if (cfg.nightNumber == 2) "RADIO ENZO: Siga pela Rua Escura para LESTE até a Casa dos Amigos ou volte pro seu Quarto!" else null,
                isMultiplayer = prev.isMultiplayer,
                isOnlineCloudMultiplayer = prev.isOnlineCloudMultiplayer,
                multiplayerCode = prev.multiplayerCode,
                isMultiplayerHost = prev.isMultiplayerHost,
                isMultiplayerConnected = prev.isMultiplayerConnected,
                localIpAddress = prev.localIpAddress,
                activeCloudUserId = prev.activeCloudUserId,
                activeCloudUserName = prev.activeCloudUserName,
                isGoogleAuthUser = prev.isGoogleAuthUser,
                roomMemberUids = prev.roomMemberUids,
                myRoomsHistory = prev.myRoomsHistory,
                coopPlayer = prev.coopPlayer,
                remotePlayers = prev.remotePlayers,
                ttsEnabled = prev.ttsEnabled,
                micSensitivityThreshold = prev.micSensitivityThreshold
            )
        }

        if (prev.isOnlineCloudMultiplayer && prev.multiplayerCode.isNotBlank()) {
            viewModelScope.launch {
                val cur = _uiState.value
                mpRepo.updateOwnPlayerState(
                    roomCode = cur.multiplayerCode,
                    displayName = currentUserName,
                    memberUids = cur.roomMemberUids,
                    state = cur,
                    lastAction = "Noite ${cfg.nightNumber}"
                )
            }
        }

        if (cfg.nightNumber == 2) {
            audioManager.speak("Noite dois. Meia noite. O Enzo está no rádio guiando você pela rua escura!", prev.ttsEnabled)
        } else if (cfg.nightNumber == 11) {
            audioManager.speak("Aviso dimensional! Você entrou no Acima da Realidade! Tudo está bugado e fora do lugar!", prev.ttsEnabled)
        } else if (cfg.blackoutStart) {
            audioManager.speak("Atenção! Apagão geral! Desça até o porão para religar o disjuntor!", prev.ttsEnabled)
        }

        startFrameAndPhysicsLoop()
        startFamilyAiLoop()
    }

    private fun createInitialFamilyNpcs(night: Int): List<NpcEntity> {
        return listOf(
            NpcEntity("mom", NpcType.MOM, 18.8f, 13.2f, 3.14f, 10.5f, 13.2f, speed = 1.6f, animPhase = 0f, currentRoom = Room.PARENTS_ROOM),
            NpcEntity("dad", NpcType.DAD, 17.5f, 13.5f, 3.14f, 18.8f, 17.5f, speed = 1.35f, animPhase = 1.2f, currentRoom = Room.PARENTS_ROOM),
            NpcEntity("grandpa", NpcType.GRANDPA, 10.5f, 13.2f, 0f, 10.5f, 8.4f, speed = 0.95f, animPhase = 2.4f, currentRoom = Room.LIVING_ROOM),
            NpcEntity("grandma", NpcType.GRANDMA, 11.2f, 2.4f, 1.57f, 11.2f, 2.4f, speed = 1.0f, animPhase = 3.1f, currentRoom = Room.SISTER_ROOM, speechBubble = "DORMINDO"),
            NpcEntity("sister", NpcType.SISTER, 9.2f, 2.2f, 0.5f, 10.5f, 2.5f, speed = 1.45f, animPhase = 4.0f, currentRoom = Room.SISTER_ROOM),
            NpcEntity("brother", NpcType.OLDER_BROTHER, 9.6f, 12.6f, -1.57f, 10.5f, 13.2f, speed = 1.4f, animPhase = 5.0f, currentRoom = Room.LIVING_ROOM),
            NpcEntity(
                "enzo",
                NpcType.LITTLE_BROTHER_ENZO,
                x = if (night == 2) 8.5f else 12.0f,
                y = if (night == 2) 21.0f else 8.4f,
                yaw = 0f,
                targetX = if (night == 2) 14.5f else 12.0f,
                targetY = if (night == 2) 21.0f else 8.4f,
                speed = 1.75f,
                animPhase = 0.7f,
                currentRoom = if (night == 2) Room.DARK_STREET else Room.HALLWAY,
                speechBubble = if (night == 2) "GUIA!" else "2+2=5?"
            )
        )
    }

    // --- 60 FPS MOVEMENT, STAMINA, CAMERA & HEARTBEAT ---
    fun setMoveInput(dx: Float, dy: Float) {
        moveInputX = dx
        moveInputY = dy
    }

    fun onLookDelta(yawDelta: Float, pitchDelta: Float) {
        if (_uiState.value.newBrotherActive &&
            (kotlin.math.abs(yawDelta) > 0.015f || kotlin.math.abs(pitchDelta) > 2.5f)
        ) {
            enzoLookMoved = true
        }
        _uiState.update { st ->
            if (st.isGameOver || st.hasWon) return@update st
            st.copy(
                playerYaw = st.playerYaw + yawDelta,
                playerPitch = (st.playerPitch + pitchDelta).coerceIn(-160f, 160f)
            )
        }
    }

    fun toggleSprint() {
        _uiState.update { it.copy(isSprinting = !it.isSprinting) }
    }

    private fun startFrameAndPhysicsLoop() {
        frameLoopJob?.cancel()
        frameLoopJob = viewModelScope.launch {
            var frameCount = 0
            var prevFrameMs = System.currentTimeMillis()
            while (isActive) {
                delay(16L)
                val nowFrameMs = System.currentTimeMillis()
                val realDt = ((nowFrameMs - prevFrameMs).coerceIn(1L, 80L)) / 1000f
                prevFrameMs = nowFrameMs

                val st = _uiState.value
                if (st.isGameOver || st.hasWon || !st.isGameStarted) continue
                frameCount++

                val dt = 0.016f
                var px = st.playerX
                var py = st.playerY
                var bobPhase = st.headBobPhase
                var bobX = 0f
                var bobY = 0f
                var stamina = st.stamina
                var sprinting = st.isSprinting
                var noise = (st.noiseLevel - 0.14f).coerceAtLeast(0f)

                val blockedByOverlay = st.isDowned || st.isHidingInCloset || st.isHidingUnderMyBed ||
                    st.isHidingUnderParentsBed || st.inFridgeGame ||
                    st.inSisterCandyGame || st.inRouterHackGame || st.inParentsDrawerGame ||
                    st.inCleibitoHuntGame || st.inHeartbeatGame || st.momCheckingPC ||
                    st.inChaseGame || st.inMicrowaveGame || st.inBreakerGame

                val hasMoveInput = kotlin.math.abs(moveInputX) > 0.07f || kotlin.math.abs(moveInputY) > 0.07f
                val moving = !blockedByOverlay && hasMoveInput

                // Enzo Freeze ("Estátua") Mechanic: appears every 60s; stay still for 2.0 real seconds or lose sanity!
                var enzoActive = st.newBrotherActive
                var enzoProg = st.enzoFreezeProgress
                var enzoStrikes = st.enzoMoveStrikes
                var enzoFlash = false
                var enzoCleared = false
                var enzoSanityPenalty = 0f
                var triggerEnzoSanityZero = false
                if (enzoActive) {
                    val movedDuringEnzo = hasMoveInput || enzoLookMoved || st.isSprinting || st.isJumping
                    enzoLookMoved = false
                    if (movedDuringEnzo) {
                        if (nowFrameMs - lastEnzoScreamAt > 950L) {
                            lastEnzoScreamAt = nowFrameMs
                            enzoStrikes++
                            enzoProg = maxOf(0f, enzoProg - 40f)
                            enzoFlash = true
                            noise = 100f
                            enzoSanityPenalty = 22f
                            audioManager.playEnzoScream()
                            if (enzoStrikes >= 3) {
                                enzoActive = false
                                enzoProg = 0f
                                enzoStrikes = 0
                                lastEnzoTriggerMs = nowFrameMs
                                enzoSanityPenalty = 28f
                            }
                            if (st.sanity - enzoSanityPenalty <= 0f && st.difficulty != Difficulty.BABY) {
                                triggerEnzoSanityZero = true
                            }
                        } else {
                            enzoFlash = st.enzoScreamFlash
                        }
                    } else {
                        enzoProg += 50f * realDt
                        if (enzoProg >= 100f) {
                            enzoActive = false
                            enzoProg = 0f
                            enzoStrikes = 0
                            enzoCleared = true
                            lastEnzoTriggerMs = nowFrameMs
                        }
                    }
                } else {
                    enzoLookMoved = false
                }

                if (moving) {
                    if (sprinting && stamina > 2f) {
                        stamina = (stamina - 0.35f).coerceAtLeast(0f)
                        if (stamina <= 2f) sprinting = false
                    } else {
                        sprinting = false
                        stamina = (stamina + 0.22f).coerceAtMost(100f)
                    }

                    val forward = -moveInputY
                    val strafe = moveInputX
                    val dirX = cos(st.playerYaw)
                    val dirY = sin(st.playerYaw)
                    val rightX = -dirY
                    val rightY = dirX

                    val baseSpeed = if (sprinting) 4.05f else 2.45f
                    val stepX = (dirX * forward + rightX * strafe) * baseSpeed * dt
                    val stepY = (dirY * forward + rightY * strafe) * baseSpeed * dt

                    if (WorldMap3D.isWalkable(px + stepX, py, st.isDoorClosed)) px += stepX
                    if (WorldMap3D.isWalkable(px, py + stepY, st.isDoorClosed)) py += stepY

                    bobPhase += if (sprinting) 0.25f else 0.15f
                    bobX = sin(bobPhase * 0.5f) * (if (sprinting) 9f else 5f)
                    bobY = kotlin.math.abs(cos(bobPhase)) * (if (sprinting) 11f else 6f)

                    if (sprinting) {
                        val noiseGain = if (st.hasSilentSneakers) 0.16f else 0.34f
                        noise = (noise + noiseGain).coerceAtMost(100f)
                    }
                } else {
                    stamina = (stamina + 0.32f).coerceAtMost(100f)
                }

                val targetFov = if (sprinting && moving) 0.74f else 0.66f
                val smoothFov = st.fovScale + (targetFov - st.fovScale) * 0.12f

                val currentRoom = WorldMap3D.getRoomAt(px, py)
                val nearbyProp = WorldMap3D.findNearestInteractable(px, py)

                // Secret Night 11 Discovery: Behind the Kitchen Fridge on Night 10!
                if (st.currentNight == 10 && !st.unlockedSecretNight11 && currentRoom == Room.KITCHEN && px in 19.6f..21.8f && py in 5.6f..6.9f) {
                    audioManager.playJumpscareAlarm()
                    addChatMessage("PORTAL SECRETO ATRÁS DA GELADEIRA! Você encontrou a passagem dimensional! A NOITE 11 foi desbloqueada no Menu e você foi transportado para ela!")
                    _uiState.update {
                        it.copy(
                            unlockedSecretNight11 = true,
                            highestUnlockedNight = maxOf(it.highestUnlockedNight, 11),
                            currentNight = 11
                        )
                    }
                    viewModelScope.launch {
                        delay(400L)
                        startGame()
                    }
                }

                val enteredBedroom = st.playerRoom != Room.BEDROOM && currentRoom == Room.BEDROOM
                var sleepParalyzed = st.isSleepParalyzed
                var paralysisSec = st.sleepParalysisSeconds

                if (enteredBedroom && st.currentNight >= 3 && !sleepParalyzed && (Random.nextFloat() < 0.45f || st.sanity < 70f)) {
                    sleepParalyzed = true
                    paralysisSec = 20
                    audioManager.playJumpscareAlarm()
                    addChatMessage("PARALISIA DO SONO! Ao voltar ao quarto (Noite ${st.currentNight}), seu corpo travou na cama por 20 segundos enquanto olhos com asas cercam você!")
                }

                if (sleepParalyzed) {
                    px = st.playerX
                    py = st.playerY
                }

                // Smooth 60 FPS NPC locomotion
                val updatedNpcs = st.npcs.map { npc ->
                    if (npc.type == NpcType.GRANDMA && !st.isGrandmaAwake) {
                        npc
                    } else {
                        val stepTarget = WorldMap3D.nextStepToward(npc.x, npc.y, npc.targetX, npc.targetY, st.isDoorClosed)
                        val dx = stepTarget.first - npc.x
                        val dy = stepTarget.second - npc.y
                        val d = hypot(dx, dy)
                        if (d > 0.08f) {
                            val actualSpeed = if (npc.isRunning) npc.speed * 1.55f else npc.speed
                            val moveDist = (actualSpeed * dt).coerceAtMost(d)
                            val nx = npc.x + (dx / d) * moveDist
                            val ny = npc.y + (dy / d) * moveDist
                            npc.copy(
                                x = nx,
                                y = ny,
                                yaw = atan2(dy, dx),
                                currentRoom = WorldMap3D.getRoomAt(nx, ny)
                            )
                        } else npc
                    }
                }

                var nearestHostileDist = 99f
                for (npc in updatedNpcs) {
                    if (npc.type.isHostile) {
                        val d = hypot(npc.x - px, npc.y - py)
                        if (d < nearestHostileDist) nearestHostileDist = d
                    }
                }
                val danger = ((7.5f - nearestHostileDist) / 6.0f).coerceIn(0f, 1f)
                val flicker = if (danger > 0.45f || st.battery < 18f || st.isBlackout || st.sanity < 55f) {
                    if ((frameCount % 7 == 0) || Random.nextFloat() < 0.08f) 0.22f + Random.nextFloat() * 0.45f
                    else 0.84f + Random.nextFloat() * 0.16f
                } else 1.0f

                // Heartbeat Rhythm Cursor
                var hbPos = st.heartbeatCursorPos
                var hbDir = st.heartbeatCursorMovingRight
                var hbBpm = st.heartbeatBpm
                var triggerHeartbeatGameOver = false
                if (st.inHeartbeatGame) {
                    val cursorSpeed = (0.75f + (hbBpm - 60f) * 0.008f) * dt
                    if (hbDir) {
                        hbPos += cursorSpeed
                        if (hbPos >= 1f) { hbPos = 1f; hbDir = false; hbBpm += 7f }
                    } else {
                        hbPos -= cursorSpeed
                        if (hbPos <= 0f) { hbPos = 0f; hbDir = true; hbBpm += 7f }
                    }
                    if (hbBpm >= 155f) triggerHeartbeatGameOver = true
                }

                // Microwave Heat Cursor
                var mwPos = st.microwaveHeatPos
                var mwDir = st.microwaveMovingRight
                if (st.inMicrowaveGame) {
                    val mwSpeed = 1.1f * dt
                    if (mwDir) {
                        mwPos += mwSpeed
                        if (mwPos >= 1f) { mwPos = 1f; mwDir = false }
                    } else {
                        mwPos -= mwSpeed
                        if (mwPos <= 0f) { mwPos = 0f; mwDir = true }
                    }
                }

                var coopState = st.coopPlayer
                var remoteList = st.remotePlayers
                if (st.isMultiplayer && !st.isOnlineCloudMultiplayer && st.isMultiplayerConnected) {
                    val cx = coopState.x + (px - coopState.x) * 0.015f
                    val cy = coopState.y + (py - coopState.y) * 0.015f
                    coopState = coopState.copy(
                        x = cx,
                        y = cy,
                        room = WorldMap3D.getRoomAt(cx, cy),
                        lastAction = "Seguindo você"
                    )
                    remoteList = listOf(coopState)
                }

                _uiState.update {
                    it.copy(
                        playerX = px,
                        playerY = py,
                        playerRoom = currentRoom,
                        nearbyProp = nearbyProp,
                        isSleepParalyzed = sleepParalyzed,
                        sleepParalysisSeconds = paralysisSec,
                        headBobPhase = bobPhase,
                        cameraBobbingX = bobX,
                        cameraBobbingY = bobY,
                        fovScale = smoothFov,
                        stamina = stamina,
                        isSprinting = sprinting,
                        noiseLevel = noise,
                        npcs = if (enzoFlash) {
                            updatedNpcs.map { npc ->
                                if (npc.type == NpcType.MOM || npc.type == NpcType.DAD) {
                                    npc.copy(targetX = px, targetY = py, isRunning = true, speechBubble = "ENZO GRITOU!")
                                } else npc
                            }
                        } else updatedNpcs,
                        dangerLevel = danger,
                        lightFlickerIntensity = flicker,
                        newBrotherActive = enzoActive,
                        enzoFreezeProgress = enzoProg,
                        enzoMoveStrikes = enzoStrikes,
                        enzoScreamFlash = enzoFlash,
                        enzoExpelledCount = if (enzoCleared) it.enzoExpelledCount + 1 else it.enzoExpelledCount,
                        coins = if (enzoCleared) it.coins + 3 else it.coins,
                        sanity = when {
                            enzoSanityPenalty > 0f -> maxOf(0f, it.sanity - enzoSanityPenalty)
                            enzoCleared -> minOf(100f, it.sanity + 8f)
                            else -> it.sanity
                        },
                        isGrandmaAwake = if (enzoFlash) true else it.isGrandmaAwake,
                        heartbeatCursorPos = hbPos,
                        heartbeatCursorMovingRight = hbDir,
                        heartbeatBpm = hbBpm,
                        microwaveHeatPos = mwPos,
                        microwaveMovingRight = mwDir,
                        coopPlayer = coopState,
                        remotePlayers = remoteList
                    )
                }

                if (enzoFlash) {
                    addChatMessage("ENZO GRITOU (-${enzoSanityPenalty.toInt()}% Sanidade)!! VOCÊ SE MEXEU!")
                }
                if (enzoCleared) {
                    audioManager.speak("Ué, sumiu? Dois mais dois é cinco!", st.ttsEnabled)
                    addChatMessage("Ficou parado por 2s! Enzo sumiu (+3 Moedas, +8% Sanidade).")
                }
                if (triggerEnzoSanityZero) {
                    triggerGameOver("Terror Psicológico", "SE MEXEU COM O ENZO E SUA SANIDADE ZEROU! Os gritos dominaram sua mente!")
                }
                if (triggerHeartbeatGameOver) {
                    triggerGameOver("Mãe", "SEU CORAÇÃO DISPAROU DEBAIXO DA CAMA! A Mãe ouviu e lançou o CHINELO VOADOR 3D!")
                }

                val nightWinMsg = NightObjectivesHelper.checkInstantObjectiveVictory(_uiState.value)
                if (nightWinMsg != null) {
                    winGame(nightWinMsg)
                }

                val now = System.currentTimeMillis()
                if (st.isOnlineCloudMultiplayer && st.multiplayerCode.isNotBlank() && now - lastCloudSyncTime > 260L) {
                    lastCloudSyncTime = now
                    val latest = _uiState.value
                    val actionStr = when {
                        latest.isDowned -> "CAÍDO (${latest.downedTimerSeconds}s)"
                        latest.isHidingInCloset || latest.isHidingUnderMyBed || latest.isHidingUnderParentsBed -> "Escondido"
                        latest.isSprinting -> "Correndo em ${currentRoom.title}"
                        else -> currentRoom.title
                    }
                    viewModelScope.launch {
                        mpRepo.updateOwnPlayerState(
                            roomCode = latest.multiplayerCode,
                            displayName = currentUserName,
                            memberUids = latest.roomMemberUids,
                            state = latest,
                            lastAction = actionStr
                        )
                    }
                } else if (st.isMultiplayer && !st.isOnlineCloudMultiplayer && st.isMultiplayerConnected && now - lastLanSyncTime > 120L) {
                    lastLanSyncTime = now
                    lanManager.sendStateUpdate(
                        scope = viewModelScope,
                        x = px,
                        y = py,
                        yaw = st.playerYaw,
                        room = currentRoom,
                        isHiding = st.isHidingInCloset || st.isHidingUnderMyBed || st.isHidingUnderParentsBed,
                        isAlive = !st.isGameOver,
                        doorClosed = st.isDoorClosed,
                        fridgeRaided = st.fridgeRaided
                    )
                }
            }
        }
    }

    private fun startFamilyAiLoop() {
        aiLogicJob?.cancel()
        aiLogicJob = viewModelScope.launch {
            while (isActive) {
                delay(1150L)
                processSurvivalTick()
            }
        }
    }

    private fun processSurvivalTick() {
        val st = _uiState.value
        if (st.isGameOver || st.hasWon || !st.isGameStarted) return

        if (st.isSleepParalyzed) {
            val nextSec = st.sleepParalysisSeconds - 1
            if (nextSec <= 0) {
                _uiState.update {
                    it.copy(
                        isSleepParalyzed = false,
                        sleepParalysisSeconds = 0,
                        sanity = minOf(100f, it.sanity + 10f)
                    )
                }
                addChatMessage("Você conseguiu quebrar a paralisia do sono e recuperar o controle do seu corpo (+10% Sanidade).")
            } else {
                _uiState.update { it.copy(sleepParalysisSeconds = nextSec) }
            }
            return
        }

        if (st.inChaseGame) {
            processChaseTick(st)
            return
        }

        val cfg = NightObjectivesHelper.configFor(st.currentNight)
        val newTime = st.timeMinutes + 1
        val targetEndTime = if (st.difficulty == Difficulty.HARD) cfg.endMinutes + 40 else cfg.endMinutes

        if (newTime >= targetEndTime) {
            if (st.currentNight == 1) {
                if (st.fridgeRaided) {
                    winGame("06:00 AM! NOITE 1 CONCLUÍDA! Você assaltou a geladeira e sobreviveu ao chinelo da Mãe!")
                } else {
                    triggerGameOver("Fome", "Deu 06:00 AM e você não assaltou a geladeira! Morreu de fome no quarto!")
                }
            } else {
                val winMsg = NightObjectivesHelper.checkInstantObjectiveVictory(st)
                if (winMsg != null) {
                    winGame(winMsg)
                } else {
                    triggerGameOver("Tempo Esgotado", "Amanheceu e os objetivos da Noite ${st.currentNight} não foram concluídos!")
                }
            }
            return
        }

        // Downed co-op countdown
        if (st.isDowned) {
            val nextDowned = st.downedTimerSeconds - 1
            if (nextDowned <= 0) {
                stopAllLoops()
                audioManager.playJumpscareAlarm()
                _uiState.update {
                    it.copy(
                        isDowned = false,
                        isGameOver = true,
                        isGameStarted = false,
                        jumpscareEntity = "Mãe",
                        gameMessage = "Ninguém conseguiu te resgatar a tempo! CHINELADA FINAL!"
                    )
                }
                syncSharedHouseToCloud("lost", "Squad derrotado na Noite ${st.currentNight}.")
            } else {
                _uiState.update { it.copy(downedTimerSeconds = nextDowned) }
            }
            return
        }

        // Local Bot Coop occasional autonomous help!
        if (st.isMultiplayer && !st.isOnlineCloudMultiplayer && st.isMultiplayerConnected && st.timeMinutes % 14 == 0 && st.battery < 40f) {
            _uiState.update { it.copy(battery = minOf(100f, it.battery + 15f), coopHelpBanner = "Gustavo (Bot) compartilhou +15% Bateria!") }
            addChatMessage("COOP BOT: Gustavo enviou +15% Bateria para você!")
        }

        var newBattery = st.battery
        if (st.isPhoneOn) newBattery -= 0.22f
        if (st.isDoorClosed) newBattery -= 0.34f
        if (st.isFlashlightOn) newBattery -= 0.17f
        if (st.isNightVisionActive && st.hasNightVision) newBattery -= 0.08f
        if (st.isLightOn && st.playerRoom == Room.BEDROOM) newBattery -= 0.10f

        if (newBattery <= 0f) {
            triggerGameOver("Sem Energia", "A bateria acabou 100%! Tudo apagou e a MÃE TE PEGOU COM O CHINELO 3D!")
            return
        }

        var newHunger = st.hunger + if (st.difficulty == Difficulty.BABY) 0.12f else 0.56f
        if (newHunger >= 100f && st.difficulty != Difficulty.BABY) {
            triggerGameOver("Fome", "Sua fome chegou a 100%! Você desmaiou na madrugada!")
            return
        }

        // Thirst ("Sede") drain — must drink water at the Kitchen Sink!
        val thirstGain = when {
            st.difficulty == Difficulty.BABY -> 0.10f
            st.isSprinting -> 0.85f
            else -> 0.58f
        }
        val newThirst = (st.thirst + thirstGain).coerceIn(0f, 100f)
        if (newThirst >= 100f && st.difficulty != Difficulty.BABY) {
            triggerGameOver("Terror Psicológico", "SUA SEDE CHEGOU A 100%! Faltou beber água na Pia da Cozinha!")
            return
        }

        // Psychological Horror: Sanity Drain & Recovery (active at 3:00 AM!)
        var newSanity = st.sanity
        val inDarkness = !st.isLightOn && !st.isFlashlightOn && !st.isNightVisionActive && st.playerRoom != Room.FRIENDS_HOUSE
        val allyNear = st.isMultiplayer && st.remotePlayers.any { it.isAlive && !it.isDowned && it.room == st.playerRoom }
        if (st.difficulty != Difficulty.BABY) {
            newSanity -= 0.24f // Opressão constante das 3 da manhã
            if (inDarkness) newSanity -= 0.72f
            if (st.isBlackout) newSanity -= 0.42f
            if (st.dangerLevel > 0.35f) newSanity -= 0.65f
            if (st.phoneRinging) newSanity -= 0.38f
            if (st.radioHaunting) newSanity -= 0.34f
            if (newThirst > 70f) newSanity -= 0.28f
        }
        if (allyNear) newSanity += 0.45f
        if (st.playerRoom == Room.FRIENDS_HOUSE) {
            newSanity += 0.35f
        }
        newSanity = newSanity.coerceIn(0f, 100f)

        if (newSanity <= 0f && st.difficulty != Difficulty.BABY) {
            triggerGameOver("Terror Psicológico", "SUA SANIDADE ZEROU! As alucinações da madrugada dominaram sua mente!")
            return
        }

        if (st.momCheckingPC) {
            if (st.momCheckTimer > 0) {
                _uiState.update { it.copy(momCheckTimer = it.momCheckTimer - 1) }
            } else if (st.momCheckPhase == 1) {
                triggerGameOver("Mãe", "Você demorou para responder a Mãe! CHINELADA VOADORA!")
                return
            } else if (st.momCheckPhase == 2) {
                if (!st.isChromeOpen) {
                    triggerGameOver("Mãe", "A Mãe olhou seu PC e não viu aba de estudo! CHINELADA FATAL!")
                    return
                } else {
                    _uiState.update { it.copy(momCheckingPC = false, momCheckPhase = 0, isChromeOpen = false, momCheckSurvived = true) }
                    addChatMessage("Irmão: Ufa! Ela viu a aba de biologia e voltou pra sala!")
                }
            }
            return
        }

        var grandmaAwake = st.isGrandmaAwake
        if (!grandmaAwake && st.noiseLevel >= 72f) {
            grandmaAwake = true
            addChatMessage("ALERTA: VOVÓ ACORDOU COM O BARULHO e está atraindo a casa inteira!")
        }

        val nowRealMs = System.currentTimeMillis()
        val canTriggerEnzo = !st.newBrotherActive && !st.isHidingInCloset &&
            !st.isHidingUnderMyBed && !st.isHidingUnderParentsBed &&
            !st.momCheckingPC && !st.inChaseGame && !st.inFridgeGame &&
            !st.inMicrowaveGame && !st.inBreakerGame && !st.inRouterHackGame &&
            !st.inParentsDrawerGame && !st.inCleibitoHuntGame && !st.inSisterCandyGame &&
            st.difficulty != Difficulty.BABY
        if (canTriggerEnzo && nowRealMs - lastEnzoTriggerMs >= 60_000L) {
            triggerNewBrotherScare()
        }

        val aggro = when (st.difficulty) {
            Difficulty.BABY -> 0.5f
            Difficulty.EASY -> 0.78f
            Difficulty.SURVIVOR -> 1.0f
            Difficulty.HARD -> 1.45f
        } * cfg.aggroMultiplier
        val loudAlert = st.noiseLevel > 50f || st.isFireAlarmActive || grandmaAwake
        val playerHidden = st.isHidingInCloset || st.isHidingUnderMyBed || st.isHidingUnderParentsBed

        var newDadWarning = st.dadWarningTime
        var triggerSister = false
        var triggerBrother = st.brotherEncounter
        var brotherTimer = st.brotherDemandTimer
        var newCandies = st.candies
        var enzoGuide = st.enzoGuidanceText

        val nextNpcs = st.npcs.map { npc ->
            val distToPlayer = hypot(npc.x - st.playerX, npc.y - st.playerY)
            val seesPlayer = !playerHidden && st.difficulty != Difficulty.BABY && distToPlayer < 5.6f &&
                WorldMap3D.hasLineOfSight(npc.x, npc.y, st.playerX, st.playerY, st.isDoorClosed)

            when (npc.type) {
                NpcType.MOM -> {
                    val chaseTarget = when {
                        st.isFireAlarmActive -> WorldMap3D.getRoomCenter(Room.LIVING_ROOM)
                        seesPlayer -> st.playerX to st.playerY
                        loudAlert && st.difficulty != Difficulty.BABY -> st.playerX to st.playerY
                        Random.nextFloat() < 0.25f * aggro -> {
                            val patrol = listOf(Room.HALLWAY, Room.KITCHEN, Room.LIVING_ROOM, Room.BEDROOM, Room.PARENTS_ROOM, Room.GARAGE, Room.BASEMENT).random()
                            if (patrol == Room.BEDROOM && st.isDoorClosed) WorldMap3D.getRoomCenter(Room.HALLWAY)
                            else WorldMap3D.getRoomCenter(patrol)
                        }
                        else -> npc.targetX to npc.targetY
                    }
                    npc.copy(
                        targetX = chaseTarget.first,
                        targetY = chaseTarget.second,
                        isRunning = seesPlayer || loudAlert || st.difficulty == Difficulty.HARD,
                        speed = 1.48f * aggro,
                        speechBubble = when {
                            seesPlayer -> "TE VI! VEM CÁ!"
                            loudAlert -> "CADE VOCE?!"
                            else -> "PATRULHA"
                        }
                    )
                }
                NpcType.DAD -> {
                    val target = when {
                        st.tvDistracted -> WorldMap3D.getRoomCenter(Room.LIVING_ROOM)
                        seesPlayer && !st.tvDistracted -> st.playerX to st.playerY
                        st.isPhoneOn && st.playerRoom == Room.BEDROOM && Random.nextFloat() < 0.35f -> WorldMap3D.getRoomCenter(Room.BEDROOM)
                        Random.nextFloat() < 0.22f -> WorldMap3D.getRoomCenter(listOf(Room.PARENTS_ROOM, Room.GARAGE, Room.HALLWAY, Room.LIVING_ROOM).random())
                        else -> npc.targetX to npc.targetY
                    }
                    npc.copy(
                        targetX = target.first,
                        targetY = target.second,
                        isRunning = seesPlayer,
                        speed = 1.25f * aggro,
                        speechBubble = if (seesPlayer) "OLHA ELE ALI!" else "INSPEÇÃO"
                    )
                }
                NpcType.GRANDPA -> {
                    val target = when {
                        st.tvDistracted -> WorldMap3D.getRoomCenter(Room.LIVING_ROOM)
                        seesPlayer -> st.playerX to st.playerY
                        Random.nextFloat() < 0.18f -> WorldMap3D.getRoomCenter(listOf(Room.LIVING_ROOM, Room.HALLWAY, Room.KITCHEN).random())
                        else -> npc.targetX to npc.targetY
                    }
                    npc.copy(
                        targetX = target.first,
                        targetY = target.second,
                        speed = 0.9f * aggro,
                        speechBubble = if (seesPlayer) "EI!!" else "VOVÔ"
                    )
                }
                NpcType.GRANDMA -> {
                    if (!grandmaAwake) npc.copy(speechBubble = "DORMINDO")
                    else {
                        val target = if (Random.nextFloat() < 0.3f) st.playerX to st.playerY else npc.targetX to npc.targetY
                        npc.copy(targetX = target.first, targetY = target.second, isRunning = true, speed = 1.35f, speechBubble = "ACORDEI!")
                    }
                }
                NpcType.SISTER -> {
                    val target = if (Random.nextFloat() < 0.2f) WorldMap3D.getRoomCenter(listOf(Room.SISTER_ROOM, Room.HALLWAY, Room.KITCHEN).random())
                    else npc.targetX to npc.targetY
                    npc.copy(targetX = target.first, targetY = target.second)
                }
                NpcType.OLDER_BROTHER -> {
                    val target = if (Random.nextFloat() < 0.22f) WorldMap3D.getRoomCenter(listOf(Room.LIVING_ROOM, Room.HALLWAY, Room.BEDROOM).random())
                    else npc.targetX to npc.targetY
                    npc.copy(targetX = target.first, targetY = target.second, speechBubble = st.brotherAiMessage ?: "MANO")
                }
                NpcType.LITTLE_BROTHER_ENZO -> {
                    if (st.currentNight == 2) {
                        npc.copy(targetX = (st.playerX - 1.2f).coerceIn(1.5f, 25f), targetY = st.playerY, speed = 2.1f, speechBubble = "GUIA!")
                    } else {
                        val target = if (Random.nextFloat() < 0.28f) WorldMap3D.getRoomCenter(listOf(Room.HALLWAY, Room.LIVING_ROOM, Room.KITCHEN, Room.BEDROOM).random())
                        else npc.targetX to npc.targetY
                        npc.copy(targetX = target.first, targetY = target.second, speechBubble = "2+2=5")
                    }
                }
                else -> npc
            }
        }

        // Physical Contact Only ("só morre se encostar — não é viu = morreu")
        for (npc in nextNpcs) {
            val dist = hypot(npc.x - st.playerX, npc.y - st.playerY)
            when (npc.type) {
                NpcType.MOM -> {
                    if (dist < 0.62f) {
                        if (st.difficulty == Difficulty.BABY) {
                            newHunger = maxOf(0f, newHunger - 25f)
                            addChatMessage("Modo Bebê: A Mãe te deu um chocolate!")
                        } else if (!playerHidden) {
                            if (st.playerRoom == Room.BEDROOM && st.isPhoneOn && !st.momCheckingPC) {
                                _uiState.update { it.copy(momCheckingPC = true, momCheckPhase = 1, momCheckTimer = 5, npcs = nextNpcs) }
                                return
                            } else {
                                triggerGameOver("Mãe", "A MÃE ENCOSTOU EM VOCÊ! CHINELO VOADOR 3D!")
                                return
                            }
                        }
                    }
                }
                NpcType.DAD -> {
                    if (dist < 0.62f) {
                        if (st.difficulty == Difficulty.BABY) {
                            newBattery = minOf(100f, newBattery + 25f)
                        } else if (!playerHidden) {
                            if (st.playerRoom == Room.BEDROOM && st.isPhoneOn) {
                                newDadWarning++
                                if (newDadWarning >= 2) {
                                    triggerGameOver("Pai", "O Pai encostou em você com o PC ligado!")
                                    return
                                } else {
                                    addChatMessage("Pai: DESLIGA ESSE MONITOR AGORA! Último aviso!")
                                }
                            } else if (!st.tvDistracted) {
                                triggerGameOver("Pai", "O Pai te alcançou e encostou em você no corredor!")
                                return
                            }
                        }
                    }
                }
                NpcType.GRANDPA -> {
                    if (dist < 0.60f && st.difficulty != Difficulty.BABY && !playerHidden && !st.tvDistracted) {
                        triggerGameOver("Vovô", "O Vovô encostou em você com a bengala 3D!")
                        return
                    }
                }
                NpcType.GRANDMA -> {
                    if (dist < 0.90f && grandmaAwake && st.difficulty != Difficulty.BABY) {
                        newBattery = minOf(100f, newBattery + 30f)
                        newCandies++
                        grandmaAwake = false
                        addChatMessage("Vovó: Toma um docinho e carrega o celular escondido! (+1 Bala, +30% Bateria)")
                    }
                }
                NpcType.SISTER -> {
                    if (dist < 0.78f && st.difficulty != Difficulty.BABY && !playerHidden && st.playerRoom != Room.BEDROOM && !st.sisterEncounter) {
                        triggerSister = true
                    }
                }
                NpcType.OLDER_BROTHER -> {
                    if (dist < 0.85f && st.difficulty != Difficulty.BABY && !playerHidden && st.playerRoom != Room.BEDROOM && !st.brotherEncounter && Random.nextFloat() < 0.35f) {
                        triggerBrother = true
                        brotherTimer = 0
                    }
                }
                else -> {}
            }
        }

        if (st.brotherEncounter) {
            brotherTimer++
            if (brotherTimer >= 8) {
                triggerGameOver("Mãe", "Você não deu o controle do PS5 pro seu irmão! Ele chamou a Mãe!")
                return
            }
        }

        if (st.currentNight == 2 && newTime % 4 == 0) {
            val mom = nextNpcs.firstOrNull { it.type == NpcType.MOM }
            val dad = nextNpcs.firstOrNull { it.type == NpcType.DAD }
            enzoGuide = "ENZO GUIA: Mãe em ${mom?.currentRoom?.title ?: "?"} | Pai em ${dad?.currentRoom?.title ?: "?"} | Casa Amigos: Viela Leste (x=24) -> Norte!"
        }

        // Psychological Haunting Events: Landline Phone, Old Radio, Phantom Knock & Hallucination Watcher
        var nextPhoneRinging = st.phoneRinging
        var nextPhoneTimer = st.phoneRingTimer
        var nextRadioHaunting = st.radioHaunting
        var nextPhantomActive = st.phantomWatcherActive
        var nextPhantomX = st.phantomWatcherX
        var nextPhantomY = st.phantomWatcherY
        var nextWhisper = if (st.glitchTick % 4 == 0) null else st.phantomWhisperText
        var nextHauntCount = st.hauntingEventCount
        var triggerPsychFlash = st.showPsychVideoFlash
        var usedPsychOnce = st.psychVideoUsedOnce
        var updatedNpcsPostHaunt = nextNpcs

        if (nextPhoneRinging) {
            nextPhoneTimer--
            if (nextPhoneTimer % 3 == 0) audioManager.playPhoneRing()
            if (nextPhoneTimer <= 0) {
                nextPhoneRinging = false
                nextPhoneTimer = 0
                grandmaAwake = true
                newSanity = (newSanity - 14f).coerceAtLeast(0f)
                val lr = WorldMap3D.getRoomCenter(Room.LIVING_ROOM)
                updatedNpcsPostHaunt = nextNpcs.map {
                    if (it.type == NpcType.MOM) it.copy(targetX = lr.first, targetY = lr.second, isRunning = true, speechBubble = "TELEFONE?!")
                    else it
                }
                addChatMessage("TELEFONE DA SALA TOCOU DEMAIS! Vovó acordou e a Mãe está indo verificar!")
            }
        } else if (st.difficulty != Difficulty.BABY && Random.nextFloat() < 0.04f) {
            nextPhoneRinging = true
            nextPhoneTimer = 22
            nextHauntCount++
            audioManager.playPhoneRing()
            addChatMessage("03:?? AM — O Telefone Fixo na Sala começou a tocar sozinho! Atenda rápido!")
        }

        if (!nextRadioHaunting && st.difficulty != Difficulty.BABY && Random.nextFloat() < 0.045f) {
            nextRadioHaunting = true
            nextHauntCount++
            audioManager.playRadioStatic()
            addChatMessage("RÁDIO DA SALA LIGOU SOZINHO! Estática das 03h drenando sua Sanidade!")
        } else if (nextRadioHaunting && st.glitchTick % 5 == 0) {
            audioManager.playRadioStatic()
        }

        if (nextPhantomActive) {
            val phantomDist = hypot(nextPhantomX - st.playerX, nextPhantomY - st.playerY)
            if (phantomDist < 1.8f || Random.nextFloat() < 0.16f) {
                nextPhantomActive = false
                nextWhisper = "SUMIU NA ESCURIDÃO..."
                audioManager.playSanityWhisperCue()
            }
        } else if (newSanity < 92f && Random.nextFloat() < 0.08f) {
            val aheadX = st.playerX + cos(st.playerYaw) * 3.8f
            val aheadY = st.playerY + sin(st.playerYaw) * 3.8f
            if (WorldMap3D.isWalkable(aheadX, aheadY, st.isDoorClosed)) {
                nextPhantomActive = true
                nextPhantomX = aheadX
                nextPhantomY = aheadY
                nextHauntCount++
                nextWhisper = listOf("ELES ESTÃO OLHANDO", "NÃO SE MEXA", "VOCÊ OUVIU O CHINELO?", "BEBA ÁGUA NA PIA").random()
                audioManager.playPhantomKnock()
            }
        } else if (newSanity < 75f && Random.nextFloat() < 0.05f) {
            nextWhisper = listOf("TOC... TOC... TOC...", "TEM ALGUÉM NA PORTA", "03:00 AM PARA SEMPRE").random()
            audioManager.playPhantomKnock()
        }

        if (newSanity < 24f && st.difficulty != Difficulty.BABY && !usedPsychOnce && !st.isPhoneOn) {
            usedPsychOnce = true
            triggerPsychFlash = true
            nextHauntCount++
            audioManager.playJumpscareAlarm()
        }

        _uiState.update {
            it.copy(
                timeMinutes = newTime,
                battery = newBattery,
                hunger = newHunger,
                thirst = newThirst,
                sanity = newSanity,
                isGrandmaAwake = grandmaAwake,
                dadWarningTime = newDadWarning,
                candies = newCandies,
                npcs = updatedNpcsPostHaunt,
                sisterEncounter = if (triggerSister) true else it.sisterEncounter,
                brotherEncounter = triggerBrother,
                brotherDemandTimer = brotherTimer,
                brotherFoodCooldown = maxOf(0, it.brotherFoodCooldown - 1),
                brotherRadarCooldown = maxOf(0, it.brotherRadarCooldown - 1),
                cameraLureCooldown = maxOf(0, it.cameraLureCooldown - 1),
                distractCooldown = maxOf(0, it.distractCooldown - 1),
                coopDistractCooldown = maxOf(0, it.coopDistractCooldown - 1),
                mirrorScareCooldown = maxOf(0, it.mirrorScareCooldown - 1),
                medsCabinetCooldown = maxOf(0, it.medsCabinetCooldown - 1),
                phoneRinging = nextPhoneRinging,
                phoneRingTimer = nextPhoneTimer,
                radioHaunting = nextRadioHaunting,
                phantomWatcherActive = nextPhantomActive,
                phantomWatcherX = nextPhantomX,
                phantomWatcherY = nextPhantomY,
                phantomWhisperText = nextWhisper,
                hauntingEventCount = nextHauntCount,
                showPsychVideoFlash = triggerPsychFlash,
                psychVideoUsedOnce = usedPsychOnce,
                enzoGuidanceText = enzoGuide,
                glitchTick = it.glitchTick + 1
            )
        }
    }

    private fun processChaseTick(st: GameState) {
        var nextMobDist = st.chaseFamilyDistance
        var nextObs = st.chaseObstacleX
        var warning = st.chaseWarning

        val speed = when (st.difficulty) {
            Difficulty.BABY -> 0.8f
            Difficulty.EASY -> 2.0f
            Difficulty.SURVIVOR -> 3.4f
            Difficulty.HARD -> 5.2f
        }
        nextMobDist -= speed

        if (nextObs >= 0f) {
            nextObs -= 17f
            if (nextObs < 0f) {
                if (!st.isJumping) {
                    nextMobDist -= 8f
                    warning = "TROPEÇOU NO TRONCO! Pule agora!"
                } else {
                    warning = "PARKOUR PERFEITO! Desviou!"
                }
                nextObs = -1f
            }
        } else if (Random.nextFloat() < 0.35f) {
            nextObs = 100f
            warning = "TRONCO À FRENTE! PULE!"
        }

        if (nextMobDist <= 0f) {
            _uiState.update { it.copy(inChaseGame = false) }
            triggerGameOver("Mãe", "A família inteira te alcançou no gramado! CHINELADA FINAL!")
            return
        }

        _uiState.update { it.copy(chaseFamilyDistance = nextMobDist, chaseObstacleX = nextObs, chaseWarning = warning) }
    }

    // --- 20 PROP INTERACTIONS ---
    fun interactWithNearbyProp() {
        val st = _uiState.value
        val prop = st.nearbyProp ?: return
        when (prop.type) {
            PropType.CLOSET -> toggleCloset()
            PropType.PC_MONITOR -> turnPhoneOn()
            PropType.BED_PLAYER -> toggleMyBedHiding()
            PropType.ESCAPE_WINDOW -> tryEscape()
            PropType.LIGHT_SWITCH -> toggleLight()
            PropType.DOOR_BEDROOM -> toggleDoor()
            PropType.FRIDGE -> if (!st.fridgeRaided) startFridgeGame(false)
            PropType.FRIENDS_FRIDGE -> if (!st.friendsFridgeRaided) startFridgeGame(true)
            PropType.MICROWAVE -> startMicrowaveGame()
            PropType.CANDY_JAR -> startSisterCandyGame()
            PropType.FIRE_ALARM -> if (!st.isFireAlarmActive) triggerFireAlarm()
            PropType.ROUTER -> startRouterHackGame()
            PropType.SMART_TV -> activateSmartTvDistraction()
            PropType.PARENTS_DRAWER -> startParentsDrawerGame()
            PropType.PARENTS_BED -> if (st.parentsBedCleibitosCount > 0) startCleibitoHunt() else toggleParentsBedHiding()
            PropType.POWER_BREAKER -> startBreakerGame()
            PropType.ENERGY_STASH -> grabEnergyDrink()
            PropType.CAR_KEYS -> collectCarKeys()
            PropType.DELIVERY_BOX -> collectIfoodBox()
            PropType.ARCADE_CONSOLE -> playArcadeConsole()
            PropType.HAUNTED_MIRROR -> inspectHauntedMirror()
            PropType.LANDLINE_PHONE -> answerLandlinePhone()
            PropType.TAPE_RECORDER -> playTapeRecorder()
            PropType.MEDICINE_CABINET -> openMedicineCabinet()
            PropType.KITCHEN_SINK -> drinkFromKitchenSink()
            PropType.OLD_RADIO -> tuneOrMuteRadio()
            PropType.CURSED_PAINTING -> inspectCursedPainting()
            PropType.STREET_SIGN -> addChatMessage("PLACA DE RUA: ${st.userRealStreetName ?: "Rua da Meia-Noite"} (${st.userRealNeighborhood ?: "Bairro Silencioso"}).")
            PropType.STREET_LAMP -> addChatMessage("POSTE DE LUZ: A luz amarela de vapor de sódio ilumina a neblina da rua.")
            PropType.BAKERY_CORNER -> addChatMessage("PADARIA DA ESQUINA: O cheiro de pão quente contrasta com o ar gélido da madrugada.")
            PropType.BUS_STOP -> addChatMessage("PONTO DE ÔNIBUS: Nenhum ônibus passa a esta hora da madrugada. Apenas sombras.")
            PropType.CORNER_STORE -> addChatMessage("MERCADO DA ESQUINA: As portas de aço estão abaixadas e trancadas por dentro.")
        }
    }

    fun toggleLight() {
        _uiState.update { it.copy(isLightOn = !it.isLightOn) }
        syncSharedHouseToCloud()
    }
    fun toggleFlashlight() = _uiState.update { it.copy(isFlashlightOn = !it.isFlashlightOn) }
    fun toggleNightVision() {
        val st = _uiState.value
        if (!st.hasNightVision) return
        _uiState.update { it.copy(isNightVisionActive = !it.isNightVisionActive) }
    }
    fun takeSanityMeds() {
        val st = _uiState.value
        if (st.sanityMeds <= 0) return
        audioManager.playHeartbeatThump()
        _uiState.update {
            it.copy(
                sanityMeds = it.sanityMeds - 1,
                sanity = minOf(100f, it.sanity + 40f),
                phantomWatcherActive = false,
                phantomWhisperText = null
            )
        }
        addChatMessage("CALMANTE: Mente estabilizada (+40% Sanidade).")
    }
    fun throwFirecrackerLure() {
        val st = _uiState.value
        if (st.noiseLures <= 0) return
        val farRoom = listOf(Room.KITCHEN, Room.GARAGE, Room.DARK_STREET, Room.BASEMENT)
            .filter { it != st.playerRoom }
            .random()
        val dest = WorldMap3D.getRoomCenter(farRoom)
        audioManager.playFirecrackerLure()
        _uiState.update { cur ->
            cur.copy(
                noiseLures = cur.noiseLures - 1,
                npcs = cur.npcs.map {
                    if (it.type == NpcType.MOM || it.type == NpcType.DAD || it.type == NpcType.GRANDPA) {
                        it.copy(targetX = dest.first, targetY = dest.second, isRunning = true, speechBubble = "BOMBINHA?!")
                    } else it
                }
            )
        }
        addChatMessage("BOMBINHA ARREMESSADA em ${farRoom.title}! A família inteira foi pra lá!")
    }
    fun dismissPsychVideoFlash() {
        _uiState.update { it.copy(showPsychVideoFlash = false, sanity = maxOf(it.sanity, 38f), phantomWatcherActive = false) }
    }
    fun closeLoreTape() = _uiState.update { it.copy(activeLoreTape = null) }

    private fun inspectHauntedMirror() {
        val st = _uiState.value
        if (st.mirrorScareCooldown > 0) {
            addChatMessage("ESPELHO: Apenas reflexos trêmulos no vidro gelado...")
            return
        }
        if (Random.nextFloat() < 0.48f && st.difficulty != Difficulty.BABY) {
            audioManager.playJumpscareAlarm()
            _uiState.update {
                it.copy(
                    mirrorScareCooldown = 25,
                    sanity = maxOf(10f, it.sanity - 22f),
                    phantomWhisperText = "O QUE HÁ NO ESPELHO?!",
                    showPsychVideoFlash = !it.psychVideoUsedOnce,
                    psychVideoUsedOnce = true
                )
            }
            addChatMessage("ESPELHO ASSOMBRADO: Uma figura apareceu atrás de você no reflexo!")
        } else {
            val nextTape = ANALOG_LORE_TAPES.firstOrNull { !st.discoveredLoreTapes.contains(it.id) }
            val newDiscovered = if (nextTape != null) st.discoveredLoreTapes + nextTape.id else st.discoveredLoreTapes
            _uiState.update {
                it.copy(
                    mirrorScareCooldown = 20,
                    coins = it.coins + 3,
                    sanity = minOf(100f, it.sanity + 15f),
                    discoveredLoreTapes = newDiscovered,
                    activeLoreTape = nextTape
                )
            }
            addChatMessage("ESPELHO: Você manteve a calma, achou +3 Moedas e uma pista VHS!")
        }
    }

    private fun answerLandlinePhone() {
        val st = _uiState.value
        if (st.phoneRinging) {
            _uiState.update {
                it.copy(
                    phoneRinging = false,
                    phoneRingTimer = 0,
                    sanity = minOf(100f, it.sanity + 18f),
                    coins = it.coins + 3,
                    phantomWhisperText = "CHAMADA SILENCIADA"
                )
            }
            audioManager.playHeartbeatThump()
            addChatMessage("TELEFONE: Você tirou o fio da tomada a tempo! (+18% Sanidade, +3 Moedas)")
        } else {
            audioManager.playSanityWhisperCue()
            _uiState.update { it.copy(phantomWhisperText = "APENAS ESTÁTICA NA LINHA...") }
            addChatMessage("TELEFONE FIXO: Só chiado analógico vindo do porão...")
        }
    }

    private fun playTapeRecorder() {
        val st = _uiState.value
        val nextTape = ANALOG_LORE_TAPES.firstOrNull { !st.discoveredLoreTapes.contains(it.id) }
            ?: ANALOG_LORE_TAPES.random()
        val updatedList = if (st.discoveredLoreTapes.contains(nextTape.id)) st.discoveredLoreTapes else st.discoveredLoreTapes + nextTape.id
        audioManager.playSanityWhisperCue()
        _uiState.update {
            it.copy(
                discoveredLoreTapes = updatedList,
                activeLoreTape = nextTape,
                coins = it.coins + 2
            )
        }
        addChatMessage("FITA ANALÓGICA #${nextTape.id} reproduzida no gravador do porão!")
    }

    private fun openMedicineCabinet() {
        val st = _uiState.value
        if (st.medsCabinetCooldown > 0) {
            addChatMessage("ARMÁRIO DE CALMANTES: Aguarde recarga (${st.medsCabinetCooldown}s).")
            return
        }
        _uiState.update {
            it.copy(
                medsCabinetCooldown = 35,
                sanity = minOf(100f, it.sanity + 35f),
                sanityMeds = it.sanityMeds + 1,
                coins = it.coins + 1
            )
        }
        audioManager.playHeartbeatThump()
        addChatMessage("ARMÁRIO MÉDICO: +35% Sanidade e +1 Calmante Tarja Preta!")
    }

    private fun drinkFromKitchenSink() {
        audioManager.playWaterTapDrink()
        _uiState.update {
            it.copy(
                thirst = 0f,
                waterDrunkCount = it.waterDrunkCount + 1,
                stamina = minOf(100f, it.stamina + 20f),
                sanity = minOf(100f, it.sanity + 10f),
                noiseLevel = minOf(100f, it.noiseLevel + 14f),
                coins = it.coins + 1
            )
        }
        addChatMessage("PIA DA COZINHA: Você bebeu água gelada! Sede zerada (0%), +20% Stamina e +10% Sanidade!")
    }

    private fun tuneOrMuteRadio() {
        val st = _uiState.value
        audioManager.playHeartbeatThump()
        if (st.radioHaunting) {
            _uiState.update {
                it.copy(
                    radioHaunting = false,
                    sanity = minOf(100f, it.sanity + 14f),
                    coins = it.coins + 2,
                    phantomWhisperText = "RÁDIO DESLIGADO"
                )
            }
            addChatMessage("RÁDIO 03H: Você desligou a transmissão assombrada! (+14% Sanidade, +2 Moedas)")
        } else {
            audioManager.playRadioStatic()
            _uiState.update { it.copy(phantomWhisperText = "ESTÁTICA: ...03:00 AM...") }
            addChatMessage("RÁDIO: Só ruído estático na frequência AM...")
        }
    }

    private fun inspectCursedPainting() {
        audioManager.playSanityWhisperCue()
        _uiState.update {
            it.copy(
                sanity = maxOf(15f, it.sanity - 8f),
                coins = it.coins + 2,
                phantomWhisperText = "OS OLHOS DO QUADRO PISCARAM"
            )
        }
        addChatMessage("QUADRO DOS OLHOS: Os olhos pintados se mexeram! (-8% Sanidade, +2 Moedas)")
    }

    fun toggleDoor() {
        _uiState.update { it.copy(isDoorClosed = !it.isDoorClosed) }
        syncSharedHouseToCloud()
    }
    fun turnPhoneOn() = _uiState.update { it.copy(isPhoneOn = true, unreadMessages = 0) }
    fun turnPhoneOff() = _uiState.update { it.copy(isPhoneOn = false) }
    fun changeCamera(room: Room) = _uiState.update { it.copy(cameraLookingAt = room) }
    fun toggleCloset() = _uiState.update { it.copy(isHidingInCloset = !it.isHidingInCloset) }

    fun triggerCameraLure(room: Room) {
        val st = _uiState.value
        if (st.cameraLureCooldown > 0) return
        val center = WorldMap3D.getRoomCenter(room)
        _uiState.update { cur ->
            cur.copy(
                cameraLureCooldown = 18,
                battery = maxOf(0f, cur.battery - 4f),
                npcs = cur.npcs.map {
                    if (it.type == NpcType.MOM || it.type == NpcType.DAD) {
                        it.copy(targetX = center.first, targetY = center.second, isRunning = true, speechBubble = "SOM NA CAM!")
                    } else it
                }
            )
        }
        audioManager.playGlitchBeep()
        addChatMessage("CAM LURE: Tocando áudio falso na ${room.title}! Mãe e Pai foram investigar!")
    }

    fun buyShopItem(itemId: String) {
        val item = SHOP_ITEMS.firstOrNull { it.id == itemId } ?: return
        val st = _uiState.value
        if (st.coins < item.costCoins) return
        when (item.id) {
            "battery_pack" -> _uiState.update { it.copy(coins = it.coins - item.costCoins, battery = minOf(100f, it.battery + 45f)) }
            "silent_sneakers" -> {
                if (st.hasSilentSneakers) return
                _uiState.update { it.copy(coins = it.coins - item.costCoins, hasSilentSneakers = true) }
            }
            "extra_candy" -> _uiState.update { it.copy(coins = it.coins - item.costCoins, candies = it.candies + 3) }
            "sanity_pills" -> _uiState.update { it.copy(coins = it.coins - item.costCoins, sanityMeds = it.sanityMeds + 1, sanity = minOf(100f, it.sanity + 25f)) }
            "night_vision" -> {
                if (st.hasNightVision) return
                _uiState.update { it.copy(coins = it.coins - item.costCoins, hasNightVision = true, isNightVisionActive = true) }
            }
            "firecracker_lure" -> _uiState.update { it.copy(coins = it.coins - item.costCoins, noiseLures = it.noiseLures + 2) }
        }
        addChatMessage("LOJA: Comprou ${item.name}!")
    }

    private fun activateSmartTvDistraction() {
        val st = _uiState.value
        val lr = WorldMap3D.getRoomCenter(Room.LIVING_ROOM)
        val restoreSanity = if (st.sanity < 75f) 15f else 0f
        audioManager.playRadioStatic()
        _uiState.update { cur ->
            cur.copy(
                tvDistracted = true,
                coins = cur.coins + 2,
                sanity = minOf(100f, cur.sanity + restoreSanity),
                npcs = cur.npcs.map {
                    if (it.type == NpcType.DAD || it.type == NpcType.GRANDPA) it.copy(targetX = lr.first, targetY = lr.second, speechBubble = "DESENHO?")
                    else it
                }
            )
        }
        syncSharedHouseToCloud()
        if (restoreSanity > 0f) {
            addChatMessage("SMART TV: Assistir à estática e desenhos na Sala acalmou sua mente alucinada (+15% Sanidade, +2 Moedas).")
        } else {
            addChatMessage("SMART TV: Desenho no volume máximo na Sala! Pai e Vovô foram assistir! (+2 Moedas)")
        }
    }

    private fun grabEnergyDrink() {
        _uiState.update {
            it.copy(
                energyDrinkUsed = true,
                stamina = 100f,
                battery = minOf(100f, it.battery + 15f),
                coins = it.coins + 2
            )
        }
        syncSharedHouseToCloud()
        addChatMessage("ENERGÉTICO DO BANHEIRO: Stamina restaurada para 100% e +2 Moedas!")
    }

    private fun collectCarKeys() {
        if (_uiState.value.carKeysCollected) return
        _uiState.update { it.copy(carKeysCollected = true, coins = it.coins + 4) }
        syncSharedHouseToCloud()
        addChatMessage("CHAVES COLETADAS NA GARAGEM! (+4 Moedas)")
    }

    private fun collectIfoodBox() {
        if (_uiState.value.ifoodCollected) return
        _uiState.update { it.copy(ifoodCollected = true, hunger = maxOf(0f, it.hunger - 45f), coins = it.coins + 5) }
        syncSharedHouseToCloud()
        addChatMessage("CAIXA DO IFOOD RESGATADA NA RUA ESCURA! Volte em segurança ao seu Quarto! (+5 Moedas)")
    }

    private fun playArcadeConsole() {
        _uiState.update { it.copy(arcadePlayed = true, coins = it.coins + 10) }
        syncSharedHouseToCloud()
        addChatMessage("ARCADE DOS AMIGOS LIGADO! Festa liberada!")
    }

    fun triggerDistraction() {
        val st = _uiState.value
        if (st.distractCooldown > 0) return
        val decoyRooms = listOf(Room.GARAGE, Room.DARK_STREET, Room.BASEMENT, Room.BACKYARD)
            .filter { it != st.playerRoom && it != Room.KITCHEN }
        val decoyRoom = decoyRooms.randomOrNull() ?: Room.DARK_STREET
        val dest = WorldMap3D.getRoomCenter(decoyRoom)
        audioManager.playDistractWhistle()
        _uiState.update { cur ->
            cur.copy(
                distractCooldown = 12,
                npcs = cur.npcs.map {
                    if (it.type == NpcType.MOM || it.type == NpcType.DAD || it.type == NpcType.GRANDPA) {
                        it.copy(targetX = dest.first, targetY = dest.second, isRunning = true, speechBubble = "DISTRACAO!")
                    } else it
                }
            )
        }
        addChatMessage("DISTRAÇÃO! Você jogou uma moeda em ${decoyRoom.title} — caminho livre para a Cozinha!")
    }

    fun makeLoudNoise() {
        _uiState.update { it.copy(noiseLevel = 100f, isGrandmaAwake = true) }
        audioManager.playGlitchBeep()
        addChatMessage("BARULHO ALTO! Você acordou a Vovó e atraiu a Mãe!")
    }

    // --- MICROWAVE MINIGAME ---
    fun startMicrowaveGame() {
        _uiState.update { it.copy(inMicrowaveGame = true, microwaveHeatPos = 0.1f, microwaveMovingRight = true) }
    }

    fun stopMicrowave() {
        val st = _uiState.value
        if (!st.inMicrowaveGame) return
        if (st.microwaveHeatPos in 0.36f..0.64f) {
            _uiState.update {
                it.copy(
                    inMicrowaveGame = false,
                    microwaveUsed = true,
                    hunger = maxOf(0f, it.hunger - 45f),
                    coins = it.coins + 3
                )
            }
            syncSharedHouseToCloud()
            addChatMessage("MICRO-ONDAS: Parou no segundo exato antes do BIP! (-45% Fome, +3 Moedas)")
        } else {
            _uiState.update { it.copy(inMicrowaveGame = false, noiseLevel = 88f, isGrandmaAwake = true) }
            audioManager.playGlitchBeep()
            addChatMessage("BIP!! BIP!! O micro-ondas apitou alto na Cozinha!")
        }
    }

    fun cancelMicrowaveGame() = _uiState.update { it.copy(inMicrowaveGame = false) }

    // --- POWER BREAKER MINIGAME ---
    fun startBreakerGame() {
        _uiState.update { it.copy(inBreakerGame = true, breakerSwitches = listOf(true, false, true, false)) }
    }

    fun flipBreakerSwitch(index: Int) {
        val st = _uiState.value
        if (!st.inBreakerGame || index !in 0..3) return
        val next = st.breakerSwitches.toMutableList()
        next[index] = !next[index]
        if (index + 1 < 4) next[index + 1] = !next[index + 1]
        if (next.all { it }) {
            _uiState.update {
                it.copy(
                    inBreakerGame = false,
                    breakerSwitches = next,
                    isBlackout = false,
                    breakerFixed = true,
                    isLightOn = true,
                    coins = it.coins + 4
                )
            }
            syncSharedHouseToCloud()
            addChatMessage("DISJUNTOR RELIGADO! As luzes da casa voltaram! (+4 Moedas)")
        } else {
            _uiState.update { it.copy(breakerSwitches = next) }
        }
    }

    fun cancelBreakerGame() = _uiState.update { it.copy(inBreakerGame = false) }

    // --- FRIDGE RAID MINIGAME ---
    fun startFridgeGame(isFriends: Boolean) {
        _uiState.update {
            it.copy(inFridgeGame = true, activeFridgeIsFriends = isFriends, fridgeProgress = 0f, fridgeNoise = 0f, selectedFridgeItem = null)
        }
        miniGameJob?.cancel()
        miniGameJob = viewModelScope.launch {
            while (_uiState.value.inFridgeGame && !_uiState.value.isGameOver) {
                delay(240L)
                _uiState.update { it.copy(fridgeNoise = maxOf(0f, it.fridgeNoise - 3.5f)) }
            }
        }
    }

    fun selectFridgeItem(item: FridgeItem) = _uiState.update { it.copy(selectedFridgeItem = item, fridgeProgress = 0f) }

    fun tapFridgeItem() {
        val st = _uiState.value
        val item = st.selectedFridgeItem ?: return
        if (!st.inFridgeGame) return

        val nextNoise = st.fridgeNoise + item.noisePerTap
        if (nextNoise >= 100f) {
            _uiState.update { it.copy(inFridgeGame = false) }
            triggerGameOver("Mãe", "MUITO BARULHO NA GELADEIRA pegando ${item.name}! MÃE COM CHINELO VOADOR!")
            return
        }

        val step = 100f / item.tapsRequired.toFloat()
        val nextProg = st.fridgeProgress + step
        if (nextProg >= 100f) {
            miniGameJob?.cancel()
            val isFriends = st.activeFridgeIsFriends
            val thirstDelta = when (item.id) {
                "guarana", "milkshake" -> -16f
                else -> 6f
            }
            _uiState.update {
                it.copy(
                    inFridgeGame = false,
                    fridgeProgress = 100f,
                    fridgeNoise = nextNoise,
                    noiseLevel = maxOf(it.noiseLevel, nextNoise * 0.6f),
                    hunger = maxOf(0f, it.hunger - item.hungerRestore),
                    thirst = (it.thirst + thirstDelta).coerceIn(0f, 100f),
                    fridgeRaided = if (!isFriends) true else it.fridgeRaided,
                    friendsFridgeRaided = if (isFriends) true else it.friendsFridgeRaided,
                    coins = it.coins + 3
                )
            }
            syncSharedHouseToCloud()
            addChatMessage("Você devorou ${item.name} silenciosamente! (+3 Moedas)")
        } else {
            _uiState.update { it.copy(fridgeProgress = nextProg, fridgeNoise = nextNoise) }
        }
    }

    fun cancelFridgeGame() {
        miniGameJob?.cancel()
        _uiState.update { it.copy(inFridgeGame = false) }
    }

    // --- UNDER-BED HEARTBEAT RHYTHM MINIGAME ---
    fun toggleMyBedHiding() {
        val nextHiding = !_uiState.value.isHidingUnderMyBed
        _uiState.update {
            it.copy(
                isHidingUnderMyBed = nextHiding,
                inHeartbeatGame = nextHiding,
                heartbeatBpm = if (nextHiding) 92f else 80f,
                heartbeatRoundsWon = 0,
                heartbeatCursorPos = 0.1f,
                heartbeatTargetStart = 0.35f + Random.nextFloat() * 0.25f
            )
        }
    }

    fun tapHeartbeat() {
        val st = _uiState.value
        if (!st.inHeartbeatGame) return
        val pos = st.heartbeatCursorPos
        val zoneEnd = st.heartbeatTargetStart + st.heartbeatTargetWidth
        if (pos in (st.heartbeatTargetStart - 0.04f)..(zoneEnd + 0.04f)) {
            audioManager.playHeartbeatThump()
            val nextBpm = (st.heartbeatBpm - 14f).coerceAtLeast(45f)
            val nextWins = st.heartbeatRoundsWon + 1
            if (nextBpm <= 52f || nextWins >= 4) {
                _uiState.update { it.copy(inHeartbeatGame = false, heartbeatBpm = 62f, heartbeatRoundsWon = nextWins) }
                addChatMessage("Batimentos estabilizados! Você está invisível debaixo da cama!")
            } else {
                _uiState.update { it.copy(heartbeatBpm = nextBpm, heartbeatRoundsWon = nextWins, heartbeatTargetStart = 0.15f + Random.nextFloat() * 0.55f) }
            }
        } else {
            audioManager.playGlitchBeep()
            val nextBpm = st.heartbeatBpm + 16f
            if (nextBpm >= 155f) {
                triggerGameOver("Mãe", "ERROU O RITMO CARDÍACO DEBAIXO DA CAMA! A Mãe ouviu e lançou o CHINELO VOADOR!")
            } else {
                _uiState.update { it.copy(heartbeatBpm = nextBpm) }
            }
        }
    }

    // --- ENZO ("MONSTRO DA INTELIGÊNCIA" — ESTÁTUA 2s A CADA 60s) ---
    fun triggerNewBrotherScare() {
        val st = _uiState.value
        if (st.newBrotherActive || st.isGameOver || !st.isGameStarted) return
        val nowMs = System.currentTimeMillis()
        enzoLookMoved = false
        lastEnzoScreamAt = nowMs
        lastEnzoTriggerMs = nowMs
        _uiState.update {
            it.copy(
                newBrotherActive = true,
                enzoFreezeProgress = 0f,
                enzoMoveStrikes = 0,
                enzoScreamFlash = false
            )
        }
        audioManager.playGlitchBeep()
        addChatMessage("ENZO APARECEU! FIQUE PARADO POR 2 SEGUNDOS OU PERDE SANIDADE!")
    }

    // --- OTHER ENCOUNTERS & MINIGAMES ---
    fun lieToMom() {
        if (_uiState.value.momCheckPhase == 1) {
            if (Random.nextFloat() < 0.45f || _uiState.value.currentNight >= 2) {
                _uiState.update { it.copy(momCheckPhase = 2, momCheckTimer = 4) }
            } else {
                _uiState.update { it.copy(momCheckingPC = false, momCheckPhase = 0, momCheckSurvived = true) }
                addChatMessage("Irmão: Boa! A mãe acreditou na sua desculpa!")
            }
        }
    }

    fun altTabToChrome() {
        if (_uiState.value.momCheckPhase == 2) _uiState.update { it.copy(isChromeOpen = true) }
    }

    fun giveCandyToSister() {
        _uiState.update { st ->
            val updated = st.npcs.map {
                if (it.type == NpcType.SISTER) {
                    val c = WorldMap3D.getRoomCenter(Room.SISTER_ROOM)
                    it.copy(x = c.first, y = c.second, targetX = c.first, targetY = c.second)
                } else it
            }
            st.copy(candies = maxOf(0, st.candies - 1), sisterEncounter = false, npcs = updated)
        }
        addChatMessage("Você deu 1 bala para sua irmã e ela voltou pro quarto!")
    }

    fun ignoreSister() = triggerGameOver("Mãe", "Você ignorou sua irmã! Ela chamou a MÃE COM CHINELO!")

    fun givePS5ToBrother() {
        _uiState.update { st ->
            val updated = st.npcs.map {
                if (it.type == NpcType.OLDER_BROTHER) {
                    val c = WorldMap3D.getRoomCenter(Room.LIVING_ROOM)
                    it.copy(x = c.first, y = c.second, targetX = c.first, targetY = c.second)
                } else it
            }
            st.copy(brotherEncounter = false, brotherDemandTimer = 0, npcs = updated, coins = st.coins + 2)
        }
    }

    fun brotherFetchFood() {
        val st = _uiState.value
        if (st.brotherFoodCooldown > 0) return
        _uiState.update { it.copy(hunger = maxOf(0f, it.hunger - 55f), brotherFoodCooldown = 20) }
        addChatMessage("Irmão: Trouxe um lanche escondido pra você! (-55% Fome)")
    }

    fun brotherRadarHelp() {
        val st = _uiState.value
        if (st.brotherRadarCooldown > 0) return
        val info = st.npcs.filter { it.type != NpcType.COOP_FRIEND }.joinToString(" | ") { "${it.type.displayName}: ${it.currentRoom.title}" }
        _uiState.update { it.copy(brotherRadarCooldown = 22) }
        addChatMessage("RADAR IA: $info")
    }

    fun fetchBrotherAiMessage() {
        val st = _uiState.value
        if (st.brotherAiMessage != null || brotherAiJob?.isActive == true) return
        brotherAiJob = viewModelScope.launch {
            val fallback = listOf(
                "Mano, fecha a porta que eu ouvi o chinelo cantar!",
                "Tá moscando no corredor por quê? Vai na geladeira!",
                "Se o Enzo brotar, só mete o dedo na tela!"
            ).random()
            val apiKey = BuildConfig.GEMINI_API_KEY
            if (apiKey.isBlank()) {
                _uiState.update { it.copy(brotherAiMessage = fallback) }
                return@launch
            }
            try {
                val prompt = "Você é o irmão mais velho gamer em um jogo de terror engraçado brasileiro às 3 da manhã. Diga uma dica curta com gíria gamer (máx 12 palavras)."
                val req = GenerateContentRequest(contents = listOf(Content(parts = listOf(Part(text = prompt)))))
                val res = RetrofitClient.service.generateContent(apiKey, req)
                val reply = res.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: fallback
                _uiState.update { it.copy(brotherAiMessage = reply) }
            } catch (_: Exception) {
                _uiState.update { it.copy(brotherAiMessage = fallback) }
            }
        }
    }

    fun triggerFireAlarm() {
        _uiState.update { st ->
            val lr = WorldMap3D.getRoomCenter(Room.LIVING_ROOM)
            st.copy(
                isFireAlarmActive = true,
                isGrandmaAwake = true,
                npcs = st.npcs.map {
                    if (it.type == NpcType.MOM || it.type == NpcType.DAD || it.type == NpcType.GRANDPA || it.type == NpcType.GRANDMA) {
                        it.copy(targetX = lr.first, targetY = lr.second, isRunning = true)
                    } else it
                }
            )
        }
        addChatMessage("ALARME DE INCÊNDIO! A família inteira correu para a Sala!")
    }

    fun startSisterCandyGame() {
        _uiState.update { it.copy(inSisterCandyGame = true, sisterCandyBalance = 50f, sisterCandyProgress = 0f) }
        miniGameJob?.cancel()
        miniGameJob = viewModelScope.launch {
            while (_uiState.value.inSisterCandyGame && !_uiState.value.isGameOver) {
                delay(550L)
                var wonCandy = false
                _uiState.update { st ->
                    val drift = if (Random.nextFloat() < 0.5f) -11f else 11f
                    val nextBal = st.sisterCandyBalance + drift + (Random.nextFloat() - 0.5f) * 8f
                    val nextProg = st.sisterCandyProgress + 10f
                    if (nextBal <= 0f || nextBal >= 100f) {
                        return@update st.copy(inSisterCandyGame = false, noiseLevel = minOf(100f, st.noiseLevel + 45f), sisterEncounter = true)
                    }
                    if (nextProg >= 100f) {
                        wonCandy = true
                        return@update st.copy(
                            inSisterCandyGame = false,
                            candies = st.candies + 4,
                            candiesCollectedTotal = st.candiesCollectedTotal + 4,
                            sisterCandyProgress = 100f,
                            coins = st.coins + 2
                        )
                    }
                    st.copy(sisterCandyBalance = nextBal, sisterCandyProgress = nextProg)
                }
                if (wonCandy) addChatMessage("Você roubou +4 balas sem derrubar o pote!")
            }
        }
    }

    fun tapSisterCandyBalance(adj: Float) = _uiState.update {
        if (it.inSisterCandyGame) it.copy(sisterCandyBalance = (it.sisterCandyBalance + adj).coerceIn(1f, 99f)) else it
    }

    fun cancelSisterCandyGame() {
        miniGameJob?.cancel()
        _uiState.update { it.copy(inSisterCandyGame = false) }
    }

    fun startRouterHackGame() {
        val seq = List(4) { Random.nextInt(4) }
        _uiState.update { it.copy(inRouterHackGame = true, routerTargetSequence = seq, routerUserSequence = emptyList(), routerBlinkIndex = -1) }
        viewModelScope.launch {
            for (btn in seq) {
                delay(650L)
                _uiState.update { it.copy(routerBlinkIndex = btn) }
                delay(500L)
                _uiState.update { it.copy(routerBlinkIndex = -1) }
            }
        }
    }

    fun clickRouterButton(idx: Int) {
        val st = _uiState.value
        if (!st.inRouterHackGame) return
        val nextSeq = st.routerUserSequence + idx
        if (st.routerTargetSequence.getOrNull(nextSeq.size - 1) == idx) {
            if (nextSeq.size == st.routerTargetSequence.size) {
                val pr = WorldMap3D.getRoomCenter(Room.PARENTS_ROOM)
                _uiState.update { cur ->
                    cur.copy(
                        inRouterHackGame = false,
                        routerHacked = true,
                        routerUserSequence = emptyList(),
                        battery = minOf(100f, cur.battery + 40f),
                        coins = cur.coins + 3,
                        npcs = cur.npcs.map { if (it.type == NpcType.MOM) it.copy(x = pr.first, y = pr.second, targetX = pr.first, targetY = pr.second) else it }
                    )
                }
                addChatMessage("HACK COMPLETO! +40% Bateria e a Mãe voltou pro Quarto dos Pais!")
                syncSharedHouseToCloud()
            } else {
                _uiState.update { it.copy(routerUserSequence = nextSeq) }
            }
        } else {
            _uiState.update { it.copy(inRouterHackGame = false, routerUserSequence = emptyList(), noiseLevel = minOf(100f, it.noiseLevel + 35f)) }
            addChatMessage("ERROU O HACK! O roteador apitou alto!")
        }
    }

    fun cancelRouterHackGame() = _uiState.update { it.copy(inRouterHackGame = false) }

    fun startParentsDrawerGame() = _uiState.update { it.copy(inParentsDrawerGame = true, parentsDrawerProgress = 0f, parentsSleepDepth = 100f) }

    fun slideParentsDrawer(velocity: Float) {
        var gameOver = false
        var won = false
        _uiState.update { st ->
            if (!st.inParentsDrawerGame) return@update st
            val penalty = if (velocity > 8f) (velocity - 8f) * 2.4f else 0f
            val nextSleep = (st.parentsSleepDepth - penalty - 2f).coerceAtLeast(0f)
            val nextProg = (st.parentsDrawerProgress + velocity).coerceAtMost(100f)
            if (nextSleep <= 0f) { gameOver = true; return@update st.copy(inParentsDrawerGame = false) }
            if (nextProg >= 100f) {
                won = true
                return@update st.copy(inParentsDrawerGame = false, drawerLooted = true, parentsDrawerProgress = 100f, battery = minOf(100f, st.battery + 50f), coins = st.coins + 3)
            }
            st.copy(parentsDrawerProgress = nextProg, parentsSleepDepth = nextSleep)
        }
        if (won) {
            syncSharedHouseToCloud()
            addChatMessage("Achou pilhas extras na gaveta! (+50% Bateria, +3 Moedas)")
        }
        if (gameOver) triggerGameOver("Mãe", "Barulho na gaveta acordou os Pais! CHINELO DUPLO!")
    }

    fun cancelParentsDrawerGame() = _uiState.update { it.copy(inParentsDrawerGame = false) }

    fun startCleibitoHunt() = _uiState.update { it.copy(inCleibitoHuntGame = true, parentsSleepDepth = 100f) }

    fun tapCleibito(index: Int) {
        var gameOver = false
        var cleared = false
        _uiState.update { st ->
            if (!st.inCleibitoHuntGame) return@update st
            val updated = when (index) {
                1 -> st.copy(parentsBedCleibito1Removed = true)
                2 -> st.copy(parentsBedCleibito2Removed = true)
                3 -> st.copy(parentsBedCleibito3Removed = true)
                4 -> st.copy(parentsBedCleibito4Removed = true)
                else -> st
            }
            val removed = listOf(updated.parentsBedCleibito1Removed, updated.parentsBedCleibito2Removed, updated.parentsBedCleibito3Removed, updated.parentsBedCleibito4Removed).count { it }
            val nextSleep = (st.parentsSleepDepth - 18f).coerceAtLeast(0f)
            if (nextSleep <= 0f) { gameOver = true; return@update st.copy(inCleibitoHuntGame = false) }
            val left = 4 - removed
            if (left == 0) cleared = true
            updated.copy(inCleibitoHuntGame = left > 0, parentsBedCleibitosCount = left, cleibitoHuntProgress = removed, parentsSleepDepth = nextSleep)
        }
        if (cleared) {
            syncSharedHouseToCloud()
            addChatMessage("Todos os 4 Cleibitos removidos!")
        }
        if (gameOver) triggerGameOver("Mãe", "Os Cleibitos chacoalharam demais e acordaram os Pais!")
    }

    fun cancelCleibitoHunt() = _uiState.update { it.copy(inCleibitoHuntGame = false) }
    fun toggleParentsBedHiding() = _uiState.update { it.copy(isHidingUnderParentsBed = !it.isHidingUnderParentsBed) }

    fun tryEscape() = _uiState.update { it.copy(showEscapeScreen = true) }
    fun cancelEscape() = _uiState.update { it.copy(showEscapeScreen = false) }
    fun confirmEscape() = _uiState.update {
        it.copy(showEscapeScreen = false, inChaseGame = true, chaseDistance = 0f, chaseFamilyDistance = 24f, chaseObstacleX = -1f, chaseWarning = "PULOU A JANELA! CORRA!")
    }

    fun jumpGtaStyle() {
        val st = _uiState.value
        if (st.isJumping || st.isGameOver || !st.isGameStarted) return
        val quote = listOf("+1 RESPECT", "PARKOUR 3D!", "GROVE STREET!", "SUPER PULO!").random()
        viewModelScope.launch {
            _uiState.update { it.copy(isJumping = true, jumpFeedbackText = quote) }
            for (i in 1..8) {
                delay(38L)
                val f = i / 8f
                _uiState.update { it.copy(jumpHeightOffset = 48f * (1f - (2f * f - 1f) * (2f * f - 1f))) }
            }
            val cur = _uiState.value
            if (cur.inChaseGame && cur.chaseObstacleX in 25f..75f) {
                _uiState.update { it.copy(chaseFamilyDistance = minOf(100f, cur.chaseFamilyDistance + 12f), chaseObstacleX = -1f, chaseWarning = "PULO PERFEITO!") }
            }
            _uiState.update { it.copy(isJumping = false, jumpHeightOffset = 0f, jumpFeedbackText = null) }
        }
    }

    fun advanceChaseRunner() {
        val st = _uiState.value
        if (!st.inChaseGame || st.isGameOver || st.hasWon) return
        val gain = if (st.difficulty == Difficulty.EASY || st.difficulty == Difficulty.BABY) 7f else 5f
        val nextDist = st.chaseDistance + gain
        _uiState.update { it.copy(chaseDistance = nextDist) }
        if (nextDist >= 100f) {
            winGame("FUGA PELA JANELA CONCLUÍDA! Você escapou pelos fundos até a Casa dos Amigos!")
        }
    }

    fun swipeTiktok(forward: Boolean) {
        val st = _uiState.value
        if (st.isGameOver || !st.isPhoneOn) return
        val nextIdx = if (forward) (st.activeTiktokIndex + 1) % 8 else (st.activeTiktokIndex + 7) % 8
        _uiState.update { it.copy(activeTiktokIndex = nextIdx, battery = maxOf(0f, it.battery - 1.1f), noiseLevel = minOf(100f, it.noiseLevel + 10f)) }
    }

    fun markMessagesRead() = _uiState.update { it.copy(unreadMessages = 0) }

    private fun addChatMessage(msg: String) {
        _uiState.update { st ->
            st.copy(
                chatMessages = (st.chatMessages + msg).takeLast(12),
                unreadMessages = if (st.isPhoneOn) 0 else st.unreadMessages + 1
            )
        }
    }

    private fun winGame(message: String) {
        stopAllLoops()
        _uiState.update {
            it.copy(
                hasWon = true,
                isGameStarted = false,
                inChaseGame = false,
                isDowned = false,
                gameMessage = message
            )
        }
        syncSharedHouseToCloud("won", message)
    }

    private fun triggerGameOver(entity: String, reason: String) {
        val st = _uiState.value
        if (st.difficulty == Difficulty.BABY) {
            addChatMessage("MODO BEBÊ: $entity apareceu, mas você está protegido!")
            return
        }
        if (st.difficulty == Difficulty.EASY && !st.hasEasyShieldUsed && !st.inChaseGame) {
            _uiState.update {
                it.copy(
                    hasEasyShieldUsed = true,
                    npcs = createInitialFamilyNpcs(it.currentNight),
                    momCheckingPC = false,
                    inHeartbeatGame = false,
                    isGrandmaAwake = false
                )
            }
            addChatMessage("SEGUNDA CHANCE: Seu irmão distraiu a família e salvou você!")
            return
        }
        // In Real Multiplayer, enter Downed Rescue state if at least 1 teammate is alive & standing!
        val hasStandingTeammate = st.isMultiplayer && st.isMultiplayerConnected &&
            st.remotePlayers.any { it.isAlive && !it.isDowned }
        if (hasStandingTeammate && !st.isDowned && !st.inChaseGame) {
            _uiState.update {
                it.copy(
                    isDowned = true,
                    downedTimerSeconds = 30,
                    momCheckingPC = false,
                    inHeartbeatGame = false,
                    inFridgeGame = false,
                    inMicrowaveGame = false,
                    inBreakerGame = false,
                    inRouterHackGame = false,
                    inParentsDrawerGame = false,
                    inCleibitoHuntGame = false,
                    newBrotherActive = false,
                    sisterEncounter = false,
                    brotherEncounter = false
                )
            }
            sendSosHelpPing()
            audioManager.playGlitchBeep()
            return
        }

        stopAllLoops()
        audioManager.playJumpscareAlarm()
        _uiState.update { it.copy(isGameOver = true, isGameStarted = false, isDowned = false, jumpscareEntity = entity, gameMessage = reason) }
        if (st.isOnlineCloudMultiplayer && st.multiplayerCode.isNotBlank()) {
            viewModelScope.launch {
                val cur = _uiState.value
                mpRepo.updateOwnPlayerState(cur.multiplayerCode, currentUserName, cur.roomMemberUids, cur, "Derrotado")
            }
        }
    }
}
