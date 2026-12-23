package com.chs.channel.config;

import com.chs.channel.multiplication.adapter.out.memory.InMemoryGameStore;
import com.chs.channel.multiplication.application.GameService;
import com.chs.channel.multiplication.application.port.out.GameStore;
import java.time.Clock;
import java.time.Duration;
import java.util.Random;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
class MultiplicationConfiguration {
    @Bean
    GameStore multiplicationGameStore() {
        return new InMemoryGameStore(Clock.systemUTC(), Duration.ofMinutes(30), 1_000);
    }

    @Bean
    GameService multiplicationGameService(GameStore store) {
        return new GameService(store, Clock.systemUTC(), new Random());
    }

    @Bean
    GameCleanup multiplicationGameCleanup(GameStore store) {
        return new GameCleanup(store);
    }

    static class GameCleanup {
        private final GameStore store;
        GameCleanup(GameStore store) { this.store = store; }
        @Scheduled(fixedDelay = 60_000)
        public void removeExpired() { store.removeExpired(); }
    }
}
