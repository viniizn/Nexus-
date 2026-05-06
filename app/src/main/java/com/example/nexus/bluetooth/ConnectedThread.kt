package com.example.nexus.bluetooth

import android.bluetooth.BluetoothSocket
import android.util.Log
import java.io.IOException

class ConnectedThread(
    private val socket: BluetoothSocket,
    private val onMessage: (String) -> Unit,
    private val onError: (Exception) -> Unit
) : Thread() {

    private val TAG = "BT_CONNECTED"

    private val reader = socket.inputStream.bufferedReader(Charsets.UTF_8)
    private val output = socket.outputStream

    @Volatile
    private var running = true

    override fun run() {
        try {
            Log.d(TAG, "Conectado: ${socket.remoteDevice.address}")

            while (running && !isInterrupted) {
                val line = reader.readLine() ?: break // null = conexão encerrada
                if (line.isNotBlank()) {
                    onMessage(line.trim())
                }
            }

        } catch (e: Exception) {
            if (running) onError(e)
        } finally {
            cancel()
        }
    }

    fun send(msg: String) {
        try {
            if (!running) return
            output.write((msg + "\n").toByteArray(Charsets.UTF_8))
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