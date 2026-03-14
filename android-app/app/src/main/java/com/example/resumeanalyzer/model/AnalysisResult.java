package com.example.resumeanalyzer.model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.List;

public class AnalysisResult implements Serializable {

    @SerializedName("resume_score")
    private int resumeScore;

    @SerializedName("detected_skills")
    private List<String> detectedSkills;

    @SerializedName("missing_skills")
    private List<String> missingSkills;

    @SerializedName("suggestions")
    private List<String> suggestions;

    @SerializedName("error")
    private String error;

    public int getResumeScore() {
        return resumeScore;
    }

    public List<String> getDetectedSkills() {
        return detectedSkills;
    }

    public List<String> getMissingSkills() {
        return missingSkills;
    }

    public List<String> getSuggestions() {
        return suggestions;
    }

    public String getError() {
        return error;
    }
}
