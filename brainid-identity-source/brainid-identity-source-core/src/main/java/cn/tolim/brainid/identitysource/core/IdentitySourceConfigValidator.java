package cn.tolim.brainid.identitysource.core;

public interface IdentitySourceConfigValidator<T extends IdentitySourceConfig> {

  Boolean validate(T config);
}
