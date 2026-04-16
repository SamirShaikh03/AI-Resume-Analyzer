package com.example.resumeanalyzer.model;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

public class RankingItem implements Serializable {

    @SerializedName("candidate_id")
    private int candidateId;

    @SerializedName("candidate_name")
    private String candidateName;

    @SerializedName("candidate_email")
    private String candidateEmail;

    @SerializedName("best_score")
    private int bestScore;

    @SerializedName("average_score")
    private double averageScore;

    @SerializedName("total_screenings")
    private int totalScreenings;

    @SerializedName("last_analyzed_at")
    private String lastAnalyzedAt;

    public int getCandidateId() {
        return candidateId;
    }

    public String getCandidateName() {
        return candidateName;
    }

    public String getCandidateEmail() {
        return candidateEmail;
    }

    public int getBestScore() {
        return bestScore;
    }

    public double getAverageScore() {
        return averageScore;
    }

    public int getTotalScreenings() {
        return totalScreenings;
    }

    public String getLastAnalyzedAt() {
        return lastAnalyzedAt;
    }
}

