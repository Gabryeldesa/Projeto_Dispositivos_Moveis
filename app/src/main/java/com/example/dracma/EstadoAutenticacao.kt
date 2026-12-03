package com.example.dracma

import data.ContaFirebase

internal sealed interface SessaoAuth {
    data object Inicializando : SessaoAuth
    data object Indisponivel : SessaoAuth
    data object Entrada : SessaoAuth
    data object Revalidando : SessaoAuth
    data object Revalidar : SessaoAuth
    data class Verificar(val conta: ContaFirebase) : SessaoAuth
    data class Completar(val conta: ContaFirebase) : SessaoAuth
    data class Ativa(val usuarioId: Int, val firebaseUid: String? = null) : SessaoAuth
}

internal fun sessaoFirebase(conta: ContaFirebase, usuarioId: Int?): SessaoAuth = when {
    !conta.emailVerificado -> SessaoAuth.Verificar(conta)
    usuarioId == null -> SessaoAuth.Completar(conta)
    else -> SessaoAuth.Ativa(usuarioId, conta.uid)
}

internal data class EstadoAutenticacao(
    val sessao: SessaoAuth = SessaoAuth.Inicializando,
    val ocupada: Boolean = false,
    val erro: String? = null,
    val aviso: String? = null,
    val cadastroLocalConcluido: Boolean = false
)
