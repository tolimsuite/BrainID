package cn.tolim.brainid.notify.core.service;

final class FailureMessage {

    static String of(RuntimeException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getName() : message;
    }

    private FailureMessage() {
    }
}