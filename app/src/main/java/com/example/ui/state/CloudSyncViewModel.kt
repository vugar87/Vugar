package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.authStateFlow
import com.example.data.local.KadroDao
import com.example.data.local.ThemePreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SyncStatus {
    SIGNED_OUT,
    IDLE,
    SYNCING,
    SYNCED,
    ERROR
}

data class CloudSyncUiState(
    val isSignedIn: Boolean = false,
    val userEmail: String? = null,
    val userDisplayName: String? = null,
    val userUid: String? = null,
    val shareId: String? = null,
    val shareEnabled: Boolean = true,
    val viewerBaseUrl: String = "",
    val lastSyncMillis: Long? = null,
    val status: SyncStatus = SyncStatus.SIGNED_OUT,
    val errorMessage: String? = null,
    val isBusy: Boolean = false
) {
    val shareUrl: String?
        get() {
            val id = shareId?.takeIf { it.isNotBlank() } ?: return null
            val base = viewerBaseUrl.trim().trimEnd('/')
            return if (base.startsWith("http://") || base.startsWith("https://")) {
                "$base/?board=$id"
            } else {
                null
            }
        }
}

@OptIn(FlowPreview::class)
class CloudSyncViewModel(
    private val dao: KadroDao,
    private val preferences: ThemePreferences,
    private val cloudRepository: CloudSyncRepository,
    private val authProvider: () -> FirebaseAuth = { Firebase.auth }
) : ViewModel() {

    private val auth: FirebaseAuth by lazy { authProvider() }

    private fun authOrNull(): FirebaseAuth? = try {
        auth
    } catch (e: Exception) {
        Log.w("CloudSyncVM", "Firebase Auth unavailable: ${e.message}")
        null
    }

    private val _uiState = MutableStateFlow(CloudSyncUiState())
    val uiState: StateFlow<CloudSyncUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var activeSessionJob: Job? = null
    private var activeUid: String? = null

    init {
        viewModelScope.launch {
            combine(
                preferences.cloudShareId,
                preferences.cloudShareEnabled,
                preferences.cloudViewerBaseUrl,
                preferences.lastCloudSyncMillis
            ) { shareId, enabled, baseUrl, lastSync ->
                Quad(shareId, enabled, baseUrl, lastSync)
            }.collect { (shareId, enabled, baseUrl, lastSync) ->
                _uiState.update { current ->
                    current.copy(
                        shareId = shareId ?: current.shareId,
                        shareEnabled = enabled,
                        viewerBaseUrl = baseUrl,
                        lastSyncMillis = lastSync
                    )
                }
            }
        }

        viewModelScope.launch {
            val firebaseAuth = withContext(Dispatchers.IO) { authOrNull() }
            if (firebaseAuth == null) {
                _uiState.update { it.copy(status = SyncStatus.SIGNED_OUT, errorMessage = null) }
                return@launch
            }
            firebaseAuth.authStateFlow().collect { user ->
                if (user == null || user.uid.isBlank()) {
                    stopSession()
                    _uiState.update {
                        it.copy(
                            isSignedIn = false,
                            userEmail = null,
                            userDisplayName = null,
                            userUid = null,
                            status = SyncStatus.SIGNED_OUT,
                            errorMessage = null,
                            isBusy = false
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isSignedIn = true,
                            userEmail = user.email,
                            userDisplayName = user.displayName,
                            userUid = user.uid,
                            errorMessage = null
                        )
                    }
                    if (activeUid != user.uid) {
                        startSessionForUser(user.uid)
                    }
                }
            }
        }
    }

    private fun stopSession() {
        activeSessionJob?.cancel()
        activeSessionJob = null
        activeUid = null
    }

    private fun startSessionForUser(uid: String) {
        stopSession()
        activeUid = uid
        activeSessionJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.update { it.copy(status = SyncStatus.SYNCING, errorMessage = null) }
                val preferredShareId = preferences.cloudShareId.first()
                val preferredEnabled = preferences.cloudShareEnabled.first()
                val metaResult = cloudRepository.ensureOwnerMeta(preferredShareId, preferredEnabled)
                val meta = metaResult.getOrElse { error ->
                    _uiState.update {
                        it.copy(
                            status = SyncStatus.ERROR,
                            errorMessage = friendlyError(error)
                        )
                    }
                    return@launch
                }
                preferences.setCloudShareId(meta.shareId)
                preferences.setCloudShareEnabled(meta.shareEnabled)
                _uiState.update {
                    it.copy(
                        shareId = meta.shareId,
                        shareEnabled = meta.shareEnabled,
                        status = SyncStatus.IDLE
                    )
                }

                // Observe local Room data and auto-sync debounced changes to Firestore
                combine(
                    dao.observeMembers(),
                    dao.observeAllNonZeroEntries()
                ) { members, entries -> members to entries }
                    .debounce(1500L)
                    .collect { (members, entries) ->
                        if (auth.currentUser?.uid != uid) return@collect
                        if (members.isEmpty()) return@collect
                        val currentShareId = _uiState.value.shareId ?: meta.shareId
                        val currentEnabled = _uiState.value.shareEnabled
                        _uiState.update { it.copy(status = SyncStatus.SYNCING, errorMessage = null) }
                        val res = cloudRepository.syncBoardSnapshot(
                            shareId = currentShareId,
                            shareEnabled = currentEnabled,
                            members = members,
                            allEntries = entries
                        )
                        if (res.isSuccess) {
                            val now = System.currentTimeMillis()
                            preferences.setLastCloudSyncMillis(now)
                            _uiState.update {
                                it.copy(
                                    status = SyncStatus.SYNCED,
                                    lastSyncMillis = now,
                                    errorMessage = null
                                )
                            }
                        } else {
                            val err = res.exceptionOrNull()
                            _uiState.update {
                                it.copy(
                                    status = SyncStatus.ERROR,
                                    errorMessage = friendlyError(err)
                                )
                            }
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("CloudSyncVM", "Session sync error", e)
                _uiState.update {
                    it.copy(
                        status = SyncStatus.ERROR,
                        errorMessage = friendlyError(e)
                    )
                }
            }
        }
    }

    fun syncNow() {
        val firebaseAuth = authOrNull() ?: run {
            _messages.tryEmit("Bulut yapılandırması eksik (google-services.json bulunamadı).")
            return
        }
        val uid = firebaseAuth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: run {
            _messages.tryEmit("Önce Google ile giriş yapın.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isBusy = true, status = SyncStatus.SYNCING, errorMessage = null) }
            try {
                var shareId = _uiState.value.shareId ?: preferences.cloudShareId.first()
                var shareEnabled = _uiState.value.shareEnabled
                if (shareId.isNullOrBlank()) {
                    val meta = cloudRepository.ensureOwnerMeta(null, shareEnabled).getOrThrow()
                    shareId = meta.shareId
                    shareEnabled = meta.shareEnabled
                    preferences.setCloudShareId(shareId)
                    preferences.setCloudShareEnabled(shareEnabled)
                }
                if (auth.currentUser?.uid != uid) return@launch
                val members = dao.getMembersOnce()
                val entries = dao.getAllEntriesOnce()
                cloudRepository.syncBoardSnapshot(
                    shareId = shareId,
                    shareEnabled = shareEnabled,
                    members = members,
                    allEntries = entries
                ).getOrThrow()
                val now = System.currentTimeMillis()
                preferences.setLastCloudSyncMillis(now)
                _uiState.update {
                    it.copy(
                        shareId = shareId,
                        shareEnabled = shareEnabled,
                        lastSyncMillis = now,
                        status = SyncStatus.SYNCED,
                        errorMessage = null,
                        isBusy = false
                    )
                }
                _messages.tryEmit("Veriler buluta eşitlendi.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = friendlyError(e)
                _uiState.update {
                    it.copy(
                        status = SyncStatus.ERROR,
                        errorMessage = msg,
                        isBusy = false
                    )
                }
                _messages.tryEmit("Eşitleme başarısız: $msg")
            }
        }
    }

    fun setShareEnabled(enabled: Boolean) {
        val shareId = _uiState.value.shareId
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setCloudShareEnabled(enabled)
            _uiState.update { it.copy(shareEnabled = enabled) }
            if (authOrNull()?.currentUser == null || shareId.isNullOrBlank()) return@launch
            val res = cloudRepository.setShareEnabled(shareId, enabled)
            if (res.isSuccess) {
                _messages.tryEmit(
                    if (enabled) "Web izleyici bağlantısı açıldı."
                    else "Web izleyici bağlantısı geçici olarak kapatıldı."
                )
            } else {
                val msg = friendlyError(res.exceptionOrNull())
                _uiState.update { it.copy(status = SyncStatus.ERROR, errorMessage = msg) }
                _messages.tryEmit("Paylaşım ayarı güncellenemedi: $msg")
            }
        }
    }

    fun rotateShareLink() {
        val firebaseAuth = authOrNull() ?: run {
            _messages.tryEmit("Bulut yapılandırması eksik (google-services.json bulunamadı).")
            return
        }
        val uid = firebaseAuth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: run {
            _messages.tryEmit("Önce Google ile giriş yapın.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isBusy = true, status = SyncStatus.SYNCING, errorMessage = null) }
            try {
                val oldShareId = _uiState.value.shareId
                val enabled = _uiState.value.shareEnabled
                val members = dao.getMembersOnce()
                val entries = dao.getAllEntriesOnce()
                if (auth.currentUser?.uid != uid) return@launch
                val newShareId = cloudRepository.rotateShareId(
                    oldShareId = oldShareId,
                    members = members,
                    allEntries = entries,
                    shareEnabled = enabled
                ).getOrThrow()
                val now = System.currentTimeMillis()
                preferences.setCloudShareId(newShareId)
                preferences.setLastCloudSyncMillis(now)
                _uiState.update {
                    it.copy(
                        shareId = newShareId,
                        lastSyncMillis = now,
                        status = SyncStatus.SYNCED,
                        isBusy = false,
                        errorMessage = null
                    )
                }
                _messages.tryEmit("Yeni pano kodu oluşturuldu. Eski bağlantı kapatıldı.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = friendlyError(e)
                _uiState.update {
                    it.copy(
                        status = SyncStatus.ERROR,
                        errorMessage = msg,
                        isBusy = false
                    )
                }
                _messages.tryEmit("Kod yenilenemedi: $msg")
            }
        }
    }

    fun setViewerBaseUrl(url: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleaned = url.trim().trimEnd('/')
            preferences.setCloudViewerBaseUrl(cleaned)
            _messages.tryEmit(
                if (cleaned.isNotEmpty()) "Web izleyici adresi kaydedildi."
                else "Web izleyici adresi temizlendi."
            )
        }
    }

    fun notifyMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    private fun friendlyError(error: Throwable?): String {
        val raw = error?.message.orEmpty()
        return when {
            raw.contains("Quota exceeded", ignoreCase = true) ->
                "Günlük ücretsiz bulut kotası doldu."
            raw.contains("PERMISSION_DENIED", ignoreCase = true) ->
                "Yetki hatası. Çıkış yapıp tekrar giriş deneyin."
            raw.contains("UNAVAILABLE", ignoreCase = true) || raw.contains("network", ignoreCase = true) ->
                "İnternet bağlantısı yok. Çevrimiçi olunca eşitlenir."
            raw.isNotBlank() -> raw.take(120)
            else -> "Bilinmeyen bağlantı hatası."
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopSession()
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
