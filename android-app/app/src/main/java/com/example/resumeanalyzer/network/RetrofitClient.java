package com.example.resumeanalyzer.network;

import android.content.Context;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.util.concurrent.TimeUnit;

public class RetrofitClient {

    private static final String BASE_URL = "http://10.0.2.2:5000/";

    private static Retrofit retrofit = null;
    private static volatile String sessionToken;

    public static synchronized void setSessionToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            sessionToken = null;
        } else {
            sessionToken = token.trim();
        }
    }

    public static synchronized void clearSessionToken() {
        sessionToken = null;
    }

    /**
     * Get the Retrofit client instance.
     * Creates it on first call, reuses it on subsequent calls.
     *
     * @return Retrofit instance configured to connect to Flask backend
     */
    public static Retrofit getClient() {
        if (retrofit == null) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BODY);

            OkHttpClient client = new OkHttpClient.Builder()
                    .addInterceptor(chain -> {
                        okhttp3.Request original = chain.request();
                        okhttp3.Request.Builder requestBuilder = original.newBuilder();

                        String token = sessionToken;
                        if (token != null && !token.isEmpty()) {
                            requestBuilder.header("Authorization", "Bearer " + token);
                        }

                        return chain.proceed(requestBuilder.build());
                    })
                    .addInterceptor(logging)
                    .connectTimeout(30, TimeUnit.SECONDS)
                    .readTimeout(60, TimeUnit.SECONDS)
                    .writeTimeout(60, TimeUnit.SECONDS)
                    .build();

            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit;
    }

    /**
     * Convenience method to get the ResumeApi interface.
     *
     * @return ResumeApi instance ready to make network calls
     */
    public static ResumeApi getApi(Context context) {
        return getClient().create(ResumeApi.class);
    }
}
