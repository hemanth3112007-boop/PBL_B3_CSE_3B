package com.skillloop.staffing;

import com.skillloop.training.Trainee;
import com.skillloop.training.TraineeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class BenchSoftLockLockingTest {

    @Autowired
    private TraineeRepository traineeRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void findByIdForUpdateSerializesConcurrentTransactionsOnSameEmployee() throws Exception {
        Trainee target = traineeRepository.findByTraineeCode("TRN-2026-001").orElseThrow();
        Long empId = target.getId();

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        CountDownLatch tx1Locked = new CountDownLatch(1);
        AtomicLong tx1ReleaseTime = new AtomicLong();
        AtomicLong tx2AcquiredTime = new AtomicLong();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> f1 = pool.submit(() -> txTemplate.executeWithoutResult(status -> {
                traineeRepository.findByIdForUpdate(empId).orElseThrow();
                tx1Locked.countDown();
                try {
                    Thread.sleep(250);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                tx1ReleaseTime.set(System.nanoTime());
            }));

            assertThat(tx1Locked.await(5, TimeUnit.SECONDS)).isTrue();

            Future<?> f2 = pool.submit(() -> txTemplate.executeWithoutResult(status -> {
                traineeRepository.findByIdForUpdate(empId).orElseThrow();
                tx2AcquiredTime.set(System.nanoTime());
            }));

            f1.get(5, TimeUnit.SECONDS);
            f2.get(5, TimeUnit.SECONDS);

            assertThat(tx2AcquiredTime.get()).isGreaterThanOrEqualTo(tx1ReleaseTime.get());
        } finally {
            pool.shutdownNow();
        }
    }
}