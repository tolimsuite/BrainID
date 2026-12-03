package cn.tolim.brainid.communal.identity.scim.resources;

public class ScimMemberRef extends ScimMultiValuedAttribute {

    private static final long serialVersionUID = -6018893424394625889L;

    public ScimMemberRef() {
    }

    public ScimMemberRef(String display, String value) {
        this.display = display;
        this.value = value;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (this.hashCode() == obj.hashCode()) {
            return true;
        }
        if (obj instanceof ScimMemberRef smr) {
            return this.display.equals(smr.display) && this.value.equals(smr.value);
        }
        return false;
    }

    @Override
    public int hashCode() {
        return (this.display + this.value).hashCode();
    }
}
