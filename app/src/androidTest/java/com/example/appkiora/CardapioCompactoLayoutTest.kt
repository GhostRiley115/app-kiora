package com.example.appkiora

import android.content.res.Configuration
import android.graphics.Rect
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

/** Mede os recursos de apresentação, sem autenticação nem chamadas à API. */
@RunWith(AndroidJUnit4::class)
class CardapioCompactoLayoutTest {
    @Test fun buscaECategoriasPermanecemAcessiveisDuranteRolagemDosProdutos() = naThreadPrincipal {
        val contexto = contexto(1f)
        val raiz = LayoutInflater.from(contexto).inflate(R.layout.activity_cardapio, null)
        val lista = raiz.findViewById<LinearLayout>(R.id.containerProdutosCardapio).apply { visibility = View.VISIBLE }
        repeat(30) { lista.addView(TextView(contexto).apply { text = "Produto de teste $it"; minHeight = dp(contexto, 64) }) }
        val categorias = raiz.findViewById<LinearLayout>(R.id.containerCategoriasCardapio)
        categorias.addView(TextView(contexto).apply { text = "Todos · Combos · Pratos principais"; minHeight = dp(contexto, 48) })
        medir(raiz, 320, 640)
        val busca = raiz.findViewById<EditText>(R.id.edtBuscaCardapio)
        val posicaoBusca = posicao(raiz, busca)
        val posicaoCategorias = posicao(raiz, categorias)
        val scroll = raiz.findViewById<ScrollView>(R.id.scrollProdutosCardapio)
        scroll.scrollTo(0, scroll.getChildAt(0).height)
        assertTrue("A lista deve rolar sem deslocar os filtros", scroll.scrollY > 0)
        assertEquals(posicaoBusca, posicao(raiz, busca))
        assertEquals(posicaoCategorias, posicao(raiz, categorias))
        assertTrue(posicaoCategorias.bottom <= scroll.top)
        assertTrue(busca.height >= dp(contexto, 48))
    }

    @Test fun cartaoHorizontalPreservaNomeEPrecoComFonteAmpliada() = naThreadPrincipal {
        listOf(1f, 2f).forEach { escala ->
            val contexto = contexto(escala)
            val raiz = LayoutInflater.from(contexto).inflate(R.layout.item_produto_cardapio, null) as LinearLayout
            raiz.findViewById<TextView>(R.id.txtNomeProduto).text = "Kiora Shoyu Ramen especial"
            raiz.findViewById<TextView>(R.id.txtPrecoProduto).text = "R$ 199,90"
            medir(raiz, 288, 0)
            assertEquals(LinearLayout.HORIZONTAL, raiz.orientation)
            assertTrue(raiz.height >= dp(contexto, 48))
            val imagem = raiz.findViewById<ImageView>(R.id.imgProduto)
            val nome = raiz.findViewById<TextView>(R.id.txtNomeProduto)
            assertTrue(posicao(raiz, imagem).right <= posicao(raiz, nome).left)
            listOf(R.id.txtNomeProduto, R.id.txtPrecoProduto).forEach { id ->
                val texto = raiz.findViewById<TextView>(id)
                val layout = requireNotNull(texto.layout)
                assertEquals("Nome e preço completos com fonte $escala", texto.text.length, layout.getLineEnd(layout.lineCount - 1))
                assertTrue("Nome e preço não podem ser cortados na altura", layout.height <= texto.height - texto.compoundPaddingTop - texto.compoundPaddingBottom)
                assertTrue(posicao(raiz, texto).right <= raiz.width)
            }
        }
    }

    private fun contexto(escala: Float): ContextThemeWrapper {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val config = Configuration(base.resources.configuration).apply { fontScale = escala }
        return ContextThemeWrapper(base.createConfigurationContext(config), R.style.Theme_Kiora_Core)
    }
    private fun dp(contexto: android.content.Context, valor: Int) = (valor * contexto.resources.displayMetrics.density).roundToInt()
    private fun medir(view: View, largura: Int, altura: Int) {
        view.measure(View.MeasureSpec.makeMeasureSpec(dp(view.context, largura), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(dp(view.context, altura), if (altura == 0) View.MeasureSpec.UNSPECIFIED else View.MeasureSpec.EXACTLY))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
    }
    private fun posicao(raiz: View, view: View): Rect = Rect(0, 0, view.width, view.height).also {
        (raiz as android.view.ViewGroup).offsetDescendantRectToMyCoords(view, it)
    }
    private fun naThreadPrincipal(bloco: () -> Unit) {
        var erro: Throwable? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync { try { bloco() } catch (e: Throwable) { erro = e } }
        erro?.let { throw it }
    }
}
