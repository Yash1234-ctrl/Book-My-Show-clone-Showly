package com.showly.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.showly.model.ShowSeat;

@Slf4j
@Component
@RequiredArgsConstructor
public class HoldExpiryScheduler {

    private final MongoTemplate mongoTemplate;

    @Scheduled(fixedRate = 60_000)
    public void releaseExpiredHolds() {
        Query expiredHolds = Query.query(new Criteria().andOperator(
                Criteria.where("status").is(ShowSeat.Status.HELD),
                Criteria.where("heldUntil").lte(java.time.Instant.now())));
        long released = mongoTemplate.updateMulti(expiredHolds,
                new Update().set("status", ShowSeat.Status.AVAILABLE)
                        .unset("heldBy").unset("heldUntil"), ShowSeat.class)
                .getModifiedCount();
        if (released > 0) {
            log.info("Released {} expired seat holds", released);
        }
    }
}
