package cn.tolim.brainid.communal.protocol.cas.ticket;

public final class SimpleWebApplicationServiceImpl extends AbstractWebApplicationService {

    public SimpleWebApplicationServiceImpl(final String id) {
        this(id, id, null);
    }

    private SimpleWebApplicationServiceImpl(final String id,
                                            final String originalUrl, final String artifactId) {
        super(id, originalUrl, artifactId);
    }

}
