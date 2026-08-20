package com.example.core.coaching

/**
 * Filter utilities to eliminate general trivia, conversational filler, and unrelated everyday domains
 * before evaluating behavioral coaching technique applicability.
 */
internal object CoachingQueryFilters {

    fun isUnrelatedOrGeneralQuery(query: String): Boolean {
        val q = query.lowercase().trim()
        if (q.isBlank()) return true

        // Math, trivia, greetings, conversational filler
        if (q == "hello" || q == "hi" || q == "hey" || q.startsWith("hello ") || q.startsWith("hi ") ||
            q.contains("2 + 2") || q.contains("2+2") || q.contains("capital of") ||
            q.contains("photosynthesis") || q.contains("joke") || q.contains("weather") ||
            q.contains("who are you") || q.contains("what can you do")
        ) {
            return true
        }

        // Unrelated everyday activities / domains
        if (q.contains("vacation") || q.contains("holiday") || q.contains("hotel") ||
            q.contains("movie") || q.contains("recipe") || q.contains("news") ||
            q.contains("flight") || q.contains("restaurant") || q.contains("crypto") ||
            q.contains("stock market") || q.contains("traffic")
        ) {
            return true
        }

        return false
    }
}

/**
 * Implementation Planning Technique.
 * Category: IMPLEMENTATION_PLANNING
 *
 * Applies when the user has a target behavior or routine and needs a concrete situational cue / action plan.
 */
object ImplementationPlanningTechnique : CoachingTechnique {
    override val id: String = "IMPLEMENTATION_PLANNING"
    override val displayName: String = "Implementation Planning"
    override val category: CoachingTechniqueCategory = CoachingTechniqueCategory.IMPLEMENTATION_PLANNING

    override fun isApplicable(context: CoachingContext): Boolean {
        if (CoachingQueryFilters.isUnrelatedOrGeneralQuery(context.userQuery)) return false
        val q = context.userQuery.lowercase()

        val hasExplicitPlanningIntent = q.contains("implementation intention") ||
                q.contains("implementation plan") ||
                q.contains("if-then") || q.contains("if then") ||
                q.contains("habit stack") || q.contains("habit loop") ||
                q.contains("cue") || q.contains("trigger") ||
                q.contains("anchor") || q.contains("routine setup") ||
                q.contains("execution plan") || q.contains("when should i") ||
                q.contains("how to stick to") || q.contains("remember to do") ||
                q.contains("plan my routine") || q.contains("schedule my habit")

        val hasProjectContextPlanning = context.hasActiveProject && (
                (q.contains("routine") || q.contains("habit") || q.contains("schedule") || q.contains("time block")) &&
                (q.contains("plan") || q.contains("set up") || q.contains("setup") || q.contains("how to") || q.contains("structure"))
        )

        return hasExplicitPlanningIntent || hasProjectContextPlanning
    }
}

/**
 * Behavioral Activation Technique.
 * Category: MOMENTUM_ACTIVATION
 *
 * Applies when the user experiences initiation friction, hesitation, or task overwhelm and needs a small start step.
 * Note: Non-clinical behavioral coaching strategy; does not infer or treat medical/psychiatric conditions.
 */
object BehavioralActivationTechnique : CoachingTechnique {
    override val id: String = "BEHAVIORAL_ACTIVATION"
    override val displayName: String = "Behavioral Activation"
    override val category: CoachingTechniqueCategory = CoachingTechniqueCategory.MOMENTUM_ACTIVATION

    override fun isApplicable(context: CoachingContext): Boolean {
        if (CoachingQueryFilters.isUnrelatedOrGeneralQuery(context.userQuery)) return false
        val q = context.userQuery.lowercase()

        val hasInitiationLanguage = q.contains("stuck") ||
                q.contains("can't start") || q.contains("cannot start") ||
                q.contains("hard to start") || q.contains("trouble starting") ||
                q.contains("struggling to start") || q.contains("difficulty starting") ||
                q.contains("getting started") || q.contains("procrastinat") ||
                q.contains("overwhelmed") || q.contains("too big") ||
                q.contains("dread") || q.contains("putting off") || q.contains("put off") ||
                q.contains("inertia") || q.contains("initiation friction") ||
                q.contains("take the first step") || q.contains("start small")

        val hasFrictionSignal = context.detectedFriction?.let { friction ->
            val f = friction.lowercase()
            f.contains("start") || f.contains("initiat") || f.contains("procrastinat") || f.contains("inertia")
        } ?: false

        return hasInitiationLanguage || hasFrictionSignal
    }
}

/**
 * Cognitive Reframing Technique.
 * Category: FRICTION_RESOLUTION
 *
 * Applies when the user exhibits rigid failure framing or self-blame regarding missed habits,
 * reframing variance as neutral process data.
 * Note: Non-clinical; does not treat mental health conditions or override SafetyGuardian.
 */
object CognitiveReframingTechnique : CoachingTechnique {
    override val id: String = "COGNITIVE_REFRAMING"
    override val displayName: String = "Cognitive Reframing"
    override val category: CoachingTechniqueCategory = CoachingTechniqueCategory.FRICTION_RESOLUTION

    override fun isApplicable(context: CoachingContext): Boolean {
        if (CoachingQueryFilters.isUnrelatedOrGeneralQuery(context.userQuery)) return false
        val q = context.userQuery.lowercase()

        val hasFailureFraming = q.contains("i failed") ||
                q.contains("i always fail") || q.contains("i keep failing") ||
                q.contains("i'm a failure") || q.contains("i am a failure") ||
                q.contains("i ruined my streak") || q.contains("ruined my progress") ||
                q.contains("i blew it") || q.contains("i can't do this") ||
                q.contains("i cannot do this") || q.contains("i'm hopeless") ||
                q.contains("i am hopeless") || q.contains("no willpower") ||
                q.contains("lost all my progress") || q.contains("lost all progress") ||
                q.contains("streak broken") || q.contains("gave up") ||
                q.contains("giving up") || q.contains("what's the point") ||
                q.contains("whats the point") || q.contains("feel like giving up")

        return hasFailureFraming
    }
}

/**
 * Socratic Clarification Technique.
 * Category: GOAL_CLARIFICATION
 *
 * Applies when a goal, metric, or desired outcome is underspecified or vague, supporting self-discovery.
 */
object SocraticClarificationTechnique : CoachingTechnique {
    override val id: String = "SOCRATIC_CLARIFICATION"
    override val displayName: String = "Socratic Clarification"
    override val category: CoachingTechniqueCategory = CoachingTechniqueCategory.GOAL_CLARIFICATION

    override fun isApplicable(context: CoachingContext): Boolean {
        if (CoachingQueryFilters.isUnrelatedOrGeneralQuery(context.userQuery)) return false
        val q = context.userQuery.lowercase().trim()
        val cleanQ = q.removeSuffix(".").removeSuffix("?").removeSuffix("!").trim()

        val hasClarificationLanguage = cleanQ.contains("clarify my goal") ||
                cleanQ.contains("vague goal") || cleanQ.contains("unclear goal") ||
                cleanQ.contains("define my goal") || cleanQ.contains("how do i measure") ||
                cleanQ.contains("what metric should i") || cleanQ.contains("how to operationalize") ||
                cleanQ.contains("is this a good goal") || cleanQ.contains("how do i define") ||
                cleanQ.contains("not sure what to track") || cleanQ.contains("what should my target be") ||
                cleanQ.contains("how to frame my goal") || cleanQ.contains("narrow down my goal") ||
                cleanQ.contains("clarify what to track")

        val isBroadUnderspecifiedGoal = cleanQ == "i want to improve my life" ||
                cleanQ == "i want to be better" || cleanQ == "i want to be more productive" ||
                cleanQ == "how do i get healthier" || cleanQ == "i want to fix my habits" ||
                cleanQ == "where do i start with my goals" ||
                cleanQ.contains("improve my life") || cleanQ.contains("want to be better") ||
                cleanQ.contains("where do i start with my goals")

        val isDefinePhaseWithoutCTQ = context.hasActiveProject &&
                context.projectContext?.phase?.equals("DEFINE", ignoreCase = true) == true &&
                (context.projectContext.ctqRequirement.isBlank() || cleanQ.contains("ctq") || cleanQ.contains("define") || cleanQ.contains("target"))

        return hasClarificationLanguage || isBroadUnderspecifiedGoal || isDefinePhaseWithoutCTQ
    }
}

/**
 * Motivational Reflection Technique.
 * Category: REFLECTIVE_SYNTHESIS
 *
 * Applies when context indicates ambivalence, inconsistent progress, or seeking alignment with core values.
 * Note: Strictly respects user autonomy without coercion or guilt.
 */
object MotivationalReflectionTechnique : CoachingTechnique {
    override val id: String = "MOTIVATIONAL_REFLECTION"
    override val displayName: String = "Motivational Reflection"
    override val category: CoachingTechniqueCategory = CoachingTechniqueCategory.REFLECTIVE_SYNTHESIS

    override fun isApplicable(context: CoachingContext): Boolean {
        if (CoachingQueryFilters.isUnrelatedOrGeneralQuery(context.userQuery)) return false
        val q = context.userQuery.lowercase()

        val hasReflectionLanguage = q.contains("why am i doing this") ||
                q.contains("why do i care") || q.contains("is it worth it") ||
                q.contains("mixed feelings") || q.contains("torn between") ||
                q.contains("part of me wants") || q.contains("lost my motivation") ||
                q.contains("lack motivation") || q.contains("lacking motivation") ||
                q.contains("why is this important") || q.contains("reflect on my progress") ||
                q.contains("retrospective") || q.contains("why i started") ||
                q.contains("connect with my reason") || q.contains("my values") ||
                q.contains("ambivalence") || q.contains("ambivalent")

        val hasLowAdherenceReflection = context.recentAdherenceSummary != null &&
                context.recentAdherenceSummary < 0.5 &&
                (q.contains("consistent") || q.contains("routine") || q.contains("progress") || q.contains("struggling"))

        return hasReflectionLanguage || hasLowAdherenceReflection
    }
}

/**
 * Bounded Experiment Technique.
 * Category: BOUNDED_EXPERIMENTATION
 *
 * Applies when an active project is in an improvement context where a small 3-7 day test is appropriate.
 */
object BoundedExperimentTechnique : CoachingTechnique {
    override val id: String = "BOUNDED_EXPERIMENT"
    override val displayName: String = "Bounded Experimentation"
    override val category: CoachingTechniqueCategory = CoachingTechniqueCategory.BOUNDED_EXPERIMENTATION

    override fun isApplicable(context: CoachingContext): Boolean {
        if (CoachingQueryFilters.isUnrelatedOrGeneralQuery(context.userQuery)) return false
        if (!context.hasActiveProject) return false
        val q = context.userQuery.lowercase()

        val hasExperimentQuery = q.contains("experiment") ||
                q.contains("test a change") || q.contains("habit trial") ||
                q.contains("run a test") || q.contains("7-day test") ||
                q.contains("3-day test") || q.contains("test an idea") ||
                q.contains("a/b test") || q.contains("test this intervention") ||
                q.contains("hypothesis")

        val isImprovePhaseExperimentation = context.projectContext?.phase?.equals("IMPROVE", ignoreCase = true) == true &&
                (q.contains("test") || q.contains("try") || q.contains("intervention") || q.contains("countermeasure"))

        return hasExperimentQuery || isImprovePhaseExperimentation
    }
}
