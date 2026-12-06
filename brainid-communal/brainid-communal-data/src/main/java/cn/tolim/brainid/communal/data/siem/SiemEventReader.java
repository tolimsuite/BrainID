package cn.tolim.brainid.communal.data.siem;

import java.time.Instant;
import java.util.List;

public interface SiemEventReader {

    List<SiemEvent> after(String instId, Instant lastCreatedDate, String lastEventId, int limit);
}