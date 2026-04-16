package com.example.resumeanalyzer.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class RankingsResponse {

    private RecruiterProfile recruiter;

    @SerializedName("sort_by")
    private String sortBy;

    private String order;

    @SerializedName("total_candidates")
    private int totalCandidates;

    private List<RankingItem> rankings;
    private String error;

    public RecruiterProfile getRecruiter() {
        return recruiter;
    }

    public String getSortBy() {
        return sortBy;
    }

    public String getOrder() {
        return order;
    }

    public int getTotalCandidates() {
        return totalCandidates;
    }

    public List<RankingItem> getRankings() {
        return rankings;
    }

    public String getError() {
        return error;
    }
}

