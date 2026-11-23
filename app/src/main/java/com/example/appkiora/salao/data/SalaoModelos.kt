package com.example.appkiora.salao.data

import java.math.BigDecimal

// Contratos exclusivos do restaurante físico. Não reutilizam pedido, frete ou pagamento online.
data class UsuarioEquipe(val id: Int, val nome: String, val cargo: String, val gestor: Boolean)
data class SessaoEquipe(val csrfToken: String?, val usuario: UsuarioEquipe?, val fuso: String?)
data class MesaSalao(val id: Int, val nome: String, val capacidade: Int, val habilitada: Boolean,
    val situacao: String, val versao: String, val atendimentoId: String?, val garcom: String?,
    val garcomId: Int?, val pessoas: Int?, val abertoEmUtc: String?)
data class GrupoSalao(val codigo: String, val nome: String, val pessoas: Int, val tipo: String,
    val situacao: String, val mesaId: Int?, val horarioUtc: String?, val chegadaUtc: String?, val versao: String)
data class GarcomOpcao(val id: Int, val nome: String, val cargo: Int)
data class ItemComanda(val id: String, val produtoId: Int, val nome: String, val quantidade: Int,
    val precoUnitario: BigDecimal, val observacao: String?, val composicao: String?, val imagemUrl: String?,
    val situacao: Int, val enviadoEmUtc: String, val versao: String, val motivoCancelamento: String?)
data class HistoricoSalao(val dataUtc: String, val responsavel: String, val descricao: String)
data class RecebimentoPresencial(val meio: Int, val valor: BigDecimal, val referencia: String?)
data class ComandaDetalhes(val id: String, val mesaId: Int, val mesa: String, val nomeGrupo: String,
    val pessoas: Int, val garcomId: Int, val garcom: String, val situacao: Int, val abertoEmUtc: String,
    val fechadoEmUtc: String?, val versao: String, val subtotal: BigDecimal, val desconto: BigDecimal,
    val total: BigDecimal, val motivoDesconto: String?, val itens: List<ItemComanda>,
    val historico: List<HistoricoSalao>, val pagamentos: List<RecebimentoPresencial>)
data class AvisoEquipe(val id: String, val titulo: String, val mensagem: String, val criadaEmUtc: String,
    val naoLida: Boolean, val temDestino: Boolean, val atendimentoId: String?, val pedidoId: Int?, val reservaCodigo: String?)
data class AvisosEquipe(val itens: List<AvisoEquipe>, val pagina: Int, val totalPaginas: Int, val naoLidas: Int)
data class ItemCozinha(val origem: String, val itemSalaoId: String?, val itemDeliveryId: Int?,
    val atendimentoId: String?, val pedidoId: Int?, val destino: String, val nome: String,
    val quantidade: Int, val observacao: String?, val composicao: String?, val situacao: Int,
    val enviadoEmUtc: String, val versao: String)

object TextosSalao {
    fun preparo(situacao: Int) = listOf("Na fila da cozinha", "Em preparo", "Pronto para retirar", "Entregue à mesa", "Cancelado")
        .getOrElse(situacao) { "Atualize a comanda" }
    fun atendimento(situacao: Int) = listOf("Conta aberta", "Aguardando limpeza", "Encerrada", "Cancelada")
        .getOrElse(situacao) { "Atualize a mesa" }
    val pagamentos = listOf("Dinheiro", "Cartão de crédito", "Cartão de débito", "Pix", "Outro")
    fun podeOperar(usuario: UsuarioEquipe) = usuario.gestor || usuario.cargo == "Garcom"
}
