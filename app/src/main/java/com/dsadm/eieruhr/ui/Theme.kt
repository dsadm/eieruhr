package com.dsadm.eieruhr.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

// Eigene warme Palette, abgeleitet vom App-Symbol, einem Holzschnitt in Tusche:
// Papier als Grund, fast schwarze warme Tusche für Text und Umrisse, Zinnober von der
// Sonnenscheibe (zugleich Zifferblatt) und Dottergelb für den Hauptknopf. Bewusst keine
// Systemfarben aus dem Hintergrundbild, weil Symbol und Ei-Illustration feste Farben haben.
// Kontraste: Tusche auf Papier 14,9:1; Weiß auf Zinnober hell 4,8:1; im Dunkeln Zinnober
// auf Hintergrund 5,8:1 und Tusche darauf 5,3:1.
private val Ink = Color(0xFF2A211B)

/**
 * Zinnober der Sonnenscheibe aus dem App-Symbol. Die laufende Uhr nutzt ihn in beiden Schemata
 * unverändert, wie das Symbol selbst; Knöpfe und Text nehmen [MaterialTheme]s `tertiary`, das im
 * dunklen Schema für die Lesbarkeit aufgehellt ist.
 */
internal val Vermilion = Color(0xFFD23B2A)
internal val Paper = Color(0xFFFFF8E7)
private val Yolk = Color(0xFFFFB300)
private val YolkBright = Color(0xFFFFC233)

private val LightColors = lightColorScheme(
    // "primary" färbt auch Text (Textknöpfe, Rahmenknöpfe) und muss auf Creme lesbar sein;
    // das eigentliche Dottergelb steckt deshalb in primaryContainer.
    primary = Color(0xFF8A5A00),
    onPrimary = Color.White,
    primaryContainer = Yolk,
    onPrimaryContainer = Ink,
    inversePrimary = YolkBright,
    secondary = Color(0xFF7A5C00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE08A),
    onSecondaryContainer = Ink,
    // Zinnober der Sonnenscheibe: für die laufende Uhr und Momente, in denen gehandelt werden muss.
    tertiary = Vermilion,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDAD3),
    onTertiaryContainer = Color(0xFF5C130B),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF0E3C8),
    onSurfaceVariant = Color(0xFF6D5B4F),
    surfaceTint = Color(0xFF8A5A00),
    inverseSurface = Ink,
    inverseOnSurface = Paper,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBF1DC),
    surfaceContainer = Color(0xFFF6EBD3),
    surfaceContainerHigh = Color(0xFFF0E4C9),
    surfaceContainerHighest = Color(0xFFEADDC0),
    outline = Color(0xFF9A8672),
    outlineVariant = Color(0xFFD9C9AE),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = YolkBright,
    onPrimary = Ink,
    primaryContainer = YolkBright,
    onPrimaryContainer = Ink,
    inversePrimary = Color(0xFF8A5A00),
    secondary = Color(0xFFE6C36A),
    onSecondary = Ink,
    secondaryContainer = Color(0xFF5C4A1F),
    onSecondaryContainer = Color(0xFFFFE9B0),
    // Aufgehellter Zinnober, damit große Alarmknöpfe auf dem dunklen Grund leuchten.
    tertiary = Color(0xFFF26B5A),
    onTertiary = Ink,
    tertiaryContainer = Color(0xFF7A1F14),
    onTertiaryContainer = Color(0xFFFFDAD3),
    background = Color(0xFF1F1A14),
    onBackground = Color(0xFFF5EBDD),
    surface = Color(0xFF1F1A14),
    onSurface = Color(0xFFF5EBDD),
    surfaceVariant = Color(0xFF3A3026),
    onSurfaceVariant = Color(0xFFC9B8A6),
    surfaceTint = YolkBright,
    inverseSurface = Color(0xFFF5EBDD),
    inverseOnSurface = Ink,
    surfaceContainerLowest = Color(0xFF17130E),
    surfaceContainerLow = Color(0xFF251F18),
    surfaceContainer = Color(0xFF2B241C),
    surfaceContainerHigh = Color(0xFF352D24),
    surfaceContainerHighest = Color(0xFF40372C),
    outline = Color(0xFF9A8B7A),
    outlineVariant = Color(0xFF4D4237),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

/**
 * Zwei Stimmen: Was die App ansagt (Titel, Kochzeit, „Fertig!“, Dialogtitel), steht in
 * Serif fett wie der Stempel auf der Info-Seite; was man bedient und liest, in der
 * Systemschrift. Display und Headline sind deshalb Serif, Title, Body und Label nicht.
 */
internal val Voice = FontFamily.Serif

private fun TextStyle.voice() = copy(fontFamily = Voice, fontWeight = FontWeight.Bold)

private val EieruhrTypography = Typography().run {
    copy(
        displayLarge = displayLarge.voice(),
        displayMedium = displayMedium.voice(),
        displaySmall = displaySmall.voice(),
        headlineLarge = headlineLarge.voice(),
        headlineMedium = headlineMedium.voice(),
        headlineSmall = headlineSmall.voice(),
    )
}

@Composable
fun EieruhrTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = EieruhrTypography,
        content = content,
    )
}

/** Dottergelber Hauptknopf (Start, Perfekt). */
@Composable
fun yolkButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
)

/** Roter Knopf für Momente, in denen gehandelt werden muss (Stopp, Ist drin). */
@Composable
fun alarmButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.tertiary,
    contentColor = MaterialTheme.colorScheme.onTertiary,
)
