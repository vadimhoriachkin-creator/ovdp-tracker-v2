package ua.ovdp.tracker.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class CurrencyCode(val symbol: String, val displayName: String) {
    UAH("₴", "Гривня (UAH)"),
    USD("$", "Долар США (USD)"),
    EUR("€", "Євро (EUR)")
}

@Serializable
enum class OvdpType(val title: String) {
    STANDARD("Звичайні ОВДП"),
    MILITARY("Військові ОВДП"),
    CURRENCY("Валютні ОВДП"),
    INDEXED("Індексовані ОВДП")
}

@Serializable
enum class TermCategory(val title: String) {
    SHORT_TERM("Короткострокові (до 1 року)"),
    MEDIUM_TERM("Середньострокові (1–5 років)"),
    LONG_TERM("Довгострокові (понад 5 років)")
}

@Serializable
enum class PositionStatus(val title: String) {
    ACTIVE("Активна"),
    MATURED("Погашена"),
    SOLD_EARLY("Продана достроково")
}
