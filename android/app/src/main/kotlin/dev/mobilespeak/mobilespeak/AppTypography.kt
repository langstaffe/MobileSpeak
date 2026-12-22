package dev.mobilespeak.mobilespeak

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

// App-owned text follows the iOS classic type scale. Keep the Android line boxes
// and tracking stable even inside components that supply their own LocalTextStyle.
internal object AppTypography {
    val body = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 17.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp,
        letterSpacing = 0.5.sp,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
    val pageTitle = body.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold)
    val server = body.copy(fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.ExtraBold)
    val headline = body.copy(fontWeight = FontWeight.SemiBold)
    val form = body.copy(lineHeight = 22.sp)
    val navigationTitle = form.copy(fontWeight = FontWeight.SemiBold)
    val callout = body.copy(fontSize = 16.sp, lineHeight = 19.sp)
    val subheadline = body.copy(fontSize = 15.sp, lineHeight = 18.sp)
    val channel = subheadline.copy(fontWeight = FontWeight.SemiBold)
    val footnote = body.copy(fontSize = 13.sp, lineHeight = 16.sp)
    val caption = body.copy(fontSize = 12.sp, lineHeight = 14.sp)
    val toolSection = caption.copy(letterSpacing = 0.sp)
    val connection = caption.copy(fontWeight = FontWeight.SemiBold)
    val tab = caption.copy(fontWeight = FontWeight.Bold)
}
