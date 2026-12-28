package com.example.feature.ai

import android.graphics.Bitmap
import kotlinx.coroutines.flow.Flow

sealed class AiErrorType(val arabicTitle: String) {
    data object NetworkUnavailable : AiErrorType("لا يوجد اتصال بالإنترنت")
    data object Timeout : AiErrorType("انتهت مهلة الاتصال بالمساعد")
    data object QuotaExhausted : AiErrorType("انتهت الحصة المجانية مؤقتًا")
    data object RateLimited : AiErrorType("تم تجاوز حد الطلبات المؤقت (429)")
    data object ServiceUnavailable : AiErrorType("الخدمة غير متاحة مؤقتًا (503)")
    data object AppCheckOrAuthError : AiErrorType("تعذّر التحقق من صلاحية الخدمة (403)")
    data object InvalidRequest : AiErrorType("الطلب غير صالح (400)")
    data object DisabledByUser : AiErrorType("تم تعطيل الذكاء الاصطناعي من الإعدادات")
    data object PrivacyBlocked : AiErrorType("الإرفاق غير مسموح في إعدادات الخصوصية")
    data object Unknown : AiErrorType("حدث خطأ غير متوقع")
}

class AiFailureException(
    val errorType: AiErrorType,
    override val message: String,
    cause: Throwable? = null
) : Exception(message, cause)

data class AiHistoryMessage(
    val role: String, // "user" or "model"
    val text: String
)

data class AiRequest(
    val mode: String, // GENERAL or SPECIALIST
    val prompt: String,
    val systemInstruction: String,
    val history: List<AiHistoryMessage> = emptyList(),
    val attachedBitmap: Bitmap? = null
)

data class AiStreamChunk(
    val deltaText: String,
    val modelUsed: String
)

/**
 * Provider-agnostic AI interface.
 * Production uses FirebaseAiProvider (zero API keys in APK, attested via App Check).
 * Automated tests inject Mock/Fake implementations.
 */
interface AIProvider {
    val providerName: String
    fun streamResponse(request: AiRequest): Flow<AiStreamChunk>
}

object AIErrorHandler {
    fun map(throwable: Throwable): AiFailureException {
        if (throwable is AiFailureException) return throwable
        val msg = throwable.message.orEmpty().lowercase()
        val type = when {
            "unknownhost" in msg || "unable to resolve host" in msg || "network" in msg || "failed to connect" in msg ->
                AiErrorType.NetworkUnavailable
            "timeout" in msg || "deadline" in msg ->
                AiErrorType.Timeout
            "429" in msg || "too many requests" in msg ->
                AiErrorType.RateLimited
            "quota" in msg || "resource_exhausted" in msg || "resource exhausted" in msg ->
                AiErrorType.QuotaExhausted
            "503" in msg || "502" in msg || "overloaded" in msg || "unavailable" in msg ->
                AiErrorType.ServiceUnavailable
            "403" in msg || "app check" in msg || "401" in msg ->
                AiErrorType.AppCheckOrAuthError
            "400" in msg ->
                AiErrorType.InvalidRequest
            else -> AiErrorType.Unknown
        }
        val readable = when (type) {
            AiErrorType.NetworkUnavailable -> "لا يوجد اتصال بالإنترنت حاليًا. تبقى جميع بيانات أثَر المحلية وبحثك ومخازنك متاحة دون إنترنت."
            AiErrorType.Timeout -> "استغرقت الإجابة وقتًا أطول من المتوقع. يمكنك إعادة المحاولة."
            AiErrorType.QuotaExhausted -> "تم الوصول إلى الحصة المجانية اليومية مؤقتًا. لن يتم فرض أي رسوم؛ يمكنك المحاولة بعد تجدد الحصة."
            AiErrorType.RateLimited -> "طلبات كثيرة في وقت قصير. يرجى الانتظار لحظات ثم إعادة المحاولة."
            AiErrorType.ServiceUnavailable -> "خدمة الذكاء الاصطناعي مزدحمة مؤقتًا. حاول مرة أخرى بعد قليل."
            AiErrorType.AppCheckOrAuthError -> "تعذّر التحقق الأمني من الخدمة. يرجى التأكد من تشغيل نسخة رسمية من التطبيق."
            AiErrorType.InvalidRequest -> "تعذّر فهم صيغة الطلب. جرّب تقصير الرسالة أو تعديلها."
            AiErrorType.DisabledByUser -> "المساعد الذكي معطّل من إعدادات الخصوصية."
            AiErrorType.PrivacyBlocked -> "إرسال الصور أو المستندات معطّل في إعدادات الخصوصية."
            AiErrorType.Unknown -> throwable.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "تعذّر الحصول على إجابة من المساعد الآن."
        }
        return AiFailureException(type, readable, throwable)
    }
}
