package com.example.appkiora

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.ImageButton
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.appcompat.widget.AppCompatButton
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import com.example.appkiora.sessao.SessaoApp

class HomeClienteActivity : AppCompatActivity() {

    private var consultaConta: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        KioraUi.barras(this)

        setContentView(
            R.layout.activity_home_cliente
        )
        KioraUi.entrada(findViewById(R.id.main))

        /**
         * NOVO: FAZER RESERVA
         *
         * Utiliza a ReservaActivity existente.
         *
         * O RetrofitClient já acrescenta
         * o token JWT às requisições da API
         * quando o cliente está logado.
         */
        findViewById<AppCompatButton>(
            R.id.btnFazerReservaCliente
        ).setOnClickListener {

            val intent = Intent(
                this,
                ReservaActivity::class.java
            )

            startActivity(intent)
        }

        /**
         * MINHAS RESERVAS
         *
         * Abre a tela de acompanhamento
         * e histórico das reservas.
         */
        findViewById<AppCompatButton>(
            R.id.btnMinhasReservas
        ).setOnClickListener {

            val intent = Intent(
                this,
                MinhasReservasActivity::class.java
            )

            startActivity(intent)
        }

        /**
         * MEU PERFIL
         *
         * Mantém acesso à edição de perfil
         * e alteração de senha.
         */
        findViewById<AppCompatButton>(R.id.btnCardapioCliente).setOnClickListener {
            startActivity(Intent(this, CardapioActivity::class.java))
        }

        findViewById<AppCompatButton>(
            R.id.btnMeuPerfil
        ).setOnClickListener {

            val intent = Intent(
                this,
                MeuPerfilActivity::class.java
            )

            startActivity(intent)
        }

        /**
         * SAIR DA CONTA
         */
        findViewById<ImageButton>(
            R.id.btnSair
        ).setOnClickListener {

            confirmarLogout()
        }

        // Respeita as barras do Android.
        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.main)
        ) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }
    }

    private fun carregarConta() {
        consultaConta?.cancel()
        val acoes = listOf(R.id.btnFazerReservaCliente, R.id.btnMinhasReservas,
            R.id.btnCardapioCliente, R.id.btnMeuPerfil)
        acoes.forEach { findViewById<android.view.View>(it).isEnabled = false }
        // Consulta o perfil do usuário autenticado.
        consultaConta = lifecycleScope.launch {
            try {
                val conta = SessaoApp.conta(this@HomeClienteActivity)
                if (conta.cargo.ehEquipe) {
                    SessaoApp.abrir(this@HomeClienteActivity, conta, limparPilha = true)
                    return@launch
                }
                val nome = conta.nome.substringBefore(" ").ifBlank { "Cliente" }
                findViewById<TextView>(R.id.txtSaudacao).text = "Olá, $nome."
                acoes.forEach { findViewById<android.view.View>(it).isEnabled = true }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (SessaoApp.expirou(e)) {
                    SessaoApp.exigirLogin(this@HomeClienteActivity)
                    return@launch
                }
                MensagemHelper.modalAcao(
                    contexto = this@HomeClienteActivity,
                    titulo = "Não foi possível confirmar sua conta",
                    mensagem = e.message ?: "Verifique a conexão e tente novamente.",
                    textoPrincipal = "Tentar novamente",
                    aoPrincipal = { carregarConta() },
                    textoSecundario = "Voltar ao início",
                    aoSecundario = {
                        startActivity(Intent(this@HomeClienteActivity, MainActivity::class.java).apply {
                            putExtra(SessaoApp.EXTRA_NAO_RETOMAR, true)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        })
                        finish()
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        carregarConta()
    }

    override fun onStop() {
        consultaConta?.cancel()
        super.onStop()
    }

    /**
     * Preserva o modal original do Kiora
     * para confirmação de logout.
     */
    private fun confirmarLogout() {

        val dialogView = layoutInflater.inflate(
            R.layout.dialog_confirmar_logout,
            null
        )

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        val btnCancelar =
            dialogView.findViewById<AppCompatButton>(
                R.id.btnCancelarLogout
            )

        val btnConfirmar =
            dialogView.findViewById<AppCompatButton>(
                R.id.btnConfirmarLogout
            )

        btnCancelar.setOnClickListener {
            dialog.dismiss()
        }

        btnConfirmar.setOnClickListener {

            btnConfirmar.isEnabled = false
            btnCancelar.isEnabled = false
            lifecycleScope.launch {
                // Remove o JWT salvo no dispositivo.
                // A saída centralizada também desliga os avisos da conta neste aparelho.
                SessaoApp.sair(applicationContext)
                dialog.dismiss()
                SessaoApp.exigirLogin(this@HomeClienteActivity, "Você saiu da sua conta neste aparelho.")
            }
        }

        dialog.show()

        dialog.window
            ?.setBackgroundDrawableResource(
                android.R.color.transparent
            )
    }
}
