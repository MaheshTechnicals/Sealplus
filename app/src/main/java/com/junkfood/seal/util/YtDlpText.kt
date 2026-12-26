package com.junkfood.seal.util

/** Checks text that the user types for yt-dlp. A mistake in it would make every download fail. */
internal object YtDlpText {

    private val sortingField = Regex("""\s*(\+?[a-zA-Z0-9_]+([~:].*?)?)?\s*""")

    /** "-S res:1080" -> "res:1080". People copy it from a command. */
    fun sortingFields(text: String): String =
        text.trim().removePrefix("--format-sort").removePrefix("-S").trim().trim('"', '\'', ',', ' ')

    fun isSortingValid(text: String): Boolean =
        sortingFields(text).split(',').all { sortingField.matches(it) }

    private val templateField = Regex("""%\([^)]+\)[-#0-9.]*[a-zA-Z]""")

    /** Each "%(" needs its field, a closing bracket and a letter for the kind of value. */
    fun isTemplateValid(text: String): Boolean =
        text.contains("%(title") && !text.replace(templateField, "").contains("%(")

    fun isSubtitleLanguageValid(text: String): Boolean =
        text.split(',').all { language ->
            runCatching { Regex(language.trim().removePrefix("-")) }.isSuccess
        }

    /** All categories that can be removed. "poi_highlight" and "chapter" can only be marked. */
    val sponsorBlockCategories =
        listOf(
            "sponsor", "intro", "outro", "selfpromo", "preview", "filler", "interaction",
            "music_offtopic", "hook",
        )

    /** Leaves out everything that yt-dlp does not know. */
    fun sponsorBlockCategories(text: String): String =
        text
            .split(',')
            .map { it.trim().lowercase() }
            .filter { it.removePrefix("-") in sponsorBlockCategories + listOf("all", "default") }
            .joinToString(separator = ",")
            .ifEmpty { "default" }
}
