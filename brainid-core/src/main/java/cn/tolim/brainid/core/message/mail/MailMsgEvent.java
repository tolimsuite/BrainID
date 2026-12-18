package cn.tolim.brainid.core.message.mail;

import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.enums.MailType;
import java.util.Map;

public record MailMsgEvent(
    MailType type, String receiver, Map<String, Object> parameter, Language language) {}
