package dev.marlschu.klartext

/**
 * Prompt templates for the popup actions. Each action feeds the selected text
 * into the same local model with a different instruction.
 */
object Prompts {

    enum class Action(val label: String) {
        TRANSLATE("Translate"),
        FIX("Fix grammar & punctuation"),
        EXPLAIN("Explain"),
        REWRITE("Rephrase"),
    }

    fun prompt(action: Action, text: String, language: String): String {
        val trimmed = text.trim()
        return when (action) {
            Action.TRANSLATE -> """
                Translate the following text into $language.
                Output ONLY the translation, nothing else. Do not add comments.
                Preserve tone and formatting.

                Text:
                $trimmed
            """.trimIndent()

            Action.FIX -> """
                Correct spelling, grammar and punctuation of the following text.
                Keep the original language and meaning. Output ONLY the corrected
                text, nothing else. Pay special attention to commas and
                sentence punctuation.

                Text:
                $trimmed
            """.trimIndent()

            Action.EXPLAIN -> """
                Explain the meaning of the following text in $language.
                If it is a single word, explain the word and how it is used.
                Be brief and clear, use at most a few sentences.

                Text:
                $trimmed
            """.trimIndent()

            Action.REWRITE -> """
                Rewrite the following text so it reads naturally and clearly.
                Keep the original language and meaning. Output ONLY the
                rewritten text.

                Text:
                $trimmed
            """.trimIndent()
        }
    }
}
