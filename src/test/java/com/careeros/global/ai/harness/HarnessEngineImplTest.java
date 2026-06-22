package com.careeros.global.ai.harness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HarnessEngineImplTest {

    @Mock AgentContextBuilder contextBuilder;
    @Mock AgentPlanner planner;
    @Mock AgentWorkflowEngine workflowEngine;
    @Mock AgentMemory agentMemory;
    @Mock HarnessLogger harnessLogger;
    @InjectMocks HarnessEngineImpl engine;

    @Test
    void execute_success_clearMemoryAndMdcCalled() {
        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null);
        AgentPlan plan = new AgentPlan(AgentIntent.DAILY_DIGEST, List.of());
        when(contextBuilder.build(any(), any())).thenReturn(ctx);
        when(planner.plan(any())).thenReturn(plan);
        when(workflowEngine.execute(any(), any())).thenReturn(ctx);

        engine.execute(AgentIntent.DAILY_DIGEST, null);

        verify(agentMemory).clear(ctx.runId());
        verify(harnessLogger).clearMdc(ctx.runId());
    }

    @Test
    void execute_workflowThrows_memoryStillCleared() {
        AgentContext ctx = AgentContext.of(AgentIntent.RESUME_MATCHING, 1L);
        AgentPlan plan = new AgentPlan(AgentIntent.RESUME_MATCHING, List.of());
        when(contextBuilder.build(any(), any())).thenReturn(ctx);
        when(planner.plan(any())).thenReturn(plan);
        when(workflowEngine.execute(any(), any())).thenThrow(new RuntimeException("step failed"));

        assertThatThrownBy(() -> engine.execute(AgentIntent.RESUME_MATCHING, 1L))
                .isInstanceOf(RuntimeException.class);

        verify(agentMemory).clear(ctx.runId());
        verify(harnessLogger).clearMdc(ctx.runId());
    }
}
