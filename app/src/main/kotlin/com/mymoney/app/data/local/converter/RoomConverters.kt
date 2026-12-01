package com.mymoney.app.data.local.converter

import androidx.room.TypeConverter
import java.time.Instant

internal class RoomConverters {
  @TypeConverter
  fun fromEpochMillis(value: Long): Instant = Instant.ofEpochMilli(value)

  @TypeConverter
  fun toEpochMillis(value: Instant): Long = value.toEpochMilli()
}
