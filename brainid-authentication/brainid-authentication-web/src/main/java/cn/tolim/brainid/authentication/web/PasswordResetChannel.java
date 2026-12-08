package cn.tolim.brainid.authentication.web;

import cn.tolim.brainid.authentication.core.domain.CodeChannel;

public enum PasswordResetChannel {

    SMS(CodeChannel.SMS),
    EMAIL(CodeChannel.EMAIL);

    private final CodeChannel codeChannel;

    PasswordResetChannel(CodeChannel codeChannel) {
        this.codeChannel = codeChannel;
    }

    public CodeChannel codeChannel() {
        return codeChannel;
    }
}