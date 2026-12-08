package cn.tolim.brainid.protocol.cas;

import java.util.Optional;

import cn.tolim.brainid.protocol.cas.service.CasSubjectResolver;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;

public final class FakeCasSubjectResolver implements CasSubjectResolver {

    private Optional<ProtocolSubject> subject = Optional.empty();

    public void setSubject(ProtocolSubject subject) {
        this.subject = Optional.of(subject);
    }

    public void clear() {
        subject = Optional.empty();
    }

    @Override
    public Optional<ProtocolSubject> currentSubject() {
        return subject;
    }
}