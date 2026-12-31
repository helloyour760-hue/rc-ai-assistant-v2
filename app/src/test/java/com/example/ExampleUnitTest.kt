package com.example

import com.example.data.model.PlanStep
import com.example.data.model.RiskLevel
import com.example.domain.agent.ModularToolRegistry
import com.example.domain.agent.SafetyPolicyEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `safety policy forces explicit approval for payments messaging file deletion and account changes`() {
        val sensitiveSteps = listOf(
            PlanStep(stepId = "1", title = "Pay invoice", description = "Transfer $50", toolName = "process_payment", requiresApproval = false),
            PlanStep(stepId = "2", title = "Notify team", description = "Send message to group", toolName = "send_message", requiresApproval = false),
            PlanStep(stepId = "3", title = "Clean disk", description = "Delete old backup file", toolName = "delete_file", requiresApproval = false),
            PlanStep(stepId = "4", title = "Rotate credentials", description = "Change password on account", toolName = "modify_account", requiresApproval = false),
            PlanStep(stepId = "5", title = "Upload video", description = "Publish directly to YouTube", toolName = "publish_social_content", requiresApproval = false)
        )

        sensitiveSteps.forEach { raw ->
            val enforced = SafetyPolicyEngine.enforcePolicy(raw)
            assertTrue("Expected approval gate for ${raw.toolName}", enforced.requiresApproval)
            assertTrue(
                "Expected HIGH or CRITICAL risk for ${raw.toolName}",
                enforced.riskLevel == RiskLevel.HIGH.name || enforced.riskLevel == RiskLevel.CRITICAL.name
            )
            assertFalse(
                "Unconnected external connector must remain marked unavailable",
                SafetyPolicyEngine.getTool(enforced.toolName).availableInV1
            )
        }
    }

    @Test
    fun `safety policy detects sensitive keywords in English and Bengali even if tool is unmarked`() {
        val paymentStep = SafetyPolicyEngine.enforcePolicy(
            PlanStep(stepId = "p1", title = "বিল পেমেন্ট", description = "টাকা পাঠানো", toolName = "unknown", requiresApproval = false)
        )
        assertEquals("process_payment", paymentStep.toolName)
        assertTrue(paymentStep.requiresApproval)
        assertEquals(RiskLevel.CRITICAL.name, paymentStep.riskLevel)
    }

    @Test
    fun `custom webhook tool requires explicit approval and is executable once approved`() {
        val webhookStep = SafetyPolicyEngine.enforcePolicy(
            PlanStep(stepId = "custom_tool:abc", title = "Invoke Zapier", description = "{}", toolName = "custom_webhook", requiresApproval = false)
        )
        assertEquals("custom_webhook", webhookStep.toolName)
        assertTrue(webhookStep.requiresApproval)
        assertTrue(SafetyPolicyEngine.getTool("custom_webhook").availableInV1)
    }

    @Test
    fun `url safety validator allows public https urls and blocks local or non-https urls`() {
        assertTrue(ModularToolRegistry.validatePublicHttpsUrl("https://api.example.com/webhook", resolveDns = false).isSuccess)
        assertTrue(ModularToolRegistry.validatePublicHttpsUrl("http://api.example.com/webhook", resolveDns = false).isFailure)
        assertTrue(ModularToolRegistry.validatePublicHttpsUrl("https://localhost/admin", resolveDns = false).isFailure)
        assertTrue(ModularToolRegistry.validatePublicHttpsUrl("https://127.0.0.1/status", resolveDns = false).isFailure)
        assertTrue(ModularToolRegistry.validatePublicHttpsUrl("https://169.254.169.254/latest/meta-data", resolveDns = false).isFailure)
        assertTrue(ModularToolRegistry.validatePublicHttpsUrl("https://192.168.1.10/hook", resolveDns = false).isFailure)
        assertTrue(ModularToolRegistry.validatePublicHttpsUrl("https://10.0.0.5/internal", resolveDns = false).isFailure)
        assertTrue(ModularToolRegistry.validatePublicHttpsUrl("https://user:pass@api.example.com/hook", resolveDns = false).isFailure)
    }
}
