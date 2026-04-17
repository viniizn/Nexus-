package com.example.nexus

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.os.Build
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.nexus.bluetooth.*

class MainActivity : AppCompatActivity() {

    private var btAdapter: BluetoothAdapter? = null
    private var connection: ConnectedThread? = null
    private var server: ServerThread? = null

    private val messages = mutableListOf<Message>()
    private lateinit var chatAdapter: ChatAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        setupBluetooth()
        initMessageBus()

        val btnHost = findViewById<Button>(R.id.btnHost)
        val btnClient = findViewById<Button>(R.id.btnClient)
        val btnSend = findViewById<Button>(R.id.btnSend)
        val editText = findViewById<EditText>(R.id.editMessage)
        val tvName = findViewById<TextView>(R.id.tvDeviceName)
        val recycler = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recyclerChat)

        tvName.text = Build.MODEL

        chatAdapter = ChatAdapter(messages)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = chatAdapter

        btnHost.setOnClickListener { startServer() }
        btnClient.setOnClickListener { startClient() }

        btnSend.setOnClickListener {
            val text = editText.text.toString()
            if (text.isBlank()) return@setOnClickListener

            if (connection == null) {
                Toast.makeText(this, "Sem conexão", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            connection?.send(text)
            addLocalMessage(text)
            editText.text.clear()
        }
    }

    private fun initMessageBus() {
        MessageBus.setListener { msg ->
            runOnUiThread {
                messages.add(Message(msg, false))
                chatAdapter.notifyItemInserted(messages.size - 1)
            }
        }
    }

    private fun addLocalMessage(text: String) {
        messages.add(Message(text, true))
        chatAdapter.notifyItemInserted(messages.size - 1)
    }

    private fun setupBluetooth() {
        val manager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        btAdapter = manager.adapter
    }

    private fun startServer() {
        val bt = btAdapter ?: return

        bt.cancelDiscovery()

        server = ServerThread(
            bt,
            onClientConnected = { conn ->
                connection = conn
                runOnUiThread {
                    Toast.makeText(this, "Cliente conectado", Toast.LENGTH_SHORT).show()
                }
            }
        )

        server?.start()

        Toast.makeText(this, "Servidor iniciado", Toast.LENGTH_SHORT).show()
    }

    private fun startClient() {
        val bt = btAdapter ?: return

        val devices = bt.bondedDevices.toList()

        if (devices.isEmpty()) {
            Toast.makeText(this, "Nenhum dispositivo pareado", Toast.LENGTH_SHORT).show()
            return
        }

        val device = devices[0]

        bt.cancelDiscovery()

        ClientThread(
            bt,
            device,
            onConnected = { conn ->
                connection = conn
                runOnUiThread {
                    Toast.makeText(this, "Conectado!", Toast.LENGTH_SHORT).show()
                }
            },
            onError = {
                runOnUiThread {
                    Toast.makeText(this, "Erro: ${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        ).start()
    }

    override fun onDestroy() {
        super.onDestroy()
        connection?.cancel()
        server?.cancel()
    }
}