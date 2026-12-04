package com.echoes.companion.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

class EchoesServerManager(
    private val context: Context,
    private val onInboundCommand: (InboundCommand) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager

    private val _connectionState = MutableStateFlow(ConnectionState())
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var activeClientSocket: Socket? = null
    private var activeWriter: BufferedWriter? = null
    private val writeLock = Any()

    private var registrationListener: NsdManager.RegistrationListener? = null

    fun start() {
        if (_connectionState.value.isServiceRunning) return

        _connectionState.update {
            it.copy(
                isServiceRunning = true,
                mdnsStatus = MdnsStatus.REGISTERING,
                localIp = resolveLocalIpv4(),
                errorMessage = null
            )
        }

        startTcpServer()
        registerNsdService()
    }

    fun stop() {
        unregisterNsdService()
        acceptJob?.cancel()
        acceptJob = null

        synchronized(writeLock) {
            runCatching { activeWriter?.close() }
            runCatching { activeClientSocket?.close() }
            activeWriter = null
            activeClientSocket = null
        }

        runCatching { serverSocket?.close() }
        serverSocket = null

        _connectionState.value = ConnectionState(
            isServiceRunning = false,
            mdnsStatus = MdnsStatus.STOPPED,
            localIp = resolveLocalIpv4()
        )
    }

    fun destroy() {
        stop()
        scope.cancel()
    }

    fun sendJson(payload: String) {
        scope.launch {
            synchronized(writeLock) {
                val writer = activeWriter ?: return@launch
                runCatching {
                    writer.write(payload)
                    writer.newLine()
                    writer.flush()
                }.onFailure {
                    closeActiveClient()
                }
            }
        }
    }

    private fun startTcpServer() {
        acceptJob = scope.launch {
            try {
                val server = ServerSocket(EchoesProtocol.PORT).apply {
                    reuseAddress = true
                }
                serverSocket = server

                while (isActive && !server.isClosed) {
                    val client = server.accept()
                    handleClient(client)
                }
            } catch (e: Exception) {
                if (isActive) {
                    _connectionState.update {
                        it.copy(
                            mdnsStatus = MdnsStatus.ERROR,
                            errorMessage = e.localizedMessage ?: "Socket server error"
                        )
                    }
                }
            }
        }
    }

    private fun handleClient(client: Socket) {
        closeActiveClient()

        val hostname = runCatching {
            val host = client.inetAddress.canonicalHostName
            if (host.isNullOrBlank() || host == client.inetAddress.hostAddress) {
                client.inetAddress.hostAddress ?: "Mac"
            } else {
                host.removeSuffix(".local")
            }
        }.getOrDefault("Connected Mac")

        synchronized(writeLock) {
            activeClientSocket = client
            activeWriter = BufferedWriter(OutputStreamWriter(client.getOutputStream(), Charsets.UTF_8))
        }

        _connectionState.update {
            it.copy(
                connectedMacHostname = hostname,
                localIp = resolveLocalIpv4(),
                errorMessage = null
            )
        }

        try {
            val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
            while (scope.isActive && !client.isClosed) {
                val line = reader.readLine() ?: break
                if (line.isNotBlank()) {
                    EchoesProtocol.parseInboundCommand(line)?.let(onInboundCommand)
                }
            }
        } catch (_: Exception) {
            // Client disconnected
        } finally {
            closeActiveClient()
        }
    }

    private fun closeActiveClient() {
        synchronized(writeLock) {
            runCatching { activeWriter?.close() }
            runCatching { activeClientSocket?.close() }
            activeWriter = null
            activeClientSocket = null
        }
        _connectionState.update { it.copy(connectedMacHostname = null) }
    }

    private fun registerNsdService() {
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = EchoesProtocol.SERVICE_NAME
            serviceType = EchoesProtocol.SERVICE_TYPE
            port = EchoesProtocol.PORT
        }

        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                _connectionState.update {
                    it.copy(
                        mdnsStatus = MdnsStatus.BROADCASTING,
                        localIp = resolveLocalIpv4(),
                        errorMessage = null
                    )
                }
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                _connectionState.update {
                    it.copy(
                        mdnsStatus = MdnsStatus.ERROR,
                        errorMessage = "mDNS registration failed ($errorCode)"
                    )
                }
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                _connectionState.update { it.copy(mdnsStatus = MdnsStatus.STOPPED) }
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }

        registrationListener = listener
        runCatching {
            nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure { error ->
            _connectionState.update {
                it.copy(
                    mdnsStatus = MdnsStatus.ERROR,
                    errorMessage = error.localizedMessage ?: "Failed to start mDNS"
                )
            }
        }
    }

    private fun unregisterNsdService() {
        registrationListener?.let { listener ->
            runCatching { nsdManager.unregisterService(listener) }
        }
        registrationListener = null
    }

    private fun resolveLocalIpv4(): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val linkProps: LinkProperties? = cm.getLinkProperties(activeNetwork)
        val linkIp = linkProps?.linkAddresses
            ?.map { it.address }
            ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress
        if (!linkIp.isNullOrBlank()) return linkIp

        return runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }
                ?.hostAddress
        }.getOrNull() ?: "Unavailable"
    }
}
