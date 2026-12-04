package com.echoes.companion.network

import org.json.JSONObject

object EchoesProtocol {
    const val SERVICE_TYPE = "_echoes._tcp."
    const val SERVICE_NAME = "Echoes Companion"
    const val PORT = 49152

    fun notificationJson(
        id: String,
        app: String,
        packageName: String,
        title: String,
        body: String,
        timestamp: Long
    ): String = JSONObject().apply {
        put("type", "notification")
        put("id", id)
        put("app", app)
        put("package", packageName)
        put("title", title)
        put("body", body)
        put("timestamp", timestamp)
    }.toString()

    fun callStateJson(
        state: String,
        number: String,
        contactName: String
    ): String = JSONObject().apply {
        put("type", "call_state")
        put("state", state)
        put("number", number)
        put("contactName", contactName)
    }.toString()

    fun parseInboundCommand(line: String): InboundCommand? {
        return runCatching {
            val json = JSONObject(line)
            when (json.optString("type")) {
                "dial_call" -> {
                    val number = json.optString("number").trim()
                    if (number.isNotEmpty()) InboundCommand.DialCall(number) else null
                }
                "dismiss_notification" -> {
                    val id = json.optString("id").trim()
                    if (id.isNotEmpty()) InboundCommand.DismissNotification(id) else null
                }
                else -> null
            }
        }.getOrNull()
    }
}

sealed interface InboundCommand {
    data class DialCall(val number: String) : InboundCommand
    data class DismissNotification(val id: String) : InboundCommand
}

enum class MdnsStatus {
    STOPPED,
    REGISTERING,
    BROADCASTING,
    ERROR
}

data class ConnectionState(
    val isServiceRunning: Boolean = false,
    val mdnsStatus: MdnsStatus = MdnsStatus.STOPPED,
    val localIp: String = "Unavailable",
    val port: Int = EchoesProtocol.PORT,
    val connectedMacHostname: String? = null,
    val errorMessage: String? = null
)

enum class FeedEventType {
    NOTIFICATION,
    CALL_STATE
}

data class EchoesFeedItem(
    val id: String,
    val type: FeedEventType,
    val title: String,
    val subtitle: String,
    val badge: String,
    val timestamp: Long
)
