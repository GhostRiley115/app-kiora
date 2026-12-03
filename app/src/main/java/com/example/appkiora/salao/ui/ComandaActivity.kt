package com.example.appkiora.salao.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.method.DigitsKeyListener
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.activity.addCallback
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.appkiora.Produto
import com.example.appkiora.R
import com.example.appkiora.cardapio.OrganizacaoCardapio
import com.example.appkiora.salao.data.ComandaDetalhes
import com.example.appkiora.salao.data.GarcomOpcao
import com.example.appkiora.salao.data.ItemComanda
import com.example.appkiora.salao.data.TextosSalao
import com.example.appkiora.salao.data.UsuarioEquipe
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.math.BigDecimal
import java.math.RoundingMode

/** Comanda presencial: pedidos em rodadas e registro de pagamentos recebidos fora do Kiora. */
class ComandaActivity : SalaoActivity() {
    companion object {
        const val EXTRA_ATENDIMENTO = "atendimentoId"
        fun abrir(context: Context, atendimentoId: String) {
            val intent = Intent(context, ComandaActivity::class.java).putExtra(EXTRA_ATENDIMENTO, atendimentoId)
            if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    override val titulo = "Comanda da mesa"
    override fun permitido(u: UsuarioEquipe) = TextosSalao.podeOperar(u)
    private var atendimentoId = ""
    private var produtos: List<Produto> = emptyList()
    private var garcons: List<GarcomOpcao> = emptyList()
    private val rascunho = mutableListOf<ItemRascunho>()
    private var rodadaEmConfirmacao = false
    private val gson = Gson()
    private var buscaProdutos = ""
    private var categoriaProdutos: String? = null

    private data class ItemRascunho(
        val produtoId: Int, val nome: String, val quantidade: Int,
        val observacao: String?, val precoExibido: BigDecimal
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        atendimentoId = intent.getStringExtra(EXTRA_ATENDIMENTO).orEmpty()
        buscaProdutos = savedInstanceState?.getString("busca_produtos").orEmpty()
        categoriaProdutos = savedInstanceState?.getString("categoria_produtos")
        savedInstanceState?.getString("rascunho_rodada")?.let { json ->
            runCatching {
                gson.fromJson<List<ItemRascunho>>(json, object : TypeToken<List<ItemRascunho>>() {}.type)
            }.getOrNull()?.let { rascunho.addAll(it) }
        }
        rodadaEmConfirmacao = savedInstanceState?.getBoolean("rodada_em_confirmacao") ?: false
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this) {
            if (rascunho.isNotEmpty() && !rodadaEmConfirmacao) {
                val dialog = AlertDialog.Builder(this@ComandaActivity)
                    .setTitle("Sair sem enviar a rodada?")
                    .setMessage("Os itens em montagem ainda não foram enviados à cozinha. Sair descarta somente este rascunho.")
                    .setNegativeButton("Continuar na comanda", null)
                    .setPositiveButton("Descartar rascunho e sair") { _, _ -> finish() }.create()
                acompanharDialogo(dialog)
                dialog.show()
            } else finish()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("rascunho_rodada", gson.toJson(rascunho))
        outState.putBoolean("rodada_em_confirmacao", rodadaEmConfirmacao)
        outState.putString("busca_produtos", buscaProdutos)
        outState.putString("categoria_produtos", categoriaProdutos)
        super.onSaveInstanceState(outState)
    }

    // Também é chamado quando o mesmo envio pendente termina após uma rotação da tela.
    override fun comandoConcluido(caminho: String) {
        if (caminho == "api/salao/rodadas" && rodadaEmConfirmacao) {
            rascunho.clear()
            rodadaEmConfirmacao = false
        }
    }

    override fun comandoRecusado(caminho: String) {
        if (caminho == "api/salao/rodadas") rodadaEmConfirmacao = false
    }

    override suspend fun carregar() {
        require(atendimentoId.isNotBlank()) { "A comanda não foi identificada. Volte ao salão e selecione uma mesa." }
        val comanda = repository.comanda(atendimentoId)
        if (!usuario.gestor && comanda.garcomId != usuario.id) {
            throw IllegalAccessException("Esta comanda pertence a outro garçom. Peça ajuda à gerência.")
        }
        produtos = repository.cardapio()
        garcons = if (usuario.gestor) repository.garcons() else emptyList()
        mostrar(comanda)
    }

    private fun mostrar(comanda: ComandaDetalhes) {
        conteudo.removeAllViews()
        val resumo = ui.card(conteudo)
        ui.titulo(resumo, comanda.mesa)
        ui.texto(resumo, TextosSalao.atendimento(comanda.situacao), 16f, R.color.kiora_gold)
        ui.texto(resumo, "${comanda.nomeGrupo} · ${comanda.pessoas} pessoa(s)")
        ui.texto(resumo, "Garçom: ${comanda.garcom}\nAberta em ${ui.data(comanda.abertoEmUtc)}", 14f, R.color.kiora_text_secondary)
        ui.texto(resumo, "Produtos: ${ui.dinheiro(comanda.subtotal)}\nDescontos: ${ui.dinheiro(comanda.desconto)}")
        ui.titulo(resumo, "Total · ${ui.dinheiro(comanda.total)}")
        comanda.motivoDesconto?.takeIf { it.isNotBlank() }?.let {
            ui.texto(resumo, "Motivo do desconto: $it", 14f, R.color.kiora_text_secondary)
        }
        if (comanda.situacao == 0) mostrarRascunho(comanda)
        if (comanda.itens.isEmpty()) ui.texto(conteudo, "A comanda está aberta e ainda não possui itens enviados à cozinha.")
        comanda.itens.forEach { mostrarItem(comanda, it) }
        mostrarOperacoes(comanda)
        if (comanda.pagamentos.isNotEmpty()) {
            val pagos = ui.card(conteudo)
            ui.titulo(pagos, "Recebimentos registrados")
            ui.texto(pagos, "Registro do pagamento externo. O aplicativo não processou estas cobranças.", 14f, R.color.kiora_text_secondary)
            comanda.pagamentos.forEach {
                ui.texto(pagos, "${TextosSalao.pagamentos.getOrElse(it.meio) { "Outro" }} · ${ui.dinheiro(it.valor)}")
                it.referencia?.takeIf(String::isNotBlank)?.let { ref -> ui.texto(pagos, "Referência: $ref", 14f, R.color.kiora_text_secondary) }
            }
        }
        if (comanda.historico.isNotEmpty()) {
            val historico = ui.card(conteudo)
            ui.titulo(historico, "Histórico da comanda")
            comanda.historico.forEach {
                ui.texto(historico, "${ui.data(it.dataUtc)} · ${it.responsavel}", 13f, R.color.kiora_gold)
                ui.texto(historico, it.descricao, 14f)
            }
        }
    }

    private fun mostrarRascunho(comanda: ComandaDetalhes) {
        val card = ui.card(conteudo)
        ui.titulo(card, "Nova rodada")
        ui.texto(card, "Monte os itens com suas observações. A cozinha só recebe a rodada após sua confirmação.", 14f, R.color.kiora_text_secondary)
        if (rodadaEmConfirmacao) {
            ui.texto(card, "Envio em conferência. Confira os itens lançados nesta comanda antes de montar outra rodada.", 16f, R.color.kiora_gold)
            if (repository.pendente() == null) {
                ui.botao(card, "Concluí a conferência da rodada") {
                    val form = ui.coluna()
                    ui.texto(form, "Confira os itens já lançados abaixo. Esta confirmação encerra somente o rascunho em revisão e não envia os itens novamente.")
                    formulario("Conferir rodada", form, "Encerrar revisão") { dialog ->
                        rascunho.clear(); rodadaEmConfirmacao = false; dialog.dismiss(); mostrar(comanda)
                    }
                }
            }
            return
        }
        rascunho.forEachIndexed { index, item ->
            ui.texto(card, "${item.quantidade} × ${item.nome}")
            item.observacao?.takeIf(String::isNotBlank)?.let { ui.texto(card, "Preparo: $it", 14f, R.color.kiora_text_secondary) }
            ui.botao(card, "Editar ou remover este item") { editarRascunho(comanda, index) }
        }
        ui.botao(card, if (rascunho.isEmpty()) "Escolher itens no cardápio" else "Adicionar outro item") { adicionarAoRascunho(comanda) }
        if (rascunho.isNotEmpty()) {
            val estimativa = rascunho.fold(BigDecimal.ZERO) { total, item -> total + item.precoExibido * item.quantidade.toBigDecimal() }
            ui.texto(card, "Estimativa da rodada: ${ui.dinheiro(estimativa)}", 16f, R.color.kiora_gold)
            ui.texto(card, "O servidor confere preços e disponibilidade ao confirmar.", 13f, R.color.kiora_text_secondary)
            ui.botao(card, "Revisar e enviar à cozinha", true) { revisarRodada(comanda) }
        }
    }

    private fun mostrarItem(comanda: ComandaDetalhes, item: ItemComanda) {
        val card = ui.card(conteudo)
        imagem(card, item.imagemUrl)
        ui.titulo(card, "${item.quantidade} × ${item.nome}")
        ui.texto(card, TextosSalao.preparo(item.situacao), 16f,
            if (item.situacao == 2) R.color.kiora_success else R.color.kiora_gold)
        ui.texto(card, "${ui.dinheiro(item.precoUnitario)} por unidade · ${ui.dinheiro(item.precoUnitario * item.quantidade.toBigDecimal())}")
        item.observacao?.takeIf(String::isNotBlank)?.let { ui.texto(card, "Observações de preparo: $it") }
        item.composicao?.takeIf(String::isNotBlank)?.let { ui.texto(card, "Composição: $it", 14f, R.color.kiora_text_secondary) }
        item.motivoCancelamento?.takeIf(String::isNotBlank)?.let { ui.texto(card, "Cancelamento: $it", 14f, R.color.kiora_text_secondary) }
        if (comanda.situacao == 0 && !rodadaEmConfirmacao) {
            if (item.situacao == 2) ui.botao(card, "Confirmar entrega à mesa", true) {
                confirmar("Entregar item", "Confirma que ${item.quantidade} × ${item.nome} foi entregue na ${comanda.mesa}?",
                    "api/salao/itens/entregar", comando(comanda) + ("itemId" to item.id))
            }
            if (item.situacao != 4 && (item.situacao == 0 || usuario.gestor)) {
                ui.botao(card, "Corrigir ou cancelar item") { corrigir(comanda, item) }
            } else if (item.situacao in 1..3 && !usuario.gestor) {
                ui.texto(card, "Uma correção após o início do preparo precisa ser autorizada pela gerência.", 13f, R.color.kiora_text_secondary)
            }
        }
    }

    private fun mostrarOperacoes(comanda: ComandaDetalhes) {
        val card = ui.card(conteudo)
        when (comanda.situacao) {
            0 -> {
                ui.titulo(card, "Encerramento da visita")
                val pendentes = comanda.itens.any { it.situacao in 0..2 }
                if (pendentes) ui.texto(card, "Antes de fechar, entregue ou corrija todos os itens pendentes.", 14f, R.color.kiora_text_secondary)
                if (rascunho.isNotEmpty()) ui.texto(card, "Existe uma rodada em montagem. Envie ou remova os itens do rascunho antes de fechar.", 14f, R.color.kiora_text_secondary)
                if (!pendentes && rascunho.isEmpty() && !rodadaEmConfirmacao) {
                    ui.botao(card, "Fechar conta e registrar recebimento", true) { fechar(comanda) }
                }
                if (usuario.gestor && !rodadaEmConfirmacao) {
                    ui.botao(card, "Conceder ou ajustar desconto") { descontar(comanda) }
                    ui.botao(card, "Trocar garçom responsável") { transferir(comanda) }
                }
            }
            1 -> {
                ui.titulo(card, "Aguardando limpeza")
                ui.texto(card, "A conta foi fechada. A mesa só fica disponível para outro grupo depois de conferida e limpa.")
                ui.botao(card, "Confirmar limpeza e liberar mesa", true) {
                    confirmar("Liberar ${comanda.mesa}", "A mesa já foi limpa e está pronta para receber outro grupo?",
                        "api/salao/comandas/liberar", comando(comanda))
                }
            }
            else -> ui.texto(card, "Atendimento encerrado. Os itens, recebimentos e alterações permanecem no histórico.")
        }
    }

    private fun comando(comanda: ComandaDetalhes): Map<String, Any> = mapOf("atendimentoId" to comanda.id, "versao" to comanda.versao)

    private fun imagem(parent: LinearLayout, url: String?): ImageView {
        val imagem = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (150 * resources.displayMetrics.density).toInt())
            scaleType = ImageView.ScaleType.CENTER_CROP
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            load(url) { placeholder(R.drawable.kiora_product_placeholder); error(R.drawable.kiora_product_placeholder) }
        }
        parent.addView(imagem)
        return imagem
    }

    private fun adicionarAoRascunho(comanda: ComandaDetalhes) {
        if (rodadaEmConfirmacao) return
        if (rascunho.size >= 30) { mensagem("Uma rodada permite até 30 itens. Envie ou revise esta rodada primeiro."); return }
        val categorias = OrganizacaoCardapio.categorias(produtos.filter { it.disponivel })
        val disponiveis = produtos.filter { it.disponivel }.sortedWith(
            compareBy<Produto> { categorias.indexOf(OrganizacaoCardapio.categoria(it)) }
                .thenBy { OrganizacaoCardapio.normalizar(it.nome) }
                .thenBy { it.id }
        )
        if (disponiveis.isEmpty()) { mensagem("Nenhum produto disponível. Atualize o cardápio antes de lançar itens."); return }
        if (categoriaProdutos !in categorias) categoriaProdutos = null
        val conteudo = ui.coluna().apply {
            setPadding(ui.dp(16), ui.dp(8), ui.dp(16), 0)
        }
        val busca = ui.campo(conteudo, "Buscar produto pelo nome ou categoria", buscaProdutos, InputType.TYPE_CLASS_TEXT, 100)
        busca.isSingleLine = true
        busca.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        val seletorCategoria = ui.opcoes(conteudo, "Categoria", listOf("Todas as categorias") + categorias)
        seletorCategoria.setSelection(categorias.indexOf(categoriaProdutos) + 1)
        val resultado = ui.texto(conteudo, "", 14f, R.color.kiora_text_secondary).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val lista = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@ComandaActivity)
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = ui.dp(10) }
            clipToPadding = false
            setPadding(0, 0, 0, ui.dp(8))
        }
        conteudo.addView(lista)
        val dialog = AlertDialog.Builder(this)
            .setTitle("Escolher produto")
            .setView(conteudo)
            .setNegativeButton("Voltar à comanda", null).create()
        var abrindoProduto = false
        val adapter = ProdutosRodadaAdapter { produto ->
            if (!abrindoProduto && !rodadaEmConfirmacao) {
                abrindoProduto = true
                (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)?.hideSoftInputFromWindow(busca.windowToken, 0)
                substituirDialogo(dialog) { configurarProdutoRascunho(comanda, produto) }
            }
        }
        lista.adapter = adapter
        fun filtrarProdutos() {
            buscaProdutos = busca.text.toString()
            categoriaProdutos = categorias.getOrNull(seletorCategoria.selectedItemPosition - 1)
            val termo = OrganizacaoCardapio.normalizar(buscaProdutos)
            val filtrados = disponiveis.filter { produto ->
                (categoriaProdutos == null || OrganizacaoCardapio.categoria(produto) == categoriaProdutos) &&
                    (OrganizacaoCardapio.normalizar(produto.nome).contains(termo) ||
                        OrganizacaoCardapio.normalizar(OrganizacaoCardapio.categoria(produto)).contains(termo))
            }
            resultado.text = if (filtrados.isEmpty()) "Nenhum produto encontrado. Ajuste a busca ou a categoria."
                else "${filtrados.size} " + if (filtrados.size == 1) "produto · toque para escolher" else "produtos · toque para escolher"
            adapter.submitList(filtrados) { lista.scrollToPosition(0) }
        }
        seletorCategoria.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = filtrarProdutos()
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        busca.addTextChangedListener(observarTexto { filtrarProdutos() })
        busca.setOnEditorActionListener { _, acao, _ ->
            if (acao == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)?.hideSoftInputFromWindow(busca.windowToken, 0)
                busca.clearFocus()
                true
            } else false
        }
        lista.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)?.hideSoftInputFromWindow(busca.windowToken, 0)
                    busca.clearFocus()
                }
            }
        })
        acompanharDialogo(dialog)
        dialog.setOnShowListener {
            val largura = minOf(resources.displayMetrics.widthPixels, ui.dp(640))
            val altura = (resources.displayMetrics.heightPixels * 0.90f).toInt()
            dialog.window?.setLayout(largura, altura)
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        }
        filtrarProdutos()
        dialog.show()
    }

    private fun configurarProdutoRascunho(comanda: ComandaDetalhes, produto: Produto) {
        if (rodadaEmConfirmacao || rascunho.size >= 30) return
        val form = ui.coluna()
        ui.titulo(form, produto.nome)
        imagem(form, produto.imagemUrl)
        ui.texto(form, "${OrganizacaoCardapio.categoria(produto)}\n${produto.descricao}\n${ui.dinheiro(BigDecimal.valueOf(produto.preco))} por unidade", 14f, R.color.kiora_text_secondary)
        val quantidade = ui.campo(form, "Quantidade · 1 a 30", "1", InputType.TYPE_CLASS_NUMBER, 2)
        val observacao = ui.campo(form, "Observações de preparo · opcional", "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE, 500)
        observacao.hint = "Ex.: sem cebola, pouco molho"
        formulario("Adicionar à rodada", form, "Adicionar ao rascunho") { dialog ->
            val qtd = quantidade.text.toString().toIntOrNull()
            if (qtd == null || qtd !in 1..30) { quantidade.error = "Informe entre 1 e 30 unidades."; return@formulario }
            if (rodadaEmConfirmacao || rascunho.size >= 30) return@formulario
            rascunho.add(ItemRascunho(produto.id, produto.nome, qtd,
                observacao.text.toString().trim().takeIf(String::isNotBlank), BigDecimal.valueOf(produto.preco)))
            dialog.dismiss()
            mostrar(comanda)
        }
    }

    private fun editarRascunho(comanda: ComandaDetalhes, indice: Int) {
        val item = rascunho.getOrNull(indice) ?: return
        val form = ui.coluna()
        ui.titulo(form, item.nome)
        val quantidade = ui.campo(form, "Quantidade · 0 remove do rascunho", item.quantidade.toString(), InputType.TYPE_CLASS_NUMBER, 2)
        val observacao = ui.campo(form, "Observações de preparo · opcional", item.observacao.orEmpty(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE, 500)
        formulario("Revisar item da rodada", form, "Salvar rascunho") { dialog ->
            val qtd = quantidade.text.toString().toIntOrNull()
            if (qtd == null || qtd !in 0..30) { quantidade.error = "Informe entre 0 e 30 unidades."; return@formulario }
            if (qtd == 0) rascunho.removeAt(indice)
            else rascunho[indice] = item.copy(quantidade = qtd, observacao = observacao.text.toString().trim().takeIf(String::isNotBlank))
            dialog.dismiss(); mostrar(comanda)
        }
    }

    private fun revisarRodada(comanda: ComandaDetalhes) {
        val form = ui.coluna()
        ui.texto(form, "Destino: ${comanda.mesa}\nConfira os itens e observações antes de enviar.")
        rascunho.forEach {
            ui.texto(form, "${it.quantidade} × ${it.nome}")
            it.observacao?.takeIf(String::isNotBlank)?.let { obs -> ui.texto(form, "Preparo: $obs", 14f, R.color.kiora_text_secondary) }
        }
        ui.texto(form, "Depois de iniciado o preparo, somente a gerência pode autorizar correções.", 14f, R.color.kiora_gold)
        formulario("Enviar rodada à cozinha", form, "Confirmar envio") { _ ->
            if (rodadaEmConfirmacao || rascunho.isEmpty()) return@formulario
            if (repository.pendente() != null) {
                mensagem("Resolva o envio pendente antes de confirmar uma nova rodada.")
                return@formulario
            }
            val itens = rascunho.map { mapOf("produtoId" to it.produtoId, "quantidade" to it.quantidade, "observacao" to it.observacao) }
            rodadaEmConfirmacao = true
            enviar("Enviar rodada à cozinha", "api/salao/rodadas", comando(comanda) + ("itens" to itens))
        }
    }

    private fun corrigir(comanda: ComandaDetalhes, item: ItemComanda) {
        val form = ui.coluna()
        ui.texto(form, "${item.quantidade} × ${item.nome}\n${TextosSalao.preparo(item.situacao)}")
        if (item.situacao != 0) ui.texto(form, "Esta intervenção da gerência fica registrada e avisa a cozinha.", 14f, R.color.kiora_gold)
        val alternativas = produtos.filter { it.disponivel && it.id != item.produtoId }.sortedBy { it.nome }
        val produto = ui.opcoes(form, "Produto", listOf("Manter ${item.nome}") + alternativas.map { it.nome })
        val quantidade = ui.campo(form, "Quantidade · 0 cancela o item", item.quantidade.toString(), InputType.TYPE_CLASS_NUMBER, 2)
        val observacao = ui.campo(form, "Observações de preparo · opcional", item.observacao.orEmpty(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE, 500)
        val motivo = ui.campo(form, "Motivo da correção · obrigatório", "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE, 400)
        ui.texto(form, "O histórico do lançamento original é preservado. O servidor recalcula a conta após a correção.", 14f, R.color.kiora_text_secondary)
        formulario("Corrigir item", form, "Confirmar correção") { _ ->
            val qtd = quantidade.text.toString().toIntOrNull()
            if (qtd == null || qtd !in 0..30) { quantidade.error = "Informe entre 0 e 30 unidades."; return@formulario }
            if (motivo.text.toString().trim().isEmpty()) { motivo.error = "Informe o motivo."; return@formulario }
            val novo = alternativas.getOrNull(produto.selectedItemPosition - 1)?.id
            enviar("Corrigir item da comanda", "api/salao/itens/corrigir", comando(comanda) + mapOf(
                "itemId" to item.id, "produtoId" to novo, "quantidade" to qtd,
                "observacao" to observacao.text.toString().trim(), "motivo" to motivo.text.toString().trim()
            ))
        }
    }

    private fun descontar(comanda: ComandaDetalhes) {
        val form = ui.coluna()
        ui.texto(form, "Produtos: ${ui.dinheiro(comanda.subtotal)}\nDesconto atual: ${ui.dinheiro(comanda.desconto)}")
        val tipo = ui.opcoes(form, "Tipo de desconto", listOf("Valor em reais", "Porcentagem"))
        val valor = ui.campo(form, "Desconto a aplicar · 0 remove", "", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL, 11)
        valor.keyListener = DigitsKeyListener.getInstance("0123456789.,")
        val motivo = ui.campo(form, "Motivo · obrigatório", "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE, 400)
        ui.texto(form, "Até 100% permite uma cortesia. O motivo e o responsável ficam no histórico.", 14f, R.color.kiora_text_secondary)
        formulario("Desconto da comanda", form, "Confirmar desconto") { _ ->
            val desconto = lerDinheiro(valor.text.toString())
            if (desconto == null || desconto < BigDecimal.ZERO || tipo.selectedItemPosition == 1 && desconto > BigDecimal(100) ||
                tipo.selectedItemPosition == 0 && desconto > comanda.subtotal) {
                valor.error = "Informe um desconto válido, sem ultrapassar o valor da conta ou 100%."; return@formulario
            }
            if (motivo.text.toString().trim().isEmpty()) { motivo.error = "Informe o motivo."; return@formulario }
            enviar("Ajustar desconto", "api/salao/comandas/desconto", comando(comanda) + mapOf(
                "tipo" to tipo.selectedItemPosition, "valor" to desconto, "motivo" to motivo.text.toString().trim()))
        }
    }

    private fun transferir(comanda: ComandaDetalhes) {
        val destinos = garcons.filter { it.id != comanda.garcomId }
        if (destinos.isEmpty()) { mensagem("Não há outro garçom ativo para receber esta mesa."); return }
        val form = ui.coluna()
        ui.texto(form, "Responsável atual: ${comanda.garcom}")
        val garcom = ui.opcoes(form, "Novo responsável", destinos.map { it.nome })
        formulario("Trocar garçom", form, "Confirmar transferência") { _ ->
            val destino = destinos.getOrNull(garcom.selectedItemPosition) ?: return@formulario
            enviar("Transferir responsabilidade da mesa", "api/salao/comandas/transferir",
                comando(comanda) + ("garcomId" to destino.id))
        }
    }

    private data class PagamentoCampo(
        val card: LinearLayout, val meio: android.widget.Spinner, val valor: EditText, val referencia: EditText
    )

    private fun fechar(comanda: ComandaDetalhes) {
        if (comanda.itens.any { it.situacao in 0..2 } || rascunho.isNotEmpty() || rodadaEmConfirmacao) {
            mensagem("Conclua a entrega dos itens e a rodada em montagem antes de fechar a conta.")
            return
        }
        val form = ui.coluna()
        ui.titulo(form, "Total a conferir · ${ui.dinheiro(comanda.total)}")
        ui.texto(form, "Receba primeiro pela maquininha, Pix, dinheiro ou outro sistema do restaurante. Esta tela apenas registra o que já foi recebido.")
        ui.texto(form, "A mesa continuará aguardando limpeza após o fechamento.", 14f, R.color.kiora_text_secondary)
        val areaPagamentos = ui.coluna().also(form::addView)
        val campos = mutableListOf<PagamentoCampo>()
        val resumo = ui.texto(form, "", 16f, R.color.kiora_gold)
        fun atualizarSoma() {
            val soma = campos.fold(BigDecimal.ZERO) { soma, campo -> soma + (lerDinheiro(campo.valor.text.toString()) ?: BigDecimal.ZERO) }
            val restante = comanda.total - soma
            resumo.text = when {
                restante.compareTo(BigDecimal.ZERO) == 0 -> "Total registrado: ${ui.dinheiro(soma)} · valor conferido"
                restante > BigDecimal.ZERO -> "Total registrado: ${ui.dinheiro(soma)} · falta ${ui.dinheiro(restante)}"
                else -> "Total registrado: ${ui.dinheiro(soma)} · excede ${ui.dinheiro(restante.abs())}"
            }
        }
        fun adicionarPagamento(valorInicial: String = "") {
            if (campos.size >= 20) { mensagem("O fechamento permite até 20 registros de pagamento."); return }
            val card = ui.card(areaPagamentos)
            val meio = ui.opcoes(card, "Forma de pagamento", TextosSalao.pagamentos)
            val valor = ui.campo(card, "Valor recebido (R$)", valorInicial, InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL, 11)
            valor.keyListener = DigitsKeyListener.getInstance("0123456789.,")
            val referencia = ui.campo(card, "Referência do recebimento · opcional", "", InputType.TYPE_CLASS_TEXT, 100)
            val campo = PagamentoCampo(card, meio, valor, referencia)
            campos.add(campo)
            valor.addTextChangedListener(observarTexto { atualizarSoma() })
            ui.botao(card, "Remover este recebimento") {
                campos.remove(campo); areaPagamentos.removeView(card); atualizarSoma()
            }
            atualizarSoma()
        }
        if (comanda.total > BigDecimal.ZERO) {
            adicionarPagamento(comanda.total.toPlainString().replace('.', ','))
            ui.botao(form, "Adicionar outra forma de pagamento") { adicionarPagamento() }
        } else {
            ui.texto(form, "Esta conta possui total zero. Nenhum recebimento será registrado.", 16f, R.color.kiora_gold)
        }
        val conferido = CheckBox(this).apply {
            text = "Conferi o recebimento externo e os valores desta conta."
            textSize = 16f
            minHeight = ui.dp(48)
            setPadding(ui.dp(4), ui.dp(12), ui.dp(4), ui.dp(12))
        }
        form.addView(conferido)
        atualizarSoma()
        formulario("Fechar conta da ${comanda.mesa}", form, "Confirmar fechamento") { _ ->
            if (!conferido.isChecked) { mensagem("Confirme que os recebimentos externos foram conferidos."); return@formulario }
            val pagamentos = mutableListOf<Map<String, Any>>()
            campos.forEach { campo ->
                val valor = lerDinheiro(campo.valor.text.toString())
                if (valor == null || valor <= BigDecimal.ZERO) {
                    campo.valor.error = "Informe um valor positivo com até duas casas decimais."
                    return@formulario
                }
                pagamentos.add(mapOf("meio" to campo.meio.selectedItemPosition, "valor" to valor,
                    "referencia" to campo.referencia.text.toString().trim()))
            }
            val soma = pagamentos.fold(BigDecimal.ZERO) { total, item -> total + (item.getValue("valor") as BigDecimal) }
            if (soma.compareTo(comanda.total) != 0 || comanda.total > BigDecimal.ZERO && pagamentos.isEmpty()) {
                mensagem("A soma dos recebimentos precisa corresponder exatamente a ${ui.dinheiro(comanda.total)}.")
                return@formulario
            }
            enviar("Fechar conta e registrar recebimento", "api/salao/comandas/fechar", comando(comanda) + mapOf(
                "pagamentoExternoConferido" to true, "pagamentos" to pagamentos
            ))
        }
    }

    /** Apenas vírgula ou ponto decimal: sem milhar e com no máximo duas casas. */
    private fun lerDinheiro(texto: String): BigDecimal? {
        val limpo = texto.trim()
        if (!Regex("^[0-9]{1,8}([.,][0-9]{1,2})?$").matches(limpo)) return null
        return runCatching { BigDecimal(limpo.replace(',', '.')).setScale(2, RoundingMode.UNNECESSARY) }.getOrNull()
    }

    private fun observarTexto(acao: () -> Unit) = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = acao()
        override fun afterTextChanged(s: Editable?) = Unit
    }
}
