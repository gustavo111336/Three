package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.engine.Horror3DMenuBackdrop
import com.example.engine.NpcVolumetricBadge3D
import com.example.engine.TurntableCharacter3D
import com.example.model.Difficulty
import com.example.model.GameState
import com.example.model.NIGHT_CAMPAIGNS
import com.example.model.NpcType
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoopIndigo
import com.example.ui.theme.HorrorBorder
import com.example.ui.theme.HorrorCard
import com.example.ui.theme.HorrorObsidian
import com.example.ui.theme.HorrorSurface
import com.example.ui.theme.HorrorVoid
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OswaldFontFamily
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VhsRed
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.NightObjectivesHelper

@Composable
fun MultiplayerSetupScreen(state: GameState, viewModel: GameViewModel) {
    var roomCodeInput by remember { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid)) {
        Horror3DMenuBackdrop(accentColor = CoopIndigo)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(18.dp)
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { viewModel.navigateTo("MAIN_MENU") },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mp_setup_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = TextPrimary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "MULTIPLAYER ONLINE REAL • FIREBASE",
                        fontFamily = OswaldFontFamily,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = PhosphorCyan
                    )
                    Text(
                        text = "Jogue de qualquer rede Wi-Fi ou 4G/5G com até 4 amigos",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = HorrorCard),
                    border = BorderStroke(1.dp, PhosphorGreen.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = PhosphorGreen, modifier = Modifier.size(16.dp))
                        Text(
                            text = state.activeCloudUserName.ifBlank { "Sobrevivente" },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }
                }
                OutlinedButton(
                    onClick = { signOutFromFirebase(context, credentialManager, scope) },
                    border = BorderStroke(1.dp, HorrorBorder),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("mp_sign_out_button")
                ) {
                    Text("TROCAR CONTA", fontSize = 10.sp, color = AmberWarning)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = HorrorCard),
            border = BorderStroke(1.dp, CoopIndigo.copy(alpha = 0.65f)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Favorite, contentDescription = null, tint = PhosphorGreen, modifier = Modifier.size(18.dp))
                Text(
                    text = "AJUDA COOP REAL: Resgate amigos caídos (30s), envie +20% Bateria, mande Lanche (-30% Fome), doe Balas, ative Capa Invisível no aliado e atraia a família para longe!",
                    fontSize = 11.sp,
                    color = TextPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Create Cloud Room
            Card(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = HorrorSurface),
                border = BorderStroke(1.dp, CoopIndigo),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.size(64.dp)) {
                                TurntableCharacter3D(
                                    type = NpcType.COOP_FRIEND,
                                    autoSpinSpeed = 0.020f,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column {
                                Text(
                                    text = "CRIAR SALA ONLINE (HOST)",
                                    fontFamily = OswaldFontFamily,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Noite ${state.currentNight}/10 • ${state.difficulty.title}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = AmberWarning
                                )
                            }
                        }
                        Text(
                            text = "Cria uma sala na nuvem com código de 4 dígitos. Todos os objetos da casa, portas, geladeira e missões ficam sincronizados em tempo real.",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!state.isGoogleAuthUser) {
                            Text(
                                text = "Conta local ativa: salas na Nuvem exigem Google, mas você pode treinar com Bot ou usar LAN Wi-Fi!",
                                fontSize = 10.sp,
                                color = AmberWarning
                            )
                        }
                        Button(
                            onClick = { viewModel.createMultiplayerLobby() },
                            colors = ButtonDefaults.buttonColors(containerColor = CoopIndigo),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("create_room_button")
                        ) {
                            Text("CRIAR SALA NA NUVEM", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.activateSimulatedCoopPartner()
                                viewModel.navigateTo("MULTIPLAYER_LOBBY")
                            },
                            border = BorderStroke(1.dp, HorrorBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("offline_bot_coop_button")
                        ) {
                            Text("TREINAR SOZINHO COM BOT", fontSize = 11.sp, color = TextSecondary)
                        }
                    }
                }
            }

            // 2. Join Cloud Room by 4-digit Code
            Card(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = HorrorSurface),
                border = BorderStroke(1.dp, PhosphorCyan),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "ENTRAR POR CÓDIGO",
                            fontFamily = OswaldFontFamily,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Digite o código de 4 dígitos gerado pelo Host (funciona online de qualquer lugar).",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                        OutlinedTextField(
                            value = roomCodeInput,
                            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) roomCodeInput = it },
                            label = { Text("Código da Sala (ex: 4821)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PhosphorCyan,
                                unfocusedBorderColor = HorrorBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("join_room_code_input")
                        )
                    }

                    Button(
                        onClick = { viewModel.joinMultiplayerLobby(roomCodeInput) },
                        enabled = roomCodeInput.length == 4,
                        colors = ButtonDefaults.buttonColors(containerColor = PhosphorCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("join_room_button")
                    ) {
                        Text("ENTRAR NA SALA ONLINE", color = HorrorObsidian, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 3. Recent Active Rooms History
            Card(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = HorrorSurface),
                border = BorderStroke(1.dp, HorrorBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "SUAS SALAS RECENTES",
                        fontFamily = OswaldFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = AmberWarning
                    )
                    if (state.myRoomsHistory.isEmpty()) {
                        Text(
                            text = "Nenhuma sala online recente ainda. Crie uma sala ou peça o código ao seu amigo!",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    } else {
                        state.myRoomsHistory.forEach { room ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = HorrorCard),
                                border = BorderStroke(1.dp, PhosphorCyan.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.joinMultiplayerLobby(room.roomCode) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "SALA #${room.roomCode}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = PhosphorCyan
                                        )
                                        Text(
                                            text = "Noite ${room.nightNumber} • ${room.memberUids.size}/4 jogadores",
                                            fontSize = 10.sp,
                                            color = TextSecondary
                                        )
                                    }
                                    Text(
                                        text = if (room.status == "playing") "EM JOGO" else "ENTRAR",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (room.status == "playing") PhosphorGreen else AmberWarning
                                    )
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

@Composable
fun MultiplayerLobbyScreen(state: GameState, viewModel: GameViewModel) {
    val selectedNightCfg = NightObjectivesHelper.configFor(state.currentNight)
    val totalPlayers = 1 + state.remotePlayers.size

    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid)) {
        Horror3DMenuBackdrop(accentColor = PhosphorCyan)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(18.dp)
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { viewModel.navigateTo("MULTIPLAYER_SETUP") },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("lobby_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = TextPrimary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = if (state.isOnlineCloudMultiplayer) {
                            "SALA ONLINE #${state.multiplayerCode}"
                        } else {
                            "SALA DE TREINO COOP"
                        },
                        fontFamily = OswaldFontFamily,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        color = PhosphorCyan
                    )
                    Text(
                        text = state.multiplayerStatusText,
                        fontSize = 11.sp,
                        color = if (state.isMultiplayerConnected) PhosphorGreen else AmberWarning
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = HorrorCard),
                border = BorderStroke(1.dp, if (state.isMultiplayerConnected) PhosphorGreen else AmberWarning),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = if (state.isOnlineCloudMultiplayer) "NUVEM • $totalPlayers/4 ONLINE" else "BOT LOCAL",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (state.isMultiplayerConnected) PhosphorGreen else AmberWarning,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Left: Live Player Roster (up to 4 friends)
            Card(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = HorrorSurface),
                border = BorderStroke(1.dp, if (state.isMultiplayerConnected) PhosphorGreen else AmberWarning),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ESQUADRÃO NA SALA ($totalPlayers/4)",
                        fontFamily = OswaldFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )

                    // Local player card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HorrorCard),
                        border = BorderStroke(1.dp, PhosphorGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NpcVolumetricBadge3D(type = NpcType.COOP_FRIEND, size = 36.dp, spin360 = true)
                                Column {
                                    Text("${state.activeCloudUserName} (Você)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PhosphorGreen)
                                    Text(if (state.isMultiplayerHost) "HOST DA SALA" else "ALIADO CONECTADO", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = TextSecondary)
                                }
                            }
                            Text("PRONTO", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PhosphorGreen)
                        }
                    }

                    // Remote teammates
                    state.remotePlayers.forEach { ally ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = HorrorCard),
                            border = BorderStroke(1.dp, PhosphorCyan),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    NpcVolumetricBadge3D(type = NpcType.COOP_FRIEND, size = 36.dp, spin360 = true)
                                    Column {
                                        Text(ally.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PhosphorCyan)
                                        Text(ally.lastAction, fontSize = 10.sp, color = TextSecondary)
                                    }
                                }
                                Text("ONLINE", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PhosphorGreen)
                            }
                        }
                    }

                    if (state.remotePlayers.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = HorrorVoid.copy(alpha = 0.6f)),
                            border = BorderStroke(1.dp, HorrorBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Passe o código #${state.multiplayerCode} para seus amigos entrarem pelo botão ENTRAR POR CÓDIGO!",
                                fontSize = 12.sp,
                                color = AmberWarning,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = HorrorVoid.copy(alpha = 0.7f)),
                        border = BorderStroke(1.dp, CoopIndigo.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("PODERES DE AJUDA MÚTUA IN-GAME:", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoopIndigo)
                            Text("• Resgate em 30s: Salve amigo pego pela família!", fontSize = 10.sp, color = TextSecondary)
                            Text("• Transferir +20% Bateria, Lanche ou +1 Bala", fontSize = 10.sp, color = TextSecondary)
                            Text("• Ativar Capa Invisível (10s) no amigo ou Isca Sonora", fontSize = 10.sp, color = TextSecondary)
                        }
                    }
                }
            }

            // Right: Night/Difficulty Config & Launch Match
            Card(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = HorrorSurface),
                border = BorderStroke(1.dp, VhsRed.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (state.isMultiplayerHost) "CONFIGURAR MISSÃO COOP (HOST)" else "MISSÃO DEFINIDA PELO HOST",
                            fontFamily = OswaldFontFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = VhsRed
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NIGHT_CAMPAIGNS.forEach { cfg ->
                                val selected = state.currentNight == cfg.nightNumber
                                FilterChip(
                                    selected = selected,
                                    enabled = state.isMultiplayerHost,
                                    onClick = { viewModel.selectNight(cfg.nightNumber) },
                                    label = { Text("N${cfg.nightNumber}", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VhsRed,
                                        selectedLabelColor = TextPrimary
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Difficulty.entries.forEach { diff ->
                                val selected = state.difficulty == diff
                                FilterChip(
                                    selected = selected,
                                    enabled = state.isMultiplayerHost,
                                    onClick = { viewModel.setDifficulty(diff) },
                                    label = { Text(diff.title.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = if (diff == Difficulty.BABY) PhosphorGreen else PhosphorCyan,
                                        selectedLabelColor = HorrorVoid
                                    )
                                )
                            }
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = HorrorCard),
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "NOITE ${selectedNightCfg.nightNumber}: ${selectedNightCfg.title.uppercase()}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberWarning
                                )
                                Text(selectedNightCfg.objectiveSummary, fontSize = 12.sp, color = TextPrimary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!state.isMultiplayerConnected && state.isMultiplayerHost) {
                            OutlinedButton(
                                onClick = { viewModel.activateSimulatedCoopPartner() },
                                border = BorderStroke(1.dp, CoopIndigo),
                                modifier = Modifier
                                    .weight(0.85f)
                                    .height(50.dp)
                                    .testTag("activate_ai_coop_button")
                            ) {
                                Text("BOT TREINO", fontSize = 11.sp, color = CoopIndigo, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (state.isMultiplayerHost || !state.isOnlineCloudMultiplayer) {
                            Button(
                                onClick = { viewModel.startMultiplayerGame() },
                                colors = ButtonDefaults.buttonColors(containerColor = VhsRed),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(50.dp)
                                    .testTag("start_coop_match_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("INICIAR PARTIDA 3D", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .background(HorrorCard, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "AGUARDANDO O HOST INICIAR A PARTIDA...",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberWarning
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
