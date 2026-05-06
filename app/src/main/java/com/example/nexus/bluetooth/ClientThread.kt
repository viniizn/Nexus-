package com.example.nexus.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.util.Log
import com.example.nexus.util.Constants

class ClientThread(
    private val adapter: BluetoothAdapter?,
    private val device: BluetoothDevice,
    private val onConnected: (ConnectedThread) -> Unit,
    private val onMessage: (String) -> Unit,
    private val onError: (Exception) -> Unit
) : Thread() {

    private val TAG = "BT_CLIENT"

    override fun run() {
        adapter?.cancelDiscovery()

        val socket = createSocket() ?: run {
            onError(Exception("Não foi possível criar socket com ${device.name}"))
            return
        }

        try {
            socket.connect()
        } catch (e: Exception) {
            Log.e(TAG, "Falha ao conectar: ${e.message}")
            try { socket.close() } catch (_: Exception) {}
            onError(e)
            return
        }

        val conn = ConnectedThread(socket, onMessage, onError)
        conn.start()
        onConnected(conn)
    }

    // Tenta 3 estratégias de socket — resolve incompatibilidade entre fabricantes
    private fun createSocket(): BluetoothSocket? {
        // 1ª tentativa: secure (mais compatível entre Samsungs)
        try {
            return device.createRfcommSocketToServiceRecord(Constants.APP_UUID)
        } catch (e: Exception) {
            Log.w(TAG, "Secure socket falhou: ${e.message}")
        }

        // 2ª tentativa: insecure
        try {
            return device.createInsecureRfcommSocketToServiceRecord(Constants.APP_UUID)
        } catch (e: Exception) {
            Log.w(TAG, "Insecure socket falhou: ${e.message}")
        }

        // 3ª tentativa: reflection (resolve em muitos Samsung antigos)
        try {
            val method = device.javaClass.getMethod("createRfcommSocket", Int::class.java)
            return method.invoke(device, 1) as BluetoothSocket
        } catch (e: Exception) {
            Log.e(TAG, "Reflection socket falhou: ${e.message}")
        }

        return null
    }
}