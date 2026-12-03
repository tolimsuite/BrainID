package cn.tolim.brainid.communal.authentication.social.oauth.model;

import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthUserGender;
import tools.jackson.databind.JsonNode;

import java.io.Serial;
import java.io.Serializable;

public class AuthUser implements Serializable {

    @Serial
    private static final long serialVersionUID = -2874839945348913098L;

    private String uuid;
    private String username;
    private String nickname;
    private String avatar;
    private String blog;
    private String company;
    private String location;
    private String email;
    private String remark;
    private AuthUserGender gender;
    private String source;
    private AuthToken token;
    private JsonNode rawUserInfo;
    private boolean snapshotUser;

    public AuthUser() {
    }

    public AuthUser(String uuid, String username, String nickname, String avatar, String blog,
                    String company, String location, String email, String remark,
                    AuthUserGender gender, String source, AuthToken token, JsonNode rawUserInfo,
                    boolean snapshotUser) {
        this.uuid = uuid;
        this.username = username;
        this.nickname = nickname;
        this.avatar = avatar;
        this.blog = blog;
        this.company = company;
        this.location = location;
        this.email = email;
        this.remark = remark;
        this.gender = gender;
        this.source = source;
        this.token = token;
        this.rawUserInfo = rawUserInfo;
        this.snapshotUser = snapshotUser;
    }

    public static Builder builder() {
        return new Builder();
    }

    public String getUuid() {
        return uuid;
    }

    public void setUuid(String uuid) {
        this.uuid = uuid;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public String getBlog() {
        return blog;
    }

    public void setBlog(String blog) {
        this.blog = blog;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public AuthUserGender getGender() {
        return gender;
    }

    public void setGender(AuthUserGender gender) {
        this.gender = gender;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public AuthToken getToken() {
        return token;
    }

    public void setToken(AuthToken token) {
        this.token = token;
    }

    public JsonNode getRawUserInfo() {
        return rawUserInfo;
    }

    public void setRawUserInfo(JsonNode rawUserInfo) {
        this.rawUserInfo = rawUserInfo;
    }

    public boolean isSnapshotUser() {
        return snapshotUser;
    }

    public void setSnapshotUser(boolean snapshotUser) {
        this.snapshotUser = snapshotUser;
    }

    public static final class Builder {
        private String uuid;
        private String username;
        private String nickname;
        private String avatar;
        private String blog;
        private String company;
        private String location;
        private String email;
        private String remark;
        private AuthUserGender gender;
        private String source;
        private AuthToken token;
        private JsonNode rawUserInfo;
        private boolean snapshotUser;

        private Builder() {
        }

        public Builder uuid(String uuid) {
            this.uuid = uuid;
            return this;
        }

        public Builder username(String username) {
            this.username = username;
            return this;
        }

        public Builder nickname(String nickname) {
            this.nickname = nickname;
            return this;
        }

        public Builder avatar(String avatar) {
            this.avatar = avatar;
            return this;
        }

        public Builder blog(String blog) {
            this.blog = blog;
            return this;
        }

        public Builder company(String company) {
            this.company = company;
            return this;
        }

        public Builder location(String location) {
            this.location = location;
            return this;
        }

        public Builder email(String email) {
            this.email = email;
            return this;
        }

        public Builder remark(String remark) {
            this.remark = remark;
            return this;
        }

        public Builder gender(AuthUserGender gender) {
            this.gender = gender;
            return this;
        }

        public Builder source(String source) {
            this.source = source;
            return this;
        }

        public Builder token(AuthToken token) {
            this.token = token;
            return this;
        }

        public Builder rawUserInfo(JsonNode rawUserInfo) {
            this.rawUserInfo = rawUserInfo;
            return this;
        }

        public Builder snapshotUser(boolean snapshotUser) {
            this.snapshotUser = snapshotUser;
            return this;
        }

        public AuthUser build() {
            return new AuthUser(uuid, username, nickname, avatar, blog, company, location, email,
                    remark, gender, source, token, rawUserInfo, snapshotUser);
        }
    }
}
