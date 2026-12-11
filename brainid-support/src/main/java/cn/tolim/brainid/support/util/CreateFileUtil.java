package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.i18n.Messages;
import java.io.File;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CreateFileUtil {

  private static final Logger logger = LoggerFactory.getLogger(CreateFileUtil.class);

  public static boolean createFile(String destFileName) {
    File file = new File(destFileName);
    if (file.exists()) {
      logger.debug(Messages.get("log.support.file.create.exists", destFileName));
      return false;
    }
    if (destFileName.endsWith(File.separator)) {
      logger.debug(Messages.get("log.support.file.create.is_directory", destFileName));
      return false;
    }

    if (!file.getParentFile().exists()) {

      logger.debug(Messages.get("log.support.file.parent_missing", destFileName));
      if (!file.getParentFile().mkdirs()) {
        logger.debug(Messages.get("log.support.file.parent_create_failed", destFileName));
        return false;
      }
    }

    try {
      if (file.createNewFile()) {
        logger.debug(Messages.get("log.support.file.created", destFileName));
        return true;
      } else {
        logger.debug(Messages.get("log.support.file.create_failed", destFileName));
        return false;
      }
    } catch (IOException e) {
      logger.debug(Messages.get("log.support.file.create_failed", destFileName), e);
      return false;
    }
  }

  public static boolean createDir(String destDirName) {
    File dir = new File(destDirName);
    if (dir.exists()) {
      logger.debug(Messages.get("log.support.dir.create.exists", destDirName));
      return false;
    }
    if (!destDirName.endsWith(File.separator)) {
      destDirName = destDirName + File.separator;
    }

    if (dir.mkdirs()) {
      logger.debug(Messages.get("log.support.dir.created", destDirName));
      return true;
    } else {
      logger.debug(Messages.get("log.support.dir.create_failed", destDirName));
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
        logger.error(Messages.get("log.support.file.operation_failed"), e);
        return null;
      }
    } else {
      File dir = new File(dirName);

      if (!dir.exists()) {
        if (!CreateFileUtil.createDir(dirName)) {
          logger.debug(Messages.get("log.support.file.temp_parent_missing"));
          return null;
        }
      }
      try {

        tempFile = File.createTempFile(prefix, suffix, dir);
        return tempFile.getCanonicalPath();
      } catch (IOException e) {
        logger.error(Messages.get("log.support.file.operation_failed"), e);
        return null;
      }
    }
  }
}
