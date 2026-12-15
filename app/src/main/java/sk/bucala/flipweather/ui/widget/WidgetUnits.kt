package sk.bucala.flipweather.ui.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit

/*
 * Rozmery widgetu sa počítajú v px (rovnako ako pre RemoteViews) → prevod pre Compose.
 * Písmo cez toSp() rešpektuje systémovú veľkosť písma rovnako ako TextView s px.
 */

@Composable
internal fun px(value: Float): Dp = with(LocalDensity.current) { value.toDp() }

@Composable
internal fun pxSp(value: Float): TextUnit = with(LocalDensity.current) { value.coerceAtLeast(0.5f).toSp() }
