package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.saml20.saml.TimeService;
import org.apache.commons.lang3.StringUtils;
import org.opensaml.saml.saml2.core.*;
import org.opensaml.saml.saml2.core.impl.NameIDBuilder;
import org.opensaml.saml.saml2.core.impl.SubjectBuilder;
import org.opensaml.saml.saml2.core.impl.SubjectConfirmationBuilder;
import org.opensaml.saml.saml2.core.impl.SubjectConfirmationDataBuilder;

import java.time.temporal.ChronoUnit;

public class SubjectGenerator {

    private final TimeService timeService;

    public SubjectGenerator(TimeService timeService) {
        super();
        this.timeService = timeService;
    }

    public Subject generateSubject(AppsSAML20Details saml20Details,
                                   String assertionConsumerURL,
                                   String inResponseTo,
                                   int validInSeconds,
                                   UserInfo userInfo) {
        String nameIdValue = userInfo.getUsername();
        String nameIDType = NameIDType.UNSPECIFIED;
        if ("persistent".equalsIgnoreCase(saml20Details.getNameidFormat())) {
            nameIDType = NameIDType.PERSISTENT;
        } else if ("transient".equalsIgnoreCase(saml20Details.getNameidFormat())) {
            nameIDType = NameIDType.TRANSIENT;
        } else if ("unspecified".equalsIgnoreCase(saml20Details.getNameidFormat())) {
            nameIDType = NameIDType.UNSPECIFIED;
        } else if ("emailAddress".equalsIgnoreCase(saml20Details.getNameidFormat())) {
            if (userInfo.getEmail() != null && !"".equals(userInfo.getEmail())) {
                nameIdValue = userInfo.getEmail();
            }
            nameIDType = NameIDType.EMAIL;
        } else if ("X509SubjectName".equalsIgnoreCase(saml20Details.getNameidFormat())) {
            nameIDType = NameIDType.X509_SUBJECT;
        } else if ("WindowsDomainQualifiedName".equalsIgnoreCase(saml20Details.getNameidFormat())) {
            if (userInfo.getWindowsAccount() != null && !"".equals(userInfo.getWindowsAccount())) {
                nameIdValue = userInfo.getWindowsAccount();
            }
            nameIDType = NameIDType.WIN_DOMAIN_QUALIFIED;
        } else if ("entity".equalsIgnoreCase(saml20Details.getNameidFormat())) {
            nameIDType = NameIDType.ENTITY;
        } else if ("custom".equalsIgnoreCase(saml20Details.getNameidFormat())) {

        } else if ("Mobile".equalsIgnoreCase(saml20Details.getNameidFormat())) {
            if (userInfo.getMobile() != null && !"".equals(userInfo.getMobile())) {
                nameIdValue = userInfo.getMobile();
            }
        } else if ("EmployeeNumber".equalsIgnoreCase(saml20Details.getNameidFormat())) {
            if (userInfo.getEmployeeNumber() != null && !"".equals(userInfo.getEmployeeNumber())) {
                nameIdValue = userInfo.getEmployeeNumber();
            }
        }

        if (!StringUtils.isEmpty(saml20Details.getNameIdSuffix())) {
            nameIdValue = nameIdValue + saml20Details.getNameIdSuffix();
        }

        if ("uppercase".equalsIgnoreCase(saml20Details.getNameIdConvert())) {
            nameIdValue = nameIdValue.toUpperCase();
        } else if ("lowercase".equalsIgnoreCase(saml20Details.getNameIdConvert())) {
            nameIdValue = nameIdValue.toLowerCase();
        } else {
        }

        NameID nameID = builderNameID(nameIdValue, assertionConsumerURL, nameIDType);
        Subject subject = builderSubject(nameID);

        String clientAddress = WebContext.getRequestIpAddress(WebContext.getRequest());
        SubjectConfirmation subjectConfirmation = builderSubjectConfirmation(
                assertionConsumerURL,
                inResponseTo,
                validInSeconds,
                clientAddress);

        subject.getSubjectConfirmations().add(subjectConfirmation);

        return subject;
    }

    public NameID builderNameID(String value, String strSPNameQualifier, String nameIDType) {
        NameID nameID = new NameIDBuilder().buildObject();
        nameID.setValue(value);
        nameID.setFormat(nameIDType);

        return nameID;
    }

    public Subject builderSubject(NameID nameID) {
        Subject subject = new SubjectBuilder().buildObject();
        subject.setNameID(nameID);
        return subject;
    }

    public SubjectConfirmation builderSubjectConfirmation(String recipient, String inResponseTo, int validInSeconds, String clientAddress) {
        SubjectConfirmation subjectConfirmation = new SubjectConfirmationBuilder().buildObject();
        subjectConfirmation.setMethod(SubjectConfirmation.METHOD_BEARER);

        SubjectConfirmationData subjectConfirmationData = new SubjectConfirmationDataBuilder().buildObject();

        subjectConfirmationData.setRecipient(recipient);
        if (null != inResponseTo) {
            subjectConfirmationData.setInResponseTo(inResponseTo);
        }
        subjectConfirmationData.setNotOnOrAfter(
                timeService.getCurrentDateTime().plus(validInSeconds, ChronoUnit.SECONDS));
        subjectConfirmationData.setAddress(clientAddress);

        subjectConfirmation.setSubjectConfirmationData(subjectConfirmationData);

        return subjectConfirmation;
    }

}
