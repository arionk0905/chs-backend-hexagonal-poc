package com.chs.channel.multiplication.domain;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class Game {
    public enum Status { IN_PROGRESS, COMPLETED }
    private final UUID id;
    private final List<Question> questions;
    private final int answeredCount;
    private final int score;
    private final Map<Integer, AnswerResult> answers;
    private final Instant lastAccessAt;

    private Game(UUID id, List<Question> questions, int answeredCount, int score,
                 Map<Integer, AnswerResult> answers, Instant lastAccessAt) {
        this.id = id;
        this.questions = List.copyOf(questions);
        this.answeredCount = answeredCount;
        this.score = score;
        this.answers = Map.copyOf(answers);
        this.lastAccessAt = lastAccessAt;
    }

    public static Game start(UUID id, List<Question> questions, Instant now) {
        if (questions.size() != 5) throw new IllegalArgumentException("Expected five questions");
        var pairs = new java.util.HashSet<Integer>();
        for (int i = 0; i < questions.size(); i++) {
            var q = questions.get(i);
            if (q.questionId() != i + 1 || !pairs.add(q.left() * 10 + q.right())) {
                throw new IllegalArgumentException("Duplicate or unordered questions");
            }
        }
        return new Game(id, questions, 0, 0, Map.of(), now);
    }

    public Game submit(int questionId, int answer, Instant now) {
        if (questionId < 1 || questionId > 5) throw new GameFailure(GameFailure.Code.INVALID_REQUEST);
        if (answers.containsKey(questionId)) return this;
        if (status() == Status.COMPLETED || questionId != answeredCount + 1) {
            throw new GameFailure(GameFailure.Code.QUESTION_OUT_OF_ORDER);
        }
        boolean correct = currentQuestion().matches(answer);
        int nextCount = answeredCount + 1;
        int nextScore = score + (correct ? 20 : 0);
        Status nextStatus = nextCount == 5 ? Status.COMPLETED : Status.IN_PROGRESS;
        Question next = nextCount == 5 ? null : questions.get(nextCount);
        var snapshot = new AnswerResult(id, questionId, correct, nextScore, nextCount, nextStatus, next);
        var nextAnswers = new HashMap<>(answers);
        nextAnswers.put(questionId, snapshot);
        return new Game(id, questions, nextCount, nextScore, nextAnswers, now);
    }

    public UUID id() { return id; }
    public int score() { return score; }
    public int answeredCount() { return answeredCount; }
    public int totalQuestions() { return questions.size(); }
    public Instant lastAccessAt() { return lastAccessAt; }
    public Status status() { return answeredCount == 5 ? Status.COMPLETED : Status.IN_PROGRESS; }
    public Question currentQuestion() { return answeredCount == 5 ? null : questions.get(answeredCount); }
    public AnswerResult result(int questionId) { return answers.get(questionId); }
}
