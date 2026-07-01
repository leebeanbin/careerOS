package com.careeros.domain.resume.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ResumeExtractionSchemaTest {

    @Test
    void schema_json_contains_basics_property() {
        assertThat(ResumeExtractionSchema.SCHEMA).contains("\"basics\"");
    }

    @Test
    void schema_json_has_basics_name_and_email_as_required() {
        assertThat(ResumeExtractionSchema.SCHEMA).contains("\"name\"");
        assertThat(ResumeExtractionSchema.SCHEMA).contains("\"email\"");
    }

    @Test
    void required_keys_list_contains_basics() {
        assertThat(ResumeExtractionSchema.REQUIRED_KEYS).contains("basics");
    }
}
