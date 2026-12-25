package com.meterian.factory.graph;

import static org.assertj.core.api.Assertions.assertThat;

import com.meterian.factory.definition.ClasspathDefinitionFiles;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GraphCommandTest {

    @TempDir
    Path currentFolder;

    private final List<Path> openedFiles = new ArrayList<>();
    private final ByteArrayOutputStream outputBytes = new ByteArrayOutputStream();
    private final PrintStream output = new PrintStream(outputBytes, true, StandardCharsets.UTF_8);

    @Test
    void opensThePageOfTheBuiltInDefinition() throws Exception {
        createCommand(openedFiles::add).run(Optional.empty());

        Path file = currentFolder.resolve(GraphCommand.FILE_NAME);
        assertThat(openedFiles).containsExactly(file);
        assertThat(Files.readString(file)).contains("Source: the built-in definition", "flowchart TD",
                "&lt;b&gt;implement&lt;/b&gt;");
    }

    @Test
    void readsTheFactoryFolderOfTheCurrentFolder() throws Exception {
        writeDefinitionWithTheStateReady(currentFolder.resolve(".factory"));

        createCommand(openedFiles::add).run(Optional.empty());

        assertThat(currentFolder.resolve(GraphCommand.FILE_NAME)).content().contains("&lt;b&gt;ready&lt;/b&gt;");
    }

    @Test
    void theDefinitionFolderWins() throws Exception {
        Files.createDirectories(currentFolder.resolve(".factory"));
        Path definitionFolder = currentFolder.resolve("definition");
        writeDefinitionWithTheStateReady(definitionFolder);

        createCommand(openedFiles::add).run(Optional.of(definitionFolder));

        assertThat(readOutput()).contains("The definition: " + definitionFolder);
    }

    @Test
    void tellsWhenTheCommandOpenDoesNotStart() throws Exception {
        createCommand(file -> {
            throw new IOException("no such command");
        }).run(Optional.empty());

        assertThat(readOutput()).contains(GraphCommand.FILE_NAME, "Open the file in your browser.");
    }

    private GraphCommand createCommand(FileOpener fileOpener) {
        return new GraphCommand(currentFolder, fileOpener, output, output);
    }

    private String readOutput() {
        return outputBytes.toString(StandardCharsets.UTF_8);
    }

    private static void writeDefinitionWithTheStateReady(Path folder) throws Exception {
        Files.createDirectories(folder.resolve("prompts"));
        ClasspathDefinitionFiles builtInFiles = new ClasspathDefinitionFiles();
        String mainFile = builtInFiles.read("factory.yaml").orElseThrow();
        Files.writeString(folder.resolve("factory.yaml"), mainFile
                .replace("start: prepare", "start: ready").replace("    prepare:\n", "    ready:\n"));
        for (String prompt : List.of("implement", "fix", "continue", "review-correctness", "review-security",
                "review-architecture", "review-quality", "risk")) {
            String path = "prompts/" + prompt + ".md";
            Files.writeString(folder.resolve(path), builtInFiles.read(path).orElseThrow());
        }
    }
}
