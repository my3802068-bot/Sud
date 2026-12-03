package com.example.util

import android.os.Build
import java.util.Calendar
import java.util.Locale

object DeviceInfoHelper {

  fun getDeviceDisplayName(): String {
    val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
    val model = Build.MODEL?.trim().orEmpty()

    if (manufacturer.isEmpty() && model.isEmpty()) {
      return Build.DEVICE?.takeIf { it.isNotBlank() } ?: "Android Device"
    }

    val combined =
      if (model.startsWith(manufacturer, ignoreCase = true)) {
        model
      } else {
        "$manufacturer $model".trim()
      }

    return combined.replaceFirstChar { char ->
      if (char.isLowerCase()) char.titlecase(Locale.getDefault()) else char.toString()
    }
  }

  fun currentHourOfDay(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
}
