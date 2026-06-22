package com.careeros.global.ai.harness;

public interface AgentTool<I, O> {
    String name();
    O invoke(I input);
}
