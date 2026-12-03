package com.example.appkiora

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.appkiora.salao.ui.SalaoUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Exercita recursos reais nos dois modos, sem abrir sessões ou consultar a API. */
@RunWith(AndroidJUnit4::class)
class TemasKioraTest {
    @Test
    fun temaEPaletaAcompanhamAConfiguracaoDoAndroid() {
        forEachTema { nome, contexto, escuro ->
            val atributo = TypedValue()
            assertTrue("$nome precisa declarar se é um tema claro",
                contexto.theme.resolveAttribute(androidx.appcompat.R.attr.isLightTheme, atributo, true))
            assertEquals("$nome precisa oferecer componentes nativos do modo correto",
                !escuro, atributo.data != 0)
        }
        assertNotEquals("A aparência clara precisa ter sua própria superfície",
            cor(contexto(false), R.color.kiora_background), cor(contexto(true), R.color.kiora_background))
        assertNotEquals("O texto precisa se adaptar ao fundo",
            cor(contexto(false), R.color.kiora_text), cor(contexto(true), R.color.kiora_text))
    }

    @Test
    fun textosEEstadosTemContrasteNosDoisTemas() {
        val textos = listOf(R.color.kiora_text, R.color.kiora_text_secondary, R.color.kiora_gold,
            R.color.kiora_success, R.color.kiora_error)
        val fundos = listOf(R.color.kiora_background, R.color.kiora_surface, R.color.kiora_surface_raised)
        forEachTema { nome, contexto, _ ->
            textos.forEach { texto -> fundos.forEach { fundo ->
                contraste(contexto, texto, fundo, "$nome: ${recurso(contexto, texto)} sobre ${recurso(contexto, fundo)}")
            } }
            contraste(contexto, R.color.kiora_on_wine, R.color.kiora_wine, "$nome: botão vinho")
            contraste(contexto, R.color.kiora_on_gold, R.color.kiora_gold, "$nome: botão em destaque")
        }
    }

    @Test
    fun formulariosEBotoesResolvemAsCoresDoTema() = naThreadPrincipal {
        forEachTema { nome, contexto, _ ->
            val layouts = listOf(R.layout.activity_login, R.layout.activity_cadastro,
                R.layout.activity_recuperacao_senha, R.layout.activity_reserva,
                R.layout.activity_meu_perfil, R.layout.dialog_editar_perfil,
                R.layout.dialog_alterar_senha, R.layout.dialog_minha_conta)
            layouts.forEach { layout ->
                val raiz = LayoutInflater.from(contexto).inflate(layout, null, false)
                descendentes(raiz).filterIsInstance<EditText>().forEach { campo ->
                    assertEquals("$nome/${recurso(contexto, layout)} precisa manter o texto dos campos legível",
                        cor(contexto, R.color.kiora_text), campo.currentTextColor)
                }
            }
            val login = LayoutInflater.from(contexto).inflate(R.layout.activity_login, null, false)
            assertEquals("$nome: o fundo do login precisa acompanhar o tema",
                cor(contexto, R.color.kiora_background), (login.background as ColorDrawable).color)
            val entrar = login.findViewById<AppCompatButton>(R.id.btnEntrarLogin)
            assertEquals("$nome: texto de botão vinho permanece claro",
                cor(contexto, R.color.kiora_on_wine), entrar.currentTextColor)
            val home = LayoutInflater.from(contexto).inflate(R.layout.activity_main, null, false)
            val acompanhar = home.findViewById<AppCompatButton>(R.id.btnAcompanharReserva)
            assertEquals("$nome: destaque de acompanhamento usa a cor adequada ao dourado",
                cor(contexto, R.color.kiora_on_gold), acompanhar.currentTextColor)
        }
    }

    @Test
    fun textosSobreAsFotosContinuamClarosNosDoisTemas() = naThreadPrincipal {
        forEachTema { nome, contexto, _ ->
            listOf(R.layout.activity_main to R.id.imgFundo,
                R.layout.activity_home_cliente to R.id.imgFundoHomeCliente).forEach { (layout, foto) ->
                val raiz = LayoutInflater.from(contexto).inflate(layout, null, false)
                val hero = raiz.findViewById<View>(foto).parent as ViewGroup
                val textos = descendentes(hero).filterIsInstance<TextView>().toList()
                assertTrue("$nome: a foto precisa manter seus textos", textos.isNotEmpty())
                val coresLegiveis = setOf(cor(contexto, R.color.kiora_on_image),
                    cor(contexto, R.color.kiora_gold_on_image))
                textos.forEach { texto ->
                    assertTrue("$nome: texto sobre foto não pode escurecer com a paleta clara: ${texto.text}",
                        texto.currentTextColor in coresLegiveis)
                }
            }
        }
    }

    @Test
    fun componentesDosFuncionariosTambemAcompanhamOPadraoVisual() = naThreadPrincipal {
        forEachTema { nome, contexto, _ ->
            val ui = SalaoUi(contexto)
            val coluna = ui.coluna()
            val card = ui.card(coluna)
            val texto = ui.texto(card, "Mesa 1")
            val campo = ui.campo(card, "Observações", "Sem cebola")
            val secundario = ui.botao(card, "Atualizar") {}
            val destaque = ui.botao(card, "Confirmar", destaque = true) {}
            assertEquals("$nome: título do salão", cor(contexto, R.color.kiora_text), texto.currentTextColor)
            assertEquals("$nome: observações", cor(contexto, R.color.kiora_text), campo.currentTextColor)
            assertEquals("$nome: ação secundária", cor(contexto, R.color.kiora_gold), secundario.currentTextColor)
            assertEquals("$nome: ação principal do funcionário", cor(contexto, R.color.kiora_on_gold), destaque.currentTextColor)
        }
    }

    @Test
    fun botoesDoSalaoMantemFundoETextoLegiveisAoHabilitarEDesabilitar() = naThreadPrincipal {
        forEachTema { nome, contexto, _ ->
            val ui = SalaoUi(contexto)
            val destaque = ui.botao(ui.coluna(), "Confirmar", destaque = true) {}
            assertTrue("$nome: o botão nasce habilitado", destaque.isEnabled)
            assertTrue("$nome: o estado inclui enabled", android.R.attr.state_enabled in destaque.drawableState)
            assertEquals("$nome: botão habilitado precisa ter fundo dourado",
                cor(contexto, R.color.kiora_gold), corCentralDoFundo(destaque))
            assertEquals("$nome: texto habilitado precisa contrastar com o dourado",
                cor(contexto, R.color.kiora_on_gold), destaque.currentTextColor)

            destaque.isEnabled = false
            assertEquals("$nome: ação indisponível precisa usar a superfície elevada",
                cor(contexto, R.color.kiora_surface_raised), corCentralDoFundo(destaque))
            assertEquals("$nome: texto indisponível precisa continuar visível",
                cor(contexto, R.color.kiora_text_secondary), destaque.currentTextColor)

            destaque.isEnabled = true
            assertEquals("$nome: reabilitar precisa restaurar o dourado",
                cor(contexto, R.color.kiora_gold), corCentralDoFundo(destaque))
            assertEquals("$nome: reabilitar precisa restaurar o texto",
                cor(contexto, R.color.kiora_on_gold), destaque.currentTextColor)
        }
    }

    private fun corCentralDoFundo(view: View): Int {
        // Uma View criada fora de uma janela não recebe o ciclo normal de atualização do desenho.
        view.refreshDrawableState()
        val fundo = view.background.mutate().apply {
            state = view.drawableState
            jumpToCurrentState()
            setBounds(0, 0, 100, 64)
        }
        val bitmap = Bitmap.createBitmap(100, 64, Bitmap.Config.ARGB_8888)
        fundo.draw(Canvas(bitmap))
        return bitmap.getPixel(50, 32).also { bitmap.recycle() }
    }

    private fun contexto(escuro: Boolean): ContextThemeWrapper {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val configuracao = Configuration(base.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (escuro) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        }
        return ContextThemeWrapper(base.createConfigurationContext(configuracao), R.style.Theme_AppKiora)
    }

    private fun forEachTema(acao: (String, ContextThemeWrapper, Boolean) -> Unit) {
        listOf(false, true).forEach { escuro -> acao(if (escuro) "Escuro" else "Claro", contexto(escuro), escuro) }
    }

    private fun contraste(contexto: Context, frente: Int, fundo: Int, descricao: String) {
        val contraste = ColorUtils.calculateContrast(cor(contexto, frente), cor(contexto, fundo))
        assertTrue("$descricao: contraste $contraste precisa ser de pelo menos 4,5:1", contraste >= 4.5)
    }

    private fun cor(contexto: Context, id: Int) = ContextCompat.getColor(contexto, id)
    private fun recurso(contexto: Context, id: Int) = contexto.resources.getResourceEntryName(id)

    private fun descendentes(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (i in 0 until view.childCount) yieldAll(descendentes(view.getChildAt(i)))
    }

    private fun naThreadPrincipal(acao: () -> Unit) {
        var falha: Throwable? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            try { acao() } catch (erro: Throwable) { falha = erro }
        }
        falha?.let { throw it }
    }
}
