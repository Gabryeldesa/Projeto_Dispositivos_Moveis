package data

import model.Endereco

internal fun emailNormalizado(email: String): String = email.trim().lowercase()

internal object ValidacaoCadastro {
    private val email = Regex("[a-zA-Z0-9_%+\\-]+(?:\\.[a-zA-Z0-9_%+\\-]+)*@(?:[a-zA-Z0-9](?:[a-zA-Z0-9\\-]*[a-zA-Z0-9])?\\.)+[a-zA-Z]{2,63}")
    private val nomeUsuario = Regex("[\\p{L}0-9._-]{3,40}")
    private val telefone = Regex("(?:\\+55[ .-]?)?(?:\\([1-9][0-9]\\)|[1-9][0-9])[ .-]?[0-9]{4,5}[ .-]?[0-9]{4}")
    private val cep = Regex("[0-9]{5}-?[0-9]{3}")
    private val estados = setOf(
        "AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT", "MS", "MG", "PA",
        "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO"
    )

    fun emailValido(valor: String): Boolean =
        valor.trim().let { it.length <= 254 && email.matches(it) }

    fun validarSenha(senha: String, confirmacao: String): String? = when {
        senha.length !in 8..128 || senha.isBlank() -> "Use uma senha de 8 a 128 caracteres"
        senha != confirmacao -> "As senhas não conferem"
        else -> null
    }

    fun validar(
        nome: String, email: String, usuario: String, telefone: String, endereco: Endereco,
        documento: String, prestador: Boolean, senha: String, confirmacao: String
    ): String? = validarPerfil(nome, email, usuario, telefone, endereco, documento, prestador)
        ?: validarSenha(senha, confirmacao)

    fun validarPerfil(
        nome: String, email: String, usuario: String, telefone: String, endereco: Endereco,
        documento: String, prestador: Boolean
    ): String? = when {
        nome.trim().length !in 2..100 -> "Informe um nome válido"
        !emailValido(email) -> "Digite um e-mail válido"
        !nomeUsuario.matches(usuario.trim()) -> "Use de 3 a 40 letras, números, pontos, hífens ou sublinhados no nome de usuário"
        !this.telefone.matches(telefone.trim()) -> "Informe um telefone válido com DDD"
        !documentoValido(documento, prestador) -> if (prestador) "Informe um CPF ou CNPJ válido" else "Informe um CPF válido"
        !cep.matches(endereco.cep.trim()) -> "Informe um CEP válido"
        listOf(endereco.rua, endereco.numero, endereco.bairro, endereco.cidade).any { it.isBlank() } ->
            "Preencha o endereço completo"
        endereco.estado.trim().uppercase() !in estados -> "Informe uma UF válida"
        else -> null
    }

    private fun documentoValido(texto: String, prestador: Boolean): Boolean {
        if (texto.any { it !in "0123456789.-/ " }) return false
        val numeros = texto.filter { it in '0'..'9' }.map { it.digitToInt() }
        if (numeros.distinct().size <= 1) return false
        return when {
            numeros.size == 11 -> {
                fun digito(tamanho: Int): Int {
                    val resto = numeros.take(tamanho).mapIndexed { i, n -> n * (tamanho + 1 - i) }.sum() % 11
                    return if (resto < 2) 0 else 11 - resto
                }
                digito(9) == numeros[9] && digito(10) == numeros[10]
            }
            prestador && numeros.size == 14 -> {
                fun digito(pesos: List<Int>): Int {
                    val resto = numeros.zip(pesos) { n, peso -> n * peso }.sum() % 11
                    return if (resto < 2) 0 else 11 - resto
                }
                digito(listOf(5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2)) == numeros[12] &&
                    digito(listOf(6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2)) == numeros[13]
            }
            else -> false
        }
    }
}
