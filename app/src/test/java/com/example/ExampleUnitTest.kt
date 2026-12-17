package com.example

import com.example.data.model.AutomationSettings
import com.example.data.model.ContentFormat
import com.example.data.model.ContentLanguage
import com.example.data.model.SocialPlatform
import com.example.security.SecureCredentialVault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `secret masking hides sensitive tokens`() {
        assertEquals("••••••", SecureCredentialVault.maskSecret("12345"))
        val masked = SecureCredentialVault.maskSecret("ya29.a0AfB_test_token_xyz")
        assertTrue(masked.startsWith("ya2"))
        assertTrue(masked.endsWith("xyz"))
        assertFalse(masked.contains("AfB_test_token"))
    }

    @Test
    fun `domain enums resolve safely and preserve aspect ratios`() {
        assertEquals(SocialPlatform.INSTAGRAM, SocialPlatform.fromRaw("instagram"))
        assertEquals(SocialPlatform.YOUTUBE, SocialPlatform.fromRaw("unknown"))

        assertEquals("9:16", ContentFormat.SHORTS.aspectRatio)
        assertEquals("9:16", ContentFormat.REELS.aspectRatio)
        assertEquals("16:9", ContentFormat.STANDARD_VIDEO.aspectRatio)

        assertEquals("hi-IN", ContentLanguage.HI.localeTag)
        assertEquals("hi-IN", ContentLanguage.HINGLISH.localeTag)
        assertEquals("en-US", ContentLanguage.EN.localeTag)
    }

    @Test
    fun `default automation settings keep autopilot paused for safety`() {
        val defaults = AutomationSettings()
        assertFalse(defaults.autopilotEnabled)
        assertTrue(defaults.syntheticDisclosureEnabled)
        assertTrue(defaults.requireApprovalSensitive)
        assertEquals(3L, defaults.dailyPublishLimit)
    }
}
