package com.example.pikaroo.common.ui

import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import com.example.pikaroo.R

/** A grey block where content will be. It pulses softly, or stays still when the device has animations off. */
@Composable
fun SkeletonBox(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.small) {
    val resolver = LocalContext.current.contentResolver
    val animated = remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
    val alpha = if (animated) {
        val value by rememberInfiniteTransition(label = "skeleton").animateFloat(
            initialValue = 1f,
            targetValue = 0.5f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "skeleton alpha",
        )
        value
    } else {
        1f
    }
    Box(modifier.graphicsLayer { this.alpha = alpha }.background(MaterialTheme.colorScheme.secondaryContainer, shape))
}

/** Groups skeletons into one node that screen readers announce as [message]. */
@Composable
fun SkeletonGroup(
    modifier: Modifier = Modifier,
    message: String = stringResource(R.string.common_loading),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.clearAndSetSemantics {
            contentDescription = message
            liveRegion = LiveRegionMode.Polite
        },
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** Placeholder for a list of cards. */
@Composable
fun ListSkeleton(
    modifier: Modifier = Modifier,
    rows: Int = 3,
    message: String = stringResource(R.string.common_loading),
) {
    SkeletonGroup(modifier.fillMaxWidth(), message) {
        repeat(rows) {
            PickarooCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(Modifier.fillMaxWidth(0.5f).height(20.dp))
                    SkeletonBox(Modifier.fillMaxWidth(0.8f).height(16.dp))
                    SkeletonBox(Modifier.fillMaxWidth(0.3f).height(16.dp))
                }
            }
        }
    }
}

/** Placeholder for the two-column product grid. */
@Composable
fun ProductGridSkeleton(
    modifier: Modifier = Modifier,
    rows: Int = 3,
    message: String = stringResource(R.string.common_loading),
) {
    SkeletonGroup(modifier.fillMaxWidth(), message) {
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(2) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkeletonBox(Modifier.fillMaxWidth().aspectRatio(1.2f), MaterialTheme.shapes.medium)
                        SkeletonBox(Modifier.fillMaxWidth(0.8f).height(16.dp))
                        SkeletonBox(Modifier.fillMaxWidth(0.4f).height(16.dp))
                    }
                }
            }
        }
    }
}

/** Placeholder for a horizontal strip of cards. */
@Composable
fun CardStripSkeleton(
    modifier: Modifier = Modifier,
    message: String = stringResource(R.string.common_loading),
) {
    SkeletonGroup(modifier.fillMaxWidth(), message) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) { SkeletonBox(Modifier.weight(1f).height(112.dp), MaterialTheme.shapes.medium) }
        }
    }
}
