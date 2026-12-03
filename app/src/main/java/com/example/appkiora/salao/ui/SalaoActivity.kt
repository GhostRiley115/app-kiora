package com.example.appkiora.salao.ui

import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.appkiora.*
import com.example.appkiora.salao.data.*
import com.example.appkiora.sessao.SessaoApp
import com.google.gson.JsonObject
import kotlinx.coroutines.*

/** Atualizações só em primeiro plano; formulários e envios não são substituídos pelo polling. */
abstract class SalaoActivity : AppCompatActivity() {
    protected val repository by lazy { SalaoRepository(applicationContext) }
    protected lateinit var usuario: UsuarioEquipe
    protected lateinit var ui: SalaoUi
    protected lateinit var conteudo: LinearLayout
    protected abstract val titulo: String
    protected abstract suspend fun carregar()
    protected abstract fun permitido(u: UsuarioEquipe): Boolean
    protected open fun comandoConcluido(caminho: String) {}
    protected open fun comandoRecusado(caminho: String) {}
    private lateinit var estado: TextView
    private lateinit var pendencia: LinearLayout
    private lateinit var avisosCabecalho: LinearLayout
    private lateinit var atualizarBotao: View
    private var poll: Job? = null
    private var atualizando = false
    private var enviando = false
    private var dialogAtivo: Dialog? = null
    private var ultimaContaId = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        KioraUi.barras(this); RetrofitClient.inicializar(applicationContext)
        ui = SalaoUi(this)
        val scroll = ScrollView(this).apply { isFillViewport = true; setBackgroundColor(ContextCompat.getColor(context, R.color.kiora_background)) }
        val corpo = ui.coluna().apply { setPadding(ui.dp(22), ui.dp(12), ui.dp(22), ui.dp(28)) }
        scroll.addView(corpo); setContentView(scroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(barras.left, barras.top, barras.right, barras.bottom); insets
        }
        ui.botao(corpo, "‹ Voltar") { onBackPressedDispatcher.onBackPressed() }
        ui.titulo(corpo, titulo)
        ui.texto(corpo, "RESTAURANTE FÍSICO", 12f, R.color.kiora_gold)
        estado = ui.texto(corpo, "Conferindo seu acesso…", 14f, R.color.kiora_text_secondary).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        atualizarBotao = ui.botao(corpo, "Atualizar agora") { atualizar() }
        avisosCabecalho = ui.coluna(); corpo.addView(avisosCabecalho)
        pendencia = ui.coluna(); corpo.addView(pendencia)
        conteudo = ui.coluna(); corpo.addView(conteudo)
        KioraUi.entrada(corpo)
    }
    override fun onStart() {
        super.onStart()
        poll = lifecycleScope.launch {
            while (isActive) { if (dialogAtivo == null && !enviando) atualizarInterno(); delay(20_000) }
        }
    }
    override fun onStop() { poll?.cancel(); poll = null; super.onStop() }
    protected fun atualizar() { lifecycleScope.launch { atualizarInterno() } }
    private suspend fun atualizarInterno() {
        if (atualizando || enviando || dialogAtivo != null) return
        atualizando = true; atualizarBotao.isEnabled = false
        try {
            val tokenAntes = TokenManager(applicationContext).obterToken()
            val conta = repository.sessao().usuario ?: throw FalhaSalao(401, "Entre com sua conta de funcionário.")
            if (TokenManager(applicationContext).obterToken() != tokenAntes) throw CancellationException("A conta deste aparelho mudou.")
            if (ultimaContaId != 0 && ultimaContaId != conta.id) {
                SessaoApp.abrir(this, SessaoApp.conta(this), limparPilha = true); return
            }
            usuario = conta; ultimaContaId = conta.id; repository.identificar(conta.id)
            if (!permitido(conta)) {
                conteudo.removeAllViews(); ui.texto(conteudo, "Seu cargo não permite abrir esta tela.")
                ui.botao(conteudo, "Ir para minha área") { startActivity(android.content.Intent(this, EquipeActivity::class.java)); finish() }
                estado.text = "Acesso restrito · ${conta.nome}"; return
            }
            carregar()
            atualizarAvisos()
            estado.text = "${conta.nome} · atualizado agora · atualização a cada 20 s"
            estado.setTextColor(ContextCompat.getColor(this, R.color.kiora_text_secondary))
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { tratar(e) }
        finally { atualizando = false; atualizarBotao.isEnabled = !enviando; mostrarPendencia() }
    }
    private suspend fun atualizarAvisos() {
        if (this is AvisosActivity || this is EquipeActivity) return
        val avisos = try { repository.avisos().itens.filter { it.pedidoId == null && it.naoLida } }
        catch (e: CancellationException) { throw e }
        catch (e: FalhaSalao) { if (e.codigo == 401) throw e else emptyList() }
        catch (_: Exception) { emptyList() }
        avisosCabecalho.removeAllViews()
        ui.botao(avisosCabecalho, if (avisos.isEmpty()) "Avisos do salão" else "Avisos do salão · novidades") {
            startActivity(android.content.Intent(this, AvisosActivity::class.java))
        }
        avisos.firstOrNull { it.atendimentoId != null }?.takeIf { usuario.gestor || usuario.cargo == "Garcom" }?.let { aviso ->
            val card = ui.card(avisosCabecalho)
            ui.texto(card, aviso.titulo, 18f, R.color.kiora_success)
            ui.texto(card, aviso.mensagem, 14f)
            ui.botao(card, "Conferir comanda do aviso", true) { ComandaActivity.abrir(this, requireNotNull(aviso.atendimentoId)) }
        }
    }
    protected fun mensagem(text: String) { MensagemHelper.erro(this, text) }
    protected fun acompanharDialogo(dialog: Dialog) {
        dialogAtivo = dialog
        dialog.setOnDismissListener {
            if (dialogAtivo === dialog) dialogAtivo = null
            atualizar()
        }
    }
    /** Troca as etapas de um formulário sem iniciar uma atualização entre os dois diálogos. */
    protected fun substituirDialogo(anterior: Dialog, abrirProximo: () -> Unit) {
        if (dialogAtivo !== anterior) return
        anterior.setOnDismissListener(null)
        dialogAtivo = null
        anterior.dismiss()
        try { if (!isFinishing && !isDestroyed) abrirProximo() }
        finally { if (dialogAtivo == null) atualizar() }
    }
    protected fun formulario(titulo: String, conteudo: View, rotulo: String, confirmar: (AlertDialog) -> Unit): AlertDialog {
        val scroll = ScrollView(this).apply { addView(conteudo); setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8)) }
        val dialog = AlertDialog.Builder(this).setTitle(titulo).setView(scroll)
            .setNegativeButton("Voltar", null).setPositiveButton(rotulo, null).create()
        acompanharDialogo(dialog)
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (!enviando) try { confirmar(dialog) } catch (e: IllegalArgumentException) { mensagem(e.message ?: "Confira os dados.") }
            }
            dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        dialog.show()
        return dialog
    }
    protected fun confirmar(titulo: String, mensagem: String, caminho: String, comando: Any, sucesso: (JsonObject) -> Unit = {}) {
        val corpo = ui.coluna(); ui.texto(corpo, mensagem)
        formulario(titulo, corpo, "Confirmar") { enviar(titulo, caminho, comando, sucesso) }
    }
    protected fun enviar(titulo: String, caminho: String, comando: Any, sucesso: (JsonObject) -> Unit = {}) {
        if (enviando || !::usuario.isInitialized) return
        enviarInterno(caminho, { repository.enviar(titulo, caminho, comando) }, sucesso)
    }
    private fun enviarInterno(caminho: String, acao: suspend () -> JsonObject, sucesso: (JsonObject) -> Unit = {}) {
        if (enviando) return
        enviando = true; atualizarBotao.isEnabled = false; botoesDialogo(false)
        lifecycleScope.launch {
            try {
                val resultado = acao()
                comandoConcluido(caminho); dialogAtivo?.dismiss()
                MensagemHelper.sucesso(this@SalaoActivity, "Alteração confirmada pelo restaurante.")
                sucesso(resultado)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (repository.pendente() == null) {
                    comandoRecusado(caminho)
                    if (e is FalhaSalao) dialogAtivo?.dismiss()
                }
                tratar(e)
            } finally {
                enviando = false; atualizarBotao.isEnabled = true; botoesDialogo(true); mostrarPendencia()
                atualizar()
            }
        }
    }
    private fun botoesDialogo(habilitado: Boolean) {
        (dialogAtivo as? AlertDialog)?.let { d ->
            d.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = habilitado
            d.getButton(AlertDialog.BUTTON_NEGATIVE)?.isEnabled = habilitado
            d.setCancelable(habilitado)
        }
    }
    private fun tratar(e: Exception) {
        if (e is FalhaSalao && e.codigo == 401 || SessaoApp.expirou(e)) {
            SessaoApp.exigirLogin(this); return
        }
        if (e is FalhaSalao && e.codigo in listOf(403, 404)) {
            conteudo.removeAllViews()
            ui.texto(conteudo, "Este conteúdo não está mais disponível para seu acesso. Volte à sua área de trabalho.")
        }
        estado.text = e.message ?: "Não foi possível atualizar. Tente novamente."
        estado.setTextColor(ContextCompat.getColor(this, R.color.kiora_error))
        // Mantém o último conteúdo visível somente para consulta. Novos comandos serão validados pela API.
    }
    private fun mostrarPendencia() {
        if (!::pendencia.isInitialized) return
        pendencia.removeAllViews()
        repository.pendente()?.let { p ->
            val card = ui.card(pendencia)
            ui.titulo(card, "Envio sem confirmação")
            ui.texto(card, p.titulo + ". Confira o resultado antes de continuar.")
            ui.texto(card, "Repetir usa a mesma solicitação e evita criar o lançamento duas vezes.", 14f, R.color.kiora_text_secondary)
            ui.botao(card, "Repetir envio", true) { enviarInterno(p.caminho, { repository.repetir() }) }
        }
    }
}
