package com.chs.channel.multiplication;

import org.junit.jupiter.api.Test;

class MultiplicationCoreTest {
    @Test void startUniqueQuestionsAndFullGame() { MultiplicationCoreChecks.q01q02q09(); }
    @Test void capacityAndExpiry() { MultiplicationCoreChecks.q03(); }
    @Test void scoringAndReplay() { MultiplicationCoreChecks.q04q05q10(); }
    @Test void concurrentSubmission() throws Exception { MultiplicationCoreChecks.q06(); }
    @Test void invalidUnknownAndFuture() { MultiplicationCoreChecks.q07(); }
    @Test void completion() { MultiplicationCoreChecks.q08(); }
    @Test void isolationAndExpiry() { MultiplicationCoreChecks.q11(); }
}
