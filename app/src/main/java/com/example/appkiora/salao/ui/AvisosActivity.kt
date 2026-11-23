package com.example.appkiora.salao.ui

import android.os.Bundle
import android.content.Intent
import com.example.appkiora.salao.data.UsuarioEquipe

/** Avisos internos: nenhuma ação desta tela abre um pedido de delivery. */
class AvisosActivity : SalaoActivity() {
    override val titulo = "Avisos do salão"
    private var pagina = 1
    override fun permitido(u: UsuarioEquipe) = u.cargo != "Cliente"
    override fun onCreate(savedInstanceState: Bundle?) {
        pagina = savedInstanceState?.getInt("pagina", 1) ?: 1
        super.onCreate(savedInstanceState)
    }
    override fun onSaveInstanceState(outState: Bundle) { outState.putInt("pagina", pagina); super.onSaveInstanceState(outState) }
    override suspend fun carregar() {
        val lista = repository.avisos(pagina)
        conteudo.removeAllViews()
        val itens = lista.itens.filter { it.pedidoId == null }
        ui.texto(conteudo, "Página ${lista.pagina} de ${lista.totalPaginas.coerceAtLeast(1)} · somente avisos do restaurante físico")
        if (itens.isEmpty()) ui.texto(conteudo, "Nenhum aviso do salão nesta página.")
        itens.forEach { aviso ->
            val card = ui.card(conteudo)
            ui.titulo(card, (if (aviso.naoLida) "Novo · " else "") + aviso.titulo)
            ui.texto(card, ui.data(aviso.criadaEmUtc), 14f)
            ui.texto(card, aviso.mensagem)
            if (aviso.atendimentoId != null && (usuario.gestor || usuario.cargo == "Garcom")) {
                ui.botao(card, "Abrir comanda") { ComandaActivity.abrir(this, aviso.atendimentoId) }
            } else if (aviso.reservaCodigo != null && (usuario.gestor || usuario.cargo == "Portaria")) {
                ui.botao(card, "Ver recepção e fila") { startActivity(Intent(this, PortariaActivity::class.java)) }
            }
            if (aviso.naoLida) ui.botao(card, "Marcar como lido") {
                enviar("Marcar aviso como lido", "api/equipe/notificacoes/ler", mapOf("id" to aviso.id))
            }
        }
        if (pagina > 1) ui.botao(conteudo, "Página anterior") { pagina--; atualizar() }
        if (pagina < lista.totalPaginas) ui.botao(conteudo, "Próxima página") { pagina++; atualizar() }
    }
}
