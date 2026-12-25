package com.meterian.factory.definition;

/** The versions of the format of factory.yaml. They differ only in the prompts of the action coding. */
enum DefinitionFormat {

    /** The prompts have fixed names: implement, fix, continue, and resume. */
    VERSION_1,
    /** Each prompt has the name of the move that brings the issue to the coding state, for example build.failed. */
    VERSION_2;

    static DefinitionFormat read(int version) throws DefinitionException {
        return switch (version) {
            case 1 -> VERSION_1;
            case 2 -> VERSION_2;
            default -> throw DefinitionNode.createFailure("version " + version + " is not supported");
        };
    }
}
