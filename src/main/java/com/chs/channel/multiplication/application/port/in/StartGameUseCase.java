package com.chs.channel.multiplication.application.port.in;

import com.chs.channel.multiplication.domain.Game;
import com.chs.channel.multiplication.domain.Question;
import java.util.UUID;

public interface StartGameUseCase {
    StartedGame start();
    record StartedGame(UUID gameId, Game.Status status, int totalQuestions, int score, Question currentQuestion) {}
}
