package com.example.fpvfleet.maintenance;

public class DroneNotAirworthyException extends RuntimeException {

    public DroneNotAirworthyException(Long droneId, String reason) {
        super("Дрон " + droneId + " не допущено до польоту: " + reason);
    }
}
