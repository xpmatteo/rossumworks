package com.meterian.factory.definition;

import com.meterian.factory.state.ActionType;
import java.util.Optional;

/** Tells which prompt of the coding state the agent gets. Each format of the definition has its own names. */
public sealed interface CodingPromptNames permits FixedPromptNames, MovePromptNames {

    /** The prompt that gives the full task to a new session. */
    String newSession();

    /** The prompt after a live conversation. The pending prompt follows it. */
    String afterConversation();

    /**
     * The prompt for a move to the coding state.
     *
     * @param event empty for a move at the limit of the source
     */
    String nameForMove(StateDefinition source, Optional<String> event);

    /** Only a definition of version 2 has the prompt new-session: the loader makes sure of it. */
    static CodingPromptNames of(WorkflowDefinition workflow) {
        boolean isVersion2 = workflow.findStateWithAction(ActionType.CODING)
                .flatMap(StateDefinition::action)
                .filter(action -> action.promptPaths().containsKey(MovePromptNames.NEW_SESSION))
                .isPresent();
        return isVersion2 ? new MovePromptNames(workflow.onAnyState().enter()) : new FixedPromptNames();
    }
}
