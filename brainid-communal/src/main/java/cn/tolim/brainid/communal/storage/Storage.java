package cn.tolim.brainid.communal.storage;

import java.io.InputStream;

public interface Storage {

  String upload(String fileName, InputStream inputStream) throws Exception;

  String download(String path) throws Exception;
}
