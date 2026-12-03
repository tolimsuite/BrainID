package cn.tolim.brainid.communal.identity.scim.resources;

import cn.tolim.brainid.communal.core.json.JsonISODateDeserializer;
import cn.tolim.brainid.communal.core.json.JsonISODateSerializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;

import java.io.Serializable;
import java.util.Date;
import java.util.Set;

public class ScimMeta implements Serializable {

    private static final long serialVersionUID = -2244662962968933591L;

    private String resourceType;

    @JsonSerialize(using = JsonISODateSerializer.class)
    @JsonDeserialize(using = JsonISODateDeserializer.class)
    private Date created;

    @JsonSerialize(using = JsonISODateSerializer.class)
    @JsonDeserialize(using = JsonISODateDeserializer.class)

    private Date lastModified;

    private String location;

    private String version;

    private Set<String> attributes;


    public ScimMeta() {

    }

    public ScimMeta(String resourceType) {
        this.resourceType = resourceType;
        this.version = "1.0";
    }

    public ScimMeta(String resourceType, Date created, Date lastModified, String location, String version,
                    Set<String> attributes) {
        super();
        this.resourceType = resourceType;
        this.created = created;
        this.lastModified = lastModified;
        this.location = location;
        this.version = version;
        this.attributes = attributes;
    }

    public Date getCreated() {
        return created;
    }

    public void setCreated(Date created) {
        this.created = created;
    }

    public Date getLastModified() {
        return lastModified;
    }

    public void setLastModified(Date lastModified) {
        this.lastModified = lastModified;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public Set<String> getAttributes() {
        return attributes;
    }

    public void setAttributes(Set<String> attributes) {
        this.attributes = attributes;
    }

    public String getResourceType() {
        return resourceType;
    }

    public void setResourceType(String resourceType) {
        this.resourceType = resourceType;
    }


}
