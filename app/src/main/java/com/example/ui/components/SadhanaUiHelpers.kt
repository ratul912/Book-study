package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.SadhanaCategory
import com.example.ui.theme.CategoryColorPair
import com.example.ui.theme.LocalCategoryColors

fun categoryIcon(category: SadhanaCategory): ImageVector = when (category) {
    SadhanaCategory.MEDITATION -> Icons.Rounded.Spa
    SadhanaCategory.ASANA -> Icons.Rounded.SelfImprovement
    SadhanaCategory.PRANAYAMA -> Icons.Rounded.Air
    SadhanaCategory.MANTRA -> Icons.Rounded.AutoAwesome
    SadhanaCategory.PUJA -> Icons.Rounded.LocalFireDepartment
}

@Composable
fun categoryColors(category: SadhanaCategory): CategoryColorPair {
    return LocalCategoryColors.current.forCategory(category)
}
