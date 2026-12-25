package com.meterian.factory.graph;

import static org.assertj.core.api.Assertions.assertThat;

import com.meterian.factory.definition.BuiltInDefinition;
import com.meterian.factory.definition.ClasspathDefinitionFiles;
import com.meterian.factory.definition.DefinitionFiles;
import com.meterian.factory.definition.DefinitionLoader;
import com.meterian.factory.definition.OnAnyState;
import com.meterian.factory.definition.StateDefinition;
import com.meterian.factory.definition.WorkflowDefinition;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MermaidGraphTest {

    private final String graph = MermaidGraph.write(BuiltInDefinition.load().workflow());

    @Test
    void showsEachStateWithItsActionAndItsColumn() {
        assertThat(graph).startsWith("flowchart TD\n").contains(
                "state1[\"<b>prepare</b><br/>action: prepare<br/>column: In progress\"]:::automatic",
                "state11[\"<b>blocked</b><br/>action: no action<br/>column: Blocked\"]:::waitsForYou",
                "state12[\"<b>done</b><br/>action: finish<br/>column: Done\"]:::finish");
    }

    @Test
    void showsTheStartAndTheMoves() {
        assertThat(graph).contains("start --> state1\n", "state1 -->|\"done (prompts/implement.md)\"| state2\n");
    }

    @Test
    void joinsTheEventsWithTheSameTarget() {
        assertThat(graph).contains("state2 -->|\"no-change<br/>failed\"| state11\n");
    }

    @Test
    void showsThePromptOfAMoveToTheCodingState() {
        assertThat(graph).contains("state3 -->|\"failed (prompts/fix.md)\"| state2\n");
    }

    @Test
    void showsThePromptsOfVersion2() throws Exception {
        ClasspathDefinitionFiles builtInFiles = new ClasspathDefinitionFiles();
        String page = Files.readString(Path.of("docs", "factory-definition-version-2.md"));
        String example = page.substring(page.indexOf("```yaml\nversion: 2") + "```yaml\n".length())
                .replace("build.failed: prompts/fix.md", "build.failed: prompts/risk.md");
        String mainFile = example.substring(0, example.indexOf("```"));
        DefinitionFiles files = path -> path.equals("factory.yaml") ? Optional.of(mainFile)
                : path.equals("prompts/risk.md") ? Optional.of("no placeholder") : builtInFiles.read(path);

        assertThat(MermaidGraph.write(DefinitionLoader.load(files).workflow())).contains(
                "state1 -->|\"done (prompts/implement.md)\"| state2\n",
                "state3 -->|\"failed (prompts/risk.md)\"| state2\n",
                "state4 -->|\"rejected (prompts/fix.md)\"| state2\n");
    }

    @Test
    void showsTheLimits() {
        assertThat(graph).contains("state2 -.->|\"limit of 3 entries\"| state11\n");
    }

    @Test
    void showsTheMovesFromAnyStateAndToThePreviousState() {
        assertThat(graph).contains("anyState -.->|\"enter\"| state10\n", "state11 -->|\"continue\"| previous\n",
                "previous([\"previous state\"])");
    }

    @Test
    void escapesTheSpecialCharactersOfAStateName() {
        String name = "a\"]<b>";
        WorkflowDefinition workflow = new WorkflowDefinition(name, new OnAnyState(name, name, name),
                Map.of(name, new StateDefinition(name, "blocked", Optional.empty(), Optional.empty(), Map.of())));

        assertThat(MermaidGraph.write(workflow)).contains("<b>a#34;#93;#60;b#62;</b>").doesNotContain(name);
    }
}
