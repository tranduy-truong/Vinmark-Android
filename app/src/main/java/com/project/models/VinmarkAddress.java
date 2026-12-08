package com.project.models;

import com.google.gson.annotations.SerializedName;

public class VinmarkAddress {
    public long id;
    @SerializedName("full_name")
    public String fullName;
    public String phone;
    public String address;
    public String city;
    @SerializedName("default")
    public boolean primary;

    public String location() {
        return address + ", " + city;
    }
}
