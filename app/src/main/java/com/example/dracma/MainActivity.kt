package com.example.dracma

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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
import com.example.dracma.ui.DialogoMigrarConta
import com.example.dracma.ui.MensagensAuth
import com.example.dracma.ui.PerfilPrestadorScreen
import com.example.dracma.ui.ServicosCategoriaScreen
import data.Repositorio
import model.Categoria

// Nomes das rotas em um só lugar (evita erro de digitação nas strings)
object Rotas {
    const val LOGIN = "login"
    const val COMPLETAR_PERFIL = "completar_perfil"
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
        val auth = ViewModelProvider(this)[AuthViewModel::class.java]
        setContent {
            DracmaTheme {
                val estado by inicializacao.estado.collectAsState()
                when (estado) {
                    EstadoInicializacao.PRONTO -> {
                        DisposableEffect(lifecycle, auth) {
                            val observador = LifecycleEventObserver { _, evento ->
                                if (evento == Lifecycle.Event.ON_START) auth.revalidar()
                            }
                            lifecycle.addObserver(observador)
                            onDispose { lifecycle.removeObserver(observador) }
                        }
                        DracmaApp(auth)
                    }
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
private fun DracmaApp(auth: AuthViewModel) {
    val estado by auth.estado.collectAsState()
    val estadoNavegacao = rememberSaveableStateHolder()
    var chaveAnterior by rememberSaveable { mutableStateOf<String?>(null) }
    val chave = when (val sessao = estado.sessao) {
        is SessaoAuth.Ativa -> "app:${sessao.usuarioId}:${sessao.firebaseUid.orEmpty()}"
        is SessaoAuth.Completar -> "perfil:${sessao.conta.uid}"
        else -> null
    }
    LaunchedEffect(estado.sessao) {
        if (estado.sessao != SessaoAuth.Revalidando && estado.sessao != SessaoAuth.Inicializando) {
            chaveAnterior?.takeIf { it != chave }?.let(estadoNavegacao::removeState)
            chaveAnterior = chave
        }
    }
    when (val sessao = estado.sessao) {
        SessaoAuth.Inicializando -> Centralizar { CircularProgressIndicator() }
        SessaoAuth.Indisponivel -> PainelAuth {
            Text("Firebase Authentication ainda não está configurado.", color = Color.White)
        }
        SessaoAuth.Revalidando -> PainelAuth {
            CircularProgressIndicator()
            Text("Confirmando sua sessão…", color = Color.White)
            Button(onClick = auth::sair) { Text("Sair") }
        }
        SessaoAuth.Revalidar -> PainelAuth {
            Text("Não foi possível confirmar sua sessão.", color = Color.White)
            MensagensAuth(estado)
            Button(onClick = auth::revalidar, enabled = !estado.ocupada) { Text("Tentar novamente") }
            Button(onClick = auth::sair, enabled = !estado.ocupada) { Text("Sair") }
        }
        is SessaoAuth.Verificar -> PainelAuth {
            BackHandler(enabled = estado.ocupada) {}
            Text("Verifique seu e-mail", color = Color.White)
            Text(
                "Solicite o link somente se você tem acesso a ${sessao.conta.email}.",
                color = Color.White,
                textAlign = TextAlign.Center
            )
            MensagensAuth(estado)
            Button(onClick = auth::enviarVerificacao, enabled = !estado.ocupada) { Text("Enviar link de verificação") }
            Button(onClick = auth::confirmarVerificacao, enabled = !estado.ocupada) { Text("Já verifiquei meu e-mail") }
            Button(onClick = auth::sair, enabled = !estado.ocupada) { Text("Sair") }
        }
        SessaoAuth.Entrada -> key(SessaoAuth.Entrada) { NavegacaoAuth(auth, estado) }
        is SessaoAuth.Completar -> estadoNavegacao.SaveableStateProvider(requireNotNull(chave)) {
            NavegacaoAuth(auth, estado, sessao.conta.email)
        }
        is SessaoAuth.Ativa -> estadoNavegacao.SaveableStateProvider(requireNotNull(chave)) {
            NavegacaoDracma(auth::sair)
        }
    }
}

@Composable
private fun PainelAuth(conteudo: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(FundoEscuro)
            .verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) { conteudo() }
}

@Composable
private fun NavegacaoAuth(auth: AuthViewModel, estado: EstadoAutenticacao, emailAutenticado: String? = null) {
    val nav = rememberNavController()
    val contexto = LocalContext.current
    LaunchedEffect(estado.cadastroLocalConcluido) {
        if (estado.cadastroLocalConcluido) {
            Toast.makeText(contexto, "Cadastro realizado! Faça login.", Toast.LENGTH_LONG).show()
            auth.limparMensagens()
            nav.popBackStack(Rotas.LOGIN, false)
        }
    }

    val inicio = if (emailAutenticado == null) Rotas.LOGIN else Rotas.COMPLETAR_PERFIL
    NavHost(navController = nav, startDestination = inicio) {
        composable(Rotas.LOGIN) {
            LoginScreen(auth, estado, onCadastro = {
                auth.limparMensagens()
                nav.navigate(Rotas.CADASTRO_CLIENTE)
            })
        }
        composable(Rotas.COMPLETAR_PERFIL) {
            val email = emailAutenticado ?: return@composable
            var migrar by remember { mutableStateOf(false) }
            PainelAuth {
                BackHandler(enabled = estado.ocupada) {}
                Text("Complete seu cadastro", color = Color.White)
                Text("Sua conta ainda precisa de um perfil neste dispositivo.", color = Color.White,
                    textAlign = TextAlign.Center)
                if (!migrar) MensagensAuth(estado)
                Button(onClick = {
                    auth.limparMensagens()
                    nav.navigate(Rotas.CADASTRO_CLIENTE)
                }, enabled = !estado.ocupada) { Text("Criar perfil local") }
                Button(onClick = {
                    auth.limparMensagens()
                    migrar = true
                }, enabled = !estado.ocupada) { Text("Vincular perfil local existente") }
                Button(onClick = auth::sair, enabled = !estado.ocupada) { Text("Sair") }
            }
            if (migrar) {
                DialogoMigrarConta(email, criarConta = false, estado = estado,
                    onCriar = auth::criarContaParaMigracao, onVincular = auth::vincularPerfil) {
                    migrar = false
                    auth.limparMensagens()
                }
            }
        }
        composable(Rotas.CADASTRO_CLIENTE) {
            CadastroClienteScreen(
                auth, estado, emailAutenticado,
                onPrestador = {
                    auth.limparMensagens()
                    nav.navigate(Rotas.CADASTRO_PRESTADOR)
                },
                onVoltar = {
                    auth.limparMensagens()
                    nav.popBackStack()
                }
            )
        }
        composable(Rotas.CADASTRO_PRESTADOR) {
            CadastroPrestadorScreen(auth, estado, emailAutenticado, onVoltar = {
                auth.limparMensagens()
                nav.popBackStack()
            })
        }
    }
}

@Composable
private fun NavegacaoDracma(onSair: () -> Unit) {
    val nav = rememberNavController()
    val escopo = rememberCoroutineScope()

    NavHost(navController = nav, startDestination = Rotas.HOME) {
        composable(Rotas.HOME) {
            HomeScreen(
                onSair = onSair,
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