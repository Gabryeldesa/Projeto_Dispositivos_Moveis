package com.example.dracma.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.dracma.EstadoAutenticacao

@Composable
internal fun DialogoRecuperarSenha(
    emailInicial: String, estado: EstadoAutenticacao, onEnviar: (String) -> Unit, onFechar: () -> Unit
) {
    var email by remember { mutableStateOf(emailInicial) }
    DialogoAutenticacao("Redefinir senha", "Enviar link", estado, onFechar, { onEnviar(email) }) {
        CampoCadastro("E-mail", email, { email = it }, tipoTeclado = KeyboardType.Email)
        Text("Informe um endereço de e-mail seu.", color = Color.White)
    }
}

@Composable
internal fun DialogoMigrarConta(
    emailInicial: String,
    criarConta: Boolean,
    estado: EstadoAutenticacao,
    onCriar: (String, String, String, String) -> Unit,
    onVincular: (String) -> Unit,
    onFechar: () -> Unit
) {
    var email by remember { mutableStateOf(emailInicial) }
    var senhaLocal by remember { mutableStateOf("") }
    var novaSenha by remember { mutableStateOf("") }
    var confirmacao by remember { mutableStateOf("") }
    DialogoAutenticacao(
        titulo = "Migrar conta local",
        acao = if (criarConta) "Criar conta" else "Vincular perfil",
        estado = estado,
        onFechar = onFechar,
        onConfirmar = {
            if (criarConta) onCriar(email, senhaLocal, novaSenha, confirmacao)
            else onVincular(senhaLocal)
        }
    ) {
        if (criarConta) {
            Text("Use seu e-mail do perfil local. Se já tem uma conta Firebase, entre com ela para vincular.", color = Color.White)
            CampoCadastro("E-mail do perfil local", email, { email = it }, tipoTeclado = KeyboardType.Email)
        } else {
            Text("Vincule seu perfil local a $emailInicial para manter seus dados.", color = Color.White)
        }
        CampoCadastro("Senha local antiga", senhaLocal, { senhaLocal = it }, senha = true)
        if (criarConta) {
            CampoCadastro("Nova senha (mínimo de 8 caracteres)", novaSenha, { novaSenha = it }, senha = true)
            CampoCadastro("Confirme a nova senha", confirmacao, { confirmacao = it }, senha = true)
        }
    }
}

@Composable
internal fun MensagensAuth(estado: EstadoAutenticacao) {
    estado.erro?.let { Text(it, color = CorErroTexto) }
    estado.aviso?.let { Text(it, color = Color.White) }
    if (estado.ocupada) CircularProgressIndicator()
}

@Composable
private fun DialogoAutenticacao(
    titulo: String,
    acao: String,
    estado: EstadoAutenticacao,
    onFechar: () -> Unit,
    onConfirmar: () -> Unit,
    conteudo: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!estado.ocupada) onFechar() },
        containerColor = FundoCard,
        title = { Text(titulo, color = Color.White) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                conteudo()
                MensagensAuth(estado)
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirmar, enabled = !estado.ocupada && estado.aviso == null) {
                Text(acao, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onFechar, enabled = !estado.ocupada) {
                Text("Fechar", color = Color.White)
            }
        }
    )
}
