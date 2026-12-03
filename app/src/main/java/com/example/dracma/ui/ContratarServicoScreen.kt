package com.example.dracma.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import data.Repositorio
import androidx.compose.runtime.saveable.rememberSaveable
import model.ERRO_AGENDAMENTO_PASSADO
import model.agendamentoNaoPassou
import model.dataValida
import model.horaValida
import java.util.UUID
import model.Anuncio

// Tela 7 - Contratar serviço: resumo do anúncio, dados do agendamento e confirmação
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContratarServicoScreen(
    anuncio: Anuncio,
    onVoltar: () -> Unit,
    onContratado: () -> Unit
) {
    var data by rememberSaveable { mutableStateOf("") }
    var horario by rememberSaveable { mutableStateOf("") }
    var observacoes by rememberSaveable { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    val escopo = rememberCoroutineScope()
    var gravando by remember { mutableStateOf(false) }
    var sucesso by rememberSaveable { mutableStateOf(false) }
    val requisicao = rememberSaveable { UUID.randomUUID().toString() }

    val servico = anuncio.servico
    val cashback = servico.calcularCashback()

    Scaffold(
        containerColor = FundoEscuro,
        topBar = {
            TopAppBar(
                title = { Text("Contratar serviço", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onVoltar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = FundoEscuro)
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Resumo do anúncio
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(FundoCard, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ImagemAnuncio(anuncio, 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(servico.titulo, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(anuncio.prestador.nome, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        NotaAnuncio(anuncio.notaMedia())
                        Spacer(Modifier.height(8.dp))
                        Text(servico.descricaoCategoria(), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                CampoMascara("Data", data, { data = it }, "##/##/####", "dd/mm/aaaa", Modifier.weight(1f))
                Spacer(Modifier.padding(6.dp))
                CampoMascara("Horário", horario, { horario = it }, "##:##", "hh:mm", Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            CampoCadastro("Observações (opcional)", observacoes, { observacoes = it })

            Spacer(Modifier.height(24.dp))
            LinhaValor("Valor do serviço", formatarReais(servico.valor))
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Cashback", color = Color.White, modifier = Modifier.weight(1f))
                MoedaDrac(20.dp)
                Text(" +${formatarCoins(cashback)}", color = Color.White, fontWeight = FontWeight.Bold)
            }

            erro?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = CorErroTexto, fontSize = 14.sp)
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    if (!dataValida(data)) {
                        erro = "Informe uma data válida (dd/mm/aaaa)."
                    } else if (!horaValida(horario)) {
                        erro = "Informe um horário válido (hh:mm)."
                    } else if (!agendamentoNaoPassou(data, horario)) {
                        erro = ERRO_AGENDAMENTO_PASSADO
                    } else if (!gravando && !sucesso) {
                        gravando = true
                        escopo.launch {
                            try {
                                erro = Repositorio.contratar(anuncio.id, requisicao, data, horario, observacoes)
                                sucesso = erro == null
                            } finally {
                                gravando = false
                            }
                        }
                    }
                },
                enabled = !gravando && !sucesso,
                colors = ButtonDefaults.buttonColors(containerColor = RoxoBotao),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) { Text("Confirmar contratação", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (sucesso) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Serviço contratado!") },
            text = {
                Text(
                    "Agendado para ${aplicarMascara(data, "##/##/####")} às " +
                            "${aplicarMascara(horario, "##:##")}.\n" +
                            "Você ganhou ${formatarCoins(cashback)} Drac Coins de cashback."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    sucesso = false
                    onContratado()
                }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun LinhaValor(rotulo: String, valor: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(rotulo, color = Color.White, modifier = Modifier.weight(1f))
        Text(valor, color = Color.White, fontWeight = FontWeight.Bold)
    }
}


// ---------- Campos com máscara (data e horário) ----------

// Guarda só os dígitos; a máscara é aplicada apenas na hora de mostrar
@Composable
private fun CampoMascara(
    rotulo: String,
    digitos: String,
    aoMudar: (String) -> Unit,
    mascara: String,
    dica: String,
    modifier: Modifier = Modifier
) {
    val maximo = mascara.count { it == '#' }
    Column(modifier) {
        Text(rotulo, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        TextField(
            value = digitos,
            onValueChange = { novo -> aoMudar(novo.filter { it.isDigit() }.take(maximo)) },
            singleLine = true,
            placeholder = { Text(dica, color = Color.White.copy(alpha = 0.4f)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            visualTransformation = MascaraVisual(mascara),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedIndicatorColor = Color.White,
                unfocusedIndicatorColor = Color.LightGray,
                cursorColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// Coloca as barras / dois-pontos na exibição: "25122026" vira "25/12/2026"
private class MascaraVisual(private val mascara: String) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digitos = text.text
        val saida = aplicarMascara(digitos, mascara)

        val mapa = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                var posicao = 0
                var contados = 0
                for (c in mascara) {
                    if (contados >= offset) break
                    posicao++
                    if (c == '#') contados++
                }
                return posicao.coerceAtMost(saida.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                val usados = mascara.take(offset).count { it == '#' }
                return usados.coerceAtMost(digitos.length)
            }
        }
        return TransformedText(AnnotatedString(saida), mapa)
    }
}

private fun aplicarMascara(digitos: String, mascara: String): String {
    val saida = StringBuilder()
    var i = 0
    for (c in mascara) {
        if (i >= digitos.length) break
        if (c == '#') {
            saida.append(digitos[i])
            i++
        } else {
            saida.append(c)
        }
    }
    return saida.toString()
}
