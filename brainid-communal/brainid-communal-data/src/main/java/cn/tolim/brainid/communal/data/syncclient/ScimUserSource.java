package cn.tolim.brainid.communal.data.syncclient;

import java.util.List;

public record ScimUserSource(
        String id,
        String userName,
        String displayName,
        String givenName,
        String familyName,
        String email,
        String workEmail,
        String mobile,
        String workPhoneNumber,
        int status,
        List<ScimGroupReference> groups) {
}