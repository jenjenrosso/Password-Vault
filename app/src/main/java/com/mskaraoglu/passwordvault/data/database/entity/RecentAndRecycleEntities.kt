package com.mskaraoglu.passwordvault.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Son erişim geçmişi entity'si.
 * Uygulama hangi kayıtların açıldığını takip eder.
 * Ana sayfada "Son Kullanılanlar" bölümü için kullanılır.
 */
@Entity(
    tableName = "recent_access",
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
        Index(value = ["accessed_at"])
    ]
)
data class RecentAccessEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "platform_id")
    val platformId: Long,

    @ColumnInfo(name = "accessed_at")
    val accessedAt: Long = System.currentTimeMillis()
)

/**
 * Çöp kutusu entity'si.
 * Silinen kayıtlar buraya taşınır.
 * 30 gün sonra WorkManager tarafından otomatik temizlenir.
 */
@Entity(
    tableName = "recycle_bin",
    foreignKeys = [
        ForeignKey(
            entity = PlatformEntity::class,
            parentColumns = ["id"],
            childColumns = ["platform_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["platform_id"], unique = true),
        Index(value = ["deleted_at"])
    ]
)
data class RecycleBinEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "platform_id")
    val platformId: Long,

    @ColumnInfo(name = "platform_name")
    val platformName: String, // Hızlı gösterim için denormalize edilmiş

    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long = System.currentTimeMillis(),

    /** 30 gün sonrasına ayarlı otomatik silme zamanı */
    @ColumnInfo(name = "auto_delete_at")
    val autoDeleteAt: Long = System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000)
)
