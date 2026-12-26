package com.javacombat.app.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * Decodes JSON values that may be either a string or a boolean (used for Question.answer).
 */
object FlexibleStringSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleString", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String {
        return if (decoder is JsonDecoder) {
            val element = decoder.decodeJsonElement()
            if (element is JsonPrimitive) {
                element.booleanOrNull?.toString() ?: element.content
            } else {
                element.toString()
            }
        } else {
            decoder.decodeString()
        }
    }

    override fun serialize(encoder: Encoder, value: String) {
        encoder.encodeString(value)
    }
}

@Immutable
@Serializable
data class ArenaDoor(
    val x: Int,
    val y: Int,
    val code: Int,
)

@Immutable
@Serializable
data class ArenaEnemy(
    val x: Int,
    val y: Int,
    val name: String,
    val hp: Int = 1,
    val kind: String = "slime",
)

@Immutable
@Serializable
data class ParsonsBlock(
    val id: String,
    val code: String,
    val display: String,
    val indent: Int = 0,
    val blankAnswer: String? = null,
    val distractor: Boolean = false,
    val reason: String? = null,
)

@Immutable
@Serializable
data class ParsonsData(
    val blocks: List<ParsonsBlock> = emptyList(),
    val distractors: List<ParsonsBlock> = emptyList(),
    val wrapperPrefix: String = "",
    val wrapperSuffix: String = "",
)

@Immutable
@Serializable
data class ArenaLevel(
    val id: String,
    val unitId: Int,
    val order: Int = 0,
    val title: String,
    val subtitle: String = "",
    val difficulty: Int = 1,
    val xp: Int = 80,
    val optimalLines: Int = 15,
    val goal: String = "",
    val grid: List<String> = emptyList(),
    val doors: List<ArenaDoor> = emptyList(),
    val enemies: List<ArenaEnemy> = emptyList(),
    val hints: List<String> = emptyList(),
    val starterCode: String = "",
    val solutionCode: String = "",
    val parsons: ParsonsData = ParsonsData(),
    val isExtension: Boolean = false,
)

@Immutable
@Serializable
data class MicroCard(
    val id: String,
    val unitId: Int,
    val title: String,
    val examTag: String = "",
    val diagramType: String = "jvm_flow",
    val plainExplain: String = "",
    val bullets: List<String> = emptyList(),
    val codeExample: String = "",
    val trap: String = "",
)

@Immutable
@Serializable
data class CurriculumUnit(
    val id: Int,
    val slug: String = "",
    val title: String,
    val templeName: String = "",
    val badgeColor: String = "#0A84FF",
    val icon: String = "",
    val summary: String = "",
    val isExtension: Boolean = false,
    val cards: List<MicroCard> = emptyList(),
    val questionIds: List<String> = emptyList(),
    val questionCount: Int = 0,
    val labIds: List<String> = emptyList(),
    val arenaIds: List<String> = emptyList(),
)

@Immutable
@Serializable
data class CurriculumData(
    val mainline: List<CurriculumUnit> = emptyList(),
    val extensions: List<CurriculumUnit> = emptyList(),
) {
    fun allUnits(): List<CurriculumUnit> = mainline + extensions
}

@Immutable
@Serializable
data class QuestionOption(
    val key: String,
    val text: String,
)

@Immutable
@Serializable
data class Question(
    val id: String,
    val source: String = "",
    val paperId: String = "",
    val type: String,
    val unitId: Int,
    val stem: String,
    val options: List<QuestionOption> = emptyList(),
    @Serializable(with = FlexibleStringSerializer::class)
    val answer: String = "",
    val acceptedAnswers: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val images: List<String> = emptyList(),
    val codeSnippet: String? = null,
    val referenceCode: String? = null,
    val explanation: String = "",
    val variantGroupId: String? = null,
    val isExtension: Boolean = false,
    val kpId: String? = null,
    val kpTitle: String? = null,
)

@Immutable
@Serializable
data class ExamPaper(
    val id: String,
    val title: String,
    val kind: String = "exam",
    val source: String = "",
    val unitId: Int? = null,
    val durationMinutes: Int = 90,
    val questionIds: List<String> = emptyList(),
    val hasImages: Boolean = false,
)

@Immutable
@Serializable
data class ReferenceFile(
    val filename: String,
    val content: String,
)

@Immutable
@Serializable
data class CodingLab(
    val id: String,
    val unitId: Int,
    val title: String,
    val sourceType: String = "unit_lab",
    val sourceQuestionId: String? = null,
    val mode: String = "console_oop",
    val prompt: String = "",
    val mainClass: String = "Main",
    val referenceFiles: List<ReferenceFile> = emptyList(),
    val solutionCode: String = "",
    val skeletonCode: String = "",
    val parsons: ParsonsData? = null,
    val stdin: String = "",
    val expectedContains: List<String> = emptyList(),
    val images: List<String> = emptyList(),
    val xp: Int = 100,
    val isExtension: Boolean = false,
)
