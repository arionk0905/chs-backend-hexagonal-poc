package com.chs.channel.multiplication;

import com.chs.channel.multiplication.adapter.out.memory.InMemoryGameStore;
import com.chs.channel.multiplication.application.GameService;
import com.chs.channel.multiplication.domain.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

final class MultiplicationCoreChecks {
    private static final Duration TTL = Duration.ofMinutes(30);
    static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        public synchronized Instant instant() { return now; }
        synchronized void advance(Duration duration) { now = now.plus(duration); }
    }
    record Fixture(MutableClock clock, InMemoryGameStore store, GameService service) {}
    static Fixture fixture(int capacity) {
        var clock = new MutableClock();
        var store = new InMemoryGameStore(clock, TTL, capacity);
        return new Fixture(clock, store, new GameService(store, clock, new Random(123)));
    }
    static void check(boolean condition) {
        if (!condition) throw new AssertionError("Expectation failed");
    }
    static void expect(GameFailure.Code expected, Runnable operation) {
        try { operation.run(); throw new AssertionError("Expected " + expected); }
        catch (GameFailure failure) { check(failure.code() == expected); }
    }
    static int correct(Question q) { return q.left() * q.right(); }

    static void q01q02q09() {
        var f = fixture(1000);
        var start = f.service.start();
        check(start.status() == Game.Status.IN_PROGRESS && start.score() == 0 && start.totalQuestions() == 5);
        Question q = start.currentQuestion();
        var pairs = new HashSet<String>();
        AnswerResult result = null;
        for (int i=1; i<=5; i++) {
            check(q.questionId() == i && q.left() >= 2 && q.left() <= 9 && q.right() >= 1 && q.right() <= 9);
            check(pairs.add(q.left() + ":" + q.right()));
            result = f.service.submit(start.gameId(), i, i <= 3 ? correct(q) : -1);
            check(result.answeredCount() == i && result.correct() == (i <= 3));
            check(result.score() == Math.min(i, 3) * 20);
            q = result.nextQuestion();
        }
        check(result.status() == Game.Status.COMPLETED && result.score() == 60 && q == null);
        check(f.service.submit(start.gameId(), 5, 0).equals(result));
        var next = f.service.start();
        check(!next.gameId().equals(start.gameId()) && next.score() == 0 && next.currentQuestion().questionId() == 1);
    }
    static void q03() {
        var f = fixture(1000);
        for (int i=0; i<1000; i++) f.service.start();
        expect(GameFailure.Code.GAME_CAPACITY_EXCEEDED, () -> f.service.start());
        f.clock.advance(TTL.minusSeconds(1));
        expect(GameFailure.Code.GAME_CAPACITY_EXCEEDED, () -> f.service.start());
        f.clock.advance(Duration.ofSeconds(1));
        check(f.service.start().score() == 0);
    }
    static void q04q05q10() {
        var f = fixture(1000);
        var start = f.service.start();
        var first = f.service.submit(start.gameId(), 1, correct(start.currentQuestion()));
        check(first.correct() && first.score() == 20 && first.answeredCount() == 1);
        check(f.service.submit(start.gameId(), 1, -1).equals(first));
        var second = f.service.submit(start.gameId(), 2, -1);
        check(!second.correct() && second.score() == 20 && second.answeredCount() == 2);
        check(f.service.submit(start.gameId(), 1, correct(start.currentQuestion())).equals(first));
        var third = f.service.submit(start.gameId(), 3, correct(second.nextQuestion()));
        check(third.score() == 40 && third.answeredCount() == 3);
    }
    static void q06() throws Exception {
        var f = fixture(1000);
        var start = f.service.start();
        var barrier = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            var a = pool.submit(() -> { barrier.await(); return f.service.submit(start.gameId(), 1, correct(start.currentQuestion())); });
            var b = pool.submit(() -> { barrier.await(); return f.service.submit(start.gameId(), 1, -1); });
            var first = a.get(5, TimeUnit.SECONDS);
            check(first.equals(b.get(5, TimeUnit.SECONDS)) && first.answeredCount() == 1 && first.score() <= 20);
            var second = f.service.submit(start.gameId(), 2, correct(first.nextQuestion()));
            check(second.score() == first.score() + 20 && second.answeredCount() == 2);
        } finally { pool.shutdownNow(); }
    }
    static void q07() {
        var f = fixture(1000);
        var start = f.service.start();
        expect(GameFailure.Code.GAME_NOT_FOUND, () -> f.service.submit(UUID.randomUUID(), 1, 1));
        expect(GameFailure.Code.INVALID_REQUEST, () -> f.service.submit(start.gameId(), 0, 1));
        expect(GameFailure.Code.QUESTION_OUT_OF_ORDER, () -> f.service.submit(start.gameId(), 2, 1));
        check(f.service.submit(start.gameId(), 1, correct(start.currentQuestion())).score() == 20);
    }
    static void q08() {
        var f = fixture(1000);
        var start = f.service.start();
        Question q = start.currentQuestion();
        for (int i=1; i<=4; i++) q = f.service.submit(start.gameId(), i, i <= 3 ? correct(q) : -1).nextQuestion();
        var result = f.service.submit(start.gameId(), 5, -1);
        check(!result.correct() && result.status() == Game.Status.COMPLETED && result.score() == 60 &&
                result.answeredCount() == 5 && result.nextQuestion() == null);
        check(f.service.submit(start.gameId(), 5, correct(q)).equals(result));
    }
    static void q11() {
        var f = fixture(1000);
        var a = f.service.start();
        var first = f.service.submit(a.gameId(), 1, correct(a.currentQuestion()));
        f.clock.advance(Duration.ofMinutes(10));
        var b = f.service.start();
        check(!a.gameId().equals(b.gameId()) && b.score() == 0);
        f.clock.advance(Duration.ofMinutes(19));
        check(f.service.submit(a.gameId(), 1, -1).equals(first)); // replay does not refresh expiry
        f.clock.advance(Duration.ofMinutes(1));
        expect(GameFailure.Code.GAME_NOT_FOUND, () -> f.service.submit(a.gameId(), 1, 1));
        check(f.service.submit(b.gameId(), 1, correct(b.currentQuestion())).score() == 20);
        f.clock.advance(TTL);
        f.store.removeExpired();
        expect(GameFailure.Code.GAME_NOT_FOUND, () -> f.service.submit(b.gameId(), 2, 1));
        check(f.service.start().score() == 0);
    }
    public static void main(String[] args) throws Exception {
        q01q02q09(); System.out.println("PASS Q01 Q02 Q09 core");
        q03(); System.out.println("PASS Q03 core");
        q04q05q10(); System.out.println("PASS Q04 Q05 Q10 core");
        q06(); System.out.println("PASS Q06 core");
        q07(); System.out.println("PASS Q07 core (not HTTP)");
        q08(); System.out.println("PASS Q08 core");
        q11(); System.out.println("PASS Q11 core");
    }
}
