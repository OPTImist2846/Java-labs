package com.example.fpvmaintenance.exception;

public class MaintenanceRecordNotFoundException extends RuntimeException {

    private final Long droneId;

    public MaintenanceRecordNotFoundException(Long droneId) {
        super("Запис обслуговування для дрона " + droneId + " не знайдено");
        this.droneId = droneId;
    }

    public Long getDroneId() {
        return droneId;
    }
}
