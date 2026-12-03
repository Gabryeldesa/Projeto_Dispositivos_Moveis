package data

internal data class CampoEndereco(val valor: String = "", val automatico: Boolean = false) {
    fun limparAutomatico(): CampoEndereco = if (automatico) CampoEndereco() else this

    fun preencherViaCep(sugestao: String): CampoEndereco =
        if (sugestao.isNotBlank() && (valor.isBlank() || automatico)) CampoEndereco(sugestao, true) else this
}

internal data class EnderecoCadastro(
    val cep: String = "",
    val rua: CampoEndereco = CampoEndereco(),
    val bairro: CampoEndereco = CampoEndereco(),
    val cidade: CampoEndereco = CampoEndereco(),
    val estado: CampoEndereco = CampoEndereco()
) {
    fun alterarCep(novoCep: String): EnderecoCadastro {
        if (normalizarCep(cep) == normalizarCep(novoCep)) return copy(cep = novoCep)
        return copy(
            cep = novoCep,
            rua = rua.limparAutomatico(),
            bairro = bairro.limparAutomatico(),
            cidade = cidade.limparAutomatico(),
            estado = estado.limparAutomatico()
        )
    }

    fun aplicarConsulta(cepConsultado: String, campos: CamposCep): EnderecoCadastro {
        if (normalizarCep(cep) != cepConsultado) return this
        return copy(
            rua = rua.preencherViaCep(campos.rua),
            bairro = bairro.preencherViaCep(campos.bairro),
            cidade = cidade.preencherViaCep(campos.cidade),
            estado = estado.preencherViaCep(campos.estado)
        )
    }
}
