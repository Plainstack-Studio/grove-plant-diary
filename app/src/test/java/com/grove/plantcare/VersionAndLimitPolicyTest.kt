package com.grove.plantcare

import com.google.common.truth.Truth.assertThat
import com.grove.plantcare.domain.limits.ApiLimitPolicy
import com.grove.plantcare.domain.update.VersionCompare
import org.junit.Test

class VersionAndLimitPolicyTest {
    @Test
    fun stripsLeadingVAndComparesSemver() {
        assertThat(VersionCompare.normalize("v1.0.0")).isEqualTo("1.0.0")
        assertThat(VersionCompare.isNewer("v1.0.1", "1.0.0")).isTrue()
        assertThat(VersionCompare.isNewer("1.0.0", "1.0.0")).isFalse()
        assertThat(VersionCompare.isNewer("v1.0.0", "1.0.1")).isFalse()
        assertThat(VersionCompare.isNewer("v1.1", "1.0.9")).isTrue()
    }

    @Test
    fun warnsWhenPlantNetRemainingIsAtMostTwentyFive() {
        assertThat(ApiLimitPolicy.shouldWarnPlantNetRemaining(25)).isTrue()
        assertThat(ApiLimitPolicy.shouldWarnPlantNetRemaining(0)).isTrue()
        assertThat(ApiLimitPolicy.shouldWarnPlantNetRemaining(26)).isFalse()
        assertThat(ApiLimitPolicy.shouldWarnPlantNetRemaining(null)).isFalse()
    }

    @Test
    fun detectsHttp429AndQuotaBodies() {
        assertThat(ApiLimitPolicy.isQuotaOrRateLimit(429)).isTrue()
        assertThat(ApiLimitPolicy.isQuotaOrRateLimit(403, "Daily quota exceeded")).isTrue()
        assertThat(ApiLimitPolicy.isQuotaOrRateLimit(500, "server error")).isFalse()
    }
}
