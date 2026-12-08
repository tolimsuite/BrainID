package cn.tolim.brainid.protocol.saml2.service;

import java.util.Optional;

import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;

public interface SamlSubjectResolver {

    Optional<ProtocolSubject> currentSubject();
}