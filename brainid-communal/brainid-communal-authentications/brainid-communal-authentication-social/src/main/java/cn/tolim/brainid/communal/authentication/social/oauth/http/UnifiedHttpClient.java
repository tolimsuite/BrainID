package cn.tolim.brainid.communal.authentication.social.oauth.http;

public final class UnifiedHttpClient {

    static HttpClientAdapter httpClientAdapter;

    private UnifiedHttpClient() {
    }

    public static synchronized HttpClientAdapter getAdapter() {
        if (httpClientAdapter == null) {
            httpClientAdapter = new JdkHttpAdapter();
        }
        return httpClientAdapter;
    }

    public static synchronized void setAdapter(HttpClientAdapter adapter) {
        httpClientAdapter = adapter;
    }

    public static synchronized void resetAdapter() {
        httpClientAdapter = null;
    }
}
