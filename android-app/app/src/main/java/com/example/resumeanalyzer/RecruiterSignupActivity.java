package com.example.resumeanalyzer;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.resumeanalyzer.auth.AuthSessionStore;
import com.example.resumeanalyzer.model.AuthResponse;
import com.example.resumeanalyzer.network.RetrofitClient;
import com.google.android.material.button.MaterialButton;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RecruiterSignupActivity extends AppCompatActivity {

    private EditText etName;
    private EditText etEmail;
    private EditText etPassword;
    private EditText etPhone;
    private EditText etCompany;
    private EditText etDesignation;
    private MaterialButton btnSignup;
    private TextView tvGoLogin;
    private View progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recruiter_signup);

        etName = findViewById(R.id.etSignupName);
        etEmail = findViewById(R.id.etSignupEmail);
        etPassword = findViewById(R.id.etSignupPassword);
        etPhone = findViewById(R.id.etSignupPhone);
        etCompany = findViewById(R.id.etSignupCompany);
        etDesignation = findViewById(R.id.etSignupDesignation);
        btnSignup = findViewById(R.id.btnRecruiterSignup);
        tvGoLogin = findViewById(R.id.tvGoLogin);
        progressBar = findViewById(R.id.signupProgress);

        btnSignup.setOnClickListener(v -> signup());
        tvGoLogin.setOnClickListener(v -> {
            startActivity(new Intent(this, RecruiterLoginActivity.class));
            overridePendingTransition(R.anim.fade_in, R.anim.fade_out);
            finish();
        });
    }

    private void signup() {
        String fullName = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim().toLowerCase();
        String password = etPassword.getText().toString();
        String phone = etPhone.getText().toString().trim();
        String company = etCompany.getText().toString().trim();
        String designation = etDesignation.getText().toString().trim();

        if (fullName.isEmpty()) {
            etName.setError(getString(R.string.auth_name_required));
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError(getString(R.string.auth_invalid_email));
            return;
        }
        if (password.length() < 6) {
            etPassword.setError(getString(R.string.auth_password_min));
            return;
        }

        setLoading(true);
        Call<AuthResponse> call = RetrofitClient.getApi(this).signupRecruiter(
                fullName,
                email,
                password,
                normalizeOptional(phone),
                normalizeOptional(company),
                normalizeOptional(designation)
        );

        call.enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                setLoading(false);

                if (!response.isSuccessful() || response.body() == null) {
                    Toast.makeText(
                            RecruiterSignupActivity.this,
                            getString(R.string.auth_signup_failed_code, response.code()),
                            Toast.LENGTH_LONG
                    ).show();
                    return;
                }

                AuthResponse body = response.body();
                if (body.getSessionToken() == null || body.getSessionToken().trim().isEmpty()) {
                    Toast.makeText(RecruiterSignupActivity.this, R.string.auth_session_token_missing, Toast.LENGTH_LONG).show();
                    return;
                }

                AuthSessionStore sessionStore = new AuthSessionStore(RecruiterSignupActivity.this);
                sessionStore.saveAuthSession(body);
                RetrofitClient.setSessionToken(body.getSessionToken());

                Intent intent = new Intent(RecruiterSignupActivity.this, RecruiterDashboardActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                overridePendingTransition(R.anim.fade_in, R.anim.fade_out);
            }

            @Override
            public void onFailure(Call<AuthResponse> call, Throwable t) {
                setLoading(false);
                Toast.makeText(RecruiterSignupActivity.this, getString(R.string.auth_network_failed), Toast.LENGTH_LONG).show();
            }
        });
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? "" : trimmed;
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnSignup.setEnabled(!loading);
        tvGoLogin.setEnabled(!loading);
    }
}
