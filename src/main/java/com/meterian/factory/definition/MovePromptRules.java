package com.meterian.factory.definition;

import com.meterian.factory.state.ActionType;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Checks rule 11 for version 2: the coding state has one prompt for each move to it, and no other prompt. */
final class MovePromptRules {

    private final WorkflowDefinition workflow;
    private final StateDefinition codingState;
    private final MovePromptNames names;
    /** Why the coding state needs each prompt, by prompt name. */
    private final Map<String, String> reasons = new LinkedHashMap<>();

    private MovePromptRules(WorkflowDefinition workflow, StateDefinition codingState) {
        this.workflow = workflow;
        this.codingState = codingState;
        this.names = new MovePromptNames(workflow.onAnyState().enter());
    }

    static void verify(WorkflowDefinition workflow) throws DefinitionException {
        Optional<StateDefinition> codingState = workflow.findStateWithAction(ActionType.CODING);
        if (codingState.isPresent()) {
            new MovePromptRules(workflow, codingState.get()).verifyPrompts();
        }
    }

    private void verifyPrompts() throws DefinitionException {
        reasons.put(names.newSession(), "a new session of the agent uses it");
        workflow.states().values().forEach(this::collectMovesFrom);
        Map<String, String> promptPaths = codingState.action().orElseThrow().promptPaths();
        for (Map.Entry<String, String> reason : reasons.entrySet()) {
            if (!promptPaths.containsKey(reason.getKey())) {
                throw DefinitionNode.createFailure("the state " + codingState.name() + " needs the prompt "
                        + reason.getKey() + ", because " + reason.getValue());
            }
        }
        for (String name : promptPaths.keySet()) {
            if (!reasons.containsKey(name)) {
                throw DefinitionNode.createFailure("the state " + codingState.name() + " has the prompt " + name
                        + ", but no move uses it");
            }
        }
    }

    private void collectMovesFrom(StateDefinition source) {
        if (source.name().equals(workflow.onAnyState().enter())) {
            collectReturnFromConversation(source);
        } else if (!startsNewSession(source) && !source.name().equals(workflow.onAnyState().block())) {
            source.on().forEach((event, target) -> collectMove(source, event, target));
            collectMoveAtLimit(source);
        }
    }

    /** The start state always gives a new session, so its moves need no own prompt. */
    private static boolean startsNewSession(StateDefinition source) {
        return source.actionType().equals(Optional.of(ActionType.PREPARE));
    }

    /** After a conversation, only continue has a prompt. Each other event keeps only the pending prompt. */
    private void collectReturnFromConversation(StateDefinition enterState) {
        Target target = enterState.on().get(MovePromptNames.CONTINUE_EVENT);
        if (target instanceof Target.ToPrevious || goesToCodingState(target)) {
            reasons.put(names.afterConversation(), "the agent gets it after a live conversation");
        }
    }

    /** A return to previous from a state that waits for you keeps the pending prompt. */
    private void collectMove(StateDefinition source, String event, Target target) {
        boolean canReturnToCodingState = target instanceof Target.ToPrevious && !source.waitsForYou();
        if (goesToCodingState(target) || canReturnToCodingState) {
            String place = target instanceof Target.ToPrevious ? "previous" : "it";
            reasons.put(names.nameForMove(source, Optional.of(event)),
                    "the state " + source.name() + " goes to " + place + " with the event " + event);
        }
    }

    private void collectMoveAtLimit(StateDefinition source) {
        if (source.limit().filter(limit -> goesToCodingState(limit.then())).isPresent()) {
            reasons.put(names.nameForMove(source, Optional.empty()),
                    "the state " + source.name() + " goes to it at the limit of " + source.name());
        }
    }

    private boolean goesToCodingState(Target target) {
        return new Target.ToState(codingState.name()).equals(target);
    }
}
