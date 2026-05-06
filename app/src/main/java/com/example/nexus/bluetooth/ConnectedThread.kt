package com.example.nexus.bluetooth

import android.bluetooth.BluetoothSocket
import android.util.Log
import java.io.IOException

class ConnectedThread(
    private val socket: BluetoothSocket,
    private val onMessage: (String) -> Unit,
    private val onError: (Exception) -> Unit
) : Thread() {

    private val TAG = "BT_THREAD"

    private val input = socket.inputStream
    private val output = socket.outputStream

    @Volatile
    private var running = true

    override fun run() {
        val buffer = ByteArray(1024)

        try {
            Log.d(TAG, "CONNECTED: ${socket.remoteDevice.address}")

            while (running && !isInterrupted) {

                val bytes = input.read(buffer)
                if (bytes <= 0) break

                val msg = String(buffer, 0, bytes, Charsets.UTF_8).trim()

                if (msg.isNotEmpty()) {
                    onMessage(msg)
                }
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

            val data = (msg + "\n").toByteArray(Charsets.UTF_8)

            output.write(data)
            output.flush()

        } catch (e: Exception) {
            onError(e)
            cancel()
        }
    }

    fun cancel() {
        running = false
        interrupt()

        try {
            socket.close()
        } catch (_: IOException) {}
    }
}