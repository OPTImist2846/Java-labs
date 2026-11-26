package com.example.fpvfleet.maintenance;

import java.util.List;

public interface ServiceDueLookup {

    List<MaintenanceSummary> findDueForService();
}
