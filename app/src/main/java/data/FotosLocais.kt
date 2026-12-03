package data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.io.IOException
import java.util.UUID

internal fun urlImagemHttps(valor: String): String? = valor.trim().takeIf { it.length <= 2048 }
    ?.toHttpUrlOrNull()?.takeIf { it.isHttps && it.username.isEmpty() && it.password.isEmpty() }?.toString()

internal suspend fun salvarComFoto(
    contexto: Context, uri: Uri?, gravar: suspend (String?) -> String?
): String? = withContext(NonCancellable) {
    val referencia = try {
        uri?.let { FotosLocais.salvar(contexto, it) }
    } catch (_: IOException) {
        return@withContext "Escolha uma imagem válida de até 15 MB."
    } catch (_: SecurityException) {
        return@withContext "O acesso à foto expirou. Selecione a imagem novamente."
    }
    var salvo = false
    try {
        val erro = gravar(referencia)
        salvo = erro == null
        erro
    } finally {
        if (!salvo) FotosLocais.remover(contexto, referencia)
    }
}

internal object FotosLocais {
    private const val LIMITE_BYTES = 15L * 1024 * 1024
    private val nomeSeguro = Regex("[0-9a-f-]{36}\\.img")

    private fun arquivo(context: Context, nome: String): File =
        File(File(context.noBackupFilesDir, "fotos"), nome)

    fun modelo(context: Context, referencia: String?): Any? {
        if (referencia == null) return null
        return if (nomeSeguro.matches(referencia)) arquivo(context, referencia) else urlImagemHttps(referencia)
    }

    suspend fun salvar(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val nome = "${UUID.randomUUID()}.img"
        val arquivo = arquivo(context, nome)
        try {
            arquivo.parentFile?.mkdirs()
            val entrada = context.contentResolver.openInputStream(uri) ?: throw IOException("Foto indisponível")
            entrada.use { fonte ->
                arquivo.outputStream().use { destino ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        ensureActive()
                        val lido = fonte.read(buffer)
                        if (lido < 0) break
                        total += lido
                        if (total > LIMITE_BYTES) throw IOException("Foto muito grande")
                        destino.write(buffer, 0, lido)
                    }
                }
            }
            val opcoes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(arquivo.path, opcoes)
            if (opcoes.outWidth <= 0 || opcoes.outHeight <= 0) throw IOException("Imagem inválida")
            nome
        } catch (erro: Exception) {
            arquivo.delete()
            throw erro
        }
    }

    suspend fun remover(context: Context, nome: String?): Unit = withContext(Dispatchers.IO) {
        if (nome != null && nomeSeguro.matches(nome)) arquivo(context, nome).delete()
    }
}
