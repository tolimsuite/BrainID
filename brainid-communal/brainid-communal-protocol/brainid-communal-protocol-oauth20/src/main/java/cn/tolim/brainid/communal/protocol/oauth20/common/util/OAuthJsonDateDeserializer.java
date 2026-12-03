package cn.tolim.brainid.communal.protocol.oauth20.common.util;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;

import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;

public class OAuthJsonDateDeserializer extends JsonDeserializer<Date> {

    private static final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");

    @Override
    public Date deserialize(com.fasterxml.jackson.core.JsonParser parser, DeserializationContext ctxt)
            throws IOException, JsonProcessingException {
        try {
            synchronized (dateFormat) {
                return dateFormat.parse(parser.toString());
            }
        } catch (ParseException e) {
            throw new JsonParseException(parser, "Could not parse date ", e);
        }
    }

}
