package com.careeros.global.common;

import com.careeros.domain.advisor.entity.GapType;
import com.careeros.domain.job.entity.RoleCategory;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EnumUtilsTest {

    @Test
    void parse_exactName_works() {
        assertThat(EnumUtils.parse(GapType.class, "MARKET_GAP", GapType.SKILL_GAP))
                .isEqualTo(GapType.MARKET_GAP);
    }

    @Test
    void parse_smallModelVariants_normalized() {
        // lowercase, spaces, hyphens — all common small-model emissions
        assertThat(EnumUtils.parse(RoleCategory.class, "backend_engineer", RoleCategory.UNKNOWN))
                .isEqualTo(RoleCategory.BACKEND_ENGINEER);
        assertThat(EnumUtils.parse(RoleCategory.class, "Backend Engineer", RoleCategory.UNKNOWN))
                .isEqualTo(RoleCategory.BACKEND_ENGINEER);
        assertThat(EnumUtils.parse(RoleCategory.class, "backend-engineer", RoleCategory.UNKNOWN))
                .isEqualTo(RoleCategory.BACKEND_ENGINEER);
    }

    @Test
    void parse_unknownOrNull_fallsBack() {
        assertThat(EnumUtils.parse(RoleCategory.class, "cosmic wizard", RoleCategory.UNKNOWN))
                .isEqualTo(RoleCategory.UNKNOWN);
        assertThat(EnumUtils.parse(RoleCategory.class, null, RoleCategory.UNKNOWN))
                .isEqualTo(RoleCategory.UNKNOWN);
    }
}
