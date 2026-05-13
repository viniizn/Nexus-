package com.example.nexus

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class WelcomeActivity : AppCompatActivity() {

    private val names = listOf(
        "Astronauta", "Cometa", "Nebulosa", "Foguete",
        "Pulsar", "Quasar", "Androide", "Satélite",
        "Meteoro", "Eclipse", "Vórtex", "Aurora",
        "Fóton", "Plasma", "Nêutron", "Éter"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Tela cheia imersiva (oculta barra de status com cor dark)
        window.statusBarColor = android.graphics.Color.parseColor("#0A0A0F")
        window.navigationBarColor = android.graphics.Color.parseColor("#0A0A0F")

        setContentView(R.layout.activity_welcome)

        val card          = findViewById<View>(R.id.card)
        val inputLayout   = findViewById<TextInputLayout>(R.id.inputLayout)
        val editUsername  = findViewById<TextInputEditText>(R.id.editUsername)
        val btnSuggest    = findViewById<MaterialButton>(R.id.btnSuggest)
        val btnEnter      = findViewById<MaterialButton>(R.id.btnEnter)
        val btnUseDevice  = findViewById<MaterialButton>(R.id.btnUseDevice)

        // Animação de entrada do card
        card.alpha = 0f
        card.translationY = 48f
        card.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(500)
            .setStartDelay(100)
            .setInterpolator(DecelerateInterpolator(2f))
            .start()

        // Contador de caracteres / validação visual
        editUsername.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val len = s?.length ?: 0
                inputLayout.error = when {
                    len > 0 && len < 2 -> "Nome muito curto"
                    else -> null
                }
            }
        })

        // Sugerir nome aleatório
        btnSuggest.setOnClickListener {
            val suggestion = "${names.random()}${(10..99).random()}"
            editUsername.setText(suggestion)
            editUsername.setSelection(suggestion.length)

            // Micro-animação no botão
            it.animate().scaleX(0.93f).scaleY(0.93f).setDuration(80).withEndAction {
                it.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            }.start()
        }

        // Entrar com nome digitado
        btnEnter.setOnClickListener {
            val typed = editUsername.text?.toString()?.trim() ?: ""

            if (typed.length < 2) {
                inputLayout.error = "Digite pelo menos 2 caracteres"
                editUsername.requestFocus()
                // Shake de erro
                shakeView(editUsername)
                return@setOnClickListener
            }

            proceed(typed)
        }

        // Usar nome do dispositivo
        btnUseDevice.setOnClickListener {
            val deviceName = "${Build.MODEL}-${(1000..9999).random()}"
            proceed(deviceName)
        }
    }

    private fun proceed(username: String) {
        // Salva o nome escolhido
        getSharedPreferences("nexus_prefs", MODE_PRIVATE)
            .edit()
            .putString("username", username)
            .apply()

        // Animação de saída
        val card = findViewById<View>(R.id.card)
        card.animate()
            .alpha(0f)
            .translationY(-24f)
            .scaleX(0.97f)
            .scaleY(0.97f)
            .setDuration(280)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                startActivity(Intent(this, MainActivity::class.java))
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                finish()
            }
            .start()
    }

    private fun shakeView(view: View) {
        val shake = android.view.animation.AnimationUtils.loadAnimation(this, R.anim.shake)
        view.startAnimation(shake)
    }
}