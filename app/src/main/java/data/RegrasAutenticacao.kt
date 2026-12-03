package data

internal data class ContaFirebase(val uid: String, val email: String, val emailVerificado: Boolean)

internal object RegrasAutenticacao {
    private val emailsDemonstracao = setOf(
        "cliente@email.com", "hidraulica@email.com", "eletro@email.com",
        "bella@email.com", "limpatudo@email.com", "obracerta@email.com"
    )

    fun emailPermitido(email: String): Boolean = emailNormalizado(email) !in emailsDemonstracao

    fun podeMigrar(
        conta: ContaFirebase, emailLocal: String, uidLocal: String?, credencialConfirmada: Boolean
    ): Boolean = conta.uid.isNotBlank() && uidLocal == null && credencialConfirmada &&
        conta.emailVerificado && emailPermitido(conta.email) &&
        emailNormalizado(conta.email) == emailNormalizado(emailLocal)
}
