package com.mina.agpeya

import com.mina.agpeya.data.PrayerContentSync
import androidx.work.WorkManager
import android.app.Application
import android.accounts.Account
import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.DesignColours
import com.mina.agpeya.data.ColourCatalogueSync
import com.mina.agpeya.data.LayoutTunings
import com.mina.agpeya.data.ThemeMode
import com.mina.agpeya.data.hasDarkColors
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.DriveSettingsBackup
import com.mina.agpeya.data.SettingsBackup
import com.mina.agpeya.data.PrayerDatabase
import com.mina.agpeya.data.PrayerPreference
import com.mina.agpeya.data.PrayerSection
import com.mina.agpeya.data.PrayerLanguage
import com.mina.agpeya.data.PrayerTextRepository
import com.mina.agpeya.data.contextForLanguage
import com.mina.agpeya.data.savedAppLanguage
import com.mina.agpeya.data.PrayerSettingsRepository
import com.mina.agpeya.data.ReaderFontFamily
import com.mina.agpeya.data.ReaderBackground
import com.mina.agpeya.data.ReaderFontStyle
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.PrayerSpec
import com.mina.agpeya.data.PsalmMode
import com.mina.agpeya.alarm.PrayerAlarmScheduler
import com.mina.agpeya.domain.PsalmSelection
import com.mina.agpeya.domain.PsalmSelector
import com.mina.agpeya.domain.normalizeSearch
import com.mina.agpeya.widget.WidgetRefresh
import java.util.Calendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers

enum class SettingsSyncAction { CONNECT, BACKUP, RESTORE }

data class PrayerReading(
    val prayer: PrayerSpec,
    val sections: List<PrayerSection>,
    val language: PrayerLanguage = PrayerLanguage.ARABIC,
)

class AgpeyaViewModel(
    application: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(application), SectionSource {
    private val dao = PrayerDatabase.get(application).prayerDao()
    private val repository = PrayerSettingsRepository(application)
    private val texts = PrayerTextRepository(dao)
    private val _availableLanguages = MutableStateFlow(setOf(PrayerLanguage.ARABIC))
    val availableLanguages = _availableLanguages.asStateFlow()
    val appLanguage = repository.prayerLanguage.stateIn(
        viewModelScope, SharingStarted.Eagerly, savedAppLanguage(application),
    )

    val settings: StateFlow<List<PrayerPreference>> =
        repository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pagedReading: StateFlow<Boolean> =
        repository.pagedReading.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val readerFontSettings: StateFlow<ReaderFontSettings> =
        repository.readerFontSettings.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            ReaderFontSettings(family = ReaderFontFamily.SERIF),
        )

    private val _groups = MutableStateFlow<List<String>>(emptyList())
    val groups = _groups.asStateFlow()

    private val _psalmsByPrayer = MutableStateFlow<Map<String, List<PrayerSection>>>(emptyMap())
    val psalmsByPrayer = _psalmsByPrayer.asStateFlow()

    private val _reading = MutableStateFlow<PrayerReading?>(null)
    val reading = _reading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _settingsDraft = MutableStateFlow<SettingsDraft?>(null)
    val settingsDraft = _settingsDraft.asStateFlow()
    private val _savingSettings = MutableStateFlow(false)
    val savingSettings = _savingSettings.asStateFlow()
    private val _settingsChanged = MutableStateFlow(false)
    val settingsChanged = _settingsChanged.asStateFlow()
    private var savedDraft: SettingsDraft? = null
    private val _syncAction = MutableStateFlow<SettingsSyncAction?>(null)
    val syncAction = _syncAction.asStateFlow()
    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage = _syncMessage.asStateFlow()
    private val _syncConsent = MutableStateFlow<PendingIntent?>(null)
    val syncConsent = _syncConsent.asStateFlow()
    private val driveAuthorization = Identity.getAuthorizationClient(application)
    private var syncTransferStarted = false
    private var selectedDriveAccount: String? = null
    private val _chooseDriveAccount = MutableStateFlow(false)
    val chooseDriveAccount = _chooseDriveAccount.asStateFlow()
    val backupAccount = repository.backupAccount.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val backupStatus = repository.backupStatus.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _contentStatus = MutableStateFlow<PrayerContentSync.Status?>(null)
    val contentStatus = _contentStatus.asStateFlow()
    private val _contentSyncing = MutableStateFlow(false)
    val contentSyncing = _contentSyncing.asStateFlow()

    fun refreshContentStatus() {
        viewModelScope.launch {
            try {
                _contentStatus.value = PrayerContentSync.status(getApplication())
            } catch (error: Exception) {
                Log.w(TAG, "Unable to read prayer content status", error)
            }
        }
    }

    /** Checks the content database for new prayer texts; once per day. */
    fun syncContentNow() {
        if (_contentSyncing.value) return
        val id = PrayerContentSync.syncNow(getApplication()) ?: run {
            _syncMessage.value = text(R.string.ui_content_sync_once_daily)
            refreshContentStatus()
            return
        }
        _contentSyncing.value = true
        refreshContentStatus()
        viewModelScope.launch {
            try {
                val info = WorkManager.getInstance(getApplication())
                    .getWorkInfoByIdFlow(id).first { it?.state?.isFinished != false }
                _syncMessage.value = text(when (info?.outputData?.getString(PrayerContentSync.RESULT_KEY)) {
                    PrayerContentSync.RESULT_UPDATED -> R.string.ui_content_sync_updated
                    PrayerContentSync.RESULT_UP_TO_DATE -> R.string.ui_content_sync_up_to_date
                    else -> R.string.ui_content_sync_failed
                })
            } finally {
                _contentSyncing.value = false
                refreshContentStatus()
            }
        }
    }

    fun requestSettingsSync(action: SettingsSyncAction) {
        if (_syncAction.value != null || _savingSettings.value) return
        if (_settingsChanged.value || savedDraft == null) {
            _syncMessage.value = text(R.string.core_sync_save_first)
            return
        }
        _syncAction.value = action
        viewModelScope.launch {
            try {
                selectedDriveAccount = repository.backupAccount.first()
                if (action == SettingsSyncAction.CONNECT || selectedDriveAccount == null) {
                    _chooseDriveAccount.value = true
                } else {
                    authorizeDriveAccount(checkNotNull(selectedDriveAccount))
                }
            } catch (error: Exception) {
                settingsSyncAuthorizationFailed(error)
            }
        }
    }

    fun selectDriveAccount(account: String?) {
        _chooseDriveAccount.value = false
        if (account.isNullOrBlank()) {
            settingsSyncAuthorizationFailed(null)
        } else {
            selectedDriveAccount = account
            authorizeDriveAccount(account)
        }
    }

    private fun authorizeDriveAccount(account: String) {
        val request = AuthorizationRequest.builder()
            .setAccount(Account(account, "com.google"))
            .setRequestedScopes(listOf(Scope(DriveSettingsBackup.SCOPE)))
            .build()
        driveAuthorization.authorize(request)
            .addOnSuccessListener(::handleDriveAuthorization)
            .addOnFailureListener(::settingsSyncAuthorizationFailed)
    }

    private fun handleDriveAuthorization(result: AuthorizationResult) {
        if (result.hasResolution()) {
            val consent = result.pendingIntent
            if (consent == null) {
                settingsSyncAuthorizationFailed(IllegalStateException("Google consent is unavailable"))
            } else {
                _syncConsent.value = consent
            }
        } else {
            val token = result.accessToken
            if (token.isNullOrBlank()) {
                settingsSyncAuthorizationFailed(IllegalStateException("Google did not return an access token"))
            } else {
                syncSettings(token)
            }
        }
    }

    fun completeDriveConsent(data: Intent?) {
        _syncConsent.value = null
        if (_syncAction.value == null) return
        try {
            if (data == null) {
                settingsSyncAuthorizationFailed(null)
                return
            }
            handleDriveAuthorization(driveAuthorization.getAuthorizationResultFromIntent(data))
        } catch (error: Exception) {
            val cancelled = error is ApiException && error.statusCode == CommonStatusCodes.CANCELED
            settingsSyncAuthorizationFailed(if (cancelled) null else error)
        }
    }

    fun settingsSyncAuthorizationFailed(error: Exception?) {
        _chooseDriveAccount.value = false
        _syncConsent.value = null
        _syncAction.value = null
        if (error == null) {
            _syncMessage.value = text(R.string.core_sync_cancelled)
        } else {
            val message = if (error is ApiException &&
                error.statusCode == CommonStatusCodes.DEVELOPER_ERROR
            ) {
                text(R.string.core_backup_unavailable)
            } else {
                text(R.string.core_drive_access_failed)
            }
            reportError(
                "Unable to authorize Google Drive. Check the Android OAuth client and Drive API setup",
                error,
                message,
            )
        }
    }

    private fun syncSettings(token: String) {
        val action = _syncAction.value ?: return
        val baseline = savedDraft ?: return
        if (syncTransferStarted) return
        syncTransferStarted = true
        viewModelScope.launch {
            try {
                val drive = DriveSettingsBackup()
                when (action) {
                    SettingsSyncAction.CONNECT -> {
                        repository.connectBackup(checkNotNull(selectedDriveAccount))
                        _syncMessage.value = text(R.string.core_backup_connected)
                    }
                    SettingsSyncAction.BACKUP -> {
                        drive.upload(token, SettingsBackup.encode(baseline))
                        _syncMessage.value = text(R.string.core_backup_uploaded)
                    }
                    SettingsSyncAction.RESTORE -> {
                        val restored = SettingsBackup.decode(drive.download(token), baseline)
                        require(restored.prayerLanguage == PrayerLanguage.ARABIC ||
                            restored.prayerLanguage in texts.availableLanguages()) {
                            "Backup prayer language is unavailable in this app version"
                        }
                        val psalms = _psalmsByPrayer.value
                        require(restored.prayers.all { prayer ->
                            val keys = psalms[prayer.key]?.map { it.key }?.toSet().orEmpty()
                            prayer.fixedPsalmKeys.all { it in keys }
                        }) { "Backup contains psalms unavailable on this device" }
                        _settingsDraft.value = restored
                        _settingsChanged.value = restored != baseline
                        _syncMessage.value = text(R.string.core_backup_loaded)
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportError(
                    "Unable to sync settings with Google Drive",
                    error,
                    if (action == SettingsSyncAction.RESTORE) {
                        text(R.string.core_restore_failed)
                    } else {
                        text(R.string.core_upload_failed)
                    },
                )
            } finally {
                syncTransferStarted = false
                _syncAction.value = null
            }
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    fun disconnectDriveBackup() {
        if (_syncAction.value != null || _savingSettings.value) return
        viewModelScope.launch {
            try {
                repository.disconnectBackup()
                _syncMessage.value = text(R.string.core_backup_disconnected)
            } catch (error: Exception) {
                reportError("Unable to disconnect automatic backup", error, text(R.string.core_disconnect_failed))
            }
        }
    }

    fun beginEditingSettings() = updateSettings {
        if (_settingsDraft.value == null) {
            val draft = SettingsDraft(
                repository.settings.first(),
                repository.readerFontSettings.first(),
                repository.pagedReading.first(),
                repository.prayerLanguage.first(),
            )
            savedDraft = draft
            _settingsDraft.value = draft
        }
    }

    fun cancelSettings() {
        if (!_savingSettings.value && _syncAction.value == null) {
            _settingsDraft.value = savedDraft
            _settingsChanged.value = false
            cleanUpImportedFonts()
        }
    }

    fun endEditingSettings() {
        if (!_savingSettings.value && _syncAction.value == null) {
            _settingsDraft.value = null
            savedDraft = null
            _settingsChanged.value = false
            cleanUpImportedFonts()
        }
    }

    private fun cleanUpImportedFonts() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val keep = setOfNotNull(
                    repository.readerFontSettings.first().importedFont,
                    savedDraft?.font?.importedFont,
                    _settingsDraft.value?.font?.importedFont,
                )
                pruneImportedFonts(getApplication(), keep)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                Log.w("AgpeyaViewModel", "Unable to clean up imported fonts", error)
            }
        }
    }

    fun saveSettings() {
        val draft = _settingsDraft.value ?: return
        if (_savingSettings.value || _syncAction.value != null) return
        _savingSettings.value = true
        viewModelScope.launch {
            try {
                require(draft.prayerLanguage == PrayerLanguage.ARABIC ||
                    draft.prayerLanguage in texts.availableLanguages()) {
                    "Prayer language is unavailable in this app version"
                }
                val currentReading = _reading.value
                val translatedReading = currentReading?.let { reading ->
                    val ids = reading.sections.map { it.id }.toSet()
                    val canonical = dao.getSections(reading.prayer.key).filter { it.id in ids }
                    val (title, translated) = texts.translate(reading.prayer.key, canonical, draft.prayerLanguage)
                    reading.copy(
                        prayer = reading.prayer.copy(title = title),
                        sections = translated,
                        language = draft.prayerLanguage,
                    )
                }
                repository.saveSettings(draft.prayers, draft.font, draft.pagedReading, draft.prayerLanguage)
                if (_reading.value === currentReading) _reading.value = translatedReading
                savedDraft = draft
                _settingsChanged.value = false
                cleanUpImportedFonts()
            } catch (error: Exception) {
                reportError("Unable to save prayer settings", error)
            } finally {
                _savingSettings.value = false
            }
        }
    }

    private fun editDraft(transform: (SettingsDraft) -> SettingsDraft) {
        if (_savingSettings.value || _syncAction.value != null) return
        _settingsDraft.value = _settingsDraft.value?.let(transform)
        _settingsChanged.value = _settingsDraft.value != savedDraft
    }

    init {
        viewModelScope.launch { ColourCatalogueSync.load(getApplication()) }
        viewModelScope.launch { LayoutTunings.load(getApplication()) }
        viewModelScope.launch {
            try {
                if (repository.backupAccount.first() != null) DriveBackupWorker.schedule(getApplication())
            } catch (error: Exception) {
                reportError("Unable to resume automatic backup", error, text(R.string.core_resume_backup_failed))
            }
        }
        viewModelScope.launch {
            try {
                _availableLanguages.value = texts.availableLanguages()
            } catch (error: Exception) {
                reportError(
                    "Unable to load prayer translations",
                    error,
                    text(R.string.core_translation_failed),
                )
            }
        }
        viewModelScope.launch {
            try {
                _groups.value = dao.getPrayerGroups()
                repository.prayerLanguage.collect { language ->
                    _psalmsByPrayer.value = PrayerCatalog.canonicalPrayers.associate { prayer ->
                        val psalms = dao.getSections(prayer.key).filter {
                            PsalmSelector.isSelectablePsalm(it)
                        }
                        prayer.key to texts.translate(prayer.key, psalms, language).second
                    }
                }
            } catch (error: Exception) {
                reportError("Unable to load the prayer database", error)
            }
        }
        viewModelScope.launch {
            repository.settings.collect { preferences ->
                try {
                    PrayerAlarmScheduler.scheduleAll(getApplication(), preferences)
                } catch (error: Exception) {
                    reportError("Unable to schedule prayer reminders", error)
                }
            }
        }
        viewModelScope.launch {
            // Any saved change the widgets show — times, reminders, colors, hours, language — redraws them.
            combine(repository.settings, repository.readerFontSettings, repository.prayerLanguage) { _, _, _ -> }
                .collect {
                    try {
                        WidgetRefresh.refreshAll(getApplication())
                    } catch (error: Exception) {
                        reportError("Unable to refresh widgets", error)
                    }
                }
        }
    }

    /** The psalms of an hour by its settings: the same on the home screen and in the opened prayer. */
    private fun selectPsalms(sections: List<PrayerSection>, preference: PrayerPreference): PsalmSelection {
        val today = Calendar.getInstance().let { calendar ->
            calendar.get(Calendar.YEAR) * 1000L + calendar.get(Calendar.DAY_OF_YEAR)
        }
        return PsalmSelector.select(sections = sections, preference = preference, dailySeed = today)
    }

    override fun sectionsFor(prayerKey: String): Flow<List<PrayerSection>> =
        combine(repository.settings, repository.prayerLanguage) { preferences, language ->
            val sections = dao.getSections(prayerKey)
            val preference = preferences.firstOrNull { it.key == prayerKey }
            texts.translate(prayerKey, preference?.let { selectPsalms(sections, it).sections } ?: sections, language).second
        }.distinctUntilChanged()

    private var searchIndex: Pair<PrayerLanguage, List<Triple<String, PrayerSection, String>>>? = null

    override suspend fun searchPrayers(query: String): List<Pair<String, PrayerSection>> {
        val folded = normalizeSearch(query)
        if (folded.length < 2) return emptyList()
        val language = repository.prayerLanguage.first()
        val index = searchIndex?.takeIf { it.first == language }?.second
            ?: dao.getPrayerGroups().flatMap { key ->
                texts.translate(key, dao.getSections(key), language).second.map { section ->
                    Triple(key, section, normalizeSearch(section.displayTitle + " " + section.content))
                }
            }.also { searchIndex = language to it }
        return index.filter { it.third.contains(folded) }.take(40).map { it.first to it.second }
    }

    override fun openPrayerAt(prayerKey: String, sectionId: Int) {
        ReaderStart.set(prayerKey, sectionId)
        openPrayer(prayerKey)
    }

    /**
     * Opens a prayer. With [restoring], reopens the prayer that was showing when Android ended the
     * process, with the same psalms ([restoredOffset]) and without advancing the sequential position.
     */
    fun openPrayer(prayerKey: String, restoredOffset: Int? = null, restoring: Boolean = false) {
        viewModelScope.launch {
            try {
                val spec = PrayerCatalog.canonicalPrayers.firstOrNull { it.key == prayerKey }
                    ?: PrayerSpec(prayerKey, PrayerCatalog.titleFor(prayerKey), "00:00", false)
                val sections = dao.getSections(prayerKey)
                val language = repository.prayerLanguage.first()
                val currentSettings = settings.value.ifEmpty { repository.settings.first() }
                val stored = currentSettings.firstOrNull { it.key == prayerKey }
                val preference = if (restoring && restoredOffset != null) {
                    stored?.copy(sequentialOffset = restoredOffset)
                } else stored
                savedState[OPEN_PRAYER_KEY] = prayerKey
                savedState[OPEN_PRAYER_OFFSET] = preference?.sequentialOffset
                if (preference == null) {
                    val (title, translated) = texts.translate(prayerKey, sections, language)
                    _reading.value = PrayerReading(spec.copy(title = title), translated, language)
                } else {
                    val selection = selectPsalms(sections, preference)
                    val (title, translated) = texts.translate(prayerKey, selection.sections, language)
                    if (preference.psalmMode == PsalmMode.SEQUENTIAL && !restoring) {
                        repository.setSequentialOffset(prayerKey, selection.nextSequentialOffset)
                    }
                    _reading.value = PrayerReading(spec.copy(title = title), translated, language)
                }
            } catch (error: Exception) {
                reportError("Unable to open prayer text", error)
            }
        }
    }

    fun closeReading() {
        savedState.remove<String>(OPEN_PRAYER_KEY)
        savedState.remove<Int>(OPEN_PRAYER_OFFSET)
        _reading.value = null
    }

    fun setPagedReading(paged: Boolean) = editDraft {
        it.copy(pagedReading = paged)
    }

    /** Shows or hides an hour on the home screen; the last shown hour cannot be hidden. */
    fun toggleHomePrayer(prayerKey: String) = editDraft { draft ->
        val hidden = draft.font.hiddenPrayers
        val next = if (prayerKey in hidden) hidden - prayerKey else hidden + prayerKey
        if (PrayerCatalog.canonicalPrayers.all { it.key in next }) draft
        else draft.copy(font = draft.font.copy(hiddenPrayers = next))
    }

    fun setPrayerLanguage(language: PrayerLanguage) {
        if (language !in _availableLanguages.value) {
            _error.value = text(R.string.core_language_unavailable)
            return
        }
        editDraft { it.copy(prayerLanguage = language) }
    }

    fun setReaderFontScale(scale: Float) = editDraft {
        it.copy(font = it.font.copy(scale = scale.coerceIn(0.8f, 1.6f)))
    }

    fun setReaderFontFamily(family: ReaderFontFamily) = editDraft {
        it.copy(font = it.font.copy(family = family, importedFont = null))
    }

    fun setImportedFont(name: String) = editDraft {
        it.copy(font = it.font.copy(importedFont = name))
    }

    fun setUiTextColor(color: Int?) = editDraft { it.copy(font = it.font.copy(uiTextColor = color)) }
    fun setSurfaceColor(color: Int?) = editDraft { it.copy(font = it.font.copy(surfaceColor = color)) }
    fun setCardColor(color: Int?) = editDraft { it.copy(font = it.font.copy(cardColor = color)) }
    fun setOverlayColor(color: Int) = editDraft { it.copy(font = it.font.copy(overlayColor = color)) }

    internal fun setSuggestedInterfaceTheme(theme: SuggestedInterfaceTheme) = editDraft {
        it.copy(font = it.font.copy(
            accentColor = theme.accent,
            uiTextColor = theme.text,
            surfaceColor = theme.surface,
            cardColor = theme.card,
        ))
    }

    internal fun setSuggestedReadingStyle(style: SuggestedReadingStyle) = editDraft {
        it.copy(font = applyReadingSuggestion(it.font, style))
    }

    fun setReaderFontStyle(style: ReaderFontStyle) = editDraft {
        it.copy(font = it.font.copy(style = style))
    }

    fun setReaderFontColor(color: Int) = editDraft {
        it.copy(font = it.font.copy(color = color))
    }

    /**
     * The advanced accent picker. The colour is kept as the current design's own accent, the
     * same place the Colours card saves it, so both show one value and it follows the design.
     */
    fun setAppAccentColor(color: Int) = editDraft {
        val font = it.font
        val opaque = color or (0xFF shl 24)
        val design = font.layoutStyle.name
        val choice = (font.designColours[design] ?: DesignColours()).copy(accent = opaque)
        it.copy(font = font.copy(accentColor = opaque, designColours = font.designColours + (design to choice)))
    }

    fun setReaderShadowColor(color: Int?) = editDraft {
        it.copy(font = it.font.copy(shadowColor = color))
    }

    fun setReaderShadowEnabled(enabled: Boolean) = editDraft {
        it.copy(font = it.font.copy(shadowEnabled = enabled))
    }

    fun setBackgroundTransparency(transparency: Float) = editDraft {
        it.copy(font = it.font.copy(backgroundTransparency = transparency.coerceIn(0f, 1f)))
    }

    fun setBackgroundContrast(contrast: Float) = editDraft {
        it.copy(font = it.font.copy(backgroundContrast = contrast.coerceIn(0.5f, 2f)))
    }

    fun setLayoutStyle(style: AppLayoutStyle, systemDark: Boolean) = editDraft {
        if (it.font.layoutStyle == style) it
        else it.copy(font = applyLayoutPalette(it.font, style, resolveDark(it.font.themeMode, systemDark)))
    }

    /** TEMPORARY (layout review panel): switches the saved design at once, outside the Settings draft. */
    fun reviewLayout(style: AppLayoutStyle, systemDark: Boolean) {
        if (_settingsDraft.value != null || _savingSettings.value || _syncAction.value != null) return
        viewModelScope.launch {
            val font = readerFontSettings.value
            if (font.layoutStyle == style) return@launch
            repository.saveSettings(
                settings.value,
                applyLayoutPalette(font, style, resolveDark(font.themeMode, systemDark)),
                pagedReading.value,
                appLanguage.value,
            )
        }
    }

    /** Saves the Colours page choice for the design in use and shows it at once. */
    fun setDesignColours(choice: DesignColours, systemDark: Boolean) = editDraft {
        val font = it.font
        val colours = if (choice.isDefault) font.designColours - font.layoutStyle.name
            else font.designColours + (font.layoutStyle.name to choice)
        it.copy(font = applyLayoutPalette(
            font.copy(designColours = colours), font.layoutStyle, resolveDark(font.themeMode, systemDark),
        ))
    }

    fun setMaterialYou(enabled: Boolean) = editDraft {
        it.copy(font = it.font.copy(materialYou = enabled))
    }

    /** Fetches a newer catalogue for [style] if one is published, when its Colours page opens. */
    fun refreshColourCatalogue(style: AppLayoutStyle) {
        viewModelScope.launch {
            try {
                if (!ColourCatalogueSync.refresh(getApplication(), style.name)) return@launch
                val saved = repository.readerFontSettings.first()
                withDownloadedPalette(saved, style.name)?.let { updated ->
                    repository.saveSettings(
                        repository.settings.first(),
                        updated,
                        repository.pagedReading.first(),
                        repository.prayerLanguage.first(),
                    )
                }
                // An open settings draft and its baseline follow the update the same way.
                fun updated(draft: SettingsDraft) =
                    withDownloadedPalette(draft.font, style.name)?.let { draft.copy(font = it) } ?: draft
                savedDraft = savedDraft?.let(::updated)
                _settingsDraft.value = _settingsDraft.value?.let(::updated)
                _settingsChanged.value = _settingsDraft.value != savedDraft
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Unable to refresh the colour catalogue", error)
            }
        }
    }

    fun setThemeMode(mode: ThemeMode, systemDark: Boolean) = editDraft {
        val font = it.font.copy(themeMode = mode)
        val dark = resolveDark(mode, systemDark)
        it.copy(font = if (font.hasDarkColors == dark) font else applyLayoutPalette(font, font.layoutStyle, dark))
    }

    /** In Auto mode, switches the saved (and edited) colors when the phone's dark mode changes. */
    fun syncAutoTheme(systemDark: Boolean) {
        fun synced(font: ReaderFontSettings): ReaderFontSettings =
            if (font.themeMode != ThemeMode.AUTO || font.hasDarkColors == systemDark) font
            else applyLayoutPalette(font, font.layoutStyle, systemDark)
        viewModelScope.launch {
            try {
                // Only react to a real change of the phone's mode, so launches, rotation and
                // language changes never overwrite colors the user chose.
                if (repository.lastSystemDark.first() == systemDark) return@launch
                ColourCatalogueSync.load(getApplication())
                val saved = repository.readerFontSettings.first()
                val updated = synced(saved)
                if (updated != saved) {
                    repository.saveSettings(
                        repository.settings.first(),
                        updated,
                        repository.pagedReading.first(),
                        repository.prayerLanguage.first(),
                    )
                }
                repository.recordSystemDark(systemDark)
                if (!_savingSettings.value && _syncAction.value == null) {
                    savedDraft = savedDraft?.let { draft -> draft.copy(font = synced(draft.font)) }
                    _settingsDraft.value = _settingsDraft.value?.let { draft -> draft.copy(font = synced(draft.font)) }
                    _settingsChanged.value = _settingsDraft.value != null && _settingsDraft.value != savedDraft
                }
            } catch (error: Exception) {
                reportError("Unable to switch light/dark colors", error)
            }
        }
    }

    fun setBackground(background: ReaderBackground) = editDraft {
        it.copy(font = it.font.copy(background = background))
    }

    fun refreshSchedules() {
        viewModelScope.launch {
            try {
                PrayerAlarmScheduler.scheduleAll(getApplication(), repository.settings.first())
            } catch (error: Exception) {
                reportError("Unable to refresh prayer reminders", error)
            }
        }
    }

    fun setAlarmEnabled(prayerKey: String, enabled: Boolean) = editDraft {
        it.updatePrayer(prayerKey) { prayer -> prayer.copy(enabled = enabled) }
    }

    fun setTime(prayerKey: String, time: String) = editDraft {
        it.updatePrayer(prayerKey) { prayer -> prayer.copy(time = time) }
    }

    fun setVolume(prayerKey: String, volume: Float) = editDraft {
        it.updatePrayer(prayerKey) { prayer -> prayer.copy(volume = volume.coerceIn(0f, 1f)) }
    }

    fun setSoundUri(prayerKey: String, soundUri: String?) = editDraft {
        it.updatePrayer(prayerKey) { prayer -> prayer.copy(soundUri = soundUri) }
    }

    fun setPsalmMode(prayerKey: String, mode: PsalmMode) = editDraft {
        it.updatePrayer(prayerKey) { prayer -> prayer.copy(psalmMode = mode) }
    }

    fun setPsalmCount(prayerKey: String, count: Int) = editDraft {
        it.updatePrayer(prayerKey) { prayer -> prayer.copy(psalmCount = count.coerceAtLeast(1)) }
    }

    fun setSequentialGroup(prayerKey: String, offset: Int) = editDraft {
        it.updatePrayer(prayerKey) { prayer -> prayer.copy(sequentialOffset = offset.coerceAtLeast(0)) }
    }

    fun toggleFixedPsalm(prayerKey: String, psalmKey: String) = editDraft {
        it.updatePrayer(prayerKey) { prayer ->
            val current = prayer.fixedPsalmKeys
            prayer.copy(fixedPsalmKeys = if (psalmKey in current) current - psalmKey else current + psalmKey)
        }
    }

    fun resetPsalms(prayerKey: String) = editDraft {
        it.updatePrayer(prayerKey) { prayer ->
            prayer.copy(psalmMode = PsalmMode.ALL, psalmCount = 5, fixedPsalmKeys = emptySet(), sequentialOffset = 0)
        }
    }

    fun applyReminderToAll(prayerKey: String) = editDraft {
        it.applyReminderToAll(prayerKey)
    }

    fun applyPsalmsToAll(prayerKey: String) = editDraft {
        it.applyPsalmsToAll(prayerKey)
    }

    fun clearError() {
        _error.value = null
    }

    private fun updateSettings(operation: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                operation()
            } catch (error: Exception) {
                reportError("Unable to save prayer settings", error)
            }
        }
    }

    private fun reportError(message: String, error: Exception, userMessage: String? = null) {
        if (error is CancellationException) throw error
        Log.e(TAG, message, error)
        val resource = when (message) {
            "Unable to load the prayer database" -> R.string.core_database_failed
            "Unable to open prayer text" -> R.string.core_open_failed
            "Unable to schedule prayer reminders", "Unable to refresh prayer reminders" -> R.string.core_schedule_failed
            else -> R.string.core_save_failed
        }
        _error.value = userMessage ?: text(resource)
    }

    private fun text(@androidx.annotation.StringRes resource: Int): String =
        contextForLanguage(getApplication(), appLanguage.value).getString(resource)

    // Last initializer, so every property above is ready before the restored prayer opens.
    init {
        savedState.get<String>(OPEN_PRAYER_KEY)?.let { key ->
            openPrayer(key, savedState.get<Int>(OPEN_PRAYER_OFFSET), restoring = true)
        }
    }

    companion object {
        private const val OPEN_PRAYER_KEY = "open_prayer"
        private const val OPEN_PRAYER_OFFSET = "open_prayer_offset"
        private const val TAG = "AgpeyaViewModel"
    }
}
