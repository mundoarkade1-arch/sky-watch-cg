package com.skywatch.cg.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Painel de aeroporto escuro, regra 60-30-10:
 * - 60% base: Background (azul-noite), é a cor que mais aparece na tela.
 * - 30% apoio: Surface, SurfaceContainer, Border e os textos neutros (cartões, barras, divisórias).
 * - 10% destaque: azul-céu (ações, pousos) e âmbar (só decolagens e alertas), usados em pontos pequenos.
 */
object SkyWatchColors {
    // 60% — base
    val Background = Color(0xFF0B1220)

    // 30% — superfícies e texto neutro
    val Surface = Color(0xFF141E33)
    val SurfaceContainer = Color(0xFF1D2A45)
    val Border = Color(0xFF2A3856)
    val OnBackground = Color(0xFFF1F5F9)
    val OnSurface = Color(0xFFF1F5F9)
    val OnSurfaceVariant = Color(0xFF9AA7C0)
    val OnSurfaceLow = Color(0xFF9AA7C0)

    // 10% — destaques
    val ArrivalAccent = Color(0xFF38BDF8)   // azul-céu: pousos e ações
    val DepartureAccent = Color(0xFFFBBF24) // âmbar: decolagens e alertas
    val ArrivalAccentContainer = Color(0xFF06223A) // texto escuro sobre o azul-céu
    val DepartureAccentContainer = Color(0xFF3A2A00) // fundo escuro de alerta âmbar
    val OnDepartureAccentContainer = Color(0xFFFFE08A)

    // Cartão "próximo voo"
    val NextFlightGradientStart = Color(0xFF0F3A5C)
    val NextFlightGradientEnd = Color(0xFF12264A)
    val NextFlightBorder = Color(0xFF1F4E78)

    // Estados
    val Error = Color(0xFFEF4444)
    val ErrorContainer = Color(0xFF3F1717)
    val Success = Color(0xFF22C55E)
    val Warning = Color(0xFFF59E0B)

    // Carregamento (esqueleto)
    val Placeholder = Color(0xFF1D2A45)
    val PlaceholderHighlight = Color(0xFF2A3A5A)
}
