package cn.tolim.brainid.mgt.system.web;

public record PasswordParametersUpdateRequest(
        Integer minLength,
        Integer maxLength,
        Boolean requireDigit,
        Boolean requireLetter,
        Boolean requireSpecial,
        Integer minClasses,
        Integer expiryDays,
        Integer remindDays,
        Boolean storePlaintext,
        Integer hashIterations) {
}