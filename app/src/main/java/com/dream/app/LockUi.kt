package com.dream.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

object Locks {
    var pinOn by mutableStateOf(false)
    var bioOn by mutableStateOf(false)

    fun refresh(c: android.content.Context) {
        pinOn = Secure.pinEnabled(c)
        bioOn = Secure.biometricEnabled(c)
    }
}

@Composable
fun Mark(modifier: Modifier = Modifier) {
    val pal = LocalPalette.current
    val reduce = LocalUi.current.reduceMotion
    val t = rememberInfiniteTransition(label = "mark")
    val breathe by t.animateFloat(
        0.98f, 1f,
        infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "breathe"
    )
    val reveal = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(reduce) {
        if (reduce) reveal.snapTo(1f) else reveal.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
    GlassBox(modifier.size(84.dp).scale(if (reduce) 1f else breathe), CircleShape) {
        Canvas(Modifier.align(Alignment.Center).size(56.dp)) {
            val stroke = 5.dp.toPx()
            val inset = stroke / 2f
            drawArc(
                color = pal.primary,
                startAngle = -50f,
                sweepAngle = -260f * reveal.value,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            val play = ((reveal.value - 0.45f) / 0.55f).coerceIn(0f, 1f)
            if (play > 0f) {
                val path = Path().apply {
                    moveTo(size.width * 0.34f, size.height * 0.32f)
                    lineTo(size.width * 0.34f, size.height * 0.68f)
                    lineTo(size.width * 0.70f, size.height * 0.50f)
                    close()
                }
                drawPath(path, pal.accent.copy(alpha = play))
            }
        }
    }
}

@Composable
fun LockScreen(
    message: String,
    pinMode: Boolean,
    onUnlock: () -> Unit,
    onPin: (String) -> Unit,
    onCancelPin: () -> Unit,
    onForgot: () -> Unit
) {
    val pal = LocalPalette.current
    Column(
        Modifier.fillMaxSize().background(pal.background).padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Mark()
        Spacer(Modifier.height(22.dp))
        Text(APP_NAME, color = pal.text, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(CREDIT_SHORT, color = pal.secondary, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        if (pinMode) {
            PinPad("Enter PIN", message, onPin, onCancelPin, onForgot)
        } else {
            if (message.isNotEmpty()) {
                Text(message, color = pal.secondary, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 16.dp))
            }
            Button(
                onClick = onUnlock,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(26.dp)
            ) { Text("Unlock") }
        }
    }
}

@Composable
fun PinPad(
    title: String,
    error: String,
    onSubmit: (String) -> Unit,
    onCancel: (() -> Unit)? = null,
    onForgot: (() -> Unit)? = null
) {
    val pal = LocalPalette.current
    var pin by rememberSaveable { mutableStateOf("") }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(title, color = pal.text, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            if (pin.isEmpty()) "• • • •" else pin.map { "●" }.joinToString(" "),
            color = pal.primary,
            style = MaterialTheme.typography.headlineSmall
        )
        if (error.isNotEmpty()) {
            Text(error, color = pal.accent, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(12.dp))
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "OK").chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    TextButton(
                        onClick = {
                            when (key) {
                                "⌫" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                "OK" -> if (pin.length in 4..8) onSubmit(pin)
                                else -> if (pin.length < 8) pin += key
                            }
                        },
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text(key, color = pal.text, style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
        Row {
            if (onCancel != null) TextButton(onClick = onCancel) { Text("Cancel") }
            if (onForgot != null) TextButton(onClick = onForgot) { Text("Forgot PIN") }
        }
    }
}
