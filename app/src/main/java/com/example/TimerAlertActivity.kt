package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MAX_EXTENSIONS_PER_TIMER
import com.example.data.SessionPhase
import com.example.ui.theme.BengaliFontFamily
import com.example.ui.theme.JoyguruTheme
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.OmSymbolFontFamily

/**
 * Full-screen alert Activity shown over the lock screen when a book timer ends.
 * Wakes the screen so the user can add +2 / +5 / +10 minutes within the 10-second window.
 */
class TimerAlertActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Ensure screen lights up and displays directly above the lock screen (API 30+).
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val engine = (application as JoyguruApplication).sessionEngine

        setContent {
            JoyguruTheme {
                val snapshot by engine.snapshot.collectAsStateWithLifecycle()
                val graceRemainingSec by engine.graceRemainingSeconds.collectAsStateWithLifecycle()

                LaunchedEffect(snapshot.phase) {
                    if (snapshot.phase != SessionPhase.RINGING) {
                        finishAndRemoveTask()
                    }
                }

                if (snapshot.phase == SessionPhase.RINGING) {
                    val entry = snapshot.currentEntry
                    val totalGrace = snapshot.ringingGraceSeconds.coerceAtLeast(1)
                    TimerAlertScreen(
                        bookName = entry?.bookName ?: getString(R.string.app_name),
                        graceRemainingSec = graceRemainingSec,
                        totalGraceSec = totalGrace,
                        extensionsUsed = entry?.extensionsUsed ?: 0,
                        canExtend = entry?.canExtend == true,
                        isTonePlaying = snapshot.isAlarmRinging,
                        onExtend = { minutes ->
                            engine.extendCurrentTimer(minutes)
                            finishAndRemoveTask()
                        },
                        onStopTone = {
                            engine.stopAlarmOnly()
                        },
                        onStopSession = {
                            engine.stopSessionAndSave()
                            finishAndRemoveTask()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TimerAlertScreen(
    bookName: String,
    graceRemainingSec: Int,
    totalGraceSec: Int,
    extensionsUsed: Int,
    canExtend: Boolean,
    isTonePlaying: Boolean,
    onExtend: (Int) -> Unit,
    onStopTone: () -> Unit,
    onStopSession: () -> Unit,
) {
    val statusColors = LocalStatusColors.current
    val progressTarget = (graceRemainingSec.toFloat() / totalGraceSec.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(durationMillis = 350),
        label = "alert_countdown",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        MaterialTheme.colorScheme.background,
                    ),
                ),
            )
            .safeDrawingPadding()
            .padding(20.dp)
            .testTag("lock_screen_alert_view"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Brand header
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.brand_om),
                    fontFamily = OmSymbolFontFamily,
                    fontSize = 34.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.app_display_name),
                    fontFamily = BengaliFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                )
            }

            // Finished book info card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                ),
                shape = MaterialTheme.shapes.extraLarge,
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        color = statusColors.ringingContainer,
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = statusColors.ringing,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "টাইমারের সময় শেষ",
                                style = MaterialTheme.typography.labelLarge,
                                color = statusColors.ringing,
                            )
                        }
                    }

                    Text(
                        text = bookName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    // Circular 10s countdown ring
                    Box(
                        modifier = Modifier
                            .widthIn(max = 176.dp)
                            .fillMaxWidth(0.56f)
                            .aspectRatio(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        val arcColor = MaterialTheme.colorScheme.primary
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 12.dp.toPx()
                            val diameter = size.minDimension - strokeWidth
                            val topLeft = Offset(
                                (size.width - diameter) / 2f,
                                (size.height - diameter) / 2f,
                            )
                            val arcSize = Size(diameter, diameter)
                            drawArc(
                                color = trackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                            )
                            drawArc(
                                color = arcColor,
                                startAngle = -90f,
                                sweepAngle = animatedProgress * 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$graceRemainingSec",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    fontSize = 44.sp,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("alert_grace_seconds"),
                            )
                            Text(
                                text = "সেকেন্ড বাকি",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Text(
                        text = if (canExtend) {
                            "সময় না বাড়ালে স্বয়ংক্রিয়ভাবে পরের টাইমার শুরু হবে\n(সময় বাড়ানো: $extensionsUsed/$MAX_EXTENSIONS_PER_TIMER)"
                        } else {
                            "সর্বোচ্চ 2 বার সময় বাড়ানো হয়েছে"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    // +2, +5, +10 minute extension buttons
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onExtend(2) },
                            enabled = canExtend,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("alert_extend_2_button"),
                        ) {
                            Text(
                                text = "+2 মিনিট যোগ করুন",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FilledTonalButton(
                                onClick = { onExtend(5) },
                                enabled = canExtend,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("alert_extend_5_button"),
                            ) {
                                Text(
                                    text = "+5 মিনিট",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            FilledTonalButton(
                                onClick = { onExtend(10) },
                                enabled = canExtend,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("alert_extend_10_button"),
                            ) {
                                Text(
                                    text = "+10 মিনিট",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    if (isTonePlaying) {
                        TextButton(
                            onClick = onStopTone,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = statusColors.ringing,
                            ),
                            modifier = Modifier.testTag("alert_stop_tone_button"),
                        ) {
                            Icon(Icons.Rounded.AlarmOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("টোন বন্ধ করুন")
                        }
                    }
                }
            }

            TextButton(
                onClick = onStopSession,
                modifier = Modifier.testTag("alert_stop_session_button"),
            ) {
                Text(
                    text = "সেশন বন্ধ করুন",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
