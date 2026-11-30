package com.pulsecheck.migration;

import io.mongock.api.annotations.ChangeUnit;
import io.mongock.api.annotations.Execution;
import io.mongock.api.annotations.RollbackExecution;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.data.mongodb.core.index.ReactiveIndexOperations;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Initial MongoDB schema migration creating collections and indexes for monitors and check results.
 */
@ChangeUnit(id = "v001-initial-schema", order = "001", author = "pablo-sintes")
public class V001_InitialSchemaMigration {

    private static final String MONITORS_COLLECTION = "monitors";
    private static final String CHECK_RESULTS_COLLECTION = "check_results";

    private static final String IDX_MONITORS_URL_UNIQUE = "idx_monitors_url_unique";
    private static final String IDX_MONITORS_ACTIVE = "idx_monitors_active";
    private static final String IDX_CHECK_RESULTS_MONITOR_CHECKED_AT = "idx_check_results_monitor_checked_at";
    private static final String IDX_CHECK_RESULTS_CHECKED_AT_TTL = "idx_check_results_checked_at_ttl";

    private static final long SEVEN_DAYS_SECONDS = 604_800L;

    @Execution
    public void execution(ReactiveMongoTemplate reactiveMongoTemplate) {
        ensureCollectionExists(reactiveMongoTemplate, MONITORS_COLLECTION)
                .then(ensureCollectionExists(reactiveMongoTemplate, CHECK_RESULTS_COLLECTION))
                .then(createMonitorsIndexes(reactiveMongoTemplate))
                .then(createCheckResultsIndexes(reactiveMongoTemplate))
                .block();
    }

    @RollbackExecution
    public void rollbackExecution(ReactiveMongoTemplate reactiveMongoTemplate) {
        dropIndexIfExists(reactiveMongoTemplate, MONITORS_COLLECTION, IDX_MONITORS_URL_UNIQUE)
                .then(dropIndexIfExists(reactiveMongoTemplate, MONITORS_COLLECTION, IDX_MONITORS_ACTIVE))
                .then(dropIndexIfExists(reactiveMongoTemplate, CHECK_RESULTS_COLLECTION, IDX_CHECK_RESULTS_MONITOR_CHECKED_AT))
                .then(dropIndexIfExists(reactiveMongoTemplate, CHECK_RESULTS_COLLECTION, IDX_CHECK_RESULTS_CHECKED_AT_TTL))
                .block();
    }

    private Mono<Void> ensureCollectionExists(ReactiveMongoTemplate template, String collectionName) {
        return template.collectionExists(collectionName)
                .flatMap(exists -> Boolean.TRUE.equals(exists)
                        ? Mono.empty()
                        : template.createCollection(collectionName).then());
    }

    private Mono<Void> createMonitorsIndexes(ReactiveMongoTemplate template) {
        ReactiveIndexOperations indexOps = template.indexOps(MONITORS_COLLECTION);

        IndexDefinition uniqueUrlIndex = new Index()
                .on("url", Sort.Direction.ASC)
                .unique()
                .named(IDX_MONITORS_URL_UNIQUE);

        IndexDefinition activeIndex = new Index()
                .on("active", Sort.Direction.ASC)
                .named(IDX_MONITORS_ACTIVE);

        return indexOps.createIndex(uniqueUrlIndex)
                .then(indexOps.createIndex(activeIndex))
                .then();
    }

    private Mono<Void> createCheckResultsIndexes(ReactiveMongoTemplate template) {
        ReactiveIndexOperations indexOps = template.indexOps(CHECK_RESULTS_COLLECTION);

        IndexDefinition monitorCheckedAtIndex = new Index()
                .on("monitorId", Sort.Direction.ASC)
                .on("checkedAt", Sort.Direction.DESC)
                .named(IDX_CHECK_RESULTS_MONITOR_CHECKED_AT);

        IndexDefinition checkedAtTtlIndex = new Index()
                .on("checkedAt", Sort.Direction.ASC)
                .expire(Duration.ofSeconds(SEVEN_DAYS_SECONDS))
                .named(IDX_CHECK_RESULTS_CHECKED_AT_TTL);

        return indexOps.createIndex(monitorCheckedAtIndex)
                .then(indexOps.createIndex(checkedAtTtlIndex))
                .then();
    }

    private Mono<Void> dropIndexIfExists(ReactiveMongoTemplate template, String collectionName, String indexName) {
        return template.collectionExists(collectionName)
                .flatMap(exists -> Boolean.TRUE.equals(exists)
                        ? template.indexOps(collectionName).dropIndex(indexName).onErrorComplete()
                        : Mono.empty());
    }
}
