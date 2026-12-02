package com.example.appkiora.sessao

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.example.appkiora.DispositivosPushRepository
import com.example.appkiora.HomeClienteActivity
import com.example.appkiora.LoginActivity
import com.example.appkiora.LoginApiService
import com.example.appkiora.MensagemHelper
import com.example.appkiora.RetrofitClient
import com.example.appkiora.TokenManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.http.POST
import java.io.IOException

/** Roteamento visual e encerramento local. A autorização de cada operação pertence à API. */
object SessaoApp {
    const val EXTRA_NAO_RETOMAR = "kiora.nao_retomar_sessao_automaticamente"
    private data class Confirmacao(val token: String, val conta: ContaApp)
    @Volatile private var ultimaConfirmacao: Confirmacao? = null

    /** Consulta novamente o servidor, incluindo cargo e situação ativa da conta. */
    suspend fun conta(context: Context): ContaApp = withContext(Dispatchers.IO) {
        val contexto = context.applicationContext
        RetrofitClient.inicializar(contexto)
        val token = TokenManager(contexto).obterToken()?.takeIf { it.isNotBlank() }
            ?: throw SessaoExpiradaException()
        val resposta = RetrofitClient.instancia.create(LoginApiService::class.java).buscarPerfil()
        if (resposta.code() == 401) throw SessaoExpiradaException()
        if (!resposta.isSuccessful) {
            throw IOException(if (resposta.code() == 403) "Esta conta não tem acesso ao perfil solicitado."
                else "Não foi possível confirmar sua conta. Verifique a conexão e tente novamente.")
        }
        val dados = resposta.body()?.takeIf { it.sucesso }?.usuario
            ?: throw IOException("O servidor respondeu sem os dados da conta.")
        val conta = ContaApp.doJson(dados)
        // Uma resposta antiga não deve confirmar uma sessão que já foi trocada neste aparelho.
        if (TokenManager(contexto).obterToken() != token) {
            throw CancellationException("A sessão mudou durante a consulta do perfil.")
        }
        ultimaConfirmacao = Confirmacao(token, conta)
        conta
    }

    fun abrir(context: Context, conta: ContaApp, limparPilha: Boolean = false) {
        val intent = if (conta.cargo.ehEquipe) {
            Intent().setClassName(context, "com.example.appkiora.salao.ui.EquipeActivity")
        } else Intent(context, HomeClienteActivity::class.java)
        if (limparPilha) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        else if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        if (limparPilha && context is Activity) context.finish()
    }

    /** Compatibilidade com os repositórios existentes, que incluem o código HTTP na mensagem. */
    fun expirou(erro: Throwable): Boolean = erro is SessaoExpiradaException ||
        (erro is HttpException && erro.code() == 401) ||
        erro.message.orEmpty().trim().endsWith("(HTTP 401)")

    fun exigirLogin(activity: Activity, mensagem: String = "Sua sessão expirou. Entre novamente.") {
        if (activity.isFinishing || activity.isDestroyed) return

        activity.applicationContext.getSharedPreferences(
            "kiora_notificacoes_reservas",
            Context.MODE_PRIVATE
        ).edit()
            .putBoolean("notificacoes_ativas", false)
            .apply()

        TokenManager(
            activity.applicationContext
        ).limparToken()

        ultimaConfirmacao = null

        if (mensagem.isNotBlank()) MensagemHelper.aviso(activity, mensagem)
        activity.startActivity(Intent(activity, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        activity.finish()
    }

    /**
     * Sair deste aparelho é o padrão e também funciona sem conexão.
     * O logout da API revoga TODOS os acessos da conta; só é chamado quando há opt-in explícito.
     */
    suspend fun sair(context: Context, encerrarOutrasSessoes: Boolean = false) {
        val contexto = context.applicationContext
        val token = TokenManager(contexto).obterToken()
        try {
            val preferencias = contexto.getSharedPreferences("kiora_fcm", Context.MODE_PRIVATE)
            val fcm = preferencias.getString("token_registrado", null)
                ?: preferencias.getString("token_atual", null)
            // O backend atual pode não oferecer o registro FCM. Essa tentativa nunca impede a saída.
            if (!fcm.isNullOrBlank()) tentativaLimitada(1_500) {
                DispositivosPushRepository(contexto).desativarDispositivo(fcm)
            }
            if (encerrarOutrasSessoes && !token.isNullOrBlank()) {
                val confirmado = withTimeoutOrNull(4_000) {
                    val conta = ultimaConfirmacao?.takeIf { it.token == token }?.conta ?: conta(contexto)
                    val api = RetrofitClient.instancia.create(EncerramentoApi::class.java)
                    val resposta = if (conta.cargo.ehEquipe) api.equipe() else api.usuario()
                    if (!resposta.isSuccessful || resposta.body()?.sucesso != true) {
                        throw IOException("Este aparelho saiu da conta, mas não foi possível confirmar o encerramento dos outros acessos no servidor.")
                    }
                    true
                }
                if (confirmado != true) throw IOException("O aparelho saiu da conta, mas o servidor não confirmou o encerramento dos outros acessos.")
            }
        } finally {
            withContext(NonCancellable) {
                // Uma saída antiga não apaga uma nova sessão iniciada em outra tela.
                if (TokenManager(contexto).obterToken() == token) TokenManager(contexto).limparToken()
                if (ultimaConfirmacao?.token == token) ultimaConfirmacao = null
            }
        }
    }

    private suspend fun tentativaLimitada(tempoMs: Long, acao: suspend () -> Unit) {
        try {
            withTimeoutOrNull(tempoMs) { acao() }
        } catch (erro: CancellationException) {
            throw erro
        } catch (_: Exception) {
            // O encerramento local não depende da rede nem da existência do serviço FCM.
        }
    }

    private data class EncerramentoResposta(val sucesso: Boolean = false)
    private interface EncerramentoApi {
        @POST("api/equipe/logout") suspend fun equipe(): Response<EncerramentoResposta>
        @POST("api/usuarios/logout") suspend fun usuario(): Response<EncerramentoResposta>
    }
}
