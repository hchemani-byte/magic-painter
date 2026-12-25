package com.example.ar

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * محرك النطق الصوتي باللغة العربية باستخدام Android TextToSpeech.
 * ينطق اسم الشكل فور التعرّف عليه بطريقة واضحة وودّية، مع معالجة آمنة في حال عدم تثبيت حزمة الصوت العربية.
 */
class ArabicSpeechManager(context: Context) : TextToSpeech.OnInitListener {

    @Volatile
    var voiceEnabled: Boolean = true

    @Volatile
    private var isReady: Boolean = false

    @Volatile
    private var isArabicAvailable: Boolean = false

    private var pendingUtterance: String? = null
    private var tts: TextToSpeech? = null

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext, this)
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            isReady = false
            return
        }
        val engine = tts ?: return
        val candidateLocales = listOf(
            Locale.forLanguageTag("ar-SA"),
            Locale.forLanguageTag("ar-EG"),
            Locale.forLanguageTag("ar-DZ"),
            Locale.forLanguageTag("ar"),
        )
        var chosen: Locale? = null
        for (loc in candidateLocales) {
            val res = engine.setLanguage(loc)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                chosen = loc
                break
            }
        }
        if (chosen != null) {
            engine.setSpeechRate(0.95f)
            engine.setPitch(1.06f)
            isArabicAvailable = true
        } else {
            isArabicAvailable = false
        }
        isReady = true

        val pending = pendingUtterance
        pendingUtterance = null
        if (!pending.isNullOrBlank() && voiceEnabled && isArabicAvailable) {
            speakInternal(pending)
        }
    }

    fun speakShapeName(
        shapeLabelArabic: String,
        withPrefix: Boolean = true,
        includeGreeting: Boolean = false,
    ) {
        if (!voiceEnabled || shapeLabelArabic.isBlank()) return
        val phrase = when {
            includeGreeting -> "مرحباً بك يا صديقي! أنا $shapeLabelArabic"
            withPrefix -> "رائع! تعرفت عليه، إنه $shapeLabelArabic"
            else -> shapeLabelArabic
        }
        if (!isReady) {
            pendingUtterance = phrase
            return
        }
        if (!isArabicAvailable) return
        speakInternal(phrase)
    }

    fun speakText(text: String) {
        if (!voiceEnabled || text.isBlank()) return
        if (!isReady) {
            pendingUtterance = text
            return
        }
        if (!isArabicAvailable) return
        speakInternal(text)
    }

    private fun speakInternal(text: String) {
        runCatching {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "airdraw_${System.currentTimeMillis()}")
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
    }
}
