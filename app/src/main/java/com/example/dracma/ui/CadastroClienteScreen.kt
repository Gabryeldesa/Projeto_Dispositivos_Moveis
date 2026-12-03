package com.example.dracma.ui

import androidx.activity.compose.BackHandler
import android.net.Uri
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dracma.AuthViewModel
import com.example.dracma.EstadoAutenticacao
import data.CampoEndereco
import data.PerfilCadastro
import model.Endereco

@Composable
internal fun CadastroClienteScreen(
    auth: AuthViewModel,
    estadoAuth: EstadoAutenticacao,
    emailAutenticado: String?,
    onPrestador: () -> Unit,
    onVoltar: () -> Unit
) {
    BackHandler(enabled = estadoAuth.ocupada) {}

    var nome by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var nomeUsuario by remember { mutableStateOf("") }
    var telefone by remember { mutableStateOf("") }
    var cpf by remember { mutableStateOf("") }
    var enderecoCadastro by lembrarEnderecoCadastro()
    var foto by rememberSaveable { mutableStateOf<Uri?>(null) }
    var complemento by rememberSaveable { mutableStateOf("") }
    var numero by rememberSaveable { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var confirmacao by remember { mutableStateOf("") }
    val gravando = estadoAuth.ocupada

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FundoEscuro)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Botão do topo (como no Figma)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(
                onClick = onPrestador,
                enabled = !gravando,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.25f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
            ) {
                Text("SOU PRESTADOR DE SERVIÇO", fontSize = 10.sp)
            }
        }

        Spacer(Modifier.height(8.dp))
        AvatarPadrao(110.dp, foto)
        Spacer(Modifier.height(4.dp))
        EscolherFoto("Escolher foto", { foto = it }, habilitado = !gravando)
        if (foto != null) {
            TextButton(onClick = { foto = null }, enabled = !gravando) { Text("Remover foto") }
        }
        Spacer(Modifier.height(16.dp))

        CampoCadastro("Nome completo", nome, { nome = it })
        Spacer(Modifier.height(8.dp))
        if (emailAutenticado == null) {
            CampoCadastro("Email", email, { email = it }, tipoTeclado = KeyboardType.Email)
        } else {
            Text(emailAutenticado, color = Color.White, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(8.dp))
        CampoCadastro("Nome de usuario", nomeUsuario, { nomeUsuario = it })
        Spacer(Modifier.height(8.dp))
        CampoCadastro("Telefone", telefone, { telefone = it }, tipoTeclado = KeyboardType.Phone)
        Spacer(Modifier.height(8.dp))
        CampoCadastro("CPF", cpf, { cpf = it }, tipoTeclado = KeyboardType.Number)
        Spacer(Modifier.height(8.dp))
        CampoCep(enderecoCadastro.cep, { enderecoCadastro = enderecoCadastro.alterarCep(it) }) { cepConsultado, campos ->
            enderecoCadastro = enderecoCadastro.aplicarConsulta(cepConsultado, campos)
        }
        Spacer(Modifier.height(8.dp))
        CampoCadastro("Rua", enderecoCadastro.rua.valor, { enderecoCadastro = enderecoCadastro.copy(rua = CampoEndereco(it)) })
        Spacer(Modifier.height(8.dp))
        CampoCadastro("Complemento (opcional)", complemento, { complemento = it })
        Spacer(Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            CampoCadastro(
                "Nº", numero, { numero = it },
                modifier = Modifier.weight(1f),
                tipoTeclado = KeyboardType.Number
            )
            Spacer(Modifier.width(16.dp))
            CampoCadastro("Bairro", enderecoCadastro.bairro.valor, { enderecoCadastro = enderecoCadastro.copy(bairro = CampoEndereco(it)) }, modifier = Modifier.weight(2f))
        }
        Spacer(Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            CampoCadastro("Cidade", enderecoCadastro.cidade.valor, { enderecoCadastro = enderecoCadastro.copy(cidade = CampoEndereco(it)) }, modifier = Modifier.weight(2f))
            Spacer(Modifier.width(16.dp))
            CampoCadastro("Estado (UF)", enderecoCadastro.estado.valor, { enderecoCadastro = enderecoCadastro.copy(estado = CampoEndereco(it)) }, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))

        if (emailAutenticado == null) {
            CampoCadastro("Senha", senha, { senha = it }, senha = true)
            Spacer(Modifier.height(8.dp))
            CampoCadastro("Confirme sua senha", confirmacao, { confirmacao = it }, senha = true)
        }

        estadoAuth.erro?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = CorErroTexto, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                val endereco = enderecoCadastro
                auth.cadastrar(
                    PerfilCadastro(
                        nome = nome,
                        email = emailAutenticado ?: email,
                        nomeUsuario = nomeUsuario,
                        telefone = telefone,
                        endereco = Endereco(
                            endereco.cep, endereco.rua.valor, complemento, numero,
                            endereco.bairro.valor, endereco.cidade.valor, endereco.estado.valor
                        ),
                        documento = cpf
                    ),
                    senha, confirmacao, foto
                )
            },
            enabled = !gravando,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .height(52.dp)
        ) {
            if (gravando) CircularProgressIndicator(Modifier.size(24.dp))
            else Text("CONFIRMAR", color = RoxoBotao, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }

        TextButton(onClick = onVoltar, enabled = !gravando) {
            Text("Voltar", color = Color.White)
        }
    }
}