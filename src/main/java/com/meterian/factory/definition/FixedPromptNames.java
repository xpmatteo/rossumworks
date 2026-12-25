package com.meterian.factory.definition;

import java.util.Optional;

/** The prompt names of version 1. The event selects fix when it carries findings, and else resume. */
record FixedPromptNames() implements CodingPromptNames {

    static final String IMPLEMENT = "implement";
    static final String FIX = "fix";
    static final String CONTINUE = "continue";
    static final String RESUME = "resume";

    @Override
    public String newSession() {
        return IMPLEMENT;
    }

    @Override
    public String afterConversation() {
        return CONTINUE;
    }

    @Override
    public String nameForMove(StateDefinition source, Optional<String> event) {
        boolean carriesFindings = event.isPresent()
                && source.actionType().filter(type -> type.carriesFindings(event.get())).isPresent();
        return carriesFindings ? FIX : RESUME;
    }
}
