package com.penotes.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.penotes.app.R
import com.penotes.app.data.AppSettings
import com.penotes.app.data.NotesRepository

private const val HOME_ROUTE = "home"
private const val EDITOR_ROUTE = "editor?noteId={noteId}"
private const val SETTINGS_ROUTE = "settings"

private fun editorRoute(noteId: Long = 0L): String = "editor?noteId=$noteId"

private enum class MainTab(
    @StringRes val labelRes: Int,
    val icon: ImageVector
) {
    Notes(R.string.notes, Icons.Outlined.Description),
    Favorites(R.string.favorites, Icons.Outlined.StarBorder),
    Folders(R.string.folders, Icons.Outlined.FolderOpen)
}

@Composable
fun PeNotesApp(
    settingsViewModel: SettingsViewModel,
    authViewModel: AuthViewModel
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val userId = authState.userId

    when {
        !authState.isInitialized -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }

        userId == null -> LoginScreen(viewModel = authViewModel)

        else -> {
            NotesSync(userId = userId)
            PeNotesNavHost(
                settingsViewModel = settingsViewModel,
                userEmail = authState.email,
                onLogout = authViewModel::signOut
            )
        }
    }
}

/**
 * Keeps the Firestore snapshot listener alive while a user is signed in, so
 * changes made on another device show up in the local Room database immediately.
 */
@Composable
private fun NotesSync(userId: String) {
    val context = LocalContext.current
    DisposableEffect(userId) {
        val repository = NotesRepository.getInstance(context)
        repository.startSync(userId)
        onDispose { repository.stopSync() }
    }
}

@Composable
private fun PeNotesNavHost(
    settingsViewModel: SettingsViewModel,
    userEmail: String?,
    onLogout: () -> Unit
) {
    val navController = rememberNavController()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = HOME_ROUTE
    ) {
        composable(HOME_ROUTE) {
            HomeScreen(
                onCreateNote = {
                    navController.navigate(editorRoute()) {
                        launchSingleTop = true
                    }
                },
                onOpenNote = { noteId ->
                    navController.navigate(editorRoute(noteId)) {
                        launchSingleTop = true
                    }
                },
                onOpenSettings = {
                    navController.navigate(SETTINGS_ROUTE) {
                        launchSingleTop = true
                    }
                },
                settings = settings
            )
        }

        composable(
            route = EDITOR_ROUTE,
            arguments = listOf(
                navArgument("noteId") {
                    type = NavType.LongType
                    defaultValue = 0L
                }
            )
        ) {
            EditorScreen(
                onBack = { navController.popBackStack() },
                settings = settings
            )
        }

        composable(SETTINGS_ROUTE) {
            SettingsScreen(
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() },
                userEmail = userEmail,
                onLogout = onLogout
            )
        }
    }
}

@Composable
private fun HomeScreen(
    onCreateNote: () -> Unit,
    onOpenNote: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    settings: AppSettings
) {
    val notesViewModel: NotesViewModel = viewModel()
    var selectedTabIndex by rememberSaveable { mutableStateOf(0) }
    val selectedTab = MainTab.entries[selectedTabIndex]

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    MainTab.entries.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == MainTab.Notes) {
                FloatingActionButton(
                    onClick = onCreateNote,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.new_note)
                    )
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        when (selectedTab) {
            MainTab.Notes -> NotesScreen(
                viewModel = notesViewModel,
                onNoteClick = onOpenNote,
                onSettingsClick = onOpenSettings,
                settings = settings,
                modifier = contentModifier
            )

            MainTab.Favorites -> FavoritesScreen(
                viewModel = notesViewModel,
                onNoteClick = onOpenNote,
                onSettingsClick = onOpenSettings,
                settings = settings,
                modifier = contentModifier
            )

            MainTab.Folders -> SimpleTabScreen(
                screenTitle = stringResource(R.string.folders),
                icon = Icons.Outlined.FolderOpen,
                emptyTitle = stringResource(R.string.empty_folders_title),
                emptyMessage = stringResource(R.string.empty_folders_message),
                onSettingsClick = onOpenSettings,
                modifier = contentModifier
            )
        }
    }
}

@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onSettingsClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )

        if (onSettingsClick != null) {
            IconButton(onClick = onSettingsClick) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = stringResource(R.string.settings)
                )
            }
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SimpleTabScreen(
    screenTitle: String,
    icon: ImageVector,
    emptyTitle: String,
    emptyMessage: String,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(
            title = screenTitle,
            onSettingsClick = onSettingsClick
        )
        EmptyState(
            icon = icon,
            title = emptyTitle,
            message = emptyMessage,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 24.dp)
        )
    }
}
