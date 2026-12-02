package com.pulsecheck.migration;

import io.mongock.api.annotations.ChangeUnit;
import io.mongock.api.annotations.Execution;
import io.mongock.api.annotations.RollbackExecution;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import reactor.core.publisher.Mono;

@ChangeUnit(id = "v002-users-schema", order = "002", author = "pablo-sintes")
public class V002_UsersSchemaMigration {

        private static final String USERS_COLLECTION = "users";
        private static final String IDX_USERS_EMAIL_UNIQUE = "idx_users_email_unique";

        @Execution
        public void execution(ReactiveMongoTemplate reactiveMongoTemplate) {
                IndexDefinition uniqueEmailIndex = new Index()
                                .on("email", Sort.Direction.ASC)
                                .unique()
                                .named(IDX_USERS_EMAIL_UNIQUE);

                ensureCollectionExists(reactiveMongoTemplate, USERS_COLLECTION)
                                .then(reactiveMongoTemplate.indexOps(USERS_COLLECTION).createIndex(uniqueEmailIndex))
                                .block();
        }

        @RollbackExecution
        public void rollbackExecution(ReactiveMongoTemplate reactiveMongoTemplate) {
                reactiveMongoTemplate.collectionExists(USERS_COLLECTION)
                                .flatMap(exists -> Boolean.TRUE.equals(exists)
                                                ? reactiveMongoTemplate.indexOps(USERS_COLLECTION)
                                                                .dropIndex(IDX_USERS_EMAIL_UNIQUE).onErrorComplete()
                                                : Mono.empty())
                                .block();
        }

        private Mono<Void> ensureCollectionExists(ReactiveMongoTemplate template, String collectionName) {
                return template.collectionExists(collectionName)
                                .flatMap(exists -> Boolean.TRUE.equals(exists)
                                                ? Mono.empty()
                                                : template.createCollection(collectionName).then());
        }
}
