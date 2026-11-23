package com.example.appkiora.salao.ui

import android.text.InputType
import android.view.View
import android.widget.AdapterView
import com.example.appkiora.R
import com.example.appkiora.salao.data.GarcomOpcao
import com.example.appkiora.salao.data.GrupoSalao
import com.example.appkiora.salao.data.MesaSalao
import com.example.appkiora.salao.data.TextosSalao
import com.example.appkiora.salao.data.UsuarioEquipe

/** A acomodação e a liberação são decisões do garçom; chamar um grupo não ocupa a mesa. */
class MesasActivity : SalaoActivity() {
    override val titulo = "Mesas e atendimento"
    override fun permitido(u: UsuarioEquipe) = TextosSalao.podeOperar(u)

    private var grupos: List<GrupoSalao> = emptyList()
    private var garcons: List<GarcomOpcao> = emptyList()

    override suspend fun carregar() {
        val mesas = repository.mesas()
        grupos = repository.grupos()
        garcons = if (usuario.gestor) repository.garcons() else emptyList()
        conteudo.removeAllViews()
        val resumo = ui.card(conteudo)
        ui.titulo(resumo, "O salão agora")
        val livres = mesas.count { it.habilitada && it.situacao == "Livre" }
        val minhas = mesas.count { it.garcomId == usuario.id && it.atendimentoId != null }
        ui.texto(resumo, "$livres mesa(s) livre(s) · $minhas sob sua responsabilidade")
        ui.texto(resumo, "A comanda permanece aberta durante a visita. Fechar a conta e liberar a mesa são etapas separadas.", 14f, R.color.kiora_text_secondary)
        if (mesas.isEmpty()) ui.texto(conteudo, "Nenhuma mesa foi cadastrada. Peça ao gerente para configurar o salão.")
        mesas.sortedWith(compareBy<MesaSalao> { it.garcomId != usuario.id }.thenBy { it.id }).forEach(::mostrarMesa)
    }

    private fun mostrarMesa(mesa: MesaSalao) {
        val card = ui.card(conteudo)
        ui.titulo(card, mesa.nome)
        ui.texto(card, "${mesa.situacao} · até ${mesa.capacidade} pessoa(s)", 16f,
            if (mesa.situacao == "Livre") R.color.kiora_success else R.color.kiora_gold)
        if (mesa.atendimentoId != null) {
            ui.texto(card, "${mesa.pessoas ?: 0} pessoa(s) · responsável: ${mesa.garcom ?: "A confirmar"}")
            ui.texto(card, "Aberta em ${ui.data(mesa.abertoEmUtc)}", 14f, R.color.kiora_text_secondary)
            if (usuario.gestor || mesa.garcomId == usuario.id) {
                ui.botao(card, if (mesa.situacao == "Aguardando limpeza") "Conferir e liberar mesa" else "Abrir comanda", true) {
                    ComandaActivity.abrir(this, mesa.atendimentoId)
                }
            } else {
                ui.texto(card, "A comanda é operada pelo garçom responsável ou pela gerência.", 14f, R.color.kiora_text_secondary)
            }
        } else if (mesa.habilitada && mesa.situacao in listOf("Livre", "Aguardando garçom")) {
            val chamado = grupos.firstOrNull { it.mesaId == mesa.id && it.situacao == "É a sua vez" }
            if (chamado != null) ui.texto(card, "Grupo chamado: ${chamado.nome} · ${chamado.pessoas} pessoa(s)")
            ui.botao(card, "Acomodar e abrir comanda", true) { acomodar(mesa) }
        }
    }

    private fun acomodar(mesa: MesaSalao) {
        val candidatos = grupos.filter {
            it.chegadaUtc != null && it.pessoas <= mesa.capacidade &&
                (it.situacao == "Aguardando na fila" || it.situacao == "É a sua vez" && it.mesaId == mesa.id)
        }
        val somenteChamado = mesa.situacao == "Aguardando garçom"
        val opcoes = if (somenteChamado) candidatos.filter { it.mesaId == mesa.id && it.situacao == "É a sua vez" } else candidatos
        if (somenteChamado && opcoes.isEmpty()) {
            mensagem("O grupo chamado não está mais disponível. Atualize o salão antes de acomodar.")
            atualizar()
            return
        }
        val form = ui.coluna()
        ui.texto(form, "${mesa.nome} · até ${mesa.capacidade} pessoa(s)")
        ui.texto(form, "A portaria registra a chegada. Você confirma a acomodação ao levar o grupo até a mesa.", 14f, R.color.kiora_text_secondary)
        val semReserva = !somenteChamado
        val nomes = (if (semReserva) listOf("Atendimento sem reserva") else emptyList()) +
            opcoes.map { "${it.nome} · ${it.pessoas} pessoa(s) · ${it.situacao}" }
        val seletor = ui.opcoes(form, "Grupo que será acomodado", nomes)
        val nome = ui.campo(form, "Nome do grupo sem reserva", "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS, 100)
        val pessoas = ui.campo(form, "Quantidade de pessoas", "2", InputType.TYPE_CLASS_NUMBER, 2)
        fun selecionado(): GrupoSalao? = opcoes.getOrNull(seletor.selectedItemPosition - if (semReserva) 1 else 0)
        fun ajustarCampos() {
            val manual = semReserva && seletor.selectedItemPosition == 0
            nome.isEnabled = manual
            pessoas.isEnabled = manual
            selecionado()?.let { nome.setText(it.nome); pessoas.setText(it.pessoas.toString()) }
            if (manual) { nome.setText(""); pessoas.setText("2") }
        }
        seletor.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = ajustarCampos()
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        ajustarCampos()
        val responsavel = if (usuario.gestor) ui.opcoes(form, "Garçom responsável",
            garcons.map { it.nome }).also { spinner ->
            val indice = garcons.indexOfFirst { it.id == usuario.id }
            if (indice >= 0) spinner.setSelection(indice)
        } else null
        formulario("Acomodar na ${mesa.nome}", form, "Confirmar acomodação") { _ ->
            val reserva = selecionado()
            val quantidade = reserva?.pessoas ?: pessoas.text.toString().toIntOrNull()
            if (quantidade == null || quantidade !in 1..mesa.capacidade) {
                pessoas.error = "Informe entre 1 e ${mesa.capacidade} pessoas."
                return@formulario
            }
            val garcomId = if (usuario.gestor) garcons.getOrNull(responsavel?.selectedItemPosition ?: -1)?.id else usuario.id
            if (garcomId == null) { mensagem("Selecione um garçom ativo para esta mesa."); return@formulario }
            enviar("Acomodar grupo", "api/salao/acomodar", mapOf(
                "mesaId" to mesa.id, "versao" to mesa.versao,
                "reservaCodigo" to reserva?.codigo, "nomeGrupo" to nome.text.toString().trim(),
                "pessoas" to quantidade, "garcomId" to garcomId
            )) { resposta ->
                resposta.get("id")?.takeUnless { it.isJsonNull }?.asString?.let {
                    ComandaActivity.abrir(this, it)
                }
            }
        }
    }
}
