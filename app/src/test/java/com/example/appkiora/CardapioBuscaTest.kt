package com.example.appkiora

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Response

/** Regressões da busca enquanto digita: filtros não misturam consultas nem sobrescrevem o ranking. */
class CardapioBuscaTest {
    private fun produto(id: Int, nome: String, categoriaId: Int = 1, combo: Boolean = false) = Produto(
        id, nome, "Descrição", 20.0, null, true, categoriaId, "Entradas", 20.0, 0.0, combo
    )
    private class Api(val produtos: List<Produto>) : CardapioApiService {
        val consultas = mutableListOf<Pair<Int?, String?>>()
        override suspend fun listarCategorias() = Response.success(listOf(Categoria(1, "Entradas"), Categoria(2, "Bebidas")))
        override suspend fun listarProdutos(categoriaId: Int?, colecao: String?): Response<List<Produto>> {
            consultas.add(categoriaId to colecao)
            val lista = if (categoriaId == null) produtos else produtos.filter { it.categoriaId == categoriaId }
            return Response.success(lista)
        }
        override suspend fun buscarProduto(id: Int) = Response.success(produtos.first { it.id == id })
    }

    @Test fun digitarReutilizaProdutosSemMisturarResultadosDeBuscas() = runBlocking {
        val api = Api(listOf(produto(1, "Chá gelado"), produto(2, "Ramen")))
        val repo = CardapioRepository(api)
        assertEquals(2, repo.listarProdutos().produtos.size)
        assertEquals(listOf(1), repo.listarProdutos(busca = "cha").produtos.map { it.id })
        assertEquals(listOf(2), repo.listarProdutos(busca = "RAMEN").produtos.map { it.id })
        assertEquals(2, repo.listarProdutos(busca = "").produtos.size)
        assertEquals(1, api.consultas.size)
    }

    @Test fun categoriasERankingTemConsultasIndependentes() = runBlocking {
        val api = Api(listOf(produto(2, "Z especial", 2), produto(1, "A entrada")))
        val repo = CardapioRepository(api)
        assertEquals(listOf(1), repo.listarProdutos(categoriaId = 1).produtos.map { it.id })
        assertEquals(listOf(2), repo.listarProdutos(categoriaId = 2).produtos.map { it.id })
        assertEquals(listOf(2, 1), repo.listarProdutos(colecao = "mais-pedidos").produtos.map { it.id })
        assertEquals(listOf(1, 2), repo.listarProdutos().produtos.map { it.id })
        assertEquals(listOf(1 to null, 2 to null, null to "mais-pedidos", null to null), api.consultas)
    }

    @Test fun consultaExpiraERecarregarCategoriasDescartaCatalogoAnterior() = runBlocking {
        var relogio = 0L
        val api = Api(listOf(produto(1, "Ramen")))
        val repo = CardapioRepository(api) { relogio }
        repo.listarProdutos()
        relogio = 29_999_999_999L
        repo.listarProdutos(busca = "r")
        assertEquals(1, api.consultas.size)
        relogio = 30_000_000_000L
        repo.listarProdutos()
        assertEquals(2, api.consultas.size)
        repo.listarCategorias()
        repo.listarProdutos()
        assertEquals(3, api.consultas.size)
    }
}
