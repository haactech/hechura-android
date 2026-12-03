package org.hechura.app.model

import kotlinx.serialization.Serializable

@Serializable
data class CreatePollRequest(val lookIds: List<String>)

@Serializable
data class PollListResponse(val polls: List<LookPoll> = emptyList())

@Serializable
data class LookPoll(
    val id: String,
    val url: String,
    val open: Boolean = true,
    val totalVotes: Int = 0,
    val options: List<LookPollOption> = emptyList(),
    val votes: List<LookPollVote> = emptyList(),
) {
    /** Index of the look most people picked. Null on a tie or without votes. */
    val leader: Int?
        get() {
            if (options.size != 2 || options[0].voteCount == options[1].voteCount) return null
            return if (options[0].voteCount > options[1].voteCount) 0 else 1
        }
}

@Serializable
data class LookPollOption(
    val lookId: String,
    val name: String,
    val imageUrl: String = "",
    val voteCount: Int = 0,
    val reasons: List<LookPollReason> = emptyList(),
)

@Serializable
data class LookPollReason(
    val id: String,
    val label: String,
    val count: Int = 0,
)

@Serializable
data class LookPollVote(
    val choice: Int,
    val voterName: String? = null,
    val comment: String? = null,
    val reasons: List<String> = emptyList(),
)
