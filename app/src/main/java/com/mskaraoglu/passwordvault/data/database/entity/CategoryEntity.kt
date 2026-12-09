package com.mskaraoglu.passwordvault.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Kategori entity'si.
 * Varsayılan kategoriler seed data olarak eklenir.
 * Kullanıcı özel kategoriler oluşturabilir.
 */
@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["name"], unique = true)
    ]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "icon_name")
    val iconName: String = "folder", // Material icon adı

    @ColumnInfo(name = "color_hex")
    val colorHex: String = "#6200EE", // Kategori rengi

    @ColumnInfo(name = "is_default")
    val isDefault: Boolean = false, // Varsayılan kategoriler silinemez

    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

/** Varsayılan kategoriler – veritabanı ilk kurulumunda eklenir */
object DefaultCategories {
    fun getDefaultCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(id = 1, name = "Bankalar", iconName = "account_balance", colorHex = "#1565C0", isDefault = true, sortOrder = 0),
        CategoryEntity(id = 2, name = "Sosyal Medya", iconName = "people", colorHex = "#E91E63", isDefault = true, sortOrder = 1),
        CategoryEntity(id = 3, name = "İş", iconName = "business", colorHex = "#2E7D32", isDefault = true, sortOrder = 2),
        CategoryEntity(id = 4, name = "Yazılım", iconName = "code", colorHex = "#6A1B9A", isDefault = true, sortOrder = 3),
        CategoryEntity(id = 5, name = "Mail", iconName = "email", colorHex = "#E64A19", isDefault = true, sortOrder = 4),
        CategoryEntity(id = 6, name = "Kripto", iconName = "currency_bitcoin", colorHex = "#F57F17", isDefault = true, sortOrder = 5),
        CategoryEntity(id = 7, name = "Oyun", iconName = "sports_esports", colorHex = "#00695C", isDefault = true, sortOrder = 6),
        CategoryEntity(id = 8, name = "Sunucu", iconName = "dns", colorHex = "#37474F", isDefault = true, sortOrder = 7),
        CategoryEntity(id = 9, name = "Diğer", iconName = "more_horiz", colorHex = "#546E7A", isDefault = true, sortOrder = 8)
    )
}
