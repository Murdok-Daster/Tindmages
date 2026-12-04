package com.limpiagaleria.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.limpiagaleria.ui.screens.HomeScreen
import com.limpiagaleria.ui.screens.SwipeDeckScreen
import com.limpiagaleria.ui.screens.TrashReviewScreen

enum class Screen { HOME, SWIPE, TRASH }

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    background = Color(0xFF111216),
    surface = Color(0xFF1A1B21),
    surfaceVariant = Color(0xFF282A33),
    onBackground = Color(0xFFE6E4EC),
    onSurface = Color(0xFFE6E4EC),
    onSurfaceVariant = Color(0xFFB3B1BE),
    error = Color(0xFFF87171)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = DarkColors) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    LimpiaGaleriaApp()
                }
            }
        }
    }
}

@Composable
fun LimpiaGaleriaApp(vm: GalleryViewModel = viewModel()) {
    val context = LocalContext.current
    val requiredPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, requiredPermission) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        permissionDenied = !granted
        if (granted) vm.refreshGallery()
    }

    val batchDeleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            vm.onBatchDeleteConfirmed()
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) vm.refreshGallery()
    }

    var currentScreen by remember { mutableStateOf(Screen.HOME) }

    if (!hasPermission) {
        PermissionScreen(
            isDenied = permissionDenied,
            isAndroid13Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
            onRequest = { permissionLauncher.launch(requiredPermission) },
            onOpenSettings = {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                )
                context.startActivity(intent)
            }
        )
        return
    }

    when (currentScreen) {
        Screen.HOME -> HomeScreen(
            vm = vm,
            onOpenAlbum = { bucket ->
                vm.selectBucket(bucket)
                currentScreen = Screen.SWIPE
            },
            onOpenTrash = { currentScreen = Screen.TRASH }
        )

        Screen.SWIPE -> SwipeDeckScreen(
            vm = vm,
            onBack = { currentScreen = Screen.HOME },
            onOpenTrash = { currentScreen = Screen.TRASH }
        )

        Screen.TRASH -> TrashReviewScreen(
            vm = vm,
            onBack = { currentScreen = Screen.SWIPE },
            onBackHome = { currentScreen = Screen.HOME },
            onExecuteBatchDelete = {
                val sender = vm.buildBatchDeleteSender()
                if (sender != null) {
                    batchDeleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }
            }
        )
    }
}

@Composable
private fun PermissionScreen(
    isDenied: Boolean,
    isAndroid13Plus: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isDenied) "Permiso denegado" else "Acceso a tu galería",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (isDenied) {
                "Necesitamos leer tus fotos para organizarlas por carpetas y ayudarte a liberar espacio."
            } else if (isAndroid13Plus) {
                "Solicitamos READ_MEDIA_IMAGES (Android 13+) para acceder únicamente a tus imágenes."
            } else {
                "Solicitamos READ_EXTERNAL_STORAGE para listar las carpetas de tu galería."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = if (isDenied) onOpenSettings else onRequest) {
            Text(if (isDenied) "Abrir ajustes de la app" else "Permitir acceso a fotos")
        }
        if (isDenied) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onRequest) {
                Text("Reintentar permiso")
            }
        }
    }
}
