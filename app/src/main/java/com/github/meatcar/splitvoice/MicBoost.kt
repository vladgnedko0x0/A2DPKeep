package com.github.meatcar.splitvoice

import android.annotation.SuppressLint
import android.media.MediaRecorder
import android.media.audiofx.AudioEffect

/**
 * Dołącza systemową automatyczną regulację wzmocnienia (AGC) do mikrofonu rozmów głosowych.
 * Android dodaje efekt dopiero przy starcie nagrywania, więc zmiana działa od następnej rozmowy.
 */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi", "SoonBlockedPrivateApi", "BlockedPrivateApi")
class MicBoost {
    private var effect: Any? = null
    private var id = 0

    fun set(on: Boolean) {
        if (on == (effect != null)) return
        if (on) add() else remove()
    }

    private fun add() {
        check(AudioEffect.queryEffects().any { it.type == AudioEffect.EFFECT_TYPE_AGC }) {
            "This phone has no system mic gain control."
        }
        val type = Class.forName(EFFECT)
        // Konstruktor wymaga nazwy pakietu procesu, której proces powłoki może nie mieć; stąd obiekt bez konstruktora.
        val unsafe = Class.forName("sun.misc.Unsafe")
        val instance = unsafe.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
        val created = checkNotNull(unsafe.getMethod("allocateInstance", Class::class.java).invoke(instance, type))
        val ids = IntArray(1)
        val result = type.getDeclaredMethod("native_setup", String::class.java, String::class.java, Int::class.java,
            Int::class.java, String::class.java, IntArray::class.java).apply { isAccessible = true }
            .invoke(created, AudioEffect.EFFECT_TYPE_AGC.toString(), ANY_IMPLEMENTATION, 0,
                MediaRecorder.AudioSource.VOICE_COMMUNICATION, "com.android.shell", ids) as Int
        check(result == AudioEffect.SUCCESS) { "Android refused the mic boost (error $result)." }
        id = ids[0]
        effect = created
    }

    private fun remove() {
        val created = effect ?: return
        effect = null
        created.javaClass.getDeclaredMethod("native_release", Int::class.java).apply { isAccessible = true }
            .invoke(created, id)
    }

    private companion object {
        const val EFFECT = "android.media.audiofx.SourceDefaultEffect"
        const val ANY_IMPLEMENTATION = "ec7178ec-e5e1-4432-a3f4-4657e6795210"
    }
}
