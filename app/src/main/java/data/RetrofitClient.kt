package data

import com.google.gson.GsonBuilder
import com.google.gson.Strictness
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

internal object RetrofitClient {
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .build()

    val viaCep: ViaCepApi by lazy { criarViaCep("https://viacep.com.br/".toHttpUrl()) }

    fun criarViaCep(url: HttpUrl, cliente: OkHttpClient = http): ViaCepApi = Retrofit.Builder()
        .baseUrl(url)
        .client(cliente)
        .addConverterFactory(GsonConverterFactory.create(GsonBuilder().setStrictness(Strictness.STRICT).create()))
        .build()
        .create(ViaCepApi::class.java)
}
