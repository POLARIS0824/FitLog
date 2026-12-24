package com.example.fitlog.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiarySummary
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.Vault
import com.example.fitlog.core.model.findByTag
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(
    private val vaults: VaultRepository,
    private val diaryFileStore: DiaryFileStore,
    private val trainingTemplateStore: TrainingTemplateStore,
    private val exerciseCatalogStore: ExerciseCatalogStore,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {
    private data class VaultData(
        val vault: Vault,
        val summaries: List<DiarySummary>,
        val templates: List<TrainingTemplate>,
        val catalog: List<ExerciseDefinition>,
        val revision: Long,
    )

    private sealed interface SessionEvent {
        data object Checking : SessionEvent
        data object Loading : SessionEvent
        data object Empty : SessionEvent
        data class Loaded(val data: VaultData) : SessionEvent
        data class LoadFailed(val error: CalendarError) : SessionEvent
        data class RefreshFailed(val error: CalendarError) : SessionEvent
    }

    private val _uiState = MutableStateFlow(CalendarUiState())
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    private val retryTrigger = MutableStateFlow(0L)
    private val refreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val sessionData = MutableStateFlow<VaultData?>(null)

    private var sessionActive: Boolean = false
    private var previewRequestId: Long = 0L
    private var lastPreviewDate: DiaryDate? = null
    private var lastPreviewRevision: Long = -1L
    private var previewJob: Job? = null

    init {
        viewModelScope.launch {
            combine(vaults.status, retryTrigger) { status, retry -> status to retry }
                .flatMapLatest { (status, _) ->
                    when (status) {
                        is VaultStatus.Ready -> observeReadyVault(status.vault)
                        VaultStatus.Checking -> flowOf(SessionEvent.Checking)
                        VaultStatus.None, is VaultStatus.Unavailable -> flowOf(SessionEvent.Empty)
                    }
                }
                .collect(::handleSessionEvent)
        }
    }

    fun onAction(action: CalendarAction) {
        when (action) {
            is CalendarAction.SelectDay -> selectDay(action.date)
            is CalendarAction.GoToMonth -> goToMonth(action.yearMonth)
            CalendarAction.RetryLoad -> {
                if (vaults.status.value is VaultStatus.Ready) {
                    retryTrigger.update { it + 1L }
                }
            }
            CalendarAction.RetryPreview -> retryPreview()
            CalendarAction.ClearError -> {
                _uiState.update { it.copy(error = null) }
            }
        }
    }

    fun refreshIfNeeded() {
        if (sessionData.value == null) return
        if (!sessionActive) {
            retryTrigger.update { it + 1L }
        } else {
            refreshTrigger.tryEmit(Unit)
        }
    }

    private fun observeReadyVault(vault: Vault): Flow<SessionEvent> {
        var revision = 0L
        var hasEmitted = false
        return combine(
            diaryFileStore.observeSummaries(vault, refreshTrigger),
            trainingTemplateStore.observe(vault).distinctUntilChanged(),
            exerciseCatalogStore.observe(vault).distinctUntilChanged(),
        ) { summaries, templates, catalog ->
            revision += 1L
            hasEmitted = true
            SessionEvent.Loaded(
                VaultData(
                    vault = vault,
                    summaries = summaries,
                    templates = templates,
                    catalog = catalog,
                    revision = revision,
                ),
            ) as SessionEvent
        }
            .onStart { emit(SessionEvent.Loading) }
            .catch { throwable ->
                if (throwable is CancellationException) throw throwable
                val error = throwable.toCalendarError()
                emit(
                    if (hasEmitted) {
                        SessionEvent.RefreshFailed(error)
                    } else {
                        SessionEvent.LoadFailed(error)
                    },
                )
            }
    }

    private fun handleSessionEvent(event: SessionEvent) {
        when (event) {
            SessionEvent.Checking -> {
                resetSession(clearNavigationMemory = true)
                _uiState.update {
                    it.copy(
                        loadState = CalendarLoadState.Loading,
                        previewState = CalendarPreviewState.None,
                    )
                }
            }
            SessionEvent.Loading -> {
                rememberNavigationState()
                resetSession(clearNavigationMemory = false)
                _uiState.update {
                    it.copy(
                        loadState = CalendarLoadState.Loading,
                        previewState = CalendarPreviewState.None,
                        error = null,
                    )
                }
            }
            SessionEvent.Empty -> {
                resetSession(clearNavigationMemory = true)
                val today = todayProvider()
                val pages = buildCalendarMonthPages(
                    summaries = emptyList(),
                    today = today,
                )
                _uiState.value = CalendarUiState(
                    loadState = CalendarLoadState.Ready(
                        month = buildCalendarMonth(
                            summaries = emptyList(),
                            yearMonth = YearMonth.from(today),
                            today = today,
                        ),
                        pages = pages,
                    ),
                )
            }
            is SessionEvent.Loaded -> {
                val previous = sessionData.value
                val sameAsRememberedVault = lastViewedVaultId == event.data.vault.id
                val isNewSession = if (previous != null) {
                    previous.vault.id != event.data.vault.id
                } else {
                    !sameAsRememberedVault
                }
                sessionData.value = event.data
                sessionActive = true
                lastViewedVaultId = event.data.vault.id
                val pages = buildCalendarMonthPages(
                    summaries = event.data.summaries,
                    today = todayProvider(),
                )
                val previousMonth = currentMonth()?.takeIf { pages.range.contains(it.yearMonth) }
                val rememberedMonth = lastViewedYearMonth?.takeIf { sameAsRememberedVault && pages.range.contains(it) }
                val targetYearMonth = when {
                    isNewSession -> YearMonth.from(pages.today)
                    previousMonth != null -> previousMonth.yearMonth
                    rememberedMonth != null -> rememberedMonth
                    else -> YearMonth.from(pages.today)
                }
                val preferredDate = when {
                    isNewSession -> null
                    previousMonth != null -> previousMonth.selectedDay?.date
                    sameAsRememberedVault -> lastSelectedDate
                    else -> null
                }
                publishMonth(
                    data = event.data,
                    pages = pages,
                    yearMonth = targetYearMonth,
                    preferredDate = preferredDate,
                    clearError = true,
                )
            }
            is SessionEvent.LoadFailed -> {
                resetSession(clearNavigationMemory = false)
                _uiState.update {
                    it.copy(
                        loadState = CalendarLoadState.Error(event.error),
                        previewState = CalendarPreviewState.None,
                    )
                }
            }
            is SessionEvent.RefreshFailed -> {
                rememberNavigationState()
                sessionActive = false
                _uiState.update { it.copy(error = event.error) }
            }
        }
    }

    private var lastViewedVaultId: com.example.fitlog.core.model.VaultId? = null
    private var lastViewedYearMonth: YearMonth? = null
    private var lastSelectedDate: DiaryDate? = null

    private fun rememberNavigationState() {
        val month = currentMonth() ?: return
        lastViewedYearMonth = month.yearMonth
        lastSelectedDate = month.selectedDay?.date
        sessionData.value?.vault?.id?.let { lastViewedVaultId = it }
    }

    private fun resetSession(clearNavigationMemory: Boolean = false) {
        previewJob?.cancel()
        sessionData.value = null
        sessionActive = false
        lastPreviewDate = null
        lastPreviewRevision = -1L
        if (clearNavigationMemory) {
            lastViewedVaultId = null
            lastViewedYearMonth = null
            lastSelectedDate = null
        }
    }

    private fun selectDay(date: DiaryDate) {
        val data = sessionData.value ?: return
        val ready = _uiState.value.loadState as? CalendarLoadState.Ready ?: return
        val month = ready.month
        val day = month.weeks
            .asSequence()
            .flatten()
            .firstOrNull { cell -> cell?.date == date && cell.hasRecord }
            ?: return
        if (month.selectedDay?.date == date) return
        previewJob?.cancel()
        _uiState.update { state ->
            val current = state.loadState as? CalendarLoadState.Ready
                ?: return@update state
            state.copy(
                loadState = CalendarLoadState.Ready(
                    month = current.month.copy(selectedDay = day),
                    pages = current.pages,
                ),
                previewState = CalendarPreviewState.Loading(
                    date = day.date,
                    previous = state.previewState.displayedPreview(),
                ),
            )
        }
        launchPreviewLoad(data, day.date)
    }

    private fun goToMonth(yearMonth: YearMonth) {
        val data = sessionData.value ?: return
        val ready = _uiState.value.loadState as? CalendarLoadState.Ready ?: return
        if (ready.month.yearMonth == yearMonth) return
        if (!ready.pages.range.contains(yearMonth)) return
        publishMonth(
            data = data,
            pages = ready.pages,
            yearMonth = yearMonth,
            preferredDate = null,
        )
    }

    private fun retryPreview() {
        val data = sessionData.value ?: return
        val ready = _uiState.value.loadState as? CalendarLoadState.Ready ?: return
        val selectedDay = ready.month.selectedDay ?: return
        previewJob?.cancel()
        _uiState.update { state ->
            state.copy(
                previewState = CalendarPreviewState.Loading(
                    date = selectedDay.date,
                    previous = state.previewState.displayedPreview(),
                ),
            )
        }
        launchPreviewLoad(data, selectedDay.date)
    }

    private fun currentMonth(): CalendarMonth? =
        (_uiState.value.loadState as? CalendarLoadState.Ready)?.month

    private fun publishMonth(
        data: VaultData,
        pages: CalendarMonthPages,
        yearMonth: YearMonth,
        preferredDate: DiaryDate?,
        clearError: Boolean = false,
    ) {
        val month = buildCalendarMonth(
            summaries = data.summaries,
            yearMonth = yearMonth,
            today = pages.today,
            preferredDate = preferredDate,
        )
        val selectedDay = month.selectedDay
        val existingPreview = _uiState.value.previewState
        val skipPreviewReload = selectedDay != null &&
            lastPreviewDate == selectedDay.date &&
            lastPreviewRevision == data.revision &&
            (existingPreview is CalendarPreviewState.Ready ||
                (existingPreview is CalendarPreviewState.Loading && previewJob?.isActive == true))
        if (!skipPreviewReload) {
            previewJob?.cancel()
        }
        val nextPreviewState = when {
            selectedDay == null -> CalendarPreviewState.None
            existingPreview.isForDate(selectedDay.date) -> existingPreview
            else -> CalendarPreviewState.Loading(
                date = selectedDay.date,
                previous = existingPreview.displayedPreview(),
            )
        }
        _uiState.update {
            it.copy(
                loadState = CalendarLoadState.Ready(
                    month = month,
                    pages = pages,
                ),
                previewState = nextPreviewState,
                error = if (clearError) null else it.error,
            )
        }
        if (selectedDay != null && !skipPreviewReload) {
            launchPreviewLoad(data, selectedDay.date)
        }
    }

    private fun launchPreviewLoad(data: VaultData, date: DiaryDate) {
        previewJob?.cancel()
        previewRequestId += 1L
        val requestId = previewRequestId
        lastPreviewDate = date
        lastPreviewRevision = data.revision
        previewJob = viewModelScope.launch {
            val previewState = try {
                val draft = diaryFileStore.readDraft(data.vault, date, data.catalog)
                if (draft == null) {
                    CalendarPreviewState.Error(date, CalendarError.Generic)
                } else {
                    val focus = draft.focus
                    val templateName = if (focus != null && !focus.isRestDay) {
                        data.templates.findByTag(focus.tag)?.name
                    } else {
                        null
                    }
                    CalendarPreviewState.Ready(
                        CalendarPreview(
                            date = date,
                            focus = focus,
                            templateName = templateName,
                            exercises = draft.exercises,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                CalendarPreviewState.Error(date, e.toCalendarError())
            }
            if (
                requestId == previewRequestId &&
                sessionData.value?.vault?.id == data.vault.id &&
                isSelectedPreviewDate(date)
            ) {
                _uiState.update { it.copy(previewState = previewState) }
            }
        }
    }

    private fun isSelectedPreviewDate(date: DiaryDate): Boolean {
        val month = (_uiState.value.loadState as? CalendarLoadState.Ready)?.month ?: return false
        return month.selectedDay?.date == date
    }

    private fun CalendarPreviewState.isForDate(date: DiaryDate): Boolean = when (this) {
        CalendarPreviewState.None -> false
        is CalendarPreviewState.Loading -> this.date == date
        is CalendarPreviewState.Ready -> preview.date == date
        is CalendarPreviewState.Error -> this.date == date
    }

    private fun CalendarPreviewState.displayedPreview(): CalendarPreview? = when (this) {
        CalendarPreviewState.None -> null
        is CalendarPreviewState.Loading -> previous
        is CalendarPreviewState.Ready -> preview
        is CalendarPreviewState.Error -> null
    }

    private fun Throwable.toCalendarError(): CalendarError {
        val text = message?.takeIf { it.isNotBlank() } ?: return CalendarError.Generic
        return CalendarError.Message(text)
    }

    companion object {
        fun factory(
            vaults: VaultRepository,
            diaryFileStore: DiaryFileStore,
            trainingTemplateStore: TrainingTemplateStore,
            exerciseCatalogStore: ExerciseCatalogStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CalendarViewModel(
                    vaults = vaults,
                    diaryFileStore = diaryFileStore,
                    trainingTemplateStore = trainingTemplateStore,
                    exerciseCatalogStore = exerciseCatalogStore,
                )
            }
        }
    }
}
