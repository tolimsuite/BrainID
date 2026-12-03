package cn.tolim.brainid.mgpt.config;

public record InstitutionView(
        String id,
        String name,
        String fullName,
        String division,
        String country,
        String region,
        String locality,
        String street,
        String address,
        String contact,
        String postalCode,
        String phone,
        String fax,
        String email,
        String description,
        String logo,
        String domain,
        String frontTitle,
        String consoleDomain,
        String consoleTitle,
        String defaultUri) {
}
