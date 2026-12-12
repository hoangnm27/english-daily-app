package com.hoangnm27.englishdaily.pron

/** Display and coaching text for ARPAbet phones: IPA symbol, example word, and a tip for Vietnamese speakers. */
object Arpabet {
    val IPA = mapOf(
        "AA" to "ɑː", "AE" to "æ", "AH" to "ʌ", "AO" to "ɔː", "AW" to "aʊ", "AY" to "aɪ", "EH" to "e", "ER" to "ɜː",
        "EY" to "eɪ", "IH" to "ɪ", "IY" to "iː", "OW" to "əʊ", "OY" to "ɔɪ", "UH" to "ʊ", "UW" to "uː",
        "B" to "b", "CH" to "tʃ", "D" to "d", "DH" to "ð", "F" to "f", "G" to "ɡ", "HH" to "h", "JH" to "dʒ",
        "K" to "k", "L" to "l", "M" to "m", "N" to "n", "NG" to "ŋ", "P" to "p", "R" to "r", "S" to "s",
        "SH" to "ʃ", "T" to "t", "TH" to "θ", "V" to "v", "W" to "w", "Y" to "j", "Z" to "z", "ZH" to "ʒ",
    )

    fun ipa(phone: String) = IPA[phone] ?: phone.lowercase()

    /**
     * IPA for one dictionary pronunciation with stress digits (CMUdict is American). With [uk], R after a
     * vowel is dropped and GOAT is shown as /əʊ/, as British dictionaries do; unstressed vowels become weak.
     */
    fun display(stressed: List<String>, uk: Boolean): String = buildString {
        stressed.forEachIndexed { i, tok ->
            val base = tok.trimEnd('0', '1', '2')
            val unstressed = tok.endsWith("0")
            val prevVowel = stressed.getOrNull(i - 1)?.trimEnd('0', '1', '2') in Judge.VOWELS
            val nextVowel = stressed.getOrNull(i + 1)?.trimEnd('0', '1', '2') in Judge.VOWELS
            append(
                when {
                    base == "R" && uk && prevVowel && !nextVowel -> ""
                    base == "AH" && unstressed -> "ə"
                    base == "ER" && unstressed -> if (uk) "ə" else "ɚ"
                    base == "ER" -> if (uk) "ɜː" else "ɝ"
                    base == "IY" && unstressed -> "i"
                    base == "UW" && unstressed -> "u"
                    base == "OW" && !uk -> "oʊ"
                    else -> ipa(base)
                },
            )
        }
    }

    /** Tip for one phone, depending on where it sits in the word. */
    fun tip(phone: String, wordFinal: Boolean, inCluster: Boolean): String = when {
        phone == "TH" -> "/θ/ (think): đặt đầu lưỡi giữa hai hàm răng rồi thổi hơi ra, không rung cổ. Đừng đọc thành /t/ hay /s/."
        phone == "DH" -> "/ð/ (this): lưỡi giữa hai răng như /θ/ nhưng rung cổ họng. Đừng đọc thành /d/ hay /z/."
        wordFinal && phone in setOf("T", "D", "K", "G", "P", "B") ->
            "Âm cuối /${ipa(phone)}/: phải nghe được âm này, đặc biệt trước một nguyên âm (\"bag of\"). Người Việt hay nuốt mất."
        wordFinal && phone in setOf("S", "Z") -> "Âm cuối /${ipa(phone)}/ (số nhiều, he works): kéo dài tiếng xì rõ, đừng bỏ."
        wordFinal && phone == "L" -> "/l/ cuối (call, feel): cuối từ phải chạm đầu lưỡi lên lợi trên, đừng biến thành \"u\"."
        phone == "V" -> "/v/ (very): răng trên chạm môi dưới và rung, khác /b/ hai môi chạm nhau."
        phone == "F" -> "/f/ (fan): răng trên chạm môi dưới và thổi hơi, không rung."
        phone == "R" -> "/r/ (right): cong lưỡi về sau, không chạm vòm miệng, khác /l/ và không rung như \"r\" tiếng Việt."
        phone == "SH" -> "/ʃ/ (she): chu môi ra, tiếng xì sâu hơn /s/."
        phone == "S" -> "/s/ (see): đầu lưỡi sau răng trên, xì hơi mỏng, đừng chu môi thành /ʃ/."
        phone == "Z" -> "/z/ (zoo): như /s/ nhưng rung cổ họng."
        phone == "CH" -> "/tʃ/ (check): bật mạnh, chu môi, khác \"ch\" tiếng Việt nhẹ."
        phone == "JH" -> "/dʒ/ (job): như /tʃ/ nhưng rung, đừng đọc thành \"gi\" hay /z/."
        phone == "ZH" -> "/ʒ/ (usually): như /ʃ/ nhưng rung."
        phone == "P" -> "/p/ (pay): bật hơi mạnh ở đầu từ, đặt tờ giấy trước miệng phải thấy rung."
        phone == "NG" -> "/ŋ/ (sing): kết thúc bằng mũi, không thêm /g/ ở cuối."
        phone == "HH" -> "/h/ (help): thở hơi nhẹ, đừng bỏ."
        inCluster -> "Cụm phụ âm có /${ipa(phone)}/: đọc liền các phụ âm, không chèn nguyên âm \"ơ\" vào giữa."
        phone == "IY" -> "/iː/ (sheep): kéo dài, miệng cười."
        phone == "IH" -> "/ɪ/ (ship): ngắn và thả lỏng, không kéo dài như /iː/."
        phone == "AE" -> "/æ/ (bad): mở miệng rộng, giữa \"a\" và \"e\"."
        phone == "EH" -> "/e/ (bed): miệng mở vừa, ngắn."
        phone == "UW" -> "/uː/ (food): tròn môi, kéo dài."
        phone == "UH" -> "/ʊ/ (book): ngắn, môi tròn nhẹ."
        phone == "ER" -> "/ɜː/ (work): giữ lưỡi ở giữa miệng, không đọc thành \"ơ\" ngắn."
        phone == "OW" -> "/əʊ/ (go): hai âm trượt từ \"ơ\" sang \"u\"."
        phone == "EY" -> "/eɪ/ (day): trượt từ \"e\" sang \"i\", đừng đọc phẳng thành \"ê\"."
        phone == "AY" -> "/aɪ/ (my): trượt từ \"a\" sang \"i\"."
        phone == "OY" -> "/ɔɪ/ (toy): trượt từ \"o\" sang \"i\", phần \"o\" dài hơn."
        phone == "AW" -> "/aʊ/ (now): trượt từ \"a\" sang \"u\", tròn môi ở cuối."
        phone == "AA" -> "/ɑː/ (car): mở miệng rộng, kéo dài, lưỡi hạ thấp."
        phone == "AO" -> "/ɔː/ (call): tròn môi, kéo dài."
        phone == "AH" -> "/ʌ/ (cup): ngắn, miệng mở vừa, giống \"ă\"."
        else -> "/${ipa(phone)}/: nghe mẫu và nói chậm lại âm này."
    }

    private val CONSONANTS = IPA.keys - Judge.VOWELS

    fun isConsonant(phone: String) = phone in CONSONANTS
}
