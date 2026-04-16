package com.example.resumeanalyzer.model;

public class SessionResponse {

    private boolean authenticated;
    private RecruiterProfile recruiter;
    private String error;

    public boolean isAuthenticated() {
        return authenticated;
    }

    public RecruiterProfile getRecruiter() {
        return recruiter;
    }

    public String getError() {
        return error;
    }
}

