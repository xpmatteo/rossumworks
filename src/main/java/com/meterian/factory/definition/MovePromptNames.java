package com.meterian.factory.definition;

import java.util.Optional;

/** The prompt names of version 2: the source state and its event, for example build.failed. */
record MovePromptNames(String enterState) implements CodingPromptNames {

    static final String NEW_SESSION = "new-session";
    static final String CONTINUE_EVENT = "continue";
    private static final String LIMIT = "limit";

    @Override
    public String newSession() {
        return NEW_SESSION;
    }

    @Override
    public String afterConversation() {
        return nameOf(enterState, CONTINUE_EVENT);
    }

    @Override
    public String nameForMove(StateDefinition source, Optional<String> event) {
        return nameOf(source.name(), event.orElse(LIMIT));
    }

    private static String nameOf(String stateName, String event) {
        return stateName + "." + event;
    }
}
