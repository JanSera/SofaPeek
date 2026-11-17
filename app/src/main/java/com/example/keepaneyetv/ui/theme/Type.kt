package com.example.keepaneyetv.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Typography
import com.example.keepaneyetv.R

val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

private fun inter(size: Float, weight: FontWeight) =
    TextStyle(fontFamily = InterFamily, fontWeight = weight, fontSize = size.sp)

@OptIn(ExperimentalTvMaterial3Api::class)
val Typography = Typography(
    headlineLarge = inter(30f, FontWeight.SemiBold),
    titleLarge = inter(18f, FontWeight.SemiBold),
    bodyLarge = inter(13.5f, FontWeight.Normal),
    bodyMedium = inter(13f, FontWeight.Normal),
    labelLarge = inter(13f, FontWeight.SemiBold),
    labelMedium = inter(10.5f, FontWeight.SemiBold),
    labelSmall = inter(9f, FontWeight.Normal),
)

val KaeCodeStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp)
