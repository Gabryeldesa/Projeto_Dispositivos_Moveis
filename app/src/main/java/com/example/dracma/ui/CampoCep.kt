package com.example.dracma.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import data.CampoEndereco
import data.CamposCep
import data.EnderecoCadastro
import data.EnderecoRepository
import data.ResultadoCep
import data.normalizarCep
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class EstadoCep(
    val carregando: Boolean = false,
    val cep: String? = null,
    val resultado: ResultadoCep? = null,
    val mensagem: String? = null
)

internal class CepViewModel : ViewModel() {
    private val repositorio = EnderecoRepository()
    private val _estado = MutableStateFlow(EstadoCep())
    val estado = _estado.asStateFlow()
    private var consulta: Job? = null

    fun editar() {
        consulta?.cancel()
        _estado.value = EstadoCep()
    }

    fun buscar(entrada: String) {
        if (_estado.value.carregando) return
        val cep = normalizarCep(entrada)
        if (cep == null) {
            _estado.value = EstadoCep(resultado = ResultadoCep.Erro("Informe um CEP com oito dígitos."))
            return
        }
        _estado.value = EstadoCep(carregando = true, cep = cep)
        consulta = viewModelScope.launch {
            val resultado = repositorio.consultar(cep)
            ensureActive()
            _estado.value = EstadoCep(cep = cep, resultado = resultado)
        }
    }

    fun consumir(estadoEntregue: EstadoCep): CamposCep? {
        if (_estado.value !== estadoEntregue) return null
        val campos = (estadoEntregue.resultado as? ResultadoCep.Encontrado)?.campos ?: return null
        _estado.value = EstadoCep(
            mensagem = if (campos.incompletos) "Preencha manualmente os campos que o ViaCEP não informou." else null
        )
        return campos
    }
}

private val enderecoSaver = listSaver<EnderecoCadastro, Any>(
    save = { endereco ->
        listOf(endereco.cep) + listOf(endereco.rua, endereco.bairro, endereco.cidade, endereco.estado)
            .flatMap { listOf(it.valor, it.automatico) }
    },
    restore = {
        EnderecoCadastro(
            cep = it[0] as String,
            rua = CampoEndereco(it[1] as String, it[2] as Boolean),
            bairro = CampoEndereco(it[3] as String, it[4] as Boolean),
            cidade = CampoEndereco(it[5] as String, it[6] as Boolean),
            estado = CampoEndereco(it[7] as String, it[8] as Boolean)
        )
    }
)

@Composable
internal fun lembrarEnderecoCadastro(): MutableState<EnderecoCadastro> =
    rememberSaveable(stateSaver = enderecoSaver) { mutableStateOf(EnderecoCadastro()) }

@Composable
internal fun CampoCep(cep: String, aoDigitar: (String) -> Unit, aoPreencher: (String, CamposCep) -> Unit) {
    val consulta: CepViewModel = viewModel()
    val estado by consulta.estado.collectAsState()
    LaunchedEffect(cep, estado) {
        val consultado = estado.cep
        if (consultado != null && consultado == normalizarCep(cep)) {
            consulta.consumir(estado)?.let { aoPreencher(consultado, it) }
        }
    }

    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CampoCadastro("CEP", cep, {
                if (it != cep && (normalizarCep(cep) == null || normalizarCep(it) != normalizarCep(cep))) {
                    consulta.editar()
                }
                aoDigitar(it)
            }, modifier = Modifier.weight(1f), tipoTeclado = KeyboardType.Number)
            IconButton(onClick = { consulta.buscar(cep) }, enabled = !estado.carregando) {
                if (estado.carregando) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Search, contentDescription = "Buscar CEP", tint = Color.White)
                }
            }
        }
        val mensagem = (estado.resultado as? ResultadoCep.Erro)?.mensagem ?: estado.mensagem
        mensagem?.let {
            val cor = if (estado.resultado is ResultadoCep.Erro) CorErroTexto else Color.White
            Text(it, color = cor, fontSize = 13.sp)
        }
    }
}
