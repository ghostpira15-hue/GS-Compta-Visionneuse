package fr.gscompta.pulse.core

import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FR = Locale.FRANCE

fun fmtEUR(c: Long): String {
    val f = NumberFormat.getNumberInstance(FR).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }
    return (f.format(c / 100.0) + " €").replace(' ', ' ')
}
private fun num(q: Double): String = NumberFormat.getNumberInstance(FR).apply { maximumFractionDigits = 3 }.format(round3(q)).replace(' ', ' ')
fun fmtQty(q: Double, unit: QtyUnit): String = when {
    unit == QtyUnit.U -> "${num(q)} u"
    kotlin.math.abs(q) >= 1000 -> "${num(q / 1000)} ${unit.big}"
    else -> "${num(q)} ${unit.base}"
}
fun fmtDate(d: String?, pattern: String = "d MMM"): String = if (d == null) "—" else LocalDate.parse(d).format(DateTimeFormatter.ofPattern(pattern, FR))
fun fmtPct(r: Double?): String = if (r == null) "—" else NumberFormat.getNumberInstance(FR).apply { maximumFractionDigits = 1 }.format(r * 100) + " %"

/** Saisie en euros : « 12,5 », « 1 250,00 € ». Retourne null si invalide (pas plus de 2 décimales). */
fun parseEUR(str: String): Long? {
    val t = str.replace(Regex("[\\s  €]"), "").replace(',', '.')
    if (!Regex("""^-?\d+(\.\d{1,2})?$""").matches(t)) return null
    return java.math.BigDecimal(t).movePointRight(2).toLong()
}
fun parseQty(str: String): Double? = str.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
