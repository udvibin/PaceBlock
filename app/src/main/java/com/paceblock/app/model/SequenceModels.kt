package com.paceblock.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class SequenceSection {
    PRIMARY,
    FOCUS_CUSTOM
}

@Serializable
data class ProgressionVariant(
    val id: String,
    val label: String,
    val workSec: Int,
    val restSec: Int,
    val rounds: Int,
    val continuousMinSec: Int? = null,
    val continuousMaxSec: Int? = null
)

@Serializable
data class StepSpec(
    val id: String,
    val name: String,
    val workSec: Int,
    val restSec: Int = 0,
    val cueNote: String = "",
    val halfwayChime: Boolean = false
)

@Serializable
sealed interface BlockSpec {
    val id: String
    val title: String
}

@Serializable
@SerialName("timed_loop")
data class TimedLoopBlock(
    override val id: String,
    override val title: String,
    val steps: List<StepSpec>,
    val rounds: Int = 1,
    val roundRestSec: Int = 0,
    val variants: List<ProgressionVariant> = emptyList(),
    val defaultVariantId: String? = null
) : BlockSpec

@Serializable
@SerialName("descending_circuit")
data class DescendingCircuitBlock(
    override val id: String,
    override val title: String,
    val steps: List<StepSpec>,
    val roundDurationsSec: List<Int>,
    val transitionSec: Int = 10
) : BlockSpec

@Serializable
@SerialName("manual_rest")
data class ManualRestBlock(
    override val id: String,
    override val title: String,
    val sets: Int,
    val restSec: Int,
    val cueNote: String = ""
) : BlockSpec

@Serializable
data class SequenceSpec(
    val id: String,
    val name: String,
    val section: SequenceSection = SequenceSection.PRIMARY,
    val pinnedToHome: Boolean = false,
    val prepSec: Int = 5,
    val ttsEnabledByDefault: Boolean = false,
    val isBuiltIn: Boolean = false,
    val blocks: List<BlockSpec>
)

@Serializable
enum class VisualTheme {
    DESERT_HORIZON,
    GIEDI_PRIME
}

@Serializable
enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM
}

@Serializable
data class AppPreferences(
    val muted: Boolean = false,
    val defaultTtsEnabled: Boolean = false,
    val defaultKeepScreenOn: Boolean = true,
    val selectedVariants: Map<String, String> = emptyMap(),
    val visualTheme: VisualTheme = VisualTheme.DESERT_HORIZON,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)
