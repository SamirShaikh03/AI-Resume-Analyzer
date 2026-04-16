package com.example.resumeanalyzer;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.AnimationUtils;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.resumeanalyzer.auth.AuthSessionStore;
import com.example.resumeanalyzer.model.SessionResponse;
import com.example.resumeanalyzer.network.RetrofitClient;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DELAY_MS = 1700L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        ImageView imgLogo = findViewById(R.id.imgSplashLogo);
        TextView tvTitle = findViewById(R.id.tvSplashTitle);
        TextView tvTagline = findViewById(R.id.tvSplashTagline);

        playFadeIn(imgLogo);
        playFadeIn(tvTitle);
        playFadeIn(tvTagline);

        new Handler(Looper.getMainLooper()).postDelayed(this::restoreOrRoute, SPLASH_DELAY_MS);
    }

    private void restoreOrRoute() {
        AuthSessionStore sessionStore = new AuthSessionStore(this);
        String token = sessionStore.getSessionToken();

        if (token == null) {
            openLogin();
            return;
        }

        RetrofitClient.setSessionToken(token);
        RetrofitClient.getApi(this).verifySession().enqueue(new Callback<SessionResponse>() {
            @Override
            public void onResponse(Call<SessionResponse> call, Response<SessionResponse> response) {
                if (response.isSuccessful() && response.body() != null && response.body().isAuthenticated()) {
                    Intent intent = new Intent(SplashActivity.this, RecruiterDashboardActivity.class);
                    startActivity(intent);
                    overridePendingTransition(R.anim.fade_in, R.anim.fade_out);
                    finish();
                    return;
                }

                sessionStore.clearSession();
                RetrofitClient.clearSessionToken();
                openLogin();
            }

            @Override
            public void onFailure(Call<SessionResponse> call, Throwable t) {
                // If network is unavailable on cold start, keep token and let recruiter retry from login.
                openLogin();
            }
        });
    }

    private void openLogin() {
        startActivity(new Intent(SplashActivity.this, RecruiterLoginActivity.class));
        overridePendingTransition(R.anim.fade_in, R.anim.fade_out);
        finish();
    }

    private void playFadeIn(View view) {
        view.startAnimation(AnimationUtils.loadAnimation(this, R.anim.fade_in));
    }
}
