package com.example.fpvfleet.maintenance;

public interface MaintenanceStatusLookup {

    MaintenanceSummary findStatus(Long droneId);
}
