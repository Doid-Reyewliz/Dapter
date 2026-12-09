package app.dapter.finance.presentation.components

import android.content.res.Configuration
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.DialogShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import kotlin.coroutines.cancellation.CancellationException

/**
 * Wraps dialog or sheet content in a Material 3 Expressive spring-physics entrance
 * (`scale` from 0.90f -> 1.0f with [ExpressiveMotionTokens.defaultSpatial] + alpha fade),
 * settling immediately at `1f` when system animators are disabled.
 */
@Composable
fun ExpressiveDialogEntrance(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val progress = remember { Animatable(if (animatorsEnabled) 0f else 1f) }
    val spatialSpec = ExpressiveMotionTokens.defaultSpatial<Float>()

    LaunchedEffect(animatorsEnabled) {
        if (!animatorsEnabled) {
            progress.snapTo(1f)
        } else {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spatialSpec
            )
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            val scale = 0.90f + (0.10f * p)
            scaleX = scale
            scaleY = scale
            alpha = p.coerceIn(0f, 1f)
        }
    ) {
        content()
    }
}

/**
 * Clean Material 3 Expressive Modal Dialog using pure tonal `surfaceContainerHigh`,
 * `DialogShape` (`extraLarge`), predictive back scrubbing,
 * and [ExpressiveDialogEntrance].
 */
@Composable
fun ExpressiveDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    shape: Shape = DialogShape,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties
    ) {
        var predictiveBackProgress by remember { mutableFloatStateOf(0f) }

        PredictiveBackHandler(enabled = properties.dismissOnBackPress) { progressFlow ->
            try {
                progressFlow.collect { backEvent ->
                    predictiveBackProgress = backEvent.progress.coerceIn(0f, 1f)
                }
                predictiveBackProgress = 0f
                onDismissRequest()
            } catch (_: CancellationException) {
                predictiveBackProgress = 0f
            }
        }

        ExpressiveDialogEntrance(
            modifier = modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .graphicsLayer {
                    val backScale = 1f - (0.06f * predictiveBackProgress)
                    scaleX = backScale
                    scaleY = backScale
                    alpha = 1f - (0.15f * predictiveBackProgress)
                }
        ) {
            Surface(
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                content()
            }
        }
    }
}

/**
 * Standard Alert Dialog implementation using M3 Expressive tonal surface, emphasized typography,
 * [FlowRow] wrapping actions (safe up to `fontScale = 2.0f`), [ButtonDefaults.shapes], and
 * >= 48.dp touch targets.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpressiveAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    text: String,
    confirmButtonText: String,
    onConfirm: () -> Unit,
    dismissButtonText: String? = null,
    onDismiss: (() -> Unit)? = null,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()

    ExpressiveDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (dismissButtonText != null && onDismiss != null) {
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            onDismiss()
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = dismissButtonText,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = {
                        tactile.onClick()
                        onConfirm()
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(
                        text = confirmButtonText,
                        style = MaterialTheme.typography.labelLargeEmphasized
                    )
                }
            }
        }
    }
}

@Preview(name = "Expressive Dialog - Light", showBackground = true)
@Preview(name = "Expressive Dialog - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun ExpressiveAlertDialogPreview() {
    DapterTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            ExpressiveAlertDialog(
                onDismissRequest = {},
                title = "Delete Transaction?",
                text = "Are you sure you want to delete this transaction? This action cannot be undone.",
                confirmButtonText = "Delete",
                onConfirm = {},
                dismissButtonText = "Cancel",
                onDismiss = {},
                icon = Icons.Default.DeleteOutline
            )
        }
    }
}
