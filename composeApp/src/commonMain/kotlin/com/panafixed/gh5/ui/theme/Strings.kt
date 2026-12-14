package com.panafixed.gh5.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.panafixed.gh5.protocol.SdSlot
import com.panafixed.gh5.protocol.currentEpochMillis
import com.panafixed.gh5.protocol.systemLanguageCode

enum class AppLanguage(val label: String) {
    SYSTEM("System"),
    EN("English"),
    SV("Svenska")
}

@Immutable
data class HomeStrings(
    val extraClip: String,
    val extraVideo: String,
    val fullVideo: String,
    val clipQuality: String,
    val openFile: String,
    val openFiles: String,
    val transferredFiles: String,
    val openError: String,
    val downloadSize: String,

    val wifiDelay: String,
    val checkCamera: String,
    val stillConnecting: String,
    val waitingGallery: String,
    val waitingLive: String,
    val cachedConnecting: String,

    val shutterSetting: String,
    val shutterHint: String,
    val shutterBluetooth: String,
    val rawNote: String,
    val encodeError: String,
    val customSize: String,
    val limit: String,
    val range: String,
    val folders: String,
    val originals: String,
    val compressed: String,
    val copies: String,
    val missing: String,
    val full: String,
    val trim: String,
    val saving: String,
    val tooLarge: String,
    val publishError: String,

    val connect: String,
    val photos: String,
    val photosOnline: String,
    val photosOffline: String,
    val totalSizeLabel: String,
    val previousDownloads: String,
    val clearHistory: String,
    val deleteHistoryItem: String,
    val exportStorage: String,
    val exportStorageSubtitle: String,
    val freeStorage: String,
    val notEnoughStorage: String,
    val removedFromDevice: String,
    val powerOffCamera: String,
    val powerOffConfirmMessage: String,
    val powerOffOnBgDisconnectTitle: String,
    val powerOffOnBgDisconnectSubtitle: String,
    val disconnectAndPowerOff: String,
    val disconnectDialogTitle: String,
    val disconnectDialogBody: String,
    val disconnectOnly: String,
    val powerOffShort: String,
    val stillConnectedTitle: String,
    val stillConnectedBody: String,
    val exportLogReport: String,
    val videoCompressFullDownloadNote: String,
    val connectingBgHint: String,
    val bgConnectedTitle: String,
    val bgConnectedBody: String,
    val deleteExportedFilesTitle: String,
    val deleteExportedFilesSubtitle: String,
    val deleteExportedFilesConfirmBody: String,
    val deleteExportedFilesButton: String,
    val deleteCompressedOnlyButton: String,
    val phaseBleAuthenticating: String,
    val phaseHintBleAuthenticating: String,
    val phaseWifiWaitingBeacon: String,
    val phaseHintWifiWaitingBeacon: String,
    val shareFile: String,
    val connectionSlowWarning: String,
    val stopTrying: String,
    val downloadingCount: String,
)

@Immutable
data class AppStrings(
    val home: HomeStrings,
    val mediaTitle: String,
    val liveViewTitle: String,
    val settingsTitle: String,
    val transfersTitle: String,
    val connect: String,
    val disconnect: String,
    val transfer: String,
    val liveView: String,
    val shutter: String,
    val offline: String,
    val ready: String,
    val recording: String,
    val mediaAndTransfer: String,
    val remoteAndGps: String,
    val wifiSetup: String,
    val firstTimeSetup: String,
    val demoMode: String,
    val connectToGh5: String,
    val wifiAutoExplainer: String,
    val joinCameraWifi: String,
    val alreadyOnSameWifi: String,
    val advanced: String,
    val close: String,
    val cancel: String,
    val back: String,
    val next: String,
    val noCameraConnected: String,
    val goToHome: String,
    val slotBoth: String,
    val slot1: String,
    val slot2: String,
    val filterAll: String,
    val filterPhotos: String,
    val filterRaw: String,
    val filterVideo: String,
    val selectAll: String,
    val selectNew: String,
    val clear: String,
    val queue: String,
    val savedBadge: String,
    val newBadge: String,
    val alreadySavedOnDevice: String,
    val newMediaTitle: String,
    val newMediaReview: String,
    val notNow: String,
    val newMediaChecklistTitle: String,
    val clearAll: String,
    val exportPreset: String,
    val alsoDownloadOriginal: String,
    val downloadCount: (Int) -> String,
    val transferQueue: String,
    val clearSaved: String,
    val noQueuedFiles: String,
    val deleteTitle: (String) -> String,
    val deleteConfirmBody: (Int) -> String,
    val deleteButton: (Int) -> String,
    val bluetoothShutter: String,
    val gpsAndClock: String,
    val syncNow: String,
    val appearance: String,
    val themeDark: String,
    val themeLight: String,
    val themeSystem: String,
    val language: String,
    val diagnostics: String,
    val openLog: String,
    val appName: String,
    val addFirstCameraTitle: String,
    val addFirstCameraDesc: String,
    val defaultCameraTitle: String,
    val savedCamerasTitle: String,
    val addCamera: String,
    val renameCamera: String,
    val cameraNickname: String,
    val save: String,
    val noSavedCameras: String,
    val bulb: String,
    val releaseBulb: String,
    val shot: String,
    val afBoxes: String,
    val histogram: String,
    val audio: String,
    val manualFocus: String,
    val phaseBleScanning: String,
    val phaseBleConnecting: String,
    val phaseBleWaking: String,
    val phaseBleDiscovering: String,
    val phaseBleHandover: String,
    val phaseWifiFallback: String,
    val phaseWifiConnecting: String,
    val phaseWifiWaitingIp: String,
    val phaseSsdpDiscovering: String,
    val phaseSessionAuth: String,
    val phaseSyncingState: String,
    val phaseHintBleScanning: String,
    val phaseHintBleConnecting: String,
    val phaseHintBleWaking: String,
    val phaseHintBleDiscovering: String,
    val phaseHintBleHandover: String,
    val phaseHintWifiFallback: String,
    val phaseHintWifiConnecting: String,
    val phaseHintWifiWaitingIp: String,
    val phaseHintSsdpDiscovering: String,
    val phaseHintSessionAuth: String,
    val phaseHintSyncingState: String,
    val connectionError: String,
    val tapToRetry: String,
    val wizardTitle: String,
    val wizardStepOf: (Int, Int) -> String,
    val wizardChooseTitle: String,
    val wizardBluetoothOption: String,
    val wizardBluetoothDesc: String,
    val wizardWifiOption: String,
    val wizardWifiDesc: String,
    val wizardCameraStepsTitle: String,
    val wizardBluetoothSteps: List<String>,
    val wizardWifiSteps: List<String>,
    val wizardConnectTitle: String,
    val wizardReassurance: String,
    val wizardDone: String,
    val wizardBlePairTitle: String,
    val wizardBleScanning: String,
    val wizardBleTapToPair: String,
    val wizardBlePermissionNeeded: String,
    val wizardBleGrantPermission: String,
    val wizardBleSwitchToWifi: String,
    val wizardBlePairingBadge: String,
    val wizardBleDesktopHint: String,
    val wizardConnectedTitle: String,
    val wizardNameCameraLabel: String,
    val wizardRemoteWakeupTitle: String,
    val wizardRemoteWakeupDesc: String,
    val done: String,
    val statusViaBluetooth: String,
    val statusViaCameraWifi: String,
    val statusViaSameWifi: String,
    val connectedTo: (String) -> String,
    val justNow: String,
    val minsAgo: (Long) -> String,
    val hoursAgo: (Long) -> String,
    val daysAgo: (Long) -> String,
    val lastSyncedLabel: (String) -> String,
    val lastConnected: (String) -> String,
    val never: String,
    val dismiss: String,
    val shutterNotConnectedTitle: String,
    val shutterNotConnectedDesc: String,
    val connectWifi: String,
    val connectBluetooth: String,
    val talkingConnectingBle: String,
    val talkingSyncing: String,
    val talkingShutter: String,
    val talkingDisconnecting: String,
    val liveViewUnavailableTitle: String,
    val liveViewNotConnectedDesc: String,
    val liveViewPowerOffDesc: String,
    val loadingMedia: String,
    val checkingNewMedia: String,
    val foundNewFiles: (Int) -> String,
    val cachedMediaChecking: String,
    val cachedMediaOffline: (String) -> String,
    val cachedMediaOfflineNoTime: String,
    val cameraPoweringDown: (Int) -> String,
    val cameraDisconnecting: (Int) -> String,
    val videoCompressionNote: String,
    val videoPreviewQualityNote: String,
    val holdToSelectHint: String,
    val autoSelectNewTitle: String,
    val autoSelectNewSubtitle: String,
    val alreadySmallEnoughNote: String,
    val selectNewCount: (Int) -> String,
    val trimReset: String,
    val trimSelectedDuration: (String) -> String,
    val trimRangeLabel: (String, String) -> String,
    val selectedCount: (Int) -> String,
    val idle: String,
    val compressingWithPreset: (String) -> String,
    val signalExcellent: String,
    val signalGood: String,
    val signalFair: String,
    val signalWeak: String,
    val backgroundTransferNote: String,
    val transferCompleteTitle: String,
    val transferCompleteBody: (Int) -> String,
    val transferCompleteSavedOnlyBody: (Int) -> String,
    val idleDisconnectTitle: String,
    val idleDisconnectBody: String,
    val disconnectAfterBgTransferTitle: String,
    val disconnectAfterBgTransferSubtitle: String,
    val autoDisconnectIdleTitle: String,
    val autoDisconnectIdleSubtitle: String,
    val startingLiveView: String,
    val sdRemainingPhotos: (Int) -> String,
    val sdRemainingVideo: (String) -> String,
    val cameraOverheatingWarning: String,
    val sdCardFullWarning: (Int) -> String,
    val sdCardLockedWarning: (Int) -> String,
    val slotModeRelay: String,
    val slotModeBackup: String,
    val slotModeSplit: String,
    val cameraInfoTitle: String,
    val cameraInfoSubtitle: String,
    val infoSectionIdentity: String,
    val infoSectionPowerStorage: String,
    val infoSectionOptics: String,
    val infoModel: String,
    val infoWifiSsid: String,
    val infoIpAddress: String,
    val infoBluetoothMac: String,
    val infoSignal: String,
    val infoTemperature: String,
    val infoTemperatureNormal: String,
    val infoLens: String,
    val infoSlotMode: String,
    val infoDualSlots: String,
    val infoBluetoothConnected: String,
    val infoLiveConnectedBadge: String,
    val infoOfflineLastUpdated: (String) -> String,
    val infoOfflineNeverFetched: String,
    val infoSelectCameraLabel: String,
    val connectBluetoothOnly: String,
    val connectingBluetoothOnly: String,
    val connectingShort: String,
    val tapToFocusHint: String,
    val demoTapToFocusHint: String,
    val styleLabel: String,
    val peakingLabel: String,
    val peakingOff: String,
    val peakingLow: String,
    val peakingHigh: String,
    val focusNear: String,
    val focusFar: String,
    val queuedLabel: String,
    val pausedWithPercent: (Int) -> String,
    val savedOfTotal: (Int, Int) -> String,
    val protectedCountLabel: (Int) -> String,
    val failedLabel: String,
    val wifiSsidLabel: String,
    val wifiPasswordLabel: String,
    val wifiPasswordOptionalLabel: String,
    val wifiSsidPlaceholder: String,
    val directIpLabel: String,
    val activeTransfersNotification: (Int, Int) -> String
)

val EnglishStrings = AppStrings(
    home = HomeStrings(
        wifiDelay = "Tap Connect if Android asks",
        checkCamera = "Check the camera screen",
        stillConnecting = "Still connecting…",
        waitingGallery = "Photos and videos will appear when connected",
        waitingLive = "Live View will start when connected",
        cachedConnecting = "Connecting… Showing previous files",
        extraClip = "Also save the trimmed clip at full quality",
        extraVideo = "Also save the entire original video",
        fullVideo = "Entire original video",
        clipQuality = "Full-quality clip",
        openFile = "Open transferred file",
        openFiles = "Open transferred files",
        transferredFiles = "Transferred files",
        openError = "Could not open this file. Check that it is still on your device and a viewer is installed.",
        downloadSize = "Download from camera",
        shutterSetting = "Show remote shutter on Home",
        shutterHint = "Use your phone to trigger the camera over Bluetooth. Transferring files also needs Wi-Fi.",
        shutterBluetooth = "Remote shutter via Bluetooth",
        encodeError = "Compression failed. The camera file is unchanged.",
        rawNote = "RAW files are copied at full quality.",
        customSize = "Custom",
        limit = "Max MB per compressed file",
        range = "Enter 1–999999 MB. Originals and RAW files are unchanged.",
        folders = "Open export folders",
        originals = "Originals and trimmed clips",
        compressed = "Compressed",
        copies = "Compressed copies",
        missing = "Folder unavailable. Check the path in Files after exporting.",
        full = "Full quality",
        trim = "Trimmed",
        saving = "Copying to device…",
        tooLarge = "Could not meet size limit. Try a larger size or a shorter clip.",
        publishError = "Could not copy to export folder",
        connect = "Connect to camera",
        photos = "Photos & videos",
        photosOnline = "Browse and save photos and videos from your camera",
        photosOffline = "Connect to see new files and save them",
        totalSizeLabel = "Total size",
        previousDownloads = "Previous downloads",
        clearHistory = "Clear all",
        deleteHistoryItem = "Remove from history",
        exportStorage = "Export storage",
        exportStorageSubtitle = "Choose where exported photos and videos are saved",
        freeStorage = "Free storage",
        notEnoughStorage = "Not enough free storage to export",
        removedFromDevice = "Removed from device",
        powerOffCamera = "Turn off camera",
        powerOffConfirmMessage = "Only use this when the camera's physical power switch is OFF. If the switch is ON, the camera will stay off until you toggle the switch or re-insert the battery.",
        powerOffOnBgDisconnectTitle = "Power off camera on auto-disconnect",
        powerOffOnBgDisconnectSubtitle = "Power off the camera instead of just disconnecting Wi-Fi after background transfers. Only enable if you keep the camera switch OFF.",
        disconnectAndPowerOff = "Disconnect & power off",
        disconnectDialogTitle = "Turn off camera?",
        disconnectDialogBody = "Also power off the camera to save battery? Only power off if the physical switch is already set to OFF.",
        disconnectOnly = "Disconnect only",
        powerOffShort = "Power off",
        stillConnectedTitle = "Camera still connected",
        stillConnectedBody = "Disconnect or power off the camera (only power off if the switch is already OFF).",
        exportLogReport = "Export log report",
        videoCompressFullDownloadNote = "Full-size video is downloaded from the camera first, then compressed on your device.",
        connectingBgHint = "You can switch apps — we'll notify you when connected.",
        bgConnectedTitle = "Connected",
        bgConnectedBody = "Tap to open photos and videos.",
        deleteExportedFilesTitle = "Delete exported files",
        deleteExportedFilesSubtitle = "Remove all photos and videos exported to this device",
        deleteExportedFilesConfirmBody = "This permanently deletes all photos and videos exported by PanaFixed from this device. Files on your camera's SD card are not affected.",
        deleteExportedFilesButton = "Delete all",
        deleteCompressedOnlyButton = "Compressed only",
        phaseBleAuthenticating = "Authenticating Bluetooth",
        phaseHintBleAuthenticating = "Exchanging pairing credentials with the camera…",
        phaseWifiWaitingBeacon = "Waiting for camera Wi-Fi",
        phaseHintWifiWaitingBeacon = "Waiting for the camera's Wi-Fi network to broadcast…",
        shareFile = "Share",
        connectionSlowWarning = "Taking longer than usual — still waiting a bit longer…",
        stopTrying = "Stop trying",
        downloadingCount = "Downloading",
    ),
    mediaTitle = "Media",
    liveViewTitle = "Live View",
    settingsTitle = "Settings",
    transfersTitle = "Transfers",
    connect = "Connect",
    disconnect = "Disconnect",
    transfer = "Transfer",
    liveView = "Live View",
    shutter = "Shutter",
    offline = "Offline",
    ready = "Ready",
    recording = "Recording",
    mediaAndTransfer = "Media",
    remoteAndGps = "Settings",
    wifiSetup = "Wi-Fi",
    firstTimeSetup = "First-time setup guide",
    demoMode = "Demo Mode",
    connectToGh5 = "Connect to Camera",
    wifiAutoExplainer = "Your phone's normal Wi-Fi and internet will pause while connected to the camera, and come right back when you disconnect.",
    joinCameraWifi = "Connect to Camera",
    alreadyOnSameWifi = "Already connected to camera Wi-Fi?",
    advanced = "Advanced",
    close = "Close",
    cancel = "Cancel",
    back = "Back",
    next = "Next",
    noCameraConnected = "Camera Offline",
    goToHome = "Connect",
    slotBoth = "Both",
    slot1 = "Slot 1",
    slot2 = "Slot 2",
    filterAll = "All",
    filterPhotos = "Photos",
    filterRaw = "RAW",
    filterVideo = "Video",
    selectAll = "Select All",
    selectNew = "Select New",
    clear = "Clear",
    queue = "Queue",
    savedBadge = "On device",
    newBadge = "New",
    alreadySavedOnDevice = "Copied to this device · Original stays on the camera",
    newMediaTitle = "New Media",
    newMediaReview = "Review",
    notNow = "Later",
    newMediaChecklistTitle = "New Media",
    clearAll = "Clear",
    exportPreset = "Preset",
    alsoDownloadOriginal = "Also download original",
    downloadCount = { n -> "Download ($n)" },
    transferQueue = "Transfers",
    clearSaved = "Clear Saved",
    noQueuedFiles = "No files in queue",
    deleteTitle = { slot -> "Delete from $slot?" },
    deleteConfirmBody = { n -> "$n file(s) will be removed from the camera's memory card." },
    deleteButton = { n -> "Delete ($n)" },
    bluetoothShutter = "Bluetooth Shutter",
    gpsAndClock = "GPS & Clock",
    syncNow = "Sync Now",
    appearance = "Appearance",
    themeDark = "Dark",
    themeLight = "Light",
    themeSystem = "System",
    language = "Language",
    diagnostics = "Diagnostics",
    openLog = "Open Log",
    appName = "PanaFixed",
    addFirstCameraTitle = "Add your first camera",
    addFirstCameraDesc = "Set up your camera once to transfer photos, watch videos, and shoot remotely.",
    defaultCameraTitle = "LUMIX Camera",
    savedCamerasTitle = "Cameras",
    addCamera = "Add Camera",
    renameCamera = "Rename Camera",
    cameraNickname = "Camera Name (e.g. My GH5)",
    save = "Save",
    noSavedCameras = "No saved cameras yet. Add one to connect in 1 tap next time.",
    bulb = "Bulb",
    releaseBulb = "Release Bulb",
    shot = "SHOT",
    afBoxes = "AF Boxes",
    histogram = "Histogram",
    audio = "Audio",
    manualFocus = "Manual Focus",
    phaseBleScanning = "Scanning Bluetooth",
    phaseBleConnecting = "Connecting Bluetooth",
    phaseBleWaking = "Waking camera from sleep",
    phaseBleDiscovering = "Reading Bluetooth services",
    phaseBleHandover = "Waking camera Wi-Fi",
    phaseWifiFallback = "Switching to direct Wi-Fi",
    phaseWifiConnecting = "Joining camera Wi-Fi",
    phaseWifiWaitingIp = "Waiting for IP address",
    phaseSsdpDiscovering = "Finding camera",
    phaseSessionAuth = "Signing in",
    phaseSyncingState = "Syncing camera",
    phaseHintBleScanning = "Searching for camera · 1–2 s",
    phaseHintBleConnecting = "Connecting Bluetooth · 1–2 s",
    phaseHintBleWaking = "Waking camera · 10–15 s",
    phaseHintBleDiscovering = "Reading Bluetooth services · 14–16 s",
    phaseHintBleHandover = "Starting camera Wi-Fi · 2–4 s",
    phaseHintWifiFallback = "Trying camera Wi-Fi · 7–12 s",
    phaseHintWifiConnecting = "Joining camera Wi-Fi · usually 7–12 s",
    phaseHintWifiWaitingIp = "Getting an IP address · under 1 s",
    phaseHintSsdpDiscovering = "Finding camera · 1–2 s",
    phaseHintSessionAuth = "Signing in · about 1 s",
    phaseHintSyncingState = "Reading settings · about 1 s",
    connectionError = "Connection failed",
    tapToRetry = "Connection failed · Tap to retry",
    wizardTitle = "Add Camera",
    wizardStepOf = { step, total -> "Step $step of $total" },
    wizardChooseTitle = "How would you like to connect?",
    wizardBluetoothOption = "Bluetooth + Auto Wi-Fi (Recommended)",
    wizardBluetoothDesc = "Pair once. Next time you just tap Connect and your phone wakes the camera.",
    wizardWifiOption = "Camera Wi-Fi Only",
    wizardWifiDesc = "Type the Wi-Fi name and password shown on your camera screen.",
    wizardCameraStepsTitle = "Follow these steps on your LUMIX camera:",
    wizardBluetoothSteps = listOf(
        "Turn on your camera and press MENU/SET.",
        "Open Setup (wrench 🔧) and tap Bluetooth.",
        "Tap the top Bluetooth row, then choose SET.",
        "Tap Pairing.",
        "Your camera name (e.g. LUMIX-XXXXXX) appears on screen — tap Next below."
    ),
    wizardWifiSteps = listOf(
        "Turn on your camera and press MENU/SET.",
        "Open Setup (wrench 🔧) and tap Wi-Fi.",
        "Tap Wi-Fi Function.",
        "Tap New Connection.",
        "Tap Remote Shooting & View.",
        "Your camera's Wi-Fi name (e.g. LUMIX-XXXXXX) appears — tap Next below."
    ),
    wizardConnectTitle = "Connect your phone",
    wizardReassurance = "Tap Connect below. Your phone's normal Wi-Fi and internet will pause while connected to the camera. If your phone asks to allow joining the camera's Wi-Fi, tap Allow. When you disconnect, your normal Wi-Fi comes right back.",
    wizardDone = "Connect Now",
    wizardBlePairTitle = "Select your camera",
    wizardBleScanning = "Searching nearby for your LUMIX camera…",
    wizardBleTapToPair = "Tap your camera below to pair and connect automatically.",
    wizardBlePermissionNeeded = "Allow Bluetooth access so the app can find your camera nearby.",
    wizardBleGrantPermission = "Allow Bluetooth",
    wizardBleSwitchToWifi = "Enter Wi-Fi name manually instead",
    wizardBlePairingBadge = "Pairing ready",
    wizardBleDesktopHint = "Bluetooth pairing is available on Android. Switch to Camera Wi-Fi Only to connect on PC.",
    wizardConnectedTitle = "Camera connected!",
    wizardNameCameraLabel = "Camera name",
    wizardRemoteWakeupTitle = "Optional: Wake camera when turned off",
    wizardRemoteWakeupDesc = "Remote Wakeup lets this app turn your camera on automatically when you tap Connect — even while the camera is turned off. On your camera, go to Setup (🔧) → Bluetooth → Remote Wakeup → ON. Note: if you just inserted the battery, switch the camera ON once (and back OFF) before Remote Wakeup from OFF will work. Waking from OFF is for viewing and downloading photos — turn the physical power switch ON for Live View.",
    done = "Done",
    statusViaBluetooth = "Bluetooth",
    statusViaCameraWifi = "camera Wi-Fi",
    statusViaSameWifi = "same Wi-Fi",
    connectedTo = { "Connected to $it" },
    justNow = "just now",
    minsAgo = { "${it}m ago" },
    hoursAgo = { "${it}h ago" },
    daysAgo = { "${it}d ago" },
    lastSyncedLabel = { "Last synced: $it" },
    lastConnected = { "Last connected $it" },
    never = "Never",
    dismiss = "Dismiss",
    shutterNotConnectedTitle = "Camera not connected",
    shutterNotConnectedDesc = "Make sure the camera is turned on with Bluetooth enabled, or connect to its Wi-Fi first.",
    connectWifi = "Connect Wi-Fi",
    connectBluetooth = "Connect Bluetooth",
    talkingConnectingBle = "Connecting via Bluetooth…",
    talkingSyncing = "Syncing time & GPS with camera…",
    talkingShutter = "Sending shutter to camera…",
    talkingDisconnecting = "Disconnecting from camera…",
    liveViewUnavailableTitle = "Live View unavailable",
    liveViewNotConnectedDesc = "Connect to the camera's Wi-Fi first to use Live View.",
    liveViewPowerOffDesc = "Your camera was woken from OFF, which only supports Media. To use Live View, disconnect, turn the camera's physical power switch ON, and connect again.",
    loadingMedia = "Loading media…",
    checkingNewMedia = "Checking for new files…",
    foundNewFiles = { if (it == 1) "Found 1 new file" else "Found $it new files" },
    cachedMediaChecking = "Showing cached list · Checking camera…",
    cachedMediaOffline = { "Cached from $it · Connect to refresh" },
    cachedMediaOfflineNoTime = "Showing cached list · Connect to refresh",
    cameraPoweringDown = { "Camera is powering down… (${it}s)" },
    cameraDisconnecting = { "Disconnecting… (${it}s)" },
    videoCompressionNote = "Video compression isn't available on Android yet – the original video will be saved.",
    videoPreviewQualityNote = "Preview streams at lower video & audio quality — downloaded video has full camera quality.",
    holdToSelectHint = "Hold any photo or video to select multiple",
    autoSelectNewTitle = "Auto-select new files",
    autoSelectNewSubtitle = "Automatically select unseen photos and videos when opening Media",
    alreadySmallEnoughNote = "Already small — no compression needed",
    selectNewCount = { count -> "Select new ($count)" },
    trimReset = "Reset",
    trimSelectedDuration = { "$it selected" },
    trimRangeLabel = { start, end -> "$start → $end" },
    selectedCount = { "$it selected" },
    idle = "Idle",
    compressingWithPreset = { "Compressing ($it)…" },
    signalExcellent = "Strong",
    signalGood = "Good",
    signalFair = "Fair",
    signalWeak = "Weak",
    backgroundTransferNote = "Transfers continue in the background — you can switch apps or lock your screen. The camera disconnects automatically when done.",
    transferCompleteTitle = "Transfer complete",
    transferCompleteBody = { if (it == 1) "1 file saved to Gallery · Camera disconnected" else "$it files saved to Gallery · Camera disconnected" },
    transferCompleteSavedOnlyBody = { if (it == 1) "1 file saved to Gallery" else "$it files saved to Gallery" },
    idleDisconnectTitle = "Camera disconnected",
    idleDisconnectBody = "Disconnected after 5 min in the background to save battery.",
    disconnectAfterBgTransferTitle = "Disconnect after background transfer",
    disconnectAfterBgTransferSubtitle = "Automatically disconnect the camera when transfers finish while you are in another app or screen is locked",
    autoDisconnectIdleTitle = "Auto-disconnect after 5 min idle",
    autoDisconnectIdleSubtitle = "Disconnect automatically if you stay outside the app for 5 minutes without active transfers",
    startingLiveView = "Starting live view…",
    sdRemainingPhotos = { "$it photos left" },
    sdRemainingVideo = { "$it video left" },
    cameraOverheatingWarning = "Camera temperature high",
    sdCardFullWarning = { "Card $it full" },
    sdCardLockedWarning = { "Card $it write-locked" },
    slotModeRelay = "Relay",
    slotModeBackup = "Backup",
    slotModeSplit = "Split",
    cameraInfoTitle = "Camera info",
    cameraInfoSubtitle = "Model, storage, signal, lens & status",
    infoSectionIdentity = "Identity & Connection",
    infoSectionPowerStorage = "Power & Storage",
    infoSectionOptics = "Lens & Features",
    infoModel = "Model",
    infoWifiSsid = "Wi-Fi network",
    infoIpAddress = "IP address",
    infoBluetoothMac = "Bluetooth",
    infoSignal = "Signal",
    infoTemperature = "Temperature",
    infoTemperatureNormal = "Normal",
    infoLens = "Lens",
    infoSlotMode = "Card mode",
    infoDualSlots = "Dual SD slots",
    infoBluetoothConnected = "Bluetooth connected",
    infoLiveConnectedBadge = "Connected now · Live data",
    infoOfflineLastUpdated = { "Not connected · Last fetched $it" },
    infoOfflineNeverFetched = "Not connected · No data fetched yet",
    infoSelectCameraLabel = "Camera",
    connectBluetoothOnly = "Connect Bluetooth only (Shutter)",
    connectingBluetoothOnly = "Connecting Bluetooth…",
    connectingShort = "Connecting…",
    tapToFocusHint = "TAP TO FOCUS",
    demoTapToFocusHint = "DEMO · TAP TO FOCUS",
    styleLabel = "Style",
    peakingLabel = "Peak",
    peakingOff = "Off",
    peakingLow = "Low",
    peakingHigh = "High",
    focusNear = "Near",
    focusFar = "Far",
    queuedLabel = "Queued",
    pausedWithPercent = { "Paused · $it%" },
    savedOfTotal = { saved, total -> "$saved / $total saved" },
    protectedCountLabel = { "$it protected" },
    failedLabel = "Failed",
    wifiSsidLabel = "Camera Wi-Fi Name (SSID)",
    wifiPasswordLabel = "Password",
    wifiPasswordOptionalLabel = "Password (if shown on camera)",
    wifiSsidPlaceholder = "e.g. LUMIX-XXXXXX",
    directIpLabel = "Direct IP",
    activeTransfersNotification = { count, pct -> "$count active · $pct%" }
)

val SwedishStrings = AppStrings(
    home = HomeStrings(
        wifiDelay = "Tryck på Anslut om Android frågar",
        checkCamera = "Kontrollera kamerans skärm",
        stillConnecting = "Ansluter fortfarande…",
        waitingGallery = "Foton och videor visas när kameran är ansluten",
        waitingLive = "Direktvyn startar när kameran är ansluten",
        cachedConnecting = "Ansluter… Visar tidigare filer",
        extraClip = "Spara även det klippta videoklippet i full kvalitet",
        extraVideo = "Spara även hela originalvideon i full kvalitet",
        fullVideo = "Hela originalvideon",
        clipQuality = "Klipp i full kvalitet",
        openFile = "Öppna överförd fil",
        openFiles = "Öppna överförda filer",
        transferredFiles = "Överförda filer",
        openError = "Filen kunde inte öppnas. Kontrollera att den finns kvar och att en app kan visa den.",
        downloadSize = "Hämtas från kameran",
        shutterSetting = "Visa utlösaren på startsidan",
        shutterHint = "Ta bilder med kameran från mobilen. Utlösaren kan använda enbart Bluetooth. För att överföra filer behövs även Wi-Fi.",
        shutterBluetooth = "Utlösare via Bluetooth",
        encodeError = "Komprimeringen misslyckades. Filen på kameran är oförändrad.",
        rawNote = "RAW-filer överförs i full kvalitet.",
        customSize = "Egen storlek",
        limit = "Max MB per komprimerad fil",
        range = "Ange 1–999999 MB. Original och RAW-filer ändras inte.",
        folders = "Öppna exportmappar",
        originals = "Original och klippta videor",
        compressed = "Komprimerad",
        copies = "Komprimerade kopior",
        missing = "Mappen kunde inte öppnas. Kontrollera sökvägen i Filer efter exporten.",
        full = "Full kvalitet",
        trim = "Klippt",
        saving = "Överför till enheten…",
        tooLarge = "Storleksgränsen kunde inte nås. Välj större storlek eller kortare klipp.",
        publishError = "Kunde inte överföra till exportmappen",
        connect = "Anslut till kameran",
        photos = "Foton och videor",
        photosOnline = "Visa och spara foton och videor från kameran",
        photosOffline = "Anslut för att se och spara nya filer",
        totalSizeLabel = "Total storlek",
        previousDownloads = "Tidigare hämtningar",
        clearHistory = "Rensa allt",
        deleteHistoryItem = "Ta bort från historik",
        exportStorage = "Lagringsplats för export",
        exportStorageSubtitle = "Välj var exporterade foton och videor sparas",
        freeStorage = "Ledigt utrymme",
        notEnoughStorage = "Inte tillräckligt med ledigt utrymme för export",
        removedFromDevice = "Borttagen från enheten",
        powerOffCamera = "Stäng av kameran",
        powerOffConfirmMessage = "Använd bara detta när kamerans fysiska strömbrytare är OFF. Om brytaren är ON stannar kameran avstängd tills du slår om brytaren eller tar ut batteriet.",
        powerOffOnBgDisconnectTitle = "Stäng av kameran vid auto-frånkoppling",
        powerOffOnBgDisconnectSubtitle = "Stänger av kameran i stället för att bara koppla från Wi-Fi efter bakgrundsöverföring. Aktivera bara om kamerans brytare alltid är OFF.",
        disconnectAndPowerOff = "Koppla från & stäng av",
        disconnectDialogTitle = "Stäng av kameran?",
        disconnectDialogBody = "Stäng av kameran också för att spara batteri? Stäng bara av om strömbrytaren redan står på OFF.",
        disconnectOnly = "Bara koppla från",
        powerOffShort = "Stäng av",
        stillConnectedTitle = "Kameran fortfarande ansluten",
        stillConnectedBody = "Koppla från eller stäng av kameran (stäng bara av om brytaren redan står på OFF).",
        exportLogReport = "Exportera loggrapport",
        videoCompressFullDownloadNote = "Hela videon hämtas i originalstorlek från kameran först och komprimeras sedan på enheten.",
        connectingBgHint = "Du kan byta app — vi meddelar när kameran är ansluten.",
        bgConnectedTitle = "Ansluten",
        bgConnectedBody = "Tryck för att öppna foton och videor.",
        deleteExportedFilesTitle = "Ta bort exporterade filer",
        deleteExportedFilesSubtitle = "Ta bort alla foton och videor som exporterats till enheten",
        deleteExportedFilesConfirmBody = "Detta tar permanent bort alla foton och videor som exporterats av PanaFixed från enheten. Filer på kamerans SD-kort påverkas inte.",
        deleteExportedFilesButton = "Ta bort alla",
        deleteCompressedOnlyButton = "Bara komprimerade",
        phaseBleAuthenticating = "Autentiserar Bluetooth",
        phaseHintBleAuthenticating = "Utbyter parkopplingsuppgifter med kameran…",
        phaseWifiWaitingBeacon = "Väntar på kamerans Wi-Fi",
        phaseHintWifiWaitingBeacon = "Väntar på att kamerans Wi-Fi-nätverk ska starta…",
        shareFile = "Dela",
        connectionSlowWarning = "Det tar längre tid än vanligt — väntar lite till…",
        stopTrying = "Sluta försöka",
        downloadingCount = "Hämtar",
    ),
    mediaTitle = "Media",
    liveViewTitle = "Direktvy",
    settingsTitle = "Inställningar",
    transfersTitle = "Överföringar",
    connect = "Anslut",
    disconnect = "Koppla från",
    transfer = "Överför",
    liveView = "Direktvy",
    shutter = "Utlösare",
    offline = "Frånkopplad",
    ready = "Redo",
    recording = "Spelar in",
    mediaAndTransfer = "Media",
    remoteAndGps = "Inställningar",
    wifiSetup = "Wi-Fi",
    firstTimeSetup = "Kom igång-guide",
    demoMode = "Demoläge",
    connectToGh5 = "Anslut till kamera",
    wifiAutoExplainer = "Telefonens vanliga Wi-Fi och internet pausas medan du är ansluten till kameran, och kommer tillbaka automatiskt när du kopplar från.",
    joinCameraWifi = "Anslut till kamera",
    alreadyOnSameWifi = "Redan ansluten till kamerans Wi-Fi?",
    advanced = "Avancerat",
    close = "Stäng",
    cancel = "Avbryt",
    back = "Tillbaka",
    next = "Nästa",
    noCameraConnected = "Ingen kamera ansluten",
    goToHome = "Anslut",
    slotBoth = "Båda",
    slot1 = "Kort 1",
    slot2 = "Kort 2",
    filterAll = "Alla",
    filterPhotos = "Bilder",
    filterRaw = "RAW",
    filterVideo = "Video",
    selectAll = "Välj alla",
    selectNew = "Välj nya",
    clear = "Rensa",
    queue = "Kö",
    savedBadge = "På mobilen",
    newBadge = "Ny",
    alreadySavedOnDevice = "Överförd till mobilen · Originalet finns kvar på kameran",
    newMediaTitle = "Nya filer",
    newMediaReview = "Granska",
    notNow = "Senare",
    newMediaChecklistTitle = "Nya filer",
    clearAll = "Rensa",
    exportPreset = "Format",
    alsoDownloadOriginal = "Ladda även ner originalfil",
    downloadCount = { n -> "Ladda ner ($n)" },
    transferQueue = "Överföringar",
    clearSaved = "Rensa klara",
    noQueuedFiles = "Inga filer i kön",
    deleteTitle = { slot -> "Ta bort från $slot?" },
    deleteConfirmBody = { n -> if (n == 1) "1 fil tas bort från kamerans minneskort." else "$n filer tas bort från kamerans minneskort." },
    deleteButton = { n -> "Ta bort ($n)" },
    bluetoothShutter = "Bluetooth-utlösare",
    gpsAndClock = "GPS & klocka",
    syncNow = "Synka nu",
    appearance = "Utseende",
    themeDark = "Mörkt",
    themeLight = "Ljust",
    themeSystem = "System",
    language = "Språk",
    diagnostics = "Diagnostik",
    openLog = "Öppna logg",
    appName = "PanaFixed",
    addFirstCameraTitle = "Lägg till din första kamera",
    addFirstCameraDesc = "Anslut kameran en gång för att föra över bilder, titta på video och fjärrstyra kameran.",
    defaultCameraTitle = "LUMIX-kamera",
    savedCamerasTitle = "Kameror",
    addCamera = "Lägg till kamera",
    renameCamera = "Byt namn på kamera",
    cameraNickname = "Kameranamn (t.ex. Min GH5)",
    save = "Spara",
    noSavedCameras = "Inga sparade kameror ännu. Lägg till en för att ansluta med ett tryck nästa gång.",
    bulb = "Bulb",
    releaseBulb = "Avsluta Bulb",
    shot = "TA BILD",
    afBoxes = "AF-rutor",
    histogram = "Histogram",
    audio = "Ljud",
    manualFocus = "Manuell fokus",
    phaseBleScanning = "Söker via Bluetooth",
    phaseBleConnecting = "Ansluter via Bluetooth",
    phaseBleWaking = "Väcker kamera från viloläge",
    phaseBleDiscovering = "Läser Bluetooth-tjänster",
    phaseBleHandover = "Väcker kamerans Wi-Fi",
    phaseWifiFallback = "Byter till direkt Wi-Fi",
    phaseWifiConnecting = "Ansluter till kamerans Wi-Fi",
    phaseWifiWaitingIp = "Väntar på IP-adress",
    phaseSsdpDiscovering = "Letar efter kamera",
    phaseSessionAuth = "Loggar in",
    phaseSyncingState = "Läser kamerastatus",
    phaseHintBleScanning = "Söker efter kameran · 1–2 s",
    phaseHintBleConnecting = "Ansluter via Bluetooth · 1–2 s",
    phaseHintBleWaking = "Väcker kameran · 10–15 s",
    phaseHintBleDiscovering = "Läser Bluetooth-tjänster · 14–16 s",
    phaseHintBleHandover = "Startar kamerans Wi-Fi · 2–4 s",
    phaseHintWifiFallback = "Provar kamerans Wi-Fi · 7–12 s",
    phaseHintWifiConnecting = "Ansluter till kamerans Wi-Fi · oftast 7–12 s",
    phaseHintWifiWaitingIp = "Hämtar IP-adress · under 1 s",
    phaseHintSsdpDiscovering = "Söker efter kameran · 1–2 s",
    phaseHintSessionAuth = "Loggar in · cirka 1 s",
    phaseHintSyncingState = "Läser inställningar · cirka 1 s",
    connectionError = "Anslutningen misslyckades",
    tapToRetry = "Anslutningen misslyckades · Tryck för att försöka igen",
    wizardTitle = "Lägg till kamera",
    wizardStepOf = { step, total -> "Steg $step av $total" },
    wizardChooseTitle = "Hur vill du ansluta?",
    wizardBluetoothOption = "Bluetooth + automatiskt Wi-Fi (rekommenderas)",
    wizardBluetoothDesc = "Parkoppla en gång. Nästa gång trycker du bara på Anslut så väcker telefonen kameran.",
    wizardWifiOption = "Endast kamerans Wi-Fi",
    wizardWifiDesc = "Skriv in Wi-Fi-namnet och lösenordet som visas på kamerans skärm.",
    wizardCameraStepsTitle = "Gör så här på din LUMIX-kamera:",
    wizardBluetoothSteps = listOf(
        "Slå på kameran och tryck på MENU/SET.",
        "Öppna Inställningar (skiftnyckeln 🔧) och tryck på Bluetooth.",
        "Tryck på den översta raden Bluetooth och välj SET.",
        "Tryck på Parkoppling (Pairing).",
        "Kamerans namn (t.ex. LUMIX-XXXXXX) visas på skärmen – tryck på Nästa nedan."
    ),
    wizardWifiSteps = listOf(
        "Slå på kameran och tryck på MENU/SET.",
        "Öppna Inställningar (skiftnyckeln 🔧) och tryck på Wi-Fi.",
        "Tryck på Wi-Fi-funktion (Wi-Fi Function).",
        "Tryck på Ny anslutning (New Connection).",
        "Tryck på Fjärrfotografering och visning (Remote Shooting & View).",
        "Kamerans Wi-Fi-namn (t.ex. LUMIX-XXXXXX) visas – tryck på Nästa nedan."
    ),
    wizardConnectTitle = "Anslut telefonen",
    wizardReassurance = "Tryck på Anslut nedan. Ditt vanliga Wi-Fi och internet pausas medan du är ansluten till kameran. Om telefonen frågar om den får ansluta till kamerans Wi-Fi, tryck på Tillåt. När du kopplar från kommer ditt vanliga Wi-Fi tillbaka automatiskt.",
    wizardDone = "Anslut nu",
    wizardBlePairTitle = "Välj din kamera",
    wizardBleScanning = "Söker efter din LUMIX-kamera i närheten…",
    wizardBleTapToPair = "Tryck på din kamera nedan för att parkoppla och ansluta automatiskt.",
    wizardBlePermissionNeeded = "Tillåt Bluetooth så att appen kan hitta din kamera i närheten.",
    wizardBleGrantPermission = "Tillåt Bluetooth",
    wizardBleSwitchToWifi = "Ange Wi-Fi-namn manuellt i stället",
    wizardBlePairingBadge = "Redo för parkoppling",
    wizardBleDesktopHint = "Bluetooth-parkoppling finns bara på Android. Byt till Endast kamerans Wi-Fi för att ansluta på dator.",
    wizardConnectedTitle = "Kameran är ansluten!",
    wizardNameCameraLabel = "Kameranamn",
    wizardRemoteWakeupTitle = "Valfritt: Väck kameran när den är avstängd",
    wizardRemoteWakeupDesc = "Fjärrväckning (Remote Wakeup) låter appen slå på kameran automatiskt när du trycker på Anslut – även om kameran är avstängd. Gå till Inställningar (🔧) → Bluetooth → Fjärrväckning (Remote Wakeup) → PÅ (ON) på kameran. Obs: om du precis satt i batteriet måste du slå på kameran en gång (och stänga av den igen) innan Fjärrväckning (Remote Wakeup) från avstängt läge fungerar. Att väcka från avstängt läge är till för att visa och ladda ner bilder – slå på kamerans fysiska strömbrytare för Direktvy.",
    done = "Klar",
    statusViaBluetooth = "Bluetooth",
    statusViaCameraWifi = "kamerans Wi-Fi",
    statusViaSameWifi = "samma Wi-Fi",
    connectedTo = { "Ansluten till $it" },
    justNow = "nyss",
    minsAgo = { "$it min sedan" },
    hoursAgo = { "$it tim sedan" },
    daysAgo = { "$it d sedan" },
    lastSyncedLabel = { "Senast synkad: $it" },
    lastConnected = { "Senast ansluten $it" },
    never = "Aldrig",
    dismiss = "Stäng",
    shutterNotConnectedTitle = "Kameran är inte ansluten",
    shutterNotConnectedDesc = "Se till att kameran är påslagen med Bluetooth aktiverat, eller anslut till kamerans Wi-Fi först.",
    connectWifi = "Anslut via Wi-Fi",
    connectBluetooth = "Anslut via Bluetooth",
    talkingConnectingBle = "Ansluter via Bluetooth…",
    talkingSyncing = "Synkar tid och GPS med kameran…",
    talkingShutter = "Tar bild…",
    talkingDisconnecting = "Kopplar från kameran…",
    liveViewUnavailableTitle = "Direktvy inte tillgänglig",
    liveViewNotConnectedDesc = "Anslut till kamerans Wi-Fi först för att använda Direktvy.",
    liveViewPowerOffDesc = "Kameran väcktes från avstängt läge, vilket bara stöder Media. För Direktvy: koppla från, slå på kamerans fysiska strömbrytare (ON) och anslut igen.",
    loadingMedia = "Läser in media…",
    checkingNewMedia = "Söker efter nya filer…",
    foundNewFiles = { if (it == 1) "Hittade 1 ny fil" else "Hittade $it nya filer" },
    cachedMediaChecking = "Visar sparad lista · Kontrollerar kameran…",
    cachedMediaOffline = { "Sparad från $it · Anslut för att uppdatera" },
    cachedMediaOfflineNoTime = "Visar sparad lista · Anslut för att uppdatera",
    cameraPoweringDown = { "Kameran stängs av… (${it}s)" },
    cameraDisconnecting = { "Kopplar från… (${it}s)" },
    videoCompressionNote = "Videokomprimering finns inte på Android ännu – originalvideon sparas.",
    videoPreviewQualityNote = "Förhandsvisningen strömmas med lägre bild- och ljudkvalitet – nedladdad video har full kamerakvalitet.",
    holdToSelectHint = "Håll inne på en bild eller video för att markera flera",
    autoSelectNewTitle = "Markera nya filer automatiskt",
    autoSelectNewSubtitle = "Markera automatiskt nya bilder och videor när du öppnar Media",
    alreadySmallEnoughNote = "Redan liten fil — ingen komprimering behövs",
    selectNewCount = { count -> "Markera nya ($count)" },
    trimReset = "Återställ",
    trimSelectedDuration = { "$it markerat" },
    trimRangeLabel = { start, end -> "$start → $end" },
    selectedCount = { if (it == 1) "1 markerad" else "$it markerade" },
    idle = "Väntar",
    compressingWithPreset = { "Komprimerar ($it)…" },
    signalExcellent = "Stark",
    signalGood = "Bra",
    signalFair = "Okej",
    signalWeak = "Svag",
    backgroundTransferNote = "Överföringar fortsätter i bakgrunden — du kan byta app eller låsa skärmen. Kameran kopplas från automatiskt när det är klart.",
    transferCompleteTitle = "Överföring klar",
    transferCompleteBody = { if (it == 1) "1 fil överförd till mobilen · Kameran kopplades från" else "$it filer överförda till mobilen · Kameran kopplades från" },
    transferCompleteSavedOnlyBody = { if (it == 1) "1 fil överförd till mobilen" else "$it filer överförda till mobilen" },
    idleDisconnectTitle = "Kameran kopplades från",
    idleDisconnectBody = "Frånkopplad efter 5 min i bakgrunden för att spara batteri.",
    disconnectAfterBgTransferTitle = "Koppla från efter bakgrundsöverföring",
    disconnectAfterBgTransferSubtitle = "Koppla från kameran automatiskt när överföringar blir klara i bakgrunden eller med låst skärm",
    autoDisconnectIdleTitle = "Koppla från efter 5 min inaktivitet",
    autoDisconnectIdleSubtitle = "Koppla från automatiskt om du är utanför appen i 5 minuter utan aktiva överföringar",
    startingLiveView = "Startar direktvisning…",
    sdRemainingPhotos = { "$it bilder kvar" },
    sdRemainingVideo = { "$it video kvar" },
    cameraOverheatingWarning = "Hög kameratemperatur",
    sdCardFullWarning = { "Kort $it fullt" },
    sdCardLockedWarning = { "Kort $it skrivskyddat" },
    slotModeRelay = "Relä",
    slotModeBackup = "Dubbel lagring",
    slotModeSplit = "Uppdelad",
    cameraInfoTitle = "Kamerainfo",
    cameraInfoSubtitle = "Modell, lagring, signal, objektiv och status",
    infoSectionIdentity = "Identitet & anslutning",
    infoSectionPowerStorage = "Batteri & lagring",
    infoSectionOptics = "Objektiv & funktioner",
    infoModel = "Modell",
    infoWifiSsid = "Wi-Fi-nätverk",
    infoIpAddress = "IP-adress",
    infoBluetoothMac = "Bluetooth",
    infoSignal = "Signal",
    infoTemperature = "Temperatur",
    infoTemperatureNormal = "Normal",
    infoLens = "Objektiv",
    infoSlotMode = "Kortläge",
    infoDualSlots = "Dubbla SD-kortplatser",
    infoBluetoothConnected = "Bluetooth ansluten",
    infoLiveConnectedBadge = "Ansluten just nu · Live-data",
    infoOfflineLastUpdated = { "Inte ansluten · Senast hämtad $it" },
    infoOfflineNeverFetched = "Inte ansluten · Ingen data hämtad ännu",
    infoSelectCameraLabel = "Kamera",
    connectBluetoothOnly = "Anslut bara via Bluetooth (Utlösare)",
    connectingBluetoothOnly = "Ansluter Bluetooth…",
    connectingShort = "Ansluter…",
    tapToFocusHint = "TRYCK FÖR FOKUS",
    demoTapToFocusHint = "DEMO · TRYCK FÖR FOKUS",
    styleLabel = "Stil",
    peakingLabel = "Peaking",
    peakingOff = "Av",
    peakingLow = "Låg",
    peakingHigh = "Hög",
    focusNear = "Nära",
    focusFar = "Bort",
    queuedLabel = "I kö",
    pausedWithPercent = { "Pausad · $it%" },
    savedOfTotal = { saved, total -> "$saved / $total överförda" },
    protectedCountLabel = { "$it skyddade" },
    failedLabel = "Misslyckades",
    wifiSsidLabel = "Kamerans Wi-Fi-namn (SSID)",
    wifiPasswordLabel = "Lösenord",
    wifiPasswordOptionalLabel = "Lösenord (om det visas på kameran)",
    wifiSsidPlaceholder = "t.ex. LUMIX-XXXXXX",
    directIpLabel = "Direkt IP-adress",
    activeTransfersNotification = { count, pct -> "$count aktiva · $pct%" }
)

fun SdSlot.localizedLabel(s: AppStrings): String = when (this) {
    SdSlot.BOTH -> s.slotBoth
    SdSlot.SLOT_1 -> s.slot1
    SdSlot.SLOT_2 -> s.slot2
}

fun formatRelativeTime(epochMs: Long, s: AppStrings): String {
    val diffMin = ((currentEpochMillis() - epochMs).coerceAtLeast(0L)) / 60_000L
    return when {
        diffMin < 1L -> s.justNow
        diffMin < 60L -> s.minsAgo(diffMin)
        diffMin < 1_440L -> s.hoursAgo(diffMin / 60L)
        else -> s.daysAgo(diffMin / 1_440L)
    }
}

fun localizeErrorMessage(raw: String, s: AppStrings): String {
    val isSwedish = s !== EnglishStrings
    fun msg(en: String, sv: String): String = if (isSwedish) sv else en

    return when {
        // Bluetooth GATT & BLE errors
        raw.contains("GATT 147", ignoreCase = true) ||
            raw.contains("GATT status 147", ignoreCase = true) ||
            raw.contains("Bluetooth connection timed out", ignoreCase = true) -> msg(
            en = "The phone waited too long for your camera over Bluetooth, so the connection timed out. Make sure the camera is turned on, awake (not in sleep mode), and right next to your phone, then try again.",
            sv = "Telefonen väntade för länge på kameran via Bluetooth och anslutningen avbröts. Kontrollera att kameran är påslagen, vaken (inte i viloläge) och alldeles intill telefonen, och försök sedan igen."
        )
        raw.contains("GATT 133", ignoreCase = true) ||
            raw.contains("GATT status 133", ignoreCase = true) -> msg(
            en = "The Bluetooth connection to your camera hit a temporary snag. Turn Bluetooth off and back on in your phone's settings, or open Bluetooth Pairing on the camera again, then retry.",
            sv = "Bluetooth-anslutningen till kameran råkade ut för ett tillfälligt fel. Stäng av och slå på Bluetooth i telefonens inställningar, eller öppna Bluetooth-parkoppling på kameran igen och försök på nytt."
        )
        raw.contains("closed the Bluetooth connection", ignoreCase = true) ||
            raw.contains("GATT status 8", ignoreCase = true) ||
            raw.contains("GATT status 19", ignoreCase = true) ||
            raw.contains("GATT status 22", ignoreCase = true) -> msg(
            en = "Your camera closed the Bluetooth connection—it may have gone to sleep or left pairing mode. Wake the camera, open Bluetooth Pairing in the camera menu if needed, and try again.",
            sv = "Kameran stängde Bluetooth-anslutningen – den kan ha gått i viloläge eller lämnat parkopplingsläget. Väck kameran, öppna Bluetooth-parkoppling i kameramenyn vid behov och försök igen."
        )
        raw.contains("Bluetooth connection dropped while waking camera", ignoreCase = true) -> msg(
            en = "Bluetooth dropped while waking the camera from sleep. Tap Try Again now that the camera is awake.",
            sv = "Bluetooth bröts medan kameran väcktes ur viloläge. Tryck på Försök igen nu när kameran är vaken."
        )
        raw.contains("Could not reach camera over Bluetooth", ignoreCase = true) -> msg(
            en = "Could not reach the camera over Bluetooth. Make sure Bluetooth / Remote Wakeup is enabled on the camera, or turn the camera's Wi-Fi on manually.",
            sv = "Kunde inte nå kameran via Bluetooth. Kontrollera att Bluetooth / Fjärrväckning (Remote Wakeup) är aktiverat på kameran, eller slå på kamerans Wi-Fi manuellt."
        )
        raw.contains("Bluetooth wake did not respond", ignoreCase = true) -> msg(
            en = "Your camera's Wi-Fi wasn't found and the camera didn't wake up over Bluetooth. Turn the camera on with its power switch, or turn on Remote Wakeup in the camera's Bluetooth settings. If you just inserted the battery, turn the camera ON once first so Bluetooth standby activates.",
            sv = "Kamerans Wi-Fi hittades inte och kameran vaknade inte via Bluetooth. Slå på kameran med strömbrytaren, eller aktivera Fjärrväckning (Remote Wakeup) i kamerans Bluetooth-inställningar. Om du precis satt i batteriet, slå på kameran en gång först så att Bluetooth-viloläget aktiveras."
        )
        raw.contains("Camera not found over Bluetooth", ignoreCase = true) ||
            raw.contains("Could not find or connect to camera over Bluetooth", ignoreCase = true) ||
            raw.contains("No matching Lumix advertisement", ignoreCase = true) -> msg(
            en = "Your phone couldn't find the camera nearby over Bluetooth. Make sure the camera is turned on, awake, has Bluetooth enabled, and is right next to your phone, then try again. If you just inserted the battery, turn the camera ON once first so Bluetooth standby activates.",
            sv = "Telefonen hittade inte kameran i närheten via Bluetooth. Kontrollera att kameran är påslagen, vaken, har Bluetooth aktiverat och ligger alldeles intill telefonen, och försök sedan igen. Om du precis satt i batteriet, slå på kameran en gång först så att Bluetooth-viloläget aktiveras."
        )
        raw.contains("Bluetooth permission", ignoreCase = true) -> msg(
            en = "The app doesn't have permission to use Bluetooth yet. Open your phone's Settings > Apps > PanaFixed > Permissions and allow Nearby Devices (or Bluetooth), then try again.",
            sv = "Appen har inte tillåtelse att använda Bluetooth ännu. Öppna telefonens Inställningar > Appar > PanaFixed > Behörigheter och tillåt Enheter i närheten (eller Bluetooth), och försök sedan igen."
        )
        raw.contains("Bluetooth is unavailable", ignoreCase = true) ||
            raw.contains("Bluetooth LE scanner unavailable", ignoreCase = true) ||
            raw.contains("Bluetooth is only supported", ignoreCase = true) ||
            raw.contains("Bluetooth pairing is not available", ignoreCase = true) ||
            raw.contains("Bluetooth shutter is only supported", ignoreCase = true) -> msg(
            en = "Bluetooth isn't turned on or isn't available on this device right now. Turn Bluetooth on in your phone's Settings or quick settings, then try again.",
            sv = "Bluetooth är inte påslaget eller är inte tillgängligt på den här enheten just nu. Slå på Bluetooth i telefonens Inställningar eller snabbinställningar och försök igen."
        )
        raw.contains("Could not connect over Bluetooth", ignoreCase = true) ||
            raw.contains("Failed to open Bluetooth connection", ignoreCase = true) ||
            raw.contains("Android failed to open Bluetooth GATT connection", ignoreCase = true) ||
            raw.contains("BLE scan failed", ignoreCase = true) ||
            raw.contains("Camera Bluetooth control service not found", ignoreCase = true) ||
            raw.contains("Camera Bluetooth Wi-Fi handover service not found", ignoreCase = true) -> msg(
            en = "Your phone couldn't start a Bluetooth connection with the camera. Make sure the camera is awake and nearby, or turn Bluetooth off and back on in your phone's settings, then try again.",
            sv = "Telefonen kunde inte ansluta till kameran via Bluetooth. Kontrollera att kameran är vaken och i närheten, eller stäng av och slå på Bluetooth i telefonens inställningar och försök igen."
        )
        raw.contains("Bluetooth Remote Shutter service not available", ignoreCase = true) ||
            raw.contains("Bluetooth Remote Shutter characteristic not found", ignoreCase = true) -> msg(
            en = "This camera doesn't support Bluetooth remote shutter, or it isn't paired for remote control yet. Try pairing the camera again or connect over Wi-Fi instead.",
            sv = "Den här kameran stöder inte Bluetooth-fjärrutlösare, eller så är den inte parkopplad för fjärrstyrning ännu. Försök parkoppla kameran igen eller anslut via Wi-Fi i stället."
        )
        raw.contains("Bluetooth shutter failed", ignoreCase = true) -> msg(
            en = "The camera didn't take the photo over Bluetooth—it may still be focusing or the connection dropped. Make sure the camera is awake and ready to shoot, then try again.",
            sv = "Kameran tog inte bilden via Bluetooth – den kanske fortfarande fokuserar eller så bröts anslutningen. Kontrollera att kameran är vaken och redo att fotografera och försök igen."
        )
        raw.contains("Bluetooth pairing failed", ignoreCase = true) -> msg(
            en = "Pairing your phone with the camera over Bluetooth didn't finish. Open Bluetooth > Pairing on your camera so it is waiting to pair, keep it close to your phone, and try again.",
            sv = "Parkopplingen mellan telefonen och kameran via Bluetooth slutfördes inte. Öppna Bluetooth > Parkoppling på kameran så att den väntar på parkoppling, håll den nära telefonen och försök igen."
        )
        raw.startsWith("Bluetooth error (code ") || raw.contains("GATT status", ignoreCase = true) -> msg(
            en = "Something went wrong with the Bluetooth connection to your camera. Make sure the camera is awake and nearby, or turn Bluetooth off and on again on your phone, then try again.",
            sv = "Något gick fel med Bluetooth-anslutningen till kameran. Kontrollera att kameran är vaken och i närheten, eller stäng av och slå på Bluetooth på telefonen och försök igen."
        )

        // Wi-Fi errors
        raw.contains("Camera Wi-Fi timed out", ignoreCase = true) -> msg(
            en = "Your phone took too long to join the camera's Wi-Fi network. Make sure the camera's Wi-Fi is turned on and your phone is close to the camera, then try connecting again.",
            sv = "Det tog för lång tid för telefonen att ansluta till kamerans Wi-Fi. Kontrollera att kamerans Wi-Fi är påslaget och att telefonen är nära kameran, och försök ansluta igen."
        )
        raw.contains("Camera Wi-Fi unavailable or cancelled", ignoreCase = true) ||
            raw.contains("Wi-Fi join failed or cancelled", ignoreCase = true) -> msg(
            en = "Your phone couldn't connect to the camera's Wi-Fi, or the connection prompt was cancelled. When your phone asks to join the camera's network, tap Connect and keep the camera turned on.",
            sv = "Telefonen kunde inte ansluta till kamerans Wi-Fi, eller så avbröts anslutningen. När telefonen frågar om du vill ansluta till kamerans nätverk trycker du på Anslut och ser till att kameran är påslagen."
        )
        raw.contains("Camera Wi-Fi lost", ignoreCase = true) -> msg(
            en = "The Wi-Fi connection to your camera dropped—the camera may have gone to sleep or moved too far away. Wake the camera, keep it close to your phone, and tap Reconnect.",
            sv = "Wi-Fi-anslutningen till kameran bröts – kameran kan ha gått i viloläge eller kommit för långt bort. Väck kameran, håll den nära telefonen och tryck på Anslut igen."
        )
        raw.contains("Cannot bind to camera Wi-Fi", ignoreCase = true) -> msg(
            en = "Your phone joined the camera's Wi-Fi, but couldn't send data through it—a VPN or mobile data setting may be getting in the way. Turn off any VPN and try connecting again.",
            sv = "Telefonen anslöt till kamerans Wi-Fi men kunde inte skicka data via det – ett VPN eller en mobildatainställning kan störa. Stäng av eventuellt VPN och försök ansluta igen."
        )
        raw.startsWith("Camera Wi-Fi join failed:") -> {
            val inner = raw.removePrefix("Camera Wi-Fi join failed:").trim()
            val localizedInner = localizeErrorMessage(inner, s)
            if (localizedInner != inner) {
                localizedInner
            } else {
                msg(
                    en = "Your phone couldn't join the camera's Wi-Fi ($inner). Make sure Wi-Fi is turned on in the camera menu and your phone is close to the camera, then try again.",
                    sv = "Telefonen kunde inte ansluta till kamerans Wi-Fi ($inner). Kontrollera att Wi-Fi är påslaget i kameramenyn och att telefonen är nära kameran, och försök sedan igen."
                )
            }
        }
        raw.contains("Camera joined home Wi-Fi but could not be discovered", ignoreCase = true) -> msg(
            en = "The camera joined your Wi-Fi network, but the app couldn't find its address. Make sure both devices are on the same network and try again.",
            sv = "Kameran anslöt till ditt Wi-Fi-nätverk, men appen hittade inte dess adress. Kontrollera att båda enheterna är på samma nätverk och försök igen."
        )
        raw.contains("No active Wi-Fi network for STA mode", ignoreCase = true) -> msg(
            en = "No active Wi-Fi network is available on your phone. Connect to Wi-Fi and try again.",
            sv = "Inget aktivt Wi-Fi-nätverk hittades på telefonen. Anslut till Wi-Fi och försök igen."
        )
        raw.contains("Could not join camera Wi-Fi", ignoreCase = true) -> msg(
            en = "Your phone couldn't join the camera's Wi-Fi network. Check that the camera's Wi-Fi is on, the password is correct, and your phone is close to the camera, then try again.",
            sv = "Telefonen kunde inte ansluta till kamerans Wi-Fi-nätverk. Kontrollera att kamerans Wi-Fi är på, att lösenordet stämmer och att telefonen är nära kameran, och försök sedan igen."
        )

        // Camera CGI & app errors
        raw.contains("No Lumix camera found", ignoreCase = true) -> msg(
            en = "No LUMIX camera answered on the Wi-Fi network. Make sure your camera is turned on with Wi-Fi active, and check that your phone is connected to the camera's Wi-Fi (not your home Wi-Fi).",
            sv = "Ingen LUMIX-kamera svarade på Wi-Fi-nätverket. Kontrollera att kameran är påslagen med Wi-Fi aktiverat och att telefonen är ansluten till kamerans Wi-Fi (inte ditt hemma-Wi-Fi)."
        )
        raw.contains("err_critical", ignoreCase = true) -> msg(
            en = "The camera rejected the command (err_critical). Wait a moment and try again — if it keeps happening, turn the camera off and back on.",
            sv = "Kameran avvisade kommandot (err_critical). Vänta ett ögonblick och försök igen – om det fortsätter, starta om kameran."
        )
        raw.contains("err_busy", ignoreCase = true) ||
            raw.contains("Camera busy", ignoreCase = true) -> msg(
            en = "The camera is busy right now—it may still be saving a photo, recording video, or focusing. Wait a few seconds for it to finish, then try again.",
            sv = "Kameran är upptagen just nu – den håller kanske på att spara en bild, spela in video eller fokusera. Vänta några sekunder tills den är klar och försök igen."
        )
        raw.contains("err_reject", ignoreCase = true) -> msg(
            en = "The camera couldn't do that in its current mode (for example, while a menu is open or during playback). Close any open menu on the camera or switch back to shooting mode, then try again.",
            sv = "Kameran kunde inte utföra åtgärden i sitt nuvarande läge (till exempel medan en meny är öppen eller under uppspelning). Stäng eventuella menyer på kameran eller byt tillbaka till fotograferingsläge och försök igen."
        )
        raw.contains("err_user_refused", ignoreCase = true) ||
            raw.contains("Access refused on camera", ignoreCase = true) -> msg(
            en = "The connection was declined on the camera's screen. Try connecting again and tap Yes or Allow on your camera when it asks.",
            sv = "Anslutningen nekades på kamerans skärm. Försök ansluta igen och välj Ja eller Tillåt på kameran när frågan visas."
        )
        raw.contains("err_others_requesting", ignoreCase = true) ||
            raw.contains("Another device is requesting access", ignoreCase = true) -> msg(
            en = "Another phone or tablet is trying to connect to the camera at the same time. Disconnect any other device from the camera's Wi-Fi and try again.",
            sv = "En annan telefon eller surfplatta försöker ansluta till kameran samtidigt. Koppla från den andra enheten från kamerans Wi-Fi och försök igen."
        )
        raw.contains("err_unsuitable_app", ignoreCase = true) -> msg(
            en = "This camera expects the official LUMIX Sync app for this Wi-Fi mode. You can use LUMIX Sync, or check if your camera has a standard Wi-Fi or PC connection mode in its menu.",
            sv = "Den här kameran kräver appen LUMIX Sync för det här Wi-Fi-läget. Du kan använda LUMIX Sync, eller kontrollera om kameran har ett vanligt Wi-Fi- eller datoranslutningsläge i sin meny."
        )
        raw.contains("err_noremain", ignoreCase = true) -> msg(
            en = "Your camera's memory card is full, so it can't save any more photos or videos. Free up space on the SD card or insert another card, then try again.",
            sv = "Kamerans minneskort är fullt så det går inte att spara fler bilder eller videor. Frigör utrymme på SD-kortet eller sätt i ett annat kort och försök igen."
        )
        raw.contains("err_sdcard_write_protected", ignoreCase = true) -> msg(
            en = "Your camera's memory card is locked (write-protected). Take the SD card out, slide the tiny lock switch on the side to the unlocked position, put it back in, and try again.",
            sv = "Kamerans minneskort är låst (skrivskyddat). Ta ut SD-kortet, skjut den lilla låsspärren på sidan till upplåst läge, sätt tillbaka kortet och försök igen."
        )
        raw.contains("wifi_reset", ignoreCase = true) ||
            raw.contains("Camera restarted Wi-Fi", ignoreCase = true) -> msg(
            en = "The camera restarted its Wi-Fi connection, so your phone was disconnected. Tap Reconnect to link up with your camera again.",
            sv = "Kameran startade om sin Wi-Fi-anslutning så att telefonen kopplades från. Tryck på Anslut igen för att koppla upp dig mot kameran på nytt."
        )
        raw.startsWith("Live view failed:") ||
            raw.contains("Live view failed", ignoreCase = true) -> msg(
            en = "The live camera picture couldn't start or stopped updating. If the camera was woken from OFF (Remote Wakeup), Live View requires turning the physical power switch ON. Otherwise, make sure the camera is in shooting mode (not playback or a menu) and still connected to Wi-Fi, then try again.",
            sv = "Direktvyn från kameran kunde inte starta eller slutade uppdateras. Om kameran väcktes från avstängt läge via Fjärrväckning (Remote Wakeup) kräver Direktvy att du slår på kamerans fysiska strömbrytare. Kontrollera annars att kameran är i fotograferingsläge (inte uppspelning eller i en meny) och fortfarande ansluten till Wi-Fi, och försök sedan igen."
        )
        raw.contains("Time & GPS sync failed", ignoreCase = true) -> msg(
            en = "Couldn't send your phone's time and location to the camera. Make sure Bluetooth and Location are turned on, the camera is awake and nearby, and try again.",
            sv = "Det gick inte att skicka telefonens tid och plats till kameran. Kontrollera att Bluetooth och Plats (GPS) är påslagna, att kameran är vaken och i närheten, och försök sedan igen."
        )
        raw.contains("Camera disconnected", ignoreCase = true) -> msg(
            en = "The connection to your camera was lost. Make sure the camera is still turned on and nearby, then tap Reconnect.",
            sv = "Anslutningen till kameran bröts. Kontrollera att kameran fortfarande är påslagen och i närheten och tryck sedan på Anslut igen."
        )
        raw.contains("Unexpected camera reply", ignoreCase = true) ||
            raw.contains("Invalid camera response", ignoreCase = true) -> msg(
            en = "The camera sent a reply the app didn't understand. Wait a moment and try again—if it keeps happening, restart the camera.",
            sv = "Kameran skickade ett svar som appen inte förstod. Vänta ett ögonblick och försök igen – om det fortsätter kan du starta om kameran."
        )
        raw.contains("Camera content is still loading", ignoreCase = true) -> msg(
            en = "The camera is still preparing its photos and videos. Wait a few seconds and try again.",
            sv = "Kameran håller fortfarande på att läsa in sina bilder och videor. Vänta några sekunder och försök igen."
        )
        raw.startsWith("Camera returned ") -> msg(
            en = "The camera reported an error (${raw.removePrefix("Camera returned ").trim()}). Make sure the camera is in shooting mode and not in a menu, then try again.",
            sv = "Kameran rapporterade ett fel (${raw.removePrefix("Camera returned ").trim()}). Kontrollera att kameran är i fotograferingsläge och inte i en meny, och försök sedan igen."
        )
        raw.contains("Media operation failed", ignoreCase = true) -> msg(
            en = "Couldn't finish that photo or video action. Check that the camera is still connected and its memory card isn't locked or full, then try again.",
            sv = "Det gick inte att slutföra åtgärden för bilden eller videon. Kontrollera att kameran fortfarande är ansluten och att minneskortet inte är låst eller fullt, och försök sedan igen."
        )
        raw.contains("Video playback failed", ignoreCase = true) ||
            raw.contains("Failed to bind video playback UDP socket", ignoreCase = true) ||
            raw.contains("No active video item", ignoreCase = true) ||
            raw.contains("No active video playback port", ignoreCase = true) -> msg(
            en = "Video playback couldn't start or was interrupted. Wait a moment and tap the video again.",
            sv = "Videouppspelningen kunde inte startas eller avbröts. Vänta ett ögonblick och tryck på videon igen."
        )
        raw.contains("No live view port available", ignoreCase = true) -> msg(
            en = "Couldn't open a local port for Live View. Close and reopen Live View and try again.",
            sv = "Kunde inte öppna en lokal port för Direktvy. Stäng och öppna Direktvy igen och försök på nytt."
        )
        raw.contains("Timed out waiting for", ignoreCase = true) -> msg(
            en = "The camera took too long to respond. Make sure the camera is awake and nearby, then try again.",
            sv = "Kameran tog för lång tid på sig att svara. Kontrollera att kameran är vaken och i närheten och försök sedan igen."
        )
        raw.startsWith("Connect failed:") -> {
            val inner = raw.removePrefix("Connect failed:").trim()
            val localizedInner = localizeErrorMessage(inner, s)
            if (localizedInner != inner) {
                localizedInner
            } else {
                msg(
                    en = "Could not connect to the camera ($inner). Make sure it is turned on and nearby, then try again.",
                    sv = "Kunde inte ansluta till kameran ($inner). Kontrollera att kameran är påslagen och i närheten och försök igen."
                )
            }
        }
        raw.contains("Command failed", ignoreCase = true) -> msg(
            en = "The camera didn't respond to that command. Make sure the camera is still connected and not in a menu, then try again.",
            sv = "Kameran svarade inte på kommandot. Kontrollera att kameran fortfarande är ansluten och inte är inne i en meny, och försök sedan igen."
        )
        else -> raw
    }
}

val LocalStrings = staticCompositionLocalOf { EnglishStrings }

@Composable
fun ProvideAppStrings(
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    val resolved = when (language) {
        AppLanguage.EN -> EnglishStrings
        AppLanguage.SV -> SwedishStrings
        AppLanguage.SYSTEM -> if (systemLanguageCode().startsWith("sv")) SwedishStrings else EnglishStrings
    }
    CompositionLocalProvider(LocalStrings provides resolved, content = content)
}
