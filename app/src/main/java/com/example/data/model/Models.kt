package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val BOOTSTRAP_ADMIN_EMAIL = "newlibya79@gmail.com"

enum class UserRole(val arabicLabel: String) {
    CLIENT("زبون"),
    NURSE("ممرض"),
    ADMIN("مدير النظام");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: CLIENT
    }
}

enum class SubscriptionStatus(val arabicLabel: String) {
    PENDING_PAYMENT("بانتظار الدفع والتفعيل"),
    ACTIVE("اشتراك نشط"),
    EXPIRED("انتهت فترة الاشتراك"),
    SUSPENDED("موقوف من الإدارة");

    companion object {
        fun fromRaw(raw: String?): SubscriptionStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_PAYMENT
    }
}

enum class RequestStatus(val arabicLabel: String) {
    OPEN("بانتظار قبول ممرض"),
    ACCEPTED("تم القبول — الممرض في طريقه إليك"),
    IN_PROGRESS("الزيارة قيد التنفيذ"),
    COMPLETED("تم إكمال الخدمة"),
    CANCELLED("تم الإلغاء");

    companion object {
        fun fromRaw(raw: String?): RequestStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class RequestUrgency(val arabicLabel: String) {
    NORMAL("عادي"),
    URGENT("عاجل");

    companion object {
        fun fromRaw(raw: String?): RequestUrgency =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class PaymentStatus(val arabicLabel: String) {
    PENDING("قيد المراجعة"),
    CONFIRMED("مؤكد ومُفعّل"),
    REJECTED("مرفوض");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = UserRole.CLIENT.name,
    val email: String = "",
    val emailVerified: Boolean = false,
    val fullName: String = "",
    // Client fields
    val exactAddress: String = "",
    val primaryPhone: String = "",
    val whatsappNumber: String = "",
    // Nurse fields
    val qualifications: String = "",
    val experienceYears: Long = 0L,
    val experienceSummary: String = "",
    val serviceArea: String = "",
    val certificateNote: String? = null,
    // Admin-controlled subscription fields
    val subscriptionStatus: String = SubscriptionStatus.PENDING_PAYMENT.name,
    val subscriptionPeriodDays: Long = 0L,
    val subscriptionEndsAt: Timestamp? = null,
    val lastPaymentNote: String? = null,
    val activatedByAdminId: String? = null,
    val online: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedRole(): UserRole = UserRole.fromRaw(role)
    fun parsedSubscriptionStatus(): SubscriptionStatus = SubscriptionStatus.fromRaw(subscriptionStatus)

    fun hasActiveSubscription(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (parsedSubscriptionStatus() != SubscriptionStatus.ACTIVE) return false
        val endsAt = subscriptionEndsAt ?: return false
        return endsAt.toDate().time > nowMillis
    }

    fun remainingSubscriptionDays(nowMillis: Long = System.currentTimeMillis()): Long {
        val endsAt = subscriptionEndsAt ?: return 0L
        val diff = endsAt.toDate().time - nowMillis
        if (diff <= 0L) return 0L
        return (diff / 86_400_000L) + 1L
    }
}

@Keep
@IgnoreExtraProperties
data class NursePresence(
    @DocumentId val id: String = "",
    val nurseId: String = "",
    val displayName: String = "",
    val serviceArea: String = "",
    val experienceYears: Long = 0L,
    val online: Boolean = false,
    val subscriptionActive: Boolean = false,
    val subscriptionEndsAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServiceRequest(
    @DocumentId val id: String = "",
    val clientId: String = "",
    val clientFirstName: String = "",
    val serviceType: String = "",
    val areaDistrict: String = "",
    val urgency: String = RequestUrgency.NORMAL.name,
    val notes: String = "",
    val status: String = RequestStatus.OPEN.name,
    val assignedNurseId: String? = null,
    val assignedNurseName: String? = null,
    val assignedNurseArea: String? = null,
    val acceptedAt: Timestamp? = null,
    val completedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedStatus(): RequestStatus = RequestStatus.fromRaw(status)
    fun parsedUrgency(): RequestUrgency = RequestUrgency.fromRaw(urgency)
}

@Keep
@IgnoreExtraProperties
data class RequestContactDetails(
    @DocumentId val id: String = "",
    val clientId: String = "",
    val fullName: String = "",
    val exactAddress: String = "",
    val primaryPhone: String = "",
    val whatsappNumber: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionPayment(
    @DocumentId val id: String = "",
    val nurseId: String = "",
    val nurseName: String = "",
    val nurseEmail: String = "",
    val planLabel: String = "",
    val requestedDays: Long = 30L,
    val amountLabel: String = "",
    val paymentMethod: String = "",
    val referenceNumber: String = "",
    val status: String = PaymentStatus.PENDING.name,
    val adminNote: String? = null,
    val reviewedByAdminId: String? = null,
    val reviewedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedStatus(): PaymentStatus = PaymentStatus.fromRaw(status)
}
