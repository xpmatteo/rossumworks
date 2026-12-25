package com.meterian.factory.definition;

import static com.meterian.factory.definition.TestDefinitions.DEFAULT_YAML;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.meterian.factory.state.ActionType;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DefinitionVersion2Test {

    private static final String PROMPTS_OF_VERSION_1 =
            "prompts: { implement: prompts/implement.md, fix: prompts/fix.md, continue: prompts/continue.md }";
    private static final String BUILD_FAILED = "build.failed: prompts/fix.md, ";
    private static final String PROMPTS = "prompts: { new-session: prompts/implement.md, " + BUILD_FAILED
            + "review.rejected: prompts/fix.md, merge.conflict: prompts/fix.md, "
            + "implement.conflict-left: prompts/fix.md, live.continue: prompts/continue.md }";
    private static final String YAML =
            DEFAULT_YAML.replace("version: 1", "version: 2").replace(PROMPTS_OF_VERSION_1, PROMPTS);

    @Test
    void loadsAPromptForEachMoveToTheCodingState() throws Exception {
        WorkflowDefinition workflow = load(YAML).workflow();

        assertThat(workflow.state("implement").action().orElseThrow().promptPaths())
                .containsEntry("build.failed", "prompts/fix.md").hasSize(6);
    }

    @Test
    void namesThePromptsByTheMove() throws Exception {
        WorkflowDefinition workflow = load(YAML).workflow();
        CodingPromptNames names = CodingPromptNames.of(workflow);

        assertThat(names.newSession()).isEqualTo("new-session");
        assertThat(names.afterConversation()).isEqualTo("live.continue");
        assertThat(names.nameForMove(workflow.state("build"), Optional.of("failed"))).isEqualTo("build.failed");
        assertThat(names.nameForMove(workflow.state("review"), Optional.empty())).isEqualTo("review.limit");
    }

    @Test
    void version1KeepsItsNames() throws Exception {
        WorkflowDefinition workflow = load(DEFAULT_YAML).workflow();
        CodingPromptNames names = CodingPromptNames.of(workflow);

        assertThat(names.newSession()).isEqualTo("implement");
        assertThat(names.afterConversation()).isEqualTo("continue");
        assertThat(names.nameForMove(workflow.state("build"), Optional.of("failed"))).isEqualTo("fix");
        assertThat(names.nameForMove(workflow.state("risk"), Optional.of("assessed"))).isEqualTo("resume");
    }

    @Test
    void refusesAMoveWithoutAPrompt() {
        assertRefused(YAML.replace(BUILD_FAILED, ""), "factory.yaml: the state implement needs the prompt build.failed,"
                + " because the state build goes to it with the event failed");
    }

    @Test
    void refusesALimitWithoutAPrompt() {
        assertRefused(YAML.replace("limit: { entries: 10, then: blocked }", "limit: { entries: 10, then: implement }"),
                "factory.yaml: the state implement needs the prompt review.limit,"
                        + " because the state review goes to it at the limit of review");
    }

    @Test
    void refusesAPromptThatNoMoveUses() {
        assertRefused(YAML.replace(BUILD_FAILED, BUILD_FAILED + "build.passed: prompts/fix.md, "),
                "factory.yaml: the state implement has the prompt build.passed, but no move uses it");
    }

    @Test
    void refusesThePromptNamesOfVersion1() {
        assertRefused(DEFAULT_YAML.replace("version: 1", "version: 2"),
                "factory.yaml: the state implement needs the prompt new-session,"
                        + " because a new session of the agent uses it");
    }

    @Test
    void version1RefusesThePromptNamesOfVersion2() {
        assertRefused(YAML.replace("version: 2", "version: 1"),
                "factory.yaml: the state implement has the unknown prompt new-session");
    }

    @Test
    void refusesAnUnknownVersion() {
        assertRefused(YAML.replace("version: 2", "version: 3"), "factory.yaml: version 3 is not supported");
    }

    @Test
    void acceptsTheIssueAndTheFindingsInEachCodingPrompt() throws Exception {
        String text = "{{issue}} {{findings}}";

        FactoryDefinition definition = DefinitionLoader.load(TestDefinitions.filesWith(YAML,
                Map.of("prompts/implement.md", text, "prompts/fix.md", text, "prompts/continue.md", text)));

        assertThat(definition.workflow().findStateWithAction(ActionType.CODING)).isPresent();
    }

    private static FactoryDefinition load(String yaml) throws DefinitionException {
        return DefinitionLoader.load(TestDefinitions.filesWith(yaml));
    }

    private static void assertRefused(String yaml, String expectedMessage) {
        assertThatThrownBy(() -> load(yaml)).isInstanceOf(DefinitionException.class).hasMessage(expectedMessage);
    }
}
