package com.limpiagaleria.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.limpiagaleria.data.SortOrder
import com.limpiagaleria.ui.GalleryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: GalleryViewModel,
    onOpenAlbum: (String?) -> Unit,
    onOpenTrash: () -> Unit
) {
    val albums by vm.albums.collectAsState()
    val sortOrder by vm.currentSortOrder.collectAsState()
    val hideReviewed by vm.isHideReviewed.collectAsState()
    val trashQueue by vm.trashQueue.collectAsState()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("LimpiaGalería") },
                actions = {
                    IconButton(onClick = { vm.resetReviewedHistory() }) {
                        Icon(
                            Icons.Outlined.RestartAlt,
                            contentDescription = "Reiniciar historial de fotos revisadas"
                        )
                    }
                    IconButton(onClick = onOpenTrash) {
                        BadgedBox(
                            badge = {
                                if (trashQueue.isNotEmpty()) {
                                    Badge { Text("${trashQueue.size}") }
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Papelera")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Button(
                onClick = { onOpenAlbum(null) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Revisar todas las fotos")
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = sortOrder == SortOrder.NEWEST,
                    onClick = { vm.setSortOrder(SortOrder.NEWEST) },
                    label = { Text("Recientes") }
                )
                FilterChip(
                    selected = sortOrder == SortOrder.OLDEST,
                    onClick = { vm.setSortOrder(SortOrder.OLDEST) },
                    label = { Text("Antiguas") }
                )
                FilterChip(
                    selected = sortOrder == SortOrder.HEAVIEST,
                    onClick = { vm.setSortOrder(SortOrder.HEAVIEST) },
                    label = { Text("Más pesadas") }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Ocultar fotos ya revisadas", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = hideReviewed, onCheckedChange = { vm.setHideReviewed(it) })
            }

            Spacer(Modifier.height(8.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(albums, key = { it.bucketName }) { album ->
                    val mb = album.totalSizeBytes / (1024f * 1024f)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = album.photos.isNotEmpty()) {
                                onOpenAlbum(album.bucketName)
                            },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(album.coverUri)
                                    .size(Size(480, 480))
                                    .crossfade(true)
                                    .build(),
                                contentDescription = album.bucketName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp)
                                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                            )
                            Column(Modifier.padding(12.dp)) {
                                Text(album.bucketName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${album.photos.size} fotos · ${"%.1f".format(mb)} MB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
