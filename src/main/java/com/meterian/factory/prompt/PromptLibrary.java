package com.meterian.factory.prompt;

import com.meterian.factory.github.Issue;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Renders the prompts. The texts come from a definition. */
public final class PromptLibrary {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([\\w-]+)}}");

    private final PromptTexts texts;
    private final String base;

    public PromptLibrary(PromptTexts texts, String mergeTargetBranch) {
        this.texts = texts;
        this.base = "origin/" + mergeTargetBranch;
    }

    public boolean hasCodingPrompt(String promptName) {
        return texts.coding().containsKey(promptName);
    }

    /** Without findings, {{findings}} is empty: no earlier action gave a result. */
    public String coding(String promptName, Issue issue, Optional<List<Finding>> findings) {
        String template = texts.coding().get(promptName);
        if (template == null) {
            throw new IllegalStateException("The definition has no coding prompt " + promptName);
        }
        return render(promptName, template, Map.of(
                "issue", IssueFence.fence(issue),
                "findings", findings.map(FindingsFence::fence).orElse("")));
    }

    /** The names of the reviews of the definition, in its order. */
    public List<String> reviewNames() {
        return List.copyOf(texts.reviews().keySet());
    }

    /** Without an earlier approval, {{approved-tree}} is empty. Without earlier findings, {{earlier-findings}} is empty. */
    public String review(String reviewName, Issue issue, ReviewScope scope) {
        String template = texts.reviews().get(reviewName);
        if (template == null) {
            throw new IllegalStateException("The definition has no prompt for the review " + reviewName);
        }
        return render("review " + reviewName, template, Map.of(
                "issue", IssueFence.fence(issue),
                "tree", scope.tree(),
                "base", base,
                "approved-tree", scope.reviewsApprovedTree().orElse(""),
                "earlier-findings", fenceEarlierFindings(scope.earlierFindings())));
    }

    public String risk(Issue issue) {
        return render("risk", texts.risk(), Map.of("issue", IssueFence.fence(issue), "base", base));
    }

    /** The questions to the agent about its own work. The session of the agent has the details. */
    public String retrospective() {
        return render("retrospective", texts.retrospective(), Map.of());
    }

    private static String fenceEarlierFindings(List<Finding> earlierFindings) {
        return earlierFindings.isEmpty() ? "" : FindingsFence.fence(earlierFindings);
    }

    private String render(String promptName, String template, Map<String, String> values) {
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder rendered = new StringBuilder();
        while (matcher.find()) {
            String value = values.get(matcher.group(1));
            if (value == null) {
                throw new IllegalStateException(
                        "The prompt " + promptName + " has the placeholder " + matcher.group() + " without a value");
            }
            matcher.appendReplacement(rendered, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(rendered);
        return rendered.toString();
    }
}
