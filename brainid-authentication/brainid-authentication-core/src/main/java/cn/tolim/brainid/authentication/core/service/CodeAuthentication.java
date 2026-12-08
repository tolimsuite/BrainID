package cn.tolim.brainid.authentication.core.service;

import java.util.Optional;

import cn.tolim.brainid.authentication.core.domain.AuthenticationResult;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;

public interface CodeAuthentication {

    Optional<String> issueCode(CodeChannel channel, String subject);

    AuthenticationResult authenticateCode(CodeChannel channel, String subject, String code);
}