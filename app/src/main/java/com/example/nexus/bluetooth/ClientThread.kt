package com.example.nexus.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.util.Log
import com.example.nexus.MessageBus
import com.example.nexus.util.Constants
import java.io.IOException

class ClientThread(
    private val adapter: BluetoothAdapter?,
    private val device: BluetoothDevice,
    private val onConnected: (ConnectedThread) -> Unit,
    private val onError: (Exception) -> Unit
) : Thread() {

    private var socket: BluetoothSocket? = null

    override fun run() {
        try {
            adapter?.cancelDiscovery()

            socket = device.createRfcommSocketToServiceRecord(Constants.APP_UUID)

            connectWithRetry(socket!!)

            val conn = ConnectedThread(
                socket!!,
                onMessage = { msg ->
                    MessageBus.send(msg)
                },
                onError = { onError(it) }
            )

            conn.start()
            onConnected(conn)

        } catch (e: Exception) {
            Log.e("BT", "Client error: ${e.message}", e)
            onError(e)

            try { socket?.close() } catch (_: Exception) {}
        }
    }

    private fun connectWithRetry(socket: BluetoothSocket) {
        var lastError: Exception? = null

        repeat(2) {
            try {
                socket.connect()
                return
            } catch (e: Exception) {
                lastError = e
                sleep(400)
            }
        }

        throw lastError ?: IOException("Connect failed")
    }
}