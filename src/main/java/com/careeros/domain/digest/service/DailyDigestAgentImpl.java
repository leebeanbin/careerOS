package com.careeros.domain.digest.service;

import com.careeros.global.ai.harness.HarnessEngine;
import com.careeros.global.ai.harness.AgentIntent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class DailyDigestAgentImpl implements DailyDigestAgent {

    private final HarnessEngine harnessEngine;

    @Override
    public void runDailyDigest() {
        log.info("[digest] daily digest agent started");
        harnessEngine.execute(AgentIntent.DAILY_DIGEST, null);
        log.info("[digest] daily digest agent completed");
    }
}
