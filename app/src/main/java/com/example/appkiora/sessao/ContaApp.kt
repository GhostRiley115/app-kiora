package com.example.appkiora.sessao

import com.google.gson.JsonObject
import java.io.IOException

/** Conta confirmada pelo endpoint de perfil, nunca inferida de um JWT não verificado. */
data class ContaApp(val id: Int, val nome: String, val email: String, val cargo: CargoApp) {
    companion object {
        fun doJson(usuario: JsonObject): ContaApp {
            fun texto(campo: String): String = runCatching {
                usuario.get(campo)?.takeUnless { it.isJsonNull }?.asString.orEmpty()
            }.getOrDefault("")
            fun inteiro(campo: String): Int? = runCatching {
                val valor = usuario.get(campo)?.asJsonPrimitive ?: return@runCatching null
                if (!valor.isNumber) return@runCatching null
                valor.asBigDecimal.intValueExact()
            }.getOrNull()
            val id = inteiro("id")
            val codigo = inteiro("tipo")
            val ativo = runCatching { usuario.get("ativo").asBoolean }.getOrNull()
            if (ativo == false) throw SessaoExpiradaException("Esta conta está desativada.")
            if (ativo != true || id == null || id <= 0 || texto("nome").isBlank()) {
                throw IOException("O servidor retornou um perfil incompleto. Tente novamente.")
            }
            val cargo = codigo?.let(CargoApp::porCodigo)
                ?: throw IOException("O cargo desta conta não é reconhecido nesta versão do aplicativo.")
            return ContaApp(id, texto("nome"), texto("email"), cargo)
        }
    }
}

class SessaoExpiradaException(mensagem: String = "Sua sessão expirou. Entre novamente.") : IOException(mensagem)
