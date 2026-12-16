package com.mitaoe.smartattend.network;

import java.util.List;
import java.util.Map;
import retrofit2.Call;
import retrofit2.http.*;

public interface SmartAttendApi {
    @GET("health")
    Call<Map<String, Object>> health();

    @POST("auth/login")
    Call<Map<String, Object>> login(@Body Map<String, Object> body);

    @GET("lectures/{lectureId}/ble/active")
    Call<Map<String, Object>> getActiveBle(@Header("Authorization") String auth, @Path("lectureId") long lectureId);

    @POST("lectures/{lectureId}/ble/start")
    Call<Map<String, Object>> startBle(@Header("Authorization") String auth, @Path("lectureId") long lectureId, @Body Map<String, Object> body);

    @POST("ble/{sessionId}/stop")
    Call<Map<String, Object>> stopBle(@Header("Authorization") String auth, @Path("sessionId") long sessionId);

    @POST("ble/{sessionId}/checkin")
    Call<Map<String, Object>> checkIn(@Header("Authorization") String auth, @Path("sessionId") long sessionId, @Body Map<String, Object> body);

    @POST("lectures/{lectureId}/manual-mark")
    Call<Map<String, Object>> manualMark(@Header("Authorization") String auth, @Path("lectureId") long lectureId, @Body Map<String, Object> body);

    @POST("lectures/{lectureId}/delegations")
    Call<Map<String, Object>> createDelegation(@Header("Authorization") String auth, @Path("lectureId") long lectureId, @Body Map<String, Object> body);

    @POST("delegations/redeem")
    Call<Map<String, Object>> redeemDelegation(@Header("Authorization") String auth, @Body Map<String, Object> body);

    @GET("analytics/my-history")
    Call<Map<String, Object>> myHistory(@Header("Authorization") String auth);

    @POST("disputes")
    Call<Map<String, Object>> raiseDispute(@Header("Authorization") String auth, @Body Map<String, Object> body);

    @GET("lectures/{lectureId}/detail")
    Call<Map<String, Object>> lectureDetail(@Header("Authorization") String auth, @Path("lectureId") long lectureId);

    @GET("devices/my")
    Call<List<Map<String, Object>>> myDevices(@Header("Authorization") String auth);

    @POST("devices/replace-request")
    Call<Map<String, Object>> requestDeviceReplacement(@Header("Authorization") String auth, @Body Map<String, Object> body);
}
