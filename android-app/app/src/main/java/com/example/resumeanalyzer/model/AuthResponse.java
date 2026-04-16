package com.example.resumeanalyzer.model;

import com.google.gson.annotations.SerializedName;

public class AuthResponse {

    private String message;

    @SerializedName("session_token")
    private String sessionToken;

    private RecruiterProfile recruiter;
    private String error;

    public String getMessage() {
        return message;
    }

    public String getSessionToken() {
        return sessionToken;
    }

    public RecruiterProfile getRecruiter() {
        return recruiter;
    }

    public String getError() {
        return error;
    }
}

