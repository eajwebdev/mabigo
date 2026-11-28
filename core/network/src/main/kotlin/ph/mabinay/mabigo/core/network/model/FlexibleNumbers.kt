package ph.mabinay.mabigo.core.network.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.jsonPrimitive

/**
 * Laravel may send decimals as numbers (`45.5`) or strings (`"45.50"`), depending on the cast.
 * These serializers accept both so a backend cast change never crashes the app.
 */
object FlexibleDouble : KSerializer<Double> {
    override val descriptor = PrimitiveSerialDescriptor("FlexibleDouble", PrimitiveKind.DOUBLE)

    override fun deserialize(decoder: Decoder): Double {
        if (decoder !is JsonDecoder) return decoder.decodeDouble()
        val content = decoder.decodeJsonElement().jsonPrimitive.content
        return content.toDoubleOrNull() ?: throw IllegalArgumentException("Not a number: $content")
    }

    override fun serialize(encoder: Encoder, value: Double) = encoder.encodeDouble(value)
}

object FlexibleInt : KSerializer<Int> {
    override val descriptor = PrimitiveSerialDescriptor("FlexibleInt", PrimitiveKind.INT)

    override fun deserialize(decoder: Decoder): Int {
        if (decoder !is JsonDecoder) return decoder.decodeInt()
        val content = decoder.decodeJsonElement().jsonPrimitive.content
        return content.toDoubleOrNull()?.toInt() ?: throw IllegalArgumentException("Not a number: $content")
    }

    override fun serialize(encoder: Encoder, value: Int) = encoder.encodeInt(value)
}
