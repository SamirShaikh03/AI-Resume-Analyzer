package com.example.resumeanalyzer;

import android.animation.ObjectAnimator;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.resumeanalyzer.model.AnalysisResult;
import com.example.resumeanalyzer.network.RetrofitClient;
import com.google.android.material.button.MaterialButton;
import com.google.gson.Gson;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class UploadActivity extends AppCompatActivity {

    private static final String PREF_NAME = "resume_analyzer_prefs";
    private static final String KEY_LATEST_ANALYSIS = "latest_analysis";
    private static final String KEY_HISTORY_COUNT = "history_count";

    private TextView tvFileName;
    private TextView tvStatus;
    private MaterialButton btnSelectFile;
    private MaterialButton btnAnalyze;
    private ProgressBar progressBar;

    private EditText etCandidateName;
    private EditText etCandidateEmail;
    private EditText etCandidatePhone;
    private EditText etCandidateCollege;
    private EditText etCandidateGradYear;

    private Uri selectedFileUri = null;
    private ObjectAnimator pulseAnimatorX;
    private ObjectAnimator pulseAnimatorY;

    private final ActivityResultLauncher<Intent> filePickerLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                            selectedFileUri = result.getData().getData();
                            String fileName = getFileName(selectedFileUri);

                            tvFileName.setText(fileName);
                            tvFileName.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                            btnAnalyze.setEnabled(true);
                            startAnalyzeButtonPulse();
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_upload);

        tvFileName = findViewById(R.id.tvFileName);
        tvStatus = findViewById(R.id.tvStatus);
        btnSelectFile = findViewById(R.id.btnSelectFile);
        btnAnalyze = findViewById(R.id.btnAnalyze);
        progressBar = findViewById(R.id.progressBar);

        etCandidateName = findViewById(R.id.etCandidateName);
        etCandidateEmail = findViewById(R.id.etCandidateEmail);
        etCandidatePhone = findViewById(R.id.etCandidatePhone);
        etCandidateCollege = findViewById(R.id.etCandidateCollege);
        etCandidateGradYear = findViewById(R.id.etCandidateGradYear);

        btnSelectFile.setOnClickListener(v -> openFilePicker());
        btnAnalyze.setOnClickListener(v -> uploadResume());
    }

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/pdf");
        filePickerLauncher.launch(intent);
    }

    private String getFileName(Uri uri) {
        String fileName = getString(R.string.unknown_file_name);
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (nameIndex >= 0) {
                    fileName = cursor.getString(nameIndex);
                }
            }
        }
        return fileName;
    }

    private void uploadResume() {
        if (selectedFileUri == null) {
            Toast.makeText(this, getString(R.string.toast_select_file_first), Toast.LENGTH_SHORT).show();
            return;
        }

        String fullName = etCandidateName.getText().toString().trim();
        String email = etCandidateEmail.getText().toString().trim().toLowerCase();
        String phone = etCandidatePhone.getText().toString().trim();
        String college = etCandidateCollege.getText().toString().trim();
        String graduationYear = etCandidateGradYear.getText().toString().trim();

        if (fullName.isEmpty()) {
            etCandidateName.setError(getString(R.string.candidate_name_required));
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etCandidateEmail.setError(getString(R.string.auth_invalid_email));
            return;
        }

        String originalFileName = getFileName(selectedFileUri);
        String mimeType = getMimeType(selectedFileUri);
        if (!isSupportedMimeType(mimeType)) {
            Toast.makeText(this, getString(R.string.toast_unsupported_file), Toast.LENGTH_LONG).show();
            return;
        }

        showLoading(true);

        try {
            File tempFile = copyUriToTempFile(selectedFileUri, originalFileName);
            if (tempFile == null) {
                showLoading(false);
                Toast.makeText(this, getString(R.string.toast_failed_read_pdf), Toast.LENGTH_SHORT).show();
                return;
            }

            RequestBody requestBody = RequestBody.create(MediaType.parse(mimeType), tempFile);
            MultipartBody.Part filePart = MultipartBody.Part.createFormData("resume", tempFile.getName(), requestBody);

            Call<AnalysisResult> call = RetrofitClient.getApi(this).analyzeResume(
                    filePart,
                    createPart(fullName),
                    createPart(email),
                    createPartOrNull(phone),
                    createPartOrNull(college),
                    createPartOrNull(graduationYear)
            );

            call.enqueue(new Callback<AnalysisResult>() {
                @Override
                public void onResponse(Call<AnalysisResult> call, Response<AnalysisResult> response) {
                    showLoading(false);

                    if (response.isSuccessful() && response.body() != null) {
                        AnalysisResult result = response.body();

                        if (result.getError() != null && !result.getError().trim().isEmpty()) {
                            Toast.makeText(
                                    UploadActivity.this,
                                    getString(R.string.toast_backend_error_prefix, result.getError()),
                                    Toast.LENGTH_LONG
                            ).show();
                            return;
                        }

                        saveAnalysisLocally(result);

                        Intent intent = new Intent(UploadActivity.this, ResultActivity.class);
                        intent.putExtra("result", result);
                        startActivity(intent);
                        overridePendingTransition(R.anim.slide_in_right, R.anim.fade_out);

                    } else {
                        Toast.makeText(
                                UploadActivity.this,
                                getString(R.string.toast_server_error_code, response.code()),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }

                @Override
                public void onFailure(Call<AnalysisResult> call, Throwable t) {
                    showLoading(false);

                    String message = (t.getMessage() == null)
                            ? getString(R.string.toast_unknown_network_error)
                            : t.getMessage();
                    if (message.toLowerCase().contains("failed to connect")
                            || message.toLowerCase().contains("timeout")) {
                        message = getString(R.string.toast_backend_unreachable);
                    }

                    Toast.makeText(UploadActivity.this, message, Toast.LENGTH_LONG).show();
                }
            });

        } catch (Exception e) {
            showLoading(false);
            Toast.makeText(this, getString(R.string.toast_generic_error, e.getMessage()), Toast.LENGTH_LONG).show();
        }
    }

    private RequestBody createPart(String value) {
        return RequestBody.create(MultipartBody.FORM, value);
    }

    private RequestBody createPartOrNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return createPart(value.trim());
    }

    private File copyUriToTempFile(Uri uri, String originalFileName) {
        try {
            InputStream inputStream = getContentResolver().openInputStream(uri);
            if (inputStream == null) {
                return null;
            }

            String safeName = (originalFileName == null || originalFileName.trim().isEmpty())
                    ? "resume_upload.pdf"
                    : originalFileName.replaceAll("[^a-zA-Z0-9._-]", "_");
            File tempFile = new File(getCacheDir(), safeName);
            FileOutputStream outputStream = new FileOutputStream(tempFile);

            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }

            inputStream.close();
            outputStream.close();
            return tempFile;

        } catch (Exception e) {
            return null;
        }
    }

    private String getMimeType(Uri uri) {
        String mimeType = getContentResolver().getType(uri);
        if (mimeType != null && !mimeType.trim().isEmpty()) {
            return mimeType;
        }

        String fileName = getFileName(uri).toLowerCase();
        if (fileName.endsWith(".pdf")) {
            return "application/pdf";
        }
        return "application/octet-stream";
    }

    private boolean isSupportedMimeType(String mimeType) {
        return "application/pdf".equals(mimeType);
    }

    private void saveAnalysisLocally(AnalysisResult result) {
        SharedPreferences preferences = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        int oldCount = preferences.getInt(KEY_HISTORY_COUNT, 0);

        preferences.edit()
                .putString(KEY_LATEST_ANALYSIS, new Gson().toJson(result))
                .putInt(KEY_HISTORY_COUNT, oldCount + 1)
                .apply();
    }

    private void showLoading(boolean isLoading) {
        if (isLoading) {
            stopAnalyzeButtonPulse();
            progressBar.setVisibility(View.VISIBLE);
            tvStatus.setVisibility(View.VISIBLE);
            tvStatus.setText(getString(R.string.status_screening_in_progress));
            btnAnalyze.setEnabled(false);
            btnSelectFile.setEnabled(false);
        } else {
            progressBar.setVisibility(View.GONE);
            tvStatus.setVisibility(View.GONE);
            btnSelectFile.setEnabled(true);
            btnAnalyze.setEnabled(selectedFileUri != null);

            if (selectedFileUri != null) {
                startAnalyzeButtonPulse();
            }
        }
    }

    private void startAnalyzeButtonPulse() {
        stopAnalyzeButtonPulse();

        pulseAnimatorX = ObjectAnimator.ofFloat(btnAnalyze, View.SCALE_X, 1f, 1.04f);
        pulseAnimatorX.setDuration(650);
        pulseAnimatorX.setRepeatMode(ObjectAnimator.REVERSE);
        pulseAnimatorX.setRepeatCount(ObjectAnimator.INFINITE);
        pulseAnimatorX.start();

        pulseAnimatorY = ObjectAnimator.ofFloat(btnAnalyze, View.SCALE_Y, 1f, 1.04f);
        pulseAnimatorY.setDuration(650);
        pulseAnimatorY.setRepeatMode(ObjectAnimator.REVERSE);
        pulseAnimatorY.setRepeatCount(ObjectAnimator.INFINITE);
        pulseAnimatorY.start();
    }

    private void stopAnalyzeButtonPulse() {
        if (pulseAnimatorX != null) {
            pulseAnimatorX.cancel();
            pulseAnimatorX = null;
        }

        if (pulseAnimatorY != null) {
            pulseAnimatorY.cancel();
            pulseAnimatorY = null;
        }

        btnAnalyze.setScaleX(1f);
        btnAnalyze.setScaleY(1f);
    }

    @Override
    protected void onDestroy() {
        stopAnalyzeButtonPulse();
        super.onDestroy();
    }
}
