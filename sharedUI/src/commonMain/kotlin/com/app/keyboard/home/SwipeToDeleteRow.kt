// SPDX-License-Identifier: AGPL-3.0-only
// Based on Bluke (https://github.com/arnav-kr/Bluke), AGPL-3.0.
// Modified for this project by xpwang, 2026-12-17.
package com.app.keyboard.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// 操作区宽度：容纳 49dp 圆形按钮 + 左右留白。
private val RevealWidth = 88.dp

// iOS 系统色（深色模式）：删除红 systemRed。
private val IosDeleteRed = Color(0xFFFF3B30)

/**
 * 左滑删除包装（仅 iOS），视觉与交互对齐 iPhone 备忘录：
 *
 * 圆形删除按钮固定在右侧、圆外透明（无黑色底）、圆心与横条中心在同一水平线。静止时按钮缩放
 * 为 0、完全不可见；向左滑动时内容用 snapTo 1:1 跟手平移，按钮在滑动进度越过 50% 后开始
 * 「从小到大」生长，到约 95% 进度达到完整 49dp（红色圆 + 白色垃圾桶图标）。点击圆按钮执行
 * [onDelete]，抬手后用临界阻尼 spring 柔和吸附。Android 端直接渲染原内容、行为不变。
 */
@Composable
fun SwipeToDeleteRow(
    onDelete: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (!isIosPlatform()) {
        content()
        return
    }

    val density = LocalDensity.current
    val revealPx = with(density) { RevealWidth.toPx() }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // 临界阻尼 spring：无回弹、平滑减速，对应 Apple 最常见的柔和手感。
    val settleSpec = spring<Float>(
        dampingRatio = 1.0f,
        stiffness = Spring.StiffnessMedium,
    )

    Box(Modifier.fillMaxWidth()) {
        // 底层：圆形删除按钮，固定靠右、垂直居中。外层只负责定位，缩放作用在圆自身上，
        // pivot 即圆心，所以缩放过程中圆心的 x、y 坐标始终固定。
        Box(
            modifier = Modifier.matchParentSize(),
            contentAlignment = Alignment.CenterEnd,
        ) {
            // 红色圆形按钮（49dp），白色垃圾桶图标。
            Box(
                modifier = Modifier
                    .padding(end = 19.5.dp)
                    .size(49.dp)
                    .graphicsLayer {
                        // 滑动进度 0..1。
                        val p = (-offsetX.value / revealPx).coerceIn(0f, 1f)
                        // 前 50% 不出现，50%..95% 线性（轻微 ease）生长到完整尺寸。
                        // transformOrigin 默认 Center（圆心），缩放时圆心不动。
                        val s = ((p - 0.5f) / 0.45f).coerceIn(0f, 1f)
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(IosDeleteRed)
                    .clickable { onDelete() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    HomeIcons.Delete,
                    contentDescription = "Delete",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        // 上层：内容，跟手平移。用 draggable：拖拽 snapTo 做到 1:1 无延迟，onDragStopped
        // 把手指释放速度交给 spring，实现 Apple 强调的速度交接、无停顿感。
        val dragState = rememberDraggableState { delta ->
            scope.launch {
                // 只允许在 0 与 -revealPx 之间左滑。
                val target = (offsetX.value + delta).coerceIn(-revealPx, 0f)
                offsetX.snapTo(target)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStopped = { velocity ->
                        // 越过一半距离则展开，否则收回；initialVelocity 继承手指速度。
                        val target =
                            if (offsetX.value < -revealPx / 2f) -revealPx else 0f
                        offsetX.animateTo(
                            targetValue = target,
                            initialVelocity = velocity,
                            animationSpec = settleSpec,
                        )
                    },
                ),
        ) {
            content()
        }
    }
}
