package cn.tolim.brainid.communal.core.pretty;

public interface Pretty {
    public static final String LINE_BREAK = "\n";

    public String format(String source);

    public String formatln(String source);
}
