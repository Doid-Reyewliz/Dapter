package com.example.presentation.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.CoverStyle
import com.example.presentation.localization.LocalStrings
import kotlin.math.PI
import kotlin.math.sin

private const val AURORA_AGSL = """
uniform float2 uResolution;
uniform float4 uColor1;
uniform float4 uColor2;
uniform float4 uColor3;
uniform float uMode;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uResolution, float2(1.0, 1.0));
    float wave1 = 0.5 + 0.5 * sin(uv.x * 4.2 + uv.y * 2.6 + uMode * 1.3);
    float wave2 = 0.5 + 0.5 * cos(uv.y * 5.0 - uv.x * 3.1 + uMode * 0.7);
    float radial = clamp(1.0 - distance(uv, float2(0.82, 0.22)) * 1.25, 0.0, 1.0);
    float ribbon = clamp(1.0 - abs(uv.y - (0.45 + 0.18 * sin(uv.x * 5.5 + uMode))) * 3.2, 0.0, 1.0);

    float4 base = mix(uColor3, uColor1, clamp(uv.x * 0.55 + wave1 * 0.45, 0.0, 1.0));
    float4 layered = mix(base, uColor2, clamp(radial * 0.65 + wave2 * 0.25, 0.0, 1.0));
    if (uMode > 1.5) {
        // Mesh-style soft glow nodes
        float node1 = clamp(1.0 - distance(uv, float2(0.2, 0.85)) * 1.4, 0.0, 1.0);
        layered = mix(layered, uColor1, node1 * 0.55);
    } else if (uMode > 0.5) {
        // Wave-style flowing ribbon
        layered = mix(layered, uColor2 * 1.15, ribbon * 0.45);
    }
    return half4(layered.rgb, 1.0);
}
"""

fun parseHexColorSafe(hex: String, fallback: Color = Color(0xFF1E293B)): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

@Composable
fun AccountCoverBackground(
    coverStyle: CoverStyle,
    fallbackColorHex: String,
    modifier: Modifier = Modifier
) {
    if (coverStyle == CoverStyle.NONE) {
        val base = parseHexColorSafe(fallbackColorHex)
        val darker = Color(
            red = (base.red * 0.68f).coerceIn(0f, 1f),
            green = (base.green * 0.68f).coerceIn(0f, 1f),
            blue = (base.blue * 0.68f).coerceIn(0f, 1f),
            alpha = 1f
        )
        Box(
            modifier = modifier.background(
                Brush.linearGradient(
                    colors = listOf(base, darker),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 600f)
                )
            )
        )
        return
    }

    val c1 = parseHexColorSafe(coverStyle.primaryHex)
    val c2 = parseHexColorSafe(coverStyle.secondaryHex)
    val c3 = parseHexColorSafe(coverStyle.tertiaryHex)
    val shaderMode = when (coverStyle) {
        CoverStyle.WAVE, CoverStyle.OCEAN, CoverStyle.FOREST -> 1f
        CoverStyle.MESH, CoverStyle.LAVENDER_MIST, CoverStyle.MIDNIGHT -> 2f
        else -> 0f
    }

    Box(modifier = modifier) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AgslCoverCanvas(
                c1 = c1,
                c2 = c2,
                c3 = c3,
                mode = shaderMode,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            FallbackMeshCoverCanvas(
                c1 = c1,
                c2 = c2,
                c3 = c3,
                isWave = shaderMode == 1f,
                modifier = Modifier.fillMaxSize()
            )
        }
        // Subtle scrim for crisp white typography contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.06f),
                            Color.Black.copy(alpha = 0.28f)
                        )
                    )
                )
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslCoverCanvas(
    c1: Color,
    c2: Color,
    c3: Color,
    mode: Float,
    modifier: Modifier = Modifier
) {
    val shader = remember { RuntimeShader(AURORA_AGSL) }
    Canvas(modifier = modifier) {
        shader.setFloatUniform("uResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
        shader.setFloatUniform("uColor1", c1.red, c1.green, c1.blue, 1f)
        shader.setFloatUniform("uColor2", c2.red, c2.green, c2.blue, 1f)
        shader.setFloatUniform("uColor3", c3.red, c3.green, c3.blue, 1f)
        shader.setFloatUniform("uMode", mode)
        drawRect(brush = ShaderBrush(shader))
    }
}

@Composable
private fun FallbackMeshCoverCanvas(
    c1: Color,
    c2: Color,
    c3: Color,
    isWave: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(c3, c1, c2),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = 0.65f), Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.2f),
                radius = size.maxDimension * 0.65f
            ),
            radius = size.maxDimension * 0.65f,
            center = Offset(size.width * 0.85f, size.height * 0.2f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = 0.5f), Color.Transparent),
                center = Offset(size.width * 0.15f, size.height * 0.85f),
                radius = size.maxDimension * 0.55f
            ),
            radius = size.maxDimension * 0.55f,
            center = Offset(size.width * 0.15f, size.height * 0.85f)
        )
        if (isWave) {
            val path = Path().apply {
                moveTo(0f, size.height * 0.58f)
                val steps = 24
                for (i in 0..steps) {
                    val x = size.width * i / steps
                    val y = size.height * (0.58f + 0.12f * sin(i.toFloat() / steps * PI.toFloat() * 2f))
                    lineTo(x, y)
                }
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(path = path, color = Color.White.copy(alpha = 0.12f), style = Fill)
        }
    }
}

@Composable
fun CoverStylePicker(
    selectedStyle: CoverStyle,
    fallbackColorHex: String,
    onSelectStyle: (CoverStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = strings.cardCoverLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(CoverStyle.entries, key = { it.name }) { style ->
                val isSelected = style == selectedStyle
                val borderColor by animateColorAsState(
                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    label = "cover_border"
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectStyle(style) }
                        .padding(2.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(if (isSelected) 2.5.dp else 1.dp, borderColor),
                        modifier = Modifier.size(width = 68.dp, height = 44.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AccountCoverBackground(
                                coverStyle = style,
                                fallbackColorHex = fallbackColorHex,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.coverStyleLabel(style),
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
