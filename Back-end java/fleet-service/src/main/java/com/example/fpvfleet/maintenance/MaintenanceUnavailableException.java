package com.example.fpvfleet.maintenance;

public class MaintenanceUnavailableException extends RuntimeException {

    public MaintenanceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
