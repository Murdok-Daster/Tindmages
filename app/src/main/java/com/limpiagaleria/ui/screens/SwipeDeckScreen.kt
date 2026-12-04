package com.limpiagaleria.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.limpiagaleria.data.PhotoItem
import com.limpiagaleria.ui.GalleryViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeDeckScreen(
    vm: GalleryViewModel,
    onBack: () -> Unit,
    onOpenTrash: () -> Unit
) {
    val deck by vm.currentDeck.collectAsState()
    val trashQueue by vm.trashQueue.collectAsState()
    val canUndo by vm.canUndo.collectAsState()
    val activeBucket by vm.activeBucket.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var zoomPhoto by remember { mutableStateOf<PhotoItem?>(null) }
    val topPhoto = deck.firstOrNull()
    val offsetX = remember(topPhoto?.id) { Animatable(0f) }

    LaunchedEffect(deck.isEmpty(), trashQueue.isNotEmpty()) {
        if (deck.isEmpty() && trashQueue.isNotEmpty()) {
            onOpenTrash()
        }
    }

    var initialCount by remember(activeBucket) { mutableIntStateOf(0) }
    LaunchedEffect(deck.size, activeBucket) {
        if (deck.size > initialCount) initialCount = deck.size
    }
    val totalCount = maxOf(initialCount, deck.size)
    val currentStep = if (deck.isEmpty()) totalCount else (totalCount - deck.size + 1).coerceAtLeast(1)

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                title = {
                    Column {
                        Text(activeBucket ?: "Todas las fotos", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "$currentStep / $totalCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenTrash) {
                        BadgedBox(
                            badge = {
                                if (trashQueue.isNotEmpty()) {
                                    Badge(containerColor = Color(0xFFEF4444)) {
                                        Text("${trashQueue.size}", color = Color.White)
                                    }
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
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (topPhoto != null) {
                    val rotation = (offsetX.value / 25f).coerceIn(-14f, 14f)
                    val keepAlpha = ((offsetX.value - 40f) / 140f).coerceIn(0f, 1f)
                    val deleteAlpha = ((-offsetX.value - 40f) / 140f).coerceIn(0f, 1f)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                            .rotate(rotation)
                            .clip(RoundedCornerShape(28.dp))
                            .pointerInput(topPhoto.id) {
                                detectDragGestures(
                                    onDragEnd = {
                                        scope.launch {
                                            when {
                                                offsetX.value > 180f -> {
                                                    offsetX.animateTo(900f)
                                                    vm.swipeKeep(topPhoto)
                                                }
                                                offsetX.value < -180f -> {
                                                    offsetX.animateTo(-900f)
                                                    vm.swipeTrash(topPhoto)
                                                }
                                                else -> offsetX.animateTo(0f)
                                            }
                                        }
                                    },
                                    onDrag = { _, dragAmount ->
                                        scope.launch { offsetX.snapTo(offsetX.value + dragAmount.x) }
                                    }
                                )
                            }
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(topPhoto.uri)
                                .size(Size(1080, 1440))
                                .crossfade(true)
                                .build(),
                            contentDescription = topPhoto.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Sello MANTENER
                        if (keepAlpha > 0.02f) {
                            Text(
                                text = "MANTENER",
                                color = Color(0xFF34D399),
                                style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(24.dp)
                                    .rotate(-12f)
                                    .alpha(keepAlpha)
                                    .border(2.dp, Color(0xFF34D399), RoundedCornerShape(10.dp))
                                    .background(Color(0x88064E3B), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        // Sello ELIMINAR
                        if (deleteAlpha > 0.02f) {
                            Text(
                                text = "ELIMINAR",
                                color = Color(0xFFF87171),
                                style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(24.dp)
                                    .rotate(12f)
                                    .alpha(deleteAlpha)
                                    .border(2.dp, Color(0xFFF87171), RoundedCornerShape(10.dp))
                                    .background(Color(0x887F1D1D), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        // Bio inferior con degradado oscuro
                        val dateText = SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.forLanguageTag("es-ES"))
                            .format(Date(topPhoto.dateTakenMillis))
                        val sizeMb = topPhoto.sizeBytes / (1024f * 1024f)

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color(0xE6000000))
                                    )
                                )
                                .padding(20.dp)
                        ) {
                            Text(dateText, color = Color.White, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${topPhoto.bucketName} · ${"%.1f".format(sizeMb)} MB · ${topPhoto.width} × ${topPhoto.height}",
                                color = Color(0xFFD0D4E0),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                } else {
                    Text("¡Has terminado esta carpeta!", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(16.dp))

            // 4 botones circulares de acción
            if (topPhoto != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = { vm.undoLast() },
                        enabled = canUndo,
                        modifier = Modifier.size(52.dp).clip(CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Deshacer")
                    }

                    FilledIconButton(
                        onClick = {
                            scope.launch {
                                offsetX.animateTo(-900f)
                                vm.swipeTrash(topPhoto)
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color(0x667F1D1D),
                            contentColor = Color(0xFFF87171)
                        ),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Eliminar")
                    }

                    FilledTonalIconButton(
                        onClick = { zoomPhoto = topPhoto },
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Ver completo")
                    }

                    FilledIconButton(
                        onClick = {
                            scope.launch {
                                offsetX.animateTo(900f)
                                vm.swipeKeep(topPhoto)
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color(0x66064E3B),
                            contentColor = Color(0xFF34D399)
                        ),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Mantener")
                    }
                }
            }
        }
    }

    zoomPhoto?.let { photo ->
        FullScreenZoomDialog(photo = photo, onDismiss = { zoomPhoto = null })
    }
}

@Composable
private fun FullScreenZoomDialog(photo: PhotoItem, onDismiss: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        if (scale > 1f) {
                            panX += pan.x
                            panY += pan.y
                        } else {
                            panX = 0f
                            panY = 0f
                        }
                    }
                }
        ) {
            AsyncImage(
                model = photo.uri,
                contentDescription = photo.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = panX,
                        translationY = panY
                    )
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White)
            }
        }
    }
}
