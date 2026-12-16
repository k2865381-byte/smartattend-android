package com.mitaoe.smartattend.ble;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.AdvertiseCallback;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.AdvertiseSettings;
import android.bluetooth.le.BluetoothLeAdvertiser;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.SparseArray;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SmartAttendBleManager {
    public static final int COMPANY_ID = 0xFFFF;
    public static final int REQ_BLE_PERMISSIONS = 4102;

    public interface Listener {
        void onBeaconDetected(int sessionCode, String tokenHex, int medianRssi);
        void onStatusChanged(String status);
    }

    private final Context context;
    private final BluetoothAdapter bluetoothAdapter;
    private BluetoothLeScanner scanner;
    private BluetoothLeAdvertiser advertiser;
    private final List<Integer> rssiWindow = new ArrayList<>();
    private Listener listener;

    public SmartAttendBleManager(Context context) {
        this.context = context.getApplicationContext();
        BluetoothManager bm = (BluetoothManager) this.context.getSystemService(Context.BLUETOOTH_SERVICE);
        this.bluetoothAdapter = bm != null ? bm.getAdapter() : null;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public boolean hasPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
                    && ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED
                    && ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    public void requestPermissions(Activity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ActivityCompat.requestPermissions(activity, new String[]{
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_ADVERTISE,
                    Manifest.permission.BLUETOOTH_CONNECT
            }, REQ_BLE_PERMISSIONS);
        } else {
            ActivityCompat.requestPermissions(activity, new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION
            }, REQ_BLE_PERMISSIONS);
        }
    }

    @SuppressLint("MissingPermission")
    public void startScanning() {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled() || !hasPermissions()) {
            if (listener != null) listener.onStatusChanged("Bluetooth off or permission missing");
            return;
        }
        rssiWindow.clear();
        scanner = bluetoothAdapter.getBluetoothLeScanner();
        if (scanner == null) return;

        ScanFilter filter = new ScanFilter.Builder()
                .setManufacturerData(COMPANY_ID, new byte[]{0x53, 0x41}, new byte[]{(byte) 0xFF, (byte) 0xFF})
                .build();
        ScanSettings settings = new ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build();

        scanner.startScan(Collections.singletonList(filter), settings, scanCallback);
        if (listener != null) listener.onStatusChanged("Scanning nearby SmartAttend radar...");
    }

    @SuppressLint("MissingPermission")
    public void stopScanning() {
        if (scanner != null && hasPermissions()) {
            try { scanner.stopScan(scanCallback); } catch (Exception ignored) {}
        }
    }

    @SuppressLint("MissingPermission")
    public void startAdvertising(byte topologyFlag, int sessionCode, String tokenHex) {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled() || !hasPermissions()) {
            if (listener != null) listener.onStatusChanged("Bluetooth off or advertise permission denied");
            return;
        }
        advertiser = bluetoothAdapter.getBluetoothLeAdvertiser();
        if (advertiser == null) {
            if (listener != null) listener.onStatusChanged("BLE Advertising unsupported on this handset");
            return;
        }

        ByteBuffer buf = ByteBuffer.allocate(13);
        buf.put((byte) 0x53);
        buf.put((byte) 0x41);
        buf.put(topologyFlag);
        buf.putShort((short) (sessionCode & 0xFFFF));
        buf.put(hexToBytes(tokenHex));

        AdvertiseSettings settings = new AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setTxPowerLevel(AdvertiseSettings.TX_POWER_HIGH)
                .setConnectable(false)
                .build();

        AdvertiseData data = new AdvertiseData.Builder()
                .setIncludeDeviceName(false)
                .addManufacturerData(COMPANY_ID, buf.array())
                .build();

        advertiser.startAdvertising(settings, data, advertiseCallback);
    }

    @SuppressLint("MissingPermission")
    public void stopAdvertising() {
        if (advertiser != null && hasPermissions()) {
            try { advertiser.stopAdvertising(advertiseCallback); } catch (Exception ignored) {}
        }
    }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override
        public void onScanResult(int callbackType, ScanResult result) {
            if (result.getScanRecord() == null) return;
            SparseArray<byte[]> mData = result.getScanRecord().getManufacturerSpecificData();
            if (mData == null) return;
            byte[] raw = mData.get(COMPANY_ID);
            if (raw == null || raw.length < 13 || raw[0] != 0x53 || raw[1] != 0x41) return;

            int sessionCode = ((raw[3] & 0xFF) << 8) | (raw[4] & 0xFF);
            StringBuilder tokenSb = new StringBuilder();
            for (int i = 5; i < 13; i++) tokenSb.append(String.format("%02x", raw[i]));

            rssiWindow.add(result.getRssi());
            if (rssiWindow.size() > 5) rssiWindow.remove(0);
            List<Integer> sorted = new ArrayList<>(rssiWindow);
            Collections.sort(sorted);
            int medianRssi = sorted.get(sorted.size() / 2);

            if (listener != null) {
                listener.onBeaconDetected(sessionCode, tokenSb.toString(), medianRssi);
            }
        }
    };

    private final AdvertiseCallback advertiseCallback = new AdvertiseCallback() {
        @Override
        public void onStartSuccess(AdvertiseSettings settingsInEffect) {
            if (listener != null) listener.onStatusChanged("BLE Beacon Broadcasting Active");
        }
        @Override
        public void onStartFailure(int errorCode) {
            if (listener != null) listener.onStatusChanged("BLE Advertise Error: " + errorCode);
        }
    };

    private static byte[] hexToBytes(String hex) {
        String padded = (hex + "0000000000000000").substring(0, 16);
        byte[] out = new byte[8];
        for (int i = 0; i < 8; i++) {
            out[i] = (byte) Integer.parseInt(padded.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }
}
