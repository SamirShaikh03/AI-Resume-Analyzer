package com.example.resumeanalyzer.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class AnalyticsResponse {

    private RecruiterProfile recruiter;
    private AnalyticsSummary summary;

    @SerializedName("score_distribution")
    private ScoreDistribution scoreDistribution;

    @SerializedName("top_candidates")
    private List<RankingItem> topCandidates;

    @SerializedName("daily_trends")
    private List<DailyTrend> dailyTrends;

    private String error;

    public RecruiterProfile getRecruiter() {
        return recruiter;
    }

    public AnalyticsSummary getSummary() {
        return summary;
    }

    public ScoreDistribution getScoreDistribution() {
        return scoreDistribution;
    }

    public List<RankingItem> getTopCandidates() {
        return topCandidates;
    }

    public List<DailyTrend> getDailyTrends() {
        return dailyTrends;
    }

    public String getError() {
        return error;
    }
}

