package com.example

import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.google.firebase.Timestamp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class ExampleUnitTest {
  @Test
  fun nurse_subscription_active_only_when_status_active_and_unexpired() {
    val now = 1_700_000_000_000L
    val activeNurse = UserAccount(
      userId = "n1",
      role = UserRole.NURSE.name,
      subscriptionStatus = SubscriptionStatus.ACTIVE.name,
      subscriptionEndsAt = Timestamp(Date(now + 86_400_000L))
    )
    val expiredNurse = activeNurse.copy(
      subscriptionEndsAt = Timestamp(Date(now - 1_000L))
    )
    val pendingNurse = activeNurse.copy(
      subscriptionStatus = SubscriptionStatus.PENDING_PAYMENT.name
    )

    assertTrue(activeNurse.hasActiveSubscription(now))
    assertFalse(expiredNurse.hasActiveSubscription(now))
    assertFalse(pendingNurse.hasActiveSubscription(now))
  }
}
