package com.example.fpvfleet.maintenance;

public interface AirworthinessCheck {

    AirworthinessVerdict check(Long droneId);
}
