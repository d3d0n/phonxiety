package com.phonxiety.bridge.designsystem

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Chakra Petch SemiBold: the name and every heading. */
internal val BrandHeadingFamily: FontFamily = FontFamily(
    Font(R.font.chakra_petch_semibold, FontWeight.SemiBold)
)

/**
 * JetBrains Mono: the data face, for numbers, identifiers, addresses, code and logs only. Prose
 * and labels use the system sans; a screen reaches this face through [PhonxietyType.code].
 */
val JetBrainsMonoFamily: FontFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium)
)

/**
 * The code face: endpoint ids, numbers, timings and captured output. One token so no screen picks
 * a font family of its own. [code] keeps the caller's size, weight and colour and only swaps the
 * face; [tabular] pins the figures so a changing number never shifts its neighbours.
 */
@Immutable
class PhonxietyType(
    val codeFamily: FontFamily = JetBrainsMonoFamily,
    val tabularFigures: String = "tnum"
) {
    /** The style in the code face, optionally with tabular figures. */
    fun code(base: TextStyle, tabular: Boolean = false): TextStyle = base.copy(
        fontFamily = codeFamily,
        fontFeatureSettings = if (tabular) tabularFigures else base.fontFeatureSettings
    )

    /** The caption face: the sans label style at 12 sp, sentence case, with normal tracking. */
    val caption: TextStyle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp
    )
}

/** The type token set of the current theme; [PhonxietyTheme] provides it. */
val LocalPhonxietyType = staticCompositionLocalOf { PhonxietyType() }

/**
 * Rounded corners for containers, chips and fields. The cut corner belongs to the logo and the
 * primary action only, see [PhonxietyCutShape].
 */
internal val PhonxietyShapes: Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/**
 * The brand cut, echoing the arrow's butt ends and the glyph cuts of the wordmark. Reserved for the
 * primary action; every other surface takes the theme's rounded shapes.
 */
val PhonxietyCutShape: Shape = CutCornerShape(12.dp)

/** The name's tracking, applied to display and headline roles. */
private const val NAME_TRACKING = -0.016

/** Label tracking in sp: close to none, so small labels read as text, not as a stamp. */
private const val LABEL_TRACKING = 0.1

/**
 * Branded type. Headings use Chakra Petch SemiBold with the name's −1.6 % tracking; body text and
 * labels use the system sans with normal tracking. JetBrains Mono is not a role here: data takes it
 * through [PhonxietyType.code]. Sizes stay in sp throughout, so 200 % font scale still scales them.
 */
internal val PhonxietyTypography: Typography = Typography().let { base ->
    fun TextStyle.heading(tracking: Double): TextStyle = copy(
        fontFamily = BrandHeadingFamily,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = tracking.em
    )
    fun TextStyle.sans(weight: FontWeight, size: Int, line: Int, tracking: Double): TextStyle = copy(
        fontFamily = FontFamily.Default,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = tracking.sp
    )
    base.copy(
        displayLarge = base.displayLarge.heading(NAME_TRACKING),
        displayMedium = base.displayMedium.heading(NAME_TRACKING),
        displaySmall = base.displaySmall.heading(NAME_TRACKING),
        headlineLarge = base.headlineLarge.heading(NAME_TRACKING),
        headlineMedium = base.headlineMedium.heading(NAME_TRACKING),
        headlineSmall = base.headlineSmall.heading(NAME_TRACKING),
        titleLarge = base.titleLarge.heading(0.0),
        titleMedium = base.titleMedium.heading(0.0),
        titleSmall = base.titleSmall.heading(0.0),
        bodyLarge = base.bodyLarge.sans(FontWeight.Normal, 16, 24, 0.0),
        bodyMedium = base.bodyMedium.sans(FontWeight.Normal, 14, 20, 0.0),
        bodySmall = base.bodySmall.sans(FontWeight.Normal, 12, 16, 0.0),
        labelLarge = base.labelLarge.sans(FontWeight.Medium, 14, 20, LABEL_TRACKING),
        labelMedium = base.labelMedium.sans(FontWeight.Medium, 12, 16, LABEL_TRACKING),
        labelSmall = base.labelSmall.sans(FontWeight.Medium, 11, 16, LABEL_TRACKING)
    )
}
