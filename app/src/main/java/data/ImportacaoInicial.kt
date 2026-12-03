package data

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import model.Categoria
import model.Dinheiro
import model.Endereco
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.math.BigDecimal

// Importação única. A marca só é gravada se os dados e as credenciais forem gravados.
internal suspend fun prepararBanco(banco: DracmaDatabase, legado: File, credenciais: CredenciaisLocais) {
    banco.withTransaction {
        val dao = banco.dao()
        if (!dao.inicializado()) {
            val senhas = if (legado.exists()) importarLegado(dao, JSONObject(legado.readText()))
            else inserirDemonstracao(dao)
            credenciais.gravar(senhas)
            dao.inserir(InicializacaoRow())
        }
    }
}

internal suspend fun removerLegadoConfirmado(
    context: Context, banco: DracmaDatabase, legado: File, credenciais: CredenciaisLocais
) {
    try {
        if (!legado.exists()) return
        // A marca de inicialização também existe nos bancos com dados de demonstração.
        val referencia = Room.inMemoryDatabaseBuilder(context, DracmaDatabase::class.java).build()
        val confirmado = try {
            val esperado = referencia.dao()
            val senhas = importarLegado(esperado, JSONObject(legado.readText()))
            banco.withTransaction {
                val atual = banco.dao()
                val usuarios = esperado.usuarios()
                atual.inicializado() &&
                    atual.usuarios().map { it.copy(foto = null, firebaseUid = null) }.containsAll(usuarios) &&
                    atual.enderecos().map { it.campos() }.containsAll(esperado.enderecos().map { it.campos() }) &&
                    atual.clientes().containsAll(esperado.clientes()) &&
                    atual.prestadores().containsAll(esperado.prestadores()) &&
                    atual.categoriasPrestador().containsAll(esperado.categoriasPrestador()) &&
                    atual.anuncios().containsAll(esperado.anuncios()) &&
                    atual.avaliacoes().containsAll(esperado.avaliacoes()) &&
                    usuarios.all { usuario ->
                        atual.contratacoes(usuario.id).containsAll(esperado.contratacoes(usuario.id)) &&
                            atual.conversas(usuario.id).containsAll(esperado.conversas(usuario.id)) &&
                            atual.mensagens(usuario.id).containsAll(esperado.mensagens(usuario.id))
                    } &&
                    senhas.keys == usuarios.map { it.email }.toSet() &&
                    senhas.all { (email, senha) -> credenciais.confere(email, senha) }
            }
        } finally {
            referencia.close()
        }
        if (confirmado && !legado.delete()) {
            Log.w("Dracma", "Não foi possível remover o arquivo legado confirmado.")
        }
    } catch (erro: CancellationException) {
        throw erro
    } catch (_: Exception) {
        Log.w("Dracma", "Não foi possível confirmar a limpeza do arquivo legado.")
    }
}

private fun EnderecoRow.campos(): Pair<Int, List<String>> = usuarioId to with(endereco) {
    listOf(cep, rua, complemento, numero, bairro, cidade, estado)
}

private suspend fun importarLegado(dao: DracmaDao, raiz: JSONObject): Map<String, String> {
    for (dados in raiz.getJSONArray("usuarios").objetos()) {
        val id = dados.getInt("id")
        dao.inserir(UsuarioRow(
            id, dados.getString("nome"), emailNormalizado(dados.getString("email")),
            dados.getString("nomeUsuario"), dados.getString("telefone")
        ))
        val e = dados.getJSONObject("endereco")
        dao.inserir(EnderecoRow(id, Endereco(
            e.getString("cep"), e.getString("rua"), e.optString("complemento"),
            e.getString("numero"), e.getString("bairro"), e.getString("cidade"), e.getString("estado")
        )))
        when (dados.getString("tipo")) {
            "cliente" -> dao.inserir(ClienteRow(id, dados.getString("cpf"), dados.centavos("saldo", "0")))
            "prestador" -> {
                dao.inserir(PrestadorRow(id, dados.getString("cpfCnpj"), dados.getString("descricao"), dados.optString("areaOutros")))
                val categorias = dados.getJSONArray("categorias")
                for (categoria in (0 until categorias.length()).map { categorias.getString(it) }.distinct()) {
                    dao.inserir(CategoriaPrestadorRow(id, Categoria.valueOf(categoria)))
                }
            }
            else -> error("Tipo de usuário legado desconhecido")
        }
    }

    val anuncios = raiz.getJSONArray("anuncios").objetos().associate { dados ->
        val anuncio = AnuncioRow(
            dados.getInt("id"), dados.getInt("prestadorId"), dados.getString("titulo"),
            Categoria.valueOf(dados.getString("categoria")), dados.centavos("valor"),
            dados.getString("descricao"), dados.optBoolean("ativo", true)
        )
        dao.inserir(anuncio)
        val notas = dados.getJSONArray("notas")
        for (i in 0 until notas.length()) {
            val nota = notas.getDouble(i)
            require(nota in 0.0..5.0)
            // O JSON não identifica o autor nem a contratação da nota.
            dao.inserir(AvaliacaoRow(anuncioId = anuncio.id, nota = nota))
        }
        anuncio.id to anuncio
    }

    for (dados in raiz.getJSONArray("contratacoes").objetos()) {
        val anuncio = anuncios.getValue(dados.getInt("anuncioId"))
        dao.inserir(ContratacaoRow(
            dados.getInt("id"), dados.getInt("clienteId"), anuncio.id,
            dados.centavos("valorPago"), dados.centavos("cashback"), anuncio.titulo, anuncio.categoria
        ))
    }

    for (dados in raiz.optJSONArray("conversas").objetos()) {
        val conversa = ConversaRow(dados.getInt("id"), dados.getInt("clienteId"), dados.getInt("prestadorId"))
        dao.inserir(conversa)
        for (mensagem in dados.getJSONArray("mensagens").objetos()) {
            val autor = mensagem.getInt("autorId")
            require(autor == conversa.clienteId || autor == conversa.prestadorId)
            dao.inserir(MensagemRow(
                mensagem.getInt("id"), conversa.id, autor, mensagem.getString("texto"), mensagem.getLong("instante")
            ))
        }
    }

    val senhas = raiz.getJSONObject("senhas")
    return senhas.keys().asSequence().associate { emailNormalizado(it) to senhas.getString(it) }
}

private fun JSONArray?.objetos(): List<JSONObject> =
    if (this == null) emptyList() else List(length()) { getJSONObject(it) }

private fun JSONObject.centavos(campo: String, padrao: String? = null): Long {
    val valor = opt(campo)?.toString() ?: requireNotNull(padrao)
    return requireNotNull(Dinheiro.centavos(BigDecimal(valor))) { "Valor monetário inválido no arquivo legado" }
}

private suspend fun inserirDemonstracao(dao: DracmaDao): Map<String, String> {
    val senhas = mutableMapOf<String, String>()
    val endereco = Endereco("74000-000", "Rua das Flores", "", "10", "Centro", "Aparecida de Goiânia", "GO")

    suspend fun inserirUsuario(id: Int, nome: String, email: String, usuario: String, telefone: String) {
        dao.inserir(UsuarioRow(id, nome, email, usuario, telefone))
        dao.inserir(EnderecoRow(id, endereco))
        senhas[email] = "1234"
    }

    suspend fun inserirPrestador(
        id: Int, nome: String, email: String, categoria: Categoria, descricao: String
    ): PrestadorRow {
        inserirUsuario(id, nome, email, email.substringBefore("@"), "62 90000-0000")
        val prestador = PrestadorRow(id, "00.000.000/0001-00", descricao, "")
        dao.inserir(prestador)
        dao.inserir(CategoriaPrestadorRow(id, categoria))
        return prestador
    }

    suspend fun inserirAnuncio(
        id: Int, prestador: PrestadorRow, titulo: String, categoria: Categoria, centavos: Long, vararg notas: Double
    ) {
        dao.inserir(AnuncioRow(id, prestador.usuarioId, titulo, categoria, centavos, prestador.descricao))
        for (nota in notas) dao.inserir(AvaliacaoRow(anuncioId = id, nota = nota))
    }

    inserirUsuario(1, "Maria Silva", "cliente@email.com", "mariasilva", "62 99999-0000")
    dao.inserir(ClienteRow(1, "000.000.000-00"))
    val hidraulica = inserirPrestador(2, "Hidráulica Silva", "hidraulica@email.com", Categoria.ENCANACAO,
        "Conserto de vazamentos e desentupimentos")
    val eletrica = inserirPrestador(3, "Eletro Center", "eletro@email.com", Categoria.ELETRICISTA,
        "Instalações e reparos elétricos residenciais")
    val beleza = inserirPrestador(4, "Studio Bella", "bella@email.com", Categoria.ESTETICA,
        "Manicure, maquiagem e cabelo")
    val limpeza = inserirPrestador(5, "Limpa Tudo", "limpatudo@email.com", Categoria.DOMESTICOS,
        "Limpeza geral e lavanderia")
    val obras = inserirPrestador(6, "Obra Certa", "obracerta@email.com", Categoria.CONSTRUCAO,
        "Pedreiro e pintor")

    inserirAnuncio(7, hidraulica, "Conserto de vazamentos", Categoria.ENCANACAO, 15_000, 5.0, 4.0)
    inserirAnuncio(8, hidraulica, "Desentupimento de tubulações", Categoria.ENCANACAO, 20_000, 5.0)
    inserirAnuncio(9, eletrica, "Instalação elétrica residencial", Categoria.ELETRICISTA, 30_000, 4.0, 4.0)
    inserirAnuncio(10, beleza, "Manicure e pedicure", Categoria.ESTETICA, 8_000, 5.0, 5.0)
    inserirAnuncio(11, limpeza, "Limpeza geral", Categoria.DOMESTICOS, 12_000, 4.0, 5.0)
    inserirAnuncio(12, obras, "Pintura de paredes", Categoria.CONSTRUCAO, 45_000)
    return senhas
}
