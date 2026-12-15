package cn.tolim.brainid.protocol.saml;

import org.opensaml.core.xml.XMLObject;

public record DecodedSamlMessage(XMLObject message, String relayState) {}
