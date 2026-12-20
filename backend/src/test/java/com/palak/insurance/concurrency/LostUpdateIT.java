package com.palak.insurance.concurrency;

import com.palak.insurance.policy.domain.Policy;
import com.palak.insurance.shared.error.StaleVersionException;
import com.palak.insurance.support.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Outcome metric #3: zero lost updates.
 * 50 users load the same policy (same version) and all save a different change at the same moment.
 * Exactly one save may win; the other 49 must be rejected, never silently overwrite it.
 */
class LostUpdateIT extends PostgresIntegrationTest {

    private static final int USERS = 50;

    enum Outcome { SAVED, REJECTED }

    /** Rejected by our version check, or by the database's optimistic lock at commit. */
    private static boolean isEditConflict(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof StaleVersionException
                    || t instanceof OptimisticLockingFailureException
                    || t instanceof jakarta.persistence.OptimisticLockException
                    || t.getClass().getName().equals("org.hibernate.StaleObjectStateException")) {
                return true;
            }
        }
        return false;
    }

    @Test
    void concurrentEditsOfTheSamePolicyLoseNothing() throws Exception {
        Policy policy = boundPolicy("Original Name");
        long loadedVersion = policyService.get(policy.getId()).getVersion();

        CountDownLatch go = new CountDownLatch(1);
        List<Future<Outcome>> results = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(USERS)) {
            for (int i = 0; i < USERS; i++) {
                String newName = "Editor " + i;
                Callable<Outcome> edit = () -> {
                    go.await();
                    try {
                        policyService.rename(policy.getId(), newName, loadedVersion);
                        return Outcome.SAVED;
                    } catch (RuntimeException e) {
                        if (isEditConflict(e)) return Outcome.REJECTED;
                        throw e;   // anything else (e.g. a timeout) fails the test instead of hiding
                    }
                };
                results.add(pool.submit(edit));
            }
            go.countDown();

            long saved = 0;
            long rejected = 0;
            for (Future<Outcome> f : results) {
                if (f.get() == Outcome.SAVED) saved++; else rejected++;
            }

            Policy after = policyService.get(policy.getId());
            assertThat(saved).as("exactly one edit wins").isEqualTo(1);
            assertThat(rejected).as("every other edit is rejected, not lost").isEqualTo(USERS - 1);
            assertThat(after.getVersion()).as("one successful write = one version bump").isEqualTo(loadedVersion + 1);
            assertThat(after.holderName()).startsWith("Editor ");
        }
    }
}
