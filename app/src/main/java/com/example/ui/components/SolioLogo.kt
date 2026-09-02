package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SolioTheme

@Composable
fun SolioLogoCard(
    modifier: Modifier = Modifier
) {
    val colors = SolioTheme.colors

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.card, RoundedCornerShape(20.dp))
            .border(1.dp, colors.divider, RoundedCornerShape(20.dp))
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Main styled logo word
            Text(
                text = "SOLIO",
                color = colors.primaryText,
                fontSize = 36.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 12.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(start = 12.dp) // Offset letter-spacing on the last char
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Dictionary phonetic / part of speech
            Text(
                text = "/noun/",
                color = colors.secondaryText,
                fontSize = 13.sp,
                fontStyle = FontStyle.Italic,
                fontFamily = FontFamily.Serif
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Meaning / definition
            Text(
                text = "complete independence and single-minded focus.",
                color = colors.secondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(horizontal = 16.dp),
                lineHeight = 18.sp
            )
        }

        // Beautiful custom Canvas for 4-point sparkle star in the bottom right corner
        Canvas(
            modifier = Modifier
                .size(16.dp)
                .align(Alignment.BottomEnd)
        ) {
            val path = Path().apply {
                moveTo(size.width / 2, 0f)
                quadraticTo(size.width / 2, size.height / 2, size.width, size.height / 2)
                quadraticTo(size.width / 2, size.height / 2, size.width / 2, size.height)
                quadraticTo(size.width / 2, size.height / 2, 0f, size.height / 2)
                quadraticTo(size.width / 2, size.height / 2, size.width / 2, 0f)
                close()
            }
            drawPath(path, color = colors.accent)
        }
    }
}
