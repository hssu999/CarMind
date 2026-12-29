package com.hussain.carmind.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.hussain.carmind.R
import com.hussain.carmind.domain.dashboard.NumberFontStyle
import com.hussain.carmind.domain.dashboard.TitleFontStyle

/**
 * Bundled SIL OFL automotive typography families referenced directly via `R.font.*`
 * so R8 resource shrinking retains all 10 font assets in release APKs.
 */
object CarMindFonts {

    val NumBoldModern: FontFamily = FontFamily(
        Font(R.font.num_bold_modern, weight = FontWeight.Normal, style = FontStyle.Normal),
        Font(R.font.num_bold_modern, weight = FontWeight.SemiBold, style = FontStyle.Normal),
        Font(R.font.num_bold_modern, weight = FontWeight.Bold, style = FontStyle.Normal),
        Font(R.font.num_bold_modern, weight = FontWeight.ExtraBold, style = FontStyle.Normal),
        Font(R.font.num_bold_modern, weight = FontWeight.Black, style = FontStyle.Normal)
    )

    // Bundled TTF is already genuinely slanted (Barlow Condensed ExtraBold Italic).
    val NumRacingItalic: FontFamily = FontFamily(
        Font(R.font.num_racing_italic, weight = FontWeight.Normal, style = FontStyle.Normal),
        Font(R.font.num_racing_italic, weight = FontWeight.SemiBold, style = FontStyle.Normal),
        Font(R.font.num_racing_italic, weight = FontWeight.Bold, style = FontStyle.Normal),
        Font(R.font.num_racing_italic, weight = FontWeight.ExtraBold, style = FontStyle.Normal),
        Font(R.font.num_racing_italic, weight = FontWeight.Black, style = FontStyle.Normal)
    )

    // Bundled TTF is a genuine 7-Segment LED italic font (DSEG7 Classic Bold Italic).
    val NumSevenSegment: FontFamily = FontFamily(
        Font(R.font.num_seven_segment, weight = FontWeight.Normal, style = FontStyle.Normal),
        Font(R.font.num_seven_segment, weight = FontWeight.SemiBold, style = FontStyle.Normal),
        Font(R.font.num_seven_segment, weight = FontWeight.Bold, style = FontStyle.Normal),
        Font(R.font.num_seven_segment, weight = FontWeight.ExtraBold, style = FontStyle.Normal),
        Font(R.font.num_seven_segment, weight = FontWeight.Black, style = FontStyle.Normal)
    )

    val NumCrispMono: FontFamily = FontFamily(
        Font(R.font.num_crisp_mono, weight = FontWeight.Normal, style = FontStyle.Normal),
        Font(R.font.num_crisp_mono, weight = FontWeight.SemiBold, style = FontStyle.Normal),
        Font(R.font.num_crisp_mono, weight = FontWeight.Bold, style = FontStyle.Normal),
        Font(R.font.num_crisp_mono, weight = FontWeight.ExtraBold, style = FontStyle.Normal),
        Font(R.font.num_crisp_mono, weight = FontWeight.Black, style = FontStyle.Normal)
    )

    val NumOrbitronHud: FontFamily = FontFamily(
        Font(R.font.num_orbitron_bold, weight = FontWeight.Normal, style = FontStyle.Normal),
        Font(R.font.num_orbitron_bold, weight = FontWeight.SemiBold, style = FontStyle.Normal),
        Font(R.font.num_orbitron_bold, weight = FontWeight.Bold, style = FontStyle.Normal),
        Font(R.font.num_orbitron_bold, weight = FontWeight.ExtraBold, style = FontStyle.Normal),
        Font(R.font.num_orbitron_bold, weight = FontWeight.Black, style = FontStyle.Normal)
    )

    val ArCairo: FontFamily = FontFamily(
        Font(R.font.ar_cairo_bold, weight = FontWeight.Normal, style = FontStyle.Normal),
        Font(R.font.ar_cairo_bold, weight = FontWeight.Medium, style = FontStyle.Normal),
        Font(R.font.ar_cairo_bold, weight = FontWeight.SemiBold, style = FontStyle.Normal),
        Font(R.font.ar_cairo_bold, weight = FontWeight.Bold, style = FontStyle.Normal)
    )

    val ArTajawal: FontFamily = FontFamily(
        Font(R.font.ar_tajawal_bold, weight = FontWeight.Normal, style = FontStyle.Normal),
        Font(R.font.ar_tajawal_bold, weight = FontWeight.Medium, style = FontStyle.Normal),
        Font(R.font.ar_tajawal_bold, weight = FontWeight.SemiBold, style = FontStyle.Normal),
        Font(R.font.ar_tajawal_bold, weight = FontWeight.Bold, style = FontStyle.Normal)
    )

    val ArAlmarai: FontFamily = FontFamily(
        Font(R.font.ar_almarai_bold, weight = FontWeight.Normal, style = FontStyle.Normal),
        Font(R.font.ar_almarai_bold, weight = FontWeight.Medium, style = FontStyle.Normal),
        Font(R.font.ar_almarai_bold, weight = FontWeight.SemiBold, style = FontStyle.Normal),
        Font(R.font.ar_almarai_bold, weight = FontWeight.Bold, style = FontStyle.Normal)
    )

    val ArIbmPlex: FontFamily = FontFamily(
        Font(R.font.ar_ibm_plex_bold, weight = FontWeight.Normal, style = FontStyle.Normal),
        Font(R.font.ar_ibm_plex_bold, weight = FontWeight.Medium, style = FontStyle.Normal),
        Font(R.font.ar_ibm_plex_bold, weight = FontWeight.SemiBold, style = FontStyle.Normal),
        Font(R.font.ar_ibm_plex_bold, weight = FontWeight.Bold, style = FontStyle.Normal)
    )

    val ArRubik: FontFamily = FontFamily(
        Font(R.font.ar_rubik_bold, weight = FontWeight.Normal, style = FontStyle.Normal),
        Font(R.font.ar_rubik_bold, weight = FontWeight.Medium, style = FontStyle.Normal),
        Font(R.font.ar_rubik_bold, weight = FontWeight.SemiBold, style = FontStyle.Normal),
        Font(R.font.ar_rubik_bold, weight = FontWeight.Bold, style = FontStyle.Normal)
    )

    fun numberFontFamily(style: NumberFontStyle): FontFamily = when (style) {
        NumberFontStyle.BOLD_MODERN -> NumBoldModern
        NumberFontStyle.RACING_ITALIC -> NumRacingItalic
        NumberFontStyle.DIGITAL_7_SEGMENT -> NumSevenSegment
        NumberFontStyle.CRISP_MONO -> NumCrispMono
        NumberFontStyle.FUTURISTIC_HUD -> NumOrbitronHud
    }

    fun titleFontFamily(style: TitleFontStyle): FontFamily = when (style) {
        TitleFontStyle.CAIRO -> ArCairo
        TitleFontStyle.TAJAWAL -> ArTajawal
        TitleFontStyle.ALMARAI -> ArAlmarai
        TitleFontStyle.IBM_PLEX_ARABIC -> ArIbmPlex
        TitleFontStyle.RUBIK_ARABIC -> ArRubik
        TitleFontStyle.SYSTEM_DEFAULT -> FontFamily.SansSerif
    }

    /**
     * Returns true when [style] already points to a genuinely slanted/italic bundled TTF
     * so callers avoid applying synthetic double-slant distortion via `FontStyle.Italic`.
     */
    fun isInherentlyItalic(style: NumberFontStyle): Boolean =
        style == NumberFontStyle.RACING_ITALIC || style == NumberFontStyle.DIGITAL_7_SEGMENT

    /**
     * Returns true when [style] resolves to a bundled single-weight TTF that needs
     * optical faux-bold / italic slant for clearly visible toggles.
     */
    fun isBundledSingleWeightTitle(style: TitleFontStyle): Boolean =
        style != TitleFontStyle.SYSTEM_DEFAULT
}
