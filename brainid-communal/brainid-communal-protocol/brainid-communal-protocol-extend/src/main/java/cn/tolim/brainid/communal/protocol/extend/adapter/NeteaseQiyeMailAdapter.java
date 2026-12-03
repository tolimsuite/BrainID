package cn.tolim.brainid.communal.protocol.extend.adapter;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import org.springframework.web.servlet.ModelAndView;

public class NeteaseQiyeMailAdapter extends AbstractAuthorizeAdapter {

    @Override
    public Object generateInfo() {
        throw retired();
    }

    @Override
    public ModelAndView authorize(ModelAndView modelAndView) {
        throw retired();
    }

    private static CryptoUnavailableException retired() {
        return new CryptoUnavailableException(
                "Netease Qiye Mail adapter is retired because its protocol requires "
                        + "SHA1withRSA and 1024-bit RSA keys; migrate the stored adapter "
                        + "before re-enabling a replacement");
    }
}
