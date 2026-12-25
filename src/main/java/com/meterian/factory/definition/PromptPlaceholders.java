package com.meterian.factory.definition;

import com.meterian.factory.state.ActionType;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Checks rule 12 of the loader: a prompt uses only the placeholders that the factory fills for it. */
final class PromptPlaceholders {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([\\w-]+)}}");
    private static final List<String> REVIEW_PLACEHOLDERS =
            List.of("issue", "tree", "base", "approved-tree", "earlier-findings");
    private static final List<String> CODING_PLACEHOLDERS = List.of("issue", "findings");
    private static final List<String> RISK_PLACEHOLDERS = List.of("issue", "base");

    private PromptPlaceholders() {
    }

    static void verify(WorkflowDefinition workflow, Map<String, String> promptTexts, DefinitionFormat format)
            throws DefinitionException {
        for (StateDefinition state : workflow.states().values()) {
            if (state.action().isEmpty()) {
                continue;
            }
            ActionDefinition action = state.action().get();
            for (Map.Entry<String, String> prompt : action.promptPaths().entrySet()) {
                verifyPrompt(state.name(), prompt.getKey(), prompt.getValue(), promptTexts.get(prompt.getValue()),
                        findKnownPlaceholders(action.type(), prompt.getKey(), format));
            }
        }
    }

    private static void verifyPrompt(String stateName, String promptName, String path, String text,
            List<String> known) throws DefinitionException {
        Matcher matcher = PLACEHOLDER.matcher(text);
        while (matcher.find()) {
            if (!known.contains(matcher.group(1))) {
                throw DefinitionNode.createFailure("the prompt " + path + " of the state " + stateName
                        + " has the placeholder " + matcher.group() + "; the prompt " + promptName
                        + " knows " + describe(known));
            }
        }
    }

    private static List<String> findKnownPlaceholders(ActionType type, String promptName,
            DefinitionFormat format) {
        return switch (type) {
            case CODING -> format == DefinitionFormat.VERSION_1
                    ? findPlaceholdersOfFixedPrompt(promptName) : CODING_PLACEHOLDERS;
            case REVIEWS -> REVIEW_PLACEHOLDERS;
            case RISK -> RISK_PLACEHOLDERS;
            default -> List.of();
        };
    }

    private static List<String> findPlaceholdersOfFixedPrompt(String promptName) {
        return switch (promptName) {
            case FixedPromptNames.IMPLEMENT -> List.of("issue");
            case FixedPromptNames.CONTINUE -> List.of();
            default -> List.of("findings");
        };
    }

    private static String describe(List<String> known) {
        if (known.isEmpty()) {
            return "no placeholder";
        }
        return "only " + String.join(", ", known.stream().map(name -> "{{" + name + "}}").toList());
    }
}
