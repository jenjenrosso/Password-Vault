package com.mskaraoglu.passwordvault.data.database.converter

import androidx.room.TypeConverter
import com.mskaraoglu.passwordvault.data.database.entity.AttachmentType
import com.mskaraoglu.passwordvault.data.database.entity.ImageType
import com.mskaraoglu.passwordvault.data.database.entity.LogoType

/**
 * Room TypeConverter sınıfları.
 * Enum ve özel tiplerin Room tarafından SQLite'a kaydedilebilmesi için dönüşüm sağlar.
 */
class Converters {

    // LogoType
    @TypeConverter
    fun fromLogoType(value: LogoType): String = value.name

    @TypeConverter
    fun toLogoType(value: String): LogoType = LogoType.valueOf(value)

    // ImageType
    @TypeConverter
    fun fromImageType(value: ImageType): String = value.name

    @TypeConverter
    fun toImageType(value: String): ImageType = ImageType.valueOf(value)

    // AttachmentType
    @TypeConverter
    fun fromAttachmentType(value: AttachmentType): String = value.name

    @TypeConverter
    fun toAttachmentType(value: String): AttachmentType = AttachmentType.valueOf(value)

    // List<String> -> JSON string
    @TypeConverter
    fun fromStringList(value: List<String>): String = value.joinToString(",")

    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isBlank()) emptyList() else value.split(",")
}
