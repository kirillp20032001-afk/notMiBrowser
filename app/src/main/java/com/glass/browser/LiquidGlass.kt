package com.glass.browser

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float cornerRadius;
uniform float refractionStrength;
uniform float dispersionStrength;
uniform float tintAlpha;
uniform float3 tintColor;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r;
}

half4 main(float2 fragCoord) {
    float2 halfSize = max(resolution * 0.5, float2(1.0));
    float r = min(cornerRadius, min(halfSize.x, halfSize.y));
    float2 p = fragCoord - halfSize;

    float d = sdRoundedBox(p, halfSize, r);
    float edgeDist = max(-d, 0.0);

    float eps = 1.0;
    float dx = sdRoundedBox(p + float2(eps, 0.0), halfSize, r) - sdRoundedBox(p - float2(eps, 0.0), halfSize, r);
    float dy = sdRoundedBox(p + float2(0.0, eps), halfSize, r) - sdRoundedBox(p - float2(0.0, eps), halfSize, r);
    float2 grad = float2(dx, dy);
    float2 normal = grad / max(length(grad), 0.0001);

    float bezel = min(24.0, min(halfSize.x, halfSize.y) * 0.65);
    float t = clamp(1.0 - edgeDist / max(bezel, 1.0), 0.0, 1.0);
    float lens = t * t * (3.0 - 2.0 * t);

    float2 refractOffset = -normal * (lens * refractionStrength);
    float2 disp = normal * (lens * dispersionStrength);

    float2 maxCoord = max(resolution - float2(1.0), float2(1.0));
    float2 uvR = clamp(fragCoord + refractOffset + disp, float2(1.0), maxCoord);
    float2 uvG = clamp(fragCoord + refractOffset, float2(1.0), maxCoord);
    float2 uvB = clamp(fragCoord + refractOffset - disp, float2(1.0), maxCoord);

    float3 col = float3(
        content.eval(uvR).r,
        content.eval(uvG).g,
        content.eval(uvB).b
    );

    float luma = dot(col, float3(0.299, 0.587, 0.114));
    col = mix(float3(luma), col, 1.20);
    col = mix(col, tintColor, tintAlpha);

    float rim = 1.0 - smoothstep(0.0, 3.5, edgeDist);
    float2 lightDir = normalize(float2(-0.62, -0.78));
    float topSpec = max(dot(normal, lightDir), 0.0);
    float botSpec = max(dot(normal, -lightDir), 0.0);
    float spec = rim * (0.16 + 0.52 * topSpec + 0.20 * botSpec);

    float topSheen = (1.0 - smoothstep(-halfSize.y, 0.0, p.y)) * 0.06 * (1.0 - t * 0.5);

    col = clamp(col + float3(spec + topSheen), float3(0.0), float3(1.0));
    return half4(half3(col), 1.0);
}
"""

/**
 * iOS-style bouncy spring press animation + optional haptic feedback.
 */
fun Modifier.iosBouncyClick(
    enabled: Boolean = true,
    springEnabled: Boolean = true,
    hapticsEnabled: Boolean = true,
    pressedScale: Float = 0.93f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && springEnabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "iosPressScale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled
        ) {
            if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        }
}

/**
 * LiquidGlassSurface:
 * - When [backdropLayer] != null (Start Page / Compose wallpapers): uses real-time AGSL GPU shader
 *   with live backdrop blur + optical refraction + chromatic dispersion.
 * - When [backdropLayer] == null (over WebView): uses a clean, zero-glitch translucent frosted glass
 *   material so WebView renders natively at 120 FPS without black flashes!
 */
@Composable
fun LiquidGlassSurface(
    settings: BrowserSettingsState,
    backdropLayer: GraphicsLayer? = null,
    modifier: Modifier = Modifier,
    cornerRadiusOverride: Dp? = null,
    tintColor: Color = Color(0xFF141824),
    tintAlphaMultiplier: Float = 1f,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val cornerRadius = cornerRadiusOverride ?: settings.cornerRadiusDp.dp
    val shape = RoundedCornerShape(cornerRadius)
    val effectiveTintAlpha = (settings.tintAlpha * tintAlphaMultiplier).coerceIn(0.06f, 0.88f)

    var offsetInRoot by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    val cornerRadiusPx = with(density) { cornerRadius.toPx() }
    val blurRadiusPx = with(density) { settings.blurDp.coerceAtLeast(1f).dp.toPx() }
    val refractionPx = with(density) { settings.refractionDp.dp.toPx() }
    val dispersionPx = with(density) { (settings.refractionDp * 0.18f).dp.toPx() }

    val renderEffect = remember(
        backdropLayer != null,
        boxSize,
        cornerRadiusPx,
        blurRadiusPx,
        refractionPx,
        dispersionPx,
        tintColor,
        effectiveTintAlpha
    ) {
        if (backdropLayer != null && boxSize.width > 2 && boxSize.height > 2) {
            runCatching {
                val shader = RuntimeShader(LIQUID_GLASS_AGSL).apply {
                    setFloatUniform("resolution", boxSize.width.toFloat(), boxSize.height.toFloat())
                    setFloatUniform("cornerRadius", cornerRadiusPx)
                    setFloatUniform("refractionStrength", refractionPx)
                    setFloatUniform("dispersionStrength", dispersionPx)
                    setFloatUniform("tintAlpha", effectiveTintAlpha)
                    setFloatUniform("tintColor", tintColor.red, tintColor.green, tintColor.blue)
                }
                val blur = AndroidRenderEffect.createBlurEffect(
                    blurRadiusPx,
                    blurRadiusPx,
                    Shader.TileMode.CLAMP
                )
                val glass = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
                AndroidRenderEffect.createChainEffect(glass, blur).asComposeRenderEffect()
            }.getOrNull()
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = 12.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.32f),
                spotColor = Color.Black.copy(alpha = 0.42f)
            )
            .clip(shape)
            .onGloballyPositioned { coords ->
                offsetInRoot = coords.positionInRoot()
                boxSize = coords.size
            }
    ) {
        if (backdropLayer != null) {
            // Live AGSL GPU Liquid Glass (Start Page & Compose layers)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        clip = true
                        this.shape = shape
                        if (renderEffect != null) {
                            this.renderEffect = renderEffect
                        }
                    }
                    .drawBehind {
                        if (boxSize.width > 0 && boxSize.height > 0) {
                            translate(left = -offsetInRoot.x, top = -offsetInRoot.y) {
                                drawLayer(backdropLayer)
                            }
                        }
                    }
            )
        } else {
            // Safe, zero-glitch frosted glass over WebView (does NOT hijack WebView surface!)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                tintColor.copy(alpha = (effectiveTintAlpha + 0.36f).coerceIn(0.45f, 0.90f)),
                                tintColor.copy(alpha = (effectiveTintAlpha + 0.48f).coerceIn(0.55f, 0.94f))
                            )
                        )
                    )
            )
        }

        // Specular glass edge highlight + inner content
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (settings.preset == GlassPreset.CLEAR) 0.55f else 0.36f),
                            Color.White.copy(alpha = 0.08f),
                            Color.White.copy(alpha = 0.22f)
                        )
                    ),
                    shape = shape
                ),
            content = content
        )
    }
}
