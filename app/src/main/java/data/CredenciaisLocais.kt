package data

import android.os.Build
import android.util.AtomicFile
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Autenticação local temporária. O arquivo fica fora do backup e do banco.
internal class CredenciaisLocais(arquivo: File) {
    private val arquivoAtomico = AtomicFile(arquivo)
    private val aleatorio = SecureRandom()

    fun gravar(senhas: Map<String, String>) {
        if (senhas.isEmpty()) return
        val dados = ler()
        for ((email, senha) in senhas) {
            val sal = ByteArray(16).also(aleatorio::nextBytes)
            val moderno = Build.VERSION.SDK_INT >= 26
            dados.put(email, JSONObject().apply {
                put("algoritmo", if (moderno) "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1")
                put("iteracoes", if (moderno) 600_000 else 1_300_000)
                put("sal", codificar(sal))
                put("hash", codificar(derivar(senha, sal, getString("algoritmo"), getInt("iteracoes"))))
            })
        }
        val saida = arquivoAtomico.startWrite()
        try {
            saida.write(dados.toString().toByteArray(Charsets.UTF_8))
            arquivoAtomico.finishWrite(saida)
        } catch (erro: Exception) {
            arquivoAtomico.failWrite(saida)
            throw erro
        }
        val gravado = ler()
        if (senhas.keys.any { gravado.optJSONObject(it)?.toString() != dados.getJSONObject(it).toString() }) {
            throw IOException("Falha ao gravar credenciais locais")
        }
    }

    fun confere(email: String, senha: String): Boolean {
        val registro = ler().optJSONObject(email) ?: return false
        val tentativa = derivar(
            senha, Base64.decode(registro.getString("sal"), Base64.NO_WRAP),
            registro.getString("algoritmo"), registro.getInt("iteracoes")
        )
        return MessageDigest.isEqual(tentativa, Base64.decode(registro.getString("hash"), Base64.NO_WRAP))
    }

    private fun ler(): JSONObject =
        if (arquivoAtomico.baseFile.exists() || File(arquivoAtomico.baseFile.path + ".bak").exists()) {
            JSONObject(arquivoAtomico.readFully().toString(Charsets.UTF_8))
        } else {
            JSONObject()
        }

    private fun derivar(senha: String, sal: ByteArray, algoritmo: String, iteracoes: Int): ByteArray {
        val caracteres = senha.toCharArray()
        val parametros = PBEKeySpec(caracteres, sal, iteracoes, 256)
        caracteres.fill('\u0000')
        return try {
            SecretKeyFactory.getInstance(algoritmo).generateSecret(parametros).encoded
        } finally {
            parametros.clearPassword()
        }
    }

    private fun codificar(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
}
