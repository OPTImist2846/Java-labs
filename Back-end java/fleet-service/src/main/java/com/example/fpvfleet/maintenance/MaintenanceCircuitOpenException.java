package com.example.fpvfleet.maintenance;

public class MaintenanceCircuitOpenException extends RuntimeException {

    public MaintenanceCircuitOpenException(String circuitName, Throwable cause) {
        super("Виклики до сервісу обслуговування тимчасово зупинено: автоматичний вимикач '" + circuitName
                + "' розімкнено після серії збоїв, запит до сервісу не надсилався. Повторіть спробу пізніше", cause);
    }
}
