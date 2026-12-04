package com.echoes.companion.service

import com.echoes.companion.network.ConnectionState
import com.echoes.companion.network.EchoesFeedItem
import com.echoes.companion.network.EchoesProtocol
import com.echoes.companion.network.FeedEventType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.lang.ref.WeakReference

object EchoesServiceBridge {
    private const val MAX_FEED_ITEMS = 10

    private val _connectionState = MutableStateFlow(ConnectionState())
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _eventFeed = MutableStateFlow<List<EchoesFeedItem>>(emptyList())
    val eventFeed: StateFlow<List<EchoesFeedItem>> = _eventFeed.asStateFlow()

    private val _outboundJson = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val outboundJson: SharedFlow<String> = _outboundJson.asSharedFlow()

    private var notificationListenerRef: WeakReference<EchoesNotificationListener>? = null

    fun attachNotificationListener(listener: EchoesNotificationListener) {
        notificationListenerRef = WeakReference(listener)
    }

    fun detachNotificationListener() {
        notificationListenerRef = null
    }

    fun updateConnectionState(state: ConnectionState) {
        _connectionState.value = state
    }

    fun postNotificationEvent(
        id: String,
        app: String,
        packageName: String,
        title: String,
        body: String,
        timestamp: Long
    ) {
        val json = EchoesProtocol.notificationJson(
            id = id,
            app = app,
            packageName = packageName,
            title = title,
            body = body,
            timestamp = timestamp
        )
        _outboundJson.tryEmit(json)
        pushFeedItem(
            EchoesFeedItem(
                id = id,
                type = FeedEventType.NOTIFICATION,
                title = "$app • ${title.ifBlank { "Notification" }}",
                subtitle = body.ifBlank { packageName },
                badge = "NOTIF",
                timestamp = timestamp
            )
        )
    }

    fun postCallStateEvent(state: String, number: String, contactName: String) {
        val json = EchoesProtocol.callStateJson(state, number, contactName)
        _outboundJson.tryEmit(json)

        val displayCaller = contactName.ifBlank { number.ifBlank { "Unknown Caller" } }
        pushFeedItem(
            EchoesFeedItem(
                id = "call_${System.currentTimeMillis()}",
                type = FeedEventType.CALL_STATE,
                title = displayCaller,
                subtitle = if (number.isNotBlank() && contactName.isNotBlank()) number else "Cellular Call",
                badge = state.uppercase(),
                timestamp = System.currentTimeMillis()
            )
        )
    }

    fun dismissNotification(key: String) {
        notificationListenerRef?.get()?.dismissByKey(key)
    }

    private fun pushFeedItem(item: EchoesFeedItem) {
        _eventFeed.update { current ->
            (listOf(item) + current).take(MAX_FEED_ITEMS)
        }
    }
}
