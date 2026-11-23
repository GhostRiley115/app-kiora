package com.example.appkiora

import android.content.ComponentName
import android.content.res.Configuration
import android.graphics.Rect
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import androidx.recyclerview.widget.RecyclerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

/**
 * Confere a apresentação com recursos reais do Android, sem iniciar Activities,
 * consultar a API ou alterar dados do restaurante.
 */
@RunWith(AndroidJUnit4::class)
class VisualLayoutsTest {

    private data class Componente(val id: Int, val tipo: Class<out View>)
    private data class Tela(
        val layout: Int,
        val componentes: List<Componente>,
        val tipoRaiz: Class<out View>? = null
    )
    private data class Formulario(val layout: Int, val etapa: Int? = null)

    @Test
    fun destinosDeNavegacaoEstaoRegistradosNoAplicativo() {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        listOf(
            MainActivity::class.java, LoginActivity::class.java, CadastroActivity::class.java,
            RecuperacaoSenhaActivity::class.java, HomeClienteActivity::class.java,
            CardapioActivity::class.java, ReservaActivity::class.java,
            MinhasReservasActivity::class.java, MeuPerfilActivity::class.java,
            com.example.appkiora.salao.ui.EquipeActivity::class.java,
            com.example.appkiora.salao.ui.PortariaActivity::class.java,
            com.example.appkiora.salao.ui.MesasActivity::class.java,
            com.example.appkiora.salao.ui.ComandaActivity::class.java,
            com.example.appkiora.salao.ui.AvisosActivity::class.java,
            com.example.appkiora.salao.ui.CozinhaActivity::class.java
        ).forEach { destino ->
            val info = contexto.packageManager.getActivityInfo(ComponentName(contexto, destino), 0)
            assertEquals(destino.name, info.name)
            assertTrue("${destino.simpleName} precisa estar habilitada", info.enabled)
            if (destino != MainActivity::class.java) {
                assertFalse("${destino.simpleName} deve continuar interna ao app", info.exported)
            }
        }
    }

    @Test
    fun layoutsPreservamOsComponentesUsadosPelasTelas() = naThreadPrincipal {
        val contexto = contexto(fontScale = 1f)
        val telas = listOf(
            Tela(R.layout.activity_main, listOf(
                Componente(R.id.main, FrameLayout::class.java),
                Componente(R.id.btnConta, ImageButton::class.java),
                Componente(R.id.btnCardapio, AppCompatButton::class.java),
                Componente(R.id.btnReserva, AppCompatButton::class.java),
                Componente(R.id.btnAcompanharReserva, AppCompatButton::class.java)
            )),
            Tela(R.layout.activity_home_cliente, listOf(
                Componente(R.id.txtSaudacao, TextView::class.java),
                Componente(R.id.btnFazerReservaCliente, AppCompatButton::class.java),
                Componente(R.id.btnMinhasReservas, AppCompatButton::class.java),
                Componente(R.id.btnCardapioCliente, AppCompatButton::class.java),
                Componente(R.id.btnMeuPerfil, AppCompatButton::class.java)
            )),
            Tela(R.layout.activity_login, listOf(
                Componente(R.id.edtEmail, EditText::class.java),
                Componente(R.id.edtSenha, EditText::class.java),
                Componente(R.id.btnEntrarLogin, AppCompatButton::class.java),
                Componente(R.id.txtEsqueciSenha, TextView::class.java),
                Componente(R.id.btnVoltarLogin, ImageButton::class.java)
            )),
            Tela(R.layout.activity_cadastro, listOf(
                Componente(R.id.edtNome, EditText::class.java),
                Componente(R.id.edtEmailCadastro, EditText::class.java),
                Componente(R.id.edtSenhaCadastro, EditText::class.java),
                Componente(R.id.edtConfirmarSenha, EditText::class.java),
                Componente(R.id.chkAceiteTermos, CheckBox::class.java),
                Componente(R.id.btnCadastrar, AppCompatButton::class.java)
            )),
            Tela(R.layout.activity_recuperacao_senha, listOf(
                Componente(R.id.layoutEtapaEmail, LinearLayout::class.java),
                Componente(R.id.layoutEtapaCodigo, LinearLayout::class.java),
                Componente(R.id.layoutEtapaNovaSenha, LinearLayout::class.java),
                Componente(R.id.txtEtapaRecuperacao, TextView::class.java),
                Componente(R.id.edtCodigoRecuperacao, EditText::class.java),
                Componente(R.id.btnRedefinirSenha, AppCompatButton::class.java)
            )),
            Tela(R.layout.activity_cardapio, listOf(
                Componente(R.id.edtBuscaCardapio, EditText::class.java),
                Componente(R.id.containerColecoesCardapio, LinearLayout::class.java),
                Componente(R.id.containerCategoriasCardapio, LinearLayout::class.java),
                Componente(R.id.containerProdutosCardapio, LinearLayout::class.java),
                Componente(R.id.spnOrdenacaoCardapio, Spinner::class.java),
                Componente(R.id.btnAplicarFiltros, AppCompatButton::class.java)
            )),
            Tela(R.layout.activity_reserva, listOf(
                Componente(R.id.edtNomeReserva, EditText::class.java),
                Componente(R.id.edtTelefoneReserva, EditText::class.java),
                Componente(R.id.edtQuantidadePessoas, EditText::class.java),
                Componente(R.id.txtDataHorarioReserva, TextView::class.java),
                Componente(R.id.btnConfirmarReserva, AppCompatButton::class.java)
            )),
            Tela(R.layout.activity_minhas_reservas, listOf(
                Componente(R.id.txtEstadoMinhasReservas, TextView::class.java),
                Componente(R.id.recyclerMinhasReservas, RecyclerView::class.java),
                Componente(R.id.btnVoltarMinhasReservas, AppCompatButton::class.java)
            )),
            Tela(R.layout.activity_meu_perfil, listOf(
                Componente(R.id.txtNomePerfil, TextView::class.java),
                Componente(R.id.txtEmailPerfil, TextView::class.java),
                Componente(R.id.btnEditarPerfil, AppCompatButton::class.java),
                Componente(R.id.btnAlterarSenha, AppCompatButton::class.java),
                Componente(R.id.btnDesativarConta, AppCompatButton::class.java)
            )),
            Tela(R.layout.dialog_minha_conta, listOf(
                Componente(R.id.btnEntrarConta, AppCompatButton::class.java),
                Componente(R.id.btnCadastrarConta, AppCompatButton::class.java)
            )),
            Tela(R.layout.dialog_editar_perfil, listOf(
                Componente(R.id.edtNomePerfil, EditText::class.java),
                Componente(R.id.edtEmailPerfil, EditText::class.java),
                Componente(R.id.btnSalvarEdicaoPerfil, AppCompatButton::class.java)
            )),
            Tela(R.layout.dialog_alterar_senha, listOf(
                Componente(R.id.edtSenhaAtual, EditText::class.java),
                Componente(R.id.edtNovaSenha, EditText::class.java),
                Componente(R.id.edtConfirmarNovaSenha, EditText::class.java),
                Componente(R.id.btnMostrarSenhaAtual, ImageButton::class.java),
                Componente(R.id.btnSalvarNovaSenha, AppCompatButton::class.java)
            )),
            Tela(R.layout.dialog_confirmar_logout, listOf(
                Componente(R.id.txtTituloLogout, TextView::class.java),
                Componente(R.id.btnCancelarLogout, AppCompatButton::class.java),
                Componente(R.id.btnConfirmarLogout, AppCompatButton::class.java)
            )),
            Tela(R.layout.dialog_detalhes_produto, listOf(
                Componente(R.id.imgDetalhesProduto, ImageView::class.java),
                Componente(R.id.txtNomeDetalhesProduto, TextView::class.java),
                Componente(R.id.txtPrecoDetalhesProduto, TextView::class.java),
                Componente(R.id.btnFecharDetalhesProduto, AppCompatButton::class.java)
            )),
            Tela(R.layout.item_minhas_reservas, listOf(
                Componente(R.id.txtDataHoraItemReserva, TextView::class.java),
                Componente(R.id.txtStatusItemReserva, TextView::class.java),
                Componente(R.id.btnCancelarReserva, AppCompatButton::class.java)
            )),
            Tela(R.layout.item_produto_cardapio, listOf(
                Componente(R.id.cardProduto, LinearLayout::class.java),
                Componente(R.id.imgProduto, ImageView::class.java),
                Componente(R.id.txtNomeProduto, TextView::class.java),
                Componente(R.id.txtPrecoProduto, TextView::class.java)
            )),
            Tela(R.layout.kiora_catalogo_spinner_item, emptyList(), TextView::class.java),
            Tela(R.layout.kiora_catalogo_spinner_dropdown, emptyList(), TextView::class.java)
        )
        // A contagem protege a cobertura das telas e componentes existentes.
        assertEquals(18, telas.size)
        telas.forEach { tela ->
            val nome = contexto.resources.getResourceEntryName(tela.layout)
            val raiz = LayoutInflater.from(contexto).inflate(tela.layout, null, false)
            if (tela.layout == R.layout.activity_reserva) {
                assertFalse("A escolha da data deve responder ao primeiro toque",
                    raiz.findViewById<View>(R.id.txtDataHorarioReserva).isFocusableInTouchMode)
            }
            tela.tipoRaiz?.let { tipo ->
                assertTrue("$nome deve continuar sendo ${tipo.simpleName}", tipo.isInstance(raiz))
            }
            tela.componentes.forEach { esperado ->
                val componente = raiz.findViewById<View>(esperado.id)
                val id = contexto.resources.getResourceEntryName(esperado.id)
                assertNotNull("$nome precisa manter $id", componente)
                assertTrue("$nome/$id deve continuar sendo ${esperado.tipo.simpleName}", esperado.tipo.isInstance(componente))
            }
        }
    }

    @Test
    fun formulariosContinuamRolaveisComFonteAmpliadaETelaEstreita() = naThreadPrincipal {
        val contexto = contexto(fontScale = 1.5f)
        val formularios = listOf(
            Formulario(R.layout.activity_login),
            Formulario(R.layout.activity_cadastro),
            Formulario(R.layout.activity_reserva),
            Formulario(R.layout.activity_recuperacao_senha, R.id.layoutEtapaEmail),
            Formulario(R.layout.activity_recuperacao_senha, R.id.layoutEtapaCodigo),
            Formulario(R.layout.activity_recuperacao_senha, R.id.layoutEtapaNovaSenha),
            Formulario(R.layout.dialog_editar_perfil),
            Formulario(R.layout.dialog_alterar_senha),
            Formulario(R.layout.dialog_minha_conta)
        )
        formularios.forEach { formulario ->
            val nome = contexto.resources.getResourceEntryName(formulario.layout)
            val raiz = LayoutInflater.from(contexto).inflate(formulario.layout, null, false)
            if (formulario.etapa != null) {
                listOf(R.id.layoutEtapaEmail, R.id.layoutEtapaCodigo, R.id.layoutEtapaNovaSenha).forEach { id ->
                    raiz.findViewById<View>(id).visibility = if (id == formulario.etapa) View.VISIBLE else View.GONE
                }
            }
            medir(raiz, larguraDp = 320, alturaDp = 640)
            val scroll = descendentes(raiz).filterIsInstance<ScrollView>().singleOrNull()
            assertNotNull("$nome precisa permitir rolagem, inclusive com o teclado e fonte ampliada", scroll)
            val alvos = descendentes(raiz).filter { visivel(it) && alvoDeInteracao(it) }.toList()
            assertFalse("$nome deve oferecer ações e campos", alvos.isEmpty())
            val minimo = dp(contexto, 48)
            alvos.forEach { alvo ->
                val id = identificador(alvo)
                assertTrue("$nome/$id tem altura insuficiente para interação", alvo.height >= minimo)
                assertTrue("$nome/$id tem largura insuficiente para interação", alvo.width >= minimo)
                val bounds = Rect(0, 0, alvo.width, alvo.height)
                (raiz as ViewGroup).offsetDescendantRectToMyCoords(alvo, bounds)
                assertTrue("$nome/$id ultrapassou a borda esquerda", bounds.left >= -1)
                assertTrue("$nome/$id ultrapassou a borda direita", bounds.right <= raiz.width + 1)
            }
            verificarTextoSemRecorte(raiz, nome)
            // O último controle precisa poder chegar à área visível, em vez de ficar cortado.
            val ultimo = alvos.last()
            val rolavel = requireNotNull(scroll)
            // Usa a altura real: Int.MAX_VALUE pode causar overflow no clamp do ScrollView.
            rolavel.scrollTo(0, rolavel.getChildAt(0).height)
            val bounds = Rect(0, 0, ultimo.width, ultimo.height)
            rolavel.offsetDescendantRectToMyCoords(ultimo, bounds)
            assertTrue("$nome não permite alcançar a última ação por rolagem",
                bounds.bottom <= rolavel.scrollY + rolavel.height - rolavel.paddingBottom + 1)
        }
    }

    @Test
    fun botoesVoltarNaoSaoRecortadosPelosCabecalhos() = naThreadPrincipal {
        val telas = listOf(
            R.layout.activity_login to R.id.btnVoltarLogin,
            R.layout.activity_cadastro to R.id.btnVoltarCadastro,
            R.layout.activity_cardapio to R.id.btnVoltarCardapio,
            R.layout.activity_reserva to R.id.btnVoltarReserva,
            R.layout.activity_meu_perfil to R.id.btnVoltarPerfil,
            R.layout.activity_minhas_reservas to R.id.btnVoltarMinhasReservas,
            R.layout.activity_recuperacao_senha to R.id.txtVoltarLoginRecuperacao
        )
        listOf(1f, 1.5f, 2f).forEach { fonte ->
            val contexto = contexto(fontScale = fonte)
            telas.forEach { (layout, id) ->
                val nome = contexto.resources.getResourceEntryName(layout)
                val raiz = LayoutInflater.from(contexto).inflate(layout, null, false)
                medir(raiz, larguraDp = 320, alturaDp = 640)
                val botao = requireNotNull(raiz.findViewById<View>(id))
                val descricao = "$nome/${identificador(botao)} com fonte $fonte"
                assertTrue("$descricao deve continuar visível", visivel(botao))
                assertTrue("$descricao precisa de área de toque de 48dp",
                    botao.width >= dp(contexto, 48) && botao.height >= dp(contexto, 48))
                // Estar dentro da tela não impede o recorte pelo padding de um pai.
                verificarLimitesDosPais(botao, descricao)
                verificarTextoSemRecorte(botao, descricao)
            }
        }
    }

    @Test
    fun fotosDasHomesNaoRecortamTextosComFonteDobrada() = naThreadPrincipal {
        val contexto = contexto(fontScale = 2f)
        listOf(
            R.layout.activity_main to R.id.imgFundo,
            R.layout.activity_home_cliente to R.id.imgFundoHomeCliente
        ).forEach { (layout, imagem) ->
            val nome = contexto.resources.getResourceEntryName(layout)
            val raiz = LayoutInflater.from(contexto).inflate(layout, null, false)
            medir(raiz, larguraDp = 320, alturaDp = 640)
            val hero = raiz.findViewById<View>(imagem).parent as ViewGroup
            val textos = descendentes(hero).filterIsInstance<TextView>().filter { visivel(it) }.toList()
            assertFalse("$nome deve manter a apresentação sobre a fotografia", textos.isEmpty())
            textos.forEach { texto ->
                val bounds = Rect(0, 0, texto.width, texto.height)
                hero.offsetDescendantRectToMyCoords(texto, bounds)
                assertTrue("$nome: texto do destaque foi cortado na parte superior", bounds.top >= hero.paddingTop - 1)
                assertTrue("$nome: texto do destaque foi cortado na parte inferior", bounds.bottom <= hero.height - hero.paddingBottom + 1)
                assertTrue("$nome: texto do destaque ultrapassou a largura", bounds.left >= -1 && bounds.right <= hero.width + 1)
            }
            verificarTextoSemRecorte(hero, nome)
        }
    }

    private fun contexto(fontScale: Float): ContextThemeWrapper {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val configuracao = Configuration(base.resources.configuration).apply {
            this.fontScale = fontScale
            screenWidthDp = 320
            screenHeightDp = 640
            smallestScreenWidthDp = 320
            orientation = Configuration.ORIENTATION_PORTRAIT
        }
        return ContextThemeWrapper(base.createConfigurationContext(configuracao), R.style.Theme_AppKiora)
    }

    private fun medir(raiz: View, larguraDp: Int, alturaDp: Int) {
        val largura = dp(raiz.context, larguraDp)
        val altura = dp(raiz.context, alturaDp)
        raiz.measure(View.MeasureSpec.makeMeasureSpec(largura, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(altura, View.MeasureSpec.EXACTLY))
        raiz.layout(0, 0, raiz.measuredWidth, raiz.measuredHeight)
    }

    private fun verificarLimitesDosPais(view: View, descricao: String) {
        var pai = view.parent as? ViewGroup
        while (pai != null) {
            val atual = pai
            if (atual.clipChildren || atual.clipToPadding) {
                val bounds = Rect(0, 0, view.width, view.height)
                atual.offsetDescendantRectToMyCoords(view, bounds)
                bounds.offset(-atual.scrollX, -atual.scrollY)
                val esquerda = if (atual.clipToPadding) atual.paddingLeft else 0
                val topo = if (atual.clipToPadding) atual.paddingTop else 0
                val direita = atual.width - if (atual.clipToPadding) atual.paddingRight else 0
                val base = atual.height - if (atual.clipToPadding) atual.paddingBottom else 0
                val limite = "$descricao no pai ${identificador(atual)}"
                assertTrue("$limite teve a borda esquerda recortada", bounds.left >= esquerda - 1)
                assertTrue("$limite teve a borda direita recortada", bounds.right <= direita + 1)
                assertTrue("$limite teve a borda superior recortada", bounds.top >= topo - 1)
                assertTrue("$limite teve a borda inferior recortada", bounds.bottom <= base + 1)
            }
            pai = atual.parent as? ViewGroup
        }
    }

    private fun verificarTextoSemRecorte(raiz: View, tela: String) {
        descendentes(raiz).filterIsInstance<TextView>().filter { visivel(it) }.forEach { texto ->
            val layout = texto.layout ?: return@forEach
            val disponivel = texto.height - texto.compoundPaddingTop - texto.compoundPaddingBottom
            assertTrue("$tela/${identificador(texto)} cortou texto verticalmente", layout.height <= disponivel + 1)
        }
    }

    private fun alvoDeInteracao(view: View) = view is EditText || view is Button || view is ImageButton
        || (view is TextView && view.isClickable)

    private fun visivel(view: View): Boolean {
        var atual: View? = view
        while (atual != null) {
            if (atual.visibility != View.VISIBLE) return false
            atual = atual.parent as? View
        }
        return true
    }

    private fun descendentes(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (i in 0 until view.childCount) yieldAll(descendentes(view.getChildAt(i)))
    }

    private fun identificador(view: View): String = if (view.id == View.NO_ID) view.javaClass.simpleName
        else runCatching { view.resources.getResourceEntryName(view.id) }
            .getOrDefault(view.javaClass.simpleName)

    private fun dp(contexto: android.content.Context, valor: Int) =
        (valor * contexto.resources.displayMetrics.density).roundToInt()

    private fun naThreadPrincipal(acao: () -> Unit) {
        var falha: Throwable? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            try { acao() } catch (erro: Throwable) { falha = erro }
        }
        falha?.let { throw it }
    }
}
