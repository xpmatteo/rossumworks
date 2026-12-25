package com.meterian.factory.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import com.meterian.factory.definition.ClasspathDefinitionFiles;
import com.meterian.factory.definition.CodingPromptNames;
import com.meterian.factory.definition.DefinitionException;
import com.meterian.factory.definition.DefinitionFiles;
import com.meterian.factory.definition.DefinitionLoader;
import com.meterian.factory.definition.FactoryDefinition;
import com.meterian.factory.definition.StateDefinition;
import com.meterian.factory.github.Issue;
import com.meterian.factory.prompt.Finding;
import com.meterian.factory.prompt.PromptLibrary;
import com.meterian.factory.prompt.PromptTexts;
import com.meterian.factory.state.IssueRecord;
import com.meterian.factory.state.PendingPrompt;
import com.meterian.factory.testing.CollectedEvents;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Moves an issue to the coding state of a version 2 definition, and reads the prompt that the agent gets. */
class CodingPromptOfVersion2Test {

    private static final Issue ISSUE = new Issue(7, "Change the greeting", "The greeting must change.", Set.of());
    private static final List<Finding> FINDINGS = List.of(new Finding("The build failed", "line 3"));
    private static final Map<String, String> PROMPT_TEXTS = Map.of(
            "p/new.md", "NEW {{issue}} {{findings}}",
            "p/build.md", "BUILD {{findings}}",
            "p/fix.md", "FIX {{findings}}",
            "p/talk.md", "TALK");

    @TempDir
    Path worktree;

    private final FactoryDefinition definition = loadDefinition();
    private final MoveRunner moveRunner = new MoveRunner(new CollectedEvents().workerEvents());

    private static FactoryDefinition loadDefinition() {
        ClasspathDefinitionFiles builtInFiles = new ClasspathDefinitionFiles();
        DefinitionFiles files = path -> path.equals("factory.yaml")
                ? builtInFiles.read(path).map(CodingPromptOfVersion2Test::changeToVersion2)
                : Optional.ofNullable(PROMPT_TEXTS.get(path)).or(() -> Optional.of("prompt " + path));
        try {
            return DefinitionLoader.load(files);
        } catch (DefinitionException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static String changeToVersion2(String yaml) {
        return yaml.replace("version: 1", "version: 2").replace(
                "{ implement: prompts/implement.md, fix: prompts/fix.md, continue: prompts/continue.md }",
                "{ new-session: p/new.md, build.failed: p/build.md, review.rejected: p/fix.md, "
                        + "merge.conflict: p/fix.md, implement.conflict-left: p/fix.md, live.continue: p/talk.md }");
    }

    @Test
    void theFirstSessionGetsTheIssueWithoutFindings() {
        ImplementPrompt.Choice choice = choosePrompt(move(recordIn("prepare"), "done", List.of()));

        assertThat(choice.name()).isEqualTo("new-session");
        assertThat(choice.text()).startsWith("NEW ").contains("The greeting must change.")
                .doesNotContain("FINDINGS START");
    }

    @Test
    void theMoveSelectsThePrompt() {
        IssueRecord failed = move(recordIn("build").withAgentSessionStarted(), "failed", FINDINGS);
        assertThat(failed.pendingPrompt()).contains(new PendingPrompt("build.failed"));
        assertThat(choosePrompt(failed).text()).startsWith("BUILD ").contains("- The build failed: line 3");

        IssueRecord rejected = move(recordIn("review").withAgentSessionStarted(), "rejected", FINDINGS);
        assertThat(choosePrompt(rejected).text()).startsWith("FIX ");
    }

    @Test
    void aNewSessionAfterAFailedBuildGetsTheIssueAndTheFindings() {
        ImplementPrompt.Choice choice = choosePrompt(move(recordIn("build"), "failed", FINDINGS));

        assertThat(choice.name()).isEqualTo("new-session");
        assertThat(choice.text()).contains("The greeting must change.", "- The build failed: line 3");
    }

    @Test
    void thePendingPromptFollowsThePromptOfTheConversation() {
        IssueRecord failed = move(recordIn("build").withAgentSessionStarted(), "failed", FINDINGS);
        IssueRecord live = enter(failed, "live");

        ImplementPrompt.Choice choice = choosePrompt(move(live, "continue", List.of()));

        assertThat(choice.name()).isEqualTo("live.continue");
        assertThat(choice.text()).startsWith("TALK\n\nBUILD ").contains("- The build failed: line 3");
    }

    @Test
    void aBlockedIssueGetsOnlyThePendingPrompt() {
        IssueRecord failed = move(recordIn("build").withAgentSessionStarted(), "failed", FINDINGS);
        IssueRecord blocked = enter(failed, "blocked");

        assertThat(choosePrompt(move(blocked, "continue", List.of())).name()).isEqualTo("build.failed");
    }

    @Test
    void aPendingPromptOfVersion1GivesTheFullTaskWithItsFindings() {
        new FactoryFolder(worktree).writePendingFindings(FINDINGS);
        IssueRecord record = recordIn("implement").withAgentSessionStarted().withPendingPrompt(PendingPrompt.FIX);

        ImplementPrompt.Choice choice = choosePrompt(record);

        assertThat(choice.name()).isEqualTo("new-session");
        assertThat(choice.text()).contains("The greeting must change.", "- The build failed: line 3");
    }

    private IssueRecord recordIn(String stateName) {
        return enter(IssueRecord.queued(7, "prepare"), stateName).withPreviousState(stateName);
    }

    private IssueRecord enter(IssueRecord record, String stateName) {
        StateDefinition state = definition.workflow().state(stateName);
        return record.withMove(stateName, state.actionType(), state.column());
    }

    private IssueRecord move(IssueRecord record, String event, List<Finding> findings) {
        return moveRunner.move(definition, new ActionResult.Event(record, event, Optional.empty(), findings), worktree);
    }

    private ImplementPrompt.Choice choosePrompt(IssueRecord record) {
        return ImplementPrompt.choose(new PromptLibrary(PromptTexts.from(definition), "main"),
                CodingPromptNames.of(definition.workflow()), ISSUE, record, new FactoryFolder(worktree)).orElseThrow();
    }
}
