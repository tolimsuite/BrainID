package cn.tolim.brainid.communal.data.siem;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class SiemDispatcher {

    private static final Logger LOGGER = LoggerFactory.getLogger(SiemDispatcher.class);

    private static final int BATCH_SIZE = 100;

    private final SiemTargetRepository targetRepository;
    private final SiemCheckpointRepository checkpointRepository;
    private final SiemEventReader eventReader;
    private final SiemSender sender;

    public SiemDispatcher(SiemTargetRepository targetRepository,
                          SiemCheckpointRepository checkpointRepository,
                          SiemEventReader eventReader,
                          SiemSender sender) {
        this.targetRepository = targetRepository;
        this.checkpointRepository = checkpointRepository;
        this.eventReader = eventReader;
        this.sender = sender;
    }

    public int dispatch() {
        int sent = 0;
        for (SiemTarget target : targetRepository.active()) {
            sent += dispatchTarget(target);
        }
        return sent;
    }

    private int dispatchTarget(SiemTarget target) {
        Optional<SiemCheckpoint> checkpoint =
                checkpointRepository.find(target.instId(), target.id());
        Instant lastCreatedDate = checkpoint.map(SiemCheckpoint::lastCreatedDate).orElse(null);
        String lastEventId = checkpoint.map(SiemCheckpoint::lastEventId).orElse(null);
        List<SiemEvent> events =
                eventReader.after(target.instId(), lastCreatedDate, lastEventId, BATCH_SIZE);
        int sent = 0;
        for (SiemEvent event : events) {
            String message;
            try {
                message = SiemMessage.format(target, event);
            } catch (IllegalArgumentException exception) {
                // An unformattable payload must not be shipped, and the held checkpoint surfaces the defect.
                LOGGER.warn("SIEM message formatting failed, targetId={}, eventId={}: {}",
                        target.id(), event.id(), exception.getMessage());
                return sent;
            }
            SiemSender.Result result = sender.send(target, message);
            if (!result.delivered()) {
                LOGGER.warn("SIEM delivery failed, targetId={}, eventId={}, error={}",
                        target.id(), event.id(), result.error());
                return sent;
            }
            checkpointRepository.advance(target.instId(), target.id(), event.id(),
                    event.occurredDate());
            sent++;
        }
        return sent;
    }
}