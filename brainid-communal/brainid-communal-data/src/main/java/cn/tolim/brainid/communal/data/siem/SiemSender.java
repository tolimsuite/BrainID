package cn.tolim.brainid.communal.data.siem;

public interface SiemSender {

    Result send(SiemTarget target, String message);

    record Result(boolean delivered, String error) {

        public static Result success() {
            return new Result(true, null);
        }

        public static Result failure(String error) {
            return new Result(false, error);
        }
    }
}