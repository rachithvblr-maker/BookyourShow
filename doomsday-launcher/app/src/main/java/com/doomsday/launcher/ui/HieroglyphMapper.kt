package com.doomsday.launcher.ui

/**
 * Turns words into Egyptian hieroglyph sigils. It is decorative, not a real translation:
 * a few names have chosen signs and every other word always gets the same ones.
 */
object HieroglyphMapper {
    private val SIGNS = intArrayOf(
        0x13080, 0x1308B, 0x1309D, 0x130C0, 0x130ED, 0x1313F, 0x13153, 0x13171, 0x13191, 0x13193,
        0x131A3, 0x131CB, 0x131F3, 0x13216, 0x13219, 0x13250, 0x13283, 0x132AA, 0x132B9, 0x132F4,
        0x132F9, 0x13333, 0x1337F, 0x1339B, 0x133A1, 0x133CF, 0x13362, 0x13254, 0x131BC, 0x13143
    )

    private val NAMED = mapOf(
        "messages" to "𓆓𓌃𓏪",
        "phone" to "𓐍𓂋𓅱",
        "camera" to "𓌳𓄿𓄿",
        "browser" to "𓈙𓅓𓏏",
        "chrome" to "𓈙𓅓𓏏",
        "internet" to "𓈙𓅓𓏏",
        "music" to "𓎛𓄿𓋴𓅓",
        "settings" to "𓏃𓈖𓏏",
        "app drawer" to "𓏏𓍃𓅓",
        "wallpaper" to "𓇋𓂝𓎛",
        "wallpapers" to "𓇋𓂝𓎛",
        "realm switch" to "𓇋𓂝𓎛 ⇄ 𓊹",
        "switch realm" to "𓇋𓂝𓎛 ⇄ 𓊹"
    )

    @Volatile
    var variants: Map<String, Int> = emptyMap()
        set(value) {
            field = value
            cache.clear()
        }

    private val cache = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun translate(text: String): String {
        if (cache.size > 600) cache.clear()
        return cache.getOrPut(text) { convert(text) }
    }

    private fun convert(text: String): String {
        val variant = variants[text] ?: 0
        if (variant == 0) NAMED[text.trim().lowercase()]?.let { return it }
        val out = StringBuilder()
        val word = StringBuilder()
        fun flush() {
            if (word.isEmpty()) return
            val key = word.toString().lowercase()
            out.append(if (variant == 0) NAMED[key] ?: sigils(key, 0) else sigils(key, variant))
            word.setLength(0)
        }
        var i = 0
        while (i < text.length) {
            val point = text.codePointAt(i)
            if (isWord(point)) {
                word.appendCodePoint(point)
            } else {
                flush()
                out.appendCodePoint(point)
            }
            i += Character.charCount(point)
        }
        flush()
        return out.toString()
    }

    private fun isWord(point: Int): Boolean {
        if (point in 0x13000..0x1345F) return false
        val type = Character.getType(point).toByte()
        return Character.isLetter(point) ||
            type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK
    }

    private fun sigils(word: String, variant: Int): String {
        var seed = 1125899906842597L + variant * 7919L
        word.forEach { seed = 31 * seed + it.code }
        val count = when {
            word.length <= 2 -> 1
            word.length <= 5 -> 2
            word.length <= 9 -> 3
            else -> 4
        }
        val out = StringBuilder()
        repeat(count) {
            seed = seed * 6364136223846793005L + 1442695040888963407L
            out.appendCodePoint(SIGNS[((seed ushr 33) % SIGNS.size).toInt()])
        }
        return out.toString()
    }
}
