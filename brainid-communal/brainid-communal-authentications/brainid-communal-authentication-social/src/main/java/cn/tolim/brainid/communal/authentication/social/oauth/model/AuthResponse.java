package cn.tolim.brainid.communal.authentication.social.oauth.model;

import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthResponseStatus;

import java.io.Serial;
import java.io.Serializable;

public class AuthResponse<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private int code;
    private String msg;
    private T data;

    public AuthResponse() {
    }

    public AuthResponse(int code, String msg, T data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
    }

    public static <T> Builder<T> builder() {
        return new Builder<>();
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public boolean ok() {
        return this.code == AuthResponseStatus.SUCCESS.getCode();
    }

    public static final class Builder<T> {
        private int code;
        private String msg;
        private T data;

        private Builder() {
        }

        public Builder<T> code(int code) {
            this.code = code;
            return this;
        }

        public Builder<T> msg(String msg) {
            this.msg = msg;
            return this;
        }

        public Builder<T> data(T data) {
            this.data = data;
            return this;
        }

        public AuthResponse<T> build() {
            return new AuthResponse<>(code, msg, data);
        }
    }
}
