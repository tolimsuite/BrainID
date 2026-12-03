package cn.tolim.brainid.communal.core.util.bean;

import cn.tolim.brainid.communal.core.util.io.SerializationUtils;
import cn.tolim.brainid.communal.crypto.codec.HexUtils;

import java.io.Serializable;


public class ObjectTransformer {

    public static final String serialize(Serializable s) {
        return HexUtils.hex2String(SerializationUtils.serialize(s));
    }

    public static final <T> T deserialize(String hex) {
        return SerializationUtils.deserialize(HexUtils.hex2Bytes(hex));
    }


}
