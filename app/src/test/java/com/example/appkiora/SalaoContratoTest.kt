package com.example.appkiora

import com.example.appkiora.salao.data.*
import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class SalaoContratoTest {
    @Test fun valoresDaComandaMantemCentavosSemPontoFlutuante() {
        val dado = Gson().fromJson("""{"id":"a","mesaId":1,"mesa":"Mesa 1","nomeGrupo":"Grupo","pessoas":2,"garcomId":3,"garcom":"Equipe","situacao":0,"abertoEmUtc":"2026-11-23T12:00:00Z","versao":"b","subtotal":0.30,"desconto":0.10,"total":0.20,"itens":[],"historico":[],"pagamentos":[]}""", ComandaDetalhes::class.java)
        assertEquals(BigDecimal("0.20"), dado.total)
        assertEquals(0, dado.subtotal.subtract(dado.desconto).compareTo(dado.total))
    }
    @Test fun protocoloDoSalaoNuncaAceitaRotaDeDelivery() {
        assertFalse(SalaoRepository.rotasPermitidas.any { it.contains("pedidos") || it.contains("pagamento") || it.startsWith("http") })
        assertTrue(SalaoRepository.rotasPermitidas.contains("api/salao/rodadas"))
        assertTrue(SalaoRepository.rotasPermitidas.contains("api/salao/comandas/liberar"))
    }
    @Test fun cargoDePortariaNaoOperaComanda() {
        assertFalse(TextosSalao.podeOperar(UsuarioEquipe(1,"Portaria","Portaria",false)))
        assertTrue(TextosSalao.podeOperar(UsuarioEquipe(2,"Garçom","Garcom",false)))
        assertTrue(TextosSalao.podeOperar(UsuarioEquipe(3,"Admin","Administrador",true)))
    }
}
