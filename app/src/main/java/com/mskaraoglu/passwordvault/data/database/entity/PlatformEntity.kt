package com.mskaraoglu.passwordvault.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Ana platform kaydı entity'si.
 * Her platform; şifre geçmişi, görseller, dosyalar ve kategoriyle ilişkilidir.
 */
@Entity(
    tableName = "platforms",
    indices = [
        Index(value = ["platform_name"]),
        Index(value = ["category_id"]),
        Index(value = ["created_at"]),
        Index(value = ["is_deleted"])
    ]
)
data class PlatformEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,

    @ColumnInfo(name = "platform_name")
    val platformName: String,

    @ColumnInfo(name = "username")
    val username: String = "",

    @ColumnInfo(name = "email")
    val email: String = "",

    @ColumnInfo(name = "website")
    val website: String = "",

    @ColumnInfo(name = "category_id")
    val categoryId: Long = 9L, // Default: "Diğer"

    @ColumnInfo(name = "notes")
    val notes: String = "",

    /** Şifreli 2FA / TOTP gizli anahtarı veya otpauth:// URI (AES-256-GCM) */
    @ColumnInfo(name = "totp_secret_encrypted")
    val totpSecretEncrypted: String = "",

    /** Şifreli kurtarma kodları (AES-256-GCM) */
    @ColumnInfo(name = "recovery_codes_encrypted")
    val recoveryCodesEncrypted: String = "",

    @ColumnInfo(name = "logo_path")
    val logoPath: String? = null, // Yerel dosya yolu veya asset icon ismi

    @ColumnInfo(name = "logo_type")
    val logoType: LogoType = LogoType.ICON, // GALLERY | CAMERA | ICON

    @ColumnInfo(name = "icon_name")
    val iconName: String = "lock", // Material icon adı

    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,

    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,

    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long? = null,

    @ColumnInfo(name = "password_reminder_days")
    val passwordReminderDays: Int = 0, // 0 = kapalı

    @ColumnInfo(name = "screenshot_count")
    val screenshotCount: Int = 0,

    @ColumnInfo(name = "attachment_count")
    val attachmentCount: Int = 0,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

enum class LogoType {
    GALLERY, CAMERA, ICON
}
