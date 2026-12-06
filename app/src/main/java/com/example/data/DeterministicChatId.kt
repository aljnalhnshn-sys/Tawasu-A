package com.example.data

object DeterministicChatId {
    private val VALID_UID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

    fun create(uidA: String, uidB: String): String {
        val first = uidA.trim()
        val second = uidB.trim()
        require(first.isNotEmpty() && second.isNotEmpty()) { "Participant UIDs must not be empty." }
        require(VALID_UID_REGEX.matches(first) && VALID_UID_REGEX.matches(second)) {
            "Invalid participant UID format."
        }
        require(first != second) { "Cannot create a direct conversation with yourself." }
        return if (first < second) "${first}_${second}" else "${second}_${first}"
    }

    fun peerUid(participantUids: List<String>, currentUid: String): String {
        return participantUids.firstOrNull { it != currentUid } ?: ""
    }
}
