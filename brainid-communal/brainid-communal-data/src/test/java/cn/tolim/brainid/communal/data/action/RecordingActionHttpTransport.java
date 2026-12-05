package cn.tolim.brainid.communal.data.action;

import java.io.IOException;
import java.net.http.HttpTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class RecordingActionHttpTransport implements ActionHttpTransport {

    private final List<Request> requests = new ArrayList<>();

    private ActionHttpResult response;

    private IOException failure;

    void respondWith(ActionHttpResult result) {
        this.response = result;
    }

    void failWith(HttpTimeoutException exception) {
        this.failure = exception;
    }

    List<Request> requests() {
        return List.copyOf(requests);
    }

    @Override
    public ActionHttpResult post(String endpoint, Map<String, String> headers, String body)
            throws IOException {
        requests.add(new Request(endpoint, Map.copyOf(headers), body));
        if (failure != null) {
            throw failure;
        }
        if (response == null) {
            throw new IllegalStateException("No response is staged for this test");
        }
        return response;
    }

    record Request(String endpoint, Map<String, String> headers, String body) {

        String header(String name) {
            return headers.get(name);
        }
    }
}