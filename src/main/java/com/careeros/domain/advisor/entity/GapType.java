package com.careeros.domain.advisor.entity;

public enum GapType {
    SKILL_GAP,          // no experience with the skill at all
    EVIDENCE_GAP,       // resume claim without GitHub proof
    DEPTH_GAP,          // GitHub keyword mentions only, no real implementation
    MARKET_GAP,         // required by many job postings but missing
    ROLE_FIT_GAP,       // portfolio narrative doesn't match the target role
    EXECUTION_GAP,      // low run/verify confidence (no tests, no run instructions)
    DOCUMENTATION_GAP   // missing API docs / ERD / architecture docs
}
