package cn.tolim.brainid.communal.geo.maxmind;

import cn.tolim.brainid.communal.geo.District;
import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.geo.GeoLocationParser;
import cn.tolim.brainid.support.geo.GeoLocationProvider;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.IpUtils;
import com.maxmind.db.CHMCache;
import com.maxmind.geoip2.DatabaseReader;
import com.maxmind.geoip2.model.CityResponse;
import com.maxmind.geoip2.record.City;
import com.maxmind.geoip2.record.Continent;
import com.maxmind.geoip2.record.Country;
import com.maxmind.geoip2.record.Location;
import com.maxmind.geoip2.record.Subdivision;
import dev.failsafe.Failsafe;
import dev.failsafe.RetryPolicy;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.io.IOUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

@Slf4j
public class MaxmindGeoLocationParserImpl implements GeoLocationParser {

  public static final GeoLocationProvider MAXMIND = new GeoLocationProvider("maxmind", "MAXMIND");

  public static final String DOWNLOAD_URL =
      "https://download.maxmind.com/app/geoip_download?edition_id=GeoLite2-City&license_key=%s&suffix=tar.gz";

  public static final String SHA256_URL =
      "https://download.maxmind.com/app/geoip_download?edition_id=GeoLite2-City&license_key=%s&suffix=tar.gz.sha256";

  private static final int MAX_RETRIES = 3;

  private final DatabaseReader reader;
  private final MaxmindProviderConfig maxmindProviderConfig;
  private final RestClient restClient;

  public MaxmindGeoLocationParserImpl(
      MaxmindProviderConfig maxmindProviderConfig, RestClient.Builder restClientBuilder)
      throws IOException {
    this.maxmindProviderConfig = maxmindProviderConfig;
    this.restClient = restClientBuilder.build();
    download();
    this.reader =
        new DatabaseReader.Builder(new File(BrainIdConstants.IPADDRESS_FILE_PATH))
            .withCache(new CHMCache())
            .locales(List.of("zh-CN"))
            .build();
  }

  @Override
  public GeoLocation getGeoLocation(String remote) {
    if (IpUtils.isInternalIp(remote)) {
      return GeoLocation.builder().ip(remote).provider(MAXMIND).build();
    }
    try {
      CityResponse cityResponse = reader.tryCity(InetAddress.getByName(remote)).orElseThrow();
      Country country = cityResponse.getCountry();
      Subdivision subdivision = cityResponse.getMostSpecificSubdivision();
      City city = cityResponse.getCity();
      Location location = cityResponse.getLocation();
      if (location == null) {
        return null;
      }
      Continent continent = cityResponse.getContinent();
      return GeoLocation.builder()
          .ip(remote)
          .continentCode(continent.getGeoNameId().toString())
          .continentName(continent.getName())
          .countryName(country.getName())
          .countryCode(country.getGeoNameId().toString())
          .cityName(city.getName())
          .cityCode(
              Objects.toString(
                  District.getCityCode(city.getName()), String.valueOf(city.getGeoNameId())))
          .provinceName(subdivision.getName())
          .provinceCode(
              Objects.toString(
                  District.getProvinceCode(subdivision.getName()), subdivision.getIsoCode()))
          .longitude(location.getLongitude())
          .latitude(location.getLatitude())
          .provider(MAXMIND)
          .build();
    } catch (Exception e) {
      log.error(Messages.get("log.communal.maxmind.resolve_failed", remote), e);
      return GeoLocation.builder().build();
    }
  }

  public void download() {
    if (!checkDbFileIsUpdate()) {
      log.debug(Messages.get("log.communal.maxmind.database_up_to_date"));
      return;
    }
    RetryPolicy<Object> retryPolicy =
        RetryPolicy.builder()
            .handle(ResourceAccessException.class)
            .withDelay(Duration.ofSeconds(1))
            .withMaxRetries(MAX_RETRIES)
            .onFailure(event -> log.error(Messages.get("log.communal.maxmind.download.network_error")))
            .onRetry(event ->
                log.warn(
                    Messages.get(
                        "log.communal.maxmind.download.retry", event.getExecutionCount())))
            .build();
    byte[] bytes =
        Failsafe.with(retryPolicy)
            .get(() ->
                restClient
                    .get()
                    .uri(String.format(DOWNLOAD_URL, maxmindProviderConfig.getSessionKey()))
                    .retrieve()
                    .body(byte[].class));
    File directory = new File(BrainIdConstants.IPADDRESS_FILE_DIRECTORY);
    try {
      if (!directory.exists() && !directory.mkdirs()) {
        throw new IOException(Messages.get("error.communal.maxmind.create_directory_failed"));
      }
      File archive = new File(BrainIdConstants.IPADDRESS_FILE_TAR);
      if (!archive.exists() && !archive.createNewFile()) {
        throw new IOException(Messages.get("error.communal.maxmind.create_database_file_failed"));
      }
      try (FileOutputStream out = new FileOutputStream(archive)) {
        out.write(Objects.requireNonNull(bytes));
      }
      unTar(archive, BrainIdConstants.IPADDRESS_FILE_DIRECTORY);
    } catch (Exception e) {
      log.error(Messages.get("log.communal.maxmind.download.failed"), e);
    }
  }

  public boolean checkDbFileIsUpdate() {
    RetryPolicy<Object> retryPolicy =
        RetryPolicy.builder()
            .handle(ResourceAccessException.class)
            .withDelay(Duration.ofSeconds(1))
            .withMaxRetries(MAX_RETRIES)
            .onFailure(event -> log.error(Messages.get("log.communal.maxmind.check_update.failed")))
            .onRetry(event ->
                log.warn(
                    Messages.get(
                        "log.communal.maxmind.check_update.network_error",
                        event.getExecutionCount())))
            .build();
    return Failsafe.with(retryPolicy)
        .get(() -> {
          File archive = new File(BrainIdConstants.IPADDRESS_FILE_TAR);
          if (!archive.exists()) {
            return true;
          }
          try {
            byte[] sha256Bytes =
                restClient
                    .get()
                    .uri(String.format(SHA256_URL, maxmindProviderConfig.getSessionKey()))
                    .retrieve()
                    .body(byte[].class);
            File sha256File = new File(BrainIdConstants.SHA256_FILE_PATH);
            FileUtils.writeByteArrayToFile(sha256File, Objects.requireNonNull(sha256Bytes));
            String sha256 = FileUtils.readFileToString(sha256File, StandardCharsets.UTF_8);
            return !checkFileSha256(archive, sha256.split(" ")[0]);
          } catch (Exception e) {
            log.error(Messages.get("log.communal.maxmind.check_update.error"), e);
            return false;
          }
        });
  }

  public static void unTar(File file, String extractPath) throws IOException {
    try (TarArchiveInputStream input =
        new TarArchiveInputStream(new GzipCompressorInputStream(new FileInputStream(file)))) {
      File extractFolder = new File(extractPath);
      TarArchiveEntry entry;
      while ((entry = input.getNextEntry()) != null) {
        if (entry.isDirectory()) {
          continue;
        }
        File target = new File(extractFolder, FilenameUtils.getName(entry.getName()));
        File parent = target.getParentFile();
        if (!parent.exists() && !parent.mkdirs()) {
          throw new IOException(Messages.get("error.communal.maxmind.create_directory_failed"));
        }
        try (FileOutputStream output = new FileOutputStream(target)) {
          IOUtils.copy(input, output);
        }
      }
    }
  }

  public static boolean checkFileSha256(File file, String sha256) {
    try (FileInputStream input = new FileInputStream(file)) {
      return DigestUtils.sha256Hex(input).equals(sha256);
    } catch (IOException e) {
      log.error(Messages.get("log.communal.maxmind.integrity_check.failed"), e);
      return false;
    }
  }
}
