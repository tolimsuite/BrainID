package cn.tolim.brainid.communal.authentication.social.oauth.http;

import java.net.Proxy;

public class HttpConfig {

    private int timeout = 3000;
    private Proxy proxy;

    public HttpConfig() {
    }

    public HttpConfig(int timeout, Proxy proxy) {
        this.timeout = timeout;
        this.proxy = proxy;
    }

    public static Builder builder() {
        return new Builder();
    }

    public int getTimeout() {
        return timeout;
    }

    public void setTimeout(int timeout) {
        this.timeout = timeout;
    }

    public Proxy getProxy() {
        return proxy;
    }

    public void setProxy(Proxy proxy) {
        this.proxy = proxy;
    }

    public static final class Builder {
        private int timeout = 3000;
        private Proxy proxy;

        private Builder() {
        }

        public Builder timeout(int timeout) {
            this.timeout = timeout;
            return this;
        }

        public Builder proxy(Proxy proxy) {
            this.proxy = proxy;
            return this;
        }

        public HttpConfig build() {
            return new HttpConfig(timeout, proxy);
        }
    }
}
