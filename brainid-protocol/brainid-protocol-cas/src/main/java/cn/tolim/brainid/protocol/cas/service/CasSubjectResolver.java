package cn.tolim.brainid.protocol.cas.service;

import java.util.Optional;

import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;

public interface CasSubjectResolver {

    Optional<ProtocolSubject> currentSubject();
}