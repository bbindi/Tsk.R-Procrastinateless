package com.brixavier.tskr.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.brixavier.tskr.model.PlanColor
import com.brixavier.tskr.ui.theme.harmonizeWithPrimary

/**
 * Theme-aware rendering abstraction resolving a [PlanColor] into a Compose [Color]
 * harmonized with the active Material You palette for accessible light/dark contrast.
 */
object PlanColorResolver {

    fun resolve(color: PlanColor, isDark: Boolean, primaryToHarmonizeWith: Color? = null): Color {
        val base = when (color) {
            PlanColor.BLUE -> if (isDark) Color(0xFF7AB8F5) else Color(0xFF1E6BB8)
            PlanColor.GREEN -> if (isDark) Color(0xFF81C784) else Color(0xFF2E7D4F)
            PlanColor.VIOLET -> if (isDark) Color(0xFFC290DB) else Color(0xFF7B429E)
            PlanColor.ORANGE -> if (isDark) Color(0xFFFFB76B) else Color(0xFFC66800)
            PlanColor.TEAL -> if (isDark) Color(0xFF69C5BA) else Color(0xFF007368)
            PlanColor.ROSE -> if (isDark) Color(0xFFF080A6) else Color(0xFFB52B5D)
            PlanColor.INDIGO -> if (isDark) Color(0xFF8D99D6) else Color(0xFF3E4FA8)
            PlanColor.AMBER -> if (isDark) Color(0xFFF2CA64) else Color(0xFFB37B00)
            PlanColor.CYAN -> if (isDark) Color(0xFF67C8D9) else Color(0xFF007D8F)
            PlanColor.SLATE -> if (isDark) Color(0xFF9EB0BA) else Color(0xFF4F6470)
        }
        return if (primaryToHarmonizeWith != null) {
            harmonizeWithPrimary(base, primaryToHarmonizeWith)
        } else {
            base
        }
    }

    @Composable
    fun resolveHarmonized(color: PlanColor): Color {
        val colors = MaterialTheme.colorScheme
        return resolve(color, colors.surface.luminance() < 0.5f, colors.primary)
    }
}
