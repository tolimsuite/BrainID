package cn.tolim.brainid.communal.data.report.entity;

public record TimeBasedDto(String displayName, String username, int digits, int period, String sharedSecret,
                           String qrCode, String otpCode) {

}
