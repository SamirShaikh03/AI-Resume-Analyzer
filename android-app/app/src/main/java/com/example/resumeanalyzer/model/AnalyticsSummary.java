package com.example.resumeanalyzer.model;

import com.google.gson.annotations.SerializedName;

public class AnalyticsSummary {

    @SerializedName("total_screenings")
    private int totalScreenings;

    @SerializedName("unique_candidates")
    private int uniqueCandidates;

    @SerializedName("average_score")
    private double averageScore;

    @SerializedName("highest_score")
    private int highestScore;

    @SerializedName("lowest_score")
    private int lowestScore;

    public int getTotalScreenings() {
        return totalScreenings;
    }

    public int getUniqueCandidates() {
        return uniqueCandidates;
    }

    public double getAverageScore() {
        return averageScore;
    }

    public int getHighestScore() {
        return highestScore;
    }

    public int getLowestScore() {
        return lowestScore;
    }
}

