package com.shopkeeper.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopMotion
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.bodyCompact
import com.shopkeeper.ui.theme.caption
import com.shopkeeper.ui.theme.fieldText
import com.shopkeeper.ui.util.ObserveEffects
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.rememberGoogleSignInLauncher
import com.shopkeeper.ui.util.signInAndReport
import com.shopkeeper.ui.viewmodel.AuthAction
import com.shopkeeper.ui.viewmodel.AuthEffect
import com.shopkeeper.ui.viewmodel.AuthUiState
import com.shopkeeper.ui.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

/**
 * Sign-in. Runs the Google account picker for the ViewModel (ADR-0007 part 7). Where the user goes
 * after signing in is decided by the session (ADR-0007 part 9), not here.
 *
 * @param isSigningOut the session is still logging the last user out; the buttons wait for it.
 */
@Composable
fun AuthRoute(
    isSigningOut: Boolean,
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val googleSignIn = rememberGoogleSignInLauncher()
    val scope = rememberCoroutineScope()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            // In its own coroutine, so the picker never holds up a later effect (ObserveEffects).
            AuthEffect.LaunchGoogleSignIn -> scope.launch {
                googleSignIn.signInAndReport(authorizedAccountsOnly = false) { result ->
                    viewModel.onAction(AuthAction.GoogleSignInFinished(result))
                }
            }
        }
    }
    AuthScreen(
        state = if (isSigningOut) state.copy(isWorking = true) else state,
        onAction = viewModel::onAction,
        modifier = modifier
    )
}

/** Google sign-in and Demo Mode. Stateless: everything comes from [state], and every tap goes to [onAction]. */
@Composable
fun AuthScreen(
    state: AuthUiState,
    onAction: (AuthAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(ShopSpacing.LargePlus),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(ShopSpacing.ExtraLarge),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AuthHeader()

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(modifier = Modifier.height(ShopSpacing.LargePlus))

                GoogleSignInButton(isWorking = state.isWorking, onClick = { onAction(AuthAction.GoogleSignInClicked) })

                Spacer(modifier = Modifier.height(ShopSpacing.Medium))

                DemoModeButton(enabled = !state.isWorking, onClick = { onAction(AuthAction.DemoModeClicked) })

                AuthErrorBanner(error = state.error)
            }
        }
    }
}

/** The shop icon, the app's name and its tagline. */
@Composable
private fun AuthHeader() {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Store,
                contentDescription = stringResource(R.string.auth_title),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(42.dp)
            )
        }

        Spacer(modifier = Modifier.height(ShopSpacing.Large))

        Text(
            text = stringResource(R.string.auth_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Text(
            text = stringResource(R.string.auth_tagline),
            style = MaterialTheme.typography.bodyCompact,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = ShopSpacing.ExtraSmall, bottom = ShopSpacing.Large)
        )
    }
}

/** Signs in with Google; shows progress while sign-in (or a logout) is running. */
@Composable
private fun GoogleSignInButton(isWorking: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        enabled = !isWorking
    ) {
        if (isWorking) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
            Text(
                text = stringResource(R.string.action_loading),
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.SemiBold
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                Text(
                    text = stringResource(R.string.auth_google_sign_in),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.fieldText
                )
            }
        }
    }
}

/** Opens a local-only demo shop that never syncs. */
@Composable
private fun DemoModeButton(enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .testTag("demo_mode_button")
            .fillMaxWidth()
            .height(48.dp),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(ShopSpacing.Small))
            Text(
                text = stringResource(R.string.auth_continue_demo),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

/** Why the last sign-in failed, until the next attempt. */
@Composable
private fun AuthErrorBanner(error: UiText?) {
    AnimatedVisibility(
        visible = error != null,
        enter = ShopMotion.expandIn(),
        exit = ShopMotion.collapseOut()
    ) {
        val errorMsg = error?.asString().orEmpty()
        Column {
            Spacer(modifier = Modifier.height(ShopSpacing.Large))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(ShopSpacing.Medium)
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.auth_error_prefix, errorMsg),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (errorMsg.contains("DEVELOPER_ERROR") || errorMsg.contains("Code 10")) {
                        Spacer(modifier = Modifier.height(ShopSpacing.Small))
                        Text(
                            text = stringResource(R.string.auth_demo_disclaimer),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.caption
                        )
                    }
                }
            }
        }
    }
}
