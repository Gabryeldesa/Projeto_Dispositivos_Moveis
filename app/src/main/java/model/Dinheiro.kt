package model

import java.math.BigDecimal
import java.math.RoundingMode

internal object Dinheiro {
    const val LIMITE_CENTAVOS = 999_999_999_999L

    fun centavos(valor: Double): Long? =
        if (valor.isFinite() && valor >= 0) centavos(BigDecimal.valueOf(valor)) else null

    fun centavos(valor: BigDecimal): Long? {
        if (valor.signum() < 0 || valor > decimal(LIMITE_CENTAVOS)) return null
        return valor.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
    }

    fun lerPreco(texto: String): Long? {
        val valor = texto.trim()
        if (!Regex("[0-9]{1,10}([.,][0-9]{1,2})?").matches(valor)) return null
        return centavos(BigDecimal(valor.replace(',', '.')))?.takeIf { it > 0 }
    }

    fun decimal(centavos: Long): BigDecimal = BigDecimal.valueOf(centavos, 2)

    fun reais(centavos: Long): Double = decimal(centavos).toDouble()

    fun cashback(valor: Long, percentual: Double): Long =
        BigDecimal.valueOf(valor).multiply(BigDecimal.valueOf(percentual))
            .setScale(0, RoundingMode.HALF_UP).longValueExact()
}
