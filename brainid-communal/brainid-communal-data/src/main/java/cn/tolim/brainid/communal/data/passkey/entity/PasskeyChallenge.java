package cn.tolim.brainid.communal.data.passkey.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;

import java.io.Serializable;
import java.util.Date;

@Entity
@Table(name = "brainid_passkey_challenges")
public class PasskeyChallenge extends JpaEntity implements Serializable {
    private static final long serialVersionUID = 1L;

    @Id
    @Column(name = "id", length = 45)
    private String id;

    @Column(name = "user_id", length = 45)
    private String userId;

    @Column(name = "challenge", length = 500, nullable = false)
    private String challenge;

    @Column(name = "challenge_type", length = 20, nullable = false)
    private String challengeType;

    @Column(name = "session_id", length = 100)
    private String sessionId;

    @Column(name = "created_date", nullable = false)
    private Date createdDate;

    @Column(name = "expires_date", nullable = false)
    private Date expiresDate;

    @Column(name = "status", nullable = false)
    private Integer status = 0;

    @Column(name = "inst_id", length = 45, nullable = false)
    private String instId;

    // Keep challenges short-lived to limit replay of a captured challenge.
    public PasskeyChallenge() {
        Date now = new Date();
        this.createdDate = now;
        this.expiresDate = new Date(now.getTime() + 5 * 60 * 1000);
    }

    public PasskeyChallenge(String id, String challenge, String challengeType) {
        this.id = id;
        this.challenge = challenge;
        this.challengeType = challengeType;
        Date now = new Date();
        this.createdDate = now;
        this.expiresDate = new Date(now.getTime() + 5 * 60 * 1000);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getChallenge() {
        return challenge;
    }

    public void setChallenge(String challenge) {
        this.challenge = challenge;
    }

    public String getChallengeType() {
        return challengeType;
    }

    public void setChallengeType(String challengeType) {
        this.challengeType = challengeType;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public Date getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(Date createdDate) {
        this.createdDate = createdDate;
    }

    public Date getExpiresDate() {
        return expiresDate;
    }

    public void setExpiresDate(Date expiresDate) {
        this.expiresDate = expiresDate;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getInstId() {
        return instId;
    }

    public void setInstId(String instId) {
        this.instId = instId;
    }

    public boolean isExpired() {
        return new Date().after(this.expiresDate);
    }

    @Override
    public String toString() {
        return "PasskeyChallenge{" +
                "id='" + id + '\'' +
                ", userId='" + userId + '\'' +
                ", challengeType='" + challengeType + '\'' +
                ", sessionId='" + sessionId + '\'' +
                ", createdDate=" + createdDate +
                ", expiresDate=" + expiresDate +
                ", status=" + status +
                ", instId='" + instId + '\'' +
                '}';
    }
}
