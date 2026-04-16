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
import com.example.resumeanalyzer.model.LoginRequest;
import com.example.resumeanalyzer.network.RetrofitClient;
import com.google.android.material.button.MaterialButton;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RecruiterLoginActivity extends AppCompatActivity {

    private EditText etEmail;
    private EditText etPassword;
    private MaterialButton btnLogin;
    private TextView tvGoSignup;
    private View progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recruiter_login);

        etEmail = findViewById(R.id.etRecruiterEmail);
        etPassword = findViewById(R.id.etRecruiterPassword);
        btnLogin = findViewById(R.id.btnRecruiterLogin);
        tvGoSignup = findViewById(R.id.tvGoSignup);
        progressBar = findViewById(R.id.loginProgress);

        btnLogin.setOnClickListener(v -> login());
        tvGoSignup.setOnClickListener(v -> {
            startActivity(new Intent(this, RecruiterSignupActivity.class));
            overridePendingTransition(R.anim.slide_in_right, R.anim.fade_out);
        });
    }

    private void login() {
        String email = etEmail.getText().toString().trim().toLowerCase();
        String password = etPassword.getText().toString();

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError(getString(R.string.auth_invalid_email));
            return;
        }
        if (password.length() < 6) {
            etPassword.setError(getString(R.string.auth_password_min));
            return;
        }

        setLoading(true);
        Call<AuthResponse> call = RetrofitClient.getApi(this)
                .loginRecruiter(new LoginRequest(email, password));

        call.enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                setLoading(false);

                if (!response.isSuccessful() || response.body() == null) {
                    Toast.makeText(
                            RecruiterLoginActivity.this,
                            getString(R.string.auth_login_failed_code, response.code()),
                            Toast.LENGTH_LONG
                    ).show();
                    return;
                }

                AuthResponse body = response.body();
                if (body.getSessionToken() == null || body.getSessionToken().trim().isEmpty()) {
                    Toast.makeText(RecruiterLoginActivity.this, R.string.auth_session_token_missing, Toast.LENGTH_LONG).show();
                    return;
                }

                AuthSessionStore sessionStore = new AuthSessionStore(RecruiterLoginActivity.this);
                sessionStore.saveAuthSession(body);
                RetrofitClient.setSessionToken(body.getSessionToken());

                Intent intent = new Intent(RecruiterLoginActivity.this, RecruiterDashboardActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                overridePendingTransition(R.anim.fade_in, R.anim.fade_out);
            }

            @Override
            public void onFailure(Call<AuthResponse> call, Throwable t) {
                setLoading(false);
                Toast.makeText(RecruiterLoginActivity.this, getString(R.string.auth_network_failed), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
        tvGoSignup.setEnabled(!loading);
    }
}

