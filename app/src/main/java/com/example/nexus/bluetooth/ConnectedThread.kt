package com.example.nexus.bluetooth

import android.bluetooth.BluetoothSocket
import java.io.IOException

class ConnectedThread(
    private val socket: BluetoothSocket,
    private val onMessage: (String) -> Unit,
    private val onError: (Exception) -> Unit
) : Thread() {

    private val input = socket.inputStream
    private val output = socket.outputStream

    @Volatile private var running = true

    override fun run() {
        val buffer = ByteArray(1024)

        try {
            while (running && !isInterrupted) {
                val bytes = input.read(buffer)

                if (bytes <= 0) continue

                val msg = String(buffer, 0, bytes)
                onMessage(msg)
            }

        } catch (e: Exception) {
            onError(e)
        } finally {
            cancel()
        }
    }

    fun send(msg: String) {
        try {
            if (!running) return
            output.write((msg + "\n").toByteArray())
            output.flush()
        } catch (e: Exception) {
            onError(e)
            cancel()
        }
    }

    fun cancel() {
        running = false
        interrupt()
        try { socket.close() } catch (_: IOException) {}
    }
}