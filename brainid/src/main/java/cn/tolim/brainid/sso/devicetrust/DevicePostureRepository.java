package cn.tolim.brainid.sso.devicetrust;

public interface DevicePostureRepository {

    void upsert(DevicePosture posture);
}