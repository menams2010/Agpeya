package com.mina.agpeya

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.ui.platform.LocalConfiguration
import com.mina.agpeya.data.PrayerContentSync
import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.IntentCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.imePadding
import androidx.core.view.WindowCompat
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.SwitchDefaults
import kotlin.math.roundToInt
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.mina.agpeya.alarm.PrayerNotification
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.DesignColours
import com.mina.agpeya.data.ThemeMode
import androidx.compose.foundation.isSystemInDarkTheme
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.PrayerPreference
import com.mina.agpeya.data.PrayerSection
import com.mina.agpeya.data.PrayerSpec
import com.mina.agpeya.data.ReaderFontFamily
import com.mina.agpeya.data.ReaderBackground
import com.mina.agpeya.data.ReaderFontStyle
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.hasDarkColors
import com.mina.agpeya.data.PsalmMode
import com.mina.agpeya.data.PrayerLanguage
import com.mina.agpeya.events.EventAlerts
import com.mina.agpeya.events.EventsScreen
import com.mina.agpeya.events.EventsViewModel
import com.mina.agpeya.events.invitationText
import com.mina.agpeya.events.isLandscape
import com.mina.agpeya.events.shownOnHome
import java.util.Locale
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val viewModel: AgpeyaViewModel by viewModels()
    private val eventsViewModel: EventsViewModel by viewModels()
    private lateinit var appUpdates: AppUpdates

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.mina.agpeya.data.localizedContext(newBase))
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSchedules()
        eventsViewModel.refresh()
        lifecycleScope.launch { appUpdates.resume() }
    }

    override fun onDestroy() {
        appUpdates.close()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        java.util.Locale.setDefault(resources.configuration.locales[0])
        com.mina.agpeya.data.PrayerContentSync.schedule(this)
        appUpdates = AppUpdates(this)
        if (savedInstanceState == null) lifecycleScope.launch { appUpdates.check() }
        val invitation = intent.invitationText(getString(R.string.invitation_host))
        if (savedInstanceState == null && invitation != null) eventsViewModel.openInvitation(invitation)
        val appReview = AppReview(this)
        lifecycleScope.launch {
            var wasReading = viewModel.reading.value != null
            viewModel.reading.collect { reading ->
                // Never stack the rating sheet on top of the update dialog.
                if (wasReading && reading == null && appUpdates.state.value == AppUpdateState.None) {
                    appReview.onPrayerClosed()
                }
                wasReading = reading != null
            }
        }
        setContent {
            val language by viewModel.appLanguage.collectAsState()
            val appearance by viewModel.readerFontSettings.collectAsState()
            val settingsDraft by viewModel.settingsDraft.collectAsState()
            val themeAppearance = settingsDraft?.font ?: appearance
            val importedFont = remember(themeAppearance.importedFont) {
                loadImportedFont(this@MainActivity, themeAppearance.importedFont)
            }
            LaunchedEffect(language) {
                if (resources.configuration.locales[0].language !=
                    com.mina.agpeya.data.contextForLanguage(this@MainActivity, language)
                        .resources.configuration.locales[0].language
                ) {
                    com.mina.agpeya.data.cacheAppLanguage(this@MainActivity, language)
                    recreate()
                }
            }
            val fontUnavailable = themeAppearance.importedFont != null && importedFont == null
            // The phone's wallpaper colours replace the design's when Material You is on.
            val phoneColours = if (themeAppearance.materialYou && android.os.Build.VERSION.SDK_INT >= 31) {
                if (themeAppearance.hasDarkColors) androidx.compose.material3.dynamicDarkColorScheme(this@MainActivity)
                else androidx.compose.material3.dynamicLightColorScheme(this@MainActivity)
            } else null
            AgpeyaTheme(
                textColor = phoneColours?.onSurface ?: Color(themeAppearance.uiTextColor ?: themeAppearance.color),
                accentColor = phoneColours?.primary ?: Color(themeAppearance.accentColor),
                surfaceColor = phoneColours?.surface ?: themeAppearance.surfaceColor?.let(::Color),
                cardColor = phoneColours?.surfaceContainerHigh ?: themeAppearance.cardColor?.let(::Color),
                fontFamily = importedFont,
            ) {
                AgpeyaApp(
                    viewModel = viewModel,
                    initialPrayerKey = intent.getStringExtra(PrayerNotification.EXTRA_OPEN_PRAYER),
                    eventsViewModel = eventsViewModel,
                    initialEvents = invitation != null || intent.getBooleanExtra(EventAlerts.EXTRA_OPEN_EVENTS, false),
                    fontUnavailable = fontUnavailable,
                )
                AppUpdatePrompt(appUpdates)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AgpeyaApp(
    viewModel: AgpeyaViewModel,
    initialPrayerKey: String?,
    eventsViewModel: EventsViewModel,
    initialEvents: Boolean,
    fontUnavailable: Boolean,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val alarmSoundTitle = stringResource(R.string.ui_choose_alarm_sound)
    val view = LocalView.current
    val settingsDraft by viewModel.settingsDraft.collectAsState()
    val saving by viewModel.savingSettings.collectAsState()
    val syncAction by viewModel.syncAction.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()
    val backupAccount by viewModel.backupAccount.collectAsState()
    val backupStatus by viewModel.backupStatus.collectAsState()
    val contentStatus by viewModel.contentStatus.collectAsState()
    val contentSyncing by viewModel.contentSyncing.collectAsState()
    val savingSettings = saving || syncAction != null
    DriveAuthorization(viewModel)
    val settingsChanged by viewModel.settingsChanged.collectAsState()
    val pagedReading by viewModel.pagedReading.collectAsState()
    val readerFontSettings by viewModel.readerFontSettings.collectAsState()
    val systemDark = isSystemInDarkTheme()
    LaunchedEffect(systemDark) { viewModel.syncAutoTheme(systemDark) }
    val prayerSettings by viewModel.settings.collectAsState()
    val groups by viewModel.groups.collectAsState()
    val psalmsByPrayer by viewModel.psalmsByPrayer.collectAsState()
    val reading by viewModel.reading.collectAsState()
    val error by viewModel.error.collectAsState()
    val snackbars = remember { SnackbarHostState() }
    LaunchedEffect(fontUnavailable) {
        if (fontUnavailable) snackbars.showSnackbar(resources.getString(R.string.ui_font_unavailable))
    }
    val eventMessage by eventsViewModel.message.collectAsState()
    val joinedEvents by eventsViewModel.events.collectAsState()
    LaunchedEffect(eventMessage) {
        eventMessage?.let {
            snackbars.showSnackbar(it)
            eventsViewModel.clearMessage()
        }
    }
    LaunchedEffect(syncMessage) {
        syncMessage?.let {
            snackbars.showSnackbar(it)
            viewModel.clearSyncMessage()
        }
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(if (initialEvents) 2 else 0) }
    var settingsPrayer by rememberSaveable { mutableStateOf<String?>(null) }
    // The design pages name themselves in the top bar, which leaves their pictures more room.
    var settingsTitle by remember { mutableStateOf<String?>(null) }
    // The designs and colours pages have a save button of their own.
    var settingsSaveBar by remember { mutableStateOf(false) }
    var pendingPrayer by rememberSaveable { mutableStateOf(initialPrayerKey) }
    var pendingSoundPrayer by rememberSaveable { mutableStateOf<String?>(null) }
    var photoPalette by remember { mutableStateOf(emptyList<Int>()) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val sectionsDrawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var pendingNavigation by remember { mutableStateOf<(() -> Unit)?>(null) }
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    fun navigate(action: () -> Unit) {
        if (savingSettings) return
        if (settingsChanged) {
            pendingNavigation = action
        } else {
            viewModel.endEditingSettings()
            action()
        }
    }
    LaunchedEffect(selectedTab, reading == null) {
        if (selectedTab == 1 && reading == null) viewModel.beginEditingSettings()
    }
    if (pendingNavigation != null) {
        MessageDialog(
            onDismissRequest = { pendingNavigation = null },
            title = { Text(stringResource(R.string.ui_unsaved_changes)) },
            text = { Text(stringResource(R.string.ui_unsaved_prompt)) },
            confirmButton = {
                TextButton(onClick = {
                    val action = pendingNavigation
                    pendingNavigation = null
                    viewModel.endEditingSettings()
                    action?.invoke()
                }) { Text(stringResource(R.string.ui_discard_changes)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingNavigation = null }) { Text(stringResource(R.string.ui_continue_editing)) }
            },
        )
    }
    DisposableEffect(view, reading != null) {
        val isReading = reading != null
        val wasKeepingScreenOn = view.keepScreenOn
        if (isReading) view.keepScreenOn = true
        onDispose {
            if (isReading) view.keepScreenOn = wasKeepingScreenOn
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    val ringtonePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val prayerKey = pendingSoundPrayer
        if (result.resultCode == android.app.Activity.RESULT_OK && prayerKey != null) {
            val uri = result.data?.let {
                IntentCompat.getParcelableExtra(
                    it,
                    RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                    Uri::class.java,
                )
            }
            viewModel.setSoundUri(prayerKey, uri?.toString())
        }
        pendingSoundPrayer = null
    }
    val themePhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    photoPalette = withContext(Dispatchers.IO) {
                        extractPhotoPalette(context.contentResolver, uri)
                    }.also { require(it.isNotEmpty()) { "No usable colors were found in the selected photo" } }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    android.util.Log.e("ThemeStudio", "Unable to create a palette from the selected photo", error)
                    snackbars.showSnackbar(resources.getString(R.string.ui_theme_photo_error))
                }
            }
        }
    }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val name = withContext(Dispatchers.IO) { importFont(context, uri) }
                    viewModel.setImportedFont(name)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    android.util.Log.e("ImportedFont", "Unable to import font", error)
                    snackbars.showSnackbar(resources.getString(R.string.ui_font_import_error))
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        // Ask once. After that the reminder settings show that notifications are off and link to them.
        val permissions = context.getSharedPreferences(PERMISSION_PREFERENCES, Context.MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !permissions.getBoolean(NOTIFICATIONS_REQUESTED, false) &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            permissions.edit { putBoolean(NOTIFICATIONS_REQUESTED, true) }
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(pendingPrayer) {
        pendingPrayer?.let {
            viewModel.openPrayer(it)
            pendingPrayer = null
        }
    }
    LaunchedEffect(error) {
        error?.let {
            snackbars.showSnackbar(it)
            viewModel.clearError()
        }
    }
    LaunchedEffect(reading?.prayer?.key) {
        sectionsDrawerState.close()
    }

    // The drawers sit between the top and bottom bars, so their own scrim never covers the bars.
    val anyDrawerOpen = drawerState.targetValue == DrawerValue.Open ||
        sectionsDrawerState.targetValue == DrawerValue.Open
    fun closeDrawers() {
        scope.launch {
            drawerState.close()
            sectionsDrawerState.close()
        }
    }
    BackHandler(enabled = drawerState.isOpen || sectionsDrawerState.isOpen || reading != null || selectedTab != 0) {
        if (drawerState.isOpen || sectionsDrawerState.isOpen) {
            scope.launch {
                drawerState.close()
                sectionsDrawerState.close()
            }
            return@BackHandler
        }
        navigate {
            viewModel.closeReading()
            selectedTab = 0
            settingsPrayer = null
        }
    }

    val appLayoutDirection = LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection, LocalSectionSource provides viewModel) {
              Box(Modifier.fillMaxSize()) {
                AppBackground(readerFontSettings)
                val selectTab: (Int) -> Unit = { tab ->
                    if (tab == 1) {
                        settingsPrayer = null
                        selectedTab = 1
                    } else {
                        navigate { selectedTab = tab }
                    }
                }
                val prayerMenuButton = @Composable {
                    IconButton(onClick = {
                        scope.launch {
                            if (drawerState.isOpen) drawerState.close()
                            else {
                                sectionsDrawerState.close()
                                drawerState.open()
                            }
                        }
                    }) {
                        Icon(
                            painterResource(R.drawable.ic_menu),
                            contentDescription = stringResource(R.string.ui_prayer_menu),
                        )
                    }
                }
                // On its side the phone has little height: the tabs go down the side, and the home page has no title bar.
                val sideTabs = isLandscape() && reading == null
                val homeOnSide = sideTabs && selectedTab == 0
                Row(Modifier.fillMaxSize()) {
                if (sideTabs) DrawerDismissArea(anyDrawerOpen, ::closeDrawers) {
                    LayoutSideBar(
                        layout = (settingsDraft?.font ?: readerFontSettings).layoutStyle,
                        selectedTab = selectedTab,
                        onSelect = selectTab,
                        menu = if (homeOnSide) prayerMenuButton else null,
                    )
                }
                Scaffold(
                    modifier = Modifier.weight(1f).then(
                        if (sideTabs) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)) else Modifier,
                    ),
                    containerColor = Color.Transparent,
                    topBar = {
                      if (!homeOnSide) DrawerDismissArea(anyDrawerOpen, ::closeDrawers) {
                        TopAppBar(
                            title = {
                                Text(
                                    when {
                                        reading != null -> reading!!.prayer.title
                                        selectedTab == 1 -> settingsTitle ?: stringResource(R.string.ui_settings)
                                        else -> stringResource(R.string.ui_agpeya)
                                    },
                                )
                            },
                            navigationIcon = {
                                if (reading != null) {
                                    IconButton(onClick = {
                                        scope.launch {
                                            if (sectionsDrawerState.isOpen) sectionsDrawerState.close()
                                            else {
                                                drawerState.close()
                                                sectionsDrawerState.open()
                                            }
                                        }
                                    }) {
                                        Icon(
                                            painterResource(R.drawable.ic_menu),
                                            contentDescription = stringResource(R.string.ui_prayer_sections),
                                        )
                                    }
                                } else if (selectedTab == 1) {
                                    // Goes through Back so an open settings section returns to the settings hub first.
                                    IconButton(onClick = { backDispatcher?.onBackPressed() }) {
                                        Icon(
                                            painterResource(R.drawable.ic_arrow_back),
                                            contentDescription = stringResource(R.string.ui_back),
                                        )
                                    }
                                }
                            },
                            expandedHeight = if (sideTabs) 52.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
                            actions = {
                                if (sideTabs && selectedTab == 1 && settingsDraft != null && settingsSaveBar) {
                                    SettingsSaveBar(settingsChanged, savingSettings, syncAction != null, viewModel::saveSettings, viewModel::cancelSettings)
                                }
                                if (reading != null) {
                                    TextButton(onClick = viewModel::closeReading) {
                                        Text(stringResource(R.string.ui_back))
                                    }
                                }
                                prayerMenuButton()
                            },
                        )
                      }
                    },
                    bottomBar = {
                        if (reading == null && !sideTabs) DrawerDismissArea(anyDrawerOpen, ::closeDrawers) {
                            LayoutBottomBar(
                                layout = (settingsDraft?.font ?: readerFontSettings).layoutStyle,
                                selectedTab = selectedTab,
                                onSelect = selectTab,
                            )
                        }
                    },
                    snackbarHost = { MessageTheme { SnackbarHost(snackbars) } },
                ) { padding ->
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        ModalNavigationDrawer(
                            drawerState = drawerState,
                            modifier = Modifier.fillMaxSize().padding(padding),
                            gesturesEnabled = !sectionsDrawerState.isOpen,
                            drawerContent = {
                                CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                                    PrayerNavigationDrawer(
                                        prayerGroups = groups,
                                        selectedPrayerKey = reading?.prayer?.key,
                                        onOpenPrayer = { prayerKey ->
                                            scope.launch { drawerState.close() }
                                            navigate { viewModel.openPrayer(prayerKey) }
                                        },
                                    )
                                }
                            },
                        ) {
                    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                    Box(Modifier.fillMaxSize()) {
                        when {
                            reading != null -> ReadingScreen(
                                reading!!,
                                sectionsDrawerState,
                                pagedReading,
                                readerFontSettings,
                                Modifier,
                            )
                            selectedTab == 0 -> LayoutHomeScreen(
                                layout = readerFontSettings.layoutStyle,
                                prayers = prayerSettings,
                                fontSettings = readerFontSettings,
                                onOpenPrayer = viewModel::openPrayer,
                                onPrayerSettings = { prayerKey ->
                                    settingsPrayer = prayerKey
                                    selectedTab = 1
                                },
                                onOpenEvents = { navigate { selectedTab = 2 } },
                                modifier = Modifier,
                                sections = viewModel,
                                events = joinedEvents.shownOnHome(),
                            )
                            selectedTab == 2 -> EventsScreen(
                                viewModel = eventsViewModel,
                                onOpenPrayer = viewModel::openPrayer,
                                fontSettings = readerFontSettings,
                            )
                            settingsDraft == null -> Box(
                                Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) { CircularProgressIndicator() }
                            else -> SettingsScreen(
                                settings = settingsDraft!!.prayers,
                                psalmsByPrayer = psalmsByPrayer,
                                readerFontSettings = settingsDraft!!.font,
                                pagedReading = settingsDraft!!.pagedReading,
                                prayerLanguage = settingsDraft!!.prayerLanguage,
                                availableLanguages = viewModel.availableLanguages.collectAsState().value,
                                onPrayerLanguageChanged = viewModel::setPrayerLanguage,
                                onPagedReadingChanged = viewModel::setPagedReading,
                                onHomePrayerToggled = viewModel::toggleHomePrayer,
                                saving = savingSettings,
                                changed = settingsChanged,
                                onSave = viewModel::saveSettings,
                                onCancel = viewModel::cancelSettings,
                                onReaderFontScaleChanged = viewModel::setReaderFontScale,
                                onReaderFontFamilyChanged = viewModel::setReaderFontFamily,
                                onReaderFontStyleChanged = viewModel::setReaderFontStyle,
                                onReaderFontColorChanged = viewModel::setReaderFontColor,
                                onAccentColorChanged = viewModel::setAppAccentColor,
                                onSuggestedInterfaceTheme = viewModel::setSuggestedInterfaceTheme,
                                onSuggestedReadingStyle = viewModel::setSuggestedReadingStyle,
                                onUiTextColorChanged = viewModel::setUiTextColor,
                                onSurfaceColorChanged = viewModel::setSurfaceColor,
                                onCardColorChanged = viewModel::setCardColor,
                                onOverlayColorChanged = viewModel::setOverlayColor,
                                onChooseFont = { fontPicker.launch("*/*") },
                                onReaderShadowColorChanged = viewModel::setReaderShadowColor,
                                onReaderShadowEnabledChanged = viewModel::setReaderShadowEnabled,
                                photoPalette = photoPalette,
                                onChooseThemePhoto = { themePhotoPicker.launch("image/*") },
                                onBackgroundTransparencyChanged = viewModel::setBackgroundTransparency,
                                onBackgroundContrastChanged = viewModel::setBackgroundContrast,
                                onBackgroundChanged = viewModel::setBackground,
                                onAlarmEnabled = viewModel::setAlarmEnabled,
                                onTimeChanged = viewModel::setTime,
                                onVolumeChanged = viewModel::setVolume,
                                onPickSound = { preference ->
                                    pendingSoundPrayer = preference.key
                                    ringtonePicker.launch(
                                        Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                            putExtra(
                                                RingtoneManager.EXTRA_RINGTONE_TYPE,
                                                RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE,
                                            )
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, alarmSoundTitle)
                                            // The app's own sound is the separate default option, so hide the phone's.
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                            putExtra(
                                                RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                                preference.soundUri?.let(Uri::parse),
                                            )
                                        },
                                    )
                                },
                                onResetSound = { key -> viewModel.setSoundUri(key, null) },
                                onPsalmModeChanged = viewModel::setPsalmMode,
                                onPsalmCountChanged = viewModel::setPsalmCount,
                                onSequentialGroupSelected = viewModel::setSequentialGroup,
                                onFixedPsalmToggled = viewModel::toggleFixedPsalm,
                                onResetPsalms = viewModel::resetPsalms,
                                onApplyReminderToAll = viewModel::applyReminderToAll,
                                onApplyPsalmsToAll = viewModel::applyPsalmsToAll,
                                syncing = syncAction != null,
                                backupAccount = backupAccount,
                                backupStatus = backupStatus,
                                contentStatus = contentStatus,
                                contentSyncing = contentSyncing,
                                onRefreshContentStatus = viewModel::refreshContentStatus,
                                onSyncContent = viewModel::syncContentNow,
                                onConnectBackup = { viewModel.requestSettingsSync(SettingsSyncAction.CONNECT) },
                                onDisconnectBackup = viewModel::disconnectDriveBackup,
                                onBackup = { viewModel.requestSettingsSync(SettingsSyncAction.BACKUP) },
                                onRestore = { viewModel.requestSettingsSync(SettingsSyncAction.RESTORE) },
                                prayerKey = settingsPrayer,
                                onTitleChanged = { settingsTitle = it },
                                onSaveBarChanged = { settingsSaveBar = it },
                                onLayoutStyleChanged = { viewModel.setLayoutStyle(it, systemDark) },
                                onThemeModeChanged = { viewModel.setThemeMode(it, systemDark) },
                                onDesignColoursChanged = { viewModel.setDesignColours(it, systemDark) },
                                onRefreshColourCatalogue = viewModel::refreshColourCatalogue,
                                onMaterialYouChanged = viewModel::setMaterialYou,
                                modifier = Modifier,
                            )
                        }
                    }
                    }
                        }
                    }
                }
                }
              }
    }
}

@Composable
private fun SettingsCategoryRow(
    category: SettingsCategory,
    showIcon: Boolean,
    onClick: () -> Unit,
    trailing: String? = null,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (showIcon) {
            Box(
                Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(category.icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Text(stringResource(category.title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        trailing?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        Text("›", style = MaterialTheme.typography.titleLarge)
    }
}

/** The enabled reminder that rings next after [nowMinutes], wrapping to tomorrow's first one. */
internal fun nextReminder(settings: List<PrayerPreference>, nowMinutes: Int): PrayerPreference? {
    val enabled = settings.filter { it.enabled }.mapNotNull { preference -> parseMinutes(preference.time)?.let { preference to it } }
    return (enabled.filter { it.second >= nowMinutes }.minByOrNull { it.second } ?: enabled.minByOrNull { it.second })?.first
}

@Composable
private fun NextReminderCard(
    settings: List<PrayerPreference>,
    enabled: Boolean,
    onOpen: () -> Unit,
    onAllEnabledChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val now = remember(settings) {
        java.util.Calendar.getInstance().let { it.get(java.util.Calendar.HOUR_OF_DAY) * 60 + it.get(java.util.Calendar.MINUTE) }
    }
    val next = nextReminder(settings, now)
    val onCount = settings.count { it.enabled }
    val allLabel = stringResource(R.string.ui_all_reminders)
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(painterResource(R.drawable.ic_alarm), contentDescription = null, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (next == null) stringResource(R.string.ui_reminders_all_off)
                    else stringResource(R.string.ui_next_reminder, PrayerCatalog.titleFor(next.key, context)),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (next != null) {
                    Text(
                        stringResource(R.string.ui_reminders_summary, next.time, onCount, settings.size),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Switch(
                checked = onCount > 0,
                onCheckedChange = onAllEnabledChanged,
                enabled = enabled,
                modifier = Modifier.semantics { contentDescription = allLabel },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.primary,
                    checkedTrackColor = MaterialTheme.colorScheme.onPrimary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    uncheckedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedBorderColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

@Composable
private fun QuickSettingsCard(
    themeMode: ThemeMode,
    onThemeModeChanged: (ThemeMode) -> Unit,
    language: PrayerLanguage,
    availableLanguages: Set<PrayerLanguage>,
    onLanguageChanged: (PrayerLanguage) -> Unit,
    fontScale: Float,
    onFontScaleChanged: (Float) -> Unit,
    enabled: Boolean,
) {
    val step = 0.1f
    fun stepped(delta: Int) = (((fontScale / step).roundToInt() + delta) * step).coerceIn(0.8f, 1.6f)
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.ui_theme_mode), style = MaterialTheme.typography.titleSmall)
            ThemeModeSwitch(themeMode, onThemeModeChanged, enabled)
            HorizontalDivider()
            Text(stringResource(R.string.ui_app_language), style = MaterialTheme.typography.titleSmall)
            PillChoices(
                options = PrayerLanguage.entries.map { it to it.label },
                selected = language,
                onChange = onLanguageChanged,
                enabled = { enabled && it in availableLanguages },
            )
            if (PrayerLanguage.ENGLISH !in availableLanguages) {
                Text(stringResource(R.string.ui_english_unavailable), style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.ui_text_size), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                val smaller = stringResource(R.string.ui_smaller_text)
                val larger = stringResource(R.string.ui_larger_text)
                OutlinedButton(
                    onClick = { onFontScaleChanged(stepped(-1)) },
                    enabled = enabled && fontScale > 0.8f + 0.001f,
                    modifier = Modifier.semantics { contentDescription = smaller },
                ) { Text("−", style = MaterialTheme.typography.titleLarge) }
                Text(
                    stringResource(R.string.ui_percentage, (fontScale * 100).roundToInt()),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.widthIn(min = 52.dp),
                    textAlign = TextAlign.Center,
                )
                OutlinedButton(
                    onClick = { onFontScaleChanged(stepped(1)) },
                    enabled = enabled && fontScale < 1.6f - 0.001f,
                    modifier = Modifier.semantics { contentDescription = larger },
                ) { Text("+", style = MaterialTheme.typography.titleLarge) }
            }
        }
    }
}

@Composable
private fun RemindersListCard(
    settings: List<PrayerPreference>,
    enabled: Boolean,
    onAllEnabledChanged: (Boolean) -> Unit,
    onAlarmEnabled: (String, Boolean) -> Unit,
    onPickTime: (String, String) -> Unit,
    onOpen: (String) -> Unit,
) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().toggleable(
                value = settings.any { it.enabled },
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onAllEnabledChanged,
            ).padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.ui_all_reminders), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Switch(checked = settings.any { it.enabled }, onCheckedChange = null, enabled = enabled)
        }
        settings.forEach { preference ->
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(preference.key) }
                    .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Image(
                    painterResource(prayerImage(preference.key)),
                    contentDescription = null,
                    modifier = Modifier.size(40.dp).clip(MaterialTheme.shapes.small)
                        .alpha(if (preference.enabled) 1f else 0.45f),
                )
                Column(Modifier.weight(1f)) {
                    Text(PrayerCatalog.titleFor(preference.key, context), style = MaterialTheme.typography.titleSmall)
                    if (!preference.enabled) {
                        Text(stringResource(R.string.ui_reminder_off), style = MaterialTheme.typography.bodySmall)
                    }
                }
                TextButton(onClick = { onPickTime(preference.key, preference.time) }, enabled = enabled) {
                    Text(preference.time, style = MaterialTheme.typography.titleMedium)
                }
                Switch(
                    checked = preference.enabled,
                    onCheckedChange = { onAlarmEnabled(preference.key, it) },
                    enabled = enabled,
                    modifier = Modifier.semantics { contentDescription = PrayerCatalog.titleFor(preference.key, context) },
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(readableHeadingSurface(MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.surface))
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** The Save bar at the bottom of the Designs and Colours pages; it reads «No changes» until something changes. */
@Composable
private fun DesignSaveBar(
    changed: Boolean,
    saving: Boolean,
    syncing: Boolean,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    saveLabel: Int = R.string.ui_save,
    unchangedLabel: Int = R.string.ui_no_changes,
) {
    val active = changed && !saving
    // On a phone on its side the page needs the height.
    val low = isLandscape()
    val buttonHeight = if (low) 48.dp else 56.dp
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = if (low) 2.dp else 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppButton(
            onClick = onSave,
            enabled = active,
            modifier = Modifier.weight(1f).heightIn(min = buttonHeight),
        ) {
            Text(
                when {
                    saving && !syncing -> stringResource(R.string.ui_saving)
                    changed -> stringResource(saveLabel)
                    else -> stringResource(unchangedLabel)
                },
            )
        }
        OutlinedButton(
            onClick = onCancel,
            enabled = active,
            modifier = Modifier.heightIn(min = buttonHeight),
            colors = ButtonDefaults.outlinedButtonColors(
                disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA),
            ),
        ) { Text(stringResource(R.string.ui_cancel)) }
    }
}

/** Says what is being previewed while the design or its colours have unsaved changes. */
@Composable
private fun DesignPreviewBanner(settings: ReaderFontSettings) {
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    val style = settings.layoutStyle
    val choice = settings.designColours[style.name] ?: DesignColours()
    val palette = remember(style, choice.paletteId) {
        com.mina.agpeya.data.ColourCatalogues.get(style.name).palettes.firstOrNull { it.id == choice.paletteId }
    }
    val name = palette?.name(arabic) ?: stringResource(style.title)
    val adjusted = choice != DesignColours(paletteId = choice.paletteId)
    Text(
        stringResource(if (adjusted) R.string.ui_preview_banner_adjusted else R.string.ui_preview_banner, name),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

/** A large hub card for a page with pictures of what it holds, marked «New» until first opened. */
@Composable
private fun SettingsFeatureCard(
    title: String,
    subtitle: String,
    isNew: Boolean,
    onClick: () -> Unit,
    picture: @Composable () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            picture()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f, fill = false))
                    if (isNew) {
                        Text(
                            stringResource(R.string.ui_new_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
                Icon(
                    painterResource(R.drawable.ic_arrow_back),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = 180f },
                )
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A smaller hub card for the grid: icon over title. */
@Composable
private fun SettingsTile(category: SettingsCategory, showIcon: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Card(onClick = onClick, modifier = modifier) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showIcon) {
                Box(
                    Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(category.icon),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Text(stringResource(category.title), style = MaterialTheme.typography.titleMedium)
        }
    }
}

private data class SettingsCategory(
    val id: String,
    val title: Int,
    @DrawableRes val icon: Int,
)

/** Save and cancel, and whether there is anything to save. */
@Composable
private fun SettingsSaveBar(changed: Boolean, saving: Boolean, syncing: Boolean, onSave: () -> Unit, onCancel: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        AppButton(onClick = onSave, enabled = changed && !saving) {
            Text(if (saving && !syncing) stringResource(R.string.ui_saving) else stringResource(R.string.ui_save))
        }
        OutlinedButton(
            onClick = onCancel,
            enabled = changed && !saving,
            colors = ButtonDefaults.outlinedButtonColors(
                disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA),
            ),
        ) { Text(stringResource(R.string.ui_cancel)) }
        Text(
            if (changed) stringResource(R.string.ui_unsaved_changes) else stringResource(R.string.ui_saved_settings),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun SettingsScreen(
    settings: List<PrayerPreference>,
    psalmsByPrayer: Map<String, List<PrayerSection>>,
    readerFontSettings: ReaderFontSettings,
    pagedReading: Boolean,
    prayerLanguage: PrayerLanguage,
    availableLanguages: Set<PrayerLanguage>,
    onPrayerLanguageChanged: (PrayerLanguage) -> Unit,
    onPagedReadingChanged: (Boolean) -> Unit,
    onHomePrayerToggled: (String) -> Unit,
    saving: Boolean,
    changed: Boolean,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onReaderFontScaleChanged: (Float) -> Unit,
    onReaderFontFamilyChanged: (ReaderFontFamily) -> Unit,
    onReaderFontStyleChanged: (ReaderFontStyle) -> Unit,
    onReaderFontColorChanged: (Int) -> Unit,
    onAccentColorChanged: (Int) -> Unit,
    onSuggestedInterfaceTheme: (SuggestedInterfaceTheme) -> Unit,
    onSuggestedReadingStyle: (SuggestedReadingStyle) -> Unit,
    onUiTextColorChanged: (Int?) -> Unit,
    onSurfaceColorChanged: (Int?) -> Unit,
    onCardColorChanged: (Int?) -> Unit,
    onOverlayColorChanged: (Int) -> Unit,
    onChooseFont: () -> Unit,
    onReaderShadowColorChanged: (Int?) -> Unit,
    onReaderShadowEnabledChanged: (Boolean) -> Unit,
    photoPalette: List<Int>,
    onChooseThemePhoto: () -> Unit,
    onBackgroundTransparencyChanged: (Float) -> Unit,
    onBackgroundContrastChanged: (Float) -> Unit,
    onBackgroundChanged: (ReaderBackground) -> Unit,
    onAlarmEnabled: (String, Boolean) -> Unit,
    onTimeChanged: (String, String) -> Unit,
    onVolumeChanged: (String, Float) -> Unit,
    onPickSound: (PrayerPreference) -> Unit,
    onResetSound: (String) -> Unit,
    onPsalmModeChanged: (String, PsalmMode) -> Unit,
    onPsalmCountChanged: (String, Int) -> Unit,
    onSequentialGroupSelected: (String, Int) -> Unit,
    onFixedPsalmToggled: (String, String) -> Unit,
    onResetPsalms: (String) -> Unit,
    onApplyReminderToAll: (String) -> Unit,
    onApplyPsalmsToAll: (String) -> Unit,
    syncing: Boolean,
    backupAccount: String?,
    backupStatus: String?,
    contentStatus: PrayerContentSync.Status?,
    contentSyncing: Boolean,
    onRefreshContentStatus: () -> Unit,
    onSyncContent: () -> Unit,
    onConnectBackup: () -> Unit,
    onDisconnectBackup: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    prayerKey: String?,
    onTitleChanged: (String?) -> Unit,
    onSaveBarChanged: (Boolean) -> Unit,
    onLayoutStyleChanged: (AppLayoutStyle) -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onDesignColoursChanged: (DesignColours) -> Unit,
    onRefreshColourCatalogue: (AppLayoutStyle) -> Unit,
    onMaterialYouChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var selectedSettingsSection by rememberSaveable(prayerKey) {
        mutableStateOf(if (prayerKey == null) null else "reminders")
    }
    var selectedPrayerKey by rememberSaveable(prayerKey) { mutableStateOf(prayerKey) }
    var openedFromPrayer by rememberSaveable(prayerKey) { mutableStateOf(prayerKey != null) }
    var showAppearancePreview by rememberSaveable { mutableStateOf(false) }
    // The Designs and Colours hub cards say «New» until each page is first opened.
    val hubPrefs = remember { context.getSharedPreferences("settings_hub", android.content.Context.MODE_PRIVATE) }
    var seenHubPages by remember { mutableStateOf(hubPrefs.getStringSet("seen", emptySet()).orEmpty()) }
    LaunchedEffect(selectedSettingsSection) {
        val page = selectedSettingsSection
        if ((page == "designs" || page == "colours") && page !in seenHubPages) {
            seenHubPages = seenHubPages + page
            hubPrefs.edit { putStringSet("seen", seenHubPages) }
        }
    }
    var showOverlayColorPicker by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(selectedSettingsSection, selectedPrayerKey) { listState.scrollToItem(0) }
    // The design being looked at in the gallery; the app keeps its own design until Save.
    var shownDesign by rememberSaveable { mutableStateOf<AppLayoutStyle?>(null) }
    var shownDark by rememberSaveable { mutableStateOf(false) }
    val galleryState = rememberLazyGridState()
    val gallery = selectedSettingsSection == "designs"
    val detail = shownDesign.takeIf { gallery }
    val pageTitle = when {
        detail != null -> stringResource(detail.title)
        gallery -> stringResource(R.string.ui_designs)
        else -> null
    }
    LaunchedEffect(pageTitle) { onTitleChanged(pageTitle) }
    DisposableEffect(Unit) { onDispose { onTitleChanged(null) } }
    val hourSection = selectedSettingsSection == "reminders" || selectedSettingsSection == "psalms"
    fun backFromSection() {
        if (detail != null) {
            shownDesign = null
        } else if (hourSection && selectedPrayerKey != null && !openedFromPrayer) {
            selectedPrayerKey = null
        } else {
            selectedSettingsSection = null
            selectedPrayerKey = null
            openedFromPrayer = false
        }
    }
    fun pickTime(key: String, current: String) {
        val parts = current.split(':').map(String::toInt)
        TimePickerDialog(
            context,
            { _, hour, minute -> onTimeChanged(key, String.format(Locale.ROOT, "%02d:%02d", hour, minute)) },
            parts[0],
            parts[1],
            true,
        ).show()
    }
    fun setAllReminders(enabled: Boolean) {
        settings.filter { it.enabled != enabled }.forEach { onAlarmEnabled(it.key, enabled) }
    }
    BackHandler(enabled = selectedSettingsSection != null) { backFromSection() }
    val designPage = selectedSettingsSection == "designs" || selectedSettingsSection == "colours"
    LaunchedEffect(designPage) { onSaveBarChanged(!designPage) }
    DisposableEffect(Unit) { onDispose { onSaveBarChanged(false) } }
    Column(modifier.fillMaxSize()) {
        if (designPage) {
            if (changed && detail == null) DesignPreviewBanner(readerFontSettings)
        } else if (!isLandscape()) {
            // On a phone on its side it stands in the title bar, which leaves the page its height.
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp)) {
                SettingsSaveBar(changed, saving, syncing, onSave, onCancel)
            }
        }
        if (selectedSettingsSection == "reading") {
            Box(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                OutlinedButton(
                    onClick = { showAppearancePreview = true },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.ui_full_preview))
                }
            }
        }
        if (detail != null) {
            DesignDetail(
                style = detail,
                dark = shownDark,
                settings = readerFontSettings,
                enabled = !saving,
                onStyle = { shownDesign = it },
                onDark = { shownDark = it },
                onFullScreen = { showAppearancePreview = true },
                modifier = Modifier.weight(1f),
            )
        } else if (gallery) {
            DesignGallery(
                settings = readerFontSettings,
                enabled = !saving,
                state = galleryState,
                onOpen = {
                    shownDark = readerFontSettings.hasDarkColors
                    shownDesign = it
                },
                modifier = Modifier.weight(1f),
            )
        } else LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            userScrollEnabled = !saving,
            contentPadding = PaddingValues(top = LayoutSpacing.Section, bottom = LayoutSpacing.Bottom),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
        ) {
            if (selectedSettingsSection == null) {
                val categories = listOf(
                    SettingsCategory("designs", R.string.ui_designs, R.drawable.ic_dashboard),
                    SettingsCategory("colours", R.string.ui_colours, R.drawable.ic_palette),
                    SettingsCategory("reading", R.string.ui_reading_settings, R.drawable.ic_book),
                    SettingsCategory("psalms", R.string.ui_psalms_settings, R.drawable.ic_music_note),
                    SettingsCategory("reminders", R.string.ui_prayer_schedule_settings, R.drawable.ic_alarm),
                    SettingsCategory("general", R.string.ui_app_preferences, R.drawable.ic_church),
                    SettingsCategory("backup", R.string.ui_backup_section, R.drawable.ic_cloud),
                    SettingsCategory("widgets", R.string.ui_widgets_section, R.drawable.ic_widgets),
                )
                val showIcons = readerFontSettings.layoutStyle != AppLayoutStyle.MINIMAL
                item {
                    NextReminderCard(
                        settings = settings,
                        enabled = !saving,
                        onOpen = { selectedSettingsSection = "reminders" },
                        onAllEnabledChanged = ::setAllReminders,
                    )
                }
                item {
                    QuickSettingsCard(
                        themeMode = readerFontSettings.themeMode,
                        onThemeModeChanged = onThemeModeChanged,
                        language = prayerLanguage,
                        availableLanguages = availableLanguages,
                        onLanguageChanged = onPrayerLanguageChanged,
                        fontScale = readerFontSettings.scale,
                        onFontScaleChanged = onReaderFontScaleChanged,
                        enabled = !saving,
                    )
                }
                item {
                    val style = readerFontSettings.layoutStyle
                    val dark = readerFontSettings.hasDarkColors
                    val all = AppLayoutStyle.entries
                    SettingsFeatureCard(
                        title = stringResource(R.string.ui_designs),
                        subtitle = pluralStringResource(R.plurals.ui_hub_designs_subtitle, all.size, all.size),
                        isNew = "designs" !in seenHubPages,
                        onClick = { selectedSettingsSection = "designs" },
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                            (0 until 3).map { all[(all.indexOf(style) + it) % all.size] }.forEach { shown ->
                                DesignPreview(
                                    shown, readerFontSettings.designColours[shown.name] ?: DesignColours(), dark, readerFontSettings,
                                    Modifier.height(120.dp).aspectRatio(PREVIEW_ASPECT)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small),
                                )
                            }
                        }
                    }
                }
                item {
                    val style = readerFontSettings.layoutStyle
                    val dark = readerFontSettings.hasDarkColors
                    val revision by com.mina.agpeya.data.ColourCatalogueSync.revision.collectAsState()
                    val accents = remember(style, dark, revision) {
                        com.mina.agpeya.data.ColourCatalogues.get(style.name).palettes
                            .map { designPalette(style, dark, DesignColours(paletteId = it.id)) }
                    }
                    SettingsFeatureCard(
                        title = stringResource(R.string.ui_colours),
                        subtitle = stringResource(R.string.ui_hub_colours_subtitle),
                        isNew = "colours" !in seenHubPages,
                        onClick = { selectedSettingsSection = "colours" },
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                            accents.take(6).forEach { palette ->
                                Box(
                                    Modifier.size(36.dp).clip(CircleShape).background(Color(palette.surface))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) { Box(Modifier.size(18.dp).background(Color(palette.accent), CircleShape)) }
                            }
                        }
                    }
                }
                val tiles = categories.filter { it.id != "designs" && it.id != "colours" && it.id != "backup" }
                tiles.chunked(2).forEach { pair ->
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { category ->
                                SettingsTile(
                                    category, showIcons,
                                    onClick = { selectedSettingsSection = category.id },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                        }
                    }
                }
                item {
                    SettingsTile(
                        categories.first { it.id == "backup" }, showIcons,
                        onClick = { selectedSettingsSection = "backup" },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    )
                }
                item {
                    val version = remember {
                        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
                    }
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        SettingsCategoryRow(
                            category = SettingsCategory("about", R.string.ui_about, R.drawable.ic_info),
                            showIcon = showIcons,
                            trailing = version?.let { stringResource(R.string.ui_about_version, it) },
                            onClick = { selectedSettingsSection = "about" },
                        )
                    }
                }
            } else {
                item {
                    SettingsSectionHeader(
                        title = when {
                            hourSection && selectedPrayerKey != null ->
                                PrayerCatalog.titleFor(selectedPrayerKey!!, context)
                            else -> stringResource(
                                when (selectedSettingsSection) {
                                    "colours" -> R.string.ui_colours
                                    "reading" -> R.string.ui_reading_settings
                                    "psalms" -> R.string.ui_psalms_settings
                                    "general" -> R.string.ui_app_preferences
                                    "backup" -> R.string.ui_backup_section
                                    "widgets" -> R.string.ui_widgets_section
                                    "about" -> R.string.ui_about
                                    else -> R.string.ui_prayer_schedule_settings
                                },
                            )
                        },
                    )
                }
            }
            if (selectedSettingsSection == "about") {
                item { AboutDeveloperCard() }
            }
            if (selectedSettingsSection == "widgets") {
                item { com.mina.agpeya.widget.WidgetsSettingsCard(enabled = !saving) }
            }
            if (selectedSettingsSection == "general") {
                item {
                            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                Column(
                                    Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(stringResource(R.string.ui_home_prayers), style = MaterialTheme.typography.titleMedium)
                                    Text(stringResource(R.string.ui_home_prayers_help), style = MaterialTheme.typography.bodySmall)
                                    val hidden = readerFontSettings.hiddenPrayers
                                    PrayerCatalog.canonicalPrayers.forEach { prayer ->
                                        val shown = prayer.key !in hidden
                                        // The last shown hour stays on, so the home screen is never empty.
                                        val canToggle = !saving && (!shown ||
                                            PrayerCatalog.canonicalPrayers.count { it.key !in hidden } > 1)
                                        Row(
                                            Modifier.fillMaxWidth().toggleable(
                                                value = shown,
                                                enabled = canToggle,
                                                role = Role.Checkbox,
                                                onValueChange = { onHomePrayerToggled(prayer.key) },
                                            ),
                                            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            androidx.compose.material3.Checkbox(
                                                checked = shown,
                                                onCheckedChange = null,
                                                enabled = canToggle,
                                            )
                                            Text(PrayerCatalog.titleFor(prayer.key, context))
                                        }
                                    }
                                }
                            }
                }
            }
            if (selectedSettingsSection in COLOUR_PREVIEW_SECTIONS) {
                item {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
                    ) {
                            val backgroundPalette by key(readerFontSettings.background) {
                                produceState<List<Int>?>(initialValue = null) {
                                    try {
                                        value = withContext(Dispatchers.IO) {
                                            extractBackgroundPalette(resources, readerFontSettings.background.image)
                                        }
                                    } catch (error: CancellationException) {
                                        throw error
                                    } catch (error: Exception) {
                                        android.util.Log.e("ThemeStudio", "Unable to extract background colors", error)
                                        value = emptyList()
                                    }
                                }
                            }
                            val suggestedColors = remember(backgroundPalette) {
                                backgroundPalette?.let(::harmoniousBackgroundColors)
                            }
                    if (selectedSettingsSection == "colours") {
                            DesignColoursPage(
                                settings = readerFontSettings,
                                enabled = !saving,
                                onChange = onDesignColoursChanged,
                                onRefresh = { onRefreshColourCatalogue(readerFontSettings.layoutStyle) },
                                onThemeModeChanged = onThemeModeChanged,
                                onChangeDesign = { selectedSettingsSection = "designs" },
                                onMaterialYouChanged = onMaterialYouChanged,
                            )
                            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                Column(
                                    Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(stringResource(R.string.ui_choose_background), style = MaterialTheme.typography.titleMedium)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(ReaderBackground.entries, key = { it.name }) { background ->
                                            val selected = readerFontSettings.background == background
                                            Column(
                                                Modifier.widthIn(max = 88.dp)
                                                    .selectable(
                                                        selected = selected,
                                                        role = Role.RadioButton,
                                                        onClick = { onBackgroundChanged(background) },
                                                    ),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                            ) {
                                                Image(
                                                    painterResource(background.image),
                                                    contentDescription = stringResource(R.string.ui_background_number, background.ordinal + 1),
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(80.dp, 112.dp)
                                                        .clip(MaterialTheme.shapes.small)
                                                        .border(
                                                            if (selected) 3.dp else 1.dp,
                                                            if (selected) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.outline,
                                                            MaterialTheme.shapes.small,
                                                        ),
                                                )
                                                Text(
                                                    stringResource(R.string.ui_background_index, background.ordinal + 1),
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(stringResource(R.string.ui_overlay_color), modifier = Modifier.weight(1f))
                                        TextButton(onClick = { showOverlayColorPicker = true }) {
                                            Box(
                                                Modifier.size(24.dp).background(Color(readerFontSettings.overlayColor), CircleShape)
                                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                                            )
                                            Text(stringResource(R.string.ui_choose_color), modifier = Modifier.padding(start = 8.dp))
                                        }
                                    }
                                    TextButton(
                                        onClick = { onOverlayColorChanged(0xFF000000.toInt()) },
                                        enabled = readerFontSettings.overlayColor != 0xFF000000.toInt(),
                                    ) { Text(stringResource(R.string.ui_reset_overlay_color)) }
                                    Text(stringResource(R.string.ui_background_transparency), style = MaterialTheme.typography.titleMedium)
                                    Text(stringResource(R.string.ui_percentage, (readerFontSettings.backgroundTransparency * 100).toInt()))
                                    ValueSlider(
                                        value = readerFontSettings.backgroundTransparency,
                                        onValueChange = onBackgroundTransparencyChanged,
                                        valueRange = 0f..1f,
                                    )
                                    Text(
                                        stringResource(R.string.ui_background_transparency_help),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(stringResource(R.string.ui_background_contrast, (readerFontSettings.backgroundContrast * 100).toInt()))
                                    ValueSlider(
                                        value = readerFontSettings.backgroundContrast,
                                        onValueChange = onBackgroundContrastChanged,
                                        valueRange = 0.5f..2f,
                                    )
                                    TextButton(onClick = { onBackgroundContrastChanged(1f) }) {
                                        Text(stringResource(R.string.ui_default_contrast))
                                    }
                                    ReaderAppearancePreview(readerFontSettings)
                                }
                            }
                            if (showOverlayColorPicker) {
                                ReaderColorPickerDialog(
                                    initialColor = readerFontSettings.overlayColor,
                                    title = stringResource(R.string.ui_overlay_color),
                                    allowTransparency = false,
                                    backgroundPalette = suggestedColors,
                                    onDismiss = { showOverlayColorPicker = false },
                                    onColorSelected = {
                                        onOverlayColorChanged(it)
                                        showOverlayColorPicker = false
                                    },
                                )
                            }
                            // The older free colour tools stay, folded away under the design's own choices.
                            var showAdvanced by rememberSaveable { mutableStateOf(false) }
                            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                SettingsCategoryRow(
                                    category = SettingsCategory("advanced", R.string.ui_advanced_colours, R.drawable.ic_palette),
                                    showIcon = false,
                                    trailing = stringResource(if (showAdvanced) R.string.ui_hide else R.string.ui_show),
                                    onClick = { showAdvanced = !showAdvanced },
                                )
                            }
                            if (showAdvanced) {
                            SuggestedInterfaceThemes(
                                settings = readerFontSettings,
                                backgroundPalette = backgroundPalette,
                                onSelect = onSuggestedInterfaceTheme,
                            )
                            ThemeStudioScreen(
                                settings = readerFontSettings,
                                backgroundPalette = backgroundPalette,
                                suggestedColors = suggestedColors,
                                photoPalette = photoPalette,
                                onAccentColorChanged = onAccentColorChanged,
                                onChoosePhoto = onChooseThemePhoto,
                            )
                            InterfaceColorSettings(
                                settings = readerFontSettings,
                                backgroundPalette = suggestedColors,
                                onTextChanged = onUiTextColorChanged,
                                onSurfaceChanged = onSurfaceColorChanged,
                                onCardChanged = onCardColorChanged,
                            )
                            }
                    } else {
                            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                Column(
                                    Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(stringResource(R.string.ui_reading_style), style = MaterialTheme.typography.titleMedium)
                                    listOf(false to stringResource(R.string.ui_continuous_scroll), true to stringResource(R.string.ui_page_by_page)).forEach { (paged, label) ->
                                        Row(
                                            Modifier.fillMaxWidth().clickable { onPagedReadingChanged(paged) },
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            RadioButton(
                                                selected = pagedReading == paged,
                                                onClick = { onPagedReadingChanged(paged) },
                                            )
                                            Text(label)
                                        }
                                    }
                                }
                            }
                            ReaderFontSettingsCard(
                                settings = readerFontSettings,
                                backgroundPalette = suggestedColors,
                                onScaleChanged = onReaderFontScaleChanged,
                                onFamilyChanged = onReaderFontFamilyChanged,
                                onStyleChanged = onReaderFontStyleChanged,
                                onColorChanged = onReaderFontColorChanged,
                                onShadowColorChanged = onReaderShadowColorChanged,
                                onShadowEnabledChanged = onReaderShadowEnabledChanged,
                                onChooseFont = onChooseFont,
                            )
                            SuggestedReadingStyles(
                                settings = readerFontSettings,
                                backgroundPalette = backgroundPalette,
                                onSelect = onSuggestedReadingStyle,
                            )
                    }
                    }
                }
            }
            if (selectedSettingsSection == "backup") {
                item {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
                    ) {
                            ContentSyncCard(contentStatus, contentSyncing, onRefreshContentStatus, onSyncContent)
                            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                Column(
                                    Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                Text(stringResource(R.string.ui_cloud_sync), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(R.string.ui_sync_description),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    stringResource(R.string.ui_automatic_backup_help),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                if (changed) {
                                    Text(stringResource(R.string.ui_save_before_sync))
                                }
                                if (syncing) {
                                    CircularProgressIndicator(Modifier.size(24.dp))
                                    Text(stringResource(R.string.ui_connecting_drive))
                                }
                                var confirmRestore by rememberSaveable { mutableStateOf(false) }
                                if (backupAccount != null) {
                                    Text(stringResource(R.string.ui_backup_account, backupAccount))
                                    backupStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                }
                                OutlinedButton(onClick = onConnectBackup, enabled = !saving && !changed) {
                                    Text(if (backupAccount == null) stringResource(R.string.ui_choose_backup_account) else stringResource(R.string.ui_change_backup_account))
                                }
                                if (backupAccount != null) {
                                    TextButton(onClick = onDisconnectBackup, enabled = !saving) {
                                        Text(stringResource(R.string.ui_disable_backup))
                                    }
                                }
                                OutlinedButton(onClick = onBackup, enabled = !saving && !changed) {
                                    Text(stringResource(R.string.ui_backup_to_drive))
                                }
                                OutlinedButton(
                                    onClick = { confirmRestore = true },
                                    enabled = !saving && !changed,
                                ) {
                                    Text(stringResource(R.string.ui_restore_from_drive))
                                }
                                if (confirmRestore) {
                                    MessageDialog(
                                        onDismissRequest = { confirmRestore = false },
                                        title = { Text(stringResource(R.string.ui_restore_settings)) },
                                        text = { Text(stringResource(R.string.ui_restore_confirmation)) },
                                        confirmButton = {
                                            TextButton(onClick = {
                                                confirmRestore = false
                                                onRestore()
                                            }) { Text(stringResource(R.string.ui_restore)) }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = { confirmRestore = false }) { Text(stringResource(R.string.ui_cancel)) }
                                        },
                                    )
                                }
                                }
                            }
                    }
                }
            }
            if (hourSection && selectedPrayerKey == null) {
                if (selectedSettingsSection == "reminders") {
                    item { ReminderPermissionCard() }
                    item {
                        RemindersListCard(
                            settings = settings,
                            enabled = !saving,
                            onAllEnabledChanged = ::setAllReminders,
                            onAlarmEnabled = onAlarmEnabled,
                            onPickTime = ::pickTime,
                            onOpen = { selectedPrayerKey = it },
                        )
                    }
                } else {
                    item {
                        Text(
                            stringResource(R.string.ui_psalms_page_help),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    item {
                        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            val columns = ((maxWidth + LayoutSpacing.Section) / 166.dp).toInt().coerceAtLeast(1)
                            Column(verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section)) {
                                PrayerCatalog.canonicalPrayers.chunked(columns).forEach { prayers ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section)) {
                                        prayers.forEach { prayer ->
                                            PrayerHourCard(
                                                prayer = prayer,
                                                modifier = Modifier.weight(1f),
                                                onClick = { selectedPrayerKey = prayer.key },
                                            )
                                        }
                                        repeat(columns - prayers.size) { Box(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (hourSection && selectedPrayerKey != null) {
                items(settings.filter { it.key == selectedPrayerKey }, key = PrayerPreference::key) { preference ->
                    val prayer = PrayerCatalog.canonicalPrayers.first { it.key == preference.key }
                    if (selectedSettingsSection == "reminders") {
                        ReminderSettingsCard(
                            prayer = prayer,
                            preference = preference,
                            onAlarmEnabled = onAlarmEnabled,
                            onVolumeChanged = onVolumeChanged,
                            onPickSound = { onPickSound(preference) },
                            onResetSound = { onResetSound(preference.key) },
                            onApplyToAll = { onApplyReminderToAll(preference.key) },
                            onPickTime = { pickTime(preference.key, it) },
                            onOpenPsalms = { selectedSettingsSection = "psalms" },
                        )
                    } else {
                        PsalmSettingsCard(
                            prayer = prayer,
                            preference = preference,
                            psalms = psalmsByPrayer[preference.key].orEmpty(),
                            onPsalmModeChanged = onPsalmModeChanged,
                            onPsalmCountChanged = onPsalmCountChanged,
                            onSequentialGroupSelected = onSequentialGroupSelected,
                            onFixedPsalmToggled = onFixedPsalmToggled,
                            onResetPsalms = { onResetPsalms(preference.key) },
                            onApplyToAll = { onApplyPsalmsToAll(preference.key) },
                            onOpenReminder = { selectedSettingsSection = "reminders" },
                        )
                    }
                }
            }
        }
        if (detail != null) {
            val other = detail != readerFontSettings.layoutStyle
            DesignSaveBar(
                changed = changed || other, saving = saving, syncing = syncing,
                saveLabel = R.string.ui_save_design, unchangedLabel = R.string.ui_your_design_now,
                onSave = {
                    onLayoutStyleChanged(detail)
                    onSave()
                },
                onCancel = { shownDesign = null },
            )
        } else if (designPage && (changed || !gallery)) {
            DesignSaveBar(changed = changed, saving = saving, syncing = syncing, onSave = onSave, onCancel = onCancel)
        }
    if (showAppearancePreview) {
        val look = detail?.let {
            designLook(it, readerFontSettings.designColours[it.name] ?: DesignColours(), shownDark, readerFontSettings)
        } ?: readerFontSettings
        val preview = @Composable {
            FullAppearancePreview(settings = look, prayers = settings, onDismiss = { showAppearancePreview = false })
        }
        // A design that is only being looked at brings its own colours; the one in use already has the app's.
        if (look == readerFontSettings) preview() else MaterialTheme(
            colorScheme = appColorScheme(
                Color(look.uiTextColor ?: look.color), Color(look.accentColor), look.surfaceColor?.let(::Color), look.cardColor?.let(::Color),
            ),
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
            content = preview,
        )
    }
}
}

/** Sections whose changes the full preview button shows. */
private val COLOUR_PREVIEW_SECTIONS = setOf("colours", "reading")

@Composable
private fun ThemeSectionLabel(title: String) {
    Text(
        title,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(MaterialTheme.shapes.small)
            .background(readableHeadingSurface(MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.surface))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun SuggestedReadingStyles(
    settings: ReaderFontSettings,
    backgroundPalette: List<Int>?,
    onSelect: (SuggestedReadingStyle) -> Unit,
) {
    val styles = remember(backgroundPalette) { backgroundPalette?.let(::suggestReadingStyles) }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.ui_reading_suggestions), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ui_reading_suggestions_help), style = MaterialTheme.typography.bodySmall)
            when {
                styles == null -> CircularProgressIndicator(Modifier.size(24.dp))
                styles.isEmpty() -> Text(stringResource(R.string.ui_background_palette_unavailable))
                else -> styles.forEach { suggestion ->
                    val selected = settings.color == suggestion.text &&
                        settings.overlayColor == suggestion.overlay &&
                        kotlin.math.abs(settings.backgroundTransparency - suggestion.opacity) < 0.0001f
                    val preview = settings.copy(
                        color = suggestion.text,
                        overlayColor = suggestion.overlay,
                        backgroundTransparency = suggestion.opacity,
                    )
                    Text(
                        stringResource(if (suggestion.darkOverlay) R.string.ui_reading_light_text else R.string.ui_reading_dark_text),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    ReaderAppearancePreview(preview)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selected, onClick = { onSelect(suggestion) })
                        TextButton(onClick = { onSelect(suggestion) }) {
                            Text(stringResource(if (selected) R.string.ui_suggested_theme_selected else R.string.ui_use_suggested_reading))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestedInterfaceThemes(
    settings: ReaderFontSettings,
    backgroundPalette: List<Int>?,
    onSelect: (SuggestedInterfaceTheme) -> Unit,
) {
    val themes = remember(backgroundPalette) {
        backgroundPalette?.let(::suggestInterfaceThemes)
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.ui_suggested_interface_themes), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ui_suggested_interface_help), style = MaterialTheme.typography.bodySmall)
            when {
                themes == null -> CircularProgressIndicator(Modifier.size(24.dp))
                themes.isEmpty() -> Text(stringResource(R.string.ui_background_palette_unavailable))
                else -> themes.forEach { theme ->
                    val selected = settings.accentColor == theme.accent &&
                        settings.uiTextColor == theme.text &&
                        settings.surfaceColor == theme.surface &&
                        settings.cardColor == theme.card
                    Column(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                            .background(Color(theme.surface))
                            .border(1.dp, Color(theme.text).copy(alpha = 0.4f), MaterialTheme.shapes.medium)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            stringResource(if (theme.dark) R.string.ui_suggested_dark else R.string.ui_suggested_light),
                            color = Color(theme.text),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                                .background(Color(theme.card)).padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.ui_suggested_card_sample), color = Color(theme.text))
                            Text(stringResource(R.string.ui_suggested_accent_sample), color = Color(theme.accent))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelect(theme) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = Color(theme.accent),
                                    unselectedColor = Color(theme.text),
                                ),
                            )
                            TextButton(onClick = { onSelect(theme) }) {
                                Text(
                                    stringResource(if (selected) R.string.ui_suggested_theme_selected else R.string.ui_use_suggested_theme),
                                    color = Color(theme.accent),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeStudioScreen(
    settings: ReaderFontSettings,
    backgroundPalette: List<Int>?,
    suggestedColors: List<Int>?,
    photoPalette: List<Int>,
    onAccentColorChanged: (Int) -> Unit,
    onChoosePhoto: () -> Unit,
) {
    var photoSourceSelected by rememberSaveable(settings.background) {
        mutableStateOf(false)
    }
    var showColorPicker by rememberSaveable { mutableStateOf(false) }
    val palette = if (photoSourceSelected) photoPalette else backgroundPalette
    val accentColor = Color(settings.accentColor)
    val previewTextColor = if (accentColor.luminance() > 0.179f) Color.Black else Color.White

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(R.string.ui_theme_choose_source),
                    style = MaterialTheme.typography.titleMedium,
                )
                listOf(
                    false to stringResource(R.string.ui_theme_reading_background),
                    true to stringResource(R.string.ui_theme_photo),
                ).forEach { (fromPhoto, label) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { photoSourceSelected = fromPhoto },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = photoSourceSelected == fromPhoto,
                            onClick = { photoSourceSelected = fromPhoto },
                        )
                        Text(label)
                    }
                }

                if (photoSourceSelected) {
                    if (photoPalette.isEmpty()) {
                        Text(
                            stringResource(R.string.ui_theme_photo_help),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    OutlinedButton(onClick = onChoosePhoto, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.ui_theme_pick_photo))
                    }
                } else {
                    Image(
                        painter = painterResource(settings.background.image),
                        contentDescription = stringResource(R.string.ui_theme_reading_background),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(104.dp)
                            .clip(MaterialTheme.shapes.medium),
                    )
                }

                Text(
                    if (photoSourceSelected) {
                        stringResource(R.string.ui_theme_photo_palette)
                    } else {
                        stringResource(
                            R.string.ui_theme_background_palette,
                            settings.background.ordinal + 1,
                        )
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                if (palette == null) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                } else if (palette.isEmpty() && !photoSourceSelected) {
                    Text(stringResource(R.string.ui_background_palette_unavailable))
                } else if (palette.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(palette) { color ->
                            val selected = settings.accentColor == color
                            Column(
                                Modifier.selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { onAccentColorChanged(color) },
                                ).padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    Modifier.size(44.dp)
                                        .background(Color(color), CircleShape)
                                        .border(
                                            if (selected) 3.dp else 1.dp,
                                            MaterialTheme.colorScheme.onSurface,
                                            CircleShape,
                                        ),
                                )
                                Text(
                                    stringResource(R.string.ui_color_hex, color),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }

                TextButton(onClick = { showColorPicker = true }) {
                    Text(stringResource(R.string.ui_theme_custom_color))
                }
                Box(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                        .background(accentColor).padding(16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        stringResource(R.string.ui_theme_preview_sample),
                        color = previewTextColor,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Text(
                    stringResource(R.string.ui_theme_preview_help),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    if (showColorPicker) {
        ReaderColorPickerDialog(
            initialColor = settings.accentColor,
            title = stringResource(R.string.ui_theme_custom_color),
            allowTransparency = false,
            backgroundPalette = suggestedColors,
            onDismiss = { showColorPicker = false },
            onColorSelected = {
                onAccentColorChanged(it)
                showColorPicker = false
            },
        )
    }
}

@Composable
private fun InterfaceColorSettings(
    settings: ReaderFontSettings,
    backgroundPalette: List<Int>?,
    onTextChanged: (Int?) -> Unit,
    onSurfaceChanged: (Int?) -> Unit,
    onCardChanged: (Int?) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    val rows = listOf(
        Triple("text", R.string.ui_interface_text_color, settings.uiTextColor ?: settings.color),
        Triple("surface", R.string.ui_surface_color, settings.surfaceColor ?: colors.surface.toArgb()),
        Triple("card", R.string.ui_card_color, settings.cardColor ?: colors.surfaceVariant.toArgb()),
    )
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.ui_interface_colors), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ui_interface_colors_help), style = MaterialTheme.typography.bodySmall)
            rows.forEach { (key, label, value) ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(label), modifier = Modifier.weight(1f))
                    TextButton(onClick = { selected = key }) {
                        Box(Modifier.size(24.dp).background(Color(value), CircleShape)
                            .border(1.dp, colors.outline, CircleShape))
                        Text(stringResource(R.string.ui_choose_color), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
            TextButton(onClick = {
                onTextChanged(null)
                onSurfaceChanged(null)
                onCardChanged(null)
            }) { Text(stringResource(R.string.ui_reset_interface_colors)) }
        }
    }
    val row = rows.firstOrNull { it.first == selected }
    if (row != null) {
        ReaderColorPickerDialog(
            initialColor = row.third,
            title = stringResource(row.second),
            allowTransparency = false,
            backgroundPalette = backgroundPalette,
            onDismiss = { selected = null },
            onColorSelected = { color ->
                when (row.first) {
                    "text" -> onTextChanged(color)
                    "surface" -> onSurfaceChanged(color)
                    "card" -> onCardChanged(color)
                }
                selected = null
            },
        )
    }
}

@Composable
private fun ReaderFontSettingsCard(
    settings: ReaderFontSettings,
    backgroundPalette: List<Int>?,
    onScaleChanged: (Float) -> Unit,
    onFamilyChanged: (ReaderFontFamily) -> Unit,
    onStyleChanged: (ReaderFontStyle) -> Unit,
    onColorChanged: (Int) -> Unit,
    onShadowColorChanged: (Int?) -> Unit,
    onShadowEnabledChanged: (Boolean) -> Unit,
    onChooseFont: () -> Unit,
) {
    var scale by remember(settings.scale) { mutableFloatStateOf(settings.scale) }
    var showColorPicker by rememberSaveable { mutableStateOf(false) }
    var showShadowColorPicker by rememberSaveable { mutableStateOf(false) }
    val selectedColor = Color(settings.color)
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.ui_reading_font), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ui_font_settings_help))
            Text(stringResource(R.string.ui_font_size, (scale * 100).toInt()))
            ValueSlider(
                value = scale,
                onValueChange = {
                    scale = it
                    onScaleChanged(it)
                },
                valueRange = 0.8f..1.6f,
                steps = 7,
            )
            Text(stringResource(R.string.ui_font_family), style = MaterialTheme.typography.titleSmall)
            ReaderFontFamily.entries.forEach { family ->
                val label = when (family) {
                    ReaderFontFamily.DEFAULT -> stringResource(R.string.ui_font_default)
                    ReaderFontFamily.SERIF -> stringResource(R.string.ui_font_serif)
                    ReaderFontFamily.MONOSPACE -> stringResource(R.string.ui_font_monospace)
                }
                Row(
                    Modifier.fillMaxWidth().clickable { onFamilyChanged(family) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = settings.importedFont == null && settings.family == family,
                        onClick = { onFamilyChanged(family) },
                    )
                    Text(label)
                }
            }
            OutlinedButton(onClick = onChooseFont, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (settings.importedFont == null) R.string.ui_import_font else R.string.ui_import_font_selected))
            }
            Text(stringResource(R.string.ui_import_font_help), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.ui_font_style), style = MaterialTheme.typography.titleSmall)
            ReaderFontStyle.entries.forEach { style ->
                val label = when (style) {
                    ReaderFontStyle.REGULAR -> stringResource(R.string.ui_font_regular)
                    ReaderFontStyle.BOLD -> stringResource(R.string.ui_font_bold)
                    ReaderFontStyle.ITALIC -> stringResource(R.string.ui_font_italic)
                    ReaderFontStyle.BOLD_ITALIC -> stringResource(R.string.ui_font_bold_italic)
                }
                Row(
                    Modifier.fillMaxWidth().clickable { onStyleChanged(style) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = settings.style == style,
                        onClick = { onStyleChanged(style) },
                    )
                    Text(label)
                }
            }
            Text(
                stringResource(R.string.ui_font_color_visibility_help),
                style = MaterialTheme.typography.bodySmall,
            )
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.ui_font_color), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { showColorPicker = true }) {
                    Box(
                        Modifier.padding(end = 8.dp).size(24.dp)
                            .background(selectedColor, CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                    )
                    Text(stringResource(R.string.ui_choose_color))
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.ui_use_text_shadow), style = MaterialTheme.typography.titleSmall)
                Switch(
                    checked = settings.shadowEnabled,
                    onCheckedChange = onShadowEnabledChanged,
                )
            }
            if (settings.shadowEnabled) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.ui_shadow_color), style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { showShadowColorPicker = true }) {
                        Box(
                            Modifier.padding(end = 8.dp).size(24.dp)
                                .background(
                                    readerTextShadow(selectedColor, settings.shadowColor)?.color
                                        ?: Color.Transparent,
                                    CircleShape,
                                )
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                        )
                        Text(stringResource(R.string.ui_choose_color))
                    }
                }
                TextButton(
                    onClick = { onShadowColorChanged(null) },
                    enabled = settings.shadowColor != null,
                ) {
                    Text(stringResource(R.string.ui_automatic_shadow_color))
                }
            }
            ReaderAppearancePreview(settings.copy(scale = scale))
        }
    }
    if (showColorPicker) {
        ReaderColorPickerDialog(
            initialColor = settings.color,
            backgroundPalette = backgroundPalette,
            onDismiss = { showColorPicker = false },
            onColorSelected = {
                onColorChanged(it)
                showColorPicker = false
            },
        )
    }
    if (showShadowColorPicker) {
        ReaderColorPickerDialog(
            initialColor = settings.shadowColor ?: if (selectedColor.luminance() > 0.5f) {
                0xE6000000.toInt()
            } else {
                0xE6FFFFFF.toInt()
            },
            title = stringResource(R.string.ui_choose_shadow_color),
            backgroundPalette = backgroundPalette,
            onDismiss = { showShadowColorPicker = false },
            onColorSelected = {
                onShadowColorChanged(it)
                showShadowColorPicker = false
            },
        )
    }
}

@Composable
private fun FullAppearancePreview(
    settings: ReaderFontSettings,
    prayers: List<PrayerPreference>,
    onDismiss: () -> Unit,
) {
    var previewTab by rememberSaveable { mutableIntStateOf(0) }
    val sampleReading = PrayerReading(
        prayer = PrayerCatalog.canonicalPrayers.first(),
        sections = listOf(
            PrayerSection(-1, "Prime", "preview_1", 0, stringResource(R.string.ui_preview_section_one), stringResource(R.string.ui_preview_text)),
            PrayerSection(-2, "Prime", "preview_2", 1, stringResource(R.string.ui_preview_section_two), stringResource(R.string.ui_preview_text)),
            PrayerSection(-3, "Prime", "preview_3", 2, stringResource(R.string.ui_suggested_card_sample), stringResource(R.string.ui_preview_text)),
        ),
        language = if (LocalLayoutDirection.current == LayoutDirection.Rtl) PrayerLanguage.ARABIC else PrayerLanguage.ENGLISH,
    )
    val sectionsDrawer = rememberDrawerState(DrawerValue.Closed)

    Dialog(
        onDismissRequest = onDismiss,
        // Draw behind the status and navigation bars, like the app itself, instead of leaving them dimmed.
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val dialogView = LocalView.current
        val lightBars = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        DisposableEffect(dialogView, lightBars) {
            (dialogView.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.getInsetsController(window, dialogView).apply {
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
            }
            onDispose {}
        }
        Box(Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(settings.background.image),
                contentDescription = stringResource(R.string.ui_background_preview),
                contentScale = ContentScale.Crop,
                colorFilter = backgroundContrastFilter(settings.backgroundContrast),
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier.fillMaxSize().background(
                    Color(settings.overlayColor).copy(alpha = settings.backgroundTransparency),
                ),
            )
            val page = @Composable {
                if (previewTab == 0) {
                    val previewContext = LocalContext.current
                    val eventStore = remember { com.mina.agpeya.events.EventStore(previewContext) }
                    // Unreadable saved gatherings must not close the preview.
                    val joinedEvents by remember { eventStore.events.catch { emit(emptyList()) } }.collectAsState(initial = emptyList())
                    LayoutHomeScreen(
                        layout = settings.layoutStyle,
                        prayers = prayers,
                        fontSettings = settings,
                        onOpenPrayer = { previewTab = 1 },
                        onPrayerSettings = {},
                        onOpenEvents = {},
                        events = joinedEvents.shownOnHome(),
                    )
                } else {
                    ReadingScreen(sampleReading, sectionsDrawer, paged = false, fontSettings = settings)
                }
            }
            if (isLandscape()) {
                // The controls take the place of the app's own side bar, so the page has the size it has in the app.
                Row(Modifier.fillMaxSize()) {
                    LayoutSideBar(
                        layout = settings.layoutStyle,
                        selectedTab = previewTab,
                        onSelect = { previewTab = it },
                        tabs = listOf(
                            Triple(0, R.drawable.ic_prayers, R.string.ui_preview_home),
                            Triple(1, R.drawable.ic_book, R.string.ui_preview_reading),
                        ),
                        menu = {
                            IconButton(onClick = onDismiss) {
                                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.ui_back))
                            }
                        },
                    )
                    Column(Modifier.weight(1f).navigationBarsPadding()) {
                        Spacer(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding())
                        Box(Modifier.weight(1f).fillMaxWidth()) { page() }
                    }
                }
            } else Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                Column(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.ui_full_preview),
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                stringResource(R.string.ui_preview_layout, stringResource(settings.layoutStyle.title)),
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        ) { Text(stringResource(R.string.ui_back)) }
                    }
                    PillChoices(
                        options = listOf(
                            0 to stringResource(R.string.ui_preview_home),
                            1 to stringResource(R.string.ui_preview_reading),
                        ),
                        selected = previewTab,
                        onChange = { previewTab = it },
                        enabled = { true },
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth()) { page() }
                if (previewTab == 0) {
                    LayoutBottomBar(settings.layoutStyle, selectedTab = 0, onSelect = {})
                }
            }
        }
    }
}

@Composable
private fun ReaderAppearancePreview(settings: ReaderFontSettings) {
    val photo = painterResource(settings.background.image)
    val scrollState = key(settings.background) { rememberScrollState() }
    val color = Color(settings.color)
    val textShadow = readerTextShadow(color, settings.shadowColor, settings.shadowEnabled)
    val previewStyle = readerTextStyle(MaterialTheme.typography.bodyLarge, settings, textShadow)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.ui_preview_help),
            style = MaterialTheme.typography.bodySmall,
        )
        Box(
            Modifier.fillMaxWidth().height(200.dp).clip(MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            Column(Modifier.fillMaxSize().verticalScroll(scrollState)) {
                Image(
                    painter = photo,
                    contentDescription = stringResource(R.string.ui_background_preview),
                    contentScale = ContentScale.FillWidth,
                    colorFilter = backgroundContrastFilter(settings.backgroundContrast),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp)
                        .aspectRatio(photo.intrinsicSize.width / photo.intrinsicSize.height),
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    Color(settings.overlayColor).copy(alpha = settings.backgroundTransparency),
                ),
            )
            Text(
                stringResource(R.string.ui_preview_text),
                modifier = Modifier.padding(16.dp),
                style = previewStyle,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun ReaderColorPickerDialog(
    initialColor: Int,
    onDismiss: () -> Unit,
    onColorSelected: (Int) -> Unit,
    title: String = stringResource(R.string.ui_choose_font_color),
    allowTransparency: Boolean = true,
    backgroundPalette: List<Int>?,
) {
    val initialHsv = remember(initialColor) { colorToHsv(initialColor) }
    var hue by remember(initialColor) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember(initialColor) { mutableFloatStateOf(initialHsv[1]) }
    var brightness by remember(initialColor) { mutableFloatStateOf(initialHsv[2]) }
    var alpha by remember(initialColor) {
        mutableFloatStateOf(
            if (allowTransparency) android.graphics.Color.alpha(initialColor) / 255f else 1f,
        )
    }
    var pickerColor by remember(initialColor) { mutableIntStateOf(initialColor) }
    fun formatHex(color: Int): String = if (allowTransparency) {
        String.format(Locale.ROOT, "%08X", color)
    } else {
        String.format(Locale.ROOT, "%06X", color and 0xFFFFFF)
    }
    var hex by remember(initialColor, allowTransparency) { mutableStateOf(formatHex(initialColor)) }
    val validHex = if (allowTransparency) hex.matches(Regex("[0-9a-fA-F]{8}"))
        else hex.matches(Regex("[0-9a-fA-F]{6}"))

    fun updateColor(color: Int) {
        pickerColor = color
        hex = formatHex(color)
    }

    fun updateFromHsv() {
        updateColor(
            android.graphics.Color.HSVToColor(
                (alpha * 255).toInt(),
                floatArrayOf(hue, saturation, brightness),
            ),
        )
    }

    MessageDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(R.string.ui_background_color_suggestions),
                    style = MaterialTheme.typography.titleSmall,
                )
                when {
                    backgroundPalette == null -> CircularProgressIndicator(Modifier.size(24.dp))
                    backgroundPalette.isEmpty() -> Text(stringResource(R.string.ui_background_palette_unavailable))
                    else -> Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        backgroundPalette.forEach { color ->
                            val selected = pickerColor and 0xFFFFFF == color and 0xFFFFFF
                            Column(
                                Modifier.selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = {
                                        val hsv = colorToHsv(color)
                                        hue = hsv[0]
                                        saturation = hsv[1]
                                        brightness = hsv[2]
                                        val currentAlpha = if (allowTransparency) pickerColor and (0xFF shl 24)
                                            else 0xFF shl 24
                                        updateColor(currentAlpha or (color and 0xFFFFFF))
                                    },
                                ).padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    Modifier.size(40.dp).background(Color(color), CircleShape)
                                        .border(
                                            if (selected) 3.dp else 1.dp,
                                            MaterialTheme.colorScheme.onSurface,
                                            CircleShape,
                                        ),
                                )
                                Text(
                                    stringResource(R.string.ui_color_hex, color),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
                HueColorWheel(
                    hue = hue,
                    saturation = saturation,
                    brightness = brightness,
                    onColorChanged = { newHue, newSaturation ->
                        hue = newHue
                        saturation = newSaturation
                        updateFromHsv()
                    },
                )
                Row(
                    Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(24.dp).background(Color(pickerColor))
                            .border(1.dp, MaterialTheme.colorScheme.outline),
                    )
                    Text(stringResource(R.string.ui_color_hex, pickerColor))
                }
                OutlinedTextField(
                    value = hex,
                    onValueChange = { value ->
                        hex = value.removePrefix("#")
                        val valid = if (allowTransparency) hex.matches(Regex("[0-9a-fA-F]{8}"))
                            else hex.matches(Regex("[0-9a-fA-F]{6}"))
                        if (valid) {
                            val parsed = hex.toLong(16).toInt()
                            pickerColor = if (allowTransparency) parsed else parsed or (0xFF shl 24)
                            val hsv = colorToHsv(pickerColor)
                            hue = hsv[0]
                            saturation = hsv[1]
                            brightness = hsv[2]
                            alpha = android.graphics.Color.alpha(pickerColor) / 255f
                        }
                    },
                    label = {
                        Text(stringResource(if (allowTransparency) R.string.ui_hex_argb else R.string.ui_hex_rgb))
                    },
                    isError = !validHex,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (allowTransparency) {
                    Text(stringResource(R.string.ui_transparency))
                    ColorGradientSlider(
                        value = alpha,
                        startColor = Color(pickerColor).copy(alpha = 0f),
                        endColor = Color(pickerColor).copy(alpha = 1f),
                        checkerboard = true,
                        onValueChange = {
                            alpha = it
                            updateFromHsv()
                        },
                    )
                }
                Text(stringResource(R.string.ui_brightness))
                ColorGradientSlider(
                    value = brightness,
                    startColor = Color.Black,
                    endColor = Color(
                        android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, 1f)),
                    ),
                    onValueChange = {
                        brightness = it
                        updateFromHsv()
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onColorSelected(pickerColor) }, enabled = validHex) {
                Text(stringResource(R.string.ui_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_cancel)) }
        },
    )
}

@Composable
private fun ColorGradientSlider(
    value: Float,
    startColor: Color,
    endColor: Color,
    onValueChange: (Float) -> Unit,
    checkerboard: Boolean = false,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(20.dp)) {
                if (checkerboard) {
                    val cell = 5.dp.toPx()
                    val columns = kotlin.math.ceil(size.width / cell).toInt()
                    val rows = kotlin.math.ceil(size.height / cell).toInt()
                    for (row in 0 until rows) {
                        for (column in 0 until columns) {
                            drawRect(
                                if ((row + column) % 2 == 0) Color.White else Color.LightGray,
                                topLeft = Offset(column * cell, row * cell),
                                size = androidx.compose.ui.geometry.Size(
                                    minOf(cell, size.width - column * cell),
                                    minOf(cell, size.height - row * cell),
                                ),
                            )
                        }
                    }
                }
                drawRect(Brush.horizontalGradient(listOf(startColor, endColor)))
            }
            ValueSlider(
                value = value,
                onValueChange = onValueChange,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent,
                ),
            )
        }
    }
}

@Composable
private fun HueColorWheel(
    hue: Float,
    saturation: Float,
    brightness: Float,
    onColorChanged: (Float, Float) -> Unit,
) {
    val updateAtPosition: (Offset, Float, Float) -> Unit = { position, width, height ->
        val center = Offset(width / 2f, height / 2f)
        val dx = position.x - center.x
        val dy = position.y - center.y
        val distance = kotlin.math.sqrt(dx * dx + dy * dy)
        val radius = minOf(width, height) * 0.47f
        val angle = Math.toDegrees(kotlin.math.atan2(dy, dx).toDouble())
        onColorChanged(
            ((360.0 - angle) % 360.0).toFloat(),
            (distance / radius).coerceIn(0f, 1f),
        )
    }
    val latestUpdateAtPosition = rememberUpdatedState(updateAtPosition)

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.widthIn(max = 280.dp).fillMaxWidth().aspectRatio(1f)
                .pointerInput(Unit) {
                    detectTapGestures {
                        latestUpdateAtPosition.value(
                            it,
                            size.width.toFloat(),
                            size.height.toFloat(),
                        )
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        latestUpdateAtPosition.value(
                            change.position,
                            size.width.toFloat(),
                            size.height.toFloat(),
                        )
                    }
                },
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = minOf(size.width, size.height) * 0.47f
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(
                        Color.Red, Color.Magenta, Color.Blue, Color.Cyan,
                        Color.Green, Color.Yellow, Color.Red,
                    ),
                    center,
                ),
                radius = radius,
                center = center,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.White, Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
            drawCircle(Color.Black.copy(alpha = 1f - brightness), radius, center)
            val angle = Math.toRadians(-hue.toDouble())
            val indicator = Offset(
                center.x + kotlin.math.cos(angle).toFloat() * radius * saturation,
                center.y + kotlin.math.sin(angle).toFloat() * radius * saturation,
            )
            drawCircle(Color.Black, 9.dp.toPx(), indicator)
            drawCircle(Color.White, 8.dp.toPx(), indicator)
            drawCircle(
                Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, brightness))),
                5.dp.toPx(),
                indicator,
            )
        }
    }
}

internal fun backgroundContrastFilter(contrast: Float): ColorFilter {
    val offset = 127.5f * (1f - contrast)
    return ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, offset,
                0f, contrast, 0f, 0f, offset,
                0f, 0f, contrast, 0f, offset,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
}

private fun colorToHsv(color: Int): FloatArray =
    FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) }

@Composable
private fun ReminderPermissionCard() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var notificationsAllowed by remember { mutableStateOf(true) }
    var exactAlarmsAllowed by remember { mutableStateOf(true) }
    var batteryUnrestricted by remember { mutableStateOf(true) }
    var showBatterySteps by remember { mutableStateOf(false) }
    // Re-read on resume: all three are changed in system settings, which this screen sends people to.
    DisposableEffect(lifecycle) {
        fun updatePermissions() {
            notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
            exactAlarmsAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                context.getSystemService(android.app.AlarmManager::class.java).canScheduleExactAlarms()
            batteryUnrestricted = context.getSystemService(android.os.PowerManager::class.java)
                ?.isIgnoringBatteryOptimizations(context.packageName) ?: true
        }
        updatePermissions()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) updatePermissions()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.ui_alarm_accuracy), style = MaterialTheme.typography.titleMedium)
            if (!notificationsAllowed) {
                Text(stringResource(R.string.ui_notifications_disabled), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                            } else {
                                Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    "package:${context.packageName}".toUri(),
                                )
                            },
                        )
                    },
                ) {
                    Text(stringResource(R.string.events_notification_settings))
                }
            }
            Text(
                if (exactAlarmsAllowed) stringResource(R.string.ui_exact_alarms_allowed)
                else stringResource(R.string.ui_exact_alarms_prompt),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmsAllowed) {
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(
                                android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                "package:${context.packageName}".toUri(),
                            ),
                        )
                    },
                ) {
                    Text(stringResource(R.string.ui_open_exact_alarm_settings))
                }
            }
            // Optional: widgets and alarms work without it, but some phones (Samsung's sleeping
            // apps) delay background work for restricted apps. The icon shows the current state.
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(if (batteryUnrestricted) R.drawable.ic_check else R.drawable.ic_info),
                    contentDescription = null,
                    tint = if (batteryUnrestricted) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    if (batteryUnrestricted) stringResource(R.string.ui_battery_unrestricted)
                    else stringResource(R.string.ui_battery_restricted),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (!batteryUnrestricted) {
                OutlinedButton(onClick = { showBatterySteps = true }) {
                    Text(stringResource(R.string.ui_open_battery_settings))
                }
            }
        }
    }
    // The system page differs by phone, so say where to tap before sending people there.
    if (showBatterySteps) {
        MessageDialog(
            onDismissRequest = { showBatterySteps = false },
            title = { Text(stringResource(R.string.ui_battery_steps_title)) },
            text = { Text(stringResource(R.string.ui_battery_steps)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBatterySteps = false
                        context.startActivity(
                            Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                "package:${context.packageName}".toUri(),
                            ),
                        )
                    },
                ) { Text(stringResource(R.string.ui_open_battery_settings)) }
            },
            dismissButton = {
                TextButton(onClick = { showBatterySteps = false }) { Text(stringResource(R.string.ui_cancel)) }
            },
        )
    }
}

@Composable
private fun HourLink(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text("$label ›") }
}

@Composable
private fun ReminderSettingsCard(
    prayer: PrayerSpec,
    preference: PrayerPreference,
    onAlarmEnabled: (String, Boolean) -> Unit,
    onVolumeChanged: (String, Float) -> Unit,
    onPickSound: () -> Unit,
    onResetSound: () -> Unit,
    onApplyToAll: () -> Unit,
    onPickTime: (String) -> Unit,
    onOpenPsalms: () -> Unit,
) {
    var sliderValue by remember(preference.volume) { mutableFloatStateOf(preference.volume) }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    TextButton(onClick = { onPickTime(preference.time) }) {
                        Text(stringResource(R.string.ui_alarm_time, preference.time))
                    }
                }
                Switch(
                    checked = preference.enabled,
                    onCheckedChange = { onAlarmEnabled(prayer.key, it) },
                )
            }
                Text(stringResource(R.string.ui_alarm_volume, (sliderValue * 100).toInt()))
                ValueSlider(
                    value = sliderValue,
                    onValueChange = {
                        sliderValue = it
                        onVolumeChanged(prayer.key, it)
                    },
                    valueRange = 0f..1f,
                )
                Text(stringResource(R.string.ui_choose_alarm_sound), style = MaterialTheme.typography.titleSmall)
                val soundContext = LocalContext.current
                val pickedTitle = remember(preference.soundUri) {
                    preference.soundUri?.let { uri ->
                        runCatching { RingtoneManager.getRingtone(soundContext, uri.toUri())?.getTitle(soundContext) }
                            .getOrNull()
                    }
                }
                Column(Modifier.selectableGroup()) {
                    Row(
                        Modifier.fillMaxWidth().selectable(
                            selected = preference.soundUri == null,
                            role = Role.RadioButton,
                            onClick = onResetSound,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = preference.soundUri == null, onClick = null)
                        Text(stringResource(R.string.ui_app_alarm_sound), Modifier.padding(start = 8.dp))
                    }
                    Row(
                        Modifier.fillMaxWidth().selectable(
                            selected = preference.soundUri != null,
                            role = Role.RadioButton,
                            onClick = onPickSound,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = preference.soundUri != null, onClick = null)
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(stringResource(R.string.ui_picked_alarm_sound))
                            if (preference.soundUri != null) {
                                Text(
                                    pickedTitle ?: stringResource(R.string.ui_picked_alarm_sound_unknown),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
                if (preference.soundUri != null) {
                    TextButton(onClick = onPickSound) {
                        Text(stringResource(R.string.ui_change_alarm_sound))
                    }
                }
                HorizontalDivider()
                Text(stringResource(R.string.ui_apply_reminder_all_help), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = onApplyToAll) {
                    Text(stringResource(R.string.ui_apply_to_all))
                }
                HourLink(stringResource(R.string.ui_hour_psalms_link), onOpenPsalms)
        }
    }
}

@Composable
private fun PsalmSettingsCard(
    prayer: PrayerSpec,
    preference: PrayerPreference,
    psalms: List<PrayerSection>,
    onPsalmModeChanged: (String, PsalmMode) -> Unit,
    onPsalmCountChanged: (String, Int) -> Unit,
    onSequentialGroupSelected: (String, Int) -> Unit,
    onFixedPsalmToggled: (String, String) -> Unit,
    onResetPsalms: () -> Unit,
    onApplyToAll: () -> Unit,
    onOpenReminder: () -> Unit,
) {
    var countValue by remember(preference.psalmCount) { mutableFloatStateOf(preference.psalmCount.toFloat()) }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PsalmSettings(
                    prayer = prayer,
                    preference = preference,
                    psalms = psalms,
                    countValue = countValue,
                    onCountValueChanged = {
                        countValue = it
                        onPsalmCountChanged(prayer.key, it.toInt())
                    },
                    onCountChangeFinished = { onPsalmCountChanged(prayer.key, countValue.toInt()) },
                    onPsalmModeChanged = onPsalmModeChanged,
                    onSequentialGroupSelected = onSequentialGroupSelected,
                    onFixedPsalmToggled = onFixedPsalmToggled,
                    onResetPsalms = onResetPsalms,
                )
                HorizontalDivider()
                Text(stringResource(R.string.ui_apply_psalms_all_help), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = onApplyToAll) {
                    Text(stringResource(R.string.ui_apply_to_all))
                }
                HourLink(stringResource(R.string.ui_hour_reminder_link), onOpenReminder)
        }
    }
}

@Composable
private fun PsalmSettings(
    prayer: PrayerSpec,
    preference: PrayerPreference,
    psalms: List<PrayerSection>,
    countValue: Float,
    onCountValueChanged: (Float) -> Unit,
    onCountChangeFinished: () -> Unit,
    onPsalmModeChanged: (String, PsalmMode) -> Unit,
    onSequentialGroupSelected: (String, Int) -> Unit,
    onFixedPsalmToggled: (String, String) -> Unit,
    onResetPsalms: () -> Unit,
) {
    val resources = LocalResources.current
    val modeLabels = mapOf(
        PsalmMode.RANDOM to stringResource(R.string.ui_psalm_random),
        PsalmMode.SEQUENTIAL to stringResource(R.string.ui_psalm_sequential),
        PsalmMode.FIXED to stringResource(R.string.ui_psalm_fixed),
        PsalmMode.ALL to stringResource(R.string.ui_psalm_all),
    )
    Text(stringResource(R.string.ui_psalm_selection_mode), style = MaterialTheme.typography.titleSmall)
    TextButton(onClick = onResetPsalms) {
        Text(stringResource(R.string.ui_reset_psalms))
    }
    PsalmMode.entries.forEach { mode ->
        Row(
            Modifier.fillMaxWidth().clickable { onPsalmModeChanged(prayer.key, mode) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = preference.psalmMode == mode,
                onClick = { onPsalmModeChanged(prayer.key, mode) },
            )
            Text(modeLabels.getValue(mode))
        }
    }
    if (psalms.isNotEmpty()) {
        if (preference.psalmMode == PsalmMode.RANDOM ||
            preference.psalmMode == PsalmMode.SEQUENTIAL
        ) {
            val selectedCount = countValue.toInt().coerceIn(1, psalms.size)
            Text(stringResource(R.string.ui_psalm_count, selectedCount))
            ValueSlider(
                value = countValue.coerceIn(1f, psalms.size.toFloat()),
                onValueChange = onCountValueChanged,
                onValueChangeFinished = onCountChangeFinished,
                valueRange = 1f..psalms.size.toFloat(),
                steps = (psalms.size - 2).coerceAtLeast(0),
            )
            if (preference.psalmMode == PsalmMode.SEQUENTIAL) {
                var groupMenuExpanded by rememberSaveable(prayer.key) {
                    mutableStateOf(false)
                }
                val groupOffsets = (psalms.indices step selectedCount).toList()
                val selectedGroup = ((preference.sequentialOffset % psalms.size) /
                    selectedCount).coerceIn(groupOffsets.indices)
                val groupLabel: (Int) -> String = { groupIndex ->
                    val start = groupOffsets[groupIndex]
                    val end = (start + selectedCount - 1).coerceAtMost(psalms.lastIndex)
                    val psalmRange = if (start == end) {
                        psalms[start].displayTitle
                    } else {
                        resources.getString(R.string.ui_psalm_range, psalms[start].displayTitle, psalms[end].displayTitle)
                    }
                    resources.getString(R.string.ui_psalm_group, groupIndex + 1, psalmRange)
                }
                Text(stringResource(R.string.ui_next_psalm_group), style = MaterialTheme.typography.titleSmall)
                Box {
                    OutlinedButton(onClick = { groupMenuExpanded = true }) {
                        Text(groupLabel(selectedGroup))
                    }
                    DropdownMenu(
                        expanded = groupMenuExpanded,
                        onDismissRequest = { groupMenuExpanded = false },
                    ) {
                        groupOffsets.forEachIndexed { index, offset ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        groupLabel(index),
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Start,
                                    )
                                },
                                onClick = {
                                    onSequentialGroupSelected(prayer.key, offset)
                                    groupMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }
        }
        if (preference.psalmMode == PsalmMode.FIXED) {
            Text(stringResource(R.string.ui_select_fixed_psalms), style = MaterialTheme.typography.titleSmall)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                psalms.forEach { psalm ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            onFixedPsalmToggled(prayer.key, psalm.key)
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = psalm.key in preference.fixedPsalmKeys,
                            onCheckedChange = { onFixedPsalmToggled(prayer.key, psalm.key) },
                        )
                        Text(psalm.displayTitle)
                    }
                }
            }
        }
    } else {
        Text(stringResource(R.string.ui_no_psalms))
    }
}

/** A metallic ring: light and dark greys swept around the circle read as polished silver. */
private val SilverFrame = Brush.sweepGradient(
    listOf(
        Color(0xFFF5F5F5), Color(0xFF9E9E9E), Color(0xFFE0E0E0), Color(0xFF757575),
        Color(0xFFFAFAFA), Color(0xFFA8A8A8), Color(0xFFF5F5F5),
    ),
)

/** The app version and how to reach its developer. */
@Composable
private fun AboutDeveloperCard() {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }
    val email = stringResource(R.string.developer_email)
    val phone = stringResource(R.string.developer_phone)
    fun open(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (error: android.content.ActivityNotFoundException) {
            android.util.Log.w("About", "No app can handle ${intent.action}", error)
        }
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.ui_agpeya), style = MaterialTheme.typography.titleMedium)
            version?.let { Text(stringResource(R.string.ui_about_version, it), style = MaterialTheme.typography.bodySmall) }
            HorizontalDivider()
            Text(stringResource(R.string.ui_about_developer), style = MaterialTheme.typography.titleSmall)
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.developer_photo),
                    contentDescription = stringResource(R.string.developer_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .size(120.dp)
                        .border(4.dp, SilverFrame, CircleShape)
                        .padding(4.dp)
                        .clip(CircleShape),
                )
                Text(
                    stringResource(R.string.developer_name),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
            // Email and phone are written left-to-right even in the Arabic layout.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    TextButton(onClick = { open(Intent(Intent.ACTION_SENDTO, "mailto:$email".toUri())) }) {
                        Text(email)
                    }
                    TextButton(onClick = { open(Intent(Intent.ACTION_DIAL, ("tel:" + phone.filter { it.isDigit() || it == '+' }).toUri())) }) {
                        Text(phone)
                    }
                }
            }
        }
    }
}

/** Prayer texts: when they were last checked, the installed version, and a once-a-day manual check. */
@Composable
private fun ContentSyncCard(
    status: PrayerContentSync.Status?,
    syncing: Boolean,
    onRefresh: () -> Unit,
    onSync: () -> Unit,
) {
    LaunchedEffect(Unit) { onRefresh() }
    val locale = LocalConfiguration.current.locales[0]
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.ui_content_sync), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ui_content_sync_help), style = MaterialTheme.typography.bodySmall)
            if (status != null) {
                Text(
                    status.lastCheckAt?.let {
                        stringResource(
                            R.string.ui_content_last_sync,
                            java.text.DateFormat.getDateTimeInstance(
                                java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, locale,
                            ).format(java.util.Date(it)),
                        )
                    } ?: stringResource(R.string.ui_content_never_synced),
                )
                Text(stringResource(R.string.ui_content_version, status.installedVersion))
                status.pendingVersion?.let {
                    Text(stringResource(R.string.ui_content_pending_version, it), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (syncing) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.ui_content_syncing))
                }
            }
            val canSync = status?.available == true && status.canSyncToday && !syncing
            OutlinedButton(onClick = onSync, enabled = canSync) {
                Text(stringResource(R.string.ui_content_sync_now))
            }
            if (status != null && status.available && !status.canSyncToday && !syncing) {
                Text(stringResource(R.string.ui_content_sync_once_daily), style = MaterialTheme.typography.bodySmall)
            }
            if (status != null && !status.available) {
                Text(stringResource(R.string.ui_content_sync_unavailable), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private const val PERMISSION_PREFERENCES = "permission_requests"
private const val NOTIFICATIONS_REQUESTED = "notifications_requested"

/**
 * Lets a tap on a bar outside an open drawer close it, as a tap on the drawer's own scrim does,
 * and dims the bar the same way so it reads as covered.
 */
@Composable
private fun DrawerDismissArea(
    drawerOpen: Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box {
        content()
        if (drawerOpen) {
            Box(
                Modifier.matchParentSize()
                    .background(DrawerDefaults.scrimColor)
                    .pointerInput(onDismiss) { detectTapGestures { onDismiss() } },
            )
        }
    }
}
