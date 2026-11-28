package com.example.ui.screens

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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.FirstPerson3DViewport
import com.example.engine.WorldMap3D
import com.example.model.Difficulty
import com.example.model.GameState
import com.example.model.Room
import com.example.ui.components.VideoJumpscarePlayer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoopIndigo
import com.example.ui.theme.GhostViolet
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
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MainGameUI(state: GameState, viewModel: GameViewModel) {
    var showMinimap by remember { mutableStateOf(true) }
    var showQuickChatDrawer by remember { mutableStateOf(false) }
    var showCoopHelpDrawer by remember { mutableStateOf(false) }
    val anyDownedAlly = state.remotePlayers.any { it.isDowned }
    val nearbyDownedAlly = remember(state.remotePlayers, state.playerX, state.playerY, state.playerRoom) {
        state.remotePlayers.firstOrNull { ally ->
            ally.isDowned && (ally.room == state.playerRoom || hypot(ally.x - state.playerX, ally.y - state.playerY) < 3.6f)
        }
    }

    val inf = rememberInfiniteTransition(label = "hud_rec")
    val recBlink by inf.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "rec_blink"
    )
    val objectives = remember(
        state.currentNight,
        state.fridgeRaided,
        state.friendsFridgeRaided,
        state.tvDistracted,
        state.candiesCollectedTotal,
        state.routerHacked,
        state.microwaveUsed,
        state.breakerFixed,
        state.drawerLooted,
        state.enzoExpelledCount,
        state.parentsBedCleibitosCount,
        state.carKeysCollected,
        state.isFireAlarmActive,
        state.energyDrinkUsed,
        state.ifoodCollected,
        state.arcadePlayed,
        state.playerRoom,
        state.timeMinutes
    ) { NightObjectivesHelper.getObjectives(state) }

    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid)) {
        // 1. REAL-TIME FIRST-PERSON 3D VIEWPORT
        FirstPerson3DViewport(
            state = state,
            onLookDelta = { dyaw, dpitch -> viewModel.onLookDelta(dyaw, dpitch) },
            modifier = Modifier.fillMaxSize()
        )

        // Enzo center-screen face overlay renders beneath HUD controls so movement/look inputs still register!
        if (state.newBrotherActive) {
            EnzoMonsterOverlay(state, viewModel)
        }
        if (state.isSleepParalyzed) {
            SleepParalysisOverlay(state)
        }

        // 2. ANALOG CAMCORDER HUD
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // TOP-LEFT: VHS Clock, Minimap & Live Night Objectives Checklist
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .background(HorrorVoid.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
                        .border(1.dp, HorrorBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.navigateTo("MAIN_MENU") },
                        modifier = Modifier.size(48.dp).testTag("hud_exit_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Sair", tint = TextPrimary)
                    }
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(VhsRed.copy(alpha = recBlink)))
                    Column {
                        val clockStr = if (state.sanity < 38f && state.glitchTick % 3 == 0) "03:?? AM" else formatVhsClock(state.timeMinutes)
                        Text(
                            text = clockStr,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (state.sanity < 38f) VhsRed else TextPrimary
                        )
                        Text(
                            text = "NOITE ${state.currentNight}/10 • ${state.playerRoom.title.uppercase()}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = PhosphorCyan
                        )
                    }
                    if (state.difficulty == Difficulty.BABY) {
                        Text(
                            text = "BEBÊ",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = PhosphorGreen,
                            modifier = Modifier
                                .background(PhosphorGreen.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                    if (showMinimap) {
                        HouseMinimap2D(
                            state = state,
                            modifier = Modifier
                                .size(width = 136.dp, height = 110.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, PhosphorCyan.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .clickable { showMinimap = false }
                                .testTag("tactical_minimap")
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .background(HorrorVoid.copy(alpha = 0.78f), RoundedCornerShape(8.dp))
                                .border(1.dp, HorrorBorder, RoundedCornerShape(8.dp))
                                .clickable { showMinimap = true }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("MAPA 3D", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = PhosphorCyan)
                        }
                    }

                    // Compact Live Night Objective Tracker
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HorrorVoid.copy(alpha = 0.78f)),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.width(210.dp)
                    ) {
                        Column(modifier = Modifier.padding(7.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "OBJETIVOS NOITE ${state.currentNight}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberWarning
                            )
                            objectives.forEach { obj ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        imageVector = if (obj.completed) Icons.Default.CheckCircle else Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = if (obj.completed) PhosphorGreen else TextSecondary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = obj.label,
                                        fontSize = 9.sp,
                                        color = if (obj.completed) PhosphorGreen else TextPrimary,
                                        lineHeight = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }

                state.enzoGuidanceText?.let { guide ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HorrorVoid.copy(alpha = 0.85f)),
                        border = BorderStroke(1.dp, PhosphorCyan),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.width(290.dp)
                    ) {
                        Text(guide, fontSize = 10.sp, color = PhosphorCyan, modifier = Modifier.padding(8.dp))
                    }
                }
            }

            // TOP-RIGHT: Telemetry Bars (Battery, Stamina, Hunger, Noise, Coins, Candy, Mic)
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .background(HorrorVoid.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
                        .border(1.dp, HorrorBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatBarBadge("BAT", "${state.battery.toInt()}%", state.battery / 100f, if (state.battery < 25f) VhsRed else PhosphorGreen)
                    StatBarBadge("STM", "${state.stamina.toInt()}%", state.stamina / 100f, PhosphorCyan)
                    StatBarBadge("SAN", "${state.sanity.toInt()}%", state.sanity / 100f, if (state.sanity < 40f) VhsRed else GhostViolet)
                    StatBarBadge("FOME", "${state.hunger.toInt()}%", state.hunger / 100f, if (state.hunger > 75f) VhsRed else AmberWarning)
                    StatBarBadge("SEDE", "${state.thirst.toInt()}%", state.thirst / 100f, if (state.thirst > 70f) VhsRed else PhosphorCyan)
                    StatBarBadge("SOM", "${state.noiseLevel.toInt()}", state.noiseLevel / 100f, if (state.noiseLevel > 55f) VhsRed else PhosphorCyan)

                    Column(horizontalAlignment = Alignment.End) {
                        Text("BALAS: ${state.candies}", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = TextPrimary)
                        Text("MOEDAS: ${state.coins}", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = AmberWarning)
                    }

                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (state.isMicMuted) HorrorCard else VhsRed.copy(alpha = 0.25f))
                            .border(1.dp, if (state.isMicMuted) HorrorBorder else VhsRed, RoundedCornerShape(8.dp))
                            .clickable { viewModel.toggleMicMute() }
                            .padding(horizontal = 8.dp)
                            .testTag("hud_mic_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.isMicMuted) "MIC OFF" else "${state.voiceChatDbLevel.toInt()}dB",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (state.isMicMuted) TextSecondary else PhosphorGreen
                        )
                    }
                }

                if (state.phoneRinging) {
                    Text(
                        text = "TELEFONE DA SALA TOCANDO! ATENDA EM ${state.phoneRingTimer}s",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = AmberWarning,
                        modifier = Modifier
                            .background(HorrorVoid.copy(alpha = 0.88f), RoundedCornerShape(6.dp))
                            .border(1.5.dp, AmberWarning, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (state.radioHaunting) {
                    Text(
                        text = "RÁDIO DA SALA CHIANDO! DESLIGUE PARA POUPAR SANIDADE",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = AmberWarning,
                        modifier = Modifier
                            .background(HorrorVoid.copy(alpha = 0.88f), RoundedCornerShape(6.dp))
                            .border(1.dp, AmberWarning, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (state.isBlackout) {
                    Text(
                        text = "APAGÃO! RELIGUE O DISJUNTOR NO PORÃO",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = VhsRed,
                        modifier = Modifier
                            .background(HorrorVoid.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                            .border(1.dp, VhsRed, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (state.isGrandmaAwake) {
                    Text(
                        text = "VOVÓ ACORDADA! ATRAINDO A CASA!",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = VhsRed,
                        modifier = Modifier
                            .background(HorrorVoid.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                            .border(1.dp, VhsRed, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // TOP-CENTER: Real-Time Co-op Help Notification Banner
            state.coopHelpBanner?.let { banner ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = HorrorObsidian.copy(alpha = 0.94f)),
                    border = BorderStroke(1.5.dp, PhosphorGreen),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp)
                        .clickable { viewModel.clearCoopBanner() }
                        .testTag("coop_help_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = PhosphorGreen, modifier = Modifier.size(16.dp))
                        Text(banner, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PhosphorGreen)
                    }
                }
            }

            // CENTER CROSSHAIR, NEARBY ALLY RESCUE & 3D INTERACT PROMPT
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                state.jumpFeedbackText?.let { fb ->
                    Text(
                        text = fb,
                        fontFamily = OswaldFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = PhosphorGreen,
                        modifier = Modifier
                            .background(HorrorVoid.copy(alpha = 0.78f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (state.nearbyProp != null || nearbyDownedAlly != null) AmberWarning else Color.White.copy(alpha = 0.7f))
                )

                nearbyDownedAlly?.let { ally ->
                    Button(
                        onClick = { viewModel.rescueTeammate(ally.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("rescue_nearby_ally_button")
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = HorrorVoid, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "RESGATAR ${ally.name.uppercase()} (+3 MOEDAS)",
                            color = HorrorVoid,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }

                state.nearbyProp?.let { prop ->
                    Button(
                        onClick = { viewModel.interactWithNearbyProp() },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("interact_prop_button")
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, tint = HorrorVoid, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "INTERAGIR: ${prop.type.label.uppercase()}",
                            color = HorrorVoid,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // BOTTOM-LEFT: Virtual Joystick + Sprint & Door Lock
            Row(
                modifier = Modifier.align(Alignment.BottomStart),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VirtualJoystick(
                    onMove = { dx, dy -> viewModel.setMoveInput(dx, dy) },
                    modifier = Modifier.testTag("virtual_joystick")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { viewModel.toggleSprint() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isSprinting) AmberWarning else HorrorSurface.copy(alpha = 0.85f),
                            contentColor = if (state.isSprinting) HorrorVoid else TextPrimary
                        ),
                        border = BorderStroke(1.dp, if (state.isSprinting) AmberWarning else HorrorBorder),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("sprint_button")
                    ) {
                        Text(if (state.isSprinting) "CORRENDO" else "ANDAR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    if (state.playerRoom == Room.BEDROOM) {
                        Button(
                            onClick = { viewModel.toggleDoor() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isDoorClosed) VhsRed else HorrorSurface.copy(alpha = 0.85f)
                            ),
                            border = BorderStroke(1.dp, if (state.isDoorClosed) VhsRed else HorrorBorder),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("toggle_door_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (state.isDoorClosed) "TRANCADA" else "TRANCAR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // BOTTOM-RIGHT: Material-Icon Action Dock (ZERO Buggy Emojis!)
            Column(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (showCoopHelpDrawer && state.isMultiplayer) {
                    CoopHelpDrawerCard(state = state, viewModel = viewModel)
                }

                if (showQuickChatDrawer) {
                    Row(
                        modifier = Modifier
                            .background(HorrorVoid.copy(alpha = 0.90f), RoundedCornerShape(10.dp))
                            .border(1.dp, CoopIndigo, RoundedCornerShape(10.dp))
                            .padding(6.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.sendSosHelpPing()
                                showQuickChatDrawer = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VhsRed),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("quick_sos_button")
                        ) {
                            Text("SOCORRO!", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        listOf("Mãe aqui!", "Tô na cozinha", "Fecha porta!", "Vem resgatar!").forEach { msg ->
                            OutlinedButton(
                                onClick = {
                                    viewModel.sendQuickChat(msg)
                                    showQuickChatDrawer = false
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(msg, fontSize = 10.sp, color = PhosphorCyan)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HudIconTile(
                        icon = Icons.Default.Star,
                        label = if (state.isFlashlightOn) "LUZ ON" else "LUZ OFF",
                        active = state.isFlashlightOn,
                        activeColor = AmberWarning,
                        onClick = { viewModel.toggleFlashlight() },
                        tag = "hud_flashlight_button"
                    )
                    HudIconTile(
                        icon = Icons.Default.Search,
                        label = if (state.unreadMessages > 0) "TAB (${state.unreadMessages})" else "TABLET",
                        active = state.unreadMessages > 0,
                        activeColor = PhosphorCyan,
                        onClick = { viewModel.turnPhoneOn() },
                        tag = "hud_monitor_button"
                    )
                    HudIconTile(
                        icon = Icons.Default.PlayArrow,
                        label = "PULO 3D",
                        active = state.isJumping,
                        activeColor = PhosphorGreen,
                        onClick = { viewModel.jumpGtaStyle() },
                        tag = "hud_jump_button"
                    )
                    HudIconTile(
                        icon = Icons.Default.Notifications,
                        label = if (state.distractCooldown == 0) "DISTRAIR" else "DIST (${state.distractCooldown}s)",
                        active = state.distractCooldown == 0,
                        activeColor = AmberWarning,
                        onClick = { viewModel.triggerDistraction() },
                        tag = "hud_distract_button"
                    )
                    HudIconTile(
                        icon = Icons.Default.Warning,
                        label = "BARULHO",
                        active = false,
                        activeColor = VhsRed,
                        onClick = { viewModel.makeLoudNoise() },
                        tag = "hud_noise_button"
                    )
                    if (state.sanityMeds > 0) {
                        HudIconTile(
                            icon = Icons.Default.Favorite,
                            label = "CALM (${state.sanityMeds})",
                            active = state.sanity < 55f,
                            activeColor = PhosphorCyan,
                            onClick = { viewModel.takeSanityMeds() },
                            tag = "hud_sanity_meds_button"
                        )
                    }
                    if (state.noiseLures > 0) {
                        HudIconTile(
                            icon = Icons.Default.Warning,
                            label = "ISCA (${state.noiseLures})",
                            active = false,
                            activeColor = AmberWarning,
                            onClick = { viewModel.throwFirecrackerLure() },
                            tag = "hud_firecracker_button"
                        )
                    }
                    if (state.hasNightVision) {
                        HudIconTile(
                            icon = Icons.Default.Search,
                            label = if (state.isNightVisionActive) "NV ON" else "NV OFF",
                            active = state.isNightVisionActive,
                            activeColor = PhosphorGreen,
                            onClick = { viewModel.toggleNightVision() },
                            tag = "hud_night_vision_button"
                        )
                    }
                    if (state.isMultiplayer) {
                        HudIconTile(
                            icon = Icons.Default.Favorite,
                            label = if (anyDownedAlly) "RESGATE!" else "AJUDAR",
                            active = showCoopHelpDrawer || anyDownedAlly,
                            activeColor = if (anyDownedAlly) VhsRed else PhosphorGreen,
                            onClick = {
                                showCoopHelpDrawer = !showCoopHelpDrawer
                                if (showCoopHelpDrawer) showQuickChatDrawer = false
                            },
                            tag = "hud_coop_help_button"
                        )
                        HudIconTile(
                            icon = Icons.Default.Call,
                            label = "CHAT",
                            active = showQuickChatDrawer,
                            activeColor = CoopIndigo,
                            onClick = {
                                showQuickChatDrawer = !showQuickChatDrawer
                                if (showQuickChatDrawer) showCoopHelpDrawer = false
                            },
                            tag = "hud_quick_chat_button"
                        )
                    }
                }
            }
        }

        // Downed & Hiding Overlays
        if (state.isDowned) {
            DownedStatusOverlay(state = state, viewModel = viewModel)
        } else if (state.isHidingInCloset) {
            HidingStatusOverlay("ESCONDIDO NO ARMÁRIO", "Aguarde em silêncio até a família sair do corredor.", { viewModel.toggleCloset() }, "leave_closet_button")
        } else if (state.isHidingUnderParentsBed) {
            HidingStatusOverlay("DEBAIXO DA CAMA DOS PAIS", "Cleibitos removidos! Esconderijo seguro.", { viewModel.toggleParentsBedHiding() }, "leave_parents_bed_button")
        }

        if (state.momCheckingPC) MomCheckingPCOverlay(state, viewModel)
        else if (state.sisterEncounter) SisterEncounterOverlay(state, viewModel)
        else if (state.brotherEncounter) BrotherEncounterOverlay(state, viewModel)

        if (state.isPhoneOn) MonitorOverlay(state, viewModel)

        state.activeLoreTape?.let { tape ->
            LoreTapeOverlay(tape = tape, onDismiss = { viewModel.closeLoreTape() })
        }

        if (state.showPsychVideoFlash) {
            VideoJumpscarePlayer(
                videoResId = R.raw.jumpscare_psychological,
                tagLabel = "ALUCINAÇÃO CRÍTICA • SANIDADE BAIXA",
                onFinished = { viewModel.dismissPsychVideoFlash() }
            )
        }

        when {
            state.inFridgeGame -> FridgeRaidOverlay(state, viewModel)
            state.inHeartbeatGame -> HeartbeatRhythmOverlay(state, viewModel)
            state.inMicrowaveGame -> MicrowaveOverlay(state, viewModel)
            state.inBreakerGame -> BreakerBoxOverlay(state, viewModel)
            state.inSisterCandyGame -> SisterCandyOverlay(state, viewModel)
            state.inRouterHackGame -> RouterHackOverlay(state, viewModel)
            state.inParentsDrawerGame -> ParentsDrawerOverlay(state, viewModel)
            state.inCleibitoHuntGame -> CleibitoHuntOverlay(state, viewModel)
            state.showEscapeScreen -> EscapeConfirmationOverlay(viewModel)
            state.inChaseGame -> WindowChaseOverlay(state, viewModel)
        }
    }
}

@Composable
private fun CoopHelpDrawerCard(state: GameState, viewModel: GameViewModel) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HorrorObsidian.copy(alpha = 0.94f)),
        border = BorderStroke(1.5.dp, PhosphorGreen),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .width(350.dp)
            .heightIn(max = 225.dp)
            .testTag("coop_help_drawer")
    ) {
        Column(
            modifier = Modifier
                .padding(10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = { viewModel.distractFamilyForTeammates() },
                    enabled = state.coopDistractCooldown == 0,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("coop_distract_button")
                ) {
                    Text(
                        text = if (state.coopDistractCooldown == 0) "ATRAIR FAMÍLIA" else "ISCA (${state.coopDistractCooldown}s)",
                        color = HorrorVoid,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = { viewModel.sendSosHelpPing() },
                    colors = ButtonDefaults.buttonColors(containerColor = VhsRed),
                    modifier = Modifier.weight(0.8f).defaultMinSize(minHeight = 48.dp).testTag("coop_sos_button")
                ) {
                    Text("PEDIR SOS", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (state.remotePlayers.isEmpty()) {
                Text("Nenhum outro jogador conectado na sala.", fontSize = 11.sp, color = TextSecondary)
            } else {
                state.remotePlayers.forEach { ally ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HorrorSurface),
                        border = BorderStroke(1.dp, if (ally.isDowned) VhsRed else CoopIndigo),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${ally.name} • ${ally.room.title}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (ally.isDowned) VhsRed else PhosphorCyan
                                )
                                Text(
                                    text = if (ally.isDowned) "CAÍDO!" else "BAT ${ally.battery}% • FOME ${ally.hunger}%",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.sp,
                                    color = if (ally.isDowned) VhsRed else TextSecondary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (ally.isDowned) {
                                    Button(
                                        onClick = { viewModel.rescueTeammate(ally.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("rescue_${ally.id}_button")
                                    ) {
                                        Text("RESGATAR", color = HorrorVoid, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { viewModel.sendBatteryToTeammate(ally.id) },
                                    border = BorderStroke(1.dp, PhosphorGreen),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) { Text("+20% BAT", fontSize = 10.sp, color = PhosphorGreen) }

                                OutlinedButton(
                                    onClick = { viewModel.sendFoodToTeammate(ally.id) },
                                    border = BorderStroke(1.dp, AmberWarning),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) { Text("LANCHE", fontSize = 10.sp, color = AmberWarning) }

                                OutlinedButton(
                                    onClick = { viewModel.sendCandyToTeammate(ally.id) },
                                    border = BorderStroke(1.dp, PhosphorCyan),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) { Text("+1 BALA", fontSize = 10.sp, color = PhosphorCyan) }

                                OutlinedButton(
                                    onClick = { viewModel.calmTeammate(ally.id) },
                                    border = BorderStroke(1.dp, GhostViolet),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) { Text("ACALMAR", fontSize = 10.sp, color = GhostViolet) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownedStatusOverlay(state: GameState, viewModel: GameViewModel) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VhsRed.copy(alpha = 0.28f))
            .background(HorrorVoid.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = HorrorObsidian),
            border = BorderStroke(2.dp, VhsRed),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.width(380.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = VhsRed, modifier = Modifier.size(34.dp))
                Text(
                    text = "VOCÊ CAIU! RESGATE EM ${state.downedTimerSeconds}s",
                    fontFamily = OswaldFontFamily,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = VhsRed
                )
                Text(
                    text = "Você está caído em ${state.playerRoom.title}. Um amigo pode clicar em RESGATAR pelo HUD ou chegar perto para salvar você!",
                    fontSize = 12.sp,
                    color = TextPrimary
                )
                Button(
                    onClick = { viewModel.sendSosHelpPing() },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("downed_sos_button")
                ) {
                    Text("CHAMAR SOCORRO DO ESQUADRÃO", color = HorrorVoid, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StatBarBadge(label: String, value: String, progress: Float, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(50.dp)) {
        Text("$label $value", fontFamily = JetBrainsMonoFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = color)
        Spacer(modifier = Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = color,
            trackColor = HorrorCard,
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
        )
    }
}

@Composable
private fun HudIconTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    tag: String
) {
    Column(
        modifier = Modifier
            .defaultMinSize(minWidth = 54.dp, minHeight = 54.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) activeColor.copy(alpha = 0.25f) else HorrorVoid.copy(alpha = 0.82f))
            .border(1.5.dp, if (active) activeColor else HorrorBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = if (active) activeColor else TextPrimary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, fontFamily = JetBrainsMonoFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (active) activeColor else TextPrimary)
    }
}

@Composable
fun VirtualJoystick(onMove: (Float, Float) -> Unit, modifier: Modifier = Modifier) {
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }
    val maxRadius = 64f

    Box(
        modifier = modifier
            .size(116.dp)
            .clip(CircleShape)
            .background(HorrorVoid.copy(alpha = 0.65f))
            .border(2.dp, PhosphorCyan.copy(alpha = 0.45f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { knobX = 0f; knobY = 0f; onMove(0f, 0f) },
                    onDragCancel = { knobX = 0f; knobY = 0f; onMove(0f, 0f) }
                ) { change, dragAmount ->
                    change.consume()
                    val nx = knobX + dragAmount.x
                    val ny = knobY + dragAmount.y
                    val dist = hypot(nx, ny)
                    if (dist > maxRadius) {
                        knobX = (nx / dist) * maxRadius
                        knobY = (ny / dist) * maxRadius
                    } else {
                        knobX = nx; knobY = ny
                    }
                    onMove(knobX / maxRadius, knobY / maxRadius)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                .size(48.dp)
                .clip(CircleShape)
                .background(PhosphorCyan.copy(alpha = 0.8f))
                .border(2.dp, TextPrimary, CircleShape)
        )
    }
}

@Composable
fun HouseMinimap2D(state: GameState, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.background(HorrorVoid.copy(alpha = 0.88f))) {
        val tileW = size.width / WorldMap3D.MAP_WIDTH.toFloat()
        val tileH = size.height / WorldMap3D.MAP_HEIGHT.toFloat()

        for (y in 0 until WorldMap3D.MAP_HEIGHT) {
            for (x in 0 until WorldMap3D.MAP_WIDTH) {
                val tile = WorldMap3D.getTile(x, y, state.isDoorClosed)
                if (tile != 0) {
                    val col = when (tile) {
                        9 -> VhsRed
                        8 -> PhosphorCyan
                        7 -> Color(0xFF14532D)
                        11 -> Color(0xFF7F1D1D)
                        12 -> AmberWarning.copy(alpha = 0.55f)
                        else -> Color(0xFF334155)
                    }
                    drawRect(col, topLeft = Offset(x * tileW, y * tileH), size = Size(tileW + 0.5f, tileH + 0.5f))
                }
            }
        }

        state.npcs.forEach { npc ->
            val showDot = !npc.type.isHostile || state.difficulty == Difficulty.BABY || state.currentNight == 2
            if (showDot) {
                drawCircle(
                    color = if (npc.type.isHostile) VhsRed else PhosphorGreen,
                    radius = 3.2f,
                    center = Offset(npc.x * tileW, npc.y * tileH)
                )
            }
        }

        if (state.isMultiplayer && state.isMultiplayerConnected) {
            val allies = state.remotePlayers.ifEmpty { listOf(state.coopPlayer) }
            allies.forEach { ally ->
                val center = Offset(ally.x * tileW, ally.y * tileH)
                if (ally.isDowned) {
                    drawCircle(VhsRed, radius = 6.5f, center = center)
                    drawCircle(AmberWarning, radius = 3.2f, center = center)
                } else {
                    drawCircle(CoopIndigo, radius = 4.2f, center = center)
                }
            }
        }

        val px = state.playerX * tileW
        val py = state.playerY * tileH
        drawCircle(AmberWarning, radius = 4.5f, center = Offset(px, py))
        drawLine(AmberWarning, start = Offset(px, py), end = Offset(px + cos(state.playerYaw) * 10f, py + sin(state.playerYaw) * 10f), strokeWidth = 2.5f)
    }
}

@Composable
private fun HidingStatusOverlay(title: String, subtitle: String, onLeave: () -> Unit, tag: String) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = HorrorObsidian), border = BorderStroke(2.dp, CoopIndigo), shape = RoundedCornerShape(16.dp), modifier = Modifier.width(360.dp)) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, fontFamily = OswaldFontFamily, fontSize = 22.sp, color = PhosphorCyan)
                Text(subtitle, fontSize = 13.sp, color = TextSecondary)
                Button(onClick = onLeave, colors = ButtonDefaults.buttonColors(containerColor = CoopIndigo), modifier = Modifier.fillMaxWidth().height(48.dp).testTag(tag)) {
                    Text("SAIR DO ESCONDERIJO", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun formatVhsClock(minutes: Int): String {
    val h = (minutes / 60) % 24
    val m = minutes % 60
    return String.format(java.util.Locale.US, "%02d:%02d AM", h, m)
}
