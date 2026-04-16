package com.example.resumeanalyzer;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.resumeanalyzer.auth.AuthSessionStore;
import com.example.resumeanalyzer.model.AnalyticsResponse;
import com.example.resumeanalyzer.model.AnalyticsSummary;
import com.example.resumeanalyzer.model.ApiMessageResponse;
import com.example.resumeanalyzer.model.RankingItem;
import com.example.resumeanalyzer.model.RankingsResponse;
import com.example.resumeanalyzer.network.RetrofitClient;
import com.google.android.material.button.MaterialButton;

import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RecruiterDashboardActivity extends AppCompatActivity {

    private TextView tvWelcome;
    private TextView tvSummary;
    private TextView tvTopCandidates;
    private View progress;
    private MaterialButton btnRefresh;
    private AuthSessionStore sessionStore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recruiter_dashboard);

        sessionStore = new AuthSessionStore(this);
        String token = sessionStore.getSessionToken();
        if (token == null) {
            redirectToLogin();
            return;
        }
        RetrofitClient.setSessionToken(token);

        tvWelcome = findViewById(R.id.tvRecruiterWelcome);
        tvSummary = findViewById(R.id.tvAnalyticsSummary);
        tvTopCandidates = findViewById(R.id.tvTopCandidates);
        progress = findViewById(R.id.dashboardProgress);
        btnRefresh = findViewById(R.id.btnRefreshDashboard);

        MaterialButton btnScreen = findViewById(R.id.btnScreenCandidate);
        MaterialButton btnLogout = findViewById(R.id.btnLogout);

        String recruiterName = sessionStore.getRecruiterName();
        String recruiterCompany = sessionStore.getRecruiterCompany();
        if (recruiterName == null || recruiterName.trim().isEmpty()) {
            recruiterName = getString(R.string.dashboard_default_recruiter_name);
        }
        if (recruiterCompany == null || recruiterCompany.trim().isEmpty()) {
            tvWelcome.setText(getString(R.string.dashboard_welcome_name, recruiterName));
        } else {
            tvWelcome.setText(getString(R.string.dashboard_welcome_name_company, recruiterName, recruiterCompany));
        }

        btnScreen.setOnClickListener(v -> {
            startActivity(new Intent(this, UploadActivity.class));
            overridePendingTransition(R.anim.slide_in_right, R.anim.fade_out);
        });
        btnRefresh.setOnClickListener(v -> refreshDashboard());
        btnLogout.setOnClickListener(v -> logout());

        refreshDashboard();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sessionStore != null && sessionStore.hasSessionToken()) {
            refreshDashboard();
        }
    }

    private void refreshDashboard() {
        setLoading(true);
        fetchAnalytics();
        fetchRankings();
    }

    private void fetchAnalytics() {
        RetrofitClient.getApi(this).getRecruiterAnalytics().enqueue(new Callback<AnalyticsResponse>() {
            @Override
            public void onResponse(Call<AnalyticsResponse> call, Response<AnalyticsResponse> response) {
                if (response.code() == 401) {
                    onSessionExpired();
                    return;
                }

                if (response.isSuccessful() && response.body() != null && response.body().getSummary() != null) {
                    AnalyticsSummary summary = response.body().getSummary();
                    String text = getString(
                            R.string.dashboard_summary_template,
                            summary.getTotalScreenings(),
                            summary.getUniqueCandidates(),
                            summary.getAverageScore(),
                            summary.getHighestScore(),
                            summary.getLowestScore()
                    );
                    tvSummary.setText(text);
                } else {
                    tvSummary.setText(getString(R.string.dashboard_summary_unavailable));
                }
                setLoading(false);
            }

            @Override
            public void onFailure(Call<AnalyticsResponse> call, Throwable t) {
                tvSummary.setText(getString(R.string.dashboard_summary_unavailable));
                setLoading(false);
            }
        });
    }

    private void fetchRankings() {
        RetrofitClient.getApi(this).getRecruiterRankings("score", "desc", 5)
                .enqueue(new Callback<RankingsResponse>() {
                    @Override
                    public void onResponse(Call<RankingsResponse> call, Response<RankingsResponse> response) {
                        if (response.code() == 401) {
                            onSessionExpired();
                            return;
                        }

                        if (!response.isSuccessful() || response.body() == null) {
                            tvTopCandidates.setText(R.string.dashboard_rankings_unavailable);
                            return;
                        }

                        List<RankingItem> rankings = response.body().getRankings();
                        if (rankings == null || rankings.isEmpty()) {
                            tvTopCandidates.setText(R.string.dashboard_rankings_empty);
                            return;
                        }

                        StringBuilder builder = new StringBuilder();
                        int count = Math.min(rankings.size(), 5);
                        for (int i = 0; i < count; i++) {
                            RankingItem item = rankings.get(i);
                            builder.append(i + 1)
                                    .append(". ")
                                    .append(item.getCandidateName())
                                    .append(" (Score: ")
                                    .append(item.getBestScore())
                                    .append(", Avg: ")
                                    .append(String.format(Locale.getDefault(), "%.1f", item.getAverageScore()))
                                    .append(")");

                            if (i < count - 1) {
                                builder.append("\n\n");
                            }
                        }
                        tvTopCandidates.setText(builder.toString());
                    }

                    @Override
                    public void onFailure(Call<RankingsResponse> call, Throwable t) {
                        tvTopCandidates.setText(R.string.dashboard_rankings_unavailable);
                    }
                });
    }

    private void logout() {
        RetrofitClient.getApi(this).logoutRecruiter().enqueue(new Callback<ApiMessageResponse>() {
            @Override
            public void onResponse(Call<ApiMessageResponse> call, Response<ApiMessageResponse> response) {
                clearAndGoLogin();
            }

            @Override
            public void onFailure(Call<ApiMessageResponse> call, Throwable t) {
                clearAndGoLogin();
            }
        });
    }

    private void onSessionExpired() {
        Toast.makeText(this, R.string.auth_session_expired, Toast.LENGTH_LONG).show();
        clearAndGoLogin();
    }

    private void clearAndGoLogin() {
        sessionStore.clearSession();
        RetrofitClient.clearSessionToken();
        redirectToLogin();
    }

    private void redirectToLogin() {
        Intent intent = new Intent(this, RecruiterLoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        overridePendingTransition(R.anim.fade_in, R.anim.fade_out);
        finish();
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnRefresh.setEnabled(!loading);
    }
}

