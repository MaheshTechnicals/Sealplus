package com.junkfood.seal.util

import kotlin.math.roundToLong
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.serializer

/**
 * Reads what yt-dlp prints. It passes on what more than 1700 sites send, so a value can have another
 * type than usual: the playlists of Niconico have a list of pictures where all others have one. Such
 * a value is converted or left out. It is no reason to refuse the whole video.
 */
@OptIn(ExperimentalSerializationApi::class)
internal object SiteJson {
    private val json = Json {
        ignoreUnknownKeys = true
        // Some sites answer null where a value is expected. The default is used then.
        coerceInputValues = true
    }

    inline fun <reified T> decode(text: String): T = decode(serializer<T>(), text)

    fun <T> decode(type: KSerializer<T>, text: String): T =
        try {
            json.decodeFromString(type, text)
        } catch (error: SerializationException) {
            val fitting = json.parseToJsonElement(text).fitTo(type.descriptor) ?: throw error
            json.decodeFromJsonElement(type, fitting)
        }

    /** Null if nothing of it can be used. */
    private fun JsonElement.fitTo(type: SerialDescriptor): JsonElement? =
        if (this is JsonNull) takeIf { type.isNullable }
        else when (type.kind) {
            StructureKind.CLASS -> (this as? JsonObject)?.fieldsFitTo(type)
            StructureKind.MAP ->
                (this as? JsonObject)?.let { map ->
                    val valueType = type.getElementDescriptor(1)
                    JsonObject(map.mapNotNullValues { it.fitTo(valueType) })
                }
            StructureKind.LIST ->
                (this as? JsonArray)?.let { list ->
                    JsonArray(list.mapNotNull { it.fitTo(type.getElementDescriptor(0)) })
                }
            PrimitiveKind.STRING -> firstPrimitive()?.let { JsonPrimitive(it.content) }
            PrimitiveKind.INT,
            PrimitiveKind.LONG ->
                firstPrimitive()?.doubleOrNull?.let { JsonPrimitive(it.roundToLong()) }
            PrimitiveKind.DOUBLE,
            PrimitiveKind.FLOAT -> firstPrimitive()?.doubleOrNull?.let { JsonPrimitive(it) }
            PrimitiveKind.BOOLEAN -> firstPrimitive()?.booleanOrNull?.let { JsonPrimitive(it) }
            else -> this
        }

    private fun JsonObject.fieldsFitTo(type: SerialDescriptor) =
        JsonObject(
            buildMap {
                for ((name, value) in this@fieldsFitTo) {
                    val index = type.getElementIndex(name)
                    if (index == CompositeDecoder.UNKNOWN_NAME) continue
                    value.fitTo(type.getElementDescriptor(index))?.let { put(name, it) }
                }
            }
        )

    private fun JsonObject.mapNotNullValues(change: (JsonElement) -> JsonElement?) =
        entries.mapNotNull { (key, value) -> change(value)?.let { key to it } }.toMap()

    private fun JsonElement.firstPrimitive(): JsonPrimitive? =
        when (this) {
            is JsonPrimitive -> takeUnless { it is JsonNull }
            is JsonArray -> firstNotNullOfOrNull { it.firstPrimitive() }
            is JsonObject -> null
        }
}
