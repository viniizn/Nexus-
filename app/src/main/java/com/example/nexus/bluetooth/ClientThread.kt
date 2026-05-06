package com.example.nexus.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import com.example.nexus.util.Constants

class ClientThread(
    private val adapter: BluetoothAdapter?,
    private val device: BluetoothDevice,
    private val onConnected: (ConnectedThread) -> Unit,
    private val onMessage: (String) -> Unit,
    private val onError: (Exception) -> Unit
) : Thread() {

    override fun run() {
        try {
            adapter?.cancelDiscovery()

            val socket =
                device.createInsecureRfcommSocketToServiceRecord(Constants.APP_UUID)

            socket.connect()

            val conn = ConnectedThread(
                socket,
                onMessage = onMessage,
                onError = onError
            )

            conn.start()
            onConnected(conn)

        } catch (e: Exception) {
            onError(e)
        }
    }
}