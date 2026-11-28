package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.NpcVolumetricBadge3D
import com.example.model.ANALOG_LORE_TAPES
import com.example.model.GameState
import com.example.model.NpcType
import com.example.model.Room
import com.example.model.SHOP_ITEMS
import com.example.model.TiktokPost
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VhsRed
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.NightObjectivesHelper

@Composable
fun MonitorOverlay(state: GameState, viewModel: GameViewModel) {
    var activeTab by remember { mutableStateOf("CAMS") } // CAMS, SHOP, MISSIONS, CHAT, TIKTOK

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HorrorVoid.copy(alpha = 0.88f))
            .safeDrawingPadding()
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxSize(),
            colors = CardDefaults.cardColors(containerColor = HorrorObsidian),
            border = BorderStroke(2.dp, PhosphorCyan.copy(alpha = 0.65f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MonitorTabButton("CÂMERAS (12)", activeTab == "CAMS", { activeTab = "CAMS" }, "tab_cameras")
                        MonitorTabButton("LOJA (${state.coins})", activeTab == "SHOP", { activeTab = "SHOP" }, "tab_shop")
                        MonitorTabButton("FITAS (${state.discoveredLoreTapes.size}/5)", activeTab == "TAPES", { activeTab = "TAPES" }, "tab_tapes")
                        MonitorTabButton("MISSÕES", activeTab == "MISSIONS", { activeTab = "MISSIONS" }, "tab_missions")
                        MonitorTabButton(
                            "CHAT & COOP",
                            activeTab == "CHAT",
                            { activeTab = "CHAT"; viewModel.markMessagesRead() },
                            "tab_chat"
                        )
                        MonitorTabButton("TIKTOK", activeTab == "TIKTOK", { activeTab = "TIKTOK" }, "tab_tiktok")
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { viewModel.turnPhoneOff() },
                        colors = ButtonDefaults.buttonColors(containerColor = VhsRed),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("close_monitor_button")
                    ) {
                        Text("FECHAR TABLET", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (activeTab) {
                        "CAMS" -> CamerasApp(state, viewModel)
                        "SHOP" -> ShopApp(state, viewModel)
                        "TAPES" -> LoreTapesApp(state)
                        "MISSIONS" -> MissionsApp(state)
                        "CHAT" -> ChatApp(state, viewModel)
                        "TIKTOK" -> TiktokApp(state, viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun MonitorTabButton(label: String, selected: Boolean, onClick: () -> Unit, tag: String) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) PhosphorCyan else HorrorSurface,
            contentColor = if (selected) HorrorVoid else TextPrimary
        ),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag(tag)
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CamerasApp(state: GameState, viewModel: GameViewModel) {
    val activeCam = state.cameraLookingAt
    val npcsInCam = state.npcs.filter { it.currentRoom == activeCam }
    val alliesInCam = if (state.isMultiplayer && state.isMultiplayerConnected) {
        state.remotePlayers.ifEmpty { listOf(state.coopPlayer) }.filter { it.room == activeCam }
    } else emptyList()
    val coopInCam = alliesInCam.isNotEmpty()

    val inf = rememberInfiniteTransition(label = "cam_static")
    val staticLine by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "scan_line")

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .weight(1.45f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF04140A))
                .border(2.dp, PhosphorGreen.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                .padding(14.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val y = staticLine * size.height
                drawLine(PhosphorGreen.copy(alpha = 0.25f), Offset(0f, y), Offset(size.width, y), strokeWidth = 6f)
            }

            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${activeCam.camCode} — ${activeCam.title.uppercase()}", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PhosphorGreen)
                        Text("VISÃO NOTURNA 3D • CÂMERA DE SEGURANÇA", fontFamily = JetBrainsMonoFontFamily, fontSize = 9.sp, color = PhosphorGreen.copy(alpha = 0.7f))
                    }
                    Button(
                        onClick = { viewModel.triggerCameraLure(activeCam) },
                        enabled = state.cameraLureCooldown == 0,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("camera_lure_button")
                    ) {
                        Text(
                            if (state.cameraLureCooldown == 0) "TOCAR ISCA SONORA" else "ISCA (${state.cameraLureCooldown}s)",
                            color = HorrorVoid,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (npcsInCam.isEmpty() && !coopInCam) {
                    Column(modifier = Modifier.align(Alignment.CenterHorizontally), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("NENHUM MOVIMENTO DETECTADO", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PhosphorGreen.copy(alpha = 0.65f))
                        Text("Ambiente silencioso neste cômodo.", fontSize = 12.sp, color = TextMuted)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        npcsInCam.forEach { npc ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = if (npc.type.isHostile) VhsRed.copy(alpha = 0.22f) else HorrorCard),
                                border = BorderStroke(1.5.dp, if (npc.type.isHostile) VhsRed else PhosphorGreen),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    NpcVolumetricBadge3D(type = npc.type, size = 56.dp, spin360 = true)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(npc.type.displayName.uppercase(), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = if (npc.type.isHostile) VhsRed else PhosphorGreen)
                                    Text(npc.speechBubble ?: if (npc.isRunning) "CORRENDO!" else "Andando", fontSize = 10.sp, color = TextSecondary)
                                }
                            }
                        }

                        alliesInCam.forEach { ally ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (ally.isDowned) VhsRed.copy(alpha = 0.25f) else CoopIndigo.copy(alpha = 0.25f)
                                ),
                                border = BorderStroke(1.5.dp, if (ally.isDowned) VhsRed else PhosphorCyan),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    NpcVolumetricBadge3D(type = NpcType.COOP_FRIEND, size = 56.dp, spin360 = true)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(ally.name, fontSize = 11.sp, color = if (ally.isDowned) VhsRed else PhosphorCyan, fontWeight = FontWeight.Bold)
                                    Text(if (ally.isDowned) "CAÍDO! PRECISANDO DE RESGATE" else ally.lastAction, fontSize = 10.sp, color = TextSecondary)
                                }
                            }
                        }
                    }
                }

                Text(
                    text = if (state.playerRoom == activeCam) "VOCÊ ESTÁ NESTE SETOR" else "Sua posição atual: ${state.playerRoom.title}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = AmberWarning
                )
            }
        }

        Column(
            modifier = Modifier.weight(0.95f).fillMaxHeight().background(HorrorSurface, RoundedCornerShape(12.dp)).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("CÂMERAS (12 SETORES)", fontFamily = OswaldFontFamily, fontSize = 14.sp, color = PhosphorCyan, modifier = Modifier.padding(horizontal = 4.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items(Room.entries) { camRoom ->
                    val isSelected = camRoom == activeCam
                    val count = state.npcs.count { it.currentRoom == camRoom }
                    val hasHostile = state.npcs.any { it.currentRoom == camRoom && it.type.isHostile }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) PhosphorGreen.copy(alpha = 0.22f) else HorrorCard)
                            .border(1.dp, when { isSelected -> PhosphorGreen; hasHostile -> VhsRed.copy(alpha = 0.7f); else -> HorrorBorder }, RoundedCornerShape(8.dp))
                            .clickable { viewModel.changeCamera(camRoom) }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("cam_button_${camRoom.name.lowercase()}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${camRoom.camCode} • ${camRoom.title}", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (isSelected) PhosphorGreen else TextPrimary)
                        if (count > 0) {
                            Text("[$count]", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = if (hasHostile) VhsRed else AmberWarning)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShopApp(state: GameState, viewModel: GameViewModel) {
    Column(modifier = Modifier.fillMaxSize().padding(4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("LOJA SECRETA DA MADRUGADA • SALDO: ${state.coins} MOEDAS", fontFamily = OswaldFontFamily, fontSize = 20.sp, color = AmberWarning)
        Text("Ganhe moedas completando minigames, atendendo o telefone, gravando fitas e despistando a família!", fontSize = 12.sp, color = TextSecondary)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            items(SHOP_ITEMS) { item ->
                val owned = (item.id == "silent_sneakers" && state.hasSilentSneakers) ||
                    (item.id == "night_vision" && state.hasNightVision)
                Card(colors = CardDefaults.cardColors(containerColor = HorrorSurface), border = BorderStroke(1.dp, HorrorBorder), shape = RoundedCornerShape(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                            Text(item.description, fontSize = 11.sp, color = TextSecondary)
                        }
                        Button(
                            onClick = { viewModel.buyShopItem(item.id) },
                            enabled = !owned && state.coins >= item.costCoins,
                            colors = ButtonDefaults.buttonColors(containerColor = if (owned) PhosphorGreen else AmberWarning),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("shop_buy_${item.id}")
                        ) {
                            Text(if (owned) "EQUIPADO" else "${item.costCoins} MOEDAS", color = HorrorVoid, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LoreTapesApp(state: GameState) {
    Column(modifier = Modifier.fillMaxSize().padding(4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("ARQUIVOS VHS DE TERROR PSICOLÓGICO (${state.discoveredLoreTapes.size}/5)", fontFamily = OswaldFontFamily, fontSize = 20.sp, color = PhosphorCyan)
        Text("Encontre fitas secretas no Espelho do Banheiro ou no Gravador VHS do Porão Escuro!", fontSize = 12.sp, color = TextSecondary)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            items(ANALOG_LORE_TAPES) { tape ->
                val unlocked = state.discoveredLoreTapes.contains(tape.id)
                Card(
                    colors = CardDefaults.cardColors(containerColor = HorrorSurface),
                    border = BorderStroke(1.dp, if (unlocked) PhosphorCyan else HorrorBorder),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (unlocked) tape.title else "FITA #0${tape.id} — [CRIPTOGRAFADA]", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (unlocked) PhosphorCyan else TextMuted)
                            Text(if (unlocked) tape.timestamp else "LOCKED", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = if (unlocked) VhsRed else TextMuted)
                        }
                        Text(
                            text = if (unlocked) tape.transcript else "Use o Gravador VHS no Porão ou inspecione o Espelho Assombrado no Banheiro para desbloquear este registro.",
                            fontSize = 11.sp,
                            color = if (unlocked) TextPrimary else TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MissionsApp(state: GameState) {
    val cfg = NightObjectivesHelper.configFor(state.currentNight)
    val steps = NightObjectivesHelper.getObjectives(state)
    Column(modifier = Modifier.fillMaxSize().padding(6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("NOITE ${cfg.nightNumber}/10 — ${cfg.title.uppercase()}", fontFamily = OswaldFontFamily, fontSize = 22.sp, color = PhosphorCyan)
        Text(cfg.objectiveSummary, fontSize = 13.sp, color = AmberWarning)
        steps.forEach { step ->
            Card(
                colors = CardDefaults.cardColors(containerColor = HorrorSurface),
                border = BorderStroke(1.dp, if (step.completed) PhosphorGreen else HorrorBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        imageVector = if (step.completed) Icons.Default.CheckCircle else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = if (step.completed) PhosphorGreen else AmberWarning
                    )
                    Text(step.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (step.completed) PhosphorGreen else TextPrimary)
                }
            }
        }
    }
}

@Composable
fun ChatApp(state: GameState, viewModel: GameViewModel) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.brotherFetchFood() },
                enabled = state.brotherFoodCooldown == 0,
                colors = ButtonDefaults.buttonColors(containerColor = CoopIndigo),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("brother_food_button")
            ) {
                Text(if (state.brotherFoodCooldown == 0) "Irmão: Pegar Lanche" else "Recarga (${state.brotherFoodCooldown}s)", fontSize = 11.sp)
            }
            Button(
                onClick = { viewModel.brotherRadarHelp() },
                enabled = state.brotherRadarCooldown == 0,
                colors = ButtonDefaults.buttonColors(containerColor = PhosphorCyan),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("brother_radar_button")
            ) {
                Text(if (state.brotherRadarCooldown == 0) "Radar da Família" else "Radar (${state.brotherRadarCooldown}s)", fontSize = 11.sp, color = HorrorVoid)
            }
            OutlinedButton(
                onClick = { viewModel.fetchBrotherAiMessage() },
                border = BorderStroke(1.dp, AmberWarning),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("brother_tip_button")
            ) {
                Text("Dica IA do Irmão", fontSize = 11.sp, color = AmberWarning)
            }
        }

        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (state.isMultiplayer) {
                Button(
                    onClick = { viewModel.sendSosHelpPing() },
                    colors = ButtonDefaults.buttonColors(containerColor = VhsRed),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Pedir Socorro!", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { viewModel.distractFamilyForTeammates() },
                    enabled = state.coopDistractCooldown == 0,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        if (state.coopDistractCooldown == 0) "Distraí a Família!" else "Isca (${state.coopDistractCooldown}s)",
                        fontSize = 11.sp,
                        color = HorrorVoid,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            listOf("Me ajuda aqui!", "Mandando bateria!", "Distraí a mãe!", "Tô na cozinha", "Corre pro quarto!").forEach { phrase ->
                OutlinedButton(
                    onClick = { viewModel.sendQuickChat(phrase) },
                    border = BorderStroke(1.dp, HorrorBorder),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(phrase, fontSize = 11.sp, color = TextPrimary)
                }
            }
        }

        if (state.isMultiplayer && state.remotePlayers.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.remotePlayers.forEach { ally ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HorrorCard),
                        border = BorderStroke(1.dp, if (ally.isDowned) VhsRed else PhosphorCyan),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column {
                                Text(ally.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (ally.isDowned) VhsRed else PhosphorCyan)
                                Text(
                                    if (ally.isDowned) "CAÍDO em ${ally.room.title}" else "${ally.room.title} • Bat ${ally.battery}%",
                                    fontSize = 9.sp,
                                    color = TextSecondary
                                )
                            }
                            if (ally.isDowned) {
                                Button(
                                    onClick = { viewModel.rescueTeammate(ally.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) { Text("RESGATAR", color = HorrorVoid, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                            } else {
                                OutlinedButton(
                                    onClick = { viewModel.sendBatteryToTeammate(ally.id) },
                                    border = BorderStroke(1.dp, PhosphorGreen),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) { Text("+BAT", fontSize = 10.sp, color = PhosphorGreen) }
                                OutlinedButton(
                                    onClick = { viewModel.sendFoodToTeammate(ally.id) },
                                    border = BorderStroke(1.dp, AmberWarning),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) { Text("LANCHE", fontSize = 10.sp, color = AmberWarning) }
                            }
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().background(HorrorSurface, RoundedCornerShape(10.dp)).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(state.chatMessages) { msg ->
                Card(colors = CardDefaults.cardColors(containerColor = HorrorCard), border = BorderStroke(1.dp, HorrorBorder), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(text = msg, color = TextPrimary, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
                }
            }
        }
    }
}

@Composable
fun TiktokApp(state: GameState, viewModel: GameViewModel) {
    val tiktoks = remember {
        listOf(
            TiktokPost("@gustavo_gamer", "Quando você tá assaltando a geladeira e ouve um chinelo estalar no corredor... #terror #meme", "Som Original - Gamer de Quarto", "98.7K", "1.4K"),
            TiktokPost("@noia_3am", "Dica de ouro: use DISTRAIR pra tirar a Mãe do corredor, correr pra cozinha e beber água na pia! #coop #gaming", "Spooky Music Box - CreepyTracks", "42.1K", "923"),
            TiktokPost("@mae_brava_dos_chinelos", "Se eu pegar um acordado mexendo no celular às 3 da manhã, o chinelo vai cantar! #real", "Som de Alerta - Dona Sônia", "154K", "12.8K"),
            TiktokPost("@enzo_pentelho", "Invocando o monstro da inteligência na cara do meu irmão mais velho! Deu ruim kkkkk", "Buzina Alucinante - Enzo", "12.5K", "311"),
            TiktokPost("@lendas_urbanas", "Os portões da cozinha se abrirão para quem trouxer guaraná à meia-noite... #spooky", "Gritos no Escuro - ASMR", "67.8K", "4.1K"),
            TiktokPost("@porao_sombrio", "Na Noite 5 a energia caiu e tive que descer pro porão só com a lanterna!", "Tensão no Porão - VHS", "88.2K", "2.9K"),
            TiktokPost("@garagem_turbo", "Pegando as chaves do carro do pai sem fazer nenhum barulho na garagem!", "Chaves tilintando - 3AM", "51.0K", "1.1K"),
            TiktokPost("@ifood_madrugada", "O motoboy deixou o lanche na rua escura às 00:00 e o Enzo tá me guiando no rádio!", "Moto no Escuro - Remix", "112K", "5.3K")
        )
    }
    val curVideo = tiktoks[state.activeTiktokIndex % tiktoks.size]
    val inf = rememberInfiniteTransition(label = "tiktok_waves")
    val wave1 by inf.animateFloat(0.3f, 1f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "w1")
    val wave2 by inf.animateFloat(0.9f, 0.25f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "w2")

    Row(
        modifier = Modifier.fillMaxSize().background(HorrorVoid, RoundedCornerShape(12.dp)).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1.3f).fillMaxHeight().background(HorrorSurface, RoundedCornerShape(12.dp)).padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text("ATENÇÃO: VER TIKTOK GERA BARULHO (+10%) E GASTA BATERIA!", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = AmberWarning)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(curVideo.creator, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = PhosphorCyan)
                Text(curVideo.description, fontSize = 13.sp, color = TextPrimary)
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.height(22.dp)) {
                        Box(Modifier.width(4.dp).fillMaxHeight(wave1).background(VhsRed))
                        Box(Modifier.width(4.dp).fillMaxHeight(wave2).background(PhosphorCyan))
                        Box(Modifier.width(4.dp).fillMaxHeight(wave1 * 0.8f).background(VhsRed))
                    }
                    Text("SOM: ${curVideo.sound}", fontSize = 11.sp, color = TextSecondary)
                }
            }
            Text("Curtidas: ${curVideo.hearts}  •  Comentários: ${curVideo.comments}", fontSize = 12.sp, color = TextMuted)
        }

        Column(modifier = Modifier.weight(0.6f), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Button(
                onClick = { viewModel.swipeTiktok(false) },
                colors = ButtonDefaults.buttonColors(containerColor = HorrorCard),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("tiktok_prev_button")
            ) { Text("ANTERIOR", fontSize = 12.sp, textAlign = TextAlign.Center) }
            Button(
                onClick = { viewModel.swipeTiktok(true) },
                colors = ButtonDefaults.buttonColors(containerColor = VhsRed),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("tiktok_next_button")
            ) { Text("PRÓXIMO VÍDEO", fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
        }
    }
}
