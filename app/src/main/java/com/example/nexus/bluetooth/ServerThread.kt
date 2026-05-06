package com.example.nexus.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothServerSocket
import com.example.nexus.util.Constants
import java.util.concurrent.CopyOnWriteArrayList

class ServerThread(
    private val adapter: BluetoothAdapter,
    private val onEvent: (String) -> Unit,
    private val onMessage: (String) -> Unit
) : Thread() {

    private val MAX_CLIENTS = 7

    private val serverSocket: BluetoothServerSocket =
        adapter.listenUsingInsecureRfcommWithServiceRecord(
            "ChatBT",
            Constants.APP_UUID
        )

    private val clients = CopyOnWriteArrayList<ConnectedThread>()

    @Volatile
    private var running = true

    override fun run() {
        adapter.cancelDiscovery()

        while (running && !isInterrupted) {
            try {
                val socket = serverSocket.accept()

                if (clients.size >= MAX_CLIENTS) {
                    socket.close()
                    continue
                }

                lateinit var client: ConnectedThread

                client = ConnectedThread(
                    socket,
                    onMessage = { msg ->
                        handle(msg, client)
                    },
                    onError = {
                        clients.remove(client)
                        client.cancel()
                    }
                )

                clients.add(client)
                client.start()

                onEvent("CLIENT_CONNECTED")

            } catch (e: Exception) {
                break
            }
        }
    }
    fun sendToAll(msg: String) {
        clients.forEach { client ->
            try {
                client.send(msg)
            } catch (_: Exception) {
                clients.remove(client)
            }
        }
    }

    private fun handle(msg: String, sender: ConnectedThread) {
        val parts = msg.split(";", limit = 3)

        when (parts[0]) {

            "JOIN" -> {
                broadcast(msg, sender)
                onMessage(msg)
            }

            "MSG" -> {
                broadcast(msg, sender)
                onMessage(msg)
            }

            "LEAVE" -> {
                clients.remove(sender)
                sender.cancel()
            }
        }
    }

    private fun broadcast(msg: String, sender: ConnectedThread) {
        clients.forEach { client ->
            if (client != sender) {
                try {
                    client.send(msg)
                } catch (_: Exception) {
                    clients.remove(client)
                }
            }
        }
    }

    fun cancel() {
        running = false
        interrupt()

        try {
            serverSocket.close()
        } catch (_: Exception) {}

        clients.forEach { it.cancel() }
        clients.clear()
    }
}