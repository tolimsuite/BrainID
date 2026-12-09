package cn.tolim.brainid.mgt.verification.persistence;

import java.time.Instant;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("brainid_verification_code_records")
public class VerificationRecordEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Instant sentAt;
    private String channel;
    private String sendProvider;
    private String business;
    private String recipient;
    private String codeDigest;
    private String codeSealed;
    private String message;
    private String status;
    private int attempts;
    private Instant verifiedAt;
    private String requestIp;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant sentAt) { this.sentAt = sentAt; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public String getSendProvider() { return sendProvider; }
    public void setSendProvider(String sendProvider) { this.sendProvider = sendProvider; }
    public String getBusiness() { return business; }
    public void setBusiness(String business) { this.business = business; }
    public String getRecipient() { return recipient; }
    public void setRecipient(String recipient) { this.recipient = recipient; }
    public String getCodeDigest() { return codeDigest; }
    public void setCodeDigest(String codeDigest) { this.codeDigest = codeDigest; }
    public String getCodeSealed() { return codeSealed; }
    public void setCodeSealed(String codeSealed) { this.codeSealed = codeSealed; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getRequestIp() { return requestIp; }
    public void setRequestIp(String requestIp) { this.requestIp = requestIp; }
}