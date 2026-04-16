package com.example.nexus.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothServerSocket
import android.util.Log
import com.example.nexus.MessageBus
import com.example.nexus.util.Constants

class ServerThread(
    private val adapter: BluetoothAdapter,
    private val onClientConnected: (ConnectedThread) -> Unit
) : Thread() {

    private val serverSocket =
        adapter.listenUsingRfcommWithServiceRecord("ChatBT", Constants.APP_UUID)

    private val clients = mutableListOf<ConnectedThread>()

    @Volatile private var running = true

    override fun run() {
        try {
            adapter.cancelDiscovery()

            while (running) {

                val socket = serverSocket.accept()

                lateinit var client: ConnectedThread

                client = ConnectedThread(
                    socket,
                    onMessage = { msg ->
                        MessageBus.send(msg)

                        broadcast(msg, client)
                    },
                    onError = {}
                )

                client.start()
                clients.add(client)

                onClientConnected(client)

                client.send("CONNECTED")
            }

        } catch (e: Exception) {
            Log.e("BT", "Server error: ${e.message}", e)
        }
    }

    private fun broadcast(msg: String, sender: ConnectedThread) {
        clients.toList().forEach { client ->
            if (client != sender) {
                try {
                    client.send(msg)
                } catch (_: Exception) {
                    client.cancel()
                    clients.remove(client)
                }
            }
        }
    }

    fun cancel() {
        running = false
        interrupt()

        try { serverSocket.close() } catch (_: Exception) {}

        clients.forEach { it.cancel() }
        clients.clear()
    }
}