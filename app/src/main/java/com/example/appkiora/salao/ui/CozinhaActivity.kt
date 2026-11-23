package com.example.appkiora.salao.ui

import com.example.appkiora.R
import com.example.appkiora.salao.data.TextosSalao
import com.example.appkiora.salao.data.UsuarioEquipe

class CozinhaActivity : SalaoActivity() {
    override val titulo = "Cozinha · salão"
    override fun permitido(u: UsuarioEquipe) = u.gestor || u.cargo == "Cozinha"
    override suspend fun carregar() {
        val fila = repository.cozinha().filter { it.origem == "salao" && it.itemSalaoId != null }
        conteudo.removeAllViews()
        ui.texto(conteudo, "${fila.size} item(ns) em preparo ou aguardando retirada. Delivery continua na fila própria do painel web.")
        if (fila.isEmpty()) ui.titulo(conteudo, "Nenhum prato pendente")
        fila.forEach { item ->
            val card = ui.card(conteudo)
            ui.titulo(card, "${item.destino} · ${item.quantidade} × ${item.nome}")
            ui.texto(card, TextosSalao.preparo(item.situacao), 16f,
                if (item.situacao == 2) R.color.kiora_success else R.color.kiora_gold)
            ui.texto(card, "Enviado ${ui.data(item.enviadoEmUtc)}", 14f)
            item.observacao?.takeIf { it.isNotBlank() }?.let { ui.texto(card, "Preparo: $it") }
            item.composicao?.takeIf { it.isNotBlank() }?.let { ui.texto(card, "Composição: $it", 14f) }
            val acao = when (item.situacao) { 0 -> "iniciar"; 1 -> "pronto"; else -> null }
            if (acao != null) ui.botao(card, if (acao == "iniciar") "Começar preparo" else "Marcar como pronto", true) {
                confirmar("${item.destino} · ${item.nome}",
                    if (acao == "iniciar") "Confirmar o início do preparo?" else "O prato está pronto para retirada? O garçom receberá um aviso no app.",
                    "api/salao/cozinha/preparo", mapOf("origem" to "salao", "itemSalaoId" to item.itemSalaoId,
                        "acao" to acao, "versao" to item.versao))
            }
            if (item.situacao == 2) ui.texto(card, "Aguardando o garçom confirmar a entrega à mesa.", 14f)
        }
    }
}
