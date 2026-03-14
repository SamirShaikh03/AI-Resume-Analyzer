package com.example.resumeanalyzer;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.animation.AnimationUtils;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.resumeanalyzer.model.AnalysisResult;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.gson.Gson;

public class MainActivity extends AppCompatActivity {

    private static final String PREF_NAME = "resume_analyzer_prefs";
    private static final String KEY_LATEST_ANALYSIS = "latest_analysis";
    private static final String KEY_HISTORY_COUNT = "history_count";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        MaterialButton btnUploadResume = findViewById(R.id.btnUploadResume);
        MaterialButton btnViewPrevious = findViewById(R.id.btnViewPrevious);
        MaterialCardView cardHero = findViewById(R.id.cardHero);
        TextView tvHistoryHint = findViewById(R.id.tvHistoryHint);

        SharedPreferences prefs = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        int historyCount = prefs.getInt(KEY_HISTORY_COUNT, 0);

        if (historyCount > 0) {
            tvHistoryHint.setText(getString(R.string.recent_analyses_saved, historyCount));
        }

        cardHero.startAnimation(AnimationUtils.loadAnimation(this, R.anim.fade_in));

        btnUploadResume.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, UploadActivity.class));
            overridePendingTransition(R.anim.slide_in_right, R.anim.fade_out);
        });

        btnViewPrevious.setOnClickListener(v -> openLatestAnalysis());
    }

    private void openLatestAnalysis() {
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String latestAnalysisJson = prefs.getString(KEY_LATEST_ANALYSIS, null);

        if (latestAnalysisJson == null || latestAnalysisJson.trim().isEmpty()) {
            Toast.makeText(this, getString(R.string.no_previous_result), Toast.LENGTH_SHORT).show();
            return;
        }

        AnalysisResult latestResult = new Gson().fromJson(latestAnalysisJson, AnalysisResult.class);
        if (latestResult == null) {
            Toast.makeText(this, getString(R.string.no_previous_result), Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(MainActivity.this, ResultActivity.class);
        intent.putExtra("result", latestResult);
        startActivity(intent);
        overridePendingTransition(R.anim.slide_in_right, R.anim.fade_out);
    }
}
