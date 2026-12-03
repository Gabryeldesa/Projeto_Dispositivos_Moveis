package data

import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import java.io.EOFException
import java.io.IOException
import java.io.InterruptedIOException

private val formatoCep = Regex("[0-9]{5}-?[0-9]{3}")

internal fun normalizarCep(entrada: String): String? =
    entrada.trim().takeIf(formatoCep::matches)?.replace("-", "")

internal data class CamposCep(val rua: String, val bairro: String, val cidade: String, val estado: String) {
    val incompletos get() = listOf(rua, bairro, cidade, estado).any(String::isBlank)

    fun preencher(manual: CamposCep) = CamposCep(
        rua.ifBlank { manual.rua }, bairro.ifBlank { manual.bairro },
        cidade.ifBlank { manual.cidade }, estado.ifBlank { manual.estado }
    )
}

internal sealed interface ResultadoCep {
    data class Encontrado(val campos: CamposCep) : ResultadoCep
    data class Erro(val mensagem: String) : ResultadoCep
}

internal class EnderecoRepository(private val api: ViaCepApi = RetrofitClient.viaCep) {
    suspend fun consultar(entrada: String): ResultadoCep {
        val cep = normalizarCep(entrada) ?: return ResultadoCep.Erro("Informe um CEP com oito dígitos.")
        return try {
            val resposta = api.consultar(cep)
            if (!resposta.isSuccessful) {
                resposta.errorBody()?.close()
                return ResultadoCep.Erro("O ViaCEP retornou um erro (HTTP ${resposta.code()}). Preencha o endereço manualmente.")
            }
            val dados = resposta.body()
            when {
                dados?.erro == true -> ResultadoCep.Erro("CEP não encontrado. Confira o número ou preencha o endereço manualmente.")
                dados == null || normalizarCep(dados.cep.orEmpty()) != cep -> respostaInvalida()
                else -> ResultadoCep.Encontrado(CamposCep(
                    dados.logradouro.orEmpty().trim(), dados.bairro.orEmpty().trim(),
                    dados.localidade.orEmpty().trim(), dados.uf.orEmpty().trim()
                ))
            }
        } catch (_: MalformedJsonException) {
            respostaInvalida()
        } catch (_: JsonParseException) {
            respostaInvalida()
        } catch (_: EOFException) {
            respostaInvalida()
        } catch (_: IllegalStateException) {
            respostaInvalida()
        } catch (_: InterruptedIOException) {
            ResultadoCep.Erro("A consulta demorou demais. Tente novamente ou preencha o endereço manualmente.")
        } catch (_: IOException) {
            ResultadoCep.Erro("Sem conexão com o ViaCEP. Preencha o endereço manualmente ou tente novamente.")
        }
    }

    private fun respostaInvalida() =
        ResultadoCep.Erro("O ViaCEP retornou dados inválidos. Preencha o endereço manualmente.")
}
