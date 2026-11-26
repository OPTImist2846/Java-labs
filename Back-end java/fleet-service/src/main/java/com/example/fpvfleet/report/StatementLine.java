package com.example.fpvfleet.report;

public record StatementLine(int number, String date, String drone, String environment, int minutes, String amount) {
}
