package fintrack.cli;

import java.util.List;

/** One console command, e.g. {@code add}. The loop passes the tokens after the command name. */
public interface CliCommand {

    String name();

    /** Syntax plus an example ("e.g. ..."), shown by {@code help} (FR-14). */
    String usage();

    void run(List<String> args) throws Exception;
}
