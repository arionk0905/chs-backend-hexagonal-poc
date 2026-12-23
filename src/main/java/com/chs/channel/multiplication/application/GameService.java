package com.chs.channel.multiplication.application;

import com.chs.channel.multiplication.application.port.in.StartGameUseCase;
import com.chs.channel.multiplication.application.port.in.SubmitAnswerUseCase;
import com.chs.channel.multiplication.application.port.out.GameStore;
import com.chs.channel.multiplication.domain.AnswerResult;
import com.chs.channel.multiplication.domain.Game;
import com.chs.channel.multiplication.domain.GameFailure;
import com.chs.channel.multiplication.domain.Question;
import java.time.Clock;
import java.util.ArrayList;
import java.util.UUID;
import java.util.random.RandomGenerator;

public final class GameService implements StartGameUseCase, SubmitAnswerUseCase {
    private final GameStore store;
    private final Clock clock;
    private final RandomGenerator random;

    public GameService(GameStore store, Clock clock, RandomGenerator random) {
        this.store = store; this.clock = clock; this.random = random;
    }

    @Override
    public StartedGame start() {
        var candidate = new ArrayList<Integer>(72);
        for (int i = 0; i < 72; i++) candidate.add(i);
        var questions = new ArrayList<Question>(5);
        synchronized (random) {
            for (int i = 0; i < 5; i++) {
                int pair = candidate.remove(random.nextInt(candidate.size()));
                questions.add(new Question(i + 1, 2 + pair / 9, 1 + pair % 9));
            }
        }
        Game game = Game.start(UUID.randomUUID(), questions, clock.instant());
        store.create(game);
        return new StartedGame(game.id(), game.status(), game.totalQuestions(), game.score(), game.currentQuestion());
    }

    @Override
    public AnswerResult submit(UUID gameId, int questionId, int answer) {
        if (gameId == null || questionId < 1 || questionId > 5) {
            throw new GameFailure(GameFailure.Code.INVALID_REQUEST);
        }
        return store.update(gameId, game -> game.submit(questionId, answer, clock.instant())).result(questionId);
    }
}
