
package com.example.appkiora

import android.content.Context
import android.app.NotificationManager

/**
 * Armazena e recupera o token JWT recebido da API.
 */
class TokenManager(context: Context) {

    private val contexto = context.applicationContext

    private val preferencias = context.getSharedPreferences(
        "kiora_autenticacao",
        Context.MODE_PRIVATE
    )

    fun salvarToken(token: String) {
        preferencias.edit()
            .putString("token_jwt", token)
            .apply()
    }

    fun obterToken(): String? {
        return preferencias.getString("token_jwt", null)
    }

    fun limparToken() {
        preferencias.edit()
            .remove("token_jwt")
            .apply()
        // Não mantém avisos vinculados à conta anterior em aparelhos compartilhados.
        contexto.getSharedPreferences("kiora_notificacoes_reservas", Context.MODE_PRIVATE)
            .edit().putBoolean("notificacoes_ativas", false).apply()
        contexto.getSharedPreferences("kiora_fcm", Context.MODE_PRIVATE)
            .edit().remove("token_registrado").apply()
        contexto.getSystemService(NotificationManager::class.java)?.cancelAll()
    }
}
