package com.example.core.coaching

/**
 * Deterministic registry managing the built-in evidence-based behavioral coaching techniques.
 *
 * Provides side-effect free, deterministic applicability queries over [CoachingContext].
 * Completely decoupled from Gemini, Firebase, Room, and external NLP/psychology libraries.
 */
object CoachingStrategyRegistry {

    private val BUILT_IN_TECHNIQUES: List<CoachingTechnique> = listOf(
        ImplementationPlanningTechnique,
        BehavioralActivationTechnique,
        CognitiveReframingTechnique,
        SocraticClarificationTechnique,
        MotivationalReflectionTechnique,
        BoundedExperimentTechnique
    )

    /**
     * Returns all registered coaching techniques in a fixed deterministic order.
     */
    fun allTechniques(): List<CoachingTechnique> = BUILT_IN_TECHNIQUES

    /**
     * Evaluates and returns all techniques applicable to the given [context] in deterministic order.
     */
    fun applicableTechniques(context: CoachingContext): List<CoachingTechnique> {
        return BUILT_IN_TECHNIQUES.filter { it.isApplicable(context) }
    }

    /**
     * Finds a registered technique by its unique stable ID (case-insensitive), or null if not found.
     */
    fun findById(id: String): CoachingTechnique? {
        return BUILT_IN_TECHNIQUES.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}
