package com.example.nexus.bluetooth

import android.bluetooth.BluetoothSocket
import android.util.Log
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

                val bytes = try {
                    input.read(buffer)
                } catch (e: IOException) {
                    throw e
                }

                if (bytes == -1) {
                    throw IOException("Stream closed")
                }

                if (bytes > 0) {
                    val msg = String(buffer, 0, bytes)

                    Log.d("BT", "RECV: $msg")

                    onMessage(msg)
                }
            }

        } catch (e: Exception) {
            Log.e("BT", "Read error: ${e.message}", e)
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

            Log.d("BT", "SEND: $msg")

        } catch (e: Exception) {
            Log.e("BT", "Send error: ${e.message}", e)
            onError(e)
            cancel()
        }
    }

    fun cancel() {
        running = false
        interrupt()

        try {
            socket.close()
        } catch (e: Exception) {
            Log.e("BT", "Close error: ${e.message}")
        }
    }
}