package com.chessman.presentation.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.R
import com.chessman.core.designsystem.color.DarkChessmanColors
import com.chessman.core.designsystem.component.ChessmanLoadingIndicator
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.core.navigation.ChessmanRoute

@Composable
fun SplashRoute(
    onNavigate: (ChessmanRoute) -> Unit,
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.startResolution()
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SplashEffect.NavigateTo -> onNavigate(effect.destination)
            }
        }
    }

    SplashScreen(isResolving = uiState.isResolving)
}

/**
 * Branded Chessman splash screen rendered over a dark tournament-slate backdrop with gold accents.
 */
@Composable
fun SplashScreen(
    isResolving: Boolean,
    modifier: Modifier = Modifier,
) {
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { revealed = true }

    val emblemScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.86f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "splashEmblemScale",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 420),
        label = "splashContentAlpha",
    )

    val splashBackground = DarkChessmanColors.background
    val goldAccent = DarkChessmanColors.primary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(splashBackground)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        goldAccent.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(ChessmanTheme.spacing.xl),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .alpha(contentAlpha)
                .scale(emblemScale),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                imageVector = ChessmanIcons.BrandCrown,
                contentDescription = stringResource(R.string.cd_brand_emblem),
                modifier = Modifier.size(84.dp),
            )
            Spacer(modifier = Modifier.height(ChessmanTheme.spacing.lg))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = goldAccent,
            )
            Spacer(modifier = Modifier.height(ChessmanTheme.spacing.sm))
            Text(
                text = stringResource(R.string.splash_tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = DarkChessmanColors.textSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(ChessmanTheme.spacing.xxl))
            if (isResolving) {
                ChessmanLoadingIndicator(
                    message = stringResource(R.string.splash_loading),
                )
            }
        }
    }
}
