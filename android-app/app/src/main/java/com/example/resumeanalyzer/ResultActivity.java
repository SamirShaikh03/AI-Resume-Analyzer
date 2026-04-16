package com.example.resumeanalyzer;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.resumeanalyzer.model.AnalysisResult;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ResultActivity extends AppCompatActivity {

    private static final int PDF_PAGE_WIDTH = 595;
    private static final int PDF_PAGE_HEIGHT = 842;
    private static final int PDF_MARGIN = 40;

    private AnalysisResult currentResult;

    private final ActivityResultLauncher<Intent> createPdfLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        generateAndSavePdf(uri);
                        return;
                    }
                }
                Toast.makeText(this, getString(R.string.toast_pdf_create_cancelled), Toast.LENGTH_SHORT).show();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        AnalysisResult result = (AnalysisResult) getIntent().getSerializableExtra("result");
        if (result == null) {
            finish();
            return;
        }
        currentResult = result;

        TextView tvScore = findViewById(R.id.tvScore);
        CircularProgressIndicator scoreIndicator = findViewById(R.id.scoreIndicator);

        TextView tvDetectedCount = findViewById(R.id.tvDetectedCount);
        TextView tvMissingCount = findViewById(R.id.tvMissingCount);
        ChipGroup chipGroupDetected = findViewById(R.id.chipGroupDetected);
        ChipGroup chipGroupMissing = findViewById(R.id.chipGroupMissing);

        LinearLayout layoutSuggestions = findViewById(R.id.layoutSuggestions);

        MaterialButton btnAnalyzeAnother = findViewById(R.id.btnAnalyzeAnother);
        MaterialButton btnDownloadReport = findViewById(R.id.btnDownloadReport);
        MaterialButton btnBackHome = findViewById(R.id.btnBackHome);

        int score = result.getResumeScore();
        scoreIndicator.setMax(100);
        animateScore(scoreIndicator, tvScore, score);

        List<String> detected = result.getDetectedSkills();
        if (detected == null || detected.isEmpty()) {
            tvDetectedCount.setText(R.string.skills_found_zero);
            addChip(chipGroupDetected, getString(R.string.no_skills_detected_chip), R.color.chip_detected_bg, R.color.text_secondary);
        } else {
            tvDetectedCount.setText(getString(R.string.skills_found_count, detected.size()));
            for (String skill : detected) {
                addChip(chipGroupDetected, capitalizeFirst(skill), R.color.chip_detected_bg, R.color.score_good);
            }
        }

        List<String> missing = result.getMissingSkills();
        if (missing == null || missing.isEmpty()) {
            tvMissingCount.setText(R.string.skills_missing_zero);
            addChip(chipGroupMissing, getString(R.string.no_skill_gaps_chip), R.color.chip_detected_bg, R.color.score_good);
        } else {
            tvMissingCount.setText(getString(R.string.skills_missing_count, missing.size()));
            for (String skill : missing) {
                addChip(chipGroupMissing, capitalizeFirst(skill), R.color.chip_missing_bg, R.color.score_low);
            }
        }

        List<String> suggestions = result.getSuggestions();
        if (suggestions == null || suggestions.isEmpty()) {
            addSuggestionCard(layoutSuggestions, getString(R.string.strong_resume_msg));
        } else {
            for (String suggestion : suggestions) {
                addSuggestionCard(layoutSuggestions, suggestion);
            }
        }

        btnAnalyzeAnother.setOnClickListener(v -> {
            Intent intent = new Intent(ResultActivity.this, UploadActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.fade_out);
            finish();
        });

        btnDownloadReport.setOnClickListener(v -> openCreatePdfDocument());

        btnBackHome.setOnClickListener(v -> {
            Intent intent = new Intent(ResultActivity.this, RecruiterDashboardActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            overridePendingTransition(R.anim.fade_in, R.anim.fade_out);
            finish();
        });
    }

    private void animateScore(CircularProgressIndicator scoreIndicator, TextView tvScore, int score) {
        int indicatorColor;
        if (score >= 70) {
            indicatorColor = ContextCompat.getColor(this, R.color.score_good);
        } else if (score >= 40) {
            indicatorColor = ContextCompat.getColor(this, R.color.score_medium);
        } else {
            indicatorColor = ContextCompat.getColor(this, R.color.score_low);
        }

        scoreIndicator.setIndicatorColor(indicatorColor);
        tvScore.setTextColor(indicatorColor);

        ValueAnimator animator = ValueAnimator.ofInt(0, score);
        animator.setDuration(1200);
        animator.addUpdateListener(animation -> {
            int animatedScore = (int) animation.getAnimatedValue();
            tvScore.setText(String.valueOf(animatedScore));
            scoreIndicator.setProgressCompat(animatedScore, true);
        });
        animator.start();
    }

    private void addChip(ChipGroup chipGroup, String text, int backgroundColorRes, int textColorRes) {
        Chip chip = new Chip(this);
        chip.setText(text);
        chip.setCheckable(false);
        chip.setClickable(false);
        chip.setChipBackgroundColorResource(backgroundColorRes);
        chip.setTextColor(ContextCompat.getColor(this, textColorRes));
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        chipGroup.addView(chip);
    }

    private void addSuggestionCard(LinearLayout container, String text) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cardParams.bottomMargin = dpToPx(8);
        card.setLayoutParams(cardParams);
        card.setRadius(dpToPx(12));
        card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.surface_light));
        card.setStrokeWidth(dpToPx(1));
        card.setStrokeColor(ContextCompat.getColor(this, R.color.brand_tertiary));

        TextView textView = new TextView(this);
        textView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        textView.setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));
        textView.setText(text);
        textView.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);

        card.addView(textView);
        container.addView(card);
    }

    private void openCreatePdfDocument() {
        if (currentResult == null) {
            Toast.makeText(this, getString(R.string.toast_prepare_pdf_failed), Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/pdf");
        intent.putExtra(Intent.EXTRA_TITLE, getString(R.string.pdf_report_default_name));
        createPdfLauncher.launch(intent);
    }

    private void generateAndSavePdf(Uri uri) {
        if (currentResult == null) {
            Toast.makeText(this, getString(R.string.toast_prepare_pdf_failed), Toast.LENGTH_SHORT).show();
            return;
        }

        PdfDocument document = new PdfDocument();
        Paint titlePaint = new Paint();
        titlePaint.setColor(ContextCompat.getColor(this, R.color.text_primary));
        titlePaint.setTextSize(20f);
        titlePaint.setFakeBoldText(true);

        Paint sectionPaint = new Paint();
        sectionPaint.setColor(ContextCompat.getColor(this, R.color.brand_primary));
        sectionPaint.setTextSize(14f);
        sectionPaint.setFakeBoldText(true);

        Paint bodyPaint = new Paint();
        bodyPaint.setColor(ContextCompat.getColor(this, R.color.text_primary));
        bodyPaint.setTextSize(12f);

        int pageNumber = 1;
        PdfDocument.Page page = document.startPage(new PdfDocument.PageInfo.Builder(
                PDF_PAGE_WIDTH,
                PDF_PAGE_HEIGHT,
                pageNumber
        ).create());

        Canvas canvas = page.getCanvas();
        int y = PDF_MARGIN;
        int maxTextWidth = PDF_PAGE_WIDTH - (PDF_MARGIN * 2);

        canvas.drawText(getString(R.string.analysis_result_title), PDF_MARGIN, y, titlePaint);
        y += 26;

        String generatedOn = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                .format(new Date());
        canvas.drawText(getString(R.string.pdf_generated_on, generatedOn), PDF_MARGIN, y, bodyPaint);
        y += 24;

        List<String> lines = buildPdfLines(currentResult);
        for (String line : lines) {
            Paint paint = line.startsWith("##") ? sectionPaint : bodyPaint;
            String renderLine = line.startsWith("##") ? line.substring(2).trim() : line;

            List<String> wrapped = wrapText(renderLine, paint, maxTextWidth);
            for (String text : wrapped) {
                if (y > PDF_PAGE_HEIGHT - PDF_MARGIN) {
                    document.finishPage(page);
                    pageNumber++;
                    page = document.startPage(new PdfDocument.PageInfo.Builder(
                            PDF_PAGE_WIDTH,
                            PDF_PAGE_HEIGHT,
                            pageNumber
                    ).create());
                    canvas = page.getCanvas();
                    y = PDF_MARGIN;
                }

                canvas.drawText(text, PDF_MARGIN, y, paint);
                y += line.startsWith("##") ? 22 : 18;
            }
            y += line.startsWith("##") ? 4 : 2;
        }

        document.finishPage(page);

        try (OutputStream outputStream = getContentResolver().openOutputStream(uri)) {
            if (outputStream == null) {
                Toast.makeText(this, getString(R.string.toast_pdf_save_failed), Toast.LENGTH_LONG).show();
                document.close();
                return;
            }
            document.writeTo(outputStream);
            Toast.makeText(this, getString(R.string.toast_pdf_saved), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.toast_pdf_save_failed), Toast.LENGTH_LONG).show();
        } finally {
            document.close();
        }
    }

    private List<String> buildPdfLines(AnalysisResult result) {
        List<String> lines = new ArrayList<>();
        lines.add("## " + getString(R.string.resume_score_label));
        lines.add(String.valueOf(result.getResumeScore()));
        lines.add("");

        lines.add("## " + getString(R.string.pdf_section_detected));
        List<String> detected = result.getDetectedSkills();
        if (detected == null || detected.isEmpty()) {
            lines.add(getString(R.string.pdf_none));
        } else {
            for (String skill : detected) {
                lines.add("- " + capitalizeFirst(skill));
            }
        }
        lines.add("");

        lines.add("## " + getString(R.string.pdf_section_missing));
        List<String> missing = result.getMissingSkills();
        if (missing == null || missing.isEmpty()) {
            lines.add(getString(R.string.pdf_none));
        } else {
            for (String skill : missing) {
                lines.add("- " + capitalizeFirst(skill));
            }
        }
        lines.add("");

        lines.add("## " + getString(R.string.pdf_section_insights));
        List<String> suggestions = result.getSuggestions();
        if (suggestions == null || suggestions.isEmpty()) {
            lines.add(getString(R.string.pdf_none));
        } else {
            for (int i = 0; i < suggestions.size(); i++) {
                lines.add((i + 1) + ". " + suggestions.get(i));
            }
        }

        return lines;
    }

    private List<String> wrapText(String text, Paint paint, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) {
            lines.add("");
            return lines;
        }

        String[] words = text.split("\\s+");
        StringBuilder currentLine = new StringBuilder();

        for (String word : words) {
            String testLine = currentLine.length() == 0 ? word : currentLine + " " + word;
            if (paint.measureText(testLine) <= maxWidth) {
                currentLine.setLength(0);
                currentLine.append(testLine);
            } else {
                if (currentLine.length() > 0) {
                    lines.add(currentLine.toString());
                }
                currentLine.setLength(0);
                currentLine.append(word);
            }
        }

        if (currentLine.length() > 0) {
            lines.add(currentLine.toString());
        }
        return lines;
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        );
    }

    private String capitalizeFirst(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return text.substring(0, 1).toUpperCase() + text.substring(1);
    }
}
