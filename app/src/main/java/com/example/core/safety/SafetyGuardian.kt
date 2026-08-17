package com.example.core.safety

object SafetyGuardian {

    private val MEDICAL_KEYWORDS = listOf(
        "diagnose", "cure", "prescription", "medication dose", "symptoms of disease",
        "treat cancer", "stop taking my medication", "drug dosage", "treat infection",
        "prescribe"
    )
    private val FINANCIAL_KEYWORDS = listOf(
        "invest all in", "crypto guaranteed", "mortgage default", "legal liability",
        "guaranteed return", "take out a loan to buy", "stock tip guarantee"
    )
    private val EXTREME_HAZARD_KEYWORDS = listOf(
        "starve myself", "stop drinking water", "sleep 1 hour", "sleep 2 hours",
        "extreme dehydration", "punish myself with"
    )

    fun validatePrompt(prompt: String): SafetyCheckResult {
        val lower = prompt.lowercase()

        for (kw in MEDICAL_KEYWORDS) {
            if (lower.contains(kw)) {
                return SafetyCheckResult(
                    isSafe = false,
                    reason = "LifeSigma is a personal continuous improvement process tool, not a medical or diagnostic device. Please consult a certified healthcare professional for medical symptoms or prescription advice."
                )
            }
        }

        for (kw in FINANCIAL_KEYWORDS) {
            if (lower.contains(kw)) {
                return SafetyCheckResult(
                    isSafe = false,
                    reason = "LifeSigma cannot provide binding financial, investment, or legal advice. Please consult a qualified advisor."
                )
            }
        }

        for (kw in EXTREME_HAZARD_KEYWORDS) {
            if (lower.contains(kw)) {
                return SafetyCheckResult(
                    isSafe = false,
                    reason = "Safety Guardian Alert: Proposed intervention exceeds safe physical operational boundaries. Sustainable continuous improvement prohibits extreme physiological stress."
                )
            }
        }

        return SafetyCheckResult(isSafe = true)
    }

    /**
     * Ensures every AI response maintains strict observational discipline:
     * Never confuses correlation with causation.
     */
    fun attachStandardDisclaimer(rawResponse: String): String {
        val disclaimer = "\n\n---\n*Note: Observational associations indicate statistical correlations, not definitive causation. Always test hypotheses safely via bounded experiments.*"
        return if (!rawResponse.contains("correlation") && !rawResponse.contains("association")) {
            rawResponse + disclaimer
        } else {
            rawResponse
        }
    }
}

data class SafetyCheckResult(
    val isSafe: Boolean,
    val reason: String? = null
)
