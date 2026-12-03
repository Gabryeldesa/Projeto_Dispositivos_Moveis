package com.example.dracma.ui

import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import data.CampoEndereco
import data.Repositorio
import model.Endereco

@Composable
fun CadastroClienteScreen(
    onCadastrado: () -> Unit,
    onPrestador: () -> Unit,
    onVoltar: () -> Unit
) {
    val context = LocalContext.current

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
    var erro by remember { mutableStateOf<String?>(null) }
    val escopo = rememberCoroutineScope()
    var gravando by remember { mutableStateOf(false) }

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
        CampoCadastro("Email", email, { email = it }, tipoTeclado = KeyboardType.Email)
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

        CampoCadastro("Senha", senha, { senha = it }, senha = true)
        Spacer(Modifier.height(8.dp))
        CampoCadastro("Confirme sua senha", confirmacao, { confirmacao = it }, senha = true)

        erro?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = CorErroTexto, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                val enderecoAtual = enderecoCadastro
                val cep = enderecoAtual.cep
                val rua = enderecoAtual.rua.valor
                val bairro = enderecoAtual.bairro.valor
                val cidade = enderecoAtual.cidade.valor
                val estado = enderecoAtual.estado.valor
                if (cep.isBlank() || rua.isBlank() || numero.isBlank() ||
                    bairro.isBlank() || cidade.isBlank() || estado.isBlank()
                ) {
                    erro = "Preencha o endereço completo"
                } else {
                    if (!gravando) {
                        gravando = true
                        escopo.launch {
                            try {
                                val resultado = salvarComFoto(context, foto) { referencia ->
                                    Repositorio.cadastrarCliente(
                                        nome = nome.trim(),
                                        email = email.trim(),
                                        nomeUsuario = nomeUsuario.trim(),
                                        telefone = telefone.trim(),
                                        endereco = Endereco(
                                            cep.trim(), rua.trim(), complemento.trim(), numero.trim(),
                                            bairro.trim(), cidade.trim(), estado.trim().uppercase()
                                        ),
                                        cpf = cpf.trim(),
                                        senha = senha,
                                        confirmacao = confirmacao,
                                        foto = referencia
                                    )
                                }
                                erro = resultado
                                if (resultado == null) {
                                    Toast.makeText(context, "Cadastro realizado! Faça login.", Toast.LENGTH_LONG).show()
                                    onCadastrado()
                                }
                            } finally {
                                gravando = false
                            }
                        }
                    }
                }
            },
            enabled = !gravando,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .height(52.dp)
        ) {
            Text("CONFIRMAR", color = RoxoBotao, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }

        TextButton(onClick = onVoltar) {
            Text("Voltar ao login", color = Color.White)
        }
    }
}