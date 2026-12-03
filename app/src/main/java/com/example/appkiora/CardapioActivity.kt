
package com.example.appkiora

import android.os.Bundle
import com.example.appkiora.cardapio.OrganizacaoCardapio
import com.example.appkiora.cardapio.SecaoCardapio
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.core.widget.doAfterTextChanged
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import coil.load
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class CardapioActivity : AppCompatActivity() {

    private val cardapioRepository = CardapioRepository()
    private var buscaJob: Job? = null
    private var categoriasJob: Job? = null
    private var categoriasProntas = false
    private var filtrosAplicados = FiltrosCardapio()
    private var dialogoFiltros: AlertDialog? = null

    // Controla as consultas de produtos.
    private var carregamentoProdutosJob: Job? = null

    // Controla a consulta dos detalhes de um produto.
    private var detalheProdutoJob: Job? = null

    private lateinit var containerColecoes: LinearLayout
    private lateinit var containerCategorias: LinearLayout
    private lateinit var containerProdutos: LinearLayout

    private lateinit var txtTituloResultados: TextView
    private lateinit var txtPeriodoMaisPedidos: TextView
    private lateinit var txtMensagem: TextView

    private lateinit var edtBusca: EditText
    private lateinit var edtPrecoMinimo: EditText
    private lateinit var edtPrecoMaximo: EditText

    private lateinit var spnOrdenacao: Spinner
    private lateinit var chkSomenteDisponiveis: CheckBox
    private lateinit var chkSomentePromocoes: CheckBox

    private var categoriaSelecionadaId: Int? = null
    private var colecaoSelecionada: String? = null

    private val selecoesVisuais =
        mutableListOf<Pair<AppCompatButton, () -> Boolean>>()

    private val formatoMoeda = NumberFormat.getCurrencyInstance(
        Locale("pt", "BR")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        KioraUi.barras(this)
        setContentView(R.layout.activity_cardapio)

        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.main)
        ) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )

            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }

        categoriaSelecionadaId = savedInstanceState?.getInt("categoriaSelecionada", -1)?.takeIf { it > 0 }
        colecaoSelecionada = savedInstanceState?.getString("colecaoSelecionada")
        inicializarComponentes()
        edtBusca.setText(savedInstanceState?.getString("busca").orEmpty())
        filtrosAplicados = FiltrosCardapio(
            precoMinimo = savedInstanceState?.getString("precoMinimo"),
            precoMaximo = savedInstanceState?.getString("precoMaximo"),
            ordenacao = savedInstanceState?.getString("ordenacao") ?: "padrao",
            somenteDisponiveis = savedInstanceState?.getBoolean("disponiveis") ?: false,
            somentePromocoes = savedInstanceState?.getBoolean("promocoes") ?: false
        )
        findViewById<android.widget.ImageButton>(
            R.id.btnVoltarCardapio
        ).setOnClickListener { finish() }
        configurarOrdenacao()
        configurarFiltros()
        carregarCategorias()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("categoriaSelecionada", categoriaSelecionadaId ?: -1)
        outState.putString("colecaoSelecionada", colecaoSelecionada)
        outState.putString("busca", edtBusca.text.toString())
        outState.putString("precoMinimo", filtrosAplicados.precoMinimo)
        outState.putString("precoMaximo", filtrosAplicados.precoMaximo)
        outState.putString("ordenacao", filtrosAplicados.ordenacao)
        outState.putBoolean("disponiveis", filtrosAplicados.somenteDisponiveis)
        outState.putBoolean("promocoes", filtrosAplicados.somentePromocoes)
        super.onSaveInstanceState(outState)
    }

    // Localiza os componentes do layout.
    private fun inicializarComponentes() {

        containerColecoes =
            findViewById(R.id.containerColecoesCardapio)

        containerCategorias =
            findViewById(R.id.containerCategoriasCardapio)

        containerProdutos =
            findViewById(R.id.containerProdutosCardapio)

        txtTituloResultados =
            findViewById(R.id.txtTituloResultadosCardapio)

        txtPeriodoMaisPedidos =
            findViewById(R.id.txtPeriodoMaisPedidos)

        txtMensagem =
            findViewById(R.id.txtMensagemCardapio)

        edtBusca =
            findViewById(R.id.edtBuscaCardapio)

        edtPrecoMinimo =
            findViewById(R.id.edtPrecoMinimo)

        edtPrecoMaximo =
            findViewById(R.id.edtPrecoMaximo)

        spnOrdenacao =
            findViewById(R.id.spnOrdenacaoCardapio)

        chkSomenteDisponiveis =
            findViewById(R.id.chkSomenteDisponiveis)

        chkSomentePromocoes =
            findViewById(R.id.chkSomentePromocoes)
    }

    // Configura as opções de ordenação.
    private fun configurarOrdenacao() {

        val opcoes = listOf(
            "Padrão",
            "Menor preço",
            "Maior preço",
            "Nome: A-Z",
            "Nome: Z-A"
        )

        val adapter = ArrayAdapter(
            this,
            R.layout.kiora_catalogo_spinner_item,
            opcoes
        )

        adapter.setDropDownViewResource(
            R.layout.kiora_catalogo_spinner_dropdown
        )

        spnOrdenacao.adapter = adapter
    }

    // Configura o botão de aplicação dos filtros.
    private fun configurarFiltros() {
        val expandir = findViewById<AppCompatButton>(R.id.btnExpandirFiltrosCardapio)
        ViewCompat.setStateDescription(expandir, "Recolhido")
        expandir.setOnClickListener { abrirFiltros() }
        findViewById<AppCompatButton>(R.id.btnTentarCardapio)
            .setOnClickListener { carregarCategorias() }
        edtBusca.doAfterTextChanged {
            buscaJob?.cancel()
            carregamentoProdutosJob?.cancel()
            if (categoriasProntas) {
                buscaJob = lifecycleScope.launch {
                    delay(300)
                    buscaJob = null
                    carregarProdutos()
                }
            }
        }
        edtBusca.setOnEditorActionListener { _, acao, _ ->
            if (acao == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                esconderTeclado()
                carregarProdutos()
                true
            } else false
        }
        atualizarEstadoFiltros()
    }

    private fun esconderTeclado() {
        (getSystemService(INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)
            ?.hideSoftInputFromWindow(edtBusca.windowToken, 0)
        currentFocus?.clearFocus()
    }

    private fun atualizarEstadoFiltros() {
        val aplicado = filtrosAplicados
        val quantidade = listOf(!aplicado.precoMinimo.isNullOrBlank(), !aplicado.precoMaximo.isNullOrBlank(),
            aplicado.ordenacao != "padrao", aplicado.somenteDisponiveis, aplicado.somentePromocoes).count { it }
        findViewById<AppCompatButton>(R.id.btnExpandirFiltrosCardapio).apply {
            isSelected = quantidade > 0
            contentDescription = if (quantidade == 0) "Filtros e ordenação" else "Filtros e ordenação, $quantidade aplicados"
            ViewCompat.setStateDescription(this, if (quantidade == 0) "Sem filtros adicionais" else "$quantidade filtros aplicados")
        }
    }

    private fun abrirFiltros() {
        if (dialogoFiltros?.isShowing == true) return
        esconderTeclado()
        val painel = findViewById<LinearLayout>(R.id.layoutFiltrosAvancadosCardapio)
        val pai = painel.parent as ViewGroup
        val indice = pai.indexOfChild(painel)
        val parametros = painel.layoutParams
        val aplicado = filtrosAplicados
        edtPrecoMinimo.setText(aplicado.precoMinimo.orEmpty())
        edtPrecoMaximo.setText(aplicado.precoMaximo.orEmpty())
        spnOrdenacao.setSelection(listOf("padrao", "menor-preco", "maior-preco", "nome-az", "nome-za").indexOf(aplicado.ordenacao).coerceAtLeast(0))
        chkSomenteDisponiveis.isChecked = aplicado.somenteDisponiveis
        chkSomentePromocoes.isChecked = aplicado.somentePromocoes
        pai.removeView(painel)
        painel.visibility = View.VISIBLE
        val scroll = android.widget.ScrollView(this).apply {
            setPadding(20.dp(), 8.dp(), 20.dp(), 8.dp())
            addView(painel, ViewGroup.LayoutParams(-1, -2))
        }
        val dialog = AlertDialog.Builder(this).setTitle("Filtrar e ordenar")
            .setView(scroll).setNegativeButton("Voltar", null)
            .setNeutralButton("Limpar filtros", null).create()
        dialogoFiltros = dialog
        dialog.setOnDismissListener {
            scroll.removeView(painel)
            painel.visibility = View.GONE
            pai.addView(painel, indice, parametros)
            dialogoFiltros = null
            atualizarEstadoFiltros()
        }
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                edtPrecoMinimo.setText(""); edtPrecoMaximo.setText("")
                spnOrdenacao.setSelection(0)
                chkSomenteDisponiveis.isChecked = false; chkSomentePromocoes.isChecked = false
            }
            dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        painel.findViewById<AppCompatButton>(R.id.btnAplicarFiltros).setOnClickListener {
            filtrosAplicados = FiltrosCardapio(
                precoMinimo = edtPrecoMinimo.text.toString().trim().ifEmpty { null },
                precoMaximo = edtPrecoMaximo.text.toString().trim().ifEmpty { null },
                ordenacao = listOf("padrao", "menor-preco", "maior-preco", "nome-az", "nome-za")[spnOrdenacao.selectedItemPosition.coerceAtLeast(0)],
                somenteDisponiveis = chkSomenteDisponiveis.isChecked,
                somentePromocoes = chkSomentePromocoes.isChecked
            )
            dialog.dismiss()
            carregarProdutos()
        }
        dialog.show()
    }

    // Consulta as categorias e prepara os botões.
    private fun carregarCategorias() {
        categoriasJob?.cancel()
        buscaJob?.cancel()
        carregamentoProdutosJob?.cancel()
        categoriasProntas = false
        mostrarCarregamento()

        categoriasJob = lifecycleScope.launch {

            try {

                val categorias =
                    cardapioRepository.listarCategorias()

                criarBotoesColecoes()
                criarBotoesCategorias(categorias)
                categoriasProntas = true

                carregarProdutos()

            } catch (erro: CancellationException) {
                throw erro

            } catch (erro: Exception) {

                exibirMensagem(
                    erro.message
                        ?: "Não foi possível carregar as categorias. Verifique sua conexão e tente novamente."
                )
            }
        }
    }

    // Cria os botões das coleções disponíveis.
    private fun criarBotoesColecoes() {

        containerColecoes.removeAllViews()
        selecoesVisuais.clear()

        adicionarBotao(
            containerColecoes,
            "Mais pedidos",
            { colecaoSelecionada == "mais-pedidos" }
        ) {
            categoriaSelecionadaId = null
            colecaoSelecionada = "mais-pedidos"
            carregarProdutos()
        }

        adicionarBotao(
            containerColecoes,
            "Promoções",
            { colecaoSelecionada == "promocoes" }
        ) {
            categoriaSelecionadaId = null
            colecaoSelecionada = "promocoes"
            carregarProdutos()
        }
    }

    // Cria os botões conforme as categorias retornadas pela API.
    private fun criarBotoesCategorias(
        categorias: List<Categoria>
    ) {

        containerCategorias.removeAllViews()

        adicionarBotao(
            containerCategorias,
            "Todos",
            { categoriaSelecionadaId == null && colecaoSelecionada == null }
        ) {
            categoriaSelecionadaId = null
            colecaoSelecionada = null
            carregarProdutos()
        }

        adicionarBotao(
            containerCategorias,
            "Combos",
            { colecaoSelecionada == "combos" }
        ) {
            categoriaSelecionadaId = null
            colecaoSelecionada = "combos"
            carregarProdutos()
        }

        categorias.filterNot { OrganizacaoCardapio.nomeCategoria(it.nome) == "Combos" }
            .sortedWith(compareBy<Categoria> { OrganizacaoCardapio.ordem(it.nome) }
                .thenBy { OrganizacaoCardapio.normalizar(it.nome) })
            .forEach { categoria ->

            adicionarBotao(
                containerCategorias,
                OrganizacaoCardapio.nomeCategoria(categoria.nome),
                { categoriaSelecionadaId == categoria.id && colecaoSelecionada == null }
            ) {
                colecaoSelecionada = null
                categoriaSelecionadaId = categoria.id
                carregarProdutos()
            }
        }
    }

    // Cria um botão utilizando o padrão visual do Kiora.
    private fun adicionarBotao(
        container: LinearLayout,
        texto: String,
        selecionado: () -> Boolean,
        acao: () -> Unit
    ) {

        val botao = AppCompatButton(this).apply {

            text = texto
            textSize = 14f

            setTextColor(android.content.res.ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
                intArrayOf(
                    ContextCompat.getColor(context, R.color.kiora_on_gold),
                    ContextCompat.getColor(context, R.color.kiora_text)
                )
            ))
            setBackgroundResource(R.drawable.kiora_catalogo_chip)

            backgroundTintList = null
            isAllCaps = false
            minHeight = 48.dp()
            minimumHeight = 48.dp()
            minWidth = 0
            minimumWidth = 0
            setPadding(18.dp(), 10.dp(), 18.dp(), 10.dp())
            typeface = android.graphics.Typeface.create(
                "sans-serif-medium", android.graphics.Typeface.NORMAL
            )

            setOnClickListener {
                acao()
            }
        }

        val parametros = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {

            marginEnd = 8.dp()
        }

        selecoesVisuais.add(botao to selecionado)
        container.addView(botao, parametros)
    }

    private fun atualizarSelecaoVisual() {
        selecoesVisuais.forEach { (botao, selecionado) ->
            botao.isSelected = selecionado()
            ViewCompat.setStateDescription(
                botao, if (botao.isSelected) "Selecionado" else "Não selecionado"
            )
        }
    }

    private fun mostrarCarregamento() {
        findViewById<TextView>(R.id.txtQuantidadeResultadosCardapio).text = ""
        findViewById<ProgressBar>(R.id.progressoCardapio).visibility = View.VISIBLE
        findViewById<AppCompatButton>(R.id.btnTentarCardapio).visibility = View.GONE
        txtMensagem.text = "Preparando o cardápio…"
        txtMensagem.visibility = View.VISIBLE
    }

    // Consulta os produtos aplicando os filtros selecionados.
    private fun carregarProdutos() {
        if (!categoriasProntas) return
        buscaJob?.cancel(); buscaJob = null
        carregamentoProdutosJob?.cancel()
        atualizarSelecaoVisual()
        mostrarCarregamento()

        containerProdutos.removeAllViews()
        containerProdutos.visibility = View.VISIBLE

        txtPeriodoMaisPedidos.visibility = View.GONE

        val busca = edtBusca.text.toString()
            .trim()
            .ifEmpty { null }

        val aplicado = filtrosAplicados
        val precoMinimo = aplicado.precoMinimo
        val precoMaximo = aplicado.precoMaximo
        val ordenacao = aplicado.ordenacao
        val categoriaId = categoriaSelecionadaId
        val colecao = colecaoSelecionada
        val somenteDisponiveis = aplicado.somenteDisponiveis
        val somentePromocoes = aplicado.somentePromocoes
        findViewById<android.widget.ScrollView>(R.id.scrollProdutosCardapio).scrollTo(0, 0)

        carregamentoProdutosJob = lifecycleScope.launch {

            try {

                val resposta = cardapioRepository.listarProdutos(
                    categoriaId = categoriaId,
                    colecao = colecao,
                    busca = busca,
                    precoMinimo = precoMinimo,
                    precoMaximo = precoMaximo,
                    ordenacao = ordenacao,
                    somenteDisponiveis = somenteDisponiveis,
                    somentePromocoes = somentePromocoes
                )

                txtTituloResultados.text = if (categoriaId == null && colecao == null) "Cardápio completo" else resposta.titulo

                if (!resposta.periodoMaisPedidos.isNullOrBlank()) {

                    txtPeriodoMaisPedidos.text =
                        resposta.periodoMaisPedidos

                    txtPeriodoMaisPedidos.visibility =
                        View.VISIBLE
                }

                if (resposta.errosFiltros.isNotEmpty()) {

                    exibirMensagem(
                        resposta.errosFiltros.joinToString("\n")
                    )

                    return@launch
                }

                val produtosExibidos = if (categoriaId != null) resposta.produtos.filterNot { it.ehCombo } else resposta.produtos
                findViewById<TextView>(R.id.txtQuantidadeResultadosCardapio).text =
                    "${produtosExibidos.size} " + if (produtosExibidos.size == 1) "produto encontrado" else "produtos encontrados"

                if (produtosExibidos.isEmpty()) {

                    exibirMensagem(
                        "Nenhum produto encontrado com os filtros selecionados."
                    )

                    return@launch
                }

                exibirProdutos(produtosExibidos, categoriaId == null && colecao == null && ordenacao == "padrao")

            } catch (erro: CancellationException) {
                throw erro

            } catch (erro: Exception) {

                exibirMensagem(
                    erro.message
                        ?: "Não foi possível carregar os produtos. Verifique sua conexão e tente novamente."
                )
            }
        }
    }

    // Exibe os produtos retornados pela API.
    private fun exibirProdutos(produtos: List<Produto>, separarCategorias: Boolean) {

        findViewById<ProgressBar>(R.id.progressoCardapio).visibility = View.GONE
        findViewById<AppCompatButton>(R.id.btnTentarCardapio).visibility = View.GONE
        txtMensagem.visibility = View.GONE
        containerProdutos.removeAllViews()

        val secoes = if (separarCategorias) OrganizacaoCardapio.secoes(produtos) else listOf(SecaoCardapio("", produtos))
        secoes.forEach { secao ->
            if (separarCategorias) {
                val cabecalho = layoutInflater.inflate(R.layout.item_secao_cardapio, containerProdutos, false)
                cabecalho.findViewById<TextView>(R.id.txtTituloSecaoCardapio).text = secao.titulo
                cabecalho.findViewById<TextView>(R.id.txtQuantidadeSecaoCardapio).text =
                    "${secao.produtos.size} " + if (secao.produtos.size == 1) "opção" else "opções"
                containerProdutos.addView(cabecalho)
            }
            secao.produtos.forEach { produto ->

                val itemProduto = layoutInflater.inflate(
                    R.layout.item_produto_cardapio,
                    containerProdutos,
                    false
                )

                val imgProduto = itemProduto.findViewById<ImageView>(
                    R.id.imgProduto
                )

                val txtCombo = itemProduto.findViewById<TextView>(
                    R.id.txtComboProduto
                )

                val txtNome = itemProduto.findViewById<TextView>(
                    R.id.txtNomeProduto
                )

                val txtDescricao = itemProduto.findViewById<TextView>(
                    R.id.txtDescricaoProduto
                )

                val txtPrecoOriginal = itemProduto.findViewById<TextView>(
                    R.id.txtPrecoOriginalProduto
                )

                val txtDesconto = itemProduto.findViewById<TextView>(
                    R.id.txtDescontoProduto
                )

                val txtPreco = itemProduto.findViewById<TextView>(
                    R.id.txtPrecoProduto
                )

                val txtDisponibilidade =
                    itemProduto.findViewById<TextView>(
                        R.id.txtDisponibilidadeProduto
                    )

                // Apresenta as informações principais.
                txtNome.text = produto.nome
                txtDescricao.text = produto.descricao
                txtPreco.text = formatoMoeda.format(produto.preco)

                // Carrega a imagem recebida da API.
                val imagem = produto.imagemUrl

                if (!imagem.isNullOrBlank()) {

                    imgProduto.visibility = View.VISIBLE
                    imgProduto.load(montarUrlImagem(imagem)) {
                        crossfade(true)
                        placeholder(R.drawable.kiora_product_placeholder)
                        error(R.drawable.kiora_product_placeholder)
                    }

                } else {
                    imgProduto.visibility = View.VISIBLE
                    imgProduto.setImageResource(R.drawable.kiora_product_placeholder)
                }

                // Identifica os combos.
                txtCombo.text = if (produto.ehCombo) "COMBO KIORA"
                    else OrganizacaoCardapio.categoria(produto).uppercase(Locale("pt", "BR"))
                txtCombo.visibility = if (produto.ehCombo || !separarCategorias) View.VISIBLE else View.GONE

                // Apresenta o preço original e o desconto.
                if (produto.descontoPercentual > 0) {

                    txtPrecoOriginal.text =
                        "De: ${formatoMoeda.format(produto.precoOriginal)}"

                    txtPrecoOriginal.visibility = View.VISIBLE

                    txtDesconto.text =
                        "${produto.descontoPercentual}% de desconto"

                    txtDesconto.visibility = View.VISIBLE

                } else {

                    txtPrecoOriginal.visibility = View.GONE
                    txtDesconto.visibility = View.GONE
                }

                // Apresenta a disponibilidade do produto.
                txtDisponibilidade.text = if (produto.disponivel) {
                    "Disponível"
                } else {
                    "Indisponível"
                }
                txtDisponibilidade.visibility = if (produto.disponivel) View.GONE else View.VISIBLE
                txtDisponibilidade.setTextColor(ContextCompat.getColor(
                    this,
                    if (produto.disponivel) R.color.kiora_success else R.color.kiora_text_secondary
                ))

                // Abre os detalhes ao tocar no cartão.
                itemProduto.findViewById<LinearLayout>(
                    R.id.cardProduto
                ).setOnClickListener {
                    abrirDetalhesProduto(produto.id)
                }

                containerProdutos.addView(itemProduto)
            }
        }
    }


    // Consulta os detalhes atualizados de um produto pela API.
    private fun abrirDetalhesProduto(id: Int) {

        detalheProdutoJob?.cancel()

        // Cria o conteúdo visual do carregamento.
        val densidade = resources.displayMetrics.density
        fun dp(valor: Int): Int = (valor * densidade).toInt()

        val conteudoCarregamento = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(20))
            setBackgroundResource(R.drawable.bg_dialog_minha_conta)
        }

        val indicador = android.widget.ProgressBar(this)
        indicador.indeterminateTintList = android.content.res.ColorStateList.valueOf(
            ContextCompat.getColor(this, R.color.kiora_gold)
        )

        val mensagemCarregamento = TextView(this).apply {
            text = "Carregando detalhes do produto..."
            textSize = 16f
            setTextColor(ContextCompat.getColor(context, R.color.kiora_text))
            setPadding(dp(16), 0, 0, 0)
        }

        conteudoCarregamento.addView(indicador)
        conteudoCarregamento.addView(
            mensagemCarregamento,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        // Exibe o carregamento personalizado.
        val dialogCarregamento = AlertDialog.Builder(this)
            .setView(conteudoCarregamento)
            .setCancelable(false)
            .create()

        dialogCarregamento.show()
        dialogCarregamento.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        detalheProdutoJob = lifecycleScope.launch {
            try {

                val produto = cardapioRepository.buscarProduto(id)

                if (!isFinishing && !isDestroyed) {
                    exibirDetalhesProduto(produto)
                }

            } catch (erro: CancellationException) {
                throw erro

            } catch (erro: Exception) {

                Toast.makeText(
                    this@CardapioActivity,
                    erro.message
                        ?: "Não foi possível carregar os detalhes do produto.",
                    Toast.LENGTH_LONG
                ).show()

            } finally {
                // Fecha o carregamento quando a consulta terminar.
                if (dialogCarregamento.isShowing) {
                    dialogCarregamento.dismiss()
                }
            }
        }
    }


    // Monta e apresenta o modal personalizado do Kiora.
    private fun exibirDetalhesProduto(produto: Produto) {

        val conteudo = layoutInflater.inflate(
            R.layout.dialog_detalhes_produto,
            null
        )

        val imgDetalhes = conteudo.findViewById<ImageView>(
            R.id.imgDetalhesProduto
        )

        val txtCombo = conteudo.findViewById<TextView>(
            R.id.txtComboDetalhesProduto
        )

        val txtNome = conteudo.findViewById<TextView>(
            R.id.txtNomeDetalhesProduto
        )

        val txtCategoria = conteudo.findViewById<TextView>(
            R.id.txtCategoriaDetalhesProduto
        )

        val txtDescricao = conteudo.findViewById<TextView>(
            R.id.txtDescricaoDetalhesProduto
        )

        val txtPrecoOriginal = conteudo.findViewById<TextView>(
            R.id.txtPrecoOriginalDetalhesProduto
        )

        val txtDesconto = conteudo.findViewById<TextView>(
            R.id.txtDescontoDetalhesProduto
        )

        val txtPreco = conteudo.findViewById<TextView>(
            R.id.txtPrecoDetalhesProduto
        )

        val txtDisponibilidade =
            conteudo.findViewById<TextView>(
                R.id.txtDisponibilidadeDetalhesProduto
            )

        // Preenche as informações recebidas da API.
        txtNome.text = produto.nome
        txtCategoria.text = produto.nomeCategoria
        txtDescricao.text = produto.descricao
        txtPreco.text = formatoMoeda.format(produto.preco)

        // Carrega a imagem ampliada.
        val imagem = produto.imagemUrl

        if (!imagem.isNullOrBlank()) {

            imgDetalhes.visibility = View.VISIBLE
            imgDetalhes.load(montarUrlImagem(imagem)) {
                crossfade(true)
                placeholder(R.drawable.kiora_product_placeholder)
                error(R.drawable.kiora_product_placeholder)
            }

        } else {
            imgDetalhes.visibility = View.VISIBLE
            imgDetalhes.setImageResource(R.drawable.kiora_product_placeholder)
        }

        // Identifica os combos.
        if (produto.ehCombo) {
            txtCombo.visibility = View.VISIBLE
        } else {
            txtCombo.visibility = View.GONE
        }

        // Exibe os valores promocionais, quando existentes.
        if (produto.descontoPercentual > 0) {

            txtPrecoOriginal.text =
                "De: ${formatoMoeda.format(produto.precoOriginal)}"

            txtPrecoOriginal.visibility = View.VISIBLE

            txtDesconto.text =
                "${produto.descontoPercentual}% de desconto"

            txtDesconto.visibility = View.VISIBLE

        } else {

            txtPrecoOriginal.visibility = View.GONE
            txtDesconto.visibility = View.GONE
        }

        // Apresenta a disponibilidade atual.
        txtDisponibilidade.text = if (produto.disponivel) {
            "Disponível"
        } else {
            "Indisponível"
        }
        txtDisponibilidade.setTextColor(ContextCompat.getColor(
            this,
            if (produto.disponivel) R.color.kiora_success else R.color.kiora_text_secondary
        ))

        // Cria o diálogo com o layout personalizado.
        val dialog = AlertDialog.Builder(this)
            .setView(conteudo)
            .create()

        dialog.setCancelable(true)
        dialog.show()

        // Remove o fundo padrão do diálogo.
        dialog.window?.setBackgroundDrawableResource(
            android.R.color.transparent
        )

        // Ajusta a largura para respeitar as margens da tela.
        dialog.window?.setLayout(
            resources.displayMetrics.widthPixels - 32.dp(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        val alturaMaxima = (resources.displayMetrics.heightPixels * 0.84f).toInt()
        conteudo.post {
            if (conteudo.height > alturaMaxima) {
                dialog.window?.setLayout(
                    resources.displayMetrics.widthPixels - 32.dp(), alturaMaxima
                )
            }
        }

        // Configura o botão de fechamento.
        conteudo.findViewById<AppCompatButton>(
            R.id.btnFecharDetalhesProduto
        ).setOnClickListener {
            dialog.dismiss()
        }
    }

    // Monta a URL completa da imagem.
    private fun montarUrlImagem(imagem: String): String {

        return if (imagem.startsWith("http", ignoreCase = true)) {
            imagem
        } else {
            ApiConfig.BASE_URL.trimEnd('/') +
                    "/" + imagem.trimStart('/')
        }
    }

    // Apresenta mensagens de erro ou ausência de resultados.
    private fun exibirMensagem(texto: String) {

        containerProdutos.removeAllViews()
        containerProdutos.visibility = View.GONE

        findViewById<ProgressBar>(R.id.progressoCardapio).visibility = View.GONE
        findViewById<AppCompatButton>(R.id.btnTentarCardapio).visibility = View.VISIBLE

        txtMensagem.text = texto
        txtMensagem.visibility = View.VISIBLE
    }

    // Converte valores de dp para pixels.
    private fun Int.dp(): Int {
        return (this * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        buscaJob?.cancel()
        categoriasJob?.cancel()
        dialogoFiltros?.dismiss()

        carregamentoProdutosJob?.cancel()
        detalheProdutoJob?.cancel()

        super.onDestroy()
    }
}
