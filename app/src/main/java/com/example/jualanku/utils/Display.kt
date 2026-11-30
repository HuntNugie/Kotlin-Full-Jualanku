package com.example.jualanku.utils

import com.example.jualanku.model.InventoryException
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val indonesian = Locale.forLanguageTag("id-ID")

fun rupiah(amount: Long): String = rupiah(BigDecimal.valueOf(amount))

fun rupiah(amount: BigDecimal): String =
    "Rp" + NumberFormat.getIntegerInstance(indonesian).format(amount.setScale(0, RoundingMode.HALF_UP))

fun quantity(amount: Long): String = BigDecimal.valueOf(amount, 3).stripTrailingZeros().toPlainString().replace('.', ',')

fun hasUnitName(unit: String): Boolean = unit.any(Char::isLetter)

fun stockText(amount: Long, unit: String): String {
    val value = quantity(amount)
    val label = unit.trim()
    return when {
        label.isEmpty() -> value
        hasUnitName(label) -> "$value $label"
        else -> "$value (satuan: $label)"
    }
}

fun parseQuantity(text: String): Long {
    val value = text.trim()
    if (!value.matches(Regex("[0-9]+([,.][0-9]{1,3})?"))) {
        throw InventoryException("Isi jumlah dengan angka dan maksimal tiga desimal.")
    }
    return try {
        value.replace(',', '.').toBigDecimal().movePointRight(3).longValueExact()
    } catch (_: ArithmeticException) {
        throw InventoryException("Jumlah melebihi batas stok.")
    }
}

fun parsePrice(text: String): Long = text.trim().toLongOrNull()?.takeIf { it >= 0 }
    ?: throw InventoryException("Isi harga dengan angka Rupiah yang tidak negatif.")

fun dateText(timestamp: Long, pattern: String = "d MMMM yyyy"): String =
    SimpleDateFormat(pattern, indonesian).format(Date(timestamp))

fun dayStart(timestamp: Long): Long = Calendar.getInstance().apply {
    timeInMillis = timestamp
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

fun shiftDay(timestamp: Long, days: Int): Long = Calendar.getInstance().apply {
    timeInMillis = timestamp
    add(Calendar.DAY_OF_MONTH, days)
}.timeInMillis

fun dayLabel(timestamp: Long): String {
    val day = dayStart(timestamp)
    val today = dayStart(System.currentTimeMillis())
    return when (day) {
        today -> "Hari ini"
        shiftDay(today, -1) -> "Kemarin"
        else -> dateText(day)
    }
}
