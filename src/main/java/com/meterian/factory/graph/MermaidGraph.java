package com.meterian.factory.graph;

import com.meterian.factory.definition.ActionDefinition;
import com.meterian.factory.definition.CodingPromptNames;
import com.meterian.factory.definition.ColumnNames;
import com.meterian.factory.definition.OnAnyState;
import com.meterian.factory.definition.StateDefinition;
import com.meterian.factory.definition.Target;
import com.meterian.factory.definition.WorkflowDefinition;
import com.meterian.factory.state.ActionType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Writes a workflow as the text of a Mermaid flowchart. */
public final class MermaidGraph {

    private static final String START_NODE = "start";
    private static final String ANY_STATE_NODE = "anyState";
    private static final String PREVIOUS_NODE = "previous";
    private static final String LINE_BREAK = "<br/>";
    private static final String SAFE_PUNCTUATION = " -_.,/()";

    private final WorkflowDefinition workflow;
    private final CodingPromptNames promptNames;
    private final Map<String, String> nodesByStateName = new LinkedHashMap<>();
    private final List<String> lines = new ArrayList<>();

    private MermaidGraph(WorkflowDefinition workflow) {
        this.workflow = workflow;
        this.promptNames = CodingPromptNames.of(workflow);
        for (String stateName : workflow.states().keySet()) {
            nodesByStateName.put(stateName, "state" + (nodesByStateName.size() + 1));
        }
    }

    public static String write(WorkflowDefinition workflow) {
        return new MermaidGraph(workflow).writeLines();
    }

    private String writeLines() {
        lines.add("flowchart TD");
        addStart();
        workflow.states().values().forEach(this::addState);
        workflow.states().values().forEach(this::addMoves);
        addMovesFromAnyState();
        addPreviousNode();
        addStyles();
        return String.join("\n", lines) + "\n";
    }

    private void addStart() {
        addLine(START_NODE + "((\"start\"))");
        addLine(START_NODE + " --> " + findNode(workflow.start()));
    }

    private void addState(StateDefinition state) {
        String action = state.actionType().map(ActionType::yamlName).orElse("no action");
        String label = "<b>" + escape(state.name()) + "</b>"
                + LINE_BREAK + "action: " + escape(action)
                + LINE_BREAK + "column: " + escape(ColumnNames.displayName(state.column()));
        addLine(findNode(state.name()) + "[\"" + label + "\"]" + findStyle(state));
    }

    private static String findStyle(StateDefinition state) {
        if (state.actionType().equals(Optional.of(ActionType.FINISH))) {
            return ":::finish";
        }
        return state.waitsForYou() ? ":::waitsForYou" : ":::automatic";
    }

    /** The events with the same target share one arrow. Each event has its own line. */
    private void addMoves(StateDefinition state) {
        Map<Target, List<String>> eventsByTarget = new LinkedHashMap<>();
        state.on().forEach((event, target) ->
                eventsByTarget.computeIfAbsent(target, ignored -> new ArrayList<>())
                        .add(event + describePrompt(state, Optional.of(event), target)));
        String source = findNode(state.name());
        eventsByTarget.forEach((target, events) ->
                addArrow(source, "-->", events, findNode(target)));
        state.limit().ifPresent(limit ->
                addArrow(source, "-.->", List.of("limit of " + limit.entries() + " entries"
                        + describePrompt(state, Optional.empty(), limit.then())), findNode(limit.then())));
    }

    /** The prompt that the agent gets after the move. Empty when the target is not the coding state. */
    private String describePrompt(StateDefinition source, Optional<String> event, Target target) {
        if (!(target instanceof Target.ToState toState)
                || !workflow.state(toState.name()).actionType().equals(Optional.of(ActionType.CODING))) {
            return "";
        }
        boolean isStart = source.name().equals(workflow.start());
        String promptName = isStart ? promptNames.newSession() : promptNames.nameForMove(source, event);
        return workflow.state(toState.name()).action()
                .map(ActionDefinition::promptPaths)
                .map(promptPaths -> promptPaths.get(promptName))
                .map(path -> " (" + path + ")")
                .orElse("");
    }

    private void addMovesFromAnyState() {
        OnAnyState onAnyState = workflow.onAnyState();
        addLine(ANY_STATE_NODE + "([\"any state\"])");
        addArrow(ANY_STATE_NODE, "-.->", List.of("block"), findNode(onAnyState.block()));
        addArrow(ANY_STATE_NODE, "-.->", List.of("enter"), findNode(onAnyState.enter()));
        addArrow(ANY_STATE_NODE, "-.->", List.of("issue-text-changed"), findNode(onAnyState.issueTextChanged()));
    }

    private void addPreviousNode() {
        boolean isUsed = workflow.states().values().stream()
                .anyMatch(state -> state.on().containsValue(new Target.ToPrevious()));
        if (isUsed) {
            addLine(PREVIOUS_NODE + "([\"previous state\"])");
        }
    }

    private void addStyles() {
        addLine("classDef automatic fill:#dbeafe,stroke:#2563eb,color:#111827");
        addLine("classDef waitsForYou fill:#fef3c7,stroke:#d97706,color:#111827");
        addLine("classDef finish fill:#dcfce7,stroke:#16a34a,color:#111827");
    }

    private void addArrow(String source, String arrow, List<String> labelLines, String target) {
        String label = labelLines.stream().map(MermaidGraph::escape).collect(Collectors.joining(LINE_BREAK));
        addLine(source + " " + arrow + "|\"" + label + "\"| " + target);
    }

    private void addLine(String line) {
        lines.add("    " + line);
    }

    private String findNode(Target target) {
        return target instanceof Target.ToState toState ? findNode(toState.name()) : PREVIOUS_NODE;
    }

    private String findNode(String stateName) {
        return nodesByStateName.get(stateName);
    }

    /** A state name can have any character, so each special character becomes a Mermaid entity code. */
    private static String escape(String text) {
        StringBuilder escaped = new StringBuilder();
        text.codePoints().forEach(character -> {
            if (Character.isLetterOrDigit(character) || SAFE_PUNCTUATION.indexOf(character) >= 0) {
                escaped.appendCodePoint(character);
            } else {
                escaped.append('#').append(character).append(';');
            }
        });
        return escaped.toString();
    }
}
