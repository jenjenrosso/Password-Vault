package com.mskaraoglu.passwordvault.data.database.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.mskaraoglu.passwordvault.data.database.entity.*

/**
 * Platform ve tüm ilişkili verilerini bir arada tutan ilişki sınıfı.
 * Room @Transaction ile güvenli şekilde çekilir.
 */
data class PlatformWithDetails(
    @Embedded
    val platform: PlatformEntity,

    @Relation(
        parentColumn = "id",
        entityColumn = "platform_id"
    )
    val passwordHistory: List<PasswordHistoryEntity>,

    @Relation(
        parentColumn = "id",
        entityColumn = "platform_id"
    )
    val images: List<ImageEntity>,

    @Relation(
        parentColumn = "id",
        entityColumn = "platform_id"
    )
    val attachments: List<AttachmentEntity>
)

/**
 * Kategori ve o kategorideki platform sayısını tutan ilişki sınıfı (istatistik için).
 */
data class CategoryWithPlatformCount(
    @Embedded
    val category: CategoryEntity,
    val platformCount: Int = 0
)
