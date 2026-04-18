package com.example.nexus.bluetooth

import android.bluetooth.BluetoothSocket
import java.io.*

class ConnectedThread(
    private val socket: BluetoothSocket,
    private val onMessage: (String) -> Unit,
    private val onError: (Exception) -> Unit
) : Thread() {

    private val reader = BufferedReader(InputStreamReader(socket.inputStream))
    private val writer = BufferedWriter(OutputStreamWriter(socket.outputStream))

    @Volatile
    private var running = true

    override fun run() {
        try {
            while (running && !isInterrupted) {
                val msg = reader.readLine() ?: break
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
            writer.write(msg)
            writer.newLine()
            writer.flush()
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