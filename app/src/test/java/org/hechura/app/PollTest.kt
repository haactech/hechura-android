package org.hechura.app

import org.hechura.app.json.HechuraJson
import org.hechura.app.model.CreatePollRequest
import org.hechura.app.model.LookPoll
import org.hechura.app.model.LookPollOption
import org.hechura.app.model.PollListResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PollTest {
    @Test
    fun createRequestIsSnakeCaseLookIds() {
        val json = HechuraJson.encodeToString(CreatePollRequest.serializer(), CreatePollRequest(listOf("look_1", "look_2")))
        assertEquals("""{"look_ids":["look_1","look_2"]}""", json)
    }

    @Test
    fun leaderIsTheOptionWithMoreVotes() {
        val poll = poll(3, 1)
        assertEquals(0, poll.leader)
        assertEquals(1, poll(1, 4).leader)
        assertNull(poll(2, 2).leader)
    }

    @Test
    fun aListDecodesWhenVotesOmitTheComment() {
        val response = HechuraJson.decodeFromString<PollListResponse>(
            """
            {"polls":[{"id":"p1","url":"https://api.hechura.org/v/p1","open":true,"total_votes":1,
              "options":[
                {"look_id":"a","name":"Lino","image_url":"https://x/a.jpg","vote_count":1,"reasons":[]},
                {"look_id":"b","name":"Olivo","image_url":"https://x/b.jpg","vote_count":0}
              ],
              "votes":[{"choice":0,"reasons":["El color"]}]}]}
            """.trimIndent(),
        )
        assertEquals("https://api.hechura.org/v/p1", response.polls.single().url)
        assertEquals(listOf("El color"), response.polls.single().votes.single().reasons)
        assertNull(response.polls.single().votes.single().comment)
    }

    private fun poll(first: Int, second: Int) = LookPoll(
        id = "p",
        url = "https://example.com/v/p",
        options = listOf(
            LookPollOption("a", "A", voteCount = first),
            LookPollOption("b", "B", voteCount = second),
        ),
    )
}
