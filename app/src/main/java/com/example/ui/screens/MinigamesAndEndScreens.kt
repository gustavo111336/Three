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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.Chinelo3DStage
import com.example.engine.Horror3DMenuBackdrop
import com.example.engine.NpcVolumetricBadge3D
import com.example.engine.TurntableCharacter3D
import com.example.model.FRIDGE_MENU
import com.example.model.GameState
import com.example.model.LoreTape
import com.example.model.NpcType
import com.example.ui.components.VideoJumpscarePlayer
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
import com.example.ui.theme.VhsCrimson
import com.example.ui.theme.VhsRed
import com.example.viewmodel.GameViewModel
import kotlin.math.roundToInt

@Composable
fun FridgeRaidOverlay(state: GameState, viewModel: GameViewModel) {
    Box(
        modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.88f)).safeDrawingPadding().padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = HorrorObsidian),
            border = BorderStroke(2.dp, PhosphorCyan),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxSize(0.95f)
        ) {
            Row(modifier = Modifier.fillMaxSize().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(modifier = Modifier.weight(1.2f).fillMaxHeight()) {
                    Text(
                        text = if (state.activeFridgeIsFriends) "GELADEIRA DOS AMIGOS" else "ASSALTO À GELADEIRA",
                        fontFamily = OswaldFontFamily,
                        fontSize = 20.sp,
                        color = PhosphorCyan
                    )
                    Text("Escolha um item delicioso sem fazer barulho excessivo!", fontSize = 11.sp, color = TextSecondary)
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        items(FRIDGE_MENU) { item ->
                            val selected = state.selectedFridgeItem?.id == item.id
                            Card(
                                colors = CardDefaults.cardColors(containerColor = if (selected) PhosphorCyan.copy(alpha = 0.2f) else HorrorSurface),
                                border = BorderStroke(1.dp, if (selected) PhosphorCyan else HorrorBorder),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable { viewModel.selectFridgeItem(item) }
                                    .testTag("fridge_item_${item.id}")
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.tag,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AmberWarning,
                                            modifier = Modifier.background(AmberWarning.copy(alpha = 0.16f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 4.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(item.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TextPrimary)
                                            Text(item.description, fontSize = 10.sp, color = TextSecondary)
                                        }
                                    }
                                    Text("-${item.hungerRestore.toInt()}% FOME", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = PhosphorGreen)
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(0.9f).fillMaxHeight().background(HorrorSurface, RoundedCornerShape(12.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("BARULHO NA PORTA: ${state.fridgeNoise.toInt()}%", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = if (state.fridgeNoise > 70f) VhsRed else AmberWarning)
                        LinearProgressIndicator(
                            progress = { (state.fridgeNoise / 100f).coerceIn(0f, 1f) },
                            color = if (state.fridgeNoise > 70f) VhsRed else AmberWarning,
                            trackColor = HorrorCard,
                            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("PROGRESSO DO ASSALTO: ${state.fridgeProgress.toInt()}%", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = PhosphorGreen)
                        LinearProgressIndicator(
                            progress = { (state.fridgeProgress / 100f).coerceIn(0f, 1f) },
                            color = PhosphorGreen,
                            trackColor = HorrorCard,
                            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
                        )
                    }

                    val sel = state.selectedFridgeItem
                    Button(
                        onClick = { viewModel.tapFridgeItem() },
                        enabled = sel != null,
                        colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen),
                        modifier = Modifier.fillMaxWidth().height(64.dp).testTag("fridge_grab_button")
                    ) {
                        Text(if (sel != null) "PEGAR ${sel.name.uppercase()} DEVAGAR" else "SELECIONE UM ITEM AO LADO", color = HorrorVoid, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }

                    OutlinedButton(
                        onClick = { viewModel.cancelFridgeGame() },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("fridge_cancel_button")
                    ) { Text("FECHAR GELADEIRA", color = TextSecondary) }
                }
            }
        }
    }
}

@Composable
fun HeartbeatRhythmOverlay(state: GameState, viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.90f)).safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Card(
            colors = CardDefaults.cardColors(containerColor = HorrorObsidian),
            border = BorderStroke(2.dp, if (state.heartbeatBpm > 120f) VhsRed else PhosphorCyan),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.width(460.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("DEBAIXO DA CAMA — CONTROLE O CORAÇÃO", fontFamily = OswaldFontFamily, fontSize = 20.sp, color = TextPrimary)
                Text("${state.heartbeatBpm.toInt()} BPM  •  Acertos: ${state.heartbeatRoundsWon}/4", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp, color = if (state.heartbeatBpm > 120f) VhsRed else PhosphorGreen)
                Canvas(modifier = Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(8.dp)).background(HorrorCard).border(1.dp, HorrorBorder, RoundedCornerShape(8.dp))) {
                    val zoneStart = state.heartbeatTargetStart * size.width
                    val zoneW = state.heartbeatTargetWidth * size.width
                    drawRect(PhosphorGreen.copy(alpha = 0.65f), Offset(zoneStart, 0f), Size(zoneW, size.height))
                    val cursorX = (state.heartbeatCursorPos * size.width).coerceIn(4f, size.width - 4f)
                    drawRect(Color.White, Offset(cursorX - 5f, 0f), Size(10f, size.height))
                }
                Button(onClick = { viewModel.tapHeartbeat() }, colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen), modifier = Modifier.fillMaxWidth().height(56.dp).testTag("heartbeat_tap_button")) {
                    Text("RESPIRAR NO RITMO VERDE!", color = HorrorVoid, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                OutlinedButton(onClick = { viewModel.toggleMyBedHiding() }, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("leave_my_bed_button")) {
                    Text("SAIR DEBAIXO DA CAMA", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
fun MicrowaveOverlay(state: GameState, viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.88f)).safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = HorrorObsidian), border = BorderStroke(2.dp, PhosphorCyan), modifier = Modifier.width(420.dp)) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("MICRO-ONDAS SILENCIOSO", fontFamily = OswaldFontFamily, fontSize = 22.sp, color = PhosphorCyan)
                Text("Pare na zona verde antes que o alarme dê BIP!", fontSize = 12.sp, color = TextSecondary)
                Canvas(modifier = Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(8.dp)).background(HorrorCard)) {
                    drawRect(PhosphorGreen.copy(alpha = 0.65f), Offset(0.36f * size.width, 0f), Size(0.28f * size.width, size.height))
                    drawRect(Color.White, Offset(state.microwaveHeatPos * size.width - 4f, 0f), Size(8f, size.height))
                }
                Button(onClick = { viewModel.stopMicrowave() }, colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen), modifier = Modifier.fillMaxWidth().height(52.dp).testTag("microwave_stop_button")) {
                    Text("PARAR ANTES DO BIP!", color = HorrorVoid, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { viewModel.cancelMicrowaveGame() }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("FECHAR") }
            }
        }
    }
}

@Composable
fun BreakerBoxOverlay(state: GameState, viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.90f)).safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = HorrorObsidian), border = BorderStroke(2.dp, VhsRed), modifier = Modifier.width(420.dp)) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("DISJUNTOR DO PORÃO ESCURO", fontFamily = OswaldFontFamily, fontSize = 22.sp, color = VhsRed)
                Text("Deixe TODAS as 4 chaves ligadas (VERDE) para restaurar a energia!", fontSize = 12.sp, color = TextSecondary, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.breakerSwitches.forEachIndexed { idx, isOn ->
                        Button(
                            onClick = { viewModel.flipBreakerSwitch(idx) },
                            colors = ButtonDefaults.buttonColors(containerColor = if (isOn) PhosphorGreen else VhsRed),
                            modifier = Modifier.size(68.dp).testTag("breaker_switch_$idx")
                        ) {
                            Text(if (isOn) "ON" else "OFF", color = if (isOn) HorrorVoid else TextPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                OutlinedButton(onClick = { viewModel.cancelBreakerGame() }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("FECHAR PAINEL") }
            }
        }
    }
}

@Composable
fun EnzoMonsterOverlay(state: GameState, viewModel: GameViewModel) {
    val inf = rememberInfiniteTransition(label = "enzo_chaos")
    val shake by inf.animateFloat(
        if (state.enzoScreamFlash) -20f else -4f,
        if (state.enzoScreamFlash) 20f else 4f,
        infiniteRepeatable(tween(75), RepeatMode.Reverse),
        label = "enzo_shake"
    )
    val scale by inf.animateFloat(1.0f, if (state.enzoScreamFlash) 1.30f else 1.10f, infiniteRepeatable(tween(220), RepeatMode.Reverse), label = "enzo_scale")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (state.enzoScreamFlash) VhsRed.copy(alpha = 0.34f)
                else HorrorVoid.copy(alpha = 0.28f)
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(340.dp)
                .offset { IntOffset(shake.roundToInt(), 0) }
                .background(HorrorVoid.copy(alpha = 0.80f), RoundedCornerShape(20.dp))
                .border(2.5.dp, if (state.enzoScreamFlash) VhsRed else AmberWarning, RoundedCornerShape(20.dp))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.size(165.dp).scale(scale)) {
                TurntableCharacter3D(
                    type = NpcType.LITTLE_BROTHER_ENZO,
                    autoSpinSpeed = if (state.enzoScreamFlash) 0.055f else 0.014f,
                    isRunning = state.enzoScreamFlash,
                    enableDragSpin = false,
                    scaleMultiplier = 1.65f,
                    modifier = Modifier.fillMaxSize()
                )
            }
            val secondsHeld = ((state.enzoFreezeProgress / 100f) * 2f).coerceIn(0f, 2f)
            Text(
                text = if (state.enzoScreamFlash) "ENZO GRITOU!! -SANIDADE!" else "ENZO NO CENTRO — PARADO POR 2s!",
                fontFamily = OswaldFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = if (state.enzoScreamFlash) VhsRed else AmberWarning,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Não ande e não gire a câmera ou perde sanidade! (${String.format("%.1f", secondsHeld)}s / 2.0s)",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            LinearProgressIndicator(
                progress = { (state.enzoFreezeProgress / 100f).coerceIn(0f, 1f) },
                color = PhosphorGreen,
                trackColor = HorrorCard,
                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).testTag("enzo_freeze_progress")
            )
        }
    }
}

@Composable
fun MomCheckingPCOverlay(state: GameState, viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = HorrorObsidian), border = BorderStroke(2.dp, VhsRed), shape = RoundedCornerShape(16.dp), modifier = Modifier.width(400.dp)) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NpcVolumetricBadge3D(type = NpcType.MOM, size = 76.dp, spin360 = true)
                Text("MÃE CHEGOU NO QUARTO! (${state.momCheckTimer}s)", fontFamily = OswaldFontFamily, fontSize = 20.sp, color = VhsRed)
                if (state.momCheckPhase == 1) {
                    Text("\"O QUE VOCÊ TÁ FAZENDO ACORDADO ESSA HORA?!\"", color = TextPrimary, fontSize = 13.sp)
                    Button(onClick = { viewModel.lieToMom() }, colors = ButtonDefaults.buttonColors(containerColor = CoopIndigo), modifier = Modifier.fillMaxWidth().height(50.dp).testTag("lie_to_mom_button")) {
                        Text("MENTIR: 'Tô fazendo trabalho de escola!'")
                    }
                } else {
                    Text("\"DEIXA EU VER ESSA TELA AGORA!!\"", color = AmberWarning, fontSize = 13.sp)
                    Button(onClick = { viewModel.altTabToChrome() }, colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen), modifier = Modifier.fillMaxWidth().height(50.dp).testTag("alt_tab_chrome_button")) {
                        Text("ABRIR CHROME DE BIOLOGIA!", color = HorrorVoid, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun SisterEncounterOverlay(state: GameState, viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = HorrorObsidian), border = BorderStroke(2.dp, PhosphorCyan), modifier = Modifier.width(380.dp)) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NpcVolumetricBadge3D(type = NpcType.SISTER, size = 74.dp, spin360 = true)
                Text("SUA IRMÃ TE VIU NO CORREDOR!", fontFamily = OswaldFontFamily, fontSize = 20.sp, color = PhosphorCyan)
                Text("Ela quer 1 bala para não chamar a Mãe. Saldo: ${state.candies} bala(s).", fontSize = 12.sp, color = TextSecondary)
                Button(onClick = { viewModel.giveCandyToSister() }, enabled = state.candies > 0, colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen), modifier = Modifier.fillMaxWidth().height(48.dp).testTag("give_candy_button")) {
                    Text("DAR 1 BALA", color = HorrorVoid, fontWeight = FontWeight.Bold)
                }
                Button(onClick = { viewModel.ignoreSister() }, colors = ButtonDefaults.buttonColors(containerColor = VhsRed), modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ignore_sister_button")) {
                    Text("IGNORAR (RISCO FATAL)")
                }
            }
        }
    }
}

@Composable
fun BrotherEncounterOverlay(state: GameState, viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = HorrorObsidian), border = BorderStroke(2.dp, CoopIndigo), modifier = Modifier.width(380.dp)) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NpcVolumetricBadge3D(type = NpcType.OLDER_BROTHER, size = 74.dp, spin360 = true)
                Text("IRMÃO PEDINDO O CONTROLE (${8 - state.brotherDemandTimer}s)", fontFamily = OswaldFontFamily, fontSize = 19.sp, color = CoopIndigo)
                Button(onClick = { viewModel.givePS5ToBrother() }, colors = ButtonDefaults.buttonColors(containerColor = CoopIndigo), modifier = Modifier.fillMaxWidth().height(50.dp).testTag("give_ps5_button")) {
                    Text("EMPRESTAR CONTROLE DO PS5")
                }
            }
        }
    }
}

@Composable
fun SisterCandyOverlay(state: GameState, viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.88f)), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = HorrorObsidian), border = BorderStroke(2.dp, PhosphorCyan), modifier = Modifier.width(420.dp)) {
            Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("EQUILIBRE O POTE DE DOCES (${state.sisterCandyProgress.toInt()}%)", fontFamily = OswaldFontFamily, fontSize = 19.sp, color = PhosphorCyan)
                LinearProgressIndicator(progress = { state.sisterCandyBalance / 100f }, modifier = Modifier.fillMaxWidth().height(12.dp), color = AmberWarning)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { viewModel.tapSisterCandyBalance(-14f) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("ESQUERDA") }
                    Button(onClick = { viewModel.tapSisterCandyBalance(14f) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("DIREITA") }
                }
                OutlinedButton(onClick = { viewModel.cancelSisterCandyGame() }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("SOLTAR POTE") }
            }
        }
    }
}

@Composable
fun RouterHackOverlay(state: GameState, viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.88f)), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = HorrorObsidian), border = BorderStroke(2.dp, PhosphorGreen), modifier = Modifier.width(400.dp)) {
            Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("HACK DO ROTEADOR (+40% BATERIA)", fontFamily = OswaldFontFamily, fontSize = 19.sp, color = PhosphorGreen)
                Text("Repita a sequência piscante (${state.routerUserSequence.size}/${state.routerTargetSequence.size}):", fontSize = 12.sp, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until 4) {
                        val lit = state.routerBlinkIndex == i
                        Button(onClick = { viewModel.clickRouterButton(i) }, colors = ButtonDefaults.buttonColors(containerColor = if (lit) PhosphorGreen else HorrorCard), modifier = Modifier.size(64.dp)) {
                            Text("${i + 1}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                OutlinedButton(onClick = { viewModel.cancelRouterHackGame() }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("FECHAR") }
            }
        }
    }
}

@Composable
fun ParentsDrawerOverlay(state: GameState, viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.88f)), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = HorrorObsidian), border = BorderStroke(2.dp, AmberWarning), modifier = Modifier.width(400.dp)) {
            Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("GAVETA DE PILHAS (+50% BATERIA)", fontFamily = OswaldFontFamily, fontSize = 19.sp, color = AmberWarning)
                Text("Progresso: ${state.parentsDrawerProgress.toInt()}% • Sono dos Pais: ${state.parentsSleepDepth.toInt()}%", fontSize = 12.sp, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { viewModel.slideParentsDrawer(7f) }, colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen), modifier = Modifier.weight(1f).height(50.dp)) {
                        Text("PUXAR DEVAGAR", color = HorrorVoid, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { viewModel.slideParentsDrawer(18f) }, colors = ButtonDefaults.buttonColors(containerColor = VhsRed), modifier = Modifier.weight(1f).height(50.dp)) {
                        Text("PUXAR RÁPIDO!")
                    }
                }
                OutlinedButton(onClick = { viewModel.cancelParentsDrawerGame() }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("FECHAR GAVETA") }
            }
        }
    }
}

@Composable
fun CleibitoHuntOverlay(state: GameState, viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.88f)), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = HorrorObsidian), border = BorderStroke(2.dp, CoopIndigo), modifier = Modifier.width(400.dp)) {
            Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("REMOVA OS CLEIBITOS DA CAMA (${state.parentsBedCleibitosCount} restantes)", fontFamily = OswaldFontFamily, fontSize = 18.sp, color = CoopIndigo)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to state.parentsBedCleibito1Removed, 2 to state.parentsBedCleibito2Removed, 3 to state.parentsBedCleibito3Removed, 4 to state.parentsBedCleibito4Removed).forEach { (idx, removed) ->
                        Button(onClick = { viewModel.tapCleibito(idx) }, enabled = !removed, colors = ButtonDefaults.buttonColors(containerColor = if (removed) HorrorCard else AmberWarning), modifier = Modifier.size(64.dp)) {
                            Text(if (removed) "OK" else "C$idx", color = if (removed) PhosphorGreen else HorrorVoid, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                OutlinedButton(onClick = { viewModel.cancelCleibitoHunt() }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("CANCELAR") }
            }
        }
    }
}

@Composable
fun EscapeConfirmationOverlay(viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.88f)), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = HorrorObsidian), border = BorderStroke(2.dp, PhosphorCyan), modifier = Modifier.width(380.dp)) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("PULAR PELA JANELA?", fontFamily = OswaldFontFamily, fontSize = 22.sp, color = PhosphorCyan)
                Text("Você vai correr pelo quintal escuro até a Casa dos Amigos desviando dos troncos!", fontSize = 12.sp, color = TextSecondary, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { viewModel.cancelEscape() }, modifier = Modifier.weight(1f).height(48.dp)) { Text("FICAR") }
                    Button(onClick = { viewModel.confirmEscape() }, colors = ButtonDefaults.buttonColors(containerColor = PhosphorCyan), modifier = Modifier.weight(1f).height(48.dp).testTag("confirm_escape_button")) {
                        Text("PULAR AGORA!", color = HorrorVoid, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun WindowChaseOverlay(state: GameState, viewModel: GameViewModel) {
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.94f)).safeDrawingPadding().padding(20.dp), contentAlignment = Alignment.Center) {
        Card(colors = CardDefaults.cardColors(containerColor = HorrorObsidian), border = BorderStroke(2.dp, VhsRed), modifier = Modifier.fillMaxWidth(0.85f)) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("PERSEGUIÇÃO NA MADRUGADA!", fontFamily = OswaldFontFamily, fontSize = 24.sp, color = VhsRed)
                state.chaseWarning?.let { Text(it, color = AmberWarning, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                Text("Distância: ${state.chaseDistance.toInt()}%  |  Família atrás: ${state.chaseFamilyDistance.toInt()}m", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = TextPrimary)
                LinearProgressIndicator(progress = { (state.chaseDistance / 100f).coerceIn(0f, 1f) }, color = PhosphorGreen, modifier = Modifier.fillMaxWidth().height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { viewModel.advanceChaseRunner() }, colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen), modifier = Modifier.weight(1f).height(56.dp).testTag("chase_run_button")) {
                        Text("CORRER RÁPIDO!", color = HorrorVoid, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { viewModel.jumpGtaStyle() }, colors = ButtonDefaults.buttonColors(containerColor = AmberWarning), modifier = Modifier.weight(1f).height(56.dp).testTag("chase_jump_button")) {
                        Text("PULAR TRONCO!", color = HorrorVoid, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun LoreTapeOverlay(tape: LoreTape, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(HorrorVoid.copy(alpha = 0.90f)).safeDrawingPadding().padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = HorrorObsidian),
            border = BorderStroke(2.dp, PhosphorCyan),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.width(480.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ARQUIVO ANALÓGICO DESCOBERTO", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = AmberWarning)
                Text(tape.title, fontFamily = OswaldFontFamily, fontSize = 22.sp, color = PhosphorCyan)
                Text("GRAVAÇÃO: ${tape.timestamp}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = VhsRed)
                Text(tape.transcript, fontSize = 13.sp, color = TextPrimary, lineHeight = 19.sp)
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = PhosphorCyan),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("close_lore_tape_button")
                ) {
                    Text("FECHAR FITA VHS", color = HorrorVoid, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun GameOverScreen(state: GameState, viewModel: GameViewModel) {
    val culpritName = state.jumpscareEntity.orEmpty()
    val culpritType = when {
        culpritName.contains("Pai", ignoreCase = true) -> NpcType.DAD
        culpritName.contains("Vovô", ignoreCase = true) -> NpcType.GRANDPA
        culpritName.contains("Vovó", ignoreCase = true) -> NpcType.GRANDMA
        culpritName.contains("Irmã", ignoreCase = true) -> NpcType.SISTER
        culpritName.contains("Enzo", ignoreCase = true) -> NpcType.LITTLE_BROTHER_ENZO
        else -> NpcType.MOM
    }
    val isPsychScare = culpritName.contains("Psicológico", ignoreCase = true) ||
        culpritName.contains("Enzo", ignoreCase = true) ||
        culpritName.contains("Irmã", ignoreCase = true)
    val videoResId = if (isPsychScare) R.raw.jumpscare_psychological else R.raw.jumpscare_mom
    var playingVideo by remember(state.jumpscareEntity, state.gameMessage) { mutableStateOf(true) }

    val isMomSlipper = culpritType == NpcType.MOM || state.gameMessage.contains("CHINELO", ignoreCase = true)
    val inf = rememberInfiniteTransition(label = "jumpscare_fx")
    val zoom by inf.animateFloat(0.95f, 1.32f, infiniteRepeatable(tween(240), RepeatMode.Reverse), label = "scare_zoom")
    val shake by inf.animateFloat(-14f, 14f, infiniteRepeatable(tween(75), RepeatMode.Reverse), label = "scare_shake")

    if (playingVideo) {
        VideoJumpscarePlayer(
            videoResId = videoResId,
            culpritType = culpritType,
            tagLabel = "REC 03:00 AM • ${culpritName.ifBlank { "CHINELO PROTOCOL" }.uppercase()}",
            onFinished = { playingVideo = false }
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid), contentAlignment = Alignment.Center) {
        Horror3DMenuBackdrop(accentColor = VhsRed)

        // Fullscreen Real-Time 3D Jumpscare Entity after video
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(zoom)
                .offset { IntOffset(shake.roundToInt(), 0) }
        ) {
            TurntableCharacter3D(
                type = culpritType,
                autoSpinSpeed = 0.036f,
                isRunning = true,
                enableDragSpin = false,
                scaleMultiplier = 1.35f,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(modifier = Modifier.fillMaxSize().background(VhsCrimson.copy(alpha = 0.36f)))

        Card(
            colors = CardDefaults.cardColors(containerColor = HorrorVoid.copy(alpha = 0.88f)),
            border = BorderStroke(2.dp, VhsRed),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.safeDrawingPadding().width(530.dp).padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isMomSlipper) {
                    Chinelo3DStage(size = 84.dp, spinSpeedMillis = 700, modifier = Modifier.scale(zoom))
                } else {
                    NpcVolumetricBadge3D(type = culpritType, size = 76.dp, spin360 = true)
                }

                Text("FIM DE JOGO — ${state.jumpscareEntity?.uppercase() ?: "DERROTA"}", fontFamily = OswaldFontFamily, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = VhsRed)
                Text(state.gameMessage, fontSize = 13.sp, color = TextPrimary, textAlign = TextAlign.Center)

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { viewModel.navigateTo("MAIN_MENU") }, modifier = Modifier.weight(1f).height(50.dp).testTag("gameover_menu_button")) {
                        Text("MENU", color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = { playingVideo = true },
                        border = BorderStroke(1.dp, AmberWarning),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("gameover_replay_video_button")
                    ) {
                        Text("REVER VÍDEO", color = AmberWarning, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { viewModel.startGame() }, colors = ButtonDefaults.buttonColors(containerColor = VhsRed), modifier = Modifier.weight(1.1f).height(50.dp).testTag("gameover_retry_button")) {
                        Text("TENTAR DE NOVO", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun WinScreen(state: GameState, viewModel: GameViewModel) {
    val nextNight = (state.currentNight + 1).coerceAtMost(10)
    Box(modifier = Modifier.fillMaxSize().background(HorrorVoid), contentAlignment = Alignment.Center) {
        Horror3DMenuBackdrop(accentColor = PhosphorGreen)

        Card(
            colors = CardDefaults.cardColors(containerColor = HorrorObsidian.copy(alpha = 0.92f)),
            border = BorderStroke(2.dp, PhosphorGreen),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.safeDrawingPadding().width(640.dp).padding(18.dp)
        ) {
            Row(
                modifier = Modifier.padding(22.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(HorrorSurface)
                        .border(1.dp, PhosphorGreen.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    TurntableCharacter3D(
                        type = if (state.isMultiplayer) NpcType.COOP_FRIEND else NpcType.OLDER_BROTHER,
                        autoSpinSpeed = 0.020f,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (state.currentNight >= 10) "CAMPANHA DE 10 NOITES CONCLUÍDA!" else "NOITE ${state.currentNight} CONCLUÍDA!",
                        fontFamily = OswaldFontFamily,
                        fontSize = 26.sp,
                        color = PhosphorGreen,
                        textAlign = TextAlign.Center
                    )
                    Text(state.gameMessage, fontSize = 13.sp, color = TextPrimary, textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { viewModel.navigateTo("MAIN_MENU") }, modifier = Modifier.weight(1f).height(50.dp).testTag("win_menu_button")) {
                            Text("MENU", color = TextPrimary)
                        }
                        Button(
                            onClick = {
                                viewModel.selectNight(if (state.currentNight >= 10) 1 else nextNight)
                                viewModel.startGame()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen),
                            modifier = Modifier.weight(1.2f).height(50.dp).testTag("win_next_night_button")
                        ) {
                            Text(
                                text = if (state.currentNight >= 10) "REJOGAR NOITE 1" else "JOGAR NOITE $nextNight",
                                color = HorrorVoid,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SleepParalysisOverlay(state: GameState) {
    val inf = rememberInfiniteTransition(label = "sleep_paralysis")
    val alpha by inf.animateFloat(0.5f, 0.96f, infiniteRepeatable(tween(350), RepeatMode.Reverse), label = "paralysis_pulse")
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = alpha)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(360.dp)
                .background(HorrorVoid.copy(alpha = 0.92f), RoundedCornerShape(20.dp))
                .border(2.5.dp, VhsRed, RoundedCornerShape(20.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "PARALISIA DO SONO",
                fontFamily = OswaldFontFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = VhsRed,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Seu corpo travou na cama! Milhares de olhos com asas cercam o quarto no escuro absoluto...",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "${state.sleepParalysisSeconds}s restantes",
                fontFamily = OswaldFontFamily,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = AmberWarning
            )
            LinearProgressIndicator(
                progress = { (state.sleepParalysisSeconds / 20f).coerceIn(0f, 1f) },
                color = VhsRed,
                trackColor = HorrorCard,
                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
            )
        }
    }
}
