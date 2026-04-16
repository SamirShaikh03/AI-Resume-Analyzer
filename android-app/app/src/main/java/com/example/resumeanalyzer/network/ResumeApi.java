package com.example.resumeanalyzer.network;

import com.example.resumeanalyzer.model.AnalysisResult;
import com.example.resumeanalyzer.model.AnalyticsResponse;
import com.example.resumeanalyzer.model.ApiMessageResponse;
import com.example.resumeanalyzer.model.AuthResponse;
import com.example.resumeanalyzer.model.LoginRequest;
import com.example.resumeanalyzer.model.RankingsResponse;
import com.example.resumeanalyzer.model.SessionResponse;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Field;
import retrofit2.http.FormUrlEncoded;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.Query;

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
            @Part MultipartBody.Part resume,
            @Part("full_name") RequestBody fullName,
            @Part("email") RequestBody email,
            @Part("phone") RequestBody phone,
            @Part("college") RequestBody college,
            @Part("graduation_year") RequestBody graduationYear
    );

    @FormUrlEncoded
    @POST("/auth/signup")
    Call<AuthResponse> signupRecruiter(
            @Field("full_name") String fullName,
            @Field("email") String email,
            @Field("password") String password,
            @Field("phone") String phone,
            @Field("company") String company,
            @Field("designation") String designation
    );

    @POST("/auth/login")
    Call<AuthResponse> loginRecruiter(@Body LoginRequest request);

    @GET("/auth/session")
    Call<SessionResponse> verifySession();

    @POST("/auth/logout")
    Call<ApiMessageResponse> logoutRecruiter();

    @GET("/dashboard/rankings")
    Call<RankingsResponse> getRecruiterRankings(
            @Query("sort_by") String sortBy,
            @Query("order") String order,
            @Query("limit") Integer limit
    );

    @GET("/dashboard/analytics")
    Call<AnalyticsResponse> getRecruiterAnalytics();
}
