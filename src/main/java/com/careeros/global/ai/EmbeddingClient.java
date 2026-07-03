package com.careeros.global.ai;

import java.util.List;

public interface EmbeddingClient {
    List<Double> embed(String text);

    /** The active embedding model id — cache keys must include it so a model
     *  (and therefore dimension) switch invalidates previously stored vectors. */
    default String embedModel() {
        return "default";
    }
}
