package com.shopkeeper.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PeopleOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shopkeeper.R
import com.shopkeeper.data.model.StaffMember
import com.shopkeeper.ui.screens.components.ShopCard
import com.shopkeeper.ui.screens.components.ShopEmptyState
import com.shopkeeper.ui.screens.components.ShopSectionHeader
import com.shopkeeper.ui.screens.components.ShopSnackbarHost
import com.shopkeeper.ui.screens.components.ShopTextField
import com.shopkeeper.ui.screens.components.ShopTopBar
import com.shopkeeper.ui.theme.ShopMotion
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.caption
import com.shopkeeper.ui.util.ObserveEffects
import com.shopkeeper.ui.util.showUserMessage
import com.shopkeeper.ui.viewmodel.StaffAction
import com.shopkeeper.ui.viewmodel.StaffEffect
import com.shopkeeper.ui.viewmodel.StaffUiState
import com.shopkeeper.ui.viewmodel.StaffViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch

/**
 * The Staff destination: owns the [StaffViewModel], shows its messages as snackbars and draws
 * [StaffScreen] (ADR-0007 part 1).
 */
@Composable
fun StaffRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StaffViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            // In its own coroutine, so a later effect never waits for a snackbar to go (ObserveEffects).
            is StaffEffect.ShowMessage -> scope.launch { snackbarHostState.showUserMessage(effect.message, context) }
        }
    }
    StaffScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        modifier = modifier,
        snackbarHostState = snackbarHostState
    )
}

/**
 * The shop's staff list. The owner adds staff by e-mail and removes them; staff see a notice
 * instead of the form. Stateless: everything comes from [state], and every tap goes to [onAction].
 */
@Composable
fun StaffScreen(
    state: StaffUiState,
    onAction: (StaffAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Scaffold(
        modifier = modifier,
        topBar = { ShopTopBar(title = stringResource(R.string.staff_title), onBack = onBack) },
        snackbarHost = { ShopSnackbarHost(snackbarHostState) }
    ) { padding ->
        // Edge to edge, the window doesn't shrink for the keyboard: the content keeps clear of it itself.
        StaffContent(
            state = state,
            onAction = onAction,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding).imePadding()
        )
    }
    StaffDialogs(state = state, onAction = onAction)
}

@Composable
private fun StaffContent(
    state: StaffUiState,
    onAction: (StaffAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // One scrolling column, so the form and the staff stay reachable in landscape or with the keyboard
        // open (P2-15). Not a LazyColumn: with two cards it would gain nothing, and the field would lose
        // focus (and the keyboard) once scrolled out of view. widthIn before fillMaxWidth: the other way
        // round the fill wins and the cap never applies.
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(ShopSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(ShopSpacing.Large)
        ) {
            if (state.isOwner) {
                AddStaffCard(
                    emailInput = state.emailInput,
                    emailError = state.emailError?.asString(),
                    onAction = onAction
                )
            } else {
                CollaboratorNotice()
            }
            StaffListCard(
                staff = state.staff,
                canRemove = state.isOwner,
                onRemove = { onAction(StaffAction.RemoveClicked(it)) }
            )
        }
    }
}

/** Shown to staff instead of the form: only the owner manages staff. */
@Composable
private fun CollaboratorNotice() {
    ShopCard(modifier = Modifier.fillMaxWidth()) {
        ShopSectionHeader(
            title = stringResource(R.string.staff_collaborator_title),
            icon = Icons.Default.Info,
            subtitle = stringResource(R.string.staff_collaborator_desc),
            modifier = Modifier.padding(ShopSpacing.Large)
        )
    }
}

/** The owner's form for adding a staff member by e-mail. */
@Composable
private fun AddStaffCard(emailInput: String, emailError: String?, onAction: (StaffAction) -> Unit) {
    ShopCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(ShopSpacing.Large)) {
            ShopSectionHeader(
                title = stringResource(R.string.staff_title),
                icon = Icons.Default.PersonAdd,
                subtitle = stringResource(R.string.staff_grant_access_subtitle)
            )

            Spacer(modifier = Modifier.height(ShopSpacing.Large))

            ShopTextField(
                value = emailInput,
                onValueChange = { onAction(StaffAction.EmailChanged(it)) },
                label = stringResource(R.string.staff_add_label),
                placeholder = stringResource(R.string.staff_add_placeholder),
                isError = emailError != null,
                errorMessage = emailError,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            )

            Spacer(modifier = Modifier.height(ShopSpacing.Medium))

            Button(
                onClick = { onAction(StaffAction.AddClicked) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.staff_add_button),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(ShopSpacing.Small))

            Text(
                text = stringResource(R.string.staff_add_instructions),
                style = MaterialTheme.typography.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** The shop's staff, or an empty state. The owner can remove each person. */
@Composable
private fun StaffListCard(
    staff: ImmutableList<StaffMember>,
    canRemove: Boolean,
    onRemove: (StaffMember) -> Unit,
    modifier: Modifier = Modifier
) {
    ShopCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(ShopSpacing.Large)) {
            ShopSectionHeader(
                title = stringResource(R.string.staff_list_header, staff.size),
                icon = Icons.Default.Group
            )

            Spacer(modifier = Modifier.height(ShopSpacing.Medium))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(ShopSpacing.Small))

            if (staff.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ShopEmptyState(
                        icon = Icons.Default.PeopleOutline,
                        title = stringResource(R.string.staff_empty_title),
                        subtitle = stringResource(R.string.staff_empty_subtitle)
                    )
                }
            } else {
                // A shop has a handful of staff, so the rows are a plain Column; it eases to its new height
                // as a member is added or removed.
                Column(
                    modifier = Modifier.animateContentSize(ShopMotion.sizeChange()),
                    verticalArrangement = Arrangement.spacedBy(ShopSpacing.Small)
                ) {
                    staff.forEach { member ->
                        key(member.email) {
                            StaffRow(member = member, canRemove = canRemove, onRemove = { onRemove(member) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffRow(
    member: StaffMember,
    canRemove: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = ShopSpacing.Medium, vertical = ShopSpacing.Medium),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = member.displayName.ifEmpty { member.email },
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = member.email,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (canRemove) {
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    // Names the member, so TalkBack says who the button removes (U-25).
                    contentDescription = stringResource(
                        R.string.action_remove_staff_named,
                        member.displayName.ifEmpty { member.email }
                    ),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
