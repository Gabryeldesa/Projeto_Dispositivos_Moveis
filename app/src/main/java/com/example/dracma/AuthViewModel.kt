package com.example.dracma

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import data.ContaFirebase
import data.FirebaseAuthRepository
import data.PerfilCadastro
import data.RegrasAutenticacao
import data.Repositorio
import data.ValidacaoCadastro
import data.emailNormalizado
import data.mensagemAutenticacao
import data.salvarComFoto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val _estado = MutableStateFlow(EstadoAutenticacao())
    val estado = _estado.asStateFlow()
    val modoLocal = BuildConfig.DEBUG && !BuildConfig.FIREBASE_ATIVO
    private val firebase = if (BuildConfig.FIREBASE_ATIVO) FirebaseAuthRepository.abrir() else null
    private var pararObservacao: (() -> Unit)? = null
    @Volatile private var saidaPendente = false

    fun revalidar() {
        if (modoLocal) {
            if (_estado.value.sessao == SessaoAuth.Inicializando) operar {
                Repositorio.sair()
                publicar(SessaoAuth.Entrada)
            }
            return
        }
        val auth = firebase ?: run {
            publicar(SessaoAuth.Indisponivel)
            return
        }
        if (pararObservacao == null) {
            pararObservacao = auth.observarSessao {
                if (contaMudou(auth)) {
                    bloquearAcesso()
                    if (!_estado.value.ocupada) revalidar()
                }
            }
        }
        if (_estado.value.sessao == SessaoAuth.Entrada && auth.contaAtual() == null) return
        if (_estado.value.ocupada) return
        bloquearAcesso()
        operar { validarSessao(auth) }
    }

    fun entrar(email: String, senha: String) = operar {
        if (senha.isBlank() || email.isBlank()) return@operar falha("Preencha e-mail e senha.")
        if (modoLocal) {
            val usuario = Repositorio.login(email, senha)
            if (saidaPendente) return@operar
            if (usuario == null) falha("E-mail ou senha incorretos.")
            else publicar(SessaoAuth.Ativa(usuario.id))
            return@operar
        }
        if (!validarEmailFirebase(email)) return@operar
        val auth = requireNotNull(firebase)
        auth.entrar(emailNormalizado(email), senha)
        validarSessao(auth)
    }

    fun cadastrar(perfil: PerfilCadastro, senha: String, confirmacao: String, foto: Uri?) = operar {
        perfil.validar()?.let { return@operar falha(it) }
        if (_estado.value.sessao !is SessaoAuth.Completar) {
            ValidacaoCadastro.validarSenha(senha, confirmacao)?.let { return@operar falha(it) }
        }
        if (modoLocal) {
            val erro = salvarComFoto(getApplication(), foto) {
                Repositorio.cadastrarLocal(perfil, senha, confirmacao, it)
            }
            if (erro != null) falha(erro)
            else _estado.update { it.copy(cadastroLocalConcluido = true) }
            return@operar
        }
        if (!validarEmailFirebase(perfil.email)) return@operar
        val auth = requireNotNull(firebase)
        val sessao = _estado.value.sessao
        val conta = if (sessao is SessaoAuth.Completar) {
            val atual = validarParaAcao(auth, sessao.conta.uid) ?: return@operar
            if (!atual.emailVerificado) return@operar atualizarPerfil(atual)
            atual
        } else {
            if (Repositorio.temPerfilLocal(perfil.email)) {
                return@operar falha("Já existe um perfil local para este e-mail. Use a opção Migrar conta local.")
            }
            auth.criar(emailNormalizado(perfil.email), senha)
        }
        val erro = salvarComFoto(getApplication(), foto) {
            Repositorio.cadastrarFirebase(perfil, conta, it) {
                !saidaPendente && auth.contaAtual()?.uid == conta.uid
            }
        }
        atualizarPerfil(conta)
        if (erro != null && _estado.value.sessao !is SessaoAuth.Ativa) {
            falha("$erro Entre com a mesma conta para completar o perfil.")
        }
    }

    fun criarContaParaMigracao(email: String, senhaLocal: String, novaSenha: String, confirmacao: String) = operar {
        if (!validarEmailFirebase(email)) return@operar
        ValidacaoCadastro.validarSenha(novaSenha, confirmacao)?.let { return@operar falha(it) }
        if (!Repositorio.comprovarCredencialLegada(email, senhaLocal)) {
            return@operar falha("Perfil local ou senha local inválidos.")
        }
        val conta = requireNotNull(firebase).criar(emailNormalizado(email), novaSenha)
        atualizarPerfil(conta)
    }

    fun vincularPerfil(senhaLocal: String) = operar {
        val sessao = _estado.value.sessao as? SessaoAuth.Completar ?: return@operar
        val auth = requireNotNull(firebase)
        val conta = validarParaAcao(auth, sessao.conta.uid) ?: return@operar
        val erro = Repositorio.vincularContaLegada(conta, senhaLocal) {
            val atual = auth.contaAtual()
            !saidaPendente && atual?.uid == conta.uid && atual.emailVerificado
        }
        atualizarPerfil(conta)
        if (erro != null && _estado.value.sessao !is SessaoAuth.Ativa) falha(erro)
    }

    fun recuperarSenha(email: String) = operar {
        if (!ValidacaoCadastro.emailValido(email)) return@operar falha("Digite um e-mail válido.")
        val auth = requireNotNull(firebase)
        if (RegrasAutenticacao.emailPermitido(email)) auth.recuperarSenha(emailNormalizado(email))
        aviso("Se houver uma conta para esse e-mail, você receberá o link para redefinir a senha.")
    }

    fun enviarVerificacao() = operar {
        val sessao = _estado.value.sessao as? SessaoAuth.Verificar ?: return@operar
        val auth = requireNotNull(firebase)
        val conta = validarParaAcao(auth, sessao.conta.uid) ?: return@operar
        if (conta.emailVerificado) return@operar atualizarPerfil(conta)
        if (!validarEmailFirebase(conta.email)) return@operar
        auth.enviarVerificacao(conta.uid)
        aviso("Link de verificação enviado. Confira sua caixa de entrada e o spam.")
    }

    fun confirmarVerificacao() = operar {
        validarSessao(requireNotNull(firebase))
        if (_estado.value.sessao is SessaoAuth.Verificar) falha("O e-mail ainda não foi verificado.")
    }

    fun sair() {
        bloquearAcesso()
        if (_estado.value.ocupada) {
            // Uma Task em andamento pode restaurar a sessão. Repetimos a saída ao concluí-la.
            saidaPendente = true
            firebase?.sair()
        } else {
            operar { concluirSaida() }
        }
    }

    private suspend fun concluirSaida() {
        firebase?.sair()
        Repositorio.sair()
        publicar(SessaoAuth.Entrada)
    }

    private fun contaMudou(auth: FirebaseAuthRepository): Boolean {
        val uid = when (val sessao = _estado.value.sessao) {
            is SessaoAuth.Ativa -> sessao.firebaseUid
            is SessaoAuth.Verificar -> sessao.conta.uid
            is SessaoAuth.Completar -> sessao.conta.uid
            else -> null
        }
        return uid != null && auth.contaAtual()?.uid != uid
    }

    private fun bloquearAcesso() {
        Repositorio.bloquearSessao()
        publicar(SessaoAuth.Revalidando)
    }

    fun limparMensagens() {
        _estado.update { it.copy(erro = null, aviso = null, cadastroLocalConcluido = false) }
    }

    private fun validarEmailFirebase(email: String): Boolean {
        val erro = when {
            !ValidacaoCadastro.emailValido(email) -> "Digite um e-mail válido."
            !RegrasAutenticacao.emailPermitido(email) -> "Use um e-mail pessoal. Este endereço pertence à demonstração."
            else -> return true
        }
        falha(erro)
        return false
    }

    private suspend fun validarParaAcao(auth: FirebaseAuthRepository, uid: String): ContaFirebase? {
        val conta = auth.validarSessao()
        if (!saidaPendente && conta?.uid == uid) return conta
        Repositorio.sair()
        publicarSeSessaoMudou(auth)
        falha("A sessão foi alterada. Entre novamente.")
        return null
    }

    private suspend fun validarSessao(auth: FirebaseAuthRepository) {
        val conta = try {
            auth.validarSessao()
        } catch (erro: CancellationException) {
            throw erro
        } catch (erro: FirebaseAuthInvalidUserException) {
            throw erro
        } catch (erro: Exception) {
            Repositorio.sair()
            publicar(SessaoAuth.Revalidar)
            throw erro
        }
        if (conta == null) {
            Repositorio.sair()
            publicarSeSessaoMudou(auth)
        } else {
            atualizarPerfil(conta)
        }
    }

    private fun publicarSeSessaoMudou(auth: FirebaseAuthRepository) {
        publicar(if (auth.contaAtual() == null) SessaoAuth.Entrada else SessaoAuth.Revalidar)
    }

    private suspend fun atualizarPerfil(conta: ContaFirebase) {
        val auth = requireNotNull(firebase)
        if (saidaPendente || auth.contaAtual()?.uid != conta.uid) {
            Repositorio.sair()
            publicarSeSessaoMudou(auth)
            return
        }
        val usuario = if (conta.emailVerificado) Repositorio.ativarFirebase(conta.uid) {
            val atual = auth.contaAtual()
            atual?.uid == conta.uid && atual.emailVerificado
        } else {
            Repositorio.sair()
            null
        }
        if (saidaPendente || auth.contaAtual()?.uid != conta.uid) {
            Repositorio.sair()
            publicarSeSessaoMudou(auth)
        } else {
            publicar(sessaoFirebase(conta, usuario?.id))
        }
    }

    private fun publicar(sessao: SessaoAuth) {
        _estado.update { it.copy(sessao = sessao) }
    }

    private fun falha(texto: String) {
        _estado.update { it.copy(erro = texto) }
    }

    private fun aviso(texto: String) {
        _estado.update { it.copy(aviso = texto) }
    }

    private fun operar(acao: suspend () -> Unit) {
        if (_estado.value.ocupada) return
        _estado.update { it.copy(ocupada = true, erro = null, aviso = null, cadastroLocalConcluido = false) }
        viewModelScope.launch {
            val uidInicial = firebase?.contaAtual()?.uid
            try {
                acao()
            } catch (erro: CancellationException) {
                throw erro
            } catch (erro: Exception) {
                if (saidaPendente) return@launch
                val auth = firebase
                val conta = auth?.contaAtual()
                val codigoErroUsuario = (erro as? FirebaseAuthInvalidUserException)?.errorCode
                val contaTrocada = uidInicial != null && conta != null && conta.uid != uidInicial
                val sessaoInvalidada = codigoErroUsuario != null &&
                    (conta != null || _estado.value.sessao != SessaoAuth.Entrada)
                if (contaTrocada) {
                    Repositorio.sair()
                    publicar(SessaoAuth.Revalidar)
                    falha("A sessão foi alterada. Confirme sua conta e tente novamente.")
                    return@launch
                }
                if (sessaoInvalidada) {
                    auth?.sair()
                    Repositorio.sair()
                    publicar(SessaoAuth.Entrada)
                } else if (conta != null && (_estado.value.sessao == SessaoAuth.Entrada ||
                        _estado.value.sessao == SessaoAuth.Inicializando ||
                        _estado.value.sessao == SessaoAuth.Revalidando ||
                        _estado.value.sessao is SessaoAuth.Ativa)
                ) {
                    Repositorio.sair()
                    publicar(SessaoAuth.Revalidar)
                } else if (_estado.value.sessao == SessaoAuth.Inicializando) {
                    publicar(SessaoAuth.Entrada)
                }
                falha(if (sessaoInvalidada && codigoErroUsuario == "ERROR_USER_NOT_FOUND"
                ) "Sua sessão deixou de ser válida. Entre novamente."
                else mensagemAutenticacao(erro))
            } finally {
                if (saidaPendente) {
                    saidaPendente = false
                    concluirSaida()
                } else if (_estado.value.sessao == SessaoAuth.Revalidando ||
                    (firebase != null && contaMudou(firebase))
                ) {
                    Repositorio.sair()
                    if (firebase == null) publicar(SessaoAuth.Entrada)
                    else publicarSeSessaoMudou(firebase)
                }
                _estado.update { it.copy(ocupada = false) }
            }
        }
    }

    override fun onCleared() {
        pararObservacao?.invoke()
    }
}
