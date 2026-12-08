package com.example.viewmodel

import android.app.Application
import android.content.IntentSender
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.GoogleDriveSyncRepository
import com.example.data.local.ChronoMemoryEntity
import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.FileTagNoteEntity
import com.example.data.local.IntentQueueEntity
import com.example.data.local.KronoDatabase
import com.example.data.local.KronoPreferences
import com.example.data.local.MediaBookmarkEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.NotificationPrefs
import com.example.data.local.PinnedItemEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.SafeDropEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.TrashItemEntity
import com.example.data.local.VaultItemEntity
import com.example.data.network.KronoWifiTransferServer
import com.example.data.storage.KronoFileSeeder
import com.example.data.storage.KronoStorageRepository
import com.example.data.storage.OfflinePdfImageTools
import com.example.data.storage.RenameNeedsConsentException
import com.example.model.AudioTrackItem
import com.example.model.BiometricVisualState
import com.example.model.ChronoContextFocus
import com.example.model.ChronoMoodMode
import com.example.model.ChronosBucket
import com.example.model.CleanupSizeFilter
import com.example.model.DateFileSection
import com.example.model.DuplicateGroup
import com.example.model.FileCategory
import com.example.model.FileKind
import com.example.model.FilesViewMode
import com.example.model.FolderAnalyzerUiState
import com.example.model.GlanceMetadata
import com.example.model.ImageCompressPreset
import com.example.model.IntentActionType
import com.example.model.KronoFileItem
import com.example.model.NotificationCategory
import com.example.model.NotificationSeverity
import com.example.model.SearchDateFilter
import com.example.model.SearchScope
import com.example.model.SearchSizeFilter
import com.example.model.SearchSpecialFilter
import com.example.model.SearchTypeFilter
import com.example.model.SortBy
import com.example.model.StorageStats
import com.example.model.TagPreset
import com.example.model.VaultAutoLockDelay
import com.example.model.WifiSharedItem
import com.example.model.WifiTransferEvent
import com.example.model.WifiTransferUiState
import com.example.ui.theme.AppearancePrefs
import com.example.ui.theme.KronoFontColorPreset
import com.example.ui.theme.KronoFontStylePreset
import com.example.ui.theme.KronoLetterSpacing
import com.example.util.FormatUtils
import com.example.util.KronoCrypto
import com.example.util.KronoNotificationHelper
import com.example.util.KronoSoundEngine
import com.example.util.KronoStorageMonitorJobService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class PendingMediaRename(
  val intentSender: IntentSender,
  val item: KronoFileItem,
  val newName: String,
)

data class ExplorerUiState(
  val currentFolderRel: String = "",
  val viewMode: FilesViewMode = FilesViewMode.FOLDER,
  val isGridView: Boolean = false,
  val sortBy: SortBy = SortBy.DATE,
  val ascending: Boolean = false,
  val activeCategoryFilter: FileCategory? = null,
  val selectMode: Boolean = false,
  val selectedPaths: Set<String> = emptySet(),
  val items: List<KronoFileItem> = emptyList(),
  val allFilesForChronos: List<KronoFileItem> = emptyList(),
  val allFolders: List<KronoFileItem> = emptyList(),
  val chronosGrouped: List<Pair<ChronosBucket, List<KronoFileItem>>> = emptyList(),
  val dateSections: List<DateFileSection> = emptyList(),
)

data class SearchUiState(
  val query: String = "",
  val typeFilter: SearchTypeFilter = SearchTypeFilter.ALL,
  val sizeFilter: SearchSizeFilter = SearchSizeFilter.ANY,
  val dateFilter: SearchDateFilter = SearchDateFilter.ANY,
  val scope: SearchScope = SearchScope.ENTIRE_STORAGE,
  val scopeFolderRel: String = "",
  val specialFilter: SearchSpecialFilter = SearchSpecialFilter.NONE,
  val tagFilter: String? = null,
)

data class CleanupUiState(
  val isScanning: Boolean = false,
  val duplicateGroups: List<DuplicateGroup> = emptyList(),
  val largeFiles: List<KronoFileItem> = emptyList(),
  val sizeFilter: CleanupSizeFilter = CleanupSizeFilter.ALL,
  val selectedForDeletion: Set<String> = emptySet(),
  val keptOverridePaths: Map<String, String> = emptyMap(),
)

data class VaultUiState(
  val isUnlocked: Boolean = false,
  val hasPinConfigured: Boolean = false,
  val pinSetupFirstEntry: String? = null,
  val biometricState: BiometricVisualState = BiometricVisualState.IDLE_SCANNING,
  val statusMessage: String = "Create a 4-digit PIN to secure Safe Vault",
  val pinInput: String = "",
  val failedAttempts: Int = 0,
  val exitRequestedOnAuthFail: Boolean = false,
)

data class StoragePermissionUiState(
  val hasAllFilesAccess: Boolean = false,
  val hasMediaAccess: Boolean = false,
  val hasMediaFallbackAccess: Boolean = false,
  val hasNotificationAccess: Boolean = false,
  val isUsingDeviceStorage: Boolean = false,
)

data class DriveSyncUiState(
  val isConnected: Boolean = false,
  val accountEmail: String? = null,
  val isSyncing: Boolean = false,
  val syncedCount: Int = 0,
  val lastSyncMs: Long = 0L,
  val progressText: String? = null,
)

class KronoViewModel(application: Application) : AndroidViewModel(application) {
  private val database = KronoDatabase.getInstance(application)
  val prefs = KronoPreferences(application)
  val repository = KronoStorageRepository(application, database)
  val driveSyncRepository = GoogleDriveSyncRepository(application, database)

  private val _storageStats = MutableStateFlow(StorageStats())
  val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

  private val _allFiles = MutableStateFlow<List<KronoFileItem>>(emptyList())
  val allFiles: StateFlow<List<KronoFileItem>> = _allFiles.asStateFlow()

  private val _explorer = MutableStateFlow(ExplorerUiState())
  val explorer: StateFlow<ExplorerUiState> = _explorer.asStateFlow()

  private val _search = MutableStateFlow(SearchUiState())
  val search: StateFlow<SearchUiState> = _search.asStateFlow()

  val fileTagNotes: StateFlow<Map<String, FileTagNoteEntity>> =
    database.fileTagNoteDao().observeAll()
      .map { list -> list.associateBy { it.filePath } }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

  val searchResults: StateFlow<List<KronoFileItem>> =
    combine(_allFiles, _search, fileTagNotes) { files, s, tags ->
      repository.searchFilesDeterministic(
        allFiles = files,
        query = s.query,
        typeFilter = s.typeFilter,
        sizeFilter = s.sizeFilter,
        dateFilter = s.dateFilter,
        scopeFolderRelativePath = if (s.scope == SearchScope.CURRENT_FOLDER) s.scopeFolderRel else null,
        specialFilter = s.specialFilter,
        tagsByPath = tags,
        tagFilter = s.tagFilter,
      )
    }
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val calendarFilesByDay: StateFlow<Map<Long, List<KronoFileItem>>> =
    _allFiles
      .map { files ->
        files
          .asSequence()
          .filter { !it.isDirectory }
          .sortedByDescending { it.lastModifiedMs }
          .groupBy { FormatUtils.startOfDayMs(it.lastModifiedMs) }
      }
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

  private val _activeContextFocus = MutableStateFlow(ChronoContextFocus.GENERAL)
  val activeContextFocus: StateFlow<ChronoContextFocus> = _activeContextFocus.asStateFlow()

  private val _glanceMetadata = MutableStateFlow<GlanceMetadata?>(null)
  val glanceMetadata: StateFlow<GlanceMetadata?> = _glanceMetadata.asStateFlow()

  private val _cleanup = MutableStateFlow(CleanupUiState())
  val cleanup: StateFlow<CleanupUiState> = _cleanup.asStateFlow()

  private val _vault = MutableStateFlow(VaultUiState())
  val vault: StateFlow<VaultUiState> = _vault.asStateFlow()

  private val _audioTracks = MutableStateFlow<List<AudioTrackItem>>(emptyList())
  val audioTracks: StateFlow<List<AudioTrackItem>> = _audioTracks.asStateFlow()

  private val _snackbarMessage = MutableStateFlow<String?>(null)
  val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

  private val _permissionState = MutableStateFlow(StoragePermissionUiState())
  val permissionState: StateFlow<StoragePermissionUiState> = _permissionState.asStateFlow()

  private val _pendingRenameConsent = MutableSharedFlow<PendingMediaRename>(extraBufferCapacity = 2)
  val pendingRenameConsent: SharedFlow<PendingMediaRename> = _pendingRenameConsent.asSharedFlow()

  private var refreshJob: Job? = null
  private var explorerJob: Job? = null
  private var cleanupJob: Job? = null
  private var folderAnalyzerJob: Job? = null
  private var vaultAutoLockJob: Job? = null
  private var vaultBackgroundedAtMs: Long? = null
  private var wifiEventIdSeq: Long = 0L
  private var cachedFolders: List<KronoFileItem> = emptyList()

  private var postedLowStorageAlertThisSession = false
  private var postedDuplicateAlertThisSession = false

  private var cleanedSandboxDemoRows = false

  private val _folderAnalyzer = MutableStateFlow(FolderAnalyzerUiState())
  val folderAnalyzer: StateFlow<FolderAnalyzerUiState> = _folderAnalyzer.asStateFlow()

  private val _wifiTransfer = MutableStateFlow(WifiTransferUiState())
  val wifiTransfer: StateFlow<WifiTransferUiState> = _wifiTransfer.asStateFlow()

  private val wifiServer by lazy {
    val uploadsDir = resolveWritableOutputDir("Uploads")
    KronoWifiTransferServer(
      context = getApplication(),
      uploadsDir = uploadsDir,
      onEvent = { direction, fileName, sizeBytes ->
        val seq = ++wifiEventIdSeq
        _wifiTransfer.update { state ->
          val nextEvents =
            (listOf(
              WifiTransferEvent(
                id = seq,
                direction = direction,
                fileName = fileName,
                sizeBytes = sizeBytes,
              )
            ) + state.events).take(50)
          state.copy(events = nextEvents)
        }
      },
      onFileUploaded = { uploadedFile ->
        repository.notifyMediaScanner(uploadedFile.absolutePath)
        viewModelScope.launch {
          val item = withContext(Dispatchers.IO) { repository.toFileItem(uploadedFile) }
          repository.logChronoMemory(item, "Received via Wi-Fi")
          refreshAll()
        }
      },
    )
  }

  val userName: StateFlow<String> =
    prefs.userName.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

  val exitOnAuthFail: StateFlow<Boolean> =
    prefs.exitOnAuthFail.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  private val _pendingAutoLockOverride = MutableStateFlow<VaultAutoLockDelay?>(null)

  val vaultAutoLockDelay: StateFlow<VaultAutoLockDelay> =
    combine(
      prefs.vaultAutoLockDelay.onStart { emit(VaultAutoLockDelay.IMMEDIATE) },
      _pendingAutoLockOverride,
    ) { stored, override ->
      override ?: stored
    }.stateIn(viewModelScope, SharingStarted.Eagerly, VaultAutoLockDelay.IMMEDIATE)

  val notificationPrefs: StateFlow<NotificationPrefs> =
    prefs.notificationPrefs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NotificationPrefs())

  val appearancePrefs: StateFlow<AppearancePrefs> =
    prefs.appearancePrefs.stateIn(viewModelScope, SharingStarted.Eagerly, AppearancePrefs())

  val notifications: StateFlow<List<NotificationEntity>> =
    database.notificationDao().observeNotifications()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val unreadNotificationCount: StateFlow<Int> =
    database.notificationDao().observeUnreadCount()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

  val recentSearches: StateFlow<List<SearchHistoryEntity>> =
    database.searchHistoryDao().observeRecentSearches()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val vaultItems: StateFlow<List<VaultItemEntity>> =
    database.vaultDao().observeVaultItems()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val trashItems: StateFlow<List<TrashItemEntity>> =
    database.trashDao().observeTrashItems()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val pinnedItems: StateFlow<List<PinnedItemEntity>> =
    database.pinnedDao().observePinnedItems()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val pinnedPaths: StateFlow<Set<String>> =
    database.pinnedDao().observePinnedItems()
      .map { list -> list.map { it.absolutePath }.toSet() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

  val playlists: StateFlow<List<PlaylistEntity>> =
    database.playlistDao().observePlaylists()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allPlaylistTracks: StateFlow<List<PlaylistTrackEntity>> =
    database.playlistDao().observeAllPlaylistTracks()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val favoriteTrackPaths: StateFlow<Set<String>> =
    database.favoriteTrackDao().observeFavoritePaths()
      .map { it.toSet() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

  val intentQueue: StateFlow<List<IntentQueueEntity>> =
    database.intentQueueDao().observeQueue()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val chronoMemories: StateFlow<List<ChronoMemoryEntity>> =
    database.chronoMemoryDao().observeMemories()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val safeDropItems: StateFlow<List<SafeDropEntity>> =
    database.safeDropDao().observeSafeDropItems()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _driveSyncProgress = MutableStateFlow<Pair<Boolean, String?>>(false to null)

  val driveSyncState: StateFlow<DriveSyncUiState> =
    combine(
      prefs.driveConnected,
      prefs.driveAccountEmail,
      prefs.lastDriveSyncMs,
      database.syncedFileDao().observeSyncedCount(),
      _driveSyncProgress,
    ) { connected, email, lastSync, syncedCount, progress ->
      DriveSyncUiState(
        isConnected = connected,
        accountEmail = email,
        isSyncing = progress.first,
        syncedCount = syncedCount,
        lastSyncMs = lastSync,
        progressText = progress.second,
      )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DriveSyncUiState())

  init {
    KronoSoundEngine.warmUp(application)
    viewModelScope.launch {
      prefs.appearancePrefs.collect { ap ->
        KronoSoundEngine.enabled = ap.actionSoundsEnabled
      }
    }
    viewModelScope.launch {
      cleanupVaultPreviewCache()
      KronoNotificationHelper.ensureChannels(getApplication())
      val initialNotifPrefs = prefs.notificationPrefs.first()
      KronoStorageMonitorJobService.syncSchedule(
        getApplication(),
        initialNotifPrefs.backgroundMonitorEnabled && initialNotifPrefs.lowStorageEnabled,
      )
      refreshPermissionStatus()
      if (!repository.isUsingDeviceStorage) {
        KronoFileSeeder.ensureSeeded(getApplication(), repository.sandboxRootDir, database, prefs)
      } else {
        prefs.setSeededVersion(KronoFileSeeder.SEED_VERSION)
      }
      val initialConfigured = prefs.hasPinConfigured.first()
      _vault.update {
        it.copy(
          hasPinConfigured = initialConfigured,
          statusMessage =
            if (initialConfigured) "Touch side fingerprint sensor or enter PIN"
            else "Create a 4-digit PIN to secure Safe Vault",
        )
      }
      refreshAll(runCleanupAfter = true)
    }
    viewModelScope.launch {
      prefs.hasPinConfigured.collect { configured ->
        _vault.update { state ->
          val nextMsg =
            when {
              !configured && state.pinSetupFirstEntry == null && state.biometricState == BiometricVisualState.IDLE_SCANNING ->
                "Create a 4-digit PIN to secure Safe Vault"
              configured && state.statusMessage == "Create a 4-digit PIN to secure Safe Vault" ->
                "Touch side fingerprint sensor or enter PIN"
              else -> state.statusMessage
            }
          state.copy(hasPinConfigured = configured, statusMessage = nextMsg)
        }
      }
    }
  }

  fun refreshPermissionStatus() {
    _permissionState.value =
      StoragePermissionUiState(
        hasAllFilesAccess = repository.hasAllFilesAccess(),
        hasMediaAccess = repository.hasMediaReadPermissions(),
        hasMediaFallbackAccess = repository.hasMediaFallbackAccess,
        hasNotificationAccess = KronoNotificationHelper.hasNotificationPermission(getApplication()),
        isUsingDeviceStorage = repository.isUsingDeviceStorage,
      )
  }

  fun refreshStorageRootAndScan() {
    refreshPermissionStatus()
    refreshAll(runCleanupAfter = true)
  }

  fun refreshAll(runCleanupAfter: Boolean = false) {
    refreshJob?.cancel()
    refreshJob = viewModelScope.launch {
      refreshPermissionStatus()
      if (repository.isUsingDeviceStorage && !cleanedSandboxDemoRows) {
        cleanedSandboxDemoRows = true
        KronoFileSeeder.removeSeededDemoFiles(repository.sandboxRootDir)
        val sandboxPrefix = repository.sandboxRootDir.absolutePath
        val playlistsNow = database.playlistDao().observePlaylists().first()
        val tracksNow = database.playlistDao().observeAllPlaylistTracks().first()
        val golden = playlistsNow.find { it.name == "Golden Hits Vol.1" }
        if (golden != null) {
          val goldenTracks = tracksNow.filter { it.playlistId == golden.id }
          if (goldenTracks.isNotEmpty() && goldenTracks.all { it.filePath.startsWith(sandboxPrefix) }) {
            database.playlistDao().deletePlaylistAndTracks(golden.id)
          }
        }
        database.notificationDao().observeNotifications().first()
          .filter {
            it.title == "2 Duplicate File Groups Detected" || it.title == "Chronos Index Synchronized"
          }
          .forEach { database.notificationDao().dismissNotification(it.id) }
      }
      val (recursive, stats, foldersNow, tracksNow) =
        withContext(Dispatchers.IO) {
          val files = repository.listAllFilesRecursive()
          val computedStats = repository.computeStorageStats(preScannedFiles = files)
          val folders = repository.listAllFoldersRecursive()
          val tracks = repository.loadAllAudioTracks(preScannedFiles = files)
          RefreshBundle(files, computedStats, folders, tracks)
        }
      cachedFolders = foldersNow
      _storageStats.value = stats
      _allFiles.value = recursive
      _audioTracks.value = tracksNow
      refreshExplorerItems(preScannedFiles = recursive, forceFolderRescan = false)
      if (runCleanupAfter) {
        runCleanupScan(preScannedFiles = recursive)
      }

      val freeFraction =
        if (stats.totalBytes > 0L) stats.freeBytes.toFloat() / stats.totalBytes.toFloat()
        else 1f
      val currentNotifPrefs = prefs.notificationPrefs.first()
      if (currentNotifPrefs.lowStorageEnabled && freeFraction < 0.15f && !postedLowStorageAlertThisSession) {
        postedLowStorageAlertThisSession = true
        val msg =
          "Only ${FormatUtils.formatGbShort(stats.freeBytes)} (${(freeFraction * 100).toInt()}%) free space left on device storage."
        database.notificationDao().insertNotificationAndTrim(
          NotificationEntity(
            title = "Low Storage Warning",
            message = msg,
            category = NotificationCategory.STORAGE_DUPLICATES,
            severity = NotificationSeverity.WARNING,
            actionLabel = "Smart Cleanup",
            actionRoute = KronoNotificationHelper.ROUTE_CLEANUP_LARGE,
          )
        )
        if (currentNotifPrefs.headsUpPushEnabled) {
          KronoNotificationHelper.postHeadsUpAlert(
            context = getApplication(),
            notificationId = 1001,
            title = "KronoFiles: Low Storage Warning",
            message = msg,
            targetRoute = KronoNotificationHelper.ROUTE_CLEANUP_LARGE,
          )
        }
      }
    }
  }

  fun openExplorer(
    folderRel: String = "",
    mode: FilesViewMode = FilesViewMode.FOLDER,
    categoryFilter: FileCategory? = null,
  ) {
    _explorer.update {
      it.copy(
        currentFolderRel = folderRel,
        viewMode = mode,
        isGridView =
          if (categoryFilter == FileCategory.PHOTOS || categoryFilter == FileCategory.VIDEOS) true
          else it.isGridView,
        activeCategoryFilter = categoryFilter,
        selectMode = false,
        selectedPaths = emptySet(),
      )
    }
    refreshExplorerItems()
  }

  fun navigateToFolder(folderRel: String) {
    _explorer.update {
      it.copy(
        currentFolderRel = folderRel,
        activeCategoryFilter = null,
        selectMode = false,
        selectedPaths = emptySet(),
      )
    }
    refreshExplorerItems()
  }

  fun setExplorerViewMode(mode: FilesViewMode) {
    _explorer.update { it.copy(viewMode = mode) }
    refreshExplorerItems()
  }

  fun toggleExplorerGridView() {
    _explorer.update { it.copy(isGridView = !it.isGridView) }
  }

  fun setExplorerSort(sortBy: SortBy) {
    _explorer.update {
      val same = it.sortBy == sortBy
      it.copy(sortBy = sortBy, ascending = if (same) !it.ascending else (sortBy == SortBy.NAME))
    }
    refreshExplorerItems()
  }

  fun toggleSelectMode(enabled: Boolean? = null) {
    _explorer.update {
      val next = enabled ?: !it.selectMode
      it.copy(selectMode = next, selectedPaths = if (!next) emptySet() else it.selectedPaths)
    }
  }

  fun toggleFileSelected(path: String) {
    _explorer.update {
      val next = if (path in it.selectedPaths) it.selectedPaths - path else it.selectedPaths + path
      it.copy(selectedPaths = next, selectMode = next.isNotEmpty() || it.selectMode)
    }
  }

  fun selectAllExplorerItems() {
    _explorer.update { state ->
      val source =
        if (state.viewMode == FilesViewMode.CHRONOS) state.allFilesForChronos
        else state.items
      val allPaths = source.map { it.absolutePath }.toSet()
      state.copy(selectMode = true, selectedPaths = allPaths)
    }
  }

  fun deselectAllExplorerItems() {
    _explorer.update { it.copy(selectedPaths = emptySet()) }
  }

  private fun refreshExplorerItems(
    preScannedFiles: List<KronoFileItem>? = null,
    forceFolderRescan: Boolean = false,
  ) {
    explorerJob?.cancel()
    explorerJob = viewModelScope.launch {
      val state = _explorer.value
      val cachedAll = preScannedFiles ?: _allFiles.value.takeIf { it.isNotEmpty() }
      val cachedFoldersSnapshot = cachedFolders
      val result =
        withContext(Dispatchers.Default) {
          val rawItems =
            if (state.activeCategoryFilter != null) {
              if (cachedAll != null) {
                when (state.activeCategoryFilter) {
                  FileCategory.PHOTOS -> cachedAll.filter { it.kind == FileKind.IMAGE }
                  FileCategory.VIDEOS -> cachedAll.filter { it.kind == FileKind.VIDEO }
                  FileCategory.AUDIO -> cachedAll.filter { it.kind == FileKind.AUDIO }
                  FileCategory.DOCUMENTS ->
                    cachedAll.filter {
                      it.kind in setOf(FileKind.PDF, FileKind.DOCX, FileKind.XLSX, FileKind.CODE, FileKind.TEXT)
                    }
                  FileCategory.DOWNLOADS ->
                    cachedAll.filter {
                      val lower = it.relativePath.lowercase()
                      lower.startsWith("downloads/") || lower.startsWith("download/") || lower == "downloads" || lower == "download"
                    }
                  FileCategory.APKS -> cachedAll.filter { it.kind == FileKind.APK }
                  FileCategory.ARCHIVES -> cachedAll.filter { it.kind == FileKind.ARCHIVE }
                }
              } else {
                withContext(Dispatchers.IO) { repository.getFilesForCategory(state.activeCategoryFilter) }
              }
            } else {
              withContext(Dispatchers.IO) { repository.listDirectory(state.currentFolderRel) }
            }
          val sorted = sortItems(rawItems, state.sortBy, state.ascending)
          val allFilesForChronos =
            if (state.activeCategoryFilter != null) {
              rawItems
            } else {
              cachedAll ?: withContext(Dispatchers.IO) { repository.listAllFilesRecursive() }
            }
          val folders =
            if (forceFolderRescan || cachedFoldersSnapshot.isEmpty()) {
              withContext(Dispatchers.IO) { repository.listAllFoldersRecursive() }
            } else {
              cachedFoldersSnapshot
            }
          val chronosGrouped = repository.groupIntoChronosBuckets(allFilesForChronos)
          val dateSource =
            if (state.viewMode == FilesViewMode.CHRONOS) allFilesForChronos
            else sorted
          val dateSections = repository.groupIntoDateSections(dateSource)
          ExplorerComputationResult(
            items = sorted,
            allFilesForChronos = allFilesForChronos,
            allFolders = folders,
            chronosGrouped = chronosGrouped,
            dateSections = dateSections,
          )
        }
      cachedFolders = result.allFolders
      _explorer.update {
        it.copy(
          items = result.items,
          allFilesForChronos = result.allFilesForChronos,
          allFolders = result.allFolders,
          chronosGrouped = result.chronosGrouped,
          dateSections = result.dateSections,
        )
      }
    }
  }

  private data class RefreshBundle(
    val files: List<KronoFileItem>,
    val stats: StorageStats,
    val folders: List<KronoFileItem>,
    val tracks: List<AudioTrackItem>,
  )

  private data class ExplorerComputationResult(
    val items: List<KronoFileItem>,
    val allFilesForChronos: List<KronoFileItem>,
    val allFolders: List<KronoFileItem>,
    val chronosGrouped: List<Pair<ChronosBucket, List<KronoFileItem>>>,
    val dateSections: List<DateFileSection>,
  )

  private fun sortItems(items: List<KronoFileItem>, sortBy: SortBy, ascending: Boolean): List<KronoFileItem> {
    val comparator =
      when (sortBy) {
        SortBy.NAME -> compareBy<KronoFileItem> { !it.isDirectory }.thenBy { it.name.lowercase() }
        SortBy.SIZE -> compareBy<KronoFileItem> { !it.isDirectory }.thenBy { it.sizeBytes }
        SortBy.DATE -> compareBy<KronoFileItem> { !it.isDirectory }.thenBy { it.lastModifiedMs }
        SortBy.TYPE -> compareBy<KronoFileItem> { !it.isDirectory }.thenBy { it.extension }
      }
    val base = items.sortedWith(comparator)
    return if (ascending) base
    else {
      val folders = base.filter { it.isDirectory }
      val files = base.filter { !it.isDirectory }.reversed()
      folders + files
    }
  }

  // File Actions
  fun createFolder(name: String, parentRel: String = _explorer.value.currentFolderRel) {
    viewModelScope.launch {
      repository.createFolder(parentRel, name)
        .onSuccess {
          postMessage("Folder '${it.name}' created")
          cachedFolders = emptyList()
          refreshAll()
        }
        .onFailure { postMessage(it.message ?: "Failed to create folder") }
    }
  }

  fun renameFile(item: KronoFileItem, newName: String) {
    viewModelScope.launch {
      repository.renameFile(item, newName)
        .onSuccess {
          repository.logChronoMemory(it, "Renamed from ${item.name}")
          postMessage("Renamed to ${it.name}")
          cachedFolders = emptyList()
          refreshAll()
        }
        .onFailure { err ->
          if (err is RenameNeedsConsentException) {
            _pendingRenameConsent.tryEmit(
              PendingMediaRename(err.intentSender, err.fileItem, err.newName)
            )
          } else {
            postMessage(err.message ?: "Rename failed")
          }
        }
    }
  }

  fun retryPendingRename(pending: PendingMediaRename) {
    renameFile(pending.item, pending.newName)
  }

  fun moveFile(item: KronoFileItem, targetFolderRel: String) {
    viewModelScope.launch {
      repository.moveFile(item, targetFolderRel)
        .onSuccess {
          repository.logChronoMemory(it, "Moved")
          postMessage("Moved ${it.name}")
          cachedFolders = emptyList()
          refreshAll()
        }
        .onFailure { postMessage(it.message ?: "Move failed") }
    }
  }

  fun copyFile(item: KronoFileItem, targetFolderRel: String) {
    viewModelScope.launch {
      repository.copyFile(item, targetFolderRel)
        .onSuccess {
          repository.logChronoMemory(it, "Copied")
          postMessage("Copied ${it.name}")
          cachedFolders = emptyList()
          refreshAll()
        }
        .onFailure { postMessage(it.message ?: "Copy failed") }
    }
  }

  fun deleteFiles(paths: List<String>) {
    viewModelScope.launch {
      val count = repository.deleteFiles(paths)
      paths.forEach { runCatching { database.pinnedDao().unpinItem(it) } }
      _explorer.update { it.copy(selectMode = false, selectedPaths = emptySet()) }
      postMessage("Deleted $count item(s)")
      cachedFolders = emptyList()
      refreshAll(runCleanupAfter = true)
    }
  }

  fun moveToTrash(items: List<KronoFileItem>) {
    if (items.isEmpty()) return
    viewModelScope.launch {
      val count = repository.moveToTrash(items)
      _explorer.update { it.copy(selectMode = false, selectedPaths = emptySet()) }
      if (count > 0) {
        items.take(5).forEach { repository.logChronoMemory(it, "Moved to Trash") }
        postMessage("Moved $count item(s) to Trash")
        cachedFolders = emptyList()
        refreshAll(runCleanupAfter = true)
      } else {
        postMessage("Unable to move selected item(s) to Trash")
      }
    }
  }

  fun restoreTrashItem(item: TrashItemEntity) {
    restoreTrashItems(listOf(item))
  }

  fun restoreTrashItems(items: List<TrashItemEntity>) {
    if (items.isEmpty()) return
    viewModelScope.launch {
      var restoredCount = 0
      var lastError: String? = null
      for (item in items) {
        repository.restoreTrashItem(item)
          .onSuccess {
            restoredCount++
            repository.logChronoMemory(it, "Restored")
          }
          .onFailure { lastError = it.message }
      }
      if (restoredCount > 0) {
        postMessage(
          if (restoredCount == 1) "Restored ${items.first().fileName}"
          else "Restored $restoredCount item(s) from Trash"
        )
        cachedFolders = emptyList()
        refreshAll()
      } else {
        postMessage(lastError ?: "Restore failed")
      }
    }
  }

  fun deleteTrashPermanently(item: TrashItemEntity) {
    deleteTrashItemsPermanently(listOf(item))
  }

  fun deleteTrashItemsPermanently(items: List<TrashItemEntity>) {
    if (items.isEmpty()) return
    viewModelScope.launch {
      items.forEach { repository.deleteTrashPermanently(it) }
      postMessage(
        if (items.size == 1) "Permanently deleted ${items.first().fileName}"
        else "Permanently deleted ${items.size} item(s)"
      )
    }
  }

  fun emptyTrash() {
    viewModelScope.launch {
      val count = repository.emptyTrash()
      postMessage("Emptied Trash ($count item(s) permanently deleted)")
    }
  }

  fun togglePinItem(item: KronoFileItem) {
    viewModelScope.launch {
      val dao = database.pinnedDao()
      if (dao.isPinned(item.absolutePath)) {
        dao.unpinItem(item.absolutePath)
        postMessage("Unpinned ${item.name}")
      } else {
        dao.pinItem(
          PinnedItemEntity(
            absolutePath = item.absolutePath,
            name = item.name,
            relativePath = item.relativePath,
            isDirectory = item.isDirectory,
            extension = item.extension,
            sizeBytes = item.sizeBytes,
            lastModifiedMs = item.lastModifiedMs,
            contentUri = item.contentUri,
          )
        )
        postMessage("Pinned ${item.name} to Quick Access")
      }
    }
  }

  fun togglePinPlaylist(playlist: PlaylistEntity, trackCount: Int) {
    val pinPath = "playlist://${playlist.id}"
    viewModelScope.launch {
      val dao = database.pinnedDao()
      if (dao.isPinned(pinPath)) {
        dao.unpinItem(pinPath)
        postMessage("Unpinned '${playlist.name}' from Quick Access")
      } else {
        dao.pinItem(
          PinnedItemEntity(
            absolutePath = pinPath,
            name = playlist.name,
            relativePath = playlist.id.toString(),
            isDirectory = false,
            extension = "playlist",
            sizeBytes = trackCount.toLong().coerceAtLeast(0L),
            lastModifiedMs = System.currentTimeMillis(),
            contentUri = null,
          )
        )
        postMessage("Pinned '${playlist.name}' to Quick Access")
      }
    }
  }

  fun unpinByPath(absolutePath: String) {
    viewModelScope.launch {
      database.pinnedDao().unpinItem(absolutePath)
      postMessage("Unpinned from Quick Access")
    }
  }

  fun compressItems(items: List<KronoFileItem>, zipName: String) {
    viewModelScope.launch {
      val folder = _explorer.value.currentFolderRel.ifBlank { "Archives" }
      repository.compressToZip(items, zipName, folder)
        .onSuccess {
          repository.logChronoMemory(it, "Zipped ${items.size} item(s)")
          _explorer.update { state -> state.copy(selectMode = false, selectedPaths = emptySet()) }
          postMessage("Compressed to ${it.name}")
          refreshAll()
        }
        .onFailure { postMessage(it.message ?: "Compression failed") }
    }
  }

  fun extractArchive(item: KronoFileItem) {
    viewModelScope.launch {
      repository.extractArchive(item)
        .onSuccess {
          repository.logChronoMemory(item, "Extracted")
          postMessage("Extracted into ${it.name}/")
          refreshAll()
        }
        .onFailure { postMessage(it.message ?: "Extract failed") }
    }
  }

  fun importDeviceUri(uri: Uri, targetFolder: String? = null) {
    viewModelScope.launch {
      repository.importUriToStorage(uri, targetFolder)
        .onSuccess { imported ->
          val currentNotifPrefs = prefs.notificationPrefs.first()
          if (currentNotifPrefs.activityEnabled) {
            database.notificationDao().insertNotificationAndTrim(
              NotificationEntity(
                title = "File Imported Offline",
                message = "${imported.name} added to ${imported.parentRelativePath.ifBlank { "Storage" }}",
                category = NotificationCategory.ACTIVITY,
                severity = NotificationSeverity.CYAN_INFO,
                actionLabel = "Dismiss",
                actionRoute = null,
              )
            )
          }
          postMessage("Imported ${imported.name}")
          refreshAll(runCleanupAfter = true)
        }
        .onFailure { postMessage(it.message ?: "Import failed") }
    }
  }

  // Search Actions (100% offline deterministic)
  fun updateSearchQuery(query: String) {
    _search.update { it.copy(query = query) }
  }

  fun commitSearchToHistory(query: String) {
    val clean = query.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch {
      database.searchHistoryDao().upsertAndTrim(SearchHistoryEntity(clean))
    }
  }

  fun clearSearchHistory() {
    viewModelScope.launch { database.searchHistoryDao().clearHistory() }
  }

  fun setSearchTypeFilter(filter: SearchTypeFilter) {
    _search.update { it.copy(typeFilter = filter) }
  }

  fun setSearchSizeFilter(filter: SearchSizeFilter) {
    _search.update { it.copy(sizeFilter = filter) }
  }

  fun setSearchDateFilter(filter: SearchDateFilter) {
    _search.update { it.copy(dateFilter = filter) }
  }

  fun setSearchScope(scope: SearchScope, folderRel: String = _explorer.value.currentFolderRel) {
    _search.update { it.copy(scope = scope, scopeFolderRel = folderRel) }
  }

  fun setSearchSpecialFilter(filter: SearchSpecialFilter) {
    _search.update { it.copy(specialFilter = filter) }
  }

  // Safe Vault Actions
  fun lockFileToVault(item: KronoFileItem) {
    lockFilesToVault(listOf(item))
  }

  fun lockFilesToVault(items: List<KronoFileItem>) {
    val validFiles = items.filter { !it.isDirectory }
    if (validFiles.isEmpty()) return
    viewModelScope.launch {
      var lockedCount = 0
      var lastError: String? = null
      for (item in validFiles) {
        repository.lockFileToVault(item)
          .onSuccess {
            lockedCount++
            repository.logChronoMemory(item, "Locked in Vault")
            runCatching {
              database.pinnedDao().unpinItem(item.absolutePath)
              database.safeDropDao().removeByPath(item.absolutePath)
              database.intentQueueDao().deleteByFilePath(item.absolutePath)
              database.fileTagNoteDao().deleteByPath(item.absolutePath)
            }
          }
          .onFailure { lastError = it.message }
      }
      _explorer.update { state -> state.copy(selectMode = false, selectedPaths = emptySet()) }
      if (lockedCount > 0) {
        postMessage(
          if (lockedCount == 1) "${validFiles.first().name} encrypted & locked in Safe Vault"
          else "$lockedCount file(s) encrypted & locked in Safe Vault"
        )
        refreshAll()
      } else {
        postMessage(lastError ?: "Unable to lock file(s)")
      }
    }
  }

  suspend fun decryptVaultItemForPreview(item: VaultItemEntity): File? {
    return repository.decryptVaultItemToTemp(item)
  }

  fun unlockVaultItem(item: VaultItemEntity) {
    unlockVaultItems(listOf(item))
  }

  fun unlockVaultItems(items: List<VaultItemEntity>) {
    if (items.isEmpty()) return
    viewModelScope.launch {
      var restoredCount = 0
      var lastError: String? = null
      for (item in items) {
        repository.unlockVaultItemToStorage(item)
          .onSuccess { restoredCount++ }
          .onFailure { lastError = it.message }
      }
      if (restoredCount > 0) {
        postMessage(
          if (restoredCount == 1) "Decrypted & restored ${items.first().fileName} to storage"
          else "Decrypted & restored $restoredCount file(s) to storage"
        )
        refreshAll()
      } else {
        postMessage(lastError ?: "Restore failed")
      }
    }
  }

  fun deleteVaultItem(item: VaultItemEntity) {
    deleteVaultItems(listOf(item))
  }

  fun deleteVaultItems(items: List<VaultItemEntity>) {
    if (items.isEmpty()) return
    viewModelScope.launch {
      items.forEach { repository.deleteVaultItem(it) }
      postMessage(
        if (items.size == 1) "Removed ${items.first().fileName} from Safe Vault"
        else "Removed ${items.size} file(s) from Safe Vault"
      )
    }
  }

  fun onPinDigitPressed(digit: Char) {
    val state = _vault.value
    val current = state.pinInput
    if (current.length >= 4) return
    val next = current + digit
    _vault.update { it.copy(pinInput = next, biometricState = BiometricVisualState.IDLE_SCANNING) }
    if (next.length == 4) {
      viewModelScope.launch {
        val expectedHash = prefs.vaultPinHash.first()
        if (expectedHash.isNullOrBlank()) {
          // Two-step first-time PIN setup
          val firstEntry = _vault.value.pinSetupFirstEntry
          if (firstEntry == null) {
            _vault.update {
              it.copy(
                pinSetupFirstEntry = next,
                pinInput = "",
                biometricState = BiometricVisualState.IDLE_SCANNING,
                statusMessage = "Confirm your 4-digit Vault PIN",
              )
            }
          } else if (firstEntry == next) {
            prefs.setVaultPin(next)
            _vault.update {
              it.copy(
                pinSetupFirstEntry = null,
                hasPinConfigured = true,
              )
            }
            onBiometricSucceeded("PIN Created — Vault Unlocked")
          } else {
            _vault.update {
              it.copy(
                pinSetupFirstEntry = null,
                pinInput = "",
                biometricState = BiometricVisualState.FAILURE,
                statusMessage = "PINs did not match — Create a 4-digit PIN",
              )
            }
          }
        } else {
          val pinSalt = prefs.vaultPinSalt.first()
          if (KronoCrypto.verifyPin(next, pinSalt, expectedHash)) {
            onBiometricSucceeded("PIN Verified — Vault Unlocked")
          } else {
            val attempts = _vault.value.failedAttempts + 1
            val shouldExit = exitOnAuthFail.value && attempts >= 3
            onBiometricFailed(
              msg = if (shouldExit) "Max failed PIN attempts — Closing app" else "Incorrect PIN ($attempts/3)",
              failedAttempts = attempts,
              requestExit = shouldExit,
            )
          }
        }
      }
    }
  }

  fun onPinBackspace() {
    _vault.update { it.copy(pinInput = it.pinInput.dropLast(1)) }
  }

  fun onBiometricSucceeded(msg: String = "Side sensor verified — Vault Unlocked") {
    vaultAutoLockJob?.cancel()
    vaultAutoLockJob = null
    vaultBackgroundedAtMs = null
    _vault.update {
      it.copy(
        biometricState = BiometricVisualState.SUCCESS,
        statusMessage = msg,
        pinInput = "",
        pinSetupFirstEntry = null,
        isUnlocked = true,
        failedAttempts = 0,
        exitRequestedOnAuthFail = false,
      )
    }
  }

  fun onBiometricFailed(
    msg: String = "Fingerprint not recognized",
    failedAttempts: Int = _vault.value.failedAttempts,
    requestExit: Boolean = false,
  ) {
    _vault.update {
      it.copy(
        biometricState = BiometricVisualState.FAILURE,
        statusMessage = msg,
        pinInput = "",
        isUnlocked = false,
        failedAttempts = failedAttempts,
        exitRequestedOnAuthFail = requestExit,
      )
    }
  }

  fun consumeExitOnAuthFail() {
    _vault.update { it.copy(exitRequestedOnAuthFail = false) }
  }

  fun resetBiometricVisual(customMessage: String? = null) {
    _vault.update { state ->
      val fallbackMsg =
        when {
          customMessage != null -> customMessage
          !state.hasPinConfigured && state.pinSetupFirstEntry == null -> "Create a 4-digit PIN to secure Safe Vault"
          !state.hasPinConfigured && state.pinSetupFirstEntry != null -> "Confirm your 4-digit Vault PIN"
          else -> "Touch side fingerprint sensor or enter PIN"
        }
      state.copy(
        biometricState = BiometricVisualState.IDLE_SCANNING,
        statusMessage = fallbackMsg,
        pinInput = "",
        exitRequestedOnAuthFail = false,
      )
    }
  }

  fun cleanupVaultPreviewCache() {
    KronoCrypto.clearTempPreviewCache(getApplication())
  }

  fun lockVaultImmediately() {
    vaultAutoLockJob?.cancel()
    vaultAutoLockJob = null
    vaultBackgroundedAtMs = null
    cleanupVaultPreviewCache()
    _vault.update { state ->
      state.copy(
        isUnlocked = false,
        biometricState = BiometricVisualState.IDLE_SCANNING,
        statusMessage =
          if (state.hasPinConfigured) "Vault locked securely"
          else "Create a 4-digit PIN to secure Safe Vault",
        pinInput = "",
        pinSetupFirstEntry = null,
        failedAttempts = 0,
        exitRequestedOnAuthFail = false,
      )
    }
  }

  fun setVaultAutoLockDelay(delayOption: VaultAutoLockDelay) {
    _pendingAutoLockOverride.value = delayOption
    viewModelScope.launch {
      prefs.setVaultAutoLockDelay(delayOption)
      if (_pendingAutoLockOverride.value == delayOption) {
        _pendingAutoLockOverride.value = null
      }
      postMessage("Vault auto-lock set to ${delayOption.label}")
    }
  }

  fun onVaultOrAppBackgrounded() {
    if (!_vault.value.isUnlocked) return
    val delayMs = (_pendingAutoLockOverride.value ?: vaultAutoLockDelay.value).delayMs
    if (delayMs <= 0L) {
      lockVaultImmediately()
      return
    }
    vaultBackgroundedAtMs = System.currentTimeMillis()
    vaultAutoLockJob?.cancel()
    vaultAutoLockJob =
      viewModelScope.launch {
        delay(delayMs)
        if (_vault.value.isUnlocked) {
          lockVaultImmediately()
        }
      }
  }

  fun onVaultOrAppResumed() {
    val bgAt = vaultBackgroundedAtMs ?: return
    val delayMs = (_pendingAutoLockOverride.value ?: vaultAutoLockDelay.value).delayMs
    if (!_vault.value.isUnlocked) {
      vaultBackgroundedAtMs = null
      vaultAutoLockJob?.cancel()
      return
    }
    val elapsed = System.currentTimeMillis() - bgAt
    if (elapsed >= delayMs) {
      lockVaultImmediately()
    } else {
      vaultAutoLockJob?.cancel()
      vaultAutoLockJob = null
      vaultBackgroundedAtMs = null
    }
  }

  fun updateVaultPin(newPin: String) {
    if (newPin.length == 4 && newPin.all { it.isDigit() }) {
      viewModelScope.launch {
        prefs.setVaultPin(newPin)
        postMessage("Safe Vault PIN updated")
      }
    } else {
      postMessage("Vault PIN must be exactly 4 digits")
    }
  }

  fun setExitOnAuthFail(enabled: Boolean) {
    viewModelScope.launch { prefs.setExitOnAuthFail(enabled) }
  }

  // Smart Cleanup Actions (Manual-Only Deletion)
  fun runCleanupScan(preScannedFiles: List<KronoFileItem>? = null) {
    cleanupJob?.cancel()
    cleanupJob = viewModelScope.launch {
      _cleanup.update { it.copy(isScanning = true) }
      val snapshot = preScannedFiles ?: repository.listAllFilesRecursive()
      val dups = repository.findDuplicateGroups(snapshot)
      val large = repository.findLargeFiles(_cleanup.value.sizeFilter.minBytes, snapshot)
      _cleanup.update {
        it.copy(
          isScanning = false,
          duplicateGroups = dups,
          largeFiles = large,
        )
      }
      val currentNotifPrefs = prefs.notificationPrefs.first()
      if (currentNotifPrefs.duplicatesEnabled && dups.isNotEmpty() && !postedDuplicateAlertThisSession) {
        postedDuplicateAlertThisSession = true
        val totalWaste = dups.sumOf { it.fileSize * (it.files.size - 1).coerceAtLeast(0) }
        val msg = "Reclaim ${FormatUtils.formatBytes(totalWaste)} manually in Smart Cleanup."
        if (currentNotifPrefs.headsUpPushEnabled) {
          KronoNotificationHelper.postHeadsUpAlert(
            context = getApplication(),
            notificationId = 1002,
            title = "KronoFiles: ${dups.size} Duplicate Group(s) Found",
            message = msg,
            targetRoute = KronoNotificationHelper.ROUTE_CLEANUP_DUPLICATES,
          )
        }
      }
    }
  }

  fun setCleanupSizeFilter(filter: CleanupSizeFilter) {
    _cleanup.update { it.copy(sizeFilter = filter) }
    viewModelScope.launch {
      val cached = _allFiles.value.takeIf { it.isNotEmpty() }
      val large = repository.findLargeFiles(filter.minBytes, cached)
      _cleanup.update { it.copy(largeFiles = large) }
    }
  }

  fun toggleCleanupSelection(path: String) {
    _cleanup.update {
      val next =
        if (path in it.selectedForDeletion) it.selectedForDeletion - path
        else it.selectedForDeletion + path
      it.copy(selectedForDeletion = next)
    }
  }

  fun setKeepCopyForGroup(groupHash: String, keepPath: String) {
    _cleanup.update { state ->
      val nextOverrides = state.keptOverridePaths + (groupHash to keepPath)
      val nextSelection = state.selectedForDeletion - keepPath
      state.copy(keptOverridePaths = nextOverrides, selectedForDeletion = nextSelection)
    }
  }

  fun selectAllCleanupForTab(tabIndex: Int) {
    _cleanup.update { state ->
      val tabPaths =
        if (tabIndex == 0) {
          state.duplicateGroups.flatMap { group ->
            val keep = state.keptOverridePaths[group.hash] ?: group.keepFilePath
            group.files.filter { it.absolutePath != keep }.map { it.absolutePath }
          }
        } else {
          state.largeFiles.map { it.absolutePath }
        }
      state.copy(selectedForDeletion = state.selectedForDeletion + tabPaths)
    }
  }

  fun deselectAllCleanup() {
    _cleanup.update { it.copy(selectedForDeletion = emptySet()) }
  }

  fun deleteSelectedCleanupFiles() {
    val paths = _cleanup.value.selectedForDeletion.toList()
    if (paths.isEmpty()) return
    viewModelScope.launch {
      val deleted = repository.deleteFiles(paths)
      _cleanup.update { it.copy(selectedForDeletion = emptySet()) }
      cachedFolders = emptyList()
      postMessage("Freed storage by removing $deleted selected file(s)")
      refreshAll(runCleanupAfter = true)
    }
  }

  // Notifications Actions
  fun markAllNotificationsRead() {
    viewModelScope.launch { database.notificationDao().markAllRead() }
  }

  fun dismissNotification(id: Long) {
    viewModelScope.launch { database.notificationDao().dismissNotification(id) }
  }

  fun clearAllNotifications() {
    viewModelScope.launch { database.notificationDao().clearAll() }
  }

  fun logInactivityAlert(sourceName: String) {
    viewModelScope.launch {
      val currentNotifPrefs = prefs.notificationPrefs.first()
      if (!currentNotifPrefs.inactivityEnabled) return@launch
      val msg = "Playback paused during $sourceName after 30 minutes of no user interaction."
      database.notificationDao().insertNotificationAndTrim(
        NotificationEntity(
          title = "30-Min Playback Inactivity Alert",
          message = msg,
          category = NotificationCategory.ACTIVITY,
          severity = NotificationSeverity.VIOLET_SYSTEM,
          actionLabel = "Dismiss",
          actionRoute = null,
        )
      )
      if (currentNotifPrefs.headsUpPushEnabled) {
        KronoNotificationHelper.postHeadsUpAlert(
          context = getApplication(),
          notificationId = 1003,
          title = "30-Min Playback Inactivity Alert",
          message = msg,
          targetRoute = KronoNotificationHelper.ROUTE_NOTIFICATIONS,
        )
      }
    }
  }

  fun setNotifLowStorage(enabled: Boolean) {
    viewModelScope.launch {
      prefs.setNotifLowStorage(enabled)
      val cur = prefs.notificationPrefs.first()
      KronoStorageMonitorJobService.syncSchedule(
        getApplication(),
        cur.backgroundMonitorEnabled && enabled,
      )
    }
  }

  fun setNotifDuplicates(enabled: Boolean) {
    viewModelScope.launch { prefs.setNotifDuplicates(enabled) }
  }

  fun setNotifInactivity(enabled: Boolean) {
    viewModelScope.launch { prefs.setNotifInactivity(enabled) }
  }

  fun setNotifActivity(enabled: Boolean) {
    viewModelScope.launch { prefs.setNotifActivity(enabled) }
  }

  fun setNotifHeadsUpPush(enabled: Boolean) {
    viewModelScope.launch { prefs.setNotifHeadsUpPush(enabled) }
  }

  fun setNotifBackgroundMonitor(enabled: Boolean) {
    viewModelScope.launch {
      prefs.setNotifBackgroundMonitor(enabled)
      val cur = prefs.notificationPrefs.first()
      KronoStorageMonitorJobService.syncSchedule(
        getApplication(),
        enabled && cur.lowStorageEnabled,
      )
    }
  }

  fun sendTestNotificationAlert() {
    viewModelScope.launch {
      val cur = prefs.notificationPrefs.first()
      val msg = "Notification channel and deep-link routing are active on this device."
      database.notificationDao().insertNotificationAndTrim(
        NotificationEntity(
          title = "Test Alert Verified",
          message = msg,
          category = NotificationCategory.ACTIVITY,
          severity = NotificationSeverity.CYAN_INFO,
          actionLabel = "Dismiss",
          actionRoute = null,
        )
      )
      if (cur.headsUpPushEnabled && KronoNotificationHelper.hasNotificationPermission(getApplication())) {
        KronoNotificationHelper.postHeadsUpAlert(
          context = getApplication(),
          notificationId = 1004,
          title = "KronoFiles: Test Alert",
          message = msg,
          targetRoute = KronoNotificationHelper.ROUTE_NOTIFICATIONS,
        )
        postMessage("Test alert pushed to status bar")
      } else if (!KronoNotificationHelper.hasNotificationPermission(getApplication())) {
        postMessage("In-app alert added (enable OS Notifications permission for push banners)")
      } else {
        postMessage("In-app alert added (OS heads-up push toggle is off)")
      }
    }
  }

  // Playlist & Audio Favorites Actions
  fun createPlaylist(name: String, initialTracks: List<AudioTrackItem>) {
    val clean = name.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch {
      val playlistId = database.playlistDao().insertPlaylist(PlaylistEntity(name = clean))
      initialTracks.forEachIndexed { index, track ->
        database.playlistDao().insertTrack(
          PlaylistTrackEntity(
            playlistId = playlistId,
            filePath = track.path,
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = track.durationMs,
            sortOrder = index,
          )
        )
      }
      postMessage("Playlist '$clean' created")
    }
  }

  fun addTrackToPlaylist(playlistId: Long, track: AudioTrackItem) {
    viewModelScope.launch {
      val maxOrder = database.playlistDao().getMaxOrderForPlaylist(playlistId)
      database.playlistDao().insertTrack(
        PlaylistTrackEntity(
          playlistId = playlistId,
          filePath = track.path,
          title = track.title,
          artist = track.artist,
          album = track.album,
          durationMs = track.durationMs,
          sortOrder = maxOrder + 1,
        )
      )
      postMessage("Added '${track.title}' to playlist")
    }
  }

  fun movePlaylistTrack(tracks: List<PlaylistTrackEntity>, fromIndex: Int, toIndex: Int) {
    if (fromIndex == toIndex || fromIndex !in tracks.indices || toIndex !in tracks.indices) return
    val mutable = tracks.toMutableList()
    val item = mutable.removeAt(fromIndex)
    mutable.add(toIndex, item)
    val reindexed = mutable.mapIndexed { idx, track -> track.copy(sortOrder = idx) }
    viewModelScope.launch {
      database.playlistDao().updateTracks(reindexed)
    }
  }

  fun reorderPlaylistTracksDirect(reordered: List<PlaylistTrackEntity>) {
    if (reordered.isEmpty()) return
    val reindexed = reordered.mapIndexed { idx, track -> track.copy(sortOrder = idx) }
    viewModelScope.launch {
      database.playlistDao().updateTracks(reindexed)
    }
  }

  fun removeTrackFromPlaylist(trackId: Long) {
    viewModelScope.launch { database.playlistDao().removeTrackFromPlaylist(trackId) }
  }

  fun deletePlaylist(playlistId: Long) {
    viewModelScope.launch {
      database.playlistDao().deletePlaylistAndTracks(playlistId)
      runCatching { database.pinnedDao().unpinItem("playlist://$playlistId") }
      postMessage("Playlist deleted")
    }
  }

  fun toggleFavoriteTrack(path: String) {
    viewModelScope.launch {
      val dao = database.favoriteTrackDao()
      if (dao.isFavorite(path)) dao.removeFavorite(path)
      else dao.addFavorite(FavoriteTrackEntity(path))
    }
  }

  fun updateUserName(name: String) {
    viewModelScope.launch { prefs.setUserName(name) }
  }

  fun hasNetworkForDrive(): Boolean = driveSyncRepository.hasNetworkConnection()

  fun connectGoogleDriveWithToken(accessToken: String) {
    viewModelScope.launch {
      _driveSyncProgress.value = true to "Linking Google Drive..."
      driveSyncRepository.fetchDriveAccountInfo(accessToken)
        .onSuccess { info ->
          prefs.setDriveConnection(connected = true, email = info.email)
          _driveSyncProgress.value = false to null
          postMessage("Google Drive connected (${info.email})")
        }
        .onFailure { err ->
          _driveSyncProgress.value = false to null
          postMessage(err.message ?: "Unable to connect Google Drive")
        }
    }
  }

  fun syncNewFilesToDrive(accessToken: String) {
    if (_driveSyncProgress.value.first) return
    viewModelScope.launch {
      _driveSyncProgress.value = true to "Scanning for new & modified files..."
      val emailFallback = prefs.driveAccountEmail.first()
      if (emailFallback.isNullOrBlank()) {
        driveSyncRepository.fetchDriveAccountInfo(accessToken).onSuccess { info ->
          prefs.setDriveConnection(connected = true, email = info.email)
        }
      } else {
        prefs.setDriveConnection(connected = true, email = emailFallback)
      }

      val filesToInspect = repository.listAllFilesRecursive()
      driveSyncRepository.syncIncremental(
        accessToken = accessToken,
        candidateFiles = filesToInspect,
        onProgress = { processed, total, name ->
          _driveSyncProgress.value = true to "Syncing $processed/$total: $name"
        },
      )
        .onSuccess { result ->
          val now = System.currentTimeMillis()
          prefs.setLastDriveSyncMs(now)
          _driveSyncProgress.value = false to null
          val summary =
            buildString {
              append("Drive Sync complete: ${result.uploadedCount} uploaded")
              if (result.skippedCount > 0) append(", ${result.skippedCount} skipped")
              if (result.failedCount > 0) append(", ${result.failedCount} failed")
            }
          val currentNotifPrefs = prefs.notificationPrefs.first()
          if (currentNotifPrefs.activityEnabled) {
            database.notificationDao().insertNotificationAndTrim(
              NotificationEntity(
                title = "Google Drive Incremental Sync",
                message = summary,
                category = NotificationCategory.ACTIVITY,
                severity = NotificationSeverity.CYAN_INFO,
                actionLabel = "Dismiss",
                actionRoute = null,
              )
            )
          }
          postMessage(summary)
        }
        .onFailure { err ->
          _driveSyncProgress.value = false to null
          postMessage(err.message ?: "Google Drive sync failed")
        }
    }
  }

  fun disconnectGoogleDrive() {
    viewModelScope.launch {
      prefs.setDriveConnection(connected = false, email = null)
      prefs.setLastDriveSyncMs(0L)
      database.syncedFileDao().clearAll()
      _driveSyncProgress.value = false to null
      postMessage("Google Drive disconnected and sync ledger cleared")
    }
  }

  // Appearance, Readability & Zero-Latency Action Sound Controls
  fun setCustomStyleEnabled(enabled: Boolean) {
    viewModelScope.launch { prefs.setCustomStyleEnabled(enabled) }
  }

  fun setFontColorPreset(preset: KronoFontColorPreset) {
    viewModelScope.launch { prefs.setFontColorPreset(preset) }
  }

  fun setFontStylePreset(preset: KronoFontStylePreset) {
    viewModelScope.launch { prefs.setFontStylePreset(preset) }
  }

  fun setBoldWeightBoost(enabled: Boolean) {
    viewModelScope.launch { prefs.setBoldWeightBoost(enabled) }
  }

  fun setLetterSpacing(spacing: KronoLetterSpacing) {
    viewModelScope.launch { prefs.setLetterSpacing(spacing) }
  }

  fun setOpticalTextCrispness(enabled: Boolean) {
    viewModelScope.launch { prefs.setOpticalTextCrispness(enabled) }
  }

  fun setActionSoundsEnabled(enabled: Boolean) {
    KronoSoundEngine.enabled = enabled
    viewModelScope.launch { prefs.setActionSoundsEnabled(enabled) }
  }

  fun setChronoMoodMode(mode: ChronoMoodMode) {
    viewModelScope.launch { prefs.setChronoMoodMode(mode) }
  }

  fun setContextFocus(focus: ChronoContextFocus) {
    if (_activeContextFocus.value != focus) {
      _activeContextFocus.value = focus
    }
  }

  fun resetAppearanceDefaults() {
    KronoSoundEngine.enabled = true
    viewModelScope.launch {
      prefs.resetAppearanceDefaults()
      postMessage("Restored default Clay typography & sound settings")
    }
  }

  // Unique Capability Actions: Glance, Chrono-Context Memory, Safe Drop Tray, Intent Queue & Timeline Bookmarks
  fun loadGlanceMetadata(item: KronoFileItem) {
    _glanceMetadata.value = null
    viewModelScope.launch {
      _glanceMetadata.value = repository.extractGlanceMetadata(item)
    }
  }

  fun observeMemoriesForFile(path: String): Flow<List<ChronoMemoryEntity>> =
    database.chronoMemoryDao().observeMemoriesForFile(path)

  fun recordFileOpened(item: KronoFileItem) {
    viewModelScope.launch {
      repository.logChronoMemory(item, "Opened")
    }
  }

  fun clearChronoMemory() {
    viewModelScope.launch {
      database.chronoMemoryDao().clearAll()
      postMessage("Chrono-Context Memory cleared")
    }
  }

  fun stageToSafeDrop(items: List<KronoFileItem>) {
    val valid = items.filter { !it.isDirectory }
    if (valid.isEmpty()) {
      postMessage("Select files to stage in Safe Drop Tray")
      return
    }
    viewModelScope.launch {
      val entities =
        valid.map { item ->
          SafeDropEntity(
            filePath = item.absolutePath,
            fileName = item.name,
            relativePath = item.relativePath,
            parentRelativePath = item.parentRelativePath,
            isDirectory = item.isDirectory,
            sizeBytes = item.sizeBytes,
            lastModifiedMs = item.lastModifiedMs,
            extension = item.extension,
            kindName = item.kind.name,
            contentUri = item.contentUri,
          )
        }
      database.safeDropDao().upsertAllSafeDrop(entities)
      valid.take(3).forEach { repository.logChronoMemory(it, "Staged to Safe Drop") }
      postMessage(
        if (valid.size == 1) "Staged ${valid.first().name} in Safe Drop Tray"
        else "Staged ${valid.size} file(s) in Safe Drop Tray"
      )
    }
  }

  fun unstageSafeDrop(filePath: String) {
    viewModelScope.launch {
      database.safeDropDao().removeByPath(filePath)
    }
  }

  fun clearSafeDrop() {
    viewModelScope.launch {
      database.safeDropDao().clearAll()
      postMessage("Safe Drop Tray cleared")
    }
  }

  fun safeDropEntitiesToKronoItems(entities: List<SafeDropEntity>): List<KronoFileItem> {
    val allByPath = _allFiles.value.associateBy { it.absolutePath }
    return entities.map { entity ->
      allByPath[entity.filePath]
        ?: KronoFileItem(
          id = entity.filePath,
          name = entity.fileName,
          absolutePath = entity.filePath,
          relativePath = entity.relativePath,
          parentRelativePath = entity.parentRelativePath,
          isDirectory = entity.isDirectory,
          sizeBytes = entity.sizeBytes,
          lastModifiedMs = entity.lastModifiedMs,
          extension = entity.extension,
          kind = runCatching { FileKind.valueOf(entity.kindName) }.getOrDefault(FileKind.OTHER),
          contentUri = entity.contentUri,
        )
    }
  }

  fun compressSafeDropToZip(items: List<SafeDropEntity>, zipName: String) {
    if (items.isEmpty()) return
    val kronoItems = safeDropEntitiesToKronoItems(items)
    viewModelScope.launch {
      val folder = _explorer.value.currentFolderRel.ifBlank { "Archives" }
      repository.compressToZip(kronoItems, zipName, folder)
        .onSuccess { zip ->
          repository.logChronoMemory(zip, "Zipped from Safe Drop")
          items.forEach { database.safeDropDao().removeByPath(it.filePath) }
          postMessage("Created ${zip.name} from Safe Drop")
          refreshAll()
        }
        .onFailure { postMessage(it.message ?: "Safe Drop ZIP failed") }
    }
  }

  fun moveSafeDropToFolder(items: List<SafeDropEntity>, targetFolderRel: String) {
    if (items.isEmpty()) return
    val kronoItems = safeDropEntitiesToKronoItems(items)
    viewModelScope.launch {
      var moved = 0
      kronoItems.forEach { item ->
        repository.moveFile(item, targetFolderRel).onSuccess {
          moved++
          repository.logChronoMemory(it, "Moved from Safe Drop")
          database.safeDropDao().removeByPath(item.absolutePath)
        }
      }
      if (moved > 0) {
        cachedFolders = emptyList()
        refreshAll()
        postMessage("Moved $moved file(s) from Safe Drop")
      } else {
        postMessage("Unable to move Safe Drop files")
      }
    }
  }

  fun enqueueIntent(
    items: List<KronoFileItem>,
    actionType: IntentActionType,
    note: String = "",
    targetFolderPath: String = "",
  ) {
    if (items.isEmpty()) return
    viewModelScope.launch {
      items.forEach { item ->
        database.intentQueueDao().insertIntent(
          IntentQueueEntity(
            filePath = item.absolutePath,
            fileName = item.name,
            relativePath = item.relativePath,
            isDirectory = item.isDirectory,
            sizeBytes = item.sizeBytes,
            actionTypeName = actionType.name,
            note = note.trim(),
            targetFolderPath = targetFolderPath,
            contentUri = item.contentUri,
          )
        )
        repository.logChronoMemory(item, "Queued: ${actionType.label}")
      }
      postMessage(
        if (items.size == 1) "Queued ${items.first().name} for ${actionType.label}"
        else "Queued ${items.size} item(s) for ${actionType.label}"
      )
    }
  }

  fun removeIntent(id: Long) {
    viewModelScope.launch { database.intentQueueDao().deleteById(id) }
  }

  fun clearIntentQueue() {
    viewModelScope.launch {
      database.intentQueueDao().clearAll()
      postMessage("Intent Queue cleared")
    }
  }

  fun resolveKronoItemForIntent(entry: IntentQueueEntity): KronoFileItem {
    val found = _allFiles.value.firstOrNull { it.absolutePath == entry.filePath }
    if (found != null) return found
    val file = File(entry.filePath)
    return if (file.exists()) {
      repository.toFileItem(file)
    } else {
      val ext = entry.fileName.substringAfterLast('.', "").lowercase()
      KronoFileItem(
        id = entry.filePath,
        name = entry.fileName,
        absolutePath = entry.filePath,
        relativePath = entry.relativePath,
        parentRelativePath = entry.relativePath.substringBeforeLast('/', ""),
        isDirectory = entry.isDirectory,
        sizeBytes = entry.sizeBytes,
        lastModifiedMs = entry.queuedAtMs,
        extension = ext,
        kind = if (entry.isDirectory) FileKind.FOLDER else KronoStorageRepository.classifyExtension(ext),
        contentUri = entry.contentUri,
      )
    }
  }

  fun completeIntentZip(entry: IntentQueueEntity, zipName: String) {
    val item = resolveKronoItemForIntent(entry)
    viewModelScope.launch {
      val folder = _explorer.value.currentFolderRel.ifBlank { "Archives" }
      repository.compressToZip(listOf(item), zipName, folder)
        .onSuccess { zip ->
          repository.logChronoMemory(zip, "Queued ZIP complete")
          database.intentQueueDao().deleteById(entry.id)
          postMessage("Zipped ${item.name} -> ${zip.name}")
          refreshAll()
        }
        .onFailure { postMessage(it.message ?: "ZIP failed") }
    }
  }

  fun completeIntentVault(entry: IntentQueueEntity) {
    val item = resolveKronoItemForIntent(entry)
    viewModelScope.launch {
      repository.lockFileToVault(item)
        .onSuccess {
          repository.logChronoMemory(item, "Queued Vault lock")
          database.intentQueueDao().deleteById(entry.id)
          runCatching { database.fileTagNoteDao().deleteByPath(item.absolutePath) }
          postMessage("${item.name} locked in Safe Vault")
          refreshAll()
        }
        .onFailure { postMessage(it.message ?: "Vault lock failed") }
    }
  }

  fun completeIntentDelete(entry: IntentQueueEntity) {
    val item = resolveKronoItemForIntent(entry)
    viewModelScope.launch {
      val moved = repository.moveToTrash(listOf(item))
      if (moved > 0) {
        repository.logChronoMemory(item, "Queued Trash move")
        database.intentQueueDao().deleteById(entry.id)
        postMessage("Moved ${item.name} to Trash")
        cachedFolders = emptyList()
        refreshAll(runCleanupAfter = true)
      } else {
        postMessage("Unable to move ${item.name} to Trash")
      }
    }
  }

  fun observeBookmarksForMedia(mediaPath: String): Flow<List<MediaBookmarkEntity>> =
    database.mediaBookmarkDao().observeBookmarksForMedia(mediaPath)

  fun addMediaBookmark(
    mediaPath: String,
    mediaName: String,
    isVideo: Boolean,
    positionMs: Long,
    label: String,
  ) {
    val safeLabel = label.trim().ifBlank { "Moment @ ${FormatUtils.formatDuration(positionMs)}" }
    viewModelScope.launch {
      database.mediaBookmarkDao().insertBookmark(
        MediaBookmarkEntity(
          mediaPath = mediaPath,
          mediaName = mediaName,
          isVideo = isVideo,
          positionMs = positionMs.coerceAtLeast(0L),
          label = safeLabel,
        )
      )
      postMessage("Saved bookmark at ${FormatUtils.formatDuration(positionMs)}")
    }
  }

  fun deleteMediaBookmark(id: Long) {
    viewModelScope.launch {
      database.mediaBookmarkDao().deleteById(id)
    }
  }

  // Smart File Tags & Quick Sticky Notes
  fun setSearchTagFilter(tag: String?) {
    _search.update { it.copy(tagFilter = tag?.takeIf { t -> t.isNotBlank() }) }
  }

  fun saveFileTagNote(
    items: List<KronoFileItem>,
    tagLabel: String,
    stickyNote: String,
  ) {
    if (items.isEmpty()) return
    val cleanTag = tagLabel.trim()
    val cleanNote = stickyNote.trim()
    viewModelScope.launch {
      if (cleanTag.isEmpty() && cleanNote.isEmpty()) {
        items.forEach { database.fileTagNoteDao().deleteByPath(it.absolutePath) }
        postMessage(
          if (items.size == 1) "Cleared tag & note for ${items.first().name}"
          else "Cleared tags & notes for ${items.size} item(s)"
        )
      } else {
        val now = System.currentTimeMillis()
        val entities =
          items.map { item ->
            FileTagNoteEntity(
              filePath = item.absolutePath,
              tagLabel = cleanTag,
              tagColorHex = if (cleanTag.isNotEmpty()) TagPreset.colorForTag(cleanTag) else 0L,
              stickyNote = cleanNote,
              updatedAtMs = now,
            )
          }
        database.fileTagNoteDao().upsertAll(entities)
        items.take(3).forEach { repository.logChronoMemory(it, if (cleanTag.isNotEmpty()) "Tagged $cleanTag" else "Updated Note") }
        postMessage(
          if (items.size == 1) "Saved tag & note for ${items.first().name}"
          else "Updated tags & notes for ${items.size} item(s)"
        )
      }
      _explorer.update { it.copy(selectMode = false, selectedPaths = emptySet()) }
    }
  }

  fun removeFileTagNote(filePath: String) {
    viewModelScope.launch {
      database.fileTagNoteDao().deleteByPath(filePath)
      postMessage("Tag & note removed")
    }
  }

  // Folder Size Analyzer
  fun runFolderSizeAnalysis() {
    folderAnalyzerJob?.cancel()
    folderAnalyzerJob =
      viewModelScope.launch {
        _folderAnalyzer.update { it.copy(isScanning = true) }
        val (total, folders) =
          repository.analyzeFolderSizes(preScannedFiles = _allFiles.value.takeIf { it.isNotEmpty() })
        _folderAnalyzer.value =
          FolderAnalyzerUiState(
            isScanning = false,
            totalScannedBytes = total,
            folders = folders,
            lastScannedAtMs = System.currentTimeMillis(),
          )
      }
  }

  // Offline PDF & Image Tools
  private fun resolveWritableOutputDir(preferredRel: String, itemHint: KronoFileItem? = null): File {
    val parentFile =
      itemHint?.absolutePath?.let { path -> File(path).parentFile }
    if (parentFile != null && parentFile.exists() && parentFile.canWrite() && !repository.hasMediaFallbackAccess) {
      return parentFile
    }
    val candidate = repository.resolveRelativeDir(preferredRel)
    if (candidate.exists() && candidate.canWrite() && !repository.hasMediaFallbackAccess) {
      return candidate
    }
    return File(repository.sandboxRootDir, preferredRel.ifBlank { "Documents" }).apply { mkdirs() }
  }

  fun createPdfFromImages(images: List<KronoFileItem>, outputName: String) {
    val validImages = images.filter { it.kind == FileKind.IMAGE }
    if (validImages.isEmpty()) {
      postMessage("Select at least one image")
      return
    }
    viewModelScope.launch {
      val outDir = resolveWritableOutputDir(_explorer.value.currentFolderRel.ifBlank { "Documents" }, validImages.first())
      OfflinePdfImageTools.imagesToSinglePdf(
        context = getApplication(),
        images = validImages,
        outputDir = outDir,
        outputBaseName = outputName,
      ).onSuccess { outFile ->
        repository.notifyMediaScanner(outFile.absolutePath)
        val created = withContext(Dispatchers.IO) { repository.toFileItem(outFile) }
        repository.logChronoMemory(created, "Images -> PDF (${validImages.size})")
        _explorer.update { it.copy(selectMode = false, selectedPaths = emptySet()) }
        postMessage("Created ${outFile.name}")
        refreshAll()
      }.onFailure { err ->
        postMessage(err.message ?: "Failed to create PDF")
      }
    }
  }

  fun mergeSelectedPdfs(pdfs: List<KronoFileItem>, outputName: String) {
    val validPdfs = pdfs.filter { it.kind == FileKind.PDF }
    if (validPdfs.size < 2) {
      postMessage("Select at least 2 PDF files to merge")
      return
    }
    viewModelScope.launch {
      val outDir = resolveWritableOutputDir(_explorer.value.currentFolderRel.ifBlank { "Documents" }, validPdfs.first())
      OfflinePdfImageTools.mergePdfs(
        context = getApplication(),
        pdfs = validPdfs,
        outputDir = outDir,
        outputBaseName = outputName,
      ).onSuccess { outFile ->
        repository.notifyMediaScanner(outFile.absolutePath)
        val created = withContext(Dispatchers.IO) { repository.toFileItem(outFile) }
        repository.logChronoMemory(created, "Merged ${validPdfs.size} PDFs")
        _explorer.update { it.copy(selectMode = false, selectedPaths = emptySet()) }
        postMessage("Merged into ${outFile.name}")
        refreshAll()
      }.onFailure { err ->
        postMessage(err.message ?: "PDF merge failed")
      }
    }
  }

  fun splitPdfByRange(pdf: KronoFileItem, rangeSpec: String, outputName: String) {
    if (pdf.kind != FileKind.PDF) {
      postMessage("Select a PDF file to split")
      return
    }
    viewModelScope.launch {
      val outDir = resolveWritableOutputDir(_explorer.value.currentFolderRel.ifBlank { "Documents" }, pdf)
      OfflinePdfImageTools.splitPdf(
        context = getApplication(),
        pdf = pdf,
        rangeSpec = rangeSpec,
        outputDir = outDir,
        outputBaseName = outputName.takeIf { it.isNotBlank() },
      ).onSuccess { outFile ->
        repository.notifyMediaScanner(outFile.absolutePath)
        val created = withContext(Dispatchers.IO) { repository.toFileItem(outFile) }
        repository.logChronoMemory(created, "Split PDF ($rangeSpec)")
        postMessage("Extracted pages -> ${outFile.name}")
        refreshAll()
      }.onFailure { err ->
        postMessage(err.message ?: "PDF split failed")
      }
    }
  }

  fun compressSelectedImages(images: List<KronoFileItem>, preset: ImageCompressPreset) {
    val validImages = images.filter { it.kind == FileKind.IMAGE }
    if (validImages.isEmpty()) {
      postMessage("Select at least one image to compress")
      return
    }
    viewModelScope.launch {
      var successCount = 0
      var lastOut: File? = null
      var lastError: String? = null
      val scannedPaths = mutableListOf<String>()
      for (img in validImages) {
        val outDir = resolveWritableOutputDir(_explorer.value.currentFolderRel.ifBlank { "Pictures" }, img)
        OfflinePdfImageTools.compressOrResizeImage(
          context = getApplication(),
          image = img,
          preset = preset,
          outputDir = outDir,
        ).onSuccess { outFile ->
          successCount++
          lastOut = outFile
          scannedPaths += outFile.absolutePath
          val created = withContext(Dispatchers.IO) { repository.toFileItem(outFile) }
          repository.logChronoMemory(created, "Compressed (${preset.label})")
        }.onFailure { err ->
          lastError = err.message
        }
      }
      if (scannedPaths.isNotEmpty()) {
        repository.notifyMediaScanner(*scannedPaths.toTypedArray())
      }
      _explorer.update { it.copy(selectMode = false, selectedPaths = emptySet()) }
      if (successCount > 0) {
        val singleOut = lastOut
        postMessage(
          if (successCount == 1 && singleOut != null) "Saved ${singleOut.name}"
          else "Compressed $successCount image(s)"
        )
        refreshAll()
      } else {
        postMessage(lastError ?: "Image compression failed")
      }
    }
  }

  // Local Wi-Fi File Transfer (Offline LAN / Hotspot)
  fun startWifiTransfer() {
    viewModelScope.launch(Dispatchers.IO) {
      wifiServer.updateSharedItems(_wifiTransfer.value.sharedItems)
      wifiServer.start()
        .onSuccess { (ip, port) ->
          val url = "http://$ip:$port"
          val uploadsDir = resolveWritableOutputDir("Uploads")
          _wifiTransfer.update {
            it.copy(
              isRunning = true,
              serverUrl = url,
              hostIp = ip,
              port = port,
              uploadsFolderRel = uploadsDir.name,
              lastError = null,
            )
          }
          postMessage("Wi-Fi Transfer live at $url")
        }
        .onFailure { err ->
          _wifiTransfer.update { it.copy(lastError = err.message ?: "Unable to start Wi-Fi server") }
          postMessage(err.message ?: "Unable to start Wi-Fi server")
        }
    }
  }

  fun stopWifiTransfer() {
    wifiServer.stop()
    _wifiTransfer.update { it.copy(isRunning = false, serverUrl = "", hostIp = "", port = 0) }
    postMessage("Wi-Fi Transfer stopped")
  }

  fun addFilesToWifiShare(items: List<KronoFileItem>) {
    val valid = items.filter { !it.isDirectory }
    if (valid.isEmpty()) {
      postMessage("Select files (non-folders) to share")
      return
    }
    _wifiTransfer.update { state ->
      val existingPaths = state.sharedItems.mapTo(HashSet()) { it.absolutePath }
      val added =
        valid.filter { it.absolutePath !in existingPaths }.map { item ->
          WifiSharedItem(
            id = item.id,
            name = item.name,
            absolutePath = item.absolutePath,
            relativePath = item.relativePath.ifBlank { item.name },
            sizeBytes = item.sizeBytes,
            extension = item.extension,
            contentUri = item.contentUri,
          )
        }
      val next = state.sharedItems + added
      wifiServer.updateSharedItems(next)
      state.copy(sharedItems = next)
    }
    _explorer.update { it.copy(selectMode = false, selectedPaths = emptySet()) }
    postMessage("Added ${valid.size} file(s) to Wi-Fi Share")
  }

  fun removeWifiSharedFile(filePath: String) {
    _wifiTransfer.update { state ->
      val next = state.sharedItems.filterNot { it.absolutePath == filePath }
      wifiServer.updateSharedItems(next)
      state.copy(sharedItems = next)
    }
  }

  fun clearWifiSharedFiles() {
    wifiServer.updateSharedItems(emptyList())
    _wifiTransfer.update { it.copy(sharedItems = emptyList()) }
    postMessage("Cleared shared Wi-Fi files")
  }

  fun clearWifiEvents() {
    _wifiTransfer.update { it.copy(events = emptyList()) }
  }

  fun postMessage(msg: String) {
    _snackbarMessage.value = msg
  }

  fun consumeMessage() {
    _snackbarMessage.value = null
  }

  fun openFileAsFileObject(path: String): File = File(path)

  override fun onCleared() {
    super.onCleared()
    vaultAutoLockJob?.cancel()
    folderAnalyzerJob?.cancel()
    runCatching { wifiServer.stop() }
  }
}
