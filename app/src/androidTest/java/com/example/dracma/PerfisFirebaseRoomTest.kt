package com.example.dracma

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import data.ContaFirebase
import data.CredenciaisLocais
import data.DracmaDatabase
import data.InicializacaoRow
import data.PerfilCadastro
import data.RepositorioLocal
import kotlinx.coroutines.runBlocking
import model.Endereco
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PerfisFirebaseRoomTest {
    @Test fun recuperarCadastroEAssociarPerfilLegadoComProvaLocal() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val pasta = File.createTempFile("teste-auth-", ".tmp", contexto.cacheDir).apply {
            check(delete() && mkdir())
        }
        val arquivo = File(pasta, "credenciais.json")
        val endereco = Endereco("74000-000", "Rua A", "", "10", "Centro", "Goiânia", "GO")
        val local = PerfilCadastro("Pessoa Teste", "local@example.org", "local_teste",
            "62 99999-0000", endereco, "529.982.247-25")
        val contaLegada = ContaFirebase("uid-legado", local.email, true)
        val repo = RepositorioLocal()
        val banco = Room.inMemoryDatabaseBuilder(contexto, DracmaDatabase::class.java).build()
        try {
            val dao = banco.dao()
            dao.inserir(InicializacaoRow())
            repo.iniciar(contexto, banco, File(pasta, "ausente.json"), arquivo)
            assertNull(repo.cadastrarLocal(local, "SenhaLocal8", "SenhaLocal8", "perfil.img"))
            CredenciaisLocais(arquivo).gravar(mapOf(local.email to "1234"))
            val anterior = requireNotNull(dao.usuario(local.email))

            assertNull(repo.ativarFirebase(contaLegada.uid))
            assertNotNull(repo.cadastrarFirebase(local, contaLegada, null))
            assertNotNull(repo.vincularContaLegada(contaLegada, "errada"))
            assertNotNull(repo.vincularContaLegada(contaLegada.copy(emailVerificado = false), "1234"))
            assertNull(dao.usuario(local.email)?.firebaseUid)
            assertNull(repo.vincularContaLegada(contaLegada, "1234"))
            assertNull(repo.login(local.email, "1234"))
            assertEquals(anterior.copy(firebaseUid = contaLegada.uid), dao.usuarioFirebase(contaLegada.uid))
            assertEquals(anterior.id, repo.ativarFirebase(contaLegada.uid)?.id)

            repo.sair()
            assertNull(repo.usuarioLogado)
            assertTrue(repo.minhasContratacoes().isEmpty())
            assertTrue(repo.minhasConversas().isEmpty())

            val novo = local.copy(email = "novo@example.org")
            val contaNova = ContaFirebase("uid-novo", novo.email, true)
            assertNull(repo.ativarFirebase(contaNova.uid))
            assertNotNull(repo.cadastrarFirebase(novo.copy(documento = "inválido"), contaNova, null))
            assertNull(dao.usuario(novo.email))
            var verificacoes = 0
            assertNotNull(repo.cadastrarFirebase(novo, contaNova, null) { ++verificacoes == 1 })
            assertEquals(2, verificacoes)
            assertNull(dao.usuario(novo.email))
            assertNull(repo.cadastrarFirebase(novo, contaNova, null))
            assertNotNull(repo.cadastrarFirebase(novo, contaNova, null))
            assertEquals(novo.email, repo.ativarFirebase(contaNova.uid)?.email)
            val novoId = requireNotNull(repo.usuarioLogado).id

            val outro = local.copy(email = "outro@example.org")
            assertNull(repo.cadastrarLocal(outro, "SenhaOutro8", "SenhaOutro8", null))
            val outroId = requireNotNull(dao.usuario(outro.email)).id
            assertNotNull(repo.vincularContaLegada(contaNova.copy(email = outro.email), "SenhaOutro8"))
            try {
                dao.vincularFirebase(outroId, contaNova.uid)
                fail("O Room aceitou um UID duplicado.")
            } catch (_: SQLiteConstraintException) {
                assertNull(dao.usuario(outro.email)?.firebaseUid)
            }
            assertEquals(novoId, dao.usuarioFirebase(contaNova.uid)?.id)
        } finally {
            banco.close()
            pasta.deleteRecursively()
        }
    }

    @Test fun sessaoPendenteOuTrocadaBloqueiaOperacoesPrivadas() = runBlocking {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        val pasta = File.createTempFile("teste-sessao-", ".tmp", contexto.cacheDir).apply {
            check(delete() && mkdir())
        }
        val banco = Room.inMemoryDatabaseBuilder(contexto, DracmaDatabase::class.java).build()
        val repo = RepositorioLocal()
        try {
            repo.iniciar(contexto, banco, File(pasta, "ausente.json"), File(pasta, "credenciais.json"))
            val dao = banco.dao()
            dao.vincularFirebase(1, "uid-cliente")
            var uidAtual = "uid-cliente"
            assertNotNull(repo.ativarFirebase("uid-cliente") { uidAtual == "uid-cliente" })
            assertNotNull(repo.abrirConversa(2))
            assertEquals(1, repo.minhasConversas().size)

            repo.bloquearSessao()
            assertNull(repo.usuarioLogado)
            assertTrue(repo.minhasConversas().isEmpty())
            assertNotNull(repo.atualizarMinhaFoto("indevida.img"))
            assertNull(dao.usuarioFirebase("uid-cliente")?.foto)

            assertNotNull(repo.ativarFirebase("uid-cliente") { uidAtual == "uid-cliente" })
            uidAtual = "outra-conta"
            assertNull(repo.usuarioLogado)
            assertTrue(repo.minhasConversas().isEmpty())
            assertNull(repo.ativarFirebase("uid-cliente") { uidAtual == "uid-cliente" })
        } finally {
            banco.close()
            pasta.deleteRecursively()
        }
    }
}
