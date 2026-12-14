package sk.bucala.flipweather.ui.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import sk.bucala.flipweather.ui.theme.GlassColors

/**
 * Polopriehľadná sklenená doska (glassmorphism).
 *
 * Skutočné rozostrenie tapety „za" doskou nevie urobiť ani Compose, ani RemoteViews:
 *  - v launcher module sa použije rozostrená kópia tapety (RenderEffect, API 31+),
 *  - v app widgete ho simuluje mliečna výplň + svetlý horný okraj + vnútorný tieň.
 */
@Composable
fun GlassPanel(
    colors: GlassColors,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    elevation: Dp = 10.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier
            .shadow(elevation, shape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.4f))
            .clip(shape)
            .background(Brush.verticalGradient(colors.fill))
            .drawBehind {
                // Lesk v hornej tretine
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                        endY = size.height * 0.4f,
                    ),
                )
                // Vnútorný tieň pri spodnej hrane
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, colors.innerShadow),
                        startY = size.height * 0.7f,
                        endY = size.height,
                    ),
                    topLeft = androidx.compose.ui.geometry.Offset(0f, size.height * 0.7f),
                    size = Size(size.width, size.height * 0.3f),
                )
            }
            .border(1.dp, Brush.verticalGradient(listOf(colors.borderTop, colors.borderBottom)), shape),
        content = content,
    )
}
