package com.example.resumeanalyzer.network;

import com.example.resumeanalyzer.model.AnalysisResult;

import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.Part;

public interface ResumeApi {

    /**
     * Upload a PDF resume to the /analyze endpoint.
     * The file is sent as multipart form data (same as an HTML file upload form).
     *
     * @param resume The PDF file to upload
     * @return A Call object containing the AnalysisResult response
     */
    @Multipart
    @POST("/analyze")
    Call<AnalysisResult> analyzeResume(
            @Part MultipartBody.Part resume
    );
}
