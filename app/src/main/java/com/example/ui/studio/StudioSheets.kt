package com.example.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ar.AppMode
import com.example.ar.BrushStyle
import com.example.core.AppConstants
import com.example.ui.theme.IndigoBorder
import com.example.ui.theme.IndigoCard
import com.example.ui.theme.IndigoSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorPickerSheet(
    mode: AppMode,
    selectedColor: Color,
    onSelectColor: (Color) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = if (mode == AppMode.KIDS) AppConstants.KIDS_COLORS else AppConstants.NEON_COLORS
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = IndigoSurface,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.action_colors),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(16.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (mode == AppMode.KIDS) 3 else 4),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (mode == AppMode.KIDS) 170.dp else 210.dp),
            ) {
                items(colors) { color ->
                    val isSelected = color == selectedColor
                    Box(
                        modifier = Modifier
                            .size(if (mode == AppMode.KIDS) 68.dp else 54.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 3.dp else 1.5.dp,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                                shape = CircleShape,
                            )
                            .clickable {
                                onSelectColor(color)
                                onDismiss()
                            }
                            .testTag("neon_color_item"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.action_colors),
                                tint = if (color.luminance() > 0.5f) Color.Black else Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrushStyleSheet(
    selectedStyle: BrushStyle,
    thickness: Float,
    glowIntensity: Float,
    onSelectStyle: (BrushStyle) -> Unit,
    onThicknessChange: (Float) -> Unit,
    onGlowChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = IndigoSurface,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.action_brush),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.height(14.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(BrushStyle.entries) { style ->
                    val selected = style == selectedStyle
                    val icon = when (style) {
                        BrushStyle.NEON -> Icons.Rounded.AutoAwesome
                        BrushStyle.RAINBOW -> Icons.Rounded.Palette
                        BrushStyle.FIRE -> Icons.Rounded.LocalFireDepartment
                        BrushStyle.CHALK -> Icons.Rounded.Check
                        BrushStyle.LASER -> Icons.Rounded.Bolt
                    }
                    Surface(
                        onClick = { onSelectStyle(style) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) NeonCyan.copy(alpha = 0.2f) else IndigoCard,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) NeonCyan else IndigoBorder,
                        ),
                        modifier = Modifier.testTag("brush_style_${style.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = stringResource(style.labelRes),
                                tint = if (selected) NeonCyan else TextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(style.labelRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) NeonCyan else TextPrimary,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.brush_thickness), style = MaterialTheme.typography.titleSmall)
                Text("${thickness.toInt()} px", style = MaterialTheme.typography.labelLarge, color = NeonGold)
            }
            Slider(
                value = thickness,
                onValueChange = onThicknessChange,
                valueRange = 5f..32f,
                colors = SliderDefaults.colors(
                    thumbColor = NeonCyan,
                    activeTrackColor = NeonCyan,
                ),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.brush_glow), style = MaterialTheme.typography.titleSmall)
                Text("${(glowIntensity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = NeonMagenta)
            }
            Slider(
                value = glowIntensity,
                onValueChange = onGlowChange,
                valueRange = 0.2f..1.5f,
                colors = SliderDefaults.colors(
                    thumbColor = NeonMagenta,
                    activeTrackColor = NeonMagenta,
                ),
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareTargetSheet(
    onShareTarget: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = IndigoSurface,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(
                text = stringResource(R.string.share_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ShareTargetButton(
                    label = stringResource(R.string.share_whatsapp),
                    accent = Color(0xFF25D366),
                    icon = Icons.Rounded.Share,
                    tag = "share_whatsapp_button",
                    onClick = { onShareTarget(AppConstants.PACKAGE_WHATSAPP) },
                )
                ShareTargetButton(
                    label = stringResource(R.string.share_tiktok),
                    accent = NeonCyan,
                    icon = Icons.Rounded.Videocam,
                    tag = "share_tiktok_button",
                    onClick = { onShareTarget(AppConstants.PACKAGE_TIKTOK) },
                )
                ShareTargetButton(
                    label = stringResource(R.string.share_instagram),
                    accent = NeonMagenta,
                    icon = Icons.Rounded.AutoAwesome,
                    tag = "share_instagram_button",
                    onClick = { onShareTarget(AppConstants.PACKAGE_INSTAGRAM) },
                )
                ShareTargetButton(
                    label = stringResource(R.string.share_more),
                    accent = NeonGold,
                    icon = Icons.Rounded.Share,
                    tag = "share_more_button",
                    onClick = { onShareTarget(null) },
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ShareTargetButton(
    label: String,
    accent: Color,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.2f))
                .border(1.5.dp, accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = accent, modifier = Modifier.size(26.dp))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TextPrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChallengePickerSheet(
    currentIndex: Int,
    bestScores: Map<String, Int>,
    isLoadingAiIdea: Boolean,
    aiErrorMessage: String?,
    onSuggestAiIdea: () -> Unit,
    onSelectChallenge: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCategory by remember {
        mutableStateOf(com.example.ar.ShapeCategory.ALL)
    }
    val allTemplates = com.example.ar.ShapeRecognizer.challengeTemplates
    val filteredIndexed = allTemplates.mapIndexed { idx, tpl -> idx to tpl }
        .filter { selectedCategory == com.example.ar.ShapeCategory.ALL || it.second.shape.category == selectedCategory }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = IndigoSurface,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(
                text = stringResource(R.string.challenge_pick),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(10.dp))

            // زر اقتراح تحدي إبداعي جديد عبر Gemini AI
            Surface(
                onClick = onSuggestAiIdea,
                enabled = !isLoadingAiIdea,
                shape = RoundedCornerShape(16.dp),
                color = NeonMagenta.copy(alpha = 0.18f),
                border = BorderStroke(1.2.dp, NeonMagenta.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_suggest_idea_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (isLoadingAiIdea) {
                        CircularProgressIndicator(
                            color = NeonGold,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = NeonGold,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (isLoadingAiIdea) R.string.ai_suggest_idea_loading else R.string.ai_suggest_idea_button,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (!aiErrorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = aiErrorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFF8FA3),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // شرائح تصفية الفئات
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(com.example.ar.ShapeCategory.entries) { cat ->
                    val active = selectedCategory == cat
                    Surface(
                        onClick = { selectedCategory = cat },
                        shape = RoundedCornerShape(16.dp),
                        color = if (active) NeonCyan.copy(alpha = 0.24f) else IndigoCard,
                        border = BorderStroke(1.dp, if (active) NeonCyan else IndigoBorder),
                    ) {
                        Text(
                            text = stringResource(cat.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) NeonCyan else TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
            ) {
                items(filteredIndexed) { (idx, template) ->
                    val selected = idx == currentIndex
                    val best = bestScores[template.shape.name] ?: 0
                    val stars = when {
                        best >= 85 -> 3
                        best >= 70 -> 2
                        best >= 45 -> 1
                        else -> 0
                    }
                    Surface(
                        onClick = { onSelectChallenge(idx) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) NeonCyan.copy(alpha = 0.2f) else IndigoCard,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) NeonCyan else IndigoBorder,
                        ),
                        modifier = Modifier.testTag("challenge_pick_${template.shape.name.lowercase()}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = template.shape.emoji,
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(template.shape.labelRes),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) NeonCyan else TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (stars == 0) "☆☆☆" else "★".repeat(stars) + "☆".repeat(3 - stars),
                                style = MaterialTheme.typography.labelLarge,
                                color = NeonGold,
                            )
                            if (best > 0) {
                                Text(
                                    text = stringResource(R.string.challenge_best, best),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
