package com.careeros.global.ai.harness;

import java.util.List;

public record AgentPlan(
        AgentIntent intent,
        List<AgentStep> steps
) {}
