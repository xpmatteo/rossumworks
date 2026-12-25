package com.meterian.factory.workflow;

import com.meterian.factory.definition.CodingPromptNames;
import com.meterian.factory.github.Issue;
import com.meterian.factory.prompt.Finding;
import com.meterian.factory.prompt.PromptLibrary;
import com.meterian.factory.state.IssueRecord;
import com.meterian.factory.state.PendingPrompt;
import java.util.List;
import java.util.Optional;

/**
 * Chooses the prompt of a coding action (spec 5.1): the full task, the prompt after a live conversation, or the
 * pending prompt with its findings.
 */
final class ImplementPrompt {

    /**
     * The chosen prompt.
     *
     * @param name the name of the prompt for the event action-end, for example fix or build.failed
     * @param text the text of the prompt for the agent session
     */
    record Choice(String name, String text) {
    }

    private final PromptLibrary prompts;
    private final CodingPromptNames names;
    private final Issue issue;
    private final Optional<List<Finding>> findings;

    private ImplementPrompt(PromptLibrary prompts, CodingPromptNames names, Issue issue,
            Optional<List<Finding>> findings) {
        this.prompts = prompts;
        this.names = names;
        this.issue = issue;
        this.findings = findings;
    }

    /** Empty when the findings of the pending prompt are missing. */
    static Optional<Choice> choose(PromptLibrary prompts, CodingPromptNames names, Issue issue, IssueRecord record,
            FactoryFolder folder) {
        Optional<PendingPrompt> promptWithFindings =
                record.pendingPrompt().filter(pendingPrompt -> !pendingPrompt.startsTheWork());
        Optional<List<Finding>> findings = promptWithFindings.flatMap(ignored -> folder.readPendingFindings());
        ImplementPrompt implementPrompt = new ImplementPrompt(prompts, names, issue, findings);
        // A new session (also after a restart without the worktree) gets the full task.
        if (!record.agentSessionStarted()) {
            return Optional.of(implementPrompt.render(names.newSession()));
        }
        if (promptWithFindings.isPresent() && findings.isEmpty()) {
            return Optional.empty();
        }
        Optional<Choice> choiceWithFindings =
                promptWithFindings.map(pendingPrompt -> implementPrompt.renderIfKnown(pendingPrompt.promptName()));
        return Optional.of(record.afterConversation()
                ? implementPrompt.continueWith(choiceWithFindings)
                : choiceWithFindings.orElseGet(() -> implementPrompt.render(names.newSession())));
    }

    /** A conversation in a fix must not lose the findings: the pending prompt follows the prompt of the return. */
    private Choice continueWith(Optional<Choice> choiceWithFindings) {
        Choice afterConversation = render(names.afterConversation());
        return choiceWithFindings
                .map(choice -> new Choice(afterConversation.name(), afterConversation.text() + "\n\n" + choice.text()))
                .orElse(afterConversation);
    }

    /** A blocked issue can continue with another definition, which does not have the pending prompt. */
    private Choice renderIfKnown(String promptName) {
        return render(prompts.hasCodingPrompt(promptName) ? promptName : names.newSession());
    }

    private Choice render(String promptName) {
        return new Choice(promptName, prompts.coding(promptName, issue, findings));
    }
}
