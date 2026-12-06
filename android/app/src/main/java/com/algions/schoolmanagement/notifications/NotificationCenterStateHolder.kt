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
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isMarkingAllRead: Boolean = false,
    val selectedNotification: NotificationItem? = null,
    val isLoadingDetail: Boolean = false,
    val detailErrorMessage: String? = null,
    val preferences: NotificationPreferences = NotificationPreferences(),
    val isLoadingPreferences: Boolean = false,
    val isSavingPreferences: Boolean = false,
    val preferencesMessage: String? = null,
    val capabilities: ShowcaseCapabilities = ShowcaseCapabilities(),
    val isSendingShowcaseAction: Boolean = false,
    val showcaseFeedbackMessage: String? = null,
)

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
            when (val result = repository.getNotifications(filter = activeFilter, page = 0, size = 30)) {
                is NetworkResult.Success -> {
                    state = state.copy(
                        items = result.data.items,
                        unreadCount = result.data.unreadCount,
                        isLoading = false,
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
                        errorMessage = result.message,
                    )
                }
            }
        }
    }

    fun selectFilter(filter: NotificationFilter) {
        if (state.selectedFilter == filter) return
        state = state.copy(selectedFilter = filter)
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
        state = state.copy(isMarkingAllRead = true)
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
        state = state.copy(isLoadingPreferences = true, preferencesMessage = null)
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
                )
                is NetworkResult.Error -> {
                    if (prefResult.isAuthExpired) {
                        onAuthExpired()
                        return@launch
                    }
                    state = state.copy(
                        isLoadingPreferences = false,
                        preferencesMessage = prefResult.message,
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
        )
        scope.launch {
            when (val result = repository.updatePreferences(updated)) {
                is NetworkResult.Success -> state = state.copy(
                    preferences = result.data,
                    isSavingPreferences = false,
                    preferencesMessage = "Preferences saved",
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
}
