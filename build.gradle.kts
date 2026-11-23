plugins {
    alias(libs.plugins.android.application) apply false

    // Google Services / Firebase: declarado na raiz, aplicado no modulo app.
    id("com.google.gms.google-services") version "4.6.0" apply false
}

// Configuração opcional deste computador. Mantém os arquivos gerados fora de
// pastas sincronizadas, evitando cópias conflitantes durante a compilação.
// Sem kiora.local.properties, o projeto usa os diretórios build convencionais.
val configuracaoLocalKiora = java.util.Properties().apply {
    val conteudo = providers.fileContents(
        layout.projectDirectory.file("kiora.local.properties")
    ).asText.orNull
    if (conteudo != null) load(conteudo.reader())
}

configuracaoLocalKiora.getProperty("build.root")?.trim()
    ?.takeIf { it.isNotEmpty() }?.let { caminho ->
        val raizSaidas = java.io.File(caminho).canonicalFile
        val raizCodigo = rootDir.canonicalFile.toPath()
        require(java.io.File(caminho).isAbsolute && raizSaidas.parentFile != null &&
            !raizCodigo.startsWith(raizSaidas.toPath()) &&
            !raizSaidas.toPath().startsWith(raizCodigo)) {
            "build.root precisa ser um diretório absoluto separado do código do projeto."
        }
        allprojects {
            val modulo = if (path == ":") "root" else path.removePrefix(":").replace(':', '/')
            layout.buildDirectory.set(raizSaidas.resolve(modulo))
        }
    }
