package com.example.dracma

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import data.Repositorio
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal enum class EstadoInicializacao { CARREGANDO, PRONTO, ERRO }

internal class InicializacaoViewModel(application: Application) : AndroidViewModel(application) {
    private val _estado = MutableStateFlow(EstadoInicializacao.CARREGANDO)
    val estado = _estado.asStateFlow()

    init {
        carregar()
    }

    fun carregar() {
        viewModelScope.launch {
            _estado.value = EstadoInicializacao.CARREGANDO
            try {
                Repositorio.iniciar(getApplication())
                _estado.value = EstadoInicializacao.PRONTO
            } catch (cancelado: CancellationException) {
                throw cancelado
            } catch (erro: Exception) {
                // Registra somente o tipo do erro. O arquivo legado pode conter dados pessoais.
                Log.e("Dracma", "Falha ao abrir o banco local (${erro.javaClass.simpleName})")
                _estado.value = EstadoInicializacao.ERRO
            }
        }
    }
}
