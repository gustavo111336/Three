package com.example.engine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.NpcType
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Live rotating 3D volumetric character badge used in Cameras, Encounters, Lobby, and Menus.
 */
@Composable
fun NpcVolumetricBadge3D(
    type: NpcType,
    size: Dp = 52.dp,
    spin360: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(type.accentColor.copy(alpha = 0.45f), type.baseColor.copy(alpha = 0.85f))))
            .border(1.5.dp, Color.White.copy(alpha = 0.48f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        TurntableCharacter3D(
            type = type,
            autoSpinSpeed = if (spin360) 0.022f else 0.011f,
            headOnly = true,
            enableDragSpin = false,
            modifier = Modifier.fillMaxSize()
        )
        Text(
            text = type.shortCode,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 7.sp,
            color = Color.White.copy(alpha = 0.90f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
        )
    }
}

/**
 * Live spinning 3D Flip-Flop (Chinelo) icon — zero static PNG or tofu boxes.
 */
@Composable
fun ChineloVectorIcon(size: Dp = 28.dp, modifier: Modifier = Modifier) {
    Chinelo3DStage(
        size = size,
        spinSpeedMillis = 2800,
        modifier = modifier
    )
}
