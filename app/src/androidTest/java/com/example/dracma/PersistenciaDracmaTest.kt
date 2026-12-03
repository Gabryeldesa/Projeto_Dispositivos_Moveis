package com.example.dracma

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import data.DracmaDatabase
import data.RepositorioLocal
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import model.Categoria
import model.Cliente
import model.Endereco
import model.ERRO_AGENDAMENTO_PASSADO
import org.json.JSONException
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PersistenciaDracmaTest {
    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext
    private val endereco = Endereco("74000-000", "Rua A", "", "10", "Centro", "Goiânia", "GO")

    @Test
    fun cadastroPedidosAvaliacoesChatEAnuncios() = runBlocking {
        val pasta = novaPasta()
        val banco = Room.inMemoryDatabaseBuilder(contexto, DracmaDatabase::class.java).build()
        val repo = RepositorioLocal()
        val credenciais = File(pasta, "credenciais.json")
        try {
            repo.iniciar(contexto, banco, File(pasta, "ausente.json"), credenciais)
            assertEquals(6, repo.buscarAnuncios().size)
            assertNotNull(repo.login("hidraulica@email.com", "1234"))
            assertNull(repo.salvarAnuncio(null, "Novo serviço", Categoria.ENCANACAO, "100,53", "Descrição"))
            val anuncio = repo.meusAnuncios().single { it.servico.titulo == "Novo serviço" }
            assertNotNull(repo.salvarAnuncio(anuncio.id, "Revisão", Categoria.ENCANACAO, "NaN", ""))
            assertNull(repo.salvarAnuncio(anuncio.id, "Revisão", Categoria.ENCANACAO, "100,53", "Descrição"))
            assertNull(repo.salvarAnuncio(null, "Sem pedidos", Categoria.ENCANACAO, "10", ""))
            val semPedidos = repo.meusAnuncios().single { it.servico.titulo == "Sem pedidos" }
            assertNull(repo.removerAnuncio(semPedidos.id))
            assertNull(banco.dao().anuncio(semPedidos.id))

            repo.sair()
            assertNotNull(repo.login("cliente@email.com", "1234"))
            assertEquals(ERRO_AGENDAMENTO_PASSADO, repo.contratar(anuncio.id, "passado", "01012000", "0000", ""))
            assertTrue(repo.minhasContratacoes().isEmpty())
            assertEquals(0.0, (repo.usuarioLogado as Cliente).consultarSaldo(), 0.0)
            val repeticoes = List(2) { async { repo.contratar(anuncio.id, "mesmo-clique", "29122099", "1430", "Teste") } }
            assertEquals(listOf(null, null), repeticoes.awaitAll())
            val pedido = repo.minhasContratacoes().single()
            assertEquals("29122099", pedido.data)
            assertEquals(5.03, pedido.cashback, 0.0)
            assertEquals(5.03, (repo.usuarioLogado as Cliente).consultarSaldo(), 0.0)
            assertNotNull(repo.avaliarAnuncio(pedido.id, Double.NaN))
            assertNull(repo.avaliarAnuncio(pedido.id, 0.0))
            assertNotNull(repo.avaliarAnuncio(pedido.id, 4.0))
            assertTrue(repo.minhasContratacoes().single().avaliada)
            assertEquals(3.5, repo.buscarPrestador(anuncio.prestador.id)!!.nota, 0.0)
            assertNull(repo.contratar(anuncio.id, "segunda-compra", "30122099", "1430", ""))
            assertEquals(2, repo.minhasContratacoes().size)
            assertEquals(10.06, (repo.usuarioLogado as Cliente).consultarSaldo(), 0.0)

            val conversa = requireNotNull(repo.abrirConversa(anuncio.prestador.id))
            assertEquals(conversa.id, repo.abrirConversa(anuncio.prestador.id)?.id)
            assertNull(repo.enviarMensagem(conversa.id, "Olá"))
            repo.sair()
            assertNull(repo.usuarioLogado)
            assertNull(repo.buscarConversa(conversa.id))
            assertTrue(repo.minhasContratacoes().isEmpty())
            assertNull(repo.cadastrarCliente(
                "Pessoa Teste", "Teste@Example.com", "pessoa_teste", "62 99999-0000",
                endereco, "529.982.247-25", "SenhaTeste8200", "SenhaTeste8200"
            ))
            assertNotNull(repo.cadastrarCliente(
                "Pessoa Teste", "teste@example.com", "pessoa_teste", "62 99999-0000",
                endereco, "529.982.247-25", "SenhaTeste8200", "SenhaTeste8200"
            ))
            assertFalse(credenciais.readText().contains("SenhaTeste8200"))
            assertNotNull(repo.login("teste@example.com", "SenhaTeste8200"))
            assertNull(repo.buscarConversa(conversa.id))
            assertNotNull(repo.enviarMensagem(conversa.id, "Mensagem indevida"))
            assertNotNull(repo.avaliarAnuncio(pedido.id, 5.0))

            repo.sair()
            assertNotNull(repo.login("eletro@email.com", "1234"))
            assertNotNull(repo.removerAnuncio(anuncio.id))
            assertNotNull(repo.salvarAnuncio(anuncio.id, "Alteração indevida", Categoria.ELETRICISTA, "10,00", ""))
            repo.sair()
            assertNotNull(repo.login("hidraulica@email.com", "1234"))
            assertEquals("Olá", repo.buscarConversa(conversa.id)?.ultimaMensagem()?.texto)
            assertNull(repo.salvarAnuncio(anuncio.id, "Título atualizado", Categoria.ENCANACAO, "200,00", ""))
            assertNull(repo.removerAnuncio(anuncio.id))
            assertFalse(repo.meusAnuncios().single { it.id == anuncio.id }.ativo)
            assertFalse(repo.buscarAnuncios().any { it.id == anuncio.id })

            repo.sair()
            assertNotNull(repo.login("cliente@email.com", "1234"))
            assertEquals("Revisão", repo.minhasContratacoes().first().anuncio.servico.titulo)
            assertEquals(100.53, repo.minhasContratacoes().first().valorPago, 0.0)
            assertEquals("Anúncio indisponível", repo.contratar(anuncio.id, "anuncio-desativado", "30122099", "1430", ""))
        } finally {
            banco.close()
            pasta.deleteRecursively()
        }
    }

    @Test
    fun importaLegadoUmaVezEReabreBancoEmDisco() = runBlocking {
        val pasta = novaPasta()
        val legado = File(pasta, "dracma.json")
        val credenciais = File(pasta, "credenciais.json")
        val nomeBanco = "teste-${UUID.randomUUID()}.db"
        suspend fun comBanco(teste: suspend (DracmaDatabase) -> Unit) {
            val banco = Room.databaseBuilder(contexto, DracmaDatabase::class.java, nomeBanco).build()
            try {
                teste(banco)
            } finally {
                banco.close()
            }
        }

        try {
            val original = legadoExemplo()
            legado.writeText(original)
            comBanco { banco ->
                val repo = RepositorioLocal()
                repo.iniciar(contexto, banco, legado, credenciais)
                assertEquals(2, banco.dao().usuarios().size)
                assertEquals(2, banco.dao().avaliacoes().size)
                assertTrue(banco.dao().avaliacoes().all { it.contratacaoId == null })
                assertEquals(2.5, repo.buscarAnuncios().single().notaMedia(), 0.0)
                assertNotNull(repo.login("legado@example.com", "senhaLegada"))
                assertEquals("Mensagem antiga", repo.buscarConversa(45)?.ultimaMensagem()?.texto)
                assertEquals(3.13, (repo.usuarioLogado as Cliente).consultarSaldo(), 0.0)
                assertEquals(1, repo.minhasContratacoes().size)
                assertFalse(legado.exists())
                assertFalse(credenciais.readText().contains("senhaLegada"))
                assertNull(repo.avaliarAnuncio(44, 4.0))
            }

            comBanco { banco ->
                val repo = RepositorioLocal()
                repo.iniciar(contexto, banco, legado, credenciais)
                assertEquals(2, banco.dao().usuarios().size)
                assertEquals(3, banco.dao().avaliacoes().size)
                assertNull(repo.usuarioLogado)
                assertNotNull(repo.login("legado@example.com", "senhaLegada"))
                assertTrue(repo.minhasContratacoes().single().avaliada)
                assertEquals(3.13, (repo.usuarioLogado as Cliente).consultarSaldo(), 0.0)
                assertFalse(legado.exists())
            }
        } finally {
            contexto.deleteDatabase(nomeBanco)
            pasta.deleteRecursively()
        }
    }

    @Test
    fun jsonCorrompidoFicaIntactoEPodeSerImportadoEmNovaTentativa() = runBlocking {
        val pasta = novaPasta()
        val legado = File(pasta, "dracma.json").apply { writeText("{") }
        val banco = Room.inMemoryDatabaseBuilder(contexto, DracmaDatabase::class.java).build()
        val repo = RepositorioLocal()
        val credenciais = File(pasta, "credenciais.json")
        try {
            try {
                repo.iniciar(contexto, banco, legado, credenciais)
                fail("Esperava erro de leitura do JSON")
            } catch (_: JSONException) {
                assertEquals("{", legado.readText())
                assertFalse(banco.dao().inicializado())
                assertTrue(banco.dao().usuarios().isEmpty())
            }
            legado.writeText(legadoExemplo())
            repo.iniciar(contexto, banco, legado, credenciais)
            assertTrue(banco.dao().inicializado())
        } finally {
            banco.close()
            pasta.deleteRecursively()
        }
    }

    @Test
    fun preservaJsonQuandoDadosOuCredenciaisDivergem() = runBlocking {
        val pasta = novaPasta()
        val legado = File(pasta, "dracma.json")
        val credenciais = File(pasta, "credenciais.json")
        val banco = Room.inMemoryDatabaseBuilder(contexto, DracmaDatabase::class.java).build()
        try {
            val original = legadoExemplo()
            legado.writeText(original)
            RepositorioLocal().iniciar(contexto, banco, legado, credenciais)
            assertFalse(legado.exists())

            val divergente = original.replace("Mensagem antiga", "Mensagem diferente")
            legado.writeText(divergente)
            RepositorioLocal().iniciar(contexto, banco, legado, credenciais)
            assertEquals(divergente, legado.readText())

            legado.writeText(original)
            data.CredenciaisLocais(credenciais).gravar(mapOf("legado@example.com" to "senhaDiferente"))
            RepositorioLocal().iniciar(contexto, banco, legado, credenciais)
            assertEquals(original, legado.readText())
        } finally {
            banco.close()
            pasta.deleteRecursively()
        }
    }

    private fun novaPasta(): File = File(contexto.cacheDir, "teste-${UUID.randomUUID()}").apply {
        check(mkdirs())
    }

    private fun legadoExemplo(): String {
        val endereco = """{"cep":"74000000","rua":"Rua A","numero":"10","bairro":"Centro","cidade":"Goiânia","estado":"GO"}"""
        return """
            {
              "proximoId":47,
              "usuarios":[
                {"id":40,"tipo":"cliente","nome":"Legado","email":"legado@example.com","nomeUsuario":"legado",
                 "telefone":"62999990000","endereco":$endereco,"cpf":"52998224725","saldo":3.125},
                {"id":41,"tipo":"prestador","nome":"Empresa","email":"empresa@example.com","nomeUsuario":"empresa",
                 "telefone":"62999990000","endereco":$endereco,"cpfCnpj":"04252011000110","descricao":"Descrição",
                 "categorias":["ENCANACAO"]}
              ],
              "senhas":{"legado@example.com":"senhaLegada","empresa@example.com":"1234"},
              "anuncios":[{"id":42,"prestadorId":41,"titulo":"Encanador","categoria":"ENCANACAO",
                           "valor":62.50,"descricao":"Descrição","ativo":true,"notas":[0,5]}],
              "contratacoes":[{"id":44,"clienteId":40,"anuncioId":42,"valorPago":62.50,"cashback":3.125}],
              "conversas":[{"id":45,"clienteId":40,"prestadorId":41,
                            "mensagens":[{"id":46,"autorId":40,"texto":"Mensagem antiga","instante":1234}]}]
            }
        """.trimIndent()
    }
}
