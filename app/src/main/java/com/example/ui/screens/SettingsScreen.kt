package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ar.MediaExportManager
import com.example.ui.studio.StudioViewModel
import com.example.ui.theme.IndigoBorder
import com.example.ui.theme.IndigoCard
import com.example.ui.theme.IndigoSurface
import com.example.ui.theme.MidnightDeep
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onOpenAbout: () -> Unit,
    onReplayOnboarding: () -> Unit,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val apkSizeMb = remember { MediaExportManager.getInstalledApkSizeMb(context) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MidnightDeep,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = IndigoSurface,
                    titleContentColor = TextPrimary,
                    navigationIconContentColor = TextPrimary,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_section_experience),
                style = MaterialTheme.typography.titleSmall,
                color = NeonCyan,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            SettingToggleRow(
                icon = Icons.Rounded.VolumeUp,
                accent = NeonCyan,
                title = stringResource(R.string.settings_sound),
                subtitle = stringResource(R.string.settings_sound_desc),
                checked = settings.soundEnabled,
                onCheckedChange = viewModel::setSoundEnabled,
                tag = "setting_sound_toggle",
            )
            SettingToggleRow(
                icon = Icons.Rounded.RecordVoiceOver,
                accent = NeonLime,
                title = stringResource(R.string.settings_voice),
                subtitle = stringResource(R.string.settings_voice_desc),
                checked = settings.voiceEnabled,
                onCheckedChange = viewModel::setVoiceEnabled,
                tag = "setting_voice_toggle",
            )
            SettingToggleRow(
                icon = Icons.Rounded.ViewInAr,
                accent = NeonCyan,
                title = stringResource(R.string.settings_env_harmony),
                subtitle = stringResource(R.string.settings_env_harmony_desc),
                checked = settings.environmentBlendingEnabled,
                onCheckedChange = viewModel::setEnvironmentBlendingEnabled,
                tag = "setting_env_harmony_toggle",
            )
            SettingToggleRow(
                icon = Icons.Rounded.Vibration,
                accent = NeonGold,
                title = stringResource(R.string.settings_vibration),
                subtitle = stringResource(R.string.settings_vibration_desc),
                checked = settings.vibrationEnabled,
                onCheckedChange = viewModel::setVibrationEnabled,
                tag = "setting_vibration_toggle",
            )
            SettingToggleRow(
                icon = Icons.Rounded.GridOn,
                accent = NeonLime,
                title = stringResource(R.string.settings_grid),
                subtitle = stringResource(R.string.settings_grid_desc),
                checked = settings.showArGrid,
                onCheckedChange = viewModel::setShowArGrid,
                tag = "setting_grid_toggle",
            )
            SettingToggleRow(
                icon = Icons.Rounded.PanTool,
                accent = NeonMagenta,
                title = stringResource(R.string.settings_hand_tracker),
                subtitle = stringResource(R.string.settings_hand_tracker_desc),
                checked = settings.handTrackingEnabled,
                onCheckedChange = viewModel::setHandTrackingEnabled,
                tag = "setting_hand_tracker_toggle",
            )

            // شريط حساسية التقاط الإصبع
            SettingSliderCard(
                icon = Icons.Rounded.PanTool,
                accent = NeonMagenta,
                title = stringResource(R.string.settings_hand_sensitivity),
                valueText = "${(settings.handTrackingSensitivity * 100).toInt()}%",
                value = settings.handTrackingSensitivity,
                valueRange = 0.3f..1.0f,
                onValueChange = viewModel::setHandTrackingSensitivity,
            )

            // شريط قوة التوهج
            SettingSliderCard(
                icon = Icons.Rounded.AutoAwesome,
                accent = NeonGold,
                title = stringResource(R.string.settings_glow_level),
                valueText = "${(settings.glowIntensity * 100).toInt()}%",
                value = settings.glowIntensity,
                valueRange = 0.2f..1.5f,
                onValueChange = viewModel::setGlowIntensity,
            )

            // شريط تعتيم الكاميرا لإبراز النيون في الإضاءة القوية
            SettingSliderCard(
                icon = Icons.Rounded.Brightness6,
                accent = NeonCyan,
                title = stringResource(R.string.settings_camera_dim),
                valueText = "${(settings.cameraDimLevel * 100).toInt()}%",
                value = settings.cameraDimLevel,
                valueRange = 0f..0.72f,
                onValueChange = viewModel::setCameraDimLevel,
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.settings_section_info),
                style = MaterialTheme.typography.titleSmall,
                color = NeonCyan,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            SettingLinkRow(
                icon = Icons.Rounded.Share,
                accent = NeonLime,
                title = stringResource(R.string.settings_share_apk),
                subtitle = when {
                    uiState.isSharingApk -> stringResource(R.string.msg_apk_preparing)
                    apkSizeMb > 0.1f -> stringResource(R.string.settings_share_apk_desc_size, apkSizeMb)
                    else -> stringResource(R.string.settings_share_apk_desc)
                },
                isLoading = uiState.isSharingApk,
                onClick = { viewModel.shareAppApk(context) },
                tag = "setting_share_apk",
            )

            SettingLinkRow(
                icon = Icons.Rounded.CleaningServices,
                accent = NeonMagenta,
                title = stringResource(R.string.settings_clear_cache),
                subtitle = stringResource(R.string.settings_clear_cache_desc),
                onClick = { viewModel.clearAppCache(context) },
                tag = "setting_clear_cache",
            )

            SettingLinkRow(
                icon = Icons.Rounded.School,
                accent = NeonCyan,
                title = stringResource(R.string.settings_replay_onboarding),
                subtitle = stringResource(R.string.settings_replay_onboarding_desc),
                onClick = onReplayOnboarding,
                tag = "setting_replay_onboarding",
            )

            SettingLinkRow(
                icon = Icons.Rounded.Info,
                accent = NeonGold,
                title = stringResource(R.string.action_about),
                subtitle = stringResource(R.string.about_version),
                onClick = onOpenAbout,
                tag = "setting_open_about",
            )

            Spacer(modifier = Modifier.height(22.dp))

            // التذييل الإلزامي باسم المطور
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = IndigoSurface,
                border = BorderStroke(1.dp, NeonGold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.developer_footer),
                    style = MaterialTheme.typography.titleSmall,
                    color = NeonGold,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 16.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SettingSliderCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = IndigoCard,
        border = BorderStroke(1.dp, IndigoBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(title, style = MaterialTheme.typography.titleSmall)
                }
                Text(valueText, color = accent, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                ),
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = IndigoCard,
        border = BorderStroke(1.dp, IndigoBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = accent, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MidnightDeep,
                    checkedTrackColor = NeonCyan,
                ),
                modifier = Modifier.testTag(tag),
            )
        }
    }
}

@Composable
private fun SettingLinkRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    isLoading: Boolean = false,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = IndigoCard,
        border = BorderStroke(1.dp, if (isLoading) accent.copy(alpha = 0.6f) else IndigoBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isLoading, onClick = onClick)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = accent,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(24.dp),
                )
            } else {
                Icon(imageVector = icon, contentDescription = title, tint = accent, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}
