package com.careeros.global.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiJsonParserTest {

    AiJsonParser parser = new AiJsonParser(new ObjectMapper());

    record Sample(String name, List<String> skills) {}

    @Test
    void parse_bareJson_works() {
        Sample s = parser.parse("{\"name\":\"kim\",\"skills\":[\"Java\"]}", Sample.class);
        assertThat(s.name()).isEqualTo("kim");
    }

    @Test
    void parse_qwen3ThinkBlock_stripped() {
        String out = """
                <think>
                The user wants JSON. Let me analyze the resume... {braces here should not confuse}
                </think>
                {"name":"kim","skills":["Java"]}
                """;
        Sample s = parser.parse(out, Sample.class);
        assertThat(s.name()).isEqualTo("kim");
        assertThat(s.skills()).containsExactly("Java");
    }

    @Test
    void parse_markdownFencedWithThink_stripped() {
        String out = "<think>reasoning...</think>\n```json\n{\"name\":\"lee\",\"skills\":[]}\n```";
        assertThat(parser.parse(out, Sample.class).name()).isEqualTo("lee");
    }

    @Test
    void parse_proseWrappedJson_extracted() {
        String out = "Sure! Here is the JSON you asked for:\n{\"name\":\"park\",\"skills\":[\"Go\"]}\nHope this helps!";
        assertThat(parser.parse(out, Sample.class).name()).isEqualTo("park");
    }

    @Test
    void parse_bracesInsideStrings_doNotBreakExtraction() {
        String out = "Answer: {\"name\":\"a {weird} name\",\"skills\":[\"C++\"]} done";
        Sample s = parser.parse(out, Sample.class);
        assertThat(s.name()).isEqualTo("a {weird} name");
    }

    @Test
    void parse_trailingComma_repaired() {
        Sample s = parser.parse("{\"name\":\"choi\",\"skills\":[\"Java\",]}", Sample.class);
        assertThat(s.skills()).containsExactly("Java");
    }

    @Test
    void parseList_fencedArray_works() {
        List<String> skills = parser.parseList("```json\n[\"Java\",\"Redis\"]\n```");
        assertThat(skills).containsExactly("Java", "Redis");
    }

    @Test
    void parse_noJsonAtAll_throwsInvalidJson() {
        assertThatThrownBy(() -> parser.parse("I could not produce any structured output.", Map.class))
                .isInstanceOf(AiCallException.class);
    }
}
