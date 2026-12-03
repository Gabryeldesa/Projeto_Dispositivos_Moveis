package com.example.dracma

import com.example.dracma.ui.imagemDemonstracao
import com.example.dracma.ui.imagemExibidaDoAnuncio
import data.CampoEndereco
import data.CamposCep
import data.EnderecoCadastro
import model.Categoria
import org.junit.Assert.*
import org.junit.Test

class EnderecoCadastroTest {
    private val respostaA = CamposCep("Praça da Sé", "Sé", "São Paulo", "SP")
    private val respostaB = CamposCep("Rua das Flores", "", "Curitiba", "PR")
    private val primeiro = EnderecoCadastro().alterarCep("01001-000").aplicarConsulta("01001000", respostaA)

    @Test fun mudancaDeCepLimpaSomenteCamposAutomaticos() {
        val editado = primeiro.copy(rua = CampoEndereco("Rua digitada"), bairro = CampoEndereco("Meu bairro"))
        for (novo in listOf("invalido", "99999-999", "80000-000", "")) {
            val campos = editado.alterarCep(novo)
            assertEquals(novo, campos.cep)
            assertEquals(CampoEndereco("Rua digitada"), campos.rua)
            assertEquals(CampoEndereco("Meu bairro"), campos.bairro)
            assertEquals(CampoEndereco(), campos.cidade)
            assertEquals(CampoEndereco(), campos.estado)
        }
    }

    @Test fun formatacaoDoMesmoCepPreservaOrigemEValores() {
        assertEquals(primeiro.copy(cep = "01001000"), primeiro.alterarCep("01001000"))
        assertEquals(primeiro.copy(cep = " 01001-000 "), primeiro.alterarCep(" 01001-000 "))
        assertTrue(primeiro.rua.automatico)
        assertTrue(primeiro.cidade.automatico)
    }

    @Test fun respostaAntigaNaoPreencheCepNovoNemCepInvalido() {
        for (novo in listOf("80000-000", "01001")) {
            val trocado = primeiro.alterarCep(novo)
            assertEquals(trocado, trocado.aplicarConsulta("01001000", respostaA))
            assertEquals(CampoEndereco(), trocado.rua)
        }
    }

    @Test fun novaRespostaPreencheCamposDisponiveisSemApagarEdicaoManual() {
        val novo = primeiro.alterarCep("80000-000").copy(rua = CampoEndereco("Rua manual"))
            .aplicarConsulta("80000000", respostaB)
        assertEquals(CampoEndereco("Rua manual"), novo.rua)
        assertEquals(CampoEndereco(), novo.bairro)
        assertEquals(CampoEndereco("Curitiba", true), novo.cidade)
        assertEquals(CampoEndereco("PR", true), novo.estado)
        assertEquals(novo, novo.aplicarConsulta("01001000", respostaA))
    }

    @Test fun demonstracoesSaoDistintasEUrlsPersonalizadasSaoPreservadas() {
        val personalizada = "https://example.org/foto.png"
        val antiga = "https://api.dicebear.com/9.x/identicon/png?seed=Dracma"
        val urls = Categoria.entries.map(::imagemDemonstracao)
        assertEquals(Categoria.entries.size, urls.toSet().size)
        for (categoria in Categoria.entries) {
            assertTrue(imagemDemonstracao(categoria).startsWith("https://"))
            assertEquals(imagemDemonstracao(categoria), imagemExibidaDoAnuncio(antiga, categoria))
            assertEquals(personalizada, imagemExibidaDoAnuncio(personalizada, categoria))
            assertNull(imagemExibidaDoAnuncio(null, categoria))
        }
    }
}
