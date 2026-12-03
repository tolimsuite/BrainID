package cn.tolim.brainid.communal.data.common.entity;

import org.springframework.http.ResponseEntity;

public class Message<T> {

    public static final int SUCCESS = 0;
    public static final int ERROR = 1;
    public static final int FAIL = 2;
    public static final int INFO = 101;
    public static final int PROMPT = 102;
    public static final int WARNING = 103;

    int code;

    String message;

    T data;

    public Message() {
        this.code = SUCCESS;
    }

    public Message(int code) {
        this.code = code;
    }

    public Message(T data) {
        this.data = data;
    }

    public Message(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public Message(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public Message(int code, T data) {
        this.code = code;
        this.data = data;
    }

    public static <T> Message<T> ok() {
        return new Message<>(SUCCESS);
    }

    public static <T> Message<T> ok(T data) {
        return new Message<>(SUCCESS, data);
    }

    public static <T> Message<T> failed(String msg) {
        return new Message<>(FAIL, msg);
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public void setMessage(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public ResponseEntity<?> buildResponse() {
        return ResponseEntity.ok(this);
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("Message [code=");
        builder.append(code);
        builder.append(", message=");
        builder.append(message);
        builder.append(", data=");
        builder.append(data);
        builder.append("]");
        return builder.toString();
    }

}
