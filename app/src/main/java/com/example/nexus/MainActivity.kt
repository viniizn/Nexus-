package com.example.nexus

import android.Manifest
import android.bluetooth.*
import android.content.pm.PackageManager
import android.os.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.nexus.bluetooth.*

class MainActivity : AppCompatActivity() {

    private var btAdapter: BluetoothAdapter? = null
    private var server: ServerThread? = null
    private var clientConn: ConnectedThread? = null

    private val messages = mutableListOf<Message>()
    private lateinit var chatAdapter: ChatAdapter

    private var myName = ""
    private var isHost = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        requestPermissionsIfNeeded()
        setupBluetooth()
        setupUI()
        askForUsername()
    }

    // ── PERMISSÕES ────────────────────────────────────────────────────────────

    private fun requestPermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val needed = listOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            ).filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

            if (needed.isNotEmpty())
                ActivityCompat.requestPermissions(this, needed.toTypedArray(), 1)
        }
    }

    // ── BLUETOOTH SETUP ───────────────────────────────────────────────────────

    private fun setupBluetooth() {
        val manager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        btAdapter = manager.adapter

        if (btAdapter == null) {
            Toast.makeText(this, "Bluetooth não suportado", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    // ── UI SETUP ──────────────────────────────────────────────────────────────

    private fun setupUI() {
        val btnHost   = findViewById<Button>(R.id.btnHost)
        val btnClient = findViewById<Button>(R.id.btnClient)
        val btnSend   = findViewById<Button>(R.id.btnSend)
        val editText  = findViewById<EditText>(R.id.editMessage)
        val recycler  = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recyclerChat)

        chatAdapter = ChatAdapter(messages)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = chatAdapter

        // Desabilitados até o nome ser escolhido
        btnHost.isEnabled = false
        btnClient.isEnabled = false
        btnSend.isEnabled = false

        btnHost.setOnClickListener { startServer() }
        btnClient.setOnClickListener { pickDeviceAndConnect() }

        btnSend.setOnClickListener {
            val text = editText.text.toString().trim()
            if (text.isBlank()) return@setOnClickListener
            sendMessage(text)
            editText.text.clear()
        }
    }

    // ── ESCOLHA DE NOME ───────────────────────────────────────────────────────

    private fun askForUsername() {
        val names = listOf(
            "Astronauta", "Cometa", "Nebulosa", "Foguete",
            "Pulsar", "Quasar", "Androide", "Satélite",
            "Meteoro", "Eclipse", "Vórtex", "Aurora"
        )

        fun randomSuggestion() = "${names.random()}${(10..99).random()}"

        var suggestion = randomSuggestion()

        val input = EditText(this).apply {
            hint = suggestion
            setSingleLine(true)
            setPadding(48, 24, 48, 8)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Bem-vindo ao Nexus \uD83D\uDEF0\uFE0F")
            .setMessage("Escolha seu nome de usuário")
            .setView(input)
            .setPositiveButton("Entrar", null)       // listener manual abaixo
            .setNeutralButton("Sugerir", null)       // listener manual abaixo
            .setNegativeButton("Usar dispositivo") { _, _ ->
                myName = "${Build.MODEL}-${(1000..9999).random()}"
                onUsernameSet()
            }
            .setCancelable(false)
            .create()

        dialog.show()

        // "Sugerir" — gera novo nome sem fechar o dialog
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            suggestion = randomSuggestion()
            input.setText(suggestion)
            input.setSelection(input.text.length)
        }

        // "Entrar" — valida antes de fechar
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val typed = input.text.toString().trim()
            myName = when {
                typed.isNotBlank() -> typed
                else -> suggestion
            }

            if (myName.length < 2) {
                input.error = "Nome muito curto"
                return@setOnClickListener
            }

            if (myName.length > 20) {
                input.error = "Máximo 20 caracteres"
                return@setOnClickListener
            }

            dialog.dismiss()
            onUsernameSet()
        }
    }

    private fun onUsernameSet() {
        findViewById<Button>(R.id.btnHost).isEnabled = true
        findViewById<Button>(R.id.btnClient).isEnabled = true
        findViewById<Button>(R.id.btnSend).isEnabled = true

        addSystemMessage("Bem-vindo, $myName! \uD83D\uDC4B")
    }

    // ── HOST ──────────────────────────────────────────────────────────────────

    private fun startServer() {
        val bt = btAdapter ?: return

        if (!bt.isEnabled) {
            Toast.makeText(this, "Ative o Bluetooth", Toast.LENGTH_SHORT).show()
            return
        }

        if (server != null) {
            Toast.makeText(this, "Servidor já está rodando", Toast.LENGTH_SHORT).show()
            return
        }

        isHost = true

        server = ServerThread(
            bt,
            onEvent = { event ->
                if (event == "CLIENT_CONNECTED") {
                    runOnUiThread {
                        addSystemMessage("Um participante entrou na sala")
                    }
                }
            },
            onMessage = { raw -> handleIncoming(raw) }
        )

        server?.start()
        Toast.makeText(this, "Sala criada! Aguardando participantes...", Toast.LENGTH_SHORT).show()
    }

    // ── CLIENT — ESCOLHA DE DISPOSITIVO ──────────────────────────────────────

    private fun pickDeviceAndConnect() {
        val bt = btAdapter ?: return

        if (!bt.isEnabled) {
            Toast.makeText(this, "Ative o Bluetooth", Toast.LENGTH_SHORT).show()
            return
        }

        if (clientConn != null) {
            Toast.makeText(this, "Você já está conectado", Toast.LENGTH_SHORT).show()
            return
        }

        val bonded = bt.bondedDevices.toList()

        if (bonded.isEmpty()) {
            Toast.makeText(this, "Nenhum dispositivo pareado encontrado", Toast.LENGTH_SHORT).show()
            return
        }

        val names = bonded.map { "${it.name} (${it.address})" }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Conectar a qual dispositivo?")
            .setItems(names) { _, index ->
                connectToDevice(bonded[index])
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun connectToDevice(device: BluetoothDevice) {
        isHost = false

        ClientThread(
            btAdapter,
            device,
            onConnected = { conn ->
                clientConn = conn
                conn.send("JOIN;$myName")

                runOnUiThread {
                    Toast.makeText(this, "Conectado a ${device.name}", Toast.LENGTH_SHORT).show()
                    addSystemMessage("Você entrou na sala")
                }
            },
            onMessage = { raw -> handleIncoming(raw) },
            onError = { e ->
                runOnUiThread {
                    Toast.makeText(this, "Falha ao conectar: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        ).start()
    }

    // ── ENVIO ─────────────────────────────────────────────────────────────────

    private fun sendMessage(text: String) {
        val msg = "MSG;$myName;$text"

        if (isHost) {
            server?.sendToAll(msg)
        } else {
            clientConn?.send(msg) ?: run {
                Toast.makeText(this, "Você não está conectado", Toast.LENGTH_SHORT).show()
                return
            }
        }

        runOnUiThread {
            chatAdapter.addMessage(Message(myName, text, isMe = true))
        }
    }

    // ── RECEBIMENTO ───────────────────────────────────────────────────────────

    private fun handleIncoming(raw: String) {
        val parts = raw.split(";", limit = 3)

        runOnUiThread {
            when (parts[0]) {
                "MSG" -> {
                    val user = parts.getOrNull(1) ?: "?"
                    val text = parts.getOrNull(2) ?: ""
                    chatAdapter.addMessage(Message(user, text, isMe = false))
                }
                "JOIN" -> {
                    val user = parts.getOrNull(1) ?: "?"
                    addSystemMessage("$user entrou na sala")
                }
                "LEAVE" -> {
                    val user = parts.getOrNull(1) ?: "?"
                    addSystemMessage("$user saiu da sala")
                }
            }
        }
    }

    private fun addSystemMessage(text: String) {
        chatAdapter.addMessage(Message("SYSTEM", text, isMe = false))
    }

    // ── CICLO DE VIDA ─────────────────────────────────────────────────────────

    override fun onDestroy() {
        super.onDestroy()
        if (myName.isNotBlank()) {
            clientConn?.send("LEAVE;$myName")
        }
        clientConn?.cancel()
        server?.cancel()
    }
}