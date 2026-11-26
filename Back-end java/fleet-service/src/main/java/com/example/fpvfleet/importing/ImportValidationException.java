package com.example.fpvfleet.importing;

public class ImportValidationException extends RuntimeException {

    private final int lineNumber;
    private final String reason;

    public ImportValidationException(int lineNumber, String message) {
        super("Рядок " + lineNumber + ": " + message);
        this.lineNumber = lineNumber;
        this.reason = message;
    }

    public String getReason() {
        return reason;
    }

    public int getLineNumber() {
        return lineNumber;
    }
}
