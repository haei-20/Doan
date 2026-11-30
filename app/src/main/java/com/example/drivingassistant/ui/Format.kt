package com.example.drivingassistant.ui

import java.time.Duration
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Định dạng ngày giờ, số theo kiểu Việt Nam (dấu phẩy thập phân, dd/MM/yyyy).
 */

private val vietnamese = Locale.forLanguageTag("vi-VN")

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/**
 * Chuỗi ISO 8601 từ backend -> giờ địa phương. Lỗi định dạng -> null.
 */
fun parseDateTime(value: String?): OffsetDateTime? {
    if (value.isNullOrBlank()) {
        return null
    }

    return try {
        OffsetDateTime.parse(value)
            .atZoneSameInstant(ZoneId.systemDefault())
            .toOffsetDateTime()
    } catch (e: Exception) {
        null
    }
}

fun formatTime(dateTime: OffsetDateTime?): String =
    dateTime?.format(timeFormatter) ?: "--"

/**
 * "Hôm nay", "Hôm qua" hoặc "Thứ Ba, 28/10/2026".
 */
fun formatDayLabel(date: LocalDate): String {
    val today = LocalDate.now()

    return when (date) {
        today -> "Hôm nay"
        today.minusDays(1) -> "Hôm qua"
        else -> "${weekdayName(date)}, ${date.format(dateFormatter)}"
    }
}

private fun weekdayName(date: LocalDate): String =
    when (date.dayOfWeek.value) {
        1 -> "Thứ Hai"
        2 -> "Thứ Ba"
        3 -> "Thứ Tư"
        4 -> "Thứ Năm"
        5 -> "Thứ Sáu"
        6 -> "Thứ Bảy"
        else -> "Chủ Nhật"
    }

/**
 * Số thập phân dấu phẩy, ví dụ 12,4. null -> "--".
 */
fun formatDecimal(value: Double?, digits: Int = 1): String =
    if (value == null) "--" else String.format(vietnamese, "%.${digits}f", value)

/**
 * Số mét tới cm, bỏ số 0 thừa: 1,3 · 1,25 · 2.
 */
fun formatMeters(value: Double): String =
    formatDecimal(value, digits = 2)
        .trimEnd('0')
        .trimEnd(',')

/**
 * "45 phút", "1 giờ 05 phút", "< 1 phút".
 */
fun formatDuration(duration: Duration?): String {
    if (duration == null || duration.isNegative) {
        return "--"
    }

    val minutes = duration.toMinutes()

    return when {
        minutes < 1 -> "< 1 phút"
        minutes < 60 -> "$minutes phút"
        else -> "${minutes / 60} giờ %02d phút".format(minutes % 60)
    }
}

fun durationBetween(start: OffsetDateTime?, end: OffsetDateTime?): Duration? =
    if (start == null || end == null) null else Duration.between(start, end)

/**
 * Tên loại cảnh báo hiển thị cho người dùng.
 */
fun warningTypeName(type: String): String =
    when (type) {
        "COLLISION" -> "Nguy cơ va chạm"
        "DISTANCE" -> "Khoảng cách gần"
        // Loại cảnh báo của bản cũ (đã bỏ), vẫn còn trong các hành trình trước
        "RED_LIGHT" -> "Vượt đèn đỏ (bản cũ)"
        "OVER_SPEED" -> "Quá tốc độ (bản cũ)"
        else -> "Cảnh báo khác"
    }
