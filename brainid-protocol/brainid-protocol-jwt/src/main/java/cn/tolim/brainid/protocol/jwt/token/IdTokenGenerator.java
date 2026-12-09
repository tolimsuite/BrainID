package cn.tolim.brainid.protocol.jwt.token;

@FunctionalInterface
public interface IdTokenGenerator {

  IdToken generate(IdTokenContext context);
}
