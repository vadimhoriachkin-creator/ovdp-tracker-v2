package ua.ovdp.tracker.domain

object NumberParser {
    fun parseDecimalOrNull(raw: String): Double? {
        val normalized = raw
            .trim()
            .replace(" ", "")
            .replace(" ", "")
            .replace(',', '.')
        return normalized.toDoubleOrNull()
    }
}
