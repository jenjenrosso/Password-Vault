package com.mskaraoglu.passwordvault.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Şifre geçmişi entity'si.
 * Her platform birden fazla şifre geçmişi kaydına sahip olabilir.
 * En güncel şifre is_current = true ile işaretlenir.
 * Eski şifreler hiçbir zaman otomatik silinmez.
 */
@Entity(
    tableName = "password_history",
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
        Index(value = ["is_current"]),
        Index(value = ["created_at"]),
        Index(value = ["password_hash"]) // Tekrarlanan şifre tespiti için
    ]
)
data class PasswordHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "platform_id")
    val platformId: Long,

    /**
     * Şifre AES-256 ile şifrelenmiş olarak saklanır.
     * Decrypt işlemi CryptoManager üzerinden yapılır.
     */
    @ColumnInfo(name = "encrypted_password")
    val encryptedPassword: String,

    /**
     * Şifrenin SHA-256 hash'i - tekrarlanan şifre tespiti için.
     * Orijinal şifreyi açığa çıkarmadan karşılaştırma yapabilmek için.
     */
    @ColumnInfo(name = "password_hash")
    val passwordHash: String,

    @ColumnInfo(name = "description")
    val description: String = "", // Kullanıcının eklediği açıklama

    @ColumnInfo(name = "is_current")
    val isCurrent: Boolean = false,

    @ColumnInfo(name = "strength_score")
    val strengthScore: Int = 0, // 0-100 arası güvenlik puanı

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)
