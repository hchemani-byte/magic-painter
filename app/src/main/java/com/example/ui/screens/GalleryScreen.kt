package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DrawingEntity
import com.example.ui.studio.ShareTargetSheet
import com.example.ui.studio.StudioViewModel
import com.example.ui.theme.GlassOverlayDark
import com.example.ui.theme.IndigoBorder
import com.example.ui.theme.IndigoCard
import com.example.ui.theme.IndigoSurface
import com.example.ui.theme.MidnightDeep
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
) {
    val items by viewModel.galleryItems.collectAsStateWithLifecycle()
    var previewDrawing by remember { mutableStateOf<DrawingEntity?>(null) }
    var shareTargetFile by remember { mutableStateOf<File?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MidnightDeep,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.gallery_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("gallery_back_button")) {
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
        if (items.isEmpty()) {
            EmptyGalleryView(
                onStartDrawing = onBack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                items(items, key = { it.id }) { drawing ->
                    GalleryItemCard(
                        drawing = drawing,
                        onOpenPreview = { previewDrawing = drawing },
                        onShare = { shareTargetFile = File(drawing.imagePath) },
                        onDelete = { viewModel.deleteGalleryItem(drawing.id, drawing.imagePath) },
                    )
                }
            }
        }
    }

    previewDrawing?.let { drawing ->
        Dialog(
            onDismissRequest = { previewDrawing = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MidnightDeep.copy(alpha = 0.96f))
                    .padding(16.dp),
            ) {
                AsyncImage(
                    model = File(drawing.imagePath),
                    contentDescription = stringResource(R.string.cd_saved_artwork),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 64.dp),
                )

                Surface(
                    shape = CircleShape,
                    color = GlassOverlayDark,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp),
                ) {
                    IconButton(onClick = { previewDrawing = null }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = TextPrimary,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = IndigoCard,
                    border = BorderStroke(1.dp, IndigoBorder),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(drawing.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(drawing.modeName, style = MaterialTheme.typography.bodySmall, color = NeonCyan)
                        }
                        IconButton(onClick = { shareTargetFile = File(drawing.imagePath) }) {
                            Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share), tint = NeonCyan)
                        }
                        IconButton(
                            onClick = {
                                viewModel.deleteGalleryItem(drawing.id, drawing.imagePath)
                                previewDrawing = null
                            },
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = NeonRed)
                        }
                    }
                }
            }
        }
    }

    shareTargetFile?.let { file ->
        ShareTargetSheet(
            onShareTarget = { pkg ->
                viewModel.shareFile(file, pkg)
                shareTargetFile = null
            },
            onDismiss = { shareTargetFile = null },
        )
    }
}

@Composable
private fun GalleryItemCard(
    drawing: DrawingEntity,
    onOpenPreview: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = IndigoCard,
        border = BorderStroke(1.dp, IndigoBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenPreview)
            .testTag("gallery_item_card"),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(IndigoSurface),
            ) {
                AsyncImage(
                    model = File(drawing.imagePath),
                    contentDescription = stringResource(R.string.cd_saved_artwork),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (drawing.accuracyScore > 0) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NeonGold,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = "${drawing.accuracyScore}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MidnightDeep,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    text = drawing.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = drawing.modeName,
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonCyan,
                    maxLines = 1,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onShare, modifier = Modifier.testTag("gallery_share_${drawing.id}")) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.action_share),
                            tint = NeonCyan,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("gallery_delete_${drawing.id}")) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = NeonRed,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyGalleryView(
    onStartDrawing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_empty_gallery) else null
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = IndigoCard,
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .aspectRatio(4f / 3f),
        ) {
            AsyncImage(
                model = R.drawable.img_empty_gallery,
                contentDescription = stringResource(R.string.cd_empty_gallery),
                placeholder = preview,
                error = preview,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = stringResource(R.string.gallery_empty_title),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.gallery_empty_desc),
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onStartDrawing,
            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = MidnightDeep),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.height(52.dp).testTag("gallery_start_drawing_button"),
        ) {
            Text(
                text = stringResource(R.string.gallery_start_drawing),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}
