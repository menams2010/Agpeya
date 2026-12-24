package com.mina.agpeya.domain

/** Text folded for search: lower case, no Arabic diacritics or tatweel, one form of alef, yeh and teh marbuta. */
fun normalizeSearch(text: String): String {
    val out = StringBuilder(text.length)
    for (c in text.lowercase()) {
        when (c) {
            in 'ً'..'ْ', 'ٰ', 'ـ' -> Unit
            'أ', 'إ', 'آ', 'ٱ' -> out.append('ا')
            'ى' -> out.append('ي')
            'ة' -> out.append('ه')
            else -> out.append(c)
        }
    }
    return out.toString().replace(Regex("\\s+"), " ").trim()
}
