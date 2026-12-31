package ru.mikkikss.myschool.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.webkit.CookieManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import kotlin.math.min
import ru.mikkikss.myschool.BuildConfig
import ru.mikkikss.myschool.data.AppSettings
import ru.mikkikss.myschool.data.AppSnapshot
import ru.mikkikss.myschool.data.AppUpdateChecker
import ru.mikkikss.myschool.data.AppUpdateInfo
import ru.mikkikss.myschool.data.AppUpdateInstaller
import ru.mikkikss.myschool.data.AuthExpiredException
import ru.mikkikss.myschool.data.AuthSession
import ru.mikkikss.myschool.data.CustomDaySchedule
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.DiaryRepository
import ru.mikkikss.myschool.data.FestiveSeason
import ru.mikkikss.myschool.data.HomeworkItem
import ru.mikkikss.myschool.data.LessonDetails
import ru.mikkikss.myschool.data.LocalOcrProfile
import ru.mikkikss.myschool.data.LocalOcrProgress
import ru.mikkikss.myschool.data.LocalScheduleOcrEngine
import ru.mikkikss.myschool.data.LocalStore
import ru.mikkikss.myschool.data.MarkDetails
import ru.mikkikss.myschool.data.ParsedScheduleResult
import ru.mikkikss.myschool.data.PhotoScheduleParser
import ru.mikkikss.myschool.data.RankMember
import ru.mikkikss.myschool.data.Region
import ru.mikkikss.myschool.data.ScheduleEvent
import ru.mikkikss.myschool.data.StudentProfile
import ru.mikkikss.myschool.notifications.MarkNotifier
import ru.mikkikss.myschool.widget.ScheduleWidgetProvider
import java.io.File
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class MainTab(val label: String) {
    SCHEDULE("Расписание"),
    MARKS("Оценки"),
    HOMEWORKS("Задания"),
    SCHOOL("Школа"),
    PROFILE("Профиль"),
}

data class AuthWebOverlay(
    val region: Region,
    val url: String,
)

data class MaterialWebOverlay(
    val title: String,
    val url: String,
)

data class ResolvedPerson(
    val name: String,
    val isSelf: Boolean,
    val isNamed: Boolean,
    val shortId: String,
)

enum class UpdateDownloadPhase { IDLE, DOWNLOADING, READY, NEEDS_PERMISSION, ERROR }

data class UpdateInstallState(
    val phase: UpdateDownloadPhase = UpdateDownloadPhase.IDLE,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val apkPath: String? = null,
    val errorMessage: String? = null,
)

data class MainUiState(
    val session: AuthSession? = null,
    val snapshot: AppSnapshot? = null,
    val isInitialLoading: Boolean = false,
    val isSyncing: Boolean = false,
    val syncError: String? = null,
    val activeTab: MainTab = MainTab.SCHEDULE,
    val marksSubTabIndex: Int = 0, // 0=По предмету, 1=По дате, 2=Калькулятор
    val settings: AppSettings = AppSettings(),
    val showSettings: Boolean = false,
    val settingsOpenAiPage: Boolean = false,
    val authWebOverlay: AuthWebOverlay? = null,
    val authExchanging: Boolean = false,
    val authError: String? = null,
    val materialWebOverlay: MaterialWebOverlay? = null,
    val classmateNames: Map<String, String> = emptyMap(),
    val homeworkDoneOverrides: Map<Long, Boolean> = emptyMap(),
    val weekEventsMap: Map<String, List<ScheduleEvent>> = emptyMap(),
    val weekLoadFailed: Set<String> = emptySet(),
    val quarterRankings: Map<String, List<RankMember>> = emptyMap(),
    val quarterRankingFailed: Set<String> = emptySet(),
    val customSchedules: Map<String, CustomDaySchedule> = emptyMap(),
    val customAvatars: Map<String, String> = emptyMap(),
    val avatarUpdating: Boolean = false,
    val avatarStatusMessage: String? = null,
    val availableUpdate: AppUpdateInfo? = null,
    val checkingUpdate: Boolean = false,
    val updateCheckMessage: String? = null,
    val updateInstallState: UpdateInstallState = UpdateInstallState(),
    val showUpdateDialog: Boolean = false,
    val dismissedNewYearBanner: Boolean = false,
    val fireworksTrigger: Int = 0,
) {
    val activeChild: StudentProfile?
        get() {
            val kids = snapshot?.profile?.children.orEmpty()
            val idx = session?.childIndex ?: 0
            return kids.getOrNull(idx) ?: kids.firstOrNull()
        }

    val activeAvatarModel: Any?
        get() {
            val child = activeChild
            val personKey = child?.contingentGuid?.ifBlank { child.studentId.toString() }
            val localPath = personKey?.let { customAvatars[it] }
            if (!localPath.isNullOrBlank()) {
                val f = File(localPath)
                if (f.exists() && f.length() > 0L) return f
            }
            return snapshot?.avatars?.firstOrNull { it.url.isNotBlank() }?.url
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val store = LocalStore(application)
    val repo = DiaryRepository(store)
    private val enrichedControlDates = ConcurrentHashMap.newKeySet<String>()
    private val loadingWeeks = ConcurrentHashMap.newKeySet<String>()
    private var updateDownloadJob: Job? = null
    private var pendingInstallAfterPermission: Boolean = false
    private var dismissedUpdateVersion: String? = null

    private val _uiState = MutableStateFlow(
        MainUiState(
            session = store.getSession(),
            settings = store.loadSettings(),
            classmateNames = store.loadClassmateNames(),
            customSchedules = store.loadCustomSchedules(),
            customAvatars = store.loadCustomAvatars(),
            dismissedNewYearBanner = store.getDismissedNewYearYear() == DateUtils.today().year,
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        val existing = _uiState.value.session
        if (existing != null) {
            restoreAndSync(existing)
        }
        viewModelScope.launch(Dispatchers.IO) {
            AppUpdateInstaller.cleanupOldApks(getApplication(), BuildConfig.VERSION_NAME)
        }
        if (_uiState.value.settings.autoCheckUpdates) {
            checkForUpdates(manual = false)
        }
        val today = DateUtils.today()
        if (FestiveSeason.isFestiveActive(_uiState.value.settings.festiveThemeMode, today) &&
            today.monthValue == 1 &&
            store.getCelebratedNewYear() != today.year
        ) {
            store.saveCelebratedNewYear(today.year)
            viewModelScope.launch {
                delay(600L)
                triggerFireworks()
            }
        }
    }

    fun dismissNewYearBanner() {
        store.saveDismissedNewYearYear(DateUtils.today().year)
        _uiState.update { it.copy(dismissedNewYearBanner = true) }
    }

    fun triggerFireworks() {
        _uiState.update { it.copy(fireworksTrigger = it.fireworksTrigger + 1) }
    }

    fun onAppResumed() {
        val app = getApplication<Application>()
        if (pendingInstallAfterPermission && AppUpdateInstaller.canInstallPackages(app)) {
            pendingInstallAfterPermission = false
            installReadyUpdate()
            return
        }
        val settings = _uiState.value.settings
        if (settings.autoCheckUpdates) {
            val elapsedMs = System.currentTimeMillis() - store.getLastUpdateCheckMs()
            if (elapsedMs >= 30 * 60_000L) {
                checkForUpdates(manual = false)
            }
        }
    }

    private fun restoreAndSync(session: AuthSession) {
        val cached = if (!session.isDemo) store.loadSnapshot(session.regionId) else null
        if (cached != null) {
            val mon = DateUtils.mondayOf(DateUtils.today())
            val monKey = DateUtils.formatIso(mon)
            val nextMonKey = DateUtils.formatIso(mon.plusWeeks(1))
            val preloaded = buildMap {
                put(monKey, cached.weekEvents)
                if (cached.upcomingEvents.isNotEmpty()) put(nextMonKey, cached.upcomingEvents)
            }
            _uiState.update {
                it.copy(
                    session = session,
                    snapshot = cached,
                    isInitialLoading = false,
                    weekEventsMap = it.weekEventsMap + preloaded,
                    quarterRankings = if (cached.classRanking.isNotEmpty()) {
                        it.quarterRankings + (DateUtils.formatIso(DateUtils.today()) to cached.classRanking)
                    } else it.quarterRankings,
                )
            }
            refreshData(isBackground = true)
        } else {
            _uiState.update { it.copy(session = session, isInitialLoading = true, syncError = null) }
            refreshData(isBackground = false)
        }
        if (!session.isDemo) {
            MarkNotifier.reschedule(getApplication(), _uiState.value.settings)
        }
    }

    fun refreshData(isBackground: Boolean = false) {
        val session = _uiState.value.session ?: return
        if (_uiState.value.isSyncing) return
        enrichedControlDates.clear()
        loadingWeeks.clear()
        _uiState.update {
            it.copy(
                isSyncing = true,
                syncError = if (isBackground) it.syncError else null,
                weekLoadFailed = emptySet(),
            )
        }

        viewModelScope.launch {
            val res = repo.syncAll(session)
            res.onSuccess { snap ->
                val mon = DateUtils.mondayOf(DateUtils.today())
                val monKey = DateUtils.formatIso(mon)
                val nextMonKey = DateUtils.formatIso(mon.plusWeeks(1))
                val todayKey = DateUtils.formatIso(DateUtils.today())
                val activeKid = snap.profile.children.getOrNull(session.childIndex)
                    ?: snap.profile.children.firstOrNull()
                if (!session.isDemo && snap.marksByDate.isNotEmpty() && activeKid != null) {
                    val prevKnown = store.getKnownMarkIds(session.regionId, activeKid.studentId)
                    store.saveKnownMarkIds(
                        prevKnown + snap.marksByDate.map { it.id },
                        session.regionId,
                        activeKid.studentId,
                    )
                }
                val newWeeks = buildMap {
                    put(monKey, snap.weekEvents)
                    if (snap.upcomingEvents.isNotEmpty()) put(nextMonKey, snap.upcomingEvents)
                }
                _uiState.update {
                    it.copy(
                        snapshot = snap,
                        isInitialLoading = false,
                        isSyncing = false,
                        syncError = null,
                        weekEventsMap = it.weekEventsMap + newWeeks,
                        quarterRankings = if (snap.classRanking.isNotEmpty()) {
                            it.quarterRankings + (todayKey to snap.classRanking)
                        } else it.quarterRankings,
                    )
                }
                ScheduleWidgetProvider.refreshAll(getApplication())
            }.onFailure { err ->
                if (err is AuthExpiredException) {
                    logout("Сессия истекла — войди ещё раз")
                } else {
                    _uiState.update {
                        it.copy(
                            isInitialLoading = false,
                            isSyncing = false,
                            syncError = err.localizedMessage ?: "Нет соединения с сервером",
                        )
                    }
                }
            }
        }
    }

    // --- Authentication ---

    fun startInAppAuth(region: Region, usePassword: Boolean) {
        val state = UUID.randomUUID().toString()
        store.savePendingOAuth(region.id, state)
        val url = if (usePassword) region.passwordAuthUrl(state) else region.esiaAuthUrl(state)
        _uiState.update { it.copy(authWebOverlay = AuthWebOverlay(region, url), authError = null) }
    }

    fun prepareExternalBrowserAuth(region: Region): String {
        val state = UUID.randomUUID().toString()
        store.savePendingOAuth(region.id, state)
        return region.esiaAuthUrl(state)
    }

    fun dismissAuthWebOverlay() {
        _uiState.update { it.copy(authWebOverlay = null) }
    }

    fun handleAuthCallbackCode(code: String, stateFromRedirect: String?) {
        val region = _uiState.value.authWebOverlay?.region ?: store.getPendingRegion()
        val state = stateFromRedirect?.takeIf { it.isNotBlank() } ?: store.getPendingState()
        _uiState.update { it.copy(authWebOverlay = null, authExchanging = true, authError = null) }

        viewModelScope.launch {
            val res = repo.exchangeAuthCode(region, code, state)
            res.onSuccess { token ->
                val session = AuthSession(regionId = region.id, token = token, isDemo = false)
                store.saveSession(session)
                _uiState.update { it.copy(authExchanging = false, authError = null) }
                restoreAndSync(session)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        authExchanging = false,
                        authError = err.localizedMessage ?: "Не удалось завершить вход",
                    )
                }
            }
        }
    }

    fun loginWithToken(token: String, region: Region) {
        val clean = token.trim()
        if (clean.isBlank()) return
        repo.clearMemoryCaches()
        enrichedControlDates.clear()
        loadingWeeks.clear()
        _uiState.update {
            it.copy(
                snapshot = null,
                weekEventsMap = emptyMap(),
                weekLoadFailed = emptySet(),
                quarterRankings = emptyMap(),
                quarterRankingFailed = emptySet(),
                homeworkDoneOverrides = emptyMap(),
            )
        }
        val session = AuthSession(regionId = region.id, token = clean, isDemo = false)
        store.saveSession(session)
        restoreAndSync(session)
    }

    fun loginDemo(region: Region) {
        val session = AuthSession(regionId = region.id, token = "demo", isDemo = true)
        store.saveSession(session)
        restoreAndSync(session)
    }

    fun switchChild(index: Int) {
        val session = _uiState.value.session ?: return
        val updated = session.copy(childIndex = index)
        store.saveChildIndex(index)
        repo.clearMemoryCaches()
        enrichedControlDates.clear()
        loadingWeeks.clear()
        _uiState.update {
            it.copy(
                session = updated,
                weekEventsMap = emptyMap(),
                weekLoadFailed = emptySet(),
                quarterRankings = emptyMap(),
                quarterRankingFailed = emptySet(),
            )
        }
        refreshData(isBackground = false)
    }

    fun logout(errorMessage: String? = null) {
        MarkNotifier.cancel(getApplication())
        store.clearSession()
        repo.clearMemoryCaches()
        enrichedControlDates.clear()
        loadingWeeks.clear()
        runCatching { CookieManager.getInstance().removeAllCookies(null) }
        _uiState.update {
            MainUiState(
                settings = it.settings,
                classmateNames = it.classmateNames,
                customSchedules = it.customSchedules,
                customAvatars = it.customAvatars,
                authError = errorMessage,
            )
        }
        ScheduleWidgetProvider.refreshAll(getApplication())
    }

    // --- Navigation & overlays ---

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectMarksSubTab(index: Int) {
        _uiState.update { it.copy(marksSubTabIndex = index) }
    }

    fun openQuarterCalculator() {
        _uiState.update { it.copy(activeTab = MainTab.MARKS, marksSubTabIndex = 2) }
    }

    fun setSettingsVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettings = visible, settingsOpenAiPage = if (!visible) false else it.settingsOpenAiPage) }
    }

    fun openAiSettings() {
        _uiState.update { it.copy(showSettings = true, settingsOpenAiPage = true) }
    }

    fun openMaterialWeb(title: String, url: String) {
        _uiState.update { it.copy(materialWebOverlay = MaterialWebOverlay(title, url)) }
    }

    fun closeMaterialWeb() {
        _uiState.update { it.copy(materialWebOverlay = null) }
    }

    // --- Feature actions ---

    fun loadWeek(monday: LocalDate, forceRetry: Boolean = false) {
        val session = _uiState.value.session ?: return
        val child = _uiState.value.activeChild ?: return
        val key = DateUtils.formatIso(monday)
        if (!forceRetry && (_uiState.value.weekEventsMap.containsKey(key) || key in _uiState.value.weekLoadFailed)) return
        if (!loadingWeeks.add(key)) return
        if (forceRetry) {
            _uiState.update { it.copy(weekLoadFailed = it.weekLoadFailed - key) }
        }

        viewModelScope.launch {
            try {
                repo.loadWeekEvents(session, child.studentId, child.contingentGuid, monday)
                    .onSuccess { events ->
                        _uiState.update {
                            it.copy(
                                weekEventsMap = it.weekEventsMap + (key to events),
                                weekLoadFailed = it.weekLoadFailed - key,
                            )
                        }
                    }
                    .onFailure {
                        _uiState.update { it.copy(weekLoadFailed = it.weekLoadFailed + key) }
                    }
            } finally {
                loadingWeeks.remove(key)
            }
        }
    }

    /**
     * Background control-work enrichment for the currently viewed day:
     * if eventcalendar / test_lessons did not include lesson_type_nsi or course_lesson_type,
     * fetches cached lesson_schedule_items/{id} in parallel for that day's lessons and merges
     * any control work labels (e.g. "Контрольная работа") right into weekEventsMap.
     */
    fun enrichDayControlWorks(dateIso: String) {
        val session = _uiState.value.session ?: return
        if (session.isDemo) return
        val child = _uiState.value.activeChild ?: return
        val date = DateUtils.parseIsoDate(dateIso) ?: return
        val monKey = DateUtils.formatIso(DateUtils.mondayOf(date))
        val weekEvents = _uiState.value.weekEventsMap[monKey] ?: return
        val dayLessons = weekEvents.filter { it.isLesson && it.id > 0L && it.startAt.startsWith(dateIso) }
        if (dayLessons.isEmpty()) return
        if (!enrichedControlDates.add(dateIso)) return

        viewModelScope.launch {
            val foundByLessonId = coroutineScope {
                dayLessons.map { ev ->
                    async {
                        val labels = repo.loadLessonDetails(session, ev.id, child.studentId)
                            .getOrNull()
                            ?.controlWorkLabels
                            .orEmpty()
                        ev.id to labels
                    }
                }.awaitAll().toMap().filterValues { it.isNotEmpty() }
            }
            if (foundByLessonId.isEmpty()) return@launch

            _uiState.update { state ->
                val curWeek = state.weekEventsMap[monKey] ?: return@update state
                val updatedWeek = curWeek.map { ev ->
                    val extra = foundByLessonId[ev.id]
                    if (extra.isNullOrEmpty()) ev
                    else ev.copy(extraControlLabels = (ev.extraControlLabels.orEmpty() + extra).distinct())
                }
                repo.weekCache[monKey] = updatedWeek
                state.copy(weekEventsMap = state.weekEventsMap + (monKey to updatedWeek))
            }
        }
    }

    // --- User Avatar Management ---

    fun clearAvatarStatus() {
        _uiState.update { it.copy(avatarStatusMessage = null) }
    }

    fun updateUserAvatar(uri: Uri) {
        val session = _uiState.value.session ?: return
        val child = _uiState.value.activeChild ?: return
        val personId = child.contingentGuid.ifBlank { child.studentId.toString() }
        if (_uiState.value.avatarUpdating) return

        _uiState.update { it.copy(avatarUpdating = true, avatarStatusMessage = null) }
        viewModelScope.launch {
            val prepared = withContext(Dispatchers.IO) {
                runCatching { prepareAvatarBytes(uri) }
            }
            val bytes = prepared.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                _uiState.update {
                    it.copy(
                        avatarUpdating = false,
                        avatarStatusMessage = "Не удалось прочитать выбранное фото",
                    )
                }
                return@launch
            }

            // Save locally first for instant display everywhere
            val localFile = File(store.avatarsDir, "avatar_${personId}_${System.currentTimeMillis()}.jpg")
            withContext(Dispatchers.IO) {
                FileOutputStream(localFile).use { it.write(bytes) }
            }
            val updatedAvatarsMap = store.saveCustomAvatar(personId, localFile.absolutePath)
            _uiState.update { it.copy(customAvatars = updatedAvatarsMap) }

            if (session.isDemo) {
                _uiState.update {
                    it.copy(
                        avatarUpdating = false,
                        avatarStatusMessage = "Аватарка обновлена",
                    )
                }
                return@launch
            }

            // Try syncing to MySchool server as well
            val serverRes = repo.uploadAvatar(
                session = session,
                personId = child.contingentGuid,
                existingAvatars = _uiState.value.snapshot?.avatars.orEmpty(),
                imageBytes = bytes,
            )
            serverRes.onSuccess { freshAvatars ->
                _uiState.update { st ->
                    val updatedSnap = st.snapshot?.copy(avatars = freshAvatars)
                    if (updatedSnap != null) store.saveSnapshot(updatedSnap)
                    st.copy(
                        snapshot = updatedSnap ?: st.snapshot,
                        avatarUpdating = false,
                        avatarStatusMessage = "Аватарка обновлена и синхронизирована с Моей школой",
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        avatarUpdating = false,
                        avatarStatusMessage = "Аватарка сохранена в приложении",
                    )
                }
            }
        }
    }

    fun removeUserAvatar() {
        val session = _uiState.value.session ?: return
        val child = _uiState.value.activeChild ?: return
        val personId = child.contingentGuid.ifBlank { child.studentId.toString() }
        if (_uiState.value.avatarUpdating) return

        _uiState.update { it.copy(avatarUpdating = true, avatarStatusMessage = null) }
        val updatedMap = store.saveCustomAvatar(personId, null)
        _uiState.update { it.copy(customAvatars = updatedMap) }

        viewModelScope.launch {
            if (!session.isDemo && child.contingentGuid.isNotBlank()) {
                repo.deleteAllAvatars(
                    session = session,
                    personId = child.contingentGuid,
                    existingAvatars = _uiState.value.snapshot?.avatars.orEmpty(),
                )
            }
            _uiState.update { st ->
                val updatedSnap = st.snapshot?.copy(avatars = emptyList())
                if (updatedSnap != null) store.saveSnapshot(updatedSnap)
                st.copy(
                    snapshot = updatedSnap ?: st.snapshot,
                    avatarUpdating = false,
                    avatarStatusMessage = "Аватарка удалена",
                )
            }
        }
    }

    private fun prepareAvatarBytes(uri: Uri): ByteArray {
        val cr = getApplication<Application>().contentResolver
        val rawBytes = cr.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Пустой файл")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val minSideOrig = min(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (minSideOrig / (sample * 2) >= 512) sample *= 2
        val decodedRaw = BitmapFactory.decodeByteArray(
            rawBytes,
            0,
            rawBytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: error("Не удалось декодировать изображение")
        val exifDeg = runCatching {
            when (ExifInterface(ByteArrayInputStream(rawBytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        val decoded = if (exifDeg != 0f) {
            val m = Matrix().apply { postRotate(exifDeg) }
            val rotated = Bitmap.createBitmap(decodedRaw, 0, 0, decodedRaw.width, decodedRaw.height, m, true)
            if (rotated !== decodedRaw && !decodedRaw.isRecycled) decodedRaw.recycle()
            rotated
        } else {
            decodedRaw
        }
        return try {
            val side = min(decoded.width, decoded.height).coerceAtLeast(1)
            val x0 = (decoded.width - side) / 2
            val y0 = (decoded.height - side) / 2
            val square = Bitmap.createBitmap(decoded, x0, y0, side, side)
            val targetSize = min(side, 512)
            val finalBmp = if (targetSize != side) {
                Bitmap.createScaledBitmap(square, targetSize, targetSize, true)
            } else {
                square
            }
            try {
                ByteArrayOutputStream().use { out ->
                    finalBmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
                    out.toByteArray()
                }
            } finally {
                if (finalBmp !== square && !finalBmp.isRecycled) finalBmp.recycle()
                if (square !== decoded && !square.isRecycled) square.recycle()
            }
        } finally {
            if (!decoded.isRecycled) decoded.recycle()
        }
    }

    fun toggleHomeworkDone(hwEntryStudentId: Long, newDone: Boolean) {
        val session = _uiState.value.session ?: return
        val previous = _uiState.value.homeworkDoneOverrides[hwEntryStudentId]
        _uiState.update {
            it.copy(homeworkDoneOverrides = it.homeworkDoneOverrides + (hwEntryStudentId to newDone))
        }
        viewModelScope.launch {
            repo.toggleHomeworkDone(session, hwEntryStudentId, newDone).onFailure {
                _uiState.update { st ->
                    val restored = if (previous == null) {
                        st.homeworkDoneOverrides - hwEntryStudentId
                    } else {
                        st.homeworkDoneOverrides + (hwEntryStudentId to previous)
                    }
                    st.copy(homeworkDoneOverrides = restored)
                }
            }
        }
    }

    fun fetchQuarterRanking(dateIso: String) {
        val session = _uiState.value.session ?: return
        val personId = _uiState.value.activeChild?.contingentGuid ?: return
        if (_uiState.value.quarterRankings.containsKey(dateIso) || dateIso in _uiState.value.quarterRankingFailed) return

        viewModelScope.launch {
            repo.loadClassRankingForDate(session, personId, dateIso)
                .onSuccess { list ->
                    _uiState.update { it.copy(quarterRankings = it.quarterRankings + (dateIso to list)) }
                }
                .onFailure {
                    _uiState.update { it.copy(quarterRankingFailed = it.quarterRankingFailed + dateIso) }
                }
        }
    }

    suspend fun getLessonDetails(lessonId: Long): Result<LessonDetails> {
        val session = _uiState.value.session ?: return Result.failure(Exception("Нет сессии"))
        val studentId = _uiState.value.activeChild?.studentId ?: return Result.failure(Exception("Нет профиля"))
        return repo.loadLessonDetails(session, lessonId, studentId)
    }

    suspend fun getMarkDetails(markId: Long, forceRefresh: Boolean = false): Result<MarkDetails> {
        val session = _uiState.value.session ?: return Result.failure(Exception("Нет сессии"))
        val studentId = _uiState.value.activeChild?.studentId ?: return Result.failure(Exception("Нет профиля"))
        return repo.loadMarkDetails(session, markId, studentId, forceRefresh = forceRefresh)
    }

    /**
     * Resolves a canonical family/mobile mark ID for marks coming from eventcalendar/schedule,
     * where `EventMark.id` may be missing (0) or differ from the `marks/{mark_id}` endpoint ID.
     * Returns (primaryMarkId, alternateMarkId).
     */
    fun resolveScheduleMarkIds(
        rawMarkId: Long,
        subjectId: Long?,
        subjectName: String,
        value: String,
        weight: Int,
        controlForm: String?,
        dateIso: String?,
    ): Pair<Long, Long?> {
        val snap = _uiState.value.snapshot ?: return rawMarkId to null
        val targetVal = value.trim()
        val targetDate = dateIso?.take(10).orEmpty()
        val targetForm = controlForm?.trim().orEmpty()

        data class Candidate(
            val id: Long,
            val subjectId: Long,
            val subjectName: String,
            val value: String,
            val weight: Int,
            val form: String,
            val date: String,
        )

        val candidates = buildList {
            snap.marksByDate.forEach { m ->
                if (m.id > 0L) add(Candidate(m.id, m.subjectId, m.subjectName, m.value.trim(), m.weight, m.controlFormName.trim(), m.lessonDate.take(10)))
            }
            snap.subjectMarks.forEach { s ->
                s.periods?.forEach { p ->
                    p.marks.forEach { g ->
                        if (g.id > 0L) add(Candidate(g.id, s.subjectId, s.subjectName, g.value.trim(), g.weight, g.controlFormName.trim(), g.date.take(10)))
                    }
                }
            }
        }.distinctBy { it.id }

        if (rawMarkId > 0L && candidates.any { it.id == rawMarkId }) {
            return rawMarkId to null
        }

        val bestMatch = candidates
            .filter { c ->
                c.value.equals(targetVal, ignoreCase = true) &&
                    ((subjectId != null && subjectId > 0L && c.subjectId == subjectId) ||
                        PhotoScheduleParser.subjectsMatch(subjectName, c.subjectName))
            }
            .map { c ->
                var score = 0
                if (targetDate.isNotBlank() && c.date == targetDate) score += 100
                else if (targetDate.isNotBlank() && c.date.isNotBlank()) {
                    val d1 = DateUtils.parseIsoDate(targetDate)
                    val d2 = DateUtils.parseIsoDate(c.date)
                    if (d1 != null && d2 != null) {
                        val diff = kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(d1, d2))
                        if (diff <= 1L) score += 50 else if (diff <= 3L) score += 10 else score -= 80
                    }
                }
                if (c.weight == weight) score += 20
                if (targetForm.isNotBlank() && c.form.equals(targetForm, ignoreCase = true)) score += 30
                c to score
            }
            .filter { it.second >= 40 }
            .maxByOrNull { it.second }
            ?.first

        return when {
            bestMatch != null && rawMarkId > 0L && bestMatch.id != rawMarkId -> bestMatch.id to rawMarkId
            bestMatch != null -> bestMatch.id to null
            else -> rawMarkId to null
        }
    }

    suspend fun getSubjectRankingMembers(subjectId: Long): Result<List<RankMember>> {
        val session = _uiState.value.session ?: return Result.failure(Exception("Нет сессии"))
        val child = _uiState.value.activeChild ?: return Result.failure(Exception("Нет профиля"))
        return repo.loadRankingForSubject(session, child.contingentGuid, child.classUnitId, subjectId)
    }

    suspend fun launchMaterialUrl(
        homeworkEntryId: Long,
        uuid: String?,
        directUrls: List<Pair<String?, String>>,
    ): Result<String> {
        val session = _uiState.value.session ?: return Result.failure(Exception("Нет сессии"))
        return repo.resolveMaterialLaunchUrl(session, homeworkEntryId, uuid, directUrls)
    }

    // --- Classmates naming ---

    fun resolvePerson(personId: String): ResolvedPerson {
        val state = _uiState.value
        val shortId = personId.replace("-", "").takeLast(4).uppercase().ifBlank { "????" }

        val me = state.activeChild
        if (me != null && me.contingentGuid == personId) {
            return ResolvedPerson(me.displayName, isSelf = true, isNamed = true, shortId = shortId)
        }
        val custom = state.classmateNames[personId]
        if (!custom.isNullOrBlank()) {
            return ResolvedPerson(custom, isSelf = false, isNamed = true, shortId = shortId)
        }
        val serverMatch = state.snapshot?.classmates?.firstOrNull { it.personId == personId }?.user?.shortName
        if (!serverMatch.isNullOrBlank()) {
            return ResolvedPerson(serverMatch, isSelf = false, isNamed = true, shortId = shortId)
        }
        return ResolvedPerson("Одноклассник #$shortId", isSelf = false, isNamed = false, shortId = shortId)
    }

    fun renameClassmate(personId: String, newName: String) {
        val updated = store.saveClassmateName(personId, newName)
        _uiState.update { it.copy(classmateNames = updated) }
    }

    fun clearClassmateNames() {
        val updated = store.clearClassmateNames()
        _uiState.update { it.copy(classmateNames = updated) }
    }

    fun clearPhotoSchedulesCache() {
        val updated = store.clearSchedulePhotosCache()
        _uiState.update { it.copy(customSchedules = updated) }
        ScheduleWidgetProvider.refreshAll(getApplication())
    }

    fun clearDetailsMemoryCache() {
        repo.markDetailsCache.clear()
        repo.lessonDetailsCache.clear()
        repo.quarterRankingCache.clear()
    }

    // --- GitHub Update Checker & In-App Installer ---

    fun checkForUpdates(manual: Boolean = false) {
        if (_uiState.value.checkingUpdate) return
        if (manual) {
            _uiState.update { it.copy(checkingUpdate = true, updateCheckMessage = null) }
        } else {
            _uiState.update { it.copy(checkingUpdate = true) }
        }
        viewModelScope.launch {
            val res = AppUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
            res.onSuccess { info ->
                store.saveLastUpdateCheckMs(System.currentTimeMillis())
                if (info == null) {
                    _uiState.update {
                        it.copy(
                            checkingUpdate = false,
                            availableUpdate = if (manual) null else it.availableUpdate,
                            updateInstallState = if (manual) UpdateInstallState() else it.updateInstallState,
                            updateCheckMessage = if (manual) {
                                "Установлена последняя версия (${BuildConfig.VERSION_NAME})"
                            } else null,
                        )
                    }
                    return@onSuccess
                }

                val app = getApplication<Application>()
                val cachedApk = AppUpdateInstaller.targetApkFile(app, info.versionName)
                val alreadyDownloaded = AppUpdateInstaller.isValidApkFile(cachedApk, info.apkSizeBytes)
                val wasDismissed = !manual && dismissedUpdateVersion == info.versionName
                if (manual) dismissedUpdateVersion = null

                _uiState.update { st ->
                    val nextInstall = when {
                        alreadyDownloaded -> UpdateInstallState(
                            phase = UpdateDownloadPhase.READY,
                            downloadedBytes = cachedApk.length(),
                            totalBytes = cachedApk.length(),
                            apkPath = cachedApk.absolutePath,
                        )
                        st.availableUpdate?.versionName == info.versionName -> st.updateInstallState
                        else -> UpdateInstallState()
                    }
                    val shouldOpenDialog = manual || (!wasDismissed && (alreadyDownloaded || !st.settings.autoDownloadUpdates || info.apkDownloadUrl.isNullOrBlank()))
                    st.copy(
                        checkingUpdate = false,
                        availableUpdate = info,
                        updateInstallState = nextInstall,
                        updateCheckMessage = "Доступна версия ${info.versionName}",
                        showUpdateDialog = shouldOpenDialog || st.showUpdateDialog,
                    )
                }

                if (!manual && !alreadyDownloaded && !wasDismissed &&
                    _uiState.value.settings.autoDownloadUpdates &&
                    !info.apkDownloadUrl.isNullOrBlank() &&
                    _uiState.value.updateInstallState.phase == UpdateDownloadPhase.IDLE
                ) {
                    startUpdateDownload(triggerInstallOnFinish = false)
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        checkingUpdate = false,
                        updateCheckMessage = if (manual) "Не удалось проверить обновления" else null,
                    )
                }
            }
        }
    }

    fun openUpdateDialog() {
        if (_uiState.value.availableUpdate != null) {
            _uiState.update { it.copy(showUpdateDialog = true) }
        }
    }

    fun dismissUpdateDialog() {
        dismissedUpdateVersion = _uiState.value.availableUpdate?.versionName
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun startUpdateDownload(triggerInstallOnFinish: Boolean = false) {
        val info = _uiState.value.availableUpdate ?: return
        if (info.apkDownloadUrl.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    updateInstallState = UpdateInstallState(
                        phase = UpdateDownloadPhase.ERROR,
                        errorMessage = "В релизе не найден APK-файл",
                    ),
                    showUpdateDialog = true,
                )
            }
            return
        }
        updateDownloadJob?.cancel()
        _uiState.update {
            it.copy(
                updateInstallState = UpdateInstallState(
                    phase = UpdateDownloadPhase.DOWNLOADING,
                    downloadedBytes = 0L,
                    totalBytes = info.apkSizeBytes,
                ),
            )
        }
        updateDownloadJob = viewModelScope.launch {
            try {
                val res = AppUpdateInstaller.downloadApk(
                    context = getApplication(),
                    info = info,
                    onProgress = { dl, total ->
                        _uiState.update { st ->
                            if (st.updateInstallState.phase == UpdateDownloadPhase.DOWNLOADING) {
                                st.copy(
                                    updateInstallState = st.updateInstallState.copy(
                                        downloadedBytes = dl,
                                        totalBytes = total,
                                    )
                                )
                            } else st
                        }
                    },
                )
                res.onSuccess { file ->
                    _uiState.update { st ->
                        val openDialog = !triggerInstallOnFinish && dismissedUpdateVersion != info.versionName
                        st.copy(
                            updateInstallState = UpdateInstallState(
                                phase = UpdateDownloadPhase.READY,
                                downloadedBytes = file.length(),
                                totalBytes = file.length(),
                                apkPath = file.absolutePath,
                            ),
                            showUpdateDialog = openDialog || st.showUpdateDialog,
                        )
                    }
                    if (triggerInstallOnFinish) {
                        installReadyUpdate()
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            updateInstallState = UpdateInstallState(
                                phase = UpdateDownloadPhase.ERROR,
                                errorMessage = err.localizedMessage ?: "Не удалось скачать обновление",
                            ),
                        )
                    }
                }
            } catch (ce: CancellationException) {
                _uiState.update { it.copy(updateInstallState = UpdateInstallState()) }
                throw ce
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _uiState.update { it.copy(updateInstallState = UpdateInstallState()) }
    }

    fun installReadyUpdate() {
        val info = _uiState.value.availableUpdate ?: return
        val app = getApplication<Application>()
        val path = _uiState.value.updateInstallState.apkPath
        val file = path?.let { File(it) }?.takeIf { AppUpdateInstaller.isValidApkFile(it, info.apkSizeBytes) }
            ?: AppUpdateInstaller.targetApkFile(app, info.versionName).takeIf { AppUpdateInstaller.isValidApkFile(it, info.apkSizeBytes) }
        if (file == null) {
            startUpdateDownload(triggerInstallOnFinish = true)
            return
        }
        if (!AppUpdateInstaller.canInstallPackages(app)) {
            pendingInstallAfterPermission = true
            _uiState.update {
                it.copy(
                    updateInstallState = it.updateInstallState.copy(
                        phase = UpdateDownloadPhase.NEEDS_PERMISSION,
                        apkPath = file.absolutePath,
                    ),
                    showUpdateDialog = true,
                )
            }
            return
        }
        pendingInstallAfterPermission = false
        AppUpdateInstaller.launchInstall(app, file).onFailure { err ->
            _uiState.update {
                it.copy(
                    updateInstallState = it.updateInstallState.copy(
                        phase = UpdateDownloadPhase.ERROR,
                        errorMessage = err.localizedMessage ?: "Не удалось открыть установщик Android",
                    ),
                )
            }
        }
    }

    fun openInstallPermissionSettings() {
        pendingInstallAfterPermission = true
        runCatching {
            getApplication<Application>().startActivity(
                AppUpdateInstaller.buildInstallSettingsIntent(getApplication())
            )
        }
    }

    // --- Settings ---

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_uiState.value.settings)
        store.saveSettings(updated)
        _uiState.update { it.copy(settings = updated) }
        if (_uiState.value.session?.isDemo == false) {
            MarkNotifier.reschedule(getApplication(), updated)
        }
    }

    fun isHomeworkDone(hw: HomeworkItem): Boolean =
        _uiState.value.homeworkDoneOverrides[hw.homeworkEntryStudentId] ?: hw.isDone

    // --- Custom / Photo Schedules ---

    suspend fun importSchedulePhoto(uri: Uri, dateIso: String): Result<File> {
        val dest = File(store.schedulePhotosDir, "sched_${dateIso}_${System.currentTimeMillis()}.jpg")
        return PhotoScheduleParser.saveCompressedPhoto(getApplication(), uri, dest)
    }

    suspend fun parseSchedulePhotoWithAi(
        photoFile: File,
        className: String,
        fallbackDateIso: String,
    ): Result<ParsedScheduleResult> {
        val s = _uiState.value.settings
        return PhotoScheduleParser.parseFromPhotoWithAi(
            photoFile = photoFile,
            className = className,
            fallbackDateIso = fallbackDateIso,
            apiKey = s.aiApiKey,
            customBaseUrl = s.aiBaseUrl,
            customModel = s.aiModel,
        )
    }

    suspend fun parseSchedulePhotoLocally(
        photoFile: File,
        className: String,
        fallbackDateIso: String,
        onProgress: (LocalOcrProgress) -> Unit = {},
    ): Result<ParsedScheduleResult> {
        val knownSubjects = _uiState.value.snapshot?.subjectMarks.orEmpty().map { it.subjectName }
        val profile = LocalOcrProfile.fromId(_uiState.value.settings.localOcrProfileId)
        return LocalScheduleOcrEngine.parseFromPhoto(
            context = getApplication(),
            photoFile = photoFile,
            className = className,
            fallbackDateIso = fallbackDateIso,
            profile = profile,
            extraDiarySubjects = knownSubjects,
            onProgress = onProgress,
        )
    }

    fun saveCustomSchedule(schedule: CustomDaySchedule) {
        val updated = store.saveCustomSchedule(schedule)
        _uiState.update { it.copy(customSchedules = updated) }
        ScheduleWidgetProvider.refreshAll(getApplication())
    }

    fun deleteCustomSchedule(dateIso: String) {
        val updated = store.deleteCustomSchedule(dateIso)
        _uiState.update { it.copy(customSchedules = updated) }
        ScheduleWidgetProvider.refreshAll(getApplication())
    }
}
