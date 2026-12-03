package cn.tolim.brainid.communal.protocol.cas.ticket;

public interface WebApplicationService extends Service {

    String getArtifactId();

    String getOriginalUrl();
}
