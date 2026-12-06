package com.algions.schoolmanagement.notifications

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.algions.schoolmanagement.network.CreateShowcaseNoticeRequest
import com.algions.schoolmanagement.network.NetworkResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

data class NotificationCenterUiState(
    val unreadCount: Long = 0L,
    val selectedFilter: NotificationFilter = NotificationFilter.ALL,
    val items: List<NotificationItem> = emptyList(),
    val currentPage: Int = 0,
    val totalPages: Int = 1,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val isMarkingAllRead: Boolean = false,
    val selectedNotification: NotificationItem? = null,
    val isLoadingDetail: Boolean = false,
    val detailErrorMessage: String? = null,
    val preferences: NotificationPreferences = NotificationPreferences(),
    val isLoadingPreferences: Boolean = false,
    val isSavingPreferences: Boolean = false,
    val preferencesMessage: String? = null,
    val preferencesIsError: Boolean = false,
    val capabilities: ShowcaseCapabilities = ShowcaseCapabilities(),
    val isSendingShowcaseAction: Boolean = false,
    val showcaseFeedbackMessage: String? = null,
) {
    val hasMorePages: Boolean
        get() = currentPage + 1 < totalPages
}

@Stable
class NotificationCenterStateHolder(
    private val repository: NotificationRepository,
    private val scope: CoroutineScope,
    private val onAuthExpired: () -> Unit = {},
    private val onNoticePublished: () -> Unit = {},
) {
    var state by mutableStateOf(NotificationCenterUiState())
        private set

    fun refreshUnreadCount() {
        scope.launch {
            when (val result = repository.getUnreadCount()) {
                is NetworkResult.Success -> state = state.copy(unreadCount = result.data)
                is NetworkResult.Error -> if (result.isAuthExpired) onAuthExpired()
            }
        }
    }

    fun loadInbox(showLoading: Boolean = true) {
        if (showLoading) {
            state = state.copy(isLoading = true, errorMessage = null)
        }
        scope.launch {
            val activeFilter = state.selectedFilter
            when (val result = repository.getNotifications(filter = activeFilter, page = 0, size = PAGE_SIZE)) {
                is NetworkResult.Success -> {
                    state = state.copy(
                        items = result.data.items,
                        currentPage = result.data.page,
                        totalPages = result.data.totalPages.coerceAtLeast(1),
                        unreadCount = result.data.unreadCount,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }
                is NetworkResult.Error -> {
                    if (result.isAuthExpired) {
                        onAuthExpired()
                        return@launch
                    }
                    state = state.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = result.message,
                    )
                }
            }
        }
    }

    fun loadMore() {
        if (state.isLoading || state.isLoadingMore || !state.hasMorePages) return
        val nextPage = state.currentPage + 1
        val activeFilter = state.selectedFilter
        state = state.copy(isLoadingMore = true, errorMessage = null)
        scope.launch {
            when (val result = repository.getNotifications(filter = activeFilter, page = nextPage, size = PAGE_SIZE)) {
                is NetworkResult.Success -> {
                    val combined = (state.items + result.data.items).distinctBy { it.id }
                    state = state.copy(
                        items = combined,
                        currentPage = result.data.page,
                        totalPages = result.data.totalPages.coerceAtLeast(1),
                        unreadCount = result.data.unreadCount,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }
                is NetworkResult.Error -> {
                    if (result.isAuthExpired) {
                        onAuthExpired()
                        return@launch
                    }
                    state = state.copy(
                        isLoadingMore = false,
                        errorMessage = result.message,
                    )
                }
            }
        }
    }

    fun selectFilter(filter: NotificationFilter) {
        if (state.selectedFilter == filter) return
        state = state.copy(selectedFilter = filter, currentPage = 0, totalPages = 1)
        loadInbox(showLoading = true)
    }

    fun openNotification(notificationId: String) {
        val localItem = state.items.firstOrNull { it.id == notificationId }
        state = state.copy(
            selectedNotification = localItem,
            isLoadingDetail = localItem == null,
            detailErrorMessage = null,
        )

        scope.launch {
            when (val fetchResult = repository.getNotification(notificationId)) {
                is NetworkResult.Success -> {
                    val authoritative = fetchResult.data
                    state = state.copy(
                        selectedNotification = authoritative,
                        isLoadingDetail = false,
                        detailErrorMessage = null,
                    )
                    if (!authoritative.isRead) {
                        when (val markResult = repository.markRead(authoritative.id)) {
                            is NetworkResult.Success -> applyMarkedReadLocally(markResult.data)
                            is NetworkResult.Error -> if (markResult.isAuthExpired) onAuthExpired()
                        }
                    }
                }
                is NetworkResult.Error -> {
                    if (fetchResult.isAuthExpired) {
                        onAuthExpired()
                        return@launch
                    }
                    state = state.copy(
                        selectedNotification = null,
                        isLoadingDetail = false,
                        detailErrorMessage = fetchResult.message,
                    )
                }
            }
        }
    }

    fun dismissNotificationDetail() {
        state = state.copy(
            selectedNotification = null,
            isLoadingDetail = false,
            detailErrorMessage = null,
        )
    }

    fun markAllAsRead() {
        if (state.isMarkingAllRead || state.unreadCount == 0L) return
        state = state.copy(isMarkingAllRead = true, errorMessage = null)
        scope.launch {
            when (val result = repository.markAllRead()) {
                is NetworkResult.Success -> {
                    val updatedItems = if (state.selectedFilter == NotificationFilter.UNREAD) {
                        emptyList()
                    } else {
                        state.items.map { it.copy(isRead = true) }
                    }
                    state = state.copy(
                        items = updatedItems,
                        unreadCount = 0L,
                        isMarkingAllRead = false,
                        selectedNotification = state.selectedNotification?.copy(isRead = true),
                    )
                }
                is NetworkResult.Error -> {
                    if (result.isAuthExpired) {
                        onAuthExpired()
                        return@launch
                    }
                    state = state.copy(
                        isMarkingAllRead = false,
                        errorMessage = result.message,
                    )
                }
            }
        }
    }

    fun loadCapabilitiesAndPreferences() {
        state = state.copy(isLoadingPreferences = true, preferencesMessage = null, preferencesIsError = false)
        scope.launch {
            when (val capResult = repository.getShowcaseCapabilities()) {
                is NetworkResult.Success -> state = state.copy(capabilities = capResult.data)
                is NetworkResult.Error -> if (capResult.isAuthExpired) {
                    onAuthExpired()
                    return@launch
                }
            }
            when (val prefResult = repository.getPreferences()) {
                is NetworkResult.Success -> state = state.copy(
                    preferences = prefResult.data,
                    isLoadingPreferences = false,
                    preferencesMessage = null,
                    preferencesIsError = false,
                )
                is NetworkResult.Error -> {
                    if (prefResult.isAuthExpired) {
                        onAuthExpired()
                        return@launch
                    }
                    state = state.copy(
                        isLoadingPreferences = false,
                        preferencesMessage = prefResult.message,
                        preferencesIsError = true,
                    )
                }
            }
        }
    }

    fun updatePreferences(updated: NotificationPreferences) {
        val previous = state.preferences
        state = state.copy(
            preferences = updated,
            isSavingPreferences = true,
            preferencesMessage = null,
            preferencesIsError = false,
        )
        scope.launch {
            when (val result = repository.updatePreferences(updated)) {
                is NetworkResult.Success -> state = state.copy(
                    preferences = result.data,
                    isSavingPreferences = false,
                    preferencesMessage = "Preferences saved",
                    preferencesIsError = false,
                )
                is NetworkResult.Error -> {
                    if (result.isAuthExpired) {
                        onAuthExpired()
                        return@launch
                    }
                    state = state.copy(
                        preferences = previous,
                        isSavingPreferences = false,
                        preferencesMessage = result.message,
                        preferencesIsError = true,
                    )
                }
            }
        }
    }

    fun sendTestPush() {
        if (state.isSendingShowcaseAction) return
        state = state.copy(isSendingShowcaseAction = true, showcaseFeedbackMessage = null)
        scope.launch {
            when (val result = repository.sendShowcaseTestPush()) {
                is NetworkResult.Success -> {
                    state = state.copy(
                        isSendingShowcaseAction = false,
                        showcaseFeedbackMessage = result.data.deliveryStatus.label,
                    )
                    loadInbox(showLoading = false)
                }
                is NetworkResult.Error -> {
                    if (result.isAuthExpired) {
                        onAuthExpired()
                        return@launch
                    }
                    state = state.copy(
                        isSendingShowcaseAction = false,
                        showcaseFeedbackMessage = result.message,
                    )
                }
            }
        }
    }

    fun sendDemoReminder() {
        if (state.isSendingShowcaseAction) return
        state = state.copy(isSendingShowcaseAction = true, showcaseFeedbackMessage = null)
        scope.launch {
            when (val result = repository.sendShowcaseDemoReminder()) {
                is NetworkResult.Success -> {
                    state = state.copy(
                        isSendingShowcaseAction = false,
                        showcaseFeedbackMessage = result.data.deliveryStatus.label,
                    )
                    loadInbox(showLoading = false)
                }
                is NetworkResult.Error -> {
                    if (result.isAuthExpired) {
                        onAuthExpired()
                        return@launch
                    }
                    state = state.copy(
                        isSendingShowcaseAction = false,
                        showcaseFeedbackMessage = result.message,
                    )
                }
            }
        }
    }

    fun publishShowcaseAnnouncement(
        title: String,
        summary: String,
        message: String,
        category: String,
        important: Boolean,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (state.isSendingShowcaseAction) return
        state = state.copy(isSendingShowcaseAction = true, showcaseFeedbackMessage = null)
        scope.launch {
            val request = CreateShowcaseNoticeRequest(
                title = title.trim(),
                summary = summary.trim(),
                message = message.trim(),
                category = category.trim(),
                important = important,
            )
            when (val result = repository.createShowcaseNotice(request)) {
                is NetworkResult.Success -> {
                    val pushStatus = NotificationDeliveryStatusUi.fromApi(result.data.notificationDeliveryStatus)
                    state = state.copy(
                        isSendingShowcaseAction = false,
                        showcaseFeedbackMessage = "Notice published • ${pushStatus.label}",
                    )
                    onNoticePublished()
                    loadInbox(showLoading = false)
                    onComplete(true)
                }
                is NetworkResult.Error -> {
                    if (result.isAuthExpired) {
                        onAuthExpired()
                        return@launch
                    }
                    state = state.copy(
                        isSendingShowcaseAction = false,
                        showcaseFeedbackMessage = result.message,
                    )
                    onComplete(false)
                }
            }
        }
    }

    fun clearShowcaseFeedback() {
        state = state.copy(showcaseFeedbackMessage = null)
    }

    private fun applyMarkedReadLocally(updatedItem: NotificationItem) {
        val wasUnreadInList = state.items.firstOrNull { it.id == updatedItem.id }?.isRead == false
        val newUnreadCount = if (wasUnreadInList && state.unreadCount > 0L) {
            state.unreadCount - 1L
        } else {
            state.unreadCount
        }
        val updatedList = when {
            state.selectedFilter == NotificationFilter.UNREAD ->
                state.items.filterNot { it.id == updatedItem.id }
            state.items.any { it.id == updatedItem.id } ->
                state.items.map { if (it.id == updatedItem.id) updatedItem else it }
            else -> state.items
        }
        state = state.copy(
            items = updatedList,
            unreadCount = newUnreadCount,
            selectedNotification = updatedItem,
        )
    }

    companion object {
        const val PAGE_SIZE = 30
    }
}
