package com.example.presentation.localization

import com.example.domain.model.AppLanguage

interface AppStrings {
    val appTitle: String
    val brandName: String
    val tracks: String
    val playlists: String
    val albums: String
    val artists: String
    val folders: String
    val radio: String
    val cueMixes: String
    val nowPlaying: String
    val queue: String
    val lyrics: String
    val equalizer: String
    val soundEffects: String
    val speedAndPitch: String
    val sleepTimer: String
    val tagEditor: String
    val settings: String
    val searchPlaceholder: String
    val noTracksFound: String
    val scanMedia: String
    val scanMediaSub: String
    val scanning: String
    val scanComplete: String
    val favorites: String
    val recentlyPlayed: String
    val mostPlayed: String
    val createPlaylist: String
    val playlistName: String
    val playlistDesc: String
    val create: String
    val cancel: String
    val save: String
    val delete: String
    val edit: String
    val addToPlaylist: String
    val removeFromPlaylist: String
    val emptyPlaylist: String
    val addCustomRadio: String
    val stationName: String
    val streamUrl: String
    val genre: String
    val liveRadio: String
    val bufferPlaying: String
    val speed: String
    val pitch: String
    val semitones: String
    val reset: String
    val bassBoost: String
    val virtualizer: String
    val replayGain: String
    val replayGainDesc: String
    val crossfade: String
    val crossfadeSeconds: String
    val presets: String
    val flat: String
    val rock: String
    val pop: String
    val electro: String
    val jazz: String
    val classical: String
    val heavyBass: String
    val acoustic: String
    val vocalBoost: String
    val theme: String
    val chooseTheme: String
    val themeDarkIps: String
    val themeLight: String
    val themeAmoled: String
    val language: String
    val visualizerMode: String
    val visLiquidWave: String
    val visNeonBars: String
    val visRadialAura: String
    val timerOff: String
    val timerRunning: String
    val stopAfterTrack: String
    val fadeOutSound: String
    val title: String
    val artist: String
    val album: String
    val year: String
    val trackNo: String
    val sortTitle: String
    val sortArtist: String
    val sortAlbum: String
    val sortDuration: String
    val sortDateAdded: String
    val sortPlayCount: String
    val loadCueSheet: String
    val selectCueFile: String
    val virtualTracks: String
    val scanFolder: String
    val retry: String
    val share: String
    val shareAudio: String
    val liquidShaderBackground: String
    val liquidShaderBackgroundDesc: String
    val smartPlaylists: String
    val createSmartPlaylist: String
    val smartRule: String
    val smartByGenre: String
    val smartByPlayCount: String
    val smartByDateAdded: String
    val selectGenre: String
    val minPlays: String
    val timeframeDays: String
    val smartBadge: String
    val maxTracksLimit: String
    val audioReactiveBackground: String
    val audioReactiveBackgroundDesc: String
    val feedbackSupport: String
    val supportScreenTitle: String
    val feedbackSubjectLabel: String
    val feedbackSubjectDefault: String
    val feedbackMessageLabel: String
    val feedbackMessagePlaceholder: String
    val attachLogsLabel: String
    val sendFeedbackBtn: String
    val feedbackSentToast: String
    val feedbackRecipientLabel: String
    val userProfileTitle: String
    val displayNameLabel: String
    val emailLabel: String
    val chooseAvatar: String
    val pickFromGallery: String
    val presetAvatars: String
    val saveProfile: String
    val logOut: String
    val logIn: String
    val guestMode: String
    val privacyPolicy: String
    val offerTerms: String
    val termsOfUse: String
    val contacts: String
    val allRightsReserved: String
    val favoritesShortcut: String
    val recentlyAddedShortcut: String
    val navigationDrawer: String
    val audioTab: String
    val videoTab: String
    val convertToFlac: String
    val convertingToFlac: String
    val conversionComplete: String
    val conversionFailed: String
    val storageFullWarning: String
    val autoSubtitles: String
    val generateAutoSubtitles: String
    val generatingSubtitles: String
    val subtitlesGenerated: String
    val subtitlesFailed: String
    val autoTranslateSubtitles: String
    val subtitlesTargetLanguage: String
    val miniCassette: String
    val tapePlaying: String
    val vinylTurntable: String
    val tonearmCued: String
    val themeAdaptive: String
    val themeAdaptiveDesc: String
    val lockControls: String
    val unlockControls: String
    val brightness: String
    val volumeText: String
    val saveCustomPreset: String
    val about: String
    val dailyWish: String
    val keyFeatures: String
    val version: String
    val developer: String
    val trackCover: String
    val tapToPickFromGallery: String
    val deleteTrackConfirm: String
    val deleteTrackPermanent: String
    val selectPlaylistFor: String
    val noStandardPlaylists: String
    val addTracksToPlaylist: String
    val searchTracksPlaceholder: String
    val libraryEmpty: String
    val allTracksAlreadyInPlaylist: String
    val selectedCount: String
    val renamePlaylist: String
    val deletePlaylistConfirm: String
    val savePresetTitle: String
    val presetNameLabel: String
    val selectDuration: String
    val customGenrePrompt: String
    val statusActive: String
    val statusGuest: String
    val localStorageNotice: String
    val allTracksCount: String
    val foldersCount: String
    val noTracksMatchingRule: String
    val noTracksInPlaylist: String
    val addTracks: String
    val noPlaylistsCreated: String
    val scanStoragePrompt: String
    val autoDownloadCovers: String
    val autoDownloadCoversDesc: String
    val clarityMode: String
    val clarityModeDesc: String
    val volumeBass: String
    val volumeBassDesc: String
    val headphoneHint: String
    val floatingWidget: String
    val enableFloatingWidget: String
    val floatingWidgetDesc: String
    val floatingWidgetPosition: String
    val positionLeft: String
    val positionRight: String
    val floatingWidgetSize: String
    val sizeSmall: String
    val sizeMedium: String
    val sizeLarge: String
    val floatingWidgetTransparency: String
    val floatingWidgetStyle: String
    val styleGlass: String
    val styleSolid: String
    val styleMinimal: String
    val floatingWidgetShowOn: String
    val showAlways: String
    val showOnlyPlaying: String
    val showNever: String
    val overlayPermissionRequired: String
    val grantPermission: String
    val themeWaterOnSand: String
    val themeWaterOnSandDesc: String
    val themeDeepOcean: String
    val themeDeepOceanDesc: String
    val themeCoffeeCream: String
    val themeCoffeeCreamDesc: String
    val themeWineRose: String
    val themeWineRoseDesc: String
    val themeMintWater: String
    val themeMintWaterDesc: String
    val themeSunsetLiquid: String
    val themeSunsetLiquidDesc: String
    val themeCosmicFluid: String
    val themeCosmicFluidDesc: String
    val drawerMainSection: String
    val drawerToolsSection: String
    val drawerAccountSection: String
    val drawerVinylMode: String
    val profileBackup: String
    val profileBackupDesc: String
    val exportProfile: String
    val importProfile: String
    val profileExportDialogTitle: String
    val shareProfileBackup: String
    val backupFilePath: String
    val backupFileSize: String
    val backupContents: String
    val musicFolders: String
    val musicFoldersDesc: String
    val selectMusicFolder: String
    val addMusicFolder: String
    val rescanFolders: String
    val noFoldersSelected: String
    val cleanUpMissingFiles: String
    val cleanUpMissingFilesDesc: String
    val cleanedUpTracks: String
    val noMissingTracksFound: String
    val dynamicDropWidget: String
    val dynamicDropWidgetDesc: String
    val cameraCutoutPosition: String
    val cameraLeft: String
    val cameraCenter: String
    val cameraRight: String
    val uiStyleTitle: String
    val uiStyleDesc: String
    val uiStyleLiquidGlass: String
    val uiStyleAimpClassic: String
    val masterLimiter: String
    val masterLimiterDesc: String
    val harmonicExciter: String
    val harmonicExciterDesc: String
    val stereoWidener: String
    val stereoWidenerDesc: String
    val quickSettingsTile: String
    val quickSettingsTileDesc: String
    val tilePlaying: String
    val tilePaused: String
    val aimpPlayback: String
    val aimpPlaylist: String
    val aimpTrackInfo: String
    val selectionMode: String
    val selectAll: String
    val deselectAll: String
    val bulkSelectedCount: String
    val bulkAddToPlaylist: String
    val addedTracksToPlaylist: String
    val easterEggChinese: String

    // --- Audio Converter (FFmpeg) ---
    val convertAudio: String
    val audioConverterTitle: String
    val sourceFormatLabel: String
    val targetFormatLabel: String
    val bitrateLabel: String
    val losslessLabel: String
    val outputFolderLabel: String
    val outputFolderPath: String
    val deleteOriginalAfterConvert: String
    val startConvertBtn: String
    val convertingFormatProgress: String
    val conversionCompleteTitle: String
    val conversionFailedTitle: String
    val originalFileDeletedNote: String
    val conversionCancelled: String
    val conversionNotificationDesc: String
    val conversionChannelName: String
    val errorOpenSourceFile: String
    val storageSpaceWarningDetails: String
    val cannotDeleteProtectedTrack: String

    // --- Common / Accessibility / Time Units ---
    val okLabel: String
    val closeLabel: String
    val backLabel: String
    val clearLabel: String
    val moreOptionsLabel: String
    val renameLabel: String
    val profileLabel: String
    val switchLabel: String
    val switchTabLabel: String
    val menuLabel: String
    val expandLabel: String
    val collapseLabel: String
    val removeFolderLabel: String
    val cleanUpBtn: String
    val detailsLabel: String
    val copyLabel: String
    val copiedToClipboard: String
    val previousLabel: String
    val nextLabel: String
    val playLabel: String
    val pauseLabel: String
    val playPauseLabel: String
    val shuffleLabel: String
    val repeatLabel: String
    val favoriteLabel: String
    val visualizerLabel: String
    val albumArtLabel: String
    val vinylLabel: String
    val playingLabel: String
    val pausedLabel: String
    val pickImageLabel: String
    val coverLabel: String
    val daysShort: String
    val hoursShort: String
    val minutesShort: String
    val secondsShort: String
    val autoOption: String
    val onLabel: String
    val offLabel: String
    val enabledLabel: String
    val disabledLabel: String

    // --- Library / Playlists / Dialogs ---
    val tracksCountFormat: String
    val smartTagBadge: String
    val roomSmartBadge: String
    val smartDefaultPrefix: String
    val smartHitsSuffix: String
    val smartTopPlayedFormat: String
    val smartRecentDaysFormat: String
    val autoGenreFormat: String
    val autoPlayCountFormat: String
    val autoAddedDaysFormat: String
    val visualizerShort: String
    val noLyricsAvailable: String
    val musicFolderDefaultName: String
    val defaultPlaylistFallback: String

    // --- Video Screen & Player ---
    val addFolderLabel: String
    val scanVideosLabel: String
    val searchVideosPlaceholder: String
    val allVideosTab: String
    val videosCountFormat: String
    val videoPlaylistsCountFormat: String
    val playlistPrefixFormat: String
    val createVideoPlaylistTitle: String
    val noPlaylistsCreateFirst: String
    val noVideosFound: String
    val scanVideosPrompt: String
    val playingVideoFallback: String
    val pipLabel: String
    val backgroundAudioLabel: String
    val rotateLabel: String
    val aspectRatioLabel: String
    val aspectFit: String
    val aspectZoom: String
    val aspectFill: String
    val rewind10sLabel: String
    val forward10sLabel: String
    val qualityLabel: String
    val subtitlesStatusOn: String
    val subtitlesStatusOff: String
    val loadExternalSubtitlesOther: String
    val loadExternalSubtitlesNew: String
    val subtitlesLoadedToast: String
    val externalSubtitleDefault: String
    val orientationLabel: String
    val orientationPortrait: String
    val orientationLandscape: String
    val noVideoSelected: String
    val tapeDeckPlaying: String
    val noVideoLoaded: String

    // --- Equalizer / Backup / Profile / ViewModel ---
    val eqBandsSubtitle: String
    val selectThemeDesc: String
    val defaultUserName: String
    val defaultGuestName: String
    val loggedOutToast: String
    val profileSavedToast: String
    val avatarUpdatedToast: String
    val avatarPresetLotus: String
    val avatarPresetAudio: String
    val avatarPresetCosmic: String
    val avatarPresetObsidian: String
    val avatarPresetMelody: String
    val exportShortBtn: String
    val importShortBtn: String
    val exportContentsSummary: String
    val restoredBackupSummary: String
    val exportFailedPrefix: String
    val importFailedPrefix: String
    val failedOpenFilePicker: String
    val scanFoundTracksFormat: String
    val scanNoNewTracks: String
    val scanError: String
    val importedTracksFormat: String
    val folderEmptyAudio: String
    val folderReadFailed: String
    val folderAddFailed: String
    val folderScanError: String
    val initErrorPrefix: String
    val externalVideoFallback: String
    val externalAudioFallback: String
    val localFileLabel: String
    val importedAlbumLabel: String

    // --- Splash / Auth / Error / Permission ---
    val splashInitAudio: String
    val splashCheckPermissions: String
    val splashInitDatabase: String
    val splashStartEngine: String
    val splashCheckProfile: String
    val authSubtitle: String
    val authLocalNotice: String
    val authSignInTab: String
    val authRegisterTab: String
    val authDisplayNameOptional: String
    val authEmailAddress: String
    val authPasswordMin6: String
    val authTogglePassword: String
    val authConfirmPassword: String
    val authErrInvalidEmail: String
    val authErrPasswordShort: String
    val authErrPasswordsMismatch: String
    val authCreateLocalProfile: String
    val authContinueGuest: String
    val authLoginFailed: String
    val authRegisterFailed: String
    val authGuestLoginFailed: String
    val errorScreenTitle: String
    val errorScreenSubtitle: String
    val errorRestartBtn: String
    val errorUnknown: String
    val permissionDesc: String

    // --- Support / ThemePicker / Radio / Footer ---
    val devTeamSubtitle: String
    val directEmailSubtitle: String
    val supportDefaultBody: String
    val sendEmailChooserTitle: String
    val recipientCopiedFormat: String
    val supportLogAppFormat: String
    val supportLogDeviceFormat: String
    val supportLogOsFormat: String
    val designLanguageSubtitle: String
    val customStationPlaceholder: String
    val customStreamUrlPlaceholder: String
    val customRadioDefaultName: String
    val liveStreamSubtitle: String
    val onlineRadioAlbum: String
    val playStreamBtn: String
    val radioLofiGenre: String
    val radioAmbientGenre: String
    val radioDnbGenre: String
    val radioJazzGenre: String
    val radioClassicalGenre: String
    val footerArchitectureDesc: String
    val drawerEditionSubtitle: String

    // --- About & Legal ---
    val aboutHeaderSubtitle: String
    val aboutDescription: String
    val aboutLocalPrivacyTitle: String
    val aboutLocalPrivacyBody: String
    val aboutGotIt: String
    val aboutFeedbackEmailSubject: String
    val aboutFeedbackChooser: String
    val aboutFeedbackBtn: String
    val aboutShareAppText: String
    val aboutShareChooser: String
    val aboutShareBtn: String
    val aboutRateAppBtn: String
    val aboutFeat1: String
    val aboutFeat2: String
    val aboutFeat3: String
    val aboutFeat4: String
    val aboutFeat5: String
    val aboutFeat6: String
    val aboutFeat7: String
    val aboutFeat8: String
    val aboutFeat9: String
    val aboutFeat10: String
    val aboutFeat11: String
    val legalPrivacyTitle: String
    val legalPrivacyBody: String
    val legalOfferTitle: String
    val legalOfferBody: String
    val legalTermsTitle: String
    val legalTermsBody: String
    val legalContactsTitle: String
    val legalContactsBody: String

    // --- AIMP Classic ---
    val aimpMainScreen: String
    val aimpMyMusic: String
    val aimpGenres: String
    val aimpBookmarks: String
    val aimpLiquidGlassMode: String
    val aimpExit: String
    val aimpSettingsTitle: String
    val aimpEqPresetFormat: String
    val aimpEqPresetsHeader: String
    val aimpStudioDspHeader: String

    // --- System Noise Suppressor ---
    val noiseSuppressor: String
    val noiseSuppressorDesc: String
    val noiseSuppressorAvailable: String
    val noiseSuppressorUnavailable: String
    val noiseSuppressorStatusFormat: String

    // --- LDock Integration & Audio Pins ---
    val ldockTab: String
    val ldockLinkedDocsTitle: String
    val ldockLinkedDocsSubtitle: String
    val audioPinsTitle: String
    val createAudioPin: String
    val editAudioPin: String
    val pinLabelHint: String
    val pinNoteHint: String
    val pinNoteOptional: String
    val pinTimecodeLabel: String
    val linkLdockPdfBtn: String
    val unlinkPdfBtn: String
    val linkedPdfLabel: String
    val ldockPageLabel: String
    val openInLdockBtn: String
    val openInLdockPageFormat: String
    val jumpToAudioPin: String
    val noLdockDocsTitle: String
    val noLdockDocsSubtitle: String
    val noAudioPinsForTrack: String
    val pinSavedToast: String
    val pinDeletedToast: String
    val pdfPreviewTitle: String
    val pdfPageCounterFormat: String
    val openExternalPdfBtn: String
    val pdfRenderError: String
    val filterAllPins: String
    val filterLdockDocsOnly: String
    val addPinAtCurrentTime: String
    val incomingLdockPinToast: String

    // --- Security, App Lock & Lock Screen ---
    val securitySectionTitle: String
    val securitySectionDesc: String
    val appLockPinToggle: String
    val appLockPinDesc: String
    val setPinBtn: String
    val changePinBtn: String
    val disablePinBtn: String
    val enterPinPrompt: String
    val enterNewPinTitle: String
    val confirmPinPrompt: String
    val pinMismatchError: String
    val appLockPinSavedToast: String
    val pinDisabledToast: String
    val biometricUnlockToggle: String
    val biometricUnlockDesc: String
    val biometricUnavailableNote: String
    val biometricModeLabel: String
    val biometricModeAuto: String
    val biometricModeFingerprint: String
    val biometricModeFace: String
    val sensorPlacementLabel: String
    val sensorPlacementUnderDisplay: String
    val sensorPlacementSide: String
    val sensorPlacementRear: String
    val sensorPlacementFace: String
    val restoreSmartPlaylistsBtn: String
    val restoreSmartPlaylistsToast: String

    val lockScreenSubtitle: String
    val lockScreenMiniPlayerEmpty: String
    val lockScreenUsePinBtn: String
    val lockScreenTapBiometric: String
    val lockScreenBiometricTitle: String
    val lockScreenBiometricSubtitle: String
    val lockScreenWelcomeBack: String
    val bioStage1Quip: String
    val bioStage2Frost: String
    val bioStage3FallbackPin: String
    val pinStage1Quip: String
    val pinStage2Frost: String
    val pinStage3LockoutFormat: String

    // --- Smart External Noise Isolation & Software DSP ---
    val softwareNrTitle: String
    val softwareNrDesc: String
    val ambientMaskingTitle: String
    val ambientMaskingDesc: String
    val ambientMaskingDbFormat: String
    val ambientMaskingMicHint: String
    val ambientMaskingPermissionDenied: String
    val acousticCocoonTitle: String
    val acousticCocoonDesc: String
    val acousticCocoonVolumeLabel: String

    // --- 8 Exclusive Cultural Heritage Themes & Audio Audit Controls ---
    val themeCulturalRussia: String
    val themeCulturalRussiaDesc: String
    val themeCulturalBelarus: String
    val themeCulturalBelarusDesc: String
    val themeCulturalUkraine: String
    val themeCulturalUkraineDesc: String
    val themeCulturalEngland: String
    val themeCulturalEnglandDesc: String
    val themeCulturalPoland: String
    val themeCulturalPolandDesc: String
    val themeCulturalKazakhstan: String
    val themeCulturalKazakhstanDesc: String
    val themeCulturalBulgaria: String
    val themeCulturalBulgariaDesc: String
    val themeCulturalChina: String
    val themeCulturalChinaDesc: String
    val themeSectionSignature: String
    val themeSectionCultural: String
    val float32EngineTitle: String
    val float32EngineDesc: String
    val studioDrcTitle: String
    val studioDrcDesc: String
    val keyboardLayoutSwitchHint: String

    // --- LAPlayer 4.0: Offline Whisper STT, System IME, ML Kit Translate & SRT ---
    val speechAndKeyboardSectionTitle: String get() = "ALKeyboard, Speech & Translation"
    val speechAndKeyboardSectionDesc: String get() = "Aurionyx Liquid Keyboard (ALKeyboard), on-device Whisper LiteRT voice typing & offline translation"
    val whisperModelCardTitle: String get() = "Offline Whisper Speech Model"
    val whisperModelReadyLabel: String get() = "Whisper Ready (Offline 16kHz)"
    val whisperModelNotInstalledLabel: String get() = "No local model installed yet"
    val whisperDownloadBtn: String get() = "Download Model"
    val whisperImportBtn: String get() = "Import .tflite"
    val whisperModelDownloadingFormat: String get() = "Downloading model • %d%%"
    val whisperModelRequiredNotice: String get() = "Install or import a Whisper .tflite model in Settings for offline transcription."
    val imeWizardTitle: String get() = "ALKeyboard (Aurionyx Liquid Keyboard)"
    val imeStatusEnabled: String get() = "Enabled in Android Settings"
    val imeStatusNotEnabled: String get() = "Step 1: Enable in System Settings"
    val imeStatusDefaultActive: String get() = "Active Default Keyboard"
    val imeWizardEnableBtn: String get() = "1. Enable Keyboard"
    val imeWizardSwitchBtn: String get() = "2. Select Keyboard"
    val translateBtnLabel: String get() = "Translate"
    val translatingLabel: String get() = "Translating..."
    val insertTranslationBtn: String get() = "Insert"
    val voiceTypingStartLabel: String get() = "Voice"
    val voiceTypingListeningLabel: String get() = "Listening..."
    val voiceTypingTranscribingLabel: String get() = "Transcribing..."
    val micPermissionRequiredForIme: String get() = "Microphone access required for offline Whisper voice typing"
    val translationPackTitle: String get() = "Offline Translation Packs"
    val translationKazakhOfflineNote: String get() = "ML Kit offline translation unavailable for Kazakh (kk); keeping source text"
    val generateWhisperSrtTitle: String get() = "Generate Whisper SRT Subtitles"
    val whisperSrtSavedToastFormat: String get() = "SRT saved to Documents/LAPlayer/Subtitles: %s"
    val whisperSrtLoadedNotice: String get() = "Subtitles loaded automatically"
    val extractingAudioStage: String get() = "Decoding audio stream..."
    val transcribingWhisperStage: String get() = "Transcribing with Whisper..."
    val savingSrtStage: String get() = "Saving MediaStore SRT..."

    // --- Flagship Keyboard Upgrade Strings ---
    val keyboardLanguagesCatalogTitle: String get() = "Languages & Layouts"
    val keyboardLanguagesCatalogDesc: String get() = "Top 25 bundled ready; rare world packs download on demand (max 3 active)"
    val keyboardBundledTop25Badge: String get() = "Top 25 Ready"
    val keyboardDownloadableBadge: String get() = "World Packs"
    val keyboardPackReadyLabel: String get() = "Ready"
    val keyboardPackDownloadLabel: String get() = "Get"
    val keyboardPackActiveMaxHint: String get() = "Up to 3 simultaneous languages active"
    val keyboardErgonomicsTitle: String get() = "Keyboard Tactility & Ergonomics"
    val keyboardAutocorrectLabel: String get() = "Typo Autocorrect & Backspace Undo"
    val keyboardSwipeLabel: String get() = "Glide Swipe Typing"
    val keyboardPetalLabel: String get() = "Key-Preview Petal"
    val keyboardHapticsLabel: String get() = "Adaptive Key Haptics"
    val keyboardSoundLabel: String get() = "Soft Key Click Sound"
    val keyboardNumberRowLabel: String get() = "Top Number Row"
    val keyboardOneHandedLabel: String get() = "One-Handed Mode"
    val keyboardOneHandedOff: String get() = "Full"
    val keyboardOneHandedLeft: String get() = "Left"
    val keyboardOneHandedRight: String get() = "Right"
    val keyboardHeightLabel: String get() = "Keyboard Height"
    val keyboardClipboardTitle: String get() = "Smart Clipboard (20 • 60s OTP Clear)"
    val keyboardClipboardEmpty: String get() = "Copied clips & 60s private OTP codes appear here"
    val keyboardClipboardClearBtn: String get() = "Clear"
    val keyboardEditPadTitle: String get() = "Precision Cursor & Edit Pad"
    val keyboardSelectModeLabel: String get() = "Select"
    val keyboardSelectAllLabel: String get() = "All"
    val keyboardCopyLabel: String get() = "Copy"
    val keyboardCutLabel: String get() = "Cut"
    val keyboardPasteLabel: String get() = "Paste"
    val keyboardEmojiSearchHint: String get() = "Search emoji or mood..."
    val keyboardUndoAutocorrectLabel: String get() = "Undo"
    val keyboardPrivateModeBadge: String get() = "Private • No Learning"
    val keyboardForgetWordHint: String get() = "Removed from personal dictionary"
    val keyboardAdvancedModeTitle: String get() = "Advanced Mode"
    val keyboardAdvancedModeDesc: String get() = "Unlocks Video, Equalizer & DSP, smart keyboard, translator, Whisper STT, and security tools"
    val keyboardClipboardToggleLabel: String get() = "Smart Clipboard (20 items • 60s OTP clear)"
    val whisperAllMirrorsFailedNotice: String get() = "Mirrors unavailable. Please import a local Whisper .tflite file."
    val translatorEmptyInputNotice: String get() = "Type or select text to translate"

    // --- Compact Keyboard Tab, Batch Converter & Adaptive Performance ---
    val settingsTabKeyboard: String get() = "ALKeyboard"
    val performanceModeTitle: String get() = "Graphics & Smoothness Mode"
    val performanceModeDesc: String get() = "Keeps spring animations fluid while scaling blur & shader load"
    val performanceModeAuto: String get() = "Auto"
    val performanceModeFull: String get() = "Full"
    val performanceModeLite: String get() = "Lite"
    val batchConverterTitle: String get() = "Batch Converter"
    val videoToAudioExtractLabel: String get() = "Video → Audio"
    val unifiedFormatForAllLabel: String get() = "Unified format for all"
    val batchAddFilesBtn: String get() = "Add files"
    val batchFilesCountFormat: String get() = "%d files in queue"
    val batchFileFormatMenuLabel: String get() = "Format for this file"
    val batchRemoveFileLabel: String get() = "Remove from queue"
    val batchProgressFileFormat: String get() = "File %1\$d of %2\$d • %3\$d%%"
    val batchCompleteSummaryFormat: String get() = "Converted %1\$d of %2\$d files"
    val openBatchConverterLabel: String get() = "Batch Converter"

    // --- Full Localization Polish Keys ---
    val typewriterRevealTitle: String get() = "Typewriter Reveal (24ms)"
    val typewriterRevealDesc: String get() = "Smooth spring character animation for voice typing & translations"
    val whisperNoSpeechDetectedNotice: String get() = "No speech detected in audio; .srt subtitles were not created"
    val imeActionDone: String get() = "Done"
    val imeActionSearch: String get() = "Search"
    val imeActionSend: String get() = "Send"
    val imeActionGo: String get() = "Go"
    val imeActionNext: String get() = "Next"
    val keyboardBackspaceLabel: String get() = "Backspace"
    val keyboardShiftLabel: String get() = "Shift"
    val keyboardSpaceLabel: String get() = "Space"
    val keyboardEmojiLabel: String get() = "Emoji"
    val keyboardFullWidthLabel: String get() = "Full Width"
    val keyboardSwitchHandLabel: String get() = "Switch Hand Side"
    val keyboardPinLabel: String get() = "Pin"
    val shareNoAudioError: String get() = "No audio selected to share"
    val sharePrepareError: String get() = "Failed to prepare audio file for sharing"
    val shareCannotErrorFormat: String get() = "Cannot share track: %s"
    val dynamicDropChannelName: String get() = "Dynamic Drop Overlay"
    val dynamicDropChannelDesc: String get() = "Floating mini-player overlay window"
    val dynamicDropTitle: String get() = "Dynamic Drop"
    val dynamicDropOverlaySubtitle: String get() = "LAPlayer Floating Overlay"
    val playbackChannelName: String get() = "LAPlayer Playback"
    val playbackChannelDesc: String get() = "Persistent media controls and background playback status"
    val hiResAudioEngineLabel: String get() = "Hi-Res Audio Engine"
    val convertedFolderLabel: String get() = "LAPlayer Converted"
    val uiStyleSpatial: String get() = "Spatial"
    val offlineTranslationFailedNotice: String get() = "Offline translation failed"
    val whisperAllMirrorsFailedDetailFormat: String get() = "Mirrors unavailable (%s). Import a local .tflite file."

    // --- About Player & Cover Art Attribution ---
    val aboutPlayerTitle: String get() = "About Player"
    val aboutPlayerSummaryShort: String get() = "Fast local audio & video player with 10-band ISO studio EQ, Liquid Glass visuals, converter, and offline subtitles."
    val aboutPlayerFooterFormat: String get() = "About Player • v%1\$s • %2\$s"
    val coverArtistRoleLabel: String get() = "Cover Art & App Icon"
    val coverArtistSisterCredit: String get() = "LAPlayer Studio Edition Artwork"
    val coverArtistOpenHint: String get() = "Original digital artwork"
    val authorHandleCopiedFormat: String get() = "%s copied to clipboard"
    val interactiveArtworkHint: String get() = "Touch or tilt the cover"

    // --- ALKeyboard Experience, Error Recovery & Recent Emoji Keys ---
    val keyboardNoticeLocalModeLabel: String get() = "Local Mode"
    val keyboardNoticeRetryLabel: String get() = "Retry"
    val keyboardTranslatorFallbackNotice: String get() = "ALKeyboard local glossary used offline"
    val keyboardTranslatorPartialNotice: String get() = "Local glossary: known words translated"
    val keyboardVoiceErrorNotice: String get() = "Couldn't transcribe speech cleanly. Please retry."
    val keyboardVoiceNoSpeechNotice: String get() = "No speech detected. Speak clearly near mic."
    val keyboardRecentEmojisLabel: String get() = "Recent"
    val keyboardRecentEmojisEmpty: String get() = "Recently used emojis appear here"
    val keyboardWordDeleteCountFormat: String get() = "−%d w"

    // --- Unified 10-Band Preamp & Windows Native Engine Fallback ---
    val preampTitle: String get() = "Preamp Gain"
    val preampDesc: String get() = "Master input trim before 10-band ISO EQ (±15 dB)"
    val nativeEngineMissingTitle: String get() = "Desktop Studio Audio / FFmpeg Setup"
    val nativeVlcMissingBody: String get() = "libvlc was not found on this PC. Playing via built-in JavaSound fallback (with 10-band software EQ & Preamp). Select a VLC folder or bundle resources/windows/vlc for full lossless WASAPI."
    val nativeFfmpegMissingBody: String get() = "ffmpeg.exe was not found on this PC. Select the folder containing ffmpeg.exe or place it in resources/windows/ffmpeg to enable batch audio conversion."
    val nativeSelectFolderBtn: String get() = "Select Folder"
    val nativeDownloadGuideBtn: String get() = "Download Guide"
    val nativeFallbackActiveBanner: String get() = "Safe Fallback Active (JavaSound 10-Band DSP)"
    val nativeReadyLabel: String get() = "Studio Engine Ready"
}

object LocalizedStrings {
    fun get(language: AppLanguage): AppStrings {
        return when (language) {
            AppLanguage.ENGLISH -> stringsEn
            AppLanguage.BELARUSIAN -> stringsBe
            AppLanguage.UKRAINIAN -> stringsUk
            AppLanguage.POLISH -> stringsPl
            AppLanguage.KAZAKH -> stringsKk
            AppLanguage.BULGARIAN -> stringsBg
            AppLanguage.CHINESE -> stringsZh
            AppLanguage.RUSSIAN -> stringsRu
        }
    }
}
