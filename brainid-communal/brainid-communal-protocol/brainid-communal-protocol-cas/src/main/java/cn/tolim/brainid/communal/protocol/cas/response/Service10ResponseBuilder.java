package cn.tolim.brainid.communal.protocol.cas.response;

public class Service10ResponseBuilder extends CasServiceResponse {

    @Override
    public String serviceResponseBuilder() {
        StringBuilder responseResult = new StringBuilder("");
        if (result) {
            responseResult.append("yes").append("\n").append(user);
        } else {
            responseResult.append("no").append("\n").append("\n");
        }
        return responseResult.toString();
    }

}
