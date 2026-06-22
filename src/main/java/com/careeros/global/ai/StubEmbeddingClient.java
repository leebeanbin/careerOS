package com.careeros.global.ai;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
@ConditionalOnMissingBean(EmbeddingClient.class)
public class StubEmbeddingClient implements EmbeddingClient {

    private static final int DIMS = 1536;

    @Override
    public List<Double> embed(String text) {
        return Collections.nCopies(DIMS, 0.0);
    }
}
