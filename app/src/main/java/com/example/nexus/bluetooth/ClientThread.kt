package com.example.nexus.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import com.example.nexus.MessageBus
import com.example.nexus.util.Constants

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

            var tmpSocket = device.createRfcommSocketToServiceRecord(Constants.APP_UUID)

            try {
                tmpSocket.connect()
            } catch (e: Exception) {
                val method = device.javaClass
                    .getMethod("createRfcommSocket", Int::class.javaPrimitiveType)

                tmpSocket = method.invoke(device, 1) as BluetoothSocket
                tmpSocket.connect()
            }

            socket = tmpSocket

            val connection = ConnectedThread(
                socket!!,
                onMessage = { msg -> MessageBus.send(msg) },
                onError = { onError(it) }
            )

            connection.start()
            onConnected(connection)

        } catch (e: Exception) {
            onError(e)
            try { socket?.close() } catch (_: Exception) {}
        }
    }
}