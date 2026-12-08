package cn.tolim.brainid.authentication.core.service;

import cn.tolim.brainid.authentication.core.domain.CodeChannel;

public interface VerificationCodeSender {

    CodeChannel channel();

    void send(String normalizedSubject, String code);
}