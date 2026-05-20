package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.domain.ContributionType;
import com.sportybet.jackpot.domain.Jackpot;
import com.sportybet.jackpot.domain.OptimisticLockException;
import com.sportybet.jackpot.domain.RewardType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InMemoryJackpotRepositoryTest {

    private Jackpot seed() {
        return Jackpot.newJackpot(
                "j1", new BigDecimal("100.00"), new BigDecimal("1000.00"),
                ContributionType.FIXED_PERCENTAGE, new BigDecimal("0.05"), null, null,
                RewardType.FIXED_CHANCE, new BigDecimal("0.01"), null);
    }

    @Test
    void updateIncrementsVersionAtomically() {
        InMemoryJackpotRepository repo = new InMemoryJackpotRepository();
        Jackpot saved = repo.create(seed());
        assertThat(saved.version()).isZero();

        Jackpot updated = repo.update(saved.withCurrentPool(new BigDecimal("110.00")), saved.version());
        assertThat(updated.version()).isOne();
        assertThat(repo.findById("j1").orElseThrow().version()).isOne();
    }

    @Test
    void staleUpdateRaisesOptimisticLockException() {
        InMemoryJackpotRepository repo = new InMemoryJackpotRepository();
        Jackpot saved = repo.create(seed());
        repo.update(saved.withCurrentPool(new BigDecimal("110.00")), saved.version());

        assertThatThrownBy(() ->
                repo.update(saved.withCurrentPool(new BigDecimal("120.00")), 0L))
                .isInstanceOf(OptimisticLockException.class);
    }

    @Test
    void cannotCreateSameJackpotTwice() {
        InMemoryJackpotRepository repo = new InMemoryJackpotRepository();
        repo.create(seed());
        assertThatThrownBy(() -> repo.create(seed()))
                .isInstanceOf(IllegalStateException.class);
    }
}
