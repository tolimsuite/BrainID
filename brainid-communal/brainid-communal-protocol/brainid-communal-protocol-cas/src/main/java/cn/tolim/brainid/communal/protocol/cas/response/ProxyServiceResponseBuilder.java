package cn.tolim.brainid.communal.protocol.cas.response;

import cn.tolim.brainid.communal.core.http.HttpResponseConstants;

public class ProxyServiceResponseBuilder extends ServiceResponseBuilder {

    public ProxyServiceResponseBuilder() {

    }

    public ProxyServiceResponseBuilder(String format) {
        this.format = format;
    }

    @Override
    public String serviceResponseBuilder() {
        String responseString = "";
        if (format.equalsIgnoreCase(HttpResponseConstants.FORMAT_TYPE.XML)) {
            responseString = serviceResponseXmlBuilder();
        } else {
            responseString = serviceResponseJsonBuilder();
        }
        _logger.trace("Response String : {}", responseString);
        return responseString;
    }

    @Override
    public String serviceResponseXmlBuilder() {
        StringBuilder responseResult = new StringBuilder("");
        responseResult.append("<cas:serviceResponse xmlns:cas=\"http://www.yale.edu/tp/cas\">");
        if (result) {
            responseResult.append("<cas:proxySuccess>")
                    .append("<cas:proxyTicket>").append(ticket).append("</cas:proxyTicket>")
                    .append("</cas:proxySuccess>");
        } else {
            responseResult
                    .append("<cas:proxyFailure code=\"").append(code).append("\">")
                    .append(this.description)
                    .append("</cas:proxyFailure>");
        }
        responseResult.append("</cas:serviceResponse>");
        return responseResult.toString();
    }

    @Override
    public String serviceResponseJsonBuilder() {
        StringBuilder responseResult = new StringBuilder("");
        responseResult.append("{\"serviceResponse\" :{");
        if (result) {
            responseResult.append("\"proxySuccess\" : {")
                    .append("\"proxyTicket\" : \"").append(ticket).append("\"")
                    .append("}");
        } else {
            responseResult.append("\"authenticationFailure\" : {")
                    .append("\"code\" : \"").append(this.code).append("\"")
                    .append(",\"description\" : \"").append(this.description).append("\"")
                    .append("}");
        }
        responseResult.append("}").append("}");
        return responseResult.toString();
    }

}
