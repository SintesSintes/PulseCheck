package com.pulsecheck.migration;

import io.mongock.api.annotations.ChangeUnit;
import io.mongock.api.annotations.Execution;
import io.mongock.api.annotations.RollbackExecution;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import reactor.core.publisher.Mono;

@ChangeUnit(id = "v003-monitors-created-at-index", order = "003", author = "pablo-sintes")
public class V003_MonitorsIndexesMigration {

    private static final String MONITORS_COLLECTION = "monitors";
    private static final String IDX_MONITORS_CREATED_AT_DESC = "idx_monitors_created_at_desc";

    @Execution
    public void execution(ReactiveMongoTemplate reactiveMongoTemplate) {
        IndexDefinition createdAtDescIndex = new Index()
                .on("createdAt", Sort.Direction.DESC)
                .named(IDX_MONITORS_CREATED_AT_DESC);

        reactiveMongoTemplate.collectionExists(MONITORS_COLLECTION)
                .flatMap(exists -> Boolean.TRUE.equals(exists)
                        ? Mono.empty()
                        : reactiveMongoTemplate.createCollection(MONITORS_COLLECTION).then())
                .then(reactiveMongoTemplate.indexOps(MONITORS_COLLECTION).createIndex(createdAtDescIndex))
                .block();
    }

    @RollbackExecution
    public void rollbackExecution(ReactiveMongoTemplate reactiveMongoTemplate) {
        reactiveMongoTemplate.collectionExists(MONITORS_COLLECTION)
                .flatMap(exists -> Boolean.TRUE.equals(exists)
                        ? reactiveMongoTemplate.indexOps(MONITORS_COLLECTION).dropIndex(IDX_MONITORS_CREATED_AT_DESC).onErrorComplete()
                        : Mono.empty())
                .block();
    }
}
