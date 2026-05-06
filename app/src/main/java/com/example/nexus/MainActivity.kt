package com.example.nexus

import android.Manifest
import android.bluetooth.*
import android.content.pm.PackageManager
import android.os.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.nexus.bluetooth.*

class MainActivity : AppCompatActivity() {

    private var btAdapter: BluetoothAdapter? = null
    private var server: ServerThread? = null

    private val connections = mutableListOf<ConnectedThread>()

    private val messages = mutableListOf<Message>()
    private lateinit var chatAdapter: ChatAdapter

    //ID FIXO DO USUÁRIO
    private val myName = "${Build.MODEL}-${System.currentTimeMillis() % 1000}"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        requestPermissionsIfNeeded()
        setupBluetooth()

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

            sendMessage(text)
            editText.text.clear()
        }
    }

    //PERMISSÕES
    private fun requestPermissionsIfNeeded() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            val permissions = mutableListOf<String>()

            if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED
            ) {
                permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
            }

            if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)
                != PackageManager.PERMISSION_GRANTED
            ) {
                permissions.add(Manifest.permission.BLUETOOTH_SCAN)
            }

            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED
            ) {
                permissions.add(Manifest.permission.ACCESS_FINE_LOCATION)
            }

            if (permissions.isNotEmpty()) {
                ActivityCompat.requestPermissions(
                    this,
                    permissions.toTypedArray(),
                    1
                )
            }
        }
    }

    //BLUETOOTH
    private fun setupBluetooth() {
        val manager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        btAdapter = manager.adapter

        if (btAdapter == null) {
            Toast.makeText(this, "Bluetooth não suportado", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    //SERVER
    private fun startServer() {
        val bt = btAdapter ?: return

        if (!bt.isEnabled) {
            Toast.makeText(this, "Ative o Bluetooth", Toast.LENGTH_SHORT).show()
            return
        }

        server = ServerThread(
            bt,
            onEvent = {
                runOnUiThread {
                    chatAdapter.addMessage(
                        Message("SYSTEM", "Cliente conectado", false)
                    )
                }
            },
            onMessage = { raw ->
                handleMessage(raw)
            }
        )

        server?.start()

        Toast.makeText(this, "Servidor iniciado", Toast.LENGTH_SHORT).show()
    }

    // 🔵 CLIENT
    private fun startClient() {
        val bt = btAdapter ?: return

        if (!bt.isEnabled) {
            Toast.makeText(this, "Ative o Bluetooth", Toast.LENGTH_SHORT).show()
            return
        }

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

                connections.add(conn)

                conn.send("JOIN;$myName")

                runOnUiThread {
                    Toast.makeText(
                        this,
                        "Conectado a ${device.name}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onMessage = { raw ->
                handleMessage(raw)
            },
            onError = {
                runOnUiThread {
                    Toast.makeText(this, "Erro: ${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        ).start()
    }

    //ENVIAR MENSAGEM
    private fun sendMessage(text: String) {
        val msg = "MSG;$myName;$text"

        // envia para clientes
        connections.forEach {
            it.send(msg)
        }

        // envia se for host
        server?.sendToAll(msg)

        // 🔥 EU MESMO VEJO MINHA MENSAGEM COMO "MINHA"
        runOnUiThread {
            chatAdapter.addMessage(
                Message(myName, text, true)
            )
        }
    }

    // 📥 RECEBER MENSAGENS
    private fun handleMessage(raw: String) {

        val parts = raw.split(";", limit = 3)

        when (parts[0]) {

            "MSG" -> {
                val user = parts.getOrNull(1) ?: "?"
                val text = parts.getOrNull(2) ?: ""

                runOnUiThread {
                    chatAdapter.addMessage(
                        Message(user, text, false)
                    )
                }
            }

            "JOIN" -> {
                val user = parts.getOrNull(1) ?: "?"

                runOnUiThread {
                    chatAdapter.addMessage(
                        Message("SYSTEM", "$user entrou", false)
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()

        connections.forEach { it.cancel() }
        server?.cancel()
    }
}