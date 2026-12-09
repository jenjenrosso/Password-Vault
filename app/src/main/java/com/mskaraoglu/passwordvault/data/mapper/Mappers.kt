package com.mskaraoglu.passwordvault.data.mapper

import com.mskaraoglu.passwordvault.data.database.entity.*
import com.mskaraoglu.passwordvault.data.database.relation.PlatformWithDetails
import com.mskaraoglu.passwordvault.domain.model.*

// ──────────────────────────────────────────
// PlatformEntity ↔ Platform
// ──────────────────────────────────────────

fun PlatformEntity.toDomain(
    category: CategoryEntity? = null,
    currentPassword: String = "",
    currentPasswordId: Long = 0,
    passwordStrengthScore: Int = 0,
    oldPasswordCount: Int = 0,
    imageCount: Int = 0,
    attachmentCount: Int = 0,
    lastPasswordChangedAt: Long = updatedAt,
    decryptedTotpSecret: String = "",
    decryptedRecoveryCodes: String = ""
): Platform = Platform(
    id = id,
    platformName = platformName,
    username = username,
    email = email,
    website = website,
    categoryId = categoryId,
    categoryName = category?.name ?: "Diğer",
    categoryColorHex = category?.colorHex ?: "#546E7A",
    categoryIconName = category?.iconName ?: "more_horiz",
    notes = notes,
    totpSecret = decryptedTotpSecret,
    recoveryCodes = decryptedRecoveryCodes,
    logoPath = logoPath,
    logoType = logoType.name,
    iconName = iconName,
    isFavorite = isFavorite,
    isDeleted = isDeleted,
    deletedAt = deletedAt,
    passwordReminderDays = passwordReminderDays,
    currentPassword = currentPassword,
    currentPasswordId = currentPasswordId,
    passwordStrengthScore = passwordStrengthScore,
    passwordStrength = PasswordStrengthCalculatorMapper.fromScore(passwordStrengthScore),
    oldPasswordCount = oldPasswordCount,
    imageCount = imageCount,
    attachmentCount = attachmentCount,
    lastPasswordChangedAt = lastPasswordChangedAt,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun Platform.toEntity(
    encryptedTotpSecret: String = "",
    encryptedRecoveryCodes: String = ""
): PlatformEntity = PlatformEntity(
    id = id,
    platformName = platformName,
    username = username,
    email = email,
    website = website,
    categoryId = categoryId,
    notes = notes,
    totpSecretEncrypted = encryptedTotpSecret,
    recoveryCodesEncrypted = encryptedRecoveryCodes,
    logoPath = logoPath,
    logoType = try { LogoType.valueOf(logoType) } catch (e: Exception) { LogoType.ICON },
    iconName = iconName,
    isFavorite = isFavorite,
    isDeleted = isDeleted,
    deletedAt = deletedAt,
    passwordReminderDays = passwordReminderDays,
    screenshotCount = imageCount,
    attachmentCount = attachmentCount,
    createdAt = createdAt,
    updatedAt = updatedAt
)

// ──────────────────────────────────────────
// PasswordHistoryEntity ↔ PasswordHistory
// ──────────────────────────────────────────

fun PasswordHistoryEntity.toDomain(decryptedPassword: String = ""): PasswordHistory = PasswordHistory(
    id = id,
    platformId = platformId,
    password = decryptedPassword,
    encryptedPassword = encryptedPassword,
    passwordHash = passwordHash,
    description = description,
    isCurrent = isCurrent,
    strengthScore = strengthScore,
    strength = PasswordStrengthCalculatorMapper.fromScore(strengthScore),
    createdAt = createdAt
)

fun PasswordHistory.toEntity(): PasswordHistoryEntity = PasswordHistoryEntity(
    id = id,
    platformId = platformId,
    encryptedPassword = encryptedPassword,
    passwordHash = passwordHash,
    description = description,
    isCurrent = isCurrent,
    strengthScore = strengthScore,
    createdAt = createdAt
)

// ──────────────────────────────────────────
// CategoryEntity ↔ Category
// ──────────────────────────────────────────

fun CategoryEntity.toDomain(platformCount: Int = 0): Category = Category(
    id = id,
    name = name,
    iconName = iconName,
    colorHex = colorHex,
    isDefault = isDefault,
    sortOrder = sortOrder,
    platformCount = platformCount
)

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    name = name,
    iconName = iconName,
    colorHex = colorHex,
    isDefault = isDefault,
    sortOrder = sortOrder,
    createdAt = System.currentTimeMillis()
)

// ──────────────────────────────────────────
// ImageEntity ↔ VaultImage
// ──────────────────────────────────────────

fun ImageEntity.toDomain(): VaultImage = VaultImage(
    id = id,
    platformId = platformId,
    filePath = filePath,
    fileName = fileName,
    imageType = imageType.name,
    fileSize = fileSize,
    width = width,
    height = height,
    description = description,
    createdAt = createdAt
)

fun VaultImage.toEntity(): ImageEntity = ImageEntity(
    id = id,
    platformId = platformId,
    filePath = filePath,
    fileName = fileName,
    imageType = try { ImageType.valueOf(imageType) } catch (e: Exception) { ImageType.SCREENSHOT },
    fileSize = fileSize,
    width = width,
    height = height,
    description = description,
    createdAt = createdAt
)

// ──────────────────────────────────────────
// AttachmentEntity ↔ Attachment
// ──────────────────────────────────────────

fun AttachmentEntity.toDomain(): Attachment = Attachment(
    id = id,
    platformId = platformId,
    filePath = filePath,
    fileName = fileName,
    fileType = fileType.name,
    mimeType = mimeType,
    fileSize = fileSize,
    description = description,
    isEncrypted = isEncrypted,
    createdAt = createdAt
)

fun Attachment.toEntity(): AttachmentEntity = AttachmentEntity(
    id = id,
    platformId = platformId,
    filePath = filePath,
    fileName = fileName,
    fileType = try { AttachmentType.valueOf(fileType) } catch (e: Exception) { AttachmentType.OTHER },
    mimeType = mimeType,
    fileSize = fileSize,
    description = description,
    isEncrypted = isEncrypted,
    createdAt = createdAt
)
