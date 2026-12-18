package com.v2ray.ang.util

import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import com.google.gson.JsonSerializationContext
import com.google.gson.JsonSerializer
import com.google.gson.Strictness
import com.google.gson.ToNumberPolicy
import com.google.gson.reflect.TypeToken
import com.google.gson.stream.JsonReader
import com.v2ray.ang.AppConfig
import java.io.StringReader
import java.lang.reflect.Type

object JsonUtil {
    private val gson = GsonBuilder()
        .setStrictness(Strictness.LENIENT)
        .create()

    /**
     * Strips UTF-8 BOM, C/C++ style comments (`//` and block comments), and trailing commas
     * outside quoted strings so desktop/fork JSONC configs parse cleanly.
     */
    internal fun sanitizeJson(src: String): String {
        val text = src.removePrefix("\uFEFF")
        val noComments = StringBuilder(text.length)
        var i = 0
        var inString = false
        var escaped = false

        while (i < text.length) {
            val c = text[i]
            if (inString) {
                noComments.append(c)
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
                i++
                continue
            }

            if (c == '"') {
                inString = true
                noComments.append(c)
                i++
            } else if (c == '/' && i + 1 < text.length && text[i + 1] == '/') {
                i += 2
                while (i < text.length && text[i] != '\n' && text[i] != '\r') {
                    i++
                }
            } else if (c == '/' && i + 1 < text.length && text[i + 1] == '*') {
                i += 2
                while (i + 1 < text.length && !(text[i] == '*' && text[i + 1] == '/')) {
                    if (text[i] == '\n' || text[i] == '\r') {
                        noComments.append(text[i])
                    }
                    i++
                }
                if (i + 1 < text.length) {
                    i += 2
                } else {
                    i = text.length
                }
            } else {
                noComments.append(c)
                i++
            }
        }

        // Second pass: remove trailing commas before '}' or ']' outside quoted strings
        val cleaned = StringBuilder(noComments.length)
        inString = false
        escaped = false
        i = 0
        while (i < noComments.length) {
            val c = noComments[i]
            if (inString) {
                cleaned.append(c)
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
                i++
                continue
            }
            if (c == '"') {
                inString = true
                cleaned.append(c)
                i++
            } else if (c == ',') {
                var j = i + 1
                while (j < noComments.length && noComments[j].isWhitespace()) {
                    j++
                }
                if (j < noComments.length && (noComments[j] == '}' || noComments[j] == ']')) {
                    i++
                } else {
                    cleaned.append(c)
                    i++
                }
            } else {
                cleaned.append(c)
                i++
            }
        }
        return cleaned.toString()
    }

    /**
     * Converts an object to its JSON representation.
     *
     * @param src The object to convert.
     * @return The JSON representation of the object.
     */
    fun toJson(src: Any?): String {
        return gson.toJson(src)
    }

    /**
     * Parses a JSON string into an object of the specified class.
     *
     * @param src The JSON string to parse.
     * @param cls The class of the object to parse into.
     * @return The parsed object.
     */
    fun <T> fromJson(src: String, cls: Class<T>): T? {
        return gson.fromJson(sanitizeJson(src), cls)
    }

    /**
     * Safely parses a JSON string into an object of the specified class.
     * Returns null if parsing fails instead of throwing an exception.
     *
     * @param src The JSON string to parse.
     * @param cls The class of the object to parse into.
     * @return The parsed object, or null if parsing fails.
     */
    fun <T> fromJsonSafe(src: String, cls: Class<T>): T? {
        return try {
            gson.fromJson(sanitizeJson(src), cls)
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to parse JSON", e)
            null
        }
    }

    /**
     * Converts an object to its pretty-printed JSON representation.
     *
     * @param src The object to convert.
     * @return The pretty-printed JSON representation of the object, or null if the object is null.
     */
    fun toJsonPretty(src: Any?): String? {
        if (src == null)
            return null
        val gsonPre = GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .setObjectToNumberStrategy(ToNumberPolicy.LONG_OR_DOUBLE)
            .registerTypeAdapter( // custom serializer is needed here since JSON by default parse number as Double, core will fail to start
                object : TypeToken<Double>() {}.type,
                JsonSerializer { src: Double?, _: Type?, _: JsonSerializationContext? ->
                    when (src) {
                        null -> null
                        src.toLong().toDouble() -> JsonPrimitive(src.toLong())
                        else -> JsonPrimitive(src)
                    }
                }
            )
            .create()
        return gsonPre.toJson(src)
    }

    /**
     * Parses a JSON string into any JsonElement (object or array), tolerating JSONC and BOM.
     */
    fun parseElement(src: String?): JsonElement? {
        if (src.isNullOrBlank()) return null
        return try {
            val reader = JsonReader(StringReader(sanitizeJson(src))).apply {
                strictness = Strictness.LENIENT
            }
            JsonParser.parseReader(reader)
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to parse JSON element", e)
            null
        }
    }

    /**
     * Parses a JSON string into a JsonObject.
     *
     * @param src The JSON string to parse.
     * @return The parsed JsonObject, or null if parsing fails.
     */
    fun parseString(src: String?): JsonObject? {
        val element = parseElement(src) ?: return null
        return if (element.isJsonObject) element.asJsonObject else null
    }

    fun parseHeadersToMap(headersJson: String?): Map<String, String> {
        val headerMap = mutableMapOf<String, String>()
        val jsonObject = parseString(headersJson) ?: return headerMap
        try {
            for ((key, jsonElement) in jsonObject.entrySet()) {
                if (key.isNullOrBlank() || jsonElement == null || jsonElement.isJsonNull) {
                    continue
                }
                val value = if (jsonElement.isJsonPrimitive) jsonElement.asString else jsonElement.toString()
                if (value.isNotBlank()) {
                    headerMap[key] = value
                }
            }
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to parse headers JSON", e)
        }
        return headerMap
    }
}