package data

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import model.Anuncio
import model.Categoria
import model.Cliente
import model.Contratacao
import model.Conversa
import model.Dinheiro
import model.Endereco
import model.Mensagem
import model.Prestador
import model.Usuario
import model.criarServico
import model.dataValida
import model.horaValida
import org.json.JSONException
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException

internal object Repositorio : RepositorioLocal()

internal open class RepositorioLocal {
    private val mutex = Mutex()
    private lateinit var banco: DracmaDatabase
    private lateinit var credenciais: CredenciaisLocais
    private var pronto = false
    private var estado by mutableStateOf(EstadoRepositorio())

    val usuarioLogado: Usuario? get() = estado.usuario

    suspend fun iniciar(
        context: Context,
        bancoDeTeste: DracmaDatabase? = null,
        legado: File = File(context.filesDir, "dracma.json"),
        arquivoCredenciais: File = File(context.noBackupFilesDir, "credenciais-locais.json")
    ) = executar {
        if (pronto) return@executar
        val bancoLocal = bancoDeTeste ?: DracmaDatabase.abrir(context)
        val credenciaisLocais = CredenciaisLocais(arquivoCredenciais)
        try {
            prepararBanco(bancoLocal, legado, credenciaisLocais)
            val dados = bancoLocal.withTransaction { lerEstado(bancoLocal.dao(), null) }
            banco = bancoLocal
            credenciais = credenciaisLocais
            estado = dados
            pronto = true
        } catch (erro: Exception) {
            if (bancoDeTeste == null) bancoLocal.close()
            throw erro
        }
    }

    suspend fun cadastrarCliente(
        nome: String, email: String, nomeUsuario: String, telefone: String, endereco: Endereco,
        cpf: String, senha: String, confirmacao: String, foto: String? = null
    ): String? {
        ValidacaoCadastro.validar(nome, email, nomeUsuario, telefone, endereco, cpf, false, senha, confirmacao)
            ?.let { return it }
        return cadastrar(nome, email, nomeUsuario, telefone, endereco, senha, foto) { dao, id ->
            dao.inserir(ClienteRow(id, cpf.trim()))
        }
    }

    suspend fun cadastrarPrestador(
        nomeEmpresa: String, email: String, nomeUsuario: String, telefone: String, endereco: Endereco,
        cpfCnpj: String, descricao: String, categorias: List<Categoria>, senha: String,
        confirmacao: String, areaOutros: String = "", foto: String? = null
    ): String? {
        ValidacaoCadastro.validar(nomeEmpresa, email, nomeUsuario, telefone, endereco, cpfCnpj, true, senha, confirmacao)
            ?.let { return it }
        if (categorias.isEmpty()) return "Escolha ao menos uma área de atuação"
        if (Categoria.OUTROS in categorias && areaOutros.isBlank()) return "Descreva sua área de atuação em Outros"
        return cadastrar(nomeEmpresa, email, nomeUsuario, telefone, endereco, senha, foto) { dao, id ->
            dao.inserir(PrestadorRow(id, cpfCnpj.trim(), descricao.trim(), areaOutros.trim()))
            for (categoria in categorias.distinct()) dao.inserir(CategoriaPrestadorRow(id, categoria))
        }
    }

    private suspend fun cadastrar(
        nome: String, email: String, nomeUsuario: String, telefone: String, endereco: Endereco,
        senha: String, foto: String?, inserirPerfil: suspend (DracmaDao, Int) -> Unit
    ): String? = alterar { dao, _ ->
        val chave = emailNormalizado(email)
        if (dao.usuario(chave) != null) return@alterar "E-mail já cadastrado"
        val id = dao.inserir(UsuarioRow(nome = nome.trim(), email = chave,
            nomeUsuario = nomeUsuario.trim(), telefone = telefone.trim(), foto = foto)).toInt()
        dao.inserir(EnderecoRow(id, Endereco(
            endereco.cep.trim(), endereco.rua.trim(), endereco.complemento.trim(), endereco.numero.trim(),
            endereco.bairro.trim(), endereco.cidade.trim(), endereco.estado.trim().uppercase()
        )))
        inserirPerfil(dao, id)
        credenciais.gravar(mapOf(chave to senha))
        null
    }

    suspend fun atualizarMinhaFoto(foto: String?): String? = alterar { dao, usuario ->
        if (usuario == null) return@alterar "Entre na sua conta para alterar a foto."
        dao.atualizarFoto(usuario.id, foto)
        null
    }

    suspend fun login(email: String, senha: String): Usuario? = executar {
        val chave = emailNormalizado(email)
        val dao = banco.dao()
        val usuario = dao.usuario(chave) ?: return@executar null
        if (!credenciais.confere(chave, senha)) return@executar null
        estado = banco.withTransaction { lerEstado(dao, usuario.id) }
        usuarioLogado
    }

    suspend fun sair() = executar {
        estado = estado.copy(usuario = null, pedidos = emptyList(), conversas = emptyList())
    }

    fun buscarAnuncios(texto: String = "", categoria: Categoria? = null): List<Anuncio> {
        val termo = texto.trim()
        return estado.anuncios.filter { anuncio ->
            anuncio.ativo && (categoria == null || anuncio.servico.categoria == categoria) &&
                (anuncio.servico.titulo.contains(termo, true) || anuncio.prestador.nome.contains(termo, true))
        }
    }

    fun buscarPrestador(id: Int): Prestador? = estado.prestadores[id]

    fun anunciosDoPrestador(id: Int): List<Anuncio> =
        estado.anuncios.filter { it.prestador.id == id && it.ativo }

    fun meusAnuncios(): List<Anuncio> {
        val usuario = usuarioLogado as? Prestador ?: return emptyList()
        return estado.anuncios.filter { it.prestador.id == usuario.id }
    }

    suspend fun salvarAnuncio(
        id: Int?, titulo: String, categoria: Categoria, preco: String, descricao: String,
        imagem: String = ""
    ): String? {
        val centavos = Dinheiro.lerPreco(preco) ?: return "Informe um preço válido com até duas casas decimais"
        if (titulo.isBlank() || titulo.trim().length > 120) return "Informe um título de até 120 caracteres"
        if (descricao.length > 2000) return "Use até 2.000 caracteres na descrição"
        val imagemUrl = urlImagemHttps(imagem)
        if (imagem.isNotBlank() && imagemUrl == null) return "Informe um link HTTPS válido para a imagem"
        return alterar { dao, usuario ->
            val prestador = usuario as? Prestador ?: return@alterar "Apenas prestadores podem publicar anúncios"
            if (categoria !in prestador.categorias) return@alterar "Você não atua nessa categoria"
            val texto = descricao.trim().ifBlank { prestador.descricao }
            if (id == null) {
                dao.inserir(AnuncioRow(prestadorId = prestador.id, titulo = titulo.trim(),
                    categoria = categoria, valorCentavos = centavos, descricao = texto, imagemUrl = imagemUrl))
            } else {
                val atual = dao.anuncio(id)?.takeIf { it.prestadorId == prestador.id }
                    ?: return@alterar "Anúncio não encontrado"
                dao.atualizar(atual.copy(titulo = titulo.trim(), categoria = categoria, valorCentavos = centavos,
                    descricao = texto, imagemUrl = imagemUrl))
            }
            null
        }
    }

    suspend fun removerAnuncio(id: Int): String? = alterar { dao, usuario ->
        val prestador = usuario as? Prestador ?: return@alterar "Apenas prestadores podem remover anúncios"
        val anuncio = dao.anuncio(id)?.takeIf { it.prestadorId == prestador.id }
            ?: return@alterar "Anúncio não encontrado"
        if (dao.temContratacoes(id)) dao.atualizar(anuncio.copy(ativo = false))
        else dao.excluirAnuncio(id, prestador.id)
        null
    }

    suspend fun contratar(
        anuncioId: Int, requisicao: String, data: String, horario: String, observacoes: String
    ): String? = alterar { dao, usuario ->
        val cliente = usuario as? Cliente ?: return@alterar "Apenas clientes podem contratar"
        if (requisicao.isBlank()) return@alterar "Contratação inválida"
        val repetida = dao.contratacaoPorRequisicao(requisicao)
        if (repetida != null) {
            return@alterar if (repetida.clienteId == cliente.id && repetida.anuncioId == anuncioId) null
            else "Contratação inválida"
        }
        if (!dataValida(data) || !horaValida(horario)) return@alterar "Informe uma data e horário válidos"
        val anuncio = dao.anuncio(anuncioId)?.takeIf { it.ativo && it.valorCentavos in 1..Dinheiro.LIMITE_CENTAVOS }
            ?: return@alterar "Anúncio indisponível"
        val servico = criarServico(anuncio.titulo, anuncio.categoria, Dinheiro.reais(anuncio.valorCentavos))
        val cashback = Dinheiro.cashback(anuncio.valorCentavos, servico.percentualCashback())

        // O saldo e o pedido fazem parte da mesma transação.
        if (dao.creditar(cliente.id, cashback, Dinheiro.LIMITE_CENTAVOS) != 1) {
            return@alterar "O cashback ultrapassaria o limite de saldo"
        }
        dao.inserir(ContratacaoRow(
            clienteId = cliente.id, anuncioId = anuncio.id, valorCentavos = anuncio.valorCentavos,
            cashbackCentavos = cashback, titulo = anuncio.titulo, categoria = anuncio.categoria,
            data = data, horario = horario, observacoes = observacoes.trim(), requisicao = requisicao
        ))
        null
    }

    fun minhasContratacoes(): List<Contratacao> = estado.pedidos

    suspend fun avaliarAnuncio(contratacaoId: Int, nota: Double): String? = alterar { dao, usuario ->
        val cliente = usuario as? Cliente ?: return@alterar "Faça login como cliente para avaliar"
        if (nota !in 0.0..5.0) return@alterar "A nota deve ser de 0 a 5"
        val pedido = dao.contratacao(contratacaoId)?.takeIf { it.clienteId == cliente.id }
            ?: return@alterar "Você só pode avaliar serviços que contratou"
        if (dao.foiAvaliada(pedido.id)) return@alterar "Você já avaliou esta contratação"
        dao.inserir(AvaliacaoRow(anuncioId = pedido.anuncioId, nota = nota, contratacaoId = pedido.id))
        null
    }

    suspend fun abrirConversa(prestadorId: Int): Conversa? {
        var id: Int? = null
        val erro = alterar { dao, usuario ->
            val cliente = usuario as? Cliente ?: return@alterar "Apenas clientes podem iniciar uma conversa"
            if (buscarPrestador(prestadorId) == null) return@alterar "Prestador não encontrado"
            id = dao.conversaDoPar(cliente.id, prestadorId)?.id
                ?: dao.inserir(ConversaRow(clienteId = cliente.id, prestadorId = prestadorId)).toInt()
            null
        }
        return if (erro == null) id?.let(::buscarConversa) else null
    }

    fun buscarConversa(conversaId: Int): Conversa? = estado.conversas.firstOrNull { it.id == conversaId }

    fun minhasConversas(): List<Conversa> = estado.conversas

    suspend fun enviarMensagem(conversaId: Int, texto: String): String? = alterar { dao, usuario ->
        val autor = usuario ?: return@alterar "Faça login para conversar"
        val conversa = dao.conversaPermitida(conversaId, autor.id) ?: return@alterar "Conversa não encontrada"
        if (texto.isBlank()) return@alterar "Digite uma mensagem"
        dao.inserir(MensagemRow(conversaId = conversa.id, autorId = autor.id, texto = texto.trim(),
            instante = System.currentTimeMillis()))
        null
    }

    private suspend fun alterar(operacao: suspend (DracmaDao, Usuario?) -> String?): String? = executar {
        try {
            val dao = banco.dao()
            val usuario = usuarioLogado
            var dados: EstadoRepositorio? = null
            val erro = banco.withTransaction {
                val resultado = operacao(dao, usuario)
                if (resultado == null) dados = lerEstado(dao, usuario?.id)
                resultado
            }
            dados?.let { estado = it }
            erro
        } catch (_: SQLiteException) {
            "Não foi possível gravar os dados. Tente novamente."
        } catch (_: IOException) {
            "Não foi possível gravar os dados. Tente novamente."
        } catch (_: GeneralSecurityException) {
            "Não foi possível gravar as credenciais locais."
        } catch (_: JSONException) {
            "Não foi possível ler as credenciais locais."
        }
    }

    private suspend fun <T> executar(operacao: suspend () -> T): T = mutex.withLock {
        // Uma operação iniciada termina mesmo se a tela for fechada durante a gravação.
        withContext(Dispatchers.IO + NonCancellable) { operacao() }
    }
}

private data class EstadoRepositorio(
    val usuario: Usuario? = null,
    val prestadores: Map<Int, Prestador> = emptyMap(),
    val anuncios: List<Anuncio> = emptyList(),
    val pedidos: List<Contratacao> = emptyList(),
    val conversas: List<Conversa> = emptyList()
)

private suspend fun lerEstado(dao: DracmaDao, usuarioId: Int?): EstadoRepositorio {
    val usuarios = dao.usuarios().associateBy { it.id }
    val enderecos = dao.enderecos().associate { it.usuarioId to it.endereco }
    val categorias = dao.categoriasPrestador().groupBy({ it.prestadorId }, { it.categoria })
    val anunciosRows = dao.anuncios()
    val avaliacoes = dao.avaliacoes()
    val notas = avaliacoes.groupBy({ it.anuncioId }, { it.nota })
    val notasPorPrestador = anunciosRows.groupBy { it.prestadorId }
        .mapValues { (_, anuncios) -> anuncios.flatMap { notas[it.id].orEmpty() } }

    val clientes = dao.clientes().associate { perfil ->
        val u = usuarios.getValue(perfil.usuarioId)
        u.id to Cliente(u.id, u.nome, u.email, u.nomeUsuario, u.telefone, enderecos.getValue(u.id), perfil.cpf, u.foto)
            .apply { creditarCentavos(perfil.saldoCentavos) }
    }
    val prestadores = dao.prestadores().associate { perfil ->
        val u = usuarios.getValue(perfil.usuarioId)
        val notasPrestador = notasPorPrestador[u.id].orEmpty()
        u.id to Prestador(
            u.id, u.nome, u.email, u.nomeUsuario, u.telefone, enderecos.getValue(u.id), perfil.cpfCnpj,
            perfil.descricao, categorias[u.id].orEmpty(),
            if (notasPrestador.isEmpty()) 0.0 else notasPrestador.average(), perfil.areaOutros, u.foto
        )
    }

    val anuncios = anunciosRows.associate { linha ->
        linha.id to Anuncio(linha.id, prestadores.getValue(linha.prestadorId),
            criarServico(linha.titulo, linha.categoria, Dinheiro.reais(linha.valorCentavos)), linha.descricao, linha.imagemUrl)
            .apply {
                ativo = linha.ativo
                notas[linha.id].orEmpty().forEach(::avaliar)
            }
    }

    val usuario: Usuario? = usuarioId?.let { clientes[it] ?: prestadores[it] }
    val avaliadas = avaliacoes.mapNotNull { it.contratacaoId }.toSet()
    val pedidos = if (usuario is Cliente) dao.contratacoes(usuario.id).map { linha ->
        val anuncio = anuncios.getValue(linha.anuncioId)
        val historico = Anuncio(anuncio.id, anuncio.prestador,
            criarServico(linha.titulo, linha.categoria, Dinheiro.reais(linha.valorCentavos)), anuncio.descricao, anuncio.imagemUrl)
            .apply {
                ativo = anuncio.ativo
                anuncio.listaNotas().forEach(::avaliar)
            }
        Contratacao(
            linha.id, usuario, historico, Dinheiro.reais(linha.valorCentavos),
            Dinheiro.reais(linha.cashbackCentavos), linha.id in avaliadas, linha.data, linha.horario, linha.observacoes
        )
    } else emptyList()

    val conversas = if (usuario == null) emptyList() else {
        val mensagens = dao.mensagens(usuario.id).groupBy { it.conversaId }
        dao.conversas(usuario.id).map { linha ->
            Conversa(linha.id, clientes.getValue(linha.clienteId), prestadores.getValue(linha.prestadorId)).apply {
                for (m in mensagens[linha.id].orEmpty()) {
                    adicionar(Mensagem(m.id, m.autorId, m.texto, m.instante))
                }
            }
        }.sortedByDescending { it.ultimaMensagem()?.instante ?: 0L }
    }
    return EstadoRepositorio(usuario, prestadores, anuncios.values.toList(), pedidos, conversas)
}
