package com.example.fpvfleet.maintenance;

public class MaintenanceDataNotFoundException extends RuntimeException {

    public MaintenanceDataNotFoundException(Long droneId) {
        super("Сервіс обслуговування не має даних про дрон " + droneId);
    }
}
