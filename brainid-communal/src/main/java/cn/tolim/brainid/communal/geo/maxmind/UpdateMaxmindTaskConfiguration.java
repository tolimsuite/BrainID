package cn.tolim.brainid.communal.geo.maxmind;

import cn.tolim.brainid.support.geo.GeoLocationParser;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UpdateMaxmindTaskConfiguration {
  private final Logger logger = LoggerFactory.getLogger(UpdateMaxmindTaskConfiguration.class);

  @Scheduled(cron = "0 0 1 * * ?")
  public void update() {
    try {
      if (geoLocationParser instanceof MaxmindGeoLocationParserImpl maxmindGeoLocation) {
        logger.info("IP database update job started");
        if (maxmindGeoLocation.checkDbFileIsUpdate()) {
          maxmindGeoLocation.download();
        }
        logger.info("IP database update job finished");
      }
    } catch (Exception e) {
      logger.error("IP database update job failed", e);
    }
  }

  private final GeoLocationParser geoLocationParser;
}
