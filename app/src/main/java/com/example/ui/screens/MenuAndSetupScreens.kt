package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.engine.ChineloVectorIcon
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VhsRed
import com.example.R
import com.example.ui.components.VideoJumpscarePlayer
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.NightObjectivesHelper

private fun npcTacticalBio(type: NpcType): String = when (type) {
    NpcType.MOM -> "Patrulha com chinelo 3D giratório. Ouve gritos no microfone e persegue rápido!"
    NpcType.DAD -> "Inspeciona o computador, lanterna forte e vigia o corredor e a garagem."
    NpcType.GRANDPA -> "Anda devagar pela sala, mas guarda os corredores do andar térreo."
    NpcType.GRANDMA -> "Dorme no quarto da irmã — barulho alto acorda ela e atrai a casa toda!"
    NpcType.OLDER_BROTHER -> "Aliado estratégico: ajuda no esconderijo, radar da família e lanches."
    NpcType.SISTER -> "Vigia o corredor com pirulito gigante; aceite dar 1 bala para silenciá-la."
    NpcType.LITTLE_BROTHER_ENZO -> "Monstro da Inteligência caótico! Guia na Noite 2 e assusta nas outras."
    NpcType.COOP_FRIEND -> "Parceiro online em nuvem: resgata você em 30s e compartilha bateria e comida."
}

@Composable
fun MainMenuScreen(state: GameState, viewModel: GameViewModel) {
    val inf = rememberInfiniteTransition(label = "vhs_pulse")
    val recAlpha by inf.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(720), RepeatMode.Reverse),
        label = "rec_alpha"
    )
    val selectedNightCfg = NightObjectivesHelper.configFor(state.currentNight)
    var showcaseNpc by remember { mutableStateOf(NpcType.MOM) }
    var previewVideoResId by remember { mutableStateOf<Int?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HorrorVoid)
    ) {
        Horror3DMenuBackdrop(accentColor = showcaseNpc.accentColor)

        if (state.showLocationPermissionDialog) {
            LocationPermissionRequestDialog(state = state, viewModel = viewModel)
        }

        if (previewVideoResId != null) {
            VideoJumpscarePlayer(
                videoResId = previewVideoResId!!,
                tagLabel = "PRÉVIA DO VÍDEO JUMPSCARE 3D",
                onFinished = { previewVideoResId = null }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Column: Command Terminal + 10-Night Selector + Primary Actions
            Column(
                modifier = Modifier
                    .weight(1.32f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(VhsRed.copy(alpha = recAlpha))
                        )
                        Text(
                            text = "VHS #03 • TERROR PSICOLÓGICO • VÍDEO JUMPSCARE",
                            style = MaterialTheme.typography.labelSmall,
                            color = VhsRed,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }

                    Row(
                        modifier = Modifier
                            .background(HorrorCard.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                            .border(1.dp, PhosphorCyan.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = PhosphorGreen, modifier = Modifier.size(13.dp))
                        Text(
                            text = state.activeCloudUserName.ifBlank { "Sobrevivente" },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "TRÊS DA MANHÃ NA MÃE",
                        fontFamily = OswaldFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 31.sp,
                        letterSpacing = 1.5.sp,
                        color = TextPrimary
                    )
                    ChineloVectorIcon(size = 34.dp)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "SELETOR DE NOITES (10 MISSÕES EM 3D):",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = PhosphorCyan
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NIGHT_CAMPAIGNS.forEach { cfg ->
                        val isNight11 = cfg.nightNumber == 11
                        val isLockedSecret11 = isNight11 && !state.unlockedSecretNight11
                        val isSel = state.currentNight == cfg.nightNumber
                        val cardBg = when {
                            isLockedSecret11 -> HorrorCard.copy(alpha = 0.40f)
                            isSel && isNight11 -> Color(0xFF581C87).copy(alpha = 0.55f)
                            isSel -> VhsRed.copy(alpha = 0.28f)
                            isNight11 -> Color(0xFF3B0764).copy(alpha = 0.50f)
                            else -> HorrorSurface.copy(alpha = 0.92f)
                        }
                        val cardBorder = when {
                            isLockedSecret11 -> HorrorBorder.copy(alpha = 0.45f)
                            isSel && isNight11 -> PhosphorCyan
                            isSel -> VhsRed
                            isNight11 -> AmberWarning.copy(alpha = 0.7f)
                            else -> HorrorBorder
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = cardBg),
                            border = BorderStroke(if (isSel) 2.dp else 1.dp, cardBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .width(138.dp)
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable {
                                    if (isLockedSecret11) {
                                        viewModel.audioManager.playGlitchBeep()
                                    } else {
                                        viewModel.selectNight(cfg.nightNumber)
                                    }
                                }
                                .testTag("night_${cfg.nightNumber}_card")
                        ) {
                            Column(modifier = Modifier.padding(9.dp)) {
                                Text(
                                    text = when {
                                        isLockedSecret11 -> "NOITE 11 (???)"
                                        isNight11 -> "NOITE SECRETA 11"
                                        else -> "NOITE ${cfg.nightNumber}"
                                    },
                                    fontFamily = OswaldFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isLockedSecret11 -> TextMuted
                                        isNight11 -> if (isSel) PhosphorCyan else AmberWarning
                                        isSel -> VhsRed
                                        else -> PhosphorCyan
                                    }
                                )
                                Text(
                                    text = if (isLockedSecret11) "Atrás da Geladeira" else cfg.title,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLockedSecret11) TextMuted else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = HorrorCard.copy(alpha = 0.88f)),
                    border = BorderStroke(1.dp, PhosphorCyan.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NOITE ${selectedNightCfg.nightNumber}: ${selectedNightCfg.title.uppercase()}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberWarning
                            )
                            Text(
                                text = selectedNightCfg.objectiveSummary,
                                fontSize = 12.sp,
                                color = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilterChip(
                            selected = state.difficulty == Difficulty.BABY,
                            onClick = {
                                viewModel.setDifficulty(
                                    if (state.difficulty == Difficulty.BABY) Difficulty.SURVIVOR else Difficulty.BABY
                                )
                            },
                            label = { Text("MODO BEBÊ", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("baby_mode_chip"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PhosphorGreen,
                                selectedLabelColor = HorrorVoid
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { viewModel.startGame() },
                        colors = ButtonDefaults.buttonColors(containerColor = VhsRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("play_solo_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Jogar Noite ${state.currentNight}")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.currentNight == 11) "JOGAR MUNDO BUGADO (11)" else "INICIAR NOITE ${state.currentNight}",
                            fontFamily = OswaldFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    Button(
                        onClick = { viewModel.navigateTo("MULTIPLAYER_SETUP") },
                        colors = ButtonDefaults.buttonColors(containerColor = CoopIndigo),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(52.dp)
                            .testTag("multiplayer_button")
                    ) {
                        Icon(Icons.Default.Person, contentDescription = "Multiplayer")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "COOP ONLINE",
                            fontFamily = OswaldFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.navigateTo("SETTINGS") },
                        border = BorderStroke(1.dp, HorrorBorder),
                        modifier = Modifier.weight(0.95f).height(48.dp).testTag("settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Dificuldade", tint = TextPrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(state.difficulty.title, color = TextPrimary, fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.audioManager.playJumpscareAlarm()
                            previewVideoResId = if (showcaseNpc == NpcType.LITTLE_BROTHER_ENZO || showcaseNpc == NpcType.SISTER) {
                                R.raw.jumpscare_psychological
                            } else {
                                R.raw.jumpscare_mom
                            }
                        },
                        border = BorderStroke(1.dp, VhsRed),
                        modifier = Modifier.weight(0.95f).height(48.dp).testTag("preview_video_jumpscare_button")
                    ) {
                        Text("JUMPSCARE VÍDEO", color = VhsRed, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { viewModel.navigateTo("TUTORIAL") },
                        border = BorderStroke(1.dp, HorrorBorder),
                        modifier = Modifier.weight(0.75f).height(48.dp).testTag("tutorial_button")
                    ) {
                        Icon(Icons.Default.Info, contentDescription = "Manual", tint = PhosphorCyan)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Manual", color = PhosphorCyan, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = { viewModel.navigateTo("CREDITS") },
                        border = BorderStroke(1.dp, HorrorBorder),
                        modifier = Modifier.weight(0.75f).height(48.dp).testTag("credits_button")
                    ) {
                        Icon(Icons.Default.Star, contentDescription = "Elenco 3D", tint = AmberWarning)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Elenco", color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }

            // Right Column: LIVE INTERACTIVE 3D CHARACTER INSPECTOR (ZERO STATIC PNGs!)
            Card(
                modifier = Modifier
                    .weight(0.88f)
                    .fillMaxHeight(0.96f),
                colors = CardDefaults.cardColors(containerColor = HorrorSurface.copy(alpha = 0.88f)),
                border = BorderStroke(1.5.dp, showcaseNpc.accentColor.copy(alpha = 0.72f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ELENCO 3D • ${showcaseNpc.displayName.uppercase()}",
                                fontFamily = OswaldFontFamily,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = showcaseNpc.accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "ARRASTE PARA GIRAR 360°",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.sp,
                                color = PhosphorCyan
                            )
                        }
                        Text(
                            text = if (showcaseNpc.isHostile) "HOSTIL" else "ALIADO",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (showcaseNpc.isHostile) VhsRed else PhosphorGreen,
                            modifier = Modifier
                                .background(
                                    if (showcaseNpc.isHostile) VhsRed.copy(alpha = 0.16f) else PhosphorGreen.copy(alpha = 0.16f),
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        showcaseNpc.accentColor.copy(alpha = 0.20f),
                                        HorrorVoid.copy(alpha = 0.94f)
                                    )
                                )
                            )
                            .border(1.dp, HorrorBorder, RoundedCornerShape(12.dp))
                    ) {
                        TurntableCharacter3D(
                            type = showcaseNpc,
                            autoSpinSpeed = 0.017f,
                            isRunning = showcaseNpc == NpcType.MOM || showcaseNpc == NpcType.LITTLE_BROTHER_ENZO,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = npcTacticalBio(showcaseNpc),
                        fontSize = 11.sp,
                        color = TextSecondary,
                        lineHeight = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Interactive 3D Selector Strip for ALL 8 Characters
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NpcType.entries.forEach { npc ->
                            val isChosen = npc == showcaseNpc
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (isChosen) 2.5.dp else 1.dp,
                                        color = if (isChosen) npc.accentColor else HorrorBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { showcaseNpc = npc }
                                    .testTag("showcase_npc_${npc.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                NpcVolumetricBadge3D(type = npc, size = 44.dp, spin360 = isChosen)
                            }
                        }
                    }
                }
            }
        }

        previewVideoResId?.let { vidRes ->
            VideoJumpscarePlayer(
                videoResId = vidRes,
                tagLabel = "PRÉVIA VHS • TERROR PSICOLÓGICO 03:00 AM",
                onFinished = { previewVideoResId = null }
            )
        }
    }
}

@Composable
fun SettingsScreen(state: GameState, viewModel: GameViewModel) {
    val settingsContext = LocalContext.current
    val settingsScope = rememberCoroutineScope()
    val settingsCredManager = remember { CredentialManager.create(settingsContext) }

    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid)) {
        Horror3DMenuBackdrop(accentColor = PhosphorCyan)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { viewModel.navigateTo("MAIN_MENU") },
                        modifier = Modifier.size(48.dp).testTag("settings_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "PAINEL DE DIFICULDADE & ÁUDIO",
                            fontFamily = OswaldFontFamily,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "CALIBRAÇÃO VHS E CONTA GOOGLE",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = PhosphorCyan
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxSize().weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    modifier = Modifier.weight(1.2f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Difficulty.entries.forEach { diff ->
                        val selected = state.difficulty == diff
                        val borderColor = when {
                            selected && diff == Difficulty.BABY -> PhosphorGreen
                            selected && diff == Difficulty.HARD -> VhsRed
                            selected -> PhosphorCyan
                            else -> HorrorBorder
                        }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 58.dp)
                                .clickable { viewModel.setDifficulty(diff) }
                                .testTag("difficulty_${diff.name.lowercase()}"),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) HorrorCard.copy(alpha = 0.95f) else HorrorSurface.copy(alpha = 0.88f)
                            ),
                            border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        diff.title.uppercase(),
                                        fontFamily = OswaldFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = if (selected) borderColor else TextPrimary
                                    )
                                    Text(diff.subtitle, fontSize = 12.sp, color = TextSecondary)
                                }
                                if (selected) {
                                    Text(
                                        "ATIVO",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = borderColor
                                    )
                                }
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.weight(0.9f).fillMaxHeight(),
                    colors = CardDefaults.cardColors(containerColor = HorrorSurface.copy(alpha = 0.90f)),
                    border = BorderStroke(1.dp, HorrorBorder),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("TELEMETRIA DE VOZ & MIC", fontFamily = OswaldFontFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PhosphorCyan)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Voz Narradora & Rádio (TTS)", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Falas do Enzo e avisos da campanha.", color = TextSecondary, fontSize = 11.sp)
                            }
                            Switch(
                                checked = state.ttsEnabled,
                                onCheckedChange = { viewModel.toggleTts() },
                                modifier = Modifier.testTag("tts_switch"),
                                colors = SwitchDefaults.colors(checkedThumbColor = PhosphorCyan)
                            )
                        }

                        Column {
                            Text("Sensibilidade de Grito no Mic: ${state.micSensitivityThreshold.toInt()}%", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Se você gritar acima desse nível, a Mãe ouve imediatamente!", color = TextSecondary, fontSize = 11.sp)
                            Slider(
                                value = state.micSensitivityThreshold,
                                onValueChange = { viewModel.updateMicSensitivityThreshold(it) },
                                valueRange = 55f..98f,
                                colors = SliderDefaults.colors(thumbColor = VhsRed, activeTrackColor = VhsRed),
                                modifier = Modifier.testTag("mic_sensitivity_slider")
                            )
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = HorrorCard),
                            border = BorderStroke(1.dp, CoopIndigo.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (state.isGoogleAuthUser) "CONTA GOOGLE CONECTADA" else "CONTA LOCAL CONECTADA",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PhosphorCyan
                                )
                                Text(state.activeCloudUserName.ifBlank { "Sobrevivente" }, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                OutlinedButton(
                                    onClick = { signOutFromFirebase(settingsContext, settingsCredManager, settingsScope) },
                                    border = BorderStroke(1.dp, VhsRed),
                                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("settings_sign_out_button")
                                ) {
                                    Text("SAIR / TROCAR CONTA", color = VhsRed, fontWeight = FontWeight.Bold, fontSize = 11.sp)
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
fun TutorialScreen(state: GameState, viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid)) {
        Horror3DMenuBackdrop(accentColor = AmberWarning)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            viewModel.audioManager.stopSpeaking()
                            viewModel.navigateTo("MAIN_MENU")
                        },
                        modifier = Modifier.size(48.dp).testTag("tutorial_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = TextPrimary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("MANUAL DE CAMPO 3D (10 NOITES)", fontFamily = OswaldFontFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PhosphorCyan)
                }

                Button(
                    onClick = {
                        viewModel.audioManager.speak(
                            "Bem-vindo a Três da Manhã na Mãe 3D! Use o analógico esquerdo para andar pelos 12 cômodos, arraste na tela para olhar 360 graus, e ajude seus amigos no modo online!",
                            true
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoopIndigo),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("tutorial_voice_button")
                ) {
                    Text("OUVIR MANUAL POR VOZ", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxSize().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Interactive 3D Enzo Guide Diorama
                Card(
                    modifier = Modifier.weight(0.75f).fillMaxHeight(),
                    colors = CardDefaults.cardColors(containerColor = HorrorSurface.copy(alpha = 0.90f)),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("GUIA 3D: ENZO", fontFamily = OswaldFontFamily, fontSize = 16.sp, color = AmberWarning)
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            TurntableCharacter3D(
                                type = NpcType.LITTLE_BROTHER_ENZO,
                                autoSpinSpeed = 0.020f,
                                isRunning = true,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Text("Gire para inspecionar em 3D!", fontFamily = JetBrainsMonoFontFamily, fontSize = 9.sp, color = PhosphorCyan)
                    }
                }

                TutorialCard(
                    title = "CONTROLES 3D",
                    accent = PhosphorCyan,
                    items = listOf(
                        "• Analógico esquerdo: andar pelos 12 cômodos até a Cozinha, Porão e Rua.",
                        "• Só morre se encostarem em você! Use DISTRAIR no HUD para liberar a passagem.",
                        "• Botão amarelo: interagir com 27 objetos 3D (incluindo Pia da Cozinha, Rádio e Espelho).",
                        "• Beba água na Pia da Cozinha para zerar a Sede (SEDE)!"
                    ),
                    modifier = Modifier.weight(1f)
                )
                TutorialCard(
                    title = "TERROR PSICOLÓGICO",
                    accent = VhsRed,
                    items = listOf(
                        "• Sanidade (SAN): cai no escuro, rádio chiando, telefone das 03h e perto de ameaças.",
                        "• ENZO NO CENTRO: aparece a cada 60s reais — fique parado 2s ou perde sanidade!",
                        "• Loja: Calmante Tarja Preta, Visão Noturna e Bombinha."
                    ),
                    modifier = Modifier.weight(1f)
                )
                TutorialCard(
                    title = "COOP & 10 NOITES",
                    accent = PhosphorGreen,
                    items = listOf(
                        "• Noites 1 a 10 com objetivos únicos, Vulto da Madrugada e 5 Fitas VHS.",
                        "• No Multiplayer Online: resgate amigos caídos em 30s!",
                        "• Doe +20% Bateria, Lanche, Balas e Acalme amigos!"
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TutorialCard(title: String, accent: Color, items: List<String>, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxHeight(),
        colors = CardDefaults.cardColors(containerColor = HorrorSurface.copy(alpha = 0.90f)),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, fontFamily = OswaldFontFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = accent)
            items.forEach { line -> Text(text = line, fontSize = 12.sp, color = TextSecondary, lineHeight = 17.sp) }
        }
    }
}

@Composable
fun CreditsScreen(viewModel: GameViewModel) {
    var inspectedNpc by remember { mutableStateOf(NpcType.MOM) }

    Box(
        modifier = Modifier.fillMaxSize().background(HorrorVoid),
        contentAlignment = Alignment.Center
    ) {
        Horror3DMenuBackdrop(accentColor = inspectedNpc.accentColor)

        Card(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(20.dp)
                .widthIn(max = 780.dp),
            colors = CardDefaults.cardColors(containerColor = HorrorSurface.copy(alpha = 0.92f)),
            border = BorderStroke(1.5.dp, CoopIndigo.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(18.dp)
        ) {
            Row(
                modifier = Modifier.padding(22.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Live 3D Cast Turntable
                Column(
                    modifier = Modifier.weight(0.95f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(HorrorVoid.copy(alpha = 0.85f))
                            .border(1.dp, inspectedNpc.accentColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    ) {
                        TurntableCharacter3D(
                            type = inspectedNpc,
                            autoSpinSpeed = 0.018f,
                            isRunning = inspectedNpc == NpcType.MOM,
                            modifier = Modifier.fillMaxSize()
                        )
                        Text(
                            text = inspectedNpc.displayName.uppercase(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = inspectedNpc.accentColor,
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NpcType.entries.forEach { npc ->
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .border(if (npc == inspectedNpc) 2.dp else 1.dp, if (npc == inspectedNpc) npc.accentColor else HorrorBorder, CircleShape)
                                    .clickable { inspectedNpc = npc }
                            ) {
                                NpcVolumetricBadge3D(type = npc, size = 44.dp, spin360 = npc == inspectedNpc)
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1.1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ChineloVectorIcon(size = 44.dp)
                    Text("TRÊS DA MANHÃ NA MÃE • 3D PSICOLÓGICO", fontFamily = OswaldFontFamily, fontSize = 23.sp, fontWeight = FontWeight.Bold, color = VhsRed)
                    Text(
                        text = "Motor 3D First-Person com terror psicológico, sede na pia da cozinha, Enzo estátua, jumpscare em vídeo VHS, 12 cômodos, 27 objetos interativos, 5 fitas perdidas, 10 noites, Loja e Multiplayer Online Real via Firebase.",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    Text(npcTacticalBio(inspectedNpc), fontSize = 11.sp, color = PhosphorCyan)
                    Text("Toque nos rostos 3D ao lado ou arraste o modelo para girar!", fontSize = 10.sp, color = TextMuted)
                    Button(
                        onClick = { viewModel.navigateTo("MAIN_MENU") },
                        colors = ButtonDefaults.buttonColors(containerColor = VhsRed),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("credits_back_button")
                    ) {
                        Text("VOLTAR AO MENU", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationPermissionRequestDialog(state: GameState, viewModel: GameViewModel) {
    var customStreetInput by remember { mutableStateOf("Rua das Palmeiras") }
    var customNeighborhoodInput by remember { mutableStateOf("Centro") }
    var customCityInput by remember { mutableStateOf("São Paulo") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.82f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = HorrorObsidian),
            border = BorderStroke(2.dp, PhosphorCyan),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "PERMISSÃO DE LOCALIZAÇÃO (NOITE 2)",
                    fontFamily = OswaldFontFamily,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = PhosphorCyan
                )
                Text(
                    text = "Para construir a Rua Escura da Noite 2 exatamente igual à sua rua real (com a padaria da esquina, placa com o nome real e postes de luz), o aplicativo solicita permissão de acesso à sua localização geográfica em tempo real.",
                    fontSize = 12.sp,
                    color = TextPrimary
                )

                if (state.isManualStreetInputDialog) {
                    androidx.compose.material3.OutlinedTextField(
                        value = customStreetInput,
                        onValueChange = { customStreetInput = it },
                        label = { Text("Nome da sua Rua (Ex: Rua XV de Novembro)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = customNeighborhoodInput,
                        onValueChange = { customNeighborhoodInput = it },
                        label = { Text("Bairro / Cidade") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.setUserLocation(customStreetInput, customNeighborhoodInput, customCityInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("CONFIRMAR MINHA RUA REAL", fontWeight = FontWeight.Bold, color = HorrorVoid)
                    }
                } else {
                    Button(
                        onClick = {
                            viewModel.setUserLocation("Rua 3 de Outubro", "Vila Mariana", "São Paulo")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VhsRed),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PERMITIR LOCALIZAÇÃO REAL", fontFamily = OswaldFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }

                    OutlinedButton(
                        onClick = { viewModel.toggleManualStreetInput() },
                        border = BorderStroke(1.dp, PhosphorCyan),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("DIGITAR NOME DA MINHA RUA MANUALMENTE", color = PhosphorCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = { viewModel.dismissLocationDialog() },
                    border = BorderStroke(1.dp, HorrorBorder),
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) {
                    Text("JOGAR COM RUA PADRÃO DA MEIA-NOITE", color = TextSecondary, fontSize = 11.sp)
                }
            }
        }
    }
}
