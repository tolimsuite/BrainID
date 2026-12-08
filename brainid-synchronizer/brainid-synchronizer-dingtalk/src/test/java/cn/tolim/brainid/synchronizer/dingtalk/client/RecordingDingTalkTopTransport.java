package cn.tolim.brainid.synchronizer.dingtalk.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

final class RecordingDingTalkTopTransport implements DingTalkTopTransport {

    private final Deque<DingTalkTopHttpResponse> responses = new ArrayDeque<>();
    private final List<RecordedRequest> requests = new ArrayList<>();

    RecordingDingTalkTopTransport respond(int statusCode, String body) {
        responses.addLast(new DingTalkTopHttpResponse(statusCode, body));
        return this;
    }

    @Override
    public DingTalkTopHttpResponse post(String url, String jsonBody) {
        requests.add(new RecordedRequest(url, jsonBody));
        if (responses.isEmpty()) {
            throw new AssertionError("unexpected dingtalk top request to " + url);
        }
        return responses.removeFirst();
    }

    List<RecordedRequest> requests() {
        return requests;
    }

    RecordedRequest onlyRequest() {
        if (requests.size() != 1) {
            throw new AssertionError("expected one request but got " + requests.size());
        }
        return requests.getFirst();
    }

    record RecordedRequest(String url, String body) {
    }
}