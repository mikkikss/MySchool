package ru.mikkikss.myschool.ui

import android.app.Application
import android.net.Uri
import android.webkit.CookieManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.mikkikss.myschool.data.AppSettings
import ru.mikkikss.myschool.data.AppSnapshot
import ru.mikkikss.myschool.data.AuthExpiredException
import ru.mikkikss.myschool.data.AuthSession
import ru.mikkikss.myschool.data.CustomDaySchedule
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.DiaryRepository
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
    val quarterRankings: Map<String, List<RankMember>> = emptyMap(),
    val quarterRankingFailed: Set<String> = emptySet(),
    val customSchedules: Map<String, CustomDaySchedule> = emptyMap(),
) {
    val activeChild: StudentProfile?
        get() {
            val kids = snapshot?.profile?.children.orEmpty()
            val idx = session?.childIndex ?: 0
            return kids.getOrNull(idx) ?: kids.firstOrNull()
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val store = LocalStore(application)
    val repo = DiaryRepository(store)

    private val _uiState = MutableStateFlow(
        MainUiState(
            session = store.getSession(),
            settings = store.loadSettings(),
            classmateNames = store.loadClassmateNames(),
            customSchedules = store.loadCustomSchedules(),
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        val existing = _uiState.value.session
        if (existing != null) {
            restoreAndSync(existing)
        }
    }

    private fun restoreAndSync(session: AuthSession) {
        val cached = if (!session.isDemo) store.loadSnapshot(session.regionId) else null
        if (cached != null) {
            val monKey = DateUtils.formatIso(DateUtils.mondayOf(DateUtils.today()))
            _uiState.update {
                it.copy(
                    session = session,
                    snapshot = cached,
                    isInitialLoading = false,
                    weekEventsMap = it.weekEventsMap + (monKey to cached.weekEvents),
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
        _uiState.update { it.copy(isSyncing = true, syncError = if (isBackground) it.syncError else null) }

        viewModelScope.launch {
            val res = repo.syncAll(session)
            res.onSuccess { snap ->
                val monKey = DateUtils.formatIso(DateUtils.mondayOf(DateUtils.today()))
                val todayKey = DateUtils.formatIso(DateUtils.today())
                if (!session.isDemo && snap.marksByDate.isNotEmpty()) {
                    store.saveKnownMarkIds(snap.marksByDate.map { it.id }.toSet())
                }
                _uiState.update {
                    it.copy(
                        snapshot = snap,
                        isInitialLoading = false,
                        isSyncing = false,
                        syncError = null,
                        weekEventsMap = it.weekEventsMap + (monKey to snap.weekEvents),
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
        val session = AuthSession(regionId = region.id, token = token.trim(), isDemo = false)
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
        _uiState.update {
            it.copy(
                session = updated,
                weekEventsMap = emptyMap(),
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
        runCatching { CookieManager.getInstance().removeAllCookies(null) }
        _uiState.update {
            MainUiState(
                settings = it.settings,
                classmateNames = it.classmateNames,
                customSchedules = it.customSchedules,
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

    fun loadWeek(monday: LocalDate) {
        val session = _uiState.value.session ?: return
        val personId = _uiState.value.activeChild?.contingentGuid ?: return
        val key = DateUtils.formatIso(monday)
        if (_uiState.value.weekEventsMap.containsKey(key)) return

        viewModelScope.launch {
            repo.loadWeekEvents(session, personId, monday).onSuccess { events ->
                _uiState.update { it.copy(weekEventsMap = it.weekEventsMap + (key to events)) }
            }
        }
    }

    fun toggleHomeworkDone(hwEntryStudentId: Long, newDone: Boolean) {
        val session = _uiState.value.session ?: return
        _uiState.update {
            it.copy(homeworkDoneOverrides = it.homeworkDoneOverrides + (hwEntryStudentId to newDone))
        }
        viewModelScope.launch {
            repo.toggleHomeworkDone(session, hwEntryStudentId, newDone)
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
