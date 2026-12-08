package cn.tolim.brainid.protocol.saml2;

import java.util.Optional;

import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import cn.tolim.brainid.protocol.saml2.service.SamlSubjectResolver;

public final class FakeSamlSubjectResolver implements SamlSubjectResolver {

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