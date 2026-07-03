package com.careeros.global.ai;

import java.util.Collections;
import java.util.List;

public class StubEmbeddingClient implements EmbeddingClient {

    private static final int DIMS = 1024;

    @Override
    public List<Double> embed(String text) {
        return Collections.nCopies(DIMS, 0.0);
    }
}
