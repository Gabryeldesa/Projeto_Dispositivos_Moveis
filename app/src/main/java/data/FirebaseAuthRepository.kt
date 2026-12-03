package data

import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.tasks.await

internal class FirebaseAuthRepository private constructor(private val auth: FirebaseAuth) {
    fun contaAtual(): ContaFirebase? = auth.currentUser?.conta()

    suspend fun criar(email: String, senha: String): ContaFirebase =
        auth.createUserWithEmailAndPassword(email, senha).await().user?.conta()
            ?: error("O Firebase não retornou a conta criada.")

    suspend fun entrar(email: String, senha: String) {
        auth.signInWithEmailAndPassword(email, senha).await()
    }

    suspend fun validarSessao(): ContaFirebase? {
        val usuario = auth.currentUser ?: return null
        try {
            usuario.reload().await()
            val atualizado = auth.currentUser?.takeIf { it.uid == usuario.uid } ?: return null
            atualizado.getIdToken(true).await()
            return auth.currentUser?.takeIf { it.uid == usuario.uid }?.conta()
        } catch (erro: FirebaseAuthInvalidUserException) {
            val uidAtual = auth.currentUser?.uid
            if (uidAtual != null && uidAtual != usuario.uid) return null
            throw erro
        }
    }

    suspend fun enviarVerificacao(uid: String) {
        val usuario = auth.currentUser?.takeIf { it.uid == uid }
            ?: error("A sessão foi alterada.")
        usuario.sendEmailVerification().await()
    }

    suspend fun recuperarSenha(email: String) {
        try {
            auth.sendPasswordResetEmail(email).await()
        } catch (erro: FirebaseAuthInvalidUserException) {
            if (erro.errorCode !in setOf("ERROR_USER_NOT_FOUND", "ERROR_USER_DISABLED")) throw erro
        }
    }

    fun sair() = auth.signOut()

    fun observarSessao(aoMudar: () -> Unit): () -> Unit {
        val listener = FirebaseAuth.IdTokenListener { aoMudar() }
        auth.addIdTokenListener(listener)
        return { auth.removeIdTokenListener(listener) }
    }

    private fun FirebaseUser.conta() = ContaFirebase(uid, email.orEmpty(), isEmailVerified)

    companion object {
        fun abrir(): FirebaseAuthRepository? = try {
            FirebaseAuthRepository(FirebaseAuth.getInstance(FirebaseApp.getInstance()).apply {
                setLanguageCode("pt-BR")
            })
        } catch (_: IllegalStateException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

internal fun mensagemAutenticacao(erro: Exception): String = when (erro) {
    is FirebaseNetworkException -> "Sem conexão com o Firebase. Verifique sua internet e tente novamente."
    is FirebaseTooManyRequestsException -> "Muitas tentativas. Aguarde um momento e tente novamente."
    is FirebaseAuthException -> mensagemErroFirebase(erro.errorCode)
    else -> "Não foi possível concluir a operação. Tente novamente."
}

internal fun mensagemErroFirebase(codigo: String): String = when (codigo) {
    "ERROR_INVALID_EMAIL" -> "Digite um e-mail válido."
    "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND", "ERROR_INVALID_LOGIN_CREDENTIALS" ->
        "E-mail ou senha incorretos."
    "ERROR_WEAK_PASSWORD" -> "A senha não atende aos requisitos de segurança."
    "ERROR_EMAIL_ALREADY_IN_USE", "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
        "Este e-mail já está cadastrado. Entre com sua conta ou redefina sua senha."
    "ERROR_USER_DISABLED" -> "Esta conta foi desativada."
    "ERROR_USER_TOKEN_EXPIRED", "ERROR_INVALID_USER_TOKEN", "ERROR_REQUIRES_RECENT_LOGIN" ->
        "Sua sessão expirou ou foi revogada. Entre novamente."
    "ERROR_OPERATION_NOT_ALLOWED", "ERROR_API_NOT_AVAILABLE", "ERROR_INVALID_API_KEY", "ERROR_APP_NOT_AUTHORIZED" ->
        "O Firebase Authentication não está configurado corretamente."
    else -> "Não foi possível concluir a autenticação. Tente novamente."
}
