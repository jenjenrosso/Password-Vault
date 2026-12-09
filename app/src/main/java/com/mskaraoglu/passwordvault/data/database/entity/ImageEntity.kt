package com.mskaraoglu.passwordvault.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Görsel ekleri entity'si.
 * Her kayıt sınırsız sayıda görsel (screenshot, kart fotoğrafı, QR, belge, PIN) içerebilir.
 */
@Entity(
    tableName = "images",
    foreignKeys = [
        ForeignKey(
            entity = PlatformEntity::class,
            parentColumns = ["id"],
            childColumns = ["platform_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["platform_id"]),
        Index(value = ["image_type"])
    ]
)
data class ImageEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "platform_id")
    val platformId: Long,

    /** Dahili depolamadaki dosya yolu */
    @ColumnInfo(name = "file_path")
    val filePath: String,

    @ColumnInfo(name = "file_name")
    val fileName: String,

    @ColumnInfo(name = "image_type")
    val imageType: ImageType = ImageType.SCREENSHOT,

    @ColumnInfo(name = "file_size")
    val fileSize: Long = 0L,

    @ColumnInfo(name = "width")
    val width: Int = 0,

    @ColumnInfo(name = "height")
    val height: Int = 0,

    @ColumnInfo(name = "description")
    val description: String = "",

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

enum class ImageType {
    SCREENSHOT, CARD_PHOTO, QR_CODE, DOCUMENT, PIN_SCREEN, OTHER
}
