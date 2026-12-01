
package com.example.appkiora

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.MotionEvent
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.appcompat.widget.AppCompatButton
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import android.util.Log
import com.example.appkiora.sessao.SessaoApp
import kotlinx.coroutines.CancellationException

class LoginActivity : AppCompatActivity() {

    // Repositório responsável por realizar o login pela API.
    private val loginRepository = LoginRepository()

    private lateinit var tokenManager: TokenManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        KioraUi.barras(this)
        setContentView(R.layout.activity_login)
        KioraUi.entrada(findViewById(R.id.main))

        findViewById<ImageButton>(R.id.btnVoltarLogin).setOnClickListener {
            if (isTaskRoot) startActivity(Intent(this, MainActivity::class.java))
            finish()
        }

        findViewById<TextView>(R.id.txtEsqueciSenha).setOnClickListener {
            startActivity(Intent(this, RecuperacaoSenhaActivity::class.java))
        }

        RetrofitClient.inicializar(applicationContext)
        tokenManager = TokenManager(applicationContext)

        val campoEmail = findViewById<EditText>(R.id.edtEmail)
        val campoSenha = findViewById<EditText>(R.id.edtSenha)
        val botaoEntrar = findViewById<AppCompatButton>(R.id.btnEntrarLogin)

        // BOTÃO ENTRAR
        botaoEntrar.setOnClickListener {
            val email = campoEmail.text.toString().trim()
            val senha = campoSenha.text.toString()

            // Verifica se o e-mail foi preenchido.
            if (email.isBlank()) {
                campoEmail.error = "Informe seu e-mail."
                campoEmail.requestFocus()
                return@setOnClickListener
            }

            // Verifica se a senha foi preenchida.
            if (senha.isBlank()) {
                campoSenha.error = "Informe sua senha."
                campoSenha.requestFocus()
                return@setOnClickListener
            }

            // Evita cliques repetidos durante a chamada à API.
            botaoEntrar.isEnabled = false
            botaoEntrar.text = "Entrando…"

            // Executa a chamada de rede usando uma coroutine.
            lifecycleScope.launch {

                var loginAutenticado = false

                try {
                    val resposta = loginRepository.realizarLogin(
                        email = email,
                        senha = senha
                    )

                    // Confirma que a API retornou sucesso e um token.
                    if (resposta.sucesso && !resposta.token.isNullOrBlank()) {

                        // Ao trocar de conta, desliga primeiro os avisos associados à sessão anterior neste aparelho.
                        val tokenAnterior = tokenManager.obterToken()
                        if (!tokenAnterior.isNullOrBlank() && tokenAnterior != resposta.token) {
                            SessaoApp.sair(applicationContext)
                        }
                        // Salva o token JWT recebido da API.
                        tokenManager.salvarToken(resposta.token!!)
                        loginAutenticado = true

                        val conta = SessaoApp.conta(this@LoginActivity)
                        MensagemHelper.sucesso(
                            this@LoginActivity,
                            resposta.mensagem
                        )

                        // Abre a área do cliente após o login válido.
                        // A navegação agora também contempla a equipe, conforme o cargo confirmado pela API.
                        SessaoApp.abrir(this@LoginActivity, conta, limparPilha = true)
                    } else {
                        MensagemHelper.erro(
                            this@LoginActivity,
                            resposta.mensagem
                        )
                    }

                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (loginAutenticado && SessaoApp.expirou(e)) {
                        SessaoApp.exigirLogin(this@LoginActivity)
                        return@launch
                    }
                    Log.e(
                        "KIORA_LOGIN",
                        "Erro ao realizar login pela API",
                        e
                    )

                    MensagemHelper.erro(
                        this@LoginActivity,
                        e.message ?: "Não foi possível conectar à API."
                    )
                } finally {
                    // Reativa o botão mesmo quando ocorre um erro.
                    botaoEntrar.isEnabled = true
                    botaoEntrar.text = "Entrar na minha conta"
                }
            }
        }

        // MOSTRAR OU OCULTAR SENHA
        campoSenha.setOnTouchListener { view, event ->
            if (
                event.action == MotionEvent.ACTION_UP &&
                campoSenha.compoundDrawables[2] != null &&
                event.x >= (
                        campoSenha.width -
                                campoSenha.compoundDrawables[2].bounds.width() -
                                campoSenha.paddingEnd
                        )
            ) {
                view.performClick()

                val senhaOculta =
                    campoSenha.inputType ==
                            (
                                    InputType.TYPE_CLASS_TEXT or
                                            InputType.TYPE_TEXT_VARIATION_PASSWORD
                                    )

                campoSenha.inputType =
                    if (senhaOculta) {
                        InputType.TYPE_CLASS_TEXT or
                                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    } else {
                        InputType.TYPE_CLASS_TEXT or
                                InputType.TYPE_TEXT_VARIATION_PASSWORD
                    }

                campoSenha.setSelection(campoSenha.text.length)
                true
            } else {
                false
            }
        }

        // BOTÃO CADASTRAR
        findViewById<AppCompatButton>(R.id.btnCadastrarLogin)
            .setOnClickListener {
                startActivity(
                    Intent(this, CadastroActivity::class.java)
                )
            }

        // AJUSTE DAS BARRAS DO SISTEMA
        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.main)
        ) { v, insets ->
            val systemBars =
                insets.getInsets(WindowInsetsCompat.Type.systemBars())

            v.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }
    }
}
