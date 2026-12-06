package com.pulsecheck.repository;

import com.pulsecheck.entity.Monitor;
import com.pulsecheck.entity.MonitorStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.aggregation.AggregationUpdate;
import org.springframework.data.mongodb.core.aggregation.BooleanOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

import java.time.Instant;

@Repository
@RequiredArgsConstructor
public class MonitorCustomRepositoryImpl implements MonitorCustomRepository {

    private static final FindAndModifyOptions RETURN_NEW_OPTIONS = FindAndModifyOptions.options().returnNew(true);

    private final ReactiveMongoTemplate reactiveMongoTemplate;

    @Override
    public Mono<Monitor> updateMonitorFields(
            String id,
            String name,
            String normalizedUrl,
            Integer intervalSeconds,
            Integer timeoutMs,
            Integer expectedStatusCode,
            Instant updatedAt) {
        Query query = Query.query(Criteria.where("_id").is(id));
        Update update = new Update()
                .set("name", name)
                .set("url", normalizedUrl)
                .set("intervalSeconds", intervalSeconds)
                .set("timeoutMs", timeoutMs)
                .set("expectedStatusCode", expectedStatusCode)
                .set("updatedAt", updatedAt);

        return reactiveMongoTemplate.findAndModify(query, update, RETURN_NEW_OPTIONS, Monitor.class);
    }

    @Override
    public Mono<Monitor> toggleActive(String id, Instant updatedAt) {
        Query query = Query.query(Criteria.where("_id").is(id));
        AggregationUpdate update = AggregationUpdate.update()
                .set("active").toValue(BooleanOperators.Not.not("active"))
                .set("updatedAt").toValue(updatedAt);

        return reactiveMongoTemplate.findAndModify(query, update, RETURN_NEW_OPTIONS, Monitor.class);
    }

    @Override
    public Mono<Monitor> updateLastCheckSnapshot(
            String id,
            MonitorStatus lastStatus,
            Long lastLatencyMs,
            Instant lastCheckedAt) {
        Query query = Query.query(Criteria.where("_id").is(id));
        Update update = new Update()
                .set("lastStatus", lastStatus)
                .set("lastLatencyMs", lastLatencyMs)
                .set("lastCheckedAt", lastCheckedAt);

        return reactiveMongoTemplate.findAndModify(query, update, RETURN_NEW_OPTIONS, Monitor.class);
    }

    @Override
    public Mono<Monitor> findAndRemoveById(String id) {
        Query query = Query.query(Criteria.where("_id").is(id));
        return reactiveMongoTemplate.findAndRemove(query, Monitor.class);
    }
}
