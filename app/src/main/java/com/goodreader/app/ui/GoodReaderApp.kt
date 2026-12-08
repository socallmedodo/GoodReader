package com.goodreader.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.text.Layout
import android.text.Spannable
import android.text.SpannableString
import android.text.Selection
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.BackgroundColorSpan
import android.text.style.ClickableSpan
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import android.text.style.UnderlineSpan
import android.view.WindowManager
import android.view.Gravity
import android.view.View
import android.widget.TextView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicReference
import com.goodreader.app.data.BookRepository
import com.goodreader.app.data.ReadingStatsRepository
import com.goodreader.app.data.AiInsightClient
import com.goodreader.app.data.AiInsightResponse
import com.goodreader.app.data.DocumentImporter
import com.goodreader.app.data.LibraryBackupManager
import com.goodreader.app.data.HighlightsExporter
import com.goodreader.app.data.PdfTextSession
import com.goodreader.app.data.PdfOffsetCodec
import com.goodreader.app.data.PdfSearchOutcome
import com.goodreader.app.data.PdfSearchMatch
import com.goodreader.app.data.PdfTextPage
import com.goodreader.app.data.displayName
import com.goodreader.app.model.LibraryBook
import com.goodreader.app.model.BookNote
import com.goodreader.app.model.LibraryFolder
import com.goodreader.app.model.LibrarySortOrder
import com.goodreader.app.model.formatReadingTime
import com.goodreader.app.model.sortLibraryBooks
import com.goodreader.app.model.HighlightRange
import com.goodreader.app.model.withoutHighlight
import com.goodreader.app.model.BookLink
import com.goodreader.app.model.LoadedBook
import com.goodreader.app.model.ReaderMode
import com.goodreader.app.model.ReaderPalette
import com.goodreader.app.model.ReaderSettings
import com.goodreader.app.model.DailyReadingStats
import java.io.Closeable
import kotlin.math.roundToInt

private val BrandInk = Color(0xFF17211D)
private val BrandAccent = Color(0xFFAA8054)
private val AppBackground = Color(0xFFF3F0E8)
private const val DEFAULT_HIGHLIGHT_COLOR = 0xFFFFE08AL
private const val DEFAULT_AI_WORKER_URL = "https://goodreader-insight.dz-dadmehr.workers.dev"
private val HighlightColors = listOf(
    0xFFFFE08AL to Color(0xFFFFE08A),
    0xFFB9E6C7L to Color(0xFFB9E6C7),
    0xFFAEDDF5L to Color(0xFFAEDDF5),
    0xFFF2C4D8L to Color(0xFFF2C4D8),
)

@Composable
fun GoodReaderApp() {
    val context = LocalContext.current
    val repository = remember(context) { BookRepository(context) }
    val readingStatsRepository = remember(context) { ReadingStatsRepository(context) }
    var dailyReadingStats by remember { mutableStateOf(readingStatsRepository.load()) }
    var library by remember { mutableStateOf(repository.load()) }
    var folders by remember { mutableStateOf(repository.loadFolders()) }
    var settings by remember { mutableStateOf(loadSettings(context)) }
    var selectedBookId by rememberSaveable { mutableStateOf<String?>(null) }
    var loadedBook by remember { mutableStateOf<LoadedBook?>(null) }
    var loading by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val libraryScope = rememberCoroutineScope()
    var pendingHighlightsMarkdown by remember { mutableStateOf<String?>(null) }
    var pendingNoteJump by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var showRestoreConfirmation by remember { mutableStateOf(false) }

    val backupCreateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { destination ->
        if (destination != null) libraryScope.launch {
            runCatching { LibraryBackupManager.export(context, destination) }
                .onSuccess { result ->
                    snackbar.showSnackbar("Backup saved · ${result.books} books · ${result.folders} folders · ${result.fonts} fonts")
                }
                .onFailure { error -> snackbar.showSnackbar(error.message ?: "Could not create the backup.") }
        }
    }
    val backupOpenLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source ->
        if (source != null) {
            pendingRestoreUri = source
            showRestoreConfirmation = true
        }
    }
    val highlightsCreateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { destination ->
        val markdown = pendingHighlightsMarkdown
        pendingHighlightsMarkdown = null
        if (destination != null && markdown != null) libraryScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(destination, "w")
                        ?: error("Could not create the highlights file.")
                    output.use { it.write(markdown.toByteArray(Charsets.UTF_8)) }
                }
            }.onSuccess { snackbar.showSnackbar("Highlights exported successfully.") }
                .onFailure { error -> snackbar.showSnackbar(error.message ?: "Could not export highlights.") }
        }
    }
    val activeBook = library.firstOrNull { it.id == selectedBookId }
    // Reading progress is coalesced in memory; persisting the full library JSON on every
    // scroll-percent update used to trigger repeated main-screen recompositions and jank.
    val pendingProgress = remember { AtomicReference<Pair<String, Float>?>(null) }
    val progressWriteMutex = remember { Mutex() }

    suspend fun flushPendingProgress(reloadLibrary: Boolean = false): List<LibraryBook>? =
        progressWriteMutex.withLock {
            val pending = pendingProgress.getAndSet(null)
            if (pending != null) {
                withContext(Dispatchers.IO) {
                    repository.updateProgress(pending.first, pending.second)
                }
            }
            if (reloadLibrary) withContext(Dispatchers.IO) { repository.load() } else null
        }

    LaunchedEffect(Unit) {
        while (true) {
            delay(2_500)
            flushPendingProgress()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                libraryScope.launch { flushPendingProgress() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun closeReader() {
        if (selectedBookId == null) return
        // Remove the reader first so no new progress events arrive while the final value is saved.
        selectedBookId = null
        libraryScope.launch {
            library = flushPendingProgress(reloadLibrary = true) ?: library
            dailyReadingStats = withContext(Dispatchers.IO) { readingStatsRepository.load() }
            pendingNoteJump = null
        }
    }

    LaunchedEffect(settings) { saveSettings(context, settings) }
    LaunchedEffect(activeBook?.uri) {
        val book = activeBook ?: run { loadedBook = null; return@LaunchedEffect }
        loading = true
        loadedBook = null
        try {
            loadedBook = DocumentImporter.load(context, Uri.parse(book.uri), "${book.title}.${book.format}")
        } catch (error: Exception) {
            snackbar.showSnackbar(error.message ?: "Could not open this file.")
            selectedBookId = null
        } finally {
            loading = false
        }
    }

    // Books are added only when the user explicitly selects files.
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            libraryScope.launch {
                var updated = library
                var imported = 0
                var failed = 0
                uris.forEach { uri ->
                    runCatching {
                        val name = withContext(Dispatchers.IO) {
                            uri.displayName(context) ?: "New book.txt"
                        }
                        val format = name.substringAfterLast('.', "txt").lowercase()
                        require(format in DocumentImporter.supportedFormats) {
                            "Unsupported file format: .${format}"
                        }
                        context.contentResolver.takePersistableUriPermission(
                            uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                        updated = repository.addOrTouch(
                            LibraryBook(uri = uri.toString(), title = name.substringBeforeLast('.', name), format = format)
                        )
                        imported++
                    }.onFailure { failed++ }
                }
                library = updated
                snackbar.showSnackbar("$imported file(s) added to your library." + if (failed > 0) " $failed could not be imported." else "")
            }
        }
    }

    BackHandler(enabled = selectedBookId != null) { closeReader() }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = BrandAccent,
            onPrimary = Color.White,
            background = AppBackground,
            surface = Color.White,
            onSurface = BrandInk,
            secondary = Color(0xFF6D7B72),
        ),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            if (activeBook == null) {
                LibraryScreen(
                    books = library,
                    folders = folders,
                    dailyStats = dailyReadingStats,
                    readerSettings = settings,
                    onReaderSettingsChange = { settings = it },
                    onGoalChange = { minutes -> dailyReadingStats = readingStatsRepository.setGoalMinutes(minutes) },
                    onImport = { documentPicker.launch(arrayOf("*/*")) },
                    onOpen = { book -> selectedBookId = book.id },
                    onUpdateBook = { bookId, title, author ->
                        library = repository.update(bookId) { it.copy(title = title, author = author) }
                    },
                    onCreateFolder = { name, selectedIds ->
                        val folder = repository.createFolder(name)
                        folders = repository.loadFolders()
                        if (selectedIds.isNotEmpty()) library = repository.moveBooks(selectedIds, folder.id)
                        folder.id
                    },
                    onMoveBooks = { ids, folderId -> library = repository.moveBooks(ids, folderId) },
                    onDeleteBooks = { ids ->
                        library.filter { it.id in ids }.forEach { book ->
                            runCatching {
                                context.contentResolver.releasePersistableUriPermission(
                                    Uri.parse(book.uri), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                                )
                            }
                        }
                        library = repository.removeBooks(ids)
                    },
                    onRenameFolder = { folderId, name -> folders = repository.renameFolder(folderId, name) },
                    onDeleteFolder = { folderId ->
                        folders = repository.deleteFolder(folderId)
                        library = repository.load()
                    },
                    onBackup = { backupCreateLauncher.launch("GoodReader-backup.zip") },
                    onRestore = { backupOpenLauncher.launch(arrayOf("*/*")) },
                    onExportHighlights = { ids ->
                        libraryScope.launch {
                            val selectedBooks = library.filter { it.id in ids }
                            runCatching { HighlightsExporter.buildMarkdown(context, selectedBooks) }
                                .onSuccess { markdown ->
                                    if (markdown.isBlank()) snackbar.showSnackbar("No text highlights were found in the selected books.")
                                    else {
                                        pendingHighlightsMarkdown = markdown
                                        highlightsCreateLauncher.launch("GoodReader-highlights.md")
                                    }
                                }
                                .onFailure { error -> snackbar.showSnackbar(error.message ?: "Could not prepare highlights.") }
                        }
                    },
                    onOpenNote = { book, note ->
                        pendingNoteJump = book.id to note.start
                        selectedBookId = book.id
                    },
                    onDeleteNote = { bookId, noteId ->
                        library = repository.update(bookId) { current ->
                            current.copy(notes = current.notes.filterNot { it.id == noteId })
                        }
                    },
                    onDeleteHighlight = { bookId, range ->
                        library = repository.update(bookId) { current -> current.withoutHighlight(range) }
                    },
                    onOpenHighlight = { book, range ->
                        pendingNoteJump = book.id to range.start
                        selectedBookId = book.id
                    },
                    snackbarHostState = snackbar,
                )
            } else {
                ReaderScreen(
                    book = activeBook,
                    content = loadedBook,
                    loading = loading,
                    settings = settings,
                    onSettingsChange = { settings = it },
                    onBack = { closeReader() },
                    initialJumpOffset = pendingNoteJump?.takeIf { it.first == activeBook.id }?.second,
                    onInitialJumpHandled = { pendingNoteJump = null },
                    onSaveNote = { note ->
                        library = repository.update(activeBook.id) { current ->
                            current.copy(notes = (current.notes.filterNot { it.id == note.id } + note).sortedByDescending { it.createdAt })
                        }
                    },
                    onProgress = { progress ->
                        pendingProgress.set(activeBook.id to progress.coerceIn(0f, 1f))
                    },
                    onReadingTime = { seconds ->
                        // Reading updates are persisted without recomposing the reader every 15 seconds.
                        repository.recordReadingTime(activeBook.id, seconds)
                        readingStatsRepository.addSeconds(seconds)
                    },
                    onBookmark = { location ->
                        library = repository.update(activeBook.id) {
                            it.copy(bookmarked = true, bookmarkLocation = location)
                        }
                    },
                    onClearBookmark = {
                        library = repository.update(activeBook.id) {
                            it.copy(bookmarked = false, bookmarkLocation = 0f)
                        }
                    },
                    onHighlight = { start, end, color ->
                        library = repository.update(activeBook.id) { current ->
                            val range = HighlightRange(start, end, color)
                            val withoutOverlap = current.highlights.filterNot { it.start < end && it.end > start }
                            current.copy(highlights = withoutOverlap + range)
                        }
                    },
                    snackbarHostState = snackbar,
                )
            }
        }
        if (showRestoreConfirmation) {
            AlertDialog(
                onDismissRequest = { showRestoreConfirmation = false; pendingRestoreUri = null },
                title = { Text("Restore GoodReader backup?") },
                text = {
                    Text("This replaces the current library and reading settings. The backup contains book details, notes, highlights, folders, reading goals and custom fonts, but not the original book files. On another device, you may need to import the books again.")
                },
                confirmButton = {
                    TextButton(onClick = {
                        val source = pendingRestoreUri
                        pendingRestoreUri = null
                        showRestoreConfirmation = false
                        if (source != null) libraryScope.launch {
                            runCatching { LibraryBackupManager.restore(context, source) }
                                .onSuccess { result ->
                                    library = repository.load()
                                    folders = repository.loadFolders()
                                    settings = loadSettings(context)
                                    dailyReadingStats = readingStatsRepository.load()
                                    selectedBookId = null
                                    snackbar.showSnackbar("Backup restored · ${result.books} books · ${result.folders} folders")
                                }
                                .onFailure { error -> snackbar.showSnackbar(error.message ?: "Could not restore this backup.") }
                        }
                    }) { Text("Restore") }
                },
                dismissButton = {
                    TextButton(onClick = { showRestoreConfirmation = false; pendingRestoreUri = null }) { Text("Cancel") }
                },
            )
        }
    }
}

@Composable
private fun LibraryScreen(
    books: List<LibraryBook>,
    folders: List<LibraryFolder>,
    dailyStats: DailyReadingStats,
    readerSettings: ReaderSettings,
    onReaderSettingsChange: (ReaderSettings) -> Unit,
    onGoalChange: (Int) -> Unit,
    onImport: () -> Unit,
    onOpen: (LibraryBook) -> Unit,
    onUpdateBook: (String, String, String) -> Unit,
    onCreateFolder: (String, Set<String>) -> String,
    onMoveBooks: (Set<String>, String?) -> Unit,
    onDeleteBooks: (Set<String>) -> Unit,
    onRenameFolder: (String, String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onExportHighlights: (Set<String>) -> Unit,
    onOpenNote: (LibraryBook, BookNote) -> Unit,
    onDeleteNote: (String, String) -> Unit,
    onDeleteHighlight: (String, HighlightRange) -> Unit,
    onOpenHighlight: (LibraryBook, HighlightRange) -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var selectedFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedBookIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var showBulkDelete by remember { mutableStateOf(false) }
    var showMoveFolder by remember { mutableStateOf(false) }
    var sortBy by rememberSaveable { mutableStateOf("recent") }
    var showManageFolder by remember { mutableStateOf(false) }
    var showDeleteFolderConfirm by remember { mutableStateOf(false) }
    var managedFolderName by remember { mutableStateOf("") }
    var showNotesArchive by remember { mutableStateOf(false) }
    var showHighlightsBookId by remember { mutableStateOf<String?>(null) }
    val highlightsBook = books.firstOrNull { it.id == showHighlightsBookId }
    var editingBook by remember { mutableStateOf<LibraryBook?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editAuthor by remember { mutableStateOf("") }
    var showLibrarySettings by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var goalDraft by remember(dailyStats.goalMinutes) { mutableFloatStateOf(dailyStats.goalMinutes.toFloat()) }

    val folderBooks = remember(books, selectedFolderId) {
        selectedFolderId?.let { folderId -> books.filter { it.folderId == folderId } } ?: books
    }
    val sortedFolderBooks = remember(folderBooks, sortBy) {
        sortLibraryBooks(
            folderBooks,
            when (sortBy) {
                "title" -> LibrarySortOrder.TITLE
                "progress" -> LibrarySortOrder.PROGRESS
                "author" -> LibrarySortOrder.AUTHOR
                else -> LibrarySortOrder.RECENT
            },
        )
    }
    val filtered = remember(sortedFolderBooks, query) {
        sortedFolderBooks.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.author.contains(query, ignoreCase = true) ||
                it.format.contains(query, ignoreCase = true)
        }
    }
    val recentBook = remember(folderBooks) { folderBooks.maxByOrNull { it.lastOpened } }
    val noteEntries = remember(books) {
        books.flatMap { book -> book.notes.map { note -> book to note } }
            .sortedByDescending { it.second.createdAt }
    }

    LaunchedEffect(selectedFolderId) {
        selectedBookIds = emptySet()
        selectionMode = false
    }

    fun toggleSelected(bookId: String) {
        selectedBookIds = if (bookId in selectedBookIds) selectedBookIds - bookId else selectedBookIds + bookId
        if (selectedBookIds.isEmpty()) selectionMode = false
    }

    Scaffold(
        containerColor = AppBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            Button(
                onClick = onImport,
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 15.dp),
                elevation = androidx.compose.material3.ButtonDefaults.buttonElevation(defaultElevation = 5.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(9.dp))
                Text("IMPORT BOOKS", fontSize = 12.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("GOODREADER", fontSize = 11.sp, letterSpacing = 2.4.sp, fontWeight = FontWeight.Bold, color = BrandAccent)
                        Spacer(Modifier.height(5.dp))
                        Text("Your library", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = BrandInk)
                        Text("A little more room for good books.", fontSize = 13.sp, color = Color(0xFF77766F))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { showLibrarySettings = true }) { Text("SETTINGS", fontSize = 9.sp, letterSpacing = 0.8.sp) }
                            TextButton(onClick = { showNotesArchive = true }) { Text("NOTES · ${noteEntries.size}", fontSize = 9.sp, letterSpacing = 0.8.sp) }
                            TextButton(onClick = onBackup) { Text("BACK UP", fontSize = 9.sp, letterSpacing = 0.8.sp) }
                            TextButton(onClick = onRestore) { Text("RESTORE", fontSize = 9.sp, letterSpacing = 0.8.sp) }
                        }
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(17.dp)).background(BrandInk), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.MenuBook, contentDescription = "GoodReader", tint = Color(0xFFF5EFE4), modifier = Modifier.size(27.dp))
                        }
                    }
                }
            }

            item {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(25.dp),
                    colors = CardDefaults.cardColors(containerColor = BrandInk),
                    elevation = CardDefaults.cardElevation(defaultElevation = 7.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 21.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("YOUR READING SPACE", fontSize = 10.sp, letterSpacing = 1.8.sp, color = Color(0xFFC9B99F), fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                if (books.isEmpty()) "Start with one good book." else "${books.size} books, one library.",
                                fontSize = 18.sp, color = Color(0xFFF8F3E9), fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text("Everything you choose to read, in one place.", fontSize = 12.sp, color = Color(0xFFB8B8AD))
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "${books.count { it.progress >= 0.99f }} FINISHED  ·  ${formatReadingTime(books.sumOf { it.totalReadingSeconds })} READ",
                                fontSize = 10.sp, letterSpacing = 0.7.sp, color = Color(0xFFD4C8B6)
                            )
                            Spacer(Modifier.height(13.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("DAILY GOAL", fontSize = 9.sp, letterSpacing = 1.2.sp, color = Color(0xFFC9B99F), fontWeight = FontWeight.Bold)
                                    Text(
                                        "${formatReadingTime(dailyStats.secondsToday)} / ${dailyStats.goalMinutes}m",
                                        fontSize = 12.sp, color = Color(0xFFF8F3E9), fontWeight = FontWeight.SemiBold
                                    )
                                }
                                TextButton(onClick = {
                                    goalDraft = dailyStats.goalMinutes.toFloat()
                                    showGoalDialog = true
                                }) {
                                    Text("EDIT", fontSize = 9.sp, color = Color(0xFFD4B78D), letterSpacing = 1.sp)
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Color(0xFF46534D))) {
                                Box(Modifier.fillMaxWidth(dailyStats.progress).height(5.dp).clip(CircleShape).background(Color(0xFFD4B78D)))
                            }
                        }
                        Text(books.size.toString().padStart(2, '0'), fontSize = 42.sp, color = Color(0xFFD4B78D), fontWeight = FontWeight.Light)
                    }
                }
            }

            if (recentBook != null) {
                item {
                    Text("PICK UP WHERE YOU LEFT OFF", fontSize = 10.sp, letterSpacing = 1.6.sp, color = Color(0xFF77766F), fontWeight = FontWeight.Bold)
                    Card(
                        Modifier.fillMaxWidth().clickable { onOpen(recentBook) },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(48.dp).height(62.dp).clip(RoundedCornerShape(8.dp)).background(coverColor(recentBook.format))) {
                                BookCoverThumbnail(recentBook, Modifier.fillMaxSize())
                            }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(recentBook.title, fontSize = 15.sp, maxLines = 1, fontWeight = FontWeight.SemiBold, color = BrandInk)
                                Spacer(Modifier.height(4.dp))
                                Text("${(recentBook.progress * 100).roundToInt()}% completed  ·  ${recentBook.format.uppercase()}",
                                    fontSize = 11.sp, color = Color(0xFF85847D))
                                Spacer(Modifier.height(9.dp))
                                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0xFFECE9E2))) {
                                    Box(Modifier.fillMaxWidth(recentBook.progress.coerceIn(0f, 1f)).height(4.dp).clip(CircleShape).background(BrandAccent))
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search your library") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(17.dp),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = BrandAccent,
                        unfocusedBorderColor = Color(0xFFE8E3DA),
                    ),
                )
            }

            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("SORT", fontSize = 9.sp, letterSpacing = 1.1.sp, color = Color(0xFF88847C), fontWeight = FontWeight.Bold)
                    FilterChip(selected = sortBy == "recent", onClick = { sortBy = "recent" }, label = { Text("Recently read") })
                    FilterChip(selected = sortBy == "title", onClick = { sortBy = "title" }, label = { Text("Title A–Z") })
                    FilterChip(selected = sortBy == "progress", onClick = { sortBy = "progress" }, label = { Text("Progress") })
                    FilterChip(selected = sortBy == "author", onClick = { sortBy = "author" }, label = { Text("Author A–Z") })
                }
            }

            item {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("FOLDERS", fontSize = 10.sp, letterSpacing = 1.5.sp, color = Color(0xFF77766F), fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selectedFolderId != null) {
                            TextButton(onClick = {
                                managedFolderName = folders.firstOrNull { it.id == selectedFolderId }?.name.orEmpty()
                                showManageFolder = true
                            }) { Text("Manage") }
                        }
                        TextButton(onClick = { newFolderName = ""; showCreateFolder = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New folder")
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedFolderId == null,
                        onClick = { selectedFolderId = null },
                        label = { Text("All books") },
                    )
                    folders.forEach { folder ->
                        FilterChip(
                            selected = selectedFolderId == folder.id,
                            onClick = { selectedFolderId = folder.id },
                            label = { Text(folder.name, maxLines = 1) },
                        )
                    }
                }
            }

            item {
                if (selectionMode) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${selectedBookIds.size} selected", color = BrandInk, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { selectionMode = false; selectedBookIds = emptySet() }) { Text("Cancel") }
                        }
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { showMoveFolder = true }, enabled = selectedBookIds.isNotEmpty()) { Text("Move") }
                            TextButton(onClick = { newFolderName = ""; showCreateFolder = true }, enabled = selectedBookIds.isNotEmpty()) { Text("Create folder") }
                            TextButton(onClick = { onExportHighlights(selectedBookIds) }, enabled = selectedBookIds.isNotEmpty()) { Text("Export highlights") }
                            TextButton(onClick = { showBulkDelete = true }, enabled = selectedBookIds.isNotEmpty()) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("All books", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = BrandInk)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${filtered.size} TITLES", fontSize = 10.sp, letterSpacing = 1.2.sp, color = Color(0xFF8A887F))
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = { selectionMode = true }) { Text("Select") }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.MenuBook, contentDescription = null, tint = Color(0xFFB7A99A), modifier = Modifier.size(46.dp))
                            Spacer(Modifier.height(12.dp))
                            Text(
                                if (books.isEmpty()) "Your library is waiting."
                                else if (selectedFolderId != null && folderBooks.isEmpty()) "This folder is empty."
                                else "No matching books",
                                color = Color(0xFF77766F), fontWeight = FontWeight.SemiBold,
                            )
                            Text("Import books or select existing titles to organize them.", color = Color(0xFF99968E), fontSize = 12.sp)
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { book ->
                    BookRow(
                        book = book,
                        selected = book.id in selectedBookIds,
                        selectionMode = selectionMode,
                        onClick = {
                            if (selectionMode) toggleSelected(book.id) else onOpen(book)
                        },
                        onLongClick = {
                            selectionMode = true
                            selectedBookIds = selectedBookIds + book.id
                        },
                        onEdit = {
                            editingBook = book
                            editTitle = book.title
                            editAuthor = book.author
                        },
                        onViewHighlights = { showHighlightsBookId = book.id },
                    )
                }
            }
        }
    }

    if (editingBook != null) {
        AlertDialog(
            onDismissRequest = { editingBook = null },
            title = { Text("Edit book details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Book title") },
                    )
                    OutlinedTextField(
                        value = editAuthor,
                        onValueChange = { editAuthor = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Author") },
                        placeholder = { Text("Add an author name") },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        editingBook?.let { book ->
                            onUpdateBook(book.id, editTitle.trim(), editAuthor.trim())
                        }
                        editingBook = null
                    },
                    enabled = editTitle.trim().isNotEmpty(),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingBook = null }) { Text("Cancel") } },
        )
    }

    if (showCreateFolder) {
        AlertDialog(
            onDismissRequest = { showCreateFolder = false },
            title = { Text(if (selectedBookIds.isEmpty()) "Create folder" else "Create folder for selected books") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        singleLine = true,
                        label = { Text("Folder name") },
                        placeholder = { Text("e.g. Latin American fiction") },
                    )
                    if (selectedBookIds.isNotEmpty()) {
                        Text("${selectedBookIds.size} selected book(s) will be moved into this folder.", fontSize = 12.sp, color = Color(0xFF77766F))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching { onCreateFolder(newFolderName, selectedBookIds) }
                        .onSuccess { folderId ->
                            selectedFolderId = folderId
                            selectionMode = false
                            selectedBookIds = emptySet()
                            showCreateFolder = false
                            newFolderName = ""
                        }
                        .onFailure { error ->
                            android.widget.Toast.makeText(context, error.message ?: "Could not create folder.", android.widget.Toast.LENGTH_LONG).show()
                        }
                }, enabled = newFolderName.trim().isNotEmpty()) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateFolder = false }) { Text("Cancel") } },
        )
    }

    if (showMoveFolder) {
        AlertDialog(
            onDismissRequest = { showMoveFolder = false },
            title = { Text("Move selected books") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton(onClick = {
                        onMoveBooks(selectedBookIds, null)
                        selectedFolderId = null
                        selectionMode = false
                        selectedBookIds = emptySet()
                        showMoveFolder = false
                    }, modifier = Modifier.fillMaxWidth()) { Text("All books (remove from folders)") }
                    folders.forEach { folder ->
                        TextButton(onClick = {
                            onMoveBooks(selectedBookIds, folder.id)
                            selectedFolderId = folder.id
                            selectionMode = false
                            selectedBookIds = emptySet()
                            showMoveFolder = false
                        }, modifier = Modifier.fillMaxWidth()) { Text(folder.name) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMoveFolder = false }) { Text("Cancel") } },
        )
    }

    if (showBulkDelete) {
        AlertDialog(
            onDismissRequest = { showBulkDelete = false },
            title = { Text("Remove selected books?") },
            text = { Text("${selectedBookIds.size} book(s) will be removed from GoodReader. The original files on your device will not be deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteBooks(selectedBookIds)
                    selectedBookIds = emptySet()
                    selectionMode = false
                    showBulkDelete = false
                }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showBulkDelete = false }) { Text("Cancel") } },
        )
    }

    if (showManageFolder) {
        AlertDialog(
            onDismissRequest = { showManageFolder = false },
            title = { Text("Manage folder") },
            text = {
                OutlinedTextField(
                    value = managedFolderName,
                    onValueChange = { managedFolderName = it },
                    singleLine = true,
                    label = { Text("Folder name") },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val folderId = selectedFolderId
                    if (folderId != null) runCatching { onRenameFolder(folderId, managedFolderName) }
                        .onSuccess { showManageFolder = false }
                        .onFailure { error ->
                            android.widget.Toast.makeText(context, error.message ?: "Could not rename folder.", android.widget.Toast.LENGTH_LONG).show()
                        }
                }, enabled = managedFolderName.trim().isNotEmpty()) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showManageFolder = false
                        showDeleteFolderConfirm = true
                    }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { showManageFolder = false }) { Text("Cancel") }
                }
            },
        )
    }

    if (showDeleteFolderConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteFolderConfirm = false },
            title = { Text("Delete this folder?") },
            text = { Text("The folder will be removed. Its books will remain in your library and move to All books.") },
            confirmButton = {
                TextButton(onClick = {
                    selectedFolderId?.let(onDeleteFolder)
                    selectedFolderId = null
                    selectedBookIds = emptySet()
                    selectionMode = false
                    showDeleteFolderConfirm = false
                }) { Text("Delete folder", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteFolderConfirm = false }) { Text("Cancel") } },
        )
    }

    if (showLibrarySettings) {
        AlertDialog(
            onDismissRequest = { showLibrarySettings = false },
            title = { Text("GoodReader settings") },
            text = {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SettingLabel("Default reading mode")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = readerSettings.mode == ReaderMode.PAGE,
                            onClick = { onReaderSettingsChange(readerSettings.copy(mode = ReaderMode.PAGE)) },
                            label = { Text("Page") },
                        )
                        FilterChip(
                            selected = readerSettings.mode == ReaderMode.SCROLL,
                            onClick = { onReaderSettingsChange(readerSettings.copy(mode = ReaderMode.SCROLL)) },
                            label = { Text("Scroll") },
                        )
                    }
                    SettingLabel("Default page theme")
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        PaletteChip("White", ReaderPalette.WHITE, readerSettings.palette) { onReaderSettingsChange(readerSettings.copy(palette = it)) }
                        PaletteChip("Paper", ReaderPalette.PAPER, readerSettings.palette) { onReaderSettingsChange(readerSettings.copy(palette = it)) }
                        PaletteChip("Sepia", ReaderPalette.SEPIA, readerSettings.palette) { onReaderSettingsChange(readerSettings.copy(palette = it)) }
                        PaletteChip("Night", ReaderPalette.NIGHT, readerSettings.palette) { onReaderSettingsChange(readerSettings.copy(palette = it)) }
                    }
                    SettingLabel("Default text size · ${readerSettings.fontSize.roundToInt()}")
                    Slider(
                        value = readerSettings.fontSize,
                        onValueChange = { onReaderSettingsChange(readerSettings.copy(fontSize = it)) },
                        valueRange = 14f..36f,
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Keep screen on while reading", fontSize = 13.sp, color = BrandInk)
                        Switch(
                            checked = readerSettings.keepScreenOn,
                            onCheckedChange = { onReaderSettingsChange(readerSettings.copy(keepScreenOn = it)) },
                        )
                    }
                    OutlinedButton(
                        onClick = { showLibrarySettings = false; showAboutDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("About GoodReader") }
                }
            },
            confirmButton = { TextButton(onClick = { showLibrarySettings = false }) { Text("Done") } },
            dismissButton = {
                TextButton(onClick = {
                    onReaderSettingsChange(ReaderSettings())
                    showLibrarySettings = false
                }) { Text("Reset reading defaults") }
            },
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("GoodReader") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Version 1.3.1 · Android", fontSize = 12.sp, color = BrandAccent, fontWeight = FontWeight.SemiBold)
                    Text("A focused, offline-first reading space for EPUB, PDF and text-based books.", fontSize = 13.sp, lineHeight = 19.sp)
                    Text("GoodReader Insight sends only selected text, the book title and a short nearby passage for explanation. It does not upload the full book.", fontSize = 12.sp, lineHeight = 18.sp, color = Color(0xFF77766F))
                    Text("Books and reading data are stored locally on this device. Use Back Up regularly to protect your library metadata and notes.", fontSize = 12.sp, lineHeight = 18.sp, color = Color(0xFF77766F))
                }
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("Close") } },
        )
    }

    if (showNotesArchive) {
        AlertDialog(
            onDismissRequest = { showNotesArchive = false },
            title = { Text("Reading notes · ${noteEntries.size}") },
            text = {
                if (noteEntries.isEmpty()) {
                    Text("Notes you save while reading will appear here.", color = Color(0xFF77766F), fontSize = 13.sp)
                } else {
                    LazyColumn(
                        Modifier.height(420.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        items(noteEntries, key = { "${it.first.id}:${it.second.id}" }) { (book, note) ->
                            Card(
                                Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF7F4EE)),
                            ) {
                                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(book.title, fontSize = 11.sp, color = BrandAccent, fontWeight = FontWeight.SemiBold)
                                    if (note.quote.isNotBlank()) {
                                        Text("“${note.quote}”", fontSize = 12.sp, color = BrandInk, fontWeight = FontWeight.Medium, maxLines = 3)
                                    }
                                    Text(note.text, fontSize = 13.sp, color = BrandInk, lineHeight = 18.sp)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(onClick = { onDeleteNote(book.id, note.id) }) {
                                            Text("Delete", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                                        }
                                        TextButton(onClick = {
                                            showNotesArchive = false
                                            onOpenNote(book, note)
                                        }) { Text("Open in book", fontSize = 11.sp) }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNotesArchive = false }) { Text("Done") } },
        )
    }

    if (highlightsBook != null) {
        BookHighlightsDialog(
            book = highlightsBook,
            onDismiss = { showHighlightsBookId = null },
            onDelete = { range -> onDeleteHighlight(highlightsBook.id, range) },
            onOpen = { range ->
                showHighlightsBookId = null
                onOpenHighlight(highlightsBook, range)
            },
        )
    }

    if (showGoalDialog) {
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text("Daily reading goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Choose how many minutes you would like to read each day.", color = Color(0xFF77766F), fontSize = 13.sp)
                    Text("${goalDraft.roundToInt()} minutes per day", color = BrandInk, fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = goalDraft,
                        onValueChange = { goalDraft = it },
                        valueRange = 10f..240f,
                        steps = 45,
                    )
                    Text("Your goal resets automatically at local midnight. Only foreground reading time counts.", color = Color(0xFF88847C), fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onGoalChange(goalDraft.roundToInt())
                    showGoalDialog = false
                }) { Text("Save goal") }
            },
            dismissButton = { TextButton(onClick = { showGoalDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun BookCoverThumbnail(book: LibraryBook, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, book.uri, book.format, book.title) {
        value = withContext(Dispatchers.IO) {
            BookCoverLoader.load(context, Uri.parse(book.uri), book.format, book.title)
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "${book.title} cover",
            modifier = modifier,
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(modifier.background(coverColor(book.format)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.MenuBook, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
        }
    }
}

@Composable
private fun BookRow(
    book: LibraryBook,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onEdit: () -> Unit,
    onViewHighlights: () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(19.dp),
        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFFF2E9DA) else Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                Checkbox(checked = selected, onCheckedChange = { onClick() })
                Spacer(Modifier.width(5.dp))
            }
            Box(Modifier.width(55.dp).height(72.dp).clip(RoundedCornerShape(9.dp)).background(coverColor(book.format))) {
                BookCoverThumbnail(book, Modifier.fillMaxSize())
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(book.title, fontSize = 15.sp, maxLines = 2, fontWeight = FontWeight.SemiBold, color = BrandInk)
                if (book.author.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(book.author, fontSize = 11.sp, maxLines = 1, color = Color(0xFF77766F))
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(book.format.uppercase(), fontSize = 10.sp, letterSpacing = 1.2.sp, color = Color(0xFF8A837A))
                    if (!selectionMode) {
                        TextButton(
                            onClick = onViewHighlights,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(25.dp),
                        ) {
                            Text("HIGHLIGHTS · ${book.highlights.size}", fontSize = 9.sp, letterSpacing = 0.3.sp)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(Color(0xFFECE8E2))) {
                        Box(Modifier.fillMaxWidth(book.progress.coerceIn(0f, 1f)).height(4.dp).clip(CircleShape).background(BrandAccent))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("${(book.progress * 100).roundToInt()}%", fontSize = 10.sp, color = Color(0xFF8A837A))
                }
            }
            if (!selectionMode) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit book details", tint = Color(0xFF8A837A), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

private fun coverColor(format: String): Color = when (format.lowercase()) {
    "pdf" -> Color(0xFF8B5C4E)
    "epub" -> Color(0xFF58766D)
    "docx" -> Color(0xFF56708B)
    else -> Color(0xFF8B7657)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderScreen(
    book: LibraryBook,
    content: LoadedBook?,
    loading: Boolean,
    initialJumpOffset: Int?,
    onInitialJumpHandled: () -> Unit,
    onSaveNote: (BookNote) -> Unit,
    settings: ReaderSettings,
    onSettingsChange: (ReaderSettings) -> Unit,
    onBack: () -> Unit,
    onProgress: (Float) -> Unit,
    onReadingTime: (Long) -> Unit,
    onBookmark: (Float) -> Unit,
    onClearBookmark: () -> Unit,
    onHighlight: (Int, Int, Long) -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    var showSettings by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchMessage by remember { mutableStateOf<String?>(null) }
    var showBookmarkMenu by remember { mutableStateOf(false) }
    var showContents by remember { mutableStateOf(false) }
    var showQuoteDialog by remember { mutableStateOf(false) }
    var quoteDraft by remember(book.id) { mutableStateOf("") }
    var showFootnote by remember { mutableStateOf(false) }
    var footnoteDraft by remember { mutableStateOf("") }
    var searchText by remember { mutableStateOf("") }
    var pdfSearchQuery by remember(book.id) { mutableStateOf("") }
    var pdfSearchRequest by remember(book.id) { mutableIntStateOf(0) }
    var jumpOffset by remember(book.id) { mutableIntStateOf(-1) }
    var showNoteEditor by remember { mutableStateOf(false) }
    var noteStart by remember { mutableIntStateOf(0) }
    var noteEnd by remember { mutableIntStateOf(0) }
    var noteQuote by remember { mutableStateOf("") }
    var noteDraft by remember { mutableStateOf("") }
    var currentProgress by remember(book.id) { mutableFloatStateOf(book.progress) }
    var seekProgress by remember(book.id) { mutableFloatStateOf(book.progress) }
    var seekVersion by remember(book.id) { mutableIntStateOf(0) }
    val colors = readerColors(settings)
    LaunchedEffect(content?.text, initialJumpOffset) {
        val document = content
        if (document != null && initialJumpOffset != null) {
            jumpOffset = if (document.format == "pdf") {
                initialJumpOffset.coerceAtLeast(0)
            } else {
                initialJumpOffset.coerceIn(0, document.text.length)
            }
            onInitialJumpHandled()
        }
    }
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isReadingForeground by remember(book.id) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> isReadingForeground = true
                Lifecycle.Event.ON_STOP -> isReadingForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(book.id, isReadingForeground, loading, content?.text) {
        if (!isReadingForeground || loading || content == null) return@LaunchedEffect
        var lastCommit = SystemClock.elapsedRealtime()
        try {
            while (true) {
                delay(15_000)
                val now = SystemClock.elapsedRealtime()
                val seconds = ((now - lastCommit) / 1000L).coerceAtLeast(1L)
                onReadingTime(seconds)
                lastCommit = now
            }
        } finally {
            val pendingSeconds = ((SystemClock.elapsedRealtime() - lastCommit) / 1000L).coerceAtLeast(0L)
            if (pendingSeconds >= 3L) onReadingTime(pendingSeconds)
        }
    }
    var showAiSetup by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var aiLoading by remember { mutableStateOf(false) }
    var aiAnswer by remember { mutableStateOf<AiInsightResponse?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var aiSelection by remember { mutableStateOf("") }
    var aiContext by remember { mutableStateOf("") }
    var aiEndpoint by remember {
        mutableStateOf(
            context.getSharedPreferences("goodreader_ai_settings", Context.MODE_PRIVATE)
                .getString("worker_url", null)
                ?.takeIf { it.isNotBlank() }
                ?: DEFAULT_AI_WORKER_URL
        )
    }
    // Seed preferences with the project's official Worker URL on first use.
    LaunchedEffect(aiEndpoint) {
        context.getSharedPreferences("goodreader_ai_settings", Context.MODE_PRIVATE)
            .edit().putString("worker_url", aiEndpoint).apply()
    }
    var aiEndpointDraft by remember { mutableStateOf(aiEndpoint) }
    var aiSetupError by remember { mutableStateOf<String?>(null) }
    val aiScope = rememberCoroutineScope()

    fun beginAiRequest() {
        val endpoint = aiEndpoint.trim().trimEnd('/')
        if (endpoint.isBlank()) {
            aiEndpointDraft = aiEndpoint
            showAiSetup = true
            return
        }
        showAiSetup = false
        showAiDialog = true
        aiLoading = true
        aiAnswer = null
        aiError = null
        aiScope.launch {
            try {
                aiAnswer = AiInsightClient.ask(
                    endpoint = endpoint,
                    selectedText = aiSelection,
                    bookTitle = book.title,
                    nearbyContext = aiContext,
                )
            } catch (error: Exception) {
                aiError = error.message ?: "Could not reach GoodReader Insight. Check your connection and server URL."
            } finally {
                aiLoading = false
            }
        }
    }

    fun askAi(selectedText: String, nearbyContext: String) {
        aiSelection = selectedText.trim().take(700)
        aiContext = nearbyContext.trim().take(1600)
        aiError = null
        if (aiEndpoint.isBlank()) {
            aiEndpointDraft = ""
            aiSetupError = null
            showAiSetup = true
        } else {
            beginAiRequest()
        }
    }
    var fontPickerTarget by remember { mutableStateOf("english") }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val fontDir = java.io.File(context.filesDir, "reader-fonts").apply { mkdirs() }
                val sourceName = uri.displayName(context)?.substringAfterLast('/') ?: "custom-font.ttf"
                val extension = sourceName.substringAfterLast('.', "ttf").lowercase()
                require(extension in setOf("ttf", "otf")) { "Only TTF and OTF fonts are supported." }
                val fontRole = if (fontPickerTarget == "persian") "persian" else "english"
                val target = java.io.File(fontDir, "goodreader-$fontRole-font.$extension")
                val input = context.contentResolver.openInputStream(uri) ?: error("Could not open font file.")
                input.use { source -> target.outputStream().use { output -> source.copyTo(output) } }
                Typeface.createFromFile(target)
                val family = "custom:${target.absolutePath}"
                if (fontPickerTarget == "persian") {
                    onSettingsChange(settings.copy(persianFontFamily = family))
                } else {
                    onSettingsChange(settings.copy(fontFamily = family))
                }
            }.onFailure { error ->
                android.widget.Toast.makeText(context, error.message ?: "Could not load this font.", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    DisposableEffect(book.id, settings.keepScreenOn) {
        val window = view.context.findActivity()?.window
        if (settings.keepScreenOn) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { if (settings.keepScreenOn) window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    val readerWindow = view.context.findActivity()?.window
    val originalBrightness = remember(book.id) {
        readerWindow?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
    LaunchedEffect(book.id, settings.brightness) {
        readerWindow?.let {
            val params = it.attributes
            params.screenBrightness = settings.brightness.coerceIn(0.1f, 1f)
            it.attributes = params
        }
    }
    LaunchedEffect(book.id, settings.palette) {
        readerWindow?.let { window ->
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            val lightSystemBars = settings.palette != ReaderPalette.NIGHT
            controller.isAppearanceLightStatusBars = lightSystemBars
            controller.isAppearanceLightNavigationBars = lightSystemBars
        }
    }
    DisposableEffect(book.id) {
        onDispose {
            readerWindow?.let {
                val params = it.attributes
                params.screenBrightness = originalBrightness
                it.attributes = params
                val controller = WindowCompat.getInsetsController(it, it.decorView)
                controller.isAppearanceLightStatusBars = true
                controller.isAppearanceLightNavigationBars = true
            }
        }
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(book.title, fontSize = 15.sp, maxLines = 1, color = colors.foreground)
                        Text(book.format.uppercase(), fontSize = 9.sp, color = colors.secondary, letterSpacing = 1.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.foreground) }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showContents = true }, enabled = content?.chapters?.isNotEmpty() == true) {
                            Icon(Icons.Filled.MenuBook, contentDescription = "Table of contents", tint = colors.foreground)
                        }
                    }
                    IconButton(
                        onClick = { showSearch = true },
                        enabled = content?.text?.isNotEmpty() == true || book.format == "pdf",
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Search", tint = colors.foreground)
                    }
                    IconButton(onClick = { quoteDraft = ""; showQuoteDialog = true }, enabled = content?.text?.isNotEmpty() == true) {
                        Icon(Icons.Default.FormatQuote, contentDescription = "Create a quote", tint = BrandAccent)
                    }
                    Box {
                        IconButton(
                            onClick = {
                                if (book.bookmarked) showBookmarkMenu = true
                                else onBookmark(currentProgress)
                            },
                        ) {
                            Icon(
                                if (book.bookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = if (book.bookmarked) "Bookmark options" else "Save bookmark",
                                tint = BrandAccent,
                            )
                        }
                        DropdownMenu(
                            expanded = showBookmarkMenu,
                            onDismissRequest = { showBookmarkMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Go to saved bookmark") },
                                onClick = {
                                    seekProgress = book.bookmarkLocation
                                    currentProgress = book.bookmarkLocation
                                    seekVersion++
                                    onProgress(book.bookmarkLocation)
                                    showBookmarkMenu = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Update to current position") },
                                onClick = {
                                    onBookmark(currentProgress)
                                    showBookmarkMenu = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Remove bookmark") },
                                onClick = {
                                    onClearBookmark()
                                    showBookmarkMenu = false
                                },
                            )
                        }
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Reading settings", tint = colors.foreground)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
            )
        },
        bottomBar = {
            Surface(color = colors.background, tonalElevation = 0.dp) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Slider(
                        value = currentProgress.coerceIn(0f, 1f),
                        onValueChange = { currentProgress = it },
                        onValueChangeFinished = {
                            onProgress(currentProgress)
                            seekProgress = currentProgress
                            seekVersion++
                        },
                        modifier = Modifier.fillMaxWidth().height(22.dp),
                        colors = SliderDefaults.colors(thumbColor = BrandAccent, activeTrackColor = BrandAccent),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${(currentProgress * 100).roundToInt()}%", fontSize = 10.sp, color = colors.secondary)
                        Text(if (book.format == "pdf" || settings.mode == ReaderMode.PAGE) "Page mode" else "Scroll mode", fontSize = 10.sp, color = colors.secondary)
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).background(colors.background)) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = BrandAccent)
                content == null -> Text("This file is not ready to display.", Modifier.align(Alignment.Center), color = colors.foreground)
                content.format == "pdf" -> PdfReader(
                    uri = Uri.parse(book.uri),
                    initialProgress = book.progress,
                    seekProgress = seekProgress,
                    seekVersion = seekVersion,
                    jumpOffset = jumpOffset,
                    highlights = book.highlights,
                    searchQuery = pdfSearchQuery,
                    searchRequest = pdfSearchRequest,
                    colors = colors,
                    settings = settings,
                    onProgress = { currentProgress = it; onProgress(it) },
                    onSearchResult = { outcome ->
                        val match = outcome.match
                        if (match != null) {
                            jumpOffset = PdfOffsetCodec.encode(match.pageIndex, match.start)
                            searchMessage = "Match found on page ${match.pageIndex + 1}."
                        } else if (!outcome.hasExtractableText) {
                            searchMessage = "No selectable text was found. This may be a scanned PDF."
                        } else {
                            searchMessage = "No match found in this PDF."
                        }
                    },
                    onSearchError = { message -> searchMessage = message },
                    onHighlight = onHighlight,
                    onCreateNote = { start, end, quote ->
                        noteStart = start
                        noteEnd = end
                        noteQuote = quote
                        noteDraft = ""
                        showNoteEditor = true
                    },
                    onShareQuote = { quote ->
                        quoteDraft = quote
                        showQuoteDialog = true
                    },
                    onAskAI = { selectedText, nearbyContext -> askAi(selectedText, nearbyContext) },
                )
                else -> TextReader(
                    content = content,
                    settings = settings,
                    colors = colors,
                    initialProgress = book.progress,
                    jumpOffset = jumpOffset,
                    seekProgress = seekProgress,
                    seekVersion = seekVersion,
                    onProgress = { currentProgress = it; onProgress(it) },
                    highlights = book.highlights,
                    links = content.links,
                    onHighlight = onHighlight,
                    onCreateNote = { start, end, quote ->
                        noteStart = start
                        noteEnd = end
                        noteQuote = quote
                        noteDraft = ""
                        showNoteEditor = true
                    },
                    onShareQuote = { quote ->
                        quoteDraft = quote
                        showQuoteDialog = true
                    },
                    onAskAI = { selectedText, nearbyContext -> askAi(selectedText, nearbyContext) },
                    onLinkClick = { link ->
                        if (link.isFootnote) {
                            val start = link.targetOffset.coerceIn(0, content.text.length)
                            val paragraphEnd = content.text.indexOf("\n\n", start).let { if (it < 0) content.text.length else it }
                            footnoteDraft = content.text.substring(start, paragraphEnd.coerceAtMost(start + 900)).trim()
                            showFootnote = footnoteDraft.isNotBlank()
                        } else {
                            jumpOffset = link.targetOffset
                        }
                    },
                )
            }
        }
    }

    if (showNoteEditor) {
        AlertDialog(
            onDismissRequest = { showNoteEditor = false },
            title = { Text("Save reading note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (noteQuote.isNotBlank()) {
                        Text("“${noteQuote}”", color = colors.secondary, fontSize = 12.sp, maxLines = 4)
                    }
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 6,
                        label = { Text("Your note") },
                        placeholder = { Text("Write a thought, question or observation…") },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveNote(
                            BookNote(
                                start = noteStart,
                                end = noteEnd,
                                quote = noteQuote,
                                text = noteDraft.trim(),
                            )
                        )
                        showNoteEditor = false
                    },
                    enabled = noteDraft.isNotBlank(),
                ) { Text("Save note") }
            },
            dismissButton = { TextButton(onClick = { showNoteEditor = false }) { Text("Cancel") } },
        )
    }

    if (showQuoteDialog && content != null) {
        QuoteEditorDialog(
            initialQuote = quoteDraft,
            initialSource = book.title,
            onDismiss = { showQuoteDialog = false },
            onShare = { quote, source, background, font, fontSize, strokes ->
                runCatching {
                    shareQuoteStory(context, renderQuoteStory(quote, source, background, font, fontSize, strokes))
                }.onFailure { error ->
                    android.widget.Toast.makeText(context, error.message ?: "Could not share the quote image.", android.widget.Toast.LENGTH_LONG).show()
                }
                showQuoteDialog = false
            },
        )
    }

    if (showAiSetup) {
        AlertDialog(
            onDismissRequest = { showAiSetup = false },
            title = { Text("Connect GoodReader Insight") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "GoodReader Insight is already connected to the official Cloudflare service. You normally do not need to change this address.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = colors.foreground,
                    )
                    OutlinedTextField(
                        value = aiEndpointDraft,
                        onValueChange = { aiEndpointDraft = it; aiSetupError = null },
                        singleLine = true,
                        placeholder = { Text("https://goodreader-insight.your-account.workers.dev") },
                        label = { Text("AI service URL") },
                    )
                    Text(
                        "Only the selected text and a short nearby passage are sent. Your full book is never uploaded.",
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = colors.secondary,
                    )
                    aiSetupError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val candidate = aiEndpointDraft.trim().trimEnd('/')
                    val parsed = Uri.parse(candidate)
                    if (parsed.scheme.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()) {
                        aiEndpoint = candidate
                        context.getSharedPreferences("goodreader_ai_settings", Context.MODE_PRIVATE)
                            .edit().putString("worker_url", candidate).apply()
                        aiSetupError = null
                        showAiSetup = false
                        beginAiRequest()
                    } else {
                        aiSetupError = "Enter a valid HTTPS Worker address."
                    }
                }) { Text("Save & connect") }
            },
            dismissButton = {
                TextButton(onClick = { showAiSetup = false }) { Text("Cancel") }
            },
        )
    }

    if (showAiDialog) {
        AlertDialog(
            onDismissRequest = { if (!aiLoading) showAiDialog = false },
            title = {
                Column {
                    Text("GOODREADER INSIGHT", fontSize = 10.sp, letterSpacing = 1.6.sp, color = BrandAccent, fontWeight = FontWeight.Bold)
                    Text("A little more context", fontSize = 19.sp, color = colors.foreground)
                }
            },
            text = {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "“$aiSelection”",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.secondary,
                    )
                    when {
                        aiLoading -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = BrandAccent)
                                Text("Preparing an explanation…", fontSize = 12.sp, color = colors.foreground)
                            }
                        }
                        aiError != null -> {
                            Text(aiError.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 13.sp, lineHeight = 19.sp)
                            TextButton(onClick = { beginAiRequest() }) { Text("Try again") }
                        }
                        aiAnswer != null -> {
                            Text(aiAnswer!!.answer, fontSize = 14.sp, lineHeight = 22.sp, color = colors.foreground)
                            if (aiAnswer!!.sources.isNotEmpty()) {
                                Divider(color = colors.divider)
                                Text("SOURCES", fontSize = 10.sp, letterSpacing = 1.2.sp, color = colors.secondary, fontWeight = FontWeight.Bold)
                                aiAnswer!!.sources.take(5).forEach { source ->
                                    Text(
                                        source.title,
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            runCatching {
                                                val sourceUri = Uri.parse(source.url)
                                                if (sourceUri.scheme == "https") {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, sourceUri))
                                                }
                                            }
                                        }.padding(vertical = 3.dp),
                                        color = BrandAccent,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        "Only your selected phrase and a short nearby passage are sent for this explanation. The full book is not uploaded.",
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        color = colors.secondary,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAiDialog = false }, enabled = !aiLoading) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (!aiLoading) {
                        showAiDialog = false
                        aiEndpointDraft = aiEndpoint
                        aiSetupError = null
                        showAiSetup = true
                    }
                }, enabled = !aiLoading) { Text("Server settings") }
            },
        )
    }

    if (showFootnote) {
        AlertDialog(
            onDismissRequest = { showFootnote = false },
            title = { Text("Footnote") },
            text = { Text(footnoteDraft, color = colors.foreground, lineHeight = 21.sp) },
            confirmButton = { TextButton(onClick = { showFootnote = false }) { Text("Close") } },
        )
    }

    if (showSettings) {
        ReaderSettingsSheet(
            settings = settings,
            onChange = onSettingsChange,
            onPickPersianFont = {
                fontPickerTarget = "persian"
                fontPicker.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-opentype", "*/*"))
            },
            onPickEnglishFont = {
                fontPickerTarget = "english"
                fontPicker.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-opentype", "*/*"))
            },
            isPdf = book.format == "pdf",
            onDismiss = { showSettings = false },
        )
    }
    if (showSearch && content != null) {
        AlertDialog(
            onDismissRequest = { showSearch = false },
            title = { Text("Search in book") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it; searchMessage = null },
                        singleLine = true,
                        placeholder = { Text("Search phrase") },
                    )
                    searchMessage?.let { Text(it, color = colors.secondary, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        val term = searchText.trim()
                        if (term.isBlank()) {
                            searchMessage = "Enter a word or phrase to search."
                        } else if (book.format == "pdf") {
                            pdfSearchQuery = term
                            pdfSearchRequest++
                            searchMessage = "Searching PDF text…"
                        } else {
                            val startAt = if (jumpOffset >= 0) {
                                (jumpOffset + term.length).coerceAtMost(content.text.length)
                            } else {
                                (currentProgress * content.text.length).roundToInt().coerceIn(0, content.text.length)
                            }
                            val next = content.text.indexOf(term, startAt, ignoreCase = true)
                            val found = if (next >= 0) next else content.text.indexOf(term, 0, ignoreCase = true)
                            if (found >= 0) {
                                jumpOffset = found
                                searchMessage = "Match at character ${found + 1}."
                            } else {
                                searchMessage = "No match found in this book."
                            }
                        }
                    }) { Text("Find next") }
                    TextButton(onClick = { showSearch = false }) { Text("Done") }
                }
            },
            dismissButton = { TextButton(onClick = { showSearch = false }) { Text("Close") } },
        )
    }
    if (showContents && content != null) {
        AlertDialog(
            onDismissRequest = { showContents = false },
            title = { Text("Table of contents") },
            text = {
                LazyColumn(Modifier.height(340.dp)) {
                    items(content.chapters) { chapter ->
                        Text(chapter.title, Modifier.fillMaxWidth().clickable {
                            jumpOffset = chapter.startOffset
                            showContents = false
                        }.padding(vertical = 12.dp), color = colors.foreground)
                        Divider(color = colors.divider)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showContents = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun QuoteEditorDialog(
    initialQuote: String,
    initialSource: String,
    onDismiss: () -> Unit,
    onShare: (String, String, Int, String, Float, List<QuoteHighlightStroke>) -> Unit,
) {
    var quote by remember(initialQuote) { mutableStateOf(initialQuote) }
    var source by remember(initialSource) { mutableStateOf(initialSource) }
    var background by remember { mutableIntStateOf(0xFFF1EBDD.toInt()) }
    var font by remember { mutableStateOf("serif") }
    var fontSize by remember { mutableFloatStateOf(57f) }
    var highlighterEnabled by remember { mutableStateOf(false) }
    var brushColor by remember { mutableIntStateOf(0xFFFFD75E.toInt()) }
    var brushWidth by remember { mutableFloatStateOf(0.014f) }
    val strokes = remember(initialQuote, initialSource) { mutableStateListOf<QuoteHighlightStroke>() }
    var activeStroke by remember { mutableStateOf<QuoteHighlightStroke?>(null) }

    val backgrounds = listOf(
        "Paper" to 0xFFF1EBDD.toInt(),
        "Ivory" to 0xFFF8F5EC.toInt(),
        "Rose" to 0xFFEEDBDD.toInt(),
        "Olive" to 0xFF526252.toInt(),
        "Night" to 0xFF202824.toInt(),
    )
    val highlightColors = listOf(
        0xFFFFD75E.toInt(),
        0xFF9ED9A8.toInt(),
        0xFF87C8E8.toInt(),
        0xFFE8A9C3.toInt(),
    )

    val preview = remember(quote, source, background, font, fontSize) {
        renderQuoteStory(
            rawQuote = quote.ifBlank { "A passage worth keeping." },
            source = source,
            backgroundColor = background,
            fontStyle = font,
            fontSize = fontSize,
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = AppBackground,
            shape = RoundedCornerShape(0.dp),
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("QUOTE EDITOR", fontSize = 10.sp, letterSpacing = 1.8.sp, color = BrandAccent, fontWeight = FontWeight.Bold)
                        Text("Instagram Story", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = BrandInk)
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }

                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(292.dp), contentAlignment = Alignment.Center) {
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = "Instagram story preview",
                        modifier = Modifier.height(292.dp).aspectRatio(9f / 16f).clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.FillBounds,
                    )
                    val overlayModifier = if (highlighterEnabled) {
                        Modifier.pointerInput(highlighterEnabled, brushColor, brushWidth) {
                            detectDragGestures(
                                onDragStart = { point ->
                                    activeStroke = QuoteHighlightStroke(
                                        color = brushColor,
                                        width = brushWidth,
                                        points = listOf(point.x / size.width to point.y / size.height),
                                    )
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val current = activeStroke ?: return@detectDragGestures
                                    val point = change.position
                                    activeStroke = current.copy(
                                        points = current.points + (point.x / size.width to point.y / size.height),
                                    )
                                },
                                onDragEnd = {
                                    activeStroke?.let { strokes.add(it) }
                                    activeStroke = null
                                },
                                onDragCancel = {
                                    activeStroke = null
                                },
                            )
                        }
                    } else Modifier
                    Box(Modifier.height(292.dp).aspectRatio(9f / 16f).then(overlayModifier)) {
                        Canvas(Modifier.fillMaxSize()) {
                            (strokes.toList() + listOfNotNull(activeStroke)).forEach { stroke ->
                                val points = stroke.points
                                if (points.size == 1) {
                                    drawCircle(
                                        color = Color(stroke.color),
                                        radius = (stroke.width * size.width) / 2f,
                                        center = Offset(points[0].first * size.width, points[0].second * size.height),
                                    )
                                } else {
                                    points.zipWithNext().forEach { (start, end) ->
                                        drawLine(
                                            color = Color(stroke.color),
                                            start = Offset(start.first * size.width, start.second * size.height),
                                            end = Offset(end.first * size.width, end.second * size.height),
                                            strokeWidth = (stroke.width * size.width).coerceAtLeast(2.dp.toPx()),
                                            cap = StrokeCap.Round,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (highlighterEnabled) {
                        Text(
                            "DRAW ON THE STORY",
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
                                .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.62f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            color = Color.White,
                            fontSize = 9.sp,
                            letterSpacing = 1.sp,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    OutlinedTextField(
                        value = quote,
                        onValueChange = { quote = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Selected passage") },
                        placeholder = { Text("Edit the passage for your story") },
                        minLines = 3,
                        maxLines = 6,
                    )
                    OutlinedTextField(
                        value = source,
                        onValueChange = { source = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Book / source") },
                    )

                    Text("BACKGROUND", fontSize = 10.sp, letterSpacing = 1.3.sp, color = BrandAccent, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        backgrounds.forEach { (label, color) ->
                            FilterChip(
                                selected = background == color,
                                onClick = { background = color },
                                label = { Text(label, fontSize = 10.sp) },
                            )
                        }
                    }

                    Text("FONT", fontSize = 10.sp, letterSpacing = 1.3.sp, color = BrandAccent, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        FilterChip(selected = font == "serif", onClick = { font = "serif" }, label = { Text("Serif") })
                        FilterChip(selected = font == "sans", onClick = { font = "sans" }, label = { Text("Sans") })
                        FilterChip(selected = font == "mono", onClick = { font = "mono" }, label = { Text("Mono") })
                    }
                    Text("TEXT SIZE · ${fontSize.toInt()}", fontSize = 11.sp, color = BrandInk, fontWeight = FontWeight.SemiBold)
                    Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 42f..76f)

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("STORY HIGHLIGHTER", fontSize = 10.sp, letterSpacing = 1.3.sp, color = BrandAccent, fontWeight = FontWeight.Bold)
                            Text("Draw anywhere on the preview. These marks affect the shared image only.", fontSize = 10.sp, color = Color(0xFF77766F))
                        }
                        FilterChip(
                            selected = highlighterEnabled,
                            onClick = { highlighterEnabled = !highlighterEnabled; activeStroke = null },
                            label = { Text(if (highlighterEnabled) "Drawing on" else "Draw") },
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        highlightColors.forEach { color ->
                            Box(
                                Modifier.size(27.dp).clip(CircleShape)
                                    .background(Color(color))
                                    .then(
                                        if (brushColor == color) Modifier.padding(3.dp).background(Color.White, CircleShape)
                                        else Modifier,
                                    )
                                    .clickable { brushColor = color },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }) {
                            Text("Undo")
                        }
                        TextButton(onClick = { strokes.clear(); activeStroke = null }) {
                            Text("Clear marks")
                        }
                    }
                    Text("BRUSH WIDTH", fontSize = 10.sp, color = BrandInk, fontWeight = FontWeight.SemiBold)
                    Slider(value = brushWidth, onValueChange = { brushWidth = it }, valueRange = 0.006f..0.035f)
                }

                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        onShare(
                            quote.ifBlank { "A passage worth keeping." },
                            source,
                            background,
                            font,
                            fontSize,
                            strokes.toList() + listOfNotNull(activeStroke),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    enabled = quote.isNotBlank(),
                ) {
                    Text("Share to Instagram Story")
                }
            }
        }
    }
}

@Composable
private fun TextReader(
    content: LoadedBook,
    settings: ReaderSettings,
    colors: ReaderColors,
    initialProgress: Float,
    jumpOffset: Int,
    seekProgress: Float,
    seekVersion: Int,
    onProgress: (Float) -> Unit,
    highlights: List<HighlightRange>,
    links: List<BookLink>,
    onHighlight: (Int, Int, Long) -> Unit,
    onCreateNote: (Int, Int, String) -> Unit,
    onShareQuote: (String) -> Unit,
    onAskAI: (String, String) -> Unit,
    onLinkClick: (BookLink) -> Unit,
) {
    val density = LocalDensity.current
    val englishTypeface = remember(settings.fontFamily) { typefaceForSetting(settings.fontFamily) }
    val persianTypeface = remember(settings.persianFontFamily) { typefaceForSetting(settings.persianFontFamily) }
    val englishFontFamily = remember(settings.fontFamily) { fontFamilyForSetting(settings.fontFamily) }
    val persianFontFamily = remember(settings.persianFontFamily) { fontFamilyForSetting(settings.persianFontFamily) }
    val textStyle = TextStyle(
        fontFamily = englishFontFamily,
        fontSize = settings.fontSize.sp,
        lineHeight = (settings.fontSize * settings.lineSpacing).sp,
        color = colors.foreground,
        textAlign = TextAlign.Justify,
        textDirection = TextDirection.Content,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val isRtl = remember(content.text) { isRtlBook(content.text) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pageWidthPx = with(density) {
            (maxWidth - 36.dp - settings.pageMargin.dp * 2).toPx().roundToInt().coerceAtLeast(160)
        }
        val pageHeightPx = with(density) {
            (maxHeight - 100.dp).toPx().roundToInt().coerceAtLeast(220)
        }
        val pagesState = produceState(
            initialValue = emptyList<TextPage>(),
            content.text,
            settings.fontSize,
            settings.lineSpacing,
            settings.fontFamily,
            settings.persianFontFamily,
            settings.mode,
            pageWidthPx,
            pageHeightPx,
            density.density,
            isRtl,
        ) {
            value = if (settings.mode == ReaderMode.PAGE) {
                withContext(Dispatchers.Default) {
                    paginateText(
                        text = content.text,
                        fontSizeSp = settings.fontSize,
                        lineSpacing = settings.lineSpacing,
                        widthPx = pageWidthPx,
                        heightPx = pageHeightPx,
                        typeface = englishTypeface,
                        persianTypeface = persianTypeface,
                        density = density.density,
                        isRtl = isRtl,
                    )
                }
            } else {
                // Scroll mode renders one continuous text view and does not need page layout.
                emptyList()
            }
        }
        val pages = pagesState.value
        val startPage = remember(pages.size) {
            (initialProgress.coerceIn(0f, 1f) * (pages.size - 1).coerceAtLeast(0)).roundToInt()
        }
        val pagerState = rememberPagerState(initialPage = startPage) { pages.size.coerceAtLeast(1) }
        var initialPageApplied by remember(content.text) { mutableStateOf(false) }
        val scrollState = rememberLazyListState()
        var fullTextView by remember(content.text, settings.fontSize, settings.lineSpacing, settings.fontFamily) {
            mutableStateOf<SelectableReaderTextView?>(null)
        }
        var selectedRange by remember(content.text) { mutableStateOf<HighlightRange?>(null) }
        var selectedQuote by remember(content.text) { mutableStateOf("") }
        var clearSelection by remember(content.text) { mutableStateOf<(() -> Unit)?>(null) }

        LaunchedEffect(
            settings.fontSize,
            settings.lineSpacing,
            settings.fontFamily,
            settings.persianFontFamily,
            pageWidthPx,
            pageHeightPx,
            density.density,
        ) {
            initialPageApplied = false
        }
        LaunchedEffect(pages.size, initialProgress, settings.mode, initialPageApplied) {
            if (settings.mode == ReaderMode.PAGE && pages.isNotEmpty() && !initialPageApplied) {
                pagerState.scrollToPage(startPage)
                initialPageApplied = true
            }
        }
        LaunchedEffect(pagerState.currentPage, pages.size, settings.mode, initialPageApplied) {
            if (settings.mode == ReaderMode.PAGE && pages.isNotEmpty() && initialPageApplied) {
                onProgress(pagerState.currentPage.toFloat() / (pages.size - 1).coerceAtLeast(1))
            }
        }
        LaunchedEffect(
            settings.mode,
            pages.size,
            content.text.length,
            settings.fontSize,
            settings.lineSpacing,
            settings.fontFamily,
            settings.persianFontFamily,
        ) {
            if (settings.mode == ReaderMode.SCROLL && initialProgress > 0f) {
                withFrameNanos { }
                val info = scrollState.layoutInfo
                val item = info.visibleItemsInfo.firstOrNull()
                if (item != null) {
                    val maxScroll = (item.size - (info.viewportEndOffset - info.viewportStartOffset)).coerceAtLeast(0)
                    scrollState.scrollToItem(0, (initialProgress.coerceIn(0f, 1f) * maxScroll).roundToInt())
                }
            }
        }
        LaunchedEffect(jumpOffset, pages.size, settings.mode, content.text) {
            if (jumpOffset >= 0 && (settings.mode == ReaderMode.SCROLL || pages.isNotEmpty())) {
                if (settings.mode == ReaderMode.PAGE) {
                    val target = pages.indexOfFirst { jumpOffset >= it.start && jumpOffset < it.end }
                        .let { if (it < 0) pages.lastIndex.coerceAtLeast(0) else it }
                    pagerState.scrollToPage(target)
                } else {
                    val textView = snapshotFlow { fullTextView }.filterNotNull().first()
                    withFrameNanos { }
                    val layout = textView.layout ?: return@LaunchedEffect
                    val offset = jumpOffset.coerceIn(0, content.text.length)
                    val line = layout.getLineForOffset(offset)
                    scrollState.scrollToItem(0, layout.getLineTop(line).coerceAtLeast(0))
                }
            }
        }
        LaunchedEffect(seekVersion, settings.mode, pages.size) {
            if (seekVersion > 0) {
                if (settings.mode == ReaderMode.PAGE) {
                    pagerState.scrollToPage((seekProgress.coerceIn(0f, 1f) * (pages.size - 1).coerceAtLeast(0)).roundToInt())
                } else {
                    withFrameNanos { }
                    val info = scrollState.layoutInfo
                    val item = info.visibleItemsInfo.firstOrNull()
                    if (item != null) {
                        val maxScroll = (item.size - (info.viewportEndOffset - info.viewportStartOffset)).coerceAtLeast(0)
                        scrollState.scrollToItem(0, (seekProgress.coerceIn(0f, 1f) * maxScroll).roundToInt())
                    }
                }
            }
        }
        LaunchedEffect(settings.mode, scrollState, content.text.length) {
            if (settings.mode == ReaderMode.SCROLL) {
                var lastPercent = -1
                snapshotFlow {
                    val info = scrollState.layoutInfo
                    Triple(
                        scrollState.firstVisibleItemScrollOffset,
                        info.visibleItemsInfo.firstOrNull()?.size ?: 0,
                        (info.viewportEndOffset - info.viewportStartOffset),
                    )
                }.collect { (offset, itemHeight, viewportHeight) ->
                    if (itemHeight > 0) {
                        val maxScroll = (itemHeight - viewportHeight).coerceAtLeast(1)
                        val percent = (offset.toFloat() / maxScroll).coerceIn(0f, 1f).times(100).roundToInt()
                        if (percent != lastPercent) {
                            lastPercent = percent
                            onProgress(percent / 100f)
                        }
                    }
                }
            }
        }

        if (settings.mode == ReaderMode.PAGE) {
            Box(Modifier.fillMaxSize()) {
                if (pages.isEmpty()) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center), color = BrandAccent)
                } else HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    pageSpacing = 14.dp,
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    reverseLayout = isRtl,
                ) { page ->
                    val currentPage = pages.getOrNull(page)
                    Card(
                        Modifier.fillMaxSize().padding(vertical = 18.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.background),
                        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
                    ) {
                        Column(Modifier.fillMaxSize().padding(
                            horizontal = settings.pageMargin.dp,
                            vertical = 28.dp,
                        )) {
                            val pageText = currentPage?.text.orEmpty()
                            SelectableReaderText(
                                annotatedText = linkedText(pageText, highlights, links, currentPage?.start ?: 0, persianFontFamily),
                                baseOffset = currentPage?.start ?: 0,
                                style = textStyle,
                                englishTypeface = englishTypeface,
                                persianTypeface = persianTypeface,
                                isRtl = isRtl,
                                lineSpacing = settings.lineSpacing,
                                modifier = Modifier.fillMaxWidth(),
                                onLinkClick = onLinkClick,
                                onTextLayout = {},
                                onSelection = { start, end, quote, clear ->
                                    if (start >= 0 && end > start) {
                                        selectedRange = HighlightRange(start, end)
                                        selectedQuote = quote
                                        clearSelection = clear
                                    } else {
                                        selectedRange = null
                                        selectedQuote = ""
                                        clearSelection = null
                                    }
                                },
                            )
                        }
                    }
                }
                Surface(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = colors.background.copy(alpha = 0.94f),
                    shadowElevation = 3.dp,
                ) {
                    Text(
                        "PAGE ${pagerState.currentPage + 1}  /  ${pages.size}",
                        Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        fontSize = 10.sp, letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.SemiBold, color = colors.secondary,
                    )
                }
            }
        } else {
            LazyColumn(
                state = scrollState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = settings.pageMargin.dp,
                    end = settings.pageMargin.dp,
                    top = 30.dp,
                    bottom = 36.dp,
                ),
            ) {
                item {
                    SelectableReaderText(
                        annotatedText = linkedText(content.text, highlights, links, 0, persianFontFamily),
                        baseOffset = 0,
                        style = textStyle,
                        englishTypeface = englishTypeface,
                        persianTypeface = persianTypeface,
                        isRtl = isRtl,
                        lineSpacing = settings.lineSpacing,
                        modifier = Modifier.fillMaxWidth(),
                        onLinkClick = onLinkClick,
                        onTextLayout = { fullTextView = it },
                        onSelection = { start, end, quote, clear ->
                            if (start >= 0 && end > start) {
                                selectedRange = HighlightRange(start, end)
                                selectedQuote = quote
                                clearSelection = clear
                            } else {
                                selectedRange = null
                                selectedQuote = ""
                                clearSelection = null
                            }
                        },
                    )
                }
            }
        }

        val activeSelection = selectedRange
        if (activeSelection != null && selectedQuote.isNotBlank()) {
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).padding(
                    start = 10.dp,
                    end = 10.dp,
                    bottom = if (settings.mode == ReaderMode.PAGE) 50.dp else 10.dp,
                    top = 10.dp,
                ),
                shape = RoundedCornerShape(24.dp),
                color = if (settings.palette == ReaderPalette.NIGHT) Color(0xFF25272C) else Color.White,
                shadowElevation = 9.dp,
                tonalElevation = 3.dp,
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Highlight", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.foreground)
                    HighlightColors.forEach { (value, tint) ->
                        Box(
                            Modifier.size(25.dp).clip(CircleShape).background(tint)
                                .clickable {
                                    onHighlight(activeSelection.start, activeSelection.end, value)
                                    clearSelection?.invoke()
                                    selectedRange = null
                                    selectedQuote = ""
                                    clearSelection = null
                                },
                        )
                    }
                    Box(Modifier.width(1.dp).height(24.dp).background(colors.divider))
                    TextButton(onClick = {
                        onCreateNote(activeSelection.start, activeSelection.end, selectedQuote)
                        clearSelection?.invoke()
                        selectedRange = null
                        selectedQuote = ""
                        clearSelection = null
                    }) {
                        Text("Note", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = {
                        val excerptStart = (activeSelection.start - 280).coerceAtLeast(0)
                        val excerptEnd = (activeSelection.end + 280).coerceAtMost(content.text.length)
                        val excerpt = content.text.substring(excerptStart, excerptEnd)
                        onAskAI(selectedQuote, excerpt)
                        clearSelection?.invoke()
                        selectedRange = null
                        selectedQuote = ""
                        clearSelection = null
                    }) {
                        Text("Ask AI", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { onShareQuote(selectedQuote) }) {
                        Text("Instagram", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}


private class ReaderTypefaceSpan(private val typeface: Typeface) : MetricAffectingSpan() {
    override fun updateMeasureState(textPaint: TextPaint) {
        textPaint.typeface = typeface
    }

    override fun updateDrawState(textPaint: TextPaint) {
        textPaint.typeface = typeface
    }
}

private data class TextPage(val start: Int, val end: Int, val text: String)

private fun paginateText(
    text: String,
    fontSizeSp: Float,
    lineSpacing: Float,
    widthPx: Int,
    heightPx: Int,
    typeface: Typeface,
    persianTypeface: Typeface,
    density: Float,
    isRtl: Boolean,
): List<TextPage> {
    if (text.isBlank()) return listOf(TextPage(0, 0, ""))
    val paint = TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textSize = fontSizeSp * density
        this.typeface = typeface
        isSubpixelText = true
    }
    val measuredText = SpannableString(text)
    var arabicRunStart = -1
    for (index in text.indices) {
        val script = Character.UnicodeScript.of(text[index].code)
        if (script == Character.UnicodeScript.ARABIC && arabicRunStart < 0) {
            arabicRunStart = index
        } else if (script == Character.UnicodeScript.LATIN && arabicRunStart >= 0) {
            measuredText.setSpan(ReaderTypefaceSpan(persianTypeface), arabicRunStart, index, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            arabicRunStart = -1
        }
    }
    if (arabicRunStart >= 0) {
        measuredText.setSpan(ReaderTypefaceSpan(persianTypeface), arabicRunStart, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    val pages = mutableListOf<TextPage>()
    var start = 0
    while (start < text.length) {
        val windowEnd = (start + 9000).coerceAtMost(text.length)
        val layout = StaticLayout.Builder.obtain(measuredText, start, windowEnd, paint, widthPx.coerceAtLeast(120))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(if (isRtl) TextDirectionHeuristics.FIRSTSTRONG_RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR)
            .setLineSpacing(0f, lineSpacing)
            .setIncludePad(true)
            .setUseLineSpacingFromFallbacks(true)
            .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NORMAL)
            .setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
            .build()
        var lastFitLine = -1
        for (line in 0 until layout.lineCount) {
            val lineBottom = layout.getLineBottom(line) - layout.getLineTop(0)
            if (lineBottom <= heightPx) lastFitLine = line else break
        }
        if (lastFitLine < 0) lastFitLine = 0
        var end = layout.getLineEnd(lastFitLine)
        if (end <= start) end = (start + 1).coerceAtMost(text.length)
        end = end.coerceAtMost(text.length)
        pages += TextPage(start, end, text.substring(start, end))
        start = end
    }
    return pages.ifEmpty { listOf(TextPage(0, text.length, text)) }
}

private fun isRtlBook(text: String): Boolean {
    var rtlLetters = 0
    var latinLetters = 0
    for (character in text) {
        if (!character.isLetter()) continue
        when (Character.UnicodeScript.of(character.code)) {
            Character.UnicodeScript.ARABIC, Character.UnicodeScript.HEBREW -> rtlLetters++
            Character.UnicodeScript.LATIN -> latinLetters++
            else -> Unit
        }
        if (rtlLetters + latinLetters >= 1200) break
    }
    return rtlLetters > latinLetters && rtlLetters >= 35
}

private fun typefaceForSetting(setting: String): Typeface = when {
    setting == "sans" || setting == "arabic-sans" -> Typeface.create("sans-serif", Typeface.NORMAL)
    setting == "mono" -> Typeface.create("monospace", Typeface.NORMAL)
    setting == "naskh" -> Typeface.create("serif", Typeface.NORMAL)
    setting.startsWith("custom:") -> runCatching {
        Typeface.createFromFile(setting.removePrefix("custom:"))
    }.getOrDefault(Typeface.DEFAULT)
    else -> Typeface.DEFAULT
}

private fun fontFamilyForSetting(setting: String): FontFamily = when {
    setting == "sans" || setting == "arabic-sans" -> FontFamily.SansSerif
    setting == "mono" -> FontFamily.Monospace
    setting == "naskh" -> FontFamily(Typeface.create("serif", Typeface.NORMAL))
    setting.startsWith("custom:") -> runCatching {
        FontFamily(Typeface.createFromFile(setting.removePrefix("custom:")))
    }.getOrDefault(FontFamily.Default)
    else -> FontFamily.Default
}

private class PdfSession(private val descriptor: ParcelFileDescriptor, private val renderer: PdfRenderer) : Closeable {
    val pageCount: Int get() = renderer.pageCount

    fun render(pageIndex: Int, desiredWidth: Int): Bitmap {
        val page = renderer.openPage(pageIndex.coerceIn(0, renderer.pageCount - 1))
        try {
            val width = desiredWidth.coerceIn(480, 1800)
            val height = (width.toFloat() * page.height / page.width).roundToInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bitmap
        } finally {
            page.close()
        }
    }

    override fun close() {
        runCatching { renderer.close() }
        runCatching { descriptor.close() }
    }
}

@Composable
private fun PdfReader(
    uri: Uri,
    initialProgress: Float,
    seekProgress: Float,
    seekVersion: Int,
    jumpOffset: Int,
    highlights: List<HighlightRange>,
    searchQuery: String,
    searchRequest: Int,
    colors: ReaderColors,
    settings: ReaderSettings,
    onProgress: (Float) -> Unit,
    onSearchResult: (PdfSearchOutcome) -> Unit,
    onSearchError: (String) -> Unit,
    onHighlight: (Int, Int, Long) -> Unit,
    onCreateNote: (Int, Int, String) -> Unit,
    onShareQuote: (String) -> Unit,
    onAskAI: (String, String) -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val sessionState = remember(uri) { mutableStateOf<PdfSession?>(null) }
    var pageCount by remember(uri) { mutableIntStateOf(0) }
    var pageIndex by remember(uri) { mutableIntStateOf(0) }
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var pdfError by remember(uri) { mutableStateOf<String?>(null) }
    var dragAmount by remember { mutableFloatStateOf(0f) }
    var zoom by remember(uri, pageIndex) { mutableFloatStateOf(1f) }
    var panX by remember(uri, pageIndex) { mutableFloatStateOf(0f) }
    var panY by remember(uri, pageIndex) { mutableFloatStateOf(0f) }

    // PDFBox is initialized lazily by PdfTextSession. Merely opening a PDF continues
    // using the existing PdfRenderer path and does not parse the document text.
    val textSession = remember(uri) { PdfTextSession(context, uri) }
    var textPage by remember(uri) { mutableStateOf<PdfTextPage?>(null) }
    var requestedTextPage by remember(uri) { mutableIntStateOf(-1) }
    var textLoadingPage by remember(uri) { mutableIntStateOf(-1) }
    var textError by remember(uri) { mutableStateOf<String?>(null) }
    var textErrorPage by remember(uri) { mutableIntStateOf(-1) }
    var searchMatch by remember(uri) { mutableStateOf<PdfSearchMatch?>(null) }
    var isSearching by remember(uri) { mutableStateOf(false) }
    var lastSearchQuery by remember(uri) { mutableStateOf("") }
    var lastSearchMatch by remember(uri) { mutableStateOf<PdfSearchMatch?>(null) }
    val latestSearchQuery by rememberUpdatedState(searchQuery)

    fun requestTextPage(targetPage: Int) {
        if (targetPage !in 0 until pageCount) return
        if (textPage?.pageIndex == targetPage) return
        if (requestedTextPage == targetPage || textLoadingPage == targetPage) return
        textError = null
        textErrorPage = -1
        requestedTextPage = targetPage
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextZoom = (zoom * zoomChange).coerceIn(1f, 4f)
        zoom = nextZoom
        if (nextZoom > 1f) {
            panX = (panX + panChange.x).coerceIn(-650f, 650f)
            panY = (panY + panChange.y).coerceIn(-900f, 900f)
        } else {
            panX = 0f
            panY = 0f
        }
    }
    val density = LocalDensity.current
    val desiredWidth = with(density) { (configuration.screenWidthDp.dp.toPx() * 1.7f).roundToInt() }
    val pdfColorFilter = remember(settings.palette, settings.warmth, colors.background) {
        if (settings.palette == ReaderPalette.NIGHT) {
            ColorFilter.colorMatrix(
                ColorMatrix(floatArrayOf(
                    -1f, 0f, 0f, 0f, 1f,
                    0f, -1f, 0f, 0f, 1f,
                    0f, 0f, -1f, 0f, 1f,
                    0f, 0f, 0f, 1f, 0f,
                )),
            )
        } else {
            ColorFilter.tint(colors.background, BlendMode.Multiply)
        }
    }

    LaunchedEffect(uri) {
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: throw IllegalArgumentException("Could not open PDF.")
                try {
                    PdfSession(descriptor, PdfRenderer(descriptor))
                } catch (error: Exception) {
                    descriptor.close()
                    throw error
                }
            }
        }
        result.onSuccess { session ->
            sessionState.value = session
            pageCount = session.pageCount
            if (pageCount == 0) pdfError = "This PDF has no displayable pages."
            pageIndex = (initialProgress.coerceIn(0f, 1f) * (pageCount - 1).coerceAtLeast(0)).roundToInt()
        }.onFailure { error -> pdfError = error.message ?: "Could not open PDF." }
    }

    LaunchedEffect(seekVersion, pageCount) {
        if (seekVersion > 0 && pageCount > 0) {
            pageIndex = (seekProgress.coerceIn(0f, 1f) * (pageCount - 1)).roundToInt()
        }
    }

    // Reopen a saved PDF note or search hit using its virtual page/character offset.
    LaunchedEffect(jumpOffset, pageCount) {
        if (jumpOffset >= 0 && pageCount > 0) {
            val targetPage = PdfOffsetCodec.pageIndex(jumpOffset)
            if (targetPage in 0 until pageCount) {
                pageIndex = targetPage
                requestTextPage(targetPage)
            }
        }
    }

    // Persisted highlights need text geometry only for the page that is visible.
    LaunchedEffect(pageIndex, highlights, pageCount) {
        if (highlights.any { it.end > it.start && PdfOffsetCodec.pageIndex(it.start) == pageIndex }) {
            requestTextPage(pageIndex)
        }
    }

    LaunchedEffect(requestedTextPage) {
        val target = requestedTextPage
        if (target !in 0 until pageCount) return@LaunchedEffect
        textLoadingPage = target
        textError = null
        textErrorPage = -1
        try {
            textPage = textSession.loadPage(target)
        } catch (error: Exception) {
            textError = error.message ?: "Could not extract text from this PDF page."
            textErrorPage = target
        } finally {
            if (requestedTextPage == target) requestedTextPage = -1
            if (textLoadingPage == target) textLoadingPage = -1
        }
    }

    // PDF text search proceeds one page at a time; no text extraction happens on open.
    LaunchedEffect(searchRequest, pageCount) {
        if (searchRequest <= 0 || pageCount <= 0) return@LaunchedEffect
        val query = latestSearchQuery.trim()
        if (query.isBlank()) return@LaunchedEffect
        isSearching = true
        try {
            val startOffset = if (lastSearchQuery == query && lastSearchMatch?.pageIndex == pageIndex) {
                lastSearchMatch?.end
            } else null
            val outcome = textSession.findNext(query, pageIndex, startOffset)
            lastSearchQuery = query
            lastSearchMatch = outcome.match
            searchMatch = outcome.match
            outcome.match?.let { match ->
                pageIndex = match.pageIndex
                requestTextPage(match.pageIndex)
            }
            onSearchResult(outcome)
        } catch (error: Exception) {
            onSearchError(error.message ?: "Could not search this PDF.")
        } finally {
            isSearching = false
        }
    }

    val latestSession by rememberUpdatedState(sessionState.value)
    DisposableEffect(uri) {
        onDispose { latestSession?.close() }
    }
    DisposableEffect(textSession) {
        onDispose { textSession.close() }
    }

    LaunchedEffect(sessionState.value, pageIndex, desiredWidth) {
        val session = sessionState.value ?: return@LaunchedEffect
        val result = runCatching { withContext(Dispatchers.IO) { session.render(pageIndex, desiredWidth) } }
        result.onSuccess { rendered ->
            bitmap = rendered
            pdfError = null
            onProgress(pageIndex.toFloat() / (pageCount - 1).coerceAtLeast(1))
        }.onFailure { error -> pdfError = error.message ?: "Could not render this PDF page." }
    }

    Box(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .transformable(state = transformState)
            .pointerInput(pageIndex, pageCount, zoom) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, amount -> dragAmount += amount },
                    onDragEnd = {
                        if (zoom <= 1.01f) {
                            if (dragAmount < -55f) pageIndex = (pageIndex + 1).coerceAtMost(pageCount - 1)
                            if (dragAmount > 55f) pageIndex = (pageIndex - 1).coerceAtLeast(0)
                        }
                        dragAmount = 0f
                    },
                    onDragCancel = { dragAmount = 0f },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (pdfError != null) {
            Text(pdfError.orEmpty(), color = colors.foreground, modifier = Modifier.align(Alignment.Center).padding(24.dp))
        } else if (image == null) {
            CircularProgressIndicator(color = BrandAccent)
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = zoom,
                        scaleY = zoom,
                        translationX = panX,
                        translationY = panY,
                    ),
            ) {
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = "Page ${pageIndex + 1} of PDF",
                    modifier = Modifier.fillMaxSize(),
                    colorFilter = pdfColorFilter,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                )
                PdfTextInteractionOverlay(
                    pageIndex = pageIndex,
                    bitmap = image,
                    pageText = textPage,
                    isPreparing = textLoadingPage == pageIndex || isSearching,
                    textError = textError.takeIf { textErrorPage == pageIndex },
                    highlights = highlights,
                    searchMatch = searchMatch,
                    foreground = colors.foreground,
                    secondary = colors.secondary,
                    divider = colors.divider,
                    barBackground = colors.background,
                    onRequestText = ::requestTextPage,
                    onHighlight = onHighlight,
                    onCreateNote = onCreateNote,
                    onShareQuote = onShareQuote,
                    onAskAI = onAskAI,
                )
            }
        }

        Text(
            "${pageIndex + 1} / ${pageCount.coerceAtLeast(1)}",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.background.copy(alpha = 0.88f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            color = colors.secondary,
            fontSize = 11.sp,
        )
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
            TextButtonLike(text = "‹", onClick = { pageIndex = (pageIndex + 1).coerceAtMost(pageCount - 1) })
        }
        Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
            TextButtonLike(text = "›", onClick = { pageIndex = (pageIndex - 1).coerceAtLeast(0) })
        }
    }
}

@Composable
private fun TextButtonLike(text: String, onClick: () -> Unit) {
    Box(Modifier.size(38.dp).clip(CircleShape).background(Color(0xFFE8E1D8).copy(alpha = 0.8f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Text(text, fontSize = 25.sp, color = BrandInk)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderSettingsSheet(
    settings: ReaderSettings,
    onChange: (ReaderSettings) -> Unit,
    onPickPersianFont: () -> Unit,
    onPickEnglishFont: () -> Unit,
    isPdf: Boolean,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 30.dp)) {
            Text("Reading settings", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = BrandInk)
            Spacer(Modifier.height(18.dp))
            SettingLabel("Reading mode")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = settings.mode == ReaderMode.PAGE, onClick = { onChange(settings.copy(mode = ReaderMode.PAGE)) }, label = { Text("Page mode") })
                FilterChip(selected = settings.mode == ReaderMode.SCROLL, enabled = !isPdf, onClick = { onChange(settings.copy(mode = ReaderMode.SCROLL)) }, label = { Text("Scroll mode") })
            }
            if (isPdf) {
                Text(
                    "Original PDF layout is preserved. Its embedded typography cannot be changed here; text reflow is a separate optional mode.",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = Color(0xFF777168),
                )
            }
            Spacer(Modifier.height(12.dp))
            SettingLabel("Text size · ${settings.fontSize.roundToInt()}")
            Slider(value = settings.fontSize, onValueChange = { onChange(settings.copy(fontSize = it)) }, enabled = !isPdf, valueRange = 14f..36f, steps = 21)
            SettingLabel("Persian typeface")
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterChip(selected = settings.persianFontFamily == "naskh", onClick = { onChange(settings.copy(persianFontFamily = "naskh")) }, enabled = !isPdf, label = { Text("Naskh") })
                FilterChip(selected = settings.persianFontFamily == "arabic-sans", onClick = { onChange(settings.copy(persianFontFamily = "arabic-sans")) }, enabled = !isPdf, label = { Text("Arabic Sans") })
                FilterChip(selected = settings.persianFontFamily == "system", onClick = { onChange(settings.copy(persianFontFamily = "system")) }, enabled = !isPdf, label = { Text("System") })
            }
            OutlinedButton(onClick = onPickPersianFont, enabled = !isPdf, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Text(if (settings.persianFontFamily.startsWith("custom:")) "Change Persian font" else "Import Persian font (TTF / OTF)")
            }
            Spacer(Modifier.height(10.dp))
            SettingLabel("English / Latin typeface")
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterChip(selected = settings.fontFamily == "serif", onClick = { onChange(settings.copy(fontFamily = "serif")) }, enabled = !isPdf, label = { Text("Serif") })
                FilterChip(selected = settings.fontFamily == "sans", onClick = { onChange(settings.copy(fontFamily = "sans")) }, enabled = !isPdf, label = { Text("Sans") })
                FilterChip(selected = settings.fontFamily == "mono", onClick = { onChange(settings.copy(fontFamily = "mono")) }, enabled = !isPdf, label = { Text("Mono") })
            }
            OutlinedButton(onClick = onPickEnglishFont, enabled = !isPdf, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Text(if (settings.fontFamily.startsWith("custom:")) "Change English font" else "Import English font (TTF / OTF)")
            }
            Spacer(Modifier.height(10.dp))
            SettingLabel("Line spacing · ${String.format("%.1f", settings.lineSpacing)}")
            Slider(value = settings.lineSpacing, onValueChange = { onChange(settings.copy(lineSpacing = it)) }, enabled = !isPdf, valueRange = 1.25f..2.2f)
            SettingLabel("Page margin · ${settings.pageMargin.roundToInt()}")
            Slider(value = settings.pageMargin, onValueChange = { onChange(settings.copy(pageMargin = it)) }, valueRange = 8f..42f)
            Spacer(Modifier.height(8.dp))
            SettingLabel("Page theme")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaletteChip("White", ReaderPalette.WHITE, settings.palette) { onChange(settings.copy(palette = it)) }
                PaletteChip("Paper", ReaderPalette.PAPER, settings.palette) { onChange(settings.copy(palette = it)) }
                PaletteChip("Sepia", ReaderPalette.SEPIA, settings.palette) { onChange(settings.copy(palette = it)) }
                PaletteChip("Night", ReaderPalette.NIGHT, settings.palette) { onChange(settings.copy(palette = it)) }
            }
            SettingLabel("Page warmth · ${(settings.warmth * 100).roundToInt()}%")
            Slider(value = settings.warmth, onValueChange = { onChange(settings.copy(warmth = it)) }, valueRange = 0f..1f)
            SettingLabel("Page brightness · ${(settings.brightness * 100).roundToInt()}%")
            Slider(value = settings.brightness, onValueChange = { onChange(settings.copy(brightness = it)) }, valueRange = 0.1f..1f)
            Spacer(Modifier.height(10.dp))
            Text("System fonts and custom TTF / OTF files are supported.",
                color = Color(0xFF777168), fontSize = 12.sp, lineHeight = 18.sp)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Keep screen on while reading", fontSize = 13.sp, color = BrandInk)
                Switch(checked = settings.keepScreenOn, onCheckedChange = { onChange(settings.copy(keepScreenOn = it)) })
            }
            Spacer(Modifier.height(14.dp))
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) { Text("Done") }
        }
    }
}

@Composable
private fun SettingLabel(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BrandInk)
    Spacer(Modifier.height(3.dp))
}

@Composable
private fun PaletteChip(label: String, palette: ReaderPalette, selected: ReaderPalette, onClick: (ReaderPalette) -> Unit) {
    FilterChip(selected = palette == selected, onClick = { onClick(palette) }, label = { Text(label, fontSize = 11.sp) })
}

private fun loadSettings(context: Context): ReaderSettings {
    val prefs = context.getSharedPreferences("goodreader_settings", Context.MODE_PRIVATE)
    return ReaderSettings(
        fontSize = prefs.getFloat("fontSize", 21f),
        fontFamily = prefs.getString("fontFamily", "serif") ?: "serif",
        persianFontFamily = prefs.getString("persianFontFamily", "naskh") ?: "naskh",
        lineSpacing = prefs.getFloat("lineSpacing", 1.75f),
        pageMargin = prefs.getFloat("pageMargin", 22f),
        palette = runCatching { ReaderPalette.valueOf(prefs.getString("palette", "PAPER") ?: "PAPER") }.getOrDefault(ReaderPalette.PAPER),
        warmth = prefs.getFloat("warmth", 0.22f),
        brightness = prefs.getFloat("brightness", 0.9f),
        mode = runCatching { ReaderMode.valueOf(prefs.getString("mode", "PAGE") ?: "PAGE") }.getOrDefault(ReaderMode.PAGE),
        keepScreenOn = prefs.getBoolean("keepScreenOn", true),
    )
}

private fun saveSettings(context: Context, settings: ReaderSettings) {
    context.getSharedPreferences("goodreader_settings", Context.MODE_PRIVATE).edit()
        .putFloat("fontSize", settings.fontSize)
        .putString("fontFamily", settings.fontFamily)
        .putString("persianFontFamily", settings.persianFontFamily)
        .putFloat("lineSpacing", settings.lineSpacing)
        .putFloat("pageMargin", settings.pageMargin)
        .putString("palette", settings.palette.name)
        .putFloat("warmth", settings.warmth)
        .putFloat("brightness", settings.brightness)
        .putString("mode", settings.mode.name)
        .putBoolean("keepScreenOn", settings.keepScreenOn)
        .apply()
}

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun linkedText(
    text: String,
    highlights: List<HighlightRange>,
    links: List<BookLink>,
    baseOffset: Int,
    persianFontFamily: FontFamily,
): AnnotatedString = buildAnnotatedString {
    append(text)
    var runStart = -1
    for (index in text.indices) {
        val isArabic = Character.UnicodeScript.of(text[index].code) == Character.UnicodeScript.ARABIC
        if (isArabic && runStart < 0) runStart = index
        if (!isArabic && runStart >= 0) {
            addStyle(SpanStyle(fontFamily = persianFontFamily), runStart, index)
            runStart = -1
        }
    }
    if (runStart >= 0) addStyle(SpanStyle(fontFamily = persianFontFamily), runStart, text.length)
    highlights.forEach { range ->
        val start = (range.start - baseOffset).coerceIn(0, text.length)
        val end = (range.end - baseOffset).coerceIn(0, text.length)
        if (end > start) addStyle(SpanStyle(background = Color(range.color.toInt())), start, end)
    }
    links.forEach { link ->
        val start = (link.start - baseOffset).coerceIn(0, text.length)
        val end = (link.end - baseOffset).coerceIn(0, text.length)
        if (end > start && link.end > baseOffset && link.start < baseOffset + text.length) {
            addStyle(SpanStyle(color = BrandAccent, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline), start, end)
            addStringAnnotation("book-link", "${link.targetOffset}:${link.isFootnote}", start, end)
        }
    }
}
private class SelectableReaderTextView(context: Context) : TextView(context) {
    var selectionListener: ((Int, Int, String, () -> Unit) -> Unit)? = null

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        val start = minOf(selStart, selEnd)
        val end = maxOf(selStart, selEnd)
        if (start >= 0 && end > start && end <= text.length) {
            val selected = text.subSequence(start, end).toString()
            selectionListener?.invoke(start, end, selected) { clearTextSelection() }
        } else {
            selectionListener?.invoke(-1, -1, "") { clearTextSelection() }
        }
    }

    fun clearTextSelection() {
        (text as? Spannable)?.let { Selection.removeSelection(it) }
        selectionListener?.invoke(-1, -1, "") { clearTextSelection() }
    }
}

@Composable
private fun SelectableReaderText(
    annotatedText: AnnotatedString,
    baseOffset: Int,
    style: TextStyle,
    englishTypeface: Typeface,
    persianTypeface: Typeface,
    isRtl: Boolean,
    lineSpacing: Float,
    modifier: Modifier,
    onLinkClick: (BookLink) -> Unit,
    onTextLayout: (SelectableReaderTextView) -> Unit,
    onSelection: (Int, Int, String, () -> Unit) -> Unit,
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            SelectableReaderTextView(context).apply {
                setTextIsSelectable(true)
                movementMethod = LinkMovementMethod.getInstance()
                setPadding(0, 0, 0, 0)
                includeFontPadding = false
                gravity = Gravity.TOP or Gravity.START
            }
        },
        update = { textView ->
            textView.selectionListener = { start, end, selected, clear ->
                textView.post {
                    if (start >= 0 && end > start) {
                        onSelection(baseOffset + start, baseOffset + end, selected, clear)
                    } else {
                        onSelection(-1, -1, "", clear)
                    }
                }
            }
            textView.setTextColor(style.color.toArgb())
            textView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, style.fontSize.value)
            val multiplier = (style.lineHeight.value / style.fontSize.value).takeIf { it.isFinite() && it > 0f } ?: lineSpacing
            textView.setLineSpacing(0f, multiplier)
            textView.typeface = englishTypeface
            textView.textDirection = if (isRtl) View.TEXT_DIRECTION_FIRST_STRONG_RTL else View.TEXT_DIRECTION_FIRST_STRONG_LTR
            textView.textAlignment = View.TEXT_ALIGNMENT_TEXT_START
            textView.breakStrategy = Layout.BREAK_STRATEGY_HIGH_QUALITY
            textView.hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NORMAL
            textView.justificationMode = if (style.textAlign == TextAlign.Justify) {
                Layout.JUSTIFICATION_MODE_INTER_WORD
            } else {
                Layout.JUSTIFICATION_MODE_NONE
            }
            textView.setLinkTextColor(BrandAccent.toArgb())

            val renderKey = listOf(
                annotatedText.hashCode(),
                style.fontSize,
                style.lineHeight,
                style.color,
                englishTypeface.hashCode(),
                persianTypeface.hashCode(),
            ).joinToString("|")
            if (textView.tag != renderKey) {
                val styled = SpannableString(annotatedText.text)
                annotatedText.spanStyles.forEach { range ->
                    val spanStart = range.start.coerceIn(0, styled.length)
                    val spanEnd = range.end.coerceIn(0, styled.length)
                    if (spanEnd > spanStart) {
                        val spanStyle = range.item
                        if (spanStyle.background != null && spanStyle.background != Color.Unspecified) {
                            styled.setSpan(BackgroundColorSpan(spanStyle.background.toArgb()), spanStart, spanEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        if (spanStyle.color != Color.Unspecified) {
                            styled.setSpan(ForegroundColorSpan(spanStyle.color.toArgb()), spanStart, spanEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        if (spanStyle.fontFamily != null) {
                            styled.setSpan(ReaderTypefaceSpan(persianTypeface), spanStart, spanEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        if (spanStyle.textDecoration?.contains(androidx.compose.ui.text.style.TextDecoration.Underline) == true) {
                            styled.setSpan(UnderlineSpan(), spanStart, spanEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                    }
                }
                annotatedText.getStringAnnotations("book-link", 0, annotatedText.length).forEach { annotation ->
                    val parts = annotation.item.split(":")
                    val target = parts.getOrNull(0)?.toIntOrNull() ?: return@forEach
                    val footnote = parts.getOrNull(1).toBoolean()
                    val linkStart = annotation.start.coerceIn(0, styled.length)
                    val linkEnd = annotation.end.coerceIn(0, styled.length)
                    if (linkEnd > linkStart) {
                        styled.setSpan(ForegroundColorSpan(BrandAccent.toArgb()), linkStart, linkEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        styled.setSpan(UnderlineSpan(), linkStart, linkEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        styled.setSpan(object : ClickableSpan() {
                            override fun onClick(widget: View) {
                                onLinkClick(BookLink(linkStart, linkEnd, target, footnote))
                            }
                        }, linkStart, linkEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
                textView.setText(styled, TextView.BufferType.SPANNABLE)
                textView.tag = renderKey
            }
            textView.post {
                if (textView.isAttachedToWindow) onTextLayout(textView)
            }
        },
    )
}