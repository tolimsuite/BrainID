package cn.tolim.brainid.devicetrust;

public interface DevicePostureRepository {

    void upsert(DevicePosture posture);
}