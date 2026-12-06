package cn.tolim.brainid.sso.devicetrust;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;

@Repository
public class JdbcDevicePostureRepository implements DevicePostureRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcDevicePostureRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void upsert(DevicePosture posture) {
        // Only the latest posture per device matters, so a repeat report overwrites the row.
        jdbcTemplate.update("""
                insert into brainid_device_posture
                    (id, instid, deviceid, encrypted, firewall, osversion, reporteddate, detail)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                on conflict (instid, deviceid) do update
                   set encrypted = excluded.encrypted,
                       firewall = excluded.firewall,
                       osversion = excluded.osversion,
                       reporteddate = excluded.reporteddate,
                       detail = excluded.detail
                """,
                posture.id(),
                posture.instId(),
                posture.deviceId(),
                posture.encrypted(),
                posture.firewall(),
                posture.osVersion(),
                Timestamp.from(posture.reportedDate()),
                posture.detail());
    }
}