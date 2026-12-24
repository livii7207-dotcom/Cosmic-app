package com.ais.vehiclediagnostics.data.obd

import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

/**
 * WiFi / TCP transport implementing [ObdAdapter], so WiFi ELM327
 * adapters go through the same AT init, ISO-TP and OBDRepository
 * paths as Bluetooth — there is no second OBD stack.
 *
 * The user joins the adapter's WiFi network in system settings
 * first (the adapter is a hotspot); this class is just a TCP
 * socket to the host:port the user entered. Defaults match the
 * iOS app (WiFiOBDManager.swift, commit 73e1ef4): 192.168.0.10:35000.
 *
 * Reads are non-blocking drains of what has arrived, exactly like
 * [BluetoothObdAdapter] — callers poll until the ">" prompt or
 * their own timeout expires. TCP_NODELAY is set: ELM327 traffic is
 * small interactive packets, and Nagle delays would stall the
 * prompt polling.
 */
class WifiObdAdapter(
    private val socket: Socket
) : ObdAdapter {

    private val out = socket.getOutputStream()
    private val inp = socket.getInputStream()

    override fun write(bytes: ByteArray) {
        out.write(bytes)
        out.flush()
    }

    override fun read(): ByteArray {
        if (inp.available() <= 0) return ByteArray(0)
        val buffer = ByteArray(4096)
        val len = inp.read(buffer)
        if (len <= 0) return ByteArray(0)
        return buffer.copyOf(len)
    }

    override fun isConnected(): Boolean =
        socket.isConnected && !socket.isClosed &&
            !socket.isInputShutdown && !socket.isOutputShutdown

    override fun close() {
        try {
            socket.close()
        } catch (_: IOException) {
        }
    }

    companion object {
        /** Default WiFi ELM327 endpoint — same as the iOS app. */
        const val DEFAULT_HOST = "192.168.0.10"
        const val DEFAULT_PORT = 35000

        private const val CONNECT_TIMEOUT_MS = 5_000

        /**
         * Opens a TCP connection to a WiFi OBD-II adapter.
         * Throws [IOException] when the host is unreachable — e.g.
         * the phone is not on the adapter's WiFi network.
         */
        fun connect(
            host: String,
            port: Int,
            timeoutMs: Int = CONNECT_TIMEOUT_MS
        ): WifiObdAdapter {
            val socket = Socket()
            try {
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                return WifiObdAdapter(socket)
            } catch (e: IOException) {
                try {
                    socket.close()
                } catch (_: IOException) {
                }
                throw IOException(
                    "Could not reach WiFi adapter at $host:$port — " +
                        "join the adapter's WiFi network first (${e.message})"
                )
            }
        }
    }
}
