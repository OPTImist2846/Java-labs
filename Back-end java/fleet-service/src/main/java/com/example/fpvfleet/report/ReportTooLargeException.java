package com.example.fpvfleet.report;

public class ReportTooLargeException extends RuntimeException {

    public ReportTooLargeException(long rows, int limit) {
        super("Звіт містить " + rows + " записів, а дозволено не більше " + limit
                + ". Звузьте вибірку або скористайтеся CSV-експортом");
    }
}
