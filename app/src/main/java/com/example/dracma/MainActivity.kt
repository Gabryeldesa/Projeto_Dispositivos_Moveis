package com.example.dracma

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.launch
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.dracma.ui.AvaliarPrestadorScreen
import com.example.dracma.ui.MeusPedidosScreen
import com.example.dracma.ui.FundoEscuro
import com.example.dracma.ui.MeusAnunciosScreen
import com.example.dracma.ui.EditarAnuncioScreen
import com.example.dracma.ui.TelaProvisoria
import com.example.dracma.ui.CadastroClienteScreen
import com.example.dracma.ui.ChatScreen
import com.example.dracma.ui.ConversasScreen
import com.example.dracma.ui.CadastroPrestadorScreen
import com.example.dracma.ui.ContratarServicoScreen
import com.example.dracma.ui.DracmaTheme
import com.example.dracma.ui.HomeScreen
import com.example.dracma.ui.LoginScreen
import com.example.dracma.ui.PerfilPrestadorScreen
import com.example.dracma.ui.ServicosCategoriaScreen
import data.Repositorio
import model.Categoria

// Nomes das rotas em um só lugar (evita erro de digitação nas strings)
object Rotas {
    const val LOGIN = "login"
    const val CADASTRO_CLIENTE = "cadastro_cliente"
    const val CADASTRO_PRESTADOR = "cadastro_prestador"
    const val HOME = "home"

    // O {prestadorId} é um argumento: a rota muda conforme o prestador escolhido
    const val PERFIL_PRESTADOR = "perfil_prestador/{prestadorId}"
    const val CHAT = "chat/{conversaId}"
    const val CONVERSAS = "conversas"
    const val MEUS_PEDIDOS = "meus_pedidos"
    const val AVALIAR_PRESTADOR = "avaliar_prestador/{contratacaoId}"
    const val MEUS_ANUNCIOS = "meus_anuncios"
    const val NOVO_ANUNCIO = "novo_anuncio"
    const val EDITAR_ANUNCIO = "editar_anuncio/{anuncioId}"

    // Telas 5 e 7
    const val SERVICOS_CATEGORIA = "servicos_categoria/{categoria}"
    const val CONTRATAR = "contratar/{anuncioId}"

    // Montam a rota já com o id dentro. Use estas funções na hora de navegar.
    fun perfilPrestador(id: Int) = "perfil_prestador/$id"
    fun chat(conversaId: Int) = "chat/$conversaId"
    fun avaliarPrestador(contratacaoId: Int) = "avaliar_prestador/$contratacaoId"
    fun editarAnuncio(anuncioId: Int) = "editar_anuncio/$anuncioId"
    fun servicosCategoria(categoria: Categoria) = "servicos_categoria/${categoria.name}"
    fun contratar(anuncioId: Int) = "contratar/$anuncioId"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val inicializacao = ViewModelProvider(this)[InicializacaoViewModel::class.java]
        setContent {
            DracmaTheme {
                val estado by inicializacao.estado.collectAsState()
                when (estado) {
                    EstadoInicializacao.PRONTO -> DracmaApp()
                    EstadoInicializacao.CARREGANDO -> Centralizar { CircularProgressIndicator() }
                    EstadoInicializacao.ERRO -> Centralizar {
                        Text("Não foi possível carregar os dados do Dracma.", color = Color.White)
                        Button(onClick = inicializacao::carregar) { Text("Tentar novamente") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Centralizar(conteudo: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(FundoEscuro),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) { conteudo() }
}

@Composable
fun DracmaApp() {
    val usuarioId = Repositorio.usuarioLogado?.id
    // Cada sessão recebe sua própria pilha de navegação.
    key(usuarioId) { NavegacaoDracma(usuarioId != null) }
}

@Composable
private fun NavegacaoDracma(logado: Boolean) {
    val nav = rememberNavController()
    val escopo = rememberCoroutineScope()

    if (!logado) {
        NavHost(navController = nav, startDestination = Rotas.LOGIN) {
            composable(Rotas.LOGIN) {
                LoginScreen(onCadastro = { nav.navigate(Rotas.CADASTRO_CLIENTE) })
            }
            composable(Rotas.CADASTRO_CLIENTE) {
                CadastroClienteScreen(
                    onCadastrado = { nav.popBackStack() },
                    onPrestador = { nav.navigate(Rotas.CADASTRO_PRESTADOR) },
                    onVoltar = { nav.popBackStack() }
                )
            }
            composable(Rotas.CADASTRO_PRESTADOR) {
                CadastroPrestadorScreen(
                    onCadastrado = { nav.popBackStack(Rotas.LOGIN, false) },
                    onVoltar = { nav.popBackStack() }
                )
            }

        }
        return
    }

    NavHost(navController = nav, startDestination = Rotas.HOME) {
        composable(Rotas.HOME) {
            HomeScreen(
                onSair = { escopo.launch { Repositorio.sair() } },
                // Clicar num anúncio do feed abre o perfil de quem oferece o serviço
                onAnuncio = { anuncioId ->
                    val anuncio = Repositorio.buscarAnuncios().firstOrNull { it.id == anuncioId }
                    if (anuncio != null) {
                        nav.navigate(Rotas.perfilPrestador(anuncio.prestador.id))
                    }
                },
                onCategoria = { categoria -> nav.navigate(Rotas.servicosCategoria(categoria)) },
                onChat = { nav.navigate(Rotas.CONVERSAS) },
                onMeusPedidos = { nav.navigate(Rotas.MEUS_PEDIDOS) },
                onMeusAnuncios = { nav.navigate(Rotas.MEUS_ANUNCIOS) }
            )
        }

        // Lista de conversas: a porta de entrada do chat
        composable(Rotas.CONVERSAS) {
            ConversasScreen(
                onVoltar = { nav.popBackStack() },
                onAbrirConversa = { conversaId -> nav.navigate(Rotas.chat(conversaId)) }
            )
        }

        // Tela 6 - Perfil do prestador
        composable(
            route = Rotas.PERFIL_PRESTADOR,
            arguments = listOf(navArgument("prestadorId") { type = NavType.IntType })
        ) { entrada ->
            // Pega o id que veio dentro da rota
            val prestadorId = entrada.arguments?.getInt("prestadorId") ?: 0
            PerfilPrestadorScreen(
                prestadorId = prestadorId,
                onVoltar = { nav.popBackStack() },
                onConversar = { id ->
                    escopo.launch {
                        Repositorio.abrirConversa(id)?.let { conversa ->
                            if (nav.currentDestination?.route == Rotas.PERFIL_PRESTADOR) {
                                nav.navigate(Rotas.chat(conversa.id)) { launchSingleTop = true }
                            }
                        }
                    }
                },
                // Agora usa a tela 7 de verdade (substitui o "contratar direto" temporário)
                onContratar = { anuncioId -> nav.navigate(Rotas.contratar(anuncioId)) }
            )
        }

        // Tela 9 - Chat
        composable(
            route = Rotas.CHAT,
            arguments = listOf(navArgument("conversaId") { type = NavType.IntType })
        ) { entrada ->
            val conversaId = entrada.arguments?.getInt("conversaId") ?: 0
            ChatScreen(
                conversaId = conversaId,
                onVoltar = { nav.popBackStack() }
            )
        }

        // Tela 5 - Serviços da categoria
        composable(
            Rotas.SERVICOS_CATEGORIA,
            arguments = listOf(navArgument("categoria") { type = NavType.StringType })
        ) { entry ->
            val categoria = Categoria.entries.firstOrNull { it.name == entry.arguments?.getString("categoria") }
            if (categoria == null) {
                TelaProvisoria("Categoria não encontrada") { nav.popBackStack() }
                return@composable
            }
            ServicosCategoriaScreen(
                categoria = categoria,
                onVoltar = { nav.popBackStack() },
                onPerfil = { nav.navigate(Rotas.perfilPrestador(it.prestador.id)) },
                onContratar = { nav.navigate(Rotas.contratar(it.id)) }
            )
        }

        // Tela 7 - Contratar serviço
        composable(
            Rotas.CONTRATAR,
            arguments = listOf(navArgument("anuncioId") { type = NavType.IntType })
        ) { entry ->
            val anuncio = Repositorio.buscarAnuncios().firstOrNull {
                it.id == entry.arguments?.getInt("anuncioId")
            }
            if (anuncio != null) {
                ContratarServicoScreen(
                    anuncio = anuncio,
                    onVoltar = { nav.popBackStack() },
                    // Depois de contratar, vai para "Meus pedidos" (a tela 8 já existe na main)
                    onContratado = {
                        nav.navigate(Rotas.MEUS_PEDIDOS) {
                            popUpTo(Rotas.CONTRATAR) { inclusive = true }
                        }
                    }
                )
            } else {
                TelaProvisoria("Anúncio indisponível") { nav.popBackStack() }
            }
        }

        // Meus pedidos: serviços que o cliente contratou
        composable(Rotas.MEUS_PEDIDOS) {
            MeusPedidosScreen(
                onVoltar = { nav.popBackStack() },
                onAvaliar = { contratacaoId -> nav.navigate(Rotas.avaliarPrestador(contratacaoId)) }
            )
        }

        composable(Rotas.MEUS_ANUNCIOS) {
            MeusAnunciosScreen(
                onVoltar = { nav.popBackStack() },
                onNovo = { nav.navigate(Rotas.NOVO_ANUNCIO) },
                onEditar = { nav.navigate(Rotas.editarAnuncio(it)) }
            )
        }
        composable(Rotas.NOVO_ANUNCIO) {
            EditarAnuncioScreen(anuncioId = null, onVoltar = { nav.popBackStack() })
        }
        composable(Rotas.EDITAR_ANUNCIO, arguments = listOf(navArgument("anuncioId") { type = NavType.IntType })) {
            EditarAnuncioScreen(anuncioId = it.arguments?.getInt("anuncioId") ?: 0,
                onVoltar = { nav.popBackStack() })
        }

        composable(
            route = Rotas.AVALIAR_PRESTADOR,
            arguments = listOf(navArgument("contratacaoId") { type = NavType.IntType })
        ) { entrada ->
            val contratacaoId = entrada.arguments?.getInt("contratacaoId") ?: 0
            AvaliarPrestadorScreen(
                contratacaoId = contratacaoId,
                onVoltar = { nav.popBackStack() },
                onConcluido = { nav.popBackStack() }
            )
        }
    }
}