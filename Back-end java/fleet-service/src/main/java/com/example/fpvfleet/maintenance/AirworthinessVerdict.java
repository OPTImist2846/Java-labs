package com.example.fpvfleet.maintenance;

public record AirworthinessVerdict(Long droneId, boolean airworthy, String reason) {
}
