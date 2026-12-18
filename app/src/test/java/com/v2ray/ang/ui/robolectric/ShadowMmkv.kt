package com.v2ray.ang.ui.robolectric

import android.app.Application
import android.content.Context
import com.tencent.mmkv.MMKV
import com.tencent.mmkv.MMKVHandler
import com.tencent.mmkv.MMKVLogLevel
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject
import org.robolectric.annotation.Resetter
import org.robolectric.util.ReflectionHelpers
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Bare [Application] subclass for isolated Robolectric Compose UI tests so `AngApplication.onCreate()`
 * native initialization is bypassed when testing individual screens and components.
 */
class RobolectricTestApplication : Application()

/**
 * In-memory Robolectric shadow for [MMKV] allowing full Activity, Settings, and MmkvManager
 * execution in JVM Robolectric tests without loading `libmmkv.so`.
 */
@Implements(MMKV::class)
class ShadowMmkv {

    @RealObject
    private lateinit var realMmkv: MMKV

    private fun store(): ConcurrentHashMap<String, Any?> {
        val id = handleToId[readHandle(realMmkv)] ?: "DEFAULT"
        return idToStore.computeIfAbsent(id) { ConcurrentHashMap() }
    }

    @Implementation
    fun mmapID(): String = handleToId[readHandle(realMmkv)] ?: "DEFAULT"

    @Implementation
    fun lock() = Unit

    @Implementation
    fun unlock() = Unit

    @Implementation
    fun tryLock(): Boolean = true

    @Implementation
    fun decodeString(key: String?): String? =
        if (key == null) null else store()[key] as? String

    @Implementation
    fun decodeString(key: String?, defaultValue: String?): String? =
        if (key == null) defaultValue else (store()[key] as? String) ?: defaultValue

    @Implementation
    fun encode(key: String?, value: String?): Boolean {
        if (key == null) return false
        if (value == null) store().remove(key) else store()[key] = value
        return true
    }

    @Implementation
    fun decodeBool(key: String?): Boolean = decodeBool(key, false)

    @Implementation
    fun decodeBool(key: String?, defaultValue: Boolean): Boolean =
        if (key == null) defaultValue else (store()[key] as? Boolean) ?: defaultValue

    @Implementation
    fun encode(key: String?, value: Boolean): Boolean {
        if (key == null) return false
        store()[key] = value
        return true
    }

    @Implementation
    fun decodeInt(key: String?): Int = decodeInt(key, 0)

    @Implementation
    fun decodeInt(key: String?, defaultValue: Int): Int =
        if (key == null) defaultValue else (store()[key] as? Int) ?: defaultValue

    @Implementation
    fun encode(key: String?, value: Int): Boolean {
        if (key == null) return false
        store()[key] = value
        return true
    }

    @Implementation
    fun decodeLong(key: String?): Long = decodeLong(key, 0L)

    @Implementation
    fun decodeLong(key: String?, defaultValue: Long): Long =
        if (key == null) defaultValue else (store()[key] as? Long) ?: defaultValue

    @Implementation
    fun encode(key: String?, value: Long): Boolean {
        if (key == null) return false
        store()[key] = value
        return true
    }

    @Implementation
    fun containsKey(key: String?): Boolean = key != null && store().containsKey(key)

    @Implementation
    fun allKeys(): Array<String> = store().keys.toTypedArray()

    @Implementation
    fun removeValueForKey(key: String?) {
        if (key != null) store().remove(key)
    }

    @Implementation
    fun removeValuesForKeys(arrKeys: Array<String>?) {
        arrKeys?.forEach { store().remove(it) }
    }

    @Implementation
    fun remove(key: String?): android.content.SharedPreferences.Editor {
        if (key != null) store().remove(key)
        return realMmkv
    }

    @Implementation
    fun clearAll() {
        store().clear()
    }

    companion object {
        private val nextHandle = AtomicLong(1L)
        private val idToInstance = ConcurrentHashMap<String, MMKV>()
        private val handleToId = ConcurrentHashMap<Long, String>()
        private val idToStore = ConcurrentHashMap<String, ConcurrentHashMap<String, Any?>>()

        private fun readHandle(mmkv: MMKV): Long =
            ReflectionHelpers.getField<Long>(mmkv, "nativeHandle") ?: 0L

        @JvmStatic
        @Resetter
        fun reset() {
            idToStore.clear()
        }

        @JvmStatic
        @Implementation
        fun initialize(context: Context?): String = context?.filesDir?.absolutePath.orEmpty()

        @JvmStatic
        @Implementation
        fun initialize(
            context: Context?,
            rootDir: String?,
            loader: MMKV.LibLoader?,
            logLevel: MMKVLogLevel?,
            handler: MMKVHandler?,
        ): String = rootDir.orEmpty()

        @JvmStatic
        @Implementation
        fun mmkvWithID(mmapID: String?): MMKV = getOrCreate(mmapID ?: "DEFAULT")

        @JvmStatic
        @Implementation
        fun mmkvWithID(mmapID: String?, mode: Int): MMKV = getOrCreate(mmapID ?: "DEFAULT")

        @JvmStatic
        @Implementation
        fun defaultMMKV(): MMKV = getOrCreate("mmkv.default")

        private fun getOrCreate(id: String): MMKV = idToInstance.computeIfAbsent(id) {
            val handle = nextHandle.getAndIncrement()
            handleToId[handle] = id
            ReflectionHelpers.callConstructor(
                MMKV::class.java,
                ReflectionHelpers.ClassParameter.from(Long::class.javaPrimitiveType, handle),
            )
        }
    }
}
