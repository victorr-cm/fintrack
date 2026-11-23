package fintrack.cli;

import java.io.IOException;

/** Asks the user a yes/no question on the console (FR-10: overwrite only after the user confirms). */
@FunctionalInterface
public interface Confirm {

    /** @return true only if the user answered y or yes */
    boolean ask(String question) throws IOException;
}
