package fintrack.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.NoSuchFileException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Read-eval-print loop: prompt, tokenize, dispatch, and report errors without ever crashing (NFR-05). */
public final class CommandLoop {

    private static final String PROMPT = "fintrack> ";

    private final BufferedReader in;
    private final PrintStream out;
    private final Map<String, CliCommand> commands;

    public CommandLoop(BufferedReader in, PrintStream out, Map<String, CliCommand> commands) {
        this.in = in;
        this.out = out;
        this.commands = commands;
    }

    /** Runs until {@code exit} or the end of the input. */
    public void run() {
        while (true) {
            out.print(PROMPT);
            out.flush();
            String line;
            try {
                line = in.readLine();
            } catch (IOException e) {
                out.println("Error: cannot read input: " + e.getMessage());
                return;
            }
            if (line == null) {
                out.println();
                return;
            }
            if (execute(line)) {
                return;
            }
        }
    }

    /** @return true if the command was {@code exit} */
    private boolean execute(String line) {
        try {
            List<String> tokens = Tokenizer.split(line);
            if (tokens.isEmpty()) {
                return false;
            }
            String name = tokens.get(0).toLowerCase(Locale.ROOT);
            CliCommand command = commands.get(name);
            if (command == null) {
                out.println("Unknown command '" + tokens.get(0) + "'. Type 'help' to see all commands.");
                return false;
            }
            command.run(tokens.subList(1, tokens.size()));
            return name.equals("exit");
        } catch (NoSuchFileException e) {
            out.println("Error: File not found: " + e.getFile());
        } catch (IllegalArgumentException | IOException e) {
            out.println("Error: " + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
        } catch (Exception e) {
            // Last resort: a bug must not end the session and lose the user's place (NFR-05)
            out.println("Error: unexpected problem (" + e + ")");
        }
        return false;
    }
}
