package com.example.dracma.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import data.Repositorio
import kotlinx.coroutines.launch
import model.Prestador

@Composable
fun MeusAnunciosScreen(onVoltar: () -> Unit, onNovo: () -> Unit, onEditar: (Int) -> Unit) {
    if (Repositorio.usuarioLogado !is Prestador) {
        TelaProvisoria("Área do prestador") { onVoltar() }
        return
    }

    val anuncios = Repositorio.meusAnuncios()
    val escopo = rememberCoroutineScope()
    var removerId by rememberSaveable { mutableStateOf<Int?>(null) }
    var gravando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(FundoEscuro).statusBarsPadding().navigationBarsPadding()) {
        CabecalhoAnuncios("Meus anúncios", onVoltar)
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Button(onClick = onNovo, colors = ButtonDefaults.buttonColors(containerColor = RoxoBotao)) {
                    Text("Novo anúncio")
                }
            }
            erro?.let { mensagem -> item { Text(mensagem, color = CorErroTexto) } }
            if (anuncios.isEmpty()) item { Text("Você ainda não tem anúncios.", color = Color.White) }
            items(anuncios, key = { it.id }) { anuncio ->
                Column(
                    Modifier.fillMaxWidth().background(FundoCard, RoundedCornerShape(16.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ImagemAnuncio(anuncio, 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(anuncio.servico.titulo, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(
                                "${anuncio.servico.categoria.titulo} • ${formatarReais(anuncio.servico.valor)}",
                                color = Color.White
                            )
                        }
                    }
                    if (!anuncio.ativo) Text("Desativado", color = Color.White.copy(alpha = 0.7f))
                    Row {
                        TextButton(onClick = { onEditar(anuncio.id) }) { Text("Editar", color = Color.White) }
                        if (anuncio.ativo) {
                            TextButton(onClick = { removerId = anuncio.id }) { Text("Remover", color = Color.White) }
                        }
                    }
                }
            }
        }
    }

    val id = removerId
    if (id != null) {
        AlertDialog(
            onDismissRequest = { if (!gravando) removerId = null },
            title = { Text("Remover anúncio?") },
            text = { Text("Se houver contratações, o anúncio será desativado e continuará no histórico dos clientes.") },
            dismissButton = {
                TextButton(onClick = { removerId = null }, enabled = !gravando) { Text("Cancelar") }
            },
            confirmButton = {
                TextButton(
                    enabled = !gravando,
                    onClick = {
                        if (!gravando) {
                            gravando = true
                            escopo.launch {
                                try {
                                    erro = Repositorio.removerAnuncio(id)
                                    removerId = null
                                } finally {
                                    gravando = false
                                }
                            }
                        }
                    }
                ) { Text("Confirmar") }
            }
        )
    }
}

@Composable
fun EditarAnuncioScreen(anuncioId: Int?, onVoltar: () -> Unit) {
    val prestador = Repositorio.usuarioLogado as? Prestador
    val anuncio = Repositorio.meusAnuncios().firstOrNull { it.id == anuncioId }
    if (prestador == null || (anuncioId != null && anuncio == null)) {
        TelaProvisoria("Anúncio não encontrado") { onVoltar() }
        return
    }

    var titulo by rememberSaveable(anuncioId) { mutableStateOf(anuncio?.servico?.titulo.orEmpty()) }
    var preco by rememberSaveable(anuncioId) {
        mutableStateOf(anuncio?.let { formatarReais(it.servico.valor).removePrefix("R$ ") }.orEmpty())
    }
    var descricao by rememberSaveable(anuncioId) { mutableStateOf(anuncio?.descricao.orEmpty()) }
    var imagem by rememberSaveable(anuncioId) { mutableStateOf(anuncio?.imagemUrl.orEmpty()) }
    var demonstracaoEscolhida by rememberSaveable(anuncioId) { mutableStateOf(false) }
    var categoria by rememberSaveable(anuncioId) {
        mutableStateOf(anuncio?.servico?.categoria ?: prestador.categorias.firstOrNull())
    }
    var menuAberto by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    var gravando by remember { mutableStateOf(false) }
    val escopo = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(FundoEscuro).statusBarsPadding().navigationBarsPadding()) {
        CabecalhoAnuncios(if (anuncioId == null) "Novo anúncio" else "Editar anúncio", onVoltar)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CampoCadastro("Título do serviço", titulo, { titulo = it })
            CampoCadastro("Preço em reais", preco, { preco = it }, tipoTeclado = KeyboardType.Decimal)
            CampoCadastro("URL HTTPS da imagem (opcional)", imagem, {
                imagem = it
                demonstracaoEscolhida = false
            }, tipoTeclado = KeyboardType.Uri)
            TextButton(
                onClick = {
                    categoria?.let {
                        imagem = imagemDemonstracao(it)
                        demonstracaoEscolhida = true
                    }
                },
                enabled = categoria != null && !gravando
            ) {
                Text("Usar imagem de demonstração", color = Color.White)
            }
            CampoCadastro("Descrição", descricao, { descricao = it })
            Column {
                OutlinedButton(onClick = { menuAberto = true }) {
                    Text(categoria?.titulo ?: "Escolha a categoria", color = Color.White)
                }
                DropdownMenu(expanded = menuAberto, onDismissRequest = { menuAberto = false }) {
                    for (opcao in prestador.categorias) {
                        DropdownMenuItem(text = { Text(opcao.titulo) }, onClick = {
                            categoria = opcao
                            if (demonstracaoEscolhida) imagem = imagemDemonstracao(opcao)
                            menuAberto = false
                        })
                    }
                }
            }
            erro?.let { Text(it, color = CorErroTexto) }
            Button(
                enabled = !gravando && categoria != null,
                colors = ButtonDefaults.buttonColors(containerColor = RoxoBotao),
                onClick = {
                    val selecionada = categoria
                    if (!gravando && selecionada != null) {
                        gravando = true
                        escopo.launch {
                            try {
                                erro = Repositorio.salvarAnuncio(anuncioId, titulo, selecionada, preco, descricao, imagem)
                                if (erro == null) onVoltar()
                            } finally {
                                gravando = false
                            }
                        }
                    }
                }
            ) { Text("Salvar anúncio") }
        }
    }
}

@Composable
private fun CabecalhoAnuncios(titulo: String, onVoltar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(FundoCard).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onVoltar) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = Color.White)
        }
        Text(titulo, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}
