package cn.tolim.brainid.protocol.core.repository;

import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.protocol.core.domain.ProtocolClientConfig;
import cn.tolim.brainid.protocol.core.domain.ProtocolClientConfigDraft;
import cn.tolim.brainid.protocol.core.domain.ProtocolType;

public interface ProtocolClientConfigRepository {

    Optional<ProtocolClientConfig> find(long clientId, ProtocolType protocol);

    List<ProtocolClientConfig> findByProtocol(ProtocolType protocol);

    ProtocolClientConfig create(long clientId, ProtocolType protocol, ProtocolClientConfigDraft draft);

    ProtocolClientConfig update(ProtocolClientConfig config, ProtocolClientConfigDraft draft);
}