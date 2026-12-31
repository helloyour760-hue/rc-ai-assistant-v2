package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.PlanStep
import com.example.data.model.RiskLevel
import com.example.domain.agent.SafetyPolicyEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Jarvis", appName)
    }

    @Test
    fun `safety policy forces explicit approval for payments messaging file deletion and account changes`() {
        val sensitiveSteps = listOf(
            PlanStep(stepId = "1", title = "Pay invoice", description = "Transfer $50", toolName = "process_payment", requiresApproval = false),
            PlanStep(stepId = "2", title = "Notify team", description = "Send message to group", toolName = "send_message", requiresApproval = false),
            PlanStep(stepId = "3", title = "Clean disk", description = "Delete old backup file", toolName = "delete_file", requiresApproval = false),
            PlanStep(stepId = "4", title = "Rotate credentials", description = "Change password on account", toolName = "modify_account", requiresApproval = false)
        )

        sensitiveSteps.forEach { raw ->
            val enforced = SafetyPolicyEngine.enforcePolicy(raw)
            assertTrue("Expected approval gate for ${raw.toolName}", enforced.requiresApproval)
            assertTrue(
                "Expected HIGH or CRITICAL risk for ${raw.toolName}",
                enforced.riskLevel == RiskLevel.HIGH.name || enforced.riskLevel == RiskLevel.CRITICAL.name
            )
            assertFalse("External connector must be marked unavailable in v1", SafetyPolicyEngine.getTool(enforced.toolName).availableInV1)
        }
    }
}
