package com.example.appkiora.salao.ui

import android.app.DatePickerDialog
import android.os.Bundle
import android.text.InputType
import com.example.appkiora.R
import com.example.appkiora.salao.data.GrupoSalao
import com.example.appkiora.salao.data.MesaSalao
import com.example.appkiora.salao.data.UsuarioEquipe
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Recepção do restaurante físico: registrar chegada e organizar a espera não ativa uma mesa. */
class PortariaActivity : SalaoActivity() {
    override val titulo = "Recepção e fila"
    private val fuso = TimeZone.getTimeZone("America/Sao_Paulo")
    private val local = Locale("pt", "BR")
    private var diaConsulta: String? = null
    private var mesas: List<MesaSalao> = emptyList()
    private var grupos: List<GrupoSalao> = emptyList()

    override fun permitido(u: UsuarioEquipe) = u.gestor || u.cargo == "Portaria"

    override fun onCreate(savedInstanceState: Bundle?) {
        diaConsulta = savedInstanceState?.getString("diaPortaria")
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("diaPortaria", diaConsulta)
        super.onSaveInstanceState(outState)
    }

    override suspend fun carregar() {
        val dia = diaConsulta ?: hoje().also { diaConsulta = it }
        val atuais = repository.mesas()
        val consulta = repository.grupos(dia)
        mesas = atuais
        grupos = consulta
        desenhar(dia)
    }

    override fun comandoConcluido(caminho: String) {
        if (caminho == "api/salao/fila") diaConsulta = hoje()
    }

    private fun desenhar(dia: String) {
        conteudo.removeAllViews()
        ui.titulo(conteudo, "Acolha cada chegada")
        ui.texto(conteudo, "Veja as mesas, registre quem chegou e organize a espera. O garçom acomoda o grupo e abre a comanda.", cor = R.color.kiora_text_secondary)
        indicadores()
        ui.botao(conteudo, "Incluir grupo na fila de hoje", destaque = true) { novaFila() }

        val consulta = ui.card(conteudo)
        ui.titulo(consulta, "Reservas de ${exibirDia(dia)}")
        ui.texto(consulta, "A lista mostra reservas e grupos ainda em atendimento pela recepção.", 14f, R.color.kiora_text_secondary)
        ui.botao(consulta, "Escolher outra data") { escolherData() }
        if (dia != hoje()) ui.botao(consulta, "Voltar para hoje") { diaConsulta = hoje(); atualizar() }
        ui.botao(consulta, "Atualizar mesas e reservas") { atualizar() }

        val chamados = grupos.filter { it.situacao == "É a sua vez" }
        val espera = grupos.filter { it.situacao == "Aguardando na fila" }
        val chegadas = grupos.filter { it.situacao == "Aguardando chegada" }
        secaoGrupos("Chamados — aguardando o garçom", chamados, "Nenhum grupo chamado nesta data.", dia)
        secaoGrupos("Na fila de espera", espera, "Nenhum grupo aguardando mesa nesta data.", dia)
        secaoGrupos("Ainda não chegaram", chegadas, "Nenhuma reserva aguardando chegada nesta data.", dia)

        ui.titulo(conteudo, "Mesas agora")
        ui.texto(conteudo, "A situação das mesas é atual, mesmo ao consultar reservas de outro dia.", 14f, R.color.kiora_text_secondary)
        if (mesas.isEmpty()) ui.texto(conteudo, "Nenhuma mesa cadastrada. Peça à gerência para configurar o salão.")
        mesas.forEach { mesa -> mesa(mesa, dia) }
    }

    private fun indicadores() {
        val resumo = ui.card(conteudo)
        ui.titulo(resumo, "Visão do salão")
        val livres = mesas.count { it.situacao == "Livre" && it.habilitada }
        val ocupadas = mesas.count { it.situacao == "Ocupada" }
        val limpeza = mesas.count { it.situacao == "Aguardando limpeza" }
        val chamadas = mesas.count { it.situacao == "Aguardando garçom" }
        ui.texto(resumo, "$livres ${if (livres == 1) "mesa livre" else "mesas livres"}", 18f, R.color.kiora_success)
        ui.texto(resumo, "$ocupadas ${if (ocupadas == 1) "mesa ocupada" else "mesas ocupadas"}", 18f, R.color.kiora_gold)
        ui.texto(resumo, "$limpeza ${if (limpeza == 1) "mesa em limpeza" else "mesas em limpeza"}", 18f, R.color.kiora_text_secondary)
        if (chamadas > 0) ui.texto(resumo, "$chamadas ${if (chamadas == 1) "mesa aguardando" else "mesas aguardando"} acomodação pelo garçom", 16f, R.color.kiora_gold)
    }

    private fun secaoGrupos(titulo: String, lista: List<GrupoSalao>, vazio: String, dia: String) {
        ui.titulo(conteudo, "$titulo · ${lista.size}")
        if (lista.isEmpty()) ui.texto(conteudo, vazio, 14f, R.color.kiora_text_secondary)
        lista.forEach { grupo ->
            val card = ui.card(conteudo)
            ui.texto(card, grupo.nome, 20f)
            ui.texto(card, "${grupo.pessoas} pessoa(s) · ${if (grupo.tipo == "Fila") "Fila presencial" else "Reserva"}", 14f, R.color.kiora_text_secondary)
            ui.texto(card, grupo.situacao, 16f, if (grupo.situacao == "É a sua vez") R.color.kiora_success else R.color.kiora_gold)
            grupo.horarioUtc?.let { ui.texto(card, "Horário reservado: ${ui.data(it)}", 14f, R.color.kiora_text_secondary) }
            grupo.chegadaUtc?.let { ui.texto(card, "Chegada: ${ui.data(it)}", 14f, R.color.kiora_text_secondary) }
            grupo.mesaId?.let { id ->
                val nome = mesas.firstOrNull { it.id == id }?.nome ?: "Mesa #$id"
                ui.texto(card, "$nome · aguardando acomodação pelo garçom", 14f, R.color.kiora_success)
            }
            if (grupo.situacao == "Aguardando chegada") {
                if (dia == hoje()) {
                    ui.botao(card, "Registrar chegada", destaque = true) {
                        confirmar(
                            "Registrar chegada?",
                            "Confirme que ${grupo.nome} e o grupo de ${grupo.pessoas} pessoa(s) já estão na recepção. Eles entrarão na fila para acomodação.",
                            "api/salao/chegada", mapOf("codigo" to grupo.codigo, "versao" to grupo.versao)
                        )
                    }
                } else ui.texto(card, "A chegada é registrada no dia da visita.", 14f, R.color.kiora_text_secondary)
            }
            if (usuario.gestor) ui.botao(card, "Cancelar reserva ou espera") { cancelar(grupo) }
        }
    }

    private fun mesa(mesa: MesaSalao, dia: String) {
        val card = ui.card(conteudo)
        ui.texto(card, mesa.nome, 20f)
        ui.texto(card, "Até ${mesa.capacidade} pessoa(s)", 14f, R.color.kiora_text_secondary)
        ui.texto(card, mesa.situacao, 16f, when (mesa.situacao) {
            "Livre" -> R.color.kiora_success
            "Indisponível" -> R.color.kiora_text_secondary
            else -> R.color.kiora_gold
        })
        mesa.garcom?.let { ui.texto(card, "Responsável: $it", 14f, R.color.kiora_text_secondary) }
        mesa.pessoas?.let { ui.texto(card, "$it pessoa(s) na mesa", 14f, R.color.kiora_text_secondary) }
        if (mesa.situacao == "Livre" && mesa.habilitada && dia == hoje()) {
            val compativel = grupos.any { it.situacao == "Aguardando na fila" && it.chegadaUtc != null && it.pessoas <= mesa.capacidade }
            if (compativel) ui.botao(card, "Chamar próximo grupo", destaque = true) {
                confirmar(
                    "Chamar para ${mesa.nome}?",
                    "O sistema chamará o grupo que chegou primeiro e cabe nesta mesa, para até ${mesa.capacidade} pessoa(s). Depois, o garçom confirma a acomodação e ativa a mesa.",
                    "api/salao/fila/chamar", mapOf("mesaId" to mesa.id, "versao" to mesa.versao)
                )
            } else ui.texto(card, "Nenhum grupo desta fila cabe na mesa neste momento.", 14f, R.color.kiora_text_secondary)
        }
        if (mesa.situacao == "Aguardando limpeza") ui.texto(card, "A equipe do salão libera a mesa após a limpeza.", 14f, R.color.kiora_text_secondary)
    }

    private fun novaFila() {
        val corpo = ui.coluna()
        ui.texto(corpo, "Registre o grupo que já está presente na recepção. Esta inclusão é para hoje.", 14f, R.color.kiora_text_secondary)
        val nome = ui.campo(corpo, "Nome do grupo", maximo = 100)
        val pessoas = ui.campo(corpo, "Quantidade de pessoas", "2", InputType.TYPE_CLASS_NUMBER, 2)
        val telefone = ui.campo(corpo, "Telefone com DDD — opcional", tipo = InputType.TYPE_CLASS_PHONE, maximo = 25)
        formulario("Incluir na fila presencial", corpo, "Incluir grupo") {
            val nomeValor = nome.text.toString().trim()
            val quantidade = pessoas.text.toString().toIntOrNull()
            val telefoneValor = telefone.text.toString().trim()
            val digitos = telefoneValor.filter(Char::isDigit)
            when {
                nomeValor.length < 2 -> { nome.error = "Informe um nome com pelo menos 2 caracteres."; nome.requestFocus() }
                quantidade == null || quantidade !in 1..30 -> { pessoas.error = "Informe de 1 a 30 pessoas."; pessoas.requestFocus() }
                telefoneValor.isNotEmpty() && digitos.length !in listOf(10, 11) -> { telefone.error = "Confira o telefone com DDD ou deixe em branco."; telefone.requestFocus() }
                else -> enviar("Incluir grupo na fila", "api/salao/fila", mapOf("nome" to nomeValor, "pessoas" to quantidade, "telefone" to telefoneValor.ifBlank { null }))
            }
        }
    }

    private fun cancelar(grupo: GrupoSalao) {
        val corpo = ui.coluna()
        ui.texto(corpo, "${grupo.nome} · ${grupo.pessoas} pessoa(s). O cancelamento ficará no histórico.")
        val motivo = ui.campo(corpo, "Motivo do cancelamento", maximo = 400)
        formulario("Cancelar reserva ou espera", corpo, "Confirmar cancelamento") {
            val texto = motivo.text.toString().trim()
            if (texto.isBlank()) { motivo.error = "Informe o motivo."; motivo.requestFocus() }
            else enviar("Cancelar reserva", "api/salao/reservas/cancelar", mapOf("codigo" to grupo.codigo, "versao" to grupo.versao, "motivo" to texto))
        }
    }

    private fun escolherData() {
        val calendario = Calendar.getInstance(fuso)
        formatoIso().parse(diaConsulta ?: hoje())?.let { calendario.time = it }
        val seletor = DatePickerDialog(this, { _, ano, mes, dia ->
            diaConsulta = "%04d-%02d-%02d".format(Locale.ROOT, ano, mes + 1, dia)
        }, calendario.get(Calendar.YEAR), calendario.get(Calendar.MONTH), calendario.get(Calendar.DAY_OF_MONTH))
        seletor.datePicker.minDate = Calendar.getInstance(fuso).apply {
            clear(); set(2020, Calendar.JANUARY, 1, 0, 0, 0)
        }.timeInMillis
        acompanharDialogo(seletor)
        seletor.show()
    }

    private fun formatoIso() = SimpleDateFormat("yyyy-MM-dd", local).apply { timeZone = fuso; isLenient = false }
    private fun hoje() = formatoIso().format(Calendar.getInstance(fuso).time)
    private fun exibirDia(iso: String): String = formatoIso().parse(iso)?.let {
        SimpleDateFormat("dd/MM/yyyy", local).apply { timeZone = fuso }.format(it)
    } ?: iso
}
