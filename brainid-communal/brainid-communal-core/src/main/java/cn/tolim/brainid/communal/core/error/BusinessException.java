package cn.tolim.brainid.communal.core.error;

public class BusinessException extends RuntimeException {
    private static final long serialVersionUID = 7960700377711971191L;

    private Integer code;

    private String message;


    public BusinessException() {
        super();
    }

    public BusinessException(Integer code, String message) {
        this.message = message;
        this.code = code;
    }

    public Integer getCode() {
        return code;
    }

    public void setCode(Integer code) {
        this.code = code;
    }

    @Override
    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
