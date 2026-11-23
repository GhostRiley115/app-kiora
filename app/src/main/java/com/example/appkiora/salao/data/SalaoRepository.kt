package com.example.appkiora.salao.data

import android.content.Context
import com.example.appkiora.RetrofitClient
import com.example.appkiora.TokenManager
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.Response
import java.io.IOException
import java.util.UUID

class FalhaSalao(val codigo: Int, mensagem: String) : Exception(mensagem)
class EnvioPendente(mensagem: String) : Exception(mensagem)
data class ComandoPendente(val usuarioId: Int, val titulo: String, val caminho: String, val corpo: String)

/** O servidor valida cargo, titular da mesa e versões. O app nunca substitui essas verificações. */
class SalaoRepository(context: Context, apiOverride: SalaoApi? = null,
    preferenciasNome: String = "kiora_comandos_salao") {
    private val gson = Gson()
    private val api = apiOverride ?: RetrofitClient.instancia.create(SalaoApi::class.java)
    private val preferencias = context.applicationContext.getSharedPreferences(preferenciasNome, Context.MODE_PRIVATE)
    private val contexto = context.applicationContext
    private val validarToken = apiOverride == null
    private var tokenConfirmado: String? = null
    private var usuarioId = 0
    fun identificar(id: Int) {
        require(id > 0); usuarioId = id
        tokenConfirmado = TokenManager(contexto).obterToken()
    }
    private fun conferirIdentidade() {
        if (validarToken && (tokenConfirmado.isNullOrBlank() || TokenManager(contexto).obterToken() != tokenConfirmado)) {
            throw CancellationException("A conta deste aparelho mudou. O envio anterior foi interrompido.")
        }
    }
    private fun chave() = "pendente_$usuarioId"
    fun pendente(): ComandoPendente? = if (usuarioId == 0) null else runCatching {
        preferencias.getString(chave(), null)?.let { gson.fromJson(it, ComandoPendente::class.java) }
            ?.takeIf { it.usuarioId == usuarioId }
    }.getOrNull()

    suspend fun sessao() = ler { api.sessao() }
    suspend fun mesas() = ler { api.mesas() }
    suspend fun grupos(dia: String? = null) = ler { api.grupos(dia) }
    suspend fun garcons() = ler { api.garcons() }
    suspend fun cardapio() = ler { api.cardapio() }
    suspend fun comanda(id: String) = ler { api.comanda(id) }
    suspend fun cozinha() = ler { api.cozinha("salao") }
    suspend fun avisos(pagina: Int = 1) = ler { api.avisos(pagina) }

    private suspend fun <T> ler(chamada: suspend () -> Response<T>): T = withContext(Dispatchers.IO) {
        val resposta = try { chamada() } catch (e: IOException) {
            throw IOException("Não foi possível consultar o restaurante. Confira sua conexão e atualize.", e)
        }
        if (!resposta.isSuccessful) throw erro(resposta)
        resposta.body() ?: throw IOException("O restaurante respondeu sem os dados. Atualize novamente.")
    }

    suspend fun enviar(titulo: String, caminho: String, dados: Any): JsonObject = withContext(Dispatchers.IO) { trava.withLock {
        require(usuarioId > 0) { "Entre novamente antes de operar o salão." }
        conferirIdentidade()
        if (pendente() != null) throw EnvioPendente("Há um envio sem confirmação. Revise esse envio antes de fazer outra alteração.")
        require(caminho in rotasPermitidas) { "Operação do salão inválida." }
        val corpo = gson.toJsonTree(dados).asJsonObject
        if (caminho != "api/equipe/notificacoes/ler" && !corpo.has("chaveSolicitacao")) {
            corpo.addProperty("chaveSolicitacao", UUID.randomUUID().toString())
        }
        val comando = ComandoPendente(usuarioId, titulo, caminho, gson.toJson(corpo))
        // Grava antes do POST: até uma interrupção do processo preserva a mesma chave e o mesmo corpo.
        if (!preferencias.edit().putString(chave(), gson.toJson(comando)).commit()) {
            throw IOException("Não foi possível guardar o envio neste aparelho. Nenhuma alteração foi enviada.")
        }
        transmitir(comando)
    } }

    suspend fun repetir(): JsonObject = withContext(Dispatchers.IO) { trava.withLock {
        val comando = pendente() ?: throw IllegalStateException("Não há envio pendente.")
        transmitir(comando)
    } }

    private suspend fun transmitir(comando: ComandoPendente): JsonObject {
        require(comando.usuarioId == usuarioId && comando.caminho in rotasPermitidas)
        conferirIdentidade()
        val resposta = try { api.comando(comando.caminho, JsonParser.parseString(comando.corpo).asJsonObject) }
        catch (e: CancellationException) { throw e }
        catch (e: IOException) {
            throw EnvioPendente("O envio pode ter sido recebido. Atualize para conferir e use “Repetir envio” se precisar; a mesma solicitação será reutilizada.")
        }
        if (!resposta.isSuccessful) {
            // Erros de regra/autorização são definitivos. 5xx e timeout mantêm a solicitação para reenvio seguro.
            if (resposta.code() in 400..499 && resposta.code() !in listOf(408, 401, 429)) preferencias.edit().remove(chave()).commit()
            throw erro(resposta)
        }
        preferencias.edit().remove(chave()).commit()
        return resposta.body() ?: JsonObject()
    }

    private fun erro(resposta: Response<*>): FalhaSalao {
        val padrao = when (resposta.code()) {
            401 -> "Sua sessão expirou ou foi alterada. Entre novamente."
            403 -> "Seu cargo não tem acesso a esta função, ou a mesa pertence a outro garçom."
            404 -> "O registro não foi encontrado. Atualize a tela."
            409 -> "Os dados mudaram. Atualize a tela e refaça a operação."
            429 -> "Aguarde um pouco antes de atualizar ou enviar novamente."
            else -> "Não foi possível confirmar a operação. Confira a conexão e atualize."
        }
        val mensagem = runCatching {
            val json = JsonParser.parseString(resposta.errorBody()?.string().orEmpty()).asJsonObject
            json.get("mensagem")?.takeIf { it.isJsonPrimitive }?.asString?.take(800)
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: padrao
        return FalhaSalao(resposta.code(), mensagem)
    }

    companion object {
        private val trava = Mutex()
        val rotasPermitidas = setOf("api/salao/acomodar", "api/salao/rodadas", "api/salao/itens/corrigir",
            "api/salao/itens/entregar", "api/salao/comandas/transferir", "api/salao/comandas/desconto",
            "api/salao/comandas/fechar", "api/salao/comandas/liberar", "api/salao/fila", "api/salao/chegada",
            "api/salao/fila/chamar", "api/salao/reservas/cancelar", "api/salao/mesas/configurar",
            "api/salao/cozinha/preparo", "api/equipe/notificacoes/ler")
    }
}
