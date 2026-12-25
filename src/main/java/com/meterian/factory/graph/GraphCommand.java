package com.meterian.factory.graph;

import com.meterian.factory.definition.BuiltInDefinition;
import com.meterian.factory.definition.DefinitionException;
import com.meterian.factory.definition.DefinitionLoader;
import com.meterian.factory.definition.FactoryDefinition;
import com.meterian.factory.definition.FolderDefinitionFiles;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** The command graph: writes the workflow graph into an HTML file, and opens the file in the browser. */
public final class GraphCommand {

    static final String FILE_NAME = "workflow-graph.html";
    private static final String FACTORY_FOLDER = ".factory";

    private final Path currentFolder;
    private final FileOpener fileOpener;
    private final PrintStream output;
    private final PrintStream errors;

    public GraphCommand(Path currentFolder, FileOpener fileOpener, PrintStream output, PrintStream errors) {
        this.currentFolder = currentFolder;
        this.fileOpener = fileOpener;
        this.output = output;
        this.errors = errors;
    }

    /**
     * Shows the graph of the definition folder. Without it, shows .factory of the current folder, or else the
     * built-in definition.
     */
    public void run(Optional<Path> definitionFolder) throws DefinitionException, IOException {
        Optional<Path> folder = definitionFolder.or(this::findFactoryFolder);
        String source = folder.map(Path::toString).orElse("the built-in definition");
        String graph = MermaidGraph.write(loadDefinition(folder).workflow());
        Path file = Files.writeString(currentFolder.resolve(FILE_NAME), GraphPage.render(source, graph));
        output.println("The definition: " + source);
        output.println("The workflow graph: " + file);
        openFile(file);
    }

    private Optional<Path> findFactoryFolder() {
        return Optional.of(currentFolder.resolve(FACTORY_FOLDER)).filter(Files::isDirectory);
    }

    private static FactoryDefinition loadDefinition(Optional<Path> folder) throws DefinitionException {
        return folder.isPresent()
                ? DefinitionLoader.load(new FolderDefinitionFiles(folder.get()))
                : BuiltInDefinition.load();
    }

    private void openFile(Path file) {
        try {
            fileOpener.open(file);
        } catch (IOException exception) {
            errors.println("The command open does not start. Open the file in your browser.");
        }
    }
}
