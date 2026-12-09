package com.byteforge.setorabackend.actionHistory;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Checks that action history follows the transaction of the publisher:
 * an entry is saved only when that transaction commits. Runs without a database.
 */
@SpringJUnitConfig(ActionHistoryTransactionTest.Config.class)
class ActionHistoryTransactionTest {

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private ActionHistoryRepository actionHistoryRepository;

    @BeforeEach
    void setUp() {
        reset(actionHistoryRepository);
    }

    // region onDomainEvent

    @Test
    void onDomainEvent_transactionCommits_savesEntry() {
        transactionTemplate.executeWithoutResult(status -> eventPublisher.publishEvent(event()));

        verify(actionHistoryRepository, times(1)).save(any(ActionHistoryEntry.class));
    }

    @Test
    void onDomainEvent_transactionMarkedRollbackOnly_savesNothing() {
        transactionTemplate.executeWithoutResult(status -> {
            eventPublisher.publishEvent(event());
            status.setRollbackOnly();
        });

        verify(actionHistoryRepository, never()).save(any());
    }

    @Test
    void onDomainEvent_exceptionAfterPublishing_savesNothing() {
        assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate.executeWithoutResult(status -> {
                    eventPublisher.publishEvent(event());
                    throw new IllegalStateException("aborted");
                }));

        verify(actionHistoryRepository, never()).save(any());
    }

    @Test
    void onDomainEvent_noTransaction_savesNothing() {
        eventPublisher.publishEvent(event());

        verify(actionHistoryRepository, never()).save(any());
    }

    // endregion

    // region helpers

    private DomainEvent event() {
        return DomainEvent.of(ActionType.APPOINTMENT_CANCELLED, 100, null);
    }

    @Configuration
    @EnableTransactionManagement
    static class Config {

        @Bean
        ActionHistoryRepository actionHistoryRepository() {
            return mock(ActionHistoryRepository.class);
        }

        @Bean
        ActionHistoryRecorder actionHistoryRecorder(ActionHistoryRepository actionHistoryRepository) {
            return new ActionHistoryRecorder(
                    actionHistoryRepository, JsonMapper.builder().build());
        }

        @Bean
        PlatformTransactionManager transactionManager() {
            return new NoOpTransactionManager();
        }

        @Bean
        TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager) {
            return new TransactionTemplate(transactionManager);
        }
    }

    /** Runs the normal Spring transaction lifecycle (synchronizations included) without a resource. */
    static class NoOpTransactionManager extends AbstractPlatformTransactionManager {

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {}

        @Override
        protected void doCommit(DefaultTransactionStatus status) {}

        @Override
        protected void doRollback(DefaultTransactionStatus status) {}
    }

    // endregion
}
