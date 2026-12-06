package cn.tolim.brainid.sso.identityproof;

public interface IdentityVerificationProvider {

    String name();

    IdvResult start(IdvStartRequest request);

    IdvResult complete(IdvCompleteRequest request);
}