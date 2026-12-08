package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.storage.KronoStorageRepository
import com.example.model.AudioTrackItem
import com.example.model.FileCategory
import com.example.model.FileKind
import com.example.model.FilesViewMode
import com.example.model.KronoFileItem
import kotlinx.coroutines.launch
import com.example.ui.components.ApkInspectorDialog
import com.example.ui.components.BottomNavTab
import com.example.ui.components.FloatingGlassBottomBar
import com.example.ui.components.GlassNavigationRail
import com.example.ui.components.ImagePreviewDialog
import com.example.ui.components.KronoObsidianBackdrop
import com.example.ui.navigation.KronoRoute
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AllFilesChronosScreen
import com.example.ui.screens.AppearanceSettingsScreen
import com.example.ui.screens.AudioHubScreen
import com.example.ui.screens.DocStudioScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.SafeVaultScreen
import com.example.ui.screens.SmartCleanupScreen
import com.example.ui.screens.SmartSearchScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.VinylAudioPlayerScreen
import com.example.ui.theme.KronoFilesTheme
import com.example.ui.theme.TextPrimary
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.CompositionLocalProvider
import com.example.util.KronoSoundEngine
import com.example.util.LocalKronoSound
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.activity.result.IntentSenderRequest
import com.example.data.local.IntentQueueEntity
import com.example.data.local.SafeDropEntity
import com.example.model.ChronoContextFocus
import com.example.model.ImageCompressPreset
import com.example.model.IntentActionType
import com.example.ui.components.ChronoMemoryDialog
import com.example.ui.components.CompressImagesDialog
import com.example.ui.components.FileTagNoteEditorDialog
import com.example.ui.components.FolderPickerDialog
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassTextInputDialog
import com.example.ui.components.ImagesToPdfDialog
import com.example.ui.components.InstantGlanceDialog
import com.example.ui.components.IntentQueueDialog
import com.example.ui.components.LiquidGlassActionButton
import com.example.ui.components.LiquidGlassFrostedButton
import com.example.ui.components.MergePdfsDialog
import com.example.ui.components.QueueIntentPickerDialog
import com.example.ui.components.SafeDropTrayDialog
import com.example.ui.components.SplitPdfDialog
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.FolderSizeAnalyzerScreen
import com.example.ui.screens.TrashBinScreen
import com.example.ui.screens.WifiTransferScreen
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmGold
import com.example.viewmodel.DocStudioViewModel
import com.example.viewmodel.KronoViewModel
import com.example.viewmodel.PendingMediaRename
import com.example.viewmodel.PlayerViewModel
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import java.io.File

import androidx.activity.SystemBarStyle
import com.example.util.KronoNotificationHelper

class MainActivity : FragmentActivity() {
  private val pendingNotificationRoute = mutableStateOf<String?>(null)
  private val pendingNotificationVideoPath = mutableStateOf<String?>(null)
  private val pendingNotificationVideoPosMs = mutableStateOf(0L)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle =
        SystemBarStyle.light(
          android.graphics.Color.TRANSPARENT,
          android.graphics.Color.TRANSPARENT,
        ),
      navigationBarStyle =
        SystemBarStyle.light(
          android.graphics.Color.TRANSPARENT,
          android.graphics.Color.TRANSPARENT,
        ),
    )
    pendingNotificationRoute.value =
      intent?.getStringExtra(KronoNotificationHelper.EXTRA_TARGET_ROUTE)
    pendingNotificationVideoPath.value =
      intent?.getStringExtra(KronoNotificationHelper.EXTRA_VIDEO_PATH)
    pendingNotificationVideoPosMs.value =
      intent?.getLongExtra(KronoNotificationHelper.EXTRA_VIDEO_POSITION_MS, 0L) ?: 0L
    setContent {
      val kronoVm: KronoViewModel = viewModel()
      val appearancePrefs by kronoVm.appearancePrefs.collectAsStateWithLifecycle()
      KronoFilesTheme(appearancePrefs = appearancePrefs) {
        CompositionLocalProvider(
          LocalKronoSound provides { cue -> KronoSoundEngine.play(cue) },
        ) {
          KronoFilesApp(
            kronoVm = kronoVm,
            pendingNotificationRoute = pendingNotificationRoute.value,
            pendingNotificationVideoPath = pendingNotificationVideoPath.value,
            pendingNotificationVideoPosMs = pendingNotificationVideoPosMs.value,
            onConsumeNotificationRoute = {
              pendingNotificationRoute.value = null
              pendingNotificationVideoPath.value = null
              pendingNotificationVideoPosMs.value = 0L
            },
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    val route = intent.getStringExtra(KronoNotificationHelper.EXTRA_TARGET_ROUTE)
    if (!route.isNullOrBlank()) {
      pendingNotificationRoute.value = route
      pendingNotificationVideoPath.value = intent.getStringExtra(KronoNotificationHelper.EXTRA_VIDEO_PATH)
      pendingNotificationVideoPosMs.value = intent.getLongExtra(KronoNotificationHelper.EXTRA_VIDEO_POSITION_MS, 0L)
    }
  }
}

@Composable
fun KronoFilesApp(
  kronoVm: KronoViewModel = viewModel(),
  playerVm: PlayerViewModel = viewModel(),
  studioVm: DocStudioViewModel = viewModel(),
  pendingNotificationRoute: String? = null,
  pendingNotificationVideoPath: String? = null,
  pendingNotificationVideoPosMs: Long = 0L,
  onConsumeNotificationRoute: () -> Unit = {},
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val coroutineScope = rememberCoroutineScope()
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }

  val storageStats by kronoVm.storageStats.collectAsStateWithLifecycle()
  val permissionState by kronoVm.permissionState.collectAsStateWithLifecycle()
  val driveSyncState by kronoVm.driveSyncState.collectAsStateWithLifecycle()
  val userName by kronoVm.userName.collectAsStateWithLifecycle()
  val unreadCount by kronoVm.unreadNotificationCount.collectAsStateWithLifecycle()
  val notifPrefs by kronoVm.notificationPrefs.collectAsStateWithLifecycle()
  val appearancePrefs by kronoVm.appearancePrefs.collectAsStateWithLifecycle()
  val explorerState by kronoVm.explorer.collectAsStateWithLifecycle()
  val searchState by kronoVm.search.collectAsStateWithLifecycle()
  val searchResults by kronoVm.searchResults.collectAsStateWithLifecycle()
  val recentSearches by kronoVm.recentSearches.collectAsStateWithLifecycle()
  val vaultState by kronoVm.vault.collectAsStateWithLifecycle()
  val vaultItems by kronoVm.vaultItems.collectAsStateWithLifecycle()
  val exitOnAuthFail by kronoVm.exitOnAuthFail.collectAsStateWithLifecycle()
  val notifications by kronoVm.notifications.collectAsStateWithLifecycle()
  val cleanupState by kronoVm.cleanup.collectAsStateWithLifecycle()
  val audioTracks by kronoVm.audioTracks.collectAsStateWithLifecycle()
  val playlists by kronoVm.playlists.collectAsStateWithLifecycle()
  val allPlaylistTracks by kronoVm.allPlaylistTracks.collectAsStateWithLifecycle()
  val favoritePaths by kronoVm.favoriteTrackPaths.collectAsStateWithLifecycle()
  val allFiles by kronoVm.allFiles.collectAsStateWithLifecycle()
  val trashItems by kronoVm.trashItems.collectAsStateWithLifecycle()
  val pinnedItems by kronoVm.pinnedItems.collectAsStateWithLifecycle()
  val pinnedPaths by kronoVm.pinnedPaths.collectAsStateWithLifecycle()
  val calendarFilesByDay by kronoVm.calendarFilesByDay.collectAsStateWithLifecycle()
  val activeContextFocus by kronoVm.activeContextFocus.collectAsStateWithLifecycle()
  val glanceMetadata by kronoVm.glanceMetadata.collectAsStateWithLifecycle()
  val intentQueue by kronoVm.intentQueue.collectAsStateWithLifecycle()
  val chronoMemories by kronoVm.chronoMemories.collectAsStateWithLifecycle()
  val safeDropItems by kronoVm.safeDropItems.collectAsStateWithLifecycle()
  val fileTagNotes by kronoVm.fileTagNotes.collectAsStateWithLifecycle()
  val vaultAutoLockDelay by kronoVm.vaultAutoLockDelay.collectAsStateWithLifecycle()
  val folderAnalyzerState by kronoVm.folderAnalyzer.collectAsStateWithLifecycle()
  val wifiTransferState by kronoVm.wifiTransfer.collectAsStateWithLifecycle()
  val snackbarMsg by kronoVm.snackbarMessage.collectAsStateWithLifecycle()

  val audioPlayerState by playerVm.audioState.collectAsStateWithLifecycle()
  val studioState by studioVm.state.collectAsStateWithLifecycle()

  var previewImageTarget by remember { mutableStateOf<KronoFileItem?>(null) }
  var photoRenameTarget by remember { mutableStateOf<KronoFileItem?>(null) }
  var previewApkFile by remember { mutableStateOf<File?>(null) }
  var isVaultPreviewOpen by remember { mutableStateOf(false) }
  var pendingDriveAction by remember { mutableStateOf<String?>(null) }
  var pendingMediaRename by remember { mutableStateOf<PendingMediaRename?>(null) }

  var glanceTarget by remember { mutableStateOf<KronoFileItem?>(null) }
  var showSafeDropDialog by remember { mutableStateOf(false) }
  var showIntentQueueDialog by remember { mutableStateOf(false) }
  var showChronoMemoryDialog by remember { mutableStateOf(false) }
  var queueIntentTargets by remember { mutableStateOf<List<KronoFileItem>?>(null) }
  var safeDropMoveTargets by remember { mutableStateOf<List<SafeDropEntity>?>(null) }
  var intentRenameTarget by remember { mutableStateOf<Pair<IntentQueueEntity, KronoFileItem>?>(null) }
  var intentMoveTarget by remember { mutableStateOf<Pair<IntentQueueEntity, KronoFileItem>?>(null) }
  var intentZipTarget by remember { mutableStateOf<Pair<IntentQueueEntity, KronoFileItem>?>(null) }
  var tagNoteTargets by remember { mutableStateOf<List<KronoFileItem>?>(null) }
  var imagesToPdfTargets by remember { mutableStateOf<List<KronoFileItem>?>(null) }
  var mergePdfsTargets by remember { mutableStateOf<List<KronoFileItem>?>(null) }
  var splitPdfTarget by remember { mutableStateOf<KronoFileItem?>(null) }
  var compressImagesTargets by remember { mutableStateOf<List<KronoFileItem>?>(null) }

  val latestPermissionState by rememberUpdatedState(permissionState)
  val latestVaultUnlocked by rememberUpdatedState(vaultState.isUnlocked)

  val renameConsentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
      val pending = pendingMediaRename
      pendingMediaRename = null
      if (result.resultCode == Activity.RESULT_OK && pending != null) {
        kronoVm.retryPendingRename(pending)
      } else if (pending != null) {
        kronoVm.postMessage("Rename permission canceled")
      }
    }

  LaunchedEffect(Unit) {
    kronoVm.pendingRenameConsent.collect { pending ->
      pendingMediaRename = pending
      runCatching {
        renameConsentLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
      }.onFailure {
        pendingMediaRename = null
        kronoVm.postMessage("Unable to open system rename prompt")
      }
    }
  }

  // Google Drive OAuth2 Authorization Launcher (https://www.googleapis.com/auth/drive.file)
  val driveAuthLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
      val action = pendingDriveAction
      pendingDriveAction = null
      val activity = context as? Activity
      if (result.resultCode == Activity.RESULT_OK && activity != null) {
        runCatching {
          Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(result.data)
        }
          .onSuccess { authResult ->
            val token = authResult.accessToken
            if (token.isNullOrBlank()) {
              kronoVm.postMessage("Google Drive authorization returned no access token")
            } else if (action == "SYNC") {
              kronoVm.syncNewFilesToDrive(token)
            } else {
              kronoVm.connectGoogleDriveWithToken(token)
            }
          }
          .onFailure { err ->
            kronoVm.postMessage(err.localizedMessage ?: "Google Drive sign-in failed")
          }
      } else {
        kronoVm.postMessage("Google Drive authorization canceled")
      }
    }

  fun launchGoogleDriveAuth(action: String) {
    if (!kronoVm.hasNetworkForDrive()) {
      kronoVm.postMessage("No internet connection. Connect to Wi-Fi or mobile data first.")
      return
    }
    val activity = context as? Activity
    if (activity == null) {
      kronoVm.postMessage("Unable to resolve host activity for Google Sign-In")
      return
    }
    pendingDriveAction = action
    val authRequest =
      AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.file")))
        .build()
    Identity.getAuthorizationClient(activity)
      .authorize(authRequest)
      .addOnSuccessListener { authResult ->
        if (authResult.hasResolution()) {
          val pendingIntent = authResult.pendingIntent
          if (pendingIntent != null) {
            runCatching {
              driveAuthLauncher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
            }.onFailure { err ->
              pendingDriveAction = null
              kronoVm.postMessage("Could not launch Google consent screen: ${err.localizedMessage}")
            }
          } else {
            pendingDriveAction = null
            kronoVm.postMessage("Google authorization resolution missing")
          }
        } else {
          val token = authResult.accessToken
          pendingDriveAction = null
          if (token.isNullOrBlank()) {
            kronoVm.postMessage("Sign in to a Google account on this device to link Google Drive")
          } else if (action == "SYNC") {
            kronoVm.syncNewFilesToDrive(token)
          } else {
            kronoVm.connectGoogleDriveWithToken(token)
          }
        }
      }
      .addOnFailureListener { err ->
        pendingDriveAction = null
        kronoVm.postMessage("Google Drive unavailable: ${err.localizedMessage ?: "Sign-in failed"}")
      }
  }

  // Runtime Media & Notifications Permission Launcher
  val runtimePermissionsLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
      kronoVm.refreshStorageRootAndScan()
    }

  // All Files Access (Android 11+ Settings Launcher)
  val allFilesAccessLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
      kronoVm.refreshStorageRootAndScan()
    }

  fun requestAllFilesAccess() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val intent =
        runCatching {
          Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
            data = Uri.parse("package:${context.packageName}")
          }
        }.getOrElse {
          Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        }
      allFilesAccessLauncher.launch(intent)
    } else {
      runtimePermissionsLauncher.launch(
        arrayOf(
          Manifest.permission.READ_EXTERNAL_STORAGE,
          Manifest.permission.WRITE_EXTERNAL_STORAGE,
        )
      )
    }
  }

  fun requestMediaAndAlertPermissions() {
    val perms =
      buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          add(Manifest.permission.POST_NOTIFICATIONS)
          add(Manifest.permission.READ_MEDIA_IMAGES)
          add(Manifest.permission.READ_MEDIA_VIDEO)
          add(Manifest.permission.READ_MEDIA_AUDIO)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
          }
        } else {
          add(Manifest.permission.READ_EXTERNAL_STORAGE)
          if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
            add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
          }
        }
      }.toTypedArray()
    runtimePermissionsLauncher.launch(perms)
  }

  DisposableEffect(lifecycleOwner) {
    val observer =
      LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_RESUME -> {
            val prevPerm = latestPermissionState
            kronoVm.refreshPermissionStatus()
            val curPerm = kronoVm.permissionState.value
            if (curPerm != prevPerm) {
              kronoVm.refreshStorageRootAndScan()
            }
            kronoVm.onVaultOrAppResumed()
          }
          Lifecycle.Event.ON_STOP -> {
            isVaultPreviewOpen = false
            kronoVm.cleanupVaultPreviewCache()
            if (latestVaultUnlocked) {
              kronoVm.onVaultOrAppBackgrounded()
            }
          }
          else -> Unit
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Zero-permission Photo Picker & Document Picker
  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) kronoVm.importDeviceUri(uri)
    }

  val openDocumentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) kronoVm.importDeviceUri(uri)
    }

  LaunchedEffect(Unit) {
    playerVm.inactivityTimeoutEvents.collect { title ->
      kronoVm.logInactivityAlert(title)
    }
  }

  LaunchedEffect(pendingNotificationRoute, pendingNotificationVideoPath, pendingNotificationVideoPosMs) {
    val target = pendingNotificationRoute
    if (!target.isNullOrBlank()) {
      when (target) {
        KronoNotificationHelper.ROUTE_VIDEO_PLAYER -> {
          val vPath = pendingNotificationVideoPath
          if (!vPath.isNullOrBlank()) {
            playerVm.stopPlayback()
            playerVm.clearBackgroundVideoSource()
            navController.navigate(
              KronoRoute.VideoPlayer(
                videoPath = vPath,
                startPositionMs = pendingNotificationVideoPosMs.coerceAtLeast(0L),
              )
            ) {
              launchSingleTop = true
            }
          }
        }
        KronoNotificationHelper.ROUTE_CLEANUP_DUPLICATES -> {
          kronoVm.runCleanupScan()
          navController.navigate(KronoRoute.SmartCleanup(initialTab = "DUPLICATES")) {
            launchSingleTop = true
          }
        }
        KronoNotificationHelper.ROUTE_CLEANUP_LARGE -> {
          kronoVm.runCleanupScan()
          navController.navigate(KronoRoute.SmartCleanup(initialTab = "LARGE")) {
            launchSingleTop = true
          }
        }
        else -> {
          navController.navigate(KronoRoute.Notifications) {
            launchSingleTop = true
          }
        }
      }
      onConsumeNotificationRoute()
    }
  }

  LaunchedEffect(snackbarMsg) {
    snackbarMsg?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      kronoVm.consumeMessage()
    }
  }

  LaunchedEffect(studioState.statusMessage) {
    studioState.statusMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      studioVm.consumeStatus()
    }
  }

  fun shareFile(file: File) {
    val intent = kronoVm.repository.buildShareIntent(file)
    if (intent != null) {
      context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
    } else {
      kronoVm.postMessage("Unable to share file")
    }
  }

  fun shareItem(item: KronoFileItem) {
    val intent = kronoVm.repository.buildShareIntentForItem(item)
    if (intent != null) {
      context.startActivity(Intent.createChooser(intent, "Share ${item.name}"))
    } else {
      kronoVm.postMessage("Unable to share file")
    }
  }

  fun shareItems(items: List<KronoFileItem>) {
    val valid = items.filter { !it.isDirectory }
    if (valid.isEmpty()) return
    if (valid.size == 1) {
      shareItem(valid.first())
      return
    }
    val uris =
      ArrayList<Uri>(
        valid.mapNotNull { item ->
          val file = File(item.absolutePath)
          if (file.exists() && file.canRead()) {
            runCatching {
              androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
              )
            }.getOrNull()
          } else {
            item.contentUri?.let { Uri.parse(it) }
          }
        }
      )
    if (uris.isEmpty()) {
      kronoVm.postMessage("Unable to share selected files")
      return
    }
    val intent =
      Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = "*/*"
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    runCatching {
      context.startActivity(Intent.createChooser(intent, "Share ${uris.size} files"))
    }.onFailure {
      kronoVm.postMessage("Unable to share selected files")
    }
  }

  fun openWithExternalApp(
    filePath: String,
    contentUri: String? = null,
    displayName: String? = null,
    mimeOverride: String? = null,
  ) {
    val file = File(filePath)
    val resolvedName = displayName?.takeIf { it.isNotBlank() } ?: file.name.ifBlank { "File" }
    val ext = resolvedName.substringAfterLast('.', file.extension).lowercase()
    val viewUri: Uri? =
      when {
        !contentUri.isNullOrBlank() -> Uri.parse(contentUri)
        filePath.startsWith("content://") -> Uri.parse(filePath)
        file.exists() ->
          runCatching {
            androidx.core.content.FileProvider.getUriForFile(
              context,
              "${context.packageName}.fileprovider",
              file,
            )
          }.getOrElse { Uri.fromFile(file) }
        else -> null
      }
    if (viewUri == null) {
      kronoVm.postMessage("File unavailable on storage: $resolvedName")
      return
    }
    val mime = mimeOverride ?: KronoStorageRepository.guessMimeType(ext)
    val primaryIntent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(viewUri, mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    runCatching {
      context.startActivity(Intent.createChooser(primaryIntent, "Open $resolvedName with"))
    }.onFailure {
      kronoVm.postMessage("No installed app can open $resolvedName")
    }
  }

  fun openGlance(item: KronoFileItem) {
    glanceTarget = item
    kronoVm.loadGlanceMetadata(item)
  }

  fun inspectPathWithGlance(path: String) {
    val found =
      allFiles.firstOrNull { it.absolutePath == path }
        ?: File(path).takeIf { it.exists() }?.let { kronoVm.repository.toFileItem(it) }
    if (found != null) {
      openGlance(found)
    } else {
      kronoVm.postMessage("File no longer on storage")
    }
  }

  fun openAnyFile(filePath: String, kind: FileKind, contentUri: String? = null, displayName: String? = null, sizeBytes: Long? = null) {
    val file = File(filePath)
    val ext = (displayName ?: file.name).substringAfterLast('.', file.extension).lowercase()
    if (kind != FileKind.FOLDER) {
      val resolved =
        allFiles.firstOrNull {
          it.absolutePath == filePath || (contentUri != null && it.contentUri == contentUri)
        }
          ?: KronoFileItem(
            id = contentUri ?: filePath,
            name = displayName ?: file.name.ifBlank { "File" },
            absolutePath = filePath,
            relativePath = file.name,
            parentRelativePath = file.parentFile?.name.orEmpty(),
            isDirectory = false,
            sizeBytes = sizeBytes ?: if (file.exists()) file.length() else 0L,
            lastModifiedMs = if (file.exists()) file.lastModified() else System.currentTimeMillis(),
            extension = ext,
            kind = kind,
            contentUri = contentUri,
          )
      kronoVm.recordFileOpened(resolved)
    }
    when (kind) {
      FileKind.IMAGE -> {
        previewImageTarget =
          KronoFileItem(
            id = contentUri ?: filePath,
            name = displayName ?: file.name,
            absolutePath = filePath,
            relativePath = file.name,
            parentRelativePath = "",
            isDirectory = false,
            sizeBytes = sizeBytes ?: file.length(),
            lastModifiedMs = file.lastModified(),
            extension = ext,
            kind = kind,
            contentUri = contentUri,
          )
      }
      FileKind.APK -> {
        if (!file.exists() && contentUri != null) {
          openWithExternalApp(filePath, contentUri, displayName, "application/vnd.android.package-archive")
        } else {
          previewApkFile = file
        }
      }
      FileKind.VIDEO -> {
        playerVm.stopPlayback()
        playerVm.clearBackgroundVideoSource()
        navController.navigate(KronoRoute.VideoPlayer(videoPath = contentUri ?: filePath))
      }
      FileKind.AUDIO -> {
        val tracks = kronoVm.audioTracks.value
        val foundIdx =
          tracks.indexOfFirst {
            it.path == filePath || (contentUri != null && (it.contentUri == contentUri || it.path == contentUri))
          }
        val (queue, startIdx) =
          if (foundIdx >= 0) {
            tracks to foundIdx
          } else {
            val singleTrack =
              AudioTrackItem(
                path = filePath,
                title = (displayName ?: file.name).substringBeforeLast('.').ifBlank { file.name },
                artist = "Local Audio",
                album = file.parentFile?.name ?: "KronoFiles",
                durationMs = 0L,
                sizeBytes = sizeBytes ?: if (file.exists()) file.length() else 0L,
                waveformPeaks = List(44) { 0.45f },
                contentUri = contentUri ?: filePath.takeIf { it.startsWith("content://") },
              )
            listOf(singleTrack) to 0
          }
        playerVm.startQueue(queue, startIdx)
        navController.navigate(KronoRoute.VinylPlayer(trackPath = filePath, playlistId = -1L))
      }
      FileKind.PDF, FileKind.CODE, FileKind.TEXT -> {
        studioVm.openOrCreate(filePath, ext, "", contentUri = contentUri, displayName = displayName)
        navController.navigate(KronoRoute.DocStudio(filePath = filePath, newExtension = ext))
      }
      FileKind.DOCX -> {
        if (ext == "doc") {
          openWithExternalApp(filePath, contentUri, displayName)
        } else {
          studioVm.openOrCreate(filePath, ext, "", contentUri = contentUri, displayName = displayName)
          navController.navigate(KronoRoute.DocStudio(filePath = filePath, newExtension = ext))
        }
      }
      FileKind.XLSX -> {
        if (ext == "xls") {
          openWithExternalApp(filePath, contentUri, displayName)
        } else {
          studioVm.openOrCreate(filePath, ext, "", contentUri = contentUri, displayName = displayName)
          navController.navigate(KronoRoute.DocStudio(filePath = filePath, newExtension = ext))
        }
      }
      FileKind.ARCHIVE -> {
        if (ext in setOf("zip", "rar")) {
          val archiveItem =
            if (file.exists()) kronoVm.repository.toFileItem(file)
            else
              KronoFileItem(
                id = contentUri ?: filePath,
                name = displayName ?: file.name,
                absolutePath = filePath,
                relativePath = displayName ?: file.name,
                parentRelativePath = "",
                isDirectory = false,
                sizeBytes = sizeBytes ?: 0L,
                lastModifiedMs = System.currentTimeMillis(),
                extension = ext,
                kind = FileKind.ARCHIVE,
                contentUri = contentUri,
              )
          if (file.exists() || contentUri != null) {
            kronoVm.extractArchive(archiveItem)
          } else {
            kronoVm.postMessage("Please import or grant All Files access to extract this archive")
          }
        } else {
          openWithExternalApp(filePath, contentUri, displayName)
        }
      }
      FileKind.FOLDER -> Unit
      FileKind.OTHER -> {
        openWithExternalApp(filePath, contentUri, displayName)
      }
    }
  }

  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route.orEmpty()

  val activeBottomTab: BottomNavTab? =
    when {
      currentRoute.contains("Home") -> BottomNavTab.HOME
      currentRoute.contains("AllFiles") -> BottomNavTab.ALL_FILES
      currentRoute.contains("Calendar") -> BottomNavTab.CALENDAR
      currentRoute.contains("SmartSearch") -> BottomNavTab.SEARCH
      currentRoute.contains("SafeVault") -> BottomNavTab.VAULT
      else -> null
    }

  LaunchedEffect(currentRoute) {
    val focus =
      when {
        currentRoute.contains("SafeVault") -> ChronoContextFocus.VAULT
        currentRoute.contains("SmartCleanup") || currentRoute.contains("TrashBin") -> ChronoContextFocus.CLEANUP
        currentRoute.contains("AudioHub") || currentRoute.contains("VinylPlayer") || currentRoute.contains("VideoPlayer") ->
          ChronoContextFocus.MEDIA
        currentRoute.contains("DocStudio") -> ChronoContextFocus.DOCS
        currentRoute.contains("Calendar") -> ChronoContextFocus.CALENDAR
        else -> ChronoContextFocus.GENERAL
      }
    kronoVm.setContextFocus(focus)
  }

  LaunchedEffect(activeBottomTab, currentRoute) {
    val inVaultPreviewRoute =
      isVaultPreviewOpen &&
        (currentRoute.contains("VinylPlayer") ||
          currentRoute.contains("VideoPlayer") ||
          currentRoute.contains("DocStudio"))
    if (activeBottomTab == BottomNavTab.VAULT) {
      kronoVm.onVaultOrAppResumed()
    } else if (!inVaultPreviewRoute && latestVaultUnlocked) {
      isVaultPreviewOpen = false
      kronoVm.cleanupVaultPreviewCache()
      kronoVm.onVaultOrAppBackgrounded()
    }
  }

  fun navigateBottomTab(tab: BottomNavTab) {
    when (tab) {
      BottomNavTab.HOME -> {
        navController.navigate(KronoRoute.Home) {
          popUpTo(KronoRoute.Home) { inclusive = true }
          launchSingleTop = true
        }
      }
      BottomNavTab.ALL_FILES -> {
        kronoVm.openExplorer(folderRel = "", mode = FilesViewMode.FOLDER, categoryFilter = null)
        navController.navigate(KronoRoute.AllFiles()) {
          popUpTo(KronoRoute.Home)
          launchSingleTop = true
        }
      }
      BottomNavTab.CALENDAR -> {
        navController.navigate(KronoRoute.Calendar) {
          popUpTo(KronoRoute.Home)
          launchSingleTop = true
        }
      }
      BottomNavTab.SEARCH -> {
        navController.navigate(KronoRoute.SmartSearch(explorerState.currentFolderRel)) {
          popUpTo(KronoRoute.Home)
          launchSingleTop = true
        }
      }
      BottomNavTab.VAULT -> {
        navController.navigate(KronoRoute.SafeVault) {
          popUpTo(KronoRoute.Home)
          launchSingleTop = true
        }
      }
    }
  }

  KronoObsidianBackdrop(
    chronoMoodMode = appearancePrefs.chronoMoodMode,
    contextFocus = activeContextFocus,
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val showRail = maxWidth >= 840.dp && activeBottomTab != null

      Row(modifier = Modifier.fillMaxSize()) {
        if (showRail) {
          GlassNavigationRail(
            selectedTab = activeBottomTab,
            onSelectTab = ::navigateBottomTab,
          )
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          NavHost(
            navController = navController,
            startDestination = KronoRoute.Home,
            enterTransition = { fadeIn(animationSpec = tween(160)) },
            exitTransition = { fadeOut(animationSpec = tween(160)) },
            popEnterTransition = { fadeIn(animationSpec = tween(160)) },
            popExitTransition = { fadeOut(animationSpec = tween(160)) },
            modifier = Modifier.fillMaxSize(),
          ) {
            composable<KronoRoute.Home> {
              HomeDashboardScreen(
                userName = userName,
                storageStats = storageStats,
                permissionState = permissionState,
                driveSyncState = driveSyncState,
                unreadNotifications = unreadCount,
                pinnedItems = pinnedItems,
                trashCount = trashItems.size,
                chronoMoodMode = appearancePrefs.chronoMoodMode,
                intentQueueCount = intentQueue.size,
                safeDropCount = safeDropItems.size,
                recentMemories = chronoMemories,
                wifiTransferRunning = wifiTransferState.isRunning,
                onOpenWifiTransfer = { navController.navigate(KronoRoute.WifiTransfer) },
                onOpenFolderAnalyzer = {
                  kronoVm.runFolderSizeAnalysis()
                  navController.navigate(KronoRoute.FolderAnalyzer)
                },
                backgroundVideoSource = audioPlayerState.backgroundVideoSource,
                onReturnToVideoFromAudio = { src ->
                  val resumePos = audioPlayerState.positionMs.coerceAtLeast(0L)
                  playerVm.stopPlayback()
                  playerVm.clearBackgroundVideoSource()
                  navController.navigate(
                    KronoRoute.VideoPlayer(
                      videoPath = src.videoPath,
                      startPositionMs = resumePos,
                    )
                  )
                },
                hasBottomBar = !showRail,
                onOpenVault = { navigateBottomTab(BottomNavTab.VAULT) },
                onOpenNotifications = { navController.navigate(KronoRoute.Notifications) },
                onOpenChronos = {
                  kronoVm.openExplorer(folderRel = "", mode = FilesViewMode.CHRONOS, categoryFilter = null)
                  navController.navigate(KronoRoute.AllFiles(initialMode = "CHRONOS"))
                },
                onOpenCleanup = {
                  kronoVm.runCleanupScan()
                  navController.navigate(KronoRoute.SmartCleanup())
                },
                onOpenTrash = {
                  navController.navigate(KronoRoute.TrashBin)
                },
                onOpenCalendar = { navigateBottomTab(BottomNavTab.CALENDAR) },
                onOpenSafeDrop = { showSafeDropDialog = true },
                onOpenIntentQueue = { showIntentQueueDialog = true },
                onOpenChronoMemory = { showChronoMemoryDialog = true },
                onInspectMemoryPath = ::inspectPathWithGlance,
                onOpenPinnedItem = { pin ->
                  if (pin.extension == "playlist" || pin.absolutePath.startsWith("playlist://")) {
                    val playlistId =
                      pin.relativePath.toLongOrNull()
                        ?: pin.absolutePath.removePrefix("playlist://").toLongOrNull()
                        ?: -1L
                    navController.navigate(KronoRoute.AudioHub(initialPlaylistId = playlistId))
                  } else if (pin.isDirectory) {
                    kronoVm.openExplorer(folderRel = pin.relativePath, mode = FilesViewMode.FOLDER, categoryFilter = null)
                    navController.navigate(KronoRoute.AllFiles(initialFolder = pin.relativePath))
                  } else {
                    openAnyFile(
                      filePath = pin.absolutePath,
                      kind = KronoStorageRepository.classifyExtension(pin.extension),
                      contentUri = pin.contentUri,
                      displayName = pin.name,
                      sizeBytes = pin.sizeBytes,
                    )
                  }
                },
                onUnpinItem = { path ->
                  if (path.startsWith("playlist://")) {
                    kronoVm.unpinByPath(path)
                  } else {
                    allFiles.find { it.absolutePath == path }?.let { kronoVm.togglePinItem(it) }
                      ?: kronoVm.unpinByPath(path)
                  }
                },
                onOpenCategory = { category ->
                  when (category) {
                    FileCategory.AUDIO -> navController.navigate(KronoRoute.AudioHub())
                    else -> {
                      kronoVm.openExplorer(folderRel = "", mode = FilesViewMode.FOLDER, categoryFilter = category)
                      navController.navigate(
                        KronoRoute.AllFiles(categoryFilter = category.name)
                      )
                    }
                  }
                },
                onImportMedia = {
                  photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                  )
                },
                onImportDocument = {
                  openDocumentLauncher.launch(arrayOf("*/*"))
                },
                onCreateFolder = { name -> kronoVm.createFolder(name, "") },
                onCreateNewDocument = { ext ->
                  studioVm.openOrCreate("", ext, "Documents")
                  navController.navigate(KronoRoute.DocStudio(filePath = "", newExtension = ext))
                },
                onOpenAbout = { navController.navigate(KronoRoute.About) },
                onOpenSettings = { navController.navigate(KronoRoute.Settings) },
                onUpdateUserName = { kronoVm.updateUserName(it) },
                onRequestAllFilesAccess = ::requestAllFilesAccess,
                onRequestMediaAndAlertsPermissions = ::requestMediaAndAlertPermissions,
                onConnectGoogleDrive = { launchGoogleDriveAuth("CONNECT") },
                onSyncNewFilesToDrive = { launchGoogleDriveAuth("SYNC") },
                onDisconnectGoogleDrive = { kronoVm.disconnectGoogleDrive() },
              )
            }

            composable<KronoRoute.About> {
              AboutScreen(
                onBack = { navController.popBackStack() },
                onNotify = { msg -> kronoVm.postMessage(msg) },
              )
            }

            composable<KronoRoute.Settings> {
              AppearanceSettingsScreen(
                prefs = appearancePrefs,
                onBack = { navController.popBackStack() },
                onSetCustomStyleEnabled = { kronoVm.setCustomStyleEnabled(it) },
                onSelectFontColor = { kronoVm.setFontColorPreset(it) },
                onSelectFontStyle = { kronoVm.setFontStylePreset(it) },
                onSetBoldWeightBoost = { kronoVm.setBoldWeightBoost(it) },
                onSelectLetterSpacing = { kronoVm.setLetterSpacing(it) },
                onSetOpticalCrispness = { kronoVm.setOpticalTextCrispness(it) },
                onSetActionSoundsEnabled = { kronoVm.setActionSoundsEnabled(it) },
                onSelectChronoMoodMode = { kronoVm.setChronoMoodMode(it) },
                vaultAutoLockDelay = vaultAutoLockDelay,
                onSelectVaultAutoLockDelay = { kronoVm.setVaultAutoLockDelay(it) },
                onResetDefaults = { kronoVm.resetAppearanceDefaults() },
              )
            }

            composable<KronoRoute.TrashBin> {
              TrashBinScreen(
                trashItems = trashItems,
                onBack = { navController.popBackStack() },
                onRestoreItem = { kronoVm.restoreTrashItem(it) },
                onDeleteForever = { kronoVm.deleteTrashPermanently(it) },
                onEmptyTrash = { kronoVm.emptyTrash() },
                onRestoreItems = { kronoVm.restoreTrashItems(it) },
                onDeleteItemsForever = { kronoVm.deleteTrashItemsPermanently(it) },
              )
            }

            composable<KronoRoute.WifiTransfer> {
              WifiTransferScreen(
                state = wifiTransferState,
                availableFiles = allFiles,
                onBack = { navController.popBackStack() },
                onStartServer = { kronoVm.startWifiTransfer() },
                onStopServer = { kronoVm.stopWifiTransfer() },
                onAddFilesToShare = { files -> kronoVm.addFilesToWifiShare(files) },
                onRemoveSharedFile = { path -> kronoVm.removeWifiSharedFile(path) },
                onClearSharedFiles = { kronoVm.clearWifiSharedFiles() },
                onClearEvents = { kronoVm.clearWifiEvents() },
                onCopiedUrl = { kronoVm.postMessage("Copied server address to clipboard") },
              )
            }

            composable<KronoRoute.FolderAnalyzer> {
              FolderSizeAnalyzerScreen(
                state = folderAnalyzerState,
                onBack = { navController.popBackStack() },
                onRescan = { kronoVm.runFolderSizeAnalysis() },
                onOpenFolder = { relPath ->
                  kronoVm.openExplorer(folderRel = relPath, mode = FilesViewMode.FOLDER, categoryFilter = null)
                  navController.navigate(KronoRoute.AllFiles(initialFolder = relPath))
                },
              )
            }

            composable<KronoRoute.AllFiles> { entry ->
              val route = entry.toRoute<KronoRoute.AllFiles>()
              AllFilesChronosScreen(
                state = explorerState,
                chronosGrouped = explorerState.chronosGrouped,
                isUsingDeviceStorage = permissionState.isUsingDeviceStorage,
                hasMediaFallbackAccess = permissionState.hasMediaFallbackAccess,
                isGridView = explorerState.isGridView,
                onToggleGridView = { kronoVm.toggleExplorerGridView() },
                dateSections = explorerState.dateSections,
                pinnedPaths = pinnedPaths,
                onTogglePin = { kronoVm.togglePinItem(it) },
                onMoveToTrash = { items -> kronoVm.moveToTrash(items) },
                onOpenTrash = { navController.navigate(KronoRoute.TrashBin) },
                trashCount = trashItems.size,
                hasBottomBar = !showRail,
                onNavigateBack =
                  if (route.categoryFilter != null || route.initialMode == "CHRONOS") {
                    { navController.popBackStack() }
                  } else null,
                onNavigateFolder = { kronoVm.navigateToFolder(it) },
                onChangeViewMode = { kronoVm.setExplorerViewMode(it) },
                onSortSelect = { kronoVm.setExplorerSort(it) },
                onToggleSelectMode = { kronoVm.toggleSelectMode() },
                onToggleItemSelect = { kronoVm.toggleFileSelected(it) },
                onSelectAll = { kronoVm.selectAllExplorerItems() },
                onDeselectAll = { kronoVm.deselectAllExplorerItems() },
                onOpenFile = { item -> openAnyFile(item.absolutePath, item.kind, item.contentUri, item.name, item.sizeBytes) },
                onRenameFile = { item, newName -> kronoVm.renameFile(item, newName) },
                onMoveFile = { item, target -> kronoVm.moveFile(item, target) },
                onCopyFile = { item, target -> kronoVm.copyFile(item, target) },
                onCompressItems = { items, zipName -> kronoVm.compressItems(items, zipName) },
                onExtractArchive = { item -> kronoVm.extractArchive(item) },
                onLockToVault = { item -> kronoVm.lockFileToVault(item) },
                onLockMultipleToVault = { items -> kronoVm.lockFilesToVault(items) },
                onShareFile = { item -> shareItem(item) },
                onDeletePaths = { paths -> kronoVm.deleteFiles(paths) },
                onGlanceItem = ::openGlance,
                onStageToSafeDrop = { items -> kronoVm.stageToSafeDrop(items) },
                onQueueIntent = { items -> queueIntentTargets = items },
                fileTagNotes = fileTagNotes,
                onEditTagNote = { items -> tagNoteTargets = items },
                onShareViaWifi = { items ->
                  kronoVm.addFilesToWifiShare(items)
                  if (!wifiTransferState.isRunning) {
                    kronoVm.startWifiTransfer()
                  }
                  navController.navigate(KronoRoute.WifiTransfer)
                },
                onImagesToPdf = { images -> imagesToPdfTargets = images },
                onMergePdfs = { pdfs -> mergePdfsTargets = pdfs },
                onSplitPdf = { pdf -> splitPdfTarget = pdf },
                onCompressImages = { images -> compressImagesTargets = images },
              )
            }

            composable<KronoRoute.Calendar> {
              CalendarScreen(
                calendarFilesByDay = calendarFilesByDay,
                pinnedPaths = pinnedPaths,
                hasBottomBar = !showRail,
                onOpenFile = { item -> openAnyFile(item.absolutePath, item.kind, item.contentUri, item.name, item.sizeBytes) },
                onGlanceItem = ::openGlance,
                onStageToSafeDrop = { items -> kronoVm.stageToSafeDrop(items) },
                onQueueIntent = { items -> queueIntentTargets = items },
                onTogglePin = { item -> kronoVm.togglePinItem(item) },
                onRenameFile = { item, newName -> kronoVm.renameFile(item, newName) },
                onMoveFile = { item, target -> kronoVm.moveFile(item, target) },
                onCopyFile = { item, target -> kronoVm.copyFile(item, target) },
                onCompressItems = { items, zipName -> kronoVm.compressItems(items, zipName) },
                onExtractArchive = { item -> kronoVm.extractArchive(item) },
                onLockToVault = { item -> kronoVm.lockFileToVault(item) },
                onLockMultipleToVault = { items -> kronoVm.lockFilesToVault(items) },
                onShareFiles = { items -> shareItems(items) },
                onMoveToTrash = { items -> kronoVm.moveToTrash(items) },
                onDeletePaths = { paths -> kronoVm.deleteFiles(paths) },
                allFolders = explorerState.allFolders,
                isUsingDeviceStorage = permissionState.isUsingDeviceStorage,
                hasMediaFallbackAccess = permissionState.hasMediaFallbackAccess,
              )
            }

            composable<KronoRoute.SmartSearch> {
              SmartSearchScreen(
                searchState = searchState,
                results = searchResults,
                recentSearches = recentSearches,
                currentFolderRel = explorerState.currentFolderRel,
                hasBottomBar = !showRail,
                onQueryChange = { kronoVm.updateSearchQuery(it) },
                onCommitQuery = { kronoVm.commitSearchToHistory(it) },
                onClearHistory = { kronoVm.clearSearchHistory() },
                onSelectType = { kronoVm.setSearchTypeFilter(it) },
                onSelectSize = { kronoVm.setSearchSizeFilter(it) },
                onSelectDate = { kronoVm.setSearchDateFilter(it) },
                onSelectScope = { kronoVm.setSearchScope(it, explorerState.currentFolderRel) },
                onSelectSpecialFilter = { kronoVm.setSearchSpecialFilter(it) },
                fileTagNotes = fileTagNotes,
                onSelectTagFilter = { kronoVm.setSearchTagFilter(it) },
                onOpenFile = { item -> openAnyFile(item.absolutePath, item.kind, item.contentUri, item.name, item.sizeBytes) },
                onShareFiles = { items -> shareItems(items) },
                onLockFilesToVault = { items -> kronoVm.lockFilesToVault(items) },
                onMoveToTrash = { items -> kronoVm.moveToTrash(items) },
                onGlanceItem = ::openGlance,
                onStageToSafeDrop = { items -> kronoVm.stageToSafeDrop(items) },
                onQueueIntent = { items -> queueIntentTargets = items },
              )
            }

            composable<KronoRoute.SafeVault> {
              SafeVaultScreen(
                vaultState = vaultState,
                vaultItems = vaultItems,
                availableStorageFiles = allFiles,
                exitOnAuthFail = exitOnAuthFail,
                vaultAutoLockDelay = vaultAutoLockDelay,
                onSelectVaultAutoLockDelay = { kronoVm.setVaultAutoLockDelay(it) },
                hasBottomBar = !showRail,
                onPinDigit = { kronoVm.onPinDigitPressed(it) },
                onPinBackspace = { kronoVm.onPinBackspace() },
                onBiometricSuccess = { kronoVm.onBiometricSucceeded() },
                onBiometricFailure = { msg, reqExit -> kronoVm.onBiometricFailed(msg, requestExit = reqExit) },
                onResetBiometricVisual = { kronoVm.resetBiometricVisual() },
                onExitOnFailToggle = { kronoVm.setExitOnAuthFail(it) },
                onLockVaultNow = { kronoVm.lockVaultImmediately() },
                onLockFileIntoVault = { kronoVm.lockFileToVault(it) },
                onUnlockVaultItem = { kronoVm.unlockVaultItem(it) },
                onDeleteVaultItem = { kronoVm.deleteVaultItem(it) },
                onLockFilesIntoVault = { kronoVm.lockFilesToVault(it) },
                onUnlockVaultItems = { kronoVm.unlockVaultItems(it) },
                onDeleteVaultItems = { kronoVm.deleteVaultItems(it) },
                onOpenVaultItem = { item ->
                  coroutineScope.launch {
                    val decrypted = kronoVm.decryptVaultItemForPreview(item)
                    if (decrypted != null) {
                      isVaultPreviewOpen = true
                      openAnyFile(
                        decrypted.absolutePath,
                        KronoStorageRepository.classifyExtension(item.extension),
                        displayName = item.fileName,
                        sizeBytes = item.sizeBytes,
                      )
                    } else {
                      kronoVm.postMessage("Unable to decrypt vault item")
                    }
                  }
                },
                onUpdatePin = { kronoVm.updateVaultPin(it) },
                onConsumeExitOnAuthFail = { kronoVm.consumeExitOnAuthFail() },
                onCloseVaultFlowOnAuthFail = { (context as? Activity)?.finishAffinity() },
              )
            }

            composable<KronoRoute.Notifications> {
              NotificationsScreen(
                notifications = notifications,
                notifPrefs = notifPrefs,
                hasOsNotificationPermission = permissionState.hasNotificationAccess,
                onBack = { navController.popBackStack() },
                onMarkAllRead = { kronoVm.markAllNotificationsRead() },
                onClearAll = { kronoVm.clearAllNotifications() },
                onDismissItem = { kronoVm.dismissNotification(it) },
                onActionClick = { route ->
                  kronoVm.runCleanupScan()
                  val tab = if (route.contains("duplicates")) "DUPLICATES" else "LARGE"
                  navController.navigate(KronoRoute.SmartCleanup(initialTab = tab))
                },
                onToggleLowStorage = { kronoVm.setNotifLowStorage(it) },
                onToggleDuplicates = { kronoVm.setNotifDuplicates(it) },
                onToggleInactivity = { kronoVm.setNotifInactivity(it) },
                onToggleActivity = { kronoVm.setNotifActivity(it) },
                onToggleHeadsUpPush = { kronoVm.setNotifHeadsUpPush(it) },
                onToggleBackgroundMonitor = { kronoVm.setNotifBackgroundMonitor(it) },
                onSendTestAlert = { kronoVm.sendTestNotificationAlert() },
                onOpenOsNotificationSettings = {
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionState.hasNotificationAccess) {
                    requestMediaAndAlertPermissions()
                  } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val settingsIntent =
                      Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                      }
                    runCatching { context.startActivity(settingsIntent) }.onFailure {
                      requestMediaAndAlertPermissions()
                    }
                  } else {
                    requestMediaAndAlertPermissions()
                  }
                },
                onOpenAppearanceSettings = { navController.navigate(KronoRoute.Settings) },
              )
            }

            composable<KronoRoute.SmartCleanup> { entry ->
              val route = entry.toRoute<KronoRoute.SmartCleanup>()
              SmartCleanupScreen(
                state = cleanupState,
                initialTabIndex = if (route.initialTab == "LARGE") 1 else 0,
                onBack = { navController.popBackStack() },
                onRescan = { kronoVm.runCleanupScan() },
                onSelectSizeFilter = { kronoVm.setCleanupSizeFilter(it) },
                onToggleSelectPath = { kronoVm.toggleCleanupSelection(it) },
                onKeepCopy = { hash, path -> kronoVm.setKeepCopyForGroup(hash, path) },
                onSelectAll = { tab -> kronoVm.selectAllCleanupForTab(tab) },
                onDeselectAll = { kronoVm.deselectAllCleanup() },
                onConfirmDeleteSelected = { kronoVm.deleteSelectedCleanupFiles() },
              )
            }

            composable<KronoRoute.AudioHub> { entry ->
              val route = entry.toRoute<KronoRoute.AudioHub>()
              AudioHubScreen(
                allTracks = audioTracks,
                playlists = playlists,
                allPlaylistTracks = allPlaylistTracks,
                initialPlaylistId = route.initialPlaylistId,
                pinnedPaths = pinnedPaths,
                onTogglePinPlaylist = { playlist, count -> kronoVm.togglePinPlaylist(playlist, count) },
                onBack = { navController.popBackStack() },
                onPlayTrack = { track, playlistId ->
                  val queue =
                    if (playlistId > 0L) {
                      allPlaylistTracks
                        .filter { it.playlistId == playlistId }
                        .sortedBy { it.sortOrder }
                        .map { pt ->
                          audioTracks.find { it.path == pt.filePath || it.contentUri == pt.filePath }
                            ?: AudioTrackItem(
                              path = pt.filePath,
                              title = pt.title,
                              artist = pt.artist,
                              album = pt.album,
                              durationMs = pt.durationMs,
                              sizeBytes = 0L,
                              waveformPeaks = List(44) { 0.45f },
                              contentUri = pt.filePath.takeIf { it.startsWith("content://") },
                            )
                        }
                    } else audioTracks
                  val startIndex = queue.indexOfFirst { it.path == track.path || (track.contentUri != null && it.contentUri == track.contentUri) }.coerceAtLeast(0)
                  playerVm.startQueue(queue, startIndex)
                  navController.navigate(KronoRoute.VinylPlayer(trackPath = track.path, playlistId = playlistId))
                },
                onCreatePlaylist = { name, tracks -> kronoVm.createPlaylist(name, tracks) },
                onAddTrackToPlaylist = { pid, track -> kronoVm.addTrackToPlaylist(pid, track) },
                onReorderPlaylistTracks = { list, from, to -> kronoVm.movePlaylistTrack(list, from, to) },
                onCommitPlaylistOrder = { reordered -> kronoVm.reorderPlaylistTracksDirect(reordered) },
                onRemoveTrackFromPlaylist = { id -> kronoVm.removeTrackFromPlaylist(id) },
                onDeletePlaylist = { id -> kronoVm.deletePlaylist(id) },
              )
            }

            composable<KronoRoute.VinylPlayer> {
              val activeAudioPath = audioPlayerState.currentTrack?.path.orEmpty()
              val trackBookmarks by
                remember(activeAudioPath) {
                  kronoVm.observeBookmarksForMedia(activeAudioPath)
                }.collectAsStateWithLifecycle(initialValue = emptyList())
              VinylAudioPlayerScreen(
                state = audioPlayerState,
                favoritePaths = favoritePaths,
                bookmarks = trackBookmarks,
                onAddBookmark = { posMs, label ->
                  val tr = audioPlayerState.currentTrack
                  if (tr != null) {
                    kronoVm.addMediaBookmark(
                      mediaPath = tr.path,
                      mediaName = tr.title,
                      isVideo = false,
                      positionMs = posMs,
                      label = label,
                    )
                  }
                },
                onDeleteBookmark = { id -> kronoVm.deleteMediaBookmark(id) },
                onBack = {
                  isVaultPreviewOpen = false
                  kronoVm.cleanupVaultPreviewCache()
                  navController.popBackStack()
                },
                onShareTrack = { track ->
                  val f = File(track.path)
                  if (f.exists() && f.canRead()) {
                    shareFile(f)
                  } else {
                    val uriStr = track.contentUri ?: track.path.takeIf { it.startsWith("content://") }
                    if (uriStr != null) {
                      val ext = track.title.substringAfterLast('.', File(track.path).extension)
                      val mime =
                        KronoStorageRepository.guessMimeType(File(track.path).extension.ifBlank { ext })
                          .takeIf { it.startsWith("audio/") } ?: "audio/*"
                      val intent =
                        Intent(Intent.ACTION_SEND).apply {
                          type = mime
                          putExtra(Intent.EXTRA_STREAM, Uri.parse(uriStr))
                          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                      context.startActivity(Intent.createChooser(intent, "Share ${track.title}"))
                    } else {
                      kronoVm.postMessage("Unable to share audio track")
                    }
                  }
                },
                onRetryPlayback = { playerVm.retryCurrent() },
                onOpenExternalTrack = { track ->
                  val f = File(track.path)
                  val viewUri =
                    if (!track.contentUri.isNullOrBlank()) {
                      Uri.parse(track.contentUri)
                    } else if (track.path.startsWith("content://")) {
                      Uri.parse(track.path)
                    } else {
                      runCatching {
                        androidx.core.content.FileProvider.getUriForFile(
                          context,
                          "${context.packageName}.fileprovider",
                          f,
                        )
                      }.getOrElse { Uri.fromFile(f) }
                    }
                  val mime =
                    KronoStorageRepository.guessMimeType(f.extension)
                      .takeIf { it.startsWith("audio/") } ?: "audio/*"
                  val intent =
                    Intent(Intent.ACTION_VIEW).apply {
                      setDataAndType(viewUri, mime)
                      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                  runCatching {
                    context.startActivity(Intent.createChooser(intent, "Open audio with"))
                  }.onFailure {
                    kronoVm.postMessage("No external audio player found")
                  }
                },
                onToggleFavorite = { path -> kronoVm.toggleFavoriteTrack(path) },
                onTogglePlayPause = { playerVm.togglePlayPause() },
                onPrevious = { playerVm.playPrevious() },
                onNext = { playerVm.playNext() },
                onToggleShuffle = { playerVm.toggleShuffle() },
                onCycleRepeat = { playerVm.cycleRepeatMode() },
                onSeekTo = { pos -> playerVm.seekTo(pos) },
                onVinylScrubStart = { playerVm.onVinylScrubStart() },
                onVinylScrubDelta = { delta -> playerVm.onVinylScrubDelta(delta) },
                onVinylScrubEnd = { playerVm.onVinylScrubEnd() },
                onSelectQueueTrack = { idx -> playerVm.selectTrackInQueue(idx) },
                onTriggerInactivityTest = { playerVm.triggerInactivityPromptNow() },
                onStayAwake = { playerVm.markUserInteraction() },
                onStopForInactivity = { title ->
                  playerVm.stopPlayback()
                  kronoVm.logInactivityAlert(title)
                },
                onAbSetA = { playerVm.setAbPointA() },
                onAbSetB = { playerVm.setAbPointB() },
                onAbToggleLoop = { playerVm.toggleAbLoop() },
                onAbClear = { playerVm.clearAbLoop() },
                onReturnToVideo = { src ->
                  val resumePos = audioPlayerState.positionMs.coerceAtLeast(0L)
                  playerVm.stopPlayback()
                  playerVm.clearBackgroundVideoSource()
                  navController.navigate(
                    KronoRoute.VideoPlayer(
                      videoPath = src.videoPath,
                      startPositionMs = resumePos,
                    )
                  ) {
                    popUpTo<KronoRoute.VinylPlayer> { inclusive = true }
                  }
                },
              )
            }

            composable<KronoRoute.VideoPlayer> { entry ->
              val route = entry.toRoute<KronoRoute.VideoPlayer>()
              val videoBookmarks by
                remember(route.videoPath) {
                  kronoVm.observeBookmarksForMedia(route.videoPath)
                }.collectAsStateWithLifecycle(initialValue = emptyList())
              val videoName = remember(route.videoPath) { File(route.videoPath).name.ifBlank { "Video" } }
              VideoPlayerScreen(
                videoPath = route.videoPath,
                initialStartPositionMs = route.startPositionMs,
                bookmarks = videoBookmarks,
                onAddBookmark = { posMs, label ->
                  kronoVm.addMediaBookmark(
                    mediaPath = route.videoPath,
                    mediaName = videoName,
                    isVideo = true,
                    positionMs = posMs,
                    label = label,
                  )
                },
                onDeleteBookmark = { id -> kronoVm.deleteMediaBookmark(id) },
                onMinimizeToBackgroundAudio = { vPath, vTitle, posMs, abLoopState ->
                  playerVm.handoffVideoToBackgroundAudio(
                    videoPath = vPath,
                    title = vTitle,
                    startPositionMs = posMs,
                    abLoop = abLoopState,
                  )
                  navController.navigate(KronoRoute.VinylPlayer(trackPath = vPath, playlistId = -1L)) {
                    popUpTo<KronoRoute.VideoPlayer> { inclusive = true }
                  }
                },
                onClose = {
                  isVaultPreviewOpen = false
                  kronoVm.cleanupVaultPreviewCache()
                  navController.popBackStack()
                },
                onLogInactivityAlert = { name -> kronoVm.logInactivityAlert(name) },
              )
            }

            composable<KronoRoute.DocStudio> {
              DocStudioScreen(
                state = studioState,
                onBack = {
                  isVaultPreviewOpen = false
                  kronoVm.cleanupVaultPreviewCache()
                  navController.popBackStack()
                },
                onRenderPdfPage = { pageIdx -> studioVm.loadPdfPage(pageIdx) },
                onRename = { studioVm.updateFileName(it) },
                onTextChange = { studioVm.onTextChange(it) },
                onCellChange = { r, c, v -> studioVm.updateSheetCell(r, c, v) },
                onAddSheetRow = { studioVm.addSheetRow() },
                onUndo = { studioVm.undo() },
                onRedo = { studioVm.redo() },
                onFormat = { studioVm.formatTextSnippet() },
                onTogglePreview = { studioVm.togglePreviewMode() },
                onSave = { studioVm.saveCurrentFile { kronoVm.refreshAll() } },
                onSaveAndExit = {
                  studioVm.saveCurrentFile {
                    kronoVm.refreshAll()
                    isVaultPreviewOpen = false
                    kronoVm.cleanupVaultPreviewCache()
                    navController.popBackStack()
                  }
                },
                onExportPdf = { studioVm.exportAsPdf { kronoVm.refreshAll() } },
                onPrint = { studioVm.printDocument(context) },
                onOpenExternal = {
                  openWithExternalApp(
                    filePath = studioState.filePath,
                    contentUri = studioState.contentUri,
                    displayName = studioState.fileName,
                  )
                },
              )
            }
          }

          // Floating Glass Bottom Navigation Bar on Compact / Medium widths
          if (!showRail && activeBottomTab != null) {
            FloatingGlassBottomBar(
              selectedTab = activeBottomTab,
              onSelectTab = ::navigateBottomTab,
              modifier = Modifier.align(Alignment.BottomCenter),
            )
          }

          SnackbarHost(
            hostState = snackbarHostState,
            modifier =
              Modifier.align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 16.dp, end = 16.dp),
          ) { data ->
            GlassCard(
              modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
              cornerRadius = 24.dp,
              borderAccentStart = LiquidEmerald,
              borderAccentEnd = IceCyan,
              fillAlphaTop = 0.28f,
              fillAlphaBottom = 0.16f,
            ) {
              Text(
                text = data.visuals.message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
              )
            }
          }
        }
      }
    }
  }

  previewImageTarget?.let { target ->
    val galleryImages =
      remember(explorerState.items, allFiles, target) {
        val candidateSource =
          if (explorerState.items.any { it.kind == FileKind.IMAGE && !it.isDirectory }) {
            explorerState.items
          } else {
            allFiles
          }
        candidateSource.filter { it.kind == FileKind.IMAGE && !it.isDirectory }
      }
    ImagePreviewDialog(
      item = target,
      galleryItems = galleryImages,
      onShare = { item -> shareItem(item) },
      onDismiss = {
        previewImageTarget = null
        kronoVm.cleanupVaultPreviewCache()
      },
      onRename = { item -> photoRenameTarget = item },
      onLockToVault = { item ->
        kronoVm.lockFileToVault(item)
        previewImageTarget = null
      },
      onMoveToTrash = { item ->
        kronoVm.moveToTrash(listOf(item))
      },
    )
  }

  photoRenameTarget?.let { target ->
    GlassTextInputDialog(
      title = "Rename Photo",
      label = "New Name",
      initialValue = target.name,
      confirmLabel = "Rename",
      onConfirm = { newName ->
        photoRenameTarget = null
        previewImageTarget = null
        kronoVm.renameFile(target, newName)
      },
      onDismiss = { photoRenameTarget = null },
    )
  }

  previewApkFile?.let { file ->
    ApkInspectorDialog(
      file = file,
      onShare = { shareFile(file) },
      onDismiss = {
        previewApkFile = null
        kronoVm.cleanupVaultPreviewCache()
      },
    )
  }

  if (audioPlayerState.inactivityAlertVisible && !currentRoute.contains("VinylPlayer")) {
    val activeTitle = audioPlayerState.currentTrack?.title ?: "Audio Playback"
    Dialog(onDismissRequest = { playerVm.markUserInteraction() }) {
      GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 28.dp,
        borderAccentStart = IceCyan,
        borderAccentEnd = WarmAmber,
        fillAlphaTop = 0.30f,
        fillAlphaBottom = 0.16f,
      ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("30-Min Inactivity Check", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
          Text(
            "No interaction detected for 30 minutes during audio playback ($activeTitle). Auto-stopping in ${audioPlayerState.inactivityCountdownSec}s.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            LiquidGlassFrostedButton(
              onClick = {
                playerVm.stopPlayback()
                kronoVm.logInactivityAlert(activeTitle)
              },
              contentColor = WarmGold,
            ) {
              Text("Stop Now", color = WarmGold)
            }
            LiquidGlassActionButton(
              onClick = { playerVm.markUserInteraction() },
              accentStart = LiquidEmerald,
              accentEnd = IceCyan,
            ) {
              Text("Keep Playing", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }

  glanceTarget?.let { target ->
    val targetMemories by
      remember(target.absolutePath) {
        kronoVm.observeMemoriesForFile(target.absolutePath)
      }.collectAsStateWithLifecycle(initialValue = emptyList())
    InstantGlanceDialog(
      item = target,
      metadata = glanceMetadata,
      memories = targetMemories,
      isPinned = target.absolutePath in pinnedPaths,
      tagNote = fileTagNotes[target.absolutePath],
      onEditTagNote = {
        tagNoteTargets = listOf(target)
        glanceTarget = null
      },
      onDismiss = { glanceTarget = null },
      onOpen = {
        glanceTarget = null
        if (target.isDirectory) {
          kronoVm.openExplorer(folderRel = target.relativePath, mode = FilesViewMode.FOLDER, categoryFilter = null)
          navController.navigate(KronoRoute.AllFiles(initialFolder = target.relativePath))
        } else {
          openAnyFile(target.absolutePath, target.kind, target.contentUri, target.name, target.sizeBytes)
        }
      },
      onStageToSafeDrop = {
        kronoVm.stageToSafeDrop(listOf(target))
        glanceTarget = null
      },
      onQueueIntent = {
        queueIntentTargets = listOf(target)
        glanceTarget = null
      },
      onShare = {
        shareItem(target)
        glanceTarget = null
      },
      onTogglePin = { kronoVm.togglePinItem(target) },
    )
  }

  if (showSafeDropDialog) {
    SafeDropTrayDialog(
      items = safeDropItems,
      onDismiss = { showSafeDropDialog = false },
      onRemoveItem = { path -> kronoVm.unstageSafeDrop(path) },
      onClearAll = { kronoVm.clearSafeDrop() },
      onShareItems = { selected ->
        shareItems(kronoVm.safeDropEntitiesToKronoItems(selected))
        showSafeDropDialog = false
      },
      onMoveItems = { selected ->
        safeDropMoveTargets = selected
      },
      onZipItems = { selected, zipName ->
        kronoVm.compressSafeDropToZip(selected, zipName)
        showSafeDropDialog = false
      },
    )
  }

  safeDropMoveTargets?.let { entities ->
    FolderPickerDialog(
      title = "Move ${entities.size} Staged File(s) To",
      folders = explorerState.allFolders,
      isUsingDeviceStorage = permissionState.isUsingDeviceStorage,
      hasMediaFallbackAccess = permissionState.hasMediaFallbackAccess,
      onSelectFolder = { targetRel ->
        kronoVm.moveSafeDropToFolder(entities, targetRel)
        safeDropMoveTargets = null
        showSafeDropDialog = false
      },
      onDismiss = { safeDropMoveTargets = null },
    )
  }

  if (showIntentQueueDialog) {
    IntentQueueDialog(
      entries = intentQueue,
      onDismiss = { showIntentQueueDialog = false },
      onExecute = { entry ->
        val action = runCatching { IntentActionType.valueOf(entry.actionTypeName) }.getOrDefault(IntentActionType.SHARE)
        val item = kronoVm.resolveKronoItemForIntent(entry)
        when (action) {
          IntentActionType.SHARE -> {
            shareItem(item)
            kronoVm.removeIntent(entry.id)
          }
          IntentActionType.ZIP -> intentZipTarget = entry to item
          IntentActionType.VAULT -> kronoVm.completeIntentVault(entry)
          IntentActionType.DELETE -> kronoVm.completeIntentDelete(entry)
          IntentActionType.RENAME -> intentRenameTarget = entry to item
          IntentActionType.MOVE -> intentMoveTarget = entry to item
        }
      },
      onRemove = { id -> kronoVm.removeIntent(id) },
      onClearAll = { kronoVm.clearIntentQueue() },
    )
  }

  intentRenameTarget?.let { (entry, item) ->
    GlassTextInputDialog(
      title = "Complete Queued Rename",
      label = "New Name",
      initialValue = item.name,
      confirmLabel = "Rename",
      onConfirm = { newName ->
        kronoVm.renameFile(item, newName)
        kronoVm.removeIntent(entry.id)
        intentRenameTarget = null
      },
      onDismiss = { intentRenameTarget = null },
    )
  }

  intentMoveTarget?.let { (entry, item) ->
    FolderPickerDialog(
      title = "Move ${item.name} To",
      folders = explorerState.allFolders,
      isUsingDeviceStorage = permissionState.isUsingDeviceStorage,
      hasMediaFallbackAccess = permissionState.hasMediaFallbackAccess,
      onSelectFolder = { targetRel ->
        kronoVm.moveFile(item, targetRel)
        kronoVm.removeIntent(entry.id)
        intentMoveTarget = null
      },
      onDismiss = { intentMoveTarget = null },
    )
  }

  intentZipTarget?.let { (entry, item) ->
    GlassTextInputDialog(
      title = "Complete Queued ZIP",
      label = "Archive Name",
      initialValue = item.name.substringBeforeLast('.').ifBlank { "Archive" },
      confirmLabel = "Create ZIP",
      onConfirm = { zipName ->
        kronoVm.completeIntentZip(entry, zipName)
        intentZipTarget = null
      },
      onDismiss = { intentZipTarget = null },
    )
  }

  queueIntentTargets?.let { targets ->
    QueueIntentPickerDialog(
      itemCount = targets.size,
      onDismiss = { queueIntentTargets = null },
      onConfirm = { actionType, note ->
        kronoVm.enqueueIntent(targets, actionType, note)
        queueIntentTargets = null
      },
    )
  }

  if (showChronoMemoryDialog) {
    ChronoMemoryDialog(
      memories = chronoMemories,
      onDismiss = { showChronoMemoryDialog = false },
      onClearAll = { kronoVm.clearChronoMemory() },
      onInspectPath = ::inspectPathWithGlance,
    )
  }

  tagNoteTargets?.let { targets ->
    val existing = if (targets.size == 1) fileTagNotes[targets.first().absolutePath] else null
    FileTagNoteEditorDialog(
      targets = targets,
      existingTagNote = existing,
      onSave = { tag, note ->
        kronoVm.saveFileTagNote(targets, tag, note)
        tagNoteTargets = null
      },
      onClear = {
        kronoVm.saveFileTagNote(targets, "", "")
        tagNoteTargets = null
      },
      onDismiss = { tagNoteTargets = null },
    )
  }

  imagesToPdfTargets?.let { images ->
    ImagesToPdfDialog(
      images = images,
      onConfirm = { outName ->
        kronoVm.createPdfFromImages(images, outName)
        imagesToPdfTargets = null
      },
      onDismiss = { imagesToPdfTargets = null },
    )
  }

  mergePdfsTargets?.let { pdfs ->
    MergePdfsDialog(
      pdfs = pdfs,
      onConfirm = { outName ->
        kronoVm.mergeSelectedPdfs(pdfs, outName)
        mergePdfsTargets = null
      },
      onDismiss = { mergePdfsTargets = null },
    )
  }

  splitPdfTarget?.let { pdf ->
    SplitPdfDialog(
      pdf = pdf,
      onConfirm = { rangeSpec, outName ->
        kronoVm.splitPdfByRange(pdf, rangeSpec, outName)
        splitPdfTarget = null
      },
      onDismiss = { splitPdfTarget = null },
    )
  }

  compressImagesTargets?.let { images ->
    CompressImagesDialog(
      images = images,
      onConfirm = { preset ->
        kronoVm.compressSelectedImages(images, preset)
        compressImagesTargets = null
      },
      onDismiss = { compressImagesTargets = null },
    )
  }
}
