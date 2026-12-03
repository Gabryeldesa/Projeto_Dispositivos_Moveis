package com.example.dracma

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import data.CredenciaisLocais
import data.DracmaDatabase
import data.FotosLocais
import data.RepositorioLocal
import kotlinx.coroutines.runBlocking
import model.Categoria
import model.Endereco
import org.junit.Assert.*
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class MigracaoFotosTest {
    private val instrumentacao = InstrumentationRegistry.getInstrumentation()
    private val contexto = instrumentacao.targetContext

    @Test fun migraBancoV1EReabreFotosSemPerderHistorico() = runBlocking {
        val nome = "teste-fotos-${UUID.randomUUID()}.db"
        val pasta = File(contexto.cacheDir, nome.removeSuffix(".db")).apply { mkdirs() }
        val credenciais = File(pasta, "credenciais.json")
        val legado = File(pasta, "ausente.json")
        val amostra = File(pasta, "foto.png")
        var foto: String? = null
        try {
            val anterior = criarBanco(nome, 1).use { db ->
                assertEquals(1, db.version)
                db.execSQL("INSERT INTO usuarios VALUES (1, 'Cliente', 'cliente@example.com', 'cliente', '62999990000')")
                db.execSQL("INSERT INTO usuarios VALUES (2, 'Empresa', 'empresa@example.com', 'empresa', '62999990000')")
                db.execSQL("INSERT INTO enderecos (usuarioId, cep, rua, complemento, numero, bairro, cidade, estado) VALUES (1, '74000000', 'Rua A', '', '10', 'Centro', 'Goiânia', 'GO'), (2, '74000000', 'Rua B', '', '20', 'Centro', 'Goiânia', 'GO')")
                db.execSQL("INSERT INTO clientes VALUES (1, '52998224725', 503)")
                db.execSQL("INSERT INTO prestadores VALUES (2, '04252011000110', 'Descrição', '')")
                db.execSQL("INSERT INTO categorias_prestador VALUES (2, 'ENCANACAO')")
                db.execSQL("INSERT INTO anuncios VALUES (7, 2, 'Serviço', 'ENCANACAO', 10053, 'Descrição', 1)")
                db.execSQL("INSERT INTO contratacoes (id, clienteId, anuncioId, valorCentavos, cashbackCentavos, titulo, categoria, data, horario, observacoes, requisicao) VALUES (9, 1, 7, 10053, 503, 'Serviço', 'ENCANACAO', '12122026', '1430', '', 'teste')")
                db.execSQL("INSERT INTO avaliacoes VALUES (3, 7, 5, 9)")
                db.execSQL("INSERT INTO conversas VALUES (4, 1, 2)")
                db.execSQL("INSERT INTO mensagens VALUES (5, 4, 1, 'Mensagem existente', 1000)")
                db.execSQL("INSERT INTO inicializacao VALUES (1)")
                fotografarBanco({ db.rawQuery(it, null) })
            }
            assertEquals(11, anterior.colunas.size)
            CredenciaisLocais(credenciais).gravar(mapOf("empresa@example.com" to "SenhaEmpresa8"))
            val imagem = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
            try {
                amostra.outputStream().use { assertTrue(imagem.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally {
                imagem.recycle()
            }
            foto = FotosLocais.salvar(contexto, Uri.fromFile(amostra))
            amostra.delete()

            val url = "https://example.org/anuncio.png"
            val banco = Room.databaseBuilder(contexto, DracmaDatabase::class.java, nome)
                .addMigrations(DracmaDatabase.MIGRACAO_1_2, DracmaDatabase.MIGRACAO_2_3).build()
            try {
                val migrado = banco.openHelper.readableDatabase
                assertEquals(3, migrado.version)
                val atual = fotografarBanco({ migrado.query(it) }, anterior.colunas)
                val colunasEsperadas = anterior.colunas.toMutableMap().apply {
                    this["usuarios"] = getValue("usuarios") + listOf("foto", "firebaseUid")
                    this["anuncios"] = getValue("anuncios") + "imagemUrl"
                }
                assertEquals(colunasEsperadas, atual.colunas)
                assertEquals(anterior.registros, atual.registros)
                assertEquals(anterior.chavesEstrangeiras, atual.chavesEstrangeiras)
                assertEquals(anterior.indices, atual.indices.filterNot { it.first() == "index_usuarios_firebaseUid" })
                assertTrue(atual.indices.any { it.first() == "index_usuarios_firebaseUid" })
                assertTrue(linhas { migrado.query("PRAGMA foreign_key_check") }.isEmpty())

                val dao = banco.dao()
                assertEquals(2, dao.usuarios().size)
                assertEquals("Rua A", dao.enderecos().single { it.usuarioId == 1 }.endereco.rua)
                assertEquals(503L, dao.clientes().single().saldoCentavos)
                assertEquals(2, dao.prestadores().single().usuarioId)
                assertEquals(Categoria.ENCANACAO, dao.categoriasPrestador().single().categoria)
                assertEquals(10_053L, dao.anuncios().single().valorCentavos)
                assertEquals(9, dao.contratacoes(1).single().id)
                assertEquals(5.0, dao.avaliacoes().single().nota, 0.0)
                assertEquals(4, dao.conversas(1).single().id)
                assertEquals("Mensagem existente", dao.mensagens(2).single().texto)
                assertTrue(dao.inicializado())
                assertTrue(dao.usuarios().all { it.foto == null })
                assertNull(dao.anuncios().single().imagemUrl)

                val repo = RepositorioLocal()
                repo.iniciar(contexto, banco, legado, credenciais)
                assertNotNull(repo.login("empresa@example.com", "SenhaEmpresa8"))
                assertNull(repo.atualizarMinhaFoto(foto))
                assertNull(repo.salvarAnuncio(7, "Serviço", Categoria.ENCANACAO, "100,53", "Descrição", url))
            } finally {
                banco.close()
            }

            val reaberto = Room.databaseBuilder(contexto, DracmaDatabase::class.java, nome)
                .addMigrations(DracmaDatabase.MIGRACAO_1_2, DracmaDatabase.MIGRACAO_2_3).build()
            try {
                val repo = RepositorioLocal()
                repo.iniciar(contexto, reaberto, legado, credenciais)
                assertEquals(foto, repo.login("empresa@example.com", "SenhaEmpresa8")?.foto)
                assertTrue((FotosLocais.modelo(contexto, foto) as File).isFile)
                assertEquals(url, repo.meusAnuncios().single().imagemUrl)
                assertNull(repo.salvarAnuncio(7, "Serviço", Categoria.ENCANACAO, "100,53", "Descrição"))
                assertNull(reaberto.dao().anuncio(7)?.imagemUrl)
                assertNull(repo.atualizarMinhaFoto(null))
                assertNull(reaberto.dao().usuario("empresa@example.com")?.foto)
                assertNull(repo.cadastrarCliente("Cadastro Manual", "manual@example.com", "cadastro_manual",
                    "62 99999-0000", Endereco("74000-000", "Rua Manual", "Ap 2", "10", "Centro", "Goiânia", "GO"),
                    "529.982.247-25", "SenhaManual8", "SenhaManual8"))
                assertEquals("Rua Manual", repo.login("manual@example.com", "SenhaManual8")?.endereco?.rua)
            } finally {
                reaberto.close()
            }
        } finally {
            FotosLocais.remover(contexto, foto)
            contexto.deleteDatabase(nome)
            pasta.deleteRecursively()
        }
    }

    @Test fun migraV2ParaV3PreservandoFotosEIdentificadores() = runBlocking {
        val nome = "teste-uid-${UUID.randomUUID()}.db"
        try {
            val anterior = criarBanco(nome, 2).use { db ->
                db.execSQL("INSERT INTO usuarios VALUES (42, 'Empresa', 'empresa@example.com', 'empresa', '62999990000', 'foto.img')")
                db.execSQL("INSERT INTO prestadores VALUES (42, '04252011000110', 'Descrição', '')")
                db.execSQL("INSERT INTO anuncios (id, prestadorId, titulo, categoria, valorCentavos, descricao, ativo, imagemUrl) VALUES (7, 42, 'Serviço', 'ENCANACAO', 10053, 'Descrição', 1, 'https://example.org/foto.png')")
                fotografarBanco({ db.rawQuery(it, null) })
            }
            val banco = Room.databaseBuilder(contexto, DracmaDatabase::class.java, nome)
                .addMigrations(DracmaDatabase.MIGRACAO_2_3).build()
            try {
                val db = banco.openHelper.readableDatabase
                val atual = fotografarBanco({ db.query(it) }, anterior.colunas)
                assertEquals(3, db.version)
                assertEquals(anterior.registros, atual.registros)
                assertEquals(anterior.chavesEstrangeiras, atual.chavesEstrangeiras)
                assertNull(banco.dao().usuario("empresa@example.com")?.firebaseUid)
                assertEquals(1, banco.dao().vincularFirebase(42, "uid-teste"))
                assertEquals(42, banco.dao().usuarioFirebase("uid-teste")?.id)
                assertTrue(linhas { db.query("PRAGMA foreign_key_check") }.isEmpty())
            } finally {
                banco.close()
            }
        } finally {
            contexto.deleteDatabase(nome)
        }
        Unit
    }

    private data class EstadoBanco(
        val colunas: Map<String, List<String>>,
        val registros: Map<String, List<List<String?>>>,
        val chavesEstrangeiras: Map<String, List<List<String?>>>,
        val indices: List<List<String?>>
    )

    private fun fotografarBanco(
        consultar: (String) -> Cursor,
        colunasOriginais: Map<String, List<String>>? = null
    ): EstadoBanco {
        val tabelas = linhas {
            consultar("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT IN ('android_metadata', 'room_master_table', 'sqlite_sequence') ORDER BY name")
        }.map { requireNotNull(it.single()) }
        val colunas = tabelas.associateWith { tabela ->
            linhas { consultar("PRAGMA table_info(`$tabela`)") }.map { requireNotNull(it[1]) }
        }
        val registros = tabelas.associateWith { tabela ->
            val nomes = (colunasOriginais ?: colunas).getValue(tabela).joinToString { "`$it`" }
            linhas { consultar("SELECT $nomes FROM `$tabela` ORDER BY rowid") }
        }
        val chaves = tabelas.associateWith { tabela -> linhas { consultar("PRAGMA foreign_key_list(`$tabela`)") } }
        val indices = linhas {
            consultar("SELECT name, tbl_name, sql FROM sqlite_master WHERE type = 'index' ORDER BY name")
        }
        return EstadoBanco(colunas, registros, chaves, indices)
    }

    private fun linhas(consultar: () -> Cursor): List<List<String?>> = consultar().use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(List(cursor.columnCount) { i -> if (cursor.isNull(i)) null else cursor.getString(i) })
            }
        }
    }

    // Abre o DDL exportado pela versão anterior para testar a migração ao abrir com o Room atual.
    private fun criarBanco(nome: String, versao: Int): SQLiteDatabase {
        val arquivo = contexto.getDatabasePath(nome)
        arquivo.parentFile?.mkdirs()
        val schema = instrumentacao.context.assets.open("data.DracmaDatabase/$versao.json").bufferedReader()
            .use { JSONObject(it.readText()).getJSONObject("database") }
        val db = SQLiteDatabase.openOrCreateDatabase(arquivo, null)
        try {
            val tabelas = schema.getJSONArray("entities")
            for (i in 0 until tabelas.length()) {
                val tabela = tabelas.getJSONObject(i)
                val nomeTabela = tabela.getString("tableName")
                db.execSQL(tabela.getString("createSql").replace("\${TABLE_NAME}", nomeTabela))
                val indices = tabela.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", nomeTabela))
                }
            }
            val queries = schema.getJSONArray("setupQueries")
            for (i in 0 until queries.length()) db.execSQL(queries.getString(i))
            db.version = versao
            return db
        } catch (erro: Exception) {
            db.close()
            throw erro
        }
    }
}
