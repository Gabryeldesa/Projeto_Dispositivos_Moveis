package model

import java.util.Calendar
import java.util.GregorianCalendar

// Recebem só os dígitos (ex.: "25122026" e "1430")
internal fun dataValida(d: String): Boolean {
    if (d.length != 8 || d.any { it !in '0'..'9' }) return false
    val dia = d.substring(0, 2).toInt()
    val mes = d.substring(2, 4).toInt()
    val ano = d.substring(4, 8).toInt()
    if (ano < 2000 || mes !in 1..12) return false
    val diasNoMes = when (mes) {
        2 -> if (ano % 4 == 0 && (ano % 100 != 0 || ano % 400 == 0)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }
    return dia in 1..diasNoMes
}

internal const val ERRO_AGENDAMENTO_PASSADO = "Informe uma data e horário que ainda não passaram."

internal fun agendamentoNaoPassou(data: String, hora: String, agora: Calendar = Calendar.getInstance()): Boolean {
    if (!dataValida(data) || !horaValida(hora)) return false
    val agendamento = GregorianCalendar(agora.timeZone).apply {
        clear()
        isLenient = false
        set(data.substring(4).toInt(), data.substring(2, 4).toInt() - 1, data.substring(0, 2).toInt(),
            hora.substring(0, 2).toInt(), hora.substring(2).toInt())
    }
    return try {
        agendamento.timeInMillis >= agora.timeInMillis
    } catch (_: IllegalArgumentException) {
        false
    }
}

internal fun horaValida(h: String): Boolean {
    if (h.length != 4 || h.any { it !in '0'..'9' }) return false
    return h.substring(0, 2).toInt() in 0..23 && h.substring(2, 4).toInt() in 0..59
}
