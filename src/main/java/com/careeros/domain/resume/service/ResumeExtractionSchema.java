package com.careeros.domain.resume.service;

/**
 * JSON Schema for resume extraction AI output.
 * Used by ResumeAnalysisValidator to verify the raw AI response
 * contains required top-level keys before field-level validation.
 */
import java.util.List;

public final class ResumeExtractionSchema {

    private ResumeExtractionSchema() {}

    public static final String SCHEMA = """
            {
              "$schema": "http://json-schema.org/draft-07/schema#",
              "type": "object",
              "required": ["extractedSkillNames", "workExperiences"],
              "properties": {
                "extractedSkillNames": {
                  "type": "array",
                  "items": { "type": "string" },
                  "minItems": 1
                },
                "workExperiences": {
                  "type": "array",
                  "items": {
                    "type": "object",
                    "required": ["companyName", "title"],
                    "properties": {
                      "companyName": { "type": "string", "minLength": 1 },
                      "title":       { "type": "string", "minLength": 1 },
                      "startDate":   { "type": "string" },
                      "endDate":     { "type": "string" },
                      "skills":      { "type": "array", "items": { "type": "string" } }
                    }
                  }
                },
                "educations": {
                  "type": "array",
                  "items": {
                    "type": "object",
                    "properties": {
                      "institution":    { "type": "string" },
                      "degree":         { "type": "string" },
                      "major":          { "type": "string" },
                      "graduationDate": { "type": "string" }
                    }
                  }
                },
                "projects": {
                  "type": "array",
                  "items": {
                    "type": "object",
                    "properties": {
                      "name":        { "type": "string" },
                      "description": { "type": "string" },
                      "skills":      { "type": "array", "items": { "type": "string" } }
                    }
                  }
                },
                "warnings": {
                  "type": "array",
                  "items": { "type": "string" }
                }
              }
            }
            """;

    /** Required top-level JSON keys that must be present in AI output. */
    public static final List<String> REQUIRED_KEYS =
            List.of("extractedSkillNames", "workExperiences");
}
