package cn.tolim.brainid.mgpt.migration;

public interface CsvSourceReader {

    CsvTable read(String content);
}