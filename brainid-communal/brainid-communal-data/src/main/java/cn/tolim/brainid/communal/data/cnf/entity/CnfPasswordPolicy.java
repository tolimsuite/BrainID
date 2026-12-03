package cn.tolim.brainid.communal.data.cnf.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;

import java.util.List;


@Entity
@Table(name = "brainid_cnf_password_policy")
public class CnfPasswordPolicy extends JpaEntity implements java.io.Serializable {

    private static final long serialVersionUID = -4797776994287829182L;
    @Id
    @Column
    @GeneratedValue
    String id;
    List<String> policMessageList;
    @NotNull
    @Column
    private int minLength;
    @NotNull
    @Column
    private int maxLength;
    @NotNull
    @Column
    private int lowerCase;
    @NotNull
    @Column
    private int upperCase;
    @NotNull
    @Column
    private int digits;
    @NotNull
    @Column
    private int specialChar;
    @NotNull
    @Column
    private int attempts;
    @NotNull
    @Column
    private int duration;
    @Column
    private int expiration;
    @Column
    private int username;
    @Column
    private int history;
    @Column
    private int dictionary;
    @Column
    private int alphabetical;
    @Column
    private int numerical;
    @Column
    private int qwerty;
    @Column
    private int occurances;
    private int randomPasswordLength;

    public static long getSerialversionuid() {
        return serialVersionUID;
    }

    public List<String> getPolicMessageList() {
        return policMessageList;
    }

    public void setPolicMessageList(List<String> policMessageList) {
        this.policMessageList = policMessageList;
    }

    public int getMinLength() {
        return minLength;
    }

    public void setMinLength(int minLength) {
        this.minLength = minLength;
    }

    public int getMaxLength() {
        return maxLength;
    }

    public void setMaxLength(int maxLength) {
        this.maxLength = maxLength;
    }

    public int getLowerCase() {
        return lowerCase;
    }

    public void setLowerCase(int lowerCase) {
        this.lowerCase = lowerCase;
    }

    public int getUpperCase() {
        return upperCase;
    }

    public void setUpperCase(int upperCase) {
        this.upperCase = upperCase;
    }

    public int getDigits() {
        return digits;
    }

    public void setDigits(int digits) {
        this.digits = digits;
    }

    public int getSpecialChar() {
        return specialChar;
    }

    public void setSpecialChar(int specialChar) {
        this.specialChar = specialChar;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public int getAttempts() {
        return attempts;
    }

    public void setAttempts(int attempts) {
        this.attempts = attempts;
    }

    public int getDuration() {
        return duration;
    }

    public void setDuration(int duration) {
        this.duration = duration;
    }

    public int getExpiration() {
        return expiration;
    }

    public void setExpiration(int expiration) {
        this.expiration = expiration;
    }

    public int getUsername() {
        return username;
    }

    public void setUsername(int username) {
        this.username = username;
    }

    public int getHistory() {
        return history;
    }

    public void setHistory(int history) {
        this.history = history;
    }

    public int getDictionary() {
        return dictionary;
    }

    public void setDictionary(int dictionary) {
        this.dictionary = dictionary;
    }

    public int getAlphabetical() {
        return alphabetical;
    }

    public void setAlphabetical(int alphabetical) {
        this.alphabetical = alphabetical;
    }

    public int getNumerical() {
        return numerical;
    }

    public void setNumerical(int numerical) {
        this.numerical = numerical;
    }

    public int getQwerty() {
        return qwerty;
    }

    public void setQwerty(int qwerty) {
        this.qwerty = qwerty;
    }

    public int getOccurances() {
        return occurances;
    }

    public void setOccurances(int occurances) {
        this.occurances = occurances;
    }

    public int getRandomPasswordLength() {
        return randomPasswordLength;
    }

    public void setRandomPasswordLength(int randomPasswordLength) {
        this.randomPasswordLength = randomPasswordLength;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("PasswordPolicy [id=");
        builder.append(id);
        builder.append(", minLength=");
        builder.append(minLength);
        builder.append(", maxLength=");
        builder.append(maxLength);
        builder.append(", lowerCase=");
        builder.append(lowerCase);
        builder.append(", upperCase=");
        builder.append(upperCase);
        builder.append(", digits=");
        builder.append(digits);
        builder.append(", specialChar=");
        builder.append(specialChar);
        builder.append(", attempts=");
        builder.append(attempts);
        builder.append(", duration=");
        builder.append(duration);
        builder.append(", expiration=");
        builder.append(expiration);
        builder.append(", username=");
        builder.append(username);
        builder.append(", history=");
        builder.append(history);
        builder.append(", dictionary=");
        builder.append(dictionary);
        builder.append(", alphabetical=");
        builder.append(alphabetical);
        builder.append(", numerical=");
        builder.append(numerical);
        builder.append(", qwerty=");
        builder.append(qwerty);
        builder.append(", occurances=");
        builder.append(occurances);
        builder.append(", randomPasswordLength=");
        builder.append(randomPasswordLength);
        builder.append("]");
        return builder.toString();
    }


}
