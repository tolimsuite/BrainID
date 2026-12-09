package cn.tolim.brainid.core.identity.config;

import cn.tolim.brainid.core.identity.account.LocalAccountDirectory;
import cn.tolim.brainid.core.identity.persistence.AccountMapper;
import cn.tolim.brainid.core.identity.persistence.IdentityBindingMapper;
import cn.tolim.brainid.core.identity.persistence.LocalAccountDirectoryAdapter;
import cn.tolim.brainid.core.identity.persistence.MybatisLocalIdentityRepository;
import cn.tolim.brainid.core.identity.persistence.PasswordCredentialMapper;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;
import org.springframework.context.annotation.Primary;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = AccountMapper.class,
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class IdentityLocalConfiguration {

    @Bean
    public MybatisLocalIdentityRepository mybatisLocalIdentityRepository(
            AccountMapper accounts,
            PasswordCredentialMapper credentials,
            IdentityBindingMapper bindings,
            IdentifierGenerator identifierGenerator) {
        return new MybatisLocalIdentityRepository(accounts, credentials, bindings, identifierGenerator);
    }

    @Bean
    @Primary
    public LocalIdentityRepository localIdentityRepository(
            @Qualifier("mybatisLocalIdentityRepository") MybatisLocalIdentityRepository repository) {
        return repository;
    }

    @Bean
    public LocalAccountProvisioning localAccountProvisioning(
            @Qualifier("mybatisLocalIdentityRepository") MybatisLocalIdentityRepository repository) {
        return repository;
    }

    @Bean
    public LocalAccountDirectory localAccountDirectory(LocalIdentityRepository repository) {
        return new LocalAccountDirectoryAdapter(repository);
    }
}