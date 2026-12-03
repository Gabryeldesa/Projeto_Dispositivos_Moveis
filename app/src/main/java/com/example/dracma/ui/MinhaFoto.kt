package com.example.dracma.ui

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import data.FotosLocais
import data.Repositorio
import kotlinx.coroutines.launch
import data.salvarComFoto



@Composable
internal fun DialogoMinhaFoto(fotoAtual: String?, aoFechar: () -> Unit) {
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    var escolhida by rememberSaveable { mutableStateOf<Uri?>(null) }
    var remover by rememberSaveable { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    var gravando by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!gravando) aoFechar() },
        containerColor = FundoCard,
        title = { Text("Minha foto", color = Color.White) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AvatarPadrao(110.dp, escolhida ?: fotoAtual.takeUnless { remover })
                EscolherFoto("Escolher foto", {
                    escolhida = it
                    remover = false
                    erro = null
                }, habilitado = !gravando)
                if (escolhida != null || (fotoAtual != null && !remover)) {
                    TextButton(onClick = {
                        escolhida = null
                        remover = fotoAtual != null
                    }, enabled = !gravando) { Text("Remover foto", color = Color.White) }
                }
                erro?.let { Text(it, color = CorErroTexto) }
            }
        },
        dismissButton = {
            TextButton(onClick = aoFechar, enabled = !gravando) { Text("Cancelar", color = Color.White) }
        },
        confirmButton = {
            TextButton(
                enabled = !gravando && (escolhida != null || remover),
                onClick = {
                    if (!gravando) {
                        gravando = true
                        escopo.launch {
                            try {
                                erro = salvarComFoto(contexto, escolhida) { nova ->
                                    val falha = Repositorio.atualizarMinhaFoto(nova)
                                    if (falha == null) FotosLocais.remover(contexto, fotoAtual)
                                    falha
                                }
                                if (erro == null) aoFechar()
                            } finally {
                                gravando = false
                            }
                        }
                    }
                }
            ) { Text("Salvar", color = Color.White) }
        }
    )
}
