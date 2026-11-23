package com.example.appkiora

import com.example.appkiora.cardapio.OrganizacaoCardapio
import org.junit.Assert.*
import org.junit.Test

class OrganizacaoCardapioTest {
    private fun produto(id: Int, categoria: String, combo: Boolean = false) = Produto(
        id, "Produto $id", "Descrição", 29.9, "https://example.com/produto.jpg", true,
        id + 200, categoria, 39.9, 25.0, combo
    )

    @Test fun comboNaoSeMisturaComPratoPrincipalNemDuplicaProduto() {
        val combo = produto(8, "Pratos Principais", true)
        val prato = produto(4, "Pratos Principais")
        val origem = listOf(prato, combo)
        val secoes = OrganizacaoCardapio.secoes(origem)
        assertEquals(listOf("Combos", "Pratos principais"), secoes.map { it.titulo })
        assertEquals(listOf(combo), secoes[0].produtos)
        assertEquals(listOf(prato), secoes[1].produtos)
        assertEquals(origem.toSet(), secoes.flatMap { it.produtos }.toSet())
        assertEquals(origem.size, secoes.sumOf { it.produtos.size })
        assertSame(combo, secoes[0].produtos[0])
    }

    @Test fun secoesOrdenadasSemDependerDeIdOuCriarCategoriasVazias() {
        val origem = listOf(produto(30, "Bebidas"), produto(22, "Sobremesa"),
            produto(1, "Entrada"), produto(100, "PRATO PRINCIPAL"), produto(11, "Novidades"))
        assertEquals(listOf("Pratos principais", "Entradas", "Sobremesas", "Bebidas", "Novidades"),
            OrganizacaoCardapio.categorias(origem))
        assertTrue(OrganizacaoCardapio.secoes(emptyList()).isEmpty())
    }

    @Test fun agrupaVariantesSemPerderOrdenacaoPrecoOuDisponibilidade() {
        val a = produto(5, "Entrada").copy(preco = 10.0, disponivel = false)
        val b = produto(2, "ENTRADAS").copy(preco = 29.9)
        val c = produto(9, "Bebidas")
        val secoes = OrganizacaoCardapio.secoes(listOf(c, a, b))
        assertEquals(listOf(a, b), secoes.first().produtos)
        assertFalse(secoes.first().produtos.first().disponivel)
        assertEquals(39.9, secoes.first().produtos.first().precoOriginal, 0.0)
        assertEquals(25.0, secoes.first().produtos.first().descontoPercentual, 0.0)
    }

    @Test fun pesquisaPorCategoriaIgnoraAcentosETrataCategoriasNovas() {
        assertEquals("porcoes", OrganizacaoCardapio.normalizar(" PORÇÕES "))
        assertEquals(listOf("Outros produtos", "Porções"),
            OrganizacaoCardapio.categorias(listOf(produto(7, "Porções"), produto(6, ""))))
    }
}
