package com.algions.schoolmanagement.notifications

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed class NotificationSignal {
    data class PushReceived(val notificationId: String?) : NotificationSignal()
    data object FullRefreshRequested : NotificationSignal()
}

/**
 * Lightweight in-process signal bus used by [AlgionsFirebaseMessagingService]
 * to trigger badge/inbox refreshes when pushes arrive in foreground.
 */
object NotificationSignalBus {
    private val _signals = MutableSharedFlow<NotificationSignal>(extraBufferCapacity = 16)
    val signals: SharedFlow<NotificationSignal> = _signals.asSharedFlow()

    fun emitPushReceived(notificationId: String?) {
        _signals.tryEmit(NotificationSignal.PushReceived(notificationId))
    }

    fun emitFullRefreshRequested() {
        _signals.tryEmit(NotificationSignal.FullRefreshRequested)
    }
}
