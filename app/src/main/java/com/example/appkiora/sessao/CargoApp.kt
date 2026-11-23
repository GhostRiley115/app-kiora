package com.example.appkiora.sessao

/** Os códigos fazem parte do contrato publicado pela API, sem criar permissões locais. */
enum class CargoApp(val codigo: Int, val rotulo: String) {
    CLIENTE(0, "Cliente"),
    ADMINISTRADOR(1, "Administrador"),
    GERENTE(2, "Gerente"),
    GARCOM(3, "Garçom"),
    PORTARIA(4, "Portaria"),
    COZINHA(5, "Cozinha");

    val ehEquipe: Boolean get() = this != CLIENTE
    val gestor: Boolean get() = this == ADMINISTRADOR || this == GERENTE

    companion object {
        fun porCodigo(codigo: Int): CargoApp? = entries.firstOrNull { it.codigo == codigo }
    }
}
