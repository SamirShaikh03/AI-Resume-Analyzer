package com.example.resumeanalyzer.model;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

public class RecruiterProfile implements Serializable {

    private int id;

    @SerializedName("full_name")
    private String fullName;

    private String email;
    private String phone;
    private String company;
    private String designation;

    @SerializedName("profile_photo_path")
    private String profilePhotoPath;

    public int getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getCompany() {
        return company;
    }

    public String getDesignation() {
        return designation;
    }

    public String getProfilePhotoPath() {
        return profilePhotoPath;
    }
}

