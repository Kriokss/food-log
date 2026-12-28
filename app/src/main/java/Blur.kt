package app.foodlog

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How far the blur of a bar runs out over the content next to it. */
val FADE_OUT = 24.dp

/** For sheets and dialogs: lets the blurred app shine through. */
val glass = Palette.card.copy(alpha = 0.8f)
val scrim = Color.Black.copy(alpha = 0.25f)

/**
 * Lets the content scroll under bars that blur it. The content gets the room the bars take as padding.
 * The blur is part of the content's own drawing, so it always shows what is there right now.
 */
@Composable
fun Frosted(modifier: Modifier = Modifier, top: (@Composable () -> Unit)? = null, bottom: (@Composable () -> Unit)? = null, content: @Composable (PaddingValues) -> Unit) =
    Scaffold(
        modifier,
        topBar = { top?.let { Box(Modifier.fillMaxWidth().padding(bottom = FADE_OUT)) { it() } } },
        bottomBar = { bottom?.let { Box(Modifier.fillMaxWidth()) { it() } } },
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
    ) { room -> Box(Modifier.fillMaxSize().blurredEdges(room.calculateTopPadding(), room.calculateBottomPadding())) { content(room) } }

/** One direction of a blur that is strongest at the edge of the screen and slowly runs out. Used twice, across and down. */
private const val EDGES = """
uniform shader content;
uniform float2 size;
uniform float2 way;
uniform float top;
uniform float bottom;
uniform float radius;
uniform float shade;
layout(color) uniform half4 tint;

float edge(float room, float distance) {
    return room < 1.0 ? 0.0 : 1.0 - smoothstep(room * 0.62, room, distance);
}

half4 main(float2 at) {
    float strength = max(edge(top, at.y), edge(bottom, size.y - at.y));
    if (strength < 0.004) return content.eval(at);
    float2 step = way * radius * strength / 16.0;
    half4 sum = half4(0.0);
    float weights = 0.0;
    for (int i = -16; i <= 16; i++) {
        float n = float(i);
        float weight = exp(-n * n / 98.0);
        sum += content.eval(clamp(at + step * n, float2(0.5), size - 0.5)) * weight;
        weights += weight;
    }
    return mix(sum / weights, tint, shade * strength);
}
"""

@Composable
private fun Modifier.blurredEdges(top: Dp, bottom: Dp): Modifier {
    val across = remember { RuntimeShader(EDGES) }
    val down = remember { RuntimeShader(EDGES) }
    return graphicsLayer {
        if (size.minDimension < 1f || (top == 0.dp && bottom == 0.dp)) {
            renderEffect = null
            return@graphicsLayer
        }
        for (shader in listOf(across, down)) {
            shader.setFloatUniform("size", size.width, size.height)
            shader.setFloatUniform("top", top.toPx())
            shader.setFloatUniform("bottom", bottom.toPx())
            shader.setFloatUniform("radius", 26.dp.toPx())
            shader.setColorUniform("tint", Palette.background.toArgb())
        }
        across.setFloatUniform("way", 1f, 0f)
        across.setFloatUniform("shade", 0f)
        down.setFloatUniform("way", 0f, 1f)
        down.setFloatUniform("shade", 0.68f)
        renderEffect = RenderEffect.createChainEffect(
            RenderEffect.createRuntimeShaderEffect(down, "content"), RenderEffect.createRuntimeShaderEffect(across, "content"),
        ).asComposeRenderEffect()
    }
}

/** Blurs the whole app while something is open on top of it. */
@Composable
fun Modifier.blurredWhen(covered: Boolean): Modifier {
    val radius by animateDpAsState(if (covered) 20.dp else 0.dp, tween(300), label = "blur")
    return graphicsLayer {
        val r = radius.toPx()
        renderEffect = if (r > 0.5f) RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP).asComposeRenderEffect() else null
    }
}
