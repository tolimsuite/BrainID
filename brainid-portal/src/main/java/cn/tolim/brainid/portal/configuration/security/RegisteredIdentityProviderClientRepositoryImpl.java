package cn.tolim.brainid.portal.configuration.security;

import cn.tolim.brainid.authentication.core.client.IdentityProviderConfig;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClient;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClientRepository;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.communal.repository.authentication.IdentityProviderRepository;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DefaultTyping;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

@Component
public class RegisteredIdentityProviderClientRepositoryImpl
    implements RegisteredIdentityProviderClientRepository {

  private static final JsonMapper CONFIG_MAPPER =
      JsonMapper.builder()
          .activateDefaultTyping(
              BasicPolymorphicTypeValidator.builder()
                  .allowIfSubType(IdentityProviderConfig.class)
                  .build(),
              DefaultTyping.NON_FINAL,
              JsonTypeInfo.As.PROPERTY)
          .build();

  @Override
  public <T extends IdentityProviderConfig>
      Optional<RegisteredIdentityProviderClient<T>> findByCode(String code) {
    Optional<IdentityProviderEntity> optional =
        identityProviderRepository.findByCodeAndEnabledIsTrue(code);
    if (optional.isEmpty()) {
      return Optional.empty();
    }
    IdentityProviderEntity entity = optional.get();
    try {
      T provider = CONFIG_MAPPER.readValue(entity.getConfig(), new TypeReference<>() {});
      RegisteredIdentityProviderClient<T> client =
          RegisteredIdentityProviderClient.<T>builder()
              .id(String.valueOf(entity.getId()))
              .code(entity.getCode())
              .name(entity.getName())
              .config(provider)
              .build();
      return Optional.of(client);
    } catch (JacksonException e) {
      throw new BrainIdException(Messages.get("error.portal.idp.config_parse_failed"), e);
    }
  }

  private final IdentityProviderRepository identityProviderRepository;

  public RegisteredIdentityProviderClientRepositoryImpl(
      IdentityProviderRepository identityProviderRepository) {
    this.identityProviderRepository = identityProviderRepository;
  }
}
