package com.mitaoe.smartattend.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

public class PrefsManager {
    private static final String PREF_NAME = "smartattend_prefs";
    private final SharedPreferences prefs;
    private final Context appContext;

    public PrefsManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public String getServerUrl() {
        String url = prefs.getString("server_url", "http://127.0.0.1:8080/api/v1/");
        return url.endsWith("/") ? url : url + "/";
    }

    public void setServerUrl(String url) {
        String clean = url.trim();
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            clean = "http://" + clean;
        }
        if (!clean.endsWith("/")) clean = clean + "/";
        prefs.edit().putString("server_url", clean).apply();
    }

    public void saveSession(String token, String role, String fullName, String prn, long studentId) {
        prefs.edit()
                .putString("jwt_token", token)
                .putString("user_role", role)
                .putString("full_name", fullName)
                .putString("student_prn", prn)
                .putLong("student_id", studentId)
                .apply();
    }

    public String getToken() { return prefs.getString("jwt_token", ""); }
    public String getRole() { return prefs.getString("user_role", "STUDENT"); }
    public String getFullName() { return prefs.getString("full_name", "User"); }
    public String getPrn() { return prefs.getString("student_prn", "P001"); }
    public long getStudentId() { return prefs.getLong("student_id", 1L); }

    public void setDelegatedHost(String hostToken, long lectureId, String expiresAt) {
        prefs.edit()
                .putString("delegated_host_token", hostToken)
                .putLong("delegated_lecture_id", lectureId)
                .putString("delegated_expires_at", expiresAt)
                .apply();
    }

    public void clearDelegatedHost() {
        prefs.edit()
                .remove("delegated_host_token")
                .remove("delegated_lecture_id")
                .remove("delegated_expires_at")
                .apply();
    }

    public String getDelegatedHostToken() { return prefs.getString("delegated_host_token", ""); }
    public long getDelegatedLectureId() { return prefs.getLong("delegated_lecture_id", -1L); }

    public String getDeviceFingerprint() {
        String id = Settings.Secure.getString(appContext.getContentResolver(), Settings.Secure.ANDROID_ID);
        return "FP-" + getPrn() + "-" + (id != null ? id : "HANDSET");
    }

    public void logout() {
        String savedUrl = getServerUrl();
        prefs.edit().clear().putString("server_url", savedUrl).apply();
    }
}
