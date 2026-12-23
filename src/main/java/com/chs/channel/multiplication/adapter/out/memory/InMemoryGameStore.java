package com.chs.channel.multiplication.adapter.out.memory;

import com.chs.channel.multiplication.application.port.out.GameStore;
import com.chs.channel.multiplication.domain.Game;
import com.chs.channel.multiplication.domain.GameFailure;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

public final class InMemoryGameStore implements GameStore {
    private final Map<UUID, Game> games = new HashMap<>();
    private final Clock clock;
    private final Duration ttl;
    private final int capacity;

    public InMemoryGameStore(Clock clock, Duration ttl, int capacity) {
        if (ttl.isZero() || ttl.isNegative() || capacity < 1) throw new IllegalArgumentException();
        this.clock = clock; this.ttl = ttl; this.capacity = capacity;
    }

    @Override
    public synchronized void create(Game game) {
        removeExpiredAt(clock.instant());
        if (games.size() >= capacity) throw new GameFailure(GameFailure.Code.GAME_CAPACITY_EXCEEDED);
        if (games.putIfAbsent(game.id(), game) != null) throw new IllegalStateException("Duplicate game ID");
    }

    @Override
    public synchronized Game update(UUID id, UnaryOperator<Game> change) {
        Instant now = clock.instant();
        Game current = games.get(id);
        if (current == null || expired(current, now)) {
            games.remove(id);
            throw new GameFailure(GameFailure.Code.GAME_NOT_FOUND);
        }
        Game next = change.apply(current);
        games.put(id, next);
        return next;
    }

    @Override
    public synchronized void removeExpired() { removeExpiredAt(clock.instant()); }

    private boolean expired(Game game, Instant now) {
        return !game.lastAccessAt().plus(ttl).isAfter(now);
    }

    private void removeExpiredAt(Instant now) {
        games.values().removeIf(game -> expired(game, now));
    }
}
