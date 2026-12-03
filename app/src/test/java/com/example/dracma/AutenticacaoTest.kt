package com.example.dracma

import data.ContaFirebase
import data.DadosPrestador
import data.PerfilCadastro
import data.RegrasAutenticacao
import data.ValidacaoCadastro
import data.mensagemErroFirebase
import model.Categoria
import model.Endereco
import org.junit.Assert.*
import org.junit.Test

class AutenticacaoTest {
    private val conta = ContaFirebase("uid-teste", "pessoa@example.org", true)

    @Test fun homeRequerPerfilPorUidEEmailVerificado() {
        val naoVerificada = conta.copy(emailVerificado = false)
        assertEquals(SessaoAuth.Verificar(naoVerificada), sessaoFirebase(naoVerificada, 42))
        assertEquals(SessaoAuth.Completar(conta), sessaoFirebase(conta, null))
        assertEquals(SessaoAuth.Ativa(42, conta.uid), sessaoFirebase(conta, 42))
    }

    @Test fun migracaoExigeSenhaLocalEmailVerificadoESemVinculoAnterior() {
        assertFalse(RegrasAutenticacao.podeMigrar(conta, conta.email, null, false))
        assertFalse(RegrasAutenticacao.podeMigrar(conta.copy(emailVerificado = false), conta.email, null, true))
        assertFalse(RegrasAutenticacao.podeMigrar(conta, "outro@example.org", null, true))
        assertFalse(RegrasAutenticacao.podeMigrar(conta, conta.email, "uid-anterior", true))
        assertTrue(RegrasAutenticacao.podeMigrar(conta, " PESSOA@example.org ", null, true))
    }

    @Test fun enderecoDeDemonstracaoNaoPodeMigrar() {
        val demo = conta.copy(email = "CLIENTE@email.com")
        assertFalse(RegrasAutenticacao.emailPermitido(demo.email))
        assertFalse(RegrasAutenticacao.podeMigrar(demo, demo.email, null, true))
    }

    @Test fun errosDeCredenciaisUsamMensagemGenerica() {
        assertEquals(mensagemErroFirebase("ERROR_USER_NOT_FOUND"), mensagemErroFirebase("ERROR_WRONG_PASSWORD"))
        assertEquals(mensagemErroFirebase("ERROR_WRONG_PASSWORD"), mensagemErroFirebase("ERROR_INVALID_CREDENTIAL"))
        assertNotEquals(mensagemErroFirebase("ERROR_WRONG_PASSWORD"), mensagemErroFirebase("ERROR_USER_DISABLED"))
    }

    @Test fun novaSenhaRespeitaMinimoEConfirmacao() {
        assertNotNull(ValidacaoCadastro.validarSenha("1234", "1234"))
        assertNotNull(ValidacaoCadastro.validarSenha("12345678", "12345679"))
        assertNull(ValidacaoCadastro.validarSenha("SenhaValida8", "SenhaValida8"))
    }

    @Test fun cadastroDePrestadorValidaPerfilECategorias() {
        val prestador = DadosPrestador("Descrição", listOf(Categoria.OUTROS), "Ajustes")
        val perfil = PerfilCadastro("Nome Teste", conta.email, "nome_teste", "62 99999-0000",
            Endereco("74000-000", "Rua A", "", "10", "Centro", "Goiânia", "GO"), "529.982.247-25", prestador)
        assertNull(perfil.validar())
        assertNotNull(perfil.copy(email = "invalido").validar())
        assertNotNull(perfil.copy(documento = "11111111111").validar())
        assertNotNull(perfil.copy(prestador = prestador.copy(categorias = emptyList())).validar())
        assertNotNull(perfil.copy(prestador = prestador.copy(areaOutros = "")).validar())
    }
}
