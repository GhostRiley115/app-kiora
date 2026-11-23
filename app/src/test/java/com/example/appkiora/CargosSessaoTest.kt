package com.example.appkiora

import com.example.appkiora.sessao.*
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class CargosSessaoTest {
    private fun perfil(cargo: Int, ativo: Boolean = true) = JsonParser.parseString(
        """{"id":7,"nome":"Equipe Teste","email":"teste@kiora.test","ativo":$ativo,"tipo":$cargo}""").asJsonObject
    @Test fun cargosDoContratoSaoDistintosSemTransformarFuncionarioEmCliente() {
        assertEquals(CargoApp.PORTARIA, ContaApp.doJson(perfil(4)).cargo)
        assertEquals(CargoApp.GARCOM, ContaApp.doJson(perfil(3)).cargo)
        assertFalse(ContaApp.doJson(perfil(0)).cargo.ehEquipe)
        assertTrue(ContaApp.doJson(perfil(1)).cargo.gestor)
        assertTrue(ContaApp.doJson(perfil(2)).cargo.gestor)
        assertFalse(ContaApp.doJson(perfil(4)).cargo.gestor)
    }
    @Test fun perfilDesconhecidoOuDesativadoNaoGanhaUmaAreaPorPadrao() {
        assertTrue(runCatching { ContaApp.doJson(perfil(99)) }.isFailure)
        assertTrue(runCatching { ContaApp.doJson(perfil(3, false)) }.exceptionOrNull() is SessaoExpiradaException)
        val incompleto=perfil(0).apply { remove("ativo") }
        assertTrue(runCatching { ContaApp.doJson(incompleto) }.isFailure)
    }
}
