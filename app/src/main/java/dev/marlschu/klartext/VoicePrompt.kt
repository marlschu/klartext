package dev.marlschu.klartext

object VoicePrompt {

    fun build(messages: List<VoiceMessage>): String {
        val history = messages.joinToString("\n\n") { message ->
            val speaker = if (message.isUser) "User" else "Assistant"
            "$speaker: ${message.text}"
        }
        return """
            You are klartext. You are a private on-device voice assistant.
            Answer the user's latest message directly and conversationally.
            Use short sentences suitable for text-to-speech.
            Do not claim to have used cloud services or to have access to the screen.

            Conversation:
            $history
        """.trimIndent()
    }
}
