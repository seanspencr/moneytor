package com.diggeysoft.moneytor.core.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class CategoryIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

object CategoryIcons {
    val options: List<CategoryIconOption> = listOf(
        CategoryIconOption("food", "Makan", Icons.Rounded.Restaurant),
        CategoryIconOption("coffee", "Kopi", Icons.Rounded.LocalCafe),
        CategoryIconOption("transport", "Transport", Icons.Rounded.DirectionsCar),
        CategoryIconOption("shopping", "Belanja", Icons.Rounded.ShoppingBag),
        CategoryIconOption("bills", "Tagihan", Icons.Rounded.ReceiptLong),
        CategoryIconOption("home", "Rumah", Icons.Rounded.Home),
        CategoryIconOption("entertainment", "Hiburan", Icons.Rounded.Movie),
        CategoryIconOption("gaming", "Game", Icons.Rounded.SportsEsports),
        CategoryIconOption("health", "Kesehatan", Icons.Rounded.LocalHospital),
        CategoryIconOption("education", "Pendidikan", Icons.Rounded.School),
        CategoryIconOption("travel", "Travel", Icons.Rounded.Flight),
        CategoryIconOption("pets", "Hewan", Icons.Rounded.Pets),
        CategoryIconOption("salary", "Gaji", Icons.Rounded.AccountBalanceWallet),
        CategoryIconOption("bonus", "Bonus", Icons.Rounded.Star),
        CategoryIconOption("freelance", "Kerja", Icons.Rounded.LaptopMac),
        CategoryIconOption("investment", "Investasi", Icons.Rounded.TrendingUp),
        CategoryIconOption("gift", "Hadiah", Icons.Rounded.CardGiftcard),
        CategoryIconOption("other", "Lainnya", Icons.Rounded.Category),
    )

    val colorPalette: List<Long> = listOf(
        0xFF059669, // Emerald
        0xFF0D9488, // Teal
        0xFF0284C7, // Sky
        0xFF2563EB, // Blue
        0xFF4F46E5, // Indigo
        0xFF9333EA, // Purple
        0xFFDB2777, // Pink
        0xFFDC2626, // Red
        0xFFEA580C, // Orange
        0xFFD97706, // Amber
        0xFF65A30D, // Lime
        0xFF64748B, // Slate
    )

    fun iconFor(key: String): ImageVector =
        options.firstOrNull { it.key == key }?.icon ?: Icons.Rounded.Category

    fun colorFromHex(hex: Long): Color = Color(hex and 0xFFFFFFFFL)
}
