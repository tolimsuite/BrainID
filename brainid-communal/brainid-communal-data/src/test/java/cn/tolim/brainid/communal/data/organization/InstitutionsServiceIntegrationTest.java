package cn.tolim.brainid.communal.data.organization;

import cn.tolim.brainid.communal.data.organization.service.InstitutionsService;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class InstitutionsServiceIntegrationTest extends AbstractPostgresDataIntegrationTest {

    @Autowired
    private InstitutionsService institutionsService;

    @Test
    void missingInstitutionDoesNotAttemptToCacheNull() {
        String missingDomain = UUID.randomUUID() + ".example.test";

        assertThat(institutionsService.get(missingDomain)).isNull();
        assertThat(institutionsService.get(missingDomain)).isNull();
    }
}
