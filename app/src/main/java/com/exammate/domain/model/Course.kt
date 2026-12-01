package com.exammate.domain.model

data class Course(
    val id: Long = 0,
    val courseCodeRaw: String,
    val courseCodeNormalized: String,
    val courseName: String,
    val days: String,
    val lectureStart: String,
    val deliveryMode: DeliveryMode,
    val lectureEndCalculated: String,
    val sectionNumber: String = "",
    val creditHours: Int = 0,
    val instructor: String = "",
    val department: String = "",
    val excluded: Boolean = false,
    val sourceImageId: Long = 0
)

enum class DeliveryMode(val defaultDurationMinutes: Int, val arabicLabel: String) {
    IN_PERSON(75, "وجاهي"),
    BLENDED(50, "مدمج"),
    UNKNOWN(0, "غير محدد")
}

enum class MatchStatus(val arabicLabel: String) {
    MATCHED("مطابقة"),
    NEEDS_REVIEW("تحتاج مراجعة"),
    NOT_FOUND("غير موجودة"),
    EXCLUDED("مستثناة")
}

enum class MatchMethod(val arabicLabel: String) {
    DIRECT_BY_CODE("مطابقة مباشرة برقم المادة"),
    DIRECT_BY_NAME("مطابقة مباشرة باسم المادة"),
    INDIRECT_BY_SCHEDULE("مطابقة غير مباشرة بالأيام والوقت"),
    MANUAL("تعديل يدوي"),
    NONE("غير مطابق")
}
