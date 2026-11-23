package com.example.appkiora.salao.ui

import android.content.Intent
import androidx.lifecycle.lifecycleScope
import com.example.appkiora.LoginActivity
import com.example.appkiora.MeuPerfilActivity
import com.example.appkiora.salao.data.UsuarioEquipe
import com.example.appkiora.sessao.SessaoApp
import kotlinx.coroutines.launch

class EquipeActivity : SalaoActivity() {
    override val titulo = "Minha área de trabalho"
    override fun permitido(u: UsuarioEquipe) = u.cargo in listOf("Administrador", "Gerente", "Garcom", "Portaria", "Cozinha")
    override suspend fun carregar() {
        val avisos = repository.avisos()
        conteudo.removeAllViews()
        ui.titulo(conteudo, "Olá, ${usuario.nome.substringBefore(' ')}.")
        ui.texto(conteudo, when (usuario.cargo) {
            "Portaria" -> "Receba os grupos, acompanhe a fila e confira as mesas. O garçom confirma a acomodação."
            "Garcom" -> "Acomode os clientes e acompanhe suas mesas, da primeira rodada à liberação."
            "Cozinha" -> "Veja os itens do salão e avise quando cada prato estiver pronto."
            else -> "Acompanhe recepção, mesas e cozinha. As comandas desta área pertencem ao salão."
        })
        val card = ui.card(conteudo)
        if (usuario.gestor || usuario.cargo == "Portaria") {
            ui.botao(card, "Portaria · reservas e fila", usuario.cargo == "Portaria") {
                startActivity(Intent(this, PortariaActivity::class.java))
            }
        }
        if (usuario.gestor || usuario.cargo == "Garcom") {
            ui.botao(card, "Garçom · mesas e comandas", usuario.cargo == "Garcom") {
                startActivity(Intent(this, MesasActivity::class.java))
            }
        }
        if (usuario.gestor || usuario.cargo == "Cozinha") {
            ui.botao(card, "Cozinha · preparo do salão", usuario.cargo == "Cozinha") {
                startActivity(Intent(this, CozinhaActivity::class.java))
            }
        }
        val fisicos = avisos.itens.filter { it.pedidoId == null }
        ui.botao(conteudo, "Avisos do salão${if (fisicos.any { it.naoLida }) " · há novidades" else ""}") {
            startActivity(Intent(this, AvisosActivity::class.java))
        }
        fisicos.filter { it.naoLida }.take(3).forEach { aviso ->
            val item = ui.card(conteudo); ui.titulo(item, aviso.titulo)
            ui.texto(item, aviso.mensagem)
            if (aviso.atendimentoId != null && (usuario.gestor || usuario.cargo == "Garcom")) {
                ui.botao(item, "Ver comanda") { ComandaActivity.abrir(this, aviso.atendimentoId) }
            }
        }
        ui.texto(conteudo, "Os avisos são consultados enquanto o app está aberto. Atualize esta tela para conferir novas mensagens.", 14f)
        ui.botao(conteudo, "Meus dados e segurança") { startActivity(Intent(this, MeuPerfilActivity::class.java)) }
        ui.botao(conteudo, "Sair deste aparelho") {
            val form = ui.coluna(); ui.texto(form, "Encerrar o acesso neste aparelho? Os demais aparelhos da conta continuam conectados.")
            formulario("Sair da conta", form, "Sair") { dialog ->
                lifecycleScope.launch {
                    dialog.getButton(-1).isEnabled = false
                    SessaoApp.sair(applicationContext)
                    startActivity(Intent(this@EquipeActivity, LoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }); finish()
                }
            }
        }
    }
}
