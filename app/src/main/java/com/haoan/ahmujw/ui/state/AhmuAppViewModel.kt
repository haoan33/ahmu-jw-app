package com.haoan.ahmujw.ui.state

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.haoan.ahmujw.core.auth.RefreshTarget
import com.haoan.ahmujw.core.auth.SilentRefreshOutcome
import com.haoan.ahmujw.core.network.AhmuHttpClient
import com.haoan.ahmujw.core.storage.AppPreferences
import com.haoan.ahmujw.core.storage.EncryptedSessionStore
import com.haoan.ahmujw.core.storage.JwglSession
import com.haoan.ahmujw.core.storage.StoredCookie
import com.haoan.ahmujw.data.local.db.AhmuDatabase
import com.haoan.ahmujw.data.remote.jwgl.JwglWebService
import com.haoan.ahmujw.data.remote.jwwx.JwwxApiService
import com.haoan.ahmujw.data.remote.kjyy.KjyyApiService
import com.haoan.ahmujw.core.storage.KjyySession
import com.haoan.ahmujw.data.repository.AcademicRepository
import com.haoan.ahmujw.data.repository.OtherExamsBundle
import com.haoan.ahmujw.data.repository.StudyPlanBundle
import com.haoan.ahmujw.data.repository.SyncOutcome
import com.haoan.ahmujw.data.sync.AcademicSyncWorker
import com.haoan.ahmujw.domain.grade.GradeMetrics
import com.haoan.ahmujw.domain.grade.GradeMetricsCalculator
import com.haoan.ahmujw.domain.model.BellPeriod
import com.haoan.ahmujw.domain.model.CampusInfo
import com.haoan.ahmujw.domain.model.ClassroomOccupancyItem
import com.haoan.ahmujw.domain.model.CountdownItem
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import com.haoan.ahmujw.domain.model.ElectiveCourseStatus
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.GlassLevel
import com.haoan.ahmujw.domain.model.GradeSummary
import com.haoan.ahmujw.domain.model.SchoolCalendarInfo
import com.haoan.ahmujw.domain.model.SemesterInfo
import com.haoan.ahmujw.domain.model.ThemeMode
import com.haoan.ahmujw.domain.model.WidgetStyleConfig
import com.haoan.ahmujw.domain.schedule.ScheduleCalculator
import com.haoan.ahmujw.ui.auth.LoginMode
import com.haoan.ahmujw.ui.auth.SilentAuthRefresher
import com.haoan.ahmujw.ui.notification.ClassReminderScheduler
import com.haoan.ahmujw.ui.notification.LiveClassNotificationManager
import com.haoan.ahmujw.ui.notification.LiveNotificationDiagnostic
import com.haoan.ahmujw.ui.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime

enum class MainTab {
    TODAY, SCHEDULE, GRADES, MINE
}

enum class SubRoute {
    EMPTY_ROOMS,
    SPACE_RESERVATION,
    STUDY_PLAN,
    EXAMS_CALENDAR,
    CALENDAR,
    COUNTDOWNS,
    ELECTIVE,
    TEACHING_PLATFORM,
    QR_SCANNER,
    SETTINGS,
    SETTINGS_SCHEDULE,
    SETTINGS_APPEARANCE,
    SETTINGS_BG,
    SETTINGS_NOTIF_WIDGET
}

data class WallpaperDecoded(
    val uri: String,
    val imageBitmap: ImageBitmap,
    val averageLuminance: Float,
    val topLuminance: Float = averageLuminance,
    val sampleGrid: IntArray = IntArray(0),
    val sampleWidth: Int = 0,
    val sampleHeight: Int = 0
) {
    val isPortrait: Boolean
        get() = imageBitmap.height > imageBitmap.width

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WallpaperDecoded) return false
        return uri == other.uri &&
            imageBitmap == other.imageBitmap &&
            averageLuminance == other.averageLuminance &&
            topLuminance == other.topLuminance &&
            sampleWidth == other.sampleWidth &&
            sampleHeight == other.sampleHeight &&
            sampleGrid.contentEquals(other.sampleGrid)
    }

    override fun hashCode(): Int {
        var result = uri.hashCode()
        result = 31 * result + imageBitmap.hashCode()
        result = 31 * result + averageLuminance.hashCode()
        result = 31 * result + topLuminance.hashCode()
        result = 31 * result + sampleWidth
        result = 31 * result + sampleHeight
        result = 31 * result + sampleGrid.contentHashCode()
        return result
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AhmuAppViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionStore = EncryptedSessionStore(application)
    private val httpClient = AhmuHttpClient(sessionStore)
    private val jwwxApi = JwwxApiService(httpClient)
    private val jwglWeb = JwglWebService(httpClient)
    val kjyyApi = KjyyApiService(sessionStore)
    private val silentAuthRefresher = SilentAuthRefresher(
        context = application,
        sessionStore = sessionStore,
        httpClient = httpClient,
        jwwxApi = jwwxApi,
        kjyyApi = kjyyApi
    )
    private val db = AhmuDatabase.getInstance(application)
    private val repository = AcademicRepository(
        dao = db.academicDao(),
        sessionStore = sessionStore,
        jwwxApi = jwwxApi,
        jwglWeb = jwglWeb,
        silentReauth = silentAuthRefresher::refresh,
        campusDirectCheck = { withContext(Dispatchers.IO) { httpClient.isCampusJwglReachable() } },
        onClearExternalSessions = {
            httpClient.cookieJar.clearAll()
            silentAuthRefresher.clearWebViewSessionData()
        }
    )

    @Volatile
    private var lastCampusAutoSyncAtMs: Long = 0L

    private val _preferences = MutableStateFlow(AppPreferences())
    val preferences: StateFlow<AppPreferences> = _preferences.asStateFlow()

    private val _wallpaperDecoded = MutableStateFlow<WallpaperDecoded?>(null)
    val wallpaperDecoded: StateFlow<WallpaperDecoded?> = _wallpaperDecoded.asStateFlow()

    private val _landscapeWallpaperDecoded = MutableStateFlow<WallpaperDecoded?>(null)
    val landscapeWallpaperDecoded: StateFlow<WallpaperDecoded?> = _landscapeWallpaperDecoded.asStateFlow()

    private val _isStartupReady = MutableStateFlow(false)
    val isStartupReady: StateFlow<Boolean> = _isStartupReady.asStateFlow()

    private var wallpaperDecodeJob: Job? = null
    private var landscapeWallpaperDecodeJob: Job? = null

    val semesters: StateFlow<List<SemesterInfo>> = repository.observeSemesters()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentSemester: StateFlow<SemesterInfo?> = semesters
        .map { list -> list.firstOrNull { it.isCurrent } ?: list.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _selectedWeek = MutableStateFlow<Int?>(null)
    val selectedWeek: StateFlow<Int> = combine(currentSemester, _selectedWeek) { sem, manual ->
        manual ?: ScheduleCalculator.computeTeachingWeek(sem, LocalDate.now()) ?: 1
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 1)

    val weekCourses: StateFlow<List<CourseScheduleItem>> = combine(currentSemester, selectedWeek) { sem, week ->
        sem?.let { ScheduleCalculator.weekDateRange(it.startDate, week) }
    }.flatMapLatest { range ->
        if (range == null) flowOf(emptyList())
        else repository.observeCoursesInRange(range.first.toString(), range.second.toString())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun observeWeekCourses(week: Int): kotlinx.coroutines.flow.Flow<List<CourseScheduleItem>> =
        currentSemester.flatMapLatest { sem ->
            val range = sem?.let { ScheduleCalculator.weekDateRange(it.startDate, week) }
            if (range == null) flowOf(emptyList())
            else repository.observeCoursesInRange(range.first.toString(), range.second.toString())
        }

    private val _currentDate = MutableStateFlow(LocalDate.now())

    val todayCourses: StateFlow<List<CourseScheduleItem>> = _currentDate
        .flatMapLatest { d ->
            val dayStr = d.toString()
            repository.observeCoursesInRange(dayStr, dayStr)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val grades: StateFlow<GradeSummary?> = repository.observeGrades()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val studyPlanBundle: StateFlow<StudyPlanBundle?> = repository.observeStudyPlanBundle()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val studyPlanTerms: StateFlow<List<Int>> = studyPlanBundle
        .map { bundle ->
            bundle?.groups
                ?.flatMap { it.courses }
                ?.flatMap { it.suggestedTerms }
                ?.distinct()
                ?.sorted()
                .orEmpty()
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val gradeMetrics: StateFlow<GradeMetrics> = combine(grades, studyPlanBundle) { g, plan ->
        val examCodes = plan?.groups
            ?.flatMap { it.courses }
            ?.filter { it.examMode.contains("考试") }
            ?.map { it.courseCode }
            ?.toSet()
            .orEmpty()
        GradeMetricsCalculator.computeMetrics(g, examCodes)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GradeMetricsCalculator.computeMetrics(null))

    val examTasks: StateFlow<List<ExamTaskItem>> = currentSemester.flatMapLatest { sem ->
        if (sem == null) flowOf(emptyList()) else repository.observeExamTasks(sem.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val otherExams: StateFlow<OtherExamsBundle?> = repository.observeOtherExams()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val schoolCalendar: StateFlow<SchoolCalendarInfo?> = currentSemester.flatMapLatest { sem ->
        if (sem == null) flowOf(null) else repository.observeSchoolCalendar(sem.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val semesterCourses: StateFlow<List<CourseScheduleItem>> = currentSemester.flatMapLatest { sem ->
        if (sem == null) flowOf(emptyList()) else repository.observeCoursesForSemester(sem.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _syncedCalendarMonths = MutableStateFlow<Set<java.time.YearMonth>>(emptySet())
    val syncedCalendarMonths: StateFlow<Set<java.time.YearMonth>> = _syncedCalendarMonths.asStateFlow()
    private val syncingCalendarMonths = mutableSetOf<java.time.YearMonth>()

    val campuses: StateFlow<List<CampusInfo>> = repository.observeCampuses()
        .map { list ->
            list.filterNot { it.name.contains("临床学院") }
                .sortedBy { c ->
                    when {
                        c.name.contains("杏林") -> 0
                        c.name.contains("梅山") -> 1
                        c.name.contains("翡翠") -> 2
                        c.name.contains("见习") -> 3
                        else -> 10
                    }
                }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedBuildingId = MutableStateFlow("")
    val selectedBuildingId: StateFlow<String> = _selectedBuildingId.asStateFlow()

    private val _selectedRoomDate = MutableStateFlow(LocalDate.now().toString())
    val selectedRoomDate: StateFlow<String> = _selectedRoomDate.asStateFlow()

    val emptyRooms: StateFlow<List<ClassroomOccupancyItem>> = combine(_selectedBuildingId, _selectedRoomDate) { bId, d ->
        bId to d
    }.flatMapLatest { (bId, d) ->
        if (bId.isBlank()) flowOf(emptyList()) else repository.observeBuildingOccupancy(bId, d)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _electiveStatus = MutableStateFlow<ElectiveCourseStatus?>(null)
    val electiveStatus: StateFlow<ElectiveCourseStatus?> = _electiveStatus.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _activeLoginMode = MutableStateFlow<LoginMode?>(null)
    val activeLoginMode: StateFlow<LoginMode?> = _activeLoginMode.asStateFlow()

    val isStaleOver24h: StateFlow<Boolean> = preferences.map { prefs ->
        prefs.lastSyncEpochMs > 0L && (System.currentTimeMillis() - prefs.lastSyncEpochMs) > 24L * 3600_000L
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        // Safety fallback so the splash screen never stalls indefinitely if storage/decoder hangs
        viewModelScope.launch {
            delay(1500L)
            if (!_isStartupReady.value) {
                _isStartupReady.value = true
            }
        }

        // Load preferences and pre-decode custom wallpaper before lifting the splash screen
        viewModelScope.launch {
            var lastDecodedUri: String? = null
            var lastDecodedLandscapeUri: String? = null
            sessionStore.preferencesFlow.collect { prefs ->
                _preferences.value = prefs
                if (_selectedBuildingId.value.isBlank() && prefs.lastEmptyRoomBuildingId.isNotBlank()) {
                    _selectedBuildingId.value = prefs.lastEmptyRoomBuildingId
                }
                val targetUri = prefs.customBgUri
                if (targetUri != lastDecodedUri) {
                    lastDecodedUri = targetUri
                    if (targetUri.isBlank()) {
                        wallpaperDecodeJob?.cancel()
                        _wallpaperDecoded.value = null
                    } else if (!_isStartupReady.value) {
                        val decoded = withContext(Dispatchers.IO) {
                            decodeWallpaper(getApplication<Application>(), targetUri)
                        }
                        if (_preferences.value.customBgUri == targetUri) {
                            _wallpaperDecoded.value = decoded
                        }
                    } else {
                        wallpaperDecodeJob?.cancel()
                        wallpaperDecodeJob = viewModelScope.launch {
                            val decoded = withContext(Dispatchers.IO) {
                                decodeWallpaper(getApplication<Application>(), targetUri)
                            }
                            if (_preferences.value.customBgUri == targetUri) {
                                _wallpaperDecoded.value = decoded
                            }
                        }
                    }
                }
                val targetLandUri = prefs.customLandscapeBgUri
                if (targetLandUri != lastDecodedLandscapeUri) {
                    lastDecodedLandscapeUri = targetLandUri
                    if (targetLandUri.isBlank()) {
                        landscapeWallpaperDecodeJob?.cancel()
                        _landscapeWallpaperDecoded.value = null
                    } else {
                        landscapeWallpaperDecodeJob?.cancel()
                        landscapeWallpaperDecodeJob = viewModelScope.launch {
                            val decoded = withContext(Dispatchers.IO) {
                                decodeWallpaper(getApplication<Application>(), targetLandUri)
                            }
                            if (_preferences.value.customLandscapeBgUri == targetLandUri) {
                                _landscapeWallpaperDecoded.value = decoded
                            }
                        }
                    }
                }
                if (!_isStartupReady.value) {
                    _isStartupReady.value = true
                }
            }
        }

        // Keep today's date stream fresh across midnight when app stays alive in memory
        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                val latestDate = LocalDate.now()
                if (_currentDate.value != latestDate) {
                    _currentDate.value = latestDate
                }
            }
        }

        // Silent startup sync — defer slightly so cold-start first navigation never competes with Room/widget writes
        viewModelScope.launch {
            delay(2500L)
            if (sessionStore.loadJwwxSession() != null) {
                syncAllNow(silent = true)
            }
        }
    }

    fun syncAllNow(silent: Boolean = false) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            when (val res = repository.syncJwwxAll()) {
                is SyncOutcome.Success -> {
                    if (!silent) _toastMessage.value = "课表和成绩都帮你悄悄拉到最新啦 ✨"
                    WidgetUpdater.updateAllWidgets(getApplication())
                    getApplication<Application>().sendBroadcast(
                        Intent(AcademicSyncWorker.ACTION_ACADEMIC_DATA_UPDATED).setPackage(getApplication<Application>().packageName)
                    )
                    updateLiveClassNotification()
                }
                is SyncOutcome.AuthExpired -> {
                    if (!silent) _toastMessage.value = res.reason
                }
                is SyncOutcome.NetworkFailure -> {
                    if (!silent) _toastMessage.value = "网络不佳，已保留离线缓存"
                }
            }
            _isSyncing.value = false
            refreshCampusJwglIfReachable(force = !silent)
        }
    }

    suspend fun probeCampusJwglReachable(): Boolean =
        withContext(Dispatchers.IO) { httpClient.isCampusJwglReachable(forceRefresh = true) }

    fun onAppForegrounded() {
        val latestDate = LocalDate.now()
        if (_currentDate.value != latestDate) {
            _currentDate.value = latestDate
        }
        updateLiveClassNotification()
        refreshCampusJwglIfReachable(force = false)
    }

    private fun refreshCampusJwglIfReachable(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && lastCampusAutoSyncAtMs > 0L && (now - lastCampusAutoSyncAtMs) < 5L * 60_000L) {
            return
        }
        viewModelScope.launch {
            val hasLogin = sessionStore.loadJwwxSession() != null || sessionStore.loadJwglSession() != null
            if (!hasLogin) return@launch
            val onCampus = withContext(Dispatchers.IO) { httpClient.isCampusJwglReachable(forceRefresh = force) }
            if (!onCampus) return@launch
            lastCampusAutoSyncAtMs = System.currentTimeMillis()
            val refreshedElective = repository.syncJwglOnCampusSilent(currentSemester.value?.id)
            if (refreshedElective != null) {
                _electiveStatus.value = refreshedElective
            }
        }
    }

    fun selectWeek(week: Int) {
        val target = week.coerceIn(1, 25)
        _selectedWeek.value = target
        val sem = currentSemester.value ?: return
        viewModelScope.launch {
            runCatching { repository.syncWeekCourses(sem, target) }
        }
    }

    /**
     * Stale-while-revalidate silent refreshes for real-time screens.
     * Existing cached Room data renders instantaneously without blocking loaders.
     */
    fun onEnterGradesScreen() {
        viewModelScope.launch { repository.refreshGradesSilent() }
    }

    fun onEnterEmptyRoomsScreen(campusId: String? = null, buildingId: String? = null) {
        viewModelScope.launch {
            val prefs = preferences.value
            val chosenCampus = campusId ?: prefs.activeCampusId
            val currentCampuses = campuses.value
            val validBuildingIds = currentCampuses.flatMap { it.buildings }.map { it.id }.toSet()
            val savedBuilding = prefs.lastEmptyRoomBuildingId.takeIf {
                it.isNotBlank() && (validBuildingIds.isEmpty() || it in validBuildingIds)
            }
            val currentSelection = _selectedBuildingId.value.takeIf {
                it.isNotBlank() && (validBuildingIds.isEmpty() || it in validBuildingIds)
            }
            val fallbackBuilding = currentCampuses.firstOrNull { it.id == chosenCampus }?.buildings?.firstOrNull()?.id
                ?: currentCampuses.firstOrNull { it.buildings.isNotEmpty() }?.buildings?.firstOrNull()?.id
                ?: "4"
            val bId = buildingId ?: currentSelection ?: savedBuilding ?: fallbackBuilding
            _selectedBuildingId.value = bId
            repository.refreshCampusesAndOccupancySilent(bId, _selectedRoomDate.value)
            val refreshed = campuses.value
            val refreshedIds = refreshed.flatMap { it.buildings }.map { it.id }.toSet()
            if (refreshedIds.isNotEmpty() && _selectedBuildingId.value !in refreshedIds) {
                val firstB = refreshed.firstOrNull { it.id == chosenCampus }?.buildings?.firstOrNull()?.id
                    ?: refreshed.firstOrNull { it.buildings.isNotEmpty() }?.buildings?.firstOrNull()?.id
                if (!firstB.isNullOrBlank()) {
                    _selectedBuildingId.value = firstB
                    repository.refreshCampusesAndOccupancySilent(firstB, _selectedRoomDate.value)
                }
            }
        }
    }

    fun selectBuilding(campusId: String, buildingId: String) {
        _selectedBuildingId.value = buildingId
        viewModelScope.launch {
            val resolvedCampus = campusId.ifBlank {
                campuses.value.firstOrNull { c -> c.buildings.any { it.id == buildingId } }?.id.orEmpty()
            }
            sessionStore.setLastEmptyRoomLocation(resolvedCampus, buildingId)
            repository.refreshCampusesAndOccupancySilent(buildingId, _selectedRoomDate.value)
        }
    }

    fun selectRoomDate(date: String) {
        _selectedRoomDate.value = date
        val bId = _selectedBuildingId.value
        if (bId.isNotBlank()) {
            viewModelScope.launch { repository.refreshCampusesAndOccupancySilent(bId, date) }
        }
    }

    fun onEnterExamsAndCalendar() {
        viewModelScope.launch {
            val sem = currentSemester.value
            sem?.id?.let { semId ->
                repository.refreshExamTasksSilent(semId)
            }
            repository.refreshOtherExamsSilent()
        }
    }

    /**
     * Called on TodayScreen. Never hits WebVPN (`jwgl`) on every tab switch so opening or switching
     * back to Today never causes `sessionExpired` flips or banner flashes.
     */
    fun onEnsureTodayCalendarLoaded() {
        val sem = currentSemester.value ?: return
        syncCalendarMonth(java.time.YearMonth.now())
        viewModelScope.launch {
            if (schoolCalendar.value == null &&
                sessionStore.loadJwglSession() != null &&
                !preferences.value.jwglSessionExpired
            ) {
                repository.refreshSchoolCalendarSilent(sem.id)
            }
        }
    }

    fun onEnterSchoolCalendar() {
        viewModelScope.launch {
            val sem = currentSemester.value
            sem?.id?.let { semId ->
                repository.refreshExamTasksSilent(semId)
                if (schoolCalendar.value == null || !preferences.value.jwglSessionExpired) {
                    repository.refreshSchoolCalendarSilent(semId)
                }
            }
            if (sem != null) {
                syncCalendarMonth(java.time.YearMonth.now())
            }
        }
    }

    fun syncCalendarMonth(yearMonth: java.time.YearMonth) {
        val sem = currentSemester.value ?: return
        if (yearMonth in _syncedCalendarMonths.value || yearMonth in syncingCalendarMonths) return
        syncingCalendarMonths.add(yearMonth)
        viewModelScope.launch {
            try {
                val ok = repository.syncCoursesForDateRange(
                    semester = sem,
                    startDate = yearMonth.atDay(1),
                    endDate = yearMonth.atEndOfMonth()
                )
                if (ok) {
                    _syncedCalendarMonths.value = _syncedCalendarMonths.value + yearMonth
                }
            } finally {
                syncingCalendarMonths.remove(yearMonth)
            }
        }
    }

    fun onEnterStudyPlan() {
        viewModelScope.launch {
            val outcome = repository.refreshStudyPlanSilent()
            if (outcome is SyncOutcome.AuthExpired && studyPlanBundle.value == null) {
                _toastMessage.value = "请先连接电脑版教务以同步培养计划"
            }
        }
    }

    fun refreshStudyPlanManually(onNeedWebVpnNotice: () -> Unit) {
        viewModelScope.launch {
            val onCampus = withContext(Dispatchers.IO) { httpClient.isCampusJwglReachable(forceRefresh = true) }
            if (!onCampus) {
                onNeedWebVpnNotice()
                return@launch
            }
            _toastMessage.value = "正在通过校园网刷新培养计划…"
            when (repository.refreshStudyPlanSilent()) {
                is SyncOutcome.Success -> _toastMessage.value = "培养计划刷新成功 ✨"
                is SyncOutcome.AuthExpired -> openLogin(LoginMode.WEBVPN_JWGL)
                is SyncOutcome.NetworkFailure -> _toastMessage.value = "刷新失败，请稍后重试"
            }
        }
    }

    fun refreshSchoolCalendarManually(onNeedWebVpnNotice: () -> Unit) {
        viewModelScope.launch {
            val semId = currentSemester.value?.id
            if (semId.isNullOrBlank()) {
                _toastMessage.value = "尚未同步到当前学期，请先同步课表"
                return@launch
            }
            val onCampus = withContext(Dispatchers.IO) { httpClient.isCampusJwglReachable(forceRefresh = true) }
            if (!onCampus) {
                onNeedWebVpnNotice()
                return@launch
            }
            _toastMessage.value = "正在通过校园网刷新校历…"
            repository.refreshExamTasksSilent(semId)
            when (repository.refreshSchoolCalendarSilent(semId)) {
                is SyncOutcome.Success -> _toastMessage.value = "学期校历刷新成功 ✨"
                is SyncOutcome.AuthExpired -> openLogin(LoginMode.WEBVPN_JWGL)
                is SyncOutcome.NetworkFailure -> _toastMessage.value = "刷新失败，请稍后重试"
            }
        }
    }

    fun onEnterElective() {
        viewModelScope.launch {
            repository.fetchElectiveStatus()
                .onSuccess { _electiveStatus.value = it }
                .onFailure { err ->
                    if (err is com.haoan.ahmujw.core.network.SessionExpiredException) {
                        _toastMessage.value = "请先连接电脑版教务"
                    }
                }
        }
    }

    fun openLogin(mode: LoginMode = LoginMode.PRIMARY_MOBILE) {
        _activeLoginMode.value = mode
    }

    fun closeLogin() {
        _activeLoginMode.value = null
    }

    fun handleJwwxSecretKey(secretKey: String) {
        viewModelScope.launch {
            runCatching {
                val session = jwwxApi.exchangeOidcSecretKey(secretKey)
                sessionStore.saveJwwxSession(session)
                silentAuthRefresher.resetNeedsLoginCooldown()
                syncAllNow(silent = true)
            }.onFailure {
                _toastMessage.value = "登录凭证换取失败，请重试"
            }
        }
    }

    fun handleJwglCookies(cookies: List<StoredCookie>, useWebVpn: Boolean) {
        viewModelScope.launch {
            httpClient.cookieJar.replaceAllFromWebView(cookies, useWebVpn = useWebVpn)
            sessionStore.saveJwglSession(JwglSession(cookies = cookies, useWebVpn = useWebVpn))
            silentAuthRefresher.resetNeedsLoginCooldown()
            onEnterStudyPlan()
            currentSemester.value?.id?.let { repository.refreshSchoolCalendarSilent(it) }
            repository.refreshOtherExamsSilent()
            repository.fetchElectiveStatus().onSuccess { _electiveStatus.value = it }
        }
    }

    fun handleUnifiedLoginCompleted() {
        val completedMode = _activeLoginMode.value
        _activeLoginMode.value = null
        _toastMessage.value = if (completedMode == LoginMode.WEBVPN_JWGL) {
            "电脑版教务已连接，正在同步数据…"
        } else {
            "登录成功，正在同步课表和成绩…"
        }
    }

    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { sessionStore.setThemeMode(mode) } }
    fun setGlassLevel(level: GlassLevel) { viewModelScope.launch { sessionStore.setGlassLevel(level) } }
    fun setGlassBlur(level: Float) { viewModelScope.launch { sessionStore.setGlassBlur(level) } }
    fun setCardGlassBlur(level: Float) { viewModelScope.launch { sessionStore.setCardGlassBlur(level) } }
    fun setMenuGlassBlur(level: Float) { viewModelScope.launch { sessionStore.setMenuGlassBlur(level) } }
    fun setUseCustomBg(enabled: Boolean) { viewModelScope.launch { sessionStore.setUseCustomBg(enabled) } }
    fun setShowWeekend(show: Boolean) { viewModelScope.launch { sessionStore.setShowWeekend(show) } }
    fun setDailyUnits(units: Int) { viewModelScope.launch { sessionStore.setDailyUnits(units) } }
    fun setCustomBells(bells: List<BellPeriod>) { viewModelScope.launch { sessionStore.setCustomBellPeriods(bells) } }
    fun setBackgroundSettings(uri: String, brightness: Float, opacity: Float, pages: Set<String>) {
        viewModelScope.launch { sessionStore.setBackgroundSettings(uri, brightness, opacity, pages) }
    }
    fun setLandscapeBackgroundSettings(fit: String, landscapeUri: String) {
        viewModelScope.launch { sessionStore.setLandscapeBackgroundSettings(fit, landscapeUri) }
    }
    fun saveCountdowns(items: List<CountdownItem>) {
        viewModelScope.launch {
            sessionStore.saveCountdowns(items)
            WidgetUpdater.updateAllWidgets(getApplication())
        }
    }
    fun saveCustomSchedules(items: List<CustomScheduleItem>) {
        viewModelScope.launch {
            sessionStore.saveCustomSchedules(items)
            WidgetUpdater.updateAllWidgets(getApplication())
            withContext(Dispatchers.IO) {
                ClassReminderScheduler.refreshFromDatabaseAndSchedule(getApplication())
            }
        }
    }

    fun setLiveClassReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            sessionStore.setLiveClassReminderEnabled(enabled)
            withContext(Dispatchers.IO) {
                ClassReminderScheduler.refreshFromDatabaseAndSchedule(getApplication())
            }
        }
    }

    fun setPreClassReminderMinutes(minutes: Int) {
        viewModelScope.launch {
            sessionStore.setPreClassReminderMinutes(minutes)
            withContext(Dispatchers.IO) {
                ClassReminderScheduler.refreshFromDatabaseAndSchedule(getApplication())
            }
        }
    }

    fun setBackgroundReminderWakeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            sessionStore.setBackgroundReminderWakeEnabled(enabled)
            withContext(Dispatchers.IO) {
                ClassReminderScheduler.refreshFromDatabaseAndSchedule(getApplication())
            }
        }
    }

    fun setExamReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            sessionStore.setExamReminderEnabled(enabled)
            withContext(Dispatchers.IO) {
                ClassReminderScheduler.refreshFromDatabaseAndSchedule(getApplication())
            }
        }
    }

    fun saveWidgetStyle(config: WidgetStyleConfig) {
        viewModelScope.launch {
            sessionStore.saveWidgetStyle(config)
            WidgetUpdater.updateAllWidgets(getApplication())
            withContext(Dispatchers.IO) {
                ClassReminderScheduler.refreshFromDatabaseAndSchedule(getApplication())
            }
        }
    }

    fun logout(clearCache: Boolean) {
        viewModelScope.launch {
            repository.logout(clearCache)
            _toastMessage.value = "已退出登录"
            WidgetUpdater.updateAllWidgets(getApplication())
        }
    }

    fun markTeachingBackHintShown() {
        viewModelScope.launch {
            sessionStore.markTeachingBackHintShown()
        }
    }

    suspend fun refreshKjyySilently(): SilentRefreshOutcome =
        silentAuthRefresher.refresh(RefreshTarget.KJYY)

    fun saveKjyyToken(token: String) {
        silentAuthRefresher.resetNeedsLoginCooldown()
        viewModelScope.launch {
            sessionStore.saveKjyySession(KjyySession(token = token, savedAtEpochMs = System.currentTimeMillis()))
        }
    }

    fun clearKjyySession() {
        viewModelScope.launch {
            sessionStore.clearKjyySession()
        }
    }

    fun showToast(message: String) { _toastMessage.value = message }

    fun clearToast() { _toastMessage.value = null }

    fun updateLiveClassNotification() {
        viewModelScope.launch(Dispatchers.IO) {
            ClassReminderScheduler.refreshFromDatabaseAndSchedule(getApplication())
        }
    }

    fun inspectLiveNotificationStatus(): LiveNotificationDiagnostic =
        LiveClassNotificationManager.inspectDiagnostic(getApplication())

    fun openNotificationSystemSettings() {
        LiveClassNotificationManager.openNotificationSettings(getApplication())
    }

    fun openLiveNotificationSystemSettings() {
        LiveClassNotificationManager.openPromotionOrNotificationSettings(getApplication())
    }

    fun openExactAlarmSystemSettings() {
        LiveClassNotificationManager.openExactAlarmSettings(getApplication())
    }

    fun openBatteryKeepAliveSystemSettings() {
        LiveClassNotificationManager.openBatteryKeepAliveSettings(getApplication())
    }

    private fun decodeWallpaper(context: Context, rawUri: String): WallpaperDecoded? = runCatching {
        val uri = Uri.parse(rawUri)
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val maxDim = 1920
            val w = info.size.width
            val h = info.size.height
            if (w > maxDim || h > maxDim) {
                val scale = maxOf(w, h) / maxDim.toFloat()
                decoder.setTargetSize((w / scale).toInt(), (h / scale).toInt())
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val sampleSize = 32
        val thumb = Bitmap.createScaledBitmap(bmp, sampleSize, sampleSize, true)
        var lumSum = 0.0
        var topLumSum = 0.0
        val topRows = 10
        val topCount = sampleSize * topRows
        val pixels = IntArray(sampleSize * sampleSize)
        thumb.getPixels(pixels, 0, sampleSize, 0, 0, sampleSize, sampleSize)
        thumb.recycle()
        for (i in pixels.indices) {
            val px = pixels[i]
            val r = ((px shr 16) and 0xFF) / 255.0
            val g = ((px shr 8) and 0xFF) / 255.0
            val b = (px and 0xFF) / 255.0
            val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
            lumSum += lum
            if (i < topCount) {
                topLumSum += lum
            }
        }
        WallpaperDecoded(
            uri = rawUri,
            imageBitmap = bmp.asImageBitmap(),
            averageLuminance = (lumSum / pixels.size).toFloat(),
            topLuminance = (topLumSum / topCount).toFloat(),
            sampleGrid = pixels,
            sampleWidth = sampleSize,
            sampleHeight = sampleSize
        )
    }.getOrNull()
}
