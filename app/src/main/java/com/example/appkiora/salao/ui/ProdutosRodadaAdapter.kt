package com.example.appkiora.salao.ui

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.appkiora.ApiConfig
import com.example.appkiora.Produto
import com.example.appkiora.R
import com.example.appkiora.cardapio.OrganizacaoCardapio
import java.math.BigDecimal

/** Escolha visual do item; tocar apenas abre a revisão, sem lançar pedidos. */
class ProdutosRodadaAdapter(
    private val aoEscolher: (Produto) -> Unit
) : ListAdapter<Produto, ProdutosRodadaAdapter.Linha>(Diferencas) {
    init { setHasStableIds(true) }

    override fun getItemId(position: Int): Long = getItem(position).id.toLong()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Linha = Linha(parent.context)

    override fun onBindViewHolder(holder: Linha, position: Int) = holder.mostrar(getItem(position), aoEscolher)

    class Linha(context: Context) : RecyclerView.ViewHolder(LinearLayout(context)) {
        private val ui = SalaoUi(context)
        private val corpo = itemView as LinearLayout
        private val foto = ImageView(context)
        private val informacoes = ui.coluna()
        private val nome: TextView
        private val categoria: TextView
        private val preco: TextView

        init {
            corpo.orientation = LinearLayout.HORIZONTAL
            corpo.gravity = Gravity.CENTER_VERTICAL
            corpo.minimumHeight = ui.dp(96)
            corpo.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
            corpo.setBackgroundResource(R.drawable.kiora_surface_card)
            val feedback = TypedValue()
            if (context.theme.resolveAttribute(android.R.attr.selectableItemBackground, feedback, true) && feedback.resourceId != 0) {
                corpo.foreground = ContextCompat.getDrawable(context, feedback.resourceId)
            }
            corpo.layoutParams = RecyclerView.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(10) }
            corpo.isClickable = true
            corpo.isFocusable = true
            foto.scaleType = ImageView.ScaleType.CENTER_CROP
            foto.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            corpo.addView(foto, LinearLayout.LayoutParams(ui.dp(72), ui.dp(72)).apply { marginEnd = ui.dp(12) })
            corpo.addView(informacoes, LinearLayout.LayoutParams(0, -2, 1f))
            nome = ui.texto(informacoes, "", 16f).apply {
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            categoria = ui.texto(informacoes, "", 13f, R.color.kiora_text_secondary)
            preco = ui.texto(informacoes, "", 16f, R.color.kiora_gold)
            val seta = TextView(context).apply {
                text = "›"; textSize = 26f
                setTextColor(ContextCompat.getColor(context, R.color.kiora_gold))
                gravity = Gravity.CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            corpo.addView(seta, LinearLayout.LayoutParams(ui.dp(24), -2))
        }

        fun mostrar(produto: Produto, aoEscolher: (Produto) -> Unit) {
            nome.text = produto.nome
            categoria.text = OrganizacaoCardapio.categoria(produto)
            preco.text = ui.dinheiro(BigDecimal.valueOf(produto.preco))
            val url = produto.imagemUrl?.takeIf { it.isNotBlank() }?.let {
                if (it.startsWith("https://") || it.startsWith("http://")) it
                else ApiConfig.BASE_URL + it.trimStart('/')
            }
            foto.load(url) {
                placeholder(R.drawable.kiora_product_placeholder)
                error(R.drawable.kiora_product_placeholder)
            }
            corpo.setOnClickListener { aoEscolher(produto) }
        }
    }

    private object Diferencas : DiffUtil.ItemCallback<Produto>() {
        override fun areItemsTheSame(oldItem: Produto, newItem: Produto) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Produto, newItem: Produto) = oldItem == newItem
    }
}
