package com.example.resumeanalyzer.auth;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.resumeanalyzer.model.AuthResponse;
import com.example.resumeanalyzer.model.RecruiterProfile;

public class AuthSessionStore {

    private static final String PREF_NAME = "recruiter_auth_prefs";
    private static final String KEY_TOKEN = "session_token";
    private static final String KEY_RECRUITER_ID = "recruiter_id";
    private static final String KEY_RECRUITER_NAME = "recruiter_name";
    private static final String KEY_RECRUITER_EMAIL = "recruiter_email";
    private static final String KEY_RECRUITER_COMPANY = "recruiter_company";

    private final SharedPreferences preferences;

    public AuthSessionStore(Context context) {
        this.preferences = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void saveAuthSession(AuthResponse response) {
        if (response == null || response.getSessionToken() == null || response.getSessionToken().trim().isEmpty()) {
            return;
        }

        SharedPreferences.Editor editor = preferences.edit();
        editor.putString(KEY_TOKEN, response.getSessionToken().trim());

        RecruiterProfile recruiter = response.getRecruiter();
        if (recruiter != null) {
            editor.putInt(KEY_RECRUITER_ID, recruiter.getId());
            editor.putString(KEY_RECRUITER_NAME, recruiter.getFullName());
            editor.putString(KEY_RECRUITER_EMAIL, recruiter.getEmail());
            editor.putString(KEY_RECRUITER_COMPANY, recruiter.getCompany());
        }

        editor.apply();
    }

    public String getSessionToken() {
        String token = preferences.getString(KEY_TOKEN, null);
        if (token == null) {
            return null;
        }
        token = token.trim();
        return token.isEmpty() ? null : token;
    }

    public boolean hasSessionToken() {
        return getSessionToken() != null;
    }

    public String getRecruiterName() {
        return preferences.getString(KEY_RECRUITER_NAME, null);
    }

    public String getRecruiterCompany() {
        return preferences.getString(KEY_RECRUITER_COMPANY, null);
    }

    public void clearSession() {
        preferences.edit().clear().apply();
    }
}

