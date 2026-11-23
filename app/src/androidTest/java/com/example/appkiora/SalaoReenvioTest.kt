package com.example.appkiora

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.appkiora.salao.data.*
import com.google.gson.JsonObject
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import java.io.IOException
import java.util.UUID

/** Falhas simuladas; não registra reservas nem comandas no restaurante compartilhado. */
@RunWith(AndroidJUnit4::class)
class SalaoReenvioTest {
    private fun contexto() = InstrumentationRegistry.getInstrumentation().targetContext
    private class ApiFalsa : SalaoApi {
        val recebidos = mutableListOf<String>()
        var resposta: (String, JsonObject) -> Response<JsonObject> = { _, _ -> Response.success(JsonObject()) }
        override suspend fun comando(caminho: String, dados: JsonObject): Response<JsonObject> {
            recebidos.add(dados.toString()); return resposta(caminho,dados)
        }
        override suspend fun sessao() = Response.success(SessaoEquipe(null, UsuarioEquipe(7,"Garçom","Garcom",false), "America/Sao_Paulo"))
        override suspend fun mesas() = Response.success(emptyList<MesaSalao>())
        override suspend fun grupos(dia:String?) = Response.success(emptyList<GrupoSalao>())
        override suspend fun garcons() = Response.success(emptyList<GarcomOpcao>())
        override suspend fun cardapio() = Response.success(emptyList<Produto>())
        override suspend fun comanda(id:String): Response<ComandaDetalhes> = Response.error(404,"{}".toResponseBody())
        override suspend fun cozinha(origem:String) = Response.success(emptyList<ItemCozinha>())
        override suspend fun avisos(pagina:Int) = Response.success(AvisosEquipe(emptyList(),1,1,0))
    }
    @Test fun timeoutMantemChaveCorpoEVersaoMesmoAposReabrirRepositorio() = runBlocking {
        val api=ApiFalsa(); val nome="teste_salao_${UUID.randomUUID()}"
        val repo=SalaoRepository(contexto(),api,nome).apply { identificar(7) }
        try {
            api.resposta={_,_->throw IOException("Falha simulada depois do envio")}
            runCatching { repo.enviar("Rodada", "api/salao/rodadas",mapOf("versao" to "versao-original", "atendimentoId" to "mesa-original", "itens" to listOf(mapOf("produtoId" to 1,"quantidade" to 2)))) }
                .onSuccess { fail("O timeout deve manter um envio pendente") }
            val pendente=requireNotNull(repo.pendente())
            assertTrue(pendente.corpo.contains("chaveSolicitacao")); assertTrue(pendente.corpo.contains("versao-original"))
            val reaberto=SalaoRepository(contexto(),api,nome).apply { identificar(7) }
            assertEquals(pendente, reaberto.pendente())
            assertTrue(runCatching { reaberto.enviar("Outra rodada", "api/salao/rodadas",mapOf("versao" to "outra")) }.exceptionOrNull() is EnvioPendente)
            assertEquals(1,api.recebidos.size)
            api.resposta={_,_->Response.error(429,"{}".toResponseBody())}
            assertTrue(runCatching { reaberto.repetir() }.exceptionOrNull() is FalhaSalao)
            assertNotNull(reaberto.pendente())
            api.resposta={_,_->Response.success(JsonObject())}; reaberto.repetir()
            assertEquals(api.recebidos[0],api.recebidos[1]); assertEquals(api.recebidos[0],api.recebidos[2])
            assertNull(reaberto.pendente())
        } finally { contexto().getSharedPreferences(nome,Context.MODE_PRIVATE).edit().clear().commit() }
    }
    @Test fun contaDiferenteNaoAcessaEnvioPendenteEConflitoExigeNovaRevisao() = runBlocking {
        val api=ApiFalsa(); val nome="teste_salao_${UUID.randomUUID()}"; val repo=SalaoRepository(contexto(),api,nome).apply { identificar(7) }
        try {
            api.resposta={_,_->throw IOException("Simulado")}
            runCatching { repo.enviar("Chegada","api/salao/chegada",mapOf("versao" to "v")) }
            repo.identificar(8); assertNull(repo.pendente()); repo.identificar(7); assertNotNull(repo.pendente())
            api.resposta={_,_->Response.error(409,"{\"mensagem\":\"Atualize a versão\"}".toResponseBody("application/json".toMediaType()))}
            val erro=runCatching { repo.repetir() }.exceptionOrNull()
            assertTrue(erro is FalhaSalao && erro.codigo==409); assertNull(repo.pendente())
        } finally { contexto().getSharedPreferences(nome,Context.MODE_PRIVATE).edit().clear().commit() }
    }
}
