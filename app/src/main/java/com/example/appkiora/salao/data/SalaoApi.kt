package com.example.appkiora.salao.data

import com.example.appkiora.Produto
import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.*

interface SalaoApi {
    @GET("api/equipe/sessao") suspend fun sessao(): Response<SessaoEquipe>
    @GET("api/salao/mesas") suspend fun mesas(): Response<List<MesaSalao>>
    @GET("api/salao/grupos") suspend fun grupos(@Query("dia") dia: String?): Response<List<GrupoSalao>>
    @GET("api/salao/garcons") suspend fun garcons(): Response<List<GarcomOpcao>>
    @GET("api/salao/cardapio") suspend fun cardapio(): Response<List<Produto>>
    @GET("api/salao/comandas/{id}") suspend fun comanda(@Path("id") id: String): Response<ComandaDetalhes>
    @GET("api/salao/cozinha") suspend fun cozinha(@Query("origem") origem: String = "salao"): Response<List<ItemCozinha>>
    @GET("api/equipe/notificacoes") suspend fun avisos(@Query("pagina") pagina: Int): Response<AvisosEquipe>
    @POST suspend fun comando(@Url caminho: String, @Body dados: JsonObject): Response<JsonObject>
}
