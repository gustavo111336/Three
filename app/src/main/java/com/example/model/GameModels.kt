package com.example.model

import androidx.compose.ui.graphics.Color

enum class Difficulty(val title: String, val subtitle: String) {
    BABY("Modo Bebê", "NPCs não atacam! Explore os 12 cômodos em 3D e complete missões livremente."),
    EASY("Fácil", "Segunda chance ativada e patrulha mais lenta."),
    SURVIVOR("Sobrevivente", "Experiência clássica de terror psicológico e sobrevivência."),
    HARD("Pesadelo", "IA implacável, bateria crítica e perseguição intensa.")
}

enum class Room(val title: String, val camCode: String, val accentColor: Color) {
    BEDROOM("Meu Quarto", "CAM 01", Color(0xFF6366F1)),
    HALLWAY("Corredor Central", "CAM 02", Color(0xFF64748B)),
    BATHROOM("Banheiro", "CAM 03", Color(0xFF06B6D4)),
    KITCHEN("Cozinha", "CAM 04", Color(0xFF14B8A6)),
    SISTER_ROOM("Quarto da Irmã", "CAM 05", Color(0xFFEC4899)),
    LIVING_ROOM("Sala de Estar", "CAM 06", Color(0xFF475569)),
    PARENTS_ROOM("Quarto dos Pais", "CAM 07", Color(0xFF8B5CF6)),
    BASEMENT("Porão Escuro", "CAM 08", Color(0xFFDC2626)),
    GARAGE("Garagem", "CAM 09", Color(0xFFF59E0B)),
    DARK_STREET("Rua Escura (00:00)", "CAM 10", Color(0xFF38BDF8)),
    BACKYARD("Quintal & Viela", "CAM 11", Color(0xFF22C55E)),
    FRIENDS_HOUSE("Casa dos Amigos", "CAM 12", Color(0xFF3B82F6))
}

enum class NpcType(
    val displayName: String,
    val shortCode: String,
    val accentColor: Color,
    val baseColor: Color,
    val isHostile: Boolean
) {
    MOM("Mãe", "MAE", Color(0xFFEF4444), Color(0xFF991B1B), true),
    DAD("Pai", "PAI", Color(0xFFFACC15), Color(0xFF854D0E), true),
    GRANDPA("Vovô", "VOVO", Color(0xFFA8A29E), Color(0xFF44403C), true),
    GRANDMA("Vovó", "VOVA", Color(0xFFF472B6), Color(0xFF831843), false),
    OLDER_BROTHER("Irmão Mais Velho", "IRMAO", Color(0xFF818CF8), Color(0xFF312E81), false),
    LITTLE_BROTHER_ENZO("Monstro da Inteligência", "ENZO", Color(0xFFFB923C), Color(0xFF7C2D12), true),
    SISTER("Irmã Nova", "IRMA", Color(0xFF38BDF8), Color(0xFF0C4A6E), true),
    COOP_FRIEND("Amigo Coop", "COOP", Color(0xFF22C55E), Color(0xFF065F46), false)
}

data class NpcEntity(
    val id: String,
    val type: NpcType,
    val x: Float,
    val y: Float,
    val yaw: Float = 0f,
    val targetX: Float = x,
    val targetY: Float = y,
    val speed: Float = 1.4f,
    val isRunning: Boolean = false,
    val animPhase: Float = 0f,
    val currentRoom: Room = Room.LIVING_ROOM,
    val speechBubble: String? = null
)

enum class PropType(val label: String, val accentColor: Color) {
    CLOSET("Armário (Esconder)", Color(0xFF92400E)),
    PC_MONITOR("Computador / Câmeras", Color(0xFF38BDF8)),
    BED_PLAYER("Minha Cama (Debaixo)", Color(0xFF6366F1)),
    ESCAPE_WINDOW("Janela (Fuga)", Color(0xFF22D3EE)),
    LIGHT_SWITCH("Interruptor de Luz", Color(0xFFFACC15)),
    DOOR_BEDROOM("Porta do Quarto", Color(0xFFEF4444)),
    FRIDGE("Geladeira Principal", Color(0xFF60A5FA)),
    MICROWAVE("Micro-ondas Silencioso", Color(0xFF2DD4BF)),
    FRIENDS_FRIDGE("Geladeira dos Amigos", Color(0xFF34D399)),
    CANDY_JAR("Pote de Doces", Color(0xFFEC4899)),
    FIRE_ALARM("Alarme de Incêndio", Color(0xFFDC2626)),
    ROUTER("Roteador Wi-Fi", Color(0xFF22C55E)),
    SMART_TV("Smart TV (Distração)", Color(0xFF818CF8)),
    PARENTS_DRAWER("Gaveta de Pilhas", Color(0xFFF59E0B)),
    PARENTS_BED("Cama dos Pais", Color(0xFF8B5CF6)),
    POWER_BREAKER("Disjuntor do Porão", Color(0xFFEF4444)),
    ENERGY_STASH("Armário de Energético", Color(0xFF06B6D4)),
    CAR_KEYS("Chaves na Garagem", Color(0xFFFACC15)),
    DELIVERY_BOX("Caixa iFood da Rua", Color(0xFFF97316)),
    ARCADE_CONSOLE("Console dos Amigos", Color(0xFF3B82F6)),
    HAUNTED_MIRROR("Espelho Assombrado", Color(0xFF94A3B8)),
    LANDLINE_PHONE("Telefone Fixo", Color(0xFFEF4444)),
    TAPE_RECORDER("Gravador VHS (Lore)", Color(0xFFA855F7)),
    MEDICINE_CABINET("Armário de Calmantes", Color(0xFF2DD4BF)),
    KITCHEN_SINK("Pia da Cozinha (Beber Água)", Color(0xFF38BDF8)),
    OLD_RADIO("Rádio Chiando 03h", Color(0xFFF59E0B)),
    CURSED_PAINTING("Quadro dos Olhos", Color(0xFFDC2626)),
    STREET_SIGN("Placa da Minha Rua", Color(0xFF0284C7)),
    STREET_LAMP("Poste de Rua Realista", Color(0xFFFBBF24)),
    BAKERY_CORNER("Padaria da Esquina (Pão Quente)", Color(0xFFF97316)),
    BUS_STOP("Ponto de Ônibus", Color(0xFF0284C7)),
    CORNER_STORE("Mercado da Esquina", Color(0xFF22C55E))
}

data class WorldProp(
    val id: String,
    val type: PropType,
    val x: Float,
    val y: Float,
    val width: Float = 0.85f,
    val height: Float = 1.15f,
    val room: Room
)

data class FridgeItem(
    val id: String,
    val name: String,
    val tag: String,
    val hungerRestore: Float,
    val noisePerTap: Float,
    val tapsRequired: Int,
    val description: String
)

data class ShopItem(
    val id: String,
    val name: String,
    val description: String,
    val costCoins: Int
)

data class NightConfig(
    val nightNumber: Int,
    val title: String,
    val subtitle: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val startRoom: Room,
    val blackoutStart: Boolean = false,
    val enzoMultiplier: Float = 1f,
    val aggroMultiplier: Float = 1f,
    val objectiveSummary: String
)

data class ObjectiveStep(
    val label: String,
    val completed: Boolean
)

data class CoopPlayerState(
    val id: String = "P2",
    val name: String = "Amigo",
    val x: Float = 3.5f,
    val y: Float = 8.5f,
    val yaw: Float = 0f,
    val room: Room = Room.BEDROOM,
    val isHiding: Boolean = false,
    val isAlive: Boolean = true,
    val isDowned: Boolean = false,
    val battery: Int = 100,
    val hunger: Int = 12,
    val lastAction: String = "Conectado"
)

data class TiktokPost(
    val creator: String,
    val description: String,
    val sound: String,
    val hearts: String,
    val comments: String
)

data class LoreTape(
    val id: Int,
    val title: String,
    val timestamp: String,
    val transcript: String
)

data class GameState(
    val currentView: String = "MAIN_MENU",
    val currentNight: Int = 1,
    val highestUnlockedNight: Int = 10,
    val unlockedSecretNight11: Boolean = false,
    val difficulty: Difficulty = Difficulty.SURVIVOR,
    val isGameStarted: Boolean = false,

    // First-Person 3D Camera & Player Coordinates
    val playerX: Float = 3.8f,
    val playerY: Float = 8.4f,
    val playerYaw: Float = 0f,
    val playerPitch: Float = 0f,
    val playerRoom: Room = Room.BEDROOM,
    val headBobPhase: Float = 0f,
    val cameraBobbingX: Float = 0f,
    val cameraBobbingY: Float = 0f,
    val fovScale: Float = 0.66f,
    val jumpHeightOffset: Float = 0f,
    val isJumping: Boolean = false,
    val jumpFeedbackText: String? = null,
    val isSprinting: Boolean = false,
    val stamina: Float = 100f,
    val nearbyProp: WorldProp? = null,

    // Lighting, Energy & Analog Horror Atmosphere
    val isLightOn: Boolean = true,
    val isFlashlightOn: Boolean = true,
    val isBlackout: Boolean = false,
    val lightFlickerIntensity: Float = 1.0f,
    val dangerLevel: Float = 0f,
    val glitchTick: Int = 0,
    val battery: Float = 100f,
    val hunger: Float = 10f,
    val thirst: Float = 18f,
    val waterDrunkCount: Int = 0,
    val noiseLevel: Float = 0f,
    val timeMinutes: Int = 180,

    // House Interactables & 10-Night Objective Progress
    val isDoorClosed: Boolean = false,
    val isHidingInCloset: Boolean = false,
    val isHidingUnderMyBed: Boolean = false,
    val isHidingUnderParentsBed: Boolean = false,
    val distractCooldown: Int = 0,
    val isPhoneOn: Boolean = false,
    val isChromeOpen: Boolean = false,
    val isFireAlarmActive: Boolean = false,
    val fridgeRaided: Boolean = false,
    val friendsFridgeRaided: Boolean = false,
    val microwaveUsed: Boolean = false,
    val tvDistracted: Boolean = false,
    val routerHacked: Boolean = false,
    val drawerLooted: Boolean = false,
    val breakerFixed: Boolean = true,
    val energyDrinkUsed: Boolean = false,
    val carKeysCollected: Boolean = false,
    val ifoodCollected: Boolean = false,
    val arcadePlayed: Boolean = false,
    val momCheckSurvived: Boolean = false,
    val enzoExpelledCount: Int = 0,
    val candiesCollectedTotal: Int = 0,
    val candies: Int = 3,
    val coins: Int = 6,
    val hasSilentSneakers: Boolean = false,
    val cameraLureCooldown: Int = 0,
    val unreadMessages: Int = 0,
    val cameraLookingAt: Room = Room.LIVING_ROOM,
    val activeTiktokIndex: Int = 0,

    // Family 3D Entities
    val npcs: List<NpcEntity> = emptyList(),
    val isGrandmaAwake: Boolean = false,
    val brotherAiMessage: String? = null,
    val brotherFoodCooldown: Int = 0,
    val brotherRadarCooldown: Int = 0,
    val enzoGuidanceText: String? = null,

    // Encounters & Checks
    val momCheckingPC: Boolean = false,
    val momCheckPhase: Int = 0,
    val momCheckTimer: Int = 0,
    val dadWarningTime: Int = 0,
    val sisterEncounter: Boolean = false,
    val brotherEncounter: Boolean = false,
    val brotherDemandTimer: Int = 0,
    val newBrotherActive: Boolean = false,
    val enzoFreezeProgress: Float = 0f,
    val enzoMoveStrikes: Int = 0,
    val enzoScreamFlash: Boolean = false,

    // Minigames
    val inFridgeGame: Boolean = false,
    val activeFridgeIsFriends: Boolean = false,
    val fridgeProgress: Float = 0f,
    val fridgeNoise: Float = 0f,
    val selectedFridgeItem: FridgeItem? = null,

    val inHeartbeatGame: Boolean = false,
    val heartbeatBpm: Float = 88f,
    val heartbeatCursorPos: Float = 0.2f,
    val heartbeatTargetStart: Float = 0.38f,
    val heartbeatTargetWidth: Float = 0.24f,
    val heartbeatCursorMovingRight: Boolean = true,
    val heartbeatRoundsWon: Int = 0,

    val inMicrowaveGame: Boolean = false,
    val microwaveHeatPos: Float = 0f,
    val microwaveMovingRight: Boolean = true,

    val inBreakerGame: Boolean = false,
    val breakerSwitches: List<Boolean> = listOf(false, false, false, false),

    val inSisterCandyGame: Boolean = false,
    val sisterCandyBalance: Float = 50f,
    val sisterCandyProgress: Float = 0f,

    val inRouterHackGame: Boolean = false,
    val routerTargetSequence: List<Int> = emptyList(),
    val routerUserSequence: List<Int> = emptyList(),
    val routerBlinkIndex: Int = -1,

    val inParentsDrawerGame: Boolean = false,
    val parentsDrawerProgress: Float = 0f,
    val parentsSleepDepth: Float = 100f,

    val parentsBedCleibitosCount: Int = 4,
    val parentsBedCleibito1Removed: Boolean = false,
    val parentsBedCleibito2Removed: Boolean = false,
    val parentsBedCleibito3Removed: Boolean = false,
    val parentsBedCleibito4Removed: Boolean = false,
    val inCleibitoHuntGame: Boolean = false,
    val cleibitoHuntProgress: Int = 0,

    // Escape & Chase
    val showEscapeScreen: Boolean = false,
    val inChaseGame: Boolean = false,
    val chaseDistance: Float = 0f,
    val chaseFamilyDistance: Float = 24f,
    val chaseObstacleX: Float = -1f,
    val chaseWarning: String? = null,
    val hasEasyShieldUsed: Boolean = false,

    // Voice & Chat
    val chatMessages: List<String> = emptyList(),
    val voiceChatSpeaking: Boolean = false,
    val voiceChatDbLevel: Float = 0f,
    val isMicMuted: Boolean = false,
    val micSensitivityThreshold: Float = 84f,
    val ttsEnabled: Boolean = true,

    // Real Cloud (Firebase) + LAN Multiplayer & Co-op Help
    val isMultiplayer: Boolean = false,
    val isOnlineCloudMultiplayer: Boolean = false,
    val multiplayerCode: String = "",
    val isMultiplayerHost: Boolean = false,
    val isMultiplayerConnected: Boolean = false,
    val localIpAddress: String = "127.0.0.1",
    val hostIpInput: String = "",
    val multiplayerStatusText: String = "Aguardando conexão...",
    val activeCloudUserId: String = "",
    val activeCloudUserName: String = "Sobrevivente",
    val isGoogleAuthUser: Boolean = false,
    val roomMemberUids: List<String> = emptyList(),
    val myRoomsHistory: List<com.example.network.MultiplayerRoom> = emptyList(),
    val coopPlayer: CoopPlayerState = CoopPlayerState(),
    val remotePlayers: List<CoopPlayerState> = emptyList(),
    val isDowned: Boolean = false,
    val downedTimerSeconds: Int = 0,
    val coopHelpBanner: String? = null,
    val coopDistractCooldown: Int = 0,

    // Psychological Horror, Sanity & Haunting Events
    val sanity: Float = 100f,
    val sanityMeds: Int = 1,
    val noiseLures: Int = 1,
    val hasNightVision: Boolean = false,
    val isNightVisionActive: Boolean = false,
    val phantomWatcherActive: Boolean = false,
    val phantomWatcherX: Float = 10.5f,
    val phantomWatcherY: Float = 8.4f,
    val phantomWhisperText: String? = null,
    val phoneRinging: Boolean = false,
    val phoneRingTimer: Int = 0,
    val radioHaunting: Boolean = false,
    val mirrorScareCooldown: Int = 0,
    val medsCabinetCooldown: Int = 0,
    val discoveredLoreTapes: List<Int> = emptyList(),
    val activeLoreTape: LoreTape? = null,
    val hauntingEventCount: Int = 0,
    val showPsychVideoFlash: Boolean = false,
    val psychVideoUsedOnce: Boolean = false,
    val isSleepParalyzed: Boolean = false,
    val sleepParalysisSeconds: Int = 0,

    // Mother Fridge Jumpscare System
    val motherFridgeJumpscareActive: Boolean = false,
    val motherFridgeJumpscareIntensity: Float = 0f,

    // Real-Life Street System (Night 2)
    val userRealStreetName: String? = null,
    val userRealNeighborhood: String? = null,
    val userRealCity: String? = null,
    val hasLocationPermission: Boolean = false,
    val showLocationPermissionDialog: Boolean = false,
    val isManualStreetInputDialog: Boolean = false,

    // End States
    val isGameOver: Boolean = false,
    val hasWon: Boolean = false,
    val jumpscareEntity: String? = null,
    val gameMessage: String = ""
)

val NIGHT_CAMPAIGNS: List<NightConfig> = listOf(
    NightConfig(1, "Fome das 03:00", "O clássico assalto à geladeira.", 180, 360, Room.BEDROOM, false, 1.0f, 1.0f, "Assalte a Geladeira Principal e sobreviva até às 06:00 AM."),
    NightConfig(2, "Volta da Meia-Noite", "Enzo guia você na escuridão da rua.", 0, 180, Room.DARK_STREET, false, 0.8f, 1.05f, "Volte ao Meu Quarto OU chegue à Casa dos Amigos e assalte a geladeira deles."),
    NightConfig(3, "Operação Doces & TV", "Distração na sala e roubo de balas.", 120, 300, Room.BEDROOM, false, 1.0f, 1.1f, "Ligue a Smart TV da Sala e consiga +4 balas no Pote de Doces."),
    NightConfig(4, "Hacker da Madrugada", "Wi-Fi hackeado e lanche aquecido.", 180, 360, Room.BEDROOM, false, 1.1f, 1.15f, "Hackeie o Roteador e use o Micro-ondas Silencioso na Cozinha."),
    NightConfig(5, "Apagão no Porão", "Sem luz na casa toda!", 60, 300, Room.BEDROOM, true, 1.1f, 1.2f, "Religue o Disjuntor no Porão Escuro e pegue pilhas na Gaveta dos Pais."),
    NightConfig(6, "Caos do Enzo", "O Monstro da Inteligência está solto.", 180, 360, Room.BEDROOM, false, 2.5f, 1.25f, "Fique imóvel quando o Enzo aparecer no centro (2x) e assalte a Geladeira."),
    NightConfig(7, "Cleibitos & Chaves", "Missão silenciosa na Garagem.", 120, 360, Room.BEDROOM, false, 1.2f, 1.3f, "Remova todos os Cleibitos, pegue as Chaves na Garagem e ative o Alarme."),
    NightConfig(8, "Entrega do iFood", "O motoboy deixou na Rua Escura!", 0, 240, Room.BEDROOM, false, 1.2f, 1.35f, "Pegue o Energético no Banheiro, busque a Caixa iFood na Rua e volte ao Quarto."),
    NightConfig(9, "Cerco Total", "A família inteira em patrulha dupla.", 180, 360, Room.BEDROOM, true, 1.5f, 1.5f, "Religue o Disjuntor, hackeie o Roteador e assalte a Geladeira Principal."),
    NightConfig(10, "A Grande Fuga Final", "Última noite épica em 3D!", 180, 420, Room.BEDROOM, false, 1.6f, 1.6f, "Assalte a Geladeira, pegue as Chaves na Garagem e jogue o Console na Casa dos Amigos!"),
    NightConfig(11, "Noite Secreta 11", "O Acima da Realidade (Tudo bugado).", 0, 420, Room.BEDROOM, true, 2.2f, 2.2f, "Sobreviva ao pesadelo glitched atrás da geladeira onde nada faz sentido!")
)

val FRIDGE_MENU = listOf(
    FridgeItem("mousse", "Mousse de Maracujá", "DOCE", 65f, 10f, 8, "Cremoso e silencioso pra pegar de colher."),
    FridgeItem("pizza", "Pizza Gelada de Ontem", "PIZZA", 90f, 14f, 10, "Caixa de papelão faz barulho se abrir rápido!"),
    FridgeItem("pudim", "Pudim Inteiro da Mãe", "PUDIM", 100f, 17f, 12, "Alto risco! Se a mãe notar que sumiu, ferrou."),
    FridgeItem("coxinha", "Coxinha de Frango", "SALGADO", 75f, 12f, 9, "Crocante mesmo gelada."),
    FridgeItem("bolo", "Bolo de Chocolate", "BOLO", 85f, 11f, 9, "Cobertura trufada escondida no fundo."),
    FridgeItem("guarana", "Guaraná Gelado 2L", "REFRI", 50f, 19f, 7, "O gás faz som alto ao abrir a tampa!"),
    FridgeItem("sorvete", "Pote de Sorvete (ou Feijão?)", "GELADO", 70f, 13f, 8, "Reza a lenda que tem sorvete dentro."),
    FridgeItem("pastel", "Pastel de Carne", "PASTEL", 80f, 13f, 9, "Saco de papel crocante da feira."),
    FridgeItem("milkshake", "Milkshake de Ovomaltine", "SHAKE", 72f, 11f, 8, "Gelado e rápido de tomar.")
)

val SHOP_ITEMS = listOf(
    ShopItem("battery_pack", "PowerBank Turbo (+45% Bateria)", "Recarrega bateria de emergência instantaneamente.", 4),
    ShopItem("silent_sneakers", "Tênis Silencioso", "Reduz em 50% o barulho ao correr pelo corredor.", 6),
    ShopItem("extra_candy", "Pacote de Balas (+3 Balas)", "Ótimo para subornar a Irmã Nova.", 3),
    ShopItem("sanity_pills", "Calmante Tarja Preta (+1 Dose)", "Restaura +40% de Sanidade instantaneamente pelo HUD.", 4),
    ShopItem("night_vision", "Óculos de Visão Noturna", "Enxerga no breu em fósforo verde gastando metade da bateria.", 7),
    ShopItem("firecracker_lure", "Bombinha de Distração (+2)", "Arremesse para atrair a Mãe e o Pai para longe.", 3)
)

val ANALOG_LORE_TAPES = listOf(
    LoreTape(1, "FITA #01 — O CHINELO ANTIGO", "03:00:14 AM", "Registro de áudio do quarto: 'Se você ouvir passos descalços e um estalo de borracha no piso frio... NÃO olhe para o espelho do banheiro.'"),
    LoreTape(2, "FITA #02 — O TELEFONE DA SALA", "03:17:42 AM", "Chamada anônima gravada às 03:17: ninguém discou de fora. A ligação veio da extensão do porão. Atenda rápido ou a casa inteira desperta."),
    LoreTape(3, "FITA #03 — PROTOCOLO ENZO", "03:33:09 AM", "Caderno rasgado: 'Ele fica repetindo que 2+2=5 para testar se você ainda sabe pensar sob pânico. Mantenha a sanidade acima de 40%.'"),
    LoreTape(4, "FITA #04 — A QUINTA CÂMERA", "04:04:55 AM", "Estática nas câmeras de segurança: há uma sombra sem rosto observando pelos cantos quando você desliga a luz do quarto por muito tempo."),
    LoreTape(5, "FITA #05 — O ÚLTIMO PUDIM", "05:12:00 AM", "Anotação na porta da geladeira: 'Todos os moradores tentam proteger o pudim da madrugada... mas quem realmente trancou as portas da rua por dentro?'")
)
