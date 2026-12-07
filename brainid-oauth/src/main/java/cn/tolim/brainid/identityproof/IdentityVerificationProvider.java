package cn.tolim.brainid.identityproof;

public interface IdentityVerificationProvider {

    String name();

    IdvResult start(IdvStartRequest request);

    IdvResult complete(IdvCompleteRequest request);
}