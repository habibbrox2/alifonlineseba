package com.aliftools.admin.ui.components.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.aliftools.admin.ui.model.ScreenState
import com.aliftools.admin.ui.theme.AlifAdminTheme

/**
 * Uniform renderer for [ScreenState]. Loading is a skeleton, empty/error reuse
 * shared components, offline is explicit, forbidden has no retry loop, and
 * unauthorized routes back to login. No color-only status.
 */
@Composable
fun ScreenStateView(
    state: ScreenState,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    onLogin: () -> Unit = {},
    onEmptyAction: () -> Unit = {},
    emptyActionLabel: String? = null,
    emptyIcon: ImageVector = Icons.Outlined.Inbox,
    loadingRows: Int = 4,
) {
    when (state) {
        is ScreenState.Loading -> LoadingSkeleton(modifier = modifier, rows = loadingRows)

        is ScreenState.Empty -> EmptyState(
            icon = emptyIcon,
            title = state.message,
            modifier = modifier,
            actionLabel = state.actionLabel ?: emptyActionLabel,
            onAction = onEmptyAction,
        )

        is ScreenState.Error -> ErrorState(
            message = state.message,
            onRetry = onRetry,
            modifier = modifier,
        )

        is ScreenState.Offline -> ErrorState(
            message = ScreenState.OFFLINE_MESSAGE,
            onRetry = onRetry,
            modifier = modifier,
        )

        is ScreenState.Forbidden -> EmptyState(
            icon = Icons.Outlined.Lock,
            title = ScreenState.FORBIDDEN_MESSAGE,
            modifier = modifier,
            message = null,
            actionLabel = null,
            onAction = null,
        )

        is ScreenState.Unauthorized -> EmptyState(
            icon = Icons.Outlined.Lock,
            title = ScreenState.UNAUTHORIZED_MESSAGE,
            modifier = modifier,
            actionLabel = ScreenState.LOGIN_LABEL,
            onAction = onLogin,
        )
    }
}

/** Loading skeleton shared by every Phase-A screen. */
@Composable
fun LoadingSkeleton(
    modifier: Modifier = Modifier,
    rows: Int = 4,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        repeat(rows.coerceAtLeast(1)) { index ->
            SkeletonBlock(
                modifier = Modifier.fillMaxWidth(),
                height = if (index % 3 == 0) 24.dp else 16.dp,
            )
        }
    }
}

@Preview(name = "ScreenState Loading", showBackground = true, fontScale = 2.0f)
@Composable
private fun ScreenStateLoadingPreview() {
    AlifAdminTheme { Surface { ScreenStateView(ScreenState.Loading) } }
}

@Preview(name = "ScreenState Empty", showBackground = true, fontScale = 2.0f)
@Composable
private fun ScreenStateEmptyPreview() {
    AlifAdminTheme {
        Surface {
            ScreenStateView(
                state = ScreenState.Empty(message = ScreenState.DEFAULT_EMPTY_MESSAGE, actionLabel = ScreenState.RETRY_LABEL),
                onEmptyAction = {},
            )
        }
    }
}

@Preview(name = "ScreenState Error", showBackground = true, fontScale = 2.0f)
@Composable
private fun ScreenStateErrorPreview() {
    AlifAdminTheme { Surface { ScreenStateView(ScreenState.Error("লোড ব্যর্থ হয়েছে"), onRetry = {}) } }
}

@Preview(name = "ScreenState Offline", showBackground = true, fontScale = 2.0f)
@Composable
private fun ScreenStateOfflinePreview() {
    AlifAdminTheme { Surface { ScreenStateView(ScreenState.Offline, onRetry = {}) } }
}

@Preview(name = "ScreenState Forbidden", showBackground = true, fontScale = 2.0f)
@Composable
private fun ScreenStateForbiddenPreview() {
    AlifAdminTheme { Surface { ScreenStateView(ScreenState.Forbidden) } }
}

@Preview(name = "ScreenState Unauthorized", showBackground = true, fontScale = 2.0f)
@Composable
private fun ScreenStateUnauthorizedPreview() {
    AlifAdminTheme { Surface { ScreenStateView(ScreenState.Unauthorized, onLogin = {}) } }
}
