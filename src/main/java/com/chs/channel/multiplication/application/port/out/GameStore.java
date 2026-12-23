package com.chs.channel.multiplication.application.port.out;

import com.chs.channel.multiplication.domain.Game;
import java.util.UUID;
import java.util.function.UnaryOperator;

public interface GameStore {
    void create(Game game);
    // Apply at most one state transition against the latest unexpired game, atomically.
    Game update(UUID id, UnaryOperator<Game> change);
    void removeExpired();
}
