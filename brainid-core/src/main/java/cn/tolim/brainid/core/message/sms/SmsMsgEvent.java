package cn.tolim.brainid.core.message.sms;

import cn.tolim.brainid.communal.enums.SmsType;
import java.util.Map;

public record SmsMsgEvent(SmsType type, Map<String, String> parameter) {}
