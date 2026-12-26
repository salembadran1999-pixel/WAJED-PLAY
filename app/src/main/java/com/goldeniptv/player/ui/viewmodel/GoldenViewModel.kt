package com.goldeniptv.player.ui.viewmodel

import com.goldeniptv.player.data.network.withWajedUserAgent
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.goldeniptv.player.BuildConfig
import com.goldeniptv.player.R
import com.goldeniptv.player.core.security.CredentialVault
import com.goldeniptv.player.notifications.GoldenDeviceRegistrar
import com.goldeniptv.player.notifications.PanelMessages
import com.goldeniptv.player.data.model.XtreamAccount
import com.goldeniptv.player.core.backup.GoldenBackupPayload
import com.goldeniptv.player.core.settings.PlayerPreferences
import com.goldeniptv.player.data.model.EpgProgram
import com.goldeniptv.player.data.model.MediaItem
import com.goldeniptv.player.data.model.CatalogueIndex
import com.goldeniptv.player.data.model.ProviderLinks
import com.goldeniptv.player.core.enrollment.DeviceEnrollment
import com.goldeniptv.player.core.settings.LiveSort
import com.goldeniptv.player.data.model.MediaKind
import com.goldeniptv.player.data.model.SavedSource
import com.goldeniptv.player.data.model.UserProfile
import com.goldeniptv.player.data.model.WatchHistoryEntry
import com.goldeniptv.player.data.model.resumeParentSeries
import com.goldeniptv.player.data.model.XtreamCredentials
import com.goldeniptv.player.ui.presentation.SessionResumePolicy
import com.goldeniptv.player.ui.presentation.ResumeMode
import com.goldeniptv.player.ui.presentation.LiveChannelPolicy
import com.goldeniptv.player.data.repository.MediaRepository
import com.goldeniptv.player.data.repository.SubscriptionCatalogueCache
import com.goldeniptv.player.data.network.consumeCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.security.MessageDigest
import java.util.UUID

 data class GoldenUiState(
    val startupReady: Boolean = false,
    val connected: Boolean = false,
    val remoteSession: Boolean = false,
    val isLoading: Boolean = false,
    val backgroundRefreshing: Boolean = false,
    val watchedEpisodeIds: Set<String> = emptySet(),
    val loadingMessage: String? = null,
    val error: String? = null,
    val items: List<MediaItem> = emptyList(),
    val epgPrograms: List<EpgProgram> = emptyList(),
    val favoriteKeys: Set<String> = emptySet(),
    val favoriteItems: List<MediaItem> = emptyList(),
    val selectedItem: MediaItem? = null,
    val lastLiveItem: MediaItem? = null,
    val previousLiveItem: MediaItem? = null,
    val resumePositionMs: Long = 0L,
    val selectedSeries: MediaItem? = null,
    val episodes: List<MediaItem> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val episodeError: String? = null,
    val guideStatus: String? = null,
    val partialNotice: String? = null,
    val activeTab: String = "HOME",
    val sourceName: String = "",
    val subscriptionName: String = "",
    val subscriptionStartDate: String = "",
    val subscriptionExpiryDate: String = "",
    val subscriptionValidityDays: Int = 0,
    val resolvedHostName: String = "",
    val resolvedHostRole: String = "",
    val allowedConnections: Int = 0,
    val activeConnections: Int? = null,
    val xtreamUsername: String = "",
    val xtreamStatus: String = "",
    val xtreamCreatedAt: String = "",
    val xtreamIsTrial: Boolean = false,
    val savedSources: List<SavedSource> = emptyList(),
    val activeSourceId: String = "",
    val profiles: List<UserProfile> = emptyList(),
    val activeProfileId: String = "default",
    val history: List<WatchHistoryEntry> = emptyList(),
    val parentalEnabled: Boolean = false,
    val parentalPinSet: Boolean = false,
    val parentalUnlocked: Boolean = false,
    val isTestingConnection: Boolean = false,
    val testResult: String? = null,
    val catalogueRefreshStatus: String? = null,
    val historyClearStatus: String? = null,
    val fullscreenCatalogueRefresh: Boolean = false
)

class GoldenViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MediaRepository(application)
    private val catalogueCache = SubscriptionCatalogueCache(application)
    private var activeCacheKey: String? = null
    private var activeCacheUpdatedAt = 0L
    private var activePlaylistUrl = ""
    private var lastAutoRefresh = -120_000L
    private var cacheWriteJob: Job? = null
    private fun saveCatalogue(profile: String, key: String, items: List<MediaItem>, savedAt: Long) {
        cacheWriteJob?.cancel()
        cacheWriteJob = viewModelScope.launch { catalogueCache.write(profile,key,items,savedAt) }
    }
    private val vault = CredentialVault(application)
    private var activeXtreamCredentials: XtreamCredentials? = null
    private var activeGoldenHostId: Int? = null
    private var expiryObservation: Pair<XtreamCredentials,XtreamAccount>? = null
    private var expiryObservedAt = 0L
    private var expiryReportedAt = 0L
    private var expiryReportIdentity = ""
    private var expiryRetryAt = 0L
    private var expiryManaged = false
    private fun observeExpiry(credentials: XtreamCredentials, account: XtreamAccount, managed: Boolean) {
        expiryObservation=credentials to account
        expiryObservedAt=android.os.SystemClock.elapsedRealtime()
        expiryReportedAt=0L
        expiryManaged=managed
    }
    /** Called by the visible lifecycle; no catalogue reload and no startup delay. */
    suspend fun syncXtreamExpiry() {
        val context=getApplication<Application>()
        if(!uiState.value.connected || !PanelMessages.hasManagedSession(context))return
        val credentials=activeXtreamCredentials ?: return
        val profile=uiState.value.activeProfileId
        val generation=deliveryGeneration
        val token=vault.readDeviceAuthToken() ?: return
        fun valid()=uiState.value.connected && profile==uiState.value.activeProfileId &&
            generation==deliveryGeneration && activeXtreamCredentials==credentials && vault.readDeviceAuthToken()==token
        val now=android.os.SystemClock.elapsedRealtime()
        val key=MessageDigest.getInstance("SHA-256").digest((credentials.serverUrl.trimEnd('/')+"|"+credentials.username).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        val identity="$profile|$key"
        if(expiryReportIdentity==identity && expiryReportedAt>0L && now-expiryReportedAt<6*60*60_000L)return
        if(expiryReportIdentity==identity && now<expiryRetryAt)return
        try {
            val old=expiryObservation
            val account=if(old!=null && old.first==credentials && now-expiryObservedAt<6*60*60_000L)old.second
                else repository.testXtream(credentials)
            if(!valid())return
            expiryObservation=credentials to account
            expiryObservedAt=android.os.SystemClock.elapsedRealtime()
            val expiry=account.expiresAt.toLongOrNull()?.takeIf { it in 1L..4102444800L }
            // Never substitute the activation package date for the provider date.
            uiState.value=uiState.value.copy(subscriptionExpiryDate=expiry?.let { formatXtreamDate(it.toString()) }.orEmpty())
            val enabled=PanelMessages.reportXtreamExpiry(context,key,expiry,expiryManaged)
            if(valid()){expiryReportIdentity=identity;if(enabled) expiryReportedAt=android.os.SystemClock.elapsedRealtime() else expiryRetryAt=android.os.SystemClock.elapsedRealtime()+5*60_000L}
        }catch(e:CancellationException){throw e}
        catch(_:Exception){ /* Optional reporting must never disturb playback. */ }
    }
    private var activeEpgUrl: String = ""
    private var favoritesJob: Job? = null
    private var episodeJob: Job? = null
    private var guideJob: Job? = null
    private var catalogueRefreshJob: Job? = null
    private var loginJob: Job? = null
    private val progressWrites = Mutex()
    private var liveQueue: List<MediaItem> = emptyList()
    private var liveQueueIndex = -1
    private var lastOpenedDelivery: Pair<String, String>? = null
    private fun resetRequests() {
        deliveryGeneration++
        lastOpenedDelivery = null
        expiryObservation=null; expiryReportedAt=0L; expiryRetryAt=0L; expiryManaged=false
        liveQueue = emptyList()
        liveQueueIndex = -1
        loginJob?.cancel()
        loginJob = null
        directSession = false
        episodeJob?.cancel()
        guideJob?.cancel()
        catalogueRefreshJob?.cancel()
        cacheWriteJob?.cancel()
        activeCacheKey = null
        activeCacheUpdatedAt = 0L
        activePlaylistUrl = ""
        lastAutoRefresh = -120_000L
        playRequestGeneration++
        uiState.value = uiState.value.copy(episodeError = null, isLoadingEpisodes = false,
            guideStatus = null, partialNotice = null, fullscreenCatalogueRefresh = false, backgroundRefreshing = false, watchedEpisodeIds = emptySet())
    }
    fun dismissPartialNotice() {
        uiState.value = uiState.value.copy(partialNotice = null)
    }
    private val favoriteMutationMutex = Mutex()
    private val favoriteKeyCache = android.util.LruCache<String, String>(2048)
    private val goldenPanelClient = OkHttpClient.Builder().withWajedUserAgent()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(38, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()


    /** Best-effort once per panel-issued attempt; never used to authorize the session. */
    private fun sendVerificationReport(ticket: String, auth: String, catalogue: String, reason: String) {
        if (!ticket.matches(Regex("[a-f0-9]{64}"))) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val payload = JSONObject().put("ticket", ticket).put("auth", auth)
                    .put("catalogue", catalogue).put("reason", reason)
                val request = Request.Builder()
                    .url(BuildConfig.GOLDEN_PANEL_API + "?route=report_verification")
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("Accept", "application/json").build()
                goldenPanelClient.newCall(request).consumeCancellable { response -> response.isSuccessful }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* telemetry must not block or log credentials */ }
        }
    }

    private fun verificationReason(error: Exception): String {
        val message = error.message.orEmpty()
        return when {
            "HTTP 403" in message -> "http_403"
            "HTTP 401" in message -> "http_401"
            message.contains("DNS", true) -> "dns"
            message.contains("TLS", true) -> "tls"
            message.contains("timed out", true) -> "timeout"
            message.contains("account", true) || message.contains("response", true) || message.contains("password", true) -> "account_or_response"
            else -> "other"
        }
    }

    var uiState = androidx.compose.runtime.mutableStateOf(GoldenUiState())
        private set

    init {
        viewModelScope.launch {
            try {
                // Resolve saved credentials off the UI thread; re-open through existing validation.
                val (local, delivery, resume) = withContext(Dispatchers.IO) {
                    val profiles = vault.readProfiles()
                    val activeProfile = vault.activeProfileId()
                        .takeIf { id -> profiles.any { it.id == id } } ?: "default"
                    vault.setActiveProfile(activeProfile)
                    val localState = GoldenUiState(
                        startupReady = true,
                        savedSources = vault.readSources(),
                        activeSourceId = vault.activeSourceId(),
                        profiles = profiles,
                        activeProfileId = activeProfile,
                        parentalEnabled = vault.isParentalEnabled(),
                        parentalPinSet = vault.hasParentalPin()
                    )
                    val mode = vault.resumeMode(activeProfile)
                    val saved = if (mode == "disabled" || mode == "manual") null else vault.delivery(activeProfile)
                    val profile = profiles.firstOrNull { it.id == activeProfile }
                    val complete = profile != null && profile.username.isNotBlank() &&
                        profile.password.isNotBlank() && profile.activationCode.isNotBlank()
                    Triple(localState, saved, SessionResumePolicy.choose(mode, saved != null, complete))
                }
                uiState.value = local
                observeProfile(local.activeProfileId)
                refreshHistory()
                when (resume) {
                    ResumeMode.REMOTE -> delivery?.let { openDelivery(it, true, persistRemote = false) }
                    ResumeMode.MANUAL -> local.profiles.firstOrNull { it.id == local.activeProfileId }?.let {
                        connectGolden(it.username, it.password, it.activationCode)
                    }
                    ResumeMode.NONE -> Unit
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Never leave the user on an endless splash if local storage fails.
                uiState.value = uiState.value.copy(startupReady = true, isLoading = false,
                    error = "تعذر قراءة بيانات الحساب المحفوظة. يرجى المحاولة مرة أخرى.")
            }
        }
    }

    private var directSession = false
    private var deliveryGeneration = 0L

    fun clearLoginError() { uiState.value = uiState.value.copy(error = null) }

    fun manualSource(type: String, url: String, user: String, pass: String) {
        if (uiState.value.isLoading || uiState.value.connected) return
        val data = JSONObject().put("type",type).put("url",url).put("username",user).put("password",pass)
        viewModelScope.launch { openDelivery(data, false) }
    }

    fun reopenDelivery(silent: Boolean = false) {
        val state = uiState.value
        if (state.connected || state.isLoading) return
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { vault.delivery(state.activeProfileId) }
            if (state.activeProfileId != uiState.value.activeProfileId || uiState.value.connected || uiState.value.isLoading) return@launch
            if (saved != null) openDelivery(saved, true, persistRemote = false)
            else if (!silent) uiState.value = uiState.value.copy(error = "لا توجد قائمة محفوظة لهذا الملف")
        }
    }

    suspend fun receiveDelivery(reply: DeviceEnrollment.Reply) {
        val data = reply.playlist ?: return
        if (uiState.value.isLoading || reply.revision.isBlank()) return
        val receipt = uiState.value.activeProfileId to reply.revision
        if (lastOpenedDelivery == receipt && uiState.value.connected && uiState.value.remoteSession) {
            // Panel may redeliver until it receives the ACK; do not fetch all six lists again.
            DeviceEnrollment.receipt(getApplication<Application>(), reply.revision, true)
            return
        }
        val result = openDelivery(data, true) ?: return
        if (result) lastOpenedDelivery = receipt
        DeviceEnrollment.receipt(getApplication<Application>(), reply.revision, result)
    }

    private suspend fun openDelivery(data: JSONObject, remote: Boolean, persistRemote: Boolean = true, beforeCommit: suspend () -> Unit = {}): Boolean? {
        val snapshot = uiState.value
        val request = ++deliveryGeneration
        val profile = snapshot.activeProfileId
        fun valid() = request == deliveryGeneration && uiState.value.activeProfileId == profile
        uiState.value = snapshot.copy(isLoading = true, error = null, loadingMessage = "جارٍ فتح القائمة…")
        try {
            val raw = data.getString("url")
            val xtream = data.getString("type") == "xtream"
            require(xtream || data.getString("type") == "m3u")
            val credentials = if (xtream) ProviderLinks.credentials(raw, data.optString("username"), data.optString("password")) else null
            if (credentials != null) com.goldeniptv.player.data.network.ServerCompatibility.configure(credentials.serverUrl, data.optJSONObject("compatibility"))
            val url = ProviderLinks.http(raw).toString()
            val key = SubscriptionCatalogueCache.identity(profile,credentials,if(credentials==null)url else "")
            val (account,cached) = kotlinx.coroutines.coroutineScope {
                val auth=async { credentials?.let { repository.testXtream(it) } }
                val disk=async { if(credentials!=null)catalogueCache.read(profile,key) else null }
                auth.await() to disk.await()
            }
            var partial = false
            val items = cached?.items ?: if (credentials != null) repository.loadXtreamLibraryAfterPanelAuthentication(credentials) {
                partial = true
            } else repository.connectM3u(url)
            if (!valid()) return null
            if (items.isEmpty()) throw java.io.IOException()
            beforeCommit()
            if (!valid()) return null
            if (remote && persistRemote) withContext(Dispatchers.IO) { vault.saveDelivery(profile,data) }
            if (valid() && remote) vault.setResumeMode(profile, "remote")
            if (!valid()) return null
            episodeJob?.cancel()
            guideJob?.cancel()
            playRequestGeneration++
            activeXtreamCredentials = credentials
            expiryObservation=null; expiryReportedAt=0L; expiryManaged=data.optBoolean("managed")
            if(credentials!=null && account!=null) observeExpiry(credentials,account,expiryManaged)
            activeGoldenHostId = data.optInt("managed_host_id").takeIf { data.optBoolean("managed") && it > 0 }
            activeEpgUrl = credentials?.let(ProviderLinks::guide).orEmpty()
            directSession = true
            activeCacheKey=key
            activePlaylistUrl=if(credentials==null)url else ""
            activeCacheUpdatedAt=cached?.savedAt ?: if(partial)0L else System.currentTimeMillis()
            lastAutoRefresh = -120_000L
            if(cached==null)saveCatalogue(profile,key,items,activeCacheUpdatedAt)
            uiState.value = uiState.value.copy(
                connected = true, remoteSession = remote && !data.optBoolean("managed"), isLoading = false, loadingMessage = null,
                selectedSeries = null, selectedItem = null, lastLiveItem = null, previousLiveItem = null, episodes = emptyList(), isLoadingEpisodes = false,
                items = items, epgPrograms = emptyList(), guideStatus = null, episodeError = null,
                sourceName = if (xtream) "Xtream · ${ProviderLinks.http(raw).host}" else "M3U",
                activeSourceId = "", activeTab = "HOME", error = null,
                subscriptionExpiryDate = account?.expiresAt?.takeUnless { it.isBlank() || it == "0" || it == "null" }?.let(::formatXtreamDate).orEmpty(),
                xtreamUsername = account?.username.orEmpty(), xtreamStatus = account?.status.orEmpty(),
                allowedConnections = account?.maxConnections ?: 0, activeConnections = account?.activeConnections,
                partialNotice = if (partial) "بعض الأقسام غير متاحة. حدّث المكتبة من الإعدادات." else null
            )
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!valid()) return null
            val message = when (e) {
                is IllegalArgumentException -> "راجع الرابط واسم المستخدم وكلمة المرور"
                is java.net.UnknownHostException -> "تعذّر الوصول لعنوان السيرفر"
                is java.net.SocketTimeoutException -> "انتهت مهلة الاتصال بالسيرفر"
                is javax.net.ssl.SSLException -> "تعذّر تأكيد شهادة السيرفر"
                else -> "تعذّر فتح القائمة. راجع نوع المصدر والرابط وبيانات الدخول."
            }
            uiState.value = uiState.value.copy(error = message,
                partialNotice = message.takeIf { uiState.value.connected })
            return false
        } finally {
            if (valid()) uiState.value = uiState.value.copy(isLoading = false, loadingMessage = null)
        }
    }

    /** Explicitly requested by the customer. Never replace a playing channel or an existing list on fetch/validation failure. */
    fun loadManagedPlaylist() {
        val snapshot = uiState.value
        if (!snapshot.connected || snapshot.isLoading || snapshot.selectedItem != null) return
        val profile = snapshot.activeProfileId
        val context = getApplication<Application>()
        if (!com.goldeniptv.player.notifications.PanelMessages.hasManagedSession(context)) return
        val token = vault.readDeviceAuthToken() ?: return
        val ticket = ++deliveryGeneration
        uiState.value = snapshot.copy(isLoading = true, loadingMessage = "جارٍ استلام قائمة اللوحة…", error = null)
        viewModelScope.launch {
            fun same() = uiState.value.activeProfileId == profile && vault.readDeviceAuthToken() == token
            try {
                val playlist = com.goldeniptv.player.notifications.PanelMessages.managedPlaylist(context)
                    ?: throw java.io.IOException("لا توجد قائمة مرسلة")
                if (!same() || ticket != deliveryGeneration) return@launch
                if (playlist.status == "pending") com.goldeniptv.player.notifications.PanelMessages.playlistAction(context,playlist,"acknowledge")
                if (!same() || ticket != deliveryGeneration) return@launch
                val result = openDelivery(playlist.data, true, beforeCommit = {
                    check(same())
                    if (playlist.status == "pending" || playlist.status == "delivered")
                        com.goldeniptv.player.notifications.PanelMessages.playlistAction(context,playlist,"validate")
                    check(same())
                    if (playlist.status != "active")
                        com.goldeniptv.player.notifications.PanelMessages.playlistAction(context,playlist,"activate")
                })
                if (result == true && same()) activeGoldenHostId = playlist.hostId
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (same() && ticket == deliveryGeneration) uiState.value = uiState.value.copy(
                    error = "تعذّر استلام قائمة اللوحة. لم تتغير القائمة الحالية.",
                    partialNotice = "تعذّر استلام قائمة اللوحة. لم تتغير القائمة الحالية.")
            } finally {
                if (uiState.value.activeProfileId == profile && ticket == deliveryGeneration) uiState.value = uiState.value.copy(isLoading=false,loadingMessage=null)
            }
        }
    }

    fun connectXtream(
        server: String,
        username: String,
        password: String,
        epgUrl: String = "",
        rememberAccount: Boolean = true
    ) {
        activeGoldenHostId = null
        val credentials = runCatching { ProviderLinks.credentials(server, username, password) }.getOrNull()
        if (credentials == null) {
            uiState.value = uiState.value.copy(error = "Enter the server URL, username and password.")
            return
        }
        resetRequests()
        val generation = deliveryGeneration
        val profile = uiState.value.activeProfileId
        fun valid() = generation == deliveryGeneration && uiState.value.activeProfileId == profile
        loginJob = viewModelScope.launch {
            uiState.value = uiState.value.copy(isLoading = true, error = null, testResult = null)
            try {
                val key = SubscriptionCatalogueCache.identity(profile, credentials)
                val (account, cached) = kotlinx.coroutines.coroutineScope {
                    val auth = async { repository.testXtream(credentials) }
                    val disk = async { catalogueCache.read(profile, key) }
                    auth.await() to disk.await()
                }
                var partial = false
                val library = cached?.items ?: repository.loadXtreamLibraryAfterPanelAuthentication(credentials) { partial = true }
                if (library.isEmpty()) throw java.io.IOException("Empty catalogue")
                if (!valid()) return@launch
                val guideUrl = epgUrl.trim()
                val sourceId = sourceId("XTREAM", credentials.serverUrl, credentials.username)
                val savedSources = withContext(Dispatchers.IO) {
                    if (rememberAccount) {
                        vault.saveSource(
                            SavedSource(
                            id = sourceId,
                            name = credentials.serverUrl.removePrefix("https://").removePrefix("http://").substringBefore('/'),
                            type = "XTREAM",
                            serverUrl = credentials.serverUrl,
                            username = credentials.username,
                            password = credentials.password,
                            epgUrl = guideUrl
                            )
                        )
                    } else vault.setActiveSource("")
                    vault.readSources()
                }
                if (!valid()) return@launch
                directSession = true
                activeEpgUrl = guideUrl
                activeXtreamCredentials = credentials
                activeGoldenHostId = null
                activeCacheKey = key
                activeCacheUpdatedAt = cached?.savedAt ?: if (partial) 0L else System.currentTimeMillis()
                if (cached == null) saveCatalogue(profile, key, library, activeCacheUpdatedAt)
                observeExpiry(credentials, account, false)
                uiState.value = uiState.value.copy(
                    connected = true,
                    isLoading = false,
                    items = library,
                    epgPrograms = emptyList(),
                    guideStatus = null,
                    selectedItem = null, lastLiveItem = null, previousLiveItem = null, selectedSeries = null, episodes = emptyList(),
                    sourceName = "Xtream · ${credentials.serverUrl}",
                    xtreamUsername = account.username, xtreamStatus = account.status,
                    subscriptionExpiryDate = account.expiresAt.takeUnless { it.isBlank() || it == "0" || it == "null" }?.let(::formatXtreamDate).orEmpty(),
                    allowedConnections = account.maxConnections, activeConnections = account.activeConnections,
                    partialNotice = if (partial) "بعض الأقسام غير متاحة؛ حدّث المكتبة من الإعدادات." else null,
                    savedSources = savedSources,
                    activeSourceId = if (rememberAccount) sourceId else "",
                    activeTab = "HOME",
                    error = null
                )
                // Guide failures cannot delay or undo a successful media login.
                if (activeEpgUrl.isNotBlank()) refreshEpg()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (!valid()) return@launch
                uiState.value = uiState.value.copy(isLoading = false, error = error.message ?: "Connection failed.")
            }
        }
    }

    /**
     * GOLDEN sign-in: the app receives no host input. The Host Manager validates
     * the activation code and Xtream credentials, then resolves the assigned host.
     * If the selected host fails while loading the catalogue, request the next
     * assigned host by excluding the failed database host ID.
     */
    fun connectGolden(username: String, password: String, activationCode: String) {
        if (uiState.value.isLoading || uiState.value.connected) return
        val cleanUsername = username.trim()
        val cleanCode = activationCode.trim().uppercase()
        if (cleanUsername.isBlank() || password.isBlank() || cleanCode.isBlank()) {
            uiState.value = uiState.value.copy(
                error = "Enter your Xtream username, password and GOLDEN activation code."
            )
            return
        }

        val profileId = uiState.value.activeProfileId
        val ticket = ++deliveryGeneration
        fun valid() = ticket == deliveryGeneration && uiState.value.activeProfileId == profileId
        loginJob?.cancel()
        // Publish loading immediately; a second tap or remote poll cannot start another login.
        uiState.value = uiState.value.copy(
                isLoading = true,
                loadingMessage = getApplication<Application>().getString(R.string.golden_loading_validate),
                error = null,
                testResult = null
            )
        loginJob = viewModelScope.launch {
            try {
                val excludedHostIds = linkedSetOf<Int>()
                var connectedCredentials: XtreamCredentials? = null
                var lastHostError: Exception? = null
                var attempts = 0
                var packageName = ""
                var packageStartDate = ""
                var packageExpiryDate = ""
                var packageValidityDays = 0
                var selectedHostName = ""
                var selectedHostRole = ""
                var maxConnections = 0
                var activeConnections: Int? = null
                var clientVerificationRequired = false
                var verificationTicket = ""

                while (attempts < 20 && connectedCredentials == null) {
                    if (!valid()) return@launch
                    attempts += 1
                    uiState.value = uiState.value.copy(
                        loadingMessage = if (excludedHostIds.isEmpty()) {
                            getApplication<Application>().getString(R.string.golden_loading_validate)
                        } else {
                            getApplication<Application>().getString(R.string.golden_loading_backup)
                        }
                    )
                    val resolvedHost = withContext(Dispatchers.IO) {
                        val payload = JSONObject()
                            .put("username", cleanUsername)
                            .put("password", password)
                            .put("activation_code", cleanCode)
                            .put("direct_auth_v1", true)
                            .put("verification_report_v1", true)
                            .put("excluded_host_ids", JSONArray().apply {
                                excludedHostIds.forEach { put(it) }
                            })
                        val requestBody = payload.toString()
                            .toRequestBody("application/json; charset=utf-8".toMediaType())
                        val request = Request.Builder()
                            .url(BuildConfig.GOLDEN_PANEL_API + "?route=resolve")
                            .post(requestBody)
                            .header("Accept", "application/json")
                            .build()

                        goldenPanelClient.newCall(request).consumeCancellable { response ->
                            val responseText = response.body?.string().orEmpty()
                            val result = runCatching { JSONObject(responseText.trim().removePrefix("\uFEFF").trim()) }
                                .getOrElse {
                                    throw IllegalStateException("رد غير مقروء من لوحة GOLDEN (HTTP ${response.code}).")
                                }

                            if (!response.isSuccessful || !result.optBoolean("ok")) {
                                val apiError = result.optString("error", "unknown")
                                if (apiError == "no_available_hosts" && lastHostError != null) throw lastHostError!!
                                throw IllegalStateException(
                                    when (apiError) {
                                        "xtream_http_403" -> "السيرفر رفض اتصال اللوحة (HTTP 403). راجع مزود الخدمة وإعدادات توافق الهوست."
                                        "xtream_timeout" -> "انتهت مهلة اتصال اللوحة بسيرفر الاشتراك."
                                        "app_update_required" -> "يلزم تحديث التطبيق لدعم طريقة الاتصال المحددة."
                                        "invalid_activation_code" -> getApplication<Application>().getString(R.string.golden_error_invalid_code)
                                        "subscription_expired" -> getApplication<Application>().getString(R.string.golden_error_expired)
                                        "subscription_disabled" -> getApplication<Application>().getString(R.string.golden_error_disabled)
                                        "no_enabled_hosts" -> getApplication<Application>().getString(R.string.golden_error_no_hosts)
                                        "no_available_hosts" -> getApplication<Application>().getString(R.string.golden_error_no_available_hosts)
                                        "xtream_auth_failed_on_assigned_hosts" ->
                                            getApplication<Application>().getString(R.string.golden_error_xtream_auth)
                                        "database_unavailable" -> getApplication<Application>().getString(R.string.golden_error_database)
                                        else -> getApplication<Application>().getString(R.string.golden_error_unknown)
                                    }
                                )
                            }

                            val verification = result.optString("verification", "panel_verified")
                            if (verification !in setOf("panel_verified", "client_required")) throw IllegalStateException("طريقة تحقق غير مدعومة.")
                            clientVerificationRequired = verification == "client_required"
                            verificationTicket = result.optString("verification_ticket", "")
                            val hostId = result.optInt("host_id", 0)
                            val hostUrl = ProviderLinks.credentials(result.optString("server_url"), cleanUsername, password).serverUrl
                            com.goldeniptv.player.data.network.ServerCompatibility.configure(hostUrl, result.optJSONObject("compatibility"))
                            val hostName = result.optString("host_name", "GOLDEN")
                            val packageInfo = result.optJSONObject("package")
                            packageName = packageInfo?.optString("name").orEmpty()
                            packageStartDate = packageInfo?.optString("start_date").orEmpty()
                            packageExpiryDate = packageInfo?.optString("expiry_date").orEmpty()
                            packageValidityDays = packageInfo?.optInt("validity_days", 0) ?: 0
                            selectedHostName = hostName
                            selectedHostRole = result.optString("host_role", "")
                            maxConnections = result.optInt("max_connections", packageInfo?.optInt("max_connections", 0) ?: 0)
                            activeConnections = listOf("active_connections", "active_cons", "connections_active", "online_connections")
                                .firstNotNullOfOrNull { key ->
                                    if (result.has(key) && !result.isNull(key)) result.optInt(key).takeIf { it >= 0 }
                                    else if (packageInfo?.has(key) == true && packageInfo.isNull(key).not()) packageInfo.optInt(key).takeIf { it >= 0 }
                                    else null
                                }
                            if (hostId <= 0 || hostUrl.isBlank()) {
                                throw IllegalStateException("The GOLDEN panel returned incomplete host information.")
                            }
                            Triple(hostId, hostUrl, hostName)
                        }
                    }

                    if (!valid()) return@launch
                    val credentials = XtreamCredentials(
                        serverUrl = resolvedHost.second,
                        username = cleanUsername,
                        password = password
                    )
                    val reportTicket = verificationTicket
                    val authOutcome = java.util.concurrent.atomic.AtomicReference("not_confirmed")
                    var catalogueOutcome = "not_checked"
                    suspend fun verifyOnDevice(): XtreamAccount {
                        try {
                            val account = repository.testXtream(credentials, requireExplicitAuth = clientVerificationRequired)
                            authOutcome.set(if (account.explicitlyVerified) "ok" else "not_confirmed")
                            return account
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (failure: Exception) { authOutcome.set("failed"); throw failure }
                    }
                    try {
                        uiState.value = uiState.value.copy(
                            loadingMessage = getApplication<Application>().getString(R.string.golden_loading_catalogue)
                        )
                        // The panel authenticated this host. Fetch account metadata concurrently
                        // with its catalogue; still reject invalid/expired accounts.
                        var missing = emptyList<MediaKind>()
                        val key = SubscriptionCatalogueCache.identity(profileId,credentials)
                        val (xtreamAccount, library, cached) = kotlinx.coroutines.coroutineScope {
                            if (clientVerificationRequired) {
                                // A panel-approved route is not an authenticated account.
                                // Do not read cache, fetch catalogue, or publish login until Xtream confirms it.
                                val account = verifyOnDevice()
                                val cached = catalogueCache.read(profileId,key)
                                val library = cached?.items ?: repository.loadXtreamLibraryAfterPanelAuthentication(credentials) { missing = it }
                                Triple(account,library,cached)
                            } else {
                                val accountTask = async { verifyOnDevice() }
                                val cached = catalogueCache.read(profileId,key)
                                val catalogueTask = async { cached?.items ?: repository.loadXtreamLibraryAfterPanelAuthentication(credentials) { missing = it } }
                                Triple(accountTask.await(),catalogueTask.await(),cached)
                            }
                        }
                        catalogueOutcome = if (cached != null) "cache" else if (missing.isNotEmpty()) "partial" else "loaded"
                        if (!valid()) return@launch
                        val names = missing.joinToString("، ") {
                            when (it) {
                                MediaKind.LIVE -> "البث المباشر"
                                MediaKind.MOVIE -> "الأفلام"
                                else -> "المسلسلات"
                            }
                        }
                        val activeProfile = uiState.value.profiles.firstOrNull {
                            it.id == profileId
                        } ?: UserProfile(
                            id = profileId,
                            name = "Main Profile",
                            isDefault = profileId == "default"
                        )
                        val updatedProfile = activeProfile.copy(activationCode = cleanCode,
                            username = cleanUsername, password = password)
                        val (profiles, savedSources) = withContext(Dispatchers.IO) {
                            if (updatedProfile != activeProfile) vault.saveProfile(updatedProfile)
                            vault.setActiveSource("")
                            vault.readProfiles() to vault.readSources()
                        }
                        if (!valid()) return@launch
                        val nextState = uiState.value.copy(
                            profiles = profiles,
                            remoteSession = false,
                            connected = true,
                            isLoading = false,
                            loadingMessage = null,
                            items = library,
                            epgPrograms = emptyList(),
                            partialNotice = if (missing.isEmpty()) null else
                                "تعذر تحميل $names. تقدر تعيد تحديث القوائم من الإعدادات.",
                            sourceName = "GOLDEN · ${resolvedHost.third}",
                            subscriptionName = packageName,
                            subscriptionStartDate = xtreamAccount.createdAt
                                .takeIf { it.isNotBlank() && it != "0" && it != "null" }
                                ?.let(::formatXtreamDate)
                                ?.takeIf { it.isNotBlank() }
                                ?: packageStartDate,
                            subscriptionExpiryDate = xtreamAccount.expiresAt
                                .takeIf { it.isNotBlank() && it != "0" && it != "null" }
                                ?.let(::formatXtreamDate).orEmpty(),
                            subscriptionValidityDays = packageValidityDays,
                            resolvedHostName = selectedHostName,
                            resolvedHostRole = selectedHostRole,
                            allowedConnections = xtreamAccount.maxConnections
                                .takeIf { it > 0 } ?: maxConnections,
                            activeConnections = xtreamAccount.activeConnections
                                ?: activeConnections,
                            xtreamUsername = xtreamAccount.username,
                            xtreamStatus = xtreamAccount.status,
                            xtreamCreatedAt = xtreamAccount.createdAt,
                            xtreamIsTrial = xtreamAccount.isTrial,
                            savedSources = savedSources,
                            activeSourceId = "",
                            activeTab = "HOME",
                            error = null
                        )
                        if (!valid()) return@launch
                        vault.setResumeMode(profileId, "manual")
                        connectedCredentials = credentials
                        activeXtreamCredentials = credentials
                        observeExpiry(credentials,xtreamAccount,false)
                        activeGoldenHostId = resolvedHost.first
                        activeEpgUrl = credentials.serverUrl.trimEnd('/').toHttpUrlOrNull()?.newBuilder()
                            ?.addPathSegment("xmltv.php")
                            ?.addQueryParameter("username", credentials.username)
                            ?.addQueryParameter("password", credentials.password)?.build()?.toString().orEmpty()
                        directSession = false
                        activeCacheKey=key
                        activeCacheUpdatedAt=cached?.savedAt ?: if(missing.isEmpty())System.currentTimeMillis() else 0L
                        activePlaylistUrl=""
                        lastAutoRefresh = -120_000L
                        if(cached==null&&library.isNotEmpty())saveCatalogue(profileId,key,library,activeCacheUpdatedAt)
                        uiState.value = nextState
                        sendVerificationReport(reportTicket, authOutcome.get(), catalogueOutcome, "none")
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (hostError: Exception) {
                        if (!valid()) return@launch
                        val outcome = authOutcome.get()
                        sendVerificationReport(reportTicket, outcome,
                            if (outcome == "ok") { if (catalogueOutcome == "not_checked") "failed" else catalogueOutcome } else "not_checked",
                            verificationReason(hostError))
                        excludedHostIds.add(resolvedHost.first)
                        lastHostError = hostError
                        // Do not log request URLs, usernames, passwords or upstream response bodies.
                        android.util.Log.w("WAJED_LOGIN", "host=${resolvedHost.first} direct=$clientVerificationRequired failure=${hostError.javaClass.simpleName}")
                        uiState.value = uiState.value.copy(
                            loadingMessage = getApplication<Application>().getString(R.string.golden_loading_backup)
                        )
                    }
                }

                if (connectedCredentials == null) {
                    throw (lastHostError ?: IllegalStateException("No working host is available for this GOLDEN subscription."))
                }
                // Register this installation only after GOLDEN activation and
                // Xtream sign-in have both succeeded. Registration is best-effort
                // and must never block or fail the user's media sign-in.
                if (valid()) runCatching { GoldenDeviceRegistrar.registerWithActivationCode(getApplication<Application>(), cleanCode) }

                // Keep the resolved Xtream credentials in memory for playback/series.
                // They are not saved as a reusable host login; each fresh sign-in must
                // pass the activation-code check again.
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (!valid()) return@launch
                uiState.value = uiState.value.copy(
                    isLoading = false,
                    loadingMessage = null,
                    error = error.message ?: "Unable to sign in through GOLDEN."
                )
            }
        }
    }

    fun connectM3u(playlistUrl: String, epgUrl: String, rememberAccount: Boolean = true) {
        activeGoldenHostId = null
        if (playlistUrl.isBlank()) {
            uiState.value = uiState.value.copy(error = "Enter your M3U playlist URL.")
            return
        }
        resetRequests()
        val generation = deliveryGeneration
        val profile = uiState.value.activeProfileId
        fun valid() = generation == deliveryGeneration && uiState.value.activeProfileId == profile
        loginJob = viewModelScope.launch {
            uiState.value = uiState.value.copy(isLoading = true, error = null, testResult = null)
            try {
                val normalizedPlaylist = playlistUrl.trim()
                val library = repository.connectM3u(normalizedPlaylist)
                if (!valid()) return@launch
                val guideUrl = epgUrl.trim()
                val sourceId = sourceId("M3U", normalizedPlaylist, "")
                val savedSources = withContext(Dispatchers.IO) {
                    if (rememberAccount) {
                        vault.saveSource(
                            SavedSource(
                            id = sourceId,
                            name = normalizedPlaylist.substringAfterLast('/').ifBlank { "M3U Playlist" },
                            type = "M3U",
                            playlistUrl = normalizedPlaylist,
                            epgUrl = guideUrl
                            )
                        )
                    } else vault.setActiveSource("")
                    vault.readSources()
                }
                if (!valid()) return@launch
                directSession = true
                activeEpgUrl = guideUrl
                activePlaylistUrl = normalizedPlaylist
                activeXtreamCredentials = null
                activeGoldenHostId = null
                uiState.value = uiState.value.copy(
                    connected = true,
                    isLoading = false,
                    items = library,
                    epgPrograms = emptyList(),
                    guideStatus = null,
                    selectedItem = null, lastLiveItem = null, previousLiveItem = null, selectedSeries = null, episodes = emptyList(),
                    sourceName = "M3U Playlist",
                    savedSources = savedSources,
                    activeSourceId = if (rememberAccount) sourceId else "",
                    activeTab = "HOME",
                    error = null
                )
                // Guide failures cannot delay or undo a successful media login.
                if (activeEpgUrl.isNotBlank()) refreshEpg()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (!valid()) return@launch
                uiState.value = uiState.value.copy(isLoading = false, error = error.message ?: "Playlist could not be loaded.")
            }
        }
    }

    fun testXtream(server: String, username: String, password: String) {
        val credentials = runCatching { ProviderLinks.credentials(server, username, password) }.getOrNull()
        if (credentials == null) {
            uiState.value = uiState.value.copy(testResult = "Enter server, username and password first.")
            return
        }
        viewModelScope.launch {
            uiState.value = uiState.value.copy(isTestingConnection = true, testResult = null, error = null)
            val result = runCatching { repository.testXtream(credentials) }
            uiState.value = uiState.value.copy(
                isTestingConnection = false,
                testResult = result.fold(
                    onSuccess = { "Connection successful · ${it.status}" },
                    onFailure = { it.message ?: "Connection test failed." }
                )
            )
        }
    }

    fun testM3u(playlistUrl: String) {
        if (playlistUrl.isBlank()) {
            uiState.value = uiState.value.copy(testResult = "Enter an M3U URL first.")
            return
        }
        viewModelScope.launch {
            uiState.value = uiState.value.copy(isTestingConnection = true, testResult = null, error = null)
            val result = runCatching { repository.connectM3u(playlistUrl.trim()) }
            uiState.value = uiState.value.copy(
                isTestingConnection = false,
                testResult = result.fold(
                    onSuccess = { "Playlist reachable · ${it.size} entries" },
                    onFailure = { it.message ?: "Playlist test failed." }
                )
            )
        }
    }

    fun selectSavedSource(id: String) {
        uiState.value = uiState.value.copy(
            error = "Direct saved-source login is disabled. Sign in using your GOLDEN activation code."
        )
    }

    fun deleteSavedSource(id: String) {
        vault.deleteSource(id)
        uiState.value = uiState.value.copy(
            savedSources = vault.readSources(),
            activeSourceId = vault.activeSourceId()
        )
    }

    fun refreshEpg() {
        if (guideJob?.isActive == true || !uiState.value.connected) return
        val url = activeEpgUrl
        if (url.isBlank()) {
            uiState.value = uiState.value.copy(guideStatus = "المصدر لا يوفّر رابط دليل البرامج")
            return
        }
        val generation = deliveryGeneration
        val profile = uiState.value.activeProfileId
        fun valid() = generation == deliveryGeneration && uiState.value.activeProfileId == profile &&
            uiState.value.connected && activeEpgUrl == url
        guideJob = viewModelScope.launch {
            uiState.value = uiState.value.copy(guideStatus = "جارٍ تحميل دليل البرامج…")
            try {
                val programs = repository.loadEpg(url)
                if (valid()) uiState.value = uiState.value.copy(
                    epgPrograms = programs.ifEmpty { uiState.value.epgPrograms },
                    guideStatus = if (programs.isEmpty()) "لا توجد برامج جديدة" else null)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (valid()) uiState.value = uiState.value.copy(
                    guideStatus = "تعذر تحميل الدليل. اضغط تحديث للمحاولة مرة أخرى.")
            }
        }
    }

    private var playRequestGeneration = 0L

    fun setTab(tab: String) {
        playRequestGeneration++
        uiState.value = uiState.value.copy(activeTab = tab)
        if (tab == "HISTORY") refreshHistory()
        if (tab == "EPG" && uiState.value.epgPrograms.isEmpty()) refreshEpg()
    }

    // Do not attribute saved items from another server/account to the current host.
    fun playbackReportHostId(item: MediaItem): Int? {
        val hostId = activeGoldenHostId ?: return null
        val credentials = activeXtreamCredentials ?: return null
        if (!uiState.value.connected || item.sourceKey != "${credentials.serverUrl}|${credentials.username}") return null
        val stream = item.streamUrl
        if (!stream.startsWith(credentials.serverUrl.trimEnd('/') + "/")) return null
        return hostId.takeIf { it > 0 }
    }

    fun playLive(item: MediaItem, visibleQueue: List<MediaItem>) {
        if (item.kind != MediaKind.LIVE) { play(item); return }
        val candidates = visibleQueue.filter { it.kind == MediaKind.LIVE && it.streamUrl.isNotBlank() }
        val index = candidates.indexOfFirst { sameChannel(it, item) }
        liveQueue = if (index >= 0) candidates else listOf(item)
        liveQueueIndex = index.coerceAtLeast(0)
        openLive(item)
    }

    private fun sameChannel(a: MediaItem, b: MediaItem) =
        a.id == b.id && a.sourceKey == b.sourceKey && a.kind == b.kind

    private fun openLive(item: MediaItem) {
        playRequestGeneration++
        val state = uiState.value
        val last = state.lastLiveItem
        val previous = when {
            last == null || last.sourceKey != item.sourceKey -> null
            !sameChannel(last, item) -> last
            else -> state.previousLiveItem
        }
        uiState.value = state.copy(selectedItem = item, lastLiveItem = item, previousLiveItem = previous,
            resumePositionMs = 0L, error = null)
    }

    fun zapLive(direction: Int) {
        val state = uiState.value
        val current = state.selectedItem ?: return
        if (!state.connected || current.kind != MediaKind.LIVE) return
        val index = liveQueueIndex.takeIf { it in liveQueue.indices && sameChannel(liveQueue[it], current) }
            ?: liveQueue.indexOfFirst { sameChannel(it, current) }
        val (source, hidden) = hiddenForCatalogue(state)
        val locked = state.parentalEnabled && !state.parentalUnlocked
        val next = LiveChannelPolicy.nextVisible(index, liveQueue.size, direction) { candidate ->
            val item = liveQueue[candidate]
            (hidden.isEmpty() || item.sourceKey != source || PlayerPreferences.categoryPreferenceKey(item) !in hidden) &&
                (!locked || (!isRestrictedCategory(item.category) && !isRestrictedCategory(item.title)))
        } ?: return
        liveQueueIndex = next
        openLive(liveQueue[next])
    }

    fun play(item: MediaItem) {
        // Non-catalogue entry points (guide, search) use the current visible package.
        val current = uiState.value
        if (current.parentalEnabled && !current.parentalUnlocked &&
            (isRestrictedCategory(item.title) || isRestrictedCategory(item.category) ||
                (item.kind == MediaKind.EPISODE && item.parentSeriesId.isNotBlank() &&
                    current.items.any { it.kind == MediaKind.SERIES && it.sourceKey == item.sourceKey && it.id == item.parentSeriesId &&
                        (isRestrictedCategory(it.title) || isRestrictedCategory(it.category)) }))) return
        if (item.kind == MediaKind.LIVE) {
            playLive(item, visibleLiveChannels().filter { it.sourceKey == item.sourceKey && it.categoryKey == item.categoryKey })
            return
        }
        liveQueue = emptyList()
        liveQueueIndex = -1
        val request = ++playRequestGeneration
        viewModelScope.launch {
            val profileId = uiState.value.activeProfileId
            var target = item
            var episodeList = uiState.value.episodes
            if (item.kind == MediaKind.EPISODE && episodeList.none { it.id == item.id && it.sourceKey == item.sourceKey }) {
                val credentials = activeXtreamCredentials ?: return@launch
                if (item.sourceKey != "${credentials.serverUrl}|${credentials.username}") return@launch
                val current = uiState.value
                val visible = withContext(Dispatchers.Default) { filterCatalogue(current.items, current) }
                val series = resumeParentSeries(item, visible) ?: run {
                    if (request == playRequestGeneration) uiState.value = uiState.value.copy(error = "افتح المسلسل من المكتبة لاستكمال هذه الحلقة القديمة.")
                    return@launch
                }
                try {
                    episodeList = repository.loadSeriesEpisodes(credentials, series.id)
                    target = episodeList.singleOrNull { it.id == item.id } ?: run {
                        if (request == playRequestGeneration) uiState.value = uiState.value.copy(error = "الحلقة غير متاحة في اشتراكك الحالي.")
                        return@launch
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) {
                    if (request == playRequestGeneration) uiState.value = uiState.value.copy(error = "تعذر تحميل الحلقة. افتح المسلسل وحاول مجدداً.")
                    return@launch
                }
            }
            val savedPosition = withContext(Dispatchers.IO) { repository.getProgress(target, profileId) }
            if (request != playRequestGeneration || uiState.value.activeProfileId != profileId || !uiState.value.connected) return@launch
            uiState.value = uiState.value.copy(
                selectedItem = target,
                episodes = episodeList,
                resumePositionMs = savedPosition,
                error = null
            )
        }
    }

    fun saveProgress(item: MediaItem, positionMs: Long, durationMs: Long) {
        if (durationMs > 0L && positionMs >= 0L) {
            val profileId = uiState.value.activeProfileId
            viewModelScope.launch {
                progressWrites.withLock {
                    withContext(Dispatchers.IO) { repository.saveProgress(item, positionMs, durationMs, profileId) }
                }
                val entry = WatchHistoryEntry(item, positionMs, durationMs, System.currentTimeMillis())
                val current = uiState.value
                if (current.activeProfileId != profileId) return@launch
                val updated = (listOf(entry) + current.history.filterNot {
                    it.item.id == item.id && it.item.kind == item.kind && it.item.sourceKey == item.sourceKey
                }).take(100)
                uiState.value = current.copy(history = updated)
            }
        }
    }

    fun completePlayback(item: MediaItem) {
        if (item.kind != MediaKind.EPISODE) { clearProgress(item); return }
        val profileId = uiState.value.activeProfileId
        viewModelScope.launch {
            progressWrites.withLock { repository.markWatched(item, profileId) }
            if (uiState.value.activeProfileId == profileId) {
                uiState.value = uiState.value.copy(watchedEpisodeIds = uiState.value.watchedEpisodeIds + item.id)
                refreshHistory()
            }
        }
    }

    fun clearProgress(item: MediaItem) {
        val profileId = uiState.value.activeProfileId
        viewModelScope.launch {
            progressWrites.withLock { repository.removeHistory(item, profileId) }
            val current = uiState.value
            if (current.activeProfileId == profileId) {
                val updated = current.history.filterNot {
                    it.item.id == item.id &&
                    it.item.kind == item.kind &&
                    it.item.sourceKey == item.sourceKey
                }
                uiState.value = current.copy(history = updated, watchedEpisodeIds = if(item.kind == MediaKind.EPISODE) current.watchedEpisodeIds - item.id else current.watchedEpisodeIds)
            }
        }
    }

    fun closePlayer() {
        liveQueue = emptyList()
        liveQueueIndex = -1
        playRequestGeneration++
        uiState.value = uiState.value.copy(selectedItem = null, resumePositionMs = 0L)
    }

    suspend fun mediaDetails(item: MediaItem): com.goldeniptv.player.data.model.MediaDetails {
        val credentials = activeXtreamCredentials ?: return item.details
        if (item.sourceKey != "${credentials.serverUrl}|${credentials.username}") return item.details
        return try { repository.loadMediaDetails(credentials, item) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { item.details }
    }

    fun openSeries(item: MediaItem) = openSeriesForNotice(item, 0, 0)

    fun openSeriesForNotice(item: MediaItem, season: Int, episode: Int) {
        playRequestGeneration++
        episodeJob?.cancel()
        val credentials = activeXtreamCredentials ?: return
        val profile = uiState.value.activeProfileId
        uiState.value = uiState.value.copy(selectedSeries = item, isLoadingEpisodes = true,
            episodes = emptyList(), episodeError = null, watchedEpisodeIds = emptySet())
        episodeJob = viewModelScope.launch {
            try {
                val episodes = repository.loadSeriesEpisodes(credentials, item.id)
                val watched = repository.watchedEpisodeIds(episodes, profile)
                if (uiState.value.selectedSeries == item && activeXtreamCredentials == credentials && uiState.value.activeProfileId == profile) {
                    uiState.value = uiState.value.copy(episodes = episodes, isLoadingEpisodes = false, watchedEpisodeIds = watched)
                    if (season > 0 && episode > 0) {
                        episodes.singleOrNull { it.seasonNumber == season && it.episodeNumber == episode }?.let { play(it) }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (uiState.value.selectedSeries == item && activeXtreamCredentials == credentials)
                    uiState.value = uiState.value.copy(isLoadingEpisodes = false, episodeError = "تعذر تحميل الحلقات")
            }
        }
    }

    fun closeSeries() {
        episodeJob?.cancel()
        playRequestGeneration++
        uiState.value = uiState.value.copy(selectedSeries = null, episodes = emptyList(),
            isLoadingEpisodes = false, episodeError = null)
    }

    fun toggleFavorite(item: MediaItem) {
        val snapshot = uiState.value
        val profileId = snapshot.activeProfileId
        val key = favoriteKey(item)
        val wasFavorite = key in snapshot.favoriteKeys
        val shouldBeFavorite = !wasFavorite

        // Update the heart immediately; database work never blocks Compose input.
        uiState.value = snapshot.copy(
            favoriteKeys = if (shouldBeFavorite) snapshot.favoriteKeys + key else snapshot.favoriteKeys - key,
            favoriteItems = if (shouldBeFavorite) {
                (snapshot.favoriteItems.filterNot { favoriteKey(it) == key } + item)
            } else {
                snapshot.favoriteItems.filterNot { favoriteKey(it) == key }
            }
        )

        viewModelScope.launch {
            favoriteMutationMutex.withLock {
                runCatching {
                    withContext(Dispatchers.IO) {
                        repository.setFavorite(item, profileId, shouldBeFavorite)
                    }
                }.onFailure { error ->
                    val latest = uiState.value
                    // Roll back only if this request is still the latest visible choice.
                    if (latest.activeProfileId == profileId && (key in latest.favoriteKeys) == shouldBeFavorite) {
                        uiState.value = latest.copy(
                            favoriteKeys = if (wasFavorite) latest.favoriteKeys + key else latest.favoriteKeys - key,
                            favoriteItems = if (wasFavorite) {
                                (latest.favoriteItems.filterNot { favoriteKey(it) == key } + item)
                            } else {
                                latest.favoriteItems.filterNot { favoriteKey(it) == key }
                            },
                            error = error.message ?: "Could not update favorites. Please try again."
                        )
                    }
                }
            }
        }
    }

    fun favoriteKey(item: MediaItem): String {
        val profileId = uiState.value.activeProfileId
        val cacheKey = "$profileId|${item.sourceKey}|${item.kind}|${item.id}"
        favoriteKeyCache.get(cacheKey)?.let { return it }
        return run {
            val raw = if (profileId == "default") {
                "${item.sourceKey}|${item.kind}|${item.id}"
            } else {
                "$profileId|${item.sourceKey}|${item.kind}|${item.id}"
            }
            val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
            val digits = "0123456789abcdef"
            buildString(bytes.size * 2) {
                for (byte in bytes) {
                    val value = byte.toInt() and 255
                    append(digits[value ushr 4])
                    append(digits[value and 15])
                }
            }.also { favoriteKeyCache.put(cacheKey, it) }
        }
    }

    fun addProfile(name: String, avatarId: Int = 0) {
        val clean = name.trim()
        if (clean.isBlank()) return
        val profile = UserProfile(id = UUID.randomUUID().toString(), name = clean, avatarId = avatarId.coerceIn(0, 11))
        vault.saveProfile(profile)
        uiState.value = uiState.value.copy(profiles = vault.readProfiles())
    }

    fun createAndActivateProfile(name: String, avatarId: Int = 0) {
        activeGoldenHostId = null
        val clean = name.trim()
        if (clean.isBlank()) return
        require(avatarId in 0..11) { "Invalid avatar ID" }
        val profile = UserProfile(
            id = UUID.randomUUID().toString(),
            name = clean,
            avatarId = avatarId
        )
        resetRequests()
        activeXtreamCredentials = null
        activeEpgUrl = ""
        vault.saveProfile(profile)
        vault.setActiveProfile(profile.id)
        uiState.value = uiState.value.copy(
            profiles = vault.readProfiles(),
            activeProfileId = profile.id,
            connected = false, remoteSession = false,
            isLoading = false,
            error = null,
            items = emptyList(),
            favoriteKeys = emptySet(),
            favoriteItems = emptyList(),
            history = emptyList(),
            activeTab = "HOME"
        )
        observeProfile(profile.id)
        refreshHistory()
    }

    fun updateProfileDetails(id: String, name: String, avatarId: Int) {
        val clean = name.trim()
        if (clean.isBlank() || avatarId !in 0..11) return
        val profile = vault.readProfiles().firstOrNull { it.id == id } ?: return
        vault.saveProfile(profile.copy(name = clean, avatarId = avatarId))
        uiState.value = uiState.value.copy(profiles = vault.readProfiles())
    }

    fun updateProfileAvatar(id: String, avatarId: Int) {
        if (avatarId !in 0..11) return
        val profile = vault.readProfiles().firstOrNull { it.id == id } ?: return
        vault.saveProfile(profile.copy(avatarId = avatarId))
        uiState.value = uiState.value.copy(profiles = vault.readProfiles())
    }

    fun selectProfile(id: String) {
        val profile = uiState.value.profiles.firstOrNull { it.id == id } ?: return
        if (profile.id == uiState.value.activeProfileId && uiState.value.connected) return

        // A profile owns its own GOLDEN activation and Xtream credentials.
        // Never leave the previous profile's live session attached after switching.
        resetRequests()
        activeXtreamCredentials = null
        activeGoldenHostId = null
        activeEpgUrl = ""
        vault.setActiveProfile(profile.id)
        uiState.value = uiState.value.copy(
            connected = false, remoteSession = false,
            isLoading = false,
            loadingMessage = null,
            error = null,
            items = emptyList(),
            epgPrograms = emptyList(),
            selectedItem = null,
            lastLiveItem = null, previousLiveItem = null,
            selectedSeries = null,
            episodes = emptyList(),
            sourceName = "",
            subscriptionName = "",
            subscriptionStartDate = "",
            subscriptionExpiryDate = "",
            subscriptionValidityDays = 0,
            resolvedHostName = "",
            resolvedHostRole = "",
            allowedConnections = 0,
            activeConnections = null,
            activeProfileId = profile.id,
            favoriteKeys = emptySet(),
            favoriteItems = emptyList(),
            history = emptyList(),
            activeTab = "HOME"
        )
        observeProfile(profile.id)
        refreshHistory()

        if (profile.username.isNotBlank() &&
            profile.password.isNotBlank() &&
            profile.activationCode.isNotBlank()
        ) {
            connectGolden(profile.username, profile.password, profile.activationCode)
        } else reopenDelivery(silent = true)
    }

    fun deleteProfile(id: String) {
        vault.deleteProfile(id)
        val profiles = vault.readProfiles()
        val active = uiState.value.activeProfileId
        uiState.value = uiState.value.copy(profiles = profiles)
        if (profiles.none { it.id == active }) selectProfile("default")
    }

    fun restoreBackup(payload: GoldenBackupPayload) {
        resetRequests()
        activeXtreamCredentials = null
        activeGoldenHostId = null
        activeEpgUrl = ""
        vault.restoreBackup(payload)
        val profiles = vault.readProfiles()
        val activeProfile = vault.activeProfileId().takeIf { id -> profiles.any { it.id == id } } ?: "default"
        uiState.value = uiState.value.copy(
            connected = false, remoteSession = false,
            isLoading = false,
            error = null,
            items = emptyList(),
            epgPrograms = emptyList(),
            selectedItem = null,
            lastLiveItem = null, previousLiveItem = null,
            selectedSeries = null,
            episodes = emptyList(),
            sourceName = "",
            savedSources = vault.readSources(),
            activeSourceId = vault.activeSourceId(),
            profiles = profiles,
            activeProfileId = activeProfile,
            parentalUnlocked = false,
            favoriteKeys = emptySet(),
            favoriteItems = emptyList(),
            history = emptyList(),
            activeTab = "HOME"
        )
        observeProfile(activeProfile)
        refreshHistory()
    }

    fun setParentalPin(pin: String): Boolean = try {
        vault.setParentalPin(pin)
        uiState.value = uiState.value.copy(parentalPinSet = true, parentalEnabled = true, parentalUnlocked = false)
        true
    } catch (_: Exception) {
        false
    }

    fun setParentalEnabled(enabled: Boolean, pin: String): Boolean {
        if (!vault.hasParentalPin()) return false
        if (!vault.verifyParentalPin(pin)) return false
        vault.setParentalEnabled(enabled)
        uiState.value = uiState.value.copy(
            parentalEnabled = enabled,
            parentalUnlocked = false
        )
        return true
    }

    private var pinFailures = 0
    private var pinRetryAt = 0L
    fun unlockParental(pin: String): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now < pinRetryAt) return false
        val valid = vault.verifyParentalPin(pin)
        if (valid) {
            pinFailures = 0
            pinRetryAt = 0L
            uiState.value = uiState.value.copy(parentalUnlocked = true)
        } else if (++pinFailures >= 5) {
            pinFailures = 0
            pinRetryAt = now + 30_000L
        }
        return valid
    }

    fun lockParental() {
        uiState.value = uiState.value.copy(parentalUnlocked = false)
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory(uiState.value.activeProfileId)
            refreshHistory()
        }
    }

    fun clearHistoryForKind(kind: MediaKind) {
        val profileId = uiState.value.activeProfileId
        val kinds = if (kind == MediaKind.SERIES) listOf("SERIES", "EPISODE") else listOf(kind.name)
        viewModelScope.launch {
            try {
                repository.clearHistoryKinds(profileId, kinds)
                val refreshed = repository.getHistory(profileId)
                if (uiState.value.activeProfileId == profileId) {
                    uiState.value = uiState.value.copy(history = refreshed, historyClearStatus = "تم مسح سجل المشاهدة المحدد")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (uiState.value.activeProfileId == profileId) {
                    uiState.value = uiState.value.copy(historyClearStatus = "تعذر مسح السجل")
                }
            }
        }
    }

    // Refresh a signed-in catalogue without clearing the existing list on failure.
    fun refreshSettingsCatalogue() = refreshCatalogue(fullscreen = false)

    /** Keep automatic refresh invisible, rate-limited and separate from the explicit refresh button. */
    fun refreshAutomaticIfStale() {
        if(activeCacheKey!=null && System.currentTimeMillis()-activeCacheUpdatedAt>=30*60_000L &&
            (lastAutoRefresh<0 || android.os.SystemClock.elapsedRealtime()-lastAutoRefresh>=5*60_000L))refreshAutomaticCatalogue()
    }

    fun refreshAutomaticCatalogue(): Boolean {
        val elapsed=android.os.SystemClock.elapsedRealtime()
        val current=uiState.value
        if(!current.connected||current.isLoading||current.backgroundRefreshing||current.fullscreenCatalogueRefresh||current.selectedItem!=null||current.selectedSeries!=null||elapsed-lastAutoRefresh<120_000L)return false
        lastAutoRefresh=elapsed
        refreshCatalogue(fullscreen=false,automatic=true)
        return true
    }

    private fun refreshCatalogue(fullscreen: Boolean,automatic:Boolean=false) {
        val snapshot = uiState.value
        if (!snapshot.connected || snapshot.isLoading || snapshot.fullscreenCatalogueRefresh) return
        if (snapshot.backgroundRefreshing) {
            if (automatic) return
            catalogueRefreshJob?.cancel()
        }
        val credentials = activeXtreamCredentials
        val playlist = if (credentials == null) activePlaylistUrl.ifBlank {
            (snapshot.savedSources.firstOrNull { it.id == snapshot.activeSourceId }?.playlistUrl
                ?: snapshot.items.firstOrNull()?.sourceKey).orEmpty()
        } else ""
        val generation = deliveryGeneration
        if (credentials == null && !playlist.startsWith("http://") && !playlist.startsWith("https://")) {
            uiState.value = snapshot.copy(catalogueRefreshStatus = "لا يوجد مصدر متاح للتحديث")
            return
        }
        uiState.value = snapshot.copy(isLoading = !automatic, backgroundRefreshing = automatic, fullscreenCatalogueRefresh = fullscreen,
            loadingMessage = if (fullscreen) "جارٍ الاتصال بمصدر الاشتراك…" else null,
            catalogueRefreshStatus = if(automatic)null else "جارٍ تحديث القوائم")
        catalogueRefreshJob = viewModelScope.launch {
            fun sameSession(): Boolean {
                val current = uiState.value
                return current.connected && current.activeProfileId == snapshot.activeProfileId &&
                    activeXtreamCredentials == credentials && generation == deliveryGeneration
            }
            try {
                var missing = emptyList<MediaKind>()
                val items = if (credentials != null) {
                    val account=repository.testXtream(credentials)
                    if(sameSession()) observeExpiry(credentials,account,expiryManaged)
                    if (sameSession() && fullscreen) uiState.value = uiState.value.copy(
                        loadingMessage = getApplication<Application>().getString(R.string.golden_loading_catalogue))
                    val downloaded = repository.loadXtreamLibraryAfterPanelAuthentication(credentials) { missing = it }
                    withContext(Dispatchers.Default) { downloaded + snapshot.items.filter { it.kind in missing } }
                } else {
                    if (sameSession() && fullscreen) uiState.value = uiState.value.copy(
                        loadingMessage = "جارٍ تحميل القنوات والأفلام والمسلسلات…")
                    repository.connectM3u(playlist)
                }
                if (sameSession()) {
                    if(items.isNotEmpty() && missing.isEmpty()){
                        activeCacheUpdatedAt=System.currentTimeMillis()
                        val key=activeCacheKey ?: SubscriptionCatalogueCache.identity(snapshot.activeProfileId,credentials,playlist)
                        activeCacheKey=key
                        saveCatalogue(snapshot.activeProfileId,key,items,activeCacheUpdatedAt)
                    }
                    val published=withContext(Dispatchers.Default){if(items==snapshot.items)snapshot.items else items}
                    if(!sameSession())return@launch
                    uiState.value = if (items.isEmpty() && snapshot.items.isNotEmpty())
                        uiState.value.copy(isLoading = false, backgroundRefreshing = false, loadingMessage = null, catalogueRefreshStatus = if(automatic)null else "المصدر أعاد قائمة فارغة؛ تم الاحتفاظ بالقوائم الحالية")
                    else uiState.value.copy(
                        items = published, isLoading = false, backgroundRefreshing = false, loadingMessage = if (fullscreen) "جارٍ تجهيز المحتوى للعرض…" else null, catalogueRefreshStatus = if(automatic)null else if (missing.isEmpty())
                            "تم تحديث القوائم: ${items.size} عنصر" else "تم تحديث الأقسام المتاحة والاحتفاظ بالأقسام التي تعذر تحميلها"
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (sameSession()) uiState.value = uiState.value.copy(
                    isLoading = false, backgroundRefreshing = false, loadingMessage = null, catalogueRefreshStatus = if(automatic)null else "تعذر التحديث؛ تم الاحتفاظ بالقوائم الحالية"
                )
            }
        }
    }

    fun removeHistory(item: MediaItem) {
        viewModelScope.launch {
            repository.removeHistory(item, uiState.value.activeProfileId)
            refreshHistory()
        }
    }

    /** Reload the active provider without logging out or deleting the current catalogue. */
    fun restartSession() {
        refreshCatalogue(fullscreen = true)
    }

    /** Keep the splash visible until the new catalogue index is ready. */
    fun finishRestartRefresh() {
        val current = uiState.value
        if (current.fullscreenCatalogueRefresh && !current.isLoading) {
            uiState.value = current.copy(fullscreenCatalogueRefresh = false, loadingMessage = null)
        }
    }

    fun disconnect() {
        vault.setResumeMode(uiState.value.activeProfileId, "disabled")
        resetRequests()
        activeXtreamCredentials = null
        activeGoldenHostId = null
        activeEpgUrl = ""
        uiState.value = uiState.value.copy(
            connected = false, remoteSession = false,
            isLoading = false,
            error = null,
            items = emptyList(),
            epgPrograms = emptyList(),
            selectedItem = null,
            lastLiveItem = null, previousLiveItem = null,
            selectedSeries = null,
            episodes = emptyList(),
            activeTab = "HOME",
            sourceName = "",
            subscriptionName = "",
            subscriptionStartDate = "",
            subscriptionExpiryDate = "",
            subscriptionValidityDays = 0,
            resolvedHostName = "",
            resolvedHostRole = "",
            allowedConnections = 0,
            activeConnections = null,
            xtreamUsername = "",
            xtreamStatus = "",
            xtreamCreatedAt = "",
            xtreamIsTrial = false,
            parentalUnlocked = false
        )
    }

    private fun hiddenForCatalogue(state: GoldenUiState): Pair<String, Set<String>> {
        val source = state.items.firstOrNull()?.sourceKey.orEmpty()
        return source to PlayerPreferences.hiddenCategories(getApplication<Application>(), state.activeProfileId, source)
    }

    private fun applyHiddenCategories(items: List<MediaItem>, state: GoldenUiState): List<MediaItem> {
        val (source, hidden) = hiddenForCatalogue(state)
        if (hidden.isEmpty()) return items
        return items.filterNot { it.sourceKey == source && PlayerPreferences.categoryPreferenceKey(it) in hidden }
    }

    fun configurableCategories(): List<MediaItem> {
        val state = uiState.value
        return if (state.parentalEnabled && !state.parentalUnlocked) {
            state.items.filterNot { isRestrictedCategory(it.category) || isRestrictedCategory(it.title) }
        } else state.items
    }

    // Called with an immutable snapshot. Never read Compose state from a worker.
    internal fun prepareCatalogue(state: GoldenUiState, liveSort: LiveSort): CatalogueIndex {
        val visible = filterCatalogue(state.items, state)
        return CatalogueIndex(visible, liveSort != LiveSort.SOURCE, liveSort == LiveSort.NAME_DESC)
    }

    private fun filterCatalogue(items: List<MediaItem>, state: GoldenUiState): List<MediaItem> {
        val visible = applyHiddenCategories(items, state)
        return if (state.parentalEnabled && !state.parentalUnlocked) {
            visible.filterNot { isRestrictedCategory(it.category) || isRestrictedCategory(it.title) }
        } else visible
    }

    internal fun visibleFavorites(state: GoldenUiState) = filterCatalogue(state.favoriteItems, state)

    fun visibleHistory(): List<WatchHistoryEntry> {
        val state = uiState.value
        val (source, hidden) = hiddenForCatalogue(state)
        val visible = if (hidden.isEmpty()) state.history else state.history.filterNot {
            it.item.sourceKey == source && PlayerPreferences.categoryPreferenceKey(it.item) in hidden
        }
        return if (state.parentalEnabled && !state.parentalUnlocked) {
            visible.filterNot { isRestrictedCategory(it.item.category) || isRestrictedCategory(it.item.title) }
        } else visible
    }

    fun visibleEpgPrograms(): List<EpgProgram> {
        val state = uiState.value
        return if (state.parentalEnabled && !state.parentalUnlocked) {
            state.epgPrograms.filterNot { isRestrictedCategory(it.title) || isRestrictedCategory(it.description) }
        } else state.epgPrograms
    }

    internal fun playbackEpg(state: GoldenUiState, epgId: String): List<EpgProgram> {
        if (epgId.isBlank()) return emptyList()
        val locked = state.parentalEnabled && !state.parentalUnlocked
        return state.epgPrograms.asSequence()
            .filter { it.channelId == epgId }
            .filterNot { locked && (isRestrictedCategory(it.title) || isRestrictedCategory(it.description)) }
            .sortedBy { it.startEpochMs }.toList()
    }

    fun visibleLiveChannels(): List<MediaItem> {
        val state = uiState.value
        val channels = applyHiddenCategories(state.items.filter { it.kind == MediaKind.LIVE }, state)
        return if (state.parentalEnabled && !state.parentalUnlocked) {
            channels.filterNot { isRestrictedCategory(it.category) || isRestrictedCategory(it.title) }
        } else channels
    }

    private fun observeProfile(profileId: String) {
        favoritesJob?.cancel()
        favoritesJob = viewModelScope.launch {
            repository.favoriteItems(profileId).collectLatest { favorites ->
                if (uiState.value.activeProfileId != profileId) return@collectLatest
                uiState.value = uiState.value.copy(
                    favoriteKeys = favorites.keys,
                    favoriteItems = favorites.items
                )
            }
        }
    }

    private fun refreshHistory() {
        viewModelScope.launch {
            val profile = uiState.value.activeProfileId
            val history = progressWrites.withLock { withContext(Dispatchers.IO) { repository.getHistory(profile) } }
            if (uiState.value.activeProfileId == profile) uiState.value = uiState.value.copy(history = history)
        }
    }

    private fun formatXtreamDate(raw: String): String {
        val value = raw.trim()
        if (value.isBlank() || value.equals("null", true)) return ""
        val epoch = value.toLongOrNull() ?: return value
        if (epoch <= 0L) return ""
        val millis = if (epoch < 10_000_000_000L) epoch * 1000L else epoch
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            .format(java.util.Date(millis))
    }

    private fun sourceId(type: String, endpoint: String, username: String): String {
        val raw = "$type|$endpoint|$username"
        return MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
            .joinToString("") { byte -> "%02x".format(byte) }
            .take(24)
    }

    private val restrictedTerms = listOf("adult", "xxx", "18+", "18 plus", "porn", "hentai", "erotic", "بالغ", "إباحي")
    private fun isRestrictedCategory(value: String): Boolean {
        val text = value.lowercase()
        return restrictedTerms.any { text.contains(it) }
    }
}


