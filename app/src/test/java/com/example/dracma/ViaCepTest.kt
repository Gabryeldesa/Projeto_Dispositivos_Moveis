package com.example.dracma

import data.CamposCep
import data.EnderecoRepository
import data.ResultadoCep
import data.RetrofitClient
import data.normalizarCep
import data.urlImagemHttps
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.*
import org.junit.Test
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class ViaCepTest {
    @Test fun aceitaOitoDigitosComOuSemHifen() {
        assertEquals("01001000", normalizarCep("01001-000"))
        assertEquals("01001000", normalizarCep(" 01001000 "))
        for (invalido in listOf("01001 000", "1234", "010010000", "01001-a00", "０1001000")) {
            assertNull(normalizarCep(invalido))
        }
    }

    @Test fun consultaConverteJsonEEnviaSomenteOCep() = runBlocking {
        MockWebServer().use { servidor ->
            servidor.enqueue(MockResponse().setBody(
                """{"cep":"01001-000","logradouro":"Praça da Sé","bairro":"Sé","localidade":"São Paulo","uf":"SP","complemento":"ignorar"}"""
            ))
            assertEquals(ResultadoCep.Encontrado(CamposCep("Praça da Sé", "Sé", "São Paulo", "SP")),
                EnderecoRepository(RetrofitClient.criarViaCep(servidor.url("/"))).consultar("01001-000"))
            val pedido = servidor.takeRequest(2, TimeUnit.SECONDS)!!
            assertEquals("GET", pedido.method)
            assertEquals("/ws/01001000/json/", pedido.path)
            assertEquals(0L, pedido.bodySize)
        }
    }

    @Test fun trataCepInexistenteErroHttpEDadosInvalidos() = runBlocking {
        MockWebServer().use { servidor ->
            val repo = EnderecoRepository(RetrofitClient.criarViaCep(servidor.url("/")))
            assertTrue(repo.consultar("invalido").erro().contains("oito"))
            assertEquals(0, servidor.requestCount)
            servidor.enqueue(MockResponse().setBody("""{"erro":true}"""))
            assertTrue(repo.consultar("99999999").erro().contains("não encontrado"))
            servidor.enqueue(MockResponse().setResponseCode(503))
            assertTrue(repo.consultar("01001000").erro().contains("503"))
            servidor.enqueue(MockResponse().setBody("{cep:01001-000}"))
            assertTrue(repo.consultar("01001000").erro().contains("inválidos"))
            servidor.enqueue(MockResponse().setBody("""{"cep":"99999-999","uf":"SP"}"""))
            assertTrue(repo.consultar("01001000").erro().contains("inválidos"))
        }
    }

    @Test fun trataFaltaDeConexaoETimeout() = runBlocking {
        MockWebServer().use { servidor ->
            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
            val timeout = RetrofitClient.http.newBuilder().callTimeout(200, TimeUnit.MILLISECONDS).build()
            assertTrue(EnderecoRepository(RetrofitClient.criarViaCep(servidor.url("/"), timeout))
                .consultar("01001000").erro().contains("demorou"))
        }
        val dnsIndisponivel = object : okhttp3.Dns {
            override fun lookup(hostname: String): List<java.net.InetAddress> {
                throw UnknownHostException(hostname)
            }
        }
        val semRede = RetrofitClient.http.newBuilder().dns(dnsIndisponivel).build()
        val api = RetrofitClient.criarViaCep(okhttp3.HttpUrl.Builder()
            .scheme("https").host("viacep.com.br").build(), semRede)
        assertTrue(EnderecoRepository(api).consultar("01001000").erro().contains("Sem conexão"))
    }

    @Test fun camposVaziosPreservamPreenchimentoManual() = runBlocking {
        MockWebServer().use { servidor ->
            servidor.enqueue(MockResponse().setBody(
                """{"cep":"01001-000","logradouro":"","bairro":null,"localidade":"São Paulo","uf":"SP"}"""
            ))
            val repo = EnderecoRepository(RetrofitClient.criarViaCep(servidor.url("/")))
            val resposta = repo.consultar("01001000") as ResultadoCep.Encontrado
            assertTrue(resposta.campos.incompletos)
            val manual = CamposCep("Rua manual", "Bairro manual", "Outra cidade", "")
            assertEquals(CamposCep("Rua manual", "Bairro manual", "São Paulo", "SP"), resposta.campos.preencher(manual))
        }
    }

    @Test fun aceitaApenasUrlHttpsSemCredenciais() {
        assertEquals("https://example.org/foto.png", urlImagemHttps(" https://example.org/foto.png "))
        assertNull(urlImagemHttps("http://example.org/foto.png"))
        assertNull(urlImagemHttps("https://user:pass@example.org/foto.png"))
        assertNull(urlImagemHttps("file:///foto.png"))
    }

    private fun ResultadoCep.erro(): String = (this as ResultadoCep.Erro).mensagem
}
