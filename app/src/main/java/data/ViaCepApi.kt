package data

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

internal interface ViaCepApi {
    @GET("ws/{cep}/json/")
    suspend fun consultar(@Path("cep") cep: String): Response<EnderecoResponse>
}
