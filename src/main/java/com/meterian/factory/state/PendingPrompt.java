package com.meterian.factory.state;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;
import java.util.Set;

/**
 * The prompt that the next coding action gives to the agent. When it does not start the work, its findings are in
 * the file .factory-work/pending-findings.json of the worktree.
 *
 * @param promptName the name of the prompt in the definition, for example fix or build.failed
 */
public record PendingPrompt(String promptName) {

    public static final PendingPrompt IMPLEMENT = new PendingPrompt("implement");
    public static final PendingPrompt FIX = new PendingPrompt("fix");
    public static final PendingPrompt RESUME = new PendingPrompt("resume");
    public static final PendingPrompt NEW_SESSION = new PendingPrompt("new-session");

    private static final Set<PendingPrompt> PROMPTS_OF_VERSION_1 = Set.of(IMPLEMENT, FIX, RESUME);

    /** The record keeps the prompts of version 1 in capital letters, as the earlier factories wrote them. */
    @JsonCreator
    public static PendingPrompt readRecordName(String recordName) {
        return PROMPTS_OF_VERSION_1.stream()
                .filter(prompt -> prompt.recordName().equals(recordName))
                .findFirst()
                .orElseGet(() -> new PendingPrompt(recordName));
    }

    @JsonValue
    public String recordName() {
        return PROMPTS_OF_VERSION_1.contains(this) ? promptName.toUpperCase(Locale.ROOT) : promptName;
    }

    /** True for the prompt that gives the full task, so no action before it gave findings. */
    public boolean startsTheWork() {
        return equals(IMPLEMENT) || equals(NEW_SESSION);
    }
}
