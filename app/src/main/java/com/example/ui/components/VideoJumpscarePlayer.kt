package com.example.ui.components

import android.net.Uri
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.annotation.RawRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.engine.TurntableCharacter3D
import com.example.model.NpcType
import com.example.ui.theme.HorrorVoid
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VhsRed
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun VideoJumpscarePlayer(
    @RawRes videoResId: Int,
    tagLabel: String = "REC 03:00 AM • CHINELO PROTOCOL",
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasRenderedFirstFrame by remember(videoResId) { mutableStateOf(false) }
    var hasPlaybackError by remember(videoResId) { mutableStateOf(false) }

    val exoPlayer = remember(videoResId) {
        ExoPlayer.Builder(context).build().apply {
            val uri = Uri.parse("android.resource://${context.packageName}/$videoResId")
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_OFF
            volume = 1.0f
            playWhenReady = true
            prepare()
        }
    }

    // Safety fallback timer so the player never stays stuck if an emulator codec hangs
    LaunchedEffect(videoResId) {
        delay(4800L)
        onFinished()
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
            }

            override fun onPlayerError(error: PlaybackException) {
                hasPlaybackError = true
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    onFinished()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    val inf = rememberInfiniteTransition(label = "fallback_scare")
    val strobe by inf.animateFloat(0.15f, 0.9f, infiniteRepeatable(tween(90), RepeatMode.Reverse), label = "strobe")
    val zoom by inf.animateFloat(1.05f, 1.48f, infiniteRepeatable(tween(160), RepeatMode.Reverse), label = "zoom")
    val shake by inf.animateFloat(-18f, 18f, infiniteRepeatable(tween(65), RepeatMode.Reverse), label = "shake")

    Box(modifier = modifier.fillMaxSize().background(HorrorVoid)) {
        if (!hasRenderedFirstFrame || hasPlaybackError) {
            // Live procedural horror jumpscare backup while video warms up or if device decoder fails
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF280305).copy(alpha = strobe))
                    .scale(zoom)
                    .offset { IntOffset(shake.roundToInt(), (shake * 0.5f).roundToInt()) }
            ) {
                TurntableCharacter3D(
                    type = if (videoResId == R.raw.jumpscare_psychological) NpcType.LITTLE_BROTHER_ENZO else NpcType.MOM,
                    autoSpinSpeed = 0.045f,
                    isRunning = true,
                    enableDragSpin = false,
                    scaleMultiplier = 1.65f,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (!hasPlaybackError) {
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.view_jumpscare_player, null, false) as PlayerView).apply {
                        player = exoPlayer
                    }
                },
                update = { playerView ->
                    playerView.player = exoPlayer
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Analog Horror CRT Scanlines + Glitch Bars over the Video
        Canvas(modifier = Modifier.fillMaxSize()) {
            var y = 0f
            while (y < size.height) {
                drawLine(
                    color = Color.Black.copy(alpha = 0.25f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 2f
                )
                y += 8f
            }
            if (!hasRenderedFirstFrame || hasPlaybackError) {
                drawRect(
                    color = Color(0xFFEF4444).copy(alpha = strobe * 0.22f),
                    topLeft = Offset(0f, size.height * 0.25f),
                    size = Size(size.width, 18f)
                )
            }
        }

        // VHS REC Header + Skip Button
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .safeDrawingPadding()
                .padding(14.dp)
                .background(HorrorVoid.copy(alpha = 0.78f), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(VhsRed))
            Text(
                text = tagLabel,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = VhsRed
            )
        }

        OutlinedButton(
            onClick = onFinished,
            border = BorderStroke(1.dp, VhsRed),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = HorrorVoid.copy(alpha = 0.80f)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .safeDrawingPadding()
                .padding(16.dp)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("skip_jumpscare_video_button")
        ) {
            Text("PULAR VÍDEO", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = TextPrimary, fontWeight = FontWeight.Bold)
        }
    }
}
