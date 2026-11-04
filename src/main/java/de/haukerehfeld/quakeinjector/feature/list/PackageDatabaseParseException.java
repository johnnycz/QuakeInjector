package de.haukerehfeld.quakeinjector.feature.list;

public class PackageDatabaseParseException extends RuntimeException {
    public PackageDatabaseParseException(String message) {
        super(message);
    }

    public PackageDatabaseParseException(Throwable cause) {
        super(cause);
    }
}
