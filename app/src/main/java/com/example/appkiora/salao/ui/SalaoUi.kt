package com.example.appkiora.salao.ui

import android.content.Context
import android.graphics.Typeface
import android.text.InputFilter
import android.text.InputType
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.*
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import com.example.appkiora.R
import java.math.BigDecimal
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** Componentes do salão com os mesmos tokens visuais das telas do cliente. */
class SalaoUi(val context: Context) {
    fun dp(valor: Int) = (valor * context.resources.displayMetrics.density).toInt()
    fun coluna() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    fun texto(parent: LinearLayout, texto: String, tamanho: Float = 16f, cor: Int = R.color.kiora_text): TextView {
        return TextView(context).apply {
            text = texto; textSize = tamanho; setTextColor(ContextCompat.getColor(context, cor))
            setLineSpacing(dp(3).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }
            parent.addView(this)
        }
    }
    fun titulo(parent: LinearLayout, texto: String) = texto(parent, texto, 22f).apply {
        typeface = Typeface.create("serif", Typeface.NORMAL)
        androidx.core.view.ViewCompat.setAccessibilityHeading(this, true)
    }
    fun card(parent: LinearLayout) = coluna().apply {
        setBackgroundResource(R.drawable.kiora_surface_card)
        setPadding(dp(18), dp(14), dp(18), dp(18))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) }
        parent.addView(this)
    }
    fun botao(parent: LinearLayout, texto: String, destaque: Boolean = false, acao: () -> Unit): AppCompatButton {
        return AppCompatButton(context, null, 0).apply {
            text = texto; textSize = 16f; isAllCaps = false
            gravity = android.view.Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            minHeight = dp(52); minimumHeight = dp(52)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setTextColor(ContextCompat.getColorStateList(context, if (destaque) R.color.kiora_button_dark_text else R.color.kiora_gold))
            background = androidx.appcompat.content.res.AppCompatResources.getDrawable(context,
                if (destaque) R.drawable.kiora_button_highlight else R.drawable.kiora_button_secondary)?.mutate()
            backgroundTintList = null
            backgroundTintMode = null
            stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
            setOnClickListener { acao() }; parent.addView(this)
        }
    }
    fun campo(parent: LinearLayout, rotulo: String, valor: String = "", tipo: Int = InputType.TYPE_CLASS_TEXT, maximo: Int = 500): EditText {
        val label = texto(parent, rotulo, 14f, R.color.kiora_gold)
        return EditText(ContextThemeWrapper(context, R.style.Kiora_Input)).apply {
            id = View.generateViewId(); label.labelFor = id
            inputType = tipo; setText(valor); filters = arrayOf(InputFilter.LengthFilter(maximo))
            textSize = 16f; minHeight = dp(56)
            setTextColor(ContextCompat.getColor(context, R.color.kiora_text))
            setBackgroundResource(R.drawable.kiora_input); backgroundTintList = null
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5); bottomMargin = dp(6) }
            parent.addView(this)
        }
    }
    fun opcoes(parent: LinearLayout, rotulo: String, itens: List<String>): Spinner {
        val label = texto(parent, rotulo, 14f, R.color.kiora_gold)
        return Spinner(context).apply {
            id = View.generateViewId(); label.labelFor = id; contentDescription = rotulo
            adapter = ArrayAdapter(context, R.layout.kiora_catalogo_spinner_item, itens).apply {
                setDropDownViewResource(R.layout.kiora_catalogo_spinner_dropdown)
            }
            setBackgroundResource(R.drawable.kiora_input)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }
            minimumHeight = dp(56); parent.addView(this)
        }
    }
    fun dinheiro(valor: BigDecimal): String = NumberFormat.getCurrencyInstance(Locale("pt", "BR")).format(valor)
    fun data(iso: String?): String {
        if (iso.isNullOrBlank()) return "Sem horário informado"
        return runCatching {
            val normalizado = iso.substringBefore('.').removeSuffix("Z").substringBefore('+')
            val formato = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }
            SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR")).apply { timeZone = TimeZone.getTimeZone("America/Sao_Paulo") }
                .format(requireNotNull(formato.parse(normalizado))) + " · Brasília"
        }.getOrDefault("Horário indisponível")
    }
}
