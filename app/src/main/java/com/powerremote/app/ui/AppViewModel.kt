package com.powerremote.app.ui

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.powerremote.app.BuildConfig
import com.powerremote.app.data.AcPresetStore
import com.powerremote.app.data.AppTheme
import com.powerremote.app.data.AppRepository
import com.powerremote.app.data.AppState
import com.powerremote.app.data.ButtonKind
import com.powerremote.app.data.DeviceCategory
import com.powerremote.app.data.DiscoveredTv
import com.powerremote.app.data.IrBackupCodec
import com.powerremote.app.data.IrButton
import com.powerremote.app.data.IrPreset
import com.powerremote.app.data.IrRemote
import com.powerremote.app.data.IrSignal
import com.powerremote.app.data.guidedIrSourceKey
import com.powerremote.app.data.guidedTestButton
import com.powerremote.app.data.mergeIrRemotes
import com.powerremote.app.data.TvDevice
import com.powerremote.app.bt.BluetoothAccess
import com.powerremote.app.bt.BluetoothHidRemote
import com.powerremote.app.bt.BluetoothMouseButton
import com.powerremote.app.bt.BluetoothRemoteKey
import com.powerremote.app.bt.BluetoothRemoteStage
import com.powerremote.app.bt.BluetoothRemoteState
import com.powerremote.app.ir.BridgeInfo
import com.powerremote.app.ir.IrBridgeClient
import com.powerremote.app.ir.IrBridgeException
import com.powerremote.app.ir.IrPresets
import com.powerremote.app.ir.IrTransmitter
import com.powerremote.app.ir.RawIrParser
import com.powerremote.app.ir.TransmitOutcome
import com.powerremote.app.nfc.NfcAccess
import com.powerremote.app.tv.AndroidTvClient
import com.powerremote.app.tv.InvalidPairingCodeException
import com.powerremote.app.tv.TvConnectionStatus
import com.powerremote.app.tv.TvDiscovery
import com.powerremote.app.tv.TvPairingSession
import com.powerremote.app.tv.TvProtocolException
import com.powerremote.app.tv.TvReconnectPolicy
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    data object Tvs : Screen
    data object IrRemotes : Screen
    data object GuidedIrSetup : Screen
    data object Learn : Screen
    data object Bluetooth : Screen
    data object BluetoothAnalyzer : Screen
    data object Nfc : Screen
    data object Settings : Screen
    data class TvRemote(val tvId: String) : Screen
    data class IrRemoteDetail(val remoteId: String) : Screen
}

enum class Tab { HOME, WIFI, IR, BLUETOOTH, NFC }

/** Hardware groups stay in the menu; missing hardware disables the tab instead of removing it. */
fun Tab.isAvailable(ui: UiState): Boolean = when (this) {
    Tab.IR -> ui.irAvailable
    Tab.NFC -> ui.nfcHardwareAvailable
    Tab.HOME, Tab.WIFI, Tab.BLUETOOTH -> true
}

data class NavState(
    val stack: List<Screen> = listOf(Screen.Home),
) {
    val current: Screen get() = stack.last()
    val selectedTab: Tab
        get() = when (current) {
            Screen.Home -> Tab.HOME
            Screen.Tvs, is Screen.TvRemote -> Tab.WIFI
            Screen.IrRemotes, is Screen.IrRemoteDetail, Screen.GuidedIrSetup, Screen.Learn -> Tab.IR
            Screen.Bluetooth, Screen.BluetoothAnalyzer -> Tab.BLUETOOTH
            Screen.Nfc -> Tab.NFC
            Screen.Settings -> Tab.HOME
        }
}

data class TvSessionUi(
    val tvId: String? = null,
    val status: TvConnectionStatus = TvConnectionStatus.DISCONNECTED,
    val vendor: String = "",
    val model: String = "",
    val isOn: Boolean? = null,
    val volumeLevel: Int? = null,
    val volumeMax: Int? = null,
    val muted: Boolean? = null,
    val error: String? = null,
)

enum class PairingStage { CONNECTING, AWAITING_CODE, SUBMITTING, ERROR }

data class PairingUi(
    val host: String,
    val tvName: String,
    val stage: PairingStage,
    val codeError: String? = null,
    val error: String? = null,
)

data class DiscoveryUi(
    val scanning: Boolean = false,
    val scanned: Boolean = false,
    val results: List<DiscoveredTv> = emptyList(),
    val error: String? = null,
)

sealed interface BridgeUi {
    data object NotConfigured : BridgeUi
    data object Checking : BridgeUi
    data class Online(val info: BridgeInfo) : BridgeUi
    data class Offline(val message: String) : BridgeUi
}

sealed interface LearnUi {
    data object Idle : LearnUi
    data object Listening : LearnUi
    data class Captured(val signal: IrSignal, val source: String) : LearnUi
    data class Error(val message: String) : LearnUi
}

data class TransmissionUi(
    val id: Long,
    val label: String,
    val signal: IrSignal,
    val outcome: TransmitOutcome,
    val remoteId: String? = null,
    val buttonId: String? = null,
    val sourceKey: String? = null,
)

data class UiMessage(val id: Long, val text: String)

data class UiState(
    val app: AppState = AppState(),
    val presets: List<IrPreset> = emptyList(),
    val nav: NavState = NavState(),
    val tvSession: TvSessionUi = TvSessionUi(),
    val pairing: PairingUi? = null,
    val discovery: DiscoveryUi = DiscoveryUi(),
    val bridge: BridgeUi = BridgeUi.NotConfigured,
    val learn: LearnUi = LearnUi.Idle,
    val transmission: TransmissionUi? = null,
    val message: UiMessage? = null,
    val localNetworkRequired: Boolean = false,
    val localNetworkGranted: Boolean = true,
    val emitterAvailable: Boolean = false,
    val bluetooth: BluetoothRemoteState = BluetoothRemoteState(),
    val nfcHardwareAvailable: Boolean = false,
) {
    /** Enable the IR group and shortcuts only when this phone can actually send IR. */
    val irAvailable: Boolean
        get() = emitterAvailable || app.bridgeUrl.isNotBlank()
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppRepository(application)
    private val discovery = TvDiscovery(application)
    private val bridgeClient = IrBridgeClient()
    private val transmitter = IrTransmitter(application, bridgeClient)
    private val acPresetStore = AcPresetStore(application)
    private val bluetoothRemote = BluetoothHidRemote(application)

    private val localNetworkRequired = Build.VERSION.SDK_INT >= 37
    private val _ui = MutableStateFlow(
        UiState(
            app = repository.state.value,
            presets = IrPresets.tvPresets(),
            localNetworkRequired = localNetworkRequired,
            localNetworkGranted = !localNetworkRequired,
            emitterAvailable = transmitter.hasEmitter,
            nfcHardwareAvailable = NfcAccess.hasHardware(application),
        ),
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var activeClient: AndroidTvClient? = null
    private var activeClientJob: Job? = null
    private var tvRetryJob: Job? = null
    private var tvRetryAttempts = 0
    private var pairingSession: TvPairingSession? = null
    private var pairingJob: Job? = null
    private var discoveryJob: Job? = null
    private var bridgeJob: Job? = null
    private var learnJob: Job? = null
    private var messageCounter = 0L
    private var transmissionCounter = 0L

    init {
        viewModelScope.launch {
            val acPresets = acPresetStore.load()
            _ui.update { state ->
                state.copy(presets = IrPresets.tvPresets() + acPresets)
            }
        }
        val savedBridge = repository.state.value.bridgeUrl
        if (savedBridge.isNotBlank()) {
            checkBridge(savedBridge)
        }
        viewModelScope.launch {
            bluetoothRemote.state.collect { state ->
                _ui.update { it.copy(bluetooth = state) }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Persistence helpers
    // ---------------------------------------------------------------------

    private fun updateApp(transform: (AppState) -> AppState) {
        repository.update(transform)
        val latest = repository.state.value
        _ui.update { it.copy(app = latest) }
    }

    private fun syncApp() {
        val latest = repository.state.value
        _ui.update { it.copy(app = latest) }
    }

    private fun showMessage(text: String) {
        messageCounter += 1
        _ui.update { it.copy(message = UiMessage(messageCounter, text)) }
    }

    fun consumeMessage(id: Long) {
        _ui.update { state ->
            if (state.message?.id == id) state.copy(message = null) else state
        }
    }

    fun setTheme(theme: AppTheme) {
        updateApp { it.copy(theme = theme) }
    }

    // ---------------------------------------------------------------------
    // Bluetooth HID remote
    // ---------------------------------------------------------------------

    fun refreshBluetooth() {
        bluetoothRemote.refresh()
    }

    fun startBluetoothRemote() {
        bluetoothRemote.start()
    }

    fun stopBluetoothRemote() {
        bluetoothRemote.stop()
    }

    fun sendBluetoothKey(key: BluetoothRemoteKey) {
        if (!bluetoothRemote.tap(key)) {
            showMessage("No Bluetooth host is connected.")
        }
    }

    fun sendBluetoothMouseMove(dx: Int, dy: Int) {
        bluetoothRemote.moveMouse(dx, dy)
    }

    fun sendBluetoothMouseClick(button: BluetoothMouseButton) {
        if (!bluetoothRemote.clickMouse(button)) {
            showMessage("No Bluetooth host is connected.")
        }
    }

    fun sendBluetoothMouseScroll(wheel: Int) {
        bluetoothRemote.scrollMouse(wheel)
    }

    fun setBluetoothDeviceName(rawName: String): Boolean {
        val name = rawName.trim()
        if (name.isEmpty()) {
            showMessage("Device name can't be empty.")
            return false
        }
        if (name.length > BluetoothAccess.MAX_DEVICE_NAME_LENGTH) {
            showMessage("Device name must be at most ${BluetoothAccess.MAX_DEVICE_NAME_LENGTH} characters.")
            return false
        }
        val wasActive = bluetoothRemote.state.value.stage.let {
            it == BluetoothRemoteStage.STARTING ||
                it == BluetoothRemoteStage.WAITING_FOR_HOST ||
                it == BluetoothRemoteStage.CONNECTED
        }
        if (!bluetoothRemote.renameLocalDevice(name)) {
            showMessage("Couldn't change the Bluetooth device name. Make sure Bluetooth is on and try again.")
            return false
        }
        showMessage(
            if (wasActive) "Device name set to $name. Stop and start the Bluetooth remote to apply it."
            else "Device name set to $name.",
        )
        return true
    }

    // ---------------------------------------------------------------------
    // Navigation
    // ---------------------------------------------------------------------

    fun navigate(screen: Screen) {
        _ui.update { it.copy(nav = NavState(it.nav.stack + screen)) }
    }

    fun selectTab(screen: Screen) {
        _ui.update { it.copy(nav = NavState(listOf(screen))) }
    }

    fun back() {
        _ui.update { state ->
            if (state.nav.stack.size <= 1) state
            else state.copy(nav = NavState(state.nav.stack.dropLast(1)))
        }
    }

    // ---------------------------------------------------------------------
    // Local network permission (Android 17+)
    // ---------------------------------------------------------------------

    fun setLocalNetworkPermission(granted: Boolean) {
        _ui.update { state ->
            if (state.localNetworkGranted == granted) state
            else state.copy(localNetworkGranted = granted)
        }
    }

    // ---------------------------------------------------------------------
    // Android TV discovery and pairing
    // ---------------------------------------------------------------------

    fun discoverTvs() {
        if (discoveryJob?.isActive == true) return
        _ui.update {
            it.copy(discovery = DiscoveryUi(scanning = true, scanned = false))
        }
        discoveryJob = viewModelScope.launch {
            val results = try {
                discovery.discover(6_000)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                emptyList()
            }
            _ui.update {
                it.copy(discovery = DiscoveryUi(scanning = false, scanned = true, results = results))
            }
        }
    }

    fun cancelDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
        _ui.update { it.copy(discovery = it.discovery.copy(scanning = false)) }
    }

    fun startPairing(hostInput: String, tvNameInput: String = "Android TV") {
        val host = cleanHost(hostInput)
        if (host == null) {
            showMessage("Enter the TV's IP address, like 192.168.1.42")
            return
        }
        closePairingSession(updateUi = false)
        val tvName = tvNameInput.trim().ifBlank { "Android TV" }
        _ui.update {
            it.copy(pairing = PairingUi(host = host, tvName = tvName, stage = PairingStage.CONNECTING))
        }
        var session: TvPairingSession? = null
        pairingJob = viewModelScope.launch {
            try {
                val identity = withContext(Dispatchers.Default) { repository.ensureIdentity() }
                syncApp()
                val created = TvPairingSession(host, identity, CLIENT_NAME)
                session = created
                pairingSession = created
                created.start()
                if (pairingSession === created) {
                    _ui.update { state ->
                        val current = state.pairing
                        if (current == null) state
                        else state.copy(pairing = current.copy(stage = PairingStage.AWAITING_CODE, codeError = null, error = null))
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val activeSession = session
                if (activeSession != null && pairingSession === activeSession) {
                    activeSession.close()
                    pairingSession = null
                    _ui.update { state ->
                        val current = state.pairing ?: return@update state
                        state.copy(pairing = current.copy(stage = PairingStage.ERROR, error = friendlyPairingError(error)))
                    }
                }
            }
        }
    }

    fun submitPairingCode(input: String) {
        val code = input.trim().uppercase()
        if (!code.matches(Regex("[0-9A-F]{6}"))) {
            _ui.update { state ->
                state.copy(pairing = state.pairing?.copy(codeError = "Enter the 6-character code (0–9, A–F)."))
            }
            return
        }
        val session = pairingSession ?: return
        val current = _ui.value.pairing ?: return
        if (current.stage == PairingStage.SUBMITTING) return
        _ui.update { state ->
            state.copy(pairing = state.pairing?.copy(stage = PairingStage.SUBMITTING, codeError = null))
        }
        pairingJob = viewModelScope.launch {
            try {
                session.submitCode(code)
                if (pairingSession === session) pairingSession = null
                val tv = TvDevice(
                    id = UUID.randomUUID().toString(),
                    name = current.tvName,
                    host = current.host,
                    createdAt = System.currentTimeMillis(),
                )
                val existing = _ui.value.app.tvs.firstOrNull { it.host == current.host }
                val stored = if (existing != null) {
                    existing.copy(name = current.tvName, vendor = "", model = "")
                } else {
                    tv
                }
                updateApp { state ->
                    val withoutOld = state.tvs.filterNot { it.id == stored.id || it.host == current.host }
                    state.copy(tvs = withoutOld + stored)
                }
                _ui.update { it.copy(pairing = null) }
                openTvRemote(stored.id)
            } catch (error: InvalidPairingCodeException) {
                _ui.update { state ->
                    state.copy(
                        pairing = state.pairing?.copy(
                            stage = PairingStage.AWAITING_CODE,
                            codeError = "That code didn't match. Check the TV screen and try again.",
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                session.close()
                if (pairingSession === session) pairingSession = null
                _ui.update { state ->
                    val pairing = state.pairing ?: return@update state
                    state.copy(pairing = pairing.copy(stage = PairingStage.ERROR, error = friendlyPairingError(error)))
                }
            }
        }
    }

    fun retryPairing() {
        val current = _ui.value.pairing ?: return
        startPairing(current.host, current.tvName)
    }

    fun cancelPairing() {
        closePairingSession(updateUi = true)
    }

    private fun closePairingSession(updateUi: Boolean) {
        pairingJob?.cancel()
        pairingJob = null
        pairingSession?.close()
        pairingSession = null
        if (updateUi) {
            _ui.update { it.copy(pairing = null) }
        }
    }

    private fun cleanHost(input: String): String? {
        var value = input.trim()
        value = value.removePrefix("http://").removePrefix("https://")
        value = value.trimEnd('/')
        if (value.isBlank() || value.any { it.isWhitespace() } || value.contains('/')) return null
        return value
    }

    private fun friendlyPairingError(error: Throwable): String = when (error) {
        is TvProtocolException -> error.message ?: "Pairing failed."
        is ConnectException -> "Couldn't reach the TV on port 6467. Make sure it is on and on the same Wi-Fi."
        is SocketTimeoutException -> "The TV didn't answer. Make sure Android TV Remote Service is enabled."
        is UnknownHostException -> "That address couldn't be found. Check the TV's IP address."
        is SSLException -> "The secure connection to the TV failed. Try again or restart the TV."
        is IOException -> error.message?.takeIf { it.isNotBlank() } ?: "Couldn't connect to the TV."
        else -> error.message?.takeIf { it.isNotBlank() } ?: "Pairing failed."
    }

    fun forgetTv(tvId: String) {
        if (_ui.value.tvSession.tvId == tvId) {
            closeActiveClient()
        }
        updateApp { state -> state.copy(tvs = state.tvs.filterNot { it.id == tvId }) }
        val current = _ui.value.nav.current
        if (current is Screen.TvRemote && current.tvId == tvId) {
            back()
        }
        showMessage("TV removed from PowerRemote")
    }

    // ---------------------------------------------------------------------
    // Android TV remote session
    // ---------------------------------------------------------------------

    fun openTvRemote(tvId: String) {
        val tv = _ui.value.app.tvs.firstOrNull { it.id == tvId } ?: return
        navigate(Screen.TvRemote(tv.id))
        connectTv(tv.id)
    }

    fun connectTv(tvId: String) {
        tvRetryJob?.cancel()
        tvRetryJob = null
        tvRetryAttempts = 0
        startTvConnection(tvId)
    }

    private fun startTvConnection(tvId: String) {
        val tv = _ui.value.app.tvs.firstOrNull { it.id == tvId } ?: return
        val existing = activeClient
        if (existing != null && _ui.value.tvSession.tvId == tvId &&
            existing.snapshot.value.status in setOf(TvConnectionStatus.CONNECTING, TvConnectionStatus.CONNECTED)
        ) {
            return
        }
        closeActiveClient(updateSession = false)
        val identity = repository.ensureIdentity()
        syncApp()
        val client = AndroidTvClient(tv.host, identity, viewModelScope)
        activeClient = client
        _ui.update {
            it.copy(
                tvSession = TvSessionUi(
                    tvId = tvId,
                    status = TvConnectionStatus.CONNECTING,
                    vendor = tv.vendor,
                    model = tv.model,
                ),
            )
        }
        activeClientJob = viewModelScope.launch {
            client.snapshot.collect { snapshot ->
                if (activeClient !== client) return@collect
                _ui.update { state ->
                    state.copy(
                        tvSession = TvSessionUi(
                            tvId = tvId,
                            status = snapshot.status,
                            vendor = snapshot.vendor.ifBlank { state.tvSession.vendor },
                            model = snapshot.model.ifBlank { state.tvSession.model },
                            isOn = snapshot.isOn,
                            volumeLevel = snapshot.volumeLevel,
                            volumeMax = snapshot.volumeMax,
                            muted = snapshot.muted,
                            error = snapshot.error,
                        ),
                    )
                }
                when (snapshot.status) {
                    TvConnectionStatus.CONNECTED -> {
                        tvRetryAttempts = 0
                        tvRetryJob?.cancel()
                        tvRetryJob = null
                    }
                    TvConnectionStatus.ERROR -> scheduleTvRetry(tvId)
                    else -> Unit
                }
                mergeTvDetails(tvId, snapshot.vendor, snapshot.model)
            }
        }
        client.connect()
    }

    private fun scheduleTvRetry(tvId: String) {
        if (tvRetryJob?.isActive == true) return
        val retryDelay = TvReconnectPolicy.delayMs(tvRetryAttempts)
        tvRetryAttempts += 1
        tvRetryJob = viewModelScope.launch {
            delay(retryDelay)
            tvRetryJob = null
            val current = _ui.value
            if (current.tvSession.tvId == tvId &&
                current.tvSession.status == TvConnectionStatus.ERROR &&
                activeClient != null
            ) {
                startTvConnection(tvId)
            }
        }
    }

    fun reconnectTv(tvId: String? = null) {
        val targetId = tvId ?: _ui.value.tvSession.tvId ?: return
        closeActiveClient(updateSession = false)
        connectTv(targetId)
    }

    fun disconnectTv() {
        closeActiveClient()
    }

    private fun closeActiveClient(updateSession: Boolean = true) {
        tvRetryJob?.cancel()
        tvRetryJob = null
        activeClientJob?.cancel()
        activeClientJob = null
        activeClient?.disconnect()
        activeClient = null
        if (updateSession) {
            _ui.update { it.copy(tvSession = TvSessionUi()) }
        }
    }

    private fun mergeTvDetails(tvId: String, vendor: String, model: String) {
        if (vendor.isBlank() && model.isBlank()) return
        val stored = _ui.value.app.tvs.firstOrNull { it.id == tvId } ?: return
        if (stored.vendor == vendor && stored.model == model) return
        updateApp { state ->
            state.copy(
                tvs = state.tvs.map { tv ->
                    if (tv.id == tvId) {
                        tv.copy(
                            vendor = vendor.ifBlank { tv.vendor },
                            model = model.ifBlank { tv.model },
                        )
                    } else {
                        tv
                    }
                },
            )
        }
    }

    fun sendTvKey(keyCode: Int) {
        val client = activeClient
        if (client == null) {
            showMessage("Connect to the TV first.")
            return
        }
        client.sendKey(keyCode)
    }

    fun sendTvText(text: String): Boolean {
        val client = activeClient ?: run {
            showMessage("Connect to the TV first.")
            return false
        }
        if (text.isEmpty()) {
            showMessage("Type something to send first.")
            return false
        }
        client.sendText(text)
        showMessage("Text sent to the TV")
        return true
    }

    fun launchTvApp(name: String, link: String) {
        val client = activeClient
        if (client == null) {
            showMessage("Connect to the TV first.")
            return
        }
        client.launchApp(link)
        showMessage("Asked the TV to open $name")
    }

    // ---------------------------------------------------------------------
    // IR remotes
    // ---------------------------------------------------------------------

    fun addPresetToRemotes(presetId: String) {
        val preset = _ui.value.presets.firstOrNull { it.id == presetId } ?: return
        val existingNames = _ui.value.app.remotes.map { it.name }
        val name = uniqueName(preset.name, existingNames)
        val remote = IrRemote(
            id = UUID.randomUUID().toString(),
            name = name,
            brand = preset.brand,
            category = preset.category,
            buttons = preset.buttons,
            custom = false,
            createdAt = System.currentTimeMillis(),
        )
        updateApp { it.copy(remotes = it.remotes + remote) }
        showMessage("$name added to My remotes")
        navigate(Screen.IrRemoteDetail(remote.id))
    }

    fun renameRemote(remoteId: String, newNameInput: String): Boolean {
        val newName = newNameInput.trim()
        if (newName.isEmpty()) {
            showMessage("Enter a name for this remote.")
            return false
        }
        val existingNames = _ui.value.app.remotes.filterNot { it.id == remoteId }.map { it.name }
        val finalName = uniqueName(newName, existingNames)
        updateApp { state ->
            state.copy(remotes = state.remotes.map { if (it.id == remoteId) it.copy(name = finalName) else it })
        }
        showMessage("Renamed to $finalName")
        return true
    }

    fun deleteRemote(remoteId: String) {
        updateApp { state -> state.copy(remotes = state.remotes.filterNot { it.id == remoteId }) }
        val current = _ui.value.nav.current
        if (current is Screen.IrRemoteDetail && current.remoteId == remoteId) {
            back()
        }
        showMessage("Remote deleted")
    }

    fun exportIrBackup(uri: Uri) {
        val remotes = _ui.value.app.remotes
        if (remotes.isEmpty()) {
            showMessage("There are no IR remotes to export.")
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = IrBackupCodec.encode(
                        remotes = remotes,
                        appVersion = BuildConfig.VERSION_NAME,
                        exportedAt = System.currentTimeMillis(),
                    )
                    val stream = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: throw IOException("Could not open the selected file.")
                    stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
            }
            result.onSuccess {
                showMessage("Exported ${remoteCount(remotes.size)}.")
            }.onFailure {
                showMessage("Could not export IR remotes: ${it.message ?: "unknown error"}")
            }
        }
    }

    fun importIrBackup(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: throw IOException("Could not open the selected file.")
                    stream.use { IrBackupCodec.decode(it) }
                }
            }
            result.onSuccess { backup ->
                val merged = mergeIrRemotes(_ui.value.app.remotes, backup.remotes)
                updateApp { it.copy(remotes = merged.remotes) }
                showMessage(importSummary(merged.added, merged.updated))
            }.onFailure {
                showMessage("Could not import IR remotes: ${it.message ?: "unknown error"}")
            }
        }
    }

    private fun importSummary(added: Int, updated: Int): String = when {
        added > 0 && updated > 0 ->
            "Imported ${remoteCount(added + updated)}: $added new, $updated updated."
        added > 0 -> "Imported ${remoteCount(added)}."
        else -> "Updated ${remoteCount(updated)}."
    }

    private fun remoteCount(count: Int): String =
        if (count == 1) "1 IR remote" else "$count IR remotes"

    fun transmitButton(remoteId: String, buttonId: String) {
        val remote = _ui.value.app.remotes.firstOrNull { it.id == remoteId } ?: return
        val button = remote.buttons.firstOrNull { it.id == buttonId } ?: return
        transmit(button.label, button.signal, remoteId, buttonId, sourceKey = null)
    }

    fun testSignal(label: String, signal: IrSignal, sourceKey: String? = null) {
        transmit(label, signal, null, null, sourceKey)
    }

    fun testGuidedPreset(presetId: String) {
        val preset = _ui.value.presets.firstOrNull { it.id == presetId } ?: return
        val button = preset.guidedTestButton()
        if (button == null) {
            showMessage("This remote has no signal available to test.")
            return
        }
        transmit(
            label = "Test ${preset.name}",
            signal = button.signal,
            remoteId = null,
            buttonId = null,
            sourceKey = guidedIrSourceKey(preset.id),
        )
    }

    private fun transmit(
        label: String,
        signal: IrSignal,
        remoteId: String?,
        buttonId: String?,
        sourceKey: String?,
    ) {
        viewModelScope.launch {
            val app = _ui.value.app
            val outcome = transmitter.transmit(signal, app.bridgeUrl, app.preferBridge)
            transmissionCounter += 1
            _ui.update {
                it.copy(
                    transmission = TransmissionUi(
                        id = transmissionCounter,
                        label = label,
                        signal = signal.normalized(),
                        outcome = outcome,
                        remoteId = remoteId,
                        buttonId = buttonId,
                        sourceKey = sourceKey,
                    ),
                )
            }
            if (outcome is TransmitOutcome.Failed) {
                showMessage(outcome.message)
            }
        }
    }

    // ---------------------------------------------------------------------
    // IR signal lab (capture, learn, save)
    // ---------------------------------------------------------------------

    fun useManualSignal(rawText: String) {
        learnJob?.cancel()
        learnJob = null
        try {
            val signal = RawIrParser.parse(rawText)
            _ui.update { it.copy(learn = LearnUi.Captured(signal, "Manual entry")) }
        } catch (error: Exception) {
            _ui.update {
                it.copy(learn = LearnUi.Error(error.message?.takeIf { msg -> msg.isNotBlank() } ?: "Couldn't read that signal."))
            }
        }
    }

    fun learnFromBridge() {
        val url = _ui.value.app.bridgeUrl
        if (url.isBlank()) {
            showMessage("Add a Wi-Fi IR bridge in Settings first.")
            return
        }
        if (learnJob?.isActive == true) return
        _ui.update { it.copy(learn = LearnUi.Listening) }
        learnJob = viewModelScope.launch {
            val result = bridgeClient.learn(url, LEARN_TIMEOUT_SECONDS)
            result.fold(
                onSuccess = { signal ->
                    _ui.update { it.copy(learn = LearnUi.Captured(signal, "Wi-Fi bridge")) }
                },
                onFailure = { error ->
                    _ui.update {
                        it.copy(
                            learn = LearnUi.Error(
                                error.message?.takeIf { msg -> msg.isNotBlank() }
                                    ?: "No signal was captured. Try again.",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun cancelLearning() {
        learnJob?.cancel()
        learnJob = null
        _ui.update { state ->
            if (state.learn is LearnUi.Listening) state.copy(learn = LearnUi.Idle) else state
        }
    }

    fun clearLearnCapture() {
        learnJob?.cancel()
        learnJob = null
        _ui.update { it.copy(learn = LearnUi.Idle) }
    }

    /**
     * Saves the captured signal into an existing custom remote or creates a new
     * custom remote. Returns true when the capture was saved.
     */
    fun saveCapturedSignal(
        targetRemoteId: String?,
        newRemoteName: String,
        category: DeviceCategory,
        buttonLabel: String,
    ): Boolean {
        val capture = _ui.value.learn as? LearnUi.Captured ?: return false
        val label = buttonLabel.trim().ifBlank { "Learned button" }
        val normalized = capture.signal.normalized()
        val target = targetRemoteId?.let { id -> _ui.value.app.remotes.firstOrNull { it.id == id && it.custom } }
        if (target != null) {
            val button = IrButton(
                id = UUID.randomUUID().toString(),
                label = uniqueButtonLabel(label, target.buttons.map { it.label }),
                kind = ButtonKind.LEARNED,
                signal = normalized,
            )
            updateApp { state ->
                state.copy(
                    remotes = state.remotes.map {
                        if (it.id == target.id) it.copy(buttons = it.buttons + button) else it
                    },
                )
            }
            _ui.update { it.copy(learn = LearnUi.Idle) }
            showMessage("Added \"${button.label}\" to ${target.name}")
            return true
        }
        val baseName = newRemoteName.trim().ifBlank { "My remote" }
        val name = uniqueName(baseName, _ui.value.app.remotes.map { it.name })
        val remote = IrRemote(
            id = UUID.randomUUID().toString(),
            name = name,
            brand = "Learned",
            category = category,
            buttons = listOf(
                IrButton(
                    id = UUID.randomUUID().toString(),
                    label = label,
                    kind = ButtonKind.LEARNED,
                    signal = normalized,
                ),
            ),
            custom = true,
            createdAt = System.currentTimeMillis(),
        )
        updateApp { it.copy(remotes = it.remotes + remote) }
        _ui.update { it.copy(learn = LearnUi.Idle) }
        showMessage("Saved signal to $name")
        return true
    }

    fun deleteLearnedButton(remoteId: String, buttonId: String) {
        val remote = _ui.value.app.remotes.firstOrNull { it.id == remoteId && it.custom } ?: return
        if (remote.buttons.none { it.id == buttonId }) return
        val remaining = remote.buttons.filterNot { it.id == buttonId }
        updateApp { state ->
            state.copy(
                remotes = if (remaining.isEmpty()) {
                    state.remotes.filterNot { it.id == remoteId }
                } else {
                    state.remotes.map { if (it.id == remoteId) it.copy(buttons = remaining) else it }
                },
            )
        }
        val current = _ui.value.nav.current
        if (remaining.isEmpty() && current is Screen.IrRemoteDetail && current.remoteId == remoteId) {
            back()
        }
        showMessage(if (remaining.isEmpty()) "Last signal removed; remote deleted" else "Learned button removed")
    }

    // ---------------------------------------------------------------------
    // Wi-Fi IR bridge
    // ---------------------------------------------------------------------

    fun saveBridgeSettings(inputUrl: String, preferBridge: Boolean) {
        val normalized = try {
            IrBridgeClient.normalizeBaseUrl(inputUrl)
        } catch (error: IrBridgeException) {
            showMessage(error.message ?: "Enter a valid bridge address.")
            return
        }
        updateApp { it.copy(bridgeUrl = normalized, preferBridge = preferBridge) }
        if (normalized.isBlank()) {
            bridgeJob?.cancel()
            _ui.update { it.copy(bridge = BridgeUi.NotConfigured) }
            showMessage("Wi-Fi IR bridge disabled")
        } else {
            showMessage("Bridge settings saved")
            checkBridge(normalized)
        }
    }

    fun checkBridge(url: String = _ui.value.app.bridgeUrl) {
        if (url.isBlank()) {
            _ui.update { it.copy(bridge = BridgeUi.NotConfigured) }
            return
        }
        bridgeJob?.cancel()
        _ui.update { it.copy(bridge = BridgeUi.Checking) }
        bridgeJob = viewModelScope.launch {
            val result = bridgeClient.status(url)
            val status = result.fold(
                onSuccess = { BridgeUi.Online(it) },
                onFailure = { BridgeUi.Offline(it.message?.takeIf { msg -> msg.isNotBlank() } ?: "Bridge unreachable.") },
            )
            _ui.update { state ->
                if (state.app.bridgeUrl == url) state.copy(bridge = status) else state
            }
        }
    }

    // ---------------------------------------------------------------------
    // Lifecycle
    // ---------------------------------------------------------------------

    fun onAppForeground() {
        val current = _ui.value.nav.current
        if (current is Screen.TvRemote) {
            connectTv(current.tvId)
        }
    }

    fun onAppBackground() {
        closeActiveClient()
        tvRetryAttempts = 0
        if (discoveryJob?.isActive == true) {
            discoveryJob?.cancel()
            discoveryJob = null
            _ui.update { it.copy(discovery = it.discovery.copy(scanning = false)) }
        }
        if (_ui.value.learn is LearnUi.Listening) {
            learnJob?.cancel()
            learnJob = null
            _ui.update { it.copy(learn = LearnUi.Idle) }
        }
    }

    override fun onCleared() {
        pairingJob?.cancel()
        pairingSession?.close()
        pairingSession = null
        activeClientJob?.cancel()
        tvRetryJob?.cancel()
        activeClient?.disconnect()
        activeClient = null
        bluetoothRemote.close()
        super.onCleared()
    }

    private fun uniqueName(base: String, existing: Collection<String>): String {
        val cleaned = base.trim().ifBlank { "Remote" }
        if (existing.none { it.equals(cleaned, ignoreCase = true) }) return cleaned
        var index = 2
        while (true) {
            val candidate = "$cleaned $index"
            if (existing.none { it.equals(candidate, ignoreCase = true) }) return candidate
            index += 1
        }
    }

    private fun uniqueButtonLabel(base: String, existing: Collection<String>): String {
        if (existing.none { it.equals(base, ignoreCase = true) }) return base
        var index = 2
        while (true) {
            val candidate = "$base $index"
            if (existing.none { it.equals(candidate, ignoreCase = true) }) return candidate
            index += 1
        }
    }

    private companion object {
        const val CLIENT_NAME = "PowerRemote"
        const val LEARN_TIMEOUT_SECONDS = 15
    }
}
