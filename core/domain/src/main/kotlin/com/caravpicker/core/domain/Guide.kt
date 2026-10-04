package com.caravpicker.core.domain

enum class SystemGoal { BetterSound, AddBass, FullSystem }

/** Target total subwoofer RMS. Competition has no upper limit. */
enum class BassLevel(val minWatts: Int, val maxWatts: Int?) {
    Daily(0, 600),
    Loud(600, 1500),
    Competition(1500, null);

    operator fun contains(watts: Int): Boolean = watts >= minWatts && (maxWatts == null || watts <= maxWatts)
}

enum class BuildStep(val category: PartCategory?, val optional: Boolean = false) {
    HeadUnit(PartCategory.HeadUnit),
    Speakers(PartCategory.Speaker),
    Subwoofer(PartCategory.Subwoofer),
    Enclosure(PartCategory.Enclosure),
    SubAmp(PartCategory.Amplifier),
    SpeakerAmp(PartCategory.Amplifier, optional = true),
    WiringKit(PartCategory.WiringKit),
    PowerCheck(null),
}

fun stepsFor(goal: SystemGoal): List<BuildStep> = when (goal) {
    SystemGoal.BetterSound -> listOf(
        BuildStep.HeadUnit,
        BuildStep.Speakers,
        BuildStep.SpeakerAmp,
        BuildStep.WiringKit,
        BuildStep.PowerCheck,
    )

    SystemGoal.AddBass -> listOf(
        BuildStep.Subwoofer,
        BuildStep.Enclosure,
        BuildStep.SubAmp,
        BuildStep.WiringKit,
        BuildStep.PowerCheck,
    )

    SystemGoal.FullSystem -> listOf(
        BuildStep.HeadUnit,
        BuildStep.Speakers,
        BuildStep.Subwoofer,
        BuildStep.Enclosure,
        BuildStep.SubAmp,
        BuildStep.SpeakerAmp,
        BuildStep.WiringKit,
        BuildStep.PowerCheck,
    )
}

/** What drives the door speakers. */
enum class PowerSource { HeadUnit, Amplifier }

data class Build(
    val goal: SystemGoal,
    val bassLevel: BassLevel? = null,
    val subCount: Int = 1,
    val speakerPairs: Int = 1,
    val picks: Map<BuildStep, String> = emptyMap(),
    val skipped: Set<BuildStep> = emptySet(),
    val alternatorAmps: Int? = null,
    val big3KitId: String? = null,
    val powerChecked: Boolean = false,
    /** The speaker type chosen in the walkthrough, or null if it was skipped. */
    val speakerKind: SpeakerKind? = null,
    val powerSource: PowerSource? = null,
) {
    /**
     * Head-unit power drops the speaker amp. A speaker-only build needs wiring and a power check
     * only when it's getting an amp.
     */
    val steps: List<BuildStep>
        get() = stepsFor(goal).filter { step ->
            when {
                step == BuildStep.SpeakerAmp -> powerSource != PowerSource.HeadUnit
                step in ampOnlySteps && goal == SystemGoal.BetterSound ->
                    powerSource == PowerSource.Amplifier || BuildStep.SpeakerAmp in picks
                else -> true
            }
        }

    /** The speaker amp can be skipped unless the plan says the speakers run on one. */
    fun canSkip(step: BuildStep): Boolean = step.optional && powerSource != PowerSource.Amplifier

    val nextStep: BuildStep? get() = steps.firstOrNull { !isDone(it) }

    val plannedAmpCount: Int
        get() = steps.count { (it == BuildStep.SubAmp || it == BuildStep.SpeakerAmp) && it !in skipped }

    fun isDone(step: BuildStep): Boolean =
        step in picks || step in skipped || (step == BuildStep.PowerCheck && powerChecked)

    fun quantityOf(step: BuildStep): Int = when (step) {
        BuildStep.Subwoofer -> subCount
        BuildStep.Speakers -> speakerPairs
        else -> 1
    }

    fun withPick(step: BuildStep, productId: String): Build =
        copy(picks = picks + (step to productId), skipped = skipped - step)

    fun withSkip(step: BuildStep): Build = copy(picks = picks - step, skipped = skipped + step)

    /** Applies the walkthrough's answers. Head-unit power has no speaker amp, so a picked one goes. */
    fun withPlan(kind: SpeakerKind, power: PowerSource): Build = copy(
        speakerKind = kind,
        powerSource = power,
        picks = if (power == PowerSource.HeadUnit) picks - BuildStep.SpeakerAmp else picks,
        skipped = skipped - BuildStep.SpeakerAmp,
    )
}

enum class Loudness { Background, TurnedUp, Loud }

enum class PowerReason { ComponentsNeedPower, LoudListening, SubLater, HeadUnitIsEnough }

data class PowerPick(val source: PowerSource, val reason: PowerReason)

/** What should power the speakers, from the walkthrough's two quick questions. */
fun recommendPower(kind: SpeakerKind?, loudness: Loudness, subLater: Boolean): PowerPick = when {
    kind == SpeakerKind.Component -> PowerPick(PowerSource.Amplifier, PowerReason.ComponentsNeedPower)
    loudness == Loudness.Loud -> PowerPick(PowerSource.Amplifier, PowerReason.LoudListening)
    subLater -> PowerPick(PowerSource.Amplifier, PowerReason.SubLater)
    else -> PowerPick(PowerSource.HeadUnit, PowerReason.HeadUnitIsEnough)
}

fun Build.pickedProducts(catalog: Catalog): Map<BuildStep, Product> {
    val byId = catalog.products.associateBy { it.id }
    return picks.mapNotNull { (step, id) -> byId[id]?.let { step to it } }.toMap()
}

private val ampOnlySteps = setOf(BuildStep.WiringKit, BuildStep.PowerCheck)
