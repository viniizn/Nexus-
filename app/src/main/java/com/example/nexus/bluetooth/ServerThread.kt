package com.example.nexus.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothServerSocket
import android.util.Log
import com.example.nexus.util.Constants
import java.util.concurrent.CopyOnWriteArrayList

class ServerThread(
    private val adapter: BluetoothAdapter,
    private val onEvent: (String) -> Unit,
    private val onMessage: (String) -> Unit
) : Thread() {

    private val TAG = "BT_SERVER"
    private val MAX_CLIENTS = 4 // 4 clients + 1 host = 5 pessoas

    private val serverSocket: BluetoothServerSocket =
        adapter.listenUsingRfcommWithServiceRecord("ChatBT", Constants.APP_UUID)

    val clients = CopyOnWriteArrayList<ConnectedThread>()

    @Volatile
    private var running = true

    override fun run() {
        adapter.cancelDiscovery()
        Log.d(TAG, "Servidor aguardando conexões...")

        while (running && !isInterrupted) {
            try {
                // accept() com timeout evita travar para sempre
                val socket = serverSocket.accept(8000)

                if (clients.size >= MAX_CLIENTS) {
                    Log.w(TAG, "Sala cheia, recusando conexão")
                    socket.close()
                    continue
                }

                // Cada cliente roda em thread separada,
                // sem bloquear o accept() do próximo
                Thread {
                    lateinit var client: ConnectedThread

                    client = ConnectedThread(
                        socket,
                        onMessage = { msg -> handle(msg, client) },
                        onError = {
                            Log.w(TAG, "Cliente desconectado: ${it.message}")
                            remove(client)
                        }
                    )

                    clients.add(client)
                    client.start()
                    onEvent("CLIENT_CONNECTED")

                }.start()

            } catch (e: Exception) {
                if (running) {
                    Log.w(TAG, "Timeout ou erro no accept, continuando...")
                    continue
                }
                break
            }
        }
    }

    private fun handle(msg: String, sender: ConnectedThread) {
        val parts = msg.split(";", limit = 3)

        when (parts[0]) {
            "JOIN", "MSG" -> {
                broadcast(msg, exclude = sender)
                onMessage(msg) // HOST exibe na tela
            }
            "LEAVE" -> {
                remove(sender)
            }
        }
    }

    private fun broadcast(msg: String, exclude: ConnectedThread? = null) {
        clients.forEach { client ->
            if (client != exclude) {
                try {
                    client.send(msg)
                } catch (_: Exception) {
                    remove(client)
                }
            }
        }
    }

    private fun remove(client: ConnectedThread) {
        clients.remove(client)
        client.cancel()
    }

    fun sendToAll(msg: String) = broadcast(msg)

    fun cancel() {
        running = false
        interrupt()
        try { serverSocket.close() } catch (_: Exception) {}
        clients.forEach { it.cancel() }
        clients.clear()
    }
}