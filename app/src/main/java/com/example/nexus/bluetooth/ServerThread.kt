package com.example.nexus.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothServerSocket
import com.example.nexus.MessageBus
import com.example.nexus.util.Constants

class ServerThread(
    private val adapter: BluetoothAdapter,
    private val onClientConnected: (ConnectedThread) -> Unit
) : Thread() {

    private val serverSocket: BluetoothServerSocket =
        adapter.listenUsingRfcommWithServiceRecord("ChatBT", Constants.APP_UUID)

    private val clients = mutableListOf<ConnectedThread>()

    @Volatile private var running = true

    override fun run() {
        adapter.cancelDiscovery()

        while (running && !isInterrupted) {
            try {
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

            } catch (_: Exception) {
                break
            }
        }
    }

    private fun broadcast(msg: String, sender: ConnectedThread) {
        val list = clients.toList()

        list.forEach { client ->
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