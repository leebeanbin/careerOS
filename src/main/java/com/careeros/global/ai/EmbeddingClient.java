package com.careeros.global.ai;

import java.util.List;

public interface EmbeddingClient {
    List<Double> embed(String text);
}
