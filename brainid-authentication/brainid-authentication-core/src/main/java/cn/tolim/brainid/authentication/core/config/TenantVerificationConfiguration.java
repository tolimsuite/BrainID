package cn.tolim.brainid.authentication.core.config;

import cn.tolim.brainid.authentication.core.service.VerificationCodeFlow;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import cn.tolim.brainid.authentication.core.verification.TenantVerificationService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class TenantVerificationConfiguration {

    @Bean
    public TenantVerificationService tenantVerificationService(
            TenantRepository tenants, VerificationCodeFlow verificationCodeFlow) {
        return new TenantVerificationService(tenants, verificationCodeFlow);
    }
}