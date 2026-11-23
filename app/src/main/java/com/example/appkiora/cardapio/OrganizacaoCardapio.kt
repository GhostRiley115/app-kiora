package com.example.appkiora.cardapio

import com.example.appkiora.Produto
import java.text.Normalizer
import java.util.Locale

data class SecaoCardapio(val titulo: String, val produtos: List<Produto>)

/** A seção Combo depende do tipo do produto, sem alterar sua categoria no servidor. */
object OrganizacaoCardapio {
    fun normalizar(texto: String): String = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)

    fun nomeCategoria(nome: String): String = when (normalizar(nome)) {
        "combo", "combos" -> "Combos"
        "prato principal", "pratos principais" -> "Pratos principais"
        "entrada", "entradas" -> "Entradas"
        "sobremesa", "sobremesas" -> "Sobremesas"
        "bebida", "bebidas" -> "Bebidas"
        "" -> "Outros produtos"
        else -> nome.trim()
    }

    fun categoria(produto: Produto): String =
        if (produto.ehCombo) "Combos" else nomeCategoria(produto.nomeCategoria)

    fun ordem(nome: String): Int = when (nomeCategoria(nome)) {
        "Combos" -> 0
        "Pratos principais" -> 1
        "Entradas" -> 2
        "Sobremesas" -> 3
        "Bebidas" -> 4
        else -> 5
    }

    fun categorias(produtos: List<Produto>): List<String> = secoes(produtos).map { it.titulo }

    // Cada item aparece uma única vez; preserva preços, descontos e a ordem dentro da seção.
    fun secoes(produtos: List<Produto>): List<SecaoCardapio> = produtos.groupBy { normalizar(categoria(it)) }
        .map { (_, itens) -> SecaoCardapio(categoria(itens.first()), itens) }
        .sortedWith(compareBy<SecaoCardapio> { ordem(it.titulo) }.thenBy { normalizar(it.titulo) })
}
