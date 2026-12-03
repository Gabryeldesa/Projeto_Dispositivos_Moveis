package data

import model.Categoria
import model.Endereco

internal data class PerfilCadastro(
    val nome: String,
    val email: String,
    val nomeUsuario: String,
    val telefone: String,
    val endereco: Endereco,
    val documento: String,
    val prestador: DadosPrestador? = null
) {
    fun validar(): String? = ValidacaoCadastro.validarPerfil(
        nome, email, nomeUsuario, telefone, endereco, documento, prestador != null
    ) ?: prestador?.validar()
}

internal data class DadosPrestador(
    val descricao: String,
    val categorias: List<Categoria>,
    val areaOutros: String
) {
    fun validar(): String? = when {
        descricao.isBlank() -> "Escreva uma breve descrição da empresa"
        categorias.isEmpty() -> "Escolha ao menos uma área de atuação"
        Categoria.OUTROS in categorias && areaOutros.isBlank() -> "Descreva sua área de atuação em Outros"
        else -> null
    }
}
