package cn.tolim.brainid.communal.data.action;

import java.io.IOException;
import java.util.Map;

interface ActionHttpTransport {

    ActionHttpResult post(String endpoint, Map<String, String> headers, String body)
            throws IOException, InterruptedException;
}