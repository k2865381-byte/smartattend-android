package com.mitaoe.smartattend.network;

import com.mitaoe.smartattend.util.PrefsManager;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ApiClient {
    public static SmartAttendApi create(PrefsManager prefs) {
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(prefs.getServerUrl())
                .addConverterFactory(GsonConverterFactory.create())
                .build();
        return retrofit.create(SmartAttendApi.class);
    }
}
