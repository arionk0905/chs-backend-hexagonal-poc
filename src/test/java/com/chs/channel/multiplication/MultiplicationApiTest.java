package com.chs.channel.multiplication;

import com.chs.channel.multiplication.adapter.in.web.GameController;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MultiplicationApiTest {
    static final String PATH = "/api/v1/multiplication/games";

    @Test void startsGradesAndFinishesWithOnlyNextQuestion() throws Exception {
        var f = MultiplicationCoreChecks.fixture(1000);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new GameController(f.service(), f.service())).build();
        var mapper = JsonMapper.builder().build();
        var start = mvc.perform(post(PATH)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.score").value(0)).andExpect(jsonPath("$.totalQuestions").value(5))
                .andExpect(jsonPath("$.questions").doesNotExist()).andExpect(jsonPath("$.currentQuestion.answer").doesNotExist())
                .andReturn().getResponse();
        var root = mapper.readTree(start.getContentAsByteArray());
        var id = root.path("gameId").asString();
        var q = root.path("currentQuestion");
        for (int i=1; i<=5; i++) {
            int answer = i <= 3 ? q.path("left").asInt() * q.path("right").asInt() : -1;
            String body = "{\"questionId\":" + i + ",\"answer\":" + answer + "}";
            var response = mvc.perform(post(PATH + "/" + id + "/answers").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.answeredCount").value(i))
                    .andExpect(jsonPath("$.score").value(Math.min(i, 3)*20))
                    .andExpect(jsonPath("$.correct").value(i <= 3))
                    .andExpect(jsonPath("$.status").value(i == 5 ? "COMPLETED" : "IN_PROGRESS"))
                    .andReturn().getResponse();
            var result = mapper.readTree(response.getContentAsByteArray());
            q = result.path("nextQuestion");
            if (i == 5) org.junit.jupiter.api.Assertions.assertTrue(q.isNull());
            else org.junit.jupiter.api.Assertions.assertEquals(i + 1, q.path("questionId").asInt());
        }
    }
    @Test void rejectsMalformedAndOutOfOrderAndReplaysFirstResponse() throws Exception {
        var f = MultiplicationCoreChecks.fixture(1000);
        var mvc = MockMvcBuilders.standaloneSetup(new GameController(f.service(), f.service())).build();
        var game = f.service().start();
        String path = PATH + "/" + game.gameId() + "/answers";
        for (String invalid : new String[]{"{}", "{\"questionId\":1,\"answer\":1.5}",
                "{\"questionId\":1,\"answer\":\"6\"}", "{\"questionId\":1,\"answer\":2147483648}", "{"}) {
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(invalid))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"));
        }
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{\"questionId\":2,\"answer\":0}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("QUESTION_OUT_OF_ORDER"));
        mvc.perform(post(PATH + "/" + UUID.randomUUID() + "/answers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"questionId\":1,\"answer\":0}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value("GAME_NOT_FOUND"));
        int answer = MultiplicationCoreChecks.correct(game.currentQuestion());
        var first = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                .content("{\"questionId\":1,\"answer\":" + answer + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.score").value(20)).andReturn().getResponse();
        var replay = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                .content("{\"questionId\":1,\"answer\":-1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.score").value(20)).andReturn().getResponse();
        org.junit.jupiter.api.Assertions.assertEquals(first.getContentAsString(), replay.getContentAsString());
    }
    @Test void capacityUsesProblemDetail() throws Exception {
        var f = MultiplicationCoreChecks.fixture(1);
        var mvc = MockMvcBuilders.standaloneSetup(new GameController(f.service(), f.service())).build();
        mvc.perform(post(PATH)).andExpect(status().isCreated());
        mvc.perform(post(PATH)).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("GAME_CAPACITY_EXCEEDED"));
    }
}
