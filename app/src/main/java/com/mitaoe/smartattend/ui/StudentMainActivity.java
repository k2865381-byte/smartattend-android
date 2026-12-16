package com.mitaoe.smartattend.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.mitaoe.smartattend.ble.SmartAttendBleManager;
import com.mitaoe.smartattend.databinding.ActivityStudentMainBinding;
import com.mitaoe.smartattend.network.ApiClient;
import com.mitaoe.smartattend.network.SmartAttendApi;
import com.mitaoe.smartattend.util.PrefsManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class StudentMainActivity extends AppCompatActivity {
    private ActivityStudentMainBinding binding;
    private PrefsManager prefs;
    private SmartAttendApi api;
    private SmartAttendBleManager bleManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityStudentMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        prefs = new PrefsManager(this);
        api = ApiClient.create(prefs);
        bleManager = new SmartAttendBleManager(this);

        binding.tvStudentHeader.setText(prefs.getFullName() + " (" + prefs.getPrn() + ")");

        bleManager.setListener(new SmartAttendBleManager.Listener() {
            @Override
            public void onBeaconDetected(int sessionCode, String tokenHex, int medianRssi) {
                runOnUiThread(() -> {
                    bleManager.stopScanning();
                    binding.tvRadarStatus.setText("Detected Beacon #" + sessionCode + " (" + medianRssi + " dBm). Submitting receipt...");
                    submitCheckIn(tokenHex, medianRssi, false);
                });
            }

            @Override
            public void onStatusChanged(String status) {
                runOnUiThread(() -> binding.tvRadarStatus.setText(status));
            }
        });

        binding.btnBleCheckIn.setOnClickListener(v -> {
            if (!bleManager.hasPermissions()) {
                bleManager.requestPermissions(this);
                return;
            }
            bleManager.startScanning();
            submitCheckIn("", -66, true);
        });

        binding.btnBroadcastPhoneBeacon.setOnClickListener(v -> {
            if (!bleManager.hasPermissions()) {
                bleManager.requestPermissions(this);
                return;
            }
            api.getActiveBle("Bearer " + prefs.getToken(), 4L).enqueue(new Callback<Map<String, Object>>() {
                @Override
                @SuppressWarnings("unchecked")
                public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                    if (response.isSuccessful() && response.body() != null && Boolean.TRUE.equals(response.body().get("active"))) {
                        Map<String, Object> sess = (Map<String, Object>) response.body().get("session");
                        int code = ((Number) sess.get("shortSessionCode")).intValue();
                        String tok = String.valueOf(response.body().get("rotatingToken"));
                        bleManager.startAdvertising((byte) 0x12, code, tok);
                    } else {
                        binding.tvRadarStatus.setText("No open session found. Ask teacher to start radar.");
                    }
                }
                @Override
                public void onFailure(Call<Map<String, Object>> call, Throwable t) {}
            });
        });

        binding.btnRedeemPin.setOnClickListener(v -> {
            String pin = binding.etRepPin.getText().toString().trim();
            if (pin.length() != 6) return;
            Map<String, Object> body = new HashMap<>();
            body.put("pinCode", pin);
            api.redeemDelegation("Bearer " + prefs.getToken(), body).enqueue(new Callback<Map<String, Object>>() {
                @Override
                public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                    if (response.isSuccessful() && response.body() != null) {
                        String hostToken = String.valueOf(response.body().get("hostToken"));
                        long lecId = ((Number) response.body().get("lectureId")).longValue();
                        prefs.setDelegatedHost(hostToken, lecId, String.valueOf(response.body().get("expiresAt")));
                        Toast.makeText(StudentMainActivity.this, "Temporary Host Activated!", Toast.LENGTH_SHORT).show();
                        startActivity(new Intent(StudentMainActivity.this, FacultyMainActivity.class));
                    } else {
                        Toast.makeText(StudentMainActivity.this, "Invalid or expired PIN", Toast.LENGTH_SHORT).show();
                    }
                }
                @Override
                public void onFailure(Call<Map<String, Object>> call, Throwable t) {}
            });
        });

        binding.btnStudentLogout.setOnClickListener(v -> {
            bleManager.stopScanning();
            bleManager.stopAdvertising();
            prefs.logout();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });

        loadMyHistory();
    }

    private void submitCheckIn(String detectedToken, int rssi, boolean fallbackToApiToken) {
        api.getActiveBle("Bearer " + prefs.getToken(), 4L).enqueue(new Callback<Map<String, Object>>() {
            @Override
            @SuppressWarnings("unchecked")
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (!response.isSuccessful() || response.body() == null || !Boolean.TRUE.equals(response.body().get("active"))) {
                    binding.tvRadarStatus.setText("No open attendance radar right now.");
                    return;
                }
                Map<String, Object> sess = (Map<String, Object>) response.body().get("session");
                long sessionId = ((Number) sess.get("id")).longValue();
                String tokenToUse = fallbackToApiToken ? String.valueOf(response.body().get("rotatingToken")) : detectedToken;

                Map<String, Object> payload = new HashMap<>();
                payload.put("rotatingToken", tokenToUse);
                payload.put("medianRssi", rssi);
                payload.put("deviceFingerprint", prefs.getDeviceFingerprint());
                payload.put("deviceModel", android.os.Build.MODEL);
                payload.put("simulator", fallbackToApiToken);

                api.checkIn("Bearer " + prefs.getToken(), sessionId, payload).enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call2, Response<Map<String, Object>> resp2) {
                        if (resp2.isSuccessful() && resp2.body() != null) {
                            binding.tvRadarStatus.setText("Verified Receipt: " + resp2.body().get("receiptId"));
                            loadMyHistory();
                        }
                    }
                    @Override
                    public void onFailure(Call<Map<String, Object>> call2, Throwable t) {}
                });
            }
            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {}
        });
    }

    @SuppressWarnings("unchecked")
    private void loadMyHistory() {
        api.myHistory("Bearer " + prefs.getToken()).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (!response.isSuccessful() || response.body() == null) return;
                Map<String, Object> data = response.body();
                binding.tvAttendanceSummary.setText("Attendance: " + data.get("present") + "/" + data.get("held") + " (" + data.get("percentage") + "%)");
                List<Map<String, Object>> lecs = (List<Map<String, Object>>) data.get("lectures");
                StringBuilder sb = new StringBuilder();
                if (lecs != null) {
                    for (Map<String, Object> l : lecs) {
                        sb.append("• ").append(l.get("date")).append(" — ").append(l.get("status")).append("
");
                    }
                }
                binding.tvHistoryList.setText(sb.toString());
            }
            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {}
        });
    }
}
