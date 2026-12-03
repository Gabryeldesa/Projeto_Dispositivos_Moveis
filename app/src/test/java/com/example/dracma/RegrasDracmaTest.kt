package com.example.dracma

import data.ValidacaoCadastro
import model.Categoria
import model.Dinheiro
import model.Endereco
import model.criarServico
import model.agendamentoNaoPassou
import model.dataValida
import model.horaValida
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

class RegrasDracmaTest {
    private val endereco = Endereco("74000-000", "Rua A", "", "10", "Centro", "Goiânia", "GO")

    @Test
    fun cadastroValidaDocumentoContatoEnderecoESenha() {
        fun validar(email: String = "teste@example.com", cpf: String = "529.982.247-25",
            telefone: String = "(62) 99999-0000", senha: String = "minhaSenha8",
            confirmacao: String = senha, local: Endereco = endereco
        ): String? = ValidacaoCadastro.validar(
            "Pessoa Teste", email, "pessoa_teste", telefone, local, cpf, false, senha, confirmacao
        )

        assertNull(validar())
        assertNotNull(validar(email = "nome@site."))
        assertNotNull(validar(cpf = "111.111.111-11"))
        assertNotNull(validar(cpf = "529.982.247-24"))
        assertNotNull(validar(telefone = "62"))
        assertNotNull(validar(senha = "1234"))
        assertNotNull(validar(confirmacao = "diferente"))
        assertNotNull(validar(local = Endereco("123", "Rua A", "", "10", "Centro", "Goiânia", "XX")))
        assertNull(ValidacaoCadastro.validar(
            "Empresa Teste", "empresa@example.com", "empresa_teste", "62 99999-0000",
            endereco, "04.252.011/0001-10", true, "senhaDaEmpresa8", "senhaDaEmpresa8"
        ))
    }

    @Test
    fun precosValidamEntradaECashbackArredondaEmCentavos() {
        assertEquals(10_053L, Dinheiro.lerPreco("100,53")!!)
        assertEquals(10_053L, Dinheiro.lerPreco("100.53")!!)
        for (invalido in listOf("NaN", "Infinity", "-0,01", "0", "1.001", "1e4", "10000000000")) {
            assertNull(invalido, Dinheiro.lerPreco(invalido))
        }
        for (invalido in listOf(Double.NaN, Double.POSITIVE_INFINITY, -1.0)) {
            assertNull(Dinheiro.centavos(invalido))
        }
        assertEquals(0.01, criarServico("Teste", Categoria.ENCANACAO, 0.10).calcularCashback(), 0.0)
        assertEquals(6.03, criarServico("Teste", Categoria.ELETRICISTA, 100.53).calcularCashback(), 0.0)
        assertEquals(6.04, criarServico("Teste", Categoria.ELETRICISTA, 100.53).calcularCashback(0.01), 0.0)
    }

    @Test
    fun agendamentoComparaInstanteNoFusoLocal() {
        val agora = GregorianCalendar(TimeZone.getTimeZone("America/Sao_Paulo")).apply {
            clear()
            set(2028, Calendar.MARCH, 1, 0, 0)
        }
        assertFalse(agendamentoNaoPassou("29022028", "2359", agora))
        assertTrue(agendamentoNaoPassou("01032028", "0000", agora))
        agora.add(Calendar.MILLISECOND, 1)
        assertFalse(agendamentoNaoPassou("01032028", "0000", agora))
        assertTrue(agendamentoNaoPassou("01032028", "0001", agora))
        assertFalse(agendamentoNaoPassou("29022027", "1430", agora))
        assertFalse(agendamentoNaoPassou("02032028", "2400", agora))
    }

    @Test
    fun agendamentoValidaCalendarioEHorario() {
        assertTrue(dataValida("29022028"))
        assertFalse(dataValida("29022027"))
        assertFalse(dataValida("0102abc1"))
        assertTrue(horaValida("2359"))
        assertFalse(horaValida("2400"))
    }
}
