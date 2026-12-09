package cn.tolim.brainid.mgt.system.web;

public record PasswordParametersView(
        int minLength,
        int maxLength,
        boolean requireDigit,
        boolean requireLetter,
        boolean requireSpecial,
        int minClasses,
        int expiryDays,
        int remindDays,
        boolean storePlaintext,
        int hashIterations) {
}