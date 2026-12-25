package com.meterian.factory.graph;

import com.meterian.factory.web.Html;

/** Writes the HTML page that shows a Mermaid graph. The browser loads Mermaid from a public server. */
final class GraphPage {

    private static final String MERMAID_ADDRESS = "https://cdn.jsdelivr.net/npm/mermaid@13.0.0/dist/mermaid.min.js";
    /** The browser refuses the script when its content does not have this hash. */
    private static final String MERMAID_HASH =
            "sha384-TxQHtmX41zT7+Usuq2Lc2q3Scx8O5jnvSSzQp9Gc4i6ikEsihcZ8gi3eLehP3b5F";

    private GraphPage() {
    }

    static String render(String source, String mermaidGraph) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                <meta charset="utf-8">
                <title>The workflow graph</title>
                <style>
                body { font-family: system-ui, sans-serif; margin: 2rem; background: #ffffff; color: #111827; }
                </style>
                </head>
                <body>
                <h1>The workflow graph</h1>
                <p>Source: %s</p>
                <p>Blue: the action runs automatically. Yellow: the state waits for you. Green: the finish.</p>
                <pre class="mermaid">
                %s</pre>
                <script src="%s" integrity="%s" crossorigin="anonymous"></script>
                <script>mermaid.initialize({ startOnLoad: true });</script>
                </body>
                </html>
                """.formatted(Html.escape(source), Html.escape(mermaidGraph), MERMAID_ADDRESS, MERMAID_HASH);
    }
}
