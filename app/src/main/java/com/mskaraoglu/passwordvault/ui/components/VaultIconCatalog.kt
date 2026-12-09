package com.mskaraoglu.passwordvault.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.ui.graphics.vector.ImageVector

data class IconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Platform logoları ve kategoriler için dahili çevrimdışı ikon kataloğu.
 */
object VaultIconCatalog {

    val options: List<IconOption> = listOf(
        IconOption("lock", "Kilit", Icons.Filled.Lock),
        IconOption("account_balance", "Banka", Icons.Filled.AccountBalance),
        IconOption("credit_card", "Kart", Icons.Filled.CreditCard),
        IconOption("people", "Sosyal", Icons.Filled.People),
        IconOption("email", "Mail", Icons.Filled.Email),
        IconOption("business", "İş", Icons.Filled.Business),
        IconOption("code", "Yazılım", Icons.Filled.Code),
        IconOption("currency_bitcoin", "Kripto", Icons.Filled.CurrencyBitcoin),
        IconOption("sports_esports", "Oyun", Icons.Filled.SportsEsports),
        IconOption("dns", "Sunucu", Icons.Filled.Dns),
        IconOption("cloud", "Bulut", Icons.Filled.Cloud),
        IconOption("shopping_bag", "Alışveriş", Icons.Filled.ShoppingBag),
        IconOption("language", "Web", Icons.Filled.Language),
        IconOption("shield", "Güvenlik", Icons.Filled.Shield),
        IconOption("key", "Anahtar", Icons.Filled.Key),
        IconOption("apps", "Uygulama", Icons.Filled.Apps)
    )

    fun resolveIcon(key: String?): ImageVector? {
        if (key.isNullOrBlank()) return null
        return options.find { it.key == key }?.icon
    }
}
