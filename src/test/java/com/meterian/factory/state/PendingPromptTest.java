package com.meterian.factory.state;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class PendingPromptTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void keepsTheRecordFormatOfVersion1() throws Exception {
        assertThat(mapper.writeValueAsString(PendingPrompt.FIX)).isEqualTo("\"FIX\"");
        assertThat(mapper.readValue("\"IMPLEMENT\"", PendingPrompt.class)).isEqualTo(PendingPrompt.IMPLEMENT);
        assertThat(mapper.readValue("\"RESUME\"", PendingPrompt.class)).isEqualTo(PendingPrompt.RESUME);
    }

    @Test
    void keepsThePromptNameOfVersion2() throws Exception {
        PendingPrompt prompt = new PendingPrompt("build.failed");

        assertThat(mapper.writeValueAsString(prompt)).isEqualTo("\"build.failed\"");
        assertThat(mapper.readValue("\"build.failed\"", PendingPrompt.class)).isEqualTo(prompt);
    }
}
