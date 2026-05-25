package com.example.nexus

import android.Manifest
import android.bluetooth.*
import android.content.pm.PackageManager
import android.os.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.nexus.bluetooth.*

class MainActivity : AppCompatActivity() {

    private var btAdapter: BluetoothAdapter? = null
    private var server: ServerThread? = null
    private var clientConn: ConnectedThread? = null

    private val messages = mutableListOf<Message>()
    private lateinit var chatAdapter: ChatAdapter

    private val myName: String by lazy {
        getSharedPreferences("nexus_prefs", MODE_PRIVATE)
            .getString("username", "${Build.MODEL}-${(1000..9999).random()}")!!
    }

    private var isHost = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = android.graphics.Color.parseColor("#0A0A0F")
        window.navigationBarColor = android.graphics.Color.parseColor("#0A0A0F")

        setContentView(R.layout.activity_main)

        // ── INSETS ──
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val inputBar = findViewById<LinearLayout>(R.id.inputBar)

        ViewCompat.setOnApplyWindowInsetsListener(inputBar) { view, insets ->
            val nav = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val bottom = maxOf(nav.bottom, ime.bottom)
            view.updatePadding(bottom = bottom)
            insets
        }
        // ────────────

        requestPermissionsIfNeeded()
        setupBluetooth()
        setupUI()

        addSystemMessage("Bem-vindo, $myName! 👋")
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
        val btnSend   = findViewById<LinearLayout>(R.id.btnSend)
        val editText  = findViewById<EditText>(R.id.editMessage)
        val recycler  = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recyclerChat)

        chatAdapter = ChatAdapter(messages)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = chatAdapter

        btnHost.setOnClickListener { startServer() }
        btnClient.setOnClickListener { pickDeviceAndConnect() }

        btnSend.setOnClickListener {
            val text = editText.text.toString().trim()
            if (text.isBlank()) return@setOnClickListener
            sendMessage(text)
            editText.text.clear()
        }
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
                    runOnUiThread { addSystemMessage("Um participante entrou na sala") }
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

        val view = layoutInflater.inflate(R.layout.dialog_device_list, null)
        val recycler = view.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recyclerDevices)

        val dialog = AlertDialog.Builder(this)
            .setView(view)
            .setNegativeButton("Cancelar", null)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = DeviceAdapter(bonded) { device ->
            dialog.dismiss()
            connectToDevice(device)
        }

        dialog.show()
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
        clientConn?.send("LEAVE;$myName")
        clientConn?.cancel()
        server?.cancel()
    }
}