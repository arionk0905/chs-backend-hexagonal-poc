package com.chs.channel.multiplication.domain;

public record Question(int questionId, int left, int right) {
    public Question {
        if (questionId < 1 || questionId > 5 || left < 2 || left > 9 || right < 1 || right > 9) {
            throw new IllegalArgumentException("Invalid question");
        }
    }
    public boolean matches(int answer) {
        return left * right == answer;
    }
}
