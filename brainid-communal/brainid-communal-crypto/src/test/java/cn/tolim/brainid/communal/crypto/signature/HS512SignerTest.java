package cn.tolim.brainid.communal.crypto.signature;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.util.Base64URL;

import java.text.ParseException;

public class HS512SignerTest {

    public static void main(String[] args) throws JOSEException, ParseException {

        Base64URL secret = new Base64URL(
                "7heM-14BtxjyKPuH3ITIm7q2-ps5MuBirWCsrrdbzzSAOuSPrbQYiaJ54AeA0uH2XdkYy3hHAkTFIsieGkyqxOJZ_dQzrCbaYISH9rhUZAKYx8tUY0wkE4ArOC6LqHDJarR6UIcMsARakK9U4dhoOPO1cj74XytemI-w6ACYfzRUn_Rn4e-CQMcnD1C56oNEukwalf06xVgXl41h6K8IBEzLVod58y_VfvFn-NGWpNG0fy_Qxng6dg8Dgva2DobvzMN2eejHGLGB-x809MvC4zbG7CKNVlcrzMYDt2Gt2sOVDrt2l9YqJNfgaLFjrOEVw5cuXemGkX1MvHj6TAsbLg"
        );
        OctetSequenceKey octKey = new OctetSequenceKey.Builder(secret)
                .keyID("brainid_auth_jwk_secret")
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.HS512)
                .build();
        System.out.println(octKey.toJSONString());
        JWSSigner signer = new MACSigner(octKey);

        JWSObject jwsObject = new JWSObject(new JWSHeader(JWSAlgorithm.HS256), new Payload("Hello, world!"));

        jwsObject.sign(signer);
        String s = jwsObject.serialize();
        System.out.println(s);

        JWSObject jwsObjected = JWSObject.parse(s);
        MACVerifier verifier = new MACVerifier(octKey);
        boolean isVerifier = verifier.verify(jwsObjected.getHeader(), jwsObjected.getSigningInput(), jwsObjected.getSignature());
        System.out.println(isVerifier);

    }

}
