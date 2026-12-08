package com.example.ternakku.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ternakku.ui.theme.SkeletonBaseDark
import com.example.ternakku.ui.theme.SkeletonBaseLight
import com.example.ternakku.ui.theme.SkeletonHighlightDark
import com.example.ternakku.ui.theme.SkeletonHighlightLight
import com.example.ternakku.ui.theme.TernakKUTheme

object SkeletonTestTags {
    const val HEWAN_LIST_SKELETON = "hewan_list_skeleton"
    const val HEWAN_DETAIL_SKELETON = "hewan_detail_skeleton"
    const val HEWAN_FORM_SKELETON = "hewan_form_skeleton"
}

/**
 * Menyediakan progress shimmer bersama [0f..1f] yang dibaca pada fase draw (`drawBehind`)
 * sehingga animasi tidak memicu recomposition berulang pada setiap frame.
 */
@Composable
fun rememberSkeletonShimmerProgress(): State<Float> {
    val transition = rememberInfiniteTransition(label = "ternakku_skeleton_shimmer")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_progress"
    )
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    shimmerProgress: State<Float> = rememberSkeletonShimmerProgress()
) {
    val isDark = isSystemInDarkTheme()
    val baseColor: Color = if (isDark) SkeletonBaseDark else SkeletonBaseLight
    val highlightColor: Color = if (isDark) SkeletonHighlightDark else SkeletonHighlightLight

    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                val width = size.width.coerceAtLeast(1f)
                val progress = shimmerProgress.value
                val startX = (progress * 2f - 0.5f) * width
                val brush = Brush.linearGradient(
                    colors = listOf(baseColor, highlightColor, baseColor),
                    start = Offset(startX, 0f),
                    end = Offset(startX + width * 0.65f, size.height)
                )
                drawRect(brush = brush)
            }
    )
}

/**
 * Skeleton untuk initial loading pada Daftar Hewan:
 * menyerupai kartu hewan dengan thumbnail (76x72dp), nama, jenis/info singkat, harga, dan status badge.
 */
@Composable
fun HewanListSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 4
) {
    val shimmer = rememberSkeletonShimmerProgress()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(SkeletonTestTags.HEWAN_LIST_SKELETON),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(itemCount) {
            HewanCardSkeleton(shimmerProgress = shimmer)
        }
    }
}

@Composable
private fun HewanCardSkeleton(
    shimmerProgress: State<Float>
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SkeletonBox(
                modifier = Modifier.size(width = 76.dp, height = 72.dp),
                shape = RoundedCornerShape(14.dp),
                shimmerProgress = shimmerProgress
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                SkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(18.dp),
                    shape = RoundedCornerShape(6.dp),
                    shimmerProgress = shimmerProgress
                )

                SkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(14.dp),
                    shape = RoundedCornerShape(6.dp),
                    shimmerProgress = shimmerProgress
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkeletonBox(
                        modifier = Modifier
                            .width(108.dp)
                            .height(17.dp),
                        shape = RoundedCornerShape(6.dp),
                        shimmerProgress = shimmerProgress
                    )
                    SkeletonBox(
                        modifier = Modifier
                            .width(68.dp)
                            .height(22.dp),
                        shape = RoundedCornerShape(50),
                        shimmerProgress = shimmerProgress
                    )
                }
            }
        }
    }
}

/**
 * Skeleton untuk initial loading pada Detail Hewan:
 * menyerupai hero visual, nama, harga & status badge, grid informasi 2x2, dan tombol Edit/Hapus.
 */
@Composable
fun HewanDetailSkeleton(
    modifier: Modifier = Modifier
) {
    val shimmer = rememberSkeletonShimmerProgress()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(SkeletonTestTags.HEWAN_DETAIL_SKELETON),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Skeleton Hero Image / Visual Placeholder
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp),
            shape = RoundedCornerShape(20.dp),
            shimmerProgress = shimmer
        )

        // Skeleton Title + Price & Status
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonBox(
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(24.dp),
                shape = RoundedCornerShape(8.dp),
                shimmerProgress = shimmer
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkeletonBox(
                    modifier = Modifier
                        .width(148.dp)
                        .height(26.dp),
                    shape = RoundedCornerShape(8.dp),
                    shimmerProgress = shimmer
                )
                SkeletonBox(
                    modifier = Modifier
                        .width(78.dp)
                        .height(26.dp),
                    shape = RoundedCornerShape(50),
                    shimmerProgress = shimmer
                )
            }
        }

        // Skeleton 2x2 Info Grid Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                repeat(2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SkeletonBox(
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(12.dp),
                            shimmerProgress = shimmer
                        )
                        SkeletonBox(
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(12.dp),
                            shimmerProgress = shimmer
                        )
                    }
                }
            }
        }

        // Skeleton Side-by-Side Action Buttons (Edit & Hapus)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SkeletonBox(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                shimmerProgress = shimmer
            )
            SkeletonBox(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                shimmerProgress = shimmer
            )
        }
    }
}

/**
 * Skeleton untuk initial loading pada Edit Hewan Form:
 * menampilkan kerangka label + input fields dan tombol submit sementara data awal sedang dimuat.
 */
@Composable
fun HewanFormSkeleton(
    modifier: Modifier = Modifier
) {
    val shimmer = rememberSkeletonShimmerProgress()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(SkeletonTestTags.HEWAN_FORM_SKELETON),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                repeat(4) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkeletonBox(
                            modifier = Modifier
                                .width(110.dp)
                                .height(14.dp),
                            shape = RoundedCornerShape(5.dp),
                            shimmerProgress = shimmer
                        )
                        SkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(14.dp),
                            shimmerProgress = shimmer
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(
                        modifier = Modifier
                            .width(72.dp)
                            .height(14.dp),
                        shape = RoundedCornerShape(5.dp),
                        shimmerProgress = shimmer
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SkeletonBox(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            shimmerProgress = shimmer
                        )
                        SkeletonBox(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            shimmerProgress = shimmer
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(14.dp),
            shimmerProgress = shimmer
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HewanListSkeletonPreview() {
    TernakKUTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            HewanListSkeleton(
                itemCount = 3,
                modifier = Modifier.padding(20.dp)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HewanDetailSkeletonPreview() {
    TernakKUTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            HewanDetailSkeleton(modifier = Modifier.padding(20.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HewanFormSkeletonPreview() {
    TernakKUTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            HewanFormSkeleton(modifier = Modifier.padding(20.dp))
        }
    }
}
