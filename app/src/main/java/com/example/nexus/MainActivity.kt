package com.example.nexus

import android.bluetooth.*
import android.os.*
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

    // 👉 nome do usuário local (pode melhorar depois)
    private val myName = Build.MODEL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        setupBluetooth()
        initMessageBus()

        val btnHost = findViewById<Button>(R.id.btnHost)
        val btnClient = findViewById<Button>(R.id.btnClient)
        val btnSend = findViewById<Button>(R.id.btnSend)
        val editText = findViewById<EditText>(R.id.editMessage)
        val recycler = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recyclerChat)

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

            //aqui envia pra "Outro" user
            connection?.send("${btAdapter?.name ?: Build.MODEL}|$text")

            // 👉 adiciona local
            addLocalMessage(text)

            editText.text.clear()
        }
    }

    private fun initMessageBus() {
        MessageBus.setListener { raw ->
            runOnUiThread {

                val parts = raw.split("|")

                val name = parts.getOrNull(0) ?: "Unknown"
                val text = parts.getOrNull(1) ?: raw

                chatAdapter.addMessage(
                    Message(
                        userName = name,
                        text = text,
                        isMe = false
                    )
                )
            }
        }
    }

    private fun addLocalMessage(text: String) {
        chatAdapter.addMessage(
            Message(
                userName = myName,
                text = text,
                isMe = true
            )
        )
    }

    private fun setupBluetooth() {
        val manager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        btAdapter = manager.adapter
    }

    private fun startServer() {
        val bt = btAdapter ?: return

        server = ServerThread(bt) { conn ->
            connection = conn
            runOnUiThread {
                Toast.makeText(this, "Cliente conectado", Toast.LENGTH_SHORT).show()
            }
        }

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

        ClientThread(
            bt,
            device,
            onConnected = { conn ->
                connection = conn
                runOnUiThread {
                    Toast.makeText(this, "Conectado a ${device.name}", Toast.LENGTH_SHORT).show()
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