package com.example.resumeanalyzer.model;

import com.google.gson.annotations.SerializedName;

public class DailyTrend {

    private String date;
    private int screenings;

    @SerializedName("average_score")
    private double averageScore;

    public String getDate() {
        return date;
    }

    public int getScreenings() {
        return screenings;
    }

    public double getAverageScore() {
        return averageScore;
    }
}

