package com.meterian.factory.graph;

import java.io.IOException;
import java.nio.file.Path;

/** Opens a file in the program that the system uses for its type. */
@FunctionalInterface
public interface FileOpener {

    void open(Path file) throws IOException;

    /** Runs the command open, which macOS and most Linux systems have. It does not wait for the end of the command. */
    static void openWithSystemCommand(Path file) throws IOException {
        new ProcessBuilder("open", file.toString())
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
    }
}
