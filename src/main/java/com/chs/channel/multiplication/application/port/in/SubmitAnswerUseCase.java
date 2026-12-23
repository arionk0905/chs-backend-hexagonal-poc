package com.chs.channel.multiplication.application.port.in;

import com.chs.channel.multiplication.domain.AnswerResult;
import java.util.UUID;

public interface SubmitAnswerUseCase {
    AnswerResult submit(UUID gameId, int questionId, int answer);
}
