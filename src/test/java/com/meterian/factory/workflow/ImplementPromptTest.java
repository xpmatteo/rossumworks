package com.meterian.factory.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import com.meterian.factory.definition.BuiltInDefinition;
import com.meterian.factory.definition.CodingPromptNames;
import com.meterian.factory.github.Issue;
import com.meterian.factory.prompt.Finding;
import com.meterian.factory.prompt.PromptLibrary;
import com.meterian.factory.prompt.PromptTexts;
import com.meterian.factory.state.IssueRecord;
import com.meterian.factory.state.PendingPrompt;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ImplementPromptTest {

    private static final Issue ISSUE = new Issue(7, "Change the greeting", "The greeting must change.", Set.of());
    private static final IssueRecord STARTED_RECORD = IssueRecord.queued(7, "implement").withAgentSessionStarted();

    private static final CodingPromptNames NAMES = CodingPromptNames.of(BuiltInDefinition.load().workflow());

    private final PromptLibrary prompts = new PromptLibrary(createTextsWithResume(), "main");
    private FactoryFolder folder;

    /** The built-in definition has no prompt resume, so the test gives one. */
    private static PromptTexts createTextsWithResume() {
        PromptTexts texts = PromptTexts.from(BuiltInDefinition.load());
        Map<String, String> coding = new HashMap<>(texts.coding());
        coding.put("resume", "Resume the work.\n\n{{findings}}");
        return new PromptTexts(coding, texts.reviews(), texts.risk(), texts.retrospective());
    }

    @BeforeEach
    void createFolderWithFindings(@TempDir Path worktree) {
        folder = new FactoryFolder(worktree);
        folder.writePendingFindings(List.of(new Finding("The input check is missing.", "Check the input.")));
    }

    @Test
    void namesTheImplementPromptOfANewSession() {
        IssueRecord record = IssueRecord.queued(7, "implement").withPendingPrompt(PendingPrompt.FIX);

        assertThat(choose(record).name()).isEqualTo("implement");
    }

    @Test
    void namesTheImplementPromptOfAStartedSession() {
        assertThat(choose(STARTED_RECORD).name()).isEqualTo("implement");
    }

    @Test
    void namesTheFixPrompt() {
        assertThat(choose(STARTED_RECORD.withPendingPrompt(PendingPrompt.FIX)).name()).isEqualTo("fix");
    }

    @Test
    void namesTheResumePrompt() {
        assertThat(choose(STARTED_RECORD.withPendingPrompt(PendingPrompt.RESUME)).name()).isEqualTo("resume");
    }

    @Test
    void namesTheContinuePromptAfterAConversation() {
        ImplementPrompt.Choice choice = choose(STARTED_RECORD.withAfterConversation());

        assertThat(choice.name()).isEqualTo("continue");
        assertThat(choice.text()).isEqualTo(prompts.coding("continue", ISSUE, Optional.empty()));
    }

    @Test
    void namesTheContinuePromptAfterAConversationInAFix() {
        ImplementPrompt.Choice choice =
                choose(STARTED_RECORD.withPendingPrompt(PendingPrompt.FIX).withAfterConversation());

        assertThat(choice.name()).isEqualTo("continue");
        assertThat(choice.text()).startsWith(prompts.coding("continue", ISSUE, Optional.empty())).contains("Check the input.");
    }

    @Test
    void givesTheFullTaskWhenTheDefinitionDoesNotHaveThePendingPrompt() {
        IssueRecord record = STARTED_RECORD.withPendingPrompt(new PendingPrompt("build.failed"));

        assertThat(choose(record).name()).isEqualTo("implement");
    }

    private ImplementPrompt.Choice choose(IssueRecord record) {
        return ImplementPrompt.choose(prompts, NAMES, ISSUE, record, folder).orElseThrow();
    }
}
