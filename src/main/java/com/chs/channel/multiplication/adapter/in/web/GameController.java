package com.chs.channel.multiplication.adapter.in.web;

import com.chs.channel.multiplication.application.port.in.StartGameUseCase;
import com.chs.channel.multiplication.application.port.in.SubmitAnswerUseCase;
import com.chs.channel.multiplication.domain.AnswerResult;
import com.chs.channel.multiplication.domain.GameFailure;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/v1/multiplication/games")
public class GameController {
    private final StartGameUseCase start;
    private final SubmitAnswerUseCase submit;

    public GameController(StartGameUseCase start, SubmitAnswerUseCase submit) {
        this.start = start;
        this.submit = submit;
    }

    @PostMapping
    ResponseEntity<StartGameUseCase.StartedGame> start() {
        return ResponseEntity.status(HttpStatus.CREATED).body(start.start());
    }

    @PostMapping("/{gameId}/answers")
    AnswerResult submit(@PathVariable("gameId") UUID gameId, @RequestBody JsonNode body) {
        if (body == null || !body.isObject()) throw new GameFailure(GameFailure.Code.INVALID_REQUEST);
        return submit.submit(gameId, intField(body, "questionId"), intField(body, "answer"));
    }

    private int intField(JsonNode body, String name) {
        JsonNode node = body.get(name);
        if (node == null || !node.isIntegralNumber() || !node.canConvertToInt()) {
            throw new GameFailure(GameFailure.Code.INVALID_REQUEST);
        }
        return node.asInt();
    }

    @ExceptionHandler(GameFailure.class)
    ProblemDetail gameError(GameFailure failure) {
        HttpStatus status = switch (failure.code()) {
            case INVALID_REQUEST -> HttpStatus.BAD_REQUEST;
            case GAME_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case QUESTION_OUT_OF_ORDER -> HttpStatus.CONFLICT;
            case GAME_CAPACITY_EXCEEDED -> HttpStatus.SERVICE_UNAVAILABLE;
        };
        return problem(status, failure.code().name());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ProblemDetail invalidRequest(Exception ignored) { return problem(HttpStatus.BAD_REQUEST, "INVALID_REQUEST"); }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception ignored) { return problem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR"); }

    private ProblemDetail problem(HttpStatus status, String code) {
        var detail = ProblemDetail.forStatus(status);
        detail.setProperty("errorCode", code);
        return detail;
    }
}
