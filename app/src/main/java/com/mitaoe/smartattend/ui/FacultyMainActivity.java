package com.mitaoe.smartattend.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.mitaoe.smartattend.ble.SmartAttendBleManager;
import com.mitaoe.smartattend.databinding.ActivityFacultyMainBinding;
import com.mitaoe.smartattend.network.ApiClient;
import com.mitaoe.smartattend.network.SmartAttendApi;
import com.mitaoe.smartattend.util.PrefsManager;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class FacultyMainActivity extends AppCompatActivity {
    private ActivityFacultyMainBinding binding;
    private PrefsManager prefs;
    private SmartAttendApi api;
    private SmartAttendBleManager bleManager;
    private long activeSessionId = -1L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityFacultyMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        prefs = new PrefsManager(this);
        api = ApiClient.create(prefs);
        bleManager = new SmartAttendBleManager(this);

        boolean isTempRep = !prefs.getDelegatedHostToken().isEmpty();
        final String bearer = "Bearer " + (isTempRep ? prefs.getDelegatedHostToken() : prefs.getToken());
        final long lectureId = isTempRep ? prefs.getDelegatedLectureId() : 4L;

        if (isTempRep) {
            binding.tvFacultyHeader.setText("Delegated Student Rep Host");
            binding.cardFacultyManual.setVisibility(View.GONE);
        } else {
            binding.tvFacultyHeader.setText(prefs.getFullName());
        }

        bleManager.setListener(new SmartAttendBleManager.Listener() {
            @Override
            public void onBeaconDetected(int sessionCode, String tokenHex, int medianRssi) {}

            @Override
            public void onStatusChanged(String status) {
                runOnUiThread(() -> binding.tvHostStatus.setText(status));
            }
        });

        binding.btnStartHostRadar.setOnClickListener(v -> {
            if (!bleManager.hasPermissions()) {
                bleManager.requestPermissions(this);
                return;
            }
            Map<String, Object> body = new HashMap<>();
            body.put("durationMinutes", 5);
            body.put("hostMode", isTempRep ? "TEMP_REP_PHONE" : "FACULTY_PHONE");
            api.startBle(bearer, lectureId, body)
                    .enqueue(new Callback<Map<String, Object>>() {
                        @Override
                        @SuppressWarnings("unchecked")
                        public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                            if (!response.isSuccessful() || response.body() == null) return;
                            Map<String, Object> sess = (Map<String, Object>) response.body().get("session");
                            activeSessionId = ((Number) sess.get("id")).longValue();
                            int code = ((Number) sess.get("shortSessionCode")).intValue();
                            String tok = String.valueOf(response.body().get("rotatingToken"));
                            bleManager.startAdvertising((byte) 0x11, code, tok);
                            binding.tvHostStatus.setText("Broadcasting Session #" + code + " · Token: " + tok);
                        }
                        @Override
                        public void onFailure(Call<Map<String, Object>> call, Throwable t) {}
                    });
        });

        binding.btnStopHostRadar.setOnClickListener(v -> {
            bleManager.stopAdvertising();
            if (activeSessionId > 0) {
                api.stopBle(bearer, activeSessionId).enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                        binding.tvHostStatus.setText("Radar Stopped & Session Closed");
                    }
                    @Override
                    public void onFailure(Call<Map<String, Object>> call, Throwable t) {}
                });
            }
        });

        binding.btnManualPresent.setOnClickListener(v -> {
            String query = binding.etManualRoll.getText().toString().trim();
            if (query.isEmpty()) return;
            Map<String, Object> body = new HashMap<>();
            body.put("identifier", query);
            body.put("status", "PRESENT");
            body.put("reasonTag", "NO_PHONE");
            api.manualMark(bearer, lectureId, body)
                    .enqueue(new Callback<Map<String, Object>>() {
                        @Override
                        public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                            if (response.isSuccessful() && response.body() != null) {
                                Toast.makeText(FacultyMainActivity.this, "Marked " + response.body().get("studentName") + " PRESENT", Toast.LENGTH_SHORT).show();
                                binding.etManualRoll.setText("");
                            }
                        }
                        @Override
                        public void onFailure(Call<Map<String, Object>> call, Throwable t) {}
                    });
        });

        binding.btnGenerateRepPin.setOnClickListener(v -> {
            Map<String, Object> body = new HashMap<>();
            body.put("repStudentId", 1);
            body.put("durationMinutes", 10);
            api.createDelegation(bearer, lectureId, body)
                    .enqueue(new Callback<Map<String, Object>>() {
                        @Override
                        public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                            if (response.isSuccessful() && response.body() != null) {
                                binding.tvGeneratedPin.setText("Student Rep PIN: " + response.body().get("pinCode"));
                            }
                        }
                        @Override
                        public void onFailure(Call<Map<String, Object>> call, Throwable t) {}
                    });
        });

        binding.btnFacultyLogout.setOnClickListener(v -> {
            bleManager.stopAdvertising();
            if (isTempRep) {
                prefs.clearDelegatedHost();
                finish();
            } else {
                prefs.logout();
                startActivity(new Intent(this, LoginActivity.class));
                finish();
            }
        });
    }
}
