package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BengaliFontFamily
import com.example.ui.theme.OmSymbolFontFamily
import com.example.ui.theme.SplashBackgroundDark
import com.example.ui.theme.SplashBackgroundLight
import com.example.ui.theme.SplashOmGold
import com.example.ui.theme.SplashOmGoldDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onFinished: () -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val bgTop = if (isDark) SplashBackgroundDark else SplashBackgroundLight
    val bgBottom = if (isDark) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
    val omColor = if (isDark) SplashOmGoldDark else SplashOmGold
    val textColor = if (isDark) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground

    val omAlpha = remember { Animatable(0f) }
    val omScale = remember { Animatable(0.88f) }
    val artAlpha = remember { Animatable(0f) }
    val artOffset = remember { Animatable(14f) }

    LaunchedEffect(Unit) {
        // Phase 1: Soft fade-in + subtle scale on "ॐ" and "জয়গুরু"
        launch {
            omAlpha.animateTo(1f, animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing))
        }
        launch {
            omScale.animateTo(1f, animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing))
        }

        // Phase 2: Gentle reveal of open book-clock artwork and "বুক সময়"
        launch {
            delay(550L)
            launch {
                artAlpha.animateTo(1f, animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing))
            }
            launch {
                artOffset.animateTo(0f, animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing))
            }
        }

        // Exactly 3 seconds total before auto-advancing to Home
        delay(3000L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors = listOf(bgTop, bgTop, bgBottom)))
            .safeDrawingPadding()
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // 1. "ॐ" symbol
            Text(
                text = stringResource(R.string.brand_om),
                fontFamily = OmSymbolFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 72.sp,
                lineHeight = 84.sp,
                color = omColor,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .alpha(omAlpha.value)
                    .scale(omScale.value)
                    .testTag("splash_om"),
            )

            Spacer(modifier = Modifier.height(4.dp))

            // 2. "জয়গুরু"
            Text(
                text = stringResource(R.string.brand_joyguru),
                fontFamily = BengaliFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 36.sp,
                lineHeight = 46.sp,
                color = textColor,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .alpha(omAlpha.value)
                    .scale(omScale.value)
                    .testTag("splash_joyguru"),
            )

            Spacer(modifier = Modifier.height(28.dp))

            // 3. Open book & clock artwork
            Box(
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .fillMaxWidth(0.72f)
                    .aspectRatio(1f)
                    .offset(y = artOffset.value.dp)
                    .alpha(artAlpha.value)
                    .clip(RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_splash_book_clock_1797866059445),
                    contentDescription = stringResource(R.string.splash_artwork_desc),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 4. "বুক সময়"
            Text(
                text = stringResource(R.string.brand_book_somoy),
                fontFamily = BengaliFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                lineHeight = 38.sp,
                color = omColor,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .offset(y = artOffset.value.dp)
                    .alpha(artAlpha.value)
                    .testTag("splash_book_somoy"),
            )
        }
    }
}
