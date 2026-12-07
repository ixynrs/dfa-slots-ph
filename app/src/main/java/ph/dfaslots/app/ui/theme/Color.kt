package ph.dfaslots.app.ui.theme

import androidx.compose.ui.graphics.Color

// Brand: DFA navy blue + accents.
val NavyLight = Color(0xFF0B3D91)
val NavyLightContainer = Color(0xFFD6E3FF)
val NavyLightOnContainer = Color(0xFF001B4F)

val TealLight = Color(0xFF00897B)
val TealLightContainer = Color(0xFFCCF0EB)
val TealLightOnContainer = Color(0xFF00201C)

val GoldLight = Color(0xFFB26A00)
val GoldLightContainer = Color(0xFFFFDCC2)
val GoldLightOnContainer = Color(0xFF3E2100)

val BgLight = Color(0xFFF7F9FC)

val NavyDark = Color(0xFFAEC6FF)
val NavyDarkContainer = Color(0xFF00419E)
val NavyDarkOnContainer = Color(0xFFD6E3FF)

val TealDark = Color(0xFF4DDBCA)
val TealDarkContainer = Color(0xFF005048)
val TealDarkOnContainer = Color(0xFF99F6E4)

val GoldDark = Color(0xFFFFB877)
val GoldDarkContainer = Color(0xFF6E3E00)
val GoldDarkOnContainer = Color(0xFFFFDCC2)

val BgDark = Color(0xFF101418)

/** Semantic colors for slot availability, independent of the brand scheme. */
data class AvailabilityColors(
    val open: Color,
    val openOn: Color,
    val closed: Color,
    val closedOn: Color,
    val error: Color,
    val errorOn: Color,
    val unknown: Color,
    val unknownOn: Color
)

val LightAvailability = AvailabilityColors(
    open = Color(0xFFD9F5DE),
    openOn = Color(0xFF0B5F1E),
    closed = Color(0xFFEDEEF1),
    closedOn = Color(0xFF5A5E66),
    error = Color(0xFFFFDAD6),
    errorOn = Color(0xFF93000A),
    unknown = Color(0xFFE7EBF3),
    unknownOn = Color(0xFF44474E)
)

val DarkAvailability = AvailabilityColors(
    open = Color(0xFF1B5E20),
    openOn = Color(0xFFA5D6A7),
    closed = Color(0xFF2A2E34),
    closedOn = Color(0xFFC5C6CE),
    error = Color(0xFF93000A),
    errorOn = Color(0xFFFFB4AB),
    unknown = Color(0xFF33373D),
    unknownOn = Color(0xFFC5C6CE)
)
