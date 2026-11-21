package fintrack.service;

import fintrack.importer.RowError;

import java.util.List;

/** What an import did: shown to the user after {@code import <file>} (FR-02). */
public record ImportSummary(String formatName, int imported, int duplicates, List<RowError> errors) {

    public ImportSummary {
        errors = List.copyOf(errors);
    }
}
