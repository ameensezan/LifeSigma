package com.example.core.coaching

/**
 * Deterministic coaching orchestrator that evaluates a [CoachingContext] against the
 * [CoachingStrategyRegistry] and selects exactly ONE primary coaching strategy according
 * to an explicit deterministic priority policy.
 *
 * Sits as the decision layer between coaching context/intent and future AI response generation.
 * Completely decoupled from Gemini, Firebase, Room, UI, and external psychology/NLP libraries.
 */
object CoachingOrchestrator {

    /**
     * Deterministic priority ranking for strategy selection when multiple techniques are applicable:
     * 1. SOCRATIC_CLARIFICATION: Clarify an undefined goal before prescribing an action.
     * 2. IMPLEMENTATION_PLANNING: Convert a clear goal into an executable plan ("if-then" / habit cue).
     * 3. BOUNDED_EXPERIMENT: Use bounded experimentation when the project is ready for a measurable trial.
     * 4. BEHAVIORAL_ACTIVATION: Reduce initiation friction when starting is the main barrier.
     * 5. COGNITIVE_REFRAMING: Reframe setbacks when rigid failure framing is present.
     * 6. MOTIVATIONAL_REFLECTION: Use reflective synthesis when reflection/ambivalence is the primary need.
     *
     * Note: This is a deterministic software selection policy, NOT a clinical psychological hierarchy.
     */
    val STRATEGY_PRIORITY_ORDER: List<String> = listOf(
        "SOCRATIC_CLARIFICATION",
        "IMPLEMENTATION_PLANNING",
        "BOUNDED_EXPERIMENT",
        "BEHAVIORAL_ACTIVATION",
        "COGNITIVE_REFRAMING",
        "MOTIVATIONAL_REFLECTION"
    )

    const val NO_COACHING_REASON = "No applicable behavioral coaching strategy detected."

    /**
     * Evaluates the [context] against the [registry] and returns a deterministic [CoachingDecision].
     */
    fun orchestrate(
        context: CoachingContext,
        registry: CoachingStrategyRegistry = CoachingStrategyRegistry
    ): CoachingDecision {
        val applicableTechniques = registry.applicableTechniques(context)
        if (applicableTechniques.isEmpty()) {
            return CoachingDecision(
                primaryTechniqueId = null,
                primaryTechniqueCategory = null,
                applicableTechniqueIds = emptyList(),
                selectionReason = NO_COACHING_REASON,
                shouldCoach = false
            )
        }

        // Select exactly ONE primary technique by deterministic priority order
        val primaryTechnique = selectPrimaryTechnique(applicableTechniques)

        return CoachingDecision(
            primaryTechniqueId = primaryTechnique.id,
            primaryTechniqueCategory = primaryTechnique.category,
            applicableTechniqueIds = applicableTechniques.map { it.id },
            selectionReason = "Selected ${primaryTechnique.displayName} (${primaryTechnique.id}) based on priority policy from applicable techniques: ${applicableTechniques.map { it.id }}",
            shouldCoach = true
        )
    }

    private fun selectPrimaryTechnique(applicable: List<CoachingTechnique>): CoachingTechnique {
        return applicable.minByOrNull { technique ->
            val index = STRATEGY_PRIORITY_ORDER.indexOfFirst { it.equals(technique.id, ignoreCase = true) }
            if (index == -1) Int.MAX_VALUE else index
        } ?: applicable.first()
    }
}
