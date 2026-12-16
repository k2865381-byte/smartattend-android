package com.mitaoe.smartattend.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.mitaoe.smartattend.ble.SmartAttendBleManager;
import com.mitaoe.smartattend.databinding.ActivityLoginBinding;
import com.mitaoe.smartattend.network.ApiClient;
import com.mitaoe.smartattend.util.PrefsManager;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {
    private ActivityLoginBinding binding;
    private PrefsManager prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        prefs = new PrefsManager(this);
        binding.etServerUrl.setText(prefs.getServerUrl());

        SmartAttendBleManager ble = new SmartAttendBleManager(this);
        if (!ble.hasPermissions()) {
            ble.requestPermissions(this);
        }

        binding.btnPingServer.setOnClickListener(v -> {
            prefs.setServerUrl(binding.etServerUrl.getText().toString());
            binding.tvPingStatus.setText("Pinging...");
            ApiClient.create(prefs).health().enqueue(new Callback<Map<String, Object>>() {
                @Override
                public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                    if (response.isSuccessful()) {
                        binding.tvPingStatus.setText("Connected! Backend UP");
                    } else {
                        binding.tvPingStatus.setText("HTTP " + response.code());
                    }
                }
                @Override
                public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                    binding.tvPingStatus.setText("Unreachable: " + t.getMessage());
                }
            });
        });

        binding.btnQuickStudent.setOnClickListener(v -> {
            binding.etIdentifier.setText("P001");
            binding.etPassword.setText("Demo@1234");
            performLogin();
        });

        binding.btnQuickFaculty.setOnClickListener(v -> {
            binding.etIdentifier.setText("asmeeta.mali@mitaoe.ac.in");
            binding.etPassword.setText("Demo@1234");
            performLogin();
        });

        binding.btnLogin.setOnClickListener(v -> performLogin());
    }

    private void performLogin() {
        prefs.setServerUrl(binding.etServerUrl.getText().toString());
        Map<String, Object> body = new HashMap<>();
        body.put("institutionId", 1);
        body.put("identifier", binding.etIdentifier.getText().toString().trim());
        body.put("password", binding.etPassword.getText().toString());

        ApiClient.create(prefs).login(body).enqueue(new Callback<Map<String, Object>>() {
            @Override
            @SuppressWarnings("unchecked")
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    Toast.makeText(LoginActivity.this, "Invalid login credentials", Toast.LENGTH_SHORT).show();
                    return;
                }
                Map<String, Object> data = response.body();
                String token = String.valueOf(data.get("token"));
                Map<String, Object> user = (Map<String, Object>) data.get("user");
                String role = String.valueOf(user.get("role"));
                String fullName = String.valueOf(user.get("fullName"));
                String prn = String.valueOf(user.get("loginCode"));
                long studentId = 1L;
                if (data.get("student") instanceof Map) {
                    Map<String, Object> st = (Map<String, Object>) data.get("student");
                    studentId = ((Number) st.get("id")).longValue();
                    prn = String.valueOf(st.get("prn"));
                }
                prefs.saveSession(token, role, fullName, prn, studentId);

                if ("STUDENT".equals(role)) {
                    startActivity(new Intent(LoginActivity.this, StudentMainActivity.class));
                } else {
                    startActivity(new Intent(LoginActivity.this, FacultyMainActivity.class));
                }
                finish();
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                Toast.makeText(LoginActivity.this, "Connection failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }
}
