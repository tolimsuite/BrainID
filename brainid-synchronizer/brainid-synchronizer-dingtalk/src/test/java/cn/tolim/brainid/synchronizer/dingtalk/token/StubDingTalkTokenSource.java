package cn.tolim.brainid.synchronizer.dingtalk.token;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public final class StubDingTalkTokenSource implements DingTalkTokenSource {

    private final Deque<DingTalkAccessToken> remaining = new ArrayDeque<>();
    private final List<DingTalkAccessToken> invalidated = new ArrayList<>();
    private DingTalkAccessToken current;
    private int issued;

    public StubDingTalkTokenSource(DingTalkAccessToken... tokens) {
        if (tokens.length == 0) {
            throw new IllegalArgumentException("tokens must not be empty");
        }
        remaining.addAll(List.of(tokens));
        current = remaining.removeFirst();
    }

    @Override
    public DingTalkAccessToken token() {
        issued++;
        return current;
    }

    @Override
    public void invalidate(DingTalkAccessToken token) {
        invalidated.add(token);
        if (token.equals(current) && !remaining.isEmpty()) {
            current = remaining.removeFirst();
        }
    }

    public int issued() {
        return issued;
    }

    public List<DingTalkAccessToken> invalidated() {
        return List.copyOf(invalidated);
    }
}