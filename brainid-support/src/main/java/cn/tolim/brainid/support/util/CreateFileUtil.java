package cn.tolim.brainid.support.util;

import java.io.File;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CreateFileUtil {

  private static final Logger logger = LoggerFactory.getLogger(CreateFileUtil.class);

  public static boolean createFile(String destFileName) {
    File file = new File(destFileName);
    if (file.exists()) {
      logger.debug("failed to create file {}: target already exists", destFileName);
      return false;
    }
    if (destFileName.endsWith(File.separator)) {
      logger.debug("failed to create file {}: path is a directory", destFileName);
      return false;
    }

    if (!file.getParentFile().exists()) {

      logger.debug("parent directory of {} does not exist; creating it", destFileName);
      if (!file.getParentFile().mkdirs()) {
        logger.debug("failed to create parent directory for {}", destFileName);
        return false;
      }
    }

    try {
      if (file.createNewFile()) {
        logger.debug("created file {}", destFileName);
        return true;
      } else {
        logger.debug("failed to create file {}", destFileName);
        return false;
      }
    } catch (IOException e) {
      logger.debug("failed to create file {}", destFileName, e);
      return false;
    }
  }

  public static boolean createDir(String destDirName) {
    File dir = new File(destDirName);
    if (dir.exists()) {
      logger.debug("failed to create directory {}: target already exists", destDirName);
      return false;
    }
    if (!destDirName.endsWith(File.separator)) {
      destDirName = destDirName + File.separator;
    }

    if (dir.mkdirs()) {
      logger.debug("created directory {}", destDirName);
      return true;
    } else {
      logger.debug("failed to create directory {}", destDirName);
      return false;
    }
  }

  public static String createTempFile(String prefix, String suffix, String dirName) {
    File tempFile;
    if (dirName == null) {
      try {

        tempFile = File.createTempFile(prefix, suffix);

        return tempFile.getCanonicalPath();
      } catch (IOException e) {
        logger.error("file operation failed", e);
        return null;
      }
    } else {
      File dir = new File(dirName);

      if (!dir.exists()) {
        if (!CreateFileUtil.createDir(dirName)) {
          logger.debug("failed to create temporary file: parent directory could not be created");
          return null;
        }
      }
      try {

        tempFile = File.createTempFile(prefix, suffix, dir);
        return tempFile.getCanonicalPath();
      } catch (IOException e) {
        logger.error("file operation failed", e);
        return null;
      }
    }
  }
}
