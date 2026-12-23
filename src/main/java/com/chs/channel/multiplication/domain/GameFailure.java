package com.chs.channel.multiplication.domain;

public final class GameFailure extends RuntimeException {
    public enum Code { INVALID_REQUEST, GAME_NOT_FOUND, QUESTION_OUT_OF_ORDER, GAME_CAPACITY_EXCEEDED }
    private final Code code;
    public GameFailure(Code code) {
        super(code.name());
        this.code = code;
    }
    public Code code() { return code; }
}
