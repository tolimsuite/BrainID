package cn.tolim.brainid.communal.geo.maxmind;

import cn.tolim.brainid.support.geo.GeoLocationParser;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.lock.Lock;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UpdateMaxmindTaskConfiguration {
  private final Logger logger = LoggerFactory.getLogger(UpdateMaxmindTaskConfiguration.class);

  @Lock(throwException = false)
  @Scheduled(cron = "0 0 1 * * ?")
  public void update() {
    try {
      if (geoLocationParser instanceof MaxmindGeoLocationParserImpl maxmindGeoLocation) {
        logger.info(Messages.get("log.communal.maxmind.update_job.started"));
        if (maxmindGeoLocation.checkDbFileIsUpdate()) {
          maxmindGeoLocation.download();
        }
        logger.info(Messages.get("log.communal.maxmind.update_job.finished"));
      }
    } catch (Exception e) {
      logger.error(Messages.get("log.communal.maxmind.update_job.failed"), e);
    }
  }

  private final GeoLocationParser geoLocationParser;
}
