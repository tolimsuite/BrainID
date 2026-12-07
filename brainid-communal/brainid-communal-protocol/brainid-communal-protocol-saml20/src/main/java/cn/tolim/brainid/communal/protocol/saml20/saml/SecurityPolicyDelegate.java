package cn.tolim.brainid.communal.protocol.saml20.saml;

import net.shibboleth.shared.component.ComponentInitializationException;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.messaging.handler.MessageHandler;
import org.opensaml.messaging.handler.MessageHandlerException;

import java.util.ArrayList;
import java.util.List;

public class SecurityPolicyDelegate implements MessageHandler {

    private final List<MessageHandler> securityPolicyRules;

    public SecurityPolicyDelegate() {
        super();
        securityPolicyRules = new ArrayList<>();
    }

    public SecurityPolicyDelegate(List<MessageHandler> securityPolicyRules) {
        super();
        this.securityPolicyRules = new ArrayList<>(securityPolicyRules);
    }

    public void addSecurityPolicy(MessageHandler securityPolicyRule) {
        securityPolicyRules.add(securityPolicyRule);
    }

    @Override
    public void initialize() throws ComponentInitializationException {
    }

    @Override
    public boolean isInitialized() {
        return true;
    }

    @Override
    public void invoke(MessageContext messageContext) throws MessageHandlerException {
        for (MessageHandler securityPolicyRule : securityPolicyRules) {
            securityPolicyRule.invoke(messageContext);
        }
    }

    public List<MessageHandler> getPolicyRules() {
        return securityPolicyRules;
    }
}