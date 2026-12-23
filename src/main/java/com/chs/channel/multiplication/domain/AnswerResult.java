package com.chs.channel.multiplication.domain;

import java.util.UUID;

public record AnswerResult(UUID gameId, int questionId, boolean correct, int score,
                           int answeredCount, Game.Status status, Question nextQuestion) {}
